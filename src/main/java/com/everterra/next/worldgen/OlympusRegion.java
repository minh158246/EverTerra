package com.everterra.next.worldgen;

import com.everterra.next.worldgen.geography.GeographyEngine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import java.util.*;

/**
 * Seed-owned, dispersed sacred massifs: lower Mediterranean foothills, radial
 * incisions and carbonate pinnacles, a broad alpine bench and sacred throne.
 * Previous mythic province surfaces retain exact priority even on their margins.
 */
public final class OlympusRegion {
    public static final int REGION_SPACING=16384;
    public static final int TEMPLE_MIN_SPACING=8500;
    public static final int SUMMIT_FLOOR=260;
    public enum Zone {
        DION_FOOTHILLS("olympus_dion_foothills"),
        MUSES_PLATEAU("olympus_muses_plateau"),
        MYTIKAS_CROWN("olympus_mytikas_crown"),
        STEFANI_THRONE("olympus_stefani_throne"),
        CHAOS_SANCTUM("olympus_chaos_sanctum"),
        CRONUS_CITADEL("olympus_chronos_citadel");
        public final String id; Zone(String id){this.id=id;}
    }
    /** Y is the floor block elevation, rx/rz are inclusive, axis-aligned half extents. */
    public record Site(int kind,int x,int y,int z,int rx,int rz,int facing){}
    public record Sample(double weight,double height,Zone zone,double platform) {
        public double blend(double base,double oldKunlun,double oldFrontier){
            // Old provinces remain bit-identical, including their edges.
            if(oldKunlun>0 || oldFrontier>0)return 0;
            return weight*smooth(18,34,base);
        }
        public double elevation(double old,double base,double oldKunlun,double oldFrontier) {
            return Mth.lerp(blend(base,oldKunlun,oldFrontier),old,height);
        }
    }
    private record Cell(int cx,int cz,int x,int z,double rx,double rz,double phase,boolean enabled,List<Site> sites){}
    private static final Sample NONE=new Sample(0,0,null,0);
    private final long seed;
    private final GeographyEngine geo;
    private final KunlunRegion exclusionKunlun;
    private final MythicFrontier exclusionFrontier;
    private final Map<Long,Cell> cache=Collections.synchronizedMap(new LinkedHashMap<Long,Cell>(64,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<Long,Cell> e){return size()>384;}
    });
    // Shared between the density model, climate resolver, locate and chunk decoration.
    // Determinism never depends on the cache; it may evict old seeds.
    private static final Map<Long,OlympusRegion> WORLDS=new LinkedHashMap<Long,OlympusRegion>(8,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<Long,OlympusRegion> e){return size()>10;}
    };
    public static synchronized OlympusRegion model(long seed){
        return WORLDS.computeIfAbsent(seed,OlympusRegion::new);
    }
    public static OlympusRegion model(ServerLevel level){return model(level.getSeed());}
    public OlympusRegion(long seed){this.seed=seed;geo=new GeographyEngine(seed);exclusionKunlun=new KunlunRegion(seed);exclusionFrontier=new MythicFrontier(seed);}
    private double base(int x,int z){
        double m=geo.sampleTerrain(PlanetTerrainDensity.modelCoordinate(x),PlanetTerrainDensity.modelCoordinate(z)).elevationMeters();
        return Mth.clamp(m/(m<0?30:16),-103,228);
    }
    private boolean suitable(int x,int z) {
        return base(x,z)>38 && exclusionKunlun.sample(x,z).weight()<=0 && exclusionFrontier.sample(x,z).weight()<=0;
    }
    /** A seed cell contains one sacred complex, always. No satellites on the Pantheon summit.
     * Independent seed-owned classification makes rare temples findable without chunk tickets. */
    public int templeKind(int cx,int cz){
        return new LegacyRandomSource(seed^Mth.getSeed(cx,0x53414352,cz)).nextInt(7);
    }
    private Site makeSite(int kind,int x,int z){
        return switch(kind){
            case 0 -> new Site(0,x,SUMMIT_FLOOR,z,57,114,0);
            case 1 -> new Site(1,x-780,204,z+320,39,24,0);
            case 2 -> new Site(2,x+770,192,z+340,53,106,0);
            case 3 -> new Site(3,x+230,211,z-770,39,24,0);
            case 4 -> new Site(4,x-240,184,z+925,39,24,0);
            case 5 -> new Site(5,x-805,144,z-680,75,50,0);
            case 6 -> new Site(6,x+890,164,z-680,65,42,0);
            default -> throw new IllegalArgumentException("bad Olympus temple "+kind);
        };
    }
    private int fit(int kind,int x,int z,double rx,double rz) {
        if(!suitable(x,z))return -100;
        int n=1;
        // Survey core and wider mountain margins; a mass cropped by an older realm
        // or sea is rejected rather than squashing its terraces into isolated islands.
        for(double scale:new double[]{.50,.86})for(int i=0;i<8;i++){
            double a=i*Math.PI/4;
            if(suitable(x+(int)Math.round(rx*scale*Math.cos(a)),z+(int)Math.round(rz*scale*Math.sin(a))))n++;
        }
        // Exact temple rectangles and aprons, tested separately with a conservative buffer.
        {var s=makeSite(kind,x,z);
            if(!suitable(s.x,s.z))return -100;
            for(int dz:new int[]{-s.rz-32,0,s.rz+32})
                for(int dx:new int[]{-s.rx-32,0,s.rx+32})
                    if(!suitable(s.x+dx,s.z+dz))return -100;
        }
        return n;
    }
    private Cell cell(int cx,int cz) {
        long key=((long)cx<<32)^(cz&0xffffffffL);var cached=cache.get(key);if(cached!=null)return cached;
        synchronized(cache){
            cached=cache.get(key);if(cached!=null)return cached;
            var rng=new LegacyRandomSource(seed^Mth.getSeed(cx,0x4f4c59,cz));
            int x=cx*REGION_SPACING+REGION_SPACING/2+(int)((rng.nextDouble()-.5)*420);
            int z=cz*REGION_SPACING+REGION_SPACING/2+(int)((rng.nextDouble()-.5)*420);
            double rx=1800+rng.nextDouble()*520,rz=1620+rng.nextDouble()*450,phase=rng.nextDouble()*Math.TAU;
            int kind=templeKind(cx,cz);
            int bx=x,bz=z,best=-101; double brx=rx,brz=rz;
            // Candidate shifts remain inside the seed cell with wide separating gaps.
            int[][] offsets={{0,0},{-2600,0},{2600,0},{0,-2600},{0,2600},
                    {-2600,-2600},{2600,-2600},{-2600,2600},{2600,2600},
                    {-1350,-1350},{1350,-1350},{-1350,1350},{1350,1350}};
            outer: for(double shrink:new double[]{1,.90,.80})for(var off:offsets){
                int xx=x+off[0],zz=z+off[1]; int score=fit(kind,xx,zz,rx*shrink,rz*shrink);
                if(score>best){best=score;bx=xx;bz=zz;brx=rx*shrink;brz=rz*shrink;}
                if(score==17)break outer;
            }
            boolean enabled=best>=15;
            Cell c=new Cell(cx,cz,bx,bz,brx,brz,phase,enabled,enabled?List.of(makeSite(kind,bx,bz)):List.of());
            cache.put(key,c);return c;
        }
    }
    public List<Site> sites(int cx,int cz){return cell(cx,cz).sites;}
    public List<Site> nearbySites(int x,int z,int radius) {
        var out=new ArrayList<Site>();
        // A cell's footprint never crosses its boundary; search the requested disk's cells only.
        int span=REGION_SPACING;
        for(int cz=Math.floorDiv(z-radius-80,span);cz<=Math.floorDiv(z+radius+80,span);cz++)
            for(int cx=Math.floorDiv(x-radius-80,span);cx<=Math.floorDiv(x+radius+80,span);cx++)
                for(var s:sites(cx,cz))
                    if(Math.abs((long)s.x-x)<=radius+s.rx && Math.abs((long)s.z-z)<=radius+s.rz)out.add(s);
        return out;
    }
    public List<int[]> candidates(int cx,int cz) {
        var c=cell(cx,cz);if(!c.enabled)return List.of();
        var out=new ArrayList<int[]>();
        for(int iz=-12;iz<=12;iz++)for(int ix=-12;ix<=12;ix++)
            if(ix*ix+iz*iz<=156)out.add(new int[]{c.x+(int)Math.round(c.rx*ix/12),c.z+(int)Math.round(c.rz*iz/12)});
        for(var s:c.sites)out.add(new int[]{s.x,s.z});
        return out;
    }
    public Sample sample(int x,int z) {
        Cell c=cell(Math.floorDiv(x,REGION_SPACING),Math.floorDiv(z,REGION_SPACING));
        if(!c.enabled)return NONE;
        double dx=x-c.x,dz=z-c.z;
        if(Math.abs(dx)>c.rx*1.25 || Math.abs(dz)>c.rz*1.25)return NONE;
        double u=dx/c.rx,v=dz/c.rz;
        double theta=Math.atan2(v,u),r=Math.hypot(u,v);
        // Two-sided asymmetry, like the abrupt eastern cliffs and gentler southern approach.
        double warp=1+.037*Math.sin(theta*5+c.phase)+.025*Math.cos(theta*9-c.phase);
        double d=r*warp,weight=1-smooth(.76,1.18,d);
        if(weight<=0)return NONE;
        double body=86+146*(1-smooth(.10,1.06,d));
        // Sharp individual glacial horns of the Mytikas-Skolio ridge, with cirque
        // hollows and radiating gullies. They look distinct from the Kunlun belt.
        double peak1=Math.exp(-sq((u+.29)/.18)-sq((v+.38)/.23));
        double peak2=Math.exp(-sq((u-.29)/.22)-sq((v+.29)/.18));
        double peak3=Math.exp(-sq((u+.50)/.20)-sq((v-.12)/.26));
        double ridge=40*peak1+38*peak2+24*peak3;
        double cuts=Math.pow(.5+.5*Math.cos(theta*6+c.phase+1.2*r),8)
                *smooth(.16,.38,r)*(1-smooth(.80,1.05,r));
        double steepness=smooth(.30,.63,r);
        double gully=52*cuts+10*steepness*Math.sin(v*10-u*6+c.phase);
        double grain=6*noise(x,z,56,0x4e31L)+3.5*noise(x,z,22,0x4e32L)+1.25*noise(x,z,9,0x4e33L);
        double h=body+ridge-gully+grain*(.6+steepness*.8);
        // Muses' alpine bench is gently rolling rather than a perfectly flat slab.
        double bench=Math.exp(-sq((u-.24)/.43)-sq((v-.10)/.49));
        double benchHeight=206-17*smooth(0,.65,Math.hypot(u-.24,v-.10))+grain*.36;
        h=Mth.lerp(bench*.76,h,benchHeight);
        // Chaos is a primordial rift, separated from the bright summit by a
        // broken rim of rock. An irregular caldera bowl keeps this a hidden,
        // distinctive region rather than simply a recoloured temple terrace.
        var sacred=c.sites.getFirst();
        double chaosD=Double.POSITIVE_INFINITY,cronusD=Double.POSITIVE_INFINITY;
        if(sacred.kind==5){
        var chaos=sacred;
        double chaosX=(x-chaos.x)/255.0,chaosZ=(z-chaos.z)/210.0;
        double ct=Math.atan2(chaosZ,chaosX);
        chaosD=Math.hypot(chaosX,chaosZ)*(1+.075*Math.sin(ct*5+c.phase)+.045*Math.cos(ct*9));
        if(chaosD<1.42){
            double rim=144+78*smooth(.35,1.0,chaosD)+9*Math.exp(-sq((chaosD-1.02)/.19))*Math.sin(ct*6+c.phase);
            rim+=noise(x,z,27,0xca05L)*5*(1-smooth(.05,.32,chaosD));
            h=Mth.lerp(1-smooth(1.02,1.42,chaosD),h,rim);
        }
        }
        // Cronus' separate ancient fault citadel. A darker bronze-coloured
        // plateau hangs between a broken shoulder and an incised ravine.
        if(sacred.kind==6){
        var cronus=sacred;
        double cronusX=(x-cronus.x)/228.0,cronusZ=(z-cronus.z)/190.0;
        double rt=Math.atan2(cronusZ,cronusX);
        cronusD=Math.hypot(cronusX,cronusZ)*(1+.050*Math.sin(rt*4+c.phase));
        if(cronusD<1.38){
            double scar=164+41*smooth(.40,1.05,cronusD)+8*Math.sin(rt*4+c.phase)*smooth(.38,.8,cronusD);
            h=Mth.lerp(1-smooth(1.02,1.38,cronusD),h,scar);
        }
        }
        // On the Pantheon massif only, natural horns stay below the true summit terrace.
        // Smoothly compress the tallest rock, rather than clipping it into a flat plateau.
        if(sacred.kind==0&&h>242)h=242+17*(1-Math.exp(-(h-242)/18));
        h=Mth.clamp(h,76,282);
        double apron=0;int kind=-1;
        // Compact natural terraces with exact, broad temple cores. Smooth blends
        // are continuous on the unrotated construction rectangles.
        for(var s:c.sites){
            double ax=Math.abs((long)x-s.x)-s.rx-12,az=Math.abs((long)z-s.z)-s.rz-12;
            double outside=Math.hypot(Math.max(0,ax),Math.max(0,az));
            if(outside>62)continue;
            double p=1-smooth(0,62,outside);
            if(p>apron){
                apron=p;kind=s.kind;
                // PlanetTerrainDensity applies a smooth high-altitude compression after
                // the regional blend. Invert it at high exact terraces, so the summit
                // platform remains exactly floor+1 while both sides blend continuously.
                double target=s.y+1;
                if(target>240){double compressionRatio=(target-240)/65;target=240+32.5*Math.log((1+compressionRatio)/(1-compressionRatio));}
                h=Mth.lerp(p,h,target);
            }
        }
        Zone zone;
        weight=Math.max(weight,apron);
        if(kind==6&&apron>.16||cronusD<1.10)zone=Zone.CRONUS_CITADEL;
        else if(kind==5&&apron>.16||chaosD<1.10)zone=Zone.CHAOS_SANCTUM;
        else if(kind==0&&apron>.30)zone=Zone.STEFANI_THRONE;
        else if(kind>=1&&apron>.20)zone=Zone.MUSES_PLATEAU;
        else if(h>=236 || ridge>32)zone=Zone.MYTIKAS_CROWN;
        else if(h>=171&&d<.79)zone=Zone.MUSES_PLATEAU;
        else zone=Zone.DION_FOOTHILLS;
        return new Sample(weight,h,zone,apron);
    }
    /** Exact geographic gate for river carve and placement checks. */
    public double activeWeight(int x,int z,double base) {
        if(base<=18)return 0;
        var s=sample(x,z);if(s.weight()<=0)return 0;
        // Frontier's excluded mountain realms are all terrestrial, and only positive
        // influence is excluded (Penglai exists strictly below sea at base<-8).
        return s.blend(base,exclusionKunlun.sample(x,z).weight(),exclusionFrontier.sample(x,z).weight());
    }
    public static boolean protectedColumn(ServerLevel l,int x,int z){
        if(!PlanetTerrainDensity.usesOlympus(l.getChunkSource().getGenerator()))return false;
        double base=l.getChunkSource().randomState().sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-PlanetTerrainDensity.SEA_LEVEL;
        return model(l).activeWeight(x,z,base)>.12;
    }
    public static boolean protectedChunk(ServerLevel l,net.minecraft.world.level.ChunkPos c){
        if(!PlanetTerrainDensity.usesOlympus(l.getChunkSource().getGenerator()))return false;
        // Full guard: a chunk may straddle a narrow fade edge, so sample corners and centre.
        for(int dz:new int[]{0,8,15})for(int dx:new int[]{0,8,15})
            if(protectedColumn(l,c.getMinBlockX()+dx,c.getMinBlockZ()+dz))return true;
        return false;
    }
    private static double sq(double x){return x*x;}
    static double smooth(double lo,double hi,double x){double t=Mth.clamp((x-lo)/(hi-lo),0,1);return t*t*(3-2*t);}
    private double hash(int x,int z,long salt){
        long h=seed^Mth.getSeed(x,41,z)^salt;h=(h^(h>>>30))*0xbf58476d1ce4e5b9L;h=(h^(h>>>27))*0x94d049bb133111ebL;return ((h^(h>>>31))>>>11)*0x1.0p-53*2-1;
    }
    private double noise(int x,int z,int scale,long salt){
        int ix=Math.floorDiv(x,scale),iz=Math.floorDiv(z,scale);double a=Math.floorMod(x,scale)/(double)scale,b=Math.floorMod(z,scale)/(double)scale;
        a=a*a*(3-2*a);b=b*b*(3-2*b);
        return Mth.lerp(b,Mth.lerp(a,hash(ix,iz,salt),hash(ix+1,iz,salt)),Mth.lerp(a,hash(ix,iz+1,salt),hash(ix+1,iz+1,salt)));
    }
}
