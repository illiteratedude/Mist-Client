package dev.mist;

import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class InventoryTools {
    private final ArrayList<Slot> slots=new ArrayList<>();
    private boolean collect;
    private int index;
    private static final Comparator<Slot> ORDER=Comparator
            .comparing((Slot s)->!s.hasItem())
            .thenComparing(s->s.getItem().getHoverName().getString(),String.CASE_INSENSITIVE_ORDER)
            .thenComparingInt(s->-s.getItem().getCount());

    public boolean busy() { return index<slots.size(); }
    public void stop() { slots.clear(); index=0; }

    private boolean button(GuiGraphicsExtractor g,int x,int y,int width,String label,double mx,double my) {
        boolean hover=mx>=x && mx<x+width && my>=y && my<y+12;
        if (g!=null) {
            var font=Minecraft.getInstance().font;
            int color=hover?0xff090a0d:0xff393c43;
            var glyph=label.equals("Sort")?Ui.Glyph.SORT:label.equals("Stop")?Ui.Glyph.STOP:Ui.Glyph.COLLECT;
            int start=x+width-Ui.width(font,label)-1;
            glyph.draw(g,start-12,y+1,9,color);
            Ui.text(g,font,label,start,y+2,color);
            if (hover) g.fill(start-12,y+11,x+width,y+12,0x99000000);
        }
        return hover;
    }

    public boolean controls(AbstractContainerMenu menu,GuiGraphicsExtractor g,int x,int y,int height,double mx,double my) {
        if (!Mist.SETTINGS.enabled(Settings.Option.INVENTORY_TOOLS)) return false;
        var player=Minecraft.getInstance().player;
        if (player==null || player.isSpectator() || player.containerMenu!=menu) return false;
        boolean chest=menu instanceof ChestMenu || menu instanceof ShulkerBoxMenu;
        if (!chest && !(menu instanceof InventoryMenu)) return false;
        boolean take=chest && button(g,x+99,y+3,70,busy()&&collect?"Stop":"Collect all",mx,my);
        boolean sort=button(g,x+126,y+height-95,43,busy()&&!collect?"Stop":"Sort",mx,my);
        if (g!=null || (!take && !sort)) return false;
        if (busy()) { stop(); return true; }
        if (!menu.getCarried().isEmpty()) return true;
        stop();
        collect=take;
        for(var slot:menu.slots) {
            boolean own=slot.container==player.getInventory();
            int id=slot.getContainerSlot();
            if ((take?!own:own && id>=9 && id<36) && slot.isActive() && !slot.isFake()) slots.add(slot);
        }
        return true;
    }

    public interface Click { void run(Slot slot,ContainerInput mode); }

    public void tick(AbstractContainerMenu menu,Click click) {
        var player=Minecraft.getInstance().player;
        if (!Mist.SETTINGS.enabled(Settings.Option.INVENTORY_TOOLS) || player==null || player.containerMenu!=menu || player.isSpectator() || !menu.getCarried().isEmpty()) {
            stop();
            return;
        }
        while (busy()) {
            Slot dest=slots.get(index++);
            if (collect) {
                if (!dest.hasItem() || !dest.mayPickup(player)) continue;
                click.run(dest,ContainerInput.QUICK_MOVE);
                return;
            }
            Slot source=dest;
            for(int j=index;j<slots.size();j++) {
                Slot other=slots.get(j);
                if (ORDER.compare(other,source)<0) source=other;
            }
            if (source==dest || !source.hasItem() || !source.mayPickup(player) || !dest.mayPickup(player)
                    || !dest.mayPlace(source.getItem()) || dest.hasItem() && !source.mayPlace(dest.getItem())) continue;
            click.run(source,ContainerInput.PICKUP);
            if (!menu.getCarried().isEmpty()) click.run(dest,ContainerInput.PICKUP);
            if (!menu.getCarried().isEmpty()) click.run(source,ContainerInput.PICKUP);
            return;
        }
    }
}
