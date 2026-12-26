package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyEngine;

import java.util.SplittableRandom;

public final class ContinentalDiagnostics {

    private static final int SAMPLE_COUNT = 100_000;
    private static final int WORLD_RANGE = 30_000_000;

    private ContinentalDiagnostics() {
    }

    public static void main(String[] args) {
        long seedA = 123456789L;
        long seedB = 987654321L;

        GeographyEngine engineA = new GeographyEngine(seedA);
        GeographyEngine engineB = new GeographyEngine(seedB);

        SplittableRandom random = new SplittableRandom(20261112L);

        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        double mean = 0.0;
        double sumSquaredDifferences = 0.0;
        double absoluteSeedDifference = 0.0;

        long positive = 0;
        long negative = 0;
        long zero = 0;

        long[] histogram = new long[10];

        for (int i = 1; i <= SAMPLE_COUNT; i++) {
            int x = random.nextInt(-WORLD_RANGE, WORLD_RANGE + 1);
            int z = random.nextInt(-WORLD_RANGE, WORLD_RANGE + 1);

            double valueA = engineA.sampleContinentalness(x, z);
            double valueB = engineB.sampleContinentalness(x, z);

            min = Math.min(min, valueA);
            max = Math.max(max, valueA);

            double delta = valueA - mean;
            mean += delta / i;
            sumSquaredDifferences += delta * (valueA - mean);

            if (valueA > 0.0) {
                positive++;
            } else if (valueA < 0.0) {
                negative++;
            } else {
                zero++;
            }

            int bin = Math.max(
                    0,
                    Math.min(9, (int) ((valueA + 1.0) * 5.0))
            );

            histogram[bin]++;

            absoluteSeedDifference += Math.abs(valueA - valueB);
        }

        double standardDeviation = Math.sqrt(
                sumSquaredDifferences / SAMPLE_COUNT
        );

        System.out.println("=== CONTINENTAL DIAGNOSTICS ===");
        System.out.println("Seed A: " + seedA);
        System.out.println("Seed B: " + seedB);
        System.out.println("Samples: " + SAMPLE_COUNT);
        System.out.println("Coordinate range: +/- "
                + WORLD_RANGE + " blocks");

        System.out.printf("Minimum: %.6f%n", min);
        System.out.printf("Maximum: %.6f%n", max);
        System.out.printf("Mean: %.6f%n", mean);
        System.out.printf("Standard deviation: %.6f%n",
                standardDeviation);

        System.out.printf("Positive: %.2f%%%n",
                positive * 100.0 / SAMPLE_COUNT);
        System.out.printf("Negative: %.2f%%%n",
                negative * 100.0 / SAMPLE_COUNT);
        System.out.printf("Zero: %.2f%%%n",
                zero * 100.0 / SAMPLE_COUNT);

        System.out.printf("Mean absolute seed difference: %.6f%n",
                absoluteSeedDifference / SAMPLE_COUNT);

        System.out.println();
        System.out.println("=== VALUE DISTRIBUTION ===");

        for (int i = 0; i < histogram.length; i++) {
            double lower = -1.0 + i * 0.2;
            double upper = lower + 0.2;

            System.out.printf(
                    "[%+.1f, %+.1f): %d (%.2f%%)%n",
                    lower,
                    upper,
                    histogram[i],
                    histogram[i] * 100.0 / SAMPLE_COUNT
            );
        }

        double first = engineA.sampleContinentalness(123456, -654321);
        double second = engineA.sampleContinentalness(123456, -654321);

        System.out.println();
        System.out.println("=== DETERMINISM CHECK ===");
        System.out.println("Same seed, same coordinate: "
                + (Double.compare(first, second) == 0));
    }
}