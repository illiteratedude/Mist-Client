package dev.mist;

import static dev.mist.Settings.Option.FOOD_STATS;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;

final class FoodStats {
    static void install() {
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register(
            (stack, context, flags, lines) -> {
                if (!Mist.SETTINGS.hudVisible(FOOD_STATS))
                    return;
                var food = stack.get(DataComponents.FOOD);
                if (food != null)
                    lines.add(Ui.text("+" + food.nutrition() + " hunger   +"
                        + (Math.round(food.saturation() * 10) / 10f) + " saturation"));
            });
    }
    static void draw(GuiGraphicsExtractor g, Minecraft client) {
        var player = client.player;
        if (client.gameMode == null || !client.gameMode.canHurtPlayer() || player.isPassenger())
            return;
        var food = player.getFoodData();
        var held = player.getMainHandItem().get(DataComponents.FOOD);
        if (held == null)
            held = player.getOffhandItem().get(DataComponents.FOOD);
        int hunger = food.getFoodLevel();
        float saturation = food.getSaturationLevel();
        int after = held == null ? hunger : Math.min(20, hunger + held.nutrition());
        float full = held == null ? saturation : Math.min(after, saturation + held.saturation());
        int x = g.guiWidth() / 2 + 10, y = g.guiHeight() - 39;
        var s = Mist.SETTINGS;
        for (int i = 0; i < 10; i++) {
            int left = x + (9 - i) * 8;
            float sat = Math.clamp(saturation - 2 * i, 0, 2);
            int width = Math.round(3.5f * sat);
            int projected = Math.round(3.5f * Math.clamp(full - 2 * i, 0, 2));
            if (projected > width)
                g.fill(left + width, y - 4, left + projected, y - 2, s.hudColor(FOOD_STATS, 0x99ffe392));
            if (width > 0)
                g.fill(left, y - 4, left + width, y - 2, s.hudTint(FOOD_STATS, 0xffffbd56));
            int gain = Math.clamp(after - 2 * i, 0, 2) - Math.clamp(hunger - 2 * i, 0, 2);
            if (gain > 0)
                g.fill(left + 7 - gain * 3, y, left + 7, y + 7, s.hudColor(FOOD_STATS, 0x8879ed9c));
        }
    }
}
