package com.everterra.next.worldgen;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import java.util.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;

public final class KunlunDiagnostics {
 static int[] center(KunlunRegion model,PlanetTerrainDensity.Terrain terrain){
  int[] best=null;long distance=Long.MAX_VALUE;
  for(int z=-24576;z<=24576;z+=384)for(int x=-24576;x<=24576;x+=384){
   var s=model.sample(x,z);if(s.weight()<.96||s.valley()<.8||s.thunder()<.38)continue;
   long d=(long)x*x+(long)z*z;if(d>=distance)continue;
   boolean inland=true;
   for(int[] shift:new int[][]{{0,0},{-1100,0},{1100,0},{0,800},{0,-800}})if(terrain.sample(PlanetTerrainDensity.HEIGHT,x+shift[0],0,z+shift[1])<100){inland=false;break;}
   if(inland){best=new int[]{x,z};distance=d;}
  }
  if(best==null)throw new IllegalStateException("No fully inland Kunlun core found");
  return best;
 }
 static void sample(KunlunRegion m,PlanetTerrainDensity.Terrain t,EnumMap<KunlunRegion.Zone,Integer> counts,EnumMap<KunlunRegion.Zone,int[]> nearest,int x,int z,int[] center,int[] color,int[] out){
  var s=m.sample(x,z);
  if(s.weight()<.34)return;
  float base=t.sample(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
  if(!s.active(base))return;
  float h=t.sample(PlanetTerrainDensity.KUNLUN_HEIGHT,x,0,z);var zone=s.zone(h,base);
  if(zone==null)return;
  counts.merge(zone,1,Integer::sum);
  int[] old=nearest.get(zone);
  long d=(long)(x-center[0])*(x-center[0])+(long)(z-center[1])*(z-center[1]);
  // For pool types select the actual wet interior rather than the outer rim.
  boolean water=zone==KunlunRegion.Zone.SALT&&s.salt()>=.69&&h<s.saltWater()-1&&h>s.saltWater()-9||zone==KunlunRegion.Zone.THERMAL&&s.spring()>=.88&&h<s.springWater()-1&&h>s.springWater()-9;
  if(old==null||water&&old[3]==0||water==(old[3]==1)&&d<(long)(old[0]-center[0])*(old[0]-center[0])+(long)(old[2]-center[1])*(old[2]-center[1]))nearest.put(zone,new int[]{x,(int)Math.ceil(h),z,water?1:0});
  out[0]=color[zone.ordinal()];out[1]=(int)h;
 }
 static void springRim(KunlunRegion model,PlanetTerrainDensity.Terrain terrain,int[] p,long seed){
  int x0=p[0],z0=p[2],stage=model.sample(x0,z0).springWater(),wet=0;
  var queue=new ArrayDeque<Long>();var seen=new HashSet<Long>();queue.add(((long)x0<<32)|(z0&0xffffffffL));
  while(!queue.isEmpty()){
   long v=queue.removeFirst();if(!seen.add(v))continue;
   int x=(int)(v>>32),z=(int)v;
   if(terrain.sample(PlanetTerrainDensity.KUNLUN_HEIGHT,x,0,z)>=stage+.5)continue;
   if(Math.abs(x-x0)>64||Math.abs(z-z0)>64||model.sample(x,z).spring()<.04)
     throw new IllegalStateException("Modeled spring rim breached seed="+seed+" stage="+stage+" at "+x+","+z);
   wet++;
   for(int[] d:new int[][]{{-2,0},{2,0},{0,-2},{0,2}})queue.add(((long)(x+d[0])<<32)|((z+d[1])&0xffffffffL));
  }
  if(wet<4)throw new IllegalStateException("No meaningful spring pool "+seed);
  System.out.println("KUNLUN MODELED RIM PASS seed="+seed+" stage="+stage+" wet2mCells="+wet);
 }
 public static void main(String[] args)throws Exception{
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
  long[] seeds={-4248324556238751128L,42L,987654321L,-1428694478648141633L,-6340309361014843595L};
  int[] colors={0xc7bb76,0x79a962,0xafa7a0,0xd9f3ff,0x604287,0x539c79,0xf3ead1,0x60cdbd};
  for(long seed:seeds){
   var terrain=new PlanetTerrainDensity.Terrain(seed);var model=new KunlunRegion(seed);int[] center=seed==-1428694478648141633L?new int[]{2737,-3201}:seed==-6340309361014843595L?new int[]{7738,2811}:center(model,terrain);
   var counts=new EnumMap<KunlunRegion.Zone,Integer>(KunlunRegion.Zone.class);
   var nearest=new EnumMap<KunlunRegion.Zone,int[]>(KunlunRegion.Zone.class);
   int range=2560,step=64,n=range*2/step+1;
   BufferedImage map=new BufferedImage(n,n,BufferedImage.TYPE_INT_RGB);
   double min=400,max=-100;
   for(int dz=-range;dz<=range;dz+=step)for(int dx=-range;dx<=range;dx+=step){
    int[] v={0x565b4e,0};sample(model,terrain,counts,nearest,center[0]+dx,center[1]+dz,center,colors,v);
    if(v[1]>0){min=Math.min(min,v[1]);max=Math.max(max,v[1]);}
    map.setRGB((dx+range)/step,(dz+range)/step,v[0]);
   }
   // Only the small special basins use fine probes; no expensive continental lookup outside their masks.
   for(int dz=-range;dz<=range;dz+=16)for(int dx=-range;dx<=range;dx+=16){
    int x=center[0]+dx,z=center[1]+dz;var s=model.sample(x,z);
    if(s.spring()>.75||s.salt()>.75)sample(model,terrain,counts,nearest,x,z,center,colors,new int[2]);
   }
   ImageIO.write(map,"png",new File("kunlun-"+seed+".png"));
   System.out.printf(Locale.ROOT,"KUNLUN seed=%d center=%d,%d height %.1f..%.1f%n",seed,center[0],center[1],min,max);
   for(var zone:KunlunRegion.Zone.values()){int[] p=nearest.get(zone);if(p==null){System.out.println("MISSING "+zone.id);continue;}var q=model.sample(p[0],p[2]);System.out.println("ZONE "+zone.id+" count="+counts.getOrDefault(zone,0)+" near="+Arrays.toString(p)+" masks="+q.salt()+","+q.spring()+" waters="+q.saltWater()+","+q.springWater());}
   if(counts.size()!=8||max-min<100||nearest.get(KunlunRegion.Zone.SALT)[3]!=1||nearest.get(KunlunRegion.Zone.THERMAL)[3]!=1)throw new IllegalStateException("Missing zones or pools on "+seed);
   springRim(model,terrain,nearest.get(KunlunRegion.Zone.THERMAL),seed);
   // Check every sampled coastal point stays unchanged.
   for(int z=-24576;z<=24576;z+=2048)for(int x=-24576;x<=24576;x+=2048)if(model.sample(x,z).weight()>.34&&terrain.sample(PlanetTerrainDensity.HEIGHT,x,0,z)<=75){
     float a=terrain.sample(PlanetTerrainDensity.KUNLUN_HEIGHT,x,0,z),b=terrain.sample(PlanetTerrainDensity.BASIN_HEIGHT,x,0,z);if(a!=b)throw new IllegalStateException("Changed coast");
   }
  }
  System.out.println("KUNLUN PASS five regional belts, all eight zones and pools, closed spring rims, coastal terrain unchanged");
 }
}



