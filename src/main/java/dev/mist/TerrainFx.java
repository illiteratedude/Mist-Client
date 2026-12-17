package dev.mist;

import static dev.mist.Settings.Option.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.Vec3;

final class TerrainFx {
    private record Wave(Vec3 origin, long tick, Settings.Option kind) {}
    private record Sample(Vec3 pos, long tick) {}
    private static final ArrayDeque<Wave> waves = new ArrayDeque<>();
    private static final HashMap<Integer, ArrayDeque<Sample>> paths = new HashMap<>();
    private static final HashSet<Integer> visible = new HashSet<>();
    private static List<Wave> ringSnapshot = List.of();
    private static List<List<Sample>> trailSnapshot = List.of();
    private static Vec3 ground;
    private static boolean grounded;
    private static int air;

    static void reset() {
        ringSnapshot = List.of();
        trailSnapshot = List.of();
        waves.clear();
        paths.clear();
        ground = null;
        grounded = false;
        air = 0;
    }

    static void tick(Minecraft client, long time) {
        var s = Mist.SETTINGS;
        if (!s.enabled(JUMP) && !s.enabled(LAND) && !s.enabled(PROJECTILES)) {
            if (ground != null || air != 0 || !waves.isEmpty() || !paths.isEmpty()) reset();
            return;
        }
        var player = client.player;
        if (player.isSpectator() || player.isInvisible() || player.isPassenger()) {
            reset();
            return;
        }
        waves.removeIf(w -> time - w.tick > s.pulseDuration * 20 || !s.enabled(w.kind));
        if (ground != null && ground.distanceToSqr(player.position()) > 256) reset();
        if (player.onGround()) {
            if (ground != null && air >= 4 && s.enabled(LAND))
                waves.add(new Wave(player.position(), time, LAND));
            air = 0;
            ground = player.position();
        } else {
            if (grounded && player.input.keyPresses.jump() && player.getDeltaMovement().y > 0
                    && !player.isInWater() && s.enabled(JUMP))
                waves.add(new Wave(ground, time, JUMP));
            air++;
        }
        grounded = player.onGround();
        ringSnapshot = List.copyOf(waves);
        if (!s.enabled(PROJECTILES) || !(s.arrows || s.thrown)) {
            trailSnapshot = List.of();
            paths.clear();
            return;
        }
        visible.clear();
        for (var shot :
                client.level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(48))) {
            if (visible.size() >= 16) break;
            if (shot.getOwner() != player || shot.isInvisible() || shot.getDeltaMovement().lengthSqr() < .001
                    || !(shot instanceof AbstractArrow ? s.arrows : s.thrown) || !player.hasLineOfSight(shot))
                continue;
            visible.add(shot.getId());
            var path = paths.computeIfAbsent(shot.getId(), id -> new ArrayDeque<>());
            while (!path.isEmpty() && time - path.getFirst().tick > 20 * s.flightDuration) path.removeFirst();
            if (!path.isEmpty() && path.getLast().pos.distanceToSqr(shot.position()) > 64) path.clear();
            if (path.isEmpty() || path.getLast().tick != time) path.add(new Sample(shot.position(), time));
        }
        paths.keySet().retainAll(visible);
        trailSnapshot = paths.isEmpty() ? List.of() : paths.values().stream().map(List::copyOf).toList();
    }

    static void render(LevelRenderContext ctx) {
        var rings = ringSnapshot;
        var trails = trailSnapshot;
        if (rings.isEmpty() && trails.isEmpty()) return;
        var camera = ctx.levelState().cameraRenderState.pos;
        double now = ctx.levelState().gameTime + ctx.levelState().worldPartialTicks;
        var stack = ctx.poseStack();
        stack.pushPose();
        stack.translate(-camera.x, -camera.y, -camera.z);
        ctx.submitNodeCollector().order(6).submitCustomGeometry(
                stack, RenderTypes.linesTranslucentNoDepthWrite(), (pose, out) -> {
                    var s = Mist.SETTINGS;
                    for (var wave : rings) {
                        double t = Math.clamp((now - wave.tick) / (20 * s.pulseDuration), 0, 1);
                        var p = wave.origin;
                        float r = (float) (s.pulseRadius * (1 - Math.pow(1 - t, 3)));
                        float opacity = (float) ((1 - t) * s.alpha(wave.kind));
                        int rgb = s.rgb(wave.kind, s.accent());
                        float width = (float) (1 + 4 * s.pulseWidth);
                        int n = s.pulse == Settings.Pulse.HEXAGON ? 6 : 64;
                        for (int layer = 0; layer < 2; layer++) {
                            WorldVisuals.arc(out, pose, (float) p.x, (float) p.y + .035f, (float) p.z,
                                    r * (layer == 0 ? 1 : .79f), 0, Math.PI * 2, n, (float) t, 1.5707964f,
                                    WorldVisuals.color(opacity * (layer == 0 ? 1 : .52f), rgb),
                                    width / (layer + 1));
                        }
                        if (s.pulse == Settings.Pulse.LOTUS || s.pulse == Settings.Pulse.BURST) {
                            for (int i = 0; i < 24; i++) {
                                double a = i * Math.PI / 12;
                                Vec3 radial = new Vec3(Math.cos(a), 0, Math.sin(a));
                                Vec3 tip =
                                        p.add(radial.scale(r))
                                                .add(0, .05 + Math.sin(t * Math.PI) * (.16 + .14 * (i % 2)),
                                                        0);
                                boolean lotus = s.pulse == Settings.Pulse.LOTUS;
                                Vec3 root = p.add(radial.scale(r * (lotus ? .56 : .94))).add(0, .04, 0);
                                stroke(out, pose, root, tip, WorldVisuals.color(opacity, rgb), width * .7f);
                                if (lotus)
                                    stroke(out, pose, tip,
                                            p.add(radial.yRot(.26f).scale(r * .56)).add(0, .04, 0),
                                            WorldVisuals.color(opacity, rgb), width * .7f);
                            }
                        }
                    }
                    for (var path : trails) {
                        for (int i = 1; i < path.size(); i++) {
                            Sample a = path.get(i - 1), b = path.get(i);
                            float fade =
                                    (float) Math.clamp(1 - (now - b.tick) / (20 * s.flightDuration), 0, 1);
                            float width = (float) (1 + 5 * s.flightWidth);
                            Vec3 start = s.flight == Settings.Flight.BEADS ? a.pos.lerp(b.pos, .8) : a.pos;
                            if (s.flight == Settings.Flight.COMET) width *= fade;
                            stroke(out, pose, start, b.pos,
                                    WorldVisuals.color(
                                            fade * s.alpha(PROJECTILES), s.rgb(PROJECTILES, s.accent())),
                                    Math.max(.5f, width));
                        }
                    }
                });
        stack.popPose();
    }

    private static void stroke(
            VertexConsumer out, PoseStack.Pose pose, Vec3 a, Vec3 b, int color, float width) {
        WorldVisuals.line(out, pose, (float) a.x, (float) a.y, (float) a.z, (float) b.x, (float) b.y,
                (float) b.z, color, width);
    }
}
