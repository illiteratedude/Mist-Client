package dev.mist.mixin;

import dev.mist.Mist;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
abstract class ZoomMixin {
    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void mist$zoom(float partial, CallbackInfoReturnable<Float> result) {
        double factor = dev.mist.Zoom.magnification();
        if (factor > 1)
            result.setReturnValue((float) (result.getReturnValue() / factor));
    }

    @Inject(method = "calculateHudFov", at = @At("RETURN"), cancellable = true)
    private void mist$hands(float partial, CallbackInfoReturnable<Float> result) {
        if (Mist.suspended)
            return;
        double scale = dev.mist.Zoom.handFov() / 70.0;
        double fov = result.getReturnValue() * scale;
        result.setReturnValue((float) Math.min(130, fov));
    }
}
