package com.everterra.next.worldgen;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;
import java.util.function.Predicate;

/** Search seed-owned cells in distance order; never ticket or generate chunks. */
public final class PenglaiBiomeSearch {
    private record Cell(int x,int z,long lowerBound){}
    public static boolean isPenglai(Holder<Biome> b){return b.unwrapKey().map(k->k.identifier().getNamespace().equals("everterra_next")&&k.identifier().getPath().startsWith("penglai_")).orElse(false);}
    public static Pair<BlockPos,Holder<Biome>> find(ServerLevel level,Predicate<Holder<Biome>> target,BlockPos origin,int radius){
        var gen=level.getChunkSource().getGenerator();if(!PlanetTerrainDensity.usesMythic(gen))return null;
        var selected=new HashSet<String>();for(var b:gen.getBiomeSource().possibleBiomes())if(isPenglai(b)&&target.test(b))selected.add(b.unwrapKey().orElseThrow().identifier().getPath());
        if(selected.isEmpty())return null;
        var model=new PenglaiRegion(level.getSeed());var state=level.getChunkSource().randomState();
        var resolver=gen.getBiomeSource().createCachingResolver(state);
        var biomes=level.getBiomeManager().withDifferentSource((qx,qy,qz)->{var c=level.getChunkSource().getChunkNow(qx>>2,qz>>2);return c==null?resolver.getNoiseBiome(qx,qy,qz):c.getNoiseBiome(qx,qy,qz);});
        int limit=Math.max(radius,65536),span=PenglaiRegion.REGION_SPACING;
        int cx0=Math.floorDiv(origin.getX()-limit,span),cx1=Math.floorDiv(origin.getX()+limit,span);
        int cz0=Math.floorDiv(origin.getZ()-limit,span),cz1=Math.floorDiv(origin.getZ()+limit,span);
        List<Cell> cells=new ArrayList<>();
        long bestDistance=(long)limit*limit;
        for(int cz=cz0;cz<=cz1;cz++)for(int cx=cx0;cx<=cx1;cx++){
            long dx=Math.max(0,Math.abs((long)cx*span+span/2-origin.getX())-PenglaiRegion.CELL_CULL),dz=Math.max(0,Math.abs((long)cz*span+span/2-origin.getZ())-PenglaiRegion.CELL_CULL);
            long d=dx*dx+dz*dz;if(d<=bestDistance)cells.add(new Cell(cx,cz,d));
        }
        cells.sort(Comparator.comparingLong(Cell::lowerBound));
        Pair<BlockPos,Holder<Biome>> best=null;
        for(var cell:cells){
            if(cell.lowerBound>bestDistance)break;
            for(int[] p:model.candidates(cell.x,cell.z)){
                int x=p[0],z=p[1];long dx=(long)x-origin.getX(),dz=(long)z-origin.getZ(),d=dx*dx+dz*dz;if(d>=bestDistance)continue;
                var sample=model.sample(x,z);var predicted=sample.zone(sample.uplift()>.2?sample.terrain():45,-40);
                if(predicted==null||!selected.contains(predicted.id))continue;
                double base=state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
                if(base>=-8)continue;
                double h=state.sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);
                var zone=sample.zone(h,base);if(zone==null||!selected.contains(zone.id))continue;
                var loaded=level.getChunkSource().getChunkNow(x>>4,z>>4);
                int y=loaded==null?Math.max(64,(int)Math.ceil(h)+2):level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)+1;
                if(zone==PenglaiRegion.Zone.SPIRIT_SPRINGS)y=Math.max(y,sample.springWater()+2);
                var pos=new BlockPos(x,y,z);if(!level.getWorldBorder().isWithinBounds(pos))continue;
                var b=biomes.getBiome(pos);if(target.test(b)){bestDistance=d;best=Pair.of(pos,b);}
            }
        }
        return best;
    }
}

