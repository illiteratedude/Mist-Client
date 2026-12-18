package dev.mist;

import dev.mist.MistScreen.Page;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class ModuleList {
    enum Filter {
        ALL("All", 0, 26),
        ENABLED("On", 30, 26),
        STARRED("Starred", 57, 47);

        final String label;
        final int offset, width;

        Filter(String label, int offset, int width) {
            this.label = label;
            this.offset = offset;
            this.width = width;
        }
    }

    static final Settings.Option[] ALL = Settings.Option.values();
    static final Filter[] FILTERS = Filter.values();
    private final List<Settings.Option> matches = new ArrayList<>();
    private Filter filter = Filter.ALL;
    private String term = "";
    private String countLabel, pageLabel;
    private Page tab;
    private int page, columns, cellWidth, capacity;

    void update(Page selected, String query, int width, int height) {
        String next = query.strip().toLowerCase(Locale.ROOT);
        if (tab != selected || !term.equals(next)) page = 0;
        tab = selected;
        term = next;
        columns = width >= 222 ? 2 : 1;
        cellWidth = (width - 21) / columns;
        capacity = Math.max(1, (height - 98) / 18) * columns;
        refresh();
    }

    void refresh() {
        var settings = Mist.SETTINGS;
        matches.clear();
        int enabled = 0;
        for (var option : ALL) {
            if (term.isEmpty() && tab != Page.Style && tab != Page.Keys && tab != Page.Configs
                    && group(option) != tab) continue;
            boolean on = settings.enabled(option);
            if (on) enabled++;
            if (filter == Filter.ENABLED && !on) continue;
            if (filter == Filter.STARRED && !settings.favorites.contains(option)) continue;
            if (term.isEmpty() || option.label.toLowerCase(Locale.ROOT).contains(term)
                    || shortLabel(option).toLowerCase(Locale.ROOT).contains(term))
                matches.add(option);
        }
        countLabel = enabled + " enabled";
        scroll(0);
    }

    boolean selectFilter(int x) {
        for (var choice : FILTERS) {
            if (x >= choice.offset && x < choice.offset + choice.width) {
                filter = choice;
                page = 0;
                refresh();
                return true;
            }
        }
        return false;
    }

    void scroll(int delta) {
        int last = Math.max(0, matches.size() - 1) / capacity;
        page = Math.clamp(page + delta, 0, last);
        pageLabel = (page + 1) + "/" + (last + 1);
    }

    int visibleCount() { return Math.min(capacity, matches.size() - page * capacity); }
    Settings.Option get(int index) { return matches.get(page * capacity + index); }
    Filter filter() { return filter; }
    int cellWidth() { return cellWidth; }
    int columns() { return columns; }
    String countLabel() { return countLabel; }
    String pageLabel() { return pageLabel; }

    static String shortLabel(Settings.Option option) {
        return switch (option) {
            case SKY_DESIGN -> "Sky";
            case LIGHT -> "Lighting";
            case GRADE -> "Color grade";
            case VIGNETTE -> "Vignette";
            case TRAIL -> "Ribbon";
            case HAND -> "Swing";
            case OUTLINE -> "Outline";
            case AURA -> "Aura";
            case CRITICAL -> "Criticals";
            case FOG -> "Fog";
            case PROFILE -> "Player";
            case COORDS -> "Position";
            case HOTBAR -> "Hotbar";
            case ITEM -> "Item name";
            case LOGO -> "Logo";
            case PROJECTILES -> "Trails";
            case PREVIEW -> "Prediction";
            case AMBIENT -> "Ambience";
            case INVENTORY_TOOLS -> "Sorting";
            case STREAK -> "Counter";
            case EFFECTS -> "Effects";
            case NOW_PLAYING -> "Music";
            case FURNACE -> "Furnace";
            case ATTACKER -> "Attacker";
            case MOUSE -> "Mouse";
            case PHYSICS -> "Item drop";
            case HIT -> "Particles";
            case RING -> "Rings";
            case SLASH -> "Slashes";
            case TARGET -> "Target";
            case JUMP -> "Jump";
            case LAND -> "Landing";
            case STEADY -> "Hurt tilt";
            case HALO -> "Shockwave";
            case SERVER -> "Server";
            case BURST -> "Sparks";
            default -> option.label;
        };
    }

    static Page group(Settings.Option option) {
        return switch (option) {
            case WEATHER -> Page.Style;
            case RAIN, SKY_DESIGN, FOG, GRADE, BLOOM, LIGHT, VIGNETTE, MOTES, AMBIENT, JUMP, LAND, XP -> Page.World;
            case HIT, RING, SLASH, CRITICAL, MARKER, TARGET, BURST, HALO, STREAK, FINISH, ATTACKER,
                    HAND, PROJECTILES, PREVIEW -> Page.Combat;
            case FREECAM, SWAY, TRAIL, HAT, OUTLINE, AURA, PHYSICS, MOUSE, INVENTORY_TOOLS, LOW_FIRE,
                    ZOOM, STEADY, BLUR -> Page.Player;
            case PROFILE, COORDS, FPS, SERVER, CLOCK, PLAYTIME, EFFECTS, ITEM, HOTBAR, LOGO, KEYS,
                    CPS, ARMOR, NOW_PLAYING, FURNACE -> Page.HUD;
        };
    }

    static int category(Settings.Option option) {
        return group(option).icon;
    }
}
