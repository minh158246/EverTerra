package com.everterra.next.worldgen;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import java.util.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Verify each landmark floor and old mythic preservation without creating a game world. */
public final class OlympusDiagnostics{
    private static void check(boolean ok,String reason){if(!ok)throw new IllegalStateException(reason);}
    public static void main(String[] args)throws Exception{
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        long[] seeds=args.length==0?new long[]{42,12345,987654321,-4248324556238751128L,-6340309361014843595L}:Arrays.stream(args).mapToLong(Long::parseLong).toArray();
        for(long seed:seeds){
            var m=OlympusRegion.model(seed);var terrain=new PlanetTerrainDensity.Terrain(seed);
            var k=new KunlunRegion(seed);var f=new MythicFrontier(seed);
            var catalog=new TreeMap<Integer,OlympusRegion.Site>();
            outer:for(int ring=0;ring<=10;ring++)for(int cz=-ring;cz<=ring;cz++)for(int cx=-ring;cx<=ring;cx++){
                if(Math.max(Math.abs(cx),Math.abs(cz))!=ring||catalog.containsKey(m.templeKind(cx,cz)))continue;
                var local=m.sites(cx,cz);check(local.size()<=1,"multiple temples in same massif");
                for(var site:local)catalog.put(site.kind(),site);
                if(catalog.size()==7)break outer;
            }
            var sites=new ArrayList<>(catalog.values());check(sites.size()==7,"Missing scattered temple types "+catalog.keySet()+" seed "+seed);
            var zones=new EnumMap<OlympusRegion.Zone,int[]>(OlympusRegion.Zone.class);
            for(var temple:sites)for(var p:m.candidates(Math.floorDiv(temple.x(),OlympusRegion.REGION_SPACING),Math.floorDiv(temple.z(),OlympusRegion.REGION_SPACING))){
                int x=p[0],z=p[1];var s=m.sample(x,z);
                if(s.zone()==null||zones.containsKey(s.zone()))continue;
                double base=terrain.sample(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
                if(m.activeWeight(x,z,base)<.76)continue;
                double y=terrain.sample(PlanetTerrainDensity.OLYMPUS_HEIGHT,x,0,z);
                zones.put(s.zone(),new int[]{x,(int)Math.round(y),z});
            }
            check(zones.size()==6,"Missing zones "+zones.keySet()+" seed "+seed);
            for(var s:sites){
                check(s.y()+45<310,"Temple exceeds safe build height");
                double lo=1000,hi=-100;int n=0;
                for(int dz=-s.rz()-12;dz<=s.rz()+12;dz+=4)
                    for(int dx=-s.rx()-12;dx<=s.rx()+12;dx+=4){
                        int x=s.x()+dx,z=s.z()+dz;
                        double h=terrain.sample(PlanetTerrainDensity.OLYMPUS_HEIGHT,x,0,z);
                        lo=Math.min(lo,h);hi=Math.max(hi,h);
                        check(Math.abs(h-(s.y()+1))<.005,"Terrace mismatch "+s+" at "+x+","+z+": "+h);
                        check(k.sample(x,z).weight()<=0&&f.sample(x,z).weight()<=0,"Old realm overlap at "+s+" "+x+","+z);
                        n++;
                    }
                check(hi-lo<.005,"Uneven terrace "+s);
                check(m.nearbySites(s.x(),s.z(),0).contains(s),"Site not visible through chunk query");
                System.out.printf("OLYMPUS SITE %d kind=%d x=%d y=%d z=%d footprint=%dx%d checked=%d min=%.2f max=%.2f%n",seed,s.kind(),s.x(),s.y(),s.z(),s.rx()*2+1,s.rz()*2+1,n,lo,hi);
            }
            // Old terrain fields must be exactly unchanged where competing geomorphology exists.
            int overlap=0;var rng=new Random(seed);
            for(int i=0;i<200;i++){
                int x=rng.nextInt(40000)-20000,z=rng.nextInt(40000)-20000;
                double base=terrain.sample(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
                if(base>18&&k.sample(x,z).weight()<=0&&f.sample(x,z).weight()<=0)continue;
                float old=terrain.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);
                float now=terrain.sample(PlanetTerrainDensity.OLYMPUS_HEIGHT,x,0,z);
                check(Float.floatToIntBits(old)==Float.floatToIntBits(now),"Previous realm height modified at "+x+","+z);
                overlap++;
            }
            for(var e:zones.entrySet())System.out.printf("OLYMPUS BIOME %d %s %s%n",seed,e.getKey().id,Arrays.toString(e.getValue()));
            System.out.println("OLYMPUS PRESERVATION PASS "+seed+" old columns="+overlap);
            if(seed==42){
                var a=sites.getFirst(); int[] palette={0x86a775,0xa7c49c,0xe1dfd4,0xe4d2a0,0x584064,0x806447};
                var image=new BufferedImage(320,320,BufferedImage.TYPE_INT_RGB);
                for(int iz=0;iz<320;iz++)for(int ix=0;ix<320;ix++){
                    int x=a.x()+(ix-160)*12,z=a.z()+(iz-160)*12;
                    double base=terrain.sample(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
                    double h=terrain.sample(PlanetTerrainDensity.OLYMPUS_HEIGHT,x,0,z);
                    var q=m.sample(x,z);int color=h<63?0x426d89:0x666f62;
                    if(q.zone()!=null&&m.activeWeight(x,z,base)>.62){
                        color=palette[q.zone().ordinal()];
                        double slope=terrain.sample(PlanetTerrainDensity.OLYMPUS_HEIGHT,x-12,0,z)-h;
                        double shade=Math.max(.5,Math.min(1.3,1+slope*.04));
                        color=(Math.min(255,(int)(((color>>16)&255)*shade))<<16)|(Math.min(255,(int)(((color>>8)&255)*shade))<<8)|Math.min(255,(int)((color&255)*shade));
                        for(var s:sites)if(Math.abs(x-s.x())<=s.rx()&&Math.abs(z-s.z())<=s.rz())color=0xf4b342;
                    }
                    image.setRGB(ix,iz,color);
                }ImageIO.write(image,"png",new File("olympus-terrain-model.png"));
            }
        }
        System.out.println("OLYMPUS MODEL PASS "+seeds.length+" seeds, seven flat giant temple sites across separate massifs and six biomes");
    }
}
