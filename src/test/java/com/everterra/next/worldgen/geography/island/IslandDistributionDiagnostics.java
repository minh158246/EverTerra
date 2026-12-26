package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.continental.ContinentalGenerator;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import com.everterra.next.worldgen.geography.terrain.ContinentalTerrainSample;

public final class IslandDistributionDiagnostics {

    private static final int SIZE = 401;
    private static final int STEP = 10_000;
    private static final int HALF = SIZE / 2;

    private static final long[] SEEDS = {
            123456789L, 987654321L, 20261112L
    };

    private static final int[][] REGIONS = {
            {0, 0},
            {20_000_000, 15_000_000},
            {-20_000_000, 10_000_000}
    };

    private IslandDistributionDiagnostics() {
    }

    public static void main(String[] args) {
        System.out.println("=== ISLAND TECTONIC CORRELATION SURVEY ===");
        System.out.printf(
                "Grid: %d x %d | Resolution: %d km%n",
                SIZE, SIZE, STEP / 1000
        );

        for (long seed : SEEDS) {
            for (int region = 0; region < REGIONS.length; region++) {
                survey(seed, region);
            }
        }

        System.out.println("----------------------------------------");
        System.out.println("TECTONIC CORRELATION SURVEY COMPLETE");
    }

    private static void survey(long seed, int region) {
        GeographyConfig config = GeographyConfig.defaults();
        GeographyEngine engine = new GeographyEngine(seed, config);

        ContinentalGenerator base = new ContinentalGenerator(
                engine.seeds().continentalSeed(), config
        );

        TectonicPlateGenerator tectonics = new TectonicPlateGenerator(
                engine.seeds().oceanSeed() ^ 0x6A09E667F3BCC909L,
                config.oceanBasinSizeKm() * 1000.0 * 0.62
        );

        int originX = REGIONS[region][0];
        int originZ = REGIONS[region][1];

        boolean[] addedLand = new boolean[SIZE * SIZE];
        int addedCount = 0;
        int baseOceanCount = 0;
        int finalLandCount = 0;

        Accumulator islandTectonics = new Accumulator();
        Accumulator oceanTectonics = new Accumulator();

        for (int z = 0; z < SIZE; z++) {
            int blockZ = originZ + (z - HALF) * STEP;

            for (int x = 0; x < SIZE; x++) {
                int blockX = originX + (x - HALF) * STEP;
                int index = z * SIZE + x;

                double original = base.sample(blockX, blockZ);
                double combined = engine.sampleContinentalness(
                        blockX, blockZ
                );

                if (original < 0.0) {
                    baseOceanCount++;

                    TectonicPlateGenerator.Sample sample =
                            tectonics.sample(blockX, blockZ);

                    oceanTectonics.add(sample);
                }

                if (combined >= 0.0) {
                    finalLandCount++;
                }

                if (original < 0.0 && combined >= 0.0) {
                    addedLand[index] = true;
                    addedCount++;

                    TectonicPlateGenerator.Sample sample =
                            tectonics.sample(blockX, blockZ);

                    islandTectonics.add(sample);
                }
            }
        }

        int[] componentStats = components(addedLand);

        int terrainChecks = 0;
        int terrainMismatches = 0;
        int terrainBelowSea = 0;

        for (int z = 0; z < SIZE; z += 4) {
            for (int x = 0; x < SIZE; x += 4) {
                int index = z * SIZE + x;
                if (!addedLand[index]) {
                    continue;
                }

                int blockX = originX + (x - HALF) * STEP;
                int blockZ = originZ + (z - HALF) * STEP;

                double expected = engine.sampleContinentalness(
                        blockX, blockZ
                );

                ContinentalTerrainSample terrain =
                        engine.sampleTerrain(blockX, blockZ);

                terrainChecks++;

                if (Math.abs(
                        terrain.continentalness() - expected
                ) > 1.0E-9) {
                    terrainMismatches++;
                }

                if (terrain.elevationMeters() < 0.0) {
                    terrainBelowSea++;

                    System.out.printf(
                            "  BELOW-SEA ISLAND: X=%d Z=%d | Continentalness=%.5f | Elevation=%.2fm | LandFactor=%.5f | Uplift=%.2fm | Mountain=%.5f | Plateau=%.5f | Basin=%.5f%n",
                            blockX,
                            blockZ,
                            terrain.continentalness(),
                            terrain.elevationMeters(),
                            terrain.landFactor(),
                            terrain.regionalUpliftMeters(),
                            terrain.mountainFactor(),
                            terrain.plateauFactor(),
                            terrain.basinFactor()
                    );
                }
            }
        }

        double total = (double) SIZE * SIZE;

        System.out.println();
        System.out.printf(
                "Seed %d | Region %d | Origin (%d, %d)%n",
                seed, region, originX, originZ
        );
        System.out.printf(
                "Base ocean: %.2f%% | Final land: %.2f%%%n",
                baseOceanCount * 100.0 / total,
                finalLandCount * 100.0 / total
        );
        System.out.printf(
                "New island land: %d cells (%.3f%%)%n",
                addedCount, addedCount * 100.0 / total
        );
        System.out.printf(
                "Island components: %d | Largest: %d | Singletons: %d%n",
                componentStats[0], componentStats[1], componentStats[2]
        );

        System.out.println("Tectonic correlation:");
        System.out.printf(
                "  Island cells | Ridge: %.4f | Trench: %.4f | Boundary: %.4f%n",
                islandTectonics.meanRidge(),
                islandTectonics.meanTrench(),
                islandTectonics.meanBoundary()
        );
        System.out.printf(
                "  Ocean cells  | Ridge: %.4f | Trench: %.4f | Boundary: %.4f%n",
                oceanTectonics.meanRidge(),
                oceanTectonics.meanTrench(),
                oceanTectonics.meanBoundary()
        );
        System.out.printf(
                "  Island high ridge: %.2f%% | high trench: %.2f%%"
                        + " | near boundary: %.2f%%%n",
                islandTectonics.highRidgePercent(),
                islandTectonics.highTrenchPercent(),
                islandTectonics.nearBoundaryPercent()
        );
        System.out.printf(
                "  Ocean high ridge: %.2f%% | high trench: %.2f%%"
                        + " | near boundary: %.2f%%%n",
                oceanTectonics.highRidgePercent(),
                oceanTectonics.highTrenchPercent(),
                oceanTectonics.nearBoundaryPercent()
        );

        System.out.printf(
                "Terrain checks: %d | Mismatches: %d | Below-sea: %d%n",
                terrainChecks, terrainMismatches, terrainBelowSea
        );
    }

    private static int[] components(boolean[] land) {
        boolean[] visited = new boolean[land.length];
        int[] queue = new int[land.length];

        int count = 0;
        int largest = 0;
        int singletons = 0;

        for (int start = 0; start < land.length; start++) {
            if (!land[start] || visited[start]) {
                continue;
            }

            count++;
            int head = 0;
            int tail = 0;
            queue[tail++] = start;
            visited[start] = true;

            while (head < tail) {
                int index = queue[head++];
                int x = index % SIZE;
                int z = index / SIZE;

                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) {
                            continue;
                        }

                        int nx = x + dx;
                        int nz = z + dz;

                        if (nx < 0 || nx >= SIZE
                                || nz < 0 || nz >= SIZE) {
                            continue;
                        }

                        int next = nz * SIZE + nx;

                        if (land[next] && !visited[next]) {
                            visited[next] = true;
                            queue[tail++] = next;
                        }
                    }
                }
            }

            largest = Math.max(largest, tail);

            if (tail == 1) {
                singletons++;
            }
        }

        return new int[]{count, largest, singletons};
    }

    private static final class Accumulator {
        private long count;
        private double ridge;
        private double trench;
        private double boundary;
        private long highRidge;
        private long highTrench;
        private long nearBoundary;

        void add(TectonicPlateGenerator.Sample sample) {
            count++;
            ridge += sample.ridgeFactor();
            trench += sample.trenchFactor();
            boundary += sample.boundaryFactor();

            if (sample.ridgeFactor() >= 0.25) {
                highRidge++;
            }

            if (sample.trenchFactor() >= 0.25) {
                highTrench++;
            }

            if (sample.boundaryFactor() >= 0.50) {
                nearBoundary++;
            }
        }

        double meanRidge() {
            return count == 0 ? 0.0 : ridge / count;
        }

        double meanTrench() {
            return count == 0 ? 0.0 : trench / count;
        }

        double meanBoundary() {
            return count == 0 ? 0.0 : boundary / count;
        }

        double highRidgePercent() {
            return count == 0 ? 0.0 : highRidge * 100.0 / count;
        }

        double highTrenchPercent() {
            return count == 0 ? 0.0 : highTrench * 100.0 / count;
        }

        double nearBoundaryPercent() {
            return count == 0 ? 0.0 : nearBoundary * 100.0 / count;
        }
    }
}