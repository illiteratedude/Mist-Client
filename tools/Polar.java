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
    static final int W=3840,H=2160;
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
            for(int i=1;i<=512;i*=2) ridge+=Math.sin((x*.022/6+Math.sin(x*.012/6)*.52+seed)*i)/Math.pow(i,.82);
            height[x]=6*(center+amplitude*ridge);
        }
        for(int x=0;x<W;x++) {
            for(int y=(int)height[x];y<H;y++) {
                int sample=Math.clamp(x-(y-(int)height[x])/2,0,W-1);
                double steep=height[Math.min(W,sample+21)]-height[Math.max(0,sample-21)];
                double light=.52+steep*.010+random.nextGaussian()*.06-(y-height[x])*.0012;
                int color=blend(dark,snow,light);
                land.setRGB(x,y,0xff000000|blend(color,0x82acc2,(y-height[x])*.00066));
            }
        }
    }
    static void spruce(Graphics2D g,int x,int y,int size,int shade) {
        g.setColor(new Color(shade));
        g.fillRect(x-size/70,y-size,Math.max(1,size/35),size);
        for(int i=0;i<90;i++) {
            double f=i/94.0;
            int by=y-size+(int)(f*size);
            for(int sign:new int[]{-1,1}) {
                int w=(int)((.07+random.nextDouble()*.16)*f*size)+1;
                int tip=x+sign*w;
                g.setColor(new Color(shade));
                g.fillPolygon(new int[]{x,tip,x},new int[]{by-size/15,by+w/3,by+size/12},3);
                for(int j=0;j<w;j+=2) {
                    int py=by-size/15+(size/15+w/3)*j/w;
                    int l=random.nextInt(2+size/42);
                    g.setColor(new Color(blend(shade,0xbedaef,random.nextDouble()*.5)));
                    g.drawLine(x+j*sign,py,x+(j+l)*sign,py-l/2);
                }
            }
        }
    }
    static void landscape() {
        Graphics2D g=land.createGraphics();
        mountains(g,156,32,0x536e91,0xf2eeff,1);
        mountains(g,192,48,0x172b4d,0xc3deef,5.1);
        for(int x=0;x<W;x++) {
            int bank=(int)(1392+66*Math.cos(.019*x/6));
            for(int y=bank;y<H;y++) {
                double shine=Math.cos(x*.023/6+y*.001/6+random.nextGaussian()*.14);
                land.setRGB(x,y,0xff000000|blend(0x13243e,0x8cbdd3,.3+.2*shine+random.nextDouble()*.23));
            }
            if(x%7==0) spruce(g,x,bank,random.nextInt(48,198),0x293d54);
        }
        for(int i=0;i<5;i++) {
            for(int x=0;x<W;x++) {
                int bank=(int)(1500+i*126+Math.sin(.016*x/6+i)*84+510*Math.sin(x*.005/6));
                int height=120+random.nextInt(240+i*108);
                if(bank<2220 && random.nextDouble()<.022) spruce(g,x,bank,height,0x0d1d35);
                for(int y=bank;y<H;y++)
                    land.setRGB(x,y,0xff000000|blend(0x526d91,0xe6f1ff,.7-.0037*(y-bank)+random.nextDouble()*.12));
            }
        }
        spruce(g,210,1962,1308,0x0b1c2c);
        spruce(g,6048,1986,176,0x0b1c2c);
        g.dispose();
    }
    public static void main(String[] args) throws Exception {
        landscape();
        var veil=new BufferedImage(2048,512,BufferedImage.TYPE_INT_ARGB);
        for(int x=0;x<2048;x++) {
            double u=TAU*x/2048;
            double band=286+90*Math.sin(3*u)+48*Math.sin(5*u)+24*Math.cos(8*u);
            double intensity=.52+.19*Math.sin(12*u)+.12*Math.cos(53*u)+.06*Math.sin(124*u);
            for(int y=0;y<512;y++) {
                double d=band-y;
                double opacity=intensity*Math.exp(-Math.abs(d)/(d>0?112:20))*Math.min(1,y/62.);
                veil.setRGB(x,y,(int)(opacity*255)<<24|blend(0x5fffe1,0x806dcf,d/170));
            }
        }
        ImageIO.write(veil,"png",new File("src/main/resources/assets/mist/textures/aurora.png"));
        for(int y=0;y<1500;y++) {
            int color=blend(0x071429,0x9cbde2,Math.pow(y/1230.,1.4));
            for(int x=0;x<W;x++) sky.setRGB(x,y,color);
        }
        var g=sky.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        for(int i=0;i<1700;i++) {
            g.setColor(new Color(255,255,255,random.nextInt(70,245)));
            int r=random.nextInt(1,5);
            g.fillOval(random.nextInt(W),random.nextInt(1020),r,r);
        }
        g.setPaint(new RadialGradientPaint(3030,510,480,new float[]{0,.22f,1},
                new Color[]{new Color(220,244,255,210),new Color(189,224,255,100),new Color(190,230,255,0)}));
        g.fillRect(2550,30,960,960);
        g.setColor(new Color(0xe4f6ff));
        g.fillOval(2946,426,168,168);
        g.drawImage(land,0,0,null);
        g.dispose();
        var writer=ImageIO.getImageWritersByFormatName("jpeg").next();
        var params=writer.getDefaultWriteParam();
        params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        params.setCompressionQuality(.92f);
        try(var data=ImageIO.createImageOutputStream(new File("src/main/resources/dev/mist/polar.jpg"))) {
            writer.setOutput(data);
            writer.write(null,new IIOImage(sky,null,null),params);
        }
        writer.dispose();
    }
}
