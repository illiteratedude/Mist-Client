package dev.mist;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static dev.mist.Settings.Option.PREVIEW;

final class LaunchPreview {
    private static List<Vec3> path = List.of();
    static void update(Minecraft mc) {
        var s = Mist.SETTINGS;
        var player = mc.player;
        path = List.of();
        if (!s.enabled(PREVIEW) || !Mist.privateWorld() || player.isSpectator() || mc.gui.screen()!=null) return;
        boolean bow = player.isUsingItem() && player.getUseItem().is(Items.BOW);
        boolean ball = !player.isUsingItem() && (player.getMainHandItem().is(Items.SNOWBALL)
                || player.getOffhandItem().is(Items.SNOWBALL));
        if (!(bow && s.arrows || ball && s.thrown)) return;
        double speed = bow ? BowItem.getPowerForTime(player.getTicksUsingItem())*3 : 1.5;
        if (speed<.3) return;
        Vec3 p = player.getEyePosition().add(0,-.1,0);
        Vec3 velocity = player.getLookAngle().scale(speed);
        List<Vec3> points = new ArrayList<>();
        points.add(p);
        double remaining = s.previewLength;
        for (int i=0;i<40 && remaining>.01;i++) {
            double length = Math.min(velocity.length(),remaining);
            Vec3 next = p.add(velocity.normalize().scale(length));
            var hit = mc.level.clip(new ClipContext(p,next,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));
            points.add(hit.getLocation());
            if (hit.getType()!=HitResult.Type.MISS) break;
            p=next;
            velocity=velocity.scale(.99).add(0,bow?-.05:-.03,0);
            remaining-=length;
        }
        path=List.copyOf(points);
    }

    static void render(LevelRenderContext ctx) {
        var points = path;
        if (points.size()<2 || !Mist.privateWorld()) return;
        var camera = ctx.levelState().cameraRenderState.pos;
        var stack = ctx.poseStack();
        stack.pushPose();
        stack.translate(-camera.x,-camera.y,-camera.z);
        ctx.submitNodeCollector().order(6).submitCustomGeometry(stack,RenderTypes.linesTranslucentNoDepthWrite(),(pose,out)->{
            var s=Mist.SETTINGS;
            int rgb=s.rgb(PREVIEW,0xe6edf7);
            for (int i=1;i<points.size();i++) {
                Vec3 from=points.get(i-1),to=points.get(i);
                int pieces=1+(int)(from.distanceTo(to)*3);
                for (int j=0;j<pieces;j++) {
                    Vec3 a=from.lerp(to,j/(double)pieces),b=from.lerp(to,(j+.62)/pieces);
                    if (a.distanceToSqr(camera)<.22) continue;
                    WorldVisuals.line(out,pose,(float)a.x,(float)a.y,(float)a.z,(float)b.x,(float)b.y,(float)b.z,
                            WorldVisuals.color(s.alpha(PREVIEW)*.35f,0x15181f),4);
                    WorldVisuals.line(out,pose,(float)a.x,(float)a.y,(float)a.z,(float)b.x,(float)b.y,(float)b.z,
                            WorldVisuals.color(s.alpha(PREVIEW)*(.9f-.5f*i/points.size()),rgb),2.3f);
                }
            }
        });
        stack.popPose();
    }
}
