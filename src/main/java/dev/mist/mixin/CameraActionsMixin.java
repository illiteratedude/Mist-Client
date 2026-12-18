package dev.mist.mixin;

import dev.mist.FreeCamera;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(Minecraft.class)
abstract class CameraActionsMixin {
    @Inject(method="startAttack",at=@At("HEAD"),cancellable=true)
    private void mist$attack(CallbackInfoReturnable<Boolean> ci) { if(FreeCamera.active()) ci.setReturnValue(false); }
    @Inject(method="continueAttack",at=@At("HEAD"),cancellable=true)
    private void mist$dig(boolean pressed,CallbackInfo ci) { if(FreeCamera.active()) ci.cancel(); }
    @Inject(method={"startUseItem","pickBlockOrEntity"},at=@At("HEAD"),cancellable=true)
    private void mist$interact(CallbackInfo ci) { if(FreeCamera.active()) ci.cancel(); }
}
