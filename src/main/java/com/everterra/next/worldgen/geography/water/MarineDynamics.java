package com.everterra.next.worldgen.geography.water;

/** World-space ocean dynamics; independent of player/chunk simulation distance. */
public final class MarineDynamics {
    private MarineDynamics(){}
    public static final int STORM_CELL=640, STORM_EPOCH=14400;
    public record Storm(double rain,double thunder,double strength,double windX,double windZ,
                        double centerX,double centerZ,double radius,double age) {
        public static final Storm CLEAR=new Storm(0,0,0,0,0,0,0,0,0);
    }
    public record Tide(double height,double rate){}
    public record Layer(double vx,double vy,double vz,double temperature,double thermalAnomaly){}

    public static long salt(long worldSeed){return mix(worldSeed^0xe37f12367e43bc9dL);}
    private static long mix(long h){
        h=(h^(h>>>30))*0xbf58476d1ce4e5b9L;h=(h^(h>>>27))*0x94d049bb133111ebL;return h^(h>>>31);
    }
    private static double unit(long h){return (mix(h)>>>11)*0x1.0p-53;}
    private static double smooth(double t){t=Math.clamp(t,0,1);return t*t*(3-2*t);}
    private static double lerp(double a,double b,double t){return a+(b-a)*t;}

    /** A local storm lives in a world-space birth cell, drifts, grows and decays.
     * Births are reproducible even when nobody is near and do not follow the player.
     * Neighbor and previous epoch checks avoid discontinuities at region/time edges. */
    public static Storm storm(long salt,double x,double z,double tick){
        long gx=(long)Math.floor(x/STORM_CELL),gz=(long)Math.floor(z/STORM_CELL);
        long epoch=(long)Math.floor(tick/STORM_EPOCH);
        double best=0,bx=0,bz=0,radius=0,age=0,wx=0,wz=0;
        for(long e=epoch-1;e<=epoch;e++)for(long j=gz-1;j<=gz+1;j++)for(long i=gx-1;i<=gx+1;i++){
            long h=mix(salt^i*0x9e3779b97f4a7c15L^j*0xc2b2ae3d27d4eb4fL^e*0x165667b19e3779f9L);
            if(unit(h)>.78)continue;
            double start=e*STORM_EPOCH+unit(h+1)*STORM_EPOCH*.62;
            double lifetime=4400+unit(h+2)*7500;
            double a=(tick-start)/lifetime;
            if(a<=0||a>=1)continue;
            double bearing=unit(h+3)*Math.TAU,travel=(tick-start)*(.010+unit(h+4)*.009);
            double cx=(i+.20+.60*unit(h+5))*STORM_CELL+Math.cos(bearing)*travel;
            double cz=(j+.20+.60*unit(h+6))*STORM_CELL+Math.sin(bearing)*travel;
            double rr=(255+unit(h+7)*145)*(.68+.32*Math.sin(Math.PI*a));
            double dx=x-cx,dz=z-cz,dist=Math.hypot(dx,dz);
            if(dist>=rr)continue;
            double power=smooth(a/.21)*smooth((1-a)/.30)*smooth(1-dist/rr)*(.63+.37*unit(h+8));
            if(power<=best)continue;
            best=power;bx=cx;bz=cz;radius=rr;age=a;
            double spin=unit(h+9)<.5?-1:1;double d=Math.max(32,dist);
            wx=spin*(-dz/d)*.82-dx/d*.18;wz=spin*(dx/d)*.82-dz/d*.18;
        }
        return best==0?Storm.CLEAR:new Storm(Math.clamp(best*1.8,0,1),smooth((best-.35)/.52),best,wx,wz,bx,bz,radius,age);
    }
    /** Two tides: semidiurnal common phase plus a smaller local constituent.
     * Signed vertical displacement in blocks; rate negative on ebb. */
    public static Tide tide(long salt,double x,double z,double tick){
        double phase=Math.sin(x/2300.0)*.55+Math.sin(z/3100.0)*.45;
        double a=Math.TAU*tick/12000.0+phase;
        double b=Math.TAU*tick/24000.0+phase*.5+unit(salt)*Math.TAU;
        double spring=.66+.27*(.5+.5*Math.cos(Math.TAU*tick/144000.0+unit(salt+4)*Math.TAU));
        return new Tide(spring*Math.sin(a)+.26*Math.sin(b),spring*Math.cos(a)+.13*Math.cos(b));
    }

    public static Layer layer(long salt,double x,double z,double depth,double column,double sx,double sz,double anomaly){
        double fraction=Math.clamp(depth/Math.max(1,column),0,1);
        // Wind-driven layer, then turning thermocline, then dense return flow.
        double middle=smooth((depth-4)/Math.max(6,column*.34));
        double deep=smooth((fraction-.48)/.40)*smooth((column-13)/18);
        double angle=middle*(.65+.55*Math.sin(z/1600.0+unit(salt)*Math.TAU));
        double mx=(sx*Math.cos(angle)-sz*Math.sin(angle))*(1-.43*middle);
        double mz=(sx*Math.sin(angle)+sz*Math.cos(angle))*(1-.43*middle);
        double vx=lerp(mx,-sx*.52,deep),vz=lerp(mz,-sz*.52,deep);
        double vertical=vertical(salt,x,z,depth,column);
        double tropical=.5+.5*Math.cos(z/23000.0);
        double temp=lerp(5+22*tropical,2+3*tropical,smooth(depth/Math.max(12,column*.55)))+anomaly*5;
        // Keep biological temperature distinct from the existing hot/cold damage proxy.
        return new Layer(vx,vertical,vz,temp,anomaly*(1-.7*middle));
    }
    public static double vertical(long salt,double x,double z,double depth,double column){
        if(column<10)return 0;
        double frac=Math.clamp(depth/column,0,1);
        double roll=Math.sin(x/190.0+unit(salt+21)*Math.TAU)*Math.cos(z/240.0+unit(salt+22)*Math.TAU);
        return roll*.037*Math.sin(Math.PI*frac)*smooth((column-10)/30);
    }
    /** Run-up loses energy on a rising shore; no water through a cliff. */
    public static double runup(double tide,double crest,double distance){
        return tide*Math.max(.55,1-distance*.06)+Math.max(0,crest)*.72*Math.exp(-.33*Math.max(0,distance-1));
    }
}
