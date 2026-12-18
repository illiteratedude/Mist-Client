package dev.mist.mixin;

import dev.mist.Mist;
import dev.mist.Settings;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ClientLevel.class)
abstract class RainSplashMixin {
    @Redirect(method = "tickWeatherEffects", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private void mist$replaceSplash(ClientLevel level, ParticleOptions particle, double x, double y, double z,
                                    double vx, double vy, double vz) {
        if (particle == ParticleTypes.RAIN && Mist.SETTINGS.enabled(Settings.Option.RAIN)) return;
        level.addParticle(particle, x, y, z, vx, vy, vz);
    }
}
