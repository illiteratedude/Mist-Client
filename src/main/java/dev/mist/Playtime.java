package dev.mist;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.storage.LevelResource;

final class Playtime {
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("mist/playtime.json");
    private static final org.slf4j.Logger LOG=org.slf4j.LoggerFactory.getLogger("Mist");
    private static JsonObject totals;
    private static Object connection;
    private static String key;
    private static long base,session,previous,lastWrite;
    private static CompletableFuture<Void> writes=CompletableFuture.completedFuture(null);

    static void tick(Minecraft mc) {
        long now=System.nanoTime();
        Object next=mc.player!=null && Mist.SETTINGS.enabled(Settings.Option.PLAYTIME)?mc.getConnection():null;
        if(connection!=next) {
            save();
            connection=next;
            session=0;
            previous=lastWrite=now;
            key=null;
            if(next!=null) start(mc);
        }
        if(key==null) return;
        if(!mc.isPaused()) session+=Math.min(now-previous,5_000_000_000L);
        previous=now;
        if(now-lastWrite>60_000_000_000L) {save();lastWrite=now;}
    }

    private static void start(Minecraft mc) {
        try {
            var server=mc.getSingleplayerServer();
            var remote=mc.getCurrentServer();
            if(server==null && remote==null) return;
            String name=server!=null?"world/"+server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName()
                    :"server/"+remote.ip.toLowerCase(java.util.Locale.ROOT);
            String hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(name.getBytes(StandardCharsets.UTF_8)));
            if(totals==null) totals=Files.exists(FILE)?JsonParser.parseString(Files.readString(FILE)).getAsJsonObject():new JsonObject();
            base=totals.has(hash)?totals.get(hash).getAsLong():0;
            key=hash;
        } catch(Exception e) {LOG.warn("Cannot load playtime",e);}
    }

    static String label() {
        long seconds=session/1_000_000_000;
        return key==null?"Playtime unavailable":"Session "+duration(seconds)+"  /  Total "+duration(base+seconds);
    }

    private static String duration(long seconds) {
        return seconds<3600?seconds/60+"m "+seconds%60+"s":seconds/3600+"h "+seconds/60%60+"m";
    }

    private static void save() {
        if(key==null) return;
        totals.addProperty(key,base+session/1_000_000_000);
        String data=totals.toString();
        writes=writes.thenRunAsync(()->{
            try {
                Files.createDirectories(FILE.getParent());
                Path temp=Files.createTempFile(FILE.getParent(),"time",".tmp");
                Files.writeString(temp,data);
                Files.move(temp,FILE,StandardCopyOption.REPLACE_EXISTING);
            } catch(Exception e){LOG.warn("Cannot save playtime",e);}
        });
    }

    static void close() {save();writes.join();}
}
