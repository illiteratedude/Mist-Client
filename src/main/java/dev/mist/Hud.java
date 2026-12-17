package dev.mist;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.function.BooleanSupplier;

import static dev.mist.Settings.Option.*;

final class Hud {
    private static final DateTimeFormatter CLOCK_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final java.util.EnumMap<Settings.Option,String> values=new java.util.EnumMap<>(Settings.Option.class);
    private static long clockSecond=-1;
    private static boolean showSeconds;
    private static String clockText;
    private static final int HOTBAR_WIDTH = 184;

    record Bounds(int x, int y, int w, int h) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private static final java.util.EnumMap<Settings.Widget, Bounds> live = new java.util.EnumMap<>(Settings.Widget.class);

    static Bounds bounds(Settings.Widget widget, int width, int height) {
        if (live.containsKey(widget)) return live.get(widget);
        var anchor = Mist.SETTINGS.anchor(widget, height, widget.height);
        return new Bounds(anchor.left(width, widget.width), anchor.top(height, widget.height), widget.width, widget.height);
    }

    static boolean visible(Settings.Widget widget) { return live.containsKey(widget); }

    private static void track(Settings.Widget widget, int x, int y, int w, int h) {
        if (Minecraft.getInstance().gui.screen() instanceof MistScreen) live.put(widget, new Bounds(x, y, w, h));
    }

    static void install() {
        HudElementRegistry.addFirst(Mist.id("layout"), (g, delta) -> live.clear());
        replace(VanillaHudElements.HOTBAR, () -> enabled(HOTBAR), Hud::hotbar, true);
        replace(VanillaHudElements.HEALTH_BAR, () -> enabled(HEALTH), (g, delta) -> bars(g), true);
        replace(VanillaHudElements.ARMOR_BAR, () -> enabled(HEALTH), (g, delta) -> {}, true);
        replace(VanillaHudElements.FOOD_BAR, () -> enabled(HEALTH), (g, delta) -> {}, true);
        replace(VanillaHudElements.MOB_EFFECTS, () -> enabled(EFFECTS), (g, delta) -> effects(g), false);
        replace(VanillaHudElements.HELD_ITEM_TOOLTIP, () -> enabled(ITEM), (g, delta) -> itemName(g), false);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, Mist.id("vignette"), (g, delta) -> vignette(g));
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Mist.id("hit_marker"), Hud::marker);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Mist.id("feedback"),
                (g,delta) -> Feedback.screen(g,delta.getGameTimeDeltaPartialTick(false)));
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Mist.id("cards"), (g, delta) -> cards(g));
    }

    private static boolean enabled(Settings.Option option) {
        return Mist.SETTINGS.enabled(option);
    }

    private static void replace(Identifier id, BooleanSupplier use, HudElement custom, boolean survivalOnly) {
        HudElementRegistry.replaceElement(id, original -> (g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.gameMode != null && !mc.gameMode.isSpectator()
                    && (!survivalOnly || mc.gameMode.canHurtPlayer() || id.equals(VanillaHudElements.HOTBAR))
                    && use.getAsBoolean()) {
                custom.extractRenderState(g, delta);
            } else {
                original.extractRenderState(g, delta);
            }
        });
    }

    private static void cards(GuiGraphicsExtractor g) {
        MusicWidget.reset();
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.gui.hud.isHidden()) return;
        var font = client.font;
        Settings settings = Mist.SETTINGS;
        var song = NowPlaying.track();
        if (enabled(NOW_PLAYING) && song != null && (song.playing() || settings.musicPaused))
            music(g,client,song);
        if (enabled(KEYS)) keys(g, client);
        if (enabled(CPS)) {
            var b = place(g, Settings.Widget.CLICKS, CPS);
            Ui.center(g,font,Clicks.count(true)+" | "+Clicks.count(false)+" CPS",b.x+36,b.y+4,Ui.TEXT);
        }
        if (enabled(ARMOR)) {
            for (var slot : SLOTS) if (!client.player.getItemBySlot(slot).isEmpty()) {
                armor(g,client);
                break;
            }
        }
        Experience.draw(g,client);
        if (enabled(COORDS)) {
            var pos = client.player.blockPosition();
            String coords = "X " + pos.getX() + "   Y " + pos.getY() + "   Z " + pos.getZ();
            int w = Ui.width(font, coords) + 14;
            Settings.Anchor location = settings.anchor(Settings.Widget.COORDINATES, g.guiHeight(), 15);
            int x = location.left(g.guiWidth(), w);
            int y = location.top(g.guiHeight(), 15);
            track(Settings.Widget.COORDINATES, x, y, w, 15);
            Ui.card(g, COORDS, x, y, w, 15);
            Ui.center(g, font, coords, x + w / 2, y + 3, Ui.TEXT);
        }
        values.clear();
        boolean profile = enabled(PROFILE);
        if (profile) values.put(PROFILE, client.player.getGameProfile().name());
        if (enabled(FPS)) values.put(FPS, client.getFps() + " FPS");
        if (enabled(SERVER)) {
            var server = client.getCurrentServer();
            values.put(SERVER, server == null ? "Local world" : font.plainSubstrByWidth(server.ip, 105));
        }
        if (enabled(CLOCK)) {
            long second=System.currentTimeMillis()/1000;
            if (clockSecond!=second || showSeconds!=settings.clockSeconds) {
                clockSecond=second;
                showSeconds=settings.clockSeconds;
                clockText=LocalTime.now().withNano(0).format(showSeconds?DateTimeFormatter.ISO_LOCAL_TIME:CLOCK_FORMAT);
            }
            values.put(CLOCK,clockText);
        }
        if (!values.isEmpty()) {
            int w=(values.size()-1)*13+14+(profile?12:0);
            for (var label:values.values()) w+=Ui.width(font,label);
            Settings.Anchor location = settings.anchor(Settings.Widget.INFO, g.guiHeight(), 16);
            int left = location.left(g.guiWidth(), w);
            int y = location.top(g.guiHeight(), 16);
            int x = left + 7;
            track(Settings.Widget.INFO, left, y, w, 16);
            Ui.card(g, PROFILE, left, y, w, 16);
            if (profile) {
                PlayerFaceExtractor.extractRenderState(g, client.player.getSkin(), x, y + 4, 8);
                x += 12;
            }
            boolean first = true;
            for (var entry : values.entrySet()) {
                if (!first) {
                    g.fill(x + 6, y + 4, x + 7, y + 12, 0x70b5b4b8);
                    x += 13;
                }
                first = false;
                String value = entry.getValue();
                Ui.text(g, font, value, x, y + 4, settings.paint(entry.getKey(), Ui.TEXT));
                x += Ui.width(font, value);
            }
        }
        if (enabled(TARGET)) {
            var recent = WorldVisuals.target(client);
            if (recent != null) {
                target(g, client, recent.entity(), recent.hits());
            } else if (client.hitResult instanceof EntityHitResult hit
                    && hit.getEntity() instanceof AbstractClientPlayer target
                    && !target.isInvisible() && !target.isSpectator() && client.player.hasLineOfSight(target)) {
                target(g, client, target, 0);
            }
        }
    }

    private static Bounds place(GuiGraphicsExtractor g, Settings.Widget widget, Settings.Option option) {
        var anchor = Mist.SETTINGS.anchor(widget,g.guiHeight(),widget.height);
        int x = anchor.left(g.guiWidth(),widget.width), y = anchor.top(g.guiHeight(),widget.height);
        track(widget,x,y,widget.width,widget.height);
        Ui.card(g,option,x,y,widget.width,widget.height);
        return new Bounds(x,y,widget.width,widget.height);
    }

    private static void music(GuiGraphicsExtractor g,Minecraft mc,NowPlaying.Track song) {
        var b = place(g, Settings.Widget.MUSIC, NOW_PLAYING);
        int x=b.x, y=b.y;
        long ms = System.nanoTime()/1_000_000;
        for (int i=0;i<5;i++) {
            int height = song.playing() ? 4+(int)(11*(.5+.5*Math.sin(ms*.006+i*2.7))) : 3;
            Ui.rounded(g,x+6+i*3,y+15-height/2,2,height,Ui.TEXT);
        }
        g.enableScissor(x+25,y+1,x+b.w-5,y+27);
        int excess = Math.max(0,Ui.width(mc.font,song.title())-b.w+31);
        int shift = song.playing() ? (int)(excess*(.5-.5*Math.cos(ms*.00065))) : 0;
        Ui.text(g,mc.font,song.title(),x+25-shift,y+5,Ui.TEXT);
        String subtitle = !song.playing() ? "Paused" : Mist.SETTINGS.musicArtist && !song.artist().isBlank()
                ? song.artist() : "Now playing";
        Ui.text(g,mc.font,subtitle,x+25,y+16,Ui.MUTED);
        g.disableScissor();
        MusicWidget.draw(g,b,song);
    }

    private static void keys(GuiGraphicsExtractor g,Minecraft mc) {
        var b = place(g,Settings.Widget.KEYS,KEYS);
        var o = mc.options;
        key(g,mc,o.keyUp,b.x+26,b.y+3,20);
        key(g,mc,o.keyLeft,b.x+4,b.y+21,20);
        key(g,mc,o.keyDown,b.x+26,b.y+21,20);
        key(g,mc,o.keyRight,b.x+48,b.y+21,20);
        key(g,mc,o.keyJump,b.x+4,b.y+39,64);
    }

    private static void key(GuiGraphicsExtractor g,Minecraft mc,net.minecraft.client.KeyMapping key,int x,int y,int w) {
        int color = key.isDown() ? Mist.SETTINGS.paint(KEYS,Mist.SETTINGS.accent()) : 0x384f535d;
        Ui.glass(g,x,y,w,16,color,key.isDown()?1:.35,false);
        String label = key.getTranslatedKeyMessage().getString();
        while (label.length()>1 && Ui.width(mc.font,label)>w-2) label=label.substring(0,label.length()-1);
        Ui.center(g,mc.font,label,x+w/2,y+4,key.isDown()?0xff14161a:Ui.TEXT);
    }

    private static final net.minecraft.world.entity.EquipmentSlot[] SLOTS = {
        net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
        net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET
    };

    private static void armor(GuiGraphicsExtractor g,Minecraft mc) {
        var b = place(g,Settings.Widget.ARMOR,ARMOR);
        for (int i=0;i<4;i++) {
            var stack = mc.player.getItemBySlot(SLOTS[i]);
            int x = b.x+4+i*21;
            if (stack.isEmpty()) {
                Ui.glass(g,x,b.y+4,17,17,0x35474851,.28,false);
                continue;
            }
            g.item(mc.player,stack,x,b.y+2,i+30);
            if (Mist.SETTINGS.armorWear && stack.isDamageableItem()) {
                int pct = Math.round(100f*(stack.getMaxDamage()-stack.getDamageValue())/stack.getMaxDamage());
                Ui.center(g,mc.font,Integer.toString(pct),x+8,b.y+20,pct<15?0xffff8671:Ui.TEXT);
            }
        }
    }

    private static int lastTarget=-1, lastHits;
    private static long targetFrame, entered, struck;
    private static double trailing;

    private static void target(GuiGraphicsExtractor g, Minecraft client, LivingEntity target, int hits) {
        boolean player=target instanceof AbstractClientPlayer;
        var board=target.level().getScoreboard();
        var objective=board.getDisplayObjective(DisplaySlot.BELOW_NAME);
        var score=player && objective!=null && (objective.getCriteria()==ObjectiveCriteria.HEALTH
                || objective.getRenderType()==ObjectiveCriteria.RenderType.HEARTS)
                ? board.getPlayerScoreInfo(target,objective):null;
        boolean known=!player || score!=null;
        double hp=player ? score==null?0:score.value() : target.getHealth();
        double maximum=player?20:Math.max(1,target.getMaxHealth());
        double ratio=Math.clamp(hp/maximum,0,1);
        long now=System.nanoTime();
        double dt=(now-targetFrame)*1e-9, speed=Mist.SETTINGS.animation;
        if (lastTarget!=target.getId() || dt>.35) {
            entered=now;
            struck=0;
            trailing=ratio;
            lastTarget=target.getId();
            lastHits=0;
        }
        if (hits>lastHits) struck=now;
        lastHits=hits;
        targetFrame=now;
        double pulse=speed==0?0:Math.max(0,1-(now-struck)/(260000000.0*speed));
        trailing=speed==0?ratio:ratio+Math.max(0,trailing-ratio)*Math.exp(-dt*5/speed);
        int lift=speed==0?0:(int)Math.round(6*Math.exp(-(now-entered)/(65000000.0*speed)));
        var widget=Settings.Widget.TARGET;
        var anchor=Mist.SETTINGS.anchor(widget,g.guiHeight(),widget.height);
        int w=widget.width,h=widget.height,x=anchor.left(g.guiWidth(),w),y=Math.min(g.guiHeight()-h,anchor.top(g.guiHeight(),h)+lift);
        track(widget,x,y,w,h);
        Ui.card(g,TARGET,x,y,w,h);
        int accent=Mist.SETTINGS.paint(TARGET,Mist.SETTINGS.accent());
        Ui.rounded(g,x+4,y+4,38,38,((int)(30+55*pulse)<<24)|(accent&0xffffff));
        if (target instanceof AbstractClientPlayer avatar)
            PlayerFaceExtractor.extractRenderState(g,avatar.getSkin(),x+10,y+10,26);
        else {
            int scale=Math.clamp((int)(31/Math.max(.1,Math.max(target.getBbHeight(),target.getBbWidth()))),1,38);
            InventoryScreen.extractEntityInInventoryFollowsMouse(g,x+4,y+4,x+42,y+42,scale,0,x+6,y+21,target);
        }
        String count=hits==0?"":hits==1?"1 hit":hits+" hits";
        int badge=hits==0?0:Ui.width(client.font,count)+10;
        if (hits>0) {
            Ui.rounded(g,x+w-badge-6,y+5,badge,13,((int)(36+60*pulse)<<24)|(accent&0xffffff));
            Ui.text(g,client.font,count,x+w-badge-1,y+7,Ui.TEXT);
        }
        g.enableScissor(x+48,y+4,x+w-badge-9,y+19);
        Ui.text(g,client.font,target.getName().getString(),x+48,y+7,Ui.TEXT);
        g.disableScissor();
        if (known) {
            String detail=(Math.round(hp*10)/10.0)+" / "+Math.round(maximum)+" HP";
            int length=w-56;
            Ui.text(g,client.font,detail,x+48,y+20,Ui.MUTED);
            String percent=Math.round(ratio*100)+"%";
            if (Ui.width(client.font,detail)+Ui.width(client.font,percent)<length-3)
                Ui.text(g,client.font,percent,x+w-8-Ui.width(client.font,percent),y+20,Ui.TEXT);
            Ui.progress(g,x+48,y+33,length,5,trailing,0x90ffffff);
            Ui.rounded(g,x+48,y+33,(int)Math.round(length*ratio),5,Mist.SETTINGS.paint(TARGET,healthColor(ratio)));
            for(int i=1;i<4;i++) g.fill(x+48+length*i/4,y+33,x+49+length*i/4,y+38,0x55000000);
        } else Ui.text(g,client.font,"Player",x+48,y+25,Ui.MUTED);
    }

    private static void hotbar(GuiGraphicsExtractor g, net.minecraft.client.DeltaTracker delta) {
        var client = Minecraft.getInstance();
        var player = client.player;
        var inventory = player.getInventory();
        Settings.Anchor location = Mist.SETTINGS.anchor(Settings.Widget.HOTBAR, g.guiHeight(), 22);
        int x = location.left(g.guiWidth(), HOTBAR_WIDTH);
        int y = location.top(g.guiHeight(), 22);
        track(Settings.Widget.HOTBAR, x, y, HOTBAR_WIDTH, 22);
        Ui.card(g, HOTBAR, x, y, HOTBAR_WIDTH, 22);
        for (int i = 0; i < 9; i++) {
            int slotX = x + 2 + i * 20;
            if (inventory.getSelectedSlot() == i) {
                Ui.rounded(g, slotX, y + 1, 20, 20, Mist.SETTINGS.paint(HOTBAR, 0x55ffffff));
                g.fill(slotX + 5, y + 20, slotX + 15, y + 21, Mist.SETTINGS.paint(HOTBAR, Mist.SETTINGS.accent()));
            }
            item(g, inventory.getItem(i), slotX + 2, y + 3, i + 1);
        }
        if (!player.getOffhandItem().isEmpty()) {
            int offX = player.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? x - 26 : x + HOTBAR_WIDTH + 4;
            Ui.card(g, HOTBAR, offX, y, 22, 22);
            item(g, player.getOffhandItem(), offX + 3, y + 3, 10);
        }
        var attackIndicator = client.options.attackIndicator().get();
        if (attackIndicator == net.minecraft.client.AttackIndicatorStatus.HOTBAR) {
            float strength = player.getAttackStrengthScale(0);
            if (strength < 1) Ui.progress(g, x + HOTBAR_WIDTH + 5, y + 17, 16, 3, strength, Ui.TEXT);
        }
    }

    private static void item(GuiGraphicsExtractor g, ItemStack stack, int x, int y, int seed) {
        if (stack.isEmpty()) return;
        var client = Minecraft.getInstance();
        g.item(client.player, stack, x, y, seed);
        g.itemDecorations(client.font, stack, x, y);
    }

    private static void itemName(GuiGraphicsExtractor g) {
        var client = Minecraft.getInstance();
        var selected = client.player.getMainHandItem();
        if (!selected.isEmpty()) {
            String name = selected.getHoverName().getString();
            Settings.Anchor location = Mist.SETTINGS.anchor(Settings.Widget.HELD_ITEM, g.guiHeight(), 10);
            int w = Ui.width(client.font, name);
            track(Settings.Widget.HELD_ITEM, location.left(g.guiWidth(), w), location.top(g.guiHeight(), 10), w, 10);
            Ui.text(g, client.font, name, location.left(g.guiWidth(), w), location.top(g.guiHeight(), 10), Mist.SETTINGS.paint(ITEM, Ui.TEXT));
        }
    }

    private static final float[] displayed=new float[3];
    private static long gaugeFrame;
    private static void bars(GuiGraphicsExtractor g) {
        var client=Minecraft.getInstance();
        var p=client.player;
        var widget=Settings.Widget.STATUS;
        var location=Mist.SETTINGS.anchor(widget,g.guiHeight(),widget.height);
        int x=location.left(g.guiWidth(),widget.width),y=location.top(g.guiHeight(),widget.height);
        // Keep the vanilla XP level readable on smaller GUI scales.
        if (x<g.guiWidth()/2+14 && x+widget.width>g.guiWidth()/2-14
                && y<g.guiHeight()-24 && y+widget.height>g.guiHeight()-37)
            y=g.guiHeight()-37-widget.height;
        track(widget,x,y,widget.width,widget.height);
        Ui.card(g,HEALTH,x,y,widget.width,widget.height);
        float hp=p.getHealth(),max=Math.max(1,p.getMaxHealth()),extra=p.getAbsorptionAmount();
        boolean mounted=p.getVehicle() instanceof LivingEntity;
        int cell=mounted?92:61;
        int armor=p.getArmorValue();
        long now=System.nanoTime();
        double speed=Mist.SETTINGS.animation;
        float ease=speed<=0?1:(float)(1-Math.exp(-(now-gaugeFrame)/(170000000.0*speed)));
        gaugeFrame=now;
        gauge(g,client,x,y,cell,0,Ui.Glyph.HEART,(int)Math.ceil(hp+extra),hp/(max+extra),extra/(max+extra),
                hp/max<.3?0xffff696b:0xffff959f,ease);
        gauge(g,client,x+cell,y,cell,1,Ui.Glyph.SHIELD,armor,armor/20f,0,0xffa8ccff,ease);
        if (!mounted) {
            int food=p.getFoodData().getFoodLevel();
            gauge(g,client,x+2*cell,y,cell,2,Ui.Glyph.FOOD,food,food/20f,0,0xffffcb85,ease);
        }
    }

    private static void gauge(GuiGraphicsExtractor g,Minecraft mc,int x,int y,int w,int slot,Ui.Glyph glyph,
                              int value,float ratio,float absorption,int shade,float ease) {
        var s=Mist.SETTINGS;
        int tint=s.paint(HEALTH,shade);
        if (slot>0) g.fill(x,y+4,x+1,y+13,0x32ffffff);
        glyph.draw(g,x+5,y+3,11,tint);
        String number=Integer.toString(value);
        int right=x+w-5-Ui.width(mc.font,number);
        Ui.text(g,mc.font,number,right,y+4,Ui.TEXT);
        int start=x+19, length=Math.max(0,right-start-4);
        ratio=Math.clamp(ratio,0,1);
        displayed[slot]+=(ratio-displayed[slot])*ease;
        meter(g,start,y+6,length,0x425f6672);
        if (displayed[slot]>ratio) meter(g,start,y+6,Math.round(length*displayed[slot]),0x94ffffff);
        int primary=Math.round(length*ratio);
        meter(g,start,y+6,primary,tint);
        if (absorption>0) meter(g,start+primary,y+6,Math.min(length-primary,Math.round(length*absorption)),0xffffd66b);
    }

    private static void meter(GuiGraphicsExtractor g,int x,int y,int length,int color) {
        if (length<1) return;
        if (length<5) { g.fill(x,y+1,x+length,y+4,color); return; }
        Ui.Glyph.DOT.draw(g,x,y,5,color);
        Ui.Glyph.DOT.draw(g,x+length-5,y,5,color);
        if (length>5) g.fill(x+2,y,x+length-2,y+5,color);
    }

    private static int healthColor(double value) {
        return value > 0.55 ? 0xff52bb66 : value > 0.25 ? 0xffdfb43b : 0xffdb6445;
    }

    private static void effects(GuiGraphicsExtractor g) {
        var client = Minecraft.getInstance();
        if (client.player.getActiveEffects().isEmpty()) return;
        var active = client.player.getActiveEffects().stream().filter(effect -> effect.showIcon())
                .sorted(java.util.Comparator.comparing(effect -> effect.getEffect().value().getDescriptionId()))
                .limit(Math.max(1, (g.guiHeight() - 132) / 12)).toList();
        if (active.isEmpty()) return;
        int width = 122;
        Settings.Anchor location = Mist.SETTINGS.anchor(Settings.Widget.EFFECTS, g.guiHeight(), 15 + active.size() * 12);
        int x = location.left(g.guiWidth(), width);
        int y = location.top(g.guiHeight(), 15 + active.size() * 12);
        track(Settings.Widget.EFFECTS, x, y, width, 15 + active.size() * 12);
        Ui.card(g, EFFECTS, x, y, width, 15 + active.size() * 12);
        Ui.text(g, client.font, "EFFECTS", x + 5, y + 3, Ui.TEXT);
        for (var effect : active) {
            y += 12;
            var type = effect.getEffect().value();
            var icon = effect.getEffect().unwrapKey().map(key -> key.identifier().withPrefix("mob_effect/"));
            if (icon.isPresent()) g.blitSprite(RenderPipelines.GUI_TEXTURED, icon.get(), x + 5, y + 1, 9, 9);
            int seconds = (effect.getDuration() + 19) / 20;
            String time = effect.isInfiniteDuration() ? "∞"
                    : seconds / 60 + ":" + (seconds%60<10?"0":"")+seconds%60;
            int timeX = x + width - 5 - Ui.width(client.font, time);
            g.enableScissor(x + 18, y, timeX - 3, y + 12);
            String name = type.getDisplayName().getString();
            if (effect.getAmplifier() > 0) name += " " + (effect.getAmplifier() + 1);
            Ui.text(g, client.font, name, x + 18, y + 1, Ui.TEXT);
            g.disableScissor();
            Ui.text(g, client.font, time, timeX, y + 1, Ui.MUTED);
        }
    }

    private static void vignette(GuiGraphicsExtractor g) {
        Settings s = Mist.SETTINGS;
        if (!s.enabled(VIGNETTE) || s.vignette <= 0 || Minecraft.getInstance().player == null) return;
        int tint = s.paint(VIGNETTE, Math.round((float) s.vignette * 255) << 24 | 0xffffff);
        g.blit(RenderPipelines.GUI_TEXTURED, Mist.id("textures/gui/vignette.png"), 0, 0,
                0, 0, g.guiWidth(), g.guiHeight(), 128, 128, 128, 128, tint);
    }

    private static void marker(GuiGraphicsExtractor g, net.minecraft.client.DeltaTracker delta) {
        if (!enabled(MARKER)) return;
        WorldVisuals.Marker marker = WorldVisuals.marker(delta);
        if (marker == null) return;
        int color = Mist.SETTINGS.paint(MARKER, WorldVisuals.color(marker.opacity(), marker.color()));
        int cx = g.guiWidth() / 2;
        int cy = g.guiHeight() / 2;
        int offset = 2 + (int)(6 * Mist.SETTINGS.markerSize) + Math.round(2 * (1 - marker.opacity()));
        for (int i = 0; i < (marker.critical() ? 5 : 3); i++) {
            for (int x : new int[]{-1, 1}) {
                for (int y : new int[]{-1, 1}) {
                    int px = cx + x * (offset + i);
                    int py = cy + y * (offset + i);
                    g.fill(px, py, px + 1, py + 1, color);
                }
            }
        }
    }

    private Hud() {}
}
