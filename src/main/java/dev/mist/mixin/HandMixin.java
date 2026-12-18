package dev.mist.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.mist.Mist;
import dev.mist.Settings;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HandMixin {
    @Inject(method = "applyItemArmTransform", at = @At("HEAD"))
    private void mist$anchorGrip(PoseStack pose, HumanoidArm arm, float equip, CallbackInfo ci) {
        double fov = dev.mist.Zoom.handFov();
        if (fov <= 70) return;
        // Hold the grip near the lower edge when widening the hand projection.
        double shift = Math.tan(Math.toRadians(fov * .5)) - Math.tan(Math.toRadians(35));
        pose.translate((arm == HumanoidArm.RIGHT ? .22 : -.22) * shift, -.46 * shift, 0);
    }

    @Unique
    private static float mist$ease(float t) {
        t = Math.clamp(t, 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    @Inject(method = "swingArm", at = @At("HEAD"), cancellable = true)
    private void mist$swing(float t, PoseStack poses, int side, HumanoidArm arm, CallbackInfo callback) {
        var settings = Mist.SETTINGS;
        if (!settings.enabled(Settings.Option.HAND) || t <= 0 || t >= 1) return;

        // Work in the equipped hand's local space. The wind-up overlaps the start of the strike.
        float lift = mist$ease(t / .24f) * (1 - mist$ease((t - .24f) / .30f));
        float strike = mist$ease((t - .18f) / .36f) * (1 - mist$ease((t - .54f) / .46f));
        float reach = mist$ease(t / .48f) * (1 - mist$ease((t - .48f) / .52f));
        float travel = (float) settings.swingTravel;
        float x, y, z, yaw, pitch, roll;

        switch (settings.swing) {
            case CLASSIC -> {
                x = -.19f * lift - .48f * strike;
                y = .19f * lift + .06f * reach;
                z = -.32f * reach;
                yaw = 5 * lift + 24 * strike;
                pitch = 14 * lift - 46 * strike;
                roll = -5 * lift + 23 * strike;
            }
            case BACKHAND -> {
                x = -.53f * lift - .30f * strike;
                y = .11f * lift + .22f * strike;
                z = -.38f * reach;
                yaw = 33 * lift - 14 * strike;
                pitch = -28 * reach;
                roll = 37 * lift - 22 * strike;
            }
            case THRUST -> {
                x = -.28f * reach;
                y = .16f * reach;
                z = .08f * lift - .68f * strike;
                yaw = 14 * reach;
                pitch = -54 * reach;
                roll = -8 * reach;
            }
            case CLEAVE -> {
                x = -.34f * lift - .40f * strike;
                y = .42f * lift + .03f * strike;
                z = -.42f * strike;
                yaw = 10 * reach;
                pitch = 13 * lift - 62 * strike;
                roll = 6 * lift + 8 * strike;
            }
            case PITCH_360 -> {
                x = -.36f * reach;
                y = .24f * reach;
                z = -.43f * reach;
                yaw = -360 * mist$ease(t);
                pitch = -10 * reach;
                roll = 0;
            }
            default -> { return; }
        }

        // Pivot at the grip and mirror the motion for left-handed players.
        poses.translate(side * x * travel, y * travel - .14f, z * travel);
        poses.rotateDegrees(Axis.YP, side * yaw);
        poses.rotateDegrees(Axis.ZP, side * roll);
        poses.rotateDegrees(Axis.XP, pitch);
        poses.translate(0, .14f, 0);
        callback.cancel();
    }
}
