package dev.mist;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.EnumMap;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

public final class Settings {
    public enum Option {
        HAT("Straw hat"),
        OUTLINE("Player outline"),
        AURA("Player aura"),
        FOG("Cinematic fog"),
        GRADE("Desaturated atmosphere"),
        BLOOM("Bloom"),
        LIGHT("Dynamic impact lighting"),
        VIGNETTE("Cinematic vignette"),
        TRAIL("Movement ribbon"),
        MOTES("Sky motes"),
        SKY_DESIGN("Custom sky"),
        RAIN("Rain and puddles"),
        PLAYTIME("Playtime"),
        WEATHER("City weather (IP)"),
        HIT("Hit particles"),
        RING("Impact rings"),
        SLASH("Slash trails"),
        CRITICAL("Critical effects"),
        MARKER("Hit marker"),
        HAND("First-person animations"),
        SWAY("Camera sway"),
        BOB("Vertical bob"),
        TILT("Strafe tilt"),
        FREECAM("Freecam"),
        PROFILE("Player information"),
        COORDS("Coordinates"),
        FPS("FPS"),
        SERVER("Server"),
        CLOCK("Clock"),
        TARGET("Target card"),
        FOOD_STATS("Food stats"),
        EFFECTS("Potion timers"),
        ITEM("Held item name"),
        HOTBAR("Redesigned hotbar"),
        LOGO("Inventory logo"),
        JUMP("Jump pulse"),
        LAND("Landing pulse"),
        PROJECTILES("Projectile trails"),
        PHYSICS("Item physics"),
        LOW_FIRE("Low fire"),
        STEADY("No hurt cam"),
        ZOOM("Zoom"),
        BLUR("Motion blur"),
        KEYS("Keystrokes"),
        CPS("CPS"),
        ARMOR("Armor HUD"),
        AMBIENT("Ambient particles"),
        PREVIEW("Launch preview"),
        NOW_PLAYING("Now playing"),
        BURST("Screen sparks"),
        HALO("Hit shockwave"),
        STREAK("Hit counter"),
        FINISH("Kill effect"),
        XP("XP orb trails"),
        ATTACKER("Attacker pulse"),
        MOUSE("Mouse tweaks"),
        INVENTORY_TOOLS("Inventory tools"),
        FURNACE("Furnace timer");

        public final String label;

        Option(String label) { this.label = label; }
    }

    public double burstSize = .6, burstTime = .57, burstCount = .65, weatherScale = .5, previewLength = 16;
    public boolean musicPaused, musicArtist = true;
    public enum Finale { ASCENT, NOVA, VORTEX }
    public Finale finale = Finale.ASCENT;
    public enum Season { FIREFLIES, PETALS, AUTUMN, SNOW, POLLEN, SPARKS, ASH, SPORES }
    public Season season = Season.FIREFLIES;
    public double density = .32, wind = .26, tumble = .55, fireDrop = .62, zoomPower = 2.5,
                  blurStrength = .35;
    public boolean outdoors = true, armorWear = true;
    public enum Pulse { RIPPLE, BURST, LOTUS, HEXAGON }
    public enum Flight { STREAK, BEADS, COMET }
    public Pulse pulse = Pulse.RIPPLE;
    public Flight flight = Flight.COMET;
    public double pulseRadius = 1.8, pulseDuration = .85, pulseWidth = .4;
    public double flightDuration = .55, flightWidth = .5, starCount = .62, skySpeed = .3;
    public double animation = .7, markerSize = .5, trailGap = .75;
    public double rainDensity=.65,puddleSeconds=180;
    public double verticalBob=.45, strafeTilt=.5, flySpeed=6;
    public boolean polarTitle = true;
    public boolean twelveHour, clockSeconds, grid = true, arrows = true, thrown = true, twinkle = true;
    public enum Card { GLASS, SOLID, MINIMAL }
    public enum Typeface { SEMIBOLD, ADWAITA, MONO, CONDENSED, SERIF, EXTRA_BOLD, SMOOTH, MINECRAFT }
    public enum Sky { VANILLA, AURORA, ECLIPSE, HALO, NEBULA, METEORS, MOONRISE, STARFIELD, TWIN_SUNS, POLAR }
    public enum SkySchedule { ALWAYS, NIGHT, DAY }
    public enum TrailShape { RIBBON, DOUBLE, SPARKS }
    // Legacy keys remain readable for existing profiles.
    enum Palette { THEME, SKY, IMPACT, TRAIL, HUD, HAT, AURA }
    public enum SoundPack { GLASS, SOFT, PULSE }
    public enum HitStyle {
        MIXED(0xf4f8ff, 0x9edaff),
        FROST(0xe4f8ff, 0x6ad9ff),
        EMBER(0xffddd0, 0xff753d),
        PRISM(0xf5ebff, 0x9c6dff),
        PULSE(0xf5fff7, 0x71ffd0),
        SHATTER(0xf8faff, 0x7fa7ec),
        COMET(0xfff0ce, 0xffa45d),
        BLOSSOM(0xffeef7, 0xf18bbe),
        RIPPLE(0xeaffff, 0x70cfc9),
        HELIX(0xf3eeff, 0xb38bf1),
        STATIC(0xffffff, 0xa2ccff);

        final int primary;
        final int accent;

        HitStyle(int primary, int accent) {
            this.primary = primary;
            this.accent = accent;
        }
    }

    public enum Atmosphere {
        SLATE(0.79f, 0.81f, 0.83f),
        MIST(0.93f, 0.95f, 0.98f),
        DUSK(0.69f, 0.63f, 0.77f),
        AMBER(0.89f, 0.76f, 0.61f);

        public final float red;
        public final float green;
        public final float blue;

        Atmosphere(float red, float green, float blue) {
            this.red = red;
            this.green = green;
            this.blue = blue;
        }
    }

    public enum Aura {
        WHITE(0xeaf0ff),
        ICE(0x9deaff),
        GOLD(0xffd490),
        THEME(0);

        private final int rgb;

        Aura(int rgb) { this.rgb = rgb; }

        int color() { return this == THEME ? Mist.SETTINGS.accent() & 0xffffff : rgb; }
    }

    public enum Widget {
        MUSIC("Now playing", 1, .26, 158, 50),
        TIME("Playtime",0,.14,156,16),
        KEYS("Keystrokes", 0, .40, 72, 60),
        CLICKS("CPS", 0, .58, 72, 16),
        ARMOR("Armor", 1, .77, 88, 31),
        COORDINATES("Coordinates", 0.5, 0, 100, 15),
        INFO("Player info", 0.5, 0.055, 155, 16),
        TARGET("Target", 0.65, 0.5, 160, 46),
        EFFECTS("Potion effects", 0.34, 0.73, 122, 45),
        HOTBAR("Hotbar", 0.5, 1, 184, 22),
        HELD_ITEM("Held item", 0.5, 1, 110, 10);

        final String label;
        final Anchor defaults;
        final int width;
        final int height;

        Widget(String label, double x, double y, int width, int height) {
            this.label = label;
            this.defaults = new Anchor(x, y);
            this.width = width;
            this.height = height;
        }
    }

    public record Anchor(double x, double y) {
        int left(int viewWidth, int widgetWidth) {
            return 5 + (int) Math.round(Math.max(0, viewWidth - widgetWidth - 10) * x);
        }

        int top(int viewHeight, int widgetHeight) {
            return 8 + (int) Math.round(Math.max(0, viewHeight - widgetHeight - 9) * y);
        }
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("mist.json");

    private EnumMap<Option, Boolean> options = new EnumMap<>(Option.class);
    java.util.EnumSet<Option> favorites = java.util.EnumSet.noneOf(Option.class);
    private EnumMap<Widget, Anchor> anchors = new EnumMap<>(Widget.class);
    public SoundPack soundPack = SoundPack.GLASS;
    public HitStyle hitStyle = HitStyle.MIXED;
    public Atmosphere atmosphere = Atmosphere.SLATE;
    public Aura aura = Aura.WHITE;
    public Sky sky = Sky.AURORA;
    public SkySchedule skySchedule = SkySchedule.ALWAYS;
    public TrailShape trailShape = TrailShape.RIBBON;
    private EnumMap<Palette, String> colors = new EnumMap<>(Palette.class);
    public double glassOpacity = 0.65;
    public double glassShine = 0.72;
    public enum Swing { CLASSIC, PITCH_360, BACKHAND, THRUST, CLEAVE }
    public Swing swing = Swing.CLASSIC;
    public double swingTravel = 0.6;
    int windowX = -1, windowY = -1, windowWidth, windowHeight;
    private EnumMap<Option, Integer> tints = new EnumMap<>(Option.class);
    private EnumMap<Option, Double> opacity = new EnumMap<>(Option.class);

    public int rgb(Option option, int fallback) {
        Integer tint = tints.get(option);
        return (tint == null ? fallback : tint) & 0xffffff;
    }

    public int hudColor(Option option, int color) {
        double opacity = hudOpacity * alpha(option);
        return (int)Math.round((color >>> 24) * opacity) << 24 | (color & 0xffffff);
    }

    public int hudTint(Option option, int color) {
        return hudColor(option, (color & 0xff000000) | rgb(option, color));
    }

    public boolean hudVisible(Option option) {
        return enabled(option) && hudOpacity * alpha(option) > 0;
    }

    public int paint(Option option, int fallback) {
        return Math.round((fallback >>> 24) * alpha(option)) << 24 | rgb(option, fallback);
    }

    public float alpha(Option option) {
        Double value = opacity.get(option);
        return value == null ? 1f : value.floatValue();
    }

    void opacity(Option option, double value) { opacity.put(option, unit(value)); }

    void channel(Option option, int shift, int value) {
        int base = rgb(option, accent());
        tints.put(option, (base & ~(255 << shift)) | (value << shift));
    }

    void resetStyle(Option option) {
        tints.remove(option);
        opacity.remove(option);
    }
    public double skyOpacity = 0.78;
    public double skySize = 0.51;
    public double trailOpacity = 0.77;
    public double trailWidth = 0.42;
    public double trailLength = 21;
    public double trailFade = 3.4;
    public double impactOpacity = 0.87;
    public double impactSpread = 0.55;
    public double impactLifetime = 0.85;
    public double targetSeconds = 2.5;
    public double auraOpacity = 0.74;
    public double outlineOpacity = 0.92;
    public double auraWidth = 0.48;
    public double hatOpacity = 1;
    public double hudOpacity = 0.74;
    public boolean themeEffects;
    private boolean migratedNeutralTheme;
    public double intensity = 0.65;
    public double vignette = 0.32;
    public boolean reducedFlash;
    boolean migratedMenuKey;
    public Card card = Card.GLASS;
    public Typeface typeface = Typeface.EXTRA_BOLD;
    public boolean wheelTransfer = true, shiftDrag = true, rightDrag = true, stackEstimate = true;
    public double attackDuration = .85, xpDuration = 1.4, fadeSeconds = 1.15;
    public double groundHold = 3, groundFade = 1.2;
    java.util.Map<String, String> shortcuts;
    public String accent = "#B9BDC4";
    public double deep = 0.62;
    public double bright = 0.8;
    public double sounds = 0.55;
    public double sway = 0.42;
    public double fog = 0.78;
    public double bloom = 0.80;
    public double saturation = 0.31;

    Anchor anchor(Widget widget, int viewHeight, int widgetHeight) {
        Anchor saved = anchors.get(widget);
        if (saved != null) return saved;
        if (widget == Widget.CLICKS) {
            double top = Widget.KEYS.defaults.y() * Math.max(0, viewHeight - Widget.KEYS.height - 9);
            return new Anchor(
                    0, unit((top + Widget.KEYS.height + 4) / Math.max(1, viewHeight - widgetHeight - 9)));
        }
        int offset = switch (widget) {
            case INFO -> 18;
            case HOTBAR -> 0;

            case HELD_ITEM -> -61;
            default -> 0;
        };
        if (offset == 0) return widget.defaults;
        double range = Math.max(1, viewHeight - widgetHeight - 9);
        return new Anchor(widget.defaults.x(), unit(offset > 0 ? offset / range : 1 + offset / range));
    }

    void move(Widget widget, double x, double y) { anchors.put(widget, new Anchor(unit(x), unit(y))); }

    void resetWidget(Widget widget) { anchors.remove(widget); }

    void resetLayout() { anchors.clear(); }

    public boolean enabled(Option option) {
        if (Mist.suspended) return false;
        if (option==Option.FREECAM) return FreeCamera.active();
        return options.getOrDefault(option, switch (option) {
            case WEATHER,RAIN,PLAYTIME,BOB,TILT,FREECAM,FOOD_STATS, BLUR, STEADY, LOW_FIRE -> false;
            default -> true;
        });
    }

    public void toggle(Option option) {
        if(option==Option.FREECAM) FreeCamera.toggle();
        else options.put(option,!enabled(option));
    }

    int color(Palette channel, int fallback) {
        String custom = colors.get(channel);
        if (custom != null) return Integer.parseInt(custom, 1, 7, 16);
        return themeEffects ? accent() & 0xffffff : fallback;
    }

    public int accent() { return 0xff000000 | Integer.parseInt(accent, 1, 7, 16); }

    public boolean setAccent(String value) {
        if (value == null || !value.matches("#?[0-9a-fA-F]{6}")) {
            return false;
        }
        accent = (value.charAt(0) == '#' ? value : "#" + value).toUpperCase(java.util.Locale.ROOT);
        return true;
    }

    static Settings load() {
        Settings stored = read(FILE);
        if (stored != null) return stored;
        Settings defaults = new Settings();
        for (Option feature : Option.values()) defaults.options.put(feature, false);
        defaults.migratedMenuKey = true;
        defaults.migratedNeutralTheme = true;
        return defaults;
    }

    static Settings read(Path file) {
        try {
            if (Files.isRegularFile(file)) {
                var root = com.google.gson.JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                for (String key : new String[] {"options", "anchors", "tints", "opacity"}) {
                    if (root.has(key) && root.get(key).isJsonObject())
                        for (String old : new String[]{"MEDIA", "HEALTH", "STATUS"})
                            root.getAsJsonObject(key).remove(old);
                }
                if (root.has("favorites") && root.get("favorites").isJsonArray())
                    root.getAsJsonArray("favorites").asList().removeIf(v -> v.isJsonPrimitive() && java.util.Set.of("HEALTH", "STATUS", "MEDIA").contains(v.getAsString()));
                Settings loaded = GSON.fromJson(root, Settings.class);
                if (loaded != null) {
                    if (loaded.favorites == null) loaded.favorites = java.util.EnumSet.noneOf(Option.class);
                    if (loaded.options == null) loaded.options = new EnumMap<>(Option.class);
                    loaded.options.values().removeIf(java.util.Objects::isNull);
                    if (loaded.anchors == null) loaded.anchors = new EnumMap<>(Widget.class);
                    loaded.anchors.values().removeIf(java.util.Objects::isNull);
                    loaded.anchors.replaceAll(
                            (widget, anchor) -> new Anchor(unit(anchor.x()), unit(anchor.y())));
                    if (loaded.soundPack == null) loaded.soundPack = SoundPack.GLASS;
                    if (loaded.hitStyle == null) loaded.hitStyle = HitStyle.MIXED;
                    if (loaded.atmosphere == null) loaded.atmosphere = Atmosphere.SLATE;
                    if (loaded.aura == null) loaded.aura = Aura.WHITE;
                    if (loaded.sky == null) loaded.sky = Sky.AURORA;
                    if (loaded.skySchedule == null) loaded.skySchedule = SkySchedule.ALWAYS;
                    if (loaded.trailShape == null) loaded.trailShape = TrailShape.RIBBON;
                    if (loaded.colors == null) loaded.colors = new EnumMap<>(Palette.class);
                    loaded.colors.values().removeIf(
                            value -> value == null || !value.matches("#[0-9a-fA-F]{6}"));
                    if (loaded.swing == null) loaded.swing = Swing.CLASSIC;
                    loaded.swingTravel = unit(loaded.swingTravel);
                    if (loaded.tints == null) loaded.tints = new EnumMap<>(Option.class);
                    loaded.tints.values().removeIf(java.util.Objects::isNull);
                    if (loaded.opacity == null) loaded.opacity = new EnumMap<>(Option.class);
                    loaded.opacity.replaceAll((key, value) -> value == null ? 1 : unit(value));
                    String legacyHud = loaded.colors.remove(Palette.HUD);
                    if (legacyHud != null) {
                        for (var option : new Option[] {Option.COORDS, Option.PROFILE, Option.EFFECTS,
                                     Option.TARGET, Option.HOTBAR})
                            loaded.tints.putIfAbsent(option, Integer.parseInt(legacyHud.substring(1), 16));
                    }
                    if (loaded.pulse == null) loaded.pulse = Pulse.RIPPLE;
                    if (loaded.flight == null) loaded.flight = Flight.COMET;
                    if (loaded.season == null) loaded.season = Season.FIREFLIES;
                    loaded.density = unit(loaded.density);
                    loaded.wind = unit(loaded.wind);
                    loaded.tumble = unit(loaded.tumble);
                    loaded.fireDrop = unit(loaded.fireDrop);
                    loaded.zoomPower = range(loaded.zoomPower, 1.25, 4, 2.5);
                    loaded.blurStrength = unit(loaded.blurStrength);
                    loaded.weatherScale = unit(loaded.weatherScale);
                    loaded.burstSize = unit(loaded.burstSize);
                    loaded.burstCount = unit(loaded.burstCount);
                    loaded.burstTime = range(loaded.burstTime, .2, 1.5, .57);
                    loaded.previewLength = range(loaded.previewLength, 4, 32, 16);
                    if (loaded.finale == null) loaded.finale = Finale.ASCENT;
                    loaded.animation = unit(loaded.animation);
                    loaded.pulseRadius = range(loaded.pulseRadius, .4, 4, 1.8);
                    loaded.pulseDuration = range(loaded.pulseDuration, .25, 2, .85);
                    loaded.pulseWidth = unit(loaded.pulseWidth);
                    loaded.flightDuration = range(loaded.flightDuration, .1, 2, .55);
                    loaded.flightWidth = unit(loaded.flightWidth);
                    loaded.starCount = unit(loaded.starCount);
                    loaded.skySpeed = unit(loaded.skySpeed);
                    loaded.markerSize = unit(loaded.markerSize);
                    loaded.trailGap = range(loaded.trailGap, .3, 3, .75);
                    loaded.glassOpacity = unit(loaded.glassOpacity);
                    loaded.glassShine = unit(loaded.glassShine);
                    loaded.skyOpacity = unit(loaded.skyOpacity);
                    loaded.skySize = unit(loaded.skySize);
                    loaded.trailOpacity = unit(loaded.trailOpacity);
                    loaded.trailWidth = unit(loaded.trailWidth);
                    loaded.impactOpacity = unit(loaded.impactOpacity);
                    loaded.impactSpread = unit(loaded.impactSpread);
                    loaded.auraOpacity = unit(loaded.auraOpacity);
                    loaded.outlineOpacity = unit(loaded.outlineOpacity);
                    loaded.auraWidth = unit(loaded.auraWidth);
                    loaded.hatOpacity = unit(loaded.hatOpacity);
                    loaded.hudOpacity = unit(loaded.hudOpacity);
                    loaded.trailLength = range(loaded.trailLength, 2, 72, 21);
                    loaded.trailFade = range(loaded.trailFade, 0.2, 12, 3.4);
                    loaded.impactLifetime = range(loaded.impactLifetime, 0.25, 2.5, 0.85);
                    loaded.targetSeconds = range(loaded.targetSeconds, 0.5, 8, 2.5);
                    loaded.intensity = unit(loaded.intensity);
                    loaded.vignette = unit(loaded.vignette);
                    if (loaded.card == null) loaded.card = Card.GLASS;
                    if (loaded.typeface == null) loaded.typeface = Typeface.EXTRA_BOLD;
                    loaded.attackDuration = range(loaded.attackDuration, .3, 2, .85);
                    loaded.xpDuration = range(loaded.xpDuration, .5, 3, 1.4);
                    loaded.fadeSeconds = range(loaded.fadeSeconds, .2, 4, 1.15);
                    loaded.groundHold = range(loaded.groundHold, .5, 10, 3);
                    loaded.groundFade = range(loaded.groundFade, .25, 4, 1.2);
                    if (!loaded.setAccent(loaded.accent)) loaded.accent = "#B9BDC4";
                    if (!loaded.migratedNeutralTheme && loaded.accent.equals("#E5484D"))
                        loaded.accent = "#B9BDC4";
                    loaded.migratedNeutralTheme = true;
                    loaded.deep = unit(loaded.deep);
                    loaded.bright = unit(loaded.bright);
                    loaded.sounds = unit(loaded.sounds);
                    loaded.sway = unit(loaded.sway);
                    loaded.verticalBob=unit(loaded.verticalBob);
                    loaded.rainDensity=unit(loaded.rainDensity);
                    loaded.puddleSeconds=range(loaded.puddleSeconds,20,600,180);
                    loaded.strafeTilt=unit(loaded.strafeTilt);
                    loaded.flySpeed=range(loaded.flySpeed,1,16,6);
                    loaded.fog = unit(loaded.fog);
                    loaded.bloom = unit(loaded.bloom);
                    loaded.saturation = unit(loaded.saturation);
                    return loaded;
                }
            }
        } catch (IOException | IllegalStateException | JsonParseException e) {
            LoggerFactory.getLogger("Mist").warn("Could not read settings", e);
        }
        return null;
    }

    static void save(Settings settings) {
        try {
            write(FILE, settings);
        } catch (IOException e) {
            LoggerFactory.getLogger("Mist").warn("Could not save settings", e);
        }
    }

    static void write(Path file, Settings settings) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = Files.createTempFile(file.getParent(), "mist-", ".tmp");
        try {
            Files.writeString(tmp, GSON.toJson(settings));
            try {
                Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static double range(double value, double min, double max, double fallback) {
        return Double.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }

    private static double unit(double value) { return Double.isFinite(value) ? Math.clamp(value, 0, 1) : 0; }
}
