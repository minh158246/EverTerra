package com.everterra.next.worldgen;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;
import java.util.function.Predicate;

/** Search deterministic regional candidates at their surface without loading new chunks. */
public final class KunlunBiomeSearch {
    private record Candidate(int x,int z,long distance){}
    private KunlunBiomeSearch(){}
    public static boolean isKunlun(Holder<Biome> h){
        return h.unwrapKey().map(k->k.identifier().getNamespace().equals("everterra_next")&&k.identifier().getPath().startsWith("kunlun_")).orElse(false);
    }
    public static Pair<BlockPos, Holder<Biome>> find(ServerLevel level,Predicate<Holder<Biome>> target,BlockPos origin,int radius){
        var gen=level.getChunkSource().getGenerator();if(!PlanetTerrainDensity.usesKunlun(gen))return null;
        int limit=Math.max(radius,32768);long maxDistance=(long)limit*limit;
        var state=level.getChunkSource().randomState();
        var model=new KunlunRegion(level.getSeed());
        var resolver=gen.getBiomeSource().createCachingResolver(state);
        var biomes=level.getBiomeManager().withDifferentSource((qx,qy,qz)->{
            var chunk=level.getChunkSource().getChunkNow(qx>>2,qz>>2);
            return chunk==null?resolver.getNoiseBiome(qx,qy,qz):chunk.getNoiseBiome(qx,qy,qz);
        });
        var accepted=new HashSet<String>();
        for(var h:gen.getBiomeSource().possibleBiomes())if(target.test(h)&&isKunlun(h))accepted.add(h.unwrapKey().orElseThrow().identifier().getPath());
        int dx0=Math.floorDiv(origin.getX()-limit,KunlunRegion.REGION_SPACING)-1,dx1=Math.floorDiv(origin.getX()+limit,KunlunRegion.REGION_SPACING)+1;
        int dz0=Math.floorDiv(origin.getZ()-limit,KunlunRegion.REGION_SPACING)-1,dz1=Math.floorDiv(origin.getZ()+limit,KunlunRegion.REGION_SPACING)+1;
        List<Candidate> candidates=new ArrayList<>();
        for(int cz=dz0;cz<=dz1;cz++)for(int cx=dx0;cx<=dx1;cx++)for(int[] p:model.candidates(cx,cz)){
            long dx=(long)p[0]-origin.getX(),dz=(long)p[1]-origin.getZ(),d=dx*dx+dz*dz;
            if(d>maxDistance)continue;
            var sample=model.sample(p[0],p[1]);var zone=sample.zone(sample.terrain(),70);
            if(zone!=null&&accepted.contains(zone.id))candidates.add(new Candidate(p[0],p[1],d));
        }
        candidates.sort(Comparator.comparingLong(Candidate::distance));
        for(var c:candidates){
            int x=c.x,z=c.z;
            var zone=KunlunWorld.zoneAt(level,x,z);
            if(zone==null||!accepted.contains(zone.id))continue;
            var chunk=level.getChunkSource().getChunkNow(x>>4,z>>4);
            int y=chunk==null?(int)Math.ceil(state.sampleBlockValueUncached(PlanetTerrainDensity.KUNLUN_HEIGHT,x,0,z))+2:level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)+1;
            var sample=model.sample(x,z);
            if(zone==KunlunRegion.Zone.SALT)y=Math.max(y,sample.saltWater()+2);
            if(zone==KunlunRegion.Zone.THERMAL)y=Math.max(y,sample.springWater()+2);
            var pos=new BlockPos(x,y,z);if(!level.getWorldBorder().isWithinBounds(pos))continue;
            var h=biomes.getBiome(pos);
            if(target.test(h))return Pair.of(pos,h);
        }
        return null;
    }
}