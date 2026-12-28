package com.everterra.next.worldgen;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import java.util.*;

/** Independent seed-owned mythic provinces. No changes to the existing Kunlun or Penglai cores.
 * The sampled surface, zone and search points use one shared continuous geometry. */
public final class MythicFrontier{
 public static final int SPAN=10240;
 public enum Realm{ELYSIUM,TARTARUS,AVALON,YGGDRASIL}
 public enum Zone{
  GOLDEN_FIELDS("elysium_golden_fields",Realm.ELYSIUM),ZEPHYR_HILLS("elysium_zephyr_hills",Realm.ELYSIUM),REMEMBRANCE_VALE("elysium_remembrance_vale",Realm.ELYSIUM),
  BRONZE_RIM("tartarus_bronze_rim",Realm.TARTARUS),ABYSS("tartarus_abyss",Realm.TARTARUS),ASHEN_SPURS("tartarus_ashen_spurs",Realm.TARTARUS),
  MIST_SHORE("avalon_mist_shore",Realm.AVALON),APPLE_VALE("avalon_apple_vale",Realm.AVALON),GLASS_TOR("avalon_glass_tor",Realm.AVALON),
  URD_MEADOW("yggdrasil_urd_meadow",Realm.YGGDRASIL),MIMIR_HOLLOW("yggdrasil_mimir_hollow",Realm.YGGDRASIL),HVERGELMIR_RIDGE("yggdrasil_hvergelmir_ridge",Realm.YGGDRASIL);
  public final String id;public final Realm realm;Zone(String id,Realm realm){this.id=id;this.realm=realm;}
 }
 public record Sample(Realm realm,double weight,double target,Zone zone,int stage,double pool){
  public double blend(double base,double kunlun,double penglai){
   if(realm==null)return 0;
   // The original sacred lands retain priority even at their blended edges.
   double gate=realm==Realm.AVALON?(1-smooth(-28,-12,base))*(1-smooth(0,.16,penglai)):
    smooth(14,31,base)*(1-smooth(0,.23,kunlun));
   return weight*gate;
  }
  public Zone biome(double h,double base,double k,double p){return blend(base,k,p)>.65&&h>=65?zone:null;}
  public double elevation(double old,double base,double k,double p){return Mth.lerp(blend(base,k,p),old,target);}
 }
 private static final Sample NONE=new Sample(null,0,0,null,0,0);
 private record Cell(int cx,int cz,Realm realm,double x,double z,double rx,double rz,double sin,double cos,double phase,boolean enabled){}
 private final long seed;
 private final com.everterra.next.worldgen.geography.GeographyEngine geo;
 private final KunlunRegion exclusionKunlun;private final PenglaiRegion exclusionPenglai;
 private final Map<Long,Cell> cache=java.util.Collections.synchronizedMap(new LinkedHashMap<Long,Cell>(128,.75f,true){
  @Override protected boolean removeEldestEntry(Map.Entry<Long,Cell> e){return size()>512;}});
 public MythicFrontier(long seed){this.seed=seed;geo=new com.everterra.next.worldgen.geography.GeographyEngine(seed);exclusionKunlun=new KunlunRegion(seed);exclusionPenglai=new PenglaiRegion(seed);}
 private double base(int x,int z){
  double m=geo.sampleTerrain(PlanetTerrainDensity.modelCoordinate(x),PlanetTerrainDensity.modelCoordinate(z)).elevationMeters();
  return Mth.clamp(m/(m<0?30:16),-103,228);
 }
 private boolean suitable(Realm realm,double x,double z){
  int bx=(int)Math.round(x),bz=(int)Math.round(z);double h=base(bx,bz);
  return realm==Realm.AVALON?h<-32&&exclusionPenglai.sample(bx,bz).weight()<.04:
    h>33&&exclusionKunlun.sample(bx,bz).weight()<.04;
 }
 private int fit(Realm realm,double x,double z,double rx,double rz,double ca,double sa){
  if(!suitable(realm,x,z))return -100;
  int n=1;
  for(int i=0;i<8;i++){double angle=i*Math.TAU/8,a=rx*Math.cos(angle)*.96,b=rz*Math.sin(angle)*.96;
   if(suitable(realm,x+a*ca-b*sa,z+a*sa+b*ca))n++;}
  return n;
 }
 private Cell cell(int x,int z){
  long key=((long)x<<32)^(z&0xffffffffL);var old=cache.get(key);if(old!=null)return old;
  var rng=new LegacyRandomSource(seed^Mth.getSeed(x,0x4d595448,z));Realm realm=Realm.values()[rng.nextInt(4)];
  double cx=(x+.5)*SPAN+(rng.nextDouble()-.5)*380,cz=(z+.5)*SPAN+(rng.nextDouble()-.5)*380;
  double rx=1510+rng.nextDouble()*700,rz=1020+rng.nextDouble()*630,a=rng.nextDouble()*Math.TAU,ph=rng.nextDouble()*Math.TAU,sa=Math.sin(a),ca=Math.cos(a);
  double bx=cx,bz=cz,brx=rx,brz=rz;int best=-101;
  // The full region is surveyed before placement; do not leave arbitrary crescent fragments at mountain/sea boundaries.
  outer:for(double shrink:new double[]{1,.88,.76})for(int[] off:new int[][]{{0,0},{0,-1300},{1300,0},{0,1300},{-1300,0},{-1300,-1300},{1300,-1300},{1300,1300},{-1300,1300}}){
   double xx=cx+off[0],zz=cz+off[1];int score=fit(realm,xx,zz,rx*shrink,rz*shrink,ca,sa);
   if(score>best){best=score;bx=xx;bz=zz;brx=rx*shrink;brz=rz*shrink;}if(score==9)break outer;
  }
  var c=new Cell(x,z,realm,bx,bz,brx,brz,sa,ca,ph,best>=8);cache.put(key,c);return c;
 }
 public Realm realm(int cx,int cz){return Realm.values()[new LegacyRandomSource(seed^Mth.getSeed(cx,0x4d595448,cz)).nextInt(4)];}
 public List<int[]> candidates(int cx,int cz){
  var c=cell(cx,cz);var r=new ArrayList<int[]>();if(!c.enabled)return r;
  for(int u=-12;u<=12;u++)for(int v=-12;v<=12;v++){if(u*u+v*v>158)continue;double a=c.rx*u/12,b=c.rz*v/12;
   r.add(new int[]{(int)Math.round(c.x+a*c.cos-b*c.sin),(int)Math.round(c.z+a*c.sin+b*c.cos)});}
  return r;
 }
 public Sample sample(int x,int z){
  Cell c=cell(Math.floorDiv(x,SPAN),Math.floorDiv(z,SPAN));if(!c.enabled)return NONE;double a=x-c.x,b=z-c.z;
  if(Math.abs(a)>c.rx*1.25+c.rz*.12||Math.abs(b)>c.rx*1.25+c.rz*.12)return NONE;
  double u=(a*c.cos+b*c.sin)/c.rx,v=(-a*c.sin+b*c.cos)/c.rz;
  double warp=.065*Math.sin(u*8+c.phase)+.038*Math.sin(u*19-c.phase),w=v-warp;
  double d=Math.hypot(u,w)*(1+.046*Math.sin(Math.atan2(w,u)*5+c.phase)+.031*Math.cos(Math.atan2(w,u)*9));
  if(d>=1.14)return NONE;
  double weight=1-smooth(.77,1.14,d);
  double texture=3.4*noise(x,z,72,0x5f39L)+1.7*noise(x,z,24,0x6b27L)+.65*noise(x,z,9,0x7f16L);
  double hill=.5+.5*Math.sin(4*u+c.phase)*Math.cos(5*w-c.phase);
  return switch(c.realm){
   case ELYSIUM ->{
    double valley=Math.abs(w+.12*Math.sin(u*6-c.phase));
    double h=92+29*hill+10*Math.sin(u*2+w*3)-19*Math.exp(-Math.pow(valley/.20,2))+texture;
    Zone zone=valley<.155?Zone.REMEMBRANCE_VALE:hill>.67?Zone.ZEPHYR_HILLS:Zone.GOLDEN_FIELDS;
    double basin=Math.hypot((u+.26)/.10,(w+.12*Math.sin(u*6-c.phase))/.055);
    double bowl=79+13*smooth(.34,1.20,basin);h=Mth.lerp(1-smooth(1.20,1.65,basin),h,bowl);
    yield new Sample(c.realm,weight,h,zone,84,1-smooth(.65,1.30,basin));
   }
   case TARTARUS ->{
    double fissure=Math.abs(w+.095*Math.sin(u*8+c.phase)+.034*Math.sin(u*21));
    double wall=smooth(.045,.22,fissure),rim=smooth(.23,.62,fissure);
    double h=69+70*wall+30*rim+Math.min(1,fissure*2)*(15*hill+texture*3.5)+12*Math.sin(u*8)*rim;
    Zone zone=fissure<.10?Zone.ABYSS:fissure<.38?Zone.ASHEN_SPURS:Zone.BRONZE_RIM;
    double basin=Math.hypot((u-.26)/.060,(w+.095*Math.sin(u*8+c.phase)+.034*Math.sin(u*21))/.026);
    double bowl=67+14*smooth(.32,1.15,basin);h=Mth.lerp(1-smooth(1.15,1.65,basin),h,bowl);
    yield new Sample(c.realm,weight,h,zone,72,1-smooth(.62,1.25,basin));
   }
   case AVALON ->{
    double island=1-smooth(.67,1.0,d),tor=Math.exp(-Math.pow((u-.21)/.25,2)-Math.pow((w+.20)/.33,2));
    double h=53+island*(40+15*hill+45*tor+texture*1.4);
    Zone zone=h<79?Zone.MIST_SHORE:tor>.31?Zone.GLASS_TOR:Zone.APPLE_VALE;
    yield new Sample(c.realm,weight,h,zone,0,0);
   }
   case YGGDRASIL ->{
    // Three distinctive geological basins; the world-tree itself is deferred to the tree phase.
    double urd=Math.hypot((u+.45)/.30,(w+.20)/.37),mimir=Math.hypot((u-.22)/.32,(w-.25)/.36);
    double theta=Math.atan2(w,u),root=Math.pow(Math.max(0,Math.cos(3*theta+.4)),5)*(1-smooth(.20,1.10,d));
    double h=105+29*hill+26*root+texture*1.7;
    h-=15*Math.exp(-urd*urd)+20*Math.exp(-mimir*mimir);
    Zone zone=urd<1.05?Zone.URD_MEADOW:mimir<1.12?Zone.MIMIR_HOLLOW:Zone.HVERGELMIR_RIDGE;
    double basin,stage;
    if(zone==Zone.URD_MEADOW){basin=urd/.33;stage=99;}else if(zone==Zone.MIMIR_HOLLOW){basin=mimir/.30;stage=96;}
    else {basin=Math.hypot((u-.34)/.07,(w+.38)/.06);stage=111;}
    double bowl=stage-5+13*smooth(.34,1.20,basin);h=Mth.lerp(1-smooth(1.20,1.65,basin),h,bowl);
    yield new Sample(c.realm,weight,h,zone,(int)stage,1-smooth(.65,1.30,basin));
   }
  };
 }
 private double hash(int x,int z,long salt){long h=seed^Mth.getSeed(x,0,z)^salt;h=(h^(h>>>30))*0xbf58476d1ce4e5b9L;h=(h^(h>>>27))*0x94d049bb133111ebL;return ((h^(h>>>31))>>>11)*0x1.0p-53*2-1;}
 private double noise(int x,int z,int scale,long salt){
  int ix=Math.floorDiv(x,scale),iz=Math.floorDiv(z,scale);double a=Math.floorMod(x,scale)/(double)scale,b=Math.floorMod(z,scale)/(double)scale;
  a=a*a*(3-2*a);b=b*b*(3-2*b);
  return Mth.lerp(b,Mth.lerp(a,hash(ix,iz,salt),hash(ix+1,iz,salt)),Mth.lerp(a,hash(ix,iz+1,salt),hash(ix+1,iz+1,salt)));
 }
 static double smooth(double lo,double hi,double x){double t=Mth.clamp((x-lo)/(hi-lo),0,1);return t*t*(3-2*t);}
}

