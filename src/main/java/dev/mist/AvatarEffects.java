package dev.mist;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static dev.mist.Settings.Option.*;

final class AvatarEffects extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final int HAT_SEGMENTS = 48;
    private static final float HAT_RADIUS = 0.405f;
    private static final float HAT_TOP = -0.79f;
    private static final float HAT_BRIM = -0.52f;

    AvatarEffects(AvatarRenderer<?> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack poses, SubmitNodeCollector collector, int light, AvatarRenderState state,
                       float yaw, float pitch) {
        if (state.isInvisible || state.isInvisibleToPlayer || state.isSpectator || state.distanceToCameraSq > 32 * 32) return;
        var player = Minecraft.getInstance().player;
        if (Minecraft.getInstance().gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) return;
        boolean self = player != null && state.id == player.getId();
        boolean hat = self && Mist.SETTINGS.enabled(HAT);
        boolean line = Mist.SETTINGS.enabled(OUTLINE);
        boolean aura = Mist.SETTINGS.enabled(AURA);
        if (!hat && !line && !aura) return;
        if (!self && (player == null || !(player.level().getEntity(state.id) instanceof net.minecraft.world.entity.player.Player other)
                || !player.hasLineOfSight(other))) return;
        var model = getParentModel();
        model.setupAnim(state);
        if (hat) {
            poses.pushPose();
            model.head.translateAndRotate(poses);
            collector.order(2).submitCustomGeometry(poses, RenderTypes.debugQuads(), AvatarEffects::hat);
            collector.order(3).submitCustomGeometry(poses, RenderTypes.linesTranslucentNoDepthWrite(), AvatarEffects::weave);
            poses.popPose();
        }
        if ((line || aura) && WorldVisuals.visibleAtDistance(state.distanceToCameraSq)) {
            for (ModelPart part : new ModelPart[]{model.head, model.body, model.leftArm, model.rightArm,
                    model.leftLeg, model.rightLeg}) {
                if (!part.visible) continue;
                part.visit(poses, (local, path, index, cube) -> {
                    if (!path.isEmpty()) return;
                    poses.pushPose();
                    poses.last().set(local);
                    Vector3f camera = new Matrix4f(local.pose()).invertAffine().getTranslation(new Vector3f());
                    collector.order(4).submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, out) -> {
                        Settings settings = Mist.SETTINGS;
                        int original = settings.color(Settings.Palette.AURA, settings.aura.color());
                        int tint = settings.rgb(AURA, original);
                        float thickness = (float) (0.62 + settings.auraWidth * 0.89);
                        if (aura) {
                            float glow = (float) ((0.21 + 0.052 * Math.sin(state.ageInTicks * 0.13)) * settings.auraOpacity * settings.alpha(AURA));
                            shell(out, pose, cube, camera, 0.048f * thickness, WorldVisuals.color(glow * 0.46f, tint));
                            shell(out, pose, cube, camera, 0.030f * thickness, WorldVisuals.color(glow, tint));
                        }
                        if (line) shell(out, pose, cube, camera, 0.013f, WorldVisuals.color((float) settings.outlineOpacity * settings.alpha(OUTLINE), settings.rgb(OUTLINE, original)));
                    });
                    poses.popPose();
                });
            }
        }
    }

    private static void hat(PoseStack.Pose pose, VertexConsumer out) {
        for (int i = 0; i < HAT_SEGMENTS; i++) {
            double a = angle(i);
            double b = angle(i + 1);
            float ax = HAT_RADIUS * (float) Math.cos(a);
            float az = HAT_RADIUS * (float) Math.sin(a);
            float bx = HAT_RADIUS * (float) Math.cos(b);
            float bz = HAT_RADIUS * (float) Math.sin(b);
            int straw = hatColor(i % 3 == 0 ? 0xc6ae7b : 0xdbbf86, 1);
            int edge = hatColor(i % 2 == 0 ? 0xe2c697 : 0xb39864, 1);
            WorldVisuals.vertex(out, pose, ax, HAT_BRIM, az, edge);
            WorldVisuals.vertex(out, pose, bx, HAT_BRIM, bz, edge);
            WorldVisuals.vertex(out, pose, 0, HAT_TOP, 0, straw);
            WorldVisuals.vertex(out, pose, 0, HAT_TOP, 0, straw);
            WorldVisuals.vertex(out, pose, bx, HAT_BRIM, bz, hatColor(0x997b53, 1));
            WorldVisuals.vertex(out, pose, ax, HAT_BRIM, az, hatColor(0x997b53, 1));
            WorldVisuals.vertex(out, pose, 0, HAT_BRIM + 0.04f, 0, hatColor(0x5d4834, 1));
            WorldVisuals.vertex(out, pose, 0, HAT_BRIM + 0.04f, 0, hatColor(0x5d4834, 1));
        }
    }

    private static void weave(PoseStack.Pose pose, VertexConsumer out) {
        for (int i = 0; i < HAT_SEGMENTS; i++) {
            double a = angle(i);
            double b = angle(i + 1);
            for (int band = 2; band <= 8; band++) {
                float t = band / 8f;
                float y = HAT_TOP + (HAT_BRIM - HAT_TOP) * t - 0.002f;
                float radius = HAT_RADIUS * t;
                int color = band == 8 ? hatColor(0xddbe81, 1) : hatColor(0x7a582d, 0.42f);
                WorldVisuals.line(out, pose, radius * (float) Math.cos(a), y, radius * (float) Math.sin(a),
                        radius * (float) Math.cos(b), y, radius * (float) Math.sin(b), color, band == 8 ? 1.7f : 1);
            }
        }
    }

    private static int hatColor(int straw, float opacity) {
        Settings s = Mist.SETTINGS;
        int tint = s.rgb(HAT, s.color(Settings.Palette.HAT, straw));
        opacity *= s.alpha(HAT);
        float shade = (0.21f * (straw >> 16 & 255) + 0.72f * (straw >> 8 & 255) + 0.07f * (straw & 255)) / 192f;
        return tint == straw ? WorldVisuals.color(opacity * (float) s.hatOpacity, tint)
                : Ui.glassColor(tint, Math.min(1, shade), opacity * s.hatOpacity);
    }

    private static double angle(int step) {
        return step * Math.PI * 2 / HAT_SEGMENTS;
    }

    // Draw the far-facing sides of the expanded model. The vanilla model and terrain
    // cover the interior of the shell through the regular depth test.
    static void shell(VertexConsumer out, PoseStack.Pose pose, ModelPart.Cube cube,
                              Vector3f camera, float pad, int color) {
        float x0 = cube.minX / 16 - pad;
        float x1 = cube.maxX / 16 + pad;
        float y0 = cube.minY / 16 - pad;
        float y1 = cube.maxY / 16 + pad;
        float z0 = cube.minZ / 16 - pad;
        float z1 = cube.maxZ / 16 + pad;
        if (camera.x >= x0) xFace(out, pose, x0, y0, y1, z0, z1, color);
        if (camera.x <= x1) xFace(out, pose, x1, y0, y1, z0, z1, color);
        if (camera.y >= y0) yFace(out, pose, y0, x0, x1, z0, z1, color);
        if (camera.y <= y1) yFace(out, pose, y1, x0, x1, z0, z1, color);
        if (camera.z >= z0) zFace(out, pose, z0, x0, x1, y0, y1, color);
        if (camera.z <= z1) zFace(out, pose, z1, x0, x1, y0, y1, color);
    }

    private static void xFace(VertexConsumer out, PoseStack.Pose pose, float x, float y0,
                              float y1, float z0, float z1, int color) {
        WorldVisuals.vertex(out, pose, x, y0, z0, color);
        WorldVisuals.vertex(out, pose, x, y0, z1, color);
        WorldVisuals.vertex(out, pose, x, y1, z1, color);
        WorldVisuals.vertex(out, pose, x, y1, z0, color);
    }

    private static void yFace(VertexConsumer out, PoseStack.Pose pose, float y, float x0,
                              float x1, float z0, float z1, int color) {
        WorldVisuals.vertex(out, pose, x0, y, z0, color);
        WorldVisuals.vertex(out, pose, x1, y, z0, color);
        WorldVisuals.vertex(out, pose, x1, y, z1, color);
        WorldVisuals.vertex(out, pose, x0, y, z1, color);
    }

    private static void zFace(VertexConsumer out, PoseStack.Pose pose, float z, float x0,
                              float x1, float y0, float y1, int color) {
        WorldVisuals.vertex(out, pose, x0, y0, z, color);
        WorldVisuals.vertex(out, pose, x1, y0, z, color);
        WorldVisuals.vertex(out, pose, x1, y1, z, color);
        WorldVisuals.vertex(out, pose, x0, y1, z, color);
    }
}
