package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class IslandOrientationDiagnostics {
    private static final double SCALE = 5_580_000.0;
    private static final int RADIUS = 10_000;
    private static final int STEP = 250;
    private static final int SIDE = RADIUS * 2 / STEP + 1;

    private static final Spot[] SPOTS = {
        new Spot(314159265L, -4_000_000, 10_850_000, "motion-switch"),
        new Spot(314159265L, -3_200_000, 11_950_000, "boundary-edge")
    };

    private IslandOrientationDiagnostics() {}

    public static void main(String[] args) {
        System.out.printf(
            "ISLAND ORIENTATION GRID: radius=%d step=%d grid=%dx%d%n",
            RADIUS, STEP, SIDE, SIDE
        );

        for (Spot spot : SPOTS) {
            run(spot);
        }

        System.out.println("\nISLAND ORIENTATION DIAGNOSTICS COMPLETE");
    }

    private static void run(Spot spot) {
        com.everterra.next.worldgen.geography.GeographyEngine engine =
            new com.everterra.next.worldgen.geography.GeographyEngine(spot.worldSeed);
        com.everterra.next.worldgen.geography.GeographyConfig config =
            com.everterra.next.worldgen.geography.GeographyConfig.defaults();

        long oceanSeed = engine.seeds().oceanSeed();
        long generatorSeed = oceanSeed ^ 0x6A09E667F3BCC909L;
        double plateScale = config.oceanBasinSizeKm() * 1000.0 * 0.62;

        TectonicPlateGenerator generator =
            new TectonicPlateGenerator(generatorSeed, plateScale);

        System.out.printf(
            "  oceanSeed=%d productionGeneratorSeed=%d plateScale=%.3f%n",
            oceanSeed, generatorSeed, plateScale
        );

        SampleData[][] grid = new SampleData[SIDE][SIDE];

        for (int z = 0; z < SIDE; z++) {
            for (int x = 0; x < SIDE; x++) {
                int blockX = spot.x - RADIUS + x * STEP;
                int blockZ = spot.z - RADIUS + z * STEP;

                TectonicPlateGenerator.Sample sample =
                    generator.sample(blockX, blockZ);

                double nx = sample.boundaryNormalX();
                double nz = sample.boundaryNormalZ();

                double tx = -nz;
                double tz = nx;

                // Same canonical sign convention as IslandGenerator.
                if (tx < 0.0 || (tx == 0.0 && tz < 0.0)) {
                    tx = -tx;
                    tz = -tz;
                }

                grid[z][x] = new SampleData(
                    blockX, blockZ,
                    sample.boundaryFactor(),
                    nx, nz, tx, tz
                );
            }
        }

        int activeEdges = 0;
        int rawReversals = 0;
        int correctedReversals = 0;
        int canonicalSeams = 0;
        int genuineAxisTurns = 0;
        int largeCanonicalJumps = 0;

        double maxAxisTurn = 0.0;
        double maxCanonicalJump = 0.0;
        double maxNormalLengthError = 0.0;

        List<Edge> worst = new ArrayList<>();

        for (int z = 0; z < SIDE; z++) {
            for (int x = 0; x < SIDE; x++) {
                SampleData a = grid[z][x];

                maxNormalLengthError = Math.max(
                    maxNormalLengthError,
                    Math.abs(Math.hypot(a.nx, a.nz) - 1.0)
                );

                if (x + 1 < SIDE) {
                    EdgeResult result = inspect(a, grid[z][x + 1]);
                    if (result != null) {
                        activeEdges++;
                        rawReversals += result.rawReversal ? 1 : 0;
                        correctedReversals += result.correctedReversal ? 1 : 0;
                        canonicalSeams += result.seam ? 1 : 0;
                        genuineAxisTurns += result.axisTurn ? 1 : 0;
                        largeCanonicalJumps += result.largeJump ? 1 : 0;
                        maxAxisTurn = Math.max(maxAxisTurn, result.axisAngle);
                        maxCanonicalJump = Math.max(
                            maxCanonicalJump, result.canonicalAngle
                        );
                        worst.add(result.edge);
                    }
                }

                if (z + 1 < SIDE) {
                    EdgeResult result = inspect(a, grid[z + 1][x]);
                    if (result != null) {
                        activeEdges++;
                        rawReversals += result.rawReversal ? 1 : 0;
                        correctedReversals += result.correctedReversal ? 1 : 0;
                        canonicalSeams += result.seam ? 1 : 0;
                        genuineAxisTurns += result.axisTurn ? 1 : 0;
                        largeCanonicalJumps += result.largeJump ? 1 : 0;
                        maxAxisTurn = Math.max(maxAxisTurn, result.axisAngle);
                        maxCanonicalJump = Math.max(
                            maxCanonicalJump, result.canonicalAngle
                        );
                        worst.add(result.edge);
                    }
                }
            }
        }

        worst.sort(
            Comparator.comparingDouble(Edge::canonicalAngle).reversed()
        );

        System.out.printf(
            "%nSEED=%d generator=%d region=%s center=(%d,%d)%n",
            spot.worldSeed, generatorSeed, spot.name, spot.x, spot.z
        );

        System.out.printf(
            "Active boundary edges: %d%n", activeEdges
        );
        System.out.printf(
            "Raw normal reversals (>170 deg): %d%n", rawReversals
        );
        System.out.printf(
            "Canonical tangent reversals (>170 deg): %d%n",
            correctedReversals
        );
        System.out.printf(
            "Canonical sign seams: %d%n", canonicalSeams
        );
        System.out.printf(
            "Genuine axis turns (>35 deg): %d%n", genuineAxisTurns
        );
        System.out.printf(
            "Large canonical jumps (>35 deg): %d%n",
            largeCanonicalJumps
        );
        System.out.printf(
            "Max unoriented axis turn: %.2f deg%n", maxAxisTurn
        );
        System.out.printf(
            "Max canonical tangent jump: %.2f deg%n",
            maxCanonicalJump
        );
        System.out.printf(
            "Max normal length error: %.3e%n", maxNormalLengthError
        );

        System.out.println("WORST CANONICAL TANGENT EDGES:");
        for (int i = 0; i < Math.min(10, worst.size()); i++) {
            Edge edge = worst.get(i);
            System.out.printf(
                " (%d,%d)->(%d,%d) boundary=%.3f/%.3f"
                + " rawDot=%.4f canonicalDot=%.4f"
                + " axisAngle=%.2f canonicalAngle=%.2f"
                + " seam=%s%n",
                edge.ax, edge.az, edge.bx, edge.bz,
                edge.boundaryA, edge.boundaryB,
                edge.rawDot, edge.canonicalDot,
                edge.axisAngle, edge.canonicalAngle,
                edge.seam
            );
        }
    }

    private static EdgeResult inspect(SampleData a, SampleData b) {
        if (a.boundary < 0.20 || b.boundary < 0.20) {
            return null;
        }

        double rawDot = clamp(a.nx * b.nx + a.nz * b.nz);
        double canonicalDot = clamp(a.tx * b.tx + a.tz * b.tz);

        double axisAngle = Math.toDegrees(
            Math.acos(Math.abs(rawDot))
        );

        double canonicalAngle = Math.toDegrees(
            Math.acos(canonicalDot)
        );

        boolean rawReversal = rawDot < -0.984807753;
        boolean correctedReversal = canonicalDot < -0.984807753;

        boolean seam = correctedReversal && Math.abs(rawDot) > 0.95;
        boolean axisTurn = axisAngle > 35.0;
        boolean largeJump = canonicalAngle > 35.0;

        Edge edge = new Edge(
            a.x, a.z, b.x, b.z,
            a.boundary, b.boundary,
            rawDot, canonicalDot,
            axisAngle, canonicalAngle, seam
        );

        return new EdgeResult(
            edge, rawReversal, correctedReversal,
            seam, axisTurn, largeJump,
            axisAngle, canonicalAngle
        );
    }

    private static double clamp(double value) {
        return Math.max(-1.0, Math.min(1.0, value));
    }

    private record Spot(
        long worldSeed, int x, int z, String name
    ) {}

    private record SampleData(
        int x, int z, double boundary,
        double nx, double nz, double tx, double tz
    ) {}

    private record Edge(
        int ax, int az, int bx, int bz,
        double boundaryA, double boundaryB,
        double rawDot, double canonicalDot,
        double axisAngle, double canonicalAngle,
        boolean seam
    ) {}

    private record EdgeResult(
        Edge edge,
        boolean rawReversal,
        boolean correctedReversal,
        boolean seam,
        boolean axisTurn,
        boolean largeJump,
        double axisAngle,
        double canonicalAngle
    ) {}
}