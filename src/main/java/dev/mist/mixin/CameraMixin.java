package dev.mist.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.mist.Mist;
import dev.mist.Settings;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class CameraMixin {
    @Inject(method = "bobHurt", at = @At("HEAD"), cancellable = true)
    private void mist$steady(CameraRenderState camera, PoseStack poses, CallbackInfo callback) {
        if (Mist.SETTINGS.enabled(Settings.Option.STEADY) && Mist.privateWorld()
                && camera.entityRenderState.isPlayer && !camera.entityRenderState.isDeadOrDying) {
            mist$applySway(camera, poses);
            callback.cancel();
        }
    }

    @Inject(method = "bobHurt", at = @At("TAIL"))
    private void mist$sway(CameraRenderState camera, PoseStack poses, CallbackInfo callback) {
        mist$applySway(camera, poses);
    }

    @org.spongepowered.asm.mixin.Unique
    private void mist$applySway(CameraRenderState camera, PoseStack poses) {
        if (dev.mist.FreeCamera.active() || !camera.isFirstPerson || camera.isPanoramicMode
                || !camera.entityRenderState.isPlayer || camera.entityRenderState.isSleeping
                || camera.entityRenderState.isDeadOrDying) return;
        float strength = (float) Mist.SETTINGS.sway;
        float phase = camera.entityRenderState.backwardsInterpolatedWalkDistance * (float) Math.PI;
        float movement = Math.min(camera.entityRenderState.bob, 0.62f);
        if (Mist.SETTINGS.enabled(Settings.Option.BOB))
            poses.translate(0,(float)(Math.sin(phase*2)*movement*Mist.SETTINGS.verticalBob*.35),0);
        if (Mist.SETTINGS.enabled(Settings.Option.TILT))
            poses.rotate(Axis.ZP.rotationDegrees((float)(Mist.roll*5*Mist.SETTINGS.strafeTilt)));
        if (!Mist.SETTINGS.enabled(Settings.Option.SWAY)) return;
        poses.rotate(Axis.ZP.rotationDegrees(Mth.sin(phase) * movement * strength * 2.8f));
        poses.rotate(Axis.XP.rotationDegrees(Mth.cos(phase * 2) * movement * strength * 1.4f));
    }
}
