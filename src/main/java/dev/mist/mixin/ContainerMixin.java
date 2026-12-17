package dev.mist.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.mist.FurnaceTimer;
import dev.mist.Mist;
import dev.mist.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
abstract class ContainerMixin {
    @Shadow @Final protected AbstractContainerMenu menu;
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow protected boolean isQuickCrafting;
    @Shadow protected abstract void slotClicked(Slot slot,int id,int button,ContainerInput mode);
    @Shadow private Slot getHoveredSlot(double x,double y) { throw new AssertionError(); }
    @Unique private Slot mist$last;
    @Unique private final dev.mist.InventoryTools mist$tools=new dev.mist.InventoryTools();
    @Shadow @Final protected int imageHeight;

    @Inject(method="tick",at=@At("HEAD"))
    private void mist$work(CallbackInfo ci) {
        if (mist$tools.busy()) mist$tools.tick(menu,(slot,mode)->slotClicked(slot,slot.index,0,mode));
    }
    @Unique private boolean mist$button;
    @Unique private boolean mist$placing, mist$moving;

    @Unique private boolean mist$enabled() {
        var player=Minecraft.getInstance().player;
        return Mist.SETTINGS.enabled(Settings.Option.MOUSE) && player!=null && !player.isSpectator()
                && player.containerMenu==menu && !isQuickCrafting
                && !((Object)this instanceof CreativeModeInventoryScreen);
    }

    @Unique private static boolean mist$fits(Slot slot,ItemStack stack) {
        return slot!=null && slot.isActive() && !slot.isFake() && slot.mayPlace(stack)
                && (!slot.hasItem() || ItemStack.isSameItemSameComponents(slot.getItem(),stack)
                && slot.getItem().getCount()<slot.getMaxStackSize(stack));
    }

    @Inject(method="mouseClicked",at=@At("HEAD"),cancellable=true)
    private void mist$press(MouseButtonEvent e,boolean twice,CallbackInfoReturnable<Boolean> ci) {
        if (!((Object)this instanceof CreativeModeInventoryScreen) && !isQuickCrafting && e.button()==InputConstants.MOUSE_BUTTON_LEFT
                && mist$tools.controls(menu,null,leftPos,topPos,imageHeight,e.x(),e.y())) {
            mist$button=true; ci.setReturnValue(true); return;
        }
        mist$tools.stop();
        mist$moving=mist$placing=false;
        if (!mist$enabled()) return;
        mist$last=getHoveredSlot(e.x(),e.y());
        if (mist$last==null || mist$last.isFake()) return;
        var held=menu.getCarried();
        if (e.hasShiftDown() && held.isEmpty() && Mist.SETTINGS.shiftDrag && e.button()==InputConstants.MOUSE_BUTTON_LEFT) {
            mist$moving=true;
        } else if (!e.hasShiftDown() && !held.isEmpty() && Mist.SETTINGS.rightDrag
                && e.button()==InputConstants.MOUSE_BUTTON_RIGHT && mist$fits(mist$last,held)) {
            mist$placing=true;
            slotClicked(mist$last,mist$last.index,1,ContainerInput.PICKUP);
            ci.setReturnValue(true);
        }
    }

    @Inject(method="mouseDragged",at=@At("HEAD"),cancellable=true)
    private void mist$drag(MouseButtonEvent e,double dx,double dy,CallbackInfoReturnable<Boolean> ci) {
        if (mist$button) { ci.setReturnValue(true); return; }
        if ((!mist$placing && !mist$moving) || !mist$enabled()) return;
        Slot slot=getHoveredSlot(e.x(),e.y());
        if (slot!=null && slot!=mist$last && slot.isActive() && !slot.isFake()) {
            var held=menu.getCarried();
            if (mist$placing && !held.isEmpty() && mist$fits(slot,held))
                slotClicked(slot,slot.index,1,ContainerInput.PICKUP);
            else if (mist$moving && e.hasShiftDown() && held.isEmpty() && slot.hasItem()
                    && slot.mayPickup(Minecraft.getInstance().player) && !(slot instanceof ResultSlot))
                slotClicked(slot,slot.index,0,ContainerInput.QUICK_MOVE);
        }
        mist$last=slot;
        ci.setReturnValue(true);
    }

    @Inject(method="mouseReleased",at=@At("HEAD"),cancellable=true)
    private void mist$release(MouseButtonEvent e,CallbackInfoReturnable<Boolean> ci) {
        if (mist$button) { mist$button=false; ci.setReturnValue(true); return; }
        if (mist$placing) ci.setReturnValue(true);
        mist$moving=mist$placing=false;
        mist$last=null;
    }

    @Inject(method="mouseScrolled",at=@At("HEAD"),cancellable=true)
    private void mist$wheel(double x,double y,double horizontal,double vertical,CallbackInfoReturnable<Boolean> ci) {
        if (!mist$enabled() || !Mist.SETTINGS.wheelTransfer || vertical==0 || !menu.getCarried().isEmpty()
                || !(menu instanceof ChestMenu || menu instanceof HopperMenu || menu instanceof ShulkerBoxMenu)) return;
        Slot hovered=getHoveredSlot(x,y);
        if (hovered==null || !hovered.hasItem() || hovered.isFake()) return;
        var player=Minecraft.getInstance().player;
        var item=hovered.getItem().copy();
        boolean send=vertical<0;
        Slot candidate=null;
        for (var other:menu.slots) {
            if (other.container==hovered.container || other.isFake() || !other.isActive()) continue;
            if (send && mist$fits(other,item)) {
                if (candidate==null) candidate=other;
                if (other.hasItem()) { candidate=other; break; }
            } else if (!send && ItemStack.isSameItemSameComponents(item,other.getItem())
                    && mist$fits(hovered,item) && other.mayPickup(player)) { candidate=other; break; }
        }
        if (candidate==null) return;
        Slot from=send?hovered:candidate, to=send?candidate:hovered;
        if (!from.mayPickup(player) || !from.mayPlace(item)) return;
        slotClicked(from,from.index,0,ContainerInput.PICKUP);
        if (ItemStack.isSameItemSameComponents(menu.getCarried(),item)) {
            slotClicked(to,to.index,1,ContainerInput.PICKUP);
            if (!menu.getCarried().isEmpty()) slotClicked(from,from.index,0,ContainerInput.PICKUP);
        }
        ci.setReturnValue(true);
    }

    @Inject(method="extractContents",at=@At("TAIL"))
    private void mist$timer(GuiGraphicsExtractor graphics,int mx,int my,float delta,CallbackInfo ci) {
        if (!((Object)this instanceof CreativeModeInventoryScreen)) mist$tools.controls(menu,graphics,leftPos,topPos,imageHeight,mx,my);
        if (menu instanceof AbstractFurnaceMenu furnace) FurnaceTimer.draw(graphics,furnace,leftPos,topPos);
    }
}
