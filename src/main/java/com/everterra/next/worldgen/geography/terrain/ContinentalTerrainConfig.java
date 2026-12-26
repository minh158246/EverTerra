package com.everterra.next.worldgen.geography.terrain;

/**
 * Configuration for large-scale continental relief.
 * Elevation values are measured in meters (1 block = 1 meter).
 */
public record ContinentalTerrainConfig(
        double baseLandElevationMeters,
        double referenceOceanDepthMeters,
        double regionalUpliftMeters,
        double mountainHeightMeters,
        double hillHeightMeters,
        double plateauHeightMeters,
        double basinDepthMeters,
        double detailAmplitudeMeters
) {
    public static ContinentalTerrainConfig defaults() {
        return new ContinentalTerrainConfig(
                650.0,
                2700.0,
                450.0,
                2800.0,
                420.0,
                750.0,
                650.0,
                28.0
        );
    }

    /**
     * Compatibility constructor for code using the previous configuration.
     */
    public ContinentalTerrainConfig(
            double baseLandElevationMeters,
            double referenceOceanDepthMeters,
            double regionalUpliftMeters,
            double mountainHeightMeters,
            double plateauHeightMeters,
            double basinDepthMeters,
            double detailAmplitudeMeters
    ) {
        this(
                baseLandElevationMeters,
                referenceOceanDepthMeters,
                regionalUpliftMeters,
                mountainHeightMeters,
                420.0,
                plateauHeightMeters,
                basinDepthMeters,
                detailAmplitudeMeters
        );
    }

    public ContinentalTerrainConfig {
        requireNonNegative("baseLandElevationMeters", baseLandElevationMeters);
        requireNonNegative("referenceOceanDepthMeters", referenceOceanDepthMeters);
        requireNonNegative("regionalUpliftMeters", regionalUpliftMeters);
        requireNonNegative("mountainHeightMeters", mountainHeightMeters);
        requireNonNegative("hillHeightMeters", hillHeightMeters);
        requireNonNegative("plateauHeightMeters", plateauHeightMeters);
        requireNonNegative("basinDepthMeters", basinDepthMeters);
        requireNonNegative("detailAmplitudeMeters", detailAmplitudeMeters);
    }

    private static void requireNonNegative(String name, double value) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(
                    name + " must be finite and non-negative"
            );
        }
    }
}
