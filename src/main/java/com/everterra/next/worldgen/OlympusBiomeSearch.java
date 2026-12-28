package com.everterra.next.worldgen;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import java.util.*;
import java.util.function.Predicate;

/** Uses the exact new region geometry without forcing unexplored chunks to load. */
public final class OlympusBiomeSearch {
    public static boolean isOlympus(Holder<Biome> b){
        return b.unwrapKey().map(k->k.identifier().getNamespace().equals("everterra_next")&&
                Arrays.stream(OlympusRegion.Zone.values()).anyMatch(z->z.id.equals(k.identifier().getPath()))).orElse(false);
    }
    private record Cell(int x,int z,long d){}
    public static Pair<BlockPos,Holder<Biome>> find(ServerLevel l,Predicate<Holder<Biome>> target,BlockPos o,int radius){
        var gen=l.getChunkSource().getGenerator();if(!PlanetTerrainDensity.usesOlympus(gen))return null;
        var wanted=EnumSet.noneOf(OlympusRegion.Zone.class);
        for(var b:gen.getBiomeSource().possibleBiomes())if(isOlympus(b)&&target.test(b))
            for(var z:OlympusRegion.Zone.values())if(z.id.equals(b.unwrapKey().orElseThrow().identifier().getPath()))wanted.add(z);
        if(wanted.isEmpty())return null;
        var m=OlympusRegion.model(l);var state=l.getChunkSource().randomState();
        var resolver=gen.getBiomeSource().createCachingResolver(state);
        var mgr=l.getBiomeManager().withDifferentSource((qx,qy,qz)->{
            var chunk=l.getChunkSource().getChunkNow(qx>>2,qz>>2);
            return chunk==null?resolver.getNoiseBiome(qx,qy,qz):chunk.getNoiseBiome(qx,qy,qz);
        });
        int limit=Math.max(radius,131072),span=OlympusRegion.REGION_SPACING;
        long best=(long)limit*limit;var cells=new ArrayList<Cell>();Pair<BlockPos,Holder<Biome>> result=null;
        for(int z=Math.floorDiv(o.getZ()-limit,span);z<=Math.floorDiv(o.getZ()+limit,span);z++)
            for(int x=Math.floorDiv(o.getX()-limit,span);x<=Math.floorDiv(o.getX()+limit,span);x++){
                // Cell bounds (candidate centres may shift by 2600 and massif radius by 2900).
                long dx=Math.max(0,Math.abs((long)x*span+span/2-o.getX())-6000),
                        dz=Math.max(0,Math.abs((long)z*span+span/2-o.getZ())-6000),d=dx*dx+dz*dz;
                if(d<best)cells.add(new Cell(x,z,d));
            }
        cells.sort(Comparator.comparingLong(Cell::d));
        for(var c:cells){if(c.d>=best)break;
            int kind=m.templeKind(c.x,c.z);
            // Only the dedicated massif may contain its deity's unique climate.
            if(wanted.size()==1&&((wanted.contains(OlympusRegion.Zone.STEFANI_THRONE)&&kind!=0)
                ||(wanted.contains(OlympusRegion.Zone.CHAOS_SANCTUM)&&kind!=5)
                ||(wanted.contains(OlympusRegion.Zone.CRONUS_CITADEL)&&kind!=6)))continue;
            for(var site:m.candidates(c.x,c.z)){
                int x=(site[0]&~3)+2,z=(site[1]&~3)+2;
                long dx=(long)x-o.getX(),dz=(long)z-o.getZ(),d=dx*dx+dz*dz;if(d>=best)continue;
                var s=m.sample(x,z);if(s.zone()==null||!wanted.contains(s.zone())||s.weight()<.70)continue;
                double base=state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
                if(m.activeWeight(x,z,base)<.70)continue;
                double h=state.sampleBlockValueUncached(PlanetTerrainDensity.OLYMPUS_HEIGHT,x,0,z);
                var pos=new BlockPos(x,(int)Math.ceil(h)+2,z);
                if(!l.getWorldBorder().isWithinBounds(pos))continue;
                var actual=mgr.getBiome(pos);
                if(target.test(actual)){best=d;result=Pair.of(pos,actual);}
            }
        }
        return result;
    }
}
