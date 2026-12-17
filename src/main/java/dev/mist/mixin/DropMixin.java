package dev.mist.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.mist.DropPose;
import dev.mist.Mist;
import dev.mist.Settings;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
abstract class DropMixin {
    @Inject(method="extractRenderState(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;F)V",at=@At("TAIL"))
    private void mist$extract(ItemEntity entity, ItemEntityRenderState state, float partial, CallbackInfo ci) {
        ((DropPose)state).mist$resting(entity.onGround());
    }

    @Inject(method="submit(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/PoseStack;rotate(Lcom/mojang/math/Axis;F)V",shift=At.Shift.AFTER))
    private void mist$tumble(ItemEntityRenderState state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        if (!Mist.SETTINGS.enabled(Settings.Option.PHYSICS)) return;
        var bounds = state.item.getModelBoundingBox();
        boolean flat = bounds.maxZ-bounds.minZ < .12;
        float bob = Mth.sin(state.ageInTicks/10f+state.bobOffset)*.1f+.1f;
        stack.rotate(Axis.YP,-ItemEntity.getSpin(state.ageInTicks,state.bobOffset));
        float angle = state.bobOffset;
        if (((DropPose)state).mist$resting()) {
            double lift = flat ? -bounds.minZ : -bounds.minY;
            stack.translate(0,lift + .022 + bounds.minY - .0625 - bob,0);
            stack.rotate(Axis.YP,angle);
            if (flat) stack.rotate(Axis.XP,-1.5707964f);
        } else {
            float turn = state.ageInTicks*(float)Mist.SETTINGS.tumble*.32f;
            stack.translate(0,-bob,0);
            stack.rotate(Axis.YP,angle + .63f*turn);
            stack.rotate(Axis.XP,turn);
        }
    }
}
