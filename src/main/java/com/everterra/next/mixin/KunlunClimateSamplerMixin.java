package com.everterra.next.mixin;
import com.everterra.next.worldgen.*;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.*;
@Mixin(Climate.Sampler.class)
abstract class KunlunClimateSamplerMixin implements KunlunBiomeSource.SeededSampler {
    @Unique private RandomState everterra$randomState;
    @Unique private KunlunRegion everterra$kunlunRegion; @Unique private PenglaiRegion everterra$penglaiRegion; @Unique private MythicFrontier everterra$frontier; @Unique private OlympusRegion everterra$olympus;
    public void everterra$setKunlunContext(RandomState state,KunlunRegion region,PenglaiRegion penglai,MythicFrontier frontier,OlympusRegion olympus){everterra$randomState=state;everterra$kunlunRegion=region;everterra$penglaiRegion=penglai;everterra$frontier=frontier;everterra$olympus=olympus;}
    public RandomState everterra$state(){return everterra$randomState;}
    public KunlunRegion everterra$region(){return everterra$kunlunRegion;} public PenglaiRegion everterra$penglai(){return everterra$penglaiRegion;} public MythicFrontier everterra$frontier(){return everterra$frontier;} public OlympusRegion everterra$olympus(){return everterra$olympus;}
}