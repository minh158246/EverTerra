package com.everterra.next.worldgen.geography.coastal;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.continental.ContinentalGenerator;

/**
 * Models the bathymetric transition between continental land
 * and the deep ocean.
 *
 * Distances are estimated from the local gradient of the continuous
 * continentalness field. All distances and depths are in meters.
 */
public final class ContinentalMarginGenerator {

    private static final double SIMPLEX_GRADIENT_BOUND = 17.0;

    private static final double SHORE_DEPTH_METERS = 80.0;
    private static final double SHELF_EDGE_DEPTH_METERS = 250.0;
    private static final double SLOPE_BASE_DEPTH_METERS = 2200.0;

    private final ContinentalGenerator continentalGenerator;
    private final double shelfWidthMeters;
    private final double marginWidthMeters;

    public ContinentalMarginGenerator(
            GeographyConfig config,
            ContinentalGenerator continentalGenerator
    ) {
        if (config == null) {
            throw new IllegalArgumentException(
                    "GeographyConfig cannot be null"
            );
        }
        if (continentalGenerator == null) {
            throw new IllegalArgumentException(
                    "ContinentalGenerator cannot be null"
            );
        }

        this.continentalGenerator = continentalGenerator;
        this.marginWidthMeters =
                config.continentalMarginWidthKm() * 1000.0;

        this.shelfWidthMeters = Math.min(
                config.shelfWidthKm() * 1000.0,
                marginWidthMeters * 0.70
        );

    }

    public Sample sample(
            int blockX,
            int blockZ,
            double continentalness,
            double deepOceanDepthMeters
    ) {
        if (!Double.isFinite(continentalness)
                || continentalness < -1.0
                || continentalness > 1.0) {
            throw new IllegalArgumentException(
                    "continentalness must be between -1 and 1"
            );
        }

        if (!Double.isFinite(deepOceanDepthMeters)
                || deepOceanDepthMeters < 0.0) {
            throw new IllegalArgumentException(
                    "deepOceanDepthMeters must be finite and non-negative"
            );
        }

        if (continentalness >= 0.0) {
            return new Sample(
                    blockX, blockZ, 0.0,
                    0.0, 0.0, 0.0,
                    deepOceanDepthMeters
            );
        }

        // A conservative Lipschitz bound proves that no coastline
        // can occur within the continental margin radius.

        double distance = estimateCoastalDistanceDiagnostics(
                blockX, blockZ
        ).distanceMeters();

        double shelfEnd = shelfWidthMeters;
        double slopeEnd = marginWidthMeters * 0.80;
        double marginEnd = marginWidthMeters;

        double shelfFactor = 1.0 - smoothstep(
                0.0, shelfEnd, distance
        );

        double slopeFactor = smoothstep(
                shelfEnd * 0.85,
                shelfEnd,
                distance
        ) * (1.0 - smoothstep(
                slopeEnd, marginEnd, distance
        ));

        double riseFactor = smoothstep(
                slopeEnd, marginEnd, distance
        );

        double profileDepth;

        if (distance <= shelfEnd) {
            double progress = smoothstep(
                    0.0, shelfEnd, distance
            );

            profileDepth = lerp(
                    SHORE_DEPTH_METERS,
                    SHELF_EDGE_DEPTH_METERS,
                    progress
            );
        } else if (distance <= slopeEnd) {
            double progress = smoothstep(
                    shelfEnd, slopeEnd, distance
            );

            profileDepth = lerp(
                    SHELF_EDGE_DEPTH_METERS,
                    SLOPE_BASE_DEPTH_METERS,
                    progress
            );
        } else if (distance < marginEnd) {
            double progress = smoothstep(
                    slopeEnd, marginEnd, distance
            );

            profileDepth = lerp(
                    SLOPE_BASE_DEPTH_METERS,
                    deepOceanDepthMeters,
                    progress
            );
        } else {
            profileDepth = deepOceanDepthMeters;
        }

        return new Sample(
                blockX,
                blockZ,
                distance,
                shelfFactor,
                clamp01(slopeFactor),
                clamp01(riseFactor),
                profileDepth
        );
    }

    /**
     * Searches radial directions while pruning distances that cannot
     * improve the nearest boundary already found.
     */
    DistanceEstimate estimateCoastalDistanceDiagnostics(
            int blockX,
            int blockZ
    ) {
        final int directions = 32;
        final double radialStep = 25_000.0;
        final int binaryIterations = 16;

        double nearestDistance = Double.POSITIVE_INFINITY;
        double nearestX = blockX;
        double nearestZ = blockZ;
        double nearestResidual = Double.POSITIVE_INFINITY;
        int evaluations = 0;

        // Stage 1: coarse screening for nearby continental land.
        boolean possibleCoast = false;
        final int coarseDirections = 16;
        final double coarseStep = 50_000.0;

        for (int direction = 0;
             direction < coarseDirections && !possibleCoast;
             direction++) {

            double angle = Math.PI * 2.0 * direction / coarseDirections;
            double directionX = Math.sin(angle);
            double directionZ = Math.cos(angle);

            for (double distance = coarseStep;
                 distance <= marginWidthMeters;
                 distance += coarseStep) {

                int sampleX = safeCoordinate(
                        blockX + directionX * distance
                );
                int sampleZ = safeCoordinate(
                        blockZ + directionZ * distance
                );

                evaluations++;

                if (continentalGenerator.sample(sampleX, sampleZ) >= 0.0) {
                    possibleCoast = true;
                    break;
                }
            }
        }

        if (!possibleCoast) {
            return new DistanceEstimate(
                    marginWidthMeters,
                    false,
                    evaluations,
                    1.0,
                    "COARSE_REJECT",
                    blockX,
                    blockZ
            );
        }

        // Stage 2: retain the original high-accuracy radial search.
        for (int direction = 0; direction < directions; direction++) {
            double angle = (Math.PI * 2.0 * direction) / directions;
            double directionX = Math.sin(angle);
            double directionZ = Math.cos(angle);

            double previousDistance = 0.0;

            for (double distance = radialStep;
                 distance <= marginWidthMeters + radialStep * 0.5;
                 distance += radialStep) {

                double currentDistance = Math.min(
                        distance, marginWidthMeters
                );

                // A farther crossing cannot improve the current result.
                if (Double.isFinite(nearestDistance)) {
                    currentDistance = Math.min(
                            currentDistance, nearestDistance
                    );
                }

                int sampleX = safeCoordinate(
                        blockX + directionX * currentDistance
                );
                int sampleZ = safeCoordinate(
                        blockZ + directionZ * currentDistance
                );

                double value = continentalGenerator.sample(sampleX, sampleZ);
                evaluations++;

                if (value >= 0.0) {
                    double low = previousDistance;
                    double high = currentDistance;

                    for (int iteration = 0;
                         iteration < binaryIterations;
                         iteration++) {

                        double middle = (low + high) * 0.5;

                        int middleX = safeCoordinate(
                                blockX + directionX * middle
                        );
                        int middleZ = safeCoordinate(
                                blockZ + directionZ * middle
                        );

                        double middleValue = continentalGenerator.sample(
                                middleX, middleZ
                        );
                        evaluations++;

                        if (middleValue >= 0.0) {
                            high = middle;
                        } else {
                            low = middle;
                        }
                    }

                    double crossingDistance = (low + high) * 0.5;

                    if (crossingDistance < nearestDistance) {
                        nearestDistance = crossingDistance;
                        nearestX = blockX + directionX * crossingDistance;
                        nearestZ = blockZ + directionZ * crossingDistance;

                        nearestResidual = Math.abs(
                                continentalGenerator.sample(
                                        safeCoordinate(nearestX),
                                        safeCoordinate(nearestZ)
                                )
                        );
                        evaluations++;
                    }

                    break;
                }

                previousDistance = currentDistance;

                if (currentDistance >= marginWidthMeters
                        || (Double.isFinite(nearestDistance)
                        && currentDistance >= nearestDistance)) {
                    break;
                }
            }
        }

        if (!Double.isFinite(nearestDistance)) {
            return new DistanceEstimate(
                    marginWidthMeters,
                    false,
                    evaluations,
                    1.0,
                    "NO_BOUNDARY",
                    blockX,
                    blockZ
            );
        }

        return new DistanceEstimate(
                clampDistance(nearestDistance),
                true,
                evaluations,
                nearestResidual,
                "PRUNED_RADIAL_SEARCH",
                nearestX,
                nearestZ
        );
    }
    record DistanceEstimate(
            double distanceMeters,
            boolean converged,
            int iterations,
            double residual,
            String stopReason,
            double targetX,
            double targetZ
    ) {}

    private double clampDistance(double distance) {
        return Math.max(0.0, Math.min(marginWidthMeters, distance));
    }

    private static int safeCoordinate(double value) {
        long rounded = Math.round(value);
        return (int) Math.max(
                Integer.MIN_VALUE,
                Math.min(Integer.MAX_VALUE, rounded)
        );
    }

    private static int safeAdd(int value, int offset) {
        long result = (long) value + offset;

        return (int) Math.max(
                Integer.MIN_VALUE,
                Math.min(Integer.MAX_VALUE, result)
        );
    }

    private static double smoothstep(
            double edge0,
            double edge1,
            double value
    ) {
        if (edge1 <= edge0) {
            return value >= edge1 ? 1.0 : 0.0;
        }

        double t = clamp01(
                (value - edge0) / (edge1 - edge0)
        );

        return t * t * (3.0 - 2.0 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    public record Sample(
            int blockX,
            int blockZ,
            double coastalDistanceMeters,
            double shelfFactor,
            double slopeFactor,
            double riseFactor,
            double depthMeters
    ) {
        public Sample {
            if (!Double.isFinite(coastalDistanceMeters)
                    || coastalDistanceMeters < 0.0) {
                throw new IllegalArgumentException(
                        "coastalDistanceMeters must be non-negative"
                );
            }

            requireFactor("shelfFactor", shelfFactor);
            requireFactor("slopeFactor", slopeFactor);
            requireFactor("riseFactor", riseFactor);

            if (!Double.isFinite(depthMeters) || depthMeters < 0.0) {
                throw new IllegalArgumentException(
                        "depthMeters must be finite and non-negative"
                );
            }
        }

        private static void requireFactor(
                String name,
                double value
        ) {
            if (!Double.isFinite(value)
                    || value < 0.0
                    || value > 1.0) {
                throw new IllegalArgumentException(
                        name + " must be between 0 and 1"
                );
            }
        }
    }
}