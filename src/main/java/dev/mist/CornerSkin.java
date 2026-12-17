package dev.mist;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

final class CornerSkin {
    private final Supplier<PlayerSkin> lookup;
    private Model.Simple body, hands;
    private PlayerModelType type;
    private PlayerSkin skin;
    private int center, lip, scale;

    CornerSkin(Minecraft mc) {
        lookup=mc.player==null ? mc.getSkinManager().createLookup(mc.getGameProfile(),false) : mc.player::getSkin;
    }

    private Model.Simple model(boolean armsOnly) {
        var layer=type==PlayerModelType.SLIM ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER;
        var root=Minecraft.getInstance().getEntityModels().bakeLayer(layer);
        for (String part : new String[]{"head","body","left_leg","right_leg"}) root.getChild(part).visible=!armsOnly;
        for (String part : new String[]{"left_arm","right_arm"}) {
            var arm=root.getChild(part);
            arm.xRot=-1.76f;
            arm.y=1.65f;
            arm.x*=1.11f;
        }
        return new Model.Simple(root,RenderTypes::entityTranslucent);
    }

    void behind(GuiGraphicsExtractor g,int right,int y,int mx,int my) {
        skin=lookup.get();
        if (type!=skin.model()) {
            type=skin.model();
            body=model(false);
            hands=model(true);
        }
        scale=Math.min(77,(int)((y-3)*1.66));
        center=right-scale*10/16-5;
        lip=y;
        var head=body.root().getChild("head");
        head.yRot=Math.clamp((center-mx)*.0011f,-.27f,.27f);
        head.xRot=Math.clamp((my-y)*.0007f,-.07f,.13f);
        draw(g,body,y);
    }

    void grip(GuiGraphicsExtractor g) {
        draw(g,hands,lip+9);
    }

    private void draw(GuiGraphicsExtractor g,Model.Simple model,int bottom) {
        int base=lip+Math.round(1.601f*scale);
        g.enableScissor(center-scale,0,center+scale,bottom);
        g.skin(model,skin.body().texturePath(),scale,0,0,-1.0625f,center-scale,base-3*scale,center+scale,base);
        g.disableScissor();
    }
}
