package dev.mist;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;

final class NowPlaying {
    record Track(String title, String artist, boolean playing, double progress) {}
    private static volatile Track current;
    private static volatile boolean running;
    private static volatile long next;
    private static volatile Session session;
    private static volatile String status="";
    private static final java.util.concurrent.atomic.AtomicBoolean busy = new java.util.concurrent.atomic.AtomicBoolean();
    private record Session(String player,String id,long length,long position,boolean previous,boolean next,
                           boolean playback,boolean seek) {}
    enum Control { Previous, PlayPause, Next, Seek }

    static boolean available(Control control) {
        var s=session;
        return s!=null && switch(control) {
            case Previous -> s.previous;
            case Next -> s.next;
            case PlayPause -> s.playback;
            case Seek -> s.seek && s.length>0 && (!s.id.isEmpty() || s.position>=0);
        };
    }

    static String status() { return status; }

    static String clock(double fraction) {
        var s=session;
        if (s==null || s.length<=0) return "--:--";
        long sec=Math.round(fraction*s.length/1_000_000);
        return String.format(java.util.Locale.ROOT,"%d:%02d",sec/60,sec%60);
    }

    static void control(Control control,double fraction) {
        var s=session;
        if (s==null || !available(control) || !busy.compareAndSet(false,true)) return;
        Thread.startVirtualThread(() -> {
            try {
                if(WindowsMedia.WINDOWS) {
                    var reply=WindowsMedia.call(control.name(),(long)(Math.clamp(fraction,0,1)*s.length));
                    if (!reply.has("ok") || !reply.get("ok").getAsBoolean()) throw new IOException();
                    status="";
                    return;
                }
                String path="/org/mpris/MediaPlayer2", iface=PLAYER+"Player";
                if (control==Control.Seek) {
                    long target=(long)(Math.clamp(fraction,0,1)*s.length);
                    if (s.id.startsWith("/")) call(s.player,path,iface,"SetPosition","ox",s.id,Long.toString(target));
                    else call(s.player,path,iface,"Seek","x",Long.toString(target-s.position));
                } else call(s.player,path,iface,control.name());
                status="";
            } catch (Exception ex) {
                status="Player declined request";
            } finally {
                next=0;
                busy.set(false);
            }
        });
    }
    private static final String PLAYER = "org.mpris.MediaPlayer2.";

    static Track track() {
        return current;
    }

    static void tick(Minecraft client) {
        if (client.player == null || (!Mist.SETTINGS.enabled(Settings.Option.NOW_PLAYING) && !(client.gui.screen() instanceof MistScreen menu && menu.musicVisible()))) {
            stop();
            return;
        }
        long now = System.nanoTime();
        if (running || now < next) return;
        next = now + (current == null ? 3_000_000_000L : 1_500_000_000L);
        running = true;
        Thread.startVirtualThread(() -> {
            try { current = read(); if (current==null) session=null; }
            catch (Exception unavailable) { session=null; current = null; }
            finally { if(Mist.suspended) stop(); running = false; }
        });
    }

    static void stop() {
        WindowsMedia.stop();
        session=null;
        current=null;
    }

    static Track windowsTrack(JsonObject data) {
        String title=text(data.get("title"));
        if(title.isEmpty()) return null;
        long length=data.get("length").getAsLong();
        long position=data.get("position").getAsLong();
        session=new Session("Windows","",length,position,can(data,"previous"),can(data,"next"),
                can(data,"play"),can(data,"seek"));
        double progress=length>0?Math.clamp((double)position/length,0,1):-1;
        return new Track(title,text(data.get("artist")),can(data,"playing"),progress);
    }

    private static Track read() throws IOException, InterruptedException {
        if(WindowsMedia.WINDOWS) return windowsTrack(WindowsMedia.call("Read",0));
        var names = call("org.freedesktop.DBus","/org/freedesktop/DBus","org.freedesktop.DBus","ListNames");
        Track paused = null;
        Session fallback=null;
        int checked = 0;
        for (var entry : names.getAsJsonArray()) {
            String name = entry.getAsString();
            if (!name.startsWith(PLAYER)) continue;
            if (++checked > 8) break;
            try {
                var props = call(name,"/org/mpris/MediaPlayer2","org.freedesktop.DBus.Properties",
                        "GetAll","s",PLAYER+"Player");
                Track track = parse(props.getAsJsonObject());
                if (track == null) continue;
                Session active=describe(name,props.getAsJsonObject(),track.playing);
                if (track.playing) { session=active; return track; }
                fallback=active;
                paused = track;
            } catch (IOException | RuntimeException closed) {
                // A browser tab may disappear between ListNames and GetAll.
            }
        }
        session=fallback;
        return paused;
    }

    static Session describe(String name,JsonObject props,boolean playing) {
        var meta=value(props,"Metadata").getAsJsonObject();
        var length=value(meta,"mpris:length");
        var position=value(props,"Position");
        return new Session(name,text(value(meta,"mpris:trackid")),length==null?0:length.getAsLong(),
                position==null?-1:position.getAsLong(),can(props,"CanGoPrevious"),can(props,"CanGoNext"),
                can(props,playing?"CanPause":"CanPlay"),can(props,"CanSeek"));
    }

    private static boolean can(JsonObject props,String key) {
        var flag=value(props,key);
        return flag!=null && flag.getAsBoolean();
    }

    private static JsonElement call(String... args) throws IOException, InterruptedException {
        var command = new ArrayList<>(List.of("/usr/bin/busctl","--user","--timeout=1s","--json=short","--","call"));
        command.addAll(List.of(args));
        Process process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try (var stream = process.getInputStream()) {
            byte[] data = stream.readNBytes(262145);
            if (data.length>262144 || !process.waitFor(1200,TimeUnit.MILLISECONDS) || process.exitValue()!=0)
                throw new IOException("Media session unavailable");
            if (data.length==0) return null;
            var result=JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject()
                    .getAsJsonArray("data");
            return result==null || result.isEmpty()?null:result.get(0);
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }

    private static JsonElement value(JsonObject props, String name) {
        var v = props.get(name);
        return v != null && v.isJsonObject() ? v.getAsJsonObject().get("data") : v;
    }

    private static String text(JsonElement field) {
        if (field == null || field.isJsonNull()) return "";
        if (field.isJsonArray()) return field.getAsJsonArray().isEmpty() ? "" : text(field.getAsJsonArray().get(0));
        String raw = field.getAsString().strip();
        return raw.substring(0,Math.min(180,raw.length())).replaceAll("\\p{Cntrl}"," ");
    }

    static Track parse(JsonObject properties) {
        String status=text(value(properties,"PlaybackStatus"));
        if (!status.equals("Playing") && !status.equals("Paused")) return null;
        var meta=value(properties,"Metadata").getAsJsonObject();
        String title=text(value(meta,"xesam:title"));
        if (title.isBlank()) return null;
        String artist=text(value(meta,"xesam:artist"));
        var length=value(meta,"mpris:length");
        var position=value(properties,"Position");
        double progress=length!=null && position!=null && length.getAsDouble()>0
                ? Math.clamp(position.getAsDouble()/length.getAsDouble(),0,1) : -1;
        return new Track(title,artist,status.equals("Playing"),progress);
    }
}
