package com.everterra.next.worldgen;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import java.util.*;

/** Real immutable terrain probe and landmark selection across independently seeded regions.
 * No chunk generation or persistent world modification. */
public final class RegionalScaleDiagnostics {
    static void check(boolean ok,String label){if(!ok)throw new IllegalStateException(label);}
    record Point(int x,int z) {}
    static double min(List<Point> points){
        double d=Double.POSITIVE_INFINITY;
        for(int i=0;i<points.size();i++)for(int j=0;j<i;j++){
            var a=points.get(i);var b=points.get(j);d=Math.min(d,Math.hypot((double)a.x-b.x,(double)a.z-b.z));
        }
        return d;
    }
    static List<int[]> cells(int r){
        List<int[]> result=new ArrayList<>();
        for(int ring=0;ring<=r;ring++)for(int z=-ring;z<=ring;z++)for(int x=-ring;x<=ring;x++)
            if(Math.max(Math.abs(x),Math.abs(z))==ring)result.add(new int[]{x,z});
        return result;
    }
    static String dimensions(List<int[]> ps){
        return (1+ps.stream().mapToInt(q->q[0]).max().orElseThrow()-ps.stream().mapToInt(q->q[0]).min().orElseThrow())
                +"x"+(1+ps.stream().mapToInt(q->q[1]).max().orElseThrow()-ps.stream().mapToInt(q->q[1]).min().orElseThrow());
    }
    static void audit(long seed){
        var terrain=new PlanetTerrainDensity.Terrain(seed);
        var k=new KunlunRegion(seed);var p=new PenglaiRegion(seed);var frontier=new MythicFrontier(seed);var o=OlympusRegion.model(seed);
        var kun=new EnumMap<KunlunRegion.Zone,int[]>(KunlunRegion.Zone.class);
        List<int[]> kunPts=List.of();int kcX=0,kcZ=0;
        for(var cell:cells(7)){
            var pts=k.candidates(cell[0],cell[1]);if(pts.isEmpty())continue;
            var local=new EnumMap<KunlunRegion.Zone,int[]>(KunlunRegion.Zone.class);
            for(var q:pts){int x=q[0],z=q[1];var s=k.sample(x,z);if(s.weight()<.34)continue;
                double base=terrain.sample(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
                double h=terrain.sample(PlanetTerrainDensity.KUNLUN_HEIGHT,x,0,z);
                var zone=s.zone(h,base);if(zone!=null)local.put(zone,q);
            }
            if(local.size()>kun.size()||kunPts.isEmpty()){kunPts=pts;kcX=cell[0];kcZ=cell[1];}
            kun.putAll(local);
            if(kun.size()==8)break;
        }
        check(kun.size()==8,"Kunlun zones "+seed+" "+kun.keySet());
        System.out.println("SCALE KUNLUN seed="+seed+" zones="+kun.size()+" sampled span="+dimensions(kunPts)+" cell="+kcX+","+kcZ);
        var peng=PenglaiDiagnostics.find(p,terrain,seed);
        var shrines=p.sanctuaries(peng.cx(),peng.cz());
        var discoveries=p.discoveries(peng.cx(),peng.cz());
        check(shrines.size()==3,"Penglai sanctuaries missing "+seed);
        double shrineMin=min(shrines.stream().map(s->new Point(s.x(),s.z())).toList());
        double findMin=min(discoveries.stream().map(s->new Point(s.x(),s.z())).toList());
        check(shrineMin>=PenglaiRegion.SANCTUARY_CLEARANCE,"Nearby major Penglai sites: "+shrineMin);
        check(findMin>=PenglaiRegion.DISCOVERY_SPACING,"Nearby discoveries: "+findMin);
        for(var d:discoveries)for(var s:shrines)check(Math.hypot(d.x()-s.x(),d.z()-s.z())>=PenglaiRegion.SANCTUARY_CLEARANCE,"Discovery too near sanctuary");
        var kinds=EnumSet.noneOf(DiscoveryKind.class);
        for(var d:discoveries)kinds.add(DiscoveryKind.values()[d.kind()]);
        check(kinds.size()>=4,"Penglai discoveries missing "+kinds);
        PenglaiDiagnostics.verifyPool(p,terrain,peng.sites().get(PenglaiRegion.Zone.SPIRIT_SPRINGS),seed);
        var cascades=p.cascades(peng.cx(),peng.cz());
        check(cascades.size()==2,"Missing functional Penglai cascades "+seed+" count="+cascades.size());
        for(var route:cascades){var first=route.columns().getFirst();var last=route.columns().getLast();
            check(first.y()-last.y()>=45&&last.y()<=65,"Cascade did not reach ocean "+route.kind());
        }
        System.out.println("SCALE PENGLAI CASCADE PASS seed="+seed+" count="+cascades.size());
        System.out.printf(Locale.ROOT,"SCALE PENGLAI seed=%d zones=7 shrines=%d min=%.1f discoveries=%d min=%.1f sampled span=%s kinds=%s%n",
                seed,shrines.size(),shrineMin,discoveries.size(),findMin,dimensions(p.candidates(peng.cx(),peng.cz())),kinds);
        var zones=EnumSet.noneOf(MythicFrontier.Zone.class);var monuments=EnumSet.noneOf(MythicFrontier.Zone.class);
        for(var cell:cells(10)){
            var pts=frontier.candidates(cell[0],cell[1]);if(pts.isEmpty())continue;
            var realm=frontier.realm(cell[0],cell[1]);
            if(Arrays.stream(MythicFrontier.Zone.values()).filter(z->z.realm==realm).allMatch(z->zones.contains(z)&&monuments.contains(z)))continue;
            for(var q:pts){int x=q[0],z=q[1];var s=frontier.sample(x,z);if(s.zone()==null||s.weight()<.85)continue;
                double base=terrain.sample(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
                var zone=s.biome(terrain.sample(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z),base,base>12?k.sample(x,z).weight():0,base<-8?p.sample(x,z).weight():0);
                if(zone!=null)zones.add(zone);
            }
            var sites=MythicFrontierWorld.selectSites(frontier,k,p,cell[0],cell[1],(key,x,z)->terrain.sample(key.equals("base")?PlanetTerrainDensity.HEIGHT:PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z));
            double d=min(sites.stream().map(s->new Point(s.x(),s.z())).toList());
            check(d>=MythicFrontierWorld.LANDMARK_MIN_SPACING,"Frontier monuments overlap "+d);
            sites.forEach(s->monuments.add(s.zone()));
            if(!sites.isEmpty())System.out.printf(Locale.ROOT,"SCALE FRONTIER seed=%d realm=%s cell=%d,%d sites=%d min=%.1f span=%s%n",
                seed,realm,cell[0],cell[1],sites.size(),d,dimensions(pts));
            if(zones.size()==12&&monuments.size()==12)break;
        }
        check(zones.size()==12&&monuments.size()==12,"Frontier coverage "+seed+" zones="+zones+" monuments="+monuments);
        var catalog=new TreeMap<Integer,OlympusRegion.Site>();
        for(var c:cells(10)){
            if(catalog.containsKey(o.templeKind(c[0],c[1])))continue;
            var local=o.sites(c[0],c[1]);check(local.size()<=1,"More than one temple in a massif");
            for(var site:local)catalog.put(site.kind(),site);
            if(catalog.size()==7)break;
        }
        var ot=new ArrayList<>(catalog.values());
        check(ot.size()==7,"Olympus requires all seven scattered sites "+seed+" found="+catalog.keySet());
        double d=min(ot.stream().map(s->new Point(s.x(),s.z())).toList());
        check(d>=OlympusRegion.TEMPLE_MIN_SPACING,"Olympus minimum "+d);
        var ozones=EnumSet.noneOf(OlympusRegion.Zone.class);
        for(var t:ot)for(var q:o.candidates(Math.floorDiv(t.x(),OlympusRegion.REGION_SPACING),Math.floorDiv(t.z(),OlympusRegion.REGION_SPACING))){
            int x=q[0],z=q[1];var sample=o.sample(x,z);if(sample.zone()==null)continue;
            double base=terrain.sample(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
            if(o.activeWeight(x,z,base)>.76)ozones.add(sample.zone());
        }
        var summit=ot.getFirst();
        int ox=Math.floorDiv(summit.x(),OlympusRegion.REGION_SPACING),oz=Math.floorDiv(summit.z(),OlympusRegion.REGION_SPACING);
        check(o.nearbySites(summit.x(),summit.z(),4000).size()==1,"other temple near summit");
        for(var site:ot)for(int dx:new int[]{-site.rx()-12,0,site.rx()+12})for(int dz:new int[]{-site.rz()-12,0,site.rz()+12}){
            int x=site.x()+dx,z=site.z()+dz;
            double h=terrain.sample(PlanetTerrainDensity.OLYMPUS_HEIGHT,x,0,z);
            check(Math.abs(h-site.y()-1)<.005,"Olympus terrace mismatch "+site+" at "+x+","+z+" height="+h);
        }
        check(ozones.size()==6,"Olympus zone coverage "+ozones);
        System.out.printf(Locale.ROOT,"SCALE OLYMPUS seed=%d zones=%d temples=%d min=%.1f sampled span=%s%n",seed,ozones.size(),ot.size(),d,dimensions(o.candidates(ox,oz)));
        System.out.println("REGIONAL SCALE PASS "+seed+" 33 biome zones and landmark spacing");
    }
    enum DiscoveryKind { GATE,TOWER,SHRINE,HERMITAGE,SUNKEN }
    public static void main(String[] args){
        SharedConstants.tryDetectVersion();Bootstrap.bootStrap();
        long[] seeds=args.length==0?new long[]{42,12345,-4248324556238751128L}:Arrays.stream(args).mapToLong(Long::parseLong).toArray();
        for(long seed:seeds)audit(seed);
        System.out.println("REGIONAL SCALE AUDIT PASS "+seeds.length+" seeds");
    }
}
