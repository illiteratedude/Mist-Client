package dev.mist.mixin;

import dev.mist.FreeCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class FreeCameraMixin {
    @Shadow private boolean detached;
    @Shadow protected abstract void setPosition(Vec3 position);
    @Shadow protected abstract void setRotation(float yaw,float pitch);

    @Inject(method="alignWithEntity",at=@At("TAIL"))
    private void mist$camera(float partial,CallbackInfo ci) {
        if(!FreeCamera.active()) return;
        detached=true;
        setRotation(FreeCamera.yaw(),FreeCamera.pitch());
        setPosition(FreeCamera.position());
    }
}
