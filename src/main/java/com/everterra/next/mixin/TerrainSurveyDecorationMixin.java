package com.everterra.next.mixin;

import com.everterra.next.worldgen.PlanetTerrainDensity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.AbstractHugeMushroomFeature;
import net.minecraft.world.level.levelgen.feature.BambooFeature;
import net.minecraft.world.level.levelgen.feature.FallenTreeFeature;
import net.minecraft.world.level.levelgen.feature.HugeFungusFeature;
import net.minecraft.world.level.levelgen.feature.LakeFeature;
import net.minecraft.world.level.levelgen.feature.SpringFeature;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.WaterloggedVegetationPatchFeature;
import net.minecraft.world.level.levelgen.placement.FeaturePlacer;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FeaturePlacer.class)
abstract class TerrainSurveyDecorationMixin {
    @Shadow @Final private WorldGenLevel level;
    @Shadow @Final private ChunkGenerator generator;

    @Inject(method = "place(Lnet/minecraft/world/level/levelgen/placement/PlacedFeature;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;Z)Z",
            at = @At("HEAD"), cancellable = true)
    private void everterra$skipSurveyFeatures(PlacedFeature placed, RandomSource random, BlockPos origin,
                                               boolean checkBiome, CallbackInfoReturnable<Boolean> callback) {
        if (!(level instanceof WorldGenRegion)) return;
        boolean survey = PlanetTerrainDensity.usesTerrainSurvey(generator);
        if (!survey && !PlanetTerrainDensity.usesScatteredRanges(generator)) return;
        var feature = placed.feature().value();
        boolean tall = feature instanceof TreeFeature || feature instanceof FallenTreeFeature
                || feature instanceof AbstractHugeMushroomFeature || feature instanceof HugeFungusFeature
                || feature instanceof BambooFeature;
        boolean isolatedWater = feature instanceof WaterloggedVegetationPatchFeature
                || feature instanceof SpringFeature spring && spring.state().is(FluidTags.WATER);
        if ((survey && (tall || feature instanceof LakeFeature)) || isolatedWater) {
            callback.setReturnValue(false);
        }
    }
}
