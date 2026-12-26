package com.everterra.next.worldgen.geography.ocean;

import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.function.Predicate;

/** Surface queries only. Resolve the same fuzzy quart as F3 and never generate a chunk in the search. */
public final class OceanBiomeSearch {
    private static final int[][] DIRECTIONS = {{1,0},{0,1},{-1,0},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};
    private final ServerLevel level;
    private final RandomState state;
    private final PlanetTerrainDensity field;
    private final BiomeManager biomes;
    private final GeographyEngine geography;
    private final int sea;

    public OceanBiomeSearch(ServerLevel level) {
        this.level = level;
        var generator = level.getChunkSource().getGenerator();
        state = level.getChunkSource().randomState();
        field = PlanetTerrainDensity.surfaceField(generator);
        geography = new GeographyEngine(level.getSeed());
        sea = level.getSeaLevel();
        var sampled = generator.getBiomeSource().createCachingResolver(state);
        biomes = level.getBiomeManager().withDifferentSource((qx, qy, qz) -> {
            var chunk = level.getChunkSource().getChunkNow(qx >> 2, qz >> 2);
            return chunk == null ? sampled.getNoiseBiome(qx, qy, qz) : chunk.getNoiseBiome(qx, qy, qz);
        });
    }

    public Pair<BlockPos, Holder<Biome>> find(Predicate<Holder<Biome>> target, BlockPos origin,
                                              int radius, int step, boolean beachOnly) {
        // Keep the vanilla horizontal search budget. Only test the waterline instead of every cave layer.
        for (int ring = 0; ring <= radius / step; ring++) {
            for (int i = -ring; i <= ring; i++) {
                for (int side = 0; side < 4; side++) {
                    if (side > 1 && Math.abs(i) == ring || ring == 0 && side != 0) continue;
                    int x = origin.getX() + step * (side < 2 ? i : side == 2 ? ring : -ring);
                    int z = origin.getZ() + step * (side >= 2 ? i : side == 0 ? ring : -ring);
                    if (!level.getWorldBorder().isWithinBounds(new BlockPos(x, sea, z))) continue;
                    double regional = geography.sampleContinentalness(PlanetTerrainDensity.modelCoordinate(x),
                            PlanetTerrainDensity.modelCoordinate(z));
                    if (regional > 0.065 || beachOnly && regional < -0.12) continue;
                    var candidate = inspect(target, x, z);
                    if (candidate != null) return candidate;
                }
            }
        }
        return null;
    }

    private Pair<BlockPos, Holder<Biome>> inspect(Predicate<Holder<Biome>> target, int x, int z) {
        var biome = biomes.getBiome(x, sea - 1, z);
        if (!target.test(biome)) return null;
        boolean beach = biome.is(BiomeTags.IS_BEACH);
        int d = depth(x, z);
        if (beach) {
            if (d > 0 || d < -4 || !besideSea(x, z)) return null;
        } else {
            if (d < (biome.is(BiomeTags.IS_DEEP_OCEAN) ? 50 : 10)) return null;
            int wet = 0;
            for (var direction : DIRECTIONS) {
                if (depth(x + direction[0] * 24, z + direction[1] * 24) >= 4) wet++;
            }
            if (wet < 6) return null;
        }
        var point = new BlockPos(x, sea + 2 + Math.max(0, -d), z);
        // Check both the waterline and the clickable teleport destination.
        return biomes.getBiome(point).equals(biome) ? Pair.of(point, biome) : null;
    }

    private boolean besideSea(int x, int z) {
        for (var dir : DIRECTIONS) {
            int dx = dir[0] * 16, dz = dir[1] * 16;
            if (depth(x + dx, z + dz) >= 2 && depth(x + dx * 2, z + dz * 2) >= 5
                    && biomes.getBiome(x + dx * 2, sea - 1, z + dz * 2).is(BiomeTags.IS_OCEAN)) return true;
        }
        return false;
    }

    private int depth(int x, int z) {
        var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) return sea - (int) Math.ceil(state.sampleBlockValueUncached(field, x, 0, z));
        var pos = new BlockPos.MutableBlockPos(x, sea - 1, z);
        int y = sea - 1;
        while (y > level.getMinY()) {
            var block = chunk.getBlockState(pos.setY(y));
            if (!block.getFluidState().is(FluidTags.WATER) && !block.is(BlockTags.ICE)) break;
            y--;
        }
        return y < sea - 1 ? sea - 1 - y : sea - 1 - chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15);
    }
}
