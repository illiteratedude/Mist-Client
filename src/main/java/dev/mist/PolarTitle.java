package dev.mist;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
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
    private static final Identifier VIDEO = Mist.id("polar");
    private static final int WIDTH = 640, HEIGHT = 360;
    private static PolarTitle current;
    private static boolean failed;
    private final ArrayList<ByteBuffer> frames = new ArrayList<>();
    private final byte[] pixels = new byte[WIDTH * HEIGHT * 4];
    private DynamicTexture texture;
    private CompletableFuture<Void> decoding;
    private long nextFrame;
    private int index;

    public static boolean enabled() {
        return !failed && !Mist.suspended && Mist.SETTINGS.polarTitle;
    }

    public static void tick(Minecraft client) {
        if (current != null && (!enabled() || !(client.gui.screen() instanceof TitleScreen))) {
            if (current.texture != null)
                client.getTextureManager().release(VIDEO);
            current = null;
        }
    }

    // Only the bundled, concatenated JPEG frames produced by tools/Polar.java.
    private void readFrames() throws IOException {
        try (var stream = PolarTitle.class.getResourceAsStream("polar.mjpg")) {
            if (stream == null)
                throw new IOException("Missing polar.mjpg");
            byte[] data = stream.readAllBytes();
            var buffer = ByteBuffer.wrap(data);
            int start = 0;
            for (int i = 1; i < data.length; i++) {
                if (data[i - 1] == -1 && data[i] == (byte) 0xd9) {
                    frames.add(buffer.slice(start, i + 1 - start));
                    start = i + 1;
                }
            }
            if (frames.isEmpty() || start != data.length)
                throw new IOException("Incomplete polar.mjpg");
        }
    }

    private void decode() {
        try {
            if (frames.isEmpty())
                readFrames();
            var frame = frames.get(index);
            var input = new ByteArrayInputStream(frame.array(), frame.arrayOffset(), frame.remaining());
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
            index = (index + 1) % frames.size();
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
            decoding.join();
            decoding = null;
            if (texture == null) {
                texture = new DynamicTexture("Mist polar", WIDTH, HEIGHT, false);
                Minecraft.getInstance().getTextureManager().register(VIDEO, texture);
            }
            texture.getPixels().getPixelBytes().put(pixels);
            texture.upload();
        }
        if (decoding == null && now >= nextFrame) {
            nextFrame = Math.max(now + 31_250_000L, nextFrame + 62_500_000L);
            decoding = CompletableFuture.runAsync(this::decode);
        }
        int w = g.guiWidth(), h = g.guiHeight();
        if (texture == null) {
            g.fill(0, 0, w, h, 0xff15263c);
            return;
        }
        int wide = Math.max(w, (h * 16 + 8) / 9), tall = Math.max(h, (w * 9 + 15) / 16);
        g.blit(RenderPipelines.GUI_TEXTURED, VIDEO, (w - wide) / 2, (h - tall) / 2, 0f, 0f, wide, tall, wide,
            tall);
    }

    public static void logo(GuiGraphicsExtractor g, int width, float alpha) {
        int size = Math.min(132, g.guiHeight() / 2);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, Mist.id("minimal/wordmark"), (width - size) / 2,
            Math.max(10, g.guiHeight() / 4 + 13 - size / 4), size, size / 4,
            Math.round(alpha * 255) << 24 | 0xffffff);
    }
}
