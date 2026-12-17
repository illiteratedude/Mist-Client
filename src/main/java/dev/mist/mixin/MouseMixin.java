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
    @Inject(method="onButton",at=@At("HEAD"))
    private void mist$count(long window, MouseButtonInfo button, int action, CallbackInfo ci) {
        if (action == 1) Clicks.record(button.button());
    }
}
