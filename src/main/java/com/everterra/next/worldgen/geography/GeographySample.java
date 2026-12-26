package com.everterra.next.worldgen.geography;

/**
 * Immutable geographic data sampled at a world coordinate.
 *
 * This class stores geographic information only.
 * It does not generate terrain, oceans, or biomes.
 */
public record GeographySample(
        int blockX,
        int blockZ,
        double continentalness,
        double oceanDepth,
        double coastalDistance,
        double shelfFactor,
        double islandFactor,
        int landmassId,
        int regionId
) {
    public GeographySample {
        requireRange("continentalness", continentalness, -1.0, 1.0);
        requireRange("oceanDepth", oceanDepth, 0.0, 1.0);
        requireNonNegative("coastalDistance", coastalDistance);
        requireRange("shelfFactor", shelfFactor, 0.0, 1.0);
        requireRange("islandFactor", islandFactor, 0.0, 1.0);

        if (landmassId < -1) {
            throw new IllegalArgumentException("landmassId must be >= -1");
        }

        if (regionId < -1) {
            throw new IllegalArgumentException("regionId must be >= -1");
        }
    }

    private static void requireRange(
            String name,
            double value,
            double min,
            double max
    ) {
        if (!Double.isFinite(value) || value < min || value > max) {
            throw new IllegalArgumentException(
                    name + " must be between " + min + " and " + max
            );
        }
    }

    private static void requireNonNegative(String name, double value) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(
                    name + " must be finite and non-negative"
            );
        }
    }
}