package dev.mist;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import java.util.concurrent.TimeUnit;
import static dev.mist.Settings.Option.WEATHER;

final class CityWeather {
    private static volatile String label="Locating…";
    private static volatile long next;
    private static volatile boolean busy;

    static String label() { return label; }

    static void tick(boolean menuOpen) {
        if(!Mist.SETTINGS.enabled(WEATHER)) {
            label="Locating…";
            next=0;
            return;
        }
        if(!menuOpen || busy || System.nanoTime()<next) return;
        busy=true;
        Thread.startVirtualThread(()->{
            try {
                JsonObject place=request("https://ipwho.is/?fields=success,city,latitude,longitude");
                if(!place.get("success").getAsBoolean()) throw new IOException("Location unavailable");
                if(!Mist.SETTINGS.enabled(WEATHER)) return;
                String city=place.get("city").getAsString().strip();
                double lat=place.get("latitude").getAsDouble(), lon=place.get("longitude").getAsDouble();
                var current=request("https://api.open-meteo.com/v1/forecast?latitude="+lat+"&longitude="+lon
                        +"&current=temperature_2m,weather_code").getAsJsonObject("current");
                if (Mist.SETTINGS.enabled(WEATHER)) label=city+"  ·  "+Math.round(current.get("temperature_2m").getAsDouble())
                            +"°C  "+condition(current.get("weather_code").getAsInt());
                next=System.nanoTime()+TimeUnit.MINUTES.toNanos(20);
            } catch(Exception e) {
                label="Weather unavailable";
                next=System.nanoTime()+TimeUnit.MINUTES.toNanos(5);
            } finally {busy=false;}
        });
    }

    private static JsonObject request(String url) throws IOException {
        var connection=(HttpsURLConnection)URI.create(url).toURL().openConnection();
        connection.setConnectTimeout(4000);
        connection.setReadTimeout(5000);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("User-Agent","Mist/1.11");
        try(var stream=connection.getInputStream()) {
            return JsonParser.parseString(new String(stream.readNBytes(32768),StandardCharsets.UTF_8)).getAsJsonObject();
        } finally {connection.disconnect();}
    }

    static String condition(int code) {
        if(code==0) return "Clear";
        if(code<=3) return "Cloudy";
        if(code<=48) return "Fog";
        if(code<=57) return "Drizzle";
        if(code<=67 || code>=80 && code<=82) return "Rain";
        return code<=86?"Snow":"Thunderstorm";
    }
}
