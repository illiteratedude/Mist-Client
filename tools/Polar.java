import javax.imageio.ImageWriteParam;
import javax.imageio.IIOImage;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.*;
import java.util.Random;
import javax.imageio.ImageIO;

// Run from the repository root with java -Djava.awt.headless=true tools/Polar.java
class Polar {
    static final int W=640,H=360;
    static final double TAU=2*Math.PI;
    static final BufferedImage land=new BufferedImage(W,H,BufferedImage.TYPE_INT_ARGB);
    static final BufferedImage sky=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
    static final Random random=new Random(478);
    static int blend(int a,int b,double t) {
        t=Math.clamp(t,0,1);
        int color=0;
        for(int shift=0;shift<=16;shift+=8) {
            double u=(a>>shift)&255,v=(b>>shift)&255;
            color|=(int)(u+(v-u)*t)<<shift;
        }
        return color;
    }
    static void mountains(Graphics2D g,int center,int amplitude,int dark,int snow,double seed) {
        double[] height=new double[W+1];
        for(int x=0;x<=W;x++) {
            double ridge=0;
            for(int i=1;i<=128;i*=2) ridge+=Math.sin((x*.022+Math.sin(x*.012)*.52+seed)*i)/Math.pow(i,.82);
            height[x]=center+amplitude*ridge;
        }
        for(int x=0;x<W;x++) {
            for(int y=(int)height[x];y<H;y++) {
                int sample=Math.clamp(x-(y-(int)height[x])/2,0,W-1);
                double steep=height[Math.min(W,sample+5)]-height[Math.max(0,sample-5)];
                double light=.52+steep*.055+random.nextGaussian()*.06-(y-height[x])*.007;
                int color=blend(dark,snow,light);
                land.setRGB(x,y,0xff000000|blend(color,0x82acc2,(y-height[x])*.004));
            }
        }
    }
    static void spruce(Graphics2D g,int x,int y,int size,int shade) {
        g.setColor(new Color(shade));
        g.fillRect(x-size/70,y-size,Math.max(1,size/35),size);
        for(int i=0;i<60;i++) {
            double f=i/65.0;
            int by=y-size+(int)(f*size);
            int w=(int)((.09+random.nextDouble()*.16)*f*size)+1;
            for(int sign:new int[]{-1,1}) {
                int tip=x+sign*w;
                g.setColor(new Color(shade));
                g.fillPolygon(new int[]{x,tip,x},new int[]{by-size/15,by+w/3,by+size/12},3);
                g.setColor(new Color(blend(shade,0xbedaef,.16+random.nextDouble()*.35)));
                g.drawLine(x,by-size/15,tip,by+w/3);
            }
        }
    }
    static void landscape() {
        Graphics2D g=land.createGraphics();
        mountains(g,156,32,0x536e91,0xf2eeff,1);
        mountains(g,192,48,0x172b4d,0xc3deef,5.1);
        for(int x=0;x<W;x++) {
            int bank=(int)(232+11*Math.cos(.019*x));
            for(int y=bank;y<H;y++) {
                double shine=Math.cos(x*.023+y*.001+random.nextGaussian()*.14);
                land.setRGB(x,y,0xff000000|blend(0x13243e,0x8cbdd3,.3+.2*shine+random.nextDouble()*.23));
            }
            if(x%2==0) spruce(g,x,bank,random.nextInt(8,33),0x293d54);
        }
        for(int i=0;i<5;i++) {
            for(int x=0;x<W;x++) {
                int bank=(int)(250+i*21+Math.sin(.016*x+i)*14+85*Math.sin(x*.005));
                int height=20+random.nextInt(40+i*18);
                if(bank<370 && random.nextDouble()<.11) spruce(g,x,bank,height,0x0d1d35);
                for(int y=bank;y<H;y++)
                    land.setRGB(x,y,0xff000000|blend(0x526d91,0xe6f1ff,.7-.022*(y-bank)+random.nextDouble()*.12));
            }
        }
        spruce(g,35,327,218,0x0b1c2c);
        spruce(g,608,336,176,0x0b1c2c);
        g.dispose();
    }
    static BufferedImage frame(double t) {
        for(int x=0;x<W;x++) {
            double band=62+23*Math.sin(.019*x+t)+15*Math.sin(.035*x-t)+8*Math.sin(.005*x+t);
            double intensity=.56+.25*Math.sin(.063*x+t)+.13*Math.sin(.28*x-t);
            for(int y=0;y<240;y++) {
                double d=band-y;
                int color=blend(0x071429,0x9cbde2,Math.pow(y/205.,1.4));
                color=blend(color,0x8e72cd,Math.exp(-Math.abs(d-26)*.021)*.38);
                color=blend(color,0x65ffdb,intensity*Math.exp(-Math.abs(d)*(d>0?.033:.16)));
                sky.setRGB(x,y,color);
            }
        }
        var g=sky.createGraphics();
        var rng=new Random(7654);
        for(int i=0;i<330;i++) {
            g.setColor(new Color(255,255,255,rng.nextInt(70,245)));
            g.fillRect(rng.nextInt(W),rng.nextInt(170),1,1);
        }
        for(int r=75;r>14;r--) {
            g.setColor(new Color(210,240,255,3));
            g.fillOval(505-r,85-r,2*r,2*r);
        }
        g.setColor(new Color(0xe4f6ff));g.fillOval(491,71,28,28);
        g.drawImage(land,0,0,null);
        for(int i=0;i<360;i++) {
            int size=1+i%3;
            int x=(int)(rng.nextDouble()*W+14*Math.sin(i+t)+7*Math.cos(t*2+i));
            int y=(int)((rng.nextDouble()+t/TAU)*H)%H;
            g.setColor(new Color(230,245,255,60+rng.nextInt(145)));
            g.fillOval(x,y,size,size);
        }
        g.dispose();
        float[] kernel={1/16f,2/16f,1/16f,2/16f,4/16f,2/16f,1/16f,2/16f,1/16f};
        return new ConvolveOp(new Kernel(3,3,kernel),ConvolveOp.EDGE_NO_OP,null).filter(sky,null);
    }
    public static void main(String[] args) throws Exception {
        landscape();
        try(var output=new BufferedOutputStream(new FileOutputStream("src/main/resources/dev/mist/polar.mjpg"))) {
            var writer=ImageIO.getImageWritersByFormatName("jpeg").next();
            var params=writer.getDefaultWriteParam();
            params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            params.setCompressionQuality(.55f);
            for(int i=0;i<96;i++) {
                var bytes=new ByteArrayOutputStream();
                try(var data=ImageIO.createImageOutputStream(bytes)) {
                    writer.setOutput(data);
                    writer.write(null,new IIOImage(frame(TAU*i/96),null,null),params);
                }
                bytes.writeTo(output);
            }
            writer.dispose();
        }
    }
}
