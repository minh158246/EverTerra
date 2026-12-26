package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

/**
 * Generates hotspot islands, volcanic arcs and ridge-related island groups.
 *
 * Island placement is deterministic and independent from continental
 * geography. Tectonic island groups are positioned near matching plate
 * boundaries instead of merely borrowing their local orientation.
 */
public final class IslandGenerator {

    private static final long CELL_SALT = 0x243F6A8885A308D3L;
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long AXIS_SALT = 0xA4093822299F31D0L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;

    private static final int CANDIDATE_COUNT = 24;
    private static final int ANCHOR_CACHE_EDGE = 16;

    private final long seed;
    private final double cellSizeBlocks;
    private final double islandSizeBlocks;
    private final double density;
    private final TectonicPlateGenerator tectonicGenerator;
    private final ThreadLocal<CachedAnchor[]> anchorCache = ThreadLocal.withInitial(
            () -> new CachedAnchor[ANCHOR_CACHE_EDGE * ANCHOR_CACHE_EDGE]);

    public IslandGenerator(
            long seed,
            long tectonicSeed,
            GeographyConfig config
    ) {
        if (config == null) {
            throw new IllegalArgumentException(
                    "GeographyConfig cannot be null"
            );
        }

        this.seed = seed;
        this.islandSizeBlocks = config.islandSizeKm() * 1000.0;
        this.cellSizeBlocks = islandSizeBlocks * 2.8;
        this.density = config.islandDensity();

        this.tectonicGenerator = new TectonicPlateGenerator(
                tectonicSeed ^ 0x6A09E667F3BCC909L,
                config.oceanBasinSizeKm() * 1000.0 * 0.62
        );
    }

    /**
     * Returns island influence in [-1, 1].
     * Positive values indicate island land.
     */
    public double sample(int blockX, int blockZ) {
        if (density <= 0.0) {
            return -1.0;
        }

        double x = blockX;
        double z = blockZ;

        long cellX = (long) Math.floor(x / cellSizeBlocks);
        long cellZ = (long) Math.floor(z / cellSizeBlocks);

        var anchors = anchorCache.get();
        double strongestInfluence = -1.0;

        for (long cz = cellZ - 1; cz <= cellZ + 1; cz++) {
            for (long cx = cellX - 1; cx <= cellX + 1; cx++) {
                long cellHash = hash(seed ^ CELL_SALT, cx, cz);

                if (unit(cellHash) >= density) {
                    continue;
                }

                long shapeHash = hash(
                        cellHash ^ SHAPE_SALT, cx, cz
                );

                Anchor anchor = anchorFor(anchors, cx, cz, shapeHash);

                double axisX = anchor.axisX();
                double axisZ = anchor.axisZ();

                for (int part = 0; part < 3; part++) {
                    long partHash = hash(
                            shapeHash ^ (0xD1B54A32D192ED03L * (part + 1L)),
                            cx + part,
                            cz - part
                    );

                    double offset;
                    double radiusX;
                    double radiusZ;

                    if (part == 0) {
                        offset = 0.0;
                        radiusX = islandSizeBlocks
                                * (0.19 + unit(partHash) * 0.10);
                        radiusZ = islandSizeBlocks
                                * (0.13 + unit(
                                        partHash ^ 0x94D049BB133111EBL
                                ) * 0.08);
                    } else {
                        offset = (part == 1 ? -1.0 : 1.0)
                                * islandSizeBlocks
                                * (0.22 + unit(partHash) * 0.12);

                        radiusX = islandSizeBlocks
                                * (0.07 + unit(partHash) * 0.075);
                        radiusZ = islandSizeBlocks
                                * (0.05 + unit(
                                        partHash ^ 0x94D049BB133111EBL
                                ) * 0.065);
                    }

                    double centerX = anchor.x() + axisX * offset;
                    double centerZ = anchor.z() + axisZ * offset;

                    double dx = x - centerX;
                    double dz = z - centerZ;

                    double localX = dx * axisX + dz * axisZ;
                    double localZ = -dx * axisZ + dz * axisX;

                    double distortion = 1.0
                            + noise(
                                    dx,
                                    dz,
                                    islandSizeBlocks * 0.12,
                                    partHash
                            ) * 0.10;

                    double normalizedDistance = Math.sqrt(
                            (localX * localX) / (radiusX * radiusX)
                            + (localZ * localZ) / (radiusZ * radiusZ)
                    ) / distortion;

                    double influence = Math.tanh(
                            (1.0 - normalizedDistance) * 4.0
                    );

                    strongestInfluence = Math.max(
                            strongestInfluence,
                            influence
                    );
                }
            }
        }

        return clamp(strongestInfluence, -1.0, 1.0);
    }

    private Anchor anchorFor(CachedAnchor[] anchors, long cellX, long cellZ, long shapeHash) {
        int mask = ANCHOR_CACHE_EDGE - 1;
        int slot = ((int) cellX & mask) + ((int) cellZ & mask) * ANCHOR_CACHE_EDGE;
        CachedAnchor cached = anchors[slot];
        if (cached == null || cached.cellX() != cellX || cached.cellZ() != cellZ) {
            // Candidate selection depends on the generator seed and cell, not the sampled column.
            cached = new CachedAnchor(cellX, cellZ, selectAnchor(cellX, cellZ, shapeHash));
            anchors[slot] = cached;
        }
        return cached.anchor();
    }

    /**
     * Selects a hotspot position or searches for a matching tectonic boundary.
     *
     * 50% hotspot groups.
     * 30% convergent-margin island arcs.
     * 20% divergent-margin ridge islands.
     */
    private Anchor selectAnchor(
            long cellX,
            long cellZ,
            long shapeHash
    ) {
        double mode = unit(hash(
                shapeHash ^ MODE_SALT,
                cellX,
                cellZ
        ));

        if (mode < 0.50) {
            return hotspotAnchor(cellX, cellZ, shapeHash);
        }

        boolean targetTrench = mode < 0.80;

        double bestScore = Double.NEGATIVE_INFINITY;
        Anchor bestAnchor = null;

        for (int candidate = 0;
                candidate < CANDIDATE_COUNT;
                candidate++) {

            long candidateHash = hash(
                    shapeHash ^ CANDIDATE_SALT,
                    cellX + candidate,
                    cellZ - candidate
            );

            double candidateX = (
                    cellX + 0.08 + unit(candidateHash) * 0.84
            ) * cellSizeBlocks;

            double candidateZ = (
                    cellZ + 0.08 + unit(
                            candidateHash ^ 0x9E3779B97F4A7C15L
                    ) * 0.84
            ) * cellSizeBlocks;

            TectonicPlateGenerator.Sample tectonics =
                    tectonicGenerator.sample(
                            (int) Math.round(candidateX),
                            (int) Math.round(candidateZ)
                    );

            double targetFactor = targetTrench
                    ? tectonics.trenchFactor()
                    : tectonics.ridgeFactor();

            // Select only boundaries with the requested tectonic motion.
            // Boundary proximity alone must not create ridge or trench islands.
            double score = targetFactor;

            if (score > bestScore) {
                bestScore = score;

                double tangentX = -tectonics.boundaryNormalZ();
                double tangentZ = tectonics.boundaryNormalX();

                // Canonicalize the unoriented boundary tangent.
                if (tangentX < 0.0
                        || (tangentX == 0.0 && tangentZ < 0.0)) {
                    tangentX = -tangentX;
                    tangentZ = -tangentZ;
                }

                bestAnchor = new Anchor(
                        candidateX,
                        candidateZ,
                        tangentX,
                        tangentZ
                );
            }
        }

        // If no suitable tectonic feature exists in this cell,
        // preserve an independent hotspot island group.
        if (bestAnchor == null || bestScore < 0.025) {
            return hotspotAnchor(cellX, cellZ, shapeHash);
        }

        return bestAnchor;
    }

    private Anchor hotspotAnchor(
            long cellX,
            long cellZ,
            long shapeHash
    ) {
        double anchorX = (
                cellX + 0.22 + unit(
                        hash(
                                shapeHash ^ 0x9E3779B97F4A7C15L,
                                cellX,
                                cellZ
                        )
                ) * 0.56
        ) * cellSizeBlocks;

        double anchorZ = (
                cellZ + 0.22 + unit(
                        hash(
                                shapeHash ^ 0xC2B2AE3D27D4EB4FL,
                                cellZ,
                                cellX
                        )
                ) * 0.56
        ) * cellSizeBlocks;

        double axis = unit(hash(
                shapeHash ^ AXIS_SALT,
                cellX,
                cellZ
        )) * Math.PI;

        return new Anchor(
                anchorX,
                anchorZ,
                Math.cos(axis),
                Math.sin(axis)
        );
    }

    private static double noise(
            double x,
            double z,
            double scale,
            long seed
    ) {
        long x0 = (long) Math.floor(x / scale);
        long z0 = (long) Math.floor(z / scale);

        double fx = fade(x / scale - x0);
        double fz = fade(z / scale - z0);

        double a = signed(hash(seed, x0, z0));
        double b = signed(hash(seed, x0 + 1, z0));
        double c = signed(hash(seed, x0, z0 + 1));
        double d = signed(hash(seed, x0 + 1, z0 + 1));

        return lerp(
                lerp(a, b, fx),
                lerp(c, d, fx),
                fz
        );
    }

    private static double fade(double value) {
        return value * value * value
                * (value * (value * 6.0 - 15.0) + 10.0);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double unit(long value) {
        return (value >>> 11) * 0x1.0p-53;
    }

    private static double signed(long value) {
        return unit(value) * 2.0 - 1.0;
    }

    private static long hash(long base, long x, long z) {
        return mix64(
                base
                ^ (x * 0x9E3779B97F4A7C15L)
                ^ (z * 0xC2B2AE3D27D4EB4FL)
        );
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30))
                * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27))
                * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    private static double clamp(
            double value,
            double min,
            double max
    ) {
        return Math.max(min, Math.min(max, value));
    }

    private record CachedAnchor(long cellX, long cellZ, Anchor anchor) {}

    private record Anchor(
            double x,
            double z,
            double axisX,
            double axisZ
    ) {
    }
}