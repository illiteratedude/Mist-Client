package dev.mist;

import static dev.mist.Settings.Option.*;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;

final class MistScreen extends GlassScreen {
    private enum Page {
        Appearance,
        Sky,
        Combat,
        Motion,
        Comfort,
        Terrain,
        Projectiles,
        HUD,
        Hotkeys,
        Music,
        Configs
    }

    private static final String[] PRESETS = {"#B9BDC4", "#E5484D", "#F28C36", "#EDC040", "#39BF78", "#20ADC1",
            "#4A87F3", "#9E4DEB", "#E75598"};

    private static final Settings.Option[] SKY = {SKY_DESIGN, FOG, GRADE, BLOOM, LIGHT, VIGNETTE, MOTES, RAIN};
    private static final Settings.Option[] COMBAT = {
            HIT, RING, SLASH, CRITICAL, MARKER, TARGET, BURST, HALO, STREAK, FINISH, ATTACKER};
    private static final Settings.Option[] MOTION = {HAND, SWAY, BOB,TILT,FREECAM, TRAIL, HAT, OUTLINE, AURA};
    private static final Settings.Option[] HUD = {PROFILE, COORDS, FPS, SERVER, CLOCK, PLAYTIME, FOOD_STATS, EFFECTS, ITEM,
            HOTBAR, LOGO, KEYS, CPS, ARMOR, NOW_PLAYING, XP, FURNACE};

    private String profileName = "", notice = "", deleting = "", overwrite = "";
    private List<String> profiles = List.of();
    private GlassButton previous, play, next;
    private Seek seek;
    private Page page = Page.Appearance;
    private Settings.Option detail;
    private Settings.Widget grabbed;
    private boolean layout, moving, resizing;
    private double grabX, grabY;
    private MistScreen parent;
    private Settings.Widget widget;
    private KeyMapping shortcut;
    private String heading;
    private int pointerX, pointerY;
    private final java.util.Map<String, KeyMapping> actions = new java.util.HashMap<>();
    private KeyMapping capture;
    private String query = "";

    private double selection;
    private long lastFrame;
    private final int[] tabStart = new int[Page.values().length], tabWidth = new int[Page.values().length];
    private CornerSkin skin;
    private String username;
    private int headroom;
    private int x, y, w, h, contentX, contentWidth, contentTop, contentBottom, contentHeight, scroll;
    private final List<Row> rows = new ArrayList<>();
    private final List<AbstractWidget> rowWidgets = new ArrayList<>();
    private final List<PlacedRow> visibleRows = new ArrayList<>();
    private boolean refresh;
    private long previewStart = System.nanoTime();
    MistScreen(boolean layout) {
        this();
        this.layout = layout;
    }

    MistScreen() { super(Component.literal("Mist settings")); }

    @Override
    public void added() {
        if (parent == null) UiAudio.open(minecraft.getSoundManager());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        rows.clear();
        rowWidgets.clear();
        var s = Mist.SETTINGS;
        if (parent != null) {
            w = Math.min(254, width - 8);
            h = Math.min(height - 8, 238);
            x = Math.clamp(pointerX - 18, 4, width - w - 4);
            y = Math.clamp(pointerY - 16, 4, height - h - 4);
            contentX = x + 9;
            contentWidth = w - 18;
            contentTop = y + 30;
            contentBottom = y + h - 19;
            rebuildRows();
            h = Math.min(h, contentHeight + 48);
            contentBottom = y + h - 18;
            addRenderableWidget(new GlassButton(x + w - 30, y + 6, 21, 17, "×", false, this::onClose));
            return;
        }
        username = minecraft.player == null ? minecraft.getUser().getName()
                                            : minecraft.player.getGameProfile().name();
        w = Math.clamp(s.windowWidth > 0 ? s.windowWidth : Math.max(500, (int) (width * .78)),
                Math.min(364, width - 8), width - 8);
        headroom = Math.clamp(height / 7, 29, 53);
        h = Math.clamp(s.windowHeight > 0 ? s.windowHeight : (int) (height * .71),
                Math.min(218, height - headroom - 30), height - headroom - 30);
        x = Math.clamp(s.windowX < 0 ? (width - w) / 2 : s.windowX, 4, width - w - 4);
        y = Math.clamp(s.windowY < 0 ? (height - h) / 2 : s.windowY, headroom, height - h - 30);
        visibleRows.clear();
        addRenderableWidget(new GlassButton(
                6, height - 26, 78, 20, layout ? "Done" : "Edit HUD", true, this::toggleLayout));
        if (layout) {
            addRenderableWidget(
                    new GlassButton(width - 76, height - 26, 70, 20, "Reset HUD", false, s::resetLayout));
            return;
        }
        addRenderableWidget(new GlassButton(width-88,height-26,82,20,"Unload Mist",false,()->{
            minecraft.gui.setScreen(null);
            Mist.unload();
        }));
        if (skin == null) skin = new CornerSkin(minecraft);
        contentX = x + Math.min(w - 229, Math.max(124, (int) (w * .48)));
        contentWidth = x + w - contentX - 12;
        contentTop = y + 69;
        contentBottom = y + h - 24;
        int headerSearch = Math.min(145, w / 3);
        var search = new EditBox(font, x + w - headerSearch - 37, y + 10, headerSearch, 13,
                Component.literal("Search features"));
        search.setBordered(false);
        search.addFormatter((text, offset) -> Ui.text(text).getVisualOrderText());
        search.setHint(Ui.text("Search all"));
        search.setMaxLength(64);
        search.setValue(query);
        search.setResponder(value -> {
            query = value;
            detail = null;
            scroll = 0;
            refresh = true;
        });
        addRenderableWidget(search);
        addRenderableWidget(new GlassButton(x + w - 30, y + 6, 19, 17, "×", false, this::onClose));
        int available = w - 20, textWidth = 0;
        for (var name : TABS) textWidth += Ui.width(font, name);
        int gap = w >= 460 ? 12 : 8;
        boolean icons = available >= (gap + 12) * TABS.length + textWidth * .81;
        int pad = gap + (icons ? 12 : 0);
        float scale = Math.min(.92f, (available - pad * TABS.length) / (float) textWidth);
        float spare = (available - textWidth * scale) / TABS.length;
        float offset = 10;
        for (Page tab : Page.values()) {
            int id = tab.ordinal();
            tabStart[id] = Math.round(offset);
            offset += spare + Ui.width(font, TABS[id]) * scale;
            tabWidth[id] = Math.round(offset) - tabStart[id];
            addRenderableWidget(new GlassButton(
                    x + tabStart[id], y + 26, tabWidth[id], 17, TABS[id], tab == page, () -> open(tab))
                            .navigation(id, icons, scale));
        }
        rebuildRows();
    }

    private static final String[] TABS = {"Style", "Sky", "Combat", "Motion", "Comfort", "Terrain", "Shots",
            "HUD", "Keys", "Music", "Configs"};
    private static final Settings.Widget[] WIDGETS = Settings.Widget.values();
    private final ModuleList modules = new ModuleList();
    private final float[] switches = new float[ModuleList.ALL.length];

    boolean musicVisible() { return !layout && play != null; }

    private void small(GuiGraphicsExtractor g, String text, int px, int py, int space, int color) {
        float size = Math.min(.91f, space / (float) Math.max(1, Ui.width(font, text)));
        g.pose().pushMatrix();
        g.pose().translate(px, py + (8 - 8 * size) / 2).scale(size);
        Ui.text(g, font, text, 0, 0, color);
        g.pose().popMatrix();
    }

    private void drawModules(GuiGraphicsExtractor g, int mx, int my, double ease) {
        var s = Mist.SETTINGS;
        int accent = s.accent();
        int left = x + 10, base = y + 69;
        int cell = modules.cellWidth();
        int columns = modules.columns();
        for (var filter : ModuleList.FILTERS) {
            int px = left + filter.offset;
            boolean selected = filter == modules.filter();
            if (selected) Ui.rounded(g, px, y + 49, filter.width, 15, 0x30ffffff);
            small(g, filter.label, px + 4, y + 52, filter.width - 7, selected ? Ui.TEXT : Ui.MUTED);
        }
        for (int i = 0; i < modules.visibleCount(); i++) {
            var option = modules.get(i);
            int px = left + i % columns * cell, py = base + i / columns * 18;
            boolean hot = mx >= px && mx < px + cell && my >= py && my < py + 18;
            boolean on = s.enabled(option);
            Ui.rounded(g, px, py, cell - 3, 16, detail == option ? 0x35ffffff
                    : hot ? 0x24ffffff : on ? 0x17ffffff : 0x09ffffff);
            if (detail == option) g.fill(px, py + 4, px + 1, py + 13, accent);
            int id = option.ordinal();
            GlassButton.icon(g, ModuleList.category(option), px + 5, py + 5, on ? Ui.TEXT : 0xff91949e);
            small(g, columns == 2 ? ModuleList.shortLabel(option) : option.label, px + 16, py + 4, cell - 54,
                    on || hot ? Ui.TEXT : Ui.MUTED);
            Ui.Glyph.STAR.draw(
                    g, px + cell - 34, py + 4, 8, s.favorites.contains(option) ? 0xffffd383 : 0x65ffffff);
            switches[id] += ((on ? 1 : 0) - switches[id]) * ease;
            Ui.Glyph.PILL.draw(g, px + cell - 22, py + 4, 9, on ? accent : 0xff3d4149);
            Ui.Glyph.DOT.draw(
                    g, px + cell - 21 + Math.round(9 * switches[id]), py + 5, 7, on ? 0xff101216 : 0xffb3b7c1);
        }
        if (modules.visibleCount() == 0) small(g, "No matches", left + 3, base + 5, cell - 5, Ui.MUTED);
        int end = contentX - 13;
        small(g, modules.countLabel(), left + 3, y + h - 18, end - left - 72, Ui.MUTED);
        small(g, "‹", end - 59, y + h - 18, 8, Ui.TEXT);
        Ui.center(g, font, modules.pageLabel(), end - 31, y + h - 18, Ui.MUTED);
        small(g, "›", end - 6, y + h - 18, 8, Ui.TEXT);
    }

    private boolean libraryClick(MouseButtonEvent e) {
        if (layout || e.x() < x + 10 || e.x() >= contentX - 11 || e.y() < y + 48 || e.y() >= y + h)
            return false;
        int dx = (int) e.x() - x - 10, dy = (int) e.y() - y;
        if (dy < 65) return modules.selectFilter(dx);
        if (dy >= h - 24) {
            int offset = contentX - 13 - (int) e.x();
            if (offset < 14)
                modules.scroll(1);
            else if (offset >= 47 && offset <= 65)
                modules.scroll(-1);
            return true;
        }
        int cell = modules.cellWidth();
        if (dy < 69 || dx >= modules.columns() * cell) return false;
        int i = (dy - 69) / 18 * modules.columns() + dx / cell;
        if (i >= modules.visibleCount()) return false;
        var option = modules.get(i);
        var s = Mist.SETTINGS;
        if (e.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            popup(option, null, option.label, MistKeys.forFeature(option), e);
            return true;
        }
        if (e.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        if (dx % cell >= cell - 23)
            s.toggle(option);
        else if (dx % cell >= cell - 36) {
            if (!s.favorites.remove(option)) s.favorites.add(option);
        } else {
            detail = option;
            scroll = 0;
        }
        UiAudio.click(minecraft.getSoundManager());
        rebuildRows();
        return true;
    }

    private void toggleLayout() {
        capture = null;
        layout = !layout;
        clearWidgets();
        init();
    }

    private void open(Page tab) {
        detail = null;
        page = tab;
        deleting = "";
        if (tab == Page.Configs) refreshProfiles();
        query = "";
        scroll = 0;
        capture = null;
        clearWidgets();
        init();
    }

    private void rebuildRows() {
        rows.clear();
        Settings s = Mist.SETTINGS;
        actions.clear();
        if (parent == null) modules.update(query, contentX - x, h);
        if (parent != null) {
            bindButtonRow("Shortcut", shortcut);
            if (detail != null) details(s, detail);
            if (widget != null) command("Position", "Reset", () -> s.resetWidget(widget));
        } else if (detail != null) {
            details(s, detail);
            bindButtonRow("Shortcut", MistKeys.forFeature(detail));
        } else if (!query.isBlank()) {
            String[] words = query.toLowerCase(Locale.ROOT).strip().split("\\s+");
            var unique = new java.util.HashSet<String>();
            for (Page tab : Page.values()) {
                int start = rows.size();
                populate(tab, s);
                rows.subList(start, rows.size())
                        .removeIf(row
                                -> !SettingsSearch.matches(tab.name(), row.name, words)
                                        || !unique.add(row.name));
            }
        } else
            populate(page, s);
        contentHeight = rows.stream().mapToInt(row -> row.height + 4).sum();
        layoutRows(scroll);
    }

    private void layoutRows(int offset) {
        for (var widget : rowWidgets) removeWidget(widget);
        rowWidgets.clear();
        visibleRows.clear();
        previous = play = next = null;
        seek = null;
        scroll = Math.clamp(offset, 0, maxScroll());
        int top = contentTop - scroll;
        for (Row row : rows) {
            if (top >= contentBottom) break;
            if (top >= contentTop && top + row.height <= contentBottom) {
                int first = rowWidgets.size();
                row.controls.add(contentX + 6, top, contentWidth - 12);
                int labelEnd = contentWidth - 7;
                for (int i = first; i < rowWidgets.size(); i++) {
                    var control = rowWidgets.get(i);
                    if (control.getY() < top + 16)
                        labelEnd = Math.min(labelEnd, control.getX() - contentX - 3);
                }
                visibleRows.add(new PlacedRow(row, top, labelEnd));
            }
            top += row.height + 4;
        }
    }

    private void populate(Page tab, Settings s) {
        switch (tab) {
            case Configs -> configs();
            case Music -> {
                transport();
                features(NOW_PLAYING);
                music(s);
            }
            case Appearance -> appearance(s);
            case Sky -> sky(s);
            case Combat -> combat(s);
            case Motion -> motion(s);
            case Comfort -> {
                features(PHYSICS, AMBIENT, MOUSE, INVENTORY_TOOLS);
                ambience(s);
                features(BLUR);
                slider("Motion blur strength", () -> s.blurStrength, v -> s.blurStrength = v);
                slider("Item tumble speed", () -> s.tumble, v -> s.tumble = v);
                bind("Private world zoom key", MistKeys.zoom);
                features(LOW_FIRE, STEADY, ZOOM);
                slider("Fire reduction", () -> s.fireDrop, v -> s.fireDrop = v);
                range("Zoom factor", 1.25, 4, () -> s.zoomPower, v -> s.zoomPower = v, "x");
            }
            case Terrain -> {
                choice("Terrain pulse", () -> s.pulse, () -> s.pulse = MistKeys.cycle(s.pulse));
                features(JUMP, LAND);
                range("Pulse radius", .4, 4, () -> s.pulseRadius, v -> s.pulseRadius = v, " blocks");
                range("Pulse duration", .25, 2, () -> s.pulseDuration, v -> s.pulseDuration = v, " s");
                slider("Pulse width", () -> s.pulseWidth, v -> s.pulseWidth = v);
            }
            case Projectiles -> {
                features(PROJECTILES, PREVIEW);
                range("Preview length", 4, 32, () -> s.previewLength, v -> s.previewLength = v, " blocks");
                choice("Projectile style", () -> s.flight, () -> s.flight = MistKeys.cycle(s.flight));
                toggle("Arrows and tridents", () -> s.arrows, () -> s.arrows = !s.arrows);
                toggle("Thrown projectiles", () -> s.thrown, () -> s.thrown = !s.thrown);
                range("Projectile fade", .1, 2, () -> s.flightDuration, v -> s.flightDuration = v, " s");
                slider("Projectile width", () -> s.flightWidth, v -> s.flightWidth = v);
            }
            case HUD -> hud(s);
            case Hotkeys -> {
                bind("Open Mist settings", Mist.menu);
                bind("Hold to zoom", MistKeys.zoom);
                for (var action : MistKeys.Action.values()) bind(action.label, MistKeys.forAction(action));
                features(ModuleList.ALL);
            }
        }
    }

    private void ambience(Settings s) {
        choice("Ambience style", () -> s.season, () -> s.season = MistKeys.cycle(s.season));
        slider("Ambience density", () -> s.density, v -> s.density = v);
        slider("Ambient scale", () -> s.weatherScale, v -> s.weatherScale = v);
        range("Indoor fade", .2, 4, () -> s.fadeSeconds, v -> s.fadeSeconds = v, " s");
        range("Ground hold", .5, 10, () -> s.groundHold, v -> s.groundHold = v, " s");
        range("Ground fade", .25, 4, () -> s.groundFade, v -> s.groundFade = v, " s");
        slider("Wind", () -> s.wind, v -> s.wind = v);
        toggle("Outdoors only", () -> s.outdoors, () -> s.outdoors = !s.outdoors);
    }

    private void appearance(Settings s) {
        rows.add(new Row("Accent presets", 42, true, (x, y, w) -> {
            int advance = Math.min(24, w / PRESETS.length);
            for (int i = 0; i < PRESETS.length; i++) {
                String hex = PRESETS[i];
                int tint = 0xff000000 | Integer.parseInt(hex.substring(1), 16);
                add(new GlassButton(x + i * advance, y + 18, advance - 3, 19, hex, false, tint, () -> {
                    s.setAccent(hex);
                    rebuildRows();
                }));
            }
        }));

        rows.add(new Row("Custom HEX color", 26, true, (x, y, w) -> {
            var hex =
                    new EditBox(font, x + Math.max(0, w - 105), y + 8, 100, 15, Ui.text("Custom HEX color"));
            hex.addFormatter((text, offset) -> Ui.text(text).getVisualOrderText());
            hex.setMaxLength(7);
            hex.setBordered(false);
            hex.setHint(Ui.text("#RRGGBB"));
            hex.setValue(s.accent);
            hex.setResponder(value -> hex.setTextColor(s.setAccent(value) ? Ui.TEXT : 0xffff8989));
            add(hex);
        }));
        choice("Typeface", () -> s.typeface, () -> {
            s.typeface = MistKeys.cycle(s.typeface);
            clearWidgets();
            init();
        });
        toggle("Polar title screen", () -> s.polarTitle, () -> s.polarTitle = !s.polarTitle);
        toggle("Use accent for effects", () -> s.themeEffects, () -> s.themeEffects = !s.themeEffects);
        slider("Menu animation", () -> s.animation, v -> s.animation = v);
        slider("Glass transparency", () -> 1 - s.glassOpacity, v -> s.glassOpacity = 1 - v);
        slider("Glass reflections", () -> s.glassShine, v -> s.glassShine = v);

        slider("Deep Shade", () -> s.deep, v -> s.deep = v);
        slider("Bright Shade", () -> s.bright, v -> s.bright = v);
        choice("UI sound pack", () -> s.soundPack, () -> {
            s.soundPack = MistKeys.cycle(s.soundPack);
            if (parent == null) UiAudio.open(minecraft.getSoundManager());
        });
        slider("UI sound volume", () -> s.sounds, v -> s.sounds = v);
        command("Preview interface sound", "Play", () -> UiAudio.open(minecraft.getSoundManager()));
        features(WEATHER);
    }

    private void sky(Settings s) {
        choice("Sky design", () -> s.sky, () -> s.sky = MistKeys.cycle(s.sky));
        choice("Time cycle", () -> s.skySchedule, () -> s.skySchedule = MistKeys.cycle(s.skySchedule));
        slider("Sky transparency", () -> 1 - s.skyOpacity, v -> s.skyOpacity = 1 - v);
        slider("Celestial scale", () -> s.skySize, v -> s.skySize = v);
        slider("Star density", () -> s.starCount, v -> s.starCount = v);
        slider("Sky motion speed", () -> s.skySpeed, v -> s.skySpeed = v);
        toggle("Star twinkle", () -> s.twinkle, () -> s.twinkle = !s.twinkle);
        choice("Fog tone", () -> s.atmosphere, () -> s.atmosphere = MistKeys.cycle(s.atmosphere));
        slider("Fog density", () -> s.fog, v -> s.fog = v);
        slider("Saturation", () -> s.saturation, v -> s.saturation = v);
        slider("Bloom strength", () -> s.bloom, v -> s.bloom = v);
        slider("Vignette strength", () -> s.vignette, v -> s.vignette = v);
        features(SKY);
    }

    private void combat(Settings s) {
        choice("Impact design", () -> s.hitStyle, () -> {
            s.hitStyle = MistKeys.cycle(s.hitStyle);
            previewStart = System.nanoTime();
        });
        rows.add(new Row("Impact preview", 61, false, (x, y, w) -> {}));
        choice("Kill effect style", () -> s.finale, () -> s.finale = MistKeys.cycle(s.finale));
        burst(s);
        slider("Hit marker size", () -> s.markerSize, v -> s.markerSize = v);
        slider("Particle density", () -> s.intensity, v -> s.intensity = v);
        slider("Impact transparency", () -> 1 - s.impactOpacity, v -> s.impactOpacity = 1 - v);
        slider("Impact spread", () -> s.impactSpread, v -> s.impactSpread = v);
        range("Impact lifetime", 0.25, 2.5, () -> s.impactLifetime, v -> s.impactLifetime = v, " s");
        range("Recent-target display", 0.5, 8, () -> s.targetSeconds, v -> s.targetSeconds = v, " s");
        toggle("Reduced flashes", () -> s.reducedFlash, () -> s.reducedFlash = !s.reducedFlash);
        features(COMBAT);
    }

    private void burst(Settings s) {
        slider("Screen spark density", () -> s.burstCount, v -> s.burstCount = v);
        slider("Screen burst radius", () -> s.burstSize, v -> s.burstSize = v);
        range("Screen effect duration", .2, 1.5, () -> s.burstTime, v -> s.burstTime = v, " s");
    }

    private void motion(Settings s) {
        swing(s);
        choice("Trail form", () -> s.trailShape, () -> s.trailShape = MistKeys.cycle(s.trailShape));
        range("Trail length", 2, 72, () -> s.trailLength, v -> s.trailLength = v, " blocks");
        range("Trail fade time", 0.2, 12, () -> s.trailFade, v -> s.trailFade = v, " s");
        slider("Trail transparency", () -> 1 - s.trailOpacity, v -> s.trailOpacity = 1 - v);
        range("First-person trail gap", .3, 3, () -> s.trailGap, v -> s.trailGap = v, " blocks");
        slider("Trail width", () -> s.trailWidth, v -> s.trailWidth = v);
        slider("Camera sway strength", () -> s.sway, v -> s.sway = v);
        choice("Aura tint", () -> s.aura, () -> s.aura = MistKeys.cycle(s.aura));
        slider("Aura transparency", () -> 1 - s.auraOpacity, v -> s.auraOpacity = 1 - v);
        slider("Aura width", () -> s.auraWidth, v -> s.auraWidth = v);
        slider("Outline transparency", () -> 1 - s.outlineOpacity, v -> s.outlineOpacity = 1 - v);
        slider("Hat transparency", () -> 1 - s.hatOpacity, v -> s.hatOpacity = 1 - v);
        features(MOTION);
    }

    private void hud(Settings s) {
        toggle("12-hour clock", () -> s.twelveHour, () -> s.twelveHour = !s.twelveHour);
        toggle("Layout grid", () -> s.grid, () -> s.grid = !s.grid);
        toggle("Armor durability", () -> s.armorWear, () -> s.armorWear = !s.armorWear);
        toggle("Clock seconds", () -> s.clockSeconds, () -> s.clockSeconds = !s.clockSeconds);
        command("HUD positions", "Reset layout", s::resetLayout);
        choice("Card material", () -> s.card, () -> s.card = MistKeys.cycle(s.card));
        slider("HUD transparency", () -> 1 - s.hudOpacity, v -> s.hudOpacity = 1 - v);
        features(HUD);
        music(s);
    }

    private void refreshProfiles() {
        try {
            profiles = Profiles.list();
        } catch (java.io.IOException ex) {
            notice = "Cannot read profiles";
        }
    }

    private void configs() {
        rows.add(new Row("Save config", 29, false, (x, y, w) -> {
            var input = add(new EditBox(font, x + 3, y + 9, w - 88, 15, Ui.text("Profile name")));
            input.setBordered(false);
            input.setMaxLength(32);
            input.setHint(Ui.text("New profile name"));
            input.addFormatter((text, offset) -> Ui.text(text).getVisualOrderText());
            input.setValue(profileName);
            input.setResponder(value -> {
                profileName = value;
                overwrite = "";
            });
            add(new GlassButton(
                    x + w - 82, y + 4, 82, 21, "Save", true, () -> saveProfile(profileName.strip())));
        }));
        command("Local profiles", "Refresh", () -> {
            refreshProfiles();
            rebuildRows();
        });
        for (String name : profiles) {
            rows.add(new Row(name, 25, true, (x, y, w) -> {
                add(new GlassButton(x + w - 164, y + 3, 52, 19, name.equals(deleting) ? "Confirm" : "Delete",
                        false, () -> {
                            overwrite = "";
                            if (!name.equals(deleting)) {
                                deleting = name;
                                notice = "Delete " + name + "?";
                            } else {
                                try {
                                    Profiles.delete(name);
                                    notice = "Deleted " + name;
                                    refreshProfiles();
                                } catch (java.io.IOException ex) {
                                    notice = "Could not delete profile";
                                }
                                deleting = "";
                            }
                            rebuildRows();
                        }));
                add(new GlassButton(x + w - 108, y + 3, 52, 19, name.equals(overwrite) ? "Confirm" : "Update",
                        false, () -> saveProfile(name)));
                add(new GlassButton(x + w - 54, y + 3, 54, 19, "Load", true, () -> {
                    try {
                        Profiles.load(name);
                        notice = "Loaded " + name;
                        overwrite = "";
                        open(Page.Configs);
                    } catch (java.io.IOException | RuntimeException ex) {
                        notice = "Could not load profile";
                    }
                }));
            }));
        }
    }

    private void saveProfile(String name) {
        deleting = "";
        try {
            refreshProfiles();
            if (profiles.contains(name) && !name.equals(overwrite)) {
                overwrite = name;
                notice = "Confirm update to " + name;
            } else {
                Profiles.save(name);
                overwrite = profileName = "";
                notice = "Saved " + name;
                refreshProfiles();
            }
        } catch (java.io.IOException ex) {
            notice = "Use letters, numbers, spaces, - or _";
        }
        rebuildRows();
    }

    private void transport() {
        rows.add(new Row("Playback", 52, false, (x, y, w) -> {
            int third = (w - 8) / 3;
            previous = add(new GlassButton(x, y + 26, third, 21, "Previous", false,
                    () -> NowPlaying.control(NowPlaying.Control.Previous, 0)));
            play = add(new GlassButton(x + third + 4, y + 26, third, 21, "Play", true,
                    () -> NowPlaying.control(NowPlaying.Control.PlayPause, 0)));
            next = add(new GlassButton(x + 2 * third + 8, y + 26, third, 21, "Next", false,
                    () -> NowPlaying.control(NowPlaying.Control.Next, 0)));
            updateTransport();
        }));
        rows.add(new Row("Seek position", 26, false, (x, y, w) -> seek = add(new Seek(x + 3, y + 2, w - 6))));
    }

    private void updateTransport() {
        if (previous == null) return;
        previous.active = NowPlaying.available(NowPlaying.Control.Previous);
        next.active = NowPlaying.available(NowPlaying.Control.Next);
        play.active = NowPlaying.available(NowPlaying.Control.PlayPause);
        var track = NowPlaying.track();
        play.setMessage(Ui.text(track != null && track.playing() ? "Pause" : "Play"));
    }

    private void music(Settings s) {
        toggle("Show paused music", () -> s.musicPaused, () -> s.musicPaused = !s.musicPaused);
        toggle("Show track artist", () -> s.musicArtist, () -> s.musicArtist = !s.musicArtist);
    }

    private void swing(Settings s) {
        choice("Swing style", () -> s.swing, () -> s.swing = MistKeys.cycle(s.swing));
        slider("Swing travel", () -> s.swingTravel, v -> s.swingTravel = v);
    }

    private void details(Settings s, Settings.Option option) {
        toggle("Enabled", () -> s.enabled(option), () -> s.toggle(option));
        if (option == SKY_DESIGN) {
            choice("Sky design", () -> s.sky, () -> s.sky = MistKeys.cycle(s.sky));
            choice("Time cycle", () -> s.skySchedule, () -> s.skySchedule = MistKeys.cycle(s.skySchedule));
        }
        if (widget == Settings.Widget.INFO) {
            for (var field : new Settings.Option[] {FPS, SERVER, CLOCK}) {
                command(field.label, "Edit", () -> {
                    detail = field;
                    heading = field.label;
                    shortcut = MistKeys.forFeature(field);
                    scroll = 0;
                    rebuildRows();
                });
            }
        }
        if (option == AMBIENT) ambience(s);
        if (option==RAIN) {
            slider("Rain density",()->s.rainDensity,v->s.rainDensity=v);
            range("Puddle lifetime",20,600,()->s.puddleSeconds,v->s.puddleSeconds=v," s");
        }
        if (option == HIT) {
            choice("Impact design", () -> s.hitStyle, () -> s.hitStyle = MistKeys.cycle(s.hitStyle));
            slider("Particle density", () -> s.intensity, v -> s.intensity = v);
            slider("Impact spread", () -> s.impactSpread, v -> s.impactSpread = v);
        }
        if (option == MARKER) slider("Hit marker size", () -> s.markerSize, v -> s.markerSize = v);
        if (option == PROJECTILES) {
            choice("Projectile style", () -> s.flight, () -> s.flight = MistKeys.cycle(s.flight));
            range("Fade time", .1, 2, () -> s.flightDuration, v -> s.flightDuration = v, " s");
        }
        if (option == JUMP || option == LAND)
            choice("Terrain pulse", () -> s.pulse, () -> s.pulse = MistKeys.cycle(s.pulse));
        if (option == CLOCK) toggle("12-hour clock", () -> s.twelveHour, () -> s.twelveHour = !s.twelveHour);
        if (option == CLOCK)
            toggle("Clock seconds", () -> s.clockSeconds, () -> s.clockSeconds = !s.clockSeconds);
        if (option == ARMOR) toggle("Durability", () -> s.armorWear, () -> s.armorWear = !s.armorWear);
        if (option == NOW_PLAYING) {
            transport();
            music(s);
        }
        if (option == XP) range("Orb trail time", .5, 3, () -> s.xpDuration, v -> s.xpDuration = v, " s");
        if (option == ATTACKER)
            range("Pulse duration", .3, 2, () -> s.attackDuration, v -> s.attackDuration = v, " s");
        if (option == FURNACE)
            toggle("Estimate stack time", () -> s.stackEstimate, () -> s.stackEstimate = !s.stackEstimate);
        if (option == BURST || option == HALO) burst(s);
        if (option == FINISH)
            choice("Effect style", () -> s.finale, () -> s.finale = MistKeys.cycle(s.finale));
        if (option == PREVIEW)
            range("Preview length", 4, 32, () -> s.previewLength, v -> s.previewLength = v, " blocks");
        switch (option) {
            case MOUSE -> {
                toggle("Wheel transfer", () -> s.wheelTransfer, () -> s.wheelTransfer = !s.wheelTransfer);
                toggle("Shift drag", () -> s.shiftDrag, () -> s.shiftDrag = !s.shiftDrag);
                toggle("Right drag", () -> s.rightDrag, () -> s.rightDrag = !s.rightDrag);
            }
            case WEATHER -> { }
            case STEADY, INVENTORY_TOOLS -> {
            }
            case PHYSICS -> slider("Item tumble speed", () -> s.tumble, v -> s.tumble = v);
            case LOW_FIRE -> slider("Fire reduction", () -> s.fireDrop, v -> s.fireDrop = v);
            case ZOOM -> {
                bind("Hold to zoom", MistKeys.zoom);
                range("Zoom factor", 1.25, 4, () -> s.zoomPower, v -> s.zoomPower = v, "x");
            }
            case BLUR -> slider("Motion blur strength", () -> s.blurStrength, v -> s.blurStrength = v);
            case HAND -> swing(s);
            case BOB -> slider("Bob strength",()->s.verticalBob,v->s.verticalBob=v);
            case TILT -> slider("Tilt strength",()->s.strafeTilt,v->s.strafeTilt=v);
            case FREECAM -> range("Camera speed",1,16,()->s.flySpeed,v->s.flySpeed=v," m/s");
            case SWAY -> slider("Sway strength", () -> s.sway, v -> s.sway = v);
            case GRADE -> slider("Saturation", () -> s.saturation, v -> s.saturation = v);
            case BLOOM -> slider("Bloom strength", () -> s.bloom, v -> s.bloom = v);
            default -> {
                rows.add(new Row("Color", 25, true,
                        (x, y, w) -> add(new GlassButton(x + w - 75, y + 3, 75, 19, "Reset", false, () -> {
                            s.resetStyle(option);
                            rebuildRows();
                        }))));
                for (int shift : new int[] {16, 8, 0}) {
                    range(shift == 16            ? "Red"
                                    : shift == 8 ? "Green"
                                                 : "Blue",
                            0, 255,
                            ()
                                    -> s.rgb(option, s.accent()) >> shift & 255,
                            v -> s.channel(option, shift, (int) Math.round(v)), "rgb");
                }
                slider("Transparency", () -> 1 - s.alpha(option), v -> s.opacity(option, 1 - v));
                if (option == TARGET)
                    range("Display time", .5, 8, () -> s.targetSeconds, v -> s.targetSeconds = v, " s");
                if (option == TRAIL) {
                    range("Length", 2, 72, () -> s.trailLength, v -> s.trailLength = v, " blocks");
                    range("Fade time", .2, 12, () -> s.trailFade, v -> s.trailFade = v, " s");
                    slider("Width", () -> s.trailWidth, v -> s.trailWidth = v);
                }
            }
        }
    }

    private void features(Settings.Option... options) {
        for (var option : options)
            toggle(option.label, () -> Mist.SETTINGS.enabled(option), () -> Mist.SETTINGS.toggle(option));
    }

    private void bind(String name, KeyMapping key) {
        if (key == null) return;
        if (parent != null) {
            bindButtonRow(name, key);
            return;
        }
        actions.put(name, key);
        rows.add(new Row(name, 25, true, (x, y, w) -> {}));
    }

    private void bindButtonRow(String name, KeyMapping key) {
        rows.add(new Row(name, 25, true, (x, y, w) -> bindButton(x + w - 101, y + 3, 101, key)));
    }

    private void bindButton(int x, int y, int w, KeyMapping key) {
        String label = capture == key ? "Press key"
                : key.isUnbound()     ? "Unassigned"
                                      : key.getTranslatedKeyMessage().getString();
        add(new GlassButton(x, y, w, 19, label, capture == key, () -> {
            capture = key;
            rebuildRows();
        }));
    }

    private void toggle(String name, java.util.function.BooleanSupplier value, Runnable change) {
        rows.add(new Row(name, 25, true,
                (x, y, w) -> add(GlassButton.toggle(x + w - 36, y + 3, 36, value.getAsBoolean(), () -> {
                    change.run();
                    if (parent == null) modules.refresh();
                }))));
    }

    private void choice(String name, java.util.function.Supplier<? extends Enum<?>> value, Runnable cycle) {
        rows.add(new Row(name, 25, true,
                (x, y, w)
                        -> add(new GlassButton(x + w - 101, y + 3, 101, 19,
                                MistKeys.label(value.get()) + "  ›", false, () -> {
                                    cycle.run();
                                    rebuildRows();
                                }))));
    }

    private void command(String name, String label, Runnable action) {
        rows.add(new Row(name, 25, true,
                (x, y, w) -> add(new GlassButton(x + w - 102, y + 3, 102, 19, label, false, action))));
    }

    private void slider(String name, DoubleSupplier value, DoubleConsumer setter) {
        range(name, 0, 1, value, setter, "%");
    }

    private void range(
            String name, double min, double max, DoubleSupplier value, DoubleConsumer setter, String suffix) {
        rows.add(new Row(name, 25, true, (x, y, w) -> {
            int half = w / 2;
            add(new SettingSlider(x + half, y + 1, w - half, name, value, setter, min, max, suffix));
        }));
    }

    private <T extends AbstractWidget> T add(T widget) {
        rowWidgets.add(widget);
        return addRenderableWidget(widget);
    }

    @Override
    public void tick() {
        if (layout) return;
        updateTransport();

        if (refresh) {
            refresh = false;
            rebuildRows();
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (capture != null) {
            if (event.key() == InputConstants.KEY_ESCAPE)
                finishCapture(null);
            else if (event.key() == InputConstants.KEY_DELETE || event.key() == InputConstants.KEY_BACKSPACE)
                finishCapture(InputConstants.UNKNOWN);
            else
                finishCapture(InputConstants.getKey(event));
            return true;
        }
        if (layout && event.key() == InputConstants.KEY_ESCAPE) {
            toggleLayout();
            return true;
        }
        if (Mist.menu != null && Mist.menu.matches(event)) {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    private void popup(Settings.Option option, Settings.Widget widget, String name, KeyMapping key,
            MouseButtonEvent event) {
        var child = new MistScreen();
        child.parent = this;
        child.detail = option;
        child.widget = widget;
        child.heading = name;
        child.shortcut = key;
        child.pointerX = (int) event.x();
        child.pointerY = (int) event.y();
        setFocused(null);
        minecraft.gui.setScreen(child);
    }

    @Override
    public void onClose() {
        if (parent == null)
            super.onClose();
        else {
            parent.refresh = true;
            minecraft.gui.setScreen(parent);
        }
    }

    private KeyMapping rowShortcut(String name) {
        var action = switch (name) {
            case "Sky design" -> MistKeys.Action.SKY;
            case "Time cycle" -> MistKeys.Action.TIME;
            case "Impact design" -> MistKeys.Action.IMPACT;
            case "Trail form" -> MistKeys.Action.TRAIL_FORM;
            case "Swing style" -> MistKeys.Action.SWING;
            case "Terrain pulse" -> MistKeys.Action.PULSE;
            case "Projectile style" -> MistKeys.Action.FLIGHT;
            case "Reduced flashes" -> MistKeys.Action.FLASH;
            case "UI sound pack" -> MistKeys.Action.SOUND_PACK;
            case "Use accent for effects" -> MistKeys.Action.THEME;
            case "Ambience style" -> MistKeys.Action.AMBIENCE;
            case "Kill effect style" -> MistKeys.Action.FINALE;
            default -> null;
        };
        return action == null ? actions.get(name) : MistKeys.forAction(action);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (capture != null) {
            finishCapture(InputConstants.Type.MOUSE.getOrCreate(event.button()));
            return true;
        }
        if (parent != null) {
            if (event.x() < x || event.x() > x + w || event.y() < y || event.y() > y + h) {
                onClose();
                return true;
            }
            return super.mouseClicked(event, doubleClick);
        }
        if (libraryClick(event)) return true;
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            if (!layout && event.x() >= x && event.x() <= x + w && event.y() >= y && event.y() <= y + h) {
                if (event.x() < contentX || event.x() > contentX + contentWidth) return false;
                for (var r : visibleRows) {
                    if (event.y() < r.y || event.y() >= r.y + r.row.height) continue;
                    String name = r.row.name;
                    var opt = SettingsSearch.feature(name);
                    var key = opt == null ? rowShortcut(name) : MistKeys.forFeature(opt);
                    if (key == null) return false;
                    popup(opt, null, name, key, event);
                    return true;
                }
            } else if (minecraft.player != null) {
                for (boolean active : new boolean[] {true, false})
                    for (var part : WIDGETS) {
                        var bounds = Hud.bounds(part, width, height);
                        if (active != Hud.visible(part) || !bounds.contains(event.x(), event.y())
                                || !active && covered(bounds))
                            continue;
                        if (!active && !layout) continue;
                        var opt = switch (part) {
                            case KEYS -> KEYS;
                            case CLICKS -> CPS;
                            case ARMOR -> ARMOR;
                            case MUSIC -> NOW_PLAYING;
                            case TARGET -> TARGET;
                            case INFO -> PROFILE;
                            case TIME -> PLAYTIME;
                            case COORDINATES -> COORDS;
                            case HELD_ITEM -> ITEM;

                            case EFFECTS -> EFFECTS;
                            case HOTBAR -> HOTBAR;
                        };
                        popup(opt, part, part.label, MistKeys.forFeature(opt), event);
                        return true;
                    }
            }
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            double mx = event.x(), my = event.y();
            if (my >= height - 26 && my < height - 6
                    && ((mx >= 6 && mx < 84) || (mx >= width - 88 && mx < width - 6)))
                return super.mouseClicked(event, doubleClick);
            if (!layout && mx >= x && mx < x + w && my >= y && my < y + h) {
                resizing = mx >= x + w - 20 && my >= y + h - 20;
                moving = my < y + 25 && (mx < x + w - Math.min(145, w / 3) - 53 || my < y + 5);
                if (moving || resizing) {
                    setDragging(true);
                    grabX = mx - (moving ? x : w);
                    grabY = my - (moving ? y : h);
                    return true;
                }
            } else if (minecraft.player != null) {
                for (boolean live : new boolean[] {true, false}) {
                    for (var widget : WIDGETS) {
                        var bounds = Hud.bounds(widget, width, height);
                        if (live != Hud.visible(widget) || !bounds.contains(mx, my)) continue;
                        if (!live && !layout) continue;
                        if (!live && covered(bounds)) continue;
                        grabbed = widget;
                        grabX = mx - bounds.x();
                        grabY = my - bounds.y();
                        setDragging(true);
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        var s = Mist.SETTINGS;
        int left = (int) Math.round(event.x() - grabX), top = (int) Math.round(event.y() - grabY);
        if (grabbed != null) {
            var b = Hud.bounds(grabbed, width, height);
            s.move(grabbed, (left - 5.0) / Math.max(1, width - b.w() - 10),
                    (top - 8.0) / Math.max(1, height - b.h() - 9));
            return true;
        }
        if (!moving && !resizing) return super.mouseDragged(event, dx, dy);
        s.windowX = x;
        s.windowY = y;
        if (moving) {
            s.windowX = Math.clamp(left, 4, width - w - 4);
            s.windowY = Math.clamp(top, headroom, height - h - 30);
            int shiftX = s.windowX - x, shiftY = s.windowY - y;
            if (shiftX == 0 && shiftY == 0) return true;
            x = s.windowX;
            y = s.windowY;
            contentX += shiftX;
            contentTop += shiftY;
            contentBottom += shiftY;
            for (var child : children())
                if (child instanceof net.minecraft.client.gui.components.AbstractWidget control
                        && control.getY() != height - 26)
                    control.setPosition(control.getX() + shiftX, control.getY() + shiftY);
            for (var row : visibleRows) row.y += shiftY;
            return true;
        } else {
            s.windowWidth = Math.clamp(left, Math.min(364, width - x - 4), width - x - 4);
            s.windowHeight = Math.clamp(top, Math.min(218, height - y - 30), height - y - 30);
            if (w == s.windowWidth && h == s.windowHeight) return true;
        }
        clearWidgets();
        init();
        setDragging(true);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || (!moving && !resizing && grabbed == null))
            return super.mouseReleased(event);
        mouseDragged(event, 0, 0);
        grabbed = null;
        moving = resizing = false;
        setDragging(false);
        Settings.save(Mist.SETTINGS);
        return true;
    }

    private void finishCapture(InputConstants.Key key) {
        if (key != null) {
            capture.setKey(key);
            KeyMapping.resetMapping();
            minecraft.options.save();
            UiAudio.click(minecraft.getSoundManager());
        }
        capture = null;
        rebuildRows();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (parent == null && !layout && mx >= x && mx < contentX && my >= y + 48 && my < y + h) {
            modules.scroll(-(int) Math.signum(vertical));
            return true;
        }
        if (!layout && mx >= contentX && mx <= x + w && my >= contentTop && my < contentBottom
                && maxScroll() != 0) {
            int offset = Math.clamp(scroll - (int) Math.round(vertical * 29), 0, maxScroll());
            if (offset != scroll) layoutRows(offset);
            return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    private boolean covered(Hud.Bounds b) {
        return !layout && b.x() < x + w && b.x() + b.w() > x && b.y() < y + h && b.y() + b.h() > y;
    }

    private int maxScroll() { return Math.max(0, contentHeight - contentBottom + contentTop); }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        if (parent != null) {
            parent.extractRenderState(g, -100, -100, delta);
            g.nextStratum();
            g.fill(0, 0, width, height, 0x50050910);
            Ui.glass(g, x - 2, y + 2, w + 4, h + 2, 0x78040609, 0, true);
            Ui.glass(g, x, y, w, h, 0xfb17191e, .35, true);
            Ui.text(g, font, heading, x + 12, y + 10, Ui.TEXT);
            renderRows(g, mx, my, Mist.SETTINGS, .28);
            Ui.text(g, font,
                    capture != null           ? "Press key · Del clears · Esc cancels"
                            : maxScroll() > 0 ? "Scroll for more"
                                              : "Esc to close",
                    x + 12, y + h - 14, Ui.MUTED);
            super.extractRenderState(g, mx, my, delta);
            return;
        }
        if (layout && Mist.SETTINGS.grid) {
            for (int i = 1; i < 8; i++) {
                int color = i == 4 ? 0x80ffffff : 0x24ffffff;
                g.fill(width * i / 8, 0, width * i / 8 + 1, height, color);
                g.fill(0, height * i / 8, width, height * i / 8 + 1, color);
            }
        }
        if (minecraft.player != null) {
            for (var widget : WIDGETS) {
                boolean visible = Hud.visible(widget);
                if (!layout && !visible) continue;
                var b = Hud.bounds(widget, width, height);
                boolean hot = widget == grabbed || b.contains(mx, my);
                if (!visible) {
                    Ui.glass(g, b.x(), b.y(), b.w(), b.h(), hot ? 0xb0474b53 : 0x70222730, .45, false);
                    Ui.center(g, font, widget.label, b.x() + b.w() / 2, b.y() + b.h() / 2 - 4, Ui.TEXT);
                }
                if (hot)
                    g.fill(b.x(), b.y() + b.h() - 1, b.x() + b.w(), b.y() + b.h(), Mist.SETTINGS.accent());
            }
        }
        if (layout || grabbed != null) {
            if (grabbed == null) super.extractRenderState(g, mx, my, delta);
            return;
        }
        g.nextStratum();
        Settings s = Mist.SETTINGS;
        long now = System.nanoTime();
        double ease = s.animation == 0 || lastFrame == 0
                ? 1
                : 1 - Math.exp(-(now - lastFrame) / (100000000.0 * s.animation));
        lastFrame = now;
        selection += (page.ordinal() - selection) * ease;

        skin.behind(g, x + w, y, mx, my);
        g.nextStratum();
        Ui.glass(g, x - 2, y + 3, w + 4, h + 2, 0x50020409, 0, true);
        Ui.glass(g, x, y, w, h, Ui.glassColor(0x20232b, .9, .68 + s.glassOpacity * .32), .48, true);
        Brand.draw(g, x + 13, y + 10, Ui.TEXT);
        small(g, username, x + 61, y + 10, Math.min(132, w / 3), Ui.MUTED);
        int from = (int) selection, to = Math.min(from + 1, TABS.length - 1);
        double blend = selection - from;
        int selectedX = x + 2 + tabStart[from] + (int) Math.round((tabStart[to] - tabStart[from]) * blend);
        int selectedWidth = tabWidth[from] + (int) Math.round((tabWidth[to] - tabWidth[from]) * blend) - 4;
        Ui.rounded(g, selectedX, y + 26, selectedWidth, 17, 0x2bffffff);
        Ui.rounded(g, selectedX + selectedWidth / 2 - 6, y + 42, 12, 1, s.accent());
        g.fill(x + 10, y + 44, x + w - 10, y + 45, 0x1cffffff);
        int searchWidth = Math.min(145, w / 3);
        int searchX = x + w - searchWidth - 53;
        Ui.rounded(g, searchX, y + 6, searchWidth + 20, 16, 0x9005070a);
        GlassButton.icon(g, 11, searchX + 5, y + 10, Ui.MUTED);
        skin.grip(g);
        drawModules(g, mx, my, ease);
        Ui.rounded(g, contentX - 3, y + 49, contentWidth + 6, h - 72, 0x82090b10);
        String title = detail != null ? detail.label : query.isBlank() ? page.name() : "Results";
        GlassButton.icon(g, detail == null ? page.ordinal() : ModuleList.category(detail), contentX + 7,
                y + 55, s.accent());
        Ui.text(g, font, title, contentX + 22, y + 54, Ui.TEXT);
        g.fill(contentX + 6, y + 66, contentX + contentWidth - 6, y + 67, 0x18ffffff);
        renderRows(g, mx, my, s, ease);
        for (int i = 0; i < 3; i++)
            for (int j = 0; j <= i; j++)
                g.fill(x + w - 16 + 3 * i, y + h - 10 - 3 * j, x + w - 14 + 3 * i, y + h - 8 - 3 * j,
                        Ui.MUTED);
        if(s.enabled(WEATHER)) small(g,CityWeather.label(),96,height-20,width-198,Ui.TEXT);
        if(detail==WEATHER) Ui.text(g,font,"IP lookup · ipwho.is + Open-Meteo",contentX,y+h-18,Ui.MUTED);
        else
        if (detail == null && page == Page.Configs && query.isBlank())
            Ui.text(g, font, notice.isBlank() ? "config/mist/profiles" : notice, contentX, y + h - 18,
                    Ui.MUTED);
        else if (capture == null)
            Ui.text(g, font,
                    query.isBlank() ? (page == Page.Projectiles ? "Launch preview · private worlds"
                                                      : page == Page.Comfort ? "Private world controls"
                                                                             : "RMB · More settings")
                                    : rows.size() + " results across all tabs",
                    contentX, y + h - 18, Ui.MUTED);
        if (capture != null) Ui.text(g, font, "Press key · Esc cancels", contentX, y + h - 18, Ui.TEXT);
        super.extractRenderState(g, mx, my, delta);
    }

    private void renderRows(GuiGraphicsExtractor g, int mx, int my, Settings s, double ease) {
        g.enableScissor(contentX - 1, contentTop, contentX + contentWidth + 2, contentBottom);
        for (var placed : visibleRows) {
            Row row = placed.row;
            int top = placed.y;
            boolean hover =
                    mx >= contentX && mx < contentX + contentWidth && my >= top && my < top + row.height;
            placed.heat += ((hover ? 1 : 0) - placed.heat) * ease;
            double heat = placed.heat;
            if (heat > .01)
                Ui.rounded(g, contentX, top, contentWidth, row.height, ((int) (heat * 17) << 24) | 0xffffff);
            g.fill(contentX + 8, top + row.height + 1, contentX + contentWidth - 8, top + row.height + 2,
                    0x0affffff);
            if (row.label) {
                int right = contentX + placed.labelEnd;
                if (actions.containsKey(row.name)) {
                    var key = actions.get(row.name);
                    String summary = key.isUnbound() ? "—" : key.getTranslatedKeyMessage().getString();
                    right -= Ui.width(font, summary) + 9;
                    Ui.text(g, font, summary, right + 8, top + 8, Ui.MUTED);
                }
                g.enableScissor(contentX + 6, top, Math.max(contentX + 7, right), top + row.height);
                Ui.text(g, font, row.name, contentX + 7, top + (row.height == 42 ? 6 : 8), Ui.TEXT);
                g.disableScissor();
            }
            if (row.name.equals("Playback") && !row.label) {
                var track = NowPlaying.track();
                String title = track == null ? "No desktop player" : track.title() + "  ·  " + track.artist();
                if (!NowPlaying.status().isEmpty()) title = NowPlaying.status();
                g.enableScissor(contentX + 7, top, contentX + contentWidth - 7, top + 24);
                Ui.text(g, font, title, contentX + 8, top + 8, Ui.TEXT);
                g.disableScissor();
            }
            if (row.name.equals("Color") && detail != null) {
                int rgb = s.rgb(detail, s.accent());
                Ui.glass(g, contentX + 46, top + 5, 24, 15, 0xff000000 | rgb, .5, false);
                Ui.text(g, font, String.format(Locale.ROOT, "#%06X", rgb), contentX + 76, top + 8, Ui.TEXT);
            }
            if (row.name.equals("Impact preview")) {
                g.enableScissor(contentX, top, contentX + contentWidth, top + row.height);
                preview(g, contentX + 8, top, contentWidth - 16);
                g.disableScissor();
            }
        }
        g.disableScissor();
        if (rows.isEmpty()) Ui.text(g, font, "No matching settings", contentX + 7, contentTop + 12, Ui.MUTED);
        if (maxScroll() > 0) {
            int track = contentBottom - contentTop;
            int thumb = Math.max(9, track * track / contentHeight);
            Ui.rounded(
                    g, x + w - 7, contentTop + scroll * (track - thumb) / maxScroll(), 2, thumb, 0xaaf2f4ff);
        }
    }

    private void preview(GuiGraphicsExtractor g, int x, int y, int w) {
        double age = (System.nanoTime() - previewStart) / 1_000_000_000.0 / Mist.SETTINGS.impactLifetime;
        int cx = x + w / 2;
        int cy = y + 30;
        long cycle = (long) Math.floor(age);
        age -= cycle;
        var style = Mist.SETTINGS.hitStyle;
        if (style == Settings.HitStyle.MIXED) {
            var styles = Settings.HitStyle.values();
            style = styles[1 + (int) (cycle % (styles.length - 1))];
        }
        var settings = Mist.SETTINGS;
        if (settings.enabled(BURST))
            Feedback.shards(g, cx, cy, 14 + settings.burstSize * 17, 1 - Math.pow(1 - age, 3),
                    (float) ((1 - age) * (settings.reducedFlash ? .35 : .85)), style.ordinal());
        if (!settings.enabled(HIT)) return;
        int count = 6 + (int) (Mist.SETTINGS.intensity * 34);
        int tint = Mist.SETTINGS.rgb(HIT, Mist.SETTINGS.color(Settings.Palette.IMPACT, 0xe7e9ed));
        double radius = 4 + Math.sqrt(age) * (22 + Mist.SETTINGS.impactSpread * 12);
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2 / count + age * (style.ordinal() % 3 + 0.4);
            for (int j = 0; j < 5; j++) {
                double d = radius * (1 - 0.09 * j);
                int px = cx + (int) Math.round(Math.cos(a) * d);
                int py = cy + (int) Math.round(Math.sin(a) * d * (0.50 + style.ordinal() % 4 * 0.11));
                int alpha =
                        WorldVisuals.color((float) ((1 - age) * (1 - j * 0.15) * Mist.SETTINGS.impactOpacity
                                                   * Mist.SETTINGS.alpha(HIT)),
                                tint);
                g.fill(px - 1, py, px + 2, py + 1, alpha);
            }
        }
    }

    @Override
    public void removed() {
        Settings.save(Mist.SETTINGS);
    }

    private record Row(String name, int height, boolean label, Controls controls) {}
    private static final class PlacedRow {
        final Row row;
        final int labelEnd;
        int y;
        double heat;

        PlacedRow(Row row, int y, int labelEnd) {
            this.row = row;
            this.y = y;
            this.labelEnd = labelEnd;
        }
    }

    @FunctionalInterface
    private interface Controls {
        void add(int x, int y, int width);
    }

    private final class Seek extends AbstractSliderButton {
        private boolean held;
        Seek(int x, int y, int w) { super(x, y, w, 22, Ui.text("Seek"), 0); }
        @Override
        public void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
            var song = NowPlaying.track();
            active = NowPlaying.available(NowPlaying.Control.Seek);
            if (!active) {
                Ui.center(g, font, "Seeking unavailable", getX() + width / 2, getY() + 6, Ui.MUTED);
                held = false;
                return;
            }
            if (!held && song != null) value = Math.max(0, song.progress());
            Ui.progress(g, getX() + 4, getY() + 9, width - 8, 3, value, Mist.SETTINGS.accent());
            int at = getX() + 4 + (int) Math.round((width - 8) * value);
            Ui.glass(g, at - 4, getY() + 6, 8, 9, Ui.TEXT, .6, false);
            if (isHovered || held) {
                String time =
                        NowPlaying.clock(held ? value : Math.clamp((mx - getX() - 4.0) / (width - 8), 0, 1));
                Ui.glass(g, getX() + width / 2 - 21, getY(), 42, 20, 0xff23262a, .6, false);
                Ui.center(g, font, time, getX() + width / 2, getY() + 6, Ui.TEXT);
            }
        }
        @Override
        public void onClick(MouseButtonEvent e, boolean twice) {
            held = true;
            adjust(e);
        }
        @Override
        protected void onDrag(MouseButtonEvent e, double dx, double dy) {
            adjust(e);
        }
        private void adjust(MouseButtonEvent e) {
            value = Math.clamp((e.x() - getX() - 4) / (width - 8), 0, 1);
        }
        @Override
        public void onRelease(MouseButtonEvent e) {
            if (held) {
                held = false;
                NowPlaying.control(NowPlaying.Control.Seek, value);
            }
        }
        @Override
        protected void updateMessage() {
            setMessage(Ui.text("Seek " + NowPlaying.clock(value)));
        }
        @Override
        protected void applyValue() {
            if (!held) NowPlaying.control(NowPlaying.Control.Seek, value);
        }
        @Override
        public void playDownSound(SoundManager manager) {
            UiAudio.click(manager);
        }
    }
}
