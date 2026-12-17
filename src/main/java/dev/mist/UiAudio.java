package dev.mist;

import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;

import java.util.EnumMap;

final class UiAudio {
    private static final EnumMap<Settings.SoundPack, SoundEvent> CLICKS = new EnumMap<>(Settings.SoundPack.class);
    private static final EnumMap<Settings.SoundPack, SoundEvent> OPENS = new EnumMap<>(Settings.SoundPack.class);

    static {
        for (var pack : Settings.SoundPack.values()) {
            String name = pack.name().toLowerCase(java.util.Locale.ROOT);
            CLICKS.put(pack, SoundEvent.createVariableRangeEvent(Mist.id("ui." + name + ".click")));
            OPENS.put(pack, SoundEvent.createVariableRangeEvent(Mist.id("ui." + name + ".open")));
        }
    }

    static void click(SoundManager manager) {
        play(manager, CLICKS.get(Mist.SETTINGS.soundPack));
    }

    static void open(SoundManager manager) {
        play(manager, OPENS.get(Mist.SETTINGS.soundPack));
    }

    private static void play(SoundManager manager, SoundEvent event) {
        if (Mist.SETTINGS.sounds > 0) {
            manager.play(SimpleSoundInstance.forUI(event, 1, (float) Mist.SETTINGS.sounds));
        }
    }

    private UiAudio() {}
}
