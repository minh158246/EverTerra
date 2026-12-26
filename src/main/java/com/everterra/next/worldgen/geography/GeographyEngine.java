package com.everterra.next.worldgen.geography;

import com.everterra.next.worldgen.geography.continental.ContinentalGenerator;
import com.everterra.next.worldgen.geography.island.IslandGenerator;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.ClimateSampler;
import com.everterra.next.worldgen.geography.hydrology.HydrologyGenerator;
import com.everterra.next.worldgen.geography.hydrology.HydrologyMap;
import com.everterra.next.worldgen.geography.hydrology.HydrologyRegion;
import com.everterra.next.worldgen.geography.terrain.ContinentalTerrainConfig;
import com.everterra.next.worldgen.geography.terrain.ContinentalTerrainGenerator;
import com.everterra.next.worldgen.geography.terrain.ContinentalTerrainSample;

/**
 * Central entry point for planetary geography and continental terrain.
 */
public final class GeographyEngine {

    private final GeographySeed seeds;
    private final GeographyConfig config;
    private final ContinentalGenerator continentalGenerator;
    private final IslandGenerator islandGenerator;
    private final ContinentalTerrainGenerator terrainGenerator;

    public GeographyEngine(long worldSeed) {
        this(worldSeed, GeographyConfig.defaults());
    }

    public GeographyEngine(long worldSeed, GeographyConfig config) {
        this(worldSeed, config, ContinentalTerrainConfig.defaults());
    }

    public GeographyEngine(
            long worldSeed,
            GeographyConfig config,
            ContinentalTerrainConfig terrainConfig
    ) {
        if (config == null) {
            throw new IllegalArgumentException(
                    "GeographyConfig cannot be null"
            );
        }
        if (terrainConfig == null) {
            throw new IllegalArgumentException(
                    "ContinentalTerrainConfig cannot be null"
            );
        }

        this.seeds = new GeographySeed(worldSeed);
        this.config = config;

        this.continentalGenerator = new ContinentalGenerator(
                seeds.continentalSeed(),
                config
        );

        this.islandGenerator = new IslandGenerator(
                seeds.islandSeed(),
                seeds.oceanSeed(),
                config
        );

        this.terrainGenerator = new ContinentalTerrainGenerator(
                seeds.terrainSeed(),
                seeds.oceanSeed(),
                config,
                continentalGenerator,
                terrainConfig
        );
    }

    public long worldSeed() {
        return seeds.worldSeed();
    }

    public GeographyConfig config() {
        return config;
    }

    public GeographySeed seeds() {
        return seeds;
    }

    public double sampleContinentalness(int blockX, int blockZ) {
        double continental = continentalGenerator.sample(blockX, blockZ);
        double islands = islandGenerator.sample(blockX, blockZ);
        return Math.max(continental, islands);
    }

    public ContinentalTerrainSample sampleTerrain(int blockX, int blockZ) {
        return terrainGenerator.sample(
                blockX,
                blockZ,
                sampleContinentalness(blockX, blockZ)
        );
    }

    /** Samples freshwater ecology for a finite region using caller-provided climate. */
    public HydrologyMap sampleHydrology(HydrologyRegion region, ClimateSampler climate) {
        return HydrologyGenerator.generate(region, (x, z) -> {
            ContinentalTerrainSample terrain = sampleTerrain(x, z);
            return new HydrologyGenerator.Terrain(terrain.elevationMeters(), terrain.continentalness() >= 0);
        }, climate);
    }

    public static double kilometersToBlocks(double kilometers) {
        if (!Double.isFinite(kilometers)) {
            throw new IllegalArgumentException(
                    "Distance must be finite"
            );
        }
        return kilometers * 1000.0;
    }

    public static double blocksToKilometers(double blocks) {
        if (!Double.isFinite(blocks)) {
            throw new IllegalArgumentException(
                    "Distance must be finite"
            );
        }
        return blocks / 1000.0;
    }
}
