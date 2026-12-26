package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyConfig;

/**
 * Generates continuous continental influence using
 * multi-scale simplex noise and domain warping.
 */
public final class ContinentalGenerator {

    private static final long MACRO_SALT = 0x4F1BBCDCBFA54001L;
    private static final long REGIONAL_SALT = 0x6A09E667F3BCC909L;
    private static final long DETAIL_SALT = 0x3C6EF372FE94F82BL;

    private static final long WARP_X_MACRO_SALT = 0x510E527FADE682D1L;
    private static final long WARP_Z_MACRO_SALT = 0x1F83D9ABFB41BD6BL;
    private static final long WARP_X_REGIONAL_SALT = 0x5BE0CD19137E2179L;
    private static final long WARP_Z_REGIONAL_SALT = 0x428A2F98D728AE22L;

    private static final double MACRO_WEIGHT = 0.62;
    private static final double REGIONAL_WEIGHT = 0.28;
    private static final double DETAIL_WEIGHT = 0.10;

    private static final double LAND_THRESHOLD = 0.06;
    private static final double OUTPUT_STRENGTH = 4.0;
    private static final double PRODUCTION_WARP_STRENGTH = 0.60;

    private static final double F2 = 0.3660254037844386;
    private static final double G2 = 0.21132486540518713;

    private static final double[] GRADIENT_X = new double[16];
    private static final double[] GRADIENT_Z = new double[16];

    static {
        for (int i = 0; i < 16; i++) {
            double angle = i * (Math.PI / 8.0);
            GRADIENT_X[i] = Math.cos(angle);
            GRADIENT_Z[i] = Math.sin(angle);
        }
    }

    private static final double MACRO_ANGLE = 0.37;
    private static final double REGIONAL_ANGLE = -0.61;
    private static final double DETAIL_ANGLE = 1.13;

    private static final double WARP_X_MACRO_ANGLE = -0.83;
    private static final double WARP_Z_MACRO_ANGLE = 0.92;
    private static final double WARP_X_REGIONAL_ANGLE = 1.41;
    private static final double WARP_Z_REGIONAL_ANGLE = -0.29;

    private final long macroSeed;
    private final long regionalSeed;
    private final long detailSeed;

    private final long warpXMacroSeed;
    private final long warpZMacroSeed;
    private final long warpXRegionalSeed;
    private final long warpZRegionalSeed;

    private final double macroScaleBlocks;
    private final double regionalScaleBlocks;
    private final double detailScaleBlocks;

    private final double macroWarpScaleBlocks;
    private final double regionalWarpScaleBlocks;

    private final double macroWarpAmplitudeBlocks;
    private final double regionalWarpAmplitudeBlocks;

    public ContinentalGenerator(long seed, GeographyConfig config) {
        if (config == null) {
            throw new IllegalArgumentException(
                    "GeographyConfig cannot be null"
            );
        }

        macroSeed = mix64(seed ^ MACRO_SALT);
        regionalSeed = mix64(seed ^ REGIONAL_SALT);
        detailSeed = mix64(seed ^ DETAIL_SALT);

        warpXMacroSeed = mix64(seed ^ WARP_X_MACRO_SALT);
        warpZMacroSeed = mix64(seed ^ WARP_Z_MACRO_SALT);
        warpXRegionalSeed = mix64(seed ^ WARP_X_REGIONAL_SALT);
        warpZRegionalSeed = mix64(seed ^ WARP_Z_REGIONAL_SALT);

        double baseScale = config.continentSizeKm() * 1000.0;

        macroScaleBlocks = baseScale * 3.0;
        regionalScaleBlocks = baseScale * 1.25;
        detailScaleBlocks = baseScale * 0.40;

        macroWarpScaleBlocks = macroScaleBlocks * 0.80;
        regionalWarpScaleBlocks = regionalScaleBlocks * 1.70;

        macroWarpAmplitudeBlocks = macroScaleBlocks * 0.16;
        regionalWarpAmplitudeBlocks = regionalScaleBlocks * 0.12;
    }

    /**
     * Returns continental influence in [-1, 1].
     * Positive values indicate land influence.
     * Negative values indicate ocean influence.
     */
    public double sample(int blockX, int blockZ) {
        double x = blockX;
        double z = blockZ;

        double warpX =
                simplexRotated(
                        x, z,
                        macroWarpScaleBlocks,
                        warpXMacroSeed,
                        WARP_X_MACRO_ANGLE
                ) * macroWarpAmplitudeBlocks
                +
                simplexRotated(
                        x, z,
                        regionalWarpScaleBlocks,
                        warpXRegionalSeed,
                        WARP_X_REGIONAL_ANGLE
                ) * regionalWarpAmplitudeBlocks;

        double warpZ =
                simplexRotated(
                        x, z,
                        macroWarpScaleBlocks,
                        warpZMacroSeed,
                        WARP_Z_MACRO_ANGLE
                ) * macroWarpAmplitudeBlocks
                +
                simplexRotated(
                        x, z,
                        regionalWarpScaleBlocks,
                        warpZRegionalSeed,
                        WARP_Z_REGIONAL_ANGLE
                ) * regionalWarpAmplitudeBlocks;


        warpX *= PRODUCTION_WARP_STRENGTH;
        warpZ *= PRODUCTION_WARP_STRENGTH;

        double warpedX = x + warpX;
        double warpedZ = z + warpZ;

        double macro = simplexRotated(
                warpedX, warpedZ,
                macroScaleBlocks,
                macroSeed,
                MACRO_ANGLE
        );

        double regional = simplexRotated(
                warpedX, warpedZ,
                regionalScaleBlocks,
                regionalSeed,
                REGIONAL_ANGLE
        );

        double detail = simplexRotated(
                warpedX, warpedZ,
                detailScaleBlocks,
                detailSeed,
                DETAIL_ANGLE
        );

        double field =
                macro * MACRO_WEIGHT
                + regional * REGIONAL_WEIGHT
                + detail * DETAIL_WEIGHT;

        return Math.tanh(
                (field - LAND_THRESHOLD) * OUTPUT_STRENGTH
        );
    }

    /**
     * Intermediate values exposed exclusively for diagnostics.
     * Does not alter the normal sample() generation path.
     */
    public record DiagnosticsSample(
            double warpXBlocks,
            double warpZBlocks,
            double macroBeforeWarp,
            double regionalBeforeWarp,
            double detailBeforeWarp,
            double macroAfterWarp,
            double regionalAfterWarp,
            double detailAfterWarp,
            double fieldBeforeWarp,
            double fieldAfterWarp,
            double influenceBeforeWarp,
            double influenceAfterWarp
    ) {
    }

    /**
     * Samples internal generator stages for diagnostics.
     * The normal sample() method remains unchanged.
     */
    public DiagnosticsSample sampleDiagnostics(
            int blockX,
            int blockZ
    ) {
        return sampleDiagnostics(blockX, blockZ, 1.0);
    }

    /**
     * Diagnostic-only sampling with adjustable domain warp strength.
     * Does not change the normal sample() generation path.
     */
    public DiagnosticsSample sampleDiagnostics(
            int blockX,
            int blockZ,
            double warpStrength
    ) {
        if (!Double.isFinite(warpStrength) || warpStrength < 0.0) {
            throw new IllegalArgumentException(
                    "warpStrength must be finite and non-negative"
            );
        }

        double x = blockX;
        double z = blockZ;

        double warpX =
                simplexRotated(
                        x, z,
                        macroWarpScaleBlocks,
                        warpXMacroSeed,
                        WARP_X_MACRO_ANGLE
                ) * macroWarpAmplitudeBlocks
                +
                simplexRotated(
                        x, z,
                        regionalWarpScaleBlocks,
                        warpXRegionalSeed,
                        WARP_X_REGIONAL_ANGLE
                ) * regionalWarpAmplitudeBlocks;

        double warpZ =
                simplexRotated(
                        x, z,
                        macroWarpScaleBlocks,
                        warpZMacroSeed,
                        WARP_Z_MACRO_ANGLE
                ) * macroWarpAmplitudeBlocks
                +
                simplexRotated(
                        x, z,
                        regionalWarpScaleBlocks,
                        warpZRegionalSeed,
                        WARP_Z_REGIONAL_ANGLE
                ) * regionalWarpAmplitudeBlocks;

        double macroBefore = simplexRotated(
                x, z,
                macroScaleBlocks,
                macroSeed,
                MACRO_ANGLE
        );

        double regionalBefore = simplexRotated(
                x, z,
                regionalScaleBlocks,
                regionalSeed,
                REGIONAL_ANGLE
        );

        double detailBefore = simplexRotated(
                x, z,
                detailScaleBlocks,
                detailSeed,
                DETAIL_ANGLE
        );

        double fieldBefore =
                macroBefore * MACRO_WEIGHT
                + regionalBefore * REGIONAL_WEIGHT
                + detailBefore * DETAIL_WEIGHT;

        warpX *= warpStrength;
        warpZ *= warpStrength;


        double warpedX = x + warpX;
        double warpedZ = z + warpZ;

        double macroAfter = simplexRotated(
                warpedX, warpedZ,
                macroScaleBlocks,
                macroSeed,
                MACRO_ANGLE
        );

        double regionalAfter = simplexRotated(
                warpedX, warpedZ,
                regionalScaleBlocks,
                regionalSeed,
                REGIONAL_ANGLE
        );

        double detailAfter = simplexRotated(
                warpedX, warpedZ,
                detailScaleBlocks,
                detailSeed,
                DETAIL_ANGLE
        );

        double fieldAfter =
                macroAfter * MACRO_WEIGHT
                + regionalAfter * REGIONAL_WEIGHT
                + detailAfter * DETAIL_WEIGHT;

        return new DiagnosticsSample(
                warpX,
                warpZ,
                macroBefore,
                regionalBefore,
                detailBefore,
                macroAfter,
                regionalAfter,
                detailAfter,
                fieldBefore,
                fieldAfter,
                Math.tanh(
                        (fieldBefore - LAND_THRESHOLD) * OUTPUT_STRENGTH
                ),
                Math.tanh(
                        (fieldAfter - LAND_THRESHOLD) * OUTPUT_STRENGTH
                )
        );
    }

    private static double simplexRotated(
            double x,
            double z,
            double scale,
            long seed,
            double angle
    ) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);

        double rotatedX = x * cos - z * sin;
        double rotatedZ = x * sin + z * cos;

        return simplex(
                rotatedX / scale,
                rotatedZ / scale,
                seed
        );
    }

    /**
     * Two-dimensional simplex noise.
     */
    private static double simplex(double x, double y, long seed) {
        double skew = (x + y) * F2;

        long i = (long) Math.floor(x + skew);
        long j = (long) Math.floor(y + skew);

        double unskew = (i + j) * G2;

        double x0 = x - (i - unskew);
        double y0 = y - (j - unskew);

        int i1;
        int j1;

        if (x0 > y0) {
            i1 = 1;
            j1 = 0;
        } else {
            i1 = 0;
            j1 = 1;
        }

        double x1 = x0 - i1 + G2;
        double y1 = y0 - j1 + G2;

        double x2 = x0 - 1.0 + 2.0 * G2;
        double y2 = y0 - 1.0 + 2.0 * G2;

        double n0 = contribution(i, j, x0, y0, seed);
        double n1 = contribution(i + i1, j + j1, x1, y1, seed);
        double n2 = contribution(i + 1, j + 1, x2, y2, seed);

        return 70.0 * (n0 + n1 + n2);
    }

    private static double contribution(
            long i,
            long j,
            double x,
            double y,
            long seed
    ) {
        double attenuation = 0.5 - x * x - y * y;

        if (attenuation <= 0.0) {
            return 0.0;
        }

        long hash = seed
                ^ (i * 0x9E3779B97F4A7C15L)
                ^ (j * 0xC2B2AE3D27D4EB4FL);

        int gradient = (int) (mix64(hash) & 15L);

        attenuation *= attenuation;

        double dot =
                GRADIENT_X[gradient] * x
                + GRADIENT_Z[gradient] * y;

        return attenuation * attenuation * dot;
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30))
                * 0xBF58476D1CE4E5B9L;

        value = (value ^ (value >>> 27))
                * 0x94D049BB133111EBL;

        return value ^ (value >>> 31);
    }
}
