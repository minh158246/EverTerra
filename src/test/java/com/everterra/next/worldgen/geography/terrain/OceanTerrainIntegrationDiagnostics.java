package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.GeographySeed;
import com.everterra.next.worldgen.geography.coastal.ContinentalMarginGenerator;
import com.everterra.next.worldgen.geography.continental.ContinentalGenerator;
import com.everterra.next.worldgen.geography.ocean.OceanBasinGenerator;

import java.util.Locale;

public final class OceanTerrainIntegrationDiagnostics {

    private static final int GRID_SIZE = 81;
    private static final int SPACING = 100_000;
    private static final double MARGIN_WIDTH = 500_000.0;

    private static final long[] SEEDS = {
            123456789L, 987654321L, 20261112L
    };

    private OceanTerrainIntegrationDiagnostics() {}

    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);

        System.out.println("========== OCEAN TERRAIN INTEGRATION V2 ==========");
        System.out.println("Grid: " + GRID_SIZE + " x " + GRID_SIZE);
        System.out.println("Spacing: " + SPACING / 1000 + " km");
        System.out.println("Area: " + (GRID_SIZE - 1) * SPACING / 1000
                + " x " + (GRID_SIZE - 1) * SPACING / 1000 + " km");

        for (long seed : SEEDS) {
            analyzeSeed(seed);
        }

        checkDeterminism();
        checkSeedVariation();

        System.out.println();
        System.out.println("OCEAN TERRAIN INTEGRATION V2: PASS");
    }

    private static void analyzeSeed(long seed) {
        GeographyConfig config = GeographyConfig.defaults();
        GeographyEngine engine = new GeographyEngine(seed);
        GeographySeed seeds = engine.seeds();

        OceanBasinGenerator ocean = new OceanBasinGenerator(
                seeds.oceanSeed(), config
        );

        ContinentalGenerator continental =
                new ContinentalGenerator(seeds.continentalSeed(), config);

        ContinentalMarginGenerator margin =
                new ContinentalMarginGenerator(config, continental);

        Stats allOcean = new Stats();
        Stats deepOcean = new Stats();
        Stats shelf = new Stats();
        Stats slope = new Stats();
        Stats rise = new Stats();

        WeightedStats ridge = new WeightedStats();
        WeightedStats trench = new WeightedStats();
        WeightedStats abyssal = new WeightedStats();

        long landCount = 0;
        long oceanCount = 0;
        long marginCount = 0;
        long shorelineCount = 0;
        long invalidCount = 0;
        long belowSeaLandCount = 0;
        long integrationErrors = 0;

        for (int z = 0; z < GRID_SIZE; z++) {
            int blockZ = (z - GRID_SIZE / 2) * SPACING;

            for (int x = 0; x < GRID_SIZE; x++) {
                int blockX = (x - GRID_SIZE / 2) * SPACING;

                ContinentalTerrainSample terrain =
                        engine.sampleTerrain(blockX, blockZ);

                if (terrain.continentalness() >= 0.0) {
                    landCount++;

                    if (terrain.elevationMeters() < 0.0) {
                        belowSeaLandCount++;
                    }
                    continue;
                }

                oceanCount++;

                OceanBasinGenerator.Sample structure =
                        ocean.sample(blockX, blockZ);

                double basinDepthScale =
                        0.55 + structure.depthFactor() * 0.90;

                double abyssalFlattening =
                        structure.abyssalPlainFactor() * 0.30;

                double oceanDepthScale = basinDepthScale
                        + (1.0 - basinDepthScale) * abyssalFlattening;

                double deepOceanDepth = 2700.0 * oceanDepthScale;

                ContinentalMarginGenerator.Sample coast =
                        margin.sample(
                                blockX,
                                blockZ,
                                terrain.continentalness(),
                                deepOceanDepth
                        );

                double oceanFactor = smoothstep(
                        0.0, 0.35, -terrain.continentalness()
                );

                double expectedElevation =
                        -oceanFactor * coast.depthMeters();

                double integrationError = Math.abs(
                        terrain.elevationMeters() - expectedElevation
                );

                if (integrationError > 0.01) {
                    integrationErrors++;
                }

                double depth = -terrain.elevationMeters();

                if (!Double.isFinite(depth)
                        || depth < -0.001
                        || !Double.isFinite(coast.depthMeters())) {
                    invalidCount++;
                    continue;
                }

                allOcean.add(depth);

                double distance = coast.coastalDistanceMeters();

                if (distance < MARGIN_WIDTH) {
                    marginCount++;

                    if (distance <= 25_000.0) {
                        shorelineCount++;
                    }

                    if (distance < 200_000.0) {
                        shelf.add(coast.depthMeters());
                    } else if (distance < 400_000.0) {
                        slope.add(coast.depthMeters());
                    } else {
                        rise.add(coast.depthMeters());
                    }
                }

                if (terrain.continentalness() <= -0.35) {
                    deepOcean.add(depth);
                    ridge.add(depth, structure.ridgeFactor());
                    trench.add(depth, structure.trenchFactor());
                    abyssal.add(
                            depth, structure.abyssalPlainFactor()
                    );
                }
            }
        }

        System.out.println();
        System.out.println("----- SEED " + seed + " -----");

        System.out.printf(
                "Land: %.2f%% | Ocean: %.2f%%%n",
                percent(landCount),
                percent(oceanCount)
        );

        System.out.println("Ocean samples: " + oceanCount);
        System.out.println("Margin samples: " + marginCount);
        System.out.println("Near-shore samples (<=25 km): " + shorelineCount);

        printStats("All ocean floor", allOcean);
        printStats("Deep ocean floor", deepOcean);

        System.out.println();
        System.out.println("CONTINENTAL MARGIN ZONES");
        printZone("Shelf (0-200 km)", shelf, 80.0, 250.0);
        printZone("Slope (200-400 km)", slope, 250.0, 2200.0);
        printZone("Rise (400-500 km)", rise, 1800.0, 3000.0);

        System.out.println();
        System.out.println("OCEANIC STRUCTURES");
        printWeighted("Mid-ocean ridges", ridge);
        printWeighted("Ocean trenches", trench);
        printWeighted("Abyssal plains", abyssal);

        System.out.println();
        System.out.println("Integration mismatches: " + integrationErrors);
        System.out.println("Below-sea land samples: " + belowSeaLandCount);
        System.out.println("Invalid ocean samples: " + invalidCount);

        if (oceanCount < 1000 || deepOcean.count < 100) {
            throw new IllegalStateException(
                    "Insufficient ocean coverage for validation."
            );
        }

        if (marginCount < 100 || shorelineCount == 0) {
            throw new IllegalStateException(
                    "Insufficient continental margin coverage."
            );
        }

        if (shelf.count < 10 || slope.count < 10 || rise.count < 10) {
            throw new IllegalStateException(
                    "One or more continental margin zones are missing."
            );
        }

        if (shelf.min < 79.99 || shelf.max > 250.01) {
            throw new IllegalStateException("Shelf depth outside expected range.");
        }

        if (slope.min < 249.99 || slope.max > 2200.01) {
            throw new IllegalStateException("Slope depth outside expected range.");
        }

        if (rise.min < 1799.0 || rise.max > 3000.0) {
            throw new IllegalStateException("Continental rise depth is invalid.");
        }

        if (integrationErrors != 0 || invalidCount != 0) {
            throw new IllegalStateException(
                    "Ocean terrain integration contains invalid samples."
            );
        }

        // Dense tectonic sampling: avoid missing narrow features on the 100 km terrain grid.
        int denseSpacing = 100_000;
        int denseHalfGrid = 160;
        long denseOceanCount = 0;
        long denseLandCount = 0;
        long shallowCount = 0;
        long[] trenchAbove = new long[3];
        long[] ridgeAbove = new long[3];
        double[] trenchMax = new double[3];
        double[] ridgeMax = new double[3];
        double[] regionTrenchSum = new double[3];
        double[] regionRidgeSum = new double[3];
        long allTrenchCount = 0;
        long allRidgeCount = 0;
        double allMaxTrench = 0.0;
        double allMaxRidge = 0.0;
        double allTrenchSum = 0.0;
        double allRidgeSum = 0.0;
        long ridgeCount = 0;
        long trenchCount = 0;
        long strongRidgeCount = 0;
        long strongTrenchCount = 0;
        double ridgeSum = 0.0;
        double trenchSum = 0.0;
        double maxRidge = 0.0;
        double maxTrench = 0.0;

        for (int dz = -denseHalfGrid; dz <= denseHalfGrid; dz++) {
            for (int dx = -denseHalfGrid; dx <= denseHalfGrid; dx++) {
                int px = dx * denseSpacing;
                int pz = dz * denseSpacing;

                double continentalness = engine.sampleContinentalness(px, pz);
                OceanBasinGenerator.Sample feature = ocean.sample(px, pz);

                int region = continentalness >= 0.0 ? 0
                        : continentalness > -0.35 ? 1 : 2;

                regionTrenchSum[region] += feature.trenchFactor();
                regionRidgeSum[region] += feature.ridgeFactor();
                trenchMax[region] = Math.max(trenchMax[region], feature.trenchFactor());
                ridgeMax[region] = Math.max(ridgeMax[region], feature.ridgeFactor());

                if (feature.trenchFactor() > 0.10) trenchAbove[region]++;
                if (feature.ridgeFactor() > 0.10) ridgeAbove[region]++;

                allTrenchSum += feature.trenchFactor();
                allRidgeSum += feature.ridgeFactor();
                allMaxTrench = Math.max(allMaxTrench, feature.trenchFactor());
                allMaxRidge = Math.max(allMaxRidge, feature.ridgeFactor());

                if (feature.trenchFactor() > 0.10) allTrenchCount++;
                if (feature.ridgeFactor() > 0.10) allRidgeCount++;

                if (continentalness >= 0.0) {
                    denseLandCount++;
                    continue;
                }
                if (continentalness > -0.35) {
                    shallowCount++;
                    continue;
                }
                denseOceanCount++;

                ridgeSum += feature.ridgeFactor();
                trenchSum += feature.trenchFactor();

                maxRidge = Math.max(maxRidge, feature.ridgeFactor());
                maxTrench = Math.max(maxTrench, feature.trenchFactor());

                if (feature.ridgeFactor() > 0.10) ridgeCount++;
                if (feature.trenchFactor() > 0.10) trenchCount++;
                if (feature.ridgeFactor() > 0.25) strongRidgeCount++;
                if (feature.trenchFactor() > 0.25) strongTrenchCount++;
            }
        }

        System.out.println();
        System.out.println("FULL TECTONIC SCAN (50 km spacing)");
        System.out.println("Land points: " + denseLandCount);
        System.out.println("Ocean points: " + denseOceanCount);
        String[] regionNames = {"LAND", "SHALLOW OCEAN", "DEEP OCEAN"};
        long[] regionCounts = {denseLandCount, shallowCount, denseOceanCount};
        for (int i = 0; i < 3; i++) {
            System.out.printf(
                    "%s (%d): ridge mean=%.5f max=%.5f >0.10=%d | trench mean=%.5f max=%.5f >0.10=%d%n",
                    regionNames[i], regionCounts[i],
                    regionRidgeSum[i] / Math.max(1, regionCounts[i]),
                    ridgeMax[i], ridgeAbove[i],
                    regionTrenchSum[i] / Math.max(1, regionCounts[i]),
                    trenchMax[i], trenchAbove[i]
            );
        }
        System.out.printf(
                "All terrain ridge: mean=%.5f | max=%.5f | count>0.10=%d%n",
                allRidgeSum / (denseLandCount + denseOceanCount),
                allMaxRidge, allRidgeCount
        );
        System.out.printf(
                "All terrain trench: mean=%.5f | max=%.5f | count>0.10=%d%n",
                allTrenchSum / (denseLandCount + denseOceanCount),
                allMaxTrench, allTrenchCount
        );

        System.out.println();
        System.out.println("EXPANDED TECTONIC SCAN (100 km spacing)");
        System.out.println("Deep-ocean points: " + denseOceanCount);
        System.out.printf(
                "Ridge: mean=%.4f | max=%.4f | >0.10=%d (%.2f%%) | >0.25=%d%n",
                ridgeSum / Math.max(1, denseOceanCount),
                maxRidge,
                ridgeCount,
                100.0 * ridgeCount / Math.max(1, denseOceanCount),
                strongRidgeCount
        );
        System.out.printf(
                "Trench: mean=%.4f | max=%.4f | >0.10=%d (%.2f%%) | >0.25=%d%n",
                trenchSum / Math.max(1, denseOceanCount),
                maxTrench,
                trenchCount,
                100.0 * trenchCount / Math.max(1, denseOceanCount),
                strongTrenchCount
        );
        if (abyssal.totalWeight < 0.1) {
            throw new IllegalStateException(
                    "Insufficient abyssal plain coverage."
            );
        }

        System.out.println("Seed validation: PASS");
    }

    private static void printZone(
            String label, Stats stats, double minAllowed, double maxAllowed
    ) {
        System.out.printf(
                "%-24s count=%5d | mean=%8.2f m | range=%.2f..%.2f m%n",
                label, stats.count, stats.mean(), stats.min, stats.max
        );
    }

    private static void printStats(String label, Stats stats) {
        System.out.printf(
                "%-24s count=%5d | mean=%8.2f m | range=%.2f..%.2f m%n",
                label, stats.count, stats.mean(), stats.min, stats.max
        );
    }

    private static void printWeighted(String label, WeightedStats stats) {
        System.out.printf(
                "%-24s weighted depth=%8.2f m | total weight=%.2f%n",
                label, stats.mean(), stats.totalWeight
        );
    }

    private static void checkDeterminism() {
        GeographyEngine a = new GeographyEngine(SEEDS[0]);
        GeographyEngine b = new GeographyEngine(SEEDS[0]);

        int[][] points = {
                {0, 0},
                {1000000, 2000000},
                {-5000000, 8000000},
                {25000000, -15000000},
                {-40000000, -20000000}
        };

        for (int[] point : points) {
            if (!a.sampleTerrain(point[0], point[1])
                    .equals(b.sampleTerrain(point[0], point[1]))) {
                throw new IllegalStateException("Determinism FAILED.");
            }
        }

        System.out.println();
        System.out.println("Determinism: PASS");
    }

    private static void checkSeedVariation() {
        GeographyEngine a = new GeographyEngine(SEEDS[0]);
        GeographyEngine b = new GeographyEngine(SEEDS[1]);

        int[][] points = {
                {0, 0},
                {1000000, 2000000},
                {-5000000, 8000000},
                {25000000, -15000000},
                {-40000000, -20000000}
        };

        int differences = 0;

        for (int[] point : points) {
            double first = a.sampleTerrain(point[0], point[1])
                    .elevationMeters();
            double second = b.sampleTerrain(point[0], point[1])
                    .elevationMeters();

            if (Math.abs(first - second) > 0.001) {
                differences++;
            }
        }

        if (differences == 0) {
            throw new IllegalStateException("Seed variation FAILED.");
        }

        System.out.println(
                "Seed variation: PASS (" + differences + "/5)"
        );
    }

    private static double percent(long value) {
        return value * 100.0 / (GRID_SIZE * GRID_SIZE);
    }

    private static double smoothstep(
            double edge0, double edge1, double value
    ) {
        double t = Math.max(
                0.0, Math.min(1.0, (value - edge0) / (edge1 - edge0))
        );
        return t * t * (3.0 - 2.0 * t);
    }

    private static final class Stats {
        long count;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        double sum;

        void add(double value) {
            count++;
            min = Math.min(min, value);
            max = Math.max(max, value);
            sum += value;
        }

        double mean() {
            return count == 0 ? 0.0 : sum / count;
        }
    }

    private static final class WeightedStats {
        double weightedSum;
        double totalWeight;

        void add(double value, double weight) {
            if (weight <= 0.0) return;
            weightedSum += value * weight;
            totalWeight += weight;
        }

        double mean() {
            return totalWeight == 0.0
                    ? 0.0 : weightedSum / totalWeight;
        }
    }
}