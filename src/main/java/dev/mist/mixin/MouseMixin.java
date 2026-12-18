package dev.mist.mixin;

import dev.mist.Clicks;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseMixin {
    @Unique private long mist$lastTurn;
    @Unique private double mist$pendingX, mist$pendingY;

    @org.spongepowered.asm.mixin.injection.Redirect(method = "turnPlayer",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void
    mist$turn(net.minecraft.client.player.LocalPlayer player, double x, double y) {
        double factor = dev.mist.Zoom.magnification();
        long now = System.nanoTime();
        double elapsed = (now - mist$lastTurn) * 1e-9;
        mist$lastTurn = now;
        if (elapsed > .1 || factor == 1) {
            mist$pendingX = mist$pendingY = 0;
        }
        if (factor > 1) {
            // Carry unconsumed deltas forward, preserving travel at different frame rates.
            double blend = -Math.expm1(-Math.max(.001, elapsed) / .018);
            mist$pendingX += x / factor;
            mist$pendingY += y / factor;
            x = mist$pendingX * blend;
            y = mist$pendingY * blend;
            mist$pendingX -= x;
            mist$pendingY -= y;
        }
        if (dev.mist.FreeCamera.active())
            dev.mist.FreeCamera.turn(x, y);
        else
            player.turn(x, y);
    }
    @Inject(method = "onButton", at = @At("HEAD"))
    private void mist$count(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (action == 1)
            Clicks.record(button.button());
    }
}
