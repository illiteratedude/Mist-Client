package dev.mist;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

final class SettingsSearch {
    private static final Map<String, Settings.Option> FEATURES = new HashMap<>();
    private static final Map<String, String> TERMS = new HashMap<>();

    static {
        for (var option : Settings.Option.values()) {
            FEATURES.put(option.label, option);
            String words = "settings shortcut bind hotkey";
            switch (option) {
                case MOUSE, INVENTORY_TOOLS, PHYSICS, ZOOM, LOW_FIRE, STEADY, BLUR, HAND, SWAY, GRADE,
                        BLOOM -> {
                }
                default -> words += " rgb color red green blue opacity transparency reset";
            }
            keywords(option.label, words);
        }
        keywords("Now playing", "music mpris soundcloud song track title");
        keywords("Launch preview", "projectile snowball bow arrow trajectory");
        keywords("Typeface", "font " + Arrays.toString(Settings.Typeface.values()));
        keywords("Ambience style", Arrays.toString(Settings.Season.values()));
        keywords("Kill effect style", Arrays.toString(Settings.Finale.values()));
        keywords("Sky design", Arrays.toString(Settings.Sky.values()));
        keywords("Impact design", Arrays.toString(Settings.HitStyle.values()));
        keywords("Swing style", Arrays.toString(Settings.Swing.values()));
        keywords("Terrain pulse", Arrays.toString(Settings.Pulse.values()));
        keywords("Projectile style", Arrays.toString(Settings.Flight.values()));
    }

    private static void keywords(String name, String terms) {
        TERMS.merge(name, terms.toLowerCase(Locale.ROOT).replace('_', ' '), (a, b) -> a + " " + b);
    }

    static Settings.Option feature(String label) { return FEATURES.get(label); }

    static boolean matches(String page, String label, String[] words) {
        String text = (page + " " + label).toLowerCase(Locale.ROOT);
        String extra = TERMS.getOrDefault(label, "");
        for (String word : words) {
            if (!text.contains(word) && !extra.contains(word)) return false;
        }
        return true;
    }

    private SettingsSearch() {}
}
