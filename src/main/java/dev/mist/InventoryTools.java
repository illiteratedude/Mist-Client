package dev.mist;

import java.util.ArrayList;
import java.util.Comparator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class InventoryTools {
    private final ArrayList<Slot> slots=new ArrayList<>();
    private boolean collect;
    private int index;
    private boolean merging;

    private static int category(Slot slot) {
        ItemStack item=slot.getItem();
        if(item.isEmpty()) return 8;
        if(item.has(DataComponents.TOOL)) return 0;
        if(item.has(DataComponents.WEAPON)||item.has(DataComponents.KINETIC_WEAPON)
                ||item.getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem) return 1;
        if(item.has(DataComponents.EQUIPPABLE)) return 2;
        if(item.has(DataComponents.FOOD)) return 3;
        if(item.has(DataComponents.POTION_CONTENTS)) return 4;
        if(item.has(DataComponents.CONTAINER)) return 5;
        if(item.getItem() instanceof BlockItem) return 6;
        return 7;
    }

    private static final Comparator<Slot> ORDER=Comparator.comparingInt(InventoryTools::category)
            .thenComparingInt(s->BuiltInRegistries.ITEM.getId(s.getItem().getItem()))
            .thenComparingInt(s->s.getItem().getDamageValue())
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
        collect=take; merging=!take;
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
            if(merging) {
                if(dest.hasItem() && dest.getItem().getCount()<dest.getMaxStackSize(dest.getItem())) {
                    for(int j=slots.size()-1;j>=index;j--) {
                        Slot from=slots.get(j);
                        if(from.hasItem() && from.mayPickup(player)
                                && ItemStack.isSameItemSameComponents(dest.getItem(),from.getItem())) {
                            int before=dest.getItem().getCount();
                            move(menu,click,from,dest);
                            if(dest.getItem().getCount()>before) index--;
                            if(index==slots.size()) {index=0;merging=false;}
                            return;
                        }
                    }
                }
                if(index==slots.size()) {index=0;merging=false;}
                continue;
            }
            Slot source=dest;
            for(int j=index;j<slots.size();j++) {
                Slot other=slots.get(j);
                if (ORDER.compare(other,source)<0) source=other;
            }
            if (source==dest || !source.hasItem() || !source.mayPickup(player) || !dest.mayPickup(player)
                    || !dest.mayPlace(source.getItem()) || dest.hasItem() && !source.mayPlace(dest.getItem())) continue;
            move(menu,click,source,dest);
            return;
        }
    }

    private static void move(AbstractContainerMenu menu, Click click, Slot source, Slot dest) {
        click.run(source,ContainerInput.PICKUP);
        if (!menu.getCarried().isEmpty()) click.run(dest,ContainerInput.PICKUP);
        if (!menu.getCarried().isEmpty()) click.run(source,ContainerInput.PICKUP);
    }
}
