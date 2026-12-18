package dev.mist.mixin;

import dev.mist.PolarTitle;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(TitleScreen.class)
abstract class TitleMixin {
    @Redirect(method = "extractRenderState",
        at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/LogoRenderer;extractRenderState(Lnet/minecraft/"
                     + "client/gui/GuiGraphicsExtractor;IF)V"))
    private void
    mist$logo(LogoRenderer logo, GuiGraphicsExtractor g, int width, float alpha) {
        if (PolarTitle.enabled())
            PolarTitle.logo(g, width, alpha);
        else
            logo.extractRenderState(g, width, alpha);
    }

    @Redirect(method = "extractRenderState",
        at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/SplashRenderer;extractRenderState(Lnet/minecraft/"
                     + "client/gui/GuiGraphicsExtractor;ILnet/minecraft/client/gui/Font;F)V"))
    private void
    mist$splash(SplashRenderer splash, GuiGraphicsExtractor g, int width, Font font, float alpha) {
        if (!PolarTitle.enabled())
            splash.extractRenderState(g, width, font, alpha);
    }
}
