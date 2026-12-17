package dev.mist;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.WeakHashMap;
import static dev.mist.Settings.Option.ATTACKER;

public final class MobPulse {
    private static final WeakHashMap<Mob,Long> hits=new WeakHashMap<>();
    private static final WeakHashMap<LivingEntityRenderState,Float> pulses=new WeakHashMap<>();

    public static void start(Mob mob) {
        if (Mist.SETTINGS.enabled(ATTACKER) && visible(mob)) hits.put(mob,System.nanoTime());
    }

    private static boolean visible(Mob mob) {
        var mc=Minecraft.getInstance();
        return mc.player!=null && mc.level==mob.level() && mob.isAlive() && !mob.isInvisible()
                && WorldVisuals.visibleAtDistance(mc.player.distanceToSqr(mob)) && mc.player.hasLineOfSight(mob);
    }

    public static void extract(LivingEntity entity, LivingEntityRenderState state) {
        pulses.remove(state);
        if (!(entity instanceof Mob mob) || hits.isEmpty() || !Mist.SETTINGS.enabled(ATTACKER)) return;
        Long start=hits.get(mob);
        if (start==null) return;
        double t=(System.nanoTime()-start)/(1e9*Mist.SETTINGS.attackDuration);
        if (t>=1) { hits.remove(mob); return; }
        if (!visible(mob) || state.isInvisibleToPlayer) return;
        double wave=Mist.SETTINGS.reducedFlash ? .3 : .28+.72*Math.pow(Math.sin(t*Math.PI*2),2);
        pulses.put(state,(float)((1-t)*wave));
    }

    public static void draw(LivingEntityRenderState state, EntityModel<?> model, PoseStack stack, SubmitNodeCollector collector) {
        Float pulse=pulses.get(state);
        if (pulse==null) return;
        float strength=pulse*Mist.SETTINGS.alpha(ATTACKER);
        int tint=Mist.SETTINGS.rgb(ATTACKER,0xffdbac);
        model.root().visit(stack,(local,path,index,cube)->{
            stack.pushPose();
            stack.last().set(local);
            Vector3f camera=new Matrix4f(local.pose()).invertAffine().getTranslation(new Vector3f());
            collector.order(4).submitCustomGeometry(stack,RenderTypes.debugQuads(),(pose,out)->{
                AvatarEffects.shell(out,pose,cube,camera,.017f,WorldVisuals.color(strength*.79f,tint));
                AvatarEffects.shell(out,pose,cube,camera,.046f,WorldVisuals.color(strength*.32f,tint));
            });
            stack.popPose();
        });
    }
}
