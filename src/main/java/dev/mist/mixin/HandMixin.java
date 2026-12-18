package dev.mist.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.mist.Mist;
import dev.mist.Settings;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HandMixin {
    @Inject(method = "swingArm", at = @At("HEAD"), cancellable = true)
    private void mist$swing(float progress, PoseStack poses, int side, HumanoidArm arm, CallbackInfo callback) {
        if (!Mist.SETTINGS.enabled(Settings.Option.HAND) || progress <= 0 || progress >= 1) return;
        float winding = (float) Math.pow(Math.sin(Math.PI * progress), 1.35);
        float sweep = Mth.sin((float) Math.PI * Mth.sqrt(progress));
        float travel = (float) (Mist.SETTINGS.swingTravel / 0.6);
        float arc = (float) Math.sin(progress * Math.PI * 2) * winding;
        switch (Mist.SETTINGS.swing) {
            case PITCH_360 -> {
                float phase = progress * progress * (3 - 2 * progress);
                poses.translate(-side * 0.14f * winding * travel, 0.13f * winding * travel, -0.26f * winding * travel);
                poses.rotate(Axis.YP.rotationDegrees(-side * 360 * phase));
            }
            case BACKHAND -> {
                poses.translate(side * 0.25f * arc * travel, 0.09f * winding, -0.18f * winding);
                poses.rotate(Axis.YP.rotationDegrees(side * 70 * arc));
                poses.rotate(Axis.ZP.rotationDegrees(side * 83 * winding));
            }
            case THRUST -> {
                poses.translate(-side * 0.24f * winding, 0.09f * winding, -0.54f * winding * travel);
                poses.rotate(Axis.XP.rotationDegrees(-73 * winding));
                poses.rotate(Axis.YP.rotationDegrees(-side * 14 * winding));
            }
            case CLEAVE -> {
                poses.translate(-side * 0.24f * winding, 0.24f * arc * travel, -0.19f * winding);
                poses.rotate(Axis.ZP.rotationDegrees(side * -44 * winding));
                poses.rotate(Axis.XP.rotationDegrees(58 * arc - 54 * winding));
            }
            case CLASSIC -> {
                poses.translate(side * (-0.22f * travel * winding), -0.15f * winding, -0.19f * sweep);
                poses.rotate(Axis.YP.rotationDegrees(side * (-28 * sweep + 13 * winding)));
                poses.rotate(Axis.ZP.rotationDegrees(side * (-33 * winding + 10 * sweep)));
                poses.rotate(Axis.XP.rotationDegrees(-64 * sweep + 29 * winding));
            }
        }
        callback.cancel();
    }

    @Inject(method = "applyItemArmTransform", at = @At("TAIL"))
    private void mist$equip(PoseStack poses, HumanoidArm arm, float equipProgress, CallbackInfo callback) {
        if (!Mist.SETTINGS.enabled(Settings.Option.HAND)) return;
        int direction = arm == HumanoidArm.RIGHT ? 1 : -1;
        float bank = Mth.sin((float) Math.PI * Math.clamp(equipProgress, 0, 1));
        poses.translate(direction * 0.046f * bank, -0.03f * bank, -0.042f * bank);
        poses.rotate(Axis.ZP.rotationDegrees(direction * 12 * bank));
        poses.rotate(Axis.XP.rotationDegrees(13 * bank));
    }
}
