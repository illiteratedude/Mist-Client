package dev.mist;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

public final class PolarTitle {
    private static final Identifier LANDSCAPE = Mist.id("polar");
    private static final int WIDTH = 3840, HEIGHT = 2160;
    private static PolarTitle current;
    private static boolean failed;
    private static final Identifier AURORA = Mist.id("textures/aurora.png");
    private DynamicTexture texture;
    private CompletableFuture<byte[]> decoding = CompletableFuture.supplyAsync(PolarTitle::decode);

    public static boolean enabled() {
        return !failed && !Mist.suspended && Mist.SETTINGS.polarTitle;
    }

    public static void tick(Minecraft client) {
        if (current != null && (!enabled() || !(client.gui.screen() instanceof TitleScreen))) {
            if (current.texture != null)
                client.getTextureManager().release(LANDSCAPE);
            current = null;
        }
    }

    private static byte[] decode() {
        try (var input = PolarTitle.class.getResourceAsStream("polar.jpg")) {
            if (input == null) throw new IOException("Missing polar landscape");
            byte[] pixels = new byte[WIDTH * HEIGHT * 4];
            try (var cache = new MemoryCacheImageInputStream(input)) {
                var decoder = ImageIO.getImageReadersByFormatName("jpeg").next();
                try {
                    decoder.setInput(cache, true, true);
                    var image = decoder.read(0);
                    if (image.getWidth() != WIDTH || image.getHeight() != HEIGHT
                        || image.getType() != java.awt.image.BufferedImage.TYPE_3BYTE_BGR)
                        throw new IOException("Unexpected polar frame format");
                    var bgr = ((java.awt.image.DataBufferByte) image.getRaster().getDataBuffer()).getData();
                    for (int i = 0, j = 0; j < pixels.length; i += 3, j += 4) {
                        pixels[j] = bgr[i + 2];
                        pixels[j + 1] = bgr[i + 1];
                        pixels[j + 2] = bgr[i];
                        pixels[j + 3] = -1;
                    }
                } finally {
                    decoder.dispose();
                }
            }
            return pixels;
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    public static boolean draw(GuiGraphicsExtractor g) {
        if (!enabled())
            return false;
        if (current == null)
            current = new PolarTitle();
        try {
            current.render(g);
            return true;
        } catch (RuntimeException e) {
            failed = true;
            com.mojang.logging.LogUtils.getLogger().warn("Mist title unavailable", e);
            return false;
        }
    }

    private void render(GuiGraphicsExtractor g) {
        long now = System.nanoTime();
        if (decoding != null && decoding.isDone()) {
            byte[] pixels = decoding.join();
            decoding = null;
            if (texture == null) {
                texture = new DynamicTexture("Mist polar", WIDTH, HEIGHT, false);
                Minecraft.getInstance().getTextureManager().register(LANDSCAPE, texture);
            }
            texture.getPixels().getPixelBytes().put(pixels);
            texture.upload();
        }
        int w = g.guiWidth(), h = g.guiHeight();
        if (texture == null) {
            g.fill(0, 0, w, h, 0xff15263c);
            return;
        }
        int wide = Math.max(w, (h * 16 + 8) / 9), tall = Math.max(h, (w * 9 + 15) / 16);
        g.blit(RenderPipelines.GUI_TEXTURED, LANDSCAPE, (w - wide) / 2, (h - tall) / 2, 0f, 0f, wide, tall, wide,
            tall);
        double t = (now % 48_000_000_000L) / 48_000_000_000.0 * Math.PI * 2;
        int offset = (int) (wide * (.06 + .05 * Math.sin(t)));
        int top = (h - tall) / 2;
        g.blit(RenderPipelines.GUI_TEXTURED, AURORA, (w-wide)/2-offset, top, 0f, 0f,
                wide*9/8, tall/3, wide*9/8, tall/3);
        // Use subpixel positioning so even distant flakes move smoothly at large GUI scales.
        for (int i=0; i<210; i++) {
            float size = Math.max(.65f, (i%4+1)*h/1080f);
            float x = (float) (((i*.618033989)%1)*w + Math.sin(t*3+i)*w*.024);
            float y = (float) (((i*.41421356+t*(3+i%4)/(2*Math.PI))%1)*(h+5)-4);
            g.pose().pushMatrix();
            g.pose().translate(x,y).scale(size/4);
            Ui.Glyph.DOT.draw(g,0,0,4,0x88e9f8ff);
            g.pose().popMatrix();
        }
    }

    public static void logo(GuiGraphicsExtractor g, int width, float alpha) {
        int size = Math.min(132, g.guiHeight() / 2);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, Mist.id("minimal/wordmark"), (width - size) / 2,
            Math.max(10, g.guiHeight() / 4 + 13 - size / 4), size, size / 4,
            Math.round(alpha * 255) << 24 | 0xffffff);
    }
}
