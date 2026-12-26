package com.everterra.next.worldgen.geography.coastal;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.continental.ContinentalGenerator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class ContinentalCoastDistanceDiagnostics {
    private static final int GRID_SIZE = 41;
    private static final int SPACING = 150_000;
    private static final int DIRECTIONS = 512;
    private static final int STEP = 5_000;
    private static final int MAX_DISTANCE = 500_000;
    private static final int BINARY_ITERATIONS = 14;

    private static final long[] SEEDS = {
            987654321L
    };

    private ContinentalCoastDistanceDiagnostics() {}

    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);
        GeographyConfig config = GeographyConfig.defaults();

        System.out.println("========== COAST DISTANCE ACCURACY ==========");
        System.out.printf(
                "Grid: %d x %d | Spacing: %d km | Directions: %d%n",
                GRID_SIZE, GRID_SIZE, SPACING / 1000, DIRECTIONS
        );

        for (long seed : SEEDS) {
            analyze(seed, config);
        }

        System.out.println("\nCOAST DISTANCE ACCURACY: COMPLETE");
    }

    private static void analyze(long seed, GeographyConfig config) {
        ContinentalGenerator generator =
                new ContinentalGenerator(seed, config);

        ContinentalMarginGenerator margin =
                new ContinentalMarginGenerator(config, generator);

        List<Double> absoluteErrors = new ArrayList<>();
        List<Double> signedErrors = new ArrayList<>();

        int oceanCount = 0;
        int referenceFound = 0;
        int beyondSearchRange = 0;
        int outlierCount = 0;
        long totalEvaluations = 0;

        for (int z = 0; z < GRID_SIZE; z++) {
            int blockZ = (z - GRID_SIZE / 2) * SPACING;

            for (int x = 0; x < GRID_SIZE; x++) {
                int blockX = (x - GRID_SIZE / 2) * SPACING;

                double continentalness =
                        generator.sample(blockX, blockZ);

                if (continentalness >= 0.0) {
                    continue;
                }

                oceanCount++;

                ContinentalMarginGenerator.DistanceEstimate estimate =
                        margin.estimateCoastalDistanceDiagnostics(
                                blockX, blockZ
                        );
                double estimated = estimate.distanceMeters();
                totalEvaluations += estimate.iterations();

                ReferenceDistance referenceResult = findReferenceDistance(
                        generator, blockX, blockZ
                );
                double reference = referenceResult.distanceMeters();

                if (!Double.isFinite(reference)) {
                    beyondSearchRange++;
                    continue;
                }

                referenceFound++;

                double signedError = estimated - reference;

                if (Math.abs(signedError) > 25_000.0 && outlierCount < 30) {
                    System.out.printf(
                            "OUTLIER x=%d z=%d estimated=%.2f km reference=%.2f km error=%+.2f km projectedBearing=%.1f referenceBearing=%.1f target=(%.0f,%.0f)%n",
                            blockX, blockZ,
                            estimated / 1000.0,
                            reference / 1000.0,
                            signedError / 1000.0,
                            Math.toDegrees(Math.atan2(
                                    estimate.targetX() - blockX,
                                    estimate.targetZ() - blockZ
                            )),
                            referenceResult.bearingDegrees(),
                            estimate.targetX(),
                            estimate.targetZ()
                    );
                    outlierCount++;
                }
                absoluteErrors.add(Math.abs(signedError));
                signedErrors.add(signedError);
            }
        }

        Collections.sort(absoluteErrors);
        Collections.sort(signedErrors);

        System.out.printf("%n----- SEED %d -----%n", seed);
        System.out.printf(
                "Average continental noise evaluations per ocean point: %.1f%n",
                oceanCount == 0 ? 0.0 : (double) totalEvaluations / oceanCount
        );
        System.out.printf(
                "Ocean points: %d | Reference found: %d (%.1f%%)"
                        + " | Beyond search: %d%n",
                oceanCount, referenceFound,
                percent(referenceFound, oceanCount),
                beyondSearchRange
        );

        if (absoluteErrors.isEmpty()) {
            throw new IllegalStateException("No reference distances found");
        }

        System.out.printf(
                "Mean absolute error: %.2f km%n",
                mean(absoluteErrors) / 1000.0
        );
        System.out.printf(
                "Median absolute error: %.2f km%n",
                percentile(absoluteErrors, 0.50) / 1000.0
        );
        System.out.printf(
                "P90 absolute error: %.2f km%n",
                percentile(absoluteErrors, 0.90) / 1000.0
        );
        System.out.printf(
                "P95 absolute error: %.2f km%n",
                percentile(absoluteErrors, 0.95) / 1000.0
        );
        System.out.printf(
                "Maximum absolute error: %.2f km%n",
                absoluteErrors.get(absoluteErrors.size() - 1) / 1000.0
        );
        System.out.printf(
                "Mean signed error: %.2f km%n",
                mean(signedErrors) / 1000.0
        );

        System.out.printf(
                "Errors > 25 km: %.1f%% | > 50 km: %.1f%%"
                        + " | > 100 km: %.1f%%%n",
                percentGreaterThan(absoluteErrors, 25_000.0),
                percentGreaterThan(absoluteErrors, 50_000.0),
                percentGreaterThan(absoluteErrors, 100_000.0)
        );
    }

    private static ReferenceDistance findReferenceDistance(
            ContinentalGenerator generator,
            int x,
            int z
    ) {
        double nearest = Double.POSITIVE_INFINITY;
        double nearestBearing = Double.NaN;

        for (int direction = 0; direction < DIRECTIONS; direction++) {
            double angle = Math.PI * 2.0 * direction / DIRECTIONS;
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);

            int previousDistance = 0;

            for (int distance = STEP;
                 distance <= MAX_DISTANCE;
                 distance += STEP) {

                int sampleX = safeCoordinate(x, dx * distance);
                int sampleZ = safeCoordinate(z, dz * distance);

                double value = generator.sample(sampleX, sampleZ);

                if (value >= 0.0) {
                    int low = previousDistance;
                    int high = distance;

                    for (int i = 0; i < BINARY_ITERATIONS; i++) {
                        int middle = low + (high - low) / 2;

                        int middleX = safeCoordinate(x, dx * middle);
                        int middleZ = safeCoordinate(z, dz * middle);

                        if (generator.sample(middleX, middleZ) >= 0.0) {
                            high = middle;
                        } else {
                            low = middle;
                        }
                    }

                    double candidate = (low + high) * 0.5;
                    if (candidate < nearest) {
                        nearest = candidate;
                        nearestBearing = Math.toDegrees(Math.atan2(dx, dz));
                    }
                    break;
                }

                previousDistance = distance;
            }
        }

        return new ReferenceDistance(nearest, nearestBearing);
    }

    private record ReferenceDistance(
            double distanceMeters,
            double bearingDegrees
    ) {}
    private static int safeCoordinate(int origin, double offset) {
        long value = Math.round(origin + offset);
        return (int) Math.max(
                Integer.MIN_VALUE,
                Math.min(Integer.MAX_VALUE, value)
        );
    }

    private static double mean(List<Double> values) {
        double sum = 0.0;
        for (double value : values) sum += value;
        return sum / values.size();
    }

    private static double percentile(List<Double> sorted, double p) {
        int index = (int) Math.ceil(p * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(index, sorted.size() - 1)));
    }

    private static double percentGreaterThan(
            List<Double> values, double threshold
    ) {
        int count = 0;
        for (double value : values) {
            if (value > threshold) count++;
        }
        return percent(count, values.size());
    }

    private static double percent(long value, long total) {
        return total == 0 ? 0.0 : value * 100.0 / total;
    }
}