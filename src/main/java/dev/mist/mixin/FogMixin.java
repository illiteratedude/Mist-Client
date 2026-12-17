package dev.mist.mixin;

import dev.mist.Mist;
import dev.mist.Settings;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FogRenderer.class)
abstract class FogMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void mist$fog(Camera camera, int chunks, DeltaTracker delta, float darkness,
                          ClientLevel level, CallbackInfoReturnable<FogData> callback) {
        Settings settings = Mist.SETTINGS;
        if (!settings.enabled(Settings.Option.FOG) || settings.fog <= 0 || level.dimension() != Level.OVERWORLD) return;
        FogType type = camera.getFluidInCamera();
        if (type != FogType.NONE && type != FogType.ATMOSPHERIC) return;
        if (camera.entity() instanceof LivingEntity entity && (entity.hasEffect(MobEffects.BLINDNESS)
                || entity.hasEffect(MobEffects.DARKNESS))) return;
        FogData fog = callback.getReturnValue();
        float strength = (float) settings.fog * settings.alpha(Settings.Option.FOG);
        if (strength <= 0) return;
        int rgb = settings.rgb(Settings.Option.FOG, Math.round(settings.atmosphere.red * 255) << 16
                | Math.round(settings.atmosphere.green * 255) << 8 | Math.round(settings.atmosphere.blue * 255));
        float range = Mth.lerp(strength, 110, 17);
        fog.environmentalEnd = Math.min(fog.environmentalEnd, range);
        fog.environmentalStart = Math.min(fog.environmentalStart, fog.environmentalEnd * (1 - 0.88f * strength));
        fog.skyEnd = Math.min(fog.skyEnd, range * 1.65f);
        fog.cloudEnd = Math.min(fog.cloudEnd, range * 2.4f);
        float gray = fog.color.x * 0.2126f + fog.color.y * 0.7152f + fog.color.z * 0.0722f;
        fog.color.x = Mth.lerp(strength * 0.91f, fog.color.x, gray * (rgb >> 16) / 255f);
        fog.color.y = Mth.lerp(strength * 0.91f, fog.color.y, gray * (rgb >> 8 & 255) / 255f);
        fog.color.z = Mth.lerp(strength * 0.91f, fog.color.z, gray * (rgb & 255) / 255f);
    }
}
