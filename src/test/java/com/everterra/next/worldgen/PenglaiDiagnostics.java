package com.everterra.next.worldgen;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import java.util.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;

public final class PenglaiDiagnostics {
 static void check(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 record Site(int x,int y,int z,double score){}
 record Survey(int cx,int cz,EnumMap<PenglaiRegion.Zone,Site> sites){}
 static Survey find(PenglaiRegion model,PlanetTerrainDensity.Terrain terrain,long seed){
   for(int ring=0;ring<=9;ring++)for(int cz=-ring;cz<=ring;cz++)for(int cx=-ring;cx<=ring;cx++){
    if(Math.max(Math.abs(cx),Math.abs(cz))!=ring)continue;
    var candidates=model.candidates(cx,cz);if(candidates.isEmpty())continue;
    var sites=new EnumMap<PenglaiRegion.Zone,Site>(PenglaiRegion.Zone.class);
    for(int[] p:candidates){
      int x=p[0],z=p[1];var s=model.sample(x,z);
      if(s.weight()<.35)continue;
      float base=terrain.sample(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
      if(base>=-20)continue;
      float h=terrain.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);var zone=s.zone(h,base);if(zone==null)continue;
      double score=switch(zone){
         case SPIRIT_SPRINGS -> s.spring()>.88&&h<s.springWater()-1&&h>s.springWater()-9?100+s.spring():-100;
         case VEILED_SEA -> h<55?100*s.weight():0;
         case PEARL_COAST -> -Math.abs(h-70);
         case CELESTIAL_PEAKS -> h;
         case CLOUD_TERRACES -> -Math.abs(h-125);
         case FANGZHANG_CLIFFS -> h;
         case YINGZHOU_VALE -> -Math.abs(h-101);
      };
      if(zone==PenglaiRegion.Zone.SPIRIT_SPRINGS&&score<0)continue;
      Site prev=sites.get(zone);if(prev==null||score>prev.score)sites.put(zone,new Site(x,(int)Math.ceil(h),z,score));
    }
    if(sites.size()==PenglaiRegion.Zone.values().length)return new Survey(cx,cz,sites);
   }
   throw new IllegalStateException("No complete offshore Penglai cluster seed="+seed);
 }
 static void verifyPool(PenglaiRegion model,PlanetTerrainDensity.Terrain terrain,Site p,long seed){
   int stage=model.sample(p.x,p.z).springWater();
   var q=new ArrayDeque<Long>();var seen=new HashSet<Long>();q.add((long)p.x<<32|p.z&0xffffffffL);int wet=0;
   while(!q.isEmpty()){long k=q.removeFirst();if(!seen.add(k))continue;int x=(int)(k>>32),z=(int)k;
    if(terrain.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z)>=stage+.5)continue;
    check(Math.abs(x-p.x)<64&&Math.abs(z-p.z)<64&&model.sample(x,z).spring()>.04,"open spring rim seed="+seed+" at "+x+","+z);
    wet++;for(int[] d:new int[][]{{-2,0},{2,0},{0,-2},{0,2}})q.add((long)(x+d[0])<<32|(z+d[1])&0xffffffffL);
   }
   check(wet>=20,"no functional spring");
   System.out.println("PENGLAI RIM PASS seed="+seed+" water="+stage+" wet2m="+wet);
 }
 public static void main(String[] args)throws Exception{
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
  int[] colors={0x459aa4,0xe3dabb,0xb2c8ba,0x7fb39e,0x79d5c3,0x658e85,0x98c9a2};
  for(long seed:new long[]{42L,-4248324556238751128L,-6340309361014843595L,987654321L,12345L}){
    var t=new PlanetTerrainDensity.Terrain(seed);var m=new PenglaiRegion(seed);var survey=find(m,t,seed);
    System.out.println("PENGLAI SEED "+seed+" cell="+survey.cx+","+survey.cz);
    for(var zone:PenglaiRegion.Zone.values()){
      var p=survey.sites.get(zone);System.out.println("SITE "+zone.id+" "+p.x+" "+p.y+" "+p.z+" score="+p.score);
    }
    var p=survey.sites.get(PenglaiRegion.Zone.SPIRIT_SPRINGS);verifyPool(m,t,p,seed);
    var sanctuaries=m.sanctuaries(survey.cx,survey.cz);check(sanctuaries.size()==3,"missing sanctuary on seed "+seed+" count="+sanctuaries.size());
    for(var shrine:sanctuaries){
      for(int dx:new int[]{-shrine.radius(),0,shrine.radius()})for(int dz:new int[]{-shrine.radius(),0,shrine.radius()}){
         double h=t.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,shrine.x()+dx,0,shrine.z()+dz);check(Math.abs(h-shrine.y())<=18,"unsuitable sanctuary foundation "+shrine);}
      System.out.println("PENGLAI SANCTUARY MODEL PASS "+shrine);
    }
    var cascades=m.cascades(survey.cx,survey.cz);check(cascades.size()==2,"missing long cascade route seed="+seed+" count="+cascades.size());
    for(var cascade:cascades){var first=cascade.columns().getFirst();var last=cascade.columns().getLast();check(first.y()-last.y()>=45&&last.y()<=65,"cascade does not reach sea");System.out.println("PENGLAI CASCADE MODEL PASS kind="+cascade.kind()+" from="+first+" to="+last+" columns="+cascade.columns().size());}
    int originX=(survey.cx*PenglaiRegion.REGION_SPACING)+PenglaiRegion.REGION_SPACING/2;
    int originZ=(survey.cz*PenglaiRegion.REGION_SPACING)+PenglaiRegion.REGION_SPACING/2;
    int n=257,step=16;
    BufferedImage image=new BufferedImage(n,n,BufferedImage.TYPE_INT_RGB);int land=0,sea=0;
    for(int j=0;j<n;j++)for(int i=0;i<n;i++){
      int x=originX+(i-n/2)*step,z=originZ+(j-n/2)*step;var sample=m.sample(x,z);
      double base=t.sample(PlanetTerrainDensity.HEIGHT,x,0,z)-63,h=t.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);
      var zone=sample.zone(h,base);int color=zone==null?0x21445e:colors[zone.ordinal()];
      if(zone!=null){if(h>=63.5)land++;else sea++;}
      image.setRGB(i,j,color);
      if(base>=0)check(h==t.sample(PlanetTerrainDensity.KUNLUN_HEIGHT,x,0,z),"changed continental terrain");
    }
    check(land>300&&sea>300,"missing island or water channels");
    ImageIO.write(image,"png",new File("penglai-"+seed+".png"));
    System.out.println("PENGLAI GEOGRAPHY PASS seed="+seed+" islandSamples="+land+" seaSamples="+sea);
  }
  System.out.println("PENGLAI PASS five seeds complete offshore clusters; enclosed spring rims and unchanged continental terrain");
 }
}

