package dev.mist.mixin;

import dev.mist.Mist;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
abstract class ZoomMixin {
    @Inject(method="calculateFov",at=@At("RETURN"),cancellable=true)
    private void mist$zoom(float partial, CallbackInfoReturnable<Float> result) {
        if (Mist.zoomHeld()) result.setReturnValue((float)(result.getReturnValue()/Mist.SETTINGS.zoomPower));
    }
}
