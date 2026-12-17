package dev.mist;

import static dev.mist.Settings.Option.AMBIENT;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.level.Level;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class Ambience {
    private static float visibility;
    private static float previous;
    private static net.minecraft.client.multiplayer.ClientLevel lastWorld;
    private static final int BASE_COUNT = 64;
    private static final int EXTRA_COUNT = 660;
    private static final int LIMIT = BASE_COUNT + EXTRA_COUNT;
    private static final Particle[] PARTICLES = new Particle[LIMIT];

    static {
        for (int i = 0; i < LIMIT; i++) {
            double phase = i * 2.39996323;
            PARTICLES[i] =
                    new Particle(phase, .65 + .35 * Math.sin(phase * 17), 7.352 * i, 4.348 * i, 13.137 * i);
        }
    }

    // Collision checks and rendering sample the same path at different times.
    private record Particle(double phase, double speed, double x, double y, double z) {
        double offsetX(double t, double sway, double wind, double origin) {
            return wrap(x + Math.sin(phase + t) * sway + wind - origin, 18);
        }

        double offsetY(double t, double drift, double origin) {
            return wrap(y + drift * t + Math.sin(t * 1.6 + phase) * .38 - origin, 10);
        }

        double offsetZ(double t, double sway, double origin) {
            return wrap(z + Math.cos(phase * 13 + t * .64) * sway - origin, 18);
        }
    }

    private static final double[] lastY = new double[LIMIT];
    private static final Rest[] contacts = new Rest[LIMIT];
    private static Rest[] snapshot = new Rest[0];
    private static Settings.Season lastStyle;
    private static long lastTick;
    private static int sampled;
    private static final Quaternionf flat = new Quaternionf().rotateX((float) (-Math.PI / 2));
    private record Rest(double x, double y, double z, long start, int hold, int fade) {
        float opacity(double time) {
            double t = Math.clamp((time - start - hold) / fade, 0, 1);
            return (float) (1 - t * t * (3 - 2 * t));
        }
    }

    private static int count(Settings s) {
        return (int) ((BASE_COUNT + EXTRA_COUNT * s.density) * (s.reducedFlash ? .55 : 1));
    }

    private static double drift(Settings.Season style) {
        return switch (style) {
            case SNOW -> -1.72;
            case AUTUMN -> -1.3;
            case PETALS -> -.84;
            case SPARKS -> 1.48;
            case ASH -> -.27;
            case SPORES -> .42;
            default -> 0;
        };
    }

    private static void clearContacts() {
        java.util.Arrays.fill(contacts, null);
        sampled = 0;
        snapshot = new Rest[0];
    }

    // Only the client tick reads block shapes. Rendering consumes immutable contact records.
    private static void settle(Minecraft client, Settings s) {
        var world = client.level;
        long tick = world.getGameTime();
        if (s.season != lastStyle || tick < lastTick || tick > lastTick + 1) clearContacts();
        lastStyle = s.season;
        if (tick == lastTick && sampled > 0) return;
        lastTick = tick;
        int n = count(s);
        if (n < sampled) java.util.Arrays.fill(contacts, n, sampled, null);
        boolean changed = n != sampled;
        double time = tick / 20.0, speedY = drift(s.season);
        double sway = s.season == Settings.Season.FIREFLIES ? 1.3 : .41;
        var origin = client.player.getEyePosition();
        var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
        for (int i = 0; i < n; i++) {
            Particle particle = PARTICLES[i];
            double t = time * particle.speed;
            double y = origin.y + particle.offsetY(t, speedY, origin.y);
            double prior = lastY[i];
            lastY[i] = y;
            Rest rest = contacts[i];
            if (rest != null) {
                if (tick - rest.start < rest.hold + rest.fade) {
                    if ((tick + i) % 10 != 0
                            || Math.abs(surface(world, pos, rest.x, rest.y - .01, rest.z) - rest.y) < .01)
                        continue;
                }
                contacts[i] = null;
                changed = true;
            }
            if (i >= sampled || prior <= y || prior - y > .2) continue;
            double x = origin.x + particle.offsetX(t, sway, s.wind * time, origin.x);
            double z = origin.z + particle.offsetZ(t, sway, origin.z);
            double top = surface(world, pos, x, y, z);
            if (!(top >= y && top <= prior)) continue;
            if (top >= pos.getY() + 1 && surface(world, pos, x, top + .001, z) > top) continue;
            contacts[i] = new Rest(x, top, z, tick, (int) Math.round(20 * s.groundHold),
                    (int) Math.round(20 * s.groundFade));
            changed = true;
        }
        sampled = n;
        if (changed) snapshot = java.util.Arrays.copyOf(contacts, n);
    }

    private static double surface(net.minecraft.client.multiplayer.ClientLevel world,
            net.minecraft.core.BlockPos.MutableBlockPos pos, double x, double y, double z) {
        pos.set(x, y, z);
        var state = world.getBlockState(pos);
        if (state.isAir()) return Double.NEGATIVE_INFINITY;
        var shape = state.getCollisionShape(world, pos);
        return pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y, x - pos.getX(), z - pos.getZ());
    }

    static void tick(Minecraft client) {
        if (!Mist.SETTINGS.enabled(AMBIENT) || Mist.SETTINGS.density <= 0) {
            if (lastWorld != null) clearContacts();
            lastWorld = null;
            return;
        }
        var world = client.level;
        boolean allowed = !Mist.SETTINGS.outdoors
                || world.dimension() == Level.OVERWORLD
                        && world.canSeeSky(client.player.blockPosition().above());
        if (world != lastWorld) {
            visibility = allowed ? 1 : 0;
            lastWorld = world;
            clearContacts();
        }
        previous = visibility;
        if (!client.isPaused())
            visibility = (float) Math.clamp(
                    visibility + (allowed ? 1 : -1) / (20 * Mist.SETTINGS.fadeSeconds), 0, 1);
        if (!client.isPaused() && visibility > 0) settle(client, Mist.SETTINGS);
    }

    static void render(LevelRenderContext ctx) {
        var s = Mist.SETTINGS;
        float amount = previous + (visibility - previous) * ctx.levelState().worldPartialTicks;
        float indoorFade = amount * amount * (3 - 2 * amount);
        if (amount <= .001 || !s.enabled(AMBIENT) || s.density <= 0) return;
        var level = ctx.levelState();
        var camera = level.cameraRenderState;
        var style = s.season;
        double time = (level.gameTime + (double) level.worldPartialTicks) / 20;
        int count = count(s);
        var landed = snapshot;
        double drift = drift(style);
        float opacity = indoorFade * s.alpha(AMBIENT);
        double scale = .42 + 1.4 * s.weatherScale;
        double wind = s.wind;
        double sway = style == Settings.Season.FIREFLIES ? 1.3 : .41;
        if (opacity <= 0) return;
        int color = switch (style) {
            case FIREFLIES -> 0xffee9e;
            case PETALS -> 0xffbed7;
            case AUTUMN -> 0xff9644;
            case SNOW -> 0xf2f9ff;
            case POLLEN -> 0xffe6a8;
            case SPARKS -> 0xff793e;
            case ASH -> 0x9295a2;
            case SPORES -> 0x87f4cb;
        };
        int rgb = s.rgb(AMBIENT, color);
        ctx.submitNodeCollector().order(8).submitCustomGeometry(
                ctx.poseStack(), RenderTypes.debugQuads(), (pose, out) -> {
                    var air = new Brush(out, pose, camera.orientation);
                    var ground = new Brush(out, pose, flat);
                    for (int i = 0; i < count; i++) {
                        Particle particle = PARTICLES[i];
                        double seed = particle.phase;
                        double speed = particle.speed;
                        Rest rest = i < landed.length ? landed[i] : null;
                        double x, y, z, t;
                        Brush brush;
                        if (rest == null) {
                            brush = air;
                            t = time * speed;
                            x = particle.offsetX(t, sway, wind * time, camera.pos.x);
                            y = particle.offsetY(t, drift, camera.pos.y);
                            z = particle.offsetZ(t, sway, camera.pos.z);
                        } else {
                            brush = ground;
                            x = rest.x - camera.pos.x;
                            y = rest.y + .006 - camera.pos.y;
                            z = rest.z - camera.pos.z;
                            t = rest.start * speed / 20;
                        }
                        double distance = Math.sqrt(x * x + y * y + z * z);
                        float fade = (float) Math.clamp(
                                Math.min(Math.min((distance - .9) * .8, 8.9 - distance), 4.99 - Math.abs(y)),
                                0, 1);
                        if (rest != null) fade *= rest.opacity(time * 20);
                        if (fade <= .01) continue;
                        float r = (float) (scale * (.038 + .043 * speed));
                        brush.place((float) x, (float) y, (float) z, fade * opacity);
                        switch (style) {
                            case FIREFLIES, POLLEN, SPORES -> {
                                float pulse = style == Settings.Season.FIREFLIES
                                        ? (float) (.65 + .35 * Math.sin(3 * t + seed))
                                        : .82f;
                                float size = style == Settings.Season.POLLEN ? r * .43f : r;
                                brush.glow(size * 2.6f, rgb, pulse * .36f);
                                brush.glow(size, rgb, pulse);
                                brush.diamond(0, size * .23f, size * .23f, 0xffffff, pulse);
                                if (style == Settings.Season.SPORES)
                                    brush.diamond(t + seed, r * .13f, r * 1.6f, rgb, .8f);
                            }
                            case PETALS, AUTUMN -> {
                                double a = t * 2.5 + seed;
                                float width = rest != null
                                        ? r * .64f
                                        : r * (float) (.21 + .53 * Math.abs(Math.cos(t * 3 + seed)));
                                brush.diamond(a, width, r, rgb, .96f);
                                brush.diamond(a + .19, width * .23f, r * .87f, 0xffeee1, .64f);
                                if (style == Settings.Season.AUTUMN)
                                    brush.diamond(a + 1.36, width * .44f, r * .71f, rgb, .91f);
                            }
                            case SNOW -> {
                                for (int k = 0; k < 3; k++)
                                    brush.diamond(seed + t + k * Math.PI / 3, r * .14f, r * .78f, rgb, .93f);
                            }
                            case ASH -> brush.diamond(t + seed, r * .54f, r * .75f, rgb, .84f);
                            case SPARKS -> {
                                brush.glow(r * 1.55f, rgb, .39f);
                                brush.diamond(
                                        -wind * .6 + .14 * Math.sin(seed + t), r * .21f, r * 1.9f, rgb, 1);
                            }
                        }
                    }
                });
    }

    private static double wrap(double x, double span) { return x - span * Math.floor(x / span + .5); }

    private static final class Brush {
        final VertexConsumer out;
        final PoseStack.Pose pose;
        final Quaternionf view;
        final Vector3f offset = new Vector3f();
        float x, y, z, fade;

        Brush(VertexConsumer out, PoseStack.Pose pose, Quaternionf view) {
            this.out = out;
            this.pose = pose;
            this.view = view;
        }
        void place(float x, float y, float z, float fade) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.fade = fade;
        }
        void point(float u, float v, int color) {
            view.transform(offset.set(u, v, 0));
            WorldVisuals.vertex(out, pose, x + offset.x, y + offset.y, z + offset.z, color);
        }
        void diamond(double a, float w, float h, int rgb, float opacity) {
            int color = WorldVisuals.color(fade * opacity, rgb);
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            point(-c * w, -s * w, color);
            point(-s * h, c * h, color);
            point(c * w, s * w, color);
            point(s * h, -c * h, color);
        }
        void glow(float r, int rgb, float opacity) {
            int core = WorldVisuals.color(fade * opacity, rgb);
            float u = r, v = 0;
            for (int i = 0; i < 4; i++) {
                point(0, 0, core);
                point(u, v, rgb);
                point(-v, u, rgb);
                point(0, 0, core);
                float next = -v;
                v = u;
                u = next;
            }
        }
    }
}
