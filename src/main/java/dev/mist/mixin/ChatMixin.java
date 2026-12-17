package dev.mist.mixin;

import dev.mist.MusicWidget;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
abstract class ChatMixin {
    @Inject(method="mouseClicked",at=@At("HEAD"),cancellable=true)
    private void mist$music(MouseButtonEvent event,boolean twice,CallbackInfoReturnable<Boolean> ci) {
        if (MusicWidget.click(event)) ci.setReturnValue(true);
    }
}
