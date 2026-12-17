package dev.mist.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.mist.Mist;
import dev.mist.Settings;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
abstract class FireMixin {
    @Inject(method="submitFire",at=@At("HEAD"))
    private static void mist$lower(PoseStack pose, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
        pose.pushPose();
        if (Mist.SETTINGS.enabled(Settings.Option.LOW_FIRE) && Mist.privateWorld())
            pose.translate(0,-.33f*(float)Mist.SETTINGS.fireDrop,0);
    }

    @Inject(method="submitFire",at=@At("RETURN"))
    private static void mist$restore(PoseStack pose, SubmitNodeCollector collector, TextureAtlasSprite sprite, CallbackInfo ci) {
        pose.popPose();
    }
}
