package com.everterra.next.worldgen;

import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import java.util.*;

/** Seed-owned ocean-only archipelagos. Penglai, Fangzhang and Yingzhou retain
 * separate island bodies, with short shelves that blend into the real seafloor. */
public final class PenglaiRegion {
    public static final int REGION_SPACING=12288;
    public static final int DISCOVERY_SPACING=160, SANCTUARY_CLEARANCE=240;
    public static final int CELL_CULL=4700;
    private static final int ARCHIPELAGO_CULL=3400;;
    public enum Zone {
        VEILED_SEA("penglai_veiled_sea"), PEARL_COAST("penglai_pearl_coast"),
        CELESTIAL_PEAKS("penglai_celestial_peaks"), CLOUD_TERRACES("penglai_cloud_terraces"),
        SPIRIT_SPRINGS("penglai_spirit_springs"), FANGZHANG_CLIFFS("penglai_fangzhang_cliffs"),
        YINGZHOU_VALE("penglai_yingzhou_vale");
        public final String id;Zone(String id){this.id=id;}
    }
    public record Sample(double weight,double uplift,double terrain,int island,double spring,int springWater,PenglaiAo.Surface ao){
        public double oceanGate(double baseAboveSea){return 1-smooth(-20,-8,baseAboveSea);}
        public double elevation(double original,double baseAboveSea){double land=Mth.lerp(uplift*oceanGate(baseAboveSea),original,terrain); if(!ao.present())return land; return Math.max(land,Mth.lerp(ao.weight()*oceanGate(baseAboveSea),original,ao.top()));}
        public Zone zone(double surface,double baseAboveSea){
            if(weight*oceanGate(baseAboveSea)<.35)return null;
            if(surface<63.5)return Zone.VEILED_SEA;
            if(island<0||surface<77)return Zone.PEARL_COAST;
            if(island==0&&spring>.10&&surface<springWater+22)return Zone.SPIRIT_SPRINGS;
            if(island==0)return surface>=150?Zone.CELESTIAL_PEAKS:Zone.CLOUD_TERRACES;
            return island==1?Zone.FANGZHANG_CLIFFS:Zone.YINGZHOU_VALE;
        }
    }
    public record Falls(int x,int z,int height,int island){}
    public record Arch(int x,int z,double cross,double along,double halfWidth,double limit){}
    public record Wind(double vx,double vz,double shelter){}
    public Arch arch(int bx,int bz){
        var r=range(Math.floorDiv(bx,REGION_SPACING),Math.floorDiv(bz,REGION_SPACING));if(!r.enabled)return null;
        var gate=r.islands[5];
        double dx=bx-r.x,dz=bz-r.z,u=dx*r.cos+dz*r.sin-gate.x,v=-dx*r.sin+dz*r.cos-gate.z;
        double c=Math.cos(gate.tilt),s=Math.sin(gate.tilt),cross=u*c+v*s,along=-u*s+v*c;
        if(Math.abs(cross)>10||Math.abs(along)>gate.rz*1.55)return null;
        var center=r.world(gate.x,gate.z);return new Arch(center[0],center[1],cross,along,8,gate.rz*1.55);
    }
    /** Tangential approach wind with a calm sector toward the sea arch. */
    public Wind wind(int x,int z){
        var r=range(Math.floorDiv(x,REGION_SPACING),Math.floorDiv(z,REGION_SPACING));if(!r.enabled)return new Wind(0,0,0);
        double dx=x-r.x,dz=z-r.z,dist=Math.hypot(dx,dz);if(dist<200||dist>2500)return new Wind(0,0,0);
        var gate=r.world(r.islands[5].x,r.islands[5].z);
        double gx=gate[0]-r.x,gz=gate[1]-r.z,gl=Math.hypot(gx,gz);
        double alignment=(dx*gx+dz*gz)/(dist*gl);
        double shelter=smooth(.78,.98,alignment);
        double band=smooth(210,800,dist)*(1-smooth(1680,2500,dist));
        double strength=.055*band*(1-.92*shelter),inward=.018*band*shelter;
        return new Wind((-dz/dist)*strength-dx/dist*inward,(dx/dist)*strength-dz/dist*inward,shelter);
    }
    private static final Sample NONE=new Sample(0,0,0,-1,0,112,PenglaiAo.NONE);
    public record Sanctuary(int x,int y,int z,int kind,int facing,int radius){}
    public record StreamColumn(int x,int z,int y,int fallingTop,int route){}
    public record Discovery(int x,int y,int z,int island,int kind,int facing,int radius){}
    public record Cascade(int kind,List<StreamColumn> columns){}
    private record Details(List<Sanctuary> sanctuaries,List<Cascade> cascades,Map<Long,List<StreamColumn>> byChunk){}
    private final com.google.common.cache.Cache<Long,List<Sanctuary>> sanctuaryCache=com.google.common.cache.CacheBuilder.newBuilder().maximumSize(128).build(); private final com.google.common.cache.Cache<Long,Details> details=com.google.common.cache.CacheBuilder.newBuilder().maximumSize(64).build();
    private final com.google.common.cache.Cache<Long,List<Discovery>> discoveryCache=com.google.common.cache.CacheBuilder.newBuilder().maximumSize(64).build();
    private final long seed; private volatile PlanetTerrainDensity.Terrain aoBaseProbe;
    private static long pair(int x,int z){return (long)x<<32|(z&0xffffffffL);}
    private Details details(int cx,int cz){
        return details.asMap().computeIfAbsent(pair(cx,cz),ignored->{
            var r=range(cx,cz);
            if(!r.enabled)return new Details(List.of(),List.of(),Map.of());
            var sanctuaries=sanctuaries(cx,cz);
            var cascades=r.findCascades(sanctuaries);
            Map<Long,List<StreamColumn>> map=new HashMap<>();
            for(var cascade:cascades)for(var column:cascade.columns)map.computeIfAbsent(pair(column.x>>4,column.z>>4),v->new ArrayList<>()).add(column);
            return new Details(sanctuaries,cascades,map);
        });
    }
    public List<Sanctuary> sanctuaries(int cx,int cz){return sanctuaryCache.asMap().computeIfAbsent(pair(cx,cz),k->{var r=range(cx,cz);return r.enabled?r.findSanctuaries():List.of();});}
    public List<Cascade> cascades(int cx,int cz){return details(cx,cz).cascades;}
    public List<Sanctuary> nearbySanctuaries(int x,int z){
        var result=new ArrayList<Sanctuary>();
        for(var site:sanctuaries(Math.floorDiv(x,REGION_SPACING),Math.floorDiv(z,REGION_SPACING)))
            if(Math.abs(site.x-x)<=site.radius+20&&Math.abs(site.z-z)<=site.radius+20)result.add(site);
        return result;
    }
    public List<Discovery> discoveries(int cx,int cz){
        return discoveryCache.asMap().computeIfAbsent(pair(cx,cz),key->{
            var r=range(cx,cz);if(!r.enabled)return List.of();
            var sites=new ArrayList<>(r.findDiscoveries(sanctuaries(cx,cz),cascades(cx,cz),aoProbe()));
            var probe=aoProbe();
            for(var ao:aoSites(cx,cz)){
                Discovery best=null;double score=-1;
                for(double sign:new double[]{-1,1})for(double u:new double[]{-.68,-.80,-.92})for(double v:new double[]{1.18,1.30,1.42}){
                    int x=ao.blockX(u,v*sign),z=ao.blockZ(u,v*sign);var shape=ao.sample(x,z);
                    if(!shape.limb()||shape.weight()<.7||shape.top()<27||shape.top()>49)continue;
                    double base=probe.sample(PlanetTerrainDensity.HEIGHT,x,0,z);if(base>43)continue; boolean ocean=true;for(int dx:new int[]{-5,0,5})for(int dz:new int[]{-5,0,5})if(probe.sample(PlanetTerrainDensity.HEIGHT,x+dx,0,z+dz)>43)ocean=false;if(!ocean)continue;
                    double dx=x-r.x,dz=z-r.z,uu=dx*r.cos+dz*r.sin,vv=-dx*r.sin+dz*r.cos;
                    Island nearest=null;double d=100;for(var isl:r.islands){double dd=r.distance(isl,uu,vv);if(dd<d){d=dd;nearest=isl;}}
                    if(nearest==null||r.raw(nearest,uu,vv)>48)continue;
                    if(sites.stream().anyMatch(q->Math.hypot(x-q.x,z-q.z)<DISCOVERY_SPACING) || sanctuaries(cx,cz).stream().anyMatch(q->Math.hypot(x-q.x,z-q.z)<SANCTUARY_CLEARANCE))continue;
                    double merit=shape.weight()*100-Math.abs(shape.top()-41)-Math.max(0,base-37);
                    if(merit>score){score=merit;best=new Discovery(x,(int)Math.ceil(shape.top()),z,ao.kind(),4,(int)Math.floorMod(r.salt+ao.kind()*17,4L),5);}
                }
                if(best!=null)sites.add(best);
            }
            return List.copyOf(sites);
        });
    }
    public List<Discovery> nearbyDiscoveries(int x,int z){
        var list=new ArrayList<Discovery>();for(var site:discoveries(Math.floorDiv(x,REGION_SPACING),Math.floorDiv(z,REGION_SPACING)))
            if(Math.abs(x-site.x)<=site.radius+15&&Math.abs(z-site.z)<=site.radius+15)list.add(site);
        return list;
    }
    public List<StreamColumn> streamColumns(int chunkX,int chunkZ){
        return details(Math.floorDiv(chunkX*16+8,REGION_SPACING),Math.floorDiv(chunkZ*16+8,REGION_SPACING)).byChunk.getOrDefault(pair(chunkX,chunkZ),List.of());
    }
    private final ThreadLocal<Range[]> cache=ThreadLocal.withInitial(()->new Range[16]);
    public PenglaiRegion(long seed){this.seed=seed;}
    private Range range(int cx,int cz){
        int slot=(cx&3)+(cz&3)*4;var entries=cache.get();var old=entries[slot];
        if(old!=null&&old.cx==cx&&old.cz==cz)return old;
        var r=new LegacyRandomSource(seed^Mth.getSeed(cx,0x50454e47,cz));
        boolean enabled=r.nextDouble()<.68;
        double x=(cx+.5)*REGION_SPACING+(r.nextDouble()-.5)*1900,z=(cz+.5)*REGION_SPACING+(r.nextDouble()-.5)*1900;
        double angle=r.nextDouble()*Math.TAU,scale=1.22+.33*r.nextDouble();long salt=r.nextLong();
        var islands=new Island[]{
            new Island(0,0,0,455*scale,355*scale,135,.2,false),
            new Island(1,820*scale,-440*scale,335*scale,235*scale,116,-.43,false),
            new Island(2,-760*scale,460*scale,287*scale,220*scale,57,.52,false),
            // Separate, asymmetric tower-karst outliers surrounding the three main islands.
            new Island(0,510*scale,240*scale,72*scale,48*scale,85,.81,true),
            new Island(0,390*scale,490*scale,46*scale,64*scale,66,-.25,true),
            new Island(0,-420*scale,-430*scale,60*scale,34*scale,101,.35,true),
            new Island(1,620*scale,-780*scale,55*scale,40*scale,89,-.30,true),
            new Island(1,1080*scale,-710*scale,72*scale,47*scale,74,.75,true),
            new Island(2,-1110*scale,330*scale,62*scale,71*scale,48,-.40,true),
            new Island(2,-710*scale,840*scale,82*scale,48*scale,60,.13,true),
            new Island(2,-1050*scale,760*scale,48*scale,42*scale,38,.68,true)};
        var out=new Range(cx,cz,enabled,x,z,Math.cos(angle),Math.sin(angle),salt,islands,null,List.of(),new int[]{1,1,-1});
        if(enabled){out=out.withSigns(selectAoSigns(out));out=out.withSpring(out.findSpring());out=out.withFalls(out.findFalls());}
        entries[slot]=out;return out;
    }
    private PlanetTerrainDensity.Terrain aoProbe(){
        var p=aoBaseProbe;if(p!=null)return p;
        synchronized(this){if(aoBaseProbe==null)aoBaseProbe=new PlanetTerrainDensity.Terrain(seed);return aoBaseProbe;}
    }
    /** The original HEIGHT field does not call Penglai. Probe only that field at a
     * handful of candidate points: the turtle faces deeper water, away from towers. */
    private int[] selectAoSigns(Range r){
        int[] signs={1,1,-1};var probe=aoProbe();
        for(int i=0;i<3;i++){
            var isl=r.islands[i];double c=Math.cos(isl.tilt),s=Math.sin(isl.tilt),best=Double.POSITIVE_INFINITY;
            int preferred=signs[i];
            for(int sign:new int[]{preferred,-preferred}){
                double worst=0,sum=0,collision=0;
                for(double u:new double[]{1.34,1.44,1.56})for(double v:new double[]{-.16,0,.16}){
                    double xx=isl.x+sign*(u*isl.rx*c-v*isl.rz*s),zz=isl.z+sign*(u*isl.rx*s+v*isl.rz*c);
                    int[] w=r.world(xx,zz);double base=probe.sample(PlanetTerrainDensity.HEIGHT,w[0],0,w[1]);
                    double bad=Math.max(0,base-36);worst=Math.max(worst,bad);sum+=bad;
                    // Avoid an emergent rock tower or another island crossing the skull.
                    double nearest=Double.POSITIVE_INFINITY;Island other=null;
                    for(var o:r.islands){double d=r.distance(o,xx,zz);if(d<nearest){nearest=d;other=o;}}
                    if(other!=null)collision+=Math.max(0,r.raw(other,xx,zz)-58);
                }
                double score=worst*12+sum+collision*3+(sign==preferred?0:.01);
                if(score<best){best=score;signs[i]=sign;}
            }
        }
        return signs;
    }
    public Sample sample(int x,int z){
        int cx=Math.floorDiv(x,REGION_SPACING),cz=Math.floorDiv(z,REGION_SPACING);
        // The archipelago plus jitter never reaches the next cell except near a boundary.
        Sample best=NONE;
        for(int j=cz-1;j<=cz+1;j++)for(int i=cx-1;i<=cx+1;i++){
            if(Math.abs(x-(i+.5)*REGION_SPACING)>CELL_CULL||Math.abs(z-(j+.5)*REGION_SPACING)>CELL_CULL)continue;var r=range(i,j);if(!r.enabled)continue;
            var s=r.sample(x,z);if(s.weight>best.weight)best=s;
        }
        return best;
    }
    public List<int[]> candidates(int cx,int cz){
        var r=range(cx,cz);if(!r.enabled)return List.of();
        var points=new ArrayList<int[]>();
        for(var isl:Arrays.copyOf(r.islands,3))for(int a=-12;a<=12;a++)for(int b=-12;b<=12;b++){
            if(a*a+b*b>54)continue;
            points.add(r.world(isl.x+a*isl.rx/6,isl.z+b*isl.rz/6));
        }
        for(int i=3;i<r.islands.length;i++){var island=r.islands[i];points.add(r.world(island.x,island.z));points.add(r.world(island.x+island.rx*.65,island.z));}
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            if(r.spring!=null)points.add(r.world(r.spring.x+x*6,r.spring.z+z*6));
        }
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)points.add(r.world(x*630,z*630));
        return points;
    }
    public List<PenglaiAo.Site> aoSites(int cx,int cz){
        var r=range(cx,cz);if(!r.enabled)return List.of();var sites=new ArrayList<PenglaiAo.Site>();
        for(int i=0;i<3;i++){
            var isl=r.islands[i];double c=Math.cos(isl.tilt),s=Math.sin(isl.tilt),sign=r.aoSigns[i];
            double x=r.x+isl.x*r.cos-isl.z*r.sin,z=r.z+isl.x*r.sin+isl.z*r.cos;
            sites.add(new PenglaiAo.Site(i,x,z,isl.rx,isl.rz,sign*(c*r.cos-s*r.sin),sign*(c*r.sin+s*r.cos)));
        }
        return List.copyOf(sites);
    }
    public PenglaiAo.Surface ao(int bx,int bz){
        var r=range(Math.floorDiv(bx,REGION_SPACING),Math.floorDiv(bz,REGION_SPACING));
        if(!r.enabled||Math.abs(bx-r.x)>ARCHIPELAGO_CULL||Math.abs(bz-r.z)>ARCHIPELAGO_CULL)return PenglaiAo.NONE;
        double dx=bx-r.x,dz=bz-r.z;
        return r.ao(dx*r.cos+dz*r.sin,-dx*r.sin+dz*r.cos);
    }
    public record Gate(int x,int z,double axisX,double axisZ,double length){}
    public Gate gate(int cx,int cz){var r=range(cx,cz);if(!r.enabled)return null;var gate=r.islands[5];var p=r.world(gate.x,gate.z);double sin=Math.sin(gate.tilt),cos=Math.cos(gate.tilt);return new Gate(p[0],p[1],-sin*r.cos-cos*r.sin,-sin*r.sin+cos*r.cos,gate.rz*1.55);}
    public List<Falls> falls(int cx,int cz){return range(cx,cz).falls;}
    public List<Falls> nearbyFalls(int x,int z){
        int cx=Math.floorDiv(x,REGION_SPACING),cz=Math.floorDiv(z,REGION_SPACING);var list=new ArrayList<Falls>();
        for(int j=cz-1;j<=cz+1;j++)for(int i=cx-1;i<=cx+1;i++){
            if(Math.abs(x-(i+.5)*REGION_SPACING)>CELL_CULL||Math.abs(z-(j+.5)*REGION_SPACING)>CELL_CULL)continue;var r=range(i,j);if(!r.enabled)continue;
            for(var f:r.falls)if(Math.abs(f.x-x)<=48&&Math.abs(f.z-z)<=48)list.add(f);
        }
        return list;
    }
    private record Island(int kind,double x,double z,double rx,double rz,double height,double tilt,boolean tower){}
    private record Spring(double x,double z,double rx,double rz,int water){}
    private record Range(int cx,int cz,boolean enabled,double x,double z,double cos,double sin,long salt,Island[] islands,Spring spring,List<Falls> falls,int[] aoSigns){
        Range withSpring(Spring s){return new Range(cx,cz,enabled,x,z,cos,sin,salt,islands,s,falls,aoSigns);}
        Range withFalls(List<Falls> f){return new Range(cx,cz,enabled,x,z,cos,sin,salt,islands,spring,f,aoSigns);}
        Range withSigns(int[] a){return new Range(cx,cz,enabled,x,z,cos,sin,salt,islands,spring,falls,a);}
        int[] world(double u,double v){return new int[]{(int)Math.round(x+u*cos-v*sin),(int)Math.round(z+u*sin+v*cos)};}
        double hash(int a,int b,long key){
            long h=salt^key^Mth.getSeed(a,cx,b+cz*71);h=(h^(h>>>30))*0xbf58476d1ce4e5b9L;h=(h^(h>>>27))*0x94d049bb133111ebL;h^=h>>>31;return (h>>>11)*0x1.0p-52-1;
        }
        double noise(double a,double b,long key){
            int i=(int)Math.floor(a),j=(int)Math.floor(b);double u=a-i,v=b-j;u=u*u*(3-2*u);v=v*v*(3-2*v);
            return Mth.lerp(v,Mth.lerp(u,hash(i,j,key),hash(i+1,j,key)),Mth.lerp(u,hash(i,j+1,key),hash(i+1,j+1,key)));
        }
        double distance(Island island,double u,double v){
            double a=u-island.x,b=v-island.z,c=Math.cos(island.tilt),s=Math.sin(island.tilt);
            double ua=(a*c+b*s)/island.rx,va=(-a*s+b*c)/island.rz;
            double d=Math.hypot(ua,va),ang=Math.atan2(va,ua);
            if(!island.tower){double t=smooth(.22,.95,Math.abs(ua)); double taper=1-(ua>0?.19:.31)*t; d=Math.hypot(ua*.93,va/taper);}
            double lobes=(island.tower?.11:.17)*Math.sin(ang*3+island.tilt*7)+.075*Math.sin(ang*5-island.tilt*3);
            double bays=island.tower?0:(.085*Math.sin(ang*7+island.tilt*5)+.045*Math.sin(ang*11-island.tilt*2))*smooth(.45,.90,d);
            return Math.max(0,d+(lobes+bays+.12*noise(u/95,v/83,0x854L)+.055*noise(u/37,v/31,0x1ddL))*smooth(.10,.7,d));
        }
        double raw(Island isl,double u,double v){
            double d=distance(isl,u,v),land=1-smooth(.12,1.04,d);
            if(isl.tower)land=.68*(1-smooth(.57,1.06,d))+.32*(1-smooth(.07,.90,d));
            double a=u-isl.x,b=v-isl.z;
            double ridges=Math.pow(Math.max(0,1-Math.abs(noise(a/98,b/52,0x84fL))),3);
            double valley=(1-smooth(.05,.22,Math.abs(noise(a/55,b/99,0x67L))))*land;
            double rock=6*noise(a/43,b/37,0x912L)+3.8*noise(a/18,b/21,0x456L);
            double relief=63+isl.height*Math.pow(land,isl.tower?.92:isl.height>100?1.18:1.7)
                    +(isl.height>100?24:10)*ridges*land+rock*smooth(.06,.65,land)-12*valley;
            // An eroded submerged skirt, not a vertical platform or a raised ocean.
            if(!isl.tower){
                double ct=Math.cos(isl.tilt),st=Math.sin(isl.tilt),ax=(a*ct+b*st)/isl.rx,az=(-a*st+b*ct)/isl.rz;
                double ridge=Math.exp(-Math.pow((az+.16*Math.sin(ax*7+isl.tilt))/.19,2))*smooth(.2,.8,land);
                relief+=(isl.kind==2?8:19)*ridge- (isl.kind==2?6:13)*smooth(.18,.60,Math.abs(az))*smooth(.12,.70,land);
            }
            if(!isl.tower&&isl.kind<2){
                // Three pointed summits separated by irregular ridges. The main
                // island is not a smooth dome; Fangzhang has abrupt coastal scarps.
                double aa=a/isl.rx,bb=b/isl.rz;
                double p1=Math.exp(-((aa+.26)*(aa+.26)/.044+(bb-.12)*(bb-.12)/.055));
                double p2=Math.exp(-((aa-.28)*(aa-.28)/.028+(bb+.22)*(bb+.22)/.040));
                double p3=Math.exp(-((aa+.02)*(aa+.02)/.038+(bb-.47)*(bb-.47)/.052));
                relief+=(isl.kind==0?43:34)*p1+30*p2+24*p3;
                double angular=Math.atan2(bb,aa);
                double scarp=(isl.kind==1?31:18)*(.45+.55*Math.pow(.5+.5*Math.sin(angular*2+isl.tilt),2));
                relief+=scarp*smooth(.29,.60,d)*(1-smooth(.76,1.02,d));
                double gully=1-smooth(.035,.19,Math.abs(noise(a/27,b/51,0xf945L)));
                relief-=5.5*gully*smooth(.10,.62,land);
            }
            return relief-52*smooth(1.0,1.62,d);
        }
        Spring findSpring(){
            var isl=islands[0];double best=Double.POSITIVE_INFINITY,bx=0,bz=0,rx=38,rz=30;int water=110;
            for(int i=0;i<20;i++)for(double ring:new double[]{.48,.60,.72}){
                double angle=i*Math.TAU/20,xx=Math.cos(angle)*isl.rx*ring,zz=Math.sin(angle)*isl.rz*ring;
                double center=raw(isl,xx,zz);double lo=center,hi=center;
                for(int a=0;a<16;a++){
                    double ang=a*Math.TAU/16,h=raw(isl,xx+rx*1.35*Math.cos(ang),zz+rz*1.35*Math.sin(ang));
                    lo=Math.min(lo,h);hi=Math.max(hi,h);
                }
                // Favor a genuine low, gently sloping saddle and leave its rim intact.
                double score=(hi-lo)*2+Math.max(0,center-lo)+Math.abs(center-115)*.20;
                if(center<87||center>157)score+=100;
                if(score<best){best=score;bx=xx;bz=zz;}
            }
            double center=raw(isl,bx,bz),rim=Double.POSITIVE_INFINITY;
            for(int a=-62;a<=62;a+=3)for(int b=-50;b<=50;b+=3){
                double d=Math.hypot(a/rx,b/rz);if(d<.65||d>1.6)continue;
                rim=Math.min(rim,raw(isl,bx+a,bz+b));
            }
            water=(int)Math.floor(Math.min(center-2,rim-4));
            return new Spring(bx,bz,rx,rz,water);
        }
        List<Falls> findFalls(){
            var result=new ArrayList<Falls>();
            // One marked source on each face of Fangzhang plus a source on Penglai.
            for(int k=0;k<3;k++){
                var isl=islands[k==0?0:1];double best=-1,bx=isl.x,bz=isl.z,h=0;
                for(int i=0;i<24;i++)for(double ring:new double[]{.62,.70,.78,.86}){
                    double ang=(i+k*8)*Math.TAU/24;
                    if(k>0&&Math.sin(ang)*(k==1?1:-1)<.25)continue;
                    double xx=isl.x+Math.cos(ang)*isl.rx*ring,zz=isl.z+Math.sin(ang)*isl.rz*ring;
                    double a=raw(isl,xx,zz),b=raw(isl,xx+Math.cos(ang)*12,zz+Math.sin(ang)*12);
                    double score=a-b;
                    if(a<91||a>166||score<best)continue;
                    best=score;bx=xx;bz=zz;h=a;
                }
                if(best>1.5){var p=world(bx,bz);result.add(new Falls(p[0],p[1],(int)h,k==0?0:1));}
            }
            return List.copyOf(result);
        }
        List<Sanctuary> findSanctuaries(){
            var result=new ArrayList<Sanctuary>();
            for(int kind=0;kind<3;kind++){
                var isl=islands[kind];int radius=kind==0?16:kind==1?11:13;
                double target=kind==0?165:kind==1?133:96;
                Sanctuary best=null;double bestScore=Double.POSITIVE_INFINITY;
                // Broad terraces on each named island; reject ridges and spring rims.
                for(int a=-12;a<=12;a++)for(int b=-12;b<=12;b++){
                    if(a*a+b*b>124)continue;
                    double u=isl.x+isl.rx*a/16,v=isl.z+isl.rz*b/16;
                    if(kind==0&&spring!=null&&Math.hypot(u-spring.x,v-spring.z)<95)continue;
                    var center=world(u,v);float min=Float.POSITIVE_INFINITY,max=Float.NEGATIVE_INFINITY;
                    for(int dz=-radius;dz<=radius;dz+=Math.max(4,radius/2))for(int dx=-radius;dx<=radius;dx+=Math.max(4,radius/2)){
                        double wu=center[0]+dx-x,wv=center[1]+dz-z;
                        double h=raw(isl,wu*cos+wv*sin,-wu*sin+wv*cos);
                        min=Math.min(min,(float)h);max=Math.max(max,(float)h);
                    }
                    double h=raw(isl,u,v),relief=max-min;
                    if(min<80||max>221||relief>16)continue;
                    double score=relief*3.2+Math.abs(h-target)*.20+Math.abs(h-(min+max)*.5);
                    if(score>=bestScore)continue;
                    int facing=(int)Math.floorMod(salt+kind*13,4L);
                    int floor=(int)Math.ceil((min+max)*.5)+1;
                    bestScore=score;best=new Sanctuary(center[0],floor,center[1],kind,facing,radius);
                }
                if(best!=null)result.add(best);
            }
            return List.copyOf(result);
        }
        List<Discovery> findDiscoveries(List<Sanctuary> sanctuaries,List<Cascade> cascades,PlanetTerrainDensity.Terrain probe){
            var result=new ArrayList<Discovery>();
            for(int island=0;island<3;island++){
                var isl=islands[island];double phase=(salt&255)*Math.TAU/256;
                for(int type=0;type<4;type++){
                    Discovery best=null;double bestScore=Double.POSITIVE_INFINITY;
                    int radius=type==3?6:5;
                    for(int a=0;a<18;a++)for(double ring:new double[]{.38,.44,.55,.66,.77,.84}){
                        double angle=phase+type*Math.PI/2+(a-8.5)*.11;
                        double u=isl.x+Math.cos(angle)*isl.rx*ring,v=isl.z+Math.sin(angle)*isl.rz*ring;
                        var w=world(u,v);
                        if(distance(isl,u,v)>.84)continue;
                        boolean ocean=true;for(int dx:new int[]{-radius,0,radius})for(int dz:new int[]{-radius,0,radius})if(probe.sample(PlanetTerrainDensity.HEIGHT,w[0]+dx,0,w[1]+dz)>43)ocean=false;
                        if(!ocean)continue;
                        if(island==0&&spring!=null&&Math.hypot(u-spring.x,v-spring.z)<78)continue;
                        boolean blocked=false;
                        for(var site:sanctuaries)if(Math.hypot(w[0]-site.x,w[1]-site.z)<SANCTUARY_CLEARANCE)blocked=true;
                        for(var prev:result)if(Math.hypot(w[0]-prev.x,w[1]-prev.z)<DISCOVERY_SPACING)blocked=true;
                        for(var fall:falls)if(Math.hypot(w[0]-fall.x,w[1]-fall.z)<28)blocked=true;
                        if(blocked)continue;
                        for(var route:cascades)for(var col:route.columns)if(Math.abs(w[0]-col.x)<20&&Math.abs(w[1]-col.z)<20){blocked=true;break;}
                        if(blocked)continue;
                        double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;
                        for(int dx:new int[]{-radius,0,radius})for(int dz:new int[]{-radius,0,radius}){
                            double a1=w[0]+dx-x,b1=w[1]+dz-z;
                            double h=raw(isl,a1*cos+b1*sin,-a1*sin+b1*cos);
                            min=Math.min(min,h);max=Math.max(max,h);
                        }
                        if(min<75||max>220||max-min>13)continue;
                        double score=(max-min)*4+Math.abs((max+min)*.5-(type==1?145:type==0?105:115))*.12+Math.abs(ring-.65)*6;
                        if(score>=bestScore)continue;
                        bestScore=score;best=new Discovery(w[0],(int)Math.ceil((min+max)*.5)+1,w[1],island,type,(int)Math.floorMod(salt+island*17+type*7,4L),radius);
                    }
                    if(best!=null)result.add(best);
                }
            }
            return List.copyOf(result);
        }
        List<Cascade> findCascades(List<Sanctuary> sanctuaries){
            var result=new ArrayList<Cascade>();
            for(int kind=0;kind<2;kind++){
                var isl=islands[kind];List<StreamColumn> best=List.of();double bestScore=-1;
                for(int a=0;a<28;a++){
                    double theta=a*Math.TAU/28,radialX=Math.cos(theta),radialZ=Math.sin(theta);
                    for(double start:new double[]{.51,.61,.70}){
                        double sx=isl.x+radialX*isl.rx*start,sz=isl.z+radialZ*isl.rz*start;
                        if(kind==0&&spring!=null&&Math.hypot(sx-spring.x,sz-spring.z)<65)continue;
                        double startH=raw(isl,sx,sz);
                        if(startH<113||startH>188)continue;
                        var path=new ArrayList<StreamColumn>();var visited=new HashSet<Long>();
                        int prevX=Integer.MIN_VALUE,prevZ=Integer.MIN_VALUE,lastY=Math.min(190,(int)Math.floor(startH)-1);
                        boolean bad=false;int endY=lastY,maxCut=0;
                        double travel=Math.hypot(isl.rx*radialX,isl.rz*radialZ)*(1.16-start);
                        for(int n=0;n<=Math.ceil(travel);n++){
                            double t=Math.min(1,n/travel),ring=Mth.lerp(t,start,1.16);
                            double bend=3.2*Math.sin(t*Math.PI*1.75);
                            double u=isl.x+radialX*isl.rx*ring-radialZ*bend,v=isl.z+radialZ*isl.rz*ring+radialX*bend;
                            int[] w=world(u,v);
                            double realX=w[0]-x,realZ=w[1]-z;
                            double localU=realX*cos+realZ*sin,localV=-realX*sin+realZ*cos;
                            if(kind==0&&spring!=null&&Math.hypot(localU-spring.x,localV-spring.z)<55){bad=true;break;}
                            boolean blocked=false;for(var site:sanctuaries)if(Math.abs(w[0]-site.x)<site.radius+8&&Math.abs(w[1]-site.z)<site.radius+8)blocked=true;if(blocked){bad=true;break;}
                            int terrain=(int)Math.floor(raw(isl,localU,localV));
                            int y=Math.max(62,Math.min(lastY,terrain-1));int cut=terrain-y;
                            if(cut>11){bad=true;break;}maxCut=Math.max(maxCut,cut);
                            // Insert an orthogonal connector for diagonally rounded coordinates.
                            if(prevX!=Integer.MIN_VALUE&&w[0]!=prevX&&w[1]!=prevZ){
                                int ix=w[0],iz=prevZ;long k=pair(ix,iz);if(visited.add(k))path.add(new StreamColumn(ix,iz,y,lastY,kind));
                            }
                            long k=pair(w[0],w[1]);if(visited.add(k))path.add(new StreamColumn(w[0],w[1],y,lastY,kind));
                            prevX=w[0];prevZ=w[1];lastY=y;endY=y;
                            if(y<=62)break;
                        }
                        if(bad||path.size()<35||endY>65||path.getFirst().y-endY<45)continue;
                        double score=path.getFirst().y-endY-2*maxCut-path.size()*.025;
                        if(score>bestScore){bestScore=score;best=List.copyOf(path);}
                    }
                }
                if(!best.isEmpty())result.add(new Cascade(kind,best));
            }
            return List.copyOf(result);
        }
        PenglaiAo.Surface ao(double u,double v){
            var best=PenglaiAo.NONE;
            for(int i=0;i<3;i++){
                var isl=islands[i];double dx=u-isl.x,dz=v-isl.z;
                if(Math.abs(dx)>isl.rx*1.9||Math.abs(dz)>Math.max(isl.rx,isl.rz)*1.9)continue;
                double c=Math.cos(isl.tilt),s=Math.sin(isl.tilt),sign=aoSigns[i];
                var shape=PenglaiAo.sample(i,sign*(dx*c+dz*s)/isl.rx,sign*(-dx*s+dz*c)/isl.rz);
                if(shape.present()&&shape.weight()*(shape.top()+45)>best.weight()*(best.top()+45))best=shape;
            }
            return best;
        }
        Sample sample(int bx,int bz){
            double dx=bx-x,dz=bz-z;
            if(Math.abs(dx)>ARCHIPELAGO_CULL||Math.abs(dz)>ARCHIPELAGO_CULL)return NONE;
            double u=dx*cos+dz*sin,v=-dx*sin+dz*cos;
            double extent=Math.hypot(u,v)/1800+.052*noise(u/180,v/220,0x3ccL)+.027*Math.sin(Math.atan2(v,u)*4);
            double weight=1-smooth(.92,1.48,extent);
            if(weight<=0)return NONE;
            Island nearest=null;int idx=-1;double d=100;
            for(int i=0;i<islands.length;i++){double dd=distance(islands[i],u,v);if(dd<d){d=dd;nearest=islands[i];idx=i;}}
            double uplift=1-smooth(1.06,1.62,d);
            double h=raw(nearest,u,v),mask=0;int stage=112;
            if(idx==0&&spring!=null){
                stage=spring.water;
                double sx=u-spring.x,sz=v-spring.z;
                if(Math.abs(sx)<70&&Math.abs(sz)<58){
                    double sd=Math.hypot((sx+3*noise(sx/13,sz/13,0xa12L))/spring.rx,(sz+3*noise(sx/11,sz/17,0x1a4L))/spring.rz);
                    mask=1-smooth(.70,1.34,sd);
                    if(sd<.85){double floor=stage-4+8*smooth(.27,.83,sd)+.85*noise(sx/9,sz/11,0x5ffL);
                        h=Math.min(h,Mth.lerp(1-smooth(.55,.85,sd),h,floor));}
                }
            }
            return new Sample(weight,uplift,h,d>1.18?-1:nearest.kind,mask,stage,h<63.0?ao(u,v):PenglaiAo.NONE);
        }
    }
    static double smooth(double a,double b,double n){double t=Mth.clamp((n-a)/(b-a),0,1);return t*t*(3-2*t);}
}






