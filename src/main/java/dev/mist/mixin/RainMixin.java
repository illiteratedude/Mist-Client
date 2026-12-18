package dev.mist.mixin;

import dev.mist.Mist;
import dev.mist.Settings;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WeatherEffectRenderer.class)
abstract class RainMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void mist$replaceRain(ClientLevel level, float partialTick, Vec3 camera,
                                  WeatherRenderState weather, CallbackInfo ci) {
        // Keep snowfall and the world's actual precipitation for sounds and puddle simulation.
        if (Mist.SETTINGS.enabled(Settings.Option.RAIN)) weather.rainColumns.clear();
    }
}
