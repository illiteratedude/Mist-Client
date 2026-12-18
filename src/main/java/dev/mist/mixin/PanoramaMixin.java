package dev.mist.mixin;

import dev.mist.PolarTitle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
abstract class PanoramaMixin {
    @Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
    private void mist$background(GuiGraphicsExtractor g, float delta, CallbackInfo ci) {
        if ((Object) this instanceof TitleScreen && PolarTitle.draw(g))
            ci.cancel();
    }
}
