package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class IslandAnchorDeepSurvey {
    private static final long CELL_SALT = 0x243F6A8885A308D3L;
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;
    private static final long TECTONIC_SALT = 0x6A09E667F3BCC909L;

    private static final int GRID_RADIUS = 40;
    private static final double[] ALONG_KM = {
        -75, -50, -25, 0, 25, 50, 75
    };
    private static final double[] ACROSS_KM = {
        -40, -20, 0, 20, 40
    };

    private static final long[] SEEDS = {
        123456789L, 987654321L, 20261112L,
        8675309L, 314159265L
    };

    private IslandAnchorDeepSurvey() {}

    public static void main(String[] args) {
        GeographyConfig config = GeographyConfig.defaults();
        double cellSize = config.islandSizeKm() * 1000.0 * 2.8;
        List<AnchorResult> all = new ArrayList<>();

        System.out.println("ISLAND ANCHOR DEEP STABILITY SURVEY");
        System.out.println("Production-matched cell hash and anchor selection");
        System.out.printf(
            "Grid=%dx%d | seeds=%d | samples per anchor=%d%n",
            GRID_RADIUS * 2 + 1,
            GRID_RADIUS * 2 + 1,
            SEEDS.length,
            ALONG_KM.length * ACROSS_KM.length
        );

        for (long seed : SEEDS) {
            List<AnchorResult> results = survey(seed, config, cellSize);
            all.addAll(results);

            printStats("SEED " + seed + " / TRENCH",
                results.stream().filter(AnchorResult::trench).toList());
            printStats("SEED " + seed + " / RIDGE",
                results.stream().filter(r -> !r.trench()).toList());
        }

        printStats("COMBINED / TRENCH",
            all.stream().filter(AnchorResult::trench).toList());
        printStats("COMBINED / RIDGE",
            all.stream().filter(r -> !r.trench()).toList());

        printWorst("WORST TRENCH ANCHORS",
            all.stream().filter(AnchorResult::trench).toList());
        printWorst("WORST RIDGE ANCHORS",
            all.stream().filter(r -> !r.trench()).toList());

        System.out.println("\nISLAND ANCHOR DEEP SURVEY COMPLETE");
    }

    private static List<AnchorResult> survey(
            long worldSeed, GeographyConfig config, double cellSize) {

        GeographyEngine engine = new GeographyEngine(worldSeed, config);
        long islandSeed = engine.seeds().islandSeed();
        long oceanSeed = engine.seeds().oceanSeed();

        TectonicPlateGenerator tectonics = new TectonicPlateGenerator(
            oceanSeed ^ TECTONIC_SALT,
            config.oceanBasinSizeKm() * 1000.0 * 0.62
        );

        List<AnchorResult> results = new ArrayList<>();

        for (long cz = -GRID_RADIUS; cz <= GRID_RADIUS; cz++) {
            for (long cx = -GRID_RADIUS; cx <= GRID_RADIUS; cx++) {

                // Must match IslandGenerator.sample() exactly.
                long cellHash = hash(islandSeed ^ CELL_SALT, cx, cz);
                if (unit(cellHash) >= config.islandDensity()) continue;

                long shapeHash = hash(cellHash ^ SHAPE_SALT, cx, cz);
                double mode = unit(hash(shapeHash ^ MODE_SALT, cx, cz));

                if (mode < 0.50) continue;

                boolean trench = mode < 0.80;
                double bestScore = Double.NEGATIVE_INFINITY;
                double bestX = 0.0;
                double bestZ = 0.0;
                int bestIndex = -1;
                TectonicPlateGenerator.Sample bestSample = null;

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

                    if (target > bestScore) {
                        bestScore = target;
                        bestX = x;
                        bestZ = z;
                        bestIndex = i;
                        bestSample = sample;
                    }
                }

                // Match the production fallback threshold.
                if (bestScore < 0.025 || bestSample == null) continue;

                double tx = -bestSample.boundaryNormalZ();
                double tz = bestSample.boundaryNormalX();

                // Match production tangent canonicalization.
                if (tx < 0.0 || (tx == 0.0 && tz < 0.0)) {
                    tx = -tx;
                    tz = -tz;
                }

                Stability stability = measure(
                    tectonics, bestX, bestZ, tx, tz, trench
                );

                results.add(new AnchorResult(
                    worldSeed, cx, cz, trench, bestIndex,
                    bestX, bestZ, bestScore,
                    bestSample.boundaryFactor(), stability
                ));
            }
        }

        return results;
    }

    private static Stability measure(
            TectonicPlateGenerator generator,
            double x, double z,
            double tx, double tz,
            boolean trench) {

        TectonicPlateGenerator.Sample center =
            generator.sample((int) Math.round(x), (int) Math.round(z));

        double centerNx = center.boundaryNormalX();
        double centerNz = center.boundaryNormalZ();

        int total = 0;
        int targetActive = 0;
        int boundaryActive = 0;
        int oppositeActive = 0;
        int mixedActive = 0;

        double targetSum = 0.0;
        double maxTurn = 0.0;

        for (double along : ALONG_KM) {
            for (double across : ACROSS_KM) {
                double px = x + tx * along * 1000.0
                    - tz * across * 1000.0;
                double pz = z + tz * along * 1000.0
                    + tx * across * 1000.0;

                TectonicPlateGenerator.Sample sample =
                    generator.sample(
                        (int) Math.round(px),
                        (int) Math.round(pz)
                    );

                double target = trench
                    ? sample.trenchFactor()
                    : sample.ridgeFactor();

                double opposite = trench
                    ? sample.ridgeFactor()
                    : sample.trenchFactor();

                total++;
                targetSum += target;

                if (sample.boundaryFactor() >= 0.20) {
                    boundaryActive++;
                }
                if (target >= 0.10) {
                    targetActive++;

                    double dot = Math.abs(
                        centerNx * sample.boundaryNormalX()
                        + centerNz * sample.boundaryNormalZ()
                    );
                    dot = Math.max(0.0, Math.min(1.0, dot));

                    double angle = Math.toDegrees(Math.acos(dot));
                    maxTurn = Math.max(maxTurn, angle);
                }
                if (opposite >= 0.10) oppositeActive++;
                if (target >= 0.10 && opposite >= 0.10) mixedActive++;
            }
        }

        return new Stability(
            (double) targetActive / total,
            (double) boundaryActive / total,
            (double) oppositeActive / total,
            (double) mixedActive / total,
            targetSum / total,
            maxTurn
        );
    }

    private static void printStats(String label, List<AnchorResult> list) {
        System.out.println("\n--- " + label + " ---");
        if (list.isEmpty()) {
            System.out.println("No valid anchors.");
            return;
        }

        List<Double> coverage = new ArrayList<>();
        List<Double> turns = new ArrayList<>();
        List<Double> boundary = new ArrayList<>();
        List<Double> opposite = new ArrayList<>();
        List<Double> mixed = new ArrayList<>();
        List<Double> means = new ArrayList<>();

        int weakCoverage = 0;
        int unstable = 0;
        int severe = 0;

        for (AnchorResult r : list) {
            Stability s = r.stability();
            coverage.add(s.targetCoverage());
            turns.add(s.maxTargetTurn());
            boundary.add(s.boundaryCoverage());
            opposite.add(s.oppositeCoverage());
            mixed.add(s.mixedCoverage());
            means.add(s.meanTarget());

            if (s.targetCoverage() < 0.50) weakCoverage++;
            if (s.maxTargetTurn() > 35.0) unstable++;
            if (s.maxTargetTurn() > 55.0) severe++;
        }

        System.out.printf("Valid anchors=%d%n", list.size());
        System.out.printf(
            "Weak coverage (<50%%)=%d | unstable turn (>35deg)=%d"
            + " | severe turn (>55deg)=%d%n",
            weakCoverage, unstable, severe
        );
        System.out.printf(
            "Target coverage: mean=%.3f median=%.3f p90=%.3f%n",
            mean(coverage), percentile(coverage, 0.50),
            percentile(coverage, 0.90)
        );
        System.out.printf(
            "Max normal turn: median=%.1fdeg p90=%.1fdeg max=%.1fdeg%n",
            percentile(turns, 0.50), percentile(turns, 0.90),
            maximum(turns)
        );
        System.out.printf(
            "Boundary coverage mean=%.3f | opposite-motion coverage=%.3f"
            + " | mixed-motion coverage=%.3f | mean target=%.3f%n",
            mean(boundary), mean(opposite), mean(mixed), mean(means)
        );
    }

    private static void printWorst(String label, List<AnchorResult> list) {
        System.out.println("\n" + label);
        list.stream()
            .sorted(Comparator.comparingDouble(
                (AnchorResult r) -> r.stability().maxTargetTurn()
            ).reversed())
            .limit(12)
            .forEach(r -> {
                Stability s = r.stability();
                System.out.printf(
                    " seed=%d cell=(%d,%d) candidate=%d"
                    + " score=%.3f boundary=%.3f"
                    + " coverage=%.2f turn=%.1fdeg"
                    + " opposite=%.2f mixed=%.2f"
                    + " pos=(%.0f,%.0f)%n",
                    r.seed(), r.cellX(), r.cellZ(), r.candidate(),
                    r.score(), r.boundary(),
                    s.targetCoverage(), s.maxTargetTurn(),
                    s.oppositeCoverage(), s.mixedCoverage(),
                    r.x(), r.z()
                );
            });
    }

    private static double mean(List<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue)
            .average().orElse(0.0);
    }

    private static double maximum(List<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue)
            .max().orElse(0.0);
    }

    private static double percentile(List<Double> values, double p) {
        if (values.isEmpty()) return 0.0;
        List<Double> sorted = new ArrayList<>(values);
        sorted.sort(Double::compareTo);
        int index = (int) Math.ceil(p * sorted.size()) - 1;
        index = Math.max(0, Math.min(index, sorted.size() - 1));
        return sorted.get(index);
    }

    private static long hash(long base, long x, long z) {
        return mix64(
            base
            ^ (x * 0x9E3779B97F4A7C15L)
            ^ (z * 0xC2B2AE3D27D4EB4FL)
        );
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    private static double unit(long value) {
        return (value >>> 11) * 0x1.0p-53;
    }

    private record Stability(
        double targetCoverage,
        double boundaryCoverage,
        double oppositeCoverage,
        double mixedCoverage,
        double meanTarget,
        double maxTargetTurn
    ) {}

    private record AnchorResult(
        long seed, long cellX, long cellZ,
        boolean trench, int candidate,
        double x, double z, double score, double boundary,
        Stability stability
    ) {}
}