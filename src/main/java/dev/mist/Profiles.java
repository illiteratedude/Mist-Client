package dev.mist;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

final class Profiles {
    private static final Path folder=FabricLoader.getInstance().getConfigDir().resolve("mist/profiles");

    private static Path file(String name) throws IOException {
        if (!name.matches("[\\p{L}\\p{N}_ -]{1,32}") || name.isBlank()) throw new IOException("Invalid profile name");
        return folder.resolve(name+".json");
    }

    static void delete(String name) throws IOException { Files.delete(file(name)); }

    static List<String> list() throws IOException {
        Files.createDirectories(folder);
        try (var files=Files.list(folder)) {
            return files.filter(p -> Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS))
                    .map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0,n.length()-5)).sorted(String.CASE_INSENSITIVE_ORDER).toList();
        }
    }

    private static List<KeyMapping> keys() {
        var keys=new ArrayList<KeyMapping>();
        keys.add(Mist.menu);
        keys.add(MistKeys.zoom);
        for (var option: Settings.Option.values()) keys.add(MistKeys.forFeature(option));
        for (var action: MistKeys.Action.values()) keys.add(MistKeys.forAction(action));
        return keys;
    }

    static void save(String name) throws IOException {
        Settings s=Mist.SETTINGS;
        s.shortcuts=new LinkedHashMap<>();
        try {
            for (var key:keys()) s.shortcuts.put(key.getName(),key.saveString());
            Settings.write(file(name),s);
        } finally {
            s.shortcuts=null;
        }
    }

    static void load(String name) throws IOException {
        var path=file(name);
        if (!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS) || Files.size(path)>1048576)
            throw new IOException("Invalid profile");
        var loaded=Settings.read(path);
        if (loaded==null) throw new IOException("Unreadable profile");
        var bindings=new LinkedHashMap<KeyMapping,InputConstants.Key>();
        if (loaded.shortcuts!=null) {
            for (var key:keys()) {
                String saved=loaded.shortcuts.get(key.getName());
                if (saved==null) continue;
                var input=InputConstants.getKey(saved);
                if (key!=Mist.menu || !input.equals(InputConstants.UNKNOWN)) bindings.put(key,input);
            }
        }
        loaded.shortcuts=null;
        Mist.SETTINGS=loaded;
        bindings.forEach(KeyMapping::setKey);
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
        Settings.save(loaded);
    }
}
