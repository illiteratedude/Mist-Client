package dev.mist.mixin;

import dev.mist.Clicks;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseMixin {
    @org.spongepowered.asm.mixin.injection.Redirect(method="turnPlayer",at=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void mist$turn(net.minecraft.client.player.LocalPlayer player,double x,double y) {
        if(dev.mist.FreeCamera.active()) dev.mist.FreeCamera.turn(x,y);
        else player.turn(x,y);
    }
    @Inject(method="onButton",at=@At("HEAD"))
    private void mist$count(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (action == 1) Clicks.record(button.button());
    }
}
