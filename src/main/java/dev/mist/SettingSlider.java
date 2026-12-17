package dev.mist;

import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;

final class SettingSlider extends AbstractSliderButton {
    private final String label;
    private String number;
    private final DoubleConsumer setter;
    private final double minimum;
    private final double maximum;
    private final String suffix;

    SettingSlider(int x, int y, int w, String label, DoubleSupplier source, DoubleConsumer setter, double min,
            double max, String suffix) {
        super(x, y, w, 23, Ui.text(label), (source.getAsDouble() - min) / (max - min));
        this.label = label;
        this.setter = setter;
        this.minimum = min;
        this.maximum = max;
        this.suffix = suffix;
        updateMessage();
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        var font = Minecraft.getInstance().font;
        int track = trackWidth();
        Ui.progress(g, getX(), getY() + 10, track, 2, value, Mist.SETTINGS.accent());
        int thumb = getX() + (int) Math.round(value * track);
        Ui.Glyph.DOT.draw(g, thumb - 3, getY() + 8, 7, Ui.TEXT);
        Ui.text(g, font, number, getRight() - Ui.width(font, number), getY() + 7, Ui.MUTED);
    }

    private int trackWidth() {
        int reserve = suffix.equals(" blocks") ? 61 : 40;
        return Math.max(19, width - reserve);
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        adjust(event.x());
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dx, double dy) {
        adjust(event.x());
    }

    private void adjust(double mouseX) {
        value = Math.clamp((mouseX - getX()) / trackWidth(), 0, 1);
        updateMessage();
        applyValue();
    }

    @Override
    protected void updateMessage() {
        number = switch (suffix) {
            case "rgb" -> Long.toString(Math.round(value * 255));
            case "%" -> Math.round(value * 100) + "%";
            default -> String.format(Locale.ROOT, "%.1f%s", settingValue(), suffix);
        };
        setMessage(Ui.text(label + " " + number));
    }

    private double settingValue() {
        return minimum + value * (maximum - minimum);
    }

    @Override
    protected void applyValue() {
        setter.accept(settingValue());
    }

    @Override
    public void playDownSound(SoundManager manager) {
        UiAudio.click(manager);
    }
}
