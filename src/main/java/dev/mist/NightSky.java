package dev.mist;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.material.FogType;

final class NightSky {
    private static final double TAU = Math.PI * 2;
    private static final Vec[] stars = new Vec[320];
    static {
        var seed = new java.util.Random(0x4d495354);
        for (int i=0;i<stars.length;i++) stars[i] = sphere(TAU*seed.nextDouble(), Math.asin(.08+.91*seed.nextDouble()));
    }

    private record Vec(double x,double y,double z) {
        Vec offset(double dx,double dy) { return new Vec(x+dx,y+dy,z); }
    }

    private static Vec sphere(double a,double e) {
        return new Vec(Math.sin(a)*Math.cos(e), Math.sin(e), Math.cos(a)*Math.cos(e));
    }

    static void render(LevelRenderContext ctx) {
        var s = Mist.SETTINGS;
        if (!s.enabled(Settings.Option.SKY_DESIGN) && !s.enabled(Settings.Option.MOTES)) return;
        var level = ctx.levelState();
        var camera = level.cameraRenderState;
        var sky = level.skyRenderState;
        if (camera.depthFar < 48 || sky.skybox != DimensionType.Skybox.OVERWORLD
                || camera.entityRenderState.doesMobEffectBlockSky
                || (camera.fogType != FogType.NONE && camera.fogType != FogType.ATMOSPHERIC)) return;
        float night = Math.clamp(sky.starBrightness * 2.45f,0,1);
        float cycle = switch(s.skySchedule) {
            case ALWAYS -> 1;
            case DAY -> 1-night;
            case NIGHT -> night;
        };
        float strength = cycle * Math.clamp(sky.rainBrightness, 0, 1);
        int base = s.color(Settings.Palette.SKY,0xe3e6ee);
        if (s.enabled(Settings.Option.MOTES) && !s.reducedFlash)
            motes(ctx,s.rgb(Settings.Option.MOTES,base),strength*s.alpha(Settings.Option.MOTES));
        var design = s.sky;
        float opacity = strength * (float)s.skyOpacity * s.alpha(Settings.Option.SKY_DESIGN);
        if (!s.enabled(Settings.Option.SKY_DESIGN) || design == Settings.Sky.VANILLA || opacity < .005f) return;
        double phase = (level.gameTime + (double)level.worldPartialTicks)*.024*s.skySpeed;
        int rgb = s.rgb(Settings.Option.SKY_DESIGN,base);
        double size = .05 + s.skySize*.10;
        int count = (int)(stars.length*s.starCount);
        boolean flicker = s.twinkle && !s.reducedFlash;
        ctx.submitNodeCollector().order(-3).submitCustomGeometry(ctx.poseStack(),RenderTypes.debugQuads(),(pose,out)->{
            Dome dome = new Dome(out,pose,camera.depthFar*.91,opacity,rgb);
            for (int i=0;i<count;i++) {
                Vec p = stars[i];
                double k = .0013 + .00048*(i%5);
                double a = flicker ? .69+.26*Math.sin(phase*3+i*11) : .74;
                dome.star(p,k,a);
            }
            switch(design) {
                case AURORA, POLAR, NEBULA -> dome.veil(phase,design,size);
                case ECLIPSE -> dome.body(new Vec(.26,.39,1),size,true);
                case MOONRISE -> dome.body(new Vec(.24,.23,1),size*1.25,false);
                case TWIN_SUNS -> {
                    dome.body(new Vec(.16,.33,1),size,false);
                    dome.body(new Vec(.4,.51,1),size*.53,true);
                }
                case HALO -> {
                    Vec center = new Vec(.24,.45,1);
                    for (int i=1;i<=4;i++) dome.ring(center,i*size*.62,i*size*.62+.004,.95,.1,rgb);
                    dome.body(center,size*.44,false);
                }
                case METEORS -> {
                    for (int i=0;i<12;i++) {
                        double t = phase*.42+i*.73;
                        t -= Math.floor(t);
                        double az = i*2.4+t*.6, el = .9-.65*t;
                        double a = Math.sin(t*Math.PI);
                        dome.strip(sphere(az,el),sphere(az,el+.005),sphere(az-.22,el+.2),sphere(az-.22,el+.2),a,a,0,0,rgb);
                    }
                }
                default -> {}
            }
        });
    }

    // All vertices share a camera-centred sphere, including large halos and the horizon.
    private record Dome(VertexConsumer out, PoseStack.Pose pose, double radius, float opacity, int tint) {
        void vertex(Vec v,double alpha,int rgb) {
            double k = radius/Math.sqrt(v.x*v.x+v.y*v.y+v.z*v.z);
            WorldVisuals.vertex(out,pose,(float)(v.x*k),(float)(v.y*k),(float)(v.z*k),
                    WorldVisuals.color((float)(alpha*opacity),rgb));
        }
        void strip(Vec a,Vec b,Vec c,Vec d,double aa,double ab,double ac,double ad,int rgb) {
            vertex(a,aa,rgb); vertex(b,ab,rgb); vertex(c,ac,rgb); vertex(d,ad,rgb);
        }
        void star(Vec p,double k,double a) {
            double h = Math.hypot(p.x,p.z);
            Vec l = new Vec(p.x-k*p.z/h,p.y,p.z+k*p.x/h);
            Vec r = new Vec(p.x+k*p.z/h,p.y,p.z-k*p.x/h);
            Vec u = new Vec(p.x,p.y+k/h,p.z), d = new Vec(p.x,p.y-k/h,p.z);
            strip(l,u,r,d,a,a,a,a,tint);
        }
        void body(Vec center,double r,boolean dark) {
            ring(center,r,r*1.66,.47,0,tint);
            ring(center,0,r,dark?.93:.98,dark?.93:.66,dark?0x0e1017:tint);
            ring(center,r*.97,r*1.05,1,.08,tint);
        }
        void ring(Vec center,double inner,double outer,double a,double b,int rgb) {
            for (int i=0;i<72;i++) {
                double u = TAU*i/72,v = TAU*(i+1)/72;
                double x=Math.cos(u),y=Math.sin(u),xx=Math.cos(v),yy=Math.sin(v);
                strip(center.offset(inner*x,inner*y),center.offset(inner*xx,inner*yy),
                      center.offset(outer*xx,outer*yy),center.offset(outer*x,outer*y),a,a,b,b,rgb);
            }
        }
        void veil(double t,Settings.Sky design,double size) {
            boolean broad = design == Settings.Sky.NEBULA;
            for (int layer=0;layer<(broad?5:3);layer++) {
                double phase = t+layer*.74;
                for (int i=0;i<112;i++) {
                    double a = i*TAU/112,b=(i+1)*TAU/112;
                    double y=height(a,phase,layer,design), z=height(b,phase,layer,design);
                    double w = size*(broad?1.8:1);
                    double u = .16+.14*Math.sin(a*13+phase),v=.16+.14*Math.sin(b*13+phase);
                    if (broad) { u*=.42; v*=.42; }
                    Vec l=sphere(a,y),r=sphere(b,z);
                    strip(sphere(a,y-w*.63),sphere(b,z-w*.63),r,l,0,0,v,u,tint);
                    strip(l,r,sphere(b,z+w*1.6),sphere(a,y+w*1.6),u,v,0,0,tint);
                }
            }
        }
        double height(double a,double t,int layer,Settings.Sky design) {
            return switch(design) {
                case POLAR -> .77+.12*layer+.14*Math.sin(5*a+t);
                case NEBULA -> .42+.07*layer+.25*Math.sin(a+t*.3)+.04*Math.sin(9*a+t);
                default -> .20+.06*layer+.07*Math.sin(a*3+t)+.025*Math.cos(a*7-t);
            };
        }
    }
    private static void motes(LevelRenderContext context, int rgb, float visibility) {
        var state = context.levelState();
        var camera = state.cameraRenderState;
        double time = (state.gameTime % 9600 + state.worldPartialTicks) * 0.075;
        int cellX = (int) Math.floor(camera.pos.x / 3.5);
        int cellZ = (int) Math.floor(camera.pos.z / 3.5);
        double height = Math.floor(camera.pos.y / 5.0) * 5;
        context.submitNodeCollector().order(8).submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(), (pose, out) -> {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    int hash = (cellX + dx) * 712741 + (cellZ + dz) * 656153;
                    hash ^= hash >>> 13;
                    hash *= 1274126177;
                    double seed = (hash & 0x7ff) / 2048.0;
                    double wobble = time + seed * 32;
                    float x = (float) ((cellX + dx + seed) * 3.5 - camera.pos.x + Math.cos(wobble) * 0.29);
                    float z = (float) ((cellZ + dz + ((hash >>> 12) & 127) / 128.0) * 3.5
                            - camera.pos.z + Math.sin(wobble * 0.81) * 0.28);
                    float y = (float) (height + 0.5 + seed * 4.7 - camera.pos.y + Math.sin(wobble * 1.14) * 0.28);
                    float distance = (float) Math.sqrt(x * x + y * y + z * z);
                    if (distance < 1 || distance > 10) continue;
                    float pulse = (float) (0.32 + 0.58 * Math.pow(Math.sin(wobble * 0.69), 2));
                    float alpha = visibility * pulse * Math.clamp((10 - distance) / 4, 0, 1)
                            * Math.clamp((distance - 1) / 2, 0, 1);
                    float size = (float) (0.026 + seed * 0.027);
                    mote(out, pose, camera.orientation, x, y, z, size * 2.8f,
                            WorldVisuals.color(alpha * 0.44f, rgb), rgb);
                    mote(out, pose, camera.orientation, x, y, z, size,
                            WorldVisuals.color(alpha, 0xffffff), rgb);
                }
            }
        });
    }

    private static void mote(VertexConsumer out, PoseStack.Pose pose, org.joml.Quaternionf view,
                             float x, float y, float z, float size, int core, int edge) {
        float[] stepX = {0, 1, 0, -1};
        float[] stepY = {-1, 0, 1, 0};
        org.joml.Vector3f offset = new org.joml.Vector3f();
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) % 4;
            WorldVisuals.vertex(out, pose, x, y, z, core);
            view.transform(offset.set(stepX[i] * size, stepY[i] * size, 0));
            WorldVisuals.vertex(out, pose, x + offset.x, y + offset.y, z + offset.z, edge);
            view.transform(offset.set(stepX[next] * size, stepY[next] * size, 0));
            WorldVisuals.vertex(out, pose, x + offset.x, y + offset.y, z + offset.z, edge);
            WorldVisuals.vertex(out, pose, x, y, z, core);
        }
    }

}
