package com.everterra.next.mixin;

import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.everterra.next.worldgen.geography.ocean.OceanBiomeSearch;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.commands.LocateCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;

@Mixin(LocateCommand.class)
abstract class OceanLocateMixin {
    @WrapOperation(method = "locateBiome", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;findClosestBiome3d(Ljava/util/function/Predicate;Lnet/minecraft/core/BlockPos;III)Lcom/mojang/datafixers/util/Pair;"))
    private static Pair<BlockPos, Holder<Biome>> everterra$locateWater(ServerLevel level,
            Predicate<Holder<Biome>> target, BlockPos origin, int radius, int horizontal, int vertical,
            Operation<Pair<BlockPos, Holder<Biome>>> original) {
        var generator = level.getChunkSource().getGenerator();
        if (PlanetTerrainDensity.usesPlanetTerrain(generator)) {
            var matches = generator.getBiomeSource().possibleBiomes().stream().filter(target).toList();
            if (!matches.isEmpty() && matches.stream().allMatch(com.everterra.next.worldgen.OlympusBiomeSearch::isOlympus)) return com.everterra.next.worldgen.OlympusBiomeSearch.find(level,target,origin,radius);
            if (!matches.isEmpty() && matches.stream().allMatch(com.everterra.next.worldgen.MythicFrontierSearch::isFrontier)) return com.everterra.next.worldgen.MythicFrontierSearch.find(level,target,origin,radius);
            if (!matches.isEmpty() && matches.stream().allMatch(com.everterra.next.worldgen.PenglaiBiomeSearch::isPenglai)) return com.everterra.next.worldgen.PenglaiBiomeSearch.find(level,target,origin,radius);
            if (!matches.isEmpty() && matches.stream().allMatch(com.everterra.next.worldgen.KunlunBiomeSearch::isKunlun)) return com.everterra.next.worldgen.KunlunBiomeSearch.find(level,target,origin,radius);
            if (!matches.isEmpty() && matches.stream().allMatch(b -> b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_BEACH))) {
                return new OceanBiomeSearch(level).find(target, origin, radius, horizontal,
                        matches.stream().allMatch(b -> b.is(BiomeTags.IS_BEACH)));
            }
        }
        return original.call(level, target, origin, radius, horizontal, vertical);
    }
}
