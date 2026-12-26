package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class IslandAnchorDistributionSurvey {
    private static final long CELL_SALT = 0x243F6A8885A308D3L;
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;
    private static final long TECTONIC_SALT = 0x6A09E667F3BCC909L;

    private static final int GRID_RADIUS = 40;

    private static final long[] SEEDS = {
        123456789L,
        987654321L,
        20261112L,
        8675309L,
        314159265L
    };

    private IslandAnchorDistributionSurvey() {}

    public static void main(String[] args) {
        GeographyConfig config = GeographyConfig.defaults();

        double islandSize = config.islandSizeKm() * 1000.0;
        double cellSize = islandSize * 2.8;

        Stats total = new Stats();

        System.out.println("ISLAND ANCHOR DISTRIBUTION SURVEY");
        System.out.printf(
            "Grid: %dx%d cells | cellSize=%.0f km | seeds=%d%n",
            GRID_RADIUS * 2 + 1,
            GRID_RADIUS * 2 + 1,
            cellSize / 1000.0,
            SEEDS.length
        );

        for (long worldSeed : SEEDS) {
            Stats stats = survey(worldSeed, config, cellSize);
            stats.print("SEED " + worldSeed);
            total.merge(stats);
        }

        total.print("COMBINED");
        System.out.println("\nISLAND DISTRIBUTION SURVEY COMPLETE");
    }

    private static Stats survey(
            long worldSeed,
            GeographyConfig config,
            double cellSize
    ) {
        GeographyEngine engine = new GeographyEngine(worldSeed, config);

        long islandSeed = engine.seeds().islandSeed();
        long oceanSeed = engine.seeds().oceanSeed();

        TectonicPlateGenerator tectonics =
            new TectonicPlateGenerator(
                oceanSeed ^ TECTONIC_SALT,
                config.oceanBasinSizeKm() * 1000.0 * 0.62
            );

        Stats stats = new Stats();

        for (long cz = -GRID_RADIUS; cz <= GRID_RADIUS; cz++) {
            for (long cx = -GRID_RADIUS; cx <= GRID_RADIUS; cx++) {

                stats.totalCells++;

                // Exactly matches IslandGenerator.sample().
                long cellHash = hash(
                    islandSeed ^ CELL_SALT,
                    cx,
                    cz
                );

                if (unit(cellHash) >= config.islandDensity()) {
                    continue;
                }

                stats.generatedCells++;

                long shapeHash = hash(
                    cellHash ^ SHAPE_SALT,
                    cx,
                    cz
                );

                double mode = unit(hash(
                    shapeHash ^ MODE_SALT,
                    cx,
                    cz
                ));

                if (mode < 0.50) {
                    stats.hotspot++;
                    continue;
                }

                boolean trench = mode < 0.80;

                if (trench) {
                    stats.trenchRequested++;
                } else {
                    stats.ridgeRequested++;
                }

                double bestScore = Double.NEGATIVE_INFINITY;
                double bestBoundary = 0.0;
                int bestCandidate = -1;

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
                        bestBoundary = sample.boundaryFactor();
                        bestCandidate = i;
                    }
                }

                stats.recordTectonic(
                    trench,
                    bestScore,
                    bestBoundary,
                    bestCandidate
                );
            }
        }

        return stats;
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

    private static double unit(long value) {
        return (value >>> 11) * 0x1.0p-53;
    }

    private static final class Stats {
        long totalCells;
        long generatedCells;
        long hotspot;

        long trenchRequested;
        long ridgeRequested;

        long trenchValid;
        long ridgeValid;
        long trenchFallback;
        long ridgeFallback;

        long weak;
        long moderate;
        long strong;

        double scoreSum;
        double boundarySum;

        double minScore = Double.POSITIVE_INFINITY;
        double maxScore = Double.NEGATIVE_INFINITY;

        final List<Double> scores = new ArrayList<>();
        final List<Double> fallbackScores = new ArrayList<>();

        void recordTectonic(
                boolean trench,
                double score,
                double boundary,
                int candidate
        ) {
            boolean fallback = score < 0.025;

            if (trench) {
                if (fallback) trenchFallback++;
                else trenchValid++;
            } else {
                if (fallback) ridgeFallback++;
                else ridgeValid++;
            }

            if (fallback) {
                fallbackScores.add(score);
                return;
            }

            scores.add(score);
            scoreSum += score;
            boundarySum += boundary;

            minScore = Math.min(minScore, score);
            maxScore = Math.max(maxScore, score);

            if (score < 0.10) weak++;
            else if (score < 0.50) moderate++;
            else strong++;
        }

        void merge(Stats other) {
            totalCells += other.totalCells;
            generatedCells += other.generatedCells;
            hotspot += other.hotspot;

            trenchRequested += other.trenchRequested;
            ridgeRequested += other.ridgeRequested;

            trenchValid += other.trenchValid;
            ridgeValid += other.ridgeValid;
            trenchFallback += other.trenchFallback;
            ridgeFallback += other.ridgeFallback;

            weak += other.weak;
            moderate += other.moderate;
            strong += other.strong;

            scoreSum += other.scoreSum;
            boundarySum += other.boundarySum;

            scores.addAll(other.scores);
            fallbackScores.addAll(other.fallbackScores);

            if (!other.scores.isEmpty()) {
                minScore = Math.min(minScore, other.minScore);
                maxScore = Math.max(maxScore, other.maxScore);
            }
        }

        void print(String label) {
            long requested = trenchRequested + ridgeRequested;
            long valid = trenchValid + ridgeValid;
            long fallback = trenchFallback + ridgeFallback;

            System.out.println("\n--- " + label + " ---");

            System.out.printf(
                "Cells: total=%d generated=%d density=%.3f%n",
                totalCells,
                generatedCells,
                ratio(generatedCells, totalCells)
            );

            System.out.printf(
                "Modes: hotspot=%d (%.2f%%), trench=%d (%.2f%%), "
                + "ridge=%d (%.2f%%)%n",
                hotspot, percent(hotspot, generatedCells),
                trenchRequested, percent(trenchRequested, generatedCells),
                ridgeRequested, percent(ridgeRequested, generatedCells)
            );

            System.out.printf(
                "Tectonic selection: requested=%d valid=%d "
                + "(%.2f%%) fallback=%d (%.2f%%)%n",
                requested,
                valid,
                percent(valid, requested),
                fallback,
                percent(fallback, requested)
            );

            System.out.printf(
                "Trench: valid=%d fallback=%d | Ridge: valid=%d fallback=%d%n",
                trenchValid, trenchFallback,
                ridgeValid, ridgeFallback
            );

            System.out.printf(
                "Valid anchor strength: weak=%.2f%% (%d), "
                + "moderate=%.2f%% (%d), strong=%.2f%% (%d)%n",
                percent(weak, valid), weak,
                percent(moderate, valid), moderate,
                percent(strong, valid), strong
            );

            if (!scores.isEmpty()) {
                Collections.sort(scores);

                System.out.printf(
                    "Valid score: min=%.4f median=%.4f "
                    + "p90=%.4f max=%.4f mean=%.4f%n",
                    minScore,
                    percentile(scores, 0.50),
                    percentile(scores, 0.90),
                    maxScore,
                    scoreSum / scores.size()
                );

                System.out.printf(
                    "Mean boundary factor of valid anchors=%.4f%n",
                    boundarySum / scores.size()
                );
            }

            if (!fallbackScores.isEmpty()) {
                Collections.sort(fallbackScores);

                System.out.printf(
                    "Fallback best-score: min=%.4f median=%.4f "
                    + "p90=%.4f max=%.4f%n",
                    fallbackScores.get(0),
                    percentile(fallbackScores, 0.50),
                    percentile(fallbackScores, 0.90),
                    fallbackScores.get(fallbackScores.size() - 1)
                );
            }
        }

        private static double ratio(long a, long b) {
            return b == 0 ? 0.0 : (double) a / b;
        }

        private static double percent(long a, long b) {
            return b == 0 ? 0.0 : 100.0 * a / b;
        }

        private static double percentile(List<Double> values, double p) {
            if (values.isEmpty()) return 0.0;

            int index = (int) Math.ceil(p * values.size()) - 1;
            index = Math.max(0, Math.min(index, values.size() - 1));

            return values.get(index);
        }
    }
}