package com.everterra.next.worldgen;

import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

/** Finite, seed-owned regional belts; coordinates are block-scale, not real-world metres.
 * Parallel ridges, a longitudinal valley, erosion spurs, aridity and fault pockets share one geometry. */
public final class KunlunRegion {
    public static final int REGION_SPACING=6144;
    public enum Zone {
        FOOTHILLS("kunlun_foothills"), MEADOW("kunlun_alpine_meadow"), SCREE("kunlun_scree"),
        GLACIER("kunlun_glacier"), THUNDER("kunlun_thunder_valley"), JADE("kunlun_jade_gorge"),
        SALT("kunlun_salt_basin"), THERMAL("kunlun_thermal_springs");
        public final String id;Zone(String id){this.id=id;}
    }
    public record Sample(double weight,double terrain,double moisture,double crest,double valley,
                         double thunder,double jade,double salt,double spring,int saltWater,int springWater){
        public double blend(double baseAboveSea){return weight*smooth(12,35,baseAboveSea);}
        public boolean active(double baseAboveSea){return blend(baseAboveSea)>.34;}
        public double elevation(double oldHeight,double baseAboveSea){return Mth.lerp(blend(baseAboveSea),oldHeight,terrain);}
        public Zone zone(double surface,double baseAboveSea){
            if(!active(baseAboveSea)||surface<76)return null;
            if(spring>.06&&surface<springWater+24)return Zone.THERMAL;
            if(salt>.12&&surface<145)return Zone.SALT;
            if(surface>=221+moisture*9||surface>=204&&crest>.76&&moisture>.47)return Zone.GLACIER;
            if(thunder>.25&&surface<190)return Zone.THUNDER;
            if(jade>.31&&surface<212)return Zone.JADE;
            if(surface>=187||surface>=163&&moisture<.28)return Zone.SCREE;
            if(surface>=132&&moisture>.30||surface>=148&&valley>.38)return Zone.MEADOW;
            return Zone.FOOTHILLS;
        }
    }
    private static final Sample NONE=new Sample(0,0,0,0,0,0,0,0,0,108,136);
    private final long seed;
    private final ThreadLocal<Range[]> cache=ThreadLocal.withInitial(()->new Range[16]);
    public KunlunRegion(long seed){this.seed=seed;}
    private Range range(int cx,int cz){
        var entries=cache.get();int slot=(cx&3)+(cz&3)*4;Range r=entries[slot];
        if(r!=null&&r.cx==cx&&r.cz==cz)return r;
        var rng=new LegacyRandomSource(seed^Mth.getSeed(cx,0x4B554E,cz));
        boolean enabled=rng.nextDouble()<.72; // potential land belt; coast/sea is independently gated
        double x=(cx+.5)*REGION_SPACING+(rng.nextDouble()-.5)*1700;
        double z=(cz+.5)*REGION_SPACING+(rng.nextDouble()-.5)*1700;
        double angle=(rng.nextDouble()-.5)*1.1;// approximately E-W, regionally bent
        double length=1750+rng.nextDouble()*550,width=760+rng.nextDouble()*240;
        double phase=rng.nextDouble()*Math.TAU, wet=.28+rng.nextDouble()*.37;
        r=new Range(cx,cz,enabled,x,z,Math.cos(angle),Math.sin(angle),length,width,phase,wet,rng.nextBoolean()?1:-1,null);
        if(enabled)r=r.withSpring(r.findSpring());
        entries[slot]=r;return r;
    }
    /** Coarse surface candidates plus exact micro-basin cores for /locate. */
    public java.util.List<int[]> candidates(int cx,int cz){
        Range r=range(cx,cz);if(!r.enabled)return java.util.List.of();
        java.util.ArrayList<int[]> result=new java.util.ArrayList<>();
        for(int u=-8;u<=8;u++)for(int v=-8;v<=8;v++){
            if(u*u+v*v>81)continue;
            result.add(point(r,u*.10,v*.10));
        }
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            if(r.springSite!=null)result.add(point(r,(r.springSite.along+x*10)/r.length,(r.springSite.cross+z*8)/r.width));
            result.add(point(r,.53+x*35/r.length,-.04+z*20/r.width));
        }
        return result;
    }
    private static int[] point(Range r,double u,double v){
        double along=u*r.length;
        double across=v*r.width+r.width*(.14*Math.sin(u*4.1+r.phase)+.045*Math.sin(u*11.8-r.phase));
        return new int[]{(int)Math.round(r.x+along*r.cos-across*r.sin),(int)Math.round(r.z+along*r.sin+across*r.cos)};
    }
    public Sample sample(int x,int z){
        int cx=Math.floorDiv(x,REGION_SPACING),cz=Math.floorDiv(z,REGION_SPACING);
        Sample best=NONE;
        for(int j=cz-1;j<=cz+1;j++)for(int i=cx-1;i<=cx+1;i++){
            Range r=range(i,j);if(!r.enabled)continue;
            Sample s=r.sample(x,z);if(s.weight>best.weight)best=s;
        }
        return best;
    }
    private record SpringSite(double along,double cross,double major,double minor,int water,double rimMin,double rawCenter){}
    private record Relief(double terrain,double moisture,double crest,double valley,double thunder,double jade){}
    private record Range(int cx,int cz,boolean enabled,double x,double z,double cos,double sin,double length,
                         double width,double phase,double wet,int faultSide,SpringSite springSite){
        Range withSpring(SpringSite site){return new Range(cx,cz,enabled,x,z,cos,sin,length,width,phase,wet,faultSide,site);}
        private double bend(double u){return width*(.14*Math.sin(u*4.1+phase)+.045*Math.sin(u*11.8-phase));}
        /** Select a low, gently sloping fault-foot site, then set water below its surrounding natural relief.
         * Selection belongs to the seed/range and is independent of chunk generation order. */
        private SpringSite findSpring(){
            double major=34+5*(.5+.5*Math.sin(phase)),minor=22+4*(.5+.5*Math.cos(phase));
            double wantedA=-length*.52,wantedC=width*.085,bestScore=Double.POSITIVE_INFINITY,bestA=wantedA,bestC=wantedC;
            for(int i=-5;i<=5;i++)for(int j=-3;j<=3;j++){
                double a=wantedA+i*28,c=wantedC+j*19;
                double center=relief(a,c).terrain,min=center,max=center;
                for(int k=0;k<12;k++){double angle=k*Math.TAU/12;
                    double h=relief(a+major*1.34*Math.cos(angle),c+minor*1.34*Math.sin(angle)).terrain;
                    min=Math.min(min,h);max=Math.max(max,h);}
                double score=(max-min)*1.4+Math.max(0,center-min)*1.2+Math.max(0,center-135)*.12
                        +Math.hypot(i*28,j*19)*.027;
                if(center<91||center>178)score+=50;
                if(score<bestScore){bestScore=score;bestA=a;bestC=c;}
            }
            double center=relief(bestA,bestC).terrain,rimMin=Double.POSITIVE_INFINITY;
            // Dense pre-carve rim survey with margin for warped banks and 8-block terrain interpolation.
            for(int da=-60;da<=60;da+=4)for(int dc=-44;dc<=44;dc+=4){
                double d=Math.hypot(da/major,dc/minor);
                if(d<.64||d>1.65)continue;
                rimMin=Math.min(rimMin,relief(bestA+da,bestC+dc).terrain);
            }
            int water=(int)Math.floor(Math.min(center-2,rimMin-4));
            return new SpringSite(bestA,bestC,major,minor,water,rimMin,center);
        }
        private double noise(double x,double z,long salt){
            int ix=(int)Math.floor(x),iz=(int)Math.floor(z);
            double tx=x-ix,tz=z-iz;tx=tx*tx*(3-2*tx);tz=tz*tz*(3-2*tz);
            return Mth.lerp(tz,Mth.lerp(tx,hash(ix,iz,salt),hash(ix+1,iz,salt)),
                    Mth.lerp(tx,hash(ix,iz+1,salt),hash(ix+1,iz+1,salt)));
        }
        private double hash(int x,int z,long salt){
            long h=Mth.getSeed(x+cx*193,cz*127,z)^salt^Double.doubleToLongBits(phase);
            h=(h^(h>>>30))*0xbf58476d1ce4e5b9L;h=(h^(h>>>27))*0x94d049bb133111ebL;h^=h>>>31;
            return ((h>>>11)*0x1.0p-53)*2-1;
        }
        private Relief relief(double along,double cross){
            double u=along/length,v=cross/width;
            double spineWarp=.028*noise(along/125,cross/160,0x64a3L);
            double r1=v-.36-.035*Math.sin(u*8+phase)-spineWarp,r2=v+.37+.04*Math.sin(u*7-phase)+.8*spineWarp;
            double ridge1=Math.exp(-square(r1/.15)),ridge2=Math.exp(-square(r2/.17));
            double broad1=Math.exp(-square(r1/.33)),broad2=Math.exp(-square(r2/.32));
            double crest=Math.max(ridge1,ridge2);
            double valley=Math.exp(-square(v/.16));
            double peak1=Math.pow(wave(along/175+phase),1.45),peak2=Math.pow(wave(along/210-phase+1.5),1.38);
            double alpine=23*Math.max(broad1,broad2)+Math.pow(ridge1,1.25)*(83+47*peak1)+Math.pow(ridge2,1.20)*(74+50*peak2);
            double relief=Math.max(broad1,broad2);
            double ragged=13*noise(along/61,cross/43,0x482L)+9*noise(along/24,cross/20,0x986L)+5.4*noise(along/11,cross/13,0x796L);
            double crags=8*(Math.abs(noise(along/19,cross/33,0x369L))-.38)*relief;
            ragged+=crags;
            double spur=4*Math.sin(along/42+v*19)*Math.sin(cross/46+phase)
                        +ragged*(.28+.86*relief);
            double moisture=Mth.clamp(wet+.19*u-.18*v+.075*Math.sin(along/120+phase)+.048*noise(along/87,cross/64,0x11c9L),.12,.91);
            double terrain=122+17*u+9*Math.sin(along/185+phase)+alpine+spur;
            // A floor tilted gently along the structural valley; ridges remain sharp above it.
            terrain-=13*valley;
            // Erosion follows warped gullies rather than parallel contour steps. Fine-scale
            // rock ribs and fractured high crest run across the large, preserved ridges.
            double ravine=noise((along+22*noise(along/84,cross/96,0x7a2L))/45,cross/79,0x8adL);
            double gully=(1-smooth(.045,.24,Math.abs(ravine)))*smooth(.18,.85,relief);
            terrain-=gully*(4+7*Math.max(ridge1,ridge2));
            terrain+=3.8*noise(along/13,cross/11,0xe12L)*smooth(.13,.82,relief);
            double fracture=Math.abs(noise(along/23,(cross+15*noise(along/67,cross/51,0x2b7L))/34,0x1bcL));
            terrain-=5.8*(1-smooth(.035,.15,fracture))*smooth(.72,.97,crest)*smooth(211,242,terrain);
            // Localised fictional lightning field within the broad fault valley; not on every crest.
            double thunder=valley*(1-smooth(.18,.52,Math.abs(u+.12)))*(.65+.35*wave(along/175-phase));
            double faultLine=faultSide*.56+.024*noise(along/136,cross/300,0x772L);
            double jade=Math.exp(-square((v-faultLine)/.115))*(.55+.45*wave(along/130+phase))*(1-smooth(.58,.90,Math.abs(u)));
            // Narrow, irregular fault channel; exposed lips remain as abrupt rock faces.
            double trace=faultLine+.009*noise(along/48,cross/90,0x1eaL);
            double cut=Math.abs(v-trace)/.022;
            terrain-=42*jade*Math.exp(-Math.pow(cut,2.7))*(.86+.14*noise(along/58,cross/40,0x91eL));
            terrain+=9*jade*noise(along/18,cross/16,0x288L);
            return new Relief(terrain,moisture,crest,valley,thunder,jade);
        }
        Sample sample(int bx,int bz){
            double dx=bx-x,dz=bz-z;
            if(Math.abs(dx)>length+width||Math.abs(dz)>length+width)return NONE;
            double along=dx*cos+dz*sin;
            if(Math.abs(along)>length)return NONE;
            double u=along/length;
            double bend=width*(.14*Math.sin(u*4.1+phase)+.045*Math.sin(u*11.8-phase));
            double cross=dz*cos-dx*sin-bend;
            double v=cross/width;
            double extent=Math.sqrt(u*u+v*v);
            if(extent>=1)return NONE;
            double weight=1-smooth(.77,1,extent);
            Relief r=relief(along,cross);double terrain=r.terrain;
            // Closed leeward salt depression and a much smaller warm fault spring.
            double saltX=(along-length*.53)/(.17*length),saltZ=(cross+width*.04)/(.16*width);
            double saltD=Math.hypot(saltX+.15*noise(along/89,cross/73,0x4c1L)+.12*saltZ,
                    saltZ+.23*noise(along/61,cross/57,0x9a1L));
            double salt=1-smooth(.72,1.3,saltD);
            if(salt>0){double basin=102.8+17.5*smooth(.44,1.15,saltD)+2.1*noise(along/42,cross/37,0x771L)+.8*noise(along/15,cross/17,0x992L);terrain=Mth.lerp(salt,terrain,basin);}
            double spring=0;int springWater=136;
            if(springSite!=null){
                double sx=along-springSite.along,sz=cross-springSite.cross;
                springWater=springSite.water;
                if(Math.abs(sx)<72&&Math.abs(sz)<60){
                    double d=Math.hypot((sx+.22*sz+5*noise(sx/19,sz/17,0x393L))/springSite.major,
                            (sz+4*noise(sx/15,sz/20,0x545L))/springSite.minor);
                    spring=1-smooth(.71,1.30,d);
                    // Excavation only: never elevate existing ground to meet flat pool water.
                    // Inside the unchanged dry rim the bottom rises irregularly from four blocks down.
                    if(d<.84){
                        double floor=springWater-4.4+8.8*smooth(.27,.83,d)
                                +1.15*noise(sx/12,sz/13,0x8f1L)+.55*noise(sx/7,sz/8,0x35aL);
                        double blend=1-smooth(.57,.84,d);
                        terrain=Math.min(terrain,Mth.lerp(blend,terrain,floor));
                    }
                }
            }
            return new Sample(weight,Math.min(288,Math.max(81,terrain)),r.moisture,r.crest,r.valley,r.thunder,r.jade,salt,spring,108,springWater);
        }
    }
    private static double wave(double x){double a=.5+.5*Math.cos(x);return Math.pow(a,2.1);}
    private static double square(double x){return x*x;}
    static double smooth(double start,double end,double value){double t=Mth.clamp((value-start)/(end-start),0,1);return t*t*(3-2*t);}
}

