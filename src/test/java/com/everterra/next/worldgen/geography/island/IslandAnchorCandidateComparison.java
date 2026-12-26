package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Compares the production "highest center targetFactor" anchor choice against
 * the local tectonic-field quality of every one of the 24 candidates.
 *
 * Diagnostic only: does not modify production generators.
 */
public final class IslandAnchorCandidateComparison {
    private static final long CELL_SALT = 0x243F6A8885A308D3L;
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;
    private static final long TECTONIC_SALT = 0x6A09E667F3BCC909L;
    private static final long[] SEEDS = {
        123456789L, 987654321L, 20261112L, 8675309L, 314159265L
    };

    private static final int CANDIDATE_COUNT = 24;
    private static final int ALONG_MIN = -75;
    private static final int ALONG_MAX = 75;
    private static final int ALONG_STEP = 25;
    private static final int ACROSS_MIN = -40;
    private static final int ACROSS_MAX = 40;
    private static final int ACROSS_STEP = 20;
    private static final double ACCEPT_THRESHOLD = 0.025;
    private static final int SPATIAL_BINS = 9;
    private static final int SPATIAL_TILE_COUNT = SPATIAL_BINS * SPATIAL_BINS;

    private IslandAnchorCandidateComparison() {}

    public static void main(String[] args) {
        GeographyConfig config = GeographyConfig.defaults();
        double cellSize = config.islandSizeKm() * 1000.0 * 2.8;

        System.out.println("ISLAND ANCHOR: ALL-24 CANDIDATE COMPARISON");
        System.out.println("Local grid: along -75..75km / 25km, across -40..40km / 20km");
        System.out.println("Acceptance threshold: " + ACCEPT_THRESHOLD);
        System.out.println("Neighborhood ranking: target coverage, mean target, lower max normal turn");
        System.out.println("No production source is modified.");

        Totals grand = new Totals();
        for (long seed : SEEDS) {
            Totals totals = surveySeed(seed, config, cellSize);
            grand.add(totals);
            printTotals("SEED " + seed, totals);
            printSpatialThresholdSummary("SEED " + seed, totals);
        }
        printTotals("ALL SEEDS", grand);
        printThresholdSummary(grand);
        printModeThresholdSummary(grand);
        printSpatialThresholdSummary("ALL SEEDS", grand);
        System.out.println("\nCOMPARISON COMPLETE");
    }

    private static Totals surveySeed(
            long worldSeed, GeographyConfig config, double cellSize) {
        GeographyEngine engine = new GeographyEngine(worldSeed, config);
        long islandSeed = engine.seeds().islandSeed();
        TectonicPlateGenerator gen = new TectonicPlateGenerator(
            engine.seeds().oceanSeed() ^ TECTONIC_SALT,
            config.oceanBasinSizeKm() * 1000.0 * 0.62
        );

        Totals totals = new Totals();

        for (long cz = -40; cz <= 40; cz++) {
            for (long cx = -40; cx <= 40; cx++) {
                long cellHash = hash(islandSeed ^ CELL_SALT, cx, cz);
                if (unit(cellHash) >= config.islandDensity()) {
                    continue;
                }

                long shapeHash = hash(cellHash ^ SHAPE_SALT, cx, cz);
                double mode = unit(hash(shapeHash ^ MODE_SALT, cx, cz));
                if (mode < 0.50) {
                    continue; // hotspot cells do not run tectonic selection
                }

                boolean trench = mode < 0.80;
                List<Candidate> candidates = new ArrayList<>(CANDIDATE_COUNT);

                for (int i = 0; i < CANDIDATE_COUNT; i++) {
                    long candidateHash = hash(
                        shapeHash ^ CANDIDATE_SALT, cx + i, cz - i
                    );
                    double x = (
                        cx + 0.08 + unit(candidateHash) * 0.84
                    ) * cellSize;
                    double z = (
                        cz + 0.08 + unit(
                            candidateHash ^ 0x9E3779B97F4A7C15L
                        ) * 0.84
                    ) * cellSize;

                    TectonicPlateGenerator.Sample center =
                        gen.sample((int) Math.round(x), (int) Math.round(z));
                    double score = target(center, trench);
                    candidates.add(measure(gen, i, x, z, center, score, trench));
                }

                Candidate production = candidates.stream()
                    .max(Comparator.comparingDouble(Candidate::centerScore))
                    .orElseThrow();

                for (int i = 0; i < totals.thresholdTotals.length; i++) {
                    totals.thresholdTotals[i].add(production, cx, cz);
                    if (trench) {
                        totals.trenchThresholdTotals[i].add(production, cx, cz);
                    } else {
                        totals.ridgeThresholdTotals[i].add(production, cx, cz);
                    }
                }

                Candidate bestLocal = candidates.stream()
                    .filter(c -> c.centerScore >= ACCEPT_THRESHOLD)
                    .max(IslandAnchorCandidateComparison::compareLocalQuality)
                    .orElse(null);

                Candidate bestCoverage = candidates.stream()
                    .filter(c -> c.centerScore >= ACCEPT_THRESHOLD)
                    .max(Comparator.comparingDouble(Candidate::targetCoverage))
                    .orElse(null);

                Candidate bestRejectedCoverage = candidates.stream()
                    .filter(c -> c.centerScore < ACCEPT_THRESHOLD)
                    .max(Comparator.comparingDouble(Candidate::targetCoverage))
                    .orElse(null);

                totals.cells++;
                totals.candidateEvaluations += candidates.size();

                long accepted = candidates.stream()
                    .filter(c -> c.centerScore >= ACCEPT_THRESHOLD).count();
                totals.acceptedCandidateCount += accepted;
                if (accepted > 0) {
                    totals.cellsWithAcceptedCandidate++;
                    totals.productionAccepted++;
                    totals.productionCoverage += production.targetCoverage;
                    totals.productionMeanTarget += production.meanTarget;
                    totals.productionBoundaryCoverage += production.boundaryCoverage;
                    totals.productionOppositeCoverage += production.oppositeCoverage;
                    totals.productionMaxTurn += production.maxTurn;
                    totals.productionCenterScore += production.centerScore;

                    if (bestLocal != null) {
                        totals.bestLocalCoverage += bestLocal.targetCoverage;
                        totals.bestLocalMeanTarget += bestLocal.meanTarget;
                        totals.bestLocalBoundaryCoverage += bestLocal.boundaryCoverage;
                        totals.bestLocalOppositeCoverage += bestLocal.oppositeCoverage;
                        totals.bestLocalMaxTurn += bestLocal.maxTurn;
                        totals.bestLocalCenterScore += bestLocal.centerScore;

                        if (bestLocal.index != production.index) {
                            totals.localWouldChooseDifferent++;
                        }
                        if (bestLocal.targetCoverage > production.targetCoverage + 1.0e-9) {
                            totals.localHasBetterCoverage++;
                        }
                        if (bestLocal.maxTurn + 1.0e-9 < production.maxTurn) {
                            totals.localHasLowerTurn++;
                        }
                    }

                    if (production.targetCoverage < 0.50) {
                        totals.productionWeakCoverage++;
                        totals.weakCoverageCells++;

                        totals.weakInnerCoverage += production.innerCoverage;
                        totals.weakInnerTarget += production.innerTarget;
                        totals.weakInnerBoundary += production.innerBoundary;
                        totals.weakMiddleCoverage += production.middleCoverage;
                        totals.weakMiddleTarget += production.middleTarget;
                        totals.weakMiddleBoundary += production.middleBoundary;
                        totals.weakOuterCoverage += production.outerCoverage;
                        totals.weakOuterTarget += production.outerTarget;
                        totals.weakOuterBoundary += production.outerBoundary;

                        totals.weakInnerOpposite += production.innerOpposite;
                        totals.weakInnerTransform += production.innerTransform;
                        totals.weakInnerTransformCoverage += production.innerTransformCoverage;
                        totals.weakMiddleOpposite += production.middleOpposite;
                        totals.weakMiddleTransform += production.middleTransform;
                        totals.weakMiddleTransformCoverage += production.middleTransformCoverage;
                        totals.weakOuterOpposite += production.outerOpposite;
                        totals.weakOuterTransform += production.outerTransform;
                        totals.weakOuterTransformCoverage += production.outerTransformCoverage;

                        if (bestCoverage != null) {
                            double gain = bestCoverage.targetCoverage
                                - production.targetCoverage;

                            totals.weakBestCoverageGain += gain;
                            totals.weakMeanTargetGain +=
                                bestCoverage.meanTarget - production.meanTarget;
                            totals.weakTurnGain +=
                                production.maxTurn - bestCoverage.maxTurn;
                            totals.weakCenterScoreLoss +=
                                production.centerScore - bestCoverage.centerScore;

                            if (gain >= 0.05) {
                                totals.weakGainAtLeast005++;
                            }
                            if (gain >= 0.10) {
                                totals.weakGainAtLeast010++;
                            }
                            if (bestCoverage.index != production.index) {
                                totals.weakHasDifferentBestCoverage++;
                            }
                        }

                        if (bestRejectedCoverage != null) {
                            double rejectedGain =
                                bestRejectedCoverage.targetCoverage
                                - production.targetCoverage;

                            totals.weakRejectedCells++;
                            totals.weakRejectedCoverageGain += rejectedGain;
                            totals.weakRejectedMeanTargetChange +=
                                bestRejectedCoverage.meanTarget - production.meanTarget;
                            totals.weakRejectedTurnReduction +=
                                production.maxTurn - bestRejectedCoverage.maxTurn;
                            totals.weakRejectedCenterScoreGap +=
                                production.centerScore - bestRejectedCoverage.centerScore;

                            if (rejectedGain > 1.0e-9) {
                                totals.weakRejectedBetterCoverage++;
                            }
                            if (rejectedGain >= 0.05) {
                                totals.weakRejectedGainAtLeast005++;
                            }
                            if (rejectedGain >= 0.10) {
                                totals.weakRejectedGainAtLeast010++;
                            }
                        }
                    }
                    if (production.maxTurn > 35.0) {
                        totals.productionUnstableTurn++;
                    }
                } else {
                    totals.cellsFallback++;
                }
            }
        }
        return totals;
    }

    private static Candidate measure(
            TectonicPlateGenerator gen, int index,
            double x, double z, TectonicPlateGenerator.Sample center,
            double centerScore, boolean trench) {
        double tx = -center.boundaryNormalZ();
        double tz = center.boundaryNormalX();
        if (tx < 0.0 || (tx == 0.0 && tz < 0.0)) {
            tx = -tx;
            tz = -tz;
        }

        int total = 0;
        int targetActive = 0;
        int boundaryActive = 0;
        int oppositeActive = 0;
        int mixedActive = 0;
        double targetSum = 0.0;
        double maxTurn = 0.0;
        int[] zoneCounts = new int[3];
        int[] zoneActive = new int[3];
        double[] zoneTargetSums = new double[3];
        double[] zoneBoundarySums = new double[3];
        double[] zoneOppositeSums = new double[3];
        double[] zoneTransformSums = new double[3];
        int[] zoneTransformActive = new int[3];

        for (int along = ALONG_MIN; along <= ALONG_MAX; along += ALONG_STEP) {
            for (int across = ACROSS_MIN; across <= ACROSS_MAX; across += ACROSS_STEP) {
                double px = x + tx * along * 1000.0 - tz * across * 1000.0;
                double pz = z + tz * along * 1000.0 + tx * across * 1000.0;
                TectonicPlateGenerator.Sample s =
                    gen.sample((int) Math.round(px), (int) Math.round(pz));

                double target = target(s, trench);
                double opposite = target(s, !trench);
                total++;
                targetSum += target;

                double distance = Math.hypot(along, across);
                int zone = distance <= 30.0 ? 0 : distance <= 60.0 ? 1 : 2;
                zoneCounts[zone]++;
                zoneTargetSums[zone] += target;
                zoneBoundarySums[zone] += s.boundaryFactor();
                zoneOppositeSums[zone] += opposite;
                zoneTransformSums[zone] += s.transformFactor();
                if (s.transformFactor() >= 0.10) {
                    zoneTransformActive[zone]++;
                }
                if (target >= 0.10) {
                    zoneActive[zone]++;
                }

                if (target >= 0.10) {
                    targetActive++;
                    maxTurn = Math.max(maxTurn, angleBetween(
                        center.boundaryNormalX(), center.boundaryNormalZ(),
                        s.boundaryNormalX(), s.boundaryNormalZ()
                    ));
                }
                if (s.boundaryFactor() >= 0.20) boundaryActive++;
                if (opposite >= 0.10) oppositeActive++;
                if (target >= 0.10 && opposite >= 0.10) mixedActive++;
            }
        }

        return new Candidate(
            index, centerScore,
            targetActive / (double) total,
            targetSum / total,
            boundaryActive / (double) total,
            oppositeActive / (double) total,
            mixedActive / (double) total,
            maxTurn,
            zoneActive[0] / (double) zoneCounts[0],
            zoneTargetSums[0] / zoneCounts[0],
            zoneBoundarySums[0] / zoneCounts[0],
            zoneActive[1] / (double) zoneCounts[1],
            zoneTargetSums[1] / zoneCounts[1],
            zoneBoundarySums[1] / zoneCounts[1],
            zoneActive[2] / (double) zoneCounts[2],
            zoneTargetSums[2] / zoneCounts[2],
            zoneBoundarySums[2] / zoneCounts[2],
            zoneOppositeSums[0] / zoneCounts[0],
            zoneTransformSums[0] / zoneCounts[0],
            zoneTransformActive[0] / (double) zoneCounts[0],
            zoneOppositeSums[1] / zoneCounts[1],
            zoneTransformSums[1] / zoneCounts[1],
            zoneTransformActive[1] / (double) zoneCounts[1],
            zoneOppositeSums[2] / zoneCounts[2],
            zoneTransformSums[2] / zoneCounts[2],
            zoneTransformActive[2] / (double) zoneCounts[2]
        );
    }

    private static int compareLocalQuality(Candidate a, Candidate b) {
        int c = Double.compare(a.targetCoverage, b.targetCoverage);
        if (c != 0) return c;
        c = Double.compare(a.meanTarget, b.meanTarget);
        if (c != 0) return c;
        return Double.compare(b.maxTurn, a.maxTurn); // lower turn wins
    }

    private static double target(TectonicPlateGenerator.Sample s, boolean trench) {
        return trench ? s.trenchFactor() : s.ridgeFactor();
    }

    private static double angleBetween(
            double ax, double az, double bx, double bz) {
        double dot = Math.abs(ax * bx + az * bz);
        return Math.toDegrees(Math.acos(
            Math.max(0.0, Math.min(1.0, dot))
        ));
    }

    private static long hash(long base, long x, long z) {
        return mix64(base
            ^ (x * 0x9E3779B97F4A7C15L)
            ^ (z * 0xC2B2AE3D27D4EB4FL));
    }

    private static long mix64(long v) {
        v = (v ^ (v >>> 30)) * 0xBF58476D1CE4E5B9L;
        v = (v ^ (v >>> 27)) * 0x94D049BB133111EBL;
        return v ^ (v >>> 31);
    }

    private static double unit(long v) {
        return (v >>> 11) * 0x1.0p-53;
    }

    private static void printTotals(String label, Totals t) {
        System.out.println("\n--- " + label + " ---");
        System.out.printf(
            "tectonicCells=%d | acceptedCells=%d | fallbackCells=%d | "
            + "acceptedCandidates=%d / evaluated=%d%n",
            t.cells, t.cellsWithAcceptedCandidate, t.cellsFallback,
            t.acceptedCandidateCount, t.candidateEvaluations
        );
        if (t.productionAccepted == 0) {
            System.out.println("No accepted tectonic anchors.");
            return;
        }
        double n = t.productionAccepted;
        System.out.printf(
            "PRODUCTION winner: centerScore=%.3f coverage=%.3f "
            + "meanTarget=%.3f boundaryCoverage=%.3f opposite=%.3f "
            + "maxTurn=%.2fdeg%n",
            t.productionCenterScore / n,
            t.productionCoverage / n,
            t.productionMeanTarget / n,
            t.productionBoundaryCoverage / n,
            t.productionOppositeCoverage / n,
            t.productionMaxTurn / n
        );
        System.out.printf(
            "BEST LOCAL candidate: centerScore=%.3f coverage=%.3f "
            + "meanTarget=%.3f boundaryCoverage=%.3f opposite=%.3f "
            + "maxTurn=%.2fdeg%n",
            t.bestLocalCenterScore / n,
            t.bestLocalCoverage / n,
            t.bestLocalMeanTarget / n,
            t.bestLocalBoundaryCoverage / n,
            t.bestLocalOppositeCoverage / n,
            t.bestLocalMaxTurn / n
        );
        System.out.printf(
            "Local alternative differs=%d (%.1f%%) | better coverage=%d "
            + "| lower maxTurn=%d | production weak coverage(<0.50)=%d "
            + "| production unstable turn(>35deg)=%d%n",
            t.localWouldChooseDifferent,
            100.0 * t.localWouldChooseDifferent / n,
            t.localHasBetterCoverage,
            t.localHasLowerTurn,
            t.productionWeakCoverage,
            t.productionUnstableTurn
        );

        if (t.weakCoverageCells > 0) {
            double weakN = t.weakCoverageCells;
            System.out.printf(
                "WEAK CELL ANALYSIS: count=%d | different best-coverage candidate=%d "
                + "| gain >=0.05=%d | gain >=0.10=%d%n",
                t.weakCoverageCells,
                t.weakHasDifferentBestCoverage,
                t.weakGainAtLeast005,
                t.weakGainAtLeast010
            );
            System.out.printf(
                "WEAK CELL AVERAGES: best coverage gain=%.3f "
                + "| mean target change=%+.3f | normal turn reduction=%+.2fdeg "
                + "| center score loss=%.3f%n",
                t.weakBestCoverageGain / weakN,
                t.weakMeanTargetGain / weakN,
                t.weakTurnGain / weakN,
                t.weakCenterScoreLoss / weakN
            );

            System.out.printf(
                "WEAK FIELD INNER <=30km: targetMean=%.3f | coverage=%.3f | boundary=%.3f%n",
                t.weakInnerTarget / weakN,
                t.weakInnerCoverage / weakN,
                t.weakInnerBoundary / weakN
            );
            System.out.printf(
                "WEAK FIELD MIDDLE 30-60km: targetMean=%.3f | coverage=%.3f | boundary=%.3f%n",
                t.weakMiddleTarget / weakN,
                t.weakMiddleCoverage / weakN,
                t.weakMiddleBoundary / weakN
            );
            System.out.printf(
                "WEAK FIELD OUTER >60km: targetMean=%.3f | coverage=%.3f | boundary=%.3f%n",
                t.weakOuterTarget / weakN,
                t.weakOuterCoverage / weakN,
                t.weakOuterBoundary / weakN
            );

            System.out.printf(
                "WEAK INNER: target=%.3f | opposite=%.3f | transform=%.3f "
                + "| transformCoverage=%.3f%n",
                t.weakInnerTarget / weakN,
                t.weakInnerOpposite / weakN,
                t.weakInnerTransform / weakN,
                t.weakInnerTransformCoverage / weakN
            );
            System.out.printf(
                "WEAK MIDDLE: target=%.3f | opposite=%.3f | transform=%.3f "
                + "| transformCoverage=%.3f%n",
                t.weakMiddleTarget / weakN,
                t.weakMiddleOpposite / weakN,
                t.weakMiddleTransform / weakN,
                t.weakMiddleTransformCoverage / weakN
            );
            System.out.printf(
                "WEAK OUTER: target=%.3f | opposite=%.3f | transform=%.3f "
                + "| transformCoverage=%.3f%n",
                t.weakOuterTarget / weakN,
                t.weakOuterOpposite / weakN,
                t.weakOuterTransform / weakN,
                t.weakOuterTransformCoverage / weakN
            );

            if (t.weakRejectedCells > 0) {
                double rejectedN = t.weakRejectedCells;
                System.out.printf(
                    "REJECTED CANDIDATE ANALYSIS: weak cells=%d "
                    + "| better coverage than production=%d "
                    + "| gain >=0.05=%d | gain >=0.10=%d%n",
                    t.weakRejectedCells,
                    t.weakRejectedBetterCoverage,
                    t.weakRejectedGainAtLeast005,
                    t.weakRejectedGainAtLeast010
                );
                System.out.printf(
                    "BEST REJECTED AVERAGES: coverage change=%+.3f "
                    + "| mean target change=%+.3f "
                    + "| normal turn reduction=%+.2fdeg "
                    + "| center score gap=%.3f%n",
                    t.weakRejectedCoverageGain / rejectedN,
                    t.weakRejectedMeanTargetChange / rejectedN,
                    t.weakRejectedTurnReduction / rejectedN,
                    t.weakRejectedCenterScoreGap / rejectedN
                );
            }
        }
    }

    private static void printModeThresholdSummary(Totals totals) {
        System.out.println("\n--- THRESHOLD BY TECTONIC MODE: ALL SEEDS ---");

        for (int i = 0; i < totals.thresholdTotals.length; i++) {
            ThresholdTotals t = totals.trenchThresholdTotals[i];
            ThresholdTotals r = totals.ridgeThresholdTotals[i];

            System.out.printf(
                "threshold=%.3f | TRENCH accepted=%d/%d (%.1f%%) "
                + "innerCoverage=%.3f weak=%d unstable=%d "
                + "| RIDGE accepted=%d/%d (%.1f%%) "
                + "innerCoverage=%.3f weak=%d unstable=%d%n",
                t.threshold,
                t.accepted, t.cells,
                100.0 * t.accepted / Math.max(1L, t.cells),
                t.innerCoverage / Math.max(1.0, t.accepted),
                t.weakCoverage, t.unstableTurn,
                r.accepted, r.cells,
                100.0 * r.accepted / Math.max(1L, r.cells),
                r.innerCoverage / Math.max(1.0, r.accepted),
                r.weakCoverage, r.unstableTurn
            );
        }
    }

    private static void printSpatialThresholdSummary(String label, Totals totals) {
        System.out.println("\n--- SPATIAL DISTRIBUTION BY THRESHOLD: " + label + " ---");
        System.out.println("Grid: 9x9 macro-tiles over cell coordinates -40..40.");
        System.out.println("Entropy is normalized; 1.0 means evenly spread across occupied tiles.");
        printSpatialHeatmapSet(label, totals, 0.025);
        printSpatialHeatmapSet(label, totals, 0.075);

        for (int i = 0; i < totals.thresholdTotals.length; i++) {
            ThresholdTotals t = totals.thresholdTotals[i];
            printSpatialLine("ALL", t);
            printSpatialLine("TRENCH", totals.trenchThresholdTotals[i]);
            printSpatialLine("RIDGE", totals.ridgeThresholdTotals[i]);
        }
    }

        private static void printSpatialHeatmapSet(String label, Totals totals, double threshold) {
        ThresholdTotals all = findSpatialThreshold(totals.thresholdTotals, threshold);
        ThresholdTotals trench = findSpatialThreshold(totals.trenchThresholdTotals, threshold);
        ThresholdTotals ridge = findSpatialThreshold(totals.ridgeThresholdTotals, threshold);

        System.out.printf("%n--- ANCHOR HEATMAP: %s | threshold=%.3f ---%n", label, threshold);
        printSpatialHeatmap("ALL", all);
        printSpatialHeatmap("TRENCH", trench);
        printSpatialHeatmap("RIDGE", ridge);
    }

    private static ThresholdTotals findSpatialThreshold(
            ThresholdTotals[] values, double threshold) {
        for (ThresholdTotals value : values) {
            if (Math.abs(value.threshold - threshold) < 1.0E-9) {
                return value;
            }
        }
        throw new IllegalStateException("Missing spatial threshold: " + threshold);
    }

    private static void printSpatialHeatmap(String mode, ThresholdTotals totals) {
        System.out.println(mode + " (Z north-to-south, X west-to-east)");
        System.out.println("       X: 0 1 2 3 4 5 6 7 8");

        for (int z = SPATIAL_BINS - 1; z >= 0; z--) {
            StringBuilder line = new StringBuilder();
            line.append(String.format("    %2d | ", z));

            for (int x = 0; x < SPATIAL_BINS; x++) {
                int index = z * SPATIAL_BINS + x;
                long eligible = totals.tileCells[index];
                long accepted = totals.tileAccepted[index];

                if (eligible == 0) {
                    line.append(' ');
                    continue;
                }

                double rate = (double) accepted / eligible;
                char symbol;

                if (accepted == 0) {
                    symbol = '.';
                } else if (rate < 0.05) {
                    symbol = '1';
                } else if (rate < 0.10) {
                    symbol = '2';
                } else if (rate < 0.20) {
                    symbol = '3';
                } else if (rate < 0.35) {
                    symbol = '4';
                } else {
                    symbol = '5';
                }

                line.append(symbol);
            }

            System.out.println(line);
        }
    }
private static void printSpatialLine(String mode, ThresholdTotals t) {
        int occupied = 0;
        int active = 0;
        double minRate = Double.POSITIVE_INFINITY;
        double maxRate = Double.NEGATIVE_INFINITY;
        double rateSum = 0.0;
        double rateSquaredSum = 0.0;
        double entropy = 0.0;
        long maxTileAccepted = 0;

        for (int i = 0; i < SPATIAL_TILE_COUNT; i++) {
            if (t.tileCells[i] == 0) {
                continue;
            }

            occupied++;
            double rate = (double) t.tileAccepted[i] / t.tileCells[i];
            minRate = Math.min(minRate, rate);
            maxRate = Math.max(maxRate, rate);
            rateSum += rate;
            rateSquaredSum += rate * rate;

            if (t.tileAccepted[i] > 0) {
                active++;
                maxTileAccepted = Math.max(maxTileAccepted, t.tileAccepted[i]);
                double p = (double) t.tileAccepted[i] / Math.max(1L, t.accepted);
                entropy -= p * Math.log(p);
            }
        }

        double meanRate = rateSum / Math.max(1, occupied);
        double variance = Math.max(
            0.0,
            rateSquaredSum / Math.max(1, occupied) - meanRate * meanRate
        );
        double cv = meanRate > 1.0e-12 ? Math.sqrt(variance) / meanRate : 0.0;
        double normalizedEntropy = occupied > 1
            ? entropy / Math.log(occupied)
            : 0.0;
        double maxShare = (double) maxTileAccepted / Math.max(1L, t.accepted);

        System.out.printf(
            "%s threshold=%.3f | accepted=%d fallback=%d | "
            + "occupiedTiles=%d activeTiles=%d | "
            + "tileRate[min=%.3f max=%.3f CV=%.3f] | "
            + "acceptedEntropy=%.3f maxTileShare=%.3f%n",
            mode, t.threshold, t.accepted, t.fallback,
            occupied, active, 
            occupied == 0 ? 0.0 : minRate,
            maxRate == Double.NEGATIVE_INFINITY ? 0.0 : maxRate,
            cv, normalizedEntropy, maxShare
        );
    }

    private static void printThresholdSummary(Totals totals) {
        System.out.println("\n--- THRESHOLD SENSITIVITY: ALL SEEDS ---");
        System.out.println("Threshold is applied to the highest-center-score candidate.");

        for (ThresholdTotals t : totals.thresholdTotals) {
            double accepted = t.accepted;
            double denominator = Math.max(1.0, accepted);

            System.out.printf(
                "threshold=%.3f | accepted=%d (%.1f%%) | fallback=%d "
                + "| avgCenter=%.3f | innerTarget=%.3f | innerCoverage=%.3f "
                + "| innerTransform=%.3f | transformActive=%.3f "
                + "| weakCoverage(<0.50)=%d (%.1f%%) "
                + "| unstableTurn(>35deg)=%d%n",
                t.threshold,
                t.accepted,
                100.0 * t.accepted / Math.max(1L, t.cells),
                t.fallback,
                t.centerScore / denominator,
                t.innerTarget / denominator,
                t.innerCoverage / denominator,
                t.innerTransform / denominator,
                t.innerTransformCoverage / denominator,
                t.weakCoverage,
                100.0 * t.weakCoverage / denominator,
                t.unstableTurn
            );
        }
    }

    private record Candidate(
        int index, double centerScore, double targetCoverage,
        double meanTarget, double boundaryCoverage,
        double oppositeCoverage, double mixedCoverage, double maxTurn,
        double innerCoverage, double innerTarget, double innerBoundary,
        double middleCoverage, double middleTarget, double middleBoundary,
        double outerCoverage, double outerTarget, double outerBoundary,
        double innerOpposite, double innerTransform, double innerTransformCoverage,
        double middleOpposite, double middleTransform, double middleTransformCoverage,
        double outerOpposite, double outerTransform, double outerTransformCoverage
    ) {}

    private static final class ThresholdTotals {
        final double threshold;

        long cells;
        long accepted;
        long fallback;
        long weakCoverage;
        long unstableTurn;

        final long[] tileCells = new long[SPATIAL_TILE_COUNT];
        final long[] tileAccepted = new long[SPATIAL_TILE_COUNT];

        double centerScore;
        double innerTarget;
        double innerCoverage;
        double innerTransform;
        double innerTransformCoverage;

        ThresholdTotals(double threshold) {
            this.threshold = threshold;
        }

        void add(Candidate c, long cx, long cz) {
            cells++;

            int tileX = Math.min(SPATIAL_BINS - 1, (int) ((cx + 40) / 9));
            int tileZ = Math.min(SPATIAL_BINS - 1, (int) ((cz + 40) / 9));
            int tile = tileZ * SPATIAL_BINS + tileX;
            tileCells[tile]++;

            if (c.centerScore < threshold) {
                fallback++;
                return;
            }

            accepted++;
            tileAccepted[tile]++;
            centerScore += c.centerScore;
            innerTarget += c.innerTarget;
            innerCoverage += c.innerCoverage;
            innerTransform += c.innerTransform;
            innerTransformCoverage += c.innerTransformCoverage;

            if (c.targetCoverage < 0.50) weakCoverage++;
            if (c.maxTurn > 35.0) unstableTurn++;
        }

        void merge(ThresholdTotals other) {
            cells += other.cells;
            accepted += other.accepted;
            fallback += other.fallback;
            weakCoverage += other.weakCoverage;
            unstableTurn += other.unstableTurn;

            centerScore += other.centerScore;
            innerTarget += other.innerTarget;
            innerCoverage += other.innerCoverage;
            innerTransform += other.innerTransform;
            innerTransformCoverage += other.innerTransformCoverage;

            for (int i = 0; i < SPATIAL_TILE_COUNT; i++) {
                tileCells[i] += other.tileCells[i];
                tileAccepted[i] += other.tileAccepted[i];
            }
        }
    }

    private static final class Totals {
        final ThresholdTotals[] thresholdTotals = {
            new ThresholdTotals(0.025),
            new ThresholdTotals(0.050),
            new ThresholdTotals(0.075),
            new ThresholdTotals(0.100),
            new ThresholdTotals(0.150),
            new ThresholdTotals(0.200)
        };
        final ThresholdTotals[] trenchThresholdTotals = {
            new ThresholdTotals(0.025),
            new ThresholdTotals(0.050),
            new ThresholdTotals(0.075),
            new ThresholdTotals(0.100),
            new ThresholdTotals(0.150),
            new ThresholdTotals(0.200)
        };
        final ThresholdTotals[] ridgeThresholdTotals = {
            new ThresholdTotals(0.025),
            new ThresholdTotals(0.050),
            new ThresholdTotals(0.075),
            new ThresholdTotals(0.100),
            new ThresholdTotals(0.150),
            new ThresholdTotals(0.200)
        };

        long cells;
        long cellsWithAcceptedCandidate;
        long cellsFallback;
        long candidateEvaluations;
        long acceptedCandidateCount;
        long productionAccepted;
        long localWouldChooseDifferent;
        long localHasBetterCoverage;
        long localHasLowerTurn;
        long productionWeakCoverage;
        long productionUnstableTurn;

        long weakCoverageCells;
        long weakGainAtLeast005;
        long weakGainAtLeast010;
        long weakHasDifferentBestCoverage;

        double weakBestCoverageGain;
        double weakMeanTargetGain;
        double weakTurnGain;
        double weakCenterScoreLoss;

        double weakInnerCoverage, weakInnerTarget, weakInnerBoundary;
        double weakMiddleCoverage, weakMiddleTarget, weakMiddleBoundary;
        double weakOuterCoverage, weakOuterTarget, weakOuterBoundary;

        double weakInnerOpposite, weakInnerTransform, weakInnerTransformCoverage;
        double weakMiddleOpposite, weakMiddleTransform, weakMiddleTransformCoverage;
        double weakOuterOpposite, weakOuterTransform, weakOuterTransformCoverage;

        long weakRejectedCells;
        long weakRejectedBetterCoverage;
        long weakRejectedGainAtLeast005;
        long weakRejectedGainAtLeast010;

        double weakRejectedCoverageGain;
        double weakRejectedMeanTargetChange;
        double weakRejectedTurnReduction;
        double weakRejectedCenterScoreGap;

        double productionCenterScore;
        double productionCoverage;
        double productionMeanTarget;
        double productionBoundaryCoverage;
        double productionOppositeCoverage;
        double productionMaxTurn;

        double bestLocalCenterScore;
        double bestLocalCoverage;
        double bestLocalMeanTarget;
        double bestLocalBoundaryCoverage;
        double bestLocalOppositeCoverage;
        double bestLocalMaxTurn;

        void add(Totals o) {
            for (int i = 0; i < thresholdTotals.length; i++) {
                thresholdTotals[i].merge(o.thresholdTotals[i]);
                trenchThresholdTotals[i].merge(o.trenchThresholdTotals[i]);
                ridgeThresholdTotals[i].merge(o.ridgeThresholdTotals[i]);
            }

            cells += o.cells;
            cellsWithAcceptedCandidate += o.cellsWithAcceptedCandidate;
            cellsFallback += o.cellsFallback;
            candidateEvaluations += o.candidateEvaluations;
            acceptedCandidateCount += o.acceptedCandidateCount;
            productionAccepted += o.productionAccepted;
            localWouldChooseDifferent += o.localWouldChooseDifferent;
            localHasBetterCoverage += o.localHasBetterCoverage;
            localHasLowerTurn += o.localHasLowerTurn;
            productionWeakCoverage += o.productionWeakCoverage;
            productionUnstableTurn += o.productionUnstableTurn;

            weakCoverageCells += o.weakCoverageCells;
            weakGainAtLeast005 += o.weakGainAtLeast005;
            weakGainAtLeast010 += o.weakGainAtLeast010;
            weakHasDifferentBestCoverage += o.weakHasDifferentBestCoverage;

            weakBestCoverageGain += o.weakBestCoverageGain;
            weakMeanTargetGain += o.weakMeanTargetGain;
            weakTurnGain += o.weakTurnGain;
            weakCenterScoreLoss += o.weakCenterScoreLoss;

            weakInnerCoverage += o.weakInnerCoverage;
            weakInnerTarget += o.weakInnerTarget;
            weakInnerBoundary += o.weakInnerBoundary;
            weakMiddleCoverage += o.weakMiddleCoverage;
            weakMiddleTarget += o.weakMiddleTarget;
            weakMiddleBoundary += o.weakMiddleBoundary;
            weakOuterCoverage += o.weakOuterCoverage;
            weakOuterTarget += o.weakOuterTarget;
            weakOuterBoundary += o.weakOuterBoundary;

            weakInnerOpposite += o.weakInnerOpposite;
            weakInnerTransform += o.weakInnerTransform;
            weakInnerTransformCoverage += o.weakInnerTransformCoverage;
            weakMiddleOpposite += o.weakMiddleOpposite;
            weakMiddleTransform += o.weakMiddleTransform;
            weakMiddleTransformCoverage += o.weakMiddleTransformCoverage;
            weakOuterOpposite += o.weakOuterOpposite;
            weakOuterTransform += o.weakOuterTransform;
            weakOuterTransformCoverage += o.weakOuterTransformCoverage;

            weakRejectedCells += o.weakRejectedCells;
            weakRejectedBetterCoverage += o.weakRejectedBetterCoverage;
            weakRejectedGainAtLeast005 += o.weakRejectedGainAtLeast005;
            weakRejectedGainAtLeast010 += o.weakRejectedGainAtLeast010;

            weakRejectedCoverageGain += o.weakRejectedCoverageGain;
            weakRejectedMeanTargetChange += o.weakRejectedMeanTargetChange;
            weakRejectedTurnReduction += o.weakRejectedTurnReduction;
            weakRejectedCenterScoreGap += o.weakRejectedCenterScoreGap;

            productionCenterScore += o.productionCenterScore;
            productionCoverage += o.productionCoverage;
            productionMeanTarget += o.productionMeanTarget;
            productionBoundaryCoverage += o.productionBoundaryCoverage;
            productionOppositeCoverage += o.productionOppositeCoverage;
            productionMaxTurn += o.productionMaxTurn;

            bestLocalCenterScore += o.bestLocalCenterScore;
            bestLocalCoverage += o.bestLocalCoverage;
            bestLocalMeanTarget += o.bestLocalMeanTarget;
            bestLocalBoundaryCoverage += o.bestLocalBoundaryCoverage;
            bestLocalOppositeCoverage += o.bestLocalOppositeCoverage;
            bestLocalMaxTurn += o.bestLocalMaxTurn;
        }
    }
}
