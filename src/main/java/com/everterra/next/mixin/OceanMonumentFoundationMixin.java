package com.everterra.next.mixin;

import com.everterra.next.worldgen.PlanetTerrainDensity;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.OceanMonumentStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(OceanMonumentStructure.class)
abstract class OceanMonumentFoundationMixin {
    @Inject(method = "findGenerationPoint", at = @At("RETURN"), cancellable = true)
    private void everterra$requireShelf(Structure.GenerationContext context,
                                        CallbackInfoReturnable<Optional<Structure.GenerationStub>> result) {
        if (result.getReturnValue().isEmpty() || !PlanetTerrainDensity.usesLocalRelief(context.chunkGenerator())) return;
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        var surface = PlanetTerrainDensity.surfaceField(context.chunkGenerator());
        // The vanilla building starts at Y39. Sample its foundation footprint to avoid long support columns.
        for (int dz = -24; dz <= 24; dz += 12) {
            for (int dx = -24; dx <= 24; dx += 12) {
                float ground = context.randomState().sampleBlockValueUncached(
                        surface, x + dx, 0, z + dz);
                if (ground < 27 || ground > 40) {
                    result.setReturnValue(Optional.empty());
                    return;
                }
            }
        }
    }
}
