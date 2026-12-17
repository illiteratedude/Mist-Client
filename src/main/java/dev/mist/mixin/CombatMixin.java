package dev.mist.mixin;

import dev.mist.WorldVisuals;
import dev.mist.Feedback;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class CombatMixin {
    @Unique private int mist$lastTarget = -1;
    @Unique private long mist$lastHit;

    @Inject(method = "handleDamageEvent", at = @At("RETURN"))
    private void mist$damage(ClientboundDamageEventPacket packet, CallbackInfo callback) {
        Minecraft client = Minecraft.getInstance();
        if (!client.isSameThread() || client.player == null || client.level == null) return;
        if (packet.entityId() == client.player.getId() && client.level.getEntity(packet.sourceCauseId()) instanceof net.minecraft.world.entity.Mob attacker)
            dev.mist.MobPulse.start(attacker);
        Feedback.invalidate(packet.entityId());
        if (packet.sourceCauseId() != client.player.getId()) return;
        if (client.level.getEntity(packet.entityId()) instanceof LivingEntity victim && victim != client.player) {
            if (packet.sourceDirectId() != client.player.getId()) {
                WorldVisuals.focus(victim);
                return;
            }
            mist$lastTarget = victim.getId();
            mist$lastHit = client.level.getGameTime();
            WorldVisuals.impact(victim, false);
        }
    }

    @Inject(method = "handleEntityEvent", at = @At("RETURN"))
    private void mist$death(ClientboundEntityEventPacket packet, CallbackInfo callback) {
        var client = Minecraft.getInstance();
        if (client.level != null && client.isSameThread() && packet.getEventId() == EntityEvent.DEATH
                && packet.getEntity(client.level) instanceof LivingEntity entity) Feedback.death(entity);
    }

    @Inject(method = "handleAnimate", at = @At("RETURN"))
    private void mist$critical(ClientboundAnimatePacket packet, CallbackInfo callback) {
        if (packet.getAction() != ClientboundAnimatePacket.CRITICAL_HIT
                && packet.getAction() != ClientboundAnimatePacket.MAGIC_CRITICAL_HIT) return;
        Minecraft client = Minecraft.getInstance();
        if (client.level != null && client.isSameThread() && packet.getId() == mist$lastTarget
                && client.level.getGameTime() - mist$lastHit <= 3
                && client.level.getEntity(packet.getId()) instanceof LivingEntity victim) {
            WorldVisuals.impact(victim, true);
            mist$lastTarget = -1;
        }
    }
}
