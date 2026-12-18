package dev.mist;

import static dev.mist.Settings.Option.RAIN;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.SplittableRandom;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

final class Rain {
    private static final int SIDES = 24;
    private record Column(double x, int y, double z, double seed) {}
    private record Pool(BlockPos pos, long formed, double x, double z, float[] rim, double seed) {}
    private static final LinkedHashMap<BlockPos, Pool> pools = new LinkedHashMap<>();
    private static List<Column> drops = List.of();
    private static List<Pool> nearby = List.of();

    static void reset() {
        pools.clear();
        drops = List.of();
        nearby = List.of();
    }

    private static Pool create(BlockPos pos, long now, SplittableRandom random) {
        double angle = random.nextDouble(Math.PI), sin = Math.sin(angle), cos = Math.cos(angle);
        double radius = random.nextDouble(.17, .43), aspect = random.nextDouble(.42, .93);
        double phase = random.nextDouble(6.28), offset = .46 - radius;
        double x = pos.getX() + .5 + random.nextDouble(-offset, offset);
        double z = pos.getZ() + .5 + random.nextDouble(-offset, offset);
        float[] rim = new float[SIDES * 2];
        for (int i = 0; i < SIDES; i++) {
            double a = i * Math.PI * 2 / SIDES;
            double r = radius
                * (.86 + .16 * Math.cos(3 * a + phase) + .12 * Math.sin(5 * a - phase)
                    + .07 * Math.sin(7 * a + angle) + random.nextDouble(-.04, .04));
            double u = r * Math.cos(a), v = r * aspect * Math.sin(a);
            rim[i * 2] = (float) Math.clamp(u * cos - v * sin, -radius, radius);
            rim[i * 2 + 1] = (float) Math.clamp(u * sin + v * cos, -radius, radius);
        }
        return new Pool(pos, now, x, z, rim, phase);
    }

    static void tick(Minecraft mc, long now) {
        var s = Mist.SETTINGS;
        var level = mc.level;
        if (!s.enabled(RAIN) || level.dimension() != Level.OVERWORLD || level.isRaining()
            || level.getRainLevel(1) > 0 || s.rainDensity <= 0) {
            if (!pools.isEmpty() || !drops.isEmpty())
                reset();
            return;
        }
        if (now % 5 != 0 || mc.isPaused())
            return;
        var center = mc.player.blockPosition();
        var columns = new ArrayList<Column>();
        pools.values().removeIf(p -> now - p.formed >= s.puddleSeconds * 20 || center.distSqr(p.pos) > 400);
        for (int dx = -11; dx <= 11; dx++)
            for (int dz = -11; dz <= 11; dz++) {
                if (dx * dx + dz * dz > 121)
                    continue;
                int x = center.getX() + dx, z = center.getZ() + dz;
                if (!level.hasChunk(x >> 4, z >> 4))
                    continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                var pos = new BlockPos(x, y, z);
                if (Math.abs(y - center.getY()) > 9 || !level.canSeeSky(pos)
                    || level.getPrecipitationAt(pos) != Biome.Precipitation.RAIN)
                    continue;
                var random = new SplittableRandom(pos.asLong() * 0x9e3779b97f4a7c15L);
                if (random.nextDouble() > s.rainDensity)
                    continue;
                columns.add(
                    new Column(x + random.nextDouble(), y, z + random.nextDouble(), random.nextDouble()));
                var floor = pos.below();
                if (random.nextDouble() > .36 || pools.containsKey(pos) || !level.getBlockState(pos).isAir()
                    || !level.getBlockState(floor).getFluidState().isEmpty()
                    || !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP))
                    continue;
                // Occasional new pools form in different places as the earlier ones dry up.
                var chance = new SplittableRandom(random.nextLong() ^ (now / 100));
                if (chance.nextDouble() < .65 && chance.nextInt(20) == now % 100 / 5)
                    pools.put(pos, create(pos, now, chance));
            }
        drops = List.copyOf(columns);
        var visible = new ArrayList<Pool>();
        for (var p : pools.values()) {
            if (center.distSqr(p.pos) < 121 && level.canSeeSky(p.pos) && level.getBlockState(p.pos).isAir()
                && level.getBlockState(p.pos.below()).isFaceSturdy(level, p.pos.below(), Direction.UP))
                visible.add(p);
        }
        nearby = List.copyOf(visible);
    }

    static void render(LevelRenderContext ctx) {
        var s = Mist.SETTINGS;
        var wet = nearby;
        var columns = drops;
        if (!s.enabled(RAIN) || (wet.isEmpty() && columns.isEmpty()))
            return;
        var camera = ctx.levelState().cameraRenderState.pos;
        double now = ctx.levelState().gameTime + (double) ctx.levelState().worldPartialTicks;
        float rain = s.alpha(RAIN);
        if (rain < .01f)
            return;
        int color = s.rgb(RAIN, 0xafdcff);
        var stack = ctx.poseStack();
        var submit = ctx.submitNodeCollector().order(6);
        submit.submitCustomGeometry(stack, RenderTypes.debugQuads(), (pose, out) -> {
            for (var p : wet) {
                float x = (float) (p.x - camera.x), y = (float) (p.pos.getY() + .012 - camera.y),
                      z = (float) (p.z - camera.z);
                double age = now - p.formed;
                float fill = (float) Math.clamp(Math.min(age / 55, (s.puddleSeconds * 20 - age) / 100), 0, 1);
                float alpha = (float) Math.clamp(11 - Math.hypot(x, z), 0, 1) * fill * rain;
                if (alpha < .01 || y >= 0)
                    continue;
                int inner = WorldVisuals.color(alpha * .43f, color);
                for (int i = 0; i < SIDES; i++) {
                    int j = (i + 1) % SIDES;
                    float shine = (float) Math.pow(Math.max(0, Math.sin(p.seed + i * .26 + now * .026)), 8);
                    int edge = WorldVisuals.color(alpha * (.14f + shine * .45f), color);
                    WorldVisuals.vertex(out, pose, x, y, z, inner);
                    WorldVisuals.vertex(
                        out, pose, x + p.rim[2 * i] * fill, y, z + p.rim[2 * i + 1] * fill, edge);
                    WorldVisuals.vertex(
                        out, pose, x + p.rim[2 * j] * fill, y, z + p.rim[2 * j + 1] * fill, edge);
                    WorldVisuals.vertex(out, pose, x, y, z, inner);
                }
            }
        });
        submit.submitCustomGeometry(stack, RenderTypes.linesTranslucentNoDepthWrite(), (pose, out) -> {
            for (var c : columns) {
                double phase = (now * (.056 + .028 * c.seed) + c.seed * 32) % 1;
                float x = (float) (c.x - camera.x), z = (float) (c.z - camera.z);
                float base = (float) (c.y + .025 - camera.y);
                float y = base + (float) ((1 - phase) * 12);
                WorldVisuals.line(
                    out, pose, x - .09f, y + .72f, z, x, y, z, WorldVisuals.color(.44f * rain, color), 1);
                if (phase < .26 && c.seed < .32) {
                    float t = (float) (phase / .26);
                    WorldVisuals.arc(out, pose, x, base, z, .21f * t, 0, Math.PI * 2, 12, 0,
                        (float) Math.PI / 2, WorldVisuals.color((1 - t) * rain * .52f, color), 1.2f);
                }
            }
        });
    }
}
