package com.everterra.next.worldgen;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import java.util.*;
import java.util.function.Predicate;
public final class MythicFrontierSearch{
 public static boolean isFrontier(Holder<Biome> b){return b.unwrapKey().map(k->k.identifier().getNamespace().equals("everterra_next")&&Arrays.stream(MythicFrontier.Zone.values()).anyMatch(z->z.id.equals(k.identifier().getPath()))).orElse(false);}
 private record Cell(int x,int z,long d){}
 public static Pair<BlockPos,Holder<Biome>> find(ServerLevel l,Predicate<Holder<Biome>> target,BlockPos o,int radius){
  var gen=l.getChunkSource().getGenerator();if(!PlanetTerrainDensity.usesMythic(gen))return null;
  var wanted=EnumSet.noneOf(MythicFrontier.Zone.class);
  for(var b:gen.getBiomeSource().possibleBiomes())if(isFrontier(b)&&target.test(b))for(var z:MythicFrontier.Zone.values())if(z.id.equals(b.unwrapKey().orElseThrow().identifier().getPath()))wanted.add(z);
  var m=new MythicFrontier(l.getSeed());var k=new KunlunRegion(l.getSeed());var p=new PenglaiRegion(l.getSeed());var state=l.getChunkSource().randomState();
  var resolver=gen.getBiomeSource().createCachingResolver(state);var mgr=l.getBiomeManager().withDifferentSource((qx,qy,qz)->{var c=l.getChunkSource().getChunkNow(qx>>2,qz>>2);return c==null?resolver.getNoiseBiome(qx,qy,qz):c.getNoiseBiome(qx,qy,qz);});
  int limit=Math.max(radius,65536),span=MythicFrontier.SPAN;
  long best=(long)limit*limit;var cells=new ArrayList<Cell>();Pair<BlockPos,Holder<Biome>> result=null;
  for(int z=Math.floorDiv(o.getZ()-limit,span);z<=Math.floorDiv(o.getZ()+limit,span);z++)for(int x=Math.floorDiv(o.getX()-limit,span);x<=Math.floorDiv(o.getX()+limit,span);x++){
   var realm=m.realm(x,z);if(wanted.stream().noneMatch(zone->zone.realm==realm))continue;
   long dx=Math.max(0,Math.abs((long)x*span+span/2-o.getX())-2500),dz=Math.max(0,Math.abs((long)z*span+span/2-o.getZ())-2500),d=dx*dx+dz*dz;if(d<best)cells.add(new Cell(x,z,d));}
  cells.sort(Comparator.comparingLong(Cell::d));
  for(var c:cells){if(c.d>=best)break;for(var site:m.candidates(c.x,c.z)){
   int x=(site[0]&~3)+2,z=(site[1]&~3)+2;long dx=(long)x-o.getX(),dz=(long)z-o.getZ(),d=dx*dx+dz*dz;if(d>=best)continue;
   var f=m.sample(x,z);if(!wanted.contains(f.zone())||f.weight()<.70||f.pool()>.25)continue;
   double base=state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
   double kw=base>12?k.sample(x,z).weight():0,pw=base<-8?p.sample(x,z).weight():0;
   if(f.blend(base,kw,pw)<.70)continue;
   double h=state.sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);if(!wanted.contains(f.biome(h,base,kw,pw)))continue;
   var pos=new BlockPos(x,(int)Math.ceil(h)+2,z);if(!l.getWorldBorder().isWithinBounds(pos))continue;
   var actual=mgr.getBiome(pos);if(target.test(actual)){best=d;result=Pair.of(pos,actual);}
  }}return result;
 }
}
