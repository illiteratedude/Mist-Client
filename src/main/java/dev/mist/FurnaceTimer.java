package dev.mist;

import dev.mist.mixin.FurnaceAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import static dev.mist.Settings.Option.FURNACE;

public final class FurnaceTimer {
    public static void draw(GuiGraphicsExtractor g, AbstractFurnaceMenu menu,int left,int top) {
        if (!Mist.SETTINGS.hudVisible(FURNACE)) return;
        var stack=menu.getSlot(0).getItem();
        if (stack.isEmpty()) return;
        var data=((FurnaceAccess)menu).mist$data();
        int elapsed=data.get(2), period=data.get(3);
        var font=Minecraft.getInstance().font;
        String label="Idle";
        if (!menu.isLit()) label="No heat";
        else if (elapsed>0 && period>0) {
            int ticks=Math.max(0,period-elapsed);
            label=((ticks+1)/20)+"."+((ticks+1)/2%10)+"s";
            if (Mist.SETTINGS.stackEstimate && stack.getCount()>1) {
                int seconds=(ticks+period*(stack.getCount()-1)+19)/20;
                label+="   ~"+seconds/60+":"+(seconds%60<10?"0":"")+seconds%60;
            }
        }
        int width=Ui.width(font,label)+12;
        int x=left+117-width/2, y=top+54;
        Ui.rounded(g,x,y,width,14,Mist.SETTINGS.hudColor(FURNACE,0xe624262c));
        Ui.center(g,font,label,x+width/2,y+2,Mist.SETTINGS.hudTint(FURNACE,Ui.TEXT));
        if (menu.isLit() && elapsed>0) Ui.progress(g,x+5,y+12,width-10,1,menu.getBurnProgress(),Mist.SETTINGS.hudColor(FURNACE,0xffffd6a1));
    }
}
