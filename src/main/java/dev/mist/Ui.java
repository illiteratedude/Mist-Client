package dev.mist;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.FontDescription;

final class Ui {
    private static final java.util.EnumMap<Settings.Typeface,FontDescription> FONTS =
            new java.util.EnumMap<>(Settings.Typeface.class);
    static {
        for (var face: Settings.Typeface.values()) if (face!=Settings.Typeface.MINECRAFT)
            FONTS.put(face,new FontDescription.Resource(Mist.id(face.name().toLowerCase(java.util.Locale.ROOT))));
    }
    private static final Identifier GLASS = Mist.id("glass/body");
    private static final Identifier RIM = Mist.id("glass/rim");
    private static final Identifier PANEL = Mist.id("glass/body_large");
    private static final Identifier PANEL_RIM = Mist.id("glass/rim_large");
    static final int TEXT = 0xfff6f4f4;
    static final int MUTED = 0xffbcb9be;

    enum Glyph {
        PLAY, PAUSE, PREV, NEXT, SORT, COLLECT, STOP, DOT, PILL, STAR, CLOSE, HEART, SHIELD, FOOD;
        final Identifier sprite=Mist.id("minimal/"+name().toLowerCase(java.util.Locale.ROOT));
        void draw(GuiGraphicsExtractor g,int x,int y,int size,int color) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED,sprite,x,y,this==PILL?size*2:size,size,color);
        }
    }

    private static Settings.Typeface cachedFace;
    private static final java.util.Map<String,Component> labels=new java.util.LinkedHashMap<>(256,.75f,true) {
        @Override protected boolean removeEldestEntry(java.util.Map.Entry<String,Component> entry) {
            return size()>256;
        }
    };

    static Component text(String text) {
        if (cachedFace!=Mist.SETTINGS.typeface) {
            labels.clear();
            cachedFace=Mist.SETTINGS.typeface;
        }
        if (text.length()>96) return makeLabel(text);
        return labels.computeIfAbsent(text,Ui::makeLabel);
    }

    private static Component makeLabel(String text) {
        var label = Component.literal(text);
        var face=FONTS.get(Mist.SETTINGS.typeface);
        if (face!=null) label.withStyle(style -> style.withFont(face));
        return label;
    }

    static int width(Font font, String text) {
        return font.width(text(text));
    }

    static void text(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
        graphics.text(font, text(text), x, y, color, false);
    }

    static void center(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
        text(graphics, font, text, x - width(font, text) / 2, y, color);
    }

    static void rounded(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0) return;
        if (h < 5 || w < 5) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        g.fill(x + 2, y, x + w - 2, y + 1, color);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, color);
        g.fill(x, y + 2, x + w, y + h - 2, color);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, color);
        g.fill(x + 2, y + h - 1, x + w - 2, y + h, color);
    }

    static void card(GuiGraphicsExtractor g, Settings.Option option, int x, int y, int w, int h) {
        Settings s = Mist.SETTINGS;
        int shade = (int) (34 - s.deep * 24);
        int color = shade * 0x010101;
        int tint = s.rgb(option, 0x34363c);
        double alpha = s.hudOpacity * s.alpha(option);
        switch (s.card) {
            case GLASS -> glass(g, x, y, w, h, glassColor(tint, 0.62, alpha), 0.51 * alpha, false);
            case SOLID -> rounded(g, x, y, w, h, glassColor(s.rgb(option, color), 1, alpha));
            case MINIMAL -> rounded(g, x, y, w, h, glassColor(tint, 0.46, alpha * 0.53));
        }
    }

    static void glass(GuiGraphicsExtractor g, int x, int y, int w, int h, int color, double shine, boolean panel) {
        if (w < 4 || h < 4) return;
        g.blitSprite(RenderPipelines.GUI_TEXTURED, panel ? PANEL : GLASS, x, y, w, h, color);
        int reflection = (int) Math.round(255 * Math.clamp(shine * Mist.SETTINGS.glassShine * (.4 + .75 * Mist.SETTINGS.bright), 0, 1));
        if (reflection > 0) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, panel ? PANEL_RIM : RIM, x, y, w, h, reflection << 24 | 0xffffff);
        }
    }

    static int glassColor(int tint, double shade, double opacity) {
        int r = (int) (((tint >> 16) & 255) * shade);
        int green = (int) (((tint >> 8) & 255) * shade);
        int b = (int) ((tint & 255) * shade);
        return (int) Math.round(255 * Math.clamp(opacity, 0, 1)) << 24 | r << 16 | green << 8 | b;
    }

    static void progress(GuiGraphicsExtractor g, int x, int y, int w, int h, double value, int color) {
        rounded(g, x, y, w, h, 0x7054575a);
        rounded(g, x, y, (int) Math.round(w * Math.clamp(value, 0, 1)), h, color);
    }

    private Ui() {}
}
