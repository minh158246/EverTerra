package com.everterra.next.worldgen.geography.terrain;

/**
 * Immutable terrain data sampled at a world coordinate.
 *
 * Elevation is relative to sea level and measured in meters.
 * Negative elevation represents the provisional ocean floor.
 * relativeReliefMeters is the modeled landform contribution relative to
 * the broad regional baseline; it is not a neighbor-derived slope measure.
 */
public record ContinentalTerrainSample(
        int blockX,
        int blockZ,
        double continentalness,
        double elevationMeters,
        double landFactor,
        double regionalUpliftMeters,
        double mountainFactor,
        double plateauFactor,
        double basinFactor,
        double hillFactor,
        double relativeReliefMeters
) {
    /**
     * Compatibility constructor for callers using the previous sample shape.
     */
    public ContinentalTerrainSample(
            int blockX,
            int blockZ,
            double continentalness,
            double elevationMeters,
            double landFactor,
            double regionalUpliftMeters,
            double mountainFactor,
            double plateauFactor,
            double basinFactor
    ) {
        this(
                blockX, blockZ, continentalness, elevationMeters, landFactor,
                regionalUpliftMeters, mountainFactor, plateauFactor,
                basinFactor, 0.0, 0.0
        );
    }

    public ContinentalTerrainSample {
        requireRange("continentalness", continentalness, -1.0, 1.0);
        requireFinite("elevationMeters", elevationMeters);
        requireRange("landFactor", landFactor, 0.0, 1.0);
        requireFinite("regionalUpliftMeters", regionalUpliftMeters);
        requireRange("mountainFactor", mountainFactor, 0.0, 1.0);
        requireRange("plateauFactor", plateauFactor, 0.0, 1.0);
        requireRange("basinFactor", basinFactor, 0.0, 1.0);
        requireRange("hillFactor", hillFactor, 0.0, 1.0);
        requireFinite("relativeReliefMeters", relativeReliefMeters);
    }

    private static void requireFinite(String name, double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
    }

    private static void requireRange(
            String name, double value, double min, double max
    ) {
        if (!Double.isFinite(value) || value < min || value > max) {
            throw new IllegalArgumentException(
                    name + " must be between " + min + " and " + max
            );
        }
    }
}
