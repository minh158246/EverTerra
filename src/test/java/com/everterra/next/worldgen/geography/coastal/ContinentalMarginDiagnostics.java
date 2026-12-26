package com.everterra.next.worldgen.geography.coastal;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.continental.ContinentalGenerator;
import com.everterra.next.worldgen.geography.terrain.ContinentalTerrainSample;

import java.util.Locale;

public final class ContinentalMarginDiagnostics {

    private static final int GRID_SIZE = 121;
    private static final int SPACING = 50_000;
    private static final double DEEP_DEPTH = 2700.0;

    private static final long[] SEEDS = {
            123456789L, 987654321L, 20261112L
    };

    private ContinentalMarginDiagnostics() {}

    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);

        GeographyConfig config = GeographyConfig.defaults();

        System.out.println("========== CONTINENTAL MARGIN DIAGNOSTICS ==========");
        System.out.printf(
                "Grid: %d x %d | Spacing: %d km | Area: %d x %d km%n",
                GRID_SIZE, GRID_SIZE, SPACING / 1000,
                (GRID_SIZE - 1) * SPACING / 1000,
                (GRID_SIZE - 1) * SPACING / 1000
        );

        for (long seed : SEEDS) {
            analyzeSeed(seed, config);
        }

        checkDeterminism(config);
        checkSeedVariation(config);
        checkTerrainIntegration();

        System.out.println();
        System.out.println("CONTINENTAL MARGIN VALIDATION: PASS");
    }

    private static void analyzeSeed(long seed, GeographyConfig config) {
        ContinentalGenerator continental =
                new ContinentalGenerator(seed, config);

        ContinentalMarginGenerator margin =
                new ContinentalMarginGenerator(config, continental);

        long oceanCount = 0;
        long marginCount = 0;
        long invalidCount = 0;

        Stats[] bands = {
                new Stats(), new Stats(), new Stats(), new Stats()
        };

        Stats distanceDepth = new Stats();

        double minDistance = Double.POSITIVE_INFINITY;
        double maxDistance = 0.0;

        for (int z = 0; z < GRID_SIZE; z++) {
            int blockZ = (z - GRID_SIZE / 2) * SPACING;

            for (int x = 0; x < GRID_SIZE; x++) {
                int blockX = (x - GRID_SIZE / 2) * SPACING;

                double continentalness =
                        continental.sample(blockX, blockZ);

                if (continentalness >= 0.0) {
                    continue;
                }

                oceanCount++;

                ContinentalMarginGenerator.Sample sample =
                        margin.sample(
                                blockX, blockZ,
                                continentalness, DEEP_DEPTH
                        );

                double distance = sample.coastalDistanceMeters();
                double depth = sample.depthMeters();

                if (!Double.isFinite(distance)
                        || !Double.isFinite(depth)
                        || distance < 0.0
                        || depth < 0.0
                        || depth > DEEP_DEPTH + 0.001) {
                    invalidCount++;
                    continue;
                }

                minDistance = Math.min(minDistance, distance);
                maxDistance = Math.max(maxDistance, distance);

                if (distance < 500_000.0) {
                    marginCount++;
                    distanceDepth.add(distance, depth);

                    if (distance < 50_000.0) {
                        bands[0].add(distance, depth);
                    } else if (distance < 200_000.0) {
                        bands[1].add(distance, depth);
                    } else if (distance < 400_000.0) {
                        bands[2].add(distance, depth);
                    } else {
                        bands[3].add(distance, depth);
                    }
                }
            }
        }

        System.out.printf("%n----- SEED %d -----%n", seed);
        System.out.printf(
                "Ocean samples: %d | Margin samples: %d (%.2f%%)%n",
                oceanCount, marginCount,
                percent(marginCount, oceanCount)
        );

        System.out.printf(
                "Estimated distance range: %.1f .. %.1f km%n",
                minDistance / 1000.0, maxDistance / 1000.0
        );

        printBand("0-50 km", bands[0]);
        printBand("50-200 km", bands[1]);
        printBand("200-400 km", bands[2]);
        printBand("400-500 km", bands[3]);

        System.out.printf(
                "Distance-depth correlation: %.4f%n",
                distanceDepth.correlation()
        );

        System.out.println("Invalid samples: " + invalidCount);

        if (invalidCount > 0 || marginCount == 0) {
            throw new IllegalStateException(
                    "Continental margin validation failed for seed " + seed
            );
        }
    }

    private static void printBand(String label, Stats stats) {
        System.out.printf(
                "  %-12s | samples %5d | mean distance %7.1f km"
                        + " | mean depth %7.1f m | range %.1f..%.1f m%n",
                label,
                stats.count,
                stats.meanX() / 1000.0,
                stats.meanY(),
                stats.minY,
                stats.maxY
        );
    }

    private static void checkDeterminism(GeographyConfig config) {
        ContinentalGenerator continental =
                new ContinentalGenerator(123456789L, config);

        ContinentalMarginGenerator first =
                new ContinentalMarginGenerator(config, continental);

        ContinentalMarginGenerator second =
                new ContinentalMarginGenerator(
                        config,
                        new ContinentalGenerator(123456789L, config)
                );

        int[][] points = {
                {0, 0},
                {100000, 200000},
                {-500000, 800000},
                {2500000, -1500000},
                {-4000000, -2000000}
        };

        for (int[] point : points) {
            double value = continental.sample(point[0], point[1]);

            var a = first.sample(
                    point[0], point[1], value, DEEP_DEPTH
            );
            var b = second.sample(
                    point[0], point[1], value, DEEP_DEPTH
            );

            if (!a.equals(b)) {
                throw new IllegalStateException(
                        "Margin determinism FAILED"
                );
            }
        }

        System.out.println("Determinism: PASS");
    }

    private static void checkSeedVariation(GeographyConfig config) {
        ContinentalGenerator first =
                new ContinentalGenerator(123456789L, config);
        ContinentalGenerator second =
                new ContinentalGenerator(987654321L, config);

        ContinentalMarginGenerator marginA =
                new ContinentalMarginGenerator(config, first);
        ContinentalMarginGenerator marginB =
                new ContinentalMarginGenerator(config, second);

        int[][] points = {
                {0, 0},
                {100000, 200000},
                {-500000, 800000},
                {2500000, -1500000},
                {-4000000, -2000000}
        };

        int differences = 0;

        for (int[] point : points) {
            double ca = first.sample(point[0], point[1]);
            double cb = second.sample(point[0], point[1]);

            var a = marginA.sample(
                    point[0], point[1], ca, DEEP_DEPTH
            );
            var b = marginB.sample(
                    point[0], point[1], cb, DEEP_DEPTH
            );

            if (Math.abs(a.depthMeters() - b.depthMeters()) > 0.001
                    || Math.abs(a.coastalDistanceMeters()
                    - b.coastalDistanceMeters()) > 0.001) {
                differences++;
            }
        }

        if (differences == 0) {
            throw new IllegalStateException(
                    "Margin seed variation FAILED"
            );
        }

        System.out.printf(
                "Seed variation: PASS (%d/5 points differ)%n",
                differences
        );
    }

    private static void checkTerrainIntegration() {
        GeographyEngine engine = new GeographyEngine(123456789L);

        int[][] points = {
                {0, 0},
                {100000, 200000},
                {-500000, 800000},
                {2500000, -1500000},
                {-4000000, -2000000}
        };

        for (int[] point : points) {
            ContinentalTerrainSample sample =
                    engine.sampleTerrain(point[0], point[1]);

            if (!Double.isFinite(sample.elevationMeters())) {
                throw new IllegalStateException(
                        "Terrain integration produced invalid elevation"
                );
            }
        }

        System.out.println("Terrain integration: PASS");
    }

    private static double percent(long value, long total) {
        return total == 0 ? 0.0 : value * 100.0 / total;
    }

    private static final class Stats {
        long count;
        double sumX;
        double sumY;
        double minY = Double.POSITIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double sumXX;
        double sumYY;
        double sumXY;

        void add(double x, double y) {
            count++;
            sumX += x;
            sumY += y;
            sumXX += x * x;
            sumYY += y * y;
            sumXY += x * y;
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }

        double meanX() {
            return count == 0 ? 0.0 : sumX / count;
        }

        double meanY() {
            return count == 0 ? 0.0 : sumY / count;
        }

        double correlation() {
            if (count < 2) return 0.0;

            double n = count;
            double covariance = n * sumXY - sumX * sumY;
            double vx = n * sumXX - sumX * sumX;
            double vy = n * sumYY - sumY * sumY;

            if (vx <= 0.0 || vy <= 0.0) return 0.0;

            return covariance / Math.sqrt(vx * vy);
        }
    }
}