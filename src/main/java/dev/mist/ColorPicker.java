package dev.mist;

import java.awt.Color;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;

final class ColorPicker extends AbstractWidget {
    private final Settings.Option option;
    private final EditBox hex;
    private final float[] hsv = new float[3];
    private boolean hueDrag, syncing;

    ColorPicker(int x, int y, int size, Settings.Option option, EditBox hex) {
        super(x, y, size + 22, size, Ui.text("Color picker"));
        this.option = option;
        this.hex = hex;
        var s = Mist.SETTINGS;
        int rgb = option == null ? s.accent() : s.rgb(option, s.accent());
        hex.setMaxLength(7);
        hex.setBordered(false);
        hex.setResponder(value -> {
            if (syncing)
                return;
            if (!value.matches("#?[0-9a-fA-F]{6}")) {
                hex.setTextColor(0xffff8989);
                return;
            }
            int color = Integer.parseInt(value.replace("#", ""), 16);
            read(color);
            apply(color, false);
        });
        read(rgb);
        showHex(rgb);
    }

    private void read(int color) {
        Color.RGBtoHSB(color >> 16 & 255, color >> 8 & 255, color & 255, hsv);
    }

    private void showHex(int rgb) {
        syncing = true;
        hex.setValue(String.format(Locale.ROOT, "#%06X", rgb & 0xffffff));
        syncing = false;
    }

    private void apply(int rgb, boolean updateText) {
        var s = Mist.SETTINGS;
        if (option == null)
            s.accent = String.format(Locale.ROOT, "#%06X", rgb & 0xffffff);
        else
            s.tint(option, rgb);
        if (updateText)
            showHex(rgb);
        hex.setTextColor(Ui.TEXT);
    }

    @Override
    public void onClick(MouseButtonEvent e, boolean doubleClick) {
        hueDrag = e.x() >= getX() + height + 3;
        adjust(e);
    }

    @Override
    protected void onDrag(MouseButtonEvent e, double dx, double dy) {
        adjust(e);
    }

    private void adjust(MouseButtonEvent e) {
        float v = (float) Math.clamp((e.y() - getY()) / (height - 1), 0, 1);
        if (hueDrag)
            hsv[0] = v;
        else {
            hsv[1] = (float) Math.clamp((e.x() - getX()) / (height - 1), 0, 1);
            hsv[2] = 1 - v;
        }
        apply(Color.HSBtoRGB(hsv[0], hsv[1], hsv[2]), true);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        int x = getX(), y = getY(), bar = x + height + 7;
        g.fill(x, y, x + height, y + height, Color.HSBtoRGB(hsv[0], 1, 1));
        g.blitSprite(RenderPipelines.GUI_TEXTURED, Mist.id("minimal/spectrum"), x, y, height, height);
        for (int i = 0; i < 6; i++)
            g.fillGradient(bar, y + i * height / 6, bar + 10, y + (i + 1) * height / 6,
                Color.HSBtoRGB(i / 6f, 1, 1), Color.HSBtoRGB((i + 1) / 6f, 1, 1));
        int hy = y + Math.round(hsv[0] * (height - 1));
        g.fill(bar - 2, hy - 2, bar + 12, hy + 2, 0xff12151b);
        g.fill(bar - 1, hy - 1, bar + 11, hy + 1, Ui.TEXT);
        int px = x + Math.round(hsv[1] * (height - 1)), py = y + Math.round((1 - hsv[2]) * (height - 1));
        Ui.Glyph.RING.draw(g, px - 5, py - 5, 10, 0xff111318);
        Ui.Glyph.RING.draw(g, px - 4, py - 4, 8, Ui.TEXT);
        Ui.rounded(g, hex.getX(), y + 3, hex.getWidth(), 14, Color.HSBtoRGB(hsv[0], hsv[1], hsv[2]));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
