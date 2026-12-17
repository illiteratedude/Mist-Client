package dev.mist.mixin;

import dev.mist.DropPose;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntityRenderState.class)
abstract class DropStateMixin implements DropPose {
    @Unique private boolean mist$ground;
    public boolean mist$resting() { return mist$ground; }
    public void mist$resting(boolean value) { mist$ground = value; }
}
