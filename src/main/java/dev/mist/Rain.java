package dev.mist;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.Heightmap;
import static dev.mist.Settings.Option.RAIN;

final class Rain {
    private record Pool(BlockPos pos,long formed,long wet,double seed) {}
    private record Column(int x,int y,int z,double seed) {}
    private static final LinkedHashMap<BlockPos,Pool> pools=new LinkedHashMap<>();
    private static List<Column> drops=List.of();
    private static List<Pool> nearby=List.of();
    private static float strength;

    static void reset() {
        pools.clear();
        drops=List.of();
        nearby=List.of();
        strength=0;
    }

    static void tick(Minecraft mc,long now) {
        var s=Mist.SETTINGS;
        if(!s.enabled(RAIN)) {
            if(!pools.isEmpty() || !drops.isEmpty()) reset();
            return;
        }
        if(now%5!=0 || mc.isPaused()) return;
        var level=mc.level;
        var center=mc.player.blockPosition();
        strength=level.getRainLevel(1);
        var columns=new ArrayList<Column>();
        if (strength>.01 && level.isRaining()) {
            for(int i=0;i<196;i++) {
                int x=center.getX()+((i*37)%23)-11;
                int z=center.getZ()+((i*89+i/23)%23)-11;
                if(!level.hasChunk(x>>4,z>>4)) continue;
                int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z);
                if(Math.abs(y-center.getY())>9) continue;
                var pos=new BlockPos(x,y,z);
                if(!level.isRainingAt(pos)) continue;
                double seed=(Integer.toUnsignedLong(Long.hashCode(pos.asLong()*0x9e3779b97f4a7c15L))%10000)/10000.0;
                columns.add(new Column(x,y,z,seed));
                if(seed>s.rainDensity*.72 || !solid(mc,pos)) continue;
                var old=pools.get(pos);
                if(old==null && pools.size()>=512) pools.pollFirstEntry();
                pools.putLast(pos,new Pool(pos,old==null?now:old.formed,now,seed));
            }
        }
        drops=List.copyOf(columns);
        var visible=new ArrayList<Pool>();
        pools.values().removeIf(p->now-p.wet>s.puddleSeconds*20
                || (center.distSqr(p.pos)<170 && !solid(mc,p.pos)));
        for(var p:pools.values()) if(center.distSqr(p.pos)<150) visible.add(p);
        nearby=List.copyOf(visible);
    }

    private static boolean solid(Minecraft mc, BlockPos pos) {
        var level=mc.level;
        var floor=pos.below();
        return level.getBlockState(pos).isAir() && level.getBlockState(floor).getFluidState().isEmpty()
                && level.getBlockState(floor).isFaceSturdy(level,floor,Direction.UP);
    }

    static void render(LevelRenderContext ctx) {
        var s=Mist.SETTINGS;
        var wet=nearby;
        var columns=drops;
        if(!s.enabled(RAIN) || (wet.isEmpty() && columns.isEmpty())) return;
        var camera=ctx.levelState().cameraRenderState.pos;
        double now=ctx.levelState().gameTime+(double)ctx.levelState().worldPartialTicks;
        float rain=strength*s.alpha(RAIN);
        int color=s.rgb(RAIN,0xafdcff);
        var stack=ctx.poseStack();
        var submit=ctx.submitNodeCollector().order(6);
        submit.submitCustomGeometry(stack,RenderTypes.debugQuads(),(pose,out)->{
            for(var p:wet) {
                float x=(float)(p.pos.getX()+.5-camera.x), y=(float)(p.pos.getY()+.012-camera.y), z=(float)(p.pos.getZ()+.5-camera.z);
                double drying=Math.clamp(1-(now-p.wet)/(20*s.puddleSeconds),0,1);
                double fill=Math.min(1,(now-p.formed)/100)*Math.sqrt(drying);
                float alpha=(float)(Math.clamp(12-Math.hypot(x,z),0,1)*fill*s.alpha(RAIN));
                if(alpha<.01 || y>=0) continue;
                float r=(float)(.42*fill);
                int inner=WorldVisuals.color(alpha*(.24f+.1f*(float)Math.sin(now*.04+z)),color);
                int edge=WorldVisuals.color(alpha*.08f,color);
                for(int i=0;i<14;i++) {
                    WorldVisuals.vertex(out,pose,x,y,z,inner);
                    for(int j=i;j<=i+1;j++) {
                        double a=j*Math.PI/7;
                        float size=(float)(r*(.88+.12*Math.sin(a*3+p.seed*42)+.08*Math.sin(5*a)));
                        WorldVisuals.vertex(out,pose,x+size*(float)Math.cos(a),y,z+size*.81f*(float)Math.sin(a),edge);
                    }
                    WorldVisuals.vertex(out,pose,x,y,z,inner);
                }
            }
        });
        if (rain<.01f) return;
        submit.submitCustomGeometry(stack,RenderTypes.linesTranslucentNoDepthWrite(),(pose,out)->{
            for(var c:columns) {
                double phase=(now*(.044+.024*c.seed)+c.seed*32)%1;
                float x=(float)(c.x+.45-camera.x),z=(float)(c.z+.5-camera.z);
                float base=(float)(c.y+.025-camera.y);
                if(c.seed<=s.rainDensity) {
                    float y=base+(float)((1-phase)*12);
                    WorldVisuals.line(out,pose,x-.09f,y+.72f,z,x,y,z,WorldVisuals.color(.34f*rain,color),1);
                }
                if(phase<.38 && c.seed<=s.rainDensity*.72) {
                    float t=(float)(phase/.38);
                    WorldVisuals.arc(out,pose,x,base,z,.31f*t,0,Math.PI*2,12,0,(float)Math.PI/2,
                            WorldVisuals.color((1-t)*rain*.7f,color),1.2f);
                }
            }
        });
    }
}
