package com.everterra.next.worldgen.geography.ocean;

import com.everterra.next.worldgen.geography.GeographyConfig;

import java.util.Objects;

/**
 * Generates large-scale ocean basin structures.
 *
 * This generator does not determine whether a coordinate is ocean or land.
 * It only describes the underlying oceanic geographic structure.
 *
 * All distances are measured in blocks, where one block represents one meter.
 */
public final class OceanBasinGenerator {

    private final long seed;
    private final double basinScale;
    private final TectonicPlateGenerator plateGenerator;

    public OceanBasinGenerator(long seed, GeographyConfig config) {
        Objects.requireNonNull(config, "config");

        this.seed = seed;
        this.basinScale = config.oceanBasinSizeKm() * 1000.0;
        this.plateGenerator = new TectonicPlateGenerator(
                seed ^ 0x6A09E667F3BCC909L,
                basinScale * 0.62
        );

        if (!Double.isFinite(basinScale) || basinScale <= 0.0) {
            throw new IllegalArgumentException(
                    "Ocean basin scale must be finite and positive"
            );
        }
    }

    /**
     * Samples oceanic structure at a world coordinate.
     *
     * Every returned factor is normalized to [0, 1].
     */
    public Sample sample(int blockX, int blockZ) {
        double x = blockX;
        double z = blockZ;

        // Broad domain warp prevents overly regular basin patterns.
        double warpScale = basinScale * 1.35;

        double warpX = fractal(
                x, z, warpScale, 3, 0x243F6A8885A308D3L
        );

        double warpZ = fractal(
                x, z, warpScale, 3, 0x13198A2E03707344L
        );

        double warpedX = x + warpX * basinScale * 0.10;
        double warpedZ = z + warpZ * basinScale * 0.10;

        // Large-scale basin structure.
        double basinNoise = fractal(
                warpedX,
                warpedZ,
                basinScale * 1.80,
                4,
                0xA4093822299F31D0L
        );

        double basinStructure = clamp01(
                0.5 + basinNoise * 0.5
        );

        // Broad, relatively stable abyssal regions.
        double abyssalInterior = 1.0 - Math.abs(basinNoise);

        // Tectonic boundaries determine ridge and trench systems.
        TectonicPlateGenerator.Sample tectonics =
                plateGenerator.sample(blockX, blockZ);

        double ridgeFactor = tectonics.ridgeFactor();
        double trenchFactor = tectonics.trenchFactor();

        double abyssalPlainFactor = smoothstep(
                0.18, 0.78, abyssalInterior
        );

        abyssalPlainFactor *= 1.0 - ridgeFactor * 0.75;
        abyssalPlainFactor *= 1.0 - trenchFactor * 0.90;
        abyssalPlainFactor = clamp01(abyssalPlainFactor);

        // Normalized relative depth potential.
        // Actual depth in meters belongs to the terrain system.
        double depthFactor = 0.50
                + (basinStructure - 0.5) * 0.24
                + trenchFactor * 0.25
                - ridgeFactor * 0.17;

        depthFactor = clamp01(depthFactor);

        return new Sample(
                blockX,
                blockZ,
                basinStructure,
                depthFactor,
                abyssalPlainFactor,
                ridgeFactor,
                trenchFactor
        );
    }

    private double fractal(
            double x,
            double z,
            double initialScale,
            int octaves,
            long salt
    ) {
        double amplitude = 1.0;
        double frequencyScale = initialScale;
        double total = 0.0;
        double normalization = 0.0;

        for (int octave = 0; octave < octaves; octave++) {
            double nx = x / frequencyScale;
            double nz = z / frequencyScale;

            total += valueNoise(
                    nx,
                    nz,
                    seed ^ salt ^ (0x9E3779B97F4A7C15L * octave)
            ) * amplitude;

            normalization += amplitude;
            amplitude *= 0.5;
            frequencyScale *= 0.5;
        }

        return normalization == 0.0
                ? 0.0
                : total / normalization;
    }

    /**
     * Smooth 2D value noise with deterministic lattice hashing.
     */
    private static double valueNoise(
            double x,
            double z,
            long noiseSeed
    ) {
        long x0 = (long) Math.floor(x);
        long z0 = (long) Math.floor(z);

        long x1 = x0 + 1L;
        long z1 = z0 + 1L;

        double tx = fade(x - x0);
        double tz = fade(z - z0);

        double a = lattice(x0, z0, noiseSeed);
        double b = lattice(x1, z0, noiseSeed);
        double c = lattice(x0, z1, noiseSeed);
        double d = lattice(x1, z1, noiseSeed);

        double top = lerp(a, b, tx);
        double bottom = lerp(c, d, tx);

        return lerp(top, bottom, tz);
    }

    private static double lattice(
            long x,
            long z,
            long noiseSeed
    ) {
        long hash = noiseSeed
                ^ (x * 0x9E3779B97F4A7C15L)
                ^ (z * 0xC2B2AE3D27D4EB4FL);

        hash = mix64(hash);

        // Convert the upper 53 bits into a stable [-1, 1] value.
        return ((hash >>> 11) * 0x1.0p-52) - 1.0;
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30))
                * 0xBF58476D1CE4E5B9L;

        value = (value ^ (value >>> 27))
                * 0x94D049BB133111EBL;

        return value ^ (value >>> 31);
    }

    private static double fade(double value) {
        return value * value * value
                * (value * (value * 6.0 - 15.0) + 10.0);
    }

    private static double lerp(
            double a,
            double b,
            double t
    ) {
        return a + (b - a) * t;
    }

    private static double smoothstep(
            double edge0,
            double edge1,
            double value
    ) {
        double t = clamp01(
                (value - edge0) / (edge1 - edge0)
        );

        return t * t * (3.0 - 2.0 * t);
    }

    private static double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    /**
     * Immutable normalized oceanic geographic data.
     *
     * These values are structural factors, not elevations in meters.
     */
    public record Sample(
            int blockX,
            int blockZ,
            double basinStructure,
            double depthFactor,
            double abyssalPlainFactor,
            double ridgeFactor,
            double trenchFactor
    ) {
        public Sample {
            requireRange("basinStructure", basinStructure);
            requireRange("depthFactor", depthFactor);
            requireRange("abyssalPlainFactor", abyssalPlainFactor);
            requireRange("ridgeFactor", ridgeFactor);
            requireRange("trenchFactor", trenchFactor);
        }

        private static void requireRange(
                String name,
                double value
        ) {
            if (!Double.isFinite(value)
                    || value < 0.0
                    || value > 1.0) {
                throw new IllegalArgumentException(
                        name + " must be between 0.0 and 1.0"
                );
            }
        }
    }
}