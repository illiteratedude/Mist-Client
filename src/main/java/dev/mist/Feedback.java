package dev.mist;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static dev.mist.Settings.Option.*;

public final class Feedback {
    private record Strike(long tick,int count,int id) {}
    private record Finale(long tick,Vec3 pos) {}
    private static final HashMap<Integer,Long> recent = new HashMap<>();
    private static final ArrayDeque<Finale> endings = new ArrayDeque<>();
    private static Strike strike;

    static void reset() {
        recent.clear();
        endings.clear();
        strike = null;
    }

    static void tick(long time) {
        recent.values().removeIf(t -> time-t>6);
        while (!endings.isEmpty() && time-endings.getFirst().tick>=26) endings.removeFirst();
    }

    static void hit(long tick,int count,int id) {
        recent.put(id,tick);
        strike = new Strike(tick,count,id);
    }

    public static void invalidate(int id) { recent.remove(id); }

    public static void death(LivingEntity victim) {
        var mc = Minecraft.getInstance();
        Long hit = recent.remove(victim.getId());
        if (hit == null || mc.player == null || mc.level == null || !Mist.SETTINGS.enabled(FINISH)
                || victim.isInvisible() || !mc.player.hasLineOfSight(victim)) return;
        long tick = mc.level.getGameTime();
        if (tick-hit>6 || tick<hit) return;
        if (endings.size()>=8) endings.removeFirst();
        endings.addLast(new Finale(tick,victim.position().add(0,.1,0)));
    }

    static void render(LevelRenderContext ctx) {
        if (endings.isEmpty() || !Mist.SETTINGS.enabled(FINISH)) return;
        var list = List.copyOf(endings);
        var level = ctx.levelState();
        double time = level.gameTime+(double)level.worldPartialTicks;
        var stack = ctx.poseStack();
        var camera = level.cameraRenderState.pos;
        stack.pushPose();
        stack.translate(-camera.x,-camera.y,-camera.z);
        ctx.submitNodeCollector().order(8).submitCustomGeometry(stack,RenderTypes.linesTranslucentNoDepthWrite(),(pose,out)->{
            var s = Mist.SETTINGS;
            for (var end : list) {
                double age = Math.clamp((time-end.tick)/26.0,0,1);
                float alpha = (float)((1-age)*s.alpha(FINISH)*(s.reducedFlash?.45:1));
                int tint = WorldVisuals.color(alpha,s.rgb(FINISH,s.accent()));
                float x=(float)end.pos.x,y=(float)end.pos.y,z=(float)end.pos.z;
                WorldVisuals.arc(out,pose,x,y,z,(float)Math.sqrt(age)*1.6f,0,Math.PI*2,56,0,1.5707964f,tint,2.4f);
                int n = s.reducedFlash ? 12 : 32;
                for (int i=0;i<n;i++) {
                    double phase = i*2.399963;
                    double lift = age*(1.9+1.3*(i%7)/6);
                    double a = phase+age*(s.finale==Settings.Finale.VORTEX?9:2);
                    double r = switch(s.finale) {
                        case ASCENT -> .7*(1-age)+.12;
                        case NOVA -> (1-Math.pow(1-age,3))*(.8+.31*(i%4));
                        case VORTEX -> .22+age*.84;
                    };
                    if (s.finale==Settings.Finale.NOVA) lift=.42+lift-1.6*age*age;
                    float dx=(float)(r*Math.cos(a)),dz=(float)(r*Math.sin(a)),dy=(float)lift;
                    float speed=s.finale==Settings.Finale.VORTEX?.22f:.055f;
                    WorldVisuals.line(out,pose,x+dx,y+dy,z+dz,x+dx-speed*dz,y+dy+.18f,z+dz+speed*dx,tint,2.2f);
                }
            }
        });
        stack.popPose();
    }

    static void screen(GuiGraphicsExtractor g,float partial) {
        var mc=Minecraft.getInstance();
        if (strike==null || mc.level==null || mc.player==null || mc.gui.hud.isHidden()) return;
        var s=Mist.SETTINGS;
        double ticks=mc.level.getGameTime()-strike.tick+partial;
        if (ticks<0 || ticks>32) return;
        int x=g.guiWidth()/2,y=g.guiHeight()/2;
        if (s.enabled(STREAK) && ticks<24) {
            String text=strike.count+(strike.count==1?" hit":" hits");
            int width=Ui.width(mc.font,text)+14;
            double fade=Math.min(1,(24-ticks)/7)*s.alpha(STREAK);
            Ui.glass(g,x-width/2,y+26,width,16,Ui.glassColor(0x191c24,1,.77*fade),.42*fade,false);
            Ui.center(g,mc.font,text,x,y+30,WorldVisuals.color((float)fade,s.rgb(STREAK,Ui.TEXT)));
        }
        double age=ticks/(20*s.burstTime);
        if (age>=1) return;
        float fade=(float)((1-age)*(s.reducedFlash?.35:1));
        double radius=Math.min(x,y)*(.26+.75*s.burstSize);
        double travel=1-Math.pow(1-age,3);
        if (s.enabled(HALO)) {
            int color=WorldVisuals.color(fade*s.alpha(HALO)*.8f,s.rgb(HALO,s.accent()));
            for(int i=0;i<96;i++) {
                double a=i*Math.PI/48+age*.3;
                if(i%24>18) continue;
                double r=10+travel*radius*.55;
                int u=x+(int)(r*Math.cos(a)),v=y+(int)(r*Math.sin(a));
                g.fill(u,v,u+2,v+1,color);
            }
        }
        if (s.enabled(BURST)) shards(g,x,y,radius,travel,fade,strike.id);
    }

    static void shards(GuiGraphicsExtractor g,int x,int y,double radius,double travel,float fade,int seed) {
        var s=Mist.SETTINGS;
        int tint=s.rgb(BURST,s.accent());
        int count=(int)((8+50*s.burstCount)*(s.reducedFlash?.48:1));
        for (int i=0;i<count;i++) {
            double a=seed+i*2.399963+travel*.14;
            double distance=9+radius*(.37+.63*(i%9)/8)*travel;
            double c=Math.cos(a),sn=Math.sin(a);
            for (int j=0;j<6;j++) {
                double r=distance*(1-j*.029);
                int u=x+(int)(c*r),v=y+(int)(sn*r*.83);
                int color=WorldVisuals.color(fade*(1-j*.15f)*s.alpha(BURST),tint);
                int size=j==0 && i%4==0?3:1;
                g.fill(u,v,u+size,v+size,color);
            }
        }
    }
}
