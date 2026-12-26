package com.everterra.next.mixin;
import com.everterra.next.worldgen.*;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(RandomState.class)
abstract class KunlunRandomStateMixin {
    @Unique private volatile KunlunRegion everterra$kunlun; @Unique private volatile PenglaiRegion everterra$penglai; @Unique private volatile MythicFrontier everterra$frontier; @Unique private volatile OlympusRegion everterra$olympus;
    @Inject(method="createClimateSampler",at=@At("RETURN"))
    private void everterra$context(SamplerContext context,CallbackInfoReturnable<Climate.Sampler> ci){
        RandomState state=(RandomState)(Object)this;
        if(everterra$kunlun==null||everterra$penglai==null||everterra$frontier==null||everterra$olympus==null)synchronized(this){if(everterra$kunlun==null)everterra$kunlun=new KunlunRegion(state.seed());if(everterra$penglai==null)everterra$penglai=new PenglaiRegion(state.seed());if(everterra$frontier==null)everterra$frontier=new MythicFrontier(state.seed());if(everterra$olympus==null)everterra$olympus=OlympusRegion.model(state.seed());}
        ((KunlunBiomeSource.SeededSampler)(Object)ci.getReturnValue()).everterra$setKunlunContext(state,everterra$kunlun,everterra$penglai,everterra$frontier,everterra$olympus);
    }
}