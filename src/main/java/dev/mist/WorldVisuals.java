package dev.mist;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static dev.mist.Settings.Option.*;

public final class WorldVisuals {
    private static final ArrayDeque<Impact> IMPACTS = new ArrayDeque<>();
    private static final ArrayDeque<TrailPoint> TRAIL_HISTORY = new ArrayDeque<>();
    private static List<TrailPoint> trailPoints = List.of();
    private static List<Surface> heldLight = List.of();
    private static ClientLevel level;
    private static int targetId = -1;
    private static long targetTime;
    private static int targetHits;
    private static final Frame EMPTY=new Frame(List.of(),List.of());
    private static Frame frame=EMPTY;
    private static List<Impact> impactSnapshot=List.of();
    private static boolean impactDirty;

    static void install() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, register, context) -> {
            if (renderer instanceof AvatarRenderer<?> avatar) register.register(new AvatarEffects(avatar));
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            var activeLevel = Mist.suspended ? null : client.level;
            if (level != activeLevel) {
                level = activeLevel;
                TerrainFx.reset();
                Rain.reset();
                Experience.reset();
                Feedback.reset();
                IMPACTS.clear();
                impactDirty=true;
                targetId = -1;
                TRAIL_HISTORY.clear();
                trailPoints = List.of();
                heldLight = List.of();
            }
            if (level == null || client.player == null) return;
            long time = level.getGameTime();
            Feedback.tick(time);
            trackTrail(client);
            trailPoints=List.copyOf(TRAIL_HISTORY);
            TerrainFx.tick(client, time);
            Experience.tick(client,time);
            Rain.tick(client,time);
            LaunchPreview.update(client);
            Ambience.tick(client);
            while (!IMPACTS.isEmpty() && time - IMPACTS.getFirst().time >= impactTicks()) { IMPACTS.removeFirst(); impactDirty=true; }
            if (!enabled(LIGHT)) {
                heldLight = List.of();
            } else if (time % 4 == 0) {
                var player = client.player;
                var main = player.getMainHandItem().getItem();
                var off = player.getOffhandItem().getItem();
                int blockLight = Math.max(emission(main), emission(off));
                heldLight = blockLight > 0
                        ? surfaces(level, player.position().add(0, 0.85, 0), 2.8, blockLight / 15f)
                        : List.of();
            }
        });
        LevelExtractionEvents.END_EXTRACTION.register(context -> {
            if (context.level()!=level) { frame=EMPTY; trailPoints=List.of(); return; }
            if (impactDirty) {
                impactSnapshot=List.copyOf(IMPACTS);
                impactDirty=false;
            }
            if (frame.impacts!=impactSnapshot || frame.held!=heldLight)
                frame=new Frame(impactSnapshot,heldLight);
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            if(Mist.suspended) return;
            var cameraState = context.levelState().cameraRenderState;
            if (cameraState.entityRenderState.doesMobEffectBlockSky
                    || (cameraState.fogType != FogType.NONE && cameraState.fogType != FogType.ATMOSPHERIC)) return;
            NightSky.render(context);
            Ambience.render(context);
            TerrainFx.render(context);
            Experience.render(context);
            Rain.render(context);
            LaunchPreview.render(context);
            Feedback.render(context);
            Vec3 camera = cameraState.pos;
            if (enabled(TRAIL)) renderTrail(context, camera);
            Frame snapshot = frame;
            PoseStack poses = context.poseStack();
            if (enabled(LIGHT) && !snapshot.held.isEmpty()) {
                poses.pushPose();
                poses.translate(-camera.x, -camera.y, -camera.z);
                int heldColor = Mist.SETTINGS.themeEffects ? Mist.SETTINGS.accent() & 0xffffff : 0xe7e7e9;
                light(context.submitNodeCollector(), poses, snapshot.held, 0.8f * Mist.SETTINGS.alpha(LIGHT), Mist.SETTINGS.rgb(LIGHT, heldColor));
                poses.popPose();
            }
            for (Impact impact : snapshot.impacts) {
                if (!visibleAtDistance(camera.distanceToSqr(impact.position))) continue;
                float age = (float) Math.clamp((context.levelState().gameTime + (double)context.levelState().worldPartialTicks - impact.time) / impactTicks(), 0, 1);
                float fade = 1 - age;
                poses.pushPose();
                poses.translate(impact.position.x - camera.x, impact.position.y - camera.y, impact.position.z - camera.z);
                renderImpact(context.submitNodeCollector(), poses, impact, age, fade);
                poses.popPose();
                if (enabled(LIGHT) && !impact.surfaces.isEmpty()) {
                    poses.pushPose();
                    poses.translate(-camera.x, -camera.y, -camera.z);
                    light(context.submitNodeCollector(), poses, impact.surfaces, fade * fade * Mist.SETTINGS.alpha(LIGHT), Mist.SETTINGS.rgb(LIGHT, impact.primary));
                    poses.popPose();
                }
            }
        });
    }

    private static int emission(net.minecraft.world.item.Item item) {
        return item instanceof BlockItem block ? block.getBlock().defaultBlockState().getLightEmission() : 0;
    }

    public static void impact(LivingEntity victim, boolean critical) {
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null || client.level != level || victim.isInvisible()
                || victim.isSpectator() || victim.distanceToSqr(client.player) > 100
                || !client.player.hasLineOfSight(victim)) return;
        if (critical && !enabled(CRITICAL)) return;
        long time = level.getGameTime();
        if (!critical) {
            if (enabled(TARGET)||enabled(STREAK)||enabled(BURST)||enabled(HALO)||enabled(FINISH)) focus(victim);
            if (!enabled(HIT)&&!enabled(RING)&&!enabled(SLASH)&&!enabled(MARKER)&&!enabled(LIGHT)) return;
        }
        Vec3 center = victim.position().add(0, victim.getBbHeight() * 0.55, 0);
        float yaw = (float) Math.atan2(client.player.getZ() - victim.getZ(), client.player.getX() - victim.getX());
        Random random = new Random(time * 31 + victim.getId() * 17L + (critical ? 1 : 0));
        List<Vec3> sparks = new ArrayList<>();
        Settings settings = Mist.SETTINGS;
        Settings.HitStyle style = settings.hitStyle;
        if (style == Settings.HitStyle.MIXED) {
            var styles = Settings.HitStyle.values();
            style = styles[random.nextInt(1, styles.length)];
        }
        int primary = settings.themeEffects ? style.primary : 0xf2f2f4;
        int accent = settings.color(Settings.Palette.IMPACT, 0xb9bec5);
        int count = 4 + (int) Math.round((critical ? 18 : 12) * settings.intensity);
        if (critical || enabled(HIT)) {
            for (int i = 0; i < count; i++) {
                Vec3 velocity = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.30,
                        random.nextDouble() - 0.5).normalize().scale(0.65 + random.nextDouble() * 1.1);
                sparks.add(velocity);
            }
        }
        var lit = !critical && enabled(LIGHT) && !settings.reducedFlash ? surfaces(level, center, 2.35, 1) : List.<Surface>of();
        if (IMPACTS.size() >= 24) IMPACTS.removeFirst();
        impactDirty=true;
        IMPACTS.addLast(new Impact(center, time, yaw, critical, style, primary, accent, sparks, lit));
    }

    public static void focus(LivingEntity victim) {
        if (Mist.suspended) return;
        Minecraft client = Minecraft.getInstance();
        if (level == null || level != client.level || client.player == null || victim == client.player
                || victim.isInvisible() || victim.isSpectator() || !client.player.hasLineOfSight(victim)
                || !visibleAtDistance(client.player.distanceToSqr(victim))) return;
        long time = level.getGameTime();
        int id = victim.getId();
        if (id == targetId && time - targetTime <= Mist.SETTINGS.targetSeconds * 20) {
            targetHits = Math.min(999, targetHits + 1);
        } else {
            targetHits = 1;
        }
        targetId = id;
        targetTime = time;
        Feedback.hit(time,targetHits,id);
    }

    private static List<Surface> surfaces(ClientLevel world, Vec3 origin, double radius, float intensity) {
        var surfaces = new ArrayList<Surface>();
        BlockPos center = BlockPos.containing(origin);
        int range = (int) Math.ceil(radius);
        for (int dx = -range; dx <= range; dx++) {
            for (int dz = -range; dz <= range; dz++) {
                double ox=center.getX()+dx+.5-origin.x, oz=center.getZ()+dz+.5-origin.z;
                if (ox*ox+oz*oz >= (radius+.7)*(radius+.7)) continue;
                for (int dy = 0; dy >= -3; dy--) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    var state = world.getBlockState(pos);
                    if (!state.isFaceSturdy(world, pos, Direction.UP)) continue;
                    if (!world.getBlockState(pos.above()).getCollisionShape(world, pos.above()).isEmpty()) break;
                    Vec3 middle = new Vec3(pos.getX() + 0.5, pos.getY() + 1.012, pos.getZ() + 0.5);
                    if (origin.distanceToSqr(middle) < (radius + 0.7) * (radius + 0.7)
                            && world.clip(new ClipContext(origin, middle, ClipContext.Block.COLLIDER,
                            ClipContext.Fluid.NONE, Minecraft.getInstance().player)).getType() == HitResult.Type.MISS) {
                        surfaces.add(new Surface(pos.getX(), (float) middle.y, pos.getZ(),
                                illumination(origin, middle.add(-0.5, 0, -0.5), radius, intensity),
                                illumination(origin, middle.add(0.5, 0, -0.5), radius, intensity),
                                illumination(origin, middle.add(0.5, 0, 0.5), radius, intensity),
                                illumination(origin, middle.add(-0.5, 0, 0.5), radius, intensity)));
                    }
                    break;
                }
            }
        }
        return List.copyOf(surfaces);
    }

    private static float illumination(Vec3 origin, Vec3 sample, double radius, float intensity) {
        double remaining = Math.max(0, 1 - sample.distanceTo(origin) / radius);
        return (float) (remaining * remaining) * intensity;
    }

    private static void light(SubmitNodeCollector collector, PoseStack poses, List<Surface> surfaces,
                              float strength, int rgb) {
        collector.order(5).submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, output) -> {
            for (Surface surface : surfaces) {
                vertex(output, pose, surface.x, surface.y, surface.z + 1, color(surface.d * strength, rgb));
                vertex(output, pose, surface.x + 1, surface.y, surface.z + 1, color(surface.c * strength, rgb));
                vertex(output, pose, surface.x + 1, surface.y, surface.z, color(surface.b * strength, rgb));
                vertex(output, pose, surface.x, surface.y, surface.z, color(surface.a * strength, rgb));
            }
        });
    }

    private static void renderImpact(SubmitNodeCollector collector, PoseStack poses,
                                     Impact impact, float age, float fade) {
        boolean ring = !impact.critical && enabled(RING);
        boolean slash = !impact.critical && enabled(SLASH);
        boolean sparks = impact.critical ? enabled(CRITICAL) : enabled(HIT);
        if (!ring && !slash && !sparks) return;
        if (sparks && (impact.style == Settings.HitStyle.SHATTER || impact.style == Settings.HitStyle.BLOSSOM
                || impact.style == Settings.HitStyle.PRISM || impact.critical)) {
            particleGlass(collector, poses, impact, age, fade);
        }
        collector.order(7).submitCustomGeometry(poses, RenderTypes.linesTranslucentNoDepthWrite(), (pose, output) -> {
            Settings settings = Mist.SETTINGS;
            float intensity = (float) settings.intensity;
            float energy = (float) settings.impactOpacity * (settings.reducedFlash ? 0.48f : 0.42f + intensity * 0.58f);
            float spread = (float) (0.50 + settings.impactSpread);
            float radius = 0.22f + spread * (0.65f + intensity * 0.53f) * (float) Math.sqrt(age);
            if (ring) {
                int base = color(fade * fade * energy * settings.alpha(RING), settings.rgb(RING, impact.primary));
                int accent = color(fade * energy * settings.alpha(RING) * 0.75f, settings.rgb(RING, impact.accent));
                int sides = switch (impact.style) {
                    case PRISM -> 6;
                    case FROST -> 12;
                    case SHATTER -> 5;
                    case STATIC -> 8;
                    default -> 36;
                };
                float tilt = impact.style == Settings.HitStyle.EMBER ? 0.24f + age * 0.7f : 0;
                arc(output, pose, 0, 0, 0, radius, age * 1.3, age * 1.3 + Math.PI * 2, sides,
                        impact.yaw, tilt, base, 1.7f + intensity);
                if (impact.style == Settings.HitStyle.PULSE || impact.style == Settings.HitStyle.PRISM
                        || impact.style == Settings.HitStyle.RIPPLE || impact.style == Settings.HitStyle.HELIX) {
                    arc(output, pose, 0, 0, 0, radius * 0.73f, -age, -age + Math.PI * 2,
                            sides, impact.yaw, 0.35f, accent, 1.4f);
                }
                if (impact.style == Settings.HitStyle.RIPPLE || impact.style == Settings.HitStyle.HELIX) {
                    arc(output, pose, 0, 0, 0, radius * 0.48f, -age * 2, -age * 2 + Math.PI * 2,
                            sides, impact.yaw + age, -0.5f, accent, 1.4f);
                }
                if (!settings.reducedFlash) {
                    arc(output, pose, 0, 0, 0, radius * 0.98f, 0, Math.PI * 2,
                            sides, impact.yaw, tilt, color(fade * energy * settings.alpha(RING) * 0.21f, settings.rgb(RING, impact.primary)), 5);
                }
            }
            if (slash && age < 0.67f) {
                float remaining = 1 - age / 0.67f;
                double from = -1.65 + age * 2.4;
                float tilt = impact.style == Settings.HitStyle.EMBER ? 1.13f : 0.78f;
                arc(output, pose, 0, -0.03f, 0, (0.69f + age) * spread, from, from + 1.92,
                        17, impact.yaw + 0.85f, tilt, color(remaining * energy * settings.alpha(SLASH), settings.rgb(SLASH, impact.primary)), 3 + intensity);
                if (impact.style != Settings.HitStyle.PULSE) {
                    arc(output, pose, 0, -0.13f, 0, (0.59f + age) * spread, from + 0.17, from + 1.73,
                            14, impact.yaw + 1.1f, -tilt * 0.69f, color(remaining * energy * settings.alpha(SLASH) * 0.65f, settings.rgb(SLASH, impact.accent)), 1.8f);
                }
            }
            if (sparks) {
                var kind = impact.critical ? CRITICAL : HIT;
                int accent = color(fade * energy * settings.alpha(kind) * 0.75f, settings.rgb(kind, impact.accent));
                for (int i = 0; i < impact.sparks.size(); i++) {
                    Vec3 direction = impact.sparks.get(i);
                    Vec3 start = particlePosition(impact, direction, age, spread, intensity);
                    int tint = i % 3 == 0 ? accent : color(fade * energy * settings.alpha(kind), settings.rgb(kind, impact.primary));
                    drawParticle(output, pose, impact, direction, start, age, fade, tint, i);
                }
            }
        });
    }

    private static Vec3 particlePosition(Impact impact, Vec3 direction, float age, float spread, float density) {
        double travel = switch (impact.style) {
            case COMET -> age * (1.7 + age * 0.54);
            case BLOSSOM -> Math.sin(age * Math.PI * 0.82) * 0.94;
            case RIPPLE -> Math.sqrt(age) * 1.31;
            default -> age * (0.83 + density * 0.49);
        };
        double lift = switch (impact.style) {
            case EMBER, COMET -> age * 0.66;
            case BLOSSOM, HELIX -> Math.sin(age * Math.PI) * 0.61;
            default -> -age * age * 0.38;
        };
        Vec3 vector = direction;
        if (impact.style == Settings.HitStyle.HELIX || impact.style == Settings.HitStyle.COMET) {
            vector = direction.yRot(age * (impact.style == Settings.HitStyle.HELIX ? 4.7f : 0.95f));
        }
        return vector.scale((0.13 + travel) * spread).add(0, lift, 0);
    }

    private static void drawParticle(VertexConsumer out, PoseStack.Pose pose, Impact impact, Vec3 direction,
                                     Vec3 point, float age, float fade, int tint, int index) {
        float size = (impact.critical ? 0.105f : 0.069f) * fade;
        Vec3 tangent = new Vec3(Math.sin(impact.yaw) * size, 0, -Math.cos(impact.yaw) * size);
        Vec3 up = new Vec3(0, size, 0);
        float lineWidth = impact.critical ? 2.7f : 1.7f;
        switch (impact.style) {
            case SHATTER, PRISM, BLOSSOM -> {
                segment(out, pose, point.add(up), point.add(tangent), tint, lineWidth);
                segment(out, pose, point.add(tangent), point.subtract(up), tint, 1.3f);
                segment(out, pose, point.subtract(up), point.subtract(tangent), tint, 1.3f);
                segment(out, pose, point.subtract(tangent), point.add(up), tint, lineWidth);
            }
            case COMET, HELIX -> {
                Vec3 middle = point.subtract(direction.scale(0.15 + 0.11 * age));
                Vec3 tail = middle.subtract(direction.scale(0.12 + 0.16 * age)).add(0, size * 0.8, 0);
                segment(out, pose, point, middle, tint, lineWidth);
                segment(out, pose, middle, tail, (tint & 0xffffff) | ((tint >>> 25) << 24), 1.4f);
            }
            case STATIC -> {
                Vec3 joint = point.add(up).add(tangent);
                Vec3 bend = joint.add(tangent).add(0, -size * 0.66, 0);
                segment(out, pose, point, joint, tint, 1.9f);
                segment(out, pose, joint, bend, tint, 1.6f);
                segment(out, pose, bend, bend.add(up), tint, 1.25f);
            }
            case RIPPLE -> arc(out, pose, (float) point.x, (float) point.y, (float) point.z, size * 1.46f,
                    index * 0.7, index * 0.7 + 4.2, 6, impact.yaw, 0.35f, tint, 1.45f);
            default -> {
                segment(out, pose, point, point.add(direction.scale(0.18 * fade + 0.020)), tint, lineWidth);
                if (impact.critical || impact.style == Settings.HitStyle.FROST) {
                    segment(out, pose, point.subtract(tangent), point.add(tangent), tint, 1.5f);
                    segment(out, pose, point.subtract(up), point.add(up), tint, 1.5f);
                }
            }
        }
    }

    private static void particleGlass(SubmitNodeCollector collector, PoseStack poses, Impact impact, float age, float fade) {
        Settings s = Mist.SETTINGS;
        if (s.reducedFlash) return;
        float spread = (float) (0.50 + s.impactSpread);
        collector.order(8).submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, out) -> {
            for (int i = 0; i < impact.sparks.size(); i++) {
                Vec3 point = particlePosition(impact, impact.sparks.get(i), age, spread, (float) s.intensity);
                float width = (0.056f + i % 3 * 0.018f) * fade;
                Vec3 tangent = new Vec3(Math.sin(impact.yaw) * width, 0, -Math.cos(impact.yaw) * width);
                Vec3 up = new Vec3(0, width * (impact.style == Settings.HitStyle.BLOSSOM ? 1.6 : 1.15), 0);
                var kind = impact.critical ? CRITICAL : HIT;
                int bright = color((float) (fade * s.impactOpacity * 0.8 * s.alpha(kind)), s.rgb(kind, impact.primary));
                int soft = color((float) (fade * s.impactOpacity * 0.38 * s.alpha(kind)), s.rgb(kind, impact.accent));
                point(out, pose, point.add(up), bright);
                point(out, pose, point.add(tangent), soft);
                point(out, pose, point.subtract(up), bright);
                point(out, pose, point.subtract(tangent), soft);
            }
        });
    }

    private static void point(VertexConsumer out, PoseStack.Pose pose, Vec3 point, int tint) {
        vertex(out, pose, (float) point.x, (float) point.y, (float) point.z, tint);
    }

    private static double impactTicks() {
        return Mist.SETTINGS.impactLifetime * 20;
    }

    private static void trackTrail(Minecraft client) {
        if (!enabled(TRAIL) || client.player.isInvisible()
                || client.player.isSpectator()) {
            TRAIL_HISTORY.clear();
            return;
        }
        long time = level.getGameTime();
        while (!TRAIL_HISTORY.isEmpty() && time - TRAIL_HISTORY.getFirst().time > Mist.SETTINGS.trailFade * 20) {
            TRAIL_HISTORY.removeFirst();
        }
        Vec3 next = client.player.position().add(0, 0.77, 0);
        if (!TRAIL_HISTORY.isEmpty()) {
            double distance = next.distanceToSqr(TRAIL_HISTORY.getLast().pos);
            if (distance > 16) TRAIL_HISTORY.clear();
            else if (distance < 0.009) return;
        }
        if (TRAIL_HISTORY.size() >= 245) TRAIL_HISTORY.removeFirst();
        TRAIL_HISTORY.addLast(new TrailPoint(next, time));
    }

    private static void renderTrail(net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext context, Vec3 camera) {
        boolean first = context.levelState().cameraRenderState.isFirstPerson;
        var points = trailPoints;
        if (points.size() < 2) return;
        var s = Mist.SETTINGS;
        int rgb = s.rgb(TRAIL, s.color(Settings.Palette.TRAIL, 0xd3d5da));
        PoseStack poses = context.poseStack();
        poses.pushPose();
        poses.translate(-camera.x, -camera.y, -camera.z);
        double time = context.levelState().gameTime + context.levelState().worldPartialTicks;
        context.submitNodeCollector().order(6).submitCustomGeometry(poses, RenderTypes.linesTranslucentNoDepthWrite(), (pose, output) -> {
            double length = 0;
            for (int i = points.size() - 1; i > 0 && length < s.trailLength; i--) {
                TrailPoint front = points.get(i);
                TrailPoint back = points.get(i - 1);
                double distance = front.pos.distanceTo(back.pos);
                double fraction = Math.min(1, (s.trailLength - length) / Math.max(distance, 0.001));
                Vec3 limit = front.pos.lerp(back.pos, fraction);
                if (first && length < s.trailGap) {
                    length += distance;
                    continue;
                }
                double ageFade = Math.clamp(1 - (time - front.time) / (20 * s.trailFade), 0, 1);
                double tailFade = Math.clamp(1 - length / s.trailLength, 0, 1);
                float fade = (float) (Math.sqrt(ageFade) * tailFade * s.trailOpacity * s.alpha(TRAIL));
                if (fade <= 0.01f) break;
                double a = front.time*.68 - time*.18;
                double b = (front.time + (back.time-front.time)*fraction)*.68 - time*.18;
                Vec3 from = front.pos;
                Vec3 to = limit;
                float line = (float) (1.25 + 4.1 * s.trailWidth);
                int tint = color(fade, rgb);
                switch (s.trailShape) {
                    case DOUBLE -> {
                        for (int sign=-1;sign<=1;sign+=2)
                            segment(output,pose,from.add(0,sign*.09,0),to.add(0,sign*.09,0),tint,line);
                    }
                    case HELIX -> {
                        for (int sign=-1;sign<=1;sign+=2) {
                            double r = .17*sign;
                            segment(output,pose,from.add(r*Math.cos(a),r*Math.sin(a),0),
                                    to.add(r*Math.cos(b),r*Math.sin(b),0),tint,line*.75f);
                        }
                    }
                    case DASHES -> segment(output,pose,from,from.lerp(to,.54),tint,line);
                    case WAVE -> {
                        Vec3 start=from.add(0,.18*Math.sin(a),0), end=to.add(0,.18*Math.sin(b),0);
                        segment(output,pose,start,end,tint,line);
                        segment(output,pose,start,end,color(.18f*fade,rgb),line*2);
                    }
                    case SPARKS -> segment(output,pose,from,from.add(.04*Math.cos(a),.12+.07*Math.sin(a),0),tint,line);
                    case STARDUST -> {
                        Vec3 star=from.add(.18*Math.sin(a),.21*Math.cos(a*1.6),.16*Math.sin(a*.7));
                        double r=.025+.035*fade;
                        segment(output,pose,star.add(-r,0,0),star.add(r,0,0),tint,line*.5f);
                        segment(output,pose,star.add(0,-r,0),star.add(0,r,0),tint,line*.5f);
                        segment(output,pose,star.add(0,0,-r),star.add(0,0,r),tint,line*.5f);
                    }
                }
                length += distance;
            }
        });
        poses.popPose();
    }

    static Target target(Minecraft client) {
        if (level == null || client.level != level || client.player == null || targetId == -1
                || level.getGameTime() - targetTime > Mist.SETTINGS.targetSeconds * 20) return null;
        if (!(level.getEntity(targetId) instanceof LivingEntity entity) || entity == client.player
                || entity.isInvisible() || entity.isSpectator() || !client.player.hasLineOfSight(entity)) return null;
        return new Target(entity, targetHits);
    }

    static Marker marker(net.minecraft.client.DeltaTracker delta) {
        if (IMPACTS.isEmpty() || level == null || Minecraft.getInstance().level != level) return null;
        Impact latest = IMPACTS.getLast();
        double age = level.getGameTime() + delta.getGameTimeDeltaPartialTick(false) - latest.time;
        if (age < 0 || age > 7) return null;
        float opacity = (float) (1 - age / 7) * (Mist.SETTINGS.reducedFlash ? 0.62f : 0.92f);
        return new Marker(latest.critical, opacity, latest.critical ? latest.accent : latest.primary);
    }

    private static void segment(VertexConsumer out, PoseStack.Pose pose, Vec3 start, Vec3 end, int tint, float width) {
        line(out, pose, (float) start.x, (float) start.y, (float) start.z,
                (float) end.x, (float) end.y, (float) end.z, tint, width);
    }

    static void arc(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, float radius,
                    double start, double end, int steps, float yaw, float tilt, int color, float width) {
        float s = (float) Math.sin(yaw);
        float c = (float) Math.cos(yaw);
        float sinTilt = (float) Math.sin(tilt);
        float cosTilt = (float) Math.cos(tilt);
        for (int i = 0; i < steps; i++) {
            double a = start + (end - start) * i / steps;
            double b = start + (end - start) * (i + 1) / steps;
            float ax = radius * (float) Math.cos(a);
            float ay = radius * (float) Math.sin(a);
            float bx = radius * (float) Math.cos(b);
            float by = radius * (float) Math.sin(b);
            line(out, pose, x + ax * s + ay * sinTilt * c, y + ay * cosTilt, z - ax * c + ay * sinTilt * s,
                    x + bx * s + by * sinTilt * c, y + by * cosTilt, z - bx * c + by * sinTilt * s, color, width);
        }
    }

    static void line(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z,
                     float bx, float by, float bz, int color, float width) {
        float dx = bx - x;
        float dy = by - y;
        float dz = bz - z;
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 0.00001f) return;
        out.addVertex(pose, x, y, z).setColor(color).setNormal(pose, dx / length, dy / length, dz / length).setLineWidth(width);
        out.addVertex(pose, bx, by, bz).setColor(color).setNormal(pose, dx / length, dy / length, dz / length).setLineWidth(width);
    }

    static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, int color) {
        out.addVertex(pose, x, y, z).setColor(color);
    }

    static int color(float opacity, int rgb) {
        return (Math.round(Math.clamp(opacity, 0, 1) * 255) << 24) | rgb;
    }

    static boolean visibleAtDistance(double distanceSquared) {
        var client = Minecraft.getInstance();
        if (client.player == null || client.player.hasEffect(MobEffects.BLINDNESS)
                || client.player.hasEffect(MobEffects.DARKNESS)) return false;
        var fog = client.gameRenderer.mainCamera().getFluidInCamera();
        if (fog != FogType.NONE && fog != FogType.ATMOSPHERIC) return false;
        double range = Math.min(32, client.options.getEffectiveRenderDistance() * 16.0 - 4.0);
        if (enabled(FOG)) range = Math.min(range, 110 - 93 * Mist.SETTINGS.fog - 2);
        return distanceSquared <= range * range;
    }

    private static boolean enabled(Settings.Option option) {
        return Mist.SETTINGS.enabled(option);
    }

    private record Surface(float x, float y, float z, float a, float b, float c, float d) {}
    private record TrailPoint(Vec3 pos, long time) {}
    record Target(LivingEntity entity, int hits) {}
    record Marker(boolean critical, float opacity, int color) {}
    private record Impact(Vec3 position, long time, float yaw, boolean critical, Settings.HitStyle style,
                          int primary, int accent, List<Vec3> sparks, List<Surface> surfaces) {}
    private record Frame(List<Impact> impacts, List<Surface> held) {}

    private WorldVisuals() {}
}
