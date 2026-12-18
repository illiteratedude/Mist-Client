package dev.mist;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;

import static dev.mist.Settings.Option.XP;

final class Experience {
    private record Point(Vec3 pos,long tick) {}
    private static final HashMap<Integer,ArrayDeque<Point>> paths=new HashMap<>();
    private static List<List<Point>> trails=List.of();

    static void reset() {
        paths.clear();
        trails=List.of();
    }

    static void tick(Minecraft mc,long now) {
        if (!Mist.SETTINGS.enabled(XP)) { reset(); return; }
        double age=Mist.SETTINGS.xpDuration*20;
        for(var path:paths.values())
            while(!path.isEmpty() && now-path.getFirst().tick>=age) path.removeFirst();
        paths.values().removeIf(ArrayDeque::isEmpty);
        for(var orb:mc.level.getEntitiesOfClass(ExperienceOrb.class,mc.player.getBoundingBox().inflate(24))) {
            if(orb.isInvisible() || orb.getDeltaMovement().lengthSqr()<.0001) continue;
            if(paths.size()>=128 && !paths.containsKey(orb.getId())) continue;
            var path=paths.computeIfAbsent(orb.getId(),id->new ArrayDeque<>());
            var pos=orb.position().add(0,orb.getBbHeight()*.5,0);
            if(!path.isEmpty()) {
                var last=path.getLast();
                if(last.tick==now || pos.distanceToSqr(last.pos)<.0001) continue;
                if(pos.distanceToSqr(last.pos)>9 || now-last.tick>3) path.clear();
            }
            path.addLast(new Point(pos,now));
        }
        trails=paths.isEmpty()?List.of():paths.values().stream().filter(p->p.size()>1).map(List::copyOf).toList();
    }

    static void render(LevelRenderContext ctx) {
        var snapshot=trails;
        var s=Mist.SETTINGS;
        if(!s.enabled(XP)||snapshot.isEmpty()) return;
        var camera=ctx.levelState().cameraRenderState.pos;
        double now=ctx.levelState().gameTime+(double)ctx.levelState().worldPartialTicks;
        var stack=ctx.poseStack();
        stack.pushPose();
        stack.translate(-camera.x,-camera.y,-camera.z);
        ctx.submitNodeCollector().order(6).submitCustomGeometry(stack,RenderTypes.linesTranslucentNoDepthWrite(),(pose,out)->{
            for(var path:snapshot) for(int i=1;i<path.size();i++) {
                var a=path.get(i-1); var b=path.get(i);
                float t=(float)Math.clamp(1-(now-b.tick)/(20*s.xpDuration),0,1);
                float fade=t*t*s.alpha(XP);
                if(fade<.01f) continue;
                TerrainFx.stroke(out,pose,a.pos,b.pos,WorldVisuals.color(.25f*fade,s.rgb(XP,0x68ffb2)),5*t);
                TerrainFx.stroke(out,pose,a.pos,b.pos,WorldVisuals.color(fade,s.rgb(XP,0xd7ff85)),2*t);
            }
        });
        stack.popPose();
    }
}
