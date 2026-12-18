package dev.mist;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

public final class FreeCamera {
    private static LocalPlayer owner;
    private static Vec3 previous, position;
    private static float yaw, pitch;
    private static long lastStep;

    public static boolean active() {
        return owner!=null && !Mist.suspended && owner==Minecraft.getInstance().player
                && owner.isAlive() && Mist.privateWorld();
    }

    static void toggle() {
        if (owner!=null) { stop(); return; }
        var mc=Minecraft.getInstance();
        if (!Mist.privateWorld() || mc.player==null || !mc.player.isAlive() || mc.player.isPassenger()) {
            if(mc.player!=null) mc.gui.hud.setOverlayMessage(Ui.text("Freecam needs a private world on foot"),true);
            return;
        }
        owner=mc.player;
        previous=position=owner.getEyePosition();
        yaw=owner.getYRot();
        pitch=owner.getXRot();
        lastStep=System.nanoTime();
        if(owner.isUsingItem() && mc.gameMode!=null) mc.gameMode.releaseUsingItem(owner);
        if(mc.gameMode!=null) mc.gameMode.stopDestroyBlock();
    }

    static void stop() { owner=null; previous=position=null; }

    public static void turn(double dx,double dy) {
        yaw+=dx*.15;
        pitch=Math.clamp(pitch+(float)(dy*.15),-90,90);
    }

    static void tick(Minecraft mc) {
        if(owner==null) return;
        if(!active() || owner.isPassenger() || mc.getCameraEntity()!=owner) { stop(); return; }
        previous=position;
        lastStep=System.nanoTime();
        if(mc.gui.screen()!=null || mc.isPaused()) return;
        var o=mc.options;
        int forward=(o.keyUp.isDown()?1:0)-(o.keyDown.isDown()?1:0);
        int right=(o.keyRight.isDown()?1:0)-(o.keyLeft.isDown()?1:0);
        int up=(o.keyJump.isDown()?1:0)-(o.keyShift.isDown()?1:0);
        var move=Vec3.directionFromRotation(pitch,yaw).scale(forward)
                .add(Vec3.directionFromRotation(0,yaw+90).scale(right)).add(0,up,0);
        double speed=Mist.SETTINGS.flySpeed*(o.keySprint.isDown()?2:1)/20;
        var next=position.add(move.normalize().scale(speed));
        if(next.distanceToSqr(owner.getEyePosition())>48*48) {stop();return;}
        position=next;
    }

    public static Vec3 position() {
        return previous.lerp(position,Math.clamp((System.nanoTime()-lastStep)/50000000.0,0,1));
    }
    public static float yaw(){return yaw;}
    public static float pitch(){return pitch;}
}
