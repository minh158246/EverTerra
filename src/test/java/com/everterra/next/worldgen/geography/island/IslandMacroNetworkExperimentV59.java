package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.*;

/**
 * V59 - WINNER RANK-REVERSAL CAUSALITY.
 * Diagnostic-only; does not modify production code.
 *
 * Uses the same deterministic candidate population and score factorization as V58.
 * For every anchor, compares the PRODUCT winner with each ratio winner and
 * decomposes the log-score change into boundary and motion contributions.
 * Also computes the exact pairwise crossover ratio for the two winners and
 * samples the winning candidate over a continuous ratio sweep.
 */
public final class IslandMacroNetworkExperimentV59 {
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
    private static final double SWEEP_MIN = 0.50, SWEEP_MAX = 1.50, SWEEP_STEP = 0.01;

    private IslandMacroNetworkExperimentV59() {}

    public static void main(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();
        List<Anchor> all = new ArrayList<>();

        System.out.println("============================================================");
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V59");
        System.out.println("WINNER RANK-REVERSAL CAUSALITY / BOUNDARY-MOTION DECOMPOSITION");
        System.out.println("Seeds=" + Arrays.toString(SEEDS) + " candidates=" + CANDIDATES);
        System.out.println("Ratios=" + Arrays.toString(RATIOS));
        System.out.println("Score: boundary^b * motion^m; b=2r/(1+r), m=2/(1+r).");
        System.out.println("Pair crossover: r*=-ln(M_alt/M_product)/ln(B_alt/B_product).");
        System.out.println("Sweep range=" + SWEEP_MIN + ".." + SWEEP_MAX + " step=" + SWEEP_STEP);
        System.out.println("============================================================");

        for (long seed : SEEDS) {
            List<Anchor> rows = sample(seed, cfg);
            all.addAll(rows);
            System.out.printf(Locale.ROOT, "%nSEED %d anchors=%d%n", seed, rows.size());
            for (int r = 0; r < RATIOS.length; r++) {
                printRatioSummary(rows, r, "  " + RATIO_NAMES[r]);
            }
        }

        System.out.printf(Locale.ROOT, "%n========== POOLED CAUSAL SUMMARY | %d anchors ==========%n", all.size());
        for (int r = 0; r < RATIOS.length; r++) {
            printRatioSummary(all, r, RATIO_NAMES[r]);
            printContributionBands(all, r);
            printChangedExamples(all, r, 12);
        }
        printCrossoverSummary(all);
        printSweepSummary(all);
        System.out.println("\nV59 COMPLETE");
    }

    private static List<Anchor> sample(long worldSeed, GeographyConfig cfg) {
        GeographyEngine engine = new GeographyEngine(worldSeed, cfg);
        long islandSeed = engine.seeds().islandSeed();
        TectonicPlateGenerator tect = new TectonicPlateGenerator(
                engine.seeds().oceanSeed() ^ TECTONIC_SALT,
                cfg.oceanBasinSizeKm() * 1000.0 * 0.62);
        double cellSize = cfg.islandSizeKm() * 1000.0 * 2.8;
        List<Anchor> out = new ArrayList<>();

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
                out.add(new Anchor(worldSeed, cx, cz, trench ? "TRENCH" : "RIDGE",
                        candidates, productWinner));
            }
        }
        return out;
    }

    private static void printRatioSummary(List<Anchor> rows, int ri, String label) {
        int changed = 0, bothPositive = 0, bothNegative = 0, opposing = 0;
        int boundaryWins = 0, motionWins = 0, boundaryDominant = 0, motionDominant = 0;
        int validCross = 0, crossNear = 0, crossOutside = 0;
        double sumB = 0, sumM = 0, sumAbsB = 0, sumAbsM = 0, sumDelta = 0;
        double sumDistance = 0, maxDistance = 0;
        List<Double> crossovers = new ArrayList<>();
        List<Double> distances = new ArrayList<>();
        double ratio = RATIOS[ri];
        double b = 2.0 * ratio / (1.0 + ratio);
        double m = 2.0 / (1.0 + ratio);

        for (Anchor a : rows) {
            int altIndex = winner(a.candidates, b, m);
            if (altIndex == a.productWinner) continue;
            changed++;
            Candidate p = a.candidates[a.productWinner], q = a.candidates[altIndex];
            double cb = b * logRatio(q.boundary, p.boundary);
            double cm = m * logRatio(q.motion, p.motion);
            double delta = cb + cm;
            sumB += cb; sumM += cm; sumAbsB += Math.abs(cb); sumAbsM += Math.abs(cm);
            sumDelta += delta;
            if (cb > 0 && cm > 0) bothPositive++;
            else if (cb < 0 && cm < 0) bothNegative++;
            else opposing++;
            if (cb > 0 && cm < 0) boundaryWins++;
            if (cm > 0 && cb < 0) motionWins++;
            if (Math.abs(cb) > Math.abs(cm)) boundaryDominant++;
            else if (Math.abs(cm) > Math.abs(cb)) motionDominant++;

            double d = distance(p, q) / 1000.0;
            distances.add(d);
            sumDistance += d;
            maxDistance = Math.max(maxDistance, d);

            double lb = logRatio(q.boundary, p.boundary);
            double lm = logRatio(q.motion, p.motion);
            if (Math.abs(lb) > 1e-14) {
                double root = -lm / lb;
                if (Double.isFinite(root) && root > 0) {
                    validCross++;
                    crossovers.add(root);
                    if (root >= 0.5 && root <= 1.5) crossNear++;
                    else crossOutside++;
                }
            }
        }
        System.out.printf(Locale.ROOT,
                "%s changed=%d/%d (%.3f%%) meanShiftAmongChanged=%.2fkm maxShift=%.2fkm%n",
                label, changed, rows.size(), pct(changed, rows.size()),
                changed == 0 ? 0 : sumDistance / changed, maxDistance);
        if (changed == 0) return;
        System.out.printf(Locale.ROOT,
                "    log-score contributions: boundaryMean=%+.6f motionMean=%+.6f totalMean=%+.6f " +
                "meanAbsBoundary=%.6f meanAbsMotion=%.6f%n",
                sumB / changed, sumM / changed, sumDelta / changed,
                sumAbsB / changed, sumAbsM / changed);
        System.out.printf(Locale.ROOT,
                "    signs: boundary+motion+ =%d boundary-motion-=%d opposing=%d " +
                "(boundary drives=%d, motion drives=%d)%n",
                bothPositive, bothNegative, opposing, boundaryWins, motionWins);
        System.out.printf(Locale.ROOT,
                "    dominant absolute contribution: boundary=%d motion=%d ties=%d%n",
                boundaryDominant, motionDominant, changed - boundaryDominant - motionDominant);
        System.out.printf(Locale.ROOT,
                "    product-vs-alt pair crossover r*: valid=%d in[0.5,1.5]=%d outside=%d " +
                "median=%.5f p10=%.5f p90=%.5f%n",
                validCross, crossNear, crossOutside, median(crossovers), percentile(crossovers, .10),
                percentile(crossovers, .90));
        System.out.printf(Locale.ROOT,
                "    shift quantiles among changed: p50=%.2fkm p90=%.2fkm p95=%.2fkm%n",
                percentile(distances, .50), percentile(distances, .90), percentile(distances, .95));
    }

    private static void printContributionBands(List<Anchor> rows, int ri) {
        double ratio = RATIOS[ri], b = 2 * ratio / (1 + ratio), m = 2 / (1 + ratio);
        double[] edges = {0, 25, 50, 100, 200, Double.POSITIVE_INFINITY};
        System.out.println("    DISPLACEMENT BANDS: mean boundary/motion log contributions");
        for (int k = 0; k < edges.length - 1; k++) {
            double lo = edges[k], hi = edges[k + 1];
            int n = 0, boundaryDrive = 0, motionDrive = 0, opposing = 0;
            double sb = 0, sm = 0;
            for (Anchor a : rows) {
                int wi = winner(a.candidates, b, m);
                if (wi == a.productWinner) continue;
                Candidate p = a.candidates[a.productWinner], q = a.candidates[wi];
                double d = distance(p, q) / 1000.0;
                if (d < lo || d >= hi) continue;
                double cb = b * logRatio(q.boundary, p.boundary);
                double cm = m * logRatio(q.motion, p.motion);
                n++; sb += cb; sm += cm;
                if (cb > 0 && cm < 0) boundaryDrive++;
                if (cm > 0 && cb < 0) motionDrive++;
                if (cb * cm < 0) opposing++;
            }
            if (n > 0) {
                System.out.printf(Locale.ROOT,
                        "      shift[%5.0f,%s) n=%d meanBoundary=%+.6f meanMotion=%+.6f " +
                        "boundaryDrive=%d motionDrive=%d opposing=%d%n",
                        lo, Double.isInfinite(hi) ? "inf" : String.format(Locale.ROOT, "%.0f", hi),
                        n, sb / n, sm / n, boundaryDrive, motionDrive, opposing);
            }
        }
    }

    private static void printChangedExamples(List<Anchor> rows, int ri, int limit) {
        double ratio = RATIOS[ri], b = 2 * ratio / (1 + ratio), m = 2 / (1 + ratio);
        List<Case> cases = new ArrayList<>();
        for (Anchor a : rows) {
            int wi = winner(a.candidates, b, m);
            if (wi == a.productWinner) continue;
            Candidate p = a.candidates[a.productWinner], q = a.candidates[wi];
            double cb = b * logRatio(q.boundary, p.boundary);
            double cm = m * logRatio(q.motion, p.motion);
            double d = distance(p, q) / 1000.0;
            double root = Math.abs(logRatio(q.boundary, p.boundary)) > 1e-14
                    ? -logRatio(q.motion, p.motion) / logRatio(q.boundary, p.boundary)
                    : Double.NaN;
            cases.add(new Case(a, p, q, d, cb, cm, root));
        }
        cases.sort(Comparator.comparingDouble((Case c) -> c.distanceKm).reversed());
        System.out.printf("    TOP %d CHANGED WINNERS BY DISTANCE%n", Math.min(limit, cases.size()));
        for (int i = 0; i < Math.min(limit, cases.size()); i++) {
            Case c = cases.get(i);
            System.out.printf(Locale.ROOT,
                    "      seed=%d cell=(%d,%d) %s idx=%d->%d shift=%.2fkm " +
                    "B %.5f->%.5f M %.5f->%.5f " +
                    "dLogB=%+.6f dLogM=%+.6f total=%+.6f r*=%.6f " +
                    "scores PRODUCT %.7f->%.7f%n",
                    c.anchor.seed, c.anchor.cx, c.anchor.cz, c.anchor.type,
                    c.product.index, c.alternative.index, c.distanceKm,
                    c.product.boundary, c.alternative.boundary,
                    c.product.motion, c.alternative.motion,
                    c.boundaryContribution, c.motionContribution,
                    c.boundaryContribution + c.motionContribution, c.crossover,
                    c.product.product, weightedScore(c.alternative,
                            2 * ratio / (1 + ratio), 2 / (1 + ratio)));
        }
    }

    private static void printCrossoverSummary(List<Anchor> rows) {
        System.out.println("\n========== EXACT PRODUCT-WINNER / ALTERNATIVE-WINNER CROSSOVERS ==========");
        int switchedAtAny = 0, crossBetween = 0, noCross = 0;
        List<Double> roots = new ArrayList<>();
        double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
        for (Anchor a : rows) {
            boolean changed = false;
            for (double ratio : RATIOS) {
                int wi = winner(a.candidates, 2 * ratio / (1 + ratio), 2 / (1 + ratio));
                if (wi != a.productWinner) { changed = true; break; }
            }
            if (!changed) continue;
            switchedAtAny++;
            Candidate p = a.candidates[a.productWinner];
            boolean had = false;
            for (Candidate q : a.candidates) {
                if (q.index == p.index) continue;
                double lb = logRatio(q.boundary, p.boundary);
                double lm = logRatio(q.motion, p.motion);
                if (Math.abs(lb) < 1e-14) continue;
                double root = -lm / lb;
                if (Double.isFinite(root) && root >= 0.5 && root <= 1.5) {
                    roots.add(root); min = Math.min(min, root); max = Math.max(max, root); had = true;
                }
            }
            if (had) crossBetween++;
            else noCross++;
        }
        System.out.printf(Locale.ROOT,
                "anchors changing at >=1 tested ratio=%d; anchors with at least one candidate crossing PRODUCT winner in [0.5,1.5]=%d; without=%d%n",
                switchedAtAny, crossBetween, noCross);
        System.out.printf(Locale.ROOT,
                "all pairwise candidate-vs-PRODUCT-winner roots in range: n=%d min=%.6f p10=%.6f median=%.6f p90=%.6f max=%.6f%n",
                roots.size(), min, percentile(roots, .10), median(roots), percentile(roots, .90), max);
    }

    private static void printSweepSummary(List<Anchor> rows) {
        System.out.println("\n========== WINNER SWEEP ==========");
        int[] prior = new int[rows.size()];
        Arrays.fill(prior, -1);
        int[] transitionCounts = new int[rows.size()];
        int totalTransitions = 0;
        Map<String, Integer> winnerFrequency = new TreeMap<>();
        for (double r = SWEEP_MIN; r <= SWEEP_MAX + 1e-9; r += SWEEP_STEP) {
            double b = 2 * r / (1 + r), m = 2 / (1 + r);
            int changedFromProduct = 0, stepTransitions = 0;
            for (int i = 0; i < rows.size(); i++) {
                Anchor a = rows.get(i);
                int wi = winner(a.candidates, b, m);
                if (wi != a.productWinner) changedFromProduct++;
                if (prior[i] >= 0 && prior[i] != wi) {
                    transitionCounts[i]++;
                    stepTransitions++;
                    totalTransitions++;
                }
                prior[i] = wi;
            }
            if (Math.abs((r * 100) - Math.rint(r * 100)) < 1e-6 &&
                    (Math.round(r * 100) % 5 == 0)) {
                System.out.printf(Locale.ROOT,
                        "  ratio=%.2f changedFromPRODUCT=%d (%.3f%%) transitionsAtStep=%d%n",
                        r, changedFromProduct, pct(changedFromProduct, rows.size()), stepTransitions);
            }
        }
        int anchorsWithMultiple = 0, anchorsAny = 0, maxPerAnchor = 0;
        for (int n : transitionCounts) {
            if (n > 0) anchorsAny++;
            if (n > 1) anchorsWithMultiple++;
            maxPerAnchor = Math.max(maxPerAnchor, n);
        }
        System.out.printf(Locale.ROOT,
                "sweep total adjacent-grid winner transitions=%d; anchors ever transitioning=%d; " +
                "anchors with >1 transitions=%d; max transitions/anchor=%d%n",
                totalTransitions, anchorsAny, anchorsWithMultiple, maxPerAnchor);
    }

    private static int winner(Candidate[] candidates, double b, double m) {
        int best = 0;
        double bestScore = weightedScore(candidates[0], b, m);
        for (int i = 1; i < candidates.length; i++) {
            double score = weightedScore(candidates[i], b, m);
            if (score > bestScore) { best = i; bestScore = score; }
        }
        return best;
    }

    private static double weightedScore(Candidate c, double b, double m) {
        return Math.pow(c.boundary, b) * Math.pow(c.motion, m);
    }
    private static double logRatio(double a, double b) {
        if (a <= 0 || b <= 0) return Double.NaN;
        return Math.log(a / b);
    }
    private static double distance(Candidate a, Candidate b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
    }
    private static double percentile(List<Double> values, double p) {
        if (values.isEmpty()) return Double.NaN;
        double[] a = values.stream().mapToDouble(Double::doubleValue).toArray();
        Arrays.sort(a);
        int i = (int) Math.ceil(p * a.length) - 1;
        return a[Math.max(0, Math.min(a.length - 1, i))];
    }
    private static double median(List<Double> values) { return percentile(values, .50); }
    private static double pct(int n, int d) { return d == 0 ? 0 : 100.0 * n / d; }
    private static double clamp01(double v) { return Math.max(0, Math.min(1, v)); }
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
    private record Anchor(long seed, long cx, long cz, String type,
                          Candidate[] candidates, int productWinner) {}
    private record Case(Anchor anchor, Candidate product, Candidate alternative,
                       double distanceKm, double boundaryContribution,
                       double motionContribution, double crossover) {}
}
