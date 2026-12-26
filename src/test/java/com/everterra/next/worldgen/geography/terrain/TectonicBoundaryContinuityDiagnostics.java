package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Read-only multi-seed continuity diagnostics for tectonic boundary fields.
 * Does not modify production world-generation code.
 */
public final class TectonicBoundaryContinuityDiagnostics {

    private static final long OCEAN_SEED_SALT = 0x6A09E667F3BCC909L;
    private static final double PLATE_SCALE = 5_580_000.0;

    private static final int MIN_COORD = -12_000_000;
    private static final int MAX_COORD = 12_000_000;
    private static final int STEP = 100_000;

    private static final double BOUNDARY_JUMP_LIMIT = 0.35;
    private static final double MOTION_JUMP_LIMIT = 0.45;
    private static final double NORMAL_ANGLE_LIMIT_DEGREES = 35.0;
    private static final double ACTIVE_BOUNDARY = 0.20;

    private TectonicBoundaryContinuityDiagnostics() {}

    public static void main(String[] args) {
        long[] worldSeeds = {
                123456789L,
                987654321L,
                20261112L,
                8675309L,
                314159265L
        };

        System.out.println("TECTONIC BOUNDARY CONTINUITY DIAGNOSTICS");
        System.out.printf(
                "scale=%.0f domain=[%d,%d] step=%d seeds=%d%n",
                PLATE_SCALE, MIN_COORD, MAX_COORD, STEP, worldSeeds.length
        );
        System.out.println(
                "Checks: finite/range/unit-normal, adjacent B and motion jumps, "
                + "unoriented normal-axis changes while boundary is active."
        );

        for (long worldSeed : worldSeeds) {
            runSeed(worldSeed);
        }

        // Fine-grid follow-up for production anomalies found by competitor diagnostics.
        runFocusedRegion(314159265L, "motion-switch", -4_000_000, 10_850_000);
        runFocusedRegion(314159265L, "normal-turn-90-b", 200_000, -6_600_000);
    }

    private static void runSeed(long worldSeed) {
        com.everterra.next.worldgen.geography.GeographyEngine engine =
                new com.everterra.next.worldgen.geography.GeographyEngine(worldSeed);
        com.everterra.next.worldgen.geography.GeographyConfig config =
                com.everterra.next.worldgen.geography.GeographyConfig.defaults();

        long oceanSeed = engine.seeds().oceanSeed();
        long generatorSeed = oceanSeed ^ OCEAN_SEED_SALT;
        double plateScale = config.oceanBasinSizeKm() * 1000.0 * 0.62;

        TectonicPlateGenerator generator =
                new TectonicPlateGenerator(generatorSeed, plateScale);

        int count = ((MAX_COORD - MIN_COORD) / STEP) + 1;
        TectonicPlateGenerator.Sample[][] grid =
                new TectonicPlateGenerator.Sample[count][count];

        int invalid = 0;
        double maxNormalLengthError = 0.0;

        for (int iz = 0; iz < count; iz++) {
            int z = MIN_COORD + iz * STEP;
            for (int ix = 0; ix < count; ix++) {
                int x = MIN_COORD + ix * STEP;
                TectonicPlateGenerator.Sample s = generator.sample(x, z);
                grid[iz][ix] = s;

                double nx = s.boundaryNormalX();
                double nz = s.boundaryNormalZ();
                double normalLength = Math.hypot(nx, nz);
                maxNormalLengthError = Math.max(
                        maxNormalLengthError, Math.abs(normalLength - 1.0)
                );

                if (!finite(s.boundaryFactor())
                        || !finite(s.ridgeFactor())
                        || !finite(s.trenchFactor())
                        || !finite(s.transformFactor())
                        || !finite(nx) || !finite(nz)
                        || s.boundaryFactor() < 0.0 || s.boundaryFactor() > 1.0
                        || s.ridgeFactor() < 0.0 || s.ridgeFactor() > 1.0
                        || s.trenchFactor() < 0.0 || s.trenchFactor() > 1.0
                        || s.transformFactor() < 0.0 || s.transformFactor() > 1.0
                        || Math.abs(normalLength - 1.0) > 1.0e-6) {
                    invalid++;
                }
            }
        }

        List<Jump> boundaryJumps = new ArrayList<>();
        List<Jump> motionJumps = new ArrayList<>();
        List<Jump> normalJumps = new ArrayList<>();

        double maxBoundaryJump = 0.0;
        double maxMotionJump = 0.0;
        double maxNormalAngle = 0.0;

        for (int iz = 0; iz < count; iz++) {
            for (int ix = 0; ix < count; ix++) {
                TectonicPlateGenerator.Sample a = grid[iz][ix];

                if (ix + 1 < count) {
                    TectonicPlateGenerator.Sample b = grid[iz][ix + 1];
                    double db = Math.abs(a.boundaryFactor() - b.boundaryFactor());
                    double dm = motionJump(a, b);
                    double angle = normalAxisAngle(a, b);

                    maxBoundaryJump = Math.max(maxBoundaryJump, db);
                    maxMotionJump = Math.max(maxMotionJump, dm);
                    maxNormalAngle = Math.max(maxNormalAngle, angle);

                    addIfExceeded(boundaryJumps, db, BOUNDARY_JUMP_LIMIT,
                            "X", a, b, "boundaryFactor");
                    addIfExceeded(motionJumps, dm, MOTION_JUMP_LIMIT,
                            "X", a, b, "motionFactor");
                    addNormalIfExceeded(normalJumps, angle, "X", a, b);
                }

                if (iz + 1 < count) {
                    TectonicPlateGenerator.Sample b = grid[iz + 1][ix];
                    double db = Math.abs(a.boundaryFactor() - b.boundaryFactor());
                    double dm = motionJump(a, b);
                    double angle = normalAxisAngle(a, b);

                    maxBoundaryJump = Math.max(maxBoundaryJump, db);
                    maxMotionJump = Math.max(maxMotionJump, dm);
                    maxNormalAngle = Math.max(maxNormalAngle, angle);

                    addIfExceeded(boundaryJumps, db, BOUNDARY_JUMP_LIMIT,
                            "Z", a, b, "boundaryFactor");
                    addIfExceeded(motionJumps, dm, MOTION_JUMP_LIMIT,
                            "Z", a, b, "motionFactor");
                    addNormalIfExceeded(normalJumps, angle, "Z", a, b);
                }
            }
        }

        Comparator<Jump> descending = Comparator.comparingDouble(Jump::severity)
                .reversed();

        boundaryJumps.sort(descending);
        motionJumps.sort(descending);
        normalJumps.sort(descending);

        System.out.printf(
                "%nSEED world=%d oceanSeed=%d generator=%d plateScale=%.0f%n",
                worldSeed, oceanSeed, generatorSeed, plateScale
        );
        System.out.printf(
                "samples=%d invalid=%d maxNormalLengthError=%.3e%n",
                count * count, invalid, maxNormalLengthError
        );
        System.out.printf(
                "maxAdjacentJump: boundary=%.4f motion=%.4f normalAxis=%.1fdeg%n",
                maxBoundaryJump, maxMotionJump, maxNormalAngle
        );

        printTop("BOUNDARY FACTOR JUMPS", boundaryJumps, 6);
        printTop("RIDGE/TRENCH/TRANSFORM JUMPS", motionJumps, 6);
        printTop("NORMAL AXIS CHANGES (both B >= "
                + ACTIVE_BOUNDARY + ")", normalJumps, 6);
    }

    private static void runFocusedRegion(
            long worldSeed,
            String label,
            int centerX,
            int centerZ
    ) {
        final int radius = 40_000;
        final int step = 1_000;
        final int count = (radius * 2 / step) + 1;

        com.everterra.next.worldgen.geography.GeographyEngine engine =
                new com.everterra.next.worldgen.geography.GeographyEngine(worldSeed);
        com.everterra.next.worldgen.geography.GeographyConfig config =
                com.everterra.next.worldgen.geography.GeographyConfig.defaults();

        long oceanSeed = engine.seeds().oceanSeed();
        long generatorSeed = oceanSeed ^ OCEAN_SEED_SALT;
        double plateScale = config.oceanBasinSizeKm() * 1000.0 * 0.62;

        TectonicPlateGenerator generator =
                new TectonicPlateGenerator(generatorSeed, plateScale);

        TectonicPlateGenerator.Sample[][] grid =
                new TectonicPlateGenerator.Sample[count][count];

        for (int iz = 0; iz < count; iz++) {
            int z = centerZ - radius + iz * step;
            for (int ix = 0; ix < count; ix++) {
                int x = centerX - radius + ix * step;
                grid[iz][ix] = generator.sample(x, z);
            }
        }

        List<Jump> boundaryJumps = new ArrayList<>();
        List<Jump> motionJumps = new ArrayList<>();
        List<Jump> normalJumps = new ArrayList<>();

        double maxBoundaryJump = 0.0;
        double maxMotionJump = 0.0;
        double maxNormalAngle = 0.0;

        for (int iz = 0; iz < count; iz++) {
            for (int ix = 0; ix < count; ix++) {
                TectonicPlateGenerator.Sample a = grid[iz][ix];

                if (ix + 1 < count) {
                    TectonicPlateGenerator.Sample b = grid[iz][ix + 1];
                    double db = Math.abs(a.boundaryFactor() - b.boundaryFactor());
                    double dm = motionJump(a, b);
                    double angle = normalAxisAngle(a, b);

                    maxBoundaryJump = Math.max(maxBoundaryJump, db);
                    maxMotionJump = Math.max(maxMotionJump, dm);
                    maxNormalAngle = Math.max(maxNormalAngle, angle);

                    addIfExceeded(boundaryJumps, db, BOUNDARY_JUMP_LIMIT,
                            "X", a, b, "boundaryFactor");
                    addIfExceeded(motionJumps, dm, MOTION_JUMP_LIMIT,
                            "X", a, b, "motionFactor");
                    addNormalIfExceeded(normalJumps, angle, "X", a, b);
                }

                if (iz + 1 < count) {
                    TectonicPlateGenerator.Sample b = grid[iz + 1][ix];
                    double db = Math.abs(a.boundaryFactor() - b.boundaryFactor());
                    double dm = motionJump(a, b);
                    double angle = normalAxisAngle(a, b);

                    maxBoundaryJump = Math.max(maxBoundaryJump, db);
                    maxMotionJump = Math.max(maxMotionJump, dm);
                    maxNormalAngle = Math.max(maxNormalAngle, angle);

                    addIfExceeded(boundaryJumps, db, BOUNDARY_JUMP_LIMIT,
                            "Z", a, b, "boundaryFactor");
                    addIfExceeded(motionJumps, dm, MOTION_JUMP_LIMIT,
                            "Z", a, b, "motionFactor");
                    addNormalIfExceeded(normalJumps, angle, "Z", a, b);
                }
            }
        }

        Comparator<Jump> descending = Comparator.comparingDouble(Jump::severity)
                .reversed();
        boundaryJumps.sort(descending);
        motionJumps.sort(descending);
        normalJumps.sort(descending);

        System.out.printf(
                "%nFOCUSED REGION=%s seed=%d center=(%d,%d) radius=%d step=%d%n",
                label, worldSeed, centerX, centerZ, radius, step
        );
        System.out.printf(
                "oceanSeed=%d generator=%d plateScale=%.0f samples=%d%n",
                oceanSeed, generatorSeed, plateScale, count * count
        );
        System.out.printf(
                "maxAdjacentJump: boundary=%.4f motion=%.4f normalAxis=%.1fdeg%n",
                maxBoundaryJump, maxMotionJump, maxNormalAngle
        );

        printTop("FOCUSED BOUNDARY JUMPS", boundaryJumps, 10);
        printTop("FOCUSED MOTION JUMPS", motionJumps, 10);
        printTop("FOCUSED NORMAL AXIS CHANGES", normalJumps, 10);
    }
    private static double motionJump(
            TectonicPlateGenerator.Sample a,
            TectonicPlateGenerator.Sample b
    ) {
        return Math.max(
                Math.max(
                        Math.abs(a.ridgeFactor() - b.ridgeFactor()),
                        Math.abs(a.trenchFactor() - b.trenchFactor())
                ),
                Math.abs(a.transformFactor() - b.transformFactor())
        );
    }

    private static double normalAxisAngle(
            TectonicPlateGenerator.Sample a,
            TectonicPlateGenerator.Sample b
    ) {
        if (a.boundaryFactor() < ACTIVE_BOUNDARY
                || b.boundaryFactor() < ACTIVE_BOUNDARY) {
            return 0.0;
        }

        double dot = a.boundaryNormalX() * b.boundaryNormalX()
                + a.boundaryNormalZ() * b.boundaryNormalZ();

        // Boundary normals can reverse sign when nearest/second plates swap.
        // Compare the unoriented boundary axis, not the signed normal.
        double absDot = Math.max(0.0, Math.min(1.0, Math.abs(dot)));
        return Math.toDegrees(Math.acos(absDot));
    }

    private static void addIfExceeded(
            List<Jump> list,
            double value,
            double limit,
            String axis,
            TectonicPlateGenerator.Sample a,
            TectonicPlateGenerator.Sample b,
            String kind
    ) {
        if (value > limit) {
            list.add(new Jump(value, axis, a, b, kind));
        }
    }

    private static void addNormalIfExceeded(
            List<Jump> list,
            double angle,
            String axis,
            TectonicPlateGenerator.Sample a,
            TectonicPlateGenerator.Sample b
    ) {
        if (angle > NORMAL_ANGLE_LIMIT_DEGREES) {
            list.add(new Jump(angle, axis, a, b, "normalAxisDegrees"));
        }
    }

    private static void printTop(
            String title,
            List<Jump> jumps,
            int limit
    ) {
        System.out.printf("%s: %d exceedances%n", title, jumps.size());
        int n = Math.min(limit, jumps.size());
        for (int i = 0; i < n; i++) {
            Jump j = jumps.get(i);
            TectonicPlateGenerator.Sample a = j.a();
            TectonicPlateGenerator.Sample b = j.b();

            System.out.printf(
                    "  %s %.4f axis=%s (%d,%d)->(%d,%d) "
                    + "B %.3f->%.3f R %.3f->%.3f T %.3f->%.3f X %.3f->%.3f "
                    + "N (%+.3f,%+.3f)->(%+.3f,%+.3f)%n",
                    j.kind(), j.severity(), j.axis(),
                    a.blockX(), a.blockZ(), b.blockX(), b.blockZ(),
                    a.boundaryFactor(), b.boundaryFactor(),
                    a.ridgeFactor(), b.ridgeFactor(),
                    a.trenchFactor(), b.trenchFactor(),
                    a.transformFactor(), b.transformFactor(),
                    a.boundaryNormalX(), a.boundaryNormalZ(),
                    b.boundaryNormalX(), b.boundaryNormalZ()
            );
        }
    }

    private static boolean finite(double value) {
        return Double.isFinite(value);
    }

    private record Jump(
            double severity,
            String axis,
            TectonicPlateGenerator.Sample a,
            TectonicPlateGenerator.Sample b,
            String kind
    ) {}
}
