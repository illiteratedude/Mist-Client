package dev.mist.mixin;

import dev.mist.FreeCamera;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
abstract class CameraInputMixin extends ClientInput {
    @Inject(method="tick",at=@At("TAIL"))
    private void mist$hold(CallbackInfo ci) {
        if(FreeCamera.active()) {
            keyPresses=Input.EMPTY;
            moveVector=Vec2.ZERO;
        }
    }
}
