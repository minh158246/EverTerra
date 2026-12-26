package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyConfig;

import java.util.Arrays;

public final class ContinentalWarpMultiRegionDiagnostics {

    private static final int WIDTH = 121;
    private static final int HEIGHT = 121;
    private static final int GRID_STEP = 150_000;
    private static final int DIFFERENCE_STEP = 1_000;

    private static final double[] STRENGTHS = {0.7, 0.65, 0.6};

    private static final int[][] REGIONS = {
        {0, 0},
        {100_000_000, 80_000_000},
        {-100_000_000, 70_000_000},
        {150_000_000, -120_000_000},
        {-180_000_000, -150_000_000}
};

    private static final long[] KNOWN_SEEDS = {
            123456789L,
            987654321L,
            20261112L,
            42L,
            777L
    };

    private static final int SEED_COUNT = 30;
    private static final int POINTS_PER_SEED =
            REGIONS.length * WIDTH * HEIGHT;

    private static final int TOTAL_POINTS =
            SEED_COUNT * POINTS_PER_SEED;

    public static void main(String[] args) {

        double[][] allResults = new double[STRENGTHS.length][TOTAL_POINTS];

        System.out.println("=== MULTI-SEED / MULTI-REGION JACOBIAN DIAGNOSTICS ===");
        System.out.println("Seeds: " + SEED_COUNT);
        System.out.println("Regions per seed: " + REGIONS.length);
        System.out.println("Grid per region: " + WIDTH + " x " + HEIGHT);
        System.out.println("Grid spacing: " + GRID_STEP + " blocks");
        System.out.println("Finite difference: " + DIFFERENCE_STEP + " blocks");
        System.out.println("Points per strength: " + TOTAL_POINTS);
        System.out.println();

        for (int seedIndex = 0; seedIndex < SEED_COUNT; seedIndex++) {

            long seed = getSeed(seedIndex);

            ContinentalGenerator generator = new ContinentalGenerator(
                    seed,
                    GeographyConfig.defaults()
            );

            for (int strengthIndex = 0;
                 strengthIndex < STRENGTHS.length;
                 strengthIndex++) {

                double strength = STRENGTHS[strengthIndex];

                double[] seedResults = new double[POINTS_PER_SEED];
                int resultIndex = 0;

                for (int[] region : REGIONS) {

                    int centerX = region[0];
                    int centerZ = region[1];

                    for (int row = 0; row < HEIGHT; row++) {

                        int z = centerZ +
                                (row - HEIGHT / 2) * GRID_STEP;

                        for (int column = 0; column < WIDTH; column++) {

                            int x = centerX +
                                    (column - WIDTH / 2) * GRID_STEP;

                            double determinant = calculateDeterminant(
                                    generator,
                                    x,
                                    z,
                                    strength
                            );

                            seedResults[resultIndex++] = determinant;
                        }
                    }
                }

                int offset = seedIndex * POINTS_PER_SEED;

                System.arraycopy(
                        seedResults,
                        0,
                        allResults[strengthIndex],
                        offset,
                        POINTS_PER_SEED
                );

                printSeedSummary(seed, strength, seedResults);
            }
        }

        System.out.println();
        System.out.println("=== AGGREGATE RESULTS ===");

        for (int i = 0; i < STRENGTHS.length; i++) {
            printAggregate(STRENGTHS[i], allResults[i]);
        }

        System.out.println();
        System.out.println("DIAGNOSTICS COMPLETE");
    }

    private static long getSeed(int index) {

        if (index < KNOWN_SEEDS.length) {
            return KNOWN_SEEDS[index];
        }

        long value = 0x6A09E667F3BCC909L
                + (long) index * 0x9E3779B97F4A7C15L;

        return mix64(value);
    }

    private static double calculateDeterminant(
            ContinentalGenerator generator,
            int x,
            int z,
            double strength
    ) {

        var left = generator.sampleDiagnostics(
                x - DIFFERENCE_STEP, z, strength
        );

        var right = generator.sampleDiagnostics(
                x + DIFFERENCE_STEP, z, strength
        );

        var north = generator.sampleDiagnostics(
                x, z - DIFFERENCE_STEP, strength
        );

        var south = generator.sampleDiagnostics(
                x, z + DIFFERENCE_STEP, strength
        );

        double denominator = 2.0 * DIFFERENCE_STEP;

        double dWxDx = (
                right.warpXBlocks() - left.warpXBlocks()
        ) / denominator;

        double dWzDx = (
                right.warpZBlocks() - left.warpZBlocks()
        ) / denominator;

        double dWxDz = (
                south.warpXBlocks() - north.warpXBlocks()
        ) / denominator;

        double dWzDz = (
                south.warpZBlocks() - north.warpZBlocks()
        ) / denominator;

        return (1.0 + dWxDx) * (1.0 + dWzDz)
                - dWxDz * dWzDx;
    }

    private static void printSeedSummary(
            long seed,
            double strength,
            double[] values
    ) {

        double min = Double.POSITIVE_INFINITY;
        int negative = 0;
        int below01 = 0;
        int below025 = 0;

        for (double value : values) {
            min = Math.min(min, value);

            if (value < 0.0) negative++;
            if (value < 0.1) below01++;
            if (value < 0.25) below025++;
        }

        System.out.printf(
                "seed=%d | warp=%.2f | min=%.6f | negative=%.4f%% | <0.1=%.4f%% | <0.25=%.4f%%%n",
                seed,
                strength,
                min,
                percentage(negative, values.length),
                percentage(below01, values.length),
                percentage(below025, values.length)
        );
    }

    private static void printAggregate(
            double strength,
            double[] values
    ) {

        double[] sorted = values.clone();
        Arrays.sort(sorted);

        int negative = 0;
        int below01 = 0;
        int below025 = 0;

        for (double value : values) {
            if (value < 0.0) negative++;
            if (value < 0.1) below01++;
            if (value < 0.25) below025++;
        }

        System.out.printf("%nWarp strength: %.2f%n", strength);
        System.out.printf("Samples: %d%n", values.length);
        System.out.printf("Minimum: %.8f%n", sorted[0]);
        System.out.printf("P0.1: %.8f%n", percentile(sorted, 0.001));
        System.out.printf("P1: %.8f%n", percentile(sorted, 0.01));
        System.out.printf("P5: %.8f%n", percentile(sorted, 0.05));
        System.out.printf("Median: %.8f%n", percentile(sorted, 0.50));
        System.out.printf("P95: %.8f%n", percentile(sorted, 0.95));
        System.out.printf("Maximum: %.8f%n", sorted[sorted.length - 1]);
        System.out.printf("Negative: %.5f%%%n", percentage(negative, values.length));
        System.out.printf("Below 0.1: %.5f%%%n", percentage(below01, values.length));
        System.out.printf("Below 0.25: %.5f%%%n", percentage(below025, values.length));
    }

    private static double percentile(double[] sorted, double p) {

        double index = p * (sorted.length - 1);
        int lower = (int) Math.floor(index);
        int upper = (int) Math.ceil(index);

        if (lower == upper) {
            return sorted[lower];
        }

        double fraction = index - lower;

        return sorted[lower] * (1.0 - fraction)
                + sorted[upper] * fraction;
    }

    private static double percentage(int count, int total) {
        return 100.0 * count / total;
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}