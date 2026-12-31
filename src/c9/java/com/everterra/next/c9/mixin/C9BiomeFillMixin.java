package com.everterra.next.c9.mixin;

import com.everterra.next.c9.NineHeavens;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.chunk.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Initial biome pass only. The P132 surface noise volume is [-64,320).
 * Keep a wide halo around that volume and extend the last climate sections
 * through empty C9 space. The feature pass writes each island's own palette.
 * Do not touch loaded chunks, blending, retrogen or /fillbiome.
 */
@Mixin(ChunkAccess.class)
abstract class C9BiomeFillMixin {
    @Inject(method="fillBiomesFromNoise",at=@At("HEAD"),cancellable=true)
    private void c9$fill(BiomeResolver source,CallbackInfo ci) {
        if(!((Object)this instanceof ProtoChunk chunk) || chunk.getMinY()!=NineHeavens.MIN
            || chunk.getMaxY()!=NineHeavens.MAX || chunk.getBelowZeroRetrogen()!=null
            || chunk.getBlendingData()!=null || Boolean.getBoolean("everterra.c9.fullClimate"))return;
        var sections=chunk.getSections();
        int x=chunk.getPos().x()*4,z=chunk.getPos().z()*4;
        int lower=chunk.getSectionIndex(-256),upper=chunk.getSectionIndex(511);
        for(int i=lower;i<=upper;i++)
            sections[i].fillBiomesFromNoise(source,x,(chunk.getMinSectionY()+i)*4,z);
        // LevelChunkSection reads a PalettedContainerRO. Both readBiomes and
        // fillBiomesFromNoise call recreate() before writing and replace the
        // field. Detach the two edge palettes from the live climate band.
        var below=sections[lower].getBiomes().copy();
        var above=sections[upper].getBiomes().copy();
        for(int i=0;i<sections.length;i++){
            if(i>=lower&&i<=upper)continue;
            ((C9BiomeSection)(Object)sections[i]).c9$setBiomes(i<lower?below:above);
        }
        ci.cancel();
    }
}
