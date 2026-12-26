
package com.everterra.next.worldgen;
import net.minecraft.SharedConstants;import net.minecraft.server.Bootstrap;
import java.util.*;import java.awt.image.BufferedImage;import java.io.File;import javax.imageio.ImageIO;
public final class MythicFrontierDiagnostics{
 public static void main(String[] args)throws Exception{
  SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
  for(long seed:new long[]{42,12345,987654321,-4248324556238751128L,-6340309361014843595L}){
   var m=new MythicFrontier(seed);var k=new KunlunRegion(seed);var p=new PenglaiRegion(seed);var t=new PlanetTerrainDensity.Terrain(seed);
   var found=new EnumMap<MythicFrontier.Zone,int[]>(MythicFrontier.Zone.class);
   for(int radius=0;radius<=14&&found.size()<MythicFrontier.Zone.values().length;radius++)for(int cz=-radius;cz<=radius;cz++)for(int cx=-radius;cx<=radius;cx++){
    if(Math.max(Math.abs(cx),Math.abs(cz))!=radius)continue;
    for(var a:m.candidates(cx,cz)){
     int x=a[0],z=a[1];var s=m.sample(x,z);if(s.weight()<.80||s.zone()==null||found.containsKey(s.zone()))continue;
     double base=t.sample(PlanetTerrainDensity.HEIGHT,x,0,z)-63,kw=base>12?k.sample(x,z).weight():0,pw=base<-8?p.sample(x,z).weight():0;
     if(s.blend(base,kw,pw)<.85)continue;
     double h=t.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);var zone=s.biome(h,base,kw,pw);if(zone==null)continue;
     if(kw>.1||pw>.1)throw new IllegalStateException("Sacred land overlap");
     found.put(zone,new int[]{x,(int)Math.round(h),z});
     System.out.printf("FRONTIER MODEL %d %s [%d, %.1f, %d] base %.1f weight %.2f%n",seed,zone.id,x,h,z,base,s.blend(base,kw,pw));
    }
   }
   if(found.size()!=12)throw new IllegalStateException("Missing "+EnumSet.complementOf(EnumSet.copyOf(found.keySet()))+" seed "+seed);
   if(seed==42){
    var image=new BufferedImage(800,200,BufferedImage.TYPE_INT_RGB);var realms=MythicFrontier.Realm.values();
    int[] palette={0xbeb85d,0x9eb56b,0x87b990,0x9a8172,0x362b40,0x5c5156,0x9cae9d,0x76aa83,0xd1d1bb,0x90ab72,0x819985,0x819a97};
    for(int r=0;r<4;r++){
     var c=found.get(MythicFrontier.Zone.values()[r*3]);int cx=Math.floorDiv(c[0],MythicFrontier.SPAN),cz=Math.floorDiv(c[2],MythicFrontier.SPAN);
     var pts=m.candidates(cx,cz);int mx=pts.stream().mapToInt(a->a[0]).sum()/pts.size(),mz=pts.stream().mapToInt(a->a[1]).sum()/pts.size();
     for(int z=0;z<200;z++)for(int x=0;x<200;x++){int bx=mx+(x-100)*20,bz=mz+(z-100)*20;var q=m.sample(bx,bz);
      double base=t.sample(PlanetTerrainDensity.HEIGHT,bx,0,bz)-63;double h=t.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,bx,0,bz);
      double kw=base>12?k.sample(bx,bz).weight():0,pw=base<-8?p.sample(bx,bz).weight():0;var zone=q.biome(h,base,kw,pw);
      int color=h<63?0x3c6987:0x777d66;
      if(zone!=null){color=palette[zone.ordinal()];double slope=t.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,bx-20,0,bz)-h;double shade=Math.max(.45,Math.min(1.30,1+slope*.025));color=(Math.min(255,(int)(((color>>16)&255)*shade))<<16)|(Math.min(255,(int)(((color>>8)&255)*shade))<<8)|Math.min(255,(int)((color&255)*shade));}
      image.setRGB(r*200+x,z,color);
     }
    }ImageIO.write(image,"png",new File("mythic-frontier-model.png"));
   }
  }System.out.println("FRONTIER PASS 12 zones x 5 seeds");
 }
}
