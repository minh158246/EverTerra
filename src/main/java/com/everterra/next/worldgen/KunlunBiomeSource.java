package com.everterra.next.worldgen;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.levelgen.RandomState;
import java.util.List;
import java.util.stream.Stream;

/** Vanilla is still the fallback outside the geological belt and at deep cave levels. */
public final class KunlunBiomeSource extends BiomeSource {
    public interface SeededSampler {
        void everterra$setKunlunContext(RandomState state,KunlunRegion region,PenglaiRegion penglai,MythicFrontier frontier,OlympusRegion olympus);
        RandomState everterra$state();
        KunlunRegion everterra$region(); PenglaiRegion everterra$penglai(); MythicFrontier everterra$frontier(); OlympusRegion everterra$olympus();
    }
    public static final MapCodec<KunlunBiomeSource> CODEC=RecordCodecBuilder.mapCodec(i->i.group(
        BiomeSource.CODEC.fieldOf("fallback").forGetter(b->b.fallback),
        Biome.CODEC.listOf().fieldOf("biomes").forGetter(b->b.biomes), Biome.CODEC.listOf().optionalFieldOf("penglai_biomes",List.of()).forGetter(b->b.penglaiBiomes), Biome.CODEC.listOf().optionalFieldOf("frontier_biomes",List.of()).forGetter(b->b.frontierBiomes), Biome.CODEC.listOf().optionalFieldOf("olympus_biomes",List.of()).forGetter(b->b.olympusBiomes)
    ).apply(i,KunlunBiomeSource::new));
    private final BiomeSource fallback;
    private final List<Holder<Biome>> biomes,penglaiBiomes,frontierBiomes,olympusBiomes;
    public KunlunBiomeSource(BiomeSource fallback,List<Holder<Biome>> biomes,List<Holder<Biome>> penglaiBiomes,List<Holder<Biome>> frontierBiomes,List<Holder<Biome>> olympusBiomes){
        if(biomes.size()!=KunlunRegion.Zone.values().length)throw new IllegalArgumentException("Expected one biome per Kunlun zone");
        if(!penglaiBiomes.isEmpty()&&penglaiBiomes.size()!=PenglaiRegion.Zone.values().length)throw new IllegalArgumentException("Expected one biome per Penglai zone");this.fallback=fallback;this.biomes=List.copyOf(biomes);this.penglaiBiomes=List.copyOf(penglaiBiomes);if(!frontierBiomes.isEmpty()&&frontierBiomes.size()!=MythicFrontier.Zone.values().length)throw new IllegalArgumentException("Expected one biome per frontier zone");this.frontierBiomes=List.copyOf(frontierBiomes);
        if(!olympusBiomes.isEmpty()&&olympusBiomes.size()!=OlympusRegion.Zone.values().length)throw new IllegalArgumentException("Expected one biome per Olympus zone");this.olympusBiomes=List.copyOf(olympusBiomes);
    }
    public static void register(){Registry.register(BuiltInRegistries.BIOME_SOURCE,Identifier.parse("everterra_next:kunlun"),CODEC);}
    @Override protected MapCodec<? extends BiomeSource> codec(){return CODEC;}
    @Override protected Stream<Holder<Biome>> collectPossibleBiomes(){return Stream.concat(Stream.concat(Stream.concat(Stream.concat(fallback.possibleBiomes().stream(),biomes.stream()),penglaiBiomes.stream()),frontierBiomes.stream()),olympusBiomes.stream());}
    @Override public BiomeResolver createResolver(Climate.Sampler sampler){return wrap(sampler,fallback.createResolver(sampler));}
    @Override public BiomeResolver createResolverForChunk(Climate.Sampler sampler,int x,int y,int z,int sx,int sy,int sz){
        return wrap(sampler,fallback.createResolverForChunk(sampler,x,y,z,sx,sy,sz));
    }
    private record Column(int x,int z,float surface,KunlunRegion.Zone zone,PenglaiRegion.Zone penglai,MythicFrontier.Zone frontier,OlympusRegion.Zone olympus){}
    private BiomeResolver wrap(Climate.Sampler sampler,BiomeResolver vanilla){
        var context=(SeededSampler)(Object)sampler;
        RandomState state=context.everterra$state();KunlunRegion region=context.everterra$region();PenglaiRegion penglai=context.everterra$penglai();
        if(state==null||region==null)return vanilla;
        var frontier=context.everterra$frontier();var olympus=context.everterra$olympus();
        Column[] cache=new Column[256];
        return (qx,qy,qz)->{
            int slot=(qx&15)+(qz&15)*16;
            Column c=cache[slot];
            if(c==null||c.x!=qx||c.z!=qz){
                int x=qx*4,z=qz*4;
                var s=region.sample(x,z);
                if(s.weight()>.34){
                    float base=state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-PlanetTerrainDensity.SEA_LEVEL;
                    if(s.active(base)){
                        float h=state.sampleBlockValueUncached(PlanetTerrainDensity.KUNLUN_HEIGHT,x,0,z);
                        c=new Column(qx,qz,h,s.zone(h,base),null,null,null);
                    }
                }
                if((c==null||c.x!=qx||c.z!=qz)&&!penglaiBiomes.isEmpty()&&penglai!=null){
                    var p=penglai.sample(x,z);
                    if(p.weight()>.35){
                        float base=state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-PlanetTerrainDensity.SEA_LEVEL;
                        if(p.oceanGate(base)*p.weight()>.35){
                            float h=state.sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);
                            c=new Column(qx,qz,h,null,p.zone(h,base),null,null);
                        }
                    }
                }
                if((c==null||c.x!=qx||c.z!=qz)&&!frontierBiomes.isEmpty()){
                    var f=frontier.sample(x,z);
                    if(f.weight()>.65){
                        float base=state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-PlanetTerrainDensity.SEA_LEVEL;
                        double k=base>12?s.weight():0,p=base<-8&&penglai!=null?penglai.sample(x,z).weight():0;
                        if(f.blend(base,k,p)>.65){float h=state.sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);
                            var zone=f.biome(h,base,k,p);if(zone!=null)c=new Column(qx,qz,h,null,null,zone,null);}
                    }
                }
                if((c==null||c.x!=qx||c.z!=qz)&&!olympusBiomes.isEmpty()&&olympus!=null){
                    float base=state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-PlanetTerrainDensity.SEA_LEVEL;
                    if(base>18){
                        var o=olympus.sample(x,z);
                        if(o.weight()>.62&&o.blend(base,s.weight(),frontier.sample(x,z).weight())>.62){
                            float h=state.sampleBlockValueUncached(PlanetTerrainDensity.OLYMPUS_HEIGHT,x,0,z);
                            c=new Column(qx,qz,h,null,null,null,o.zone());
                        }
                    }
                }
                if(c==null||c.x!=qx||c.z!=qz)c=new Column(qx,qz,0,null,null,null,null);
                cache[slot]=c;
            }
            if(c.olympus!=null&&qy*4>=c.surface-48)return olympusBiomes.get(c.olympus.ordinal());
            if(c.frontier!=null&&qy*4>=c.surface-48)return frontierBiomes.get(c.frontier.ordinal());
            if(c.penglai!=null&&(c.penglai==PenglaiRegion.Zone.VEILED_SEA||qy*4>=c.surface-48))return penglaiBiomes.get(c.penglai.ordinal());
            if(c.zone==null||qy*4<c.surface-48)return vanilla.getNoiseBiome(qx,qy,qz);
            return biomes.get(c.zone.ordinal());
        };
    }
}