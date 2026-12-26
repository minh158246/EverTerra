package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class IslandAnchorStabilityDiagnostics {
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;
    private static final long ISLAND_TECTONIC_SALT = 0x6A09E667F3BCC909L;

    private static final double[] ALONG_KM = {
        -75, -50, -25, 0, 25, 50, 75
    };
    private static final double[] ACROSS_KM = {
        -20, 0, 20
    };

    private static final long[] SEEDS = {
        123456789L, 987654321L, 20261112L,
        8675309L, 314159265L
    };

    private static final Spot[] SPOTS = {
        new Spot(-4_000_000, 10_850_000, "motion-switch"),
        new Spot(-3_200_000, 11_950_000, "boundary-edge"),
        new Spot(2_000_000, -6_600_000, "stable-boundary")
    };

    private IslandAnchorStabilityDiagnostics() {}

    public static void main(String[] args) {
        GeographyConfig config = GeographyConfig.defaults();
        double islandSize = config.islandSizeKm() * 1000.0;
        double cellSize = islandSize * 2.8;

        System.out.printf(
            "ANCHOR STABILITY: islandSize=%.0f km cellSize=%.0f km%n",
            islandSize / 1000.0, cellSize / 1000.0
        );

        for (Spot spot : SPOTS) {
            for (long worldSeed : SEEDS) {
                run(worldSeed, spot, config, cellSize);
            }
        }

        System.out.println("\nANCHOR STABILITY DIAGNOSTICS COMPLETE");
    }

    private static void run(
            long worldSeed,
            Spot spot,
            GeographyConfig config,
            double cellSize
    ) {
        GeographyEngine engine = new GeographyEngine(worldSeed, config);
        long islandSeed = engine.seeds().islandSeed();
        long oceanSeed = engine.seeds().oceanSeed();

        TectonicPlateGenerator tectonics =
            new TectonicPlateGenerator(
                oceanSeed ^ ISLAND_TECTONIC_SALT,
                config.oceanBasinSizeKm() * 1000.0 * 0.62
            );

        long baseCellX = (long) Math.floor(spot.x / cellSize);
        long baseCellZ = (long) Math.floor(spot.z / cellSize);

        List<CellResult> results = new ArrayList<>();

        for (long cz = baseCellZ - 2; cz <= baseCellZ + 2; cz++) {
            for (long cx = baseCellX - 2; cx <= baseCellX + 2; cx++) {
                long cellHash = hash(islandSeed, cx, cz);

                if (unit(cellHash) >= config.islandDensity()) {
                    continue;
                }

                long shapeHash = hash(cellHash ^ SHAPE_SALT, cx, cz);
                double mode = unit(hash(shapeHash ^ MODE_SALT, cx, cz));

                if (mode < 0.50) {
                    continue;
                }

                boolean trench = mode < 0.80;
                List<Candidate> candidates = new ArrayList<>();

                for (int i = 0; i < 24; i++) {
                    long candidateHash = hash(
                        shapeHash ^ CANDIDATE_SALT,
                        cx + i,
                        cz - i
                    );

                    double x = (
                        cx + 0.08 + unit(candidateHash) * 0.84
                    ) * cellSize;

                    double z = (
                        cz + 0.08 + unit(
                            candidateHash ^ 0x9E3779B97F4A7C15L
                        ) * 0.84
                    ) * cellSize;

                    TectonicPlateGenerator.Sample sample =
                        tectonics.sample(
                            (int) Math.round(x),
                            (int) Math.round(z)
                        );

                    double target = trench
                        ? sample.trenchFactor()
                        : sample.ridgeFactor();

                    double score = target;

                    double tx = -sample.boundaryNormalZ();
                    double tz = sample.boundaryNormalX();

                    if (tx < 0.0 || (tx == 0.0 && tz < 0.0)) {
                        tx = -tx;
                        tz = -tz;
                    }

                    Stability stability = measure(
                        tectonics, x, z, tx, tz, trench
                    );

                    candidates.add(new Candidate(
                        i, x, z, tx, tz, score, target,
                        sample.boundaryFactor(), stability
                    ));
                }

                candidates.sort(
                    Comparator.comparingDouble(Candidate::score).reversed()
                );

                Candidate selected = candidates.get(0);
                boolean fallback = selected.score < 0.025;

                Candidate bestCoverage = candidates.stream()
                    .filter(c -> c.score >= 0.025)
                    .max(Comparator.comparingDouble(
                        c -> c.stability.coverage
                    ))
                    .orElse(selected);

                results.add(new CellResult(
                    cx, cz, trench, selected, bestCoverage, fallback
                ));
            }
        }

        int unstable = 0;
        int weakCoverage = 0;
        int severeTurns = 0;
        int fallbackCount = 0;
        List<CellResult> tectonicResults = new ArrayList<>();

        for (CellResult result : results) {
            if (result.fallback) {
                fallbackCount++;
                continue;
            }

            tectonicResults.add(result);
            Stability s = result.selected.stability;
            if (s.targetMaxTurn > 35.0) unstable++;
            if (s.coverage < 0.50) weakCoverage++;
            if (s.targetMaxTurn > 55.0) severeTurns++;
        }

        System.out.printf(
            "%nSEED=%d REGION=%s cells=%d%n",
            worldSeed, spot.name, results.size()
        );
        System.out.printf(
            "Anchor classification: tectonic=%d, hotspotFallback=%d%n",
            tectonicResults.size(), fallbackCount
        );
        System.out.printf(
            "Tectonic stability: unstableTargetTurn(>35deg)=%d, "
            + "severeTargetTurn(>55deg)=%d, weakCoverage(<50%%)=%d%n",
            unstable, severeTurns, weakCoverage
        );

        tectonicResults.sort(
            Comparator.comparingDouble(
                (CellResult r) -> r.selected.stability.targetMaxTurn
            ).reversed()
        );

        System.out.println("WORST VALID TECTONIC ANCHORS:");
        for (int i = 0; i < Math.min(8, tectonicResults.size()); i++) {
            CellResult r = tectonicResults.get(i);
            printResult(r);
        }

        System.out.println("BEST VALID COVERAGE ALTERNATIVES:");
        tectonicResults.stream()
            .sorted(Comparator.comparingDouble(
                (CellResult r) -> r.bestCoverage.stability.coverage
            ).reversed())
            .limit(3)
            .forEach(r -> {
                Candidate c = r.bestCoverage;
                System.out.printf(
                    " cell=(%d,%d) selected#%d alternative#%d "
                    + "score=%.3f/%.3f coverage=%.2f/%.2f "
                    + "targetTurn=%.1fdeg boundaryTurn=%.1fdeg%n",
                    r.cellX, r.cellZ,
                    r.selected.index, c.index,
                    r.selected.score, c.score,
                    r.selected.stability.coverage,
                    c.stability.coverage,
                    c.stability.targetMaxTurn,
                    c.stability.boundaryMaxTurn
                );
            });
    }

    private static void printResult(CellResult r) {
        Candidate c = r.selected;
        Stability s = c.stability;

        System.out.printf(
            " cell=(%d,%d) type=%s candidate=%d "
            + "score=%.3f target=%.3f boundary=%.3f "
            + "coverage=%.2f active=%d/21 "
            + "meanTarget=%.3f maxTurn=%.1fdeg%n",
            r.cellX, r.cellZ,
            r.trench ? "TRENCH" : "RIDGE",
            c.index, c.score, c.target, c.boundary,
            s.coverage, s.boundaryActiveSamples, s.meanTarget, s.targetMaxTurn
        );
    }

    private static Stability measure(
            TectonicPlateGenerator generator,
            double x,
            double z,
            double tx,
            double tz,
            boolean trench
    ) {
        TectonicPlateGenerator.Sample center =
            generator.sample((int) Math.round(x), (int) Math.round(z));

        double centerNx = center.boundaryNormalX();
        double centerNz = center.boundaryNormalZ();

        int boundaryActive = 0;
        int targetActive = 0;
        double targetSum = 0.0;
        double boundaryMaxTurn = 0.0;
        double targetMaxTurn = 0.0;

        for (double along : ALONG_KM) {
            for (double across : ACROSS_KM) {
                double px = x + tx * along * 1000.0 - tz * across * 1000.0;
                double pz = z + tz * along * 1000.0 + tx * across * 1000.0;

                TectonicPlateGenerator.Sample sample =
                    generator.sample(
                        (int) Math.round(px),
                        (int) Math.round(pz)
                    );

                double target = trench
                    ? sample.trenchFactor()
                    : sample.ridgeFactor();

                targetSum += target;

                double dot = Math.abs(
                    centerNx * sample.boundaryNormalX()
                    + centerNz * sample.boundaryNormalZ()
                );

                dot = Math.max(0.0, Math.min(1.0, dot));
                double angle = Math.toDegrees(Math.acos(dot));

                if (sample.boundaryFactor() >= 0.20) {
                    boundaryActive++;
                    boundaryMaxTurn = Math.max(boundaryMaxTurn, angle);
                }

                if (target >= 0.10) {
                    targetActive++;
                    targetMaxTurn = Math.max(targetMaxTurn, angle);
                }
            }
        }

        return new Stability(
            targetActive / 21.0,
            boundaryActive,
            targetActive,
            targetSum / 21.0,
            boundaryMaxTurn,
            targetMaxTurn
        );
    }

    private static double unit(long value) {
        return (value >>> 11) * 0x1.0p-53;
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

    private record Spot(int x, int z, String name) {}

    private record Stability(
        double coverage,
        int boundaryActiveSamples,
        int targetActiveSamples,
        double meanTarget,
        double boundaryMaxTurn,
        double targetMaxTurn
    ) {}

    private record Candidate(
        int index,
        double x,
        double z,
        double tx,
        double tz,
        double score,
        double target,
        double boundary,
        Stability stability
    ) {}

    private record CellResult(
        long cellX,
        long cellZ,
        boolean trench,
        Candidate selected,
        Candidate bestCoverage,
        boolean fallback
    ) {}
}