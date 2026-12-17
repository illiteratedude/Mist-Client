package dev.mist;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import static dev.mist.Settings.Option.XP;

final class Experience {
    private static LocalPlayer owner;
    private static int total, level, gain;
    private static long start;
    private static boolean levelUp;

    static void tick(Minecraft mc) {
        var p = mc.player;
        if (p == null) { owner=null; gain=0; return; }
        if (owner != p || !Mist.SETTINGS.enabled(XP)) {
            owner=p;
            gain=0;
        } else if (p.totalExperience > total) {
            long now=System.nanoTime();
            boolean chain=now-start<450_000_000L;
            gain=(chain?gain:0)+p.totalExperience-total;
            levelUp=p.experienceLevel>level || chain && levelUp;
            start=now;
        }
        total=p.totalExperience;
        level=p.experienceLevel;
    }

    static void draw(GuiGraphicsExtractor g,Minecraft mc) {
        var s=Mist.SETTINGS;
        if (gain<=0 || owner!=mc.player || !s.enabled(XP)) return;
        double t=(System.nanoTime()-start)/(1e9*s.xpDuration);
        if (t>=1) return;
        float fade=(float)Math.min(1,(1-t)*3)*s.alpha(XP);
        int color=WorldVisuals.color(fade,s.rgb(XP,0xc3efce));
        int x=g.guiWidth()/2, y=g.guiHeight()-88-(int)(10*(1-Math.pow(1-t,3)));
        String label="+"+gain+" XP"+(levelUp?"   ·   Lv "+level:"");
        int w=Ui.width(mc.font,label)+18;
        Ui.glass(g,x-w/2,y,w,16,Ui.glassColor(0x181d22,1,.85*fade),fade*.6,false);
        Ui.center(g,mc.font,label,x,y+4,color);
        if (s.reducedFlash) return;
        for (int i=0;i<12;i++) {
            double u=(t-i*.024)*1.5;
            if (u<=0 || u>=1) continue;
            int px=x+(int)((i%2==0?1:-1)*Math.sin(u*Math.PI)*(20+5*i));
            int py=y+16+(int)((g.guiHeight()-33-y-16)*u*u);
            int tint=WorldVisuals.color((float)(fade*Math.sin(Math.PI*u)),s.rgb(XP,0xc3efce));
            g.fill(px-1,py-1,px+1,py+1,tint);
        }
    }
}
