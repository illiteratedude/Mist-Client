package dev.mist;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

abstract class GlassScreen extends Screen {
    GlassScreen(Component title) {
        super(title);
    }

    @Override
    public final void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        if (minecraft.level == null) {
            extractPanorama(graphics, delta);
            graphics.nextStratum();
        }
        minecraft.gui.hud.extractDeferredSubtitles();
    }
}
