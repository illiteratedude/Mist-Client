package dev.mist;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import static dev.mist.NowPlaying.Control.*;

public final class MusicWidget {
    private static Hud.Bounds bounds;
    private static final NowPlaying.Control[] controls={Previous,PlayPause,Next};

    static void reset() { bounds=null; }

    static void draw(GuiGraphicsExtractor g,Hud.Bounds b,NowPlaying.Track track) {
        bounds=b;

        int x=b.x(),y=b.y();

        for (int i=0;i<3;i++) {
            int left=x+5+i*50;
            boolean enabled=NowPlaying.available(controls[i]);
            var icon=i==0?Ui.Glyph.PREV:i==2?Ui.Glyph.NEXT:track.playing()?Ui.Glyph.PAUSE:Ui.Glyph.PLAY;
            int size=i==1?12:10;
            icon.draw(g,left+24-size/2,y+40-size/2,size,Mist.SETTINGS.hudColor(Settings.Option.NOW_PLAYING,enabled?Ui.TEXT:0x88ffffff));
        }
        if (track.progress()>=0) {
            Ui.progress(g,x+6,y+28,b.w()-12,2,track.progress(),Mist.SETTINGS.hudTint(Settings.Option.NOW_PLAYING,Ui.TEXT));
            if (NowPlaying.available(Seek))
                Ui.Glyph.DOT.draw(g,x+4+(int)Math.round(track.progress()*(b.w()-12)),y+27,4,Mist.SETTINGS.hudColor(Settings.Option.NOW_PLAYING,Ui.TEXT));
        }
    }

    public static boolean click(MouseButtonEvent e) {
        var b=bounds;
        if (b==null || e.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || !b.contains(e.x(),e.y()) || Minecraft.getInstance().gui.hud.isHidden()) return false;
        double dx=e.x()-b.x()-5,dy=e.y()-b.y();
        if (dy>=25 && dy<34 && NowPlaying.available(Seek)) {
            NowPlaying.control(Seek,Math.clamp((dx-1)/(b.w()-12),0,1));
            return true;
        }
        if (dy>=34 && dy<47 && dx>=0 && dx<150 && dx%50<48) {
            NowPlaying.control(controls[(int)dx/50],0);
            return true;
        }
        return false;
    }
}
