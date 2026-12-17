package dev.mist.mixin;

import dev.mist.Mist;
import dev.mist.Settings;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(GameRenderer.class)
abstract class PostEffectMixin {
    @Unique private static final Identifier[] mist$grades = mist$ids("grade");
    @Unique private static final Identifier[] mist$blooms = mist$ids("bloom");
    @Unique private static final Identifier[] mist$motion = mist$ids("motion");

    @Shadow public abstract List<Identifier> getRequestedPostEffects();

    @Inject(method = "update", at = @At("TAIL"))
    private void mist$cinematic(DeltaTracker delta, CallbackInfo callback) {
        if (Minecraft.getInstance().level == null) return;
        Settings s = Mist.SETTINGS;
        List<Identifier> effects = getRequestedPostEffects();
        int saturation = (int) Math.round(s.saturation * 8);
        if (s.enabled(Settings.Option.GRADE) && saturation < 8) effects.add(mist$grades[saturation]);
        int bloom = (int) Math.round(s.bloom * 8);
        if (s.enabled(Settings.Option.BLOOM) && bloom > 0) effects.add(mist$blooms[bloom - 1]);
        int history = (int)Math.round(s.blurStrength*8);
        if (s.enabled(Settings.Option.BLUR) && history > 0 && !s.reducedFlash) effects.add(mist$motion[history-1]);
    }

    @Unique
    private static Identifier[] mist$ids(String prefix) {
        Identifier[] ids = new Identifier[8];
        for (int i = 0; i < ids.length; i++) ids[i] = Mist.id(prefix + "_" + i);
        return ids;
    }
}
