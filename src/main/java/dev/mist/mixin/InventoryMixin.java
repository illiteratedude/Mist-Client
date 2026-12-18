package dev.mist.mixin;

import dev.mist.Mist;
import dev.mist.Settings;
import dev.mist.Brand;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
abstract class InventoryMixin {
    @Inject(method = "extractLabels", at = @At("TAIL"))
    private void mist$brand(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (Mist.SETTINGS.hudVisible(Settings.Option.LOGO))
            Brand.draw(graphics, 129, 58, Mist.SETTINGS.hudTint(Settings.Option.LOGO, 0xff40434b));
    }
}
