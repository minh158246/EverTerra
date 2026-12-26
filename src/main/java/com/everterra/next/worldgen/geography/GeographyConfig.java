package com.everterra.next.worldgen.geography;

/**
 * Immutable configuration for large-scale planetary geography.
 *
 * All distance values use kilometers.
 * This class defines configuration only; it does not generate geography.
 *
 * The world seed is intentionally kept outside this configuration.
 */
public record GeographyConfig(
        double continentSizeKm,
        double oceanBasinSizeKm,
        double continentalMarginWidthKm,
        double shelfWidthKm,
        double islandSizeKm,
        double islandDensity
) {

    /**
     * Initial configuration for development and testing.
     */
    public static GeographyConfig defaults() {
        return new GeographyConfig(
                6000.0,
                9000.0,
                500.0,
                200.0,
                150.0,
                0.35
        );
    }

    public GeographyConfig {
        requirePositive("continentSizeKm", continentSizeKm);
        requirePositive("oceanBasinSizeKm", oceanBasinSizeKm);
        requirePositive("continentalMarginWidthKm", continentalMarginWidthKm);
        requirePositive("shelfWidthKm", shelfWidthKm);
        requirePositive("islandSizeKm", islandSizeKm);
        requireRange("islandDensity", islandDensity, 0.0, 1.0);
    }

    private static void requirePositive(String name, double value) {
        if (!Double.isFinite(value) || value <= 0.0) {
            throw new IllegalArgumentException(
                    name + " must be finite and greater than zero"
            );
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
}