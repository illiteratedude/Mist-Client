package dev.mist;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.EnumMap;

final class MistKeys {
    enum Action {
        LAYOUT("Open HUD layout"),
        SKY("Cycle sky"),
        TIME("Cycle sky schedule"),
        IMPACT("Cycle impact effect"),
        FLASH("Toggle reduced flashes"),
        TRAIL_FORM("Cycle trail form"),
        SOUND_PACK("Cycle interface sound pack"),
        SOUND("Toggle interface sounds"),
        THEME("Toggle effect colors"),
        PULSE("Cycle terrain pulse"), FLIGHT("Cycle projectile style"), SWING("Cycle swing style"),
        AMBIENCE("Cycle ambience style"), FINALE("Cycle kill effect"),
        PREVIOUS("Previous track"),PLAY("Play or pause"),NEXT("Next track");

        final String label;

        Action(String label) { this.label = label; }
    }

    private static final EnumMap<Settings.Option, KeyMapping> FEATURES = new EnumMap<>(Settings.Option.class);
    private static final EnumMap<Action, KeyMapping> ACTIONS = new EnumMap<>(Action.class);

    static KeyMapping zoom;

    static void install() {
        KeyMapping.Category features = KeyMapping.Category.register(Mist.id("features"));
        KeyMapping.Category actions = KeyMapping.Category.register(Mist.id("actions"));
        zoom = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mist.zoom",
                org.lwjgl.sdl.SDLScancode.SDL_SCANCODE_C, actions));
        for (var option : Settings.Option.values()) {
            FEATURES.put(option, register("feature", option.name(), features));
        }
        for (var action : Action.values()) {
            ACTIONS.put(action, register("action", action.name(), actions));
        }
    }

    private static KeyMapping register(String group, String name, KeyMapping.Category category) {
        String key = name.toLowerCase(java.util.Locale.ROOT);
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.mist." + group + "." + key,
                InputConstants.UNKNOWN.getValue(), category));
    }

    static KeyMapping forFeature(Settings.Option option) { return FEATURES.get(option); }
    static KeyMapping forAction(Action action) { return ACTIONS.get(action); }

    static void discardClicks() {
        for (var key:FEATURES.values()) while(key.consumeClick()) {}
        for (var key:ACTIONS.values()) while(key.consumeClick()) {}
    }

    static void tick(Minecraft client) {
        if (client.gui.screen() != null || client.player == null) return;
        FEATURES.forEach((option, key) -> {
            if (!key.consumeClick()) return;
            Mist.SETTINGS.toggle(option);
            notify(client, option.label + (Mist.SETTINGS.enabled(option) ? " enabled" : " disabled"));
        });
        ACTIONS.forEach((action, key) -> {
            if (key.consumeClick()) run(client, action);
        });
    }

    private static void run(Minecraft client, Action action) {
        Settings s = Mist.SETTINGS;
        switch (action) {
            case PREVIOUS -> NowPlaying.control(NowPlaying.Control.Previous,0);
            case PLAY -> NowPlaying.control(NowPlaying.Control.PlayPause,0);
            case NEXT -> NowPlaying.control(NowPlaying.Control.Next,0);
            case LAYOUT -> client.gui.setScreen(new MistScreen(true));
            case SKY -> {
                s.sky = cycle(s.sky);
                notify(client, "Sky · " + label(s.sky));
            }
            case TIME -> {
                s.skySchedule = cycle(s.skySchedule);
                notify(client, "Sky time · " + label(s.skySchedule));
            }
            case IMPACT -> {
                s.hitStyle = cycle(s.hitStyle);
                notify(client, "Impact · " + label(s.hitStyle));
            }
            case FLASH -> {
                s.reducedFlash = !s.reducedFlash;
                notify(client, "Reduced flashes " + (s.reducedFlash ? "enabled" : "disabled"));
            }
            case TRAIL_FORM -> {
                s.trailShape = cycle(s.trailShape);
                notify(client, "Trail · " + label(s.trailShape));
            }
            case PULSE -> notify(client, "Pulse · " + label(s.pulse = cycle(s.pulse)));
            case FLIGHT -> notify(client, "Projectile · " + label(s.flight = cycle(s.flight)));
            case AMBIENCE -> notify(client,"Ambience · " + label(s.season = cycle(s.season)));
            case FINALE -> notify(client,"Kill effect · " + label(s.finale = cycle(s.finale)));
            case SWING -> notify(client, "Swing · " + label(s.swing = cycle(s.swing)));
            case SOUND_PACK -> {
                s.soundPack = cycle(s.soundPack);
                UiAudio.open(client.getSoundManager());
                notify(client, "Interface sound · " + label(s.soundPack));
            }
            case SOUND -> {
                s.sounds = s.sounds > 0 ? 0 : 0.55;
                notify(client, "Interface sounds " + (s.sounds > 0 ? "enabled" : "muted"));
            }
            case THEME -> {
                s.themeEffects = !s.themeEffects;
                notify(client, "Effect colors " + (s.themeEffects ? "enabled" : "disabled"));
            }

        }
    }

    static <E extends Enum<E>> E cycle(E value) {
        E[] values = value.getDeclaringClass().getEnumConstants();
        return values[(value.ordinal() + 1) % values.length];
    }

    static String label(Enum<?> value) {
        if (value == Settings.Swing.PITCH_360) return "360° Horizontal";
        String lower = value.name().replace('_', ' ').toLowerCase(java.util.Locale.ROOT);
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private static void notify(Minecraft client, String message) {
        client.gui.hud.setOverlayMessage(Component.literal(message), false);
    }

    private MistKeys() {}
}
