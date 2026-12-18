package dev.mist;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.sounds.SoundManager;

final class GlassButton extends Button {
    private int nav=-1;
    private float navScale;
    private int iconWidth;
    GlassButton navigation(int id,boolean icons,float scale) {
        nav=id;
        navScale=scale;
        iconWidth=icons?12:0;
        return this;
    }

    private static final net.minecraft.resources.Identifier[] ICONS=new net.minecraft.resources.Identifier[12];
    static {
        for(int i=0;i<ICONS.length;i++) ICONS[i]=Mist.id("minimal/nav"+i);
    }
    static void icon(GuiGraphicsExtractor g,int id,int x,int y,int color) {
        g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,ICONS[id],x-1,y-1,9,9,color);
    }

    private boolean emphasis;
    private double knobPosition;
    private boolean toggle;
    private final int tint;
    private double heat;
    private long previous;

    GlassButton(int x, int y, int w, int h, String label, boolean emphasis, Runnable action) {
        this(x, y, w, h, label, emphasis, 0, action);
    }

    GlassButton(int x, int y, int w, int h, String label, boolean emphasis, int tint, Runnable action) {
        super(x, y, w, h, Ui.text(label), button -> action.run(), DEFAULT_NARRATION);
        this.emphasis = emphasis;
        this.tint = tint;
        this.knobPosition = emphasis ? 1 : 0;
    }

    static GlassButton toggle(int x,int y,int width,boolean initial,Runnable change) {
        var button = new GlassButton(x,y,width,19,initial ? "On" : "Off",initial,change);
        button.toggle = true;
        return button;
    }

    @Override
    public void onPress(net.minecraft.client.input.InputWithModifiers input) {
        super.onPress(input);
        if (toggle) {
            emphasis = !emphasis;
            setMessage(Ui.text(emphasis ? "On" : "Off"));
        }
    }

    @Override
    public void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
        int base = tint != 0 ? tint : emphasis ? Mist.SETTINGS.accent() : 0x555a67;
        boolean hover = isHovered || isFocused();
        long now = System.nanoTime();
        double amount = Mist.SETTINGS.animation == 0 ? 1 : 1 - Math.exp(-(now-previous)/(120000000.0*Mist.SETTINGS.animation));
        previous = now;
        heat += ((hover ? 1 : 0)-heat)*amount;
        if (nav>=0) {
            if (heat>.01) Ui.rounded(g,getX(),getY(),width,height,((int)(18*heat)<<24)|0xffffff);
            int color=emphasis||hover?Ui.TEXT:Ui.MUTED;
            var font=Minecraft.getInstance().font;
            float scale=navScale;
            int left=getX()+Math.round((width-iconWidth-font.width(getMessage())*scale)*.5f);
            if(iconWidth>0) icon(g,nav,left,getY()+(height-7)/2,emphasis?Mist.SETTINGS.accent():color);
            g.pose().pushMatrix();
            g.pose().translate(left+iconWidth,getY()+(height-8*scale)/2).scale(scale);
            g.text(font,getMessage(),0,0,color,false);
            g.pose().popMatrix();
            return;
        }
        if (toggle) {
            knobPosition += ((emphasis ? 1 : 0) - knobPosition) * amount;
            int right=getRight()-3;
            Ui.Glyph.PILL.draw(g,right-24,getY()+3,12,emphasis?base:hover?0xff60646b:0xff44464d);
            Ui.Glyph.DOT.draw(g,right-22+(int)Math.round(12*knobPosition),getY()+5,8,emphasis?0xff16181b:Ui.TEXT);
        } else if (tint!=0) {
            int size = Math.min(width,height);
            int x = getX()+(width-size)/2, y = getY()+(height-size)/2;
            if ((tint&0xffffff)==(Mist.SETTINGS.accent()&0xffffff) || hover) {
                Ui.Glyph.DOT.draw(g,x-1,y-1,size+2,Ui.TEXT);
                Ui.Glyph.DOT.draw(g,x,y,size,0xff12151b);
            }
            Ui.Glyph.DOT.draw(g,x+1,y+1,size-2,tint);
        } else {
            if (getMessage().getString().equals("×")) {
                Ui.Glyph.CLOSE.draw(g,getX()+width/2-5,getY()+height/2-5,10,hover?Ui.TEXT:Ui.MUTED);
                return;
            }
            if (getMessage().getString().endsWith("HUD") || getMessage().getString().equals("Unload Mist"))
                Ui.glass(g,getX(),getY(),width,height,0xda15171c,.22,false);
            if (heat>.01) Ui.rounded(g,getX(),getY(),width,height,((int)(heat*22)<<24)|0xffffff);
            var font = Minecraft.getInstance().font;
            g.enableScissor(getX() + 3, getY(), getRight() - 3, getBottom());
            g.text(font, getMessage(), getX() + (width - font.width(getMessage())) / 2,
                    getY() + (height - 8) / 2, !active?0xff85868d:emphasis||hover?Ui.TEXT:Ui.MUTED, false);
            g.disableScissor();
        }
    }

    @Override
    public void playDownSound(SoundManager manager) {
        UiAudio.click(manager);
    }
}
