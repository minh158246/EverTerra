package com.everterra.next.mixin;

import com.everterra.next.worldgen.PlanetTerrainDensity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NoiseBasedChunkGenerator.class)
abstract class PlanetSpawnMixin {
    @Inject(method = "getOrigin", at = @At("RETURN"), cancellable = true)
    private void everterra$selectLandOrigin(RandomState state, CallbackInfoReturnable<ChunkPos> callback) {
        var generator = (NoiseBasedChunkGenerator) (Object) this;
        if (PlanetTerrainDensity.usesPlanetTerrain(generator)) {
            callback.setReturnValue(PlanetTerrainDensity.surfaceField(generator).landOrigin(state, callback.getReturnValue()));
        }
    }
}
