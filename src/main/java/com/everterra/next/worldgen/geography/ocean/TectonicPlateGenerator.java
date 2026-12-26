package com.everterra.next.worldgen.geography.ocean;

/**
 * Generates deterministic tectonic plate boundaries using an
 * anisotropic weighted Voronoi partition.
 *
 * Each plate has its own size, orientation and aspect ratio.
 * Domain warping bends boundaries at multiple spatial scales.
 * Relative plate motion classifies divergent, convergent and
 * transform boundaries.
 *
 * Coordinates and distances are measured in blocks (meters).
 */
public final class TectonicPlateGenerator {

    private static final long WARP_X_SALT = 0x243F6A8885A308D3L;
    private static final long WARP_Z_SALT = 0x13198A2E03707344L;
    private static final long PLATE_SALT = 0xA4093822299F31D0L;
    private static final long VELOCITY_SALT = 0x082EFA98EC4E6C89L;
    private static final long SPEED_SALT = 0x452821E638D01377L;
    private static final long SIZE_SALT = 0xBE5466CF34E90C6CL;
    private static final long ORIENTATION_SALT = 0xC0AC29B7C97C50DDL;
    private static final long SHAPE_SALT = 0x3F84D5B5B5470917L;

    private static final double TWO_PI = Math.PI * 2.0;
    private static final double MAX_SIZE_WEIGHT = 0.22;
    private static final double MIN_ASPECT_RATIO = 1.15;
    private static final double MAX_ASPECT_RATIO = 2.0;

    private final long seed;
    private final double plateScale;
    private final double boundaryWidth;

    public TectonicPlateGenerator(long seed, double plateScale) {
        if (!Double.isFinite(plateScale) || plateScale <= 0.0) {
            throw new IllegalArgumentException(
                    "Plate scale must be finite and positive"
            );
        }

        this.seed = seed;
        this.plateScale = plateScale;
        this.boundaryWidth = plateScale * 0.055;
    }

    public Sample sample(int blockX, int blockZ) {
        double x = blockX;
        double z = blockZ;

        // Multi-scale domain warping.
        double broadScale = plateScale * 2.2;
        double detailScale = plateScale * 0.85;

        double broadWarpX = valueNoise(
                x / broadScale, z / broadScale,
                seed ^ WARP_X_SALT
        );

        double broadWarpZ = valueNoise(
                x / broadScale, z / broadScale,
                seed ^ WARP_Z_SALT
        );

        double detailWarpX = valueNoise(
                x / detailScale, z / detailScale,
                seed ^ 0xBE5466CF34E90C6CL
        );

        double detailWarpZ = valueNoise(
                x / detailScale, z / detailScale,
                seed ^ 0xC0AC29B7C97C50DDL
        );

        double warpX = broadWarpX * 0.72 + detailWarpX * 0.28;
        double warpZ = broadWarpZ * 0.72 + detailWarpZ * 0.28;

        double warpedX = x + warpX * plateScale * 0.20;
        double warpedZ = z + warpZ * plateScale * 0.20;

        long cellX = (long) Math.floor(warpedX / plateScale);
        long cellZ = (long) Math.floor(warpedZ / plateScale);

        Plate nearest = null;
        Plate second = null;

        double nearestPower = Double.POSITIVE_INFINITY;
        double secondPower = Double.POSITIVE_INFINITY;

        // Search neighboring cells for the two lowest power distances.
        for (long dz = -2; dz <= 2; dz++) {
            for (long dx = -2; dx <= 2; dx++) {
                Plate plate = createPlate(cellX + dx, cellZ + dz);

                double offsetX = warpedX - plate.centerX;
                double offsetZ = warpedZ - plate.centerZ;

                double power = plate.powerDistance(offsetX, offsetZ);

                if (power < nearestPower) {
                    second = nearest;
                    secondPower = nearestPower;

                    nearest = plate;
                    nearestPower = power;
                } else if (power < secondPower) {
                    second = plate;
                    secondPower = power;
                }
            }
        }

        if (nearest == null || second == null) {
            throw new IllegalStateException(
                    "Unable to locate neighboring tectonic plates"
            );
        }

        double nearestOffsetX = warpedX - nearest.centerX;
        double nearestOffsetZ = warpedZ - nearest.centerZ;

        double secondOffsetX = warpedX - second.centerX;
        double secondOffsetZ = warpedZ - second.centerZ;

        // Gradient of the difference between the two power distances.
        // This gives a better local boundary normal for anisotropic cells.
        double[] nearestGradient = nearest.gradient(
                nearestOffsetX, nearestOffsetZ
        );

        double[] secondGradient = second.gradient(
                secondOffsetX, secondOffsetZ
        );

        double gradientX = secondGradient[0] - nearestGradient[0];
        double gradientZ = secondGradient[1] - nearestGradient[1];

        double gradientLength = Math.sqrt(
                gradientX * gradientX + gradientZ * gradientZ
        );

        double boundaryDistance;

        double normalX;
        double normalZ;

        if (gradientLength > 1.0e-9) {
            boundaryDistance = Math.abs(
                    secondPower - nearestPower
            ) / gradientLength;

            // The negative gradient points from the nearest plate
            // toward the second-nearest plate.
            normalX = -gradientX / gradientLength;
            normalZ = -gradientZ / gradientLength;
        } else {
            double centerDeltaX = second.centerX - nearest.centerX;
            double centerDeltaZ = second.centerZ - nearest.centerZ;

            double centerDistance = Math.sqrt(
                    centerDeltaX * centerDeltaX
                    + centerDeltaZ * centerDeltaZ
            );

            boundaryDistance = Math.abs(
                    secondPower - nearestPower
            ) / (2.0 * centerDistance);

            normalX = centerDeltaX / centerDistance;
            normalZ = centerDeltaZ / centerDistance;
        }

        double boundaryFactor = 1.0 - smoothstep(
                0.0, boundaryWidth, boundaryDistance
        );

        // Relative plate motion projected onto the boundary normal.
        double relativeVelocityX =
                second.velocityX - nearest.velocityX;

        double relativeVelocityZ =
                second.velocityZ - nearest.velocityZ;

        double divergence =
                relativeVelocityX * normalX
                + relativeVelocityZ * normalZ;

        double divergentMotion = smoothstep(
                0.12, 0.90, divergence
        );

        double convergentMotion = smoothstep(
                0.12, 0.90, -divergence
        );

        double ridgeFactor = clamp01(
                boundaryFactor * divergentMotion
        );

        double trenchFactor = clamp01(
                boundaryFactor * convergentMotion
        );

        double transformFactor = clamp01(
                boundaryFactor
                * (1.0 - Math.max(
                        divergentMotion,
                        convergentMotion
                ))
        );

        return new Sample(
                blockX,
                blockZ,
                boundaryFactor,
                ridgeFactor,
                trenchFactor,
                transformFactor,
                normalX,
                normalZ
        );
    }

    private Plate createPlate(long cellX, long cellZ) {
        long plateHash = mix64(
                seed
                ^ PLATE_SALT
                ^ (cellX * 0x9E3779B97F4A7C15L)
                ^ (cellZ * 0xC2B2AE3D27D4EB4FL)
        );

        // Irregular plate-center placement.
        double jitterX = (
                unit(plateHash ^ 0xBE5466CF34E90C6CL) - 0.5
        ) * 0.78 * plateScale;

        double jitterZ = (
                unit(plateHash ^ 0xC0AC29B7C97C50DDL) - 0.5
        ) * 0.78 * plateScale;

        double centerX =
                (cellX + 0.5) * plateScale + jitterX;

        double centerZ =
                (cellZ + 0.5) * plateScale + jitterZ;

        // Variable plate size.
        long sizeHash = mix64(plateHash ^ SIZE_SALT);

        double sizeVariation =
                unit(sizeHash)
                + unit(sizeHash ^ 0x9E3779B97F4A7C15L)
                + unit(sizeHash ^ 0xC2B2AE3D27D4EB4FL)
                - 1.5;

        double sizeWeight = sizeVariation
                * (MAX_SIZE_WEIGHT / 1.5)
                * plateScale
                * plateScale;

        // Independent plate orientation.
        long orientationHash = mix64(
                plateHash ^ ORIENTATION_SALT
        );

        double orientation =
                unit(orientationHash) * TWO_PI;

        // Each plate has a different degree of elongation.
        long shapeHash = mix64(plateHash ^ SHAPE_SALT);

        double aspectRatio = MIN_ASPECT_RATIO
                + unit(shapeHash)
                * (MAX_ASPECT_RATIO - MIN_ASPECT_RATIO);

        // Independent deterministic plate movement.
        long velocityHash = mix64(
                plateHash ^ VELOCITY_SALT
        );

        double velocityAngle =
                unit(velocityHash) * TWO_PI;

        double speed = 0.35 + unit(
                velocityHash ^ SPEED_SALT
        ) * 0.65;

        return new Plate(
                centerX,
                centerZ,
                sizeWeight,
                Math.cos(orientation),
                Math.sin(orientation),
                aspectRatio,
                Math.cos(velocityAngle) * speed,
                Math.sin(velocityAngle) * speed
        );
    }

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
        long hash = mix64(
                noiseSeed
                ^ (x * 0x9E3779B97F4A7C15L)
                ^ (z * 0xC2B2AE3D27D4EB4FL)
        );

        return unit(hash) * 2.0 - 1.0;
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30))
                * 0xBF58476D1CE4E5B9L;

        value = (value ^ (value >>> 27))
                * 0x94D049BB133111EBL;

        return value ^ (value >>> 31);
    }

    private static double unit(long value) {
        return (mix64(value) >>> 11) * 0x1.0p-53;
    }

    private static double fade(double value) {
        return value * value * value
                * (value * (value * 6.0 - 15.0) + 10.0);
    }

    private static double lerp(double a, double b, double t) {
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

    private record Plate(
            double centerX,
            double centerZ,
            double sizeWeight,
            double orientationX,
            double orientationZ,
            double aspectRatio,
            double velocityX,
            double velocityZ
    ) {
        private double powerDistance(double dx, double dz) {
            double along =
                    dx * orientationX + dz * orientationZ;

            double across =
                    -dx * orientationZ + dz * orientationX;

            return along * along / aspectRatio
                    + across * across * aspectRatio
                    - sizeWeight;
        }

        private double[] gradient(double dx, double dz) {
            double along =
                    dx * orientationX + dz * orientationZ;

            double across =
                    -dx * orientationZ + dz * orientationX;

            double alongGradient = 2.0 * along / aspectRatio;
            double acrossGradient = 2.0 * across * aspectRatio;

            double gradientX =
                    alongGradient * orientationX
                    - acrossGradient * orientationZ;

            double gradientZ =
                    alongGradient * orientationZ
                    + acrossGradient * orientationX;

            return new double[] { gradientX, gradientZ };
        }
    }

    public record Sample(
            int blockX,
            int blockZ,
            double boundaryFactor,
            double ridgeFactor,
            double trenchFactor,
            double transformFactor,
            double boundaryNormalX,
            double boundaryNormalZ
    ) {
        public Sample(
                int blockX,
                int blockZ,
                double boundaryFactor,
                double ridgeFactor,
                double trenchFactor,
                double transformFactor
        ) {
            this(
                    blockX,
                    blockZ,
                    boundaryFactor,
                    ridgeFactor,
                    trenchFactor,
                    transformFactor,
                    0.0,
                    1.0
            );
        }

        public Sample {
            requireRange("boundaryFactor", boundaryFactor);
            requireRange("ridgeFactor", ridgeFactor);
            requireRange("trenchFactor", trenchFactor);
            requireRange("transformFactor", transformFactor);

            double normalLength = Math.sqrt(
                    boundaryNormalX * boundaryNormalX
                    + boundaryNormalZ * boundaryNormalZ
            );

            if (!Double.isFinite(normalLength)
                    || Math.abs(normalLength - 1.0) > 1.0e-6) {
                throw new IllegalArgumentException(
                        "Boundary normal must be a normalized finite vector"
                );
            }
        }

        private static void requireRange(String name, double value) {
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