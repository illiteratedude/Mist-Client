package dev.mist;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Brand {
    public static void draw(GuiGraphicsExtractor g, int x, int y, int tint) {
        Ui.Glyph.MARK.draw(g, x, y-3, 14, tint);
        Ui.text(g, Minecraft.getInstance().font, "Mist", x+17, y-1, tint);
    }
}
