package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.*;

/**
 * V58 - DIRECT WINNER-SWITCH / SCORE-GAP / SPATIAL-DISPLACEMENT DIAGNOSTIC.
 *
 * Diagnostic-only. Reconstructs the V55 candidate population and scoring exactly.
 * It does not modify production code.
 *
 * For every valid anchor:
 *  - computes PRODUCT and alternative-ratio scores for the same 24 candidates;
 *  - records winner identity changes and world-space displacement;
 *  - measures top-1/top-2 score gaps for both scoring rules;
 *  - measures candidate-cloud spatial spread;
 *  - reports displacement conditional on score-gap bands and detailed large jumps.
 */
public final class IslandMacroNetworkExperimentV58 {
    private static final long CELL_SALT = 0x243F6A8885A308D3L;
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;
    private static final long TECTONIC_SALT = 0x6A09E667F3BCC909L;

    private static final long[] SEEDS = {
            123456789L, 987654321L, 20261112L, 8675309L, 314159265L,
            42424242L, 20261120L, 1123581321L, 7654321L, 20261119L
    };
    private static final int CANDIDATES = 24;
    private static final int MIN_CELL = -80, MAX_CELL = 80;
    private static final double VALID_THRESHOLD = 0.025;
    private static final double[] RATIOS = {0.800, 0.900, 1.100, 1.250};
    private static final String[] RATIO_NAMES = {"RATIO_080", "RATIO_090", "RATIO_110", "RATIO_125"};
    private static final double[] GAP_EDGES = {0, 0.001, 0.005, 0.01, 0.02, 0.05, 1.0000001};

    private IslandMacroNetworkExperimentV58() {}

    public static void main(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();
        System.out.println("============================================================");
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V58");
        System.out.println("DIRECT WINNER SWITCH / SCORE GAP / SPATIAL SPREAD");
        System.out.println("Seeds=" + Arrays.toString(SEEDS) + " candidates=" + CANDIDATES);
        System.out.println("Ratios=" + Arrays.toString(RATIOS));
        System.out.println("Gap bands are relative (bestScore-secondScore)/bestScore.");
        System.out.println("Large jump threshold=200km. Diagnostic only; production unchanged.");
        System.out.println("============================================================");

        List<Observation> all = new ArrayList<>();
        for (long seed : SEEDS) {
            List<Observation> seedRows = sample(seed, cfg);
            all.addAll(seedRows);
            System.out.printf(Locale.ROOT, "%nSEED %d anchors=%d%n", seed, seedRows.size());
            for (int r = 0; r < RATIOS.length; r++) {
                printSummary("  " + RATIO_NAMES[r], summarize(seedRows, r));
            }
        }

        System.out.printf("%n========== POOLED SUMMARY | %d anchors ==========%n", all.size());
        for (int r = 0; r < RATIOS.length; r++) {
            Summary s = summarize(all, r);
            printSummary(RATIO_NAMES[r], s);
            printGapBands(all, r);
            printCorrelation(all, r);
            printLargeJumps(all, r, 15);
        }
        System.out.println("\nV58 COMPLETE");
    }

    private static List<Observation> sample(long worldSeed, GeographyConfig cfg) {
        GeographyEngine engine = new GeographyEngine(worldSeed, cfg);
        long islandSeed = engine.seeds().islandSeed();
        TectonicPlateGenerator tect = new TectonicPlateGenerator(
                engine.seeds().oceanSeed() ^ TECTONIC_SALT,
                cfg.oceanBasinSizeKm() * 1000.0 * 0.62);
        double cellSize = cfg.islandSizeKm() * 1000.0 * 2.8;
        List<Observation> out = new ArrayList<>();

        for (long cz = MIN_CELL; cz <= MAX_CELL; cz++) {
            for (long cx = MIN_CELL; cx <= MAX_CELL; cx++) {
                long cellHash = hash(islandSeed ^ CELL_SALT, cx, cz);
                if (unit(cellHash) >= cfg.islandDensity()) continue;
                long shapeHash = hash(cellHash ^ SHAPE_SALT, cx, cz);
                double mode = unit(hash(shapeHash ^ MODE_SALT, cx, cz));
                if (mode < 0.50) continue;
                boolean trench = mode < 0.80;

                Candidate[] candidates = new Candidate[CANDIDATES];
                int productWinner = 0;
                for (int c = 0; c < CANDIDATES; c++) {
                    long hx = hash(shapeHash ^ CANDIDATE_SALT ^ 0xD1B54A32D192ED03L, cx + c, cz - c);
                    long hz = hash(shapeHash ^ CANDIDATE_SALT ^ 0x94D049BB133111EBL, cx + c, cz - c);
                    double x = (cx + 0.08 + unit(hx) * 0.84) * cellSize;
                    double z = (cz + 0.08 + unit(hz) * 0.84) * cellSize;
                    TectonicPlateGenerator.Sample s = tect.sample(
                            (int) Math.round(x), (int) Math.round(z));
                    double boundary = clamp01(s.boundaryFactor());
                    double product = clamp01(trench ? s.trenchFactor() : s.ridgeFactor());
                    double motion = boundary > 1e-12 ? clamp01(product / boundary) : 0.0;
                    candidates[c] = new Candidate(c, x, z, product, boundary, motion);
                    if (c == 0 || product > candidates[productWinner].product) productWinner = c;
                }
                if (candidates[productWinner].product < VALID_THRESHOLD) continue;

                double[] nearest = new double[CANDIDATES];
                double maxPair = 0.0;
                for (int i = 0; i < CANDIDATES; i++) {
                    nearest[i] = Double.POSITIVE_INFINITY;
                    for (int j = 0; j < CANDIDATES; j++) {
                        if (i == j) continue;
                        double d = distance(candidates[i], candidates[j]);
                        nearest[i] = Math.min(nearest[i], d);
                        maxPair = Math.max(maxPair, d);
                    }
                }
                double meanNearest = Arrays.stream(nearest).average().orElse(0.0);
                Candidate base = candidates[productWinner];
                double centerX = (cx + 0.5) * cellSize;
                double centerZ = (cz + 0.5) * cellSize;
                double winnerRadius = Math.hypot(base.x - centerX, base.z - centerZ);

                double[] productTop = topTwo(candidates, 1.0);
                double productGap = relativeGap(productTop[0], productTop[1]);
                int[] winners = new int[RATIOS.length];
                double[] gaps = new double[RATIOS.length];
                double[] bestScores = new double[RATIOS.length];
                double[] secondScores = new double[RATIOS.length];
                double[] jumps = new double[RATIOS.length];
                for (int r = 0; r < RATIOS.length; r++) {
                    double b = 2.0 * RATIOS[r] / (1.0 + RATIOS[r]);
                    double m = 2.0 / (1.0 + RATIOS[r]);
                    int winner = 0;
                    double best = Double.NEGATIVE_INFINITY;
                    double second = Double.NEGATIVE_INFINITY;
                    for (int c = 0; c < CANDIDATES; c++) {
                        double score = weightedScore(candidates[c], b, m);
                        if (score > best) {
                            second = best;
                            best = score;
                            winner = c;
                        } else if (score > second) {
                            second = score;
                        }
                    }
                    winners[r] = winner;
                    bestScores[r] = best;
                    secondScores[r] = second;
                    gaps[r] = relativeGap(best, second);
                    jumps[r] = distance(base, candidates[winner]) / 1000.0;
                }
                out.add(new Observation(worldSeed, cx, cz, trench ? "TRENCH" : "RIDGE",
                        candidates, productWinner, productGap, winners, gaps,
                        bestScores, secondScores, jumps, meanNearest / 1000.0,
                        maxPair / 1000.0, winnerRadius / 1000.0));
            }
        }
        return out;
    }

    private static double[] topTwo(Candidate[] cs, double ratio) {
        double b = 2.0 * ratio / (1.0 + ratio);
        double m = 2.0 / (1.0 + ratio);
        double first = Double.NEGATIVE_INFINITY, second = Double.NEGATIVE_INFINITY;
        for (Candidate c : cs) {
            double score = weightedScore(c, b, m);
            if (score > first) { second = first; first = score; }
            else if (score > second) second = score;
        }
        return new double[]{first, second};
    }

    private static double weightedScore(Candidate c, double b, double m) {
        double bs = b == 0.0 ? 1.0 : Math.pow(c.boundary, b);
        double ms = m == 0.0 ? 1.0 : Math.pow(c.motion, m);
        return bs * ms;
    }

    private static double relativeGap(double best, double second) {
        if (!(best > 0.0) || !Double.isFinite(second)) return Double.NaN;
        return Math.max(0.0, (best - second) / best);
    }

    private static Summary summarize(List<Observation> rows, int r) {
        List<Double> shifts = new ArrayList<>();
        List<Double> gaps = new ArrayList<>();
        int changed = 0, ge50 = 0, ge100 = 0, ge200 = 0;
        double nearestSum = 0, maxPairSum = 0;
        for (Observation o : rows) {
            double d = o.jumpsKm[r];
            shifts.add(d);
            gaps.add(o.altGaps[r]);
            if (o.winners[r] != o.productWinner) changed++;
            if (d >= 50) ge50++;
            if (d >= 100) ge100++;
            if (d >= 200) ge200++;
            nearestSum += o.meanNearestKm;
            maxPairSum += o.maxPairKm;
        }
        double[] a = shifts.stream().mapToDouble(Double::doubleValue).toArray();
        double[] g = gaps.stream().mapToDouble(Double::doubleValue).toArray();
        return new Summary(rows.size(), changed, ge50, ge100, ge200,
                mean(a), percentile(a, .50), percentile(a, .95), max(a),
                mean(g), percentile(g, .50), percentile(g, .95),
                rows.isEmpty() ? 0 : nearestSum / rows.size(),
                rows.isEmpty() ? 0 : maxPairSum / rows.size());
    }

    private static void printSummary(String label, Summary s) {
        System.out.printf(Locale.ROOT,
                "%s n=%d changed=%d (%.2f%%) jump>=50=%d >=100=%d >=200=%d " +
                "shiftMean=%.2fkm p50=%.2f p95=%.2f max=%.2f " +
                "altGapMean=%.5f p50=%.5f p95=%.5f cloudNearestMean=%.2fkm cloudMaxPairMean=%.2fkm%n",
                label, s.n, s.changed, pct(s.changed, s.n), s.ge50, s.ge100, s.ge200,
                s.shiftMean, s.shiftP50, s.shiftP95, s.shiftMax,
                s.gapMean, s.gapP50, s.gapP95, s.cloudNearestMean, s.cloudMaxPairMean);
    }

    private static void printGapBands(List<Observation> rows, int r) {
        System.out.println("  SCORE-GAP BANDS (alternative scoring; relative top1-top2 gap)");
        for (int b = 0; b < GAP_EDGES.length - 1; b++) {
            double lo = GAP_EDGES[b], hi = GAP_EDGES[b + 1];
            List<Double> ds = new ArrayList<>();
            int changed = 0, n = 0, large = 0;
            for (Observation o : rows) {
                double g = o.altGaps[r];
                if (!Double.isFinite(g) || g < lo || g >= hi) continue;
                n++;
                ds.add(o.jumpsKm[r]);
                if (o.winners[r] != o.productWinner) changed++;
                if (o.jumpsKm[r] >= 200) large++;
            }
            if (n == 0) continue;
            double[] a = ds.stream().mapToDouble(Double::doubleValue).toArray();
            System.out.printf(Locale.ROOT,
                    "    gap[%6.3f%%,%6.3f%%) n=%d changed=%.1f%% jumpMean=%.2f p50=%.2f p95=%.2f >=200=%d%n",
                    lo * 100, hi * 100, n, pct(changed, n), mean(a),
                    percentile(a, .50), percentile(a, .95), large);
        }
    }

    private static void printCorrelation(List<Observation> rows, int r) {
        List<Double> x = new ArrayList<>(), y = new ArrayList<>();
        for (Observation o : rows) {
            double g = o.altGaps[r], d = o.jumpsKm[r];
            if (Double.isFinite(g) && g > 0 && Double.isFinite(d)) {
                x.add(Math.log10(g));
                y.add(d);
            }
        }
        System.out.printf(Locale.ROOT, "  Pearson corr(log10(relativeGap), displacement)=%.5f n=%d%n",
                pearson(x, y), x.size());
    }

    private static void printLargeJumps(List<Observation> rows, int r, int limit) {
        List<Observation> large = rows.stream()
                .filter(o -> o.jumpsKm[r] >= 200)
                .sorted(Comparator.comparingDouble((Observation o) -> o.jumpsKm[r]).reversed())
                .limit(limit).toList();
        System.out.printf("  TOP %d LARGE JUMPS >=200km%n", large.size());
        for (Observation o : large) {
            Candidate p = o.candidates[o.productWinner];
            Candidate a = o.candidates[o.winners[r]];
            System.out.printf(Locale.ROOT,
                    "    seed=%d cell=(%d,%d) type=%s jump=%.3fkm idx=%d->%d " +
                    "productScore=%.6f altScore=%.6f altGap=%.5f%% " +
                    "productGap=%.5f%% boundary/motion=(%.5f,%.5f)->(%.5f,%.5f) " +
                    "cloudNearest=%.2fkm cloudMaxPair=%.2fkm radius=%.2fkm%n",
                    o.seed, o.cx, o.cz, o.type, o.jumpsKm[r],
                    o.productWinner, o.winners[r], p.product,
                    weightedScore(a, 2.0 * RATIOS[r] / (1.0 + RATIOS[r]),
                            2.0 / (1.0 + RATIOS[r])),
                    o.altGaps[r] * 100, o.productGap * 100,
                    p.boundary, p.motion, a.boundary, a.motion,
                    o.meanNearestKm, o.maxPairKm, o.winnerRadiusKm);
        }
    }

    private static double pearson(List<Double> x, List<Double> y) {
        if (x.size() < 2) return Double.NaN;
        double mx = x.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double my = y.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double xx = 0, yy = 0, xy = 0;
        for (int i = 0; i < x.size(); i++) {
            double dx = x.get(i) - mx, dy = y.get(i) - my;
            xx += dx * dx; yy += dy * dy; xy += dx * dy;
        }
        return xx > 0 && yy > 0 ? xy / Math.sqrt(xx * yy) : Double.NaN;
    }

    private static double percentile(double[] values, double p) {
        if (values.length == 0) return Double.NaN;
        double[] copy = values.clone();
        Arrays.sort(copy);
        int i = (int) Math.ceil(p * copy.length) - 1;
        return copy[Math.max(0, Math.min(copy.length - 1, i))];
    }
    private static double mean(double[] a) {
        return a.length == 0 ? Double.NaN : Arrays.stream(a).average().orElse(Double.NaN);
    }
    private static double max(double[] a) {
        return a.length == 0 ? Double.NaN : Arrays.stream(a).max().orElse(Double.NaN);
    }
    private static double pct(int n, int d) { return d == 0 ? 0 : 100.0 * n / d; }
    private static double distance(Candidate a, Candidate b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }
    private static double clamp01(double v) { return Math.max(0.0, Math.min(1.0, v)); }
    private static long hash(long base, long x, long z) {
        return mix64(base ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL));
    }
    private static long mix64(long v) {
        v = (v ^ (v >>> 30)) * 0xBF58476D1CE4E5B9L;
        v = (v ^ (v >>> 27)) * 0x94D049BB133111EBL;
        return v ^ (v >>> 31);
    }
    private static double unit(long v) { return (v >>> 11) * 0x1.0p-53; }

    private record Candidate(int index, double x, double z, double product,
                             double boundary, double motion) {}
    private record Observation(long seed, long cx, long cz, String type,
                               Candidate[] candidates, int productWinner, double productGap,
                               int[] winners, double[] altGaps, double[] bestScores,
                               double[] secondScores, double[] jumpsKm,
                               double meanNearestKm, double maxPairKm, double winnerRadiusKm) {}
    private record Summary(int n, int changed, int ge50, int ge100, int ge200,
                           double shiftMean, double shiftP50, double shiftP95, double shiftMax,
                           double gapMean, double gapP50, double gapP95,
                           double cloudNearestMean, double cloudMaxPairMean) {}
}
