package dev.mist;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Brand {
    public static void draw(GuiGraphicsExtractor g, int x, int y, int tint) {
        for (int i=0; i<3; i++)
            Ui.rounded(g, x + (i == 1 ? 0 : 3), y + 3*i, 11 - i, 2, tint);
        Ui.text(g, Minecraft.getInstance().font, "Mist", x+17, y-1, tint);
    }
}
