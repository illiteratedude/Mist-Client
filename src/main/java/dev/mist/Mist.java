package dev.mist;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.sdl.SDLScancode;

public final class Mist implements ClientModInitializer {
    public static volatile Settings SETTINGS = Settings.load();
    static KeyMapping menu;
    public static boolean suspended;
    public static float roll;

    static void unload() {
        FreeCamera.stop();
        Settings.save(SETTINGS);
        suspended=true;
        roll=0;
        Feedback.reset();
        Experience.reset();
        TerrainFx.reset();
        Rain.reset();
        MusicWidget.reset();
        NowPlaying.stop();
    }


    public static boolean privateWorld() {
        var server = net.minecraft.client.Minecraft.getInstance().getSingleplayerServer();
        return server != null && !server.isPublished();
    }

    public static boolean zoomHeld() {
        return privateWorld() && SETTINGS.enabled(Settings.Option.ZOOM) && MistKeys.zoom != null
                && MistKeys.zoom.isDown() && net.minecraft.client.Minecraft.getInstance().gui.screen() == null;
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("mist", path);
    }

    @Override
    public void onInitializeClient() {
        var category = KeyMapping.Category.register(id("general"));
        menu = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.mist.settings", SDLScancode.SDL_SCANCODE_RSHIFT, category));
        MistKeys.install();
        Hud.install();
        FoodStats.install();
        WorldVisuals.install();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!SETTINGS.migratedMenuKey) {
                SETTINGS.migratedMenuKey = true;
                if (menu.saveString().equals("key.keyboard.right.bracket")) {
                    menu.setKey(menu.getDefaultKey());
                    KeyMapping.resetMapping();
                    client.options.save();
                }
            }
            PolarTitle.tick(client);
            Playtime.tick(client);
            CityWeather.tick(client.gui.screen() instanceof MistScreen);
            if (suspended) {
                MistKeys.discardClicks();
                if (menu.consumeClick()) {
                    suspended=false;
                    client.gui.setScreen(new MistScreen());
                }
                return;
            }
            MistKeys.tick(client);
            FreeCamera.tick(client);
            float target=0;
            if(client.player!=null && client.gui.screen()==null && SETTINGS.enabled(Settings.Option.TILT)) {
                var o=client.options;
                target=(o.keyLeft.isDown()?1:0)-(o.keyRight.isDown()?1:0);
            }
            roll+=(target-roll)*.28f;
            NowPlaying.tick(client);
            while (menu.consumeClick()) {
                if (client.gui.screen() == null) {
                    client.gui.setScreen(new MistScreen());
                }
            }
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            NowPlaying.stop();
            Playtime.close();
            Settings.save(SETTINGS);
        });
    }
}
