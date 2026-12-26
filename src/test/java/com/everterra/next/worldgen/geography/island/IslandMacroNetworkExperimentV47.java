package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.*;

/**
 * V47 - OUTLIER PAIR / ANCHOR CONTRIBUTION AUDIT.
 * Diagnostic-only experiment; no production world-generation changes.
 *
 * Reuses the V45/V43 seeds, anchor population, candidate universe, selectors,
 * and fixed PRODUCT axes. Pair identities are generated once and assigned to
 * distance bins using PRODUCT baseline positions. For every alternative, the
 * exact same pair identities are evaluated in PRODUCT and alternative layouts.
 *
 * Inference uses complementary position-label swaps at the anchor level. Each
 * replicate independently assigns PRODUCT/alternative positions to randomized
 * layout A and the complementary assignment to layout B, then recomputes the
 * mean alignment for each fixed PRODUCT-derived bin. This retains dependence
 * among pairs sharing anchors. Two-sided Monte Carlo p-values use the plus-one
 * correction; Benjamini-Hochberg q-values are computed globally over all valid
 * seed/type/ratio/bin tests. Interpretation is conditional on exchangeability
 * under the sharp null; it is not proof of general causal superiority.
 *
 * Primary inferential bins are 100-250, 250-500, 500-1000, and 1000-2000 km.
 * The >=2000 km bin is intentionally excluded because V45 showed it is dominated
 * by far-field pairs and obscures the regional distance scales under study.
 */
public final class IslandMacroNetworkExperimentV47 {
    private static final long CELL_SALT = 0x243F6A8885A308D3L;
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;
    private static final long TECTONIC_SALT = 0x6A09E667F3BCC909L;
    private static final long PAIR_SALT = 0x632BE59BD9B4E019L;

    private static final long[] SEEDS = {
            123456789L, 987654321L, 20261112L, 8675309L, 314159265L,
            42424242L, 20261120L, 1123581321L, 7654321L, 20261119L
    };
    private static final int CANDIDATES = 24;
    private static final int MIN_CELL = -80;
    private static final int MAX_CELL = 80;
    private static final int RANDOMIZATIONS = 4999;
    private static final int MAX_PAIRS_PER_BIN = 256;
    private static final double PAIR_FRACTION = 0.70;
    private static final int DIRECTION_SECTORS = 8;
    private static final List<TestResult> ALL_TESTS = new ArrayList<>();
        private static final double ORIGINAL_VALID_THRESHOLD = 0.025;
    private static final double[] EDGES = {0, 100, 250, 500, 1000, 2000};


    private IslandMacroNetworkExperimentV47() {}

    public static void main(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();
        System.out.println("============================================================");
        System.out.println("V47 - OUTLIER PAIR / ANCHOR CONTRIBUTION AUDIT");
        System.out.println("Exact V46 anchor sampling, candidate universe, selectors and fixed PRODUCT axes");
        System.out.println("Diagnostic only: no randomization p-values and no production changes");
        System.out.println("Target cases: 20261119 RIDGE RATIO_125 250-500km; 20261119 TRENCH RATIO_110 250-500km;");
        System.out.println("              314159265 TRENCH RATIO_080 and RATIO_090 100-250km");
        System.out.println("============================================================");

        auditCase(20261119L, Type.RIDGE, ScoreVariant.RATIO_125, 2, cfg);
        auditCase(20261119L, Type.TRENCH, ScoreVariant.RATIO_110, 2, cfg);
        auditCase(314159265L, Type.TRENCH, ScoreVariant.RATIO_080, 1, cfg);
        auditCase(314159265L, Type.TRENCH, ScoreVariant.RATIO_090, 1, cfg);
        System.out.println("\nV47 COMPLETE");
    }

    private static void auditCase(long seed, Type type, ScoreVariant variant, int targetBin,
                                  GeographyConfig cfg) {
        List<Anchor> all = sampleAnchors(seed, cfg);
        List<Anchor> anchors = all.stream().filter(a -> a.type == type).toList();
        if (anchors.size() < 2) {
            System.out.printf(Locale.ROOT, "\nCASE seed=%d type=%s variant=%s SKIP anchors=%d%n",
                    seed, type, variant, anchors.size());
            return;
        }
        int[] productIndices = select(anchors, ScoreVariant.PRODUCT);
        int[] alternativeIndices = select(anchors, variant);
        Layout product = buildFixedAxisLayout(anchors, productIndices, productIndices);
        Layout alternative = buildFixedAxisLayout(anchors, alternativeIndices, productIndices);

        List<PairIndex> pairs = new ArrayList<>();
        for (PairIndex pair : buildCommonPairUniverse(anchors.size())) {
            if (distanceBin(pairDistanceKm(product, pair)) == targetBin) pairs.add(pair);
        }
        double sumDelta = 0.0;
        int validPairs = 0;
        for (PairIndex pair : pairs) {
            double p = pairAlignment(product, pair), a = pairAlignment(alternative, pair);
            if (Double.isFinite(p) && Double.isFinite(a)) { sumDelta += p - a; validPairs++; }
        }
        double observedDelta = validPairs == 0 ? Double.NaN : sumDelta / validPairs;
        double expected = expectedV46Delta(seed, type, variant, targetBin);
        double validationError = Double.isFinite(expected) && Double.isFinite(observedDelta)
                ? observedDelta - expected : Double.NaN;

        System.out.printf(Locale.ROOT, "\nCASE seed=%d type=%s variant=%s bin=%s anchors=%d pairs=%d\n",
                seed, type, variant, binLabel(targetBin), anchors.size(), validPairs);
        System.out.printf(Locale.ROOT,
                "V46_REPRODUCTION expectedDelta=%+.8f recomputedDelta=%+.8f error=%+.10f status=%s%n",
                expected, observedDelta, validationError,
                !Double.isFinite(expected) ? "NO_STORED_EXPECTATION" :
                        (Math.abs(validationError) <= 1.0e-7 ? "MATCH" : "MISMATCH"));

        System.out.println("ANCHOR_SELECTION_AUDIT (candidate indices are zero-based)");
        int changed = 0;
        for (int i = 0; i < anchors.size(); i++) {
            Anchor anchor = anchors.get(i);
            Candidate pc = anchor.candidates[productIndices[i]];
            Candidate ac = anchor.candidates[alternativeIndices[i]];
            double shift = Math.hypot(ac.x - pc.x, ac.z - pc.z);
            double axisAngle = Math.toDegrees(Math.acos(clamp01(Math.abs(pc.tx * ac.tx + pc.tz * ac.tz))));
            if (productIndices[i] != alternativeIndices[i]) changed++;
            System.out.printf(Locale.ROOT,
                    "ANCHOR i=%d cell=(%d,%d) P=%d A=%d changed=%s Pxyz=(%.3f,%.3f) Axyz=(%.3f,%.3f) shiftM=%.3f shiftKm=%.6f axisDiffDeg=%.6f Pscore=%.8f AScore=%.8f P(B,M)=(%.8f,%.8f) A(B,M)=(%.8f,%.8f)%n",
                    i, anchor.cellX, anchor.cellZ, productIndices[i], alternativeIndices[i],
                    productIndices[i] != alternativeIndices[i], pc.x, pc.z, ac.x, ac.z,
                    shift, shift / 1000.0, axisAngle, pc.score, ac.score,
                    pc.boundary, pc.motion, ac.boundary, ac.motion);
        }
        System.out.printf(Locale.ROOT, "ANCHOR_CHANGE_SUMMARY changed=%d/%d meanShiftKm=%.8f%n",
                changed, anchors.size(), meanPositionShiftKm(product, alternative));

        List<PairDelta> pairDeltas = new ArrayList<>();
        double[] anchorContribution = new double[anchors.size()];
        for (PairIndex pair : pairs) {
            PairTerms pt = pairTerms(product, pair);
            PairTerms at = pairTerms(alternative, pair);
            if (!Double.isFinite(pt.alignment) || !Double.isFinite(at.alignment)) continue;
            double delta = pt.alignment - at.alignment;
            pairDeltas.add(new PairDelta(pair.a, pair.b, pt.distanceKm, at.distanceKm,
                    pt.alignment, at.alignment, delta, pt.termA, pt.termB, at.termA, at.termB));
            anchorContribution[pair.a] += 0.5 * delta;
            anchorContribution[pair.b] += 0.5 * delta;
        }
        pairDeltas.sort(Comparator.comparingDouble((PairDelta p) -> Math.abs(p.delta)).reversed());
        System.out.println("PAIR_CONTRIBUTIONS_SORTED_BY_ABSOLUTE_DELTA");
        for (PairDelta p : pairDeltas) {
            System.out.printf(Locale.ROOT,
                    "PAIR a=%d b=%d dPkm=%.6f dAkm=%.6f Pterms=(%.8f,%.8f) Aterms=(%.8f,%.8f) Palign=%.8f Aalign=%.8f delta=%+.10f binMeanContribution=%+.12f%n",
                    p.a, p.b, p.productDistanceKm, p.alternativeDistanceKm,
                    p.productTermA, p.productTermB, p.alternativeTermA, p.alternativeTermB,
                    p.productAlignment, p.alternativeAlignment, p.delta,
                    p.delta / Math.max(1, pairDeltas.size()));
        }
        printDistributionSummary("PAIR_DELTA", pairDeltas.stream().mapToDouble(p -> p.delta).toArray());

        Integer[] anchorOrder = new Integer[anchors.size()];
        for (int i = 0; i < anchorOrder.length; i++) anchorOrder[i] = i;
        Arrays.sort(anchorOrder, Comparator.comparingDouble((Integer i) ->
                Math.abs(anchorContribution[i] / Math.max(1, pairDeltas.size()))).reversed());
        System.out.println("ANCHOR_HALF-EDGE_CONTRIBUTIONS_SORTED");
        for (int i : anchorOrder) {
            final int anchorIndex = i;
            double normalized = anchorContribution[i] / Math.max(1, pairDeltas.size());
            if (Math.abs(normalized) < 1.0e-14) continue;
            System.out.printf(Locale.ROOT,
                    "ANCHOR_CONTRIBUTION i=%d cell=(%d,%d) rawHalfEdgeSum=%+.10f normalizedBinDeltaContribution=%+.12f incidentPairs=%d%n",
                    i, anchors.get(i).cellX, anchors.get(i).cellZ, anchorContribution[i], normalized,
                    (int) pairDeltas.stream().filter(p -> p.a == anchorIndex || p.b == anchorIndex).count());
        }

        System.out.println("LEAVE_ONE_ANCHOR_OUT_SENSITIVITY");
        List<LeaveOneOut> loo = new ArrayList<>();
        for (int omitted = 0; omitted < anchors.size(); omitted++) {
            double s = 0.0; int n = 0;
            for (PairDelta p : pairDeltas) if (p.a != omitted && p.b != omitted) { s += p.delta; n++; }
            double mean = n == 0 ? Double.NaN : s / n;
            loo.add(new LeaveOneOut(omitted, n, mean, mean - observedDelta));
        }
        loo.sort(Comparator.comparingDouble((LeaveOneOut x) -> Math.abs(x.change)).reversed());
        for (int k = 0; k < Math.min(20, loo.size()); k++) {
            LeaveOneOut x = loo.get(k);
            System.out.printf(Locale.ROOT,
                    "LOO omittedAnchor=%d cell=(%d,%d) remainingPairs=%d delta=%+.10f changeFromFull=%+.10f%n",
                    x.anchor, anchors.get(x.anchor).cellX, anchors.get(x.anchor).cellZ,
                    x.remainingPairs, x.delta, x.change);
        }
        System.out.printf(Locale.ROOT, "CASE_SUMMARY fullDelta=%+.10f pairCount=%d changedAnchors=%d looLargestAbsoluteChange=%s%n",
                observedDelta, pairDeltas.size(), changed,
                loo.isEmpty() ? "NaN" : String.format(Locale.ROOT, "%+.10f", loo.get(0).change));
    }

    private static PairTerms pairTerms(Layout layout, PairIndex pair) {
        double dx = layout.positions[pair.b][0] - layout.positions[pair.a][0];
        double dz = layout.positions[pair.b][1] - layout.positions[pair.a][1];
        double len = Math.hypot(dx, dz);
        if (len <= 0.0) return new PairTerms(Double.NaN, Double.NaN, Double.NaN, Double.NaN);
        double ux = dx / len, uz = dz / len;
        double ta = Math.abs(layout.axes[pair.a][0] * ux + layout.axes[pair.a][1] * uz);
        double tb = Math.abs(layout.axes[pair.b][0] * ux + layout.axes[pair.b][1] * uz);
        return new PairTerms(0.5 * (ta + tb), ta, tb, len / 1000.0);
    }

    private static void printDistributionSummary(String label, double[] values) {
        if (values.length == 0) {
            System.out.println(label + " SUMMARY n=0");
            return;
        }
        double[] sorted = values.clone();
        Arrays.sort(sorted);
        double sum = 0.0;
        for (double v : sorted) sum += v;
        int trim = sorted.length >= 10 ? Math.max(1, (int) Math.floor(sorted.length * 0.10)) : 0;
        double trimmed = 0.0; int tn = 0;
        for (int i = trim; i < sorted.length - trim; i++) { trimmed += sorted[i]; tn++; }
        double median = sorted.length % 2 == 0
                ? 0.5 * (sorted[sorted.length / 2 - 1] + sorted[sorted.length / 2])
                : sorted[sorted.length / 2];
        System.out.printf(Locale.ROOT,
                "%s SUMMARY n=%d mean=%+.10f median=%+.10f trimmedMean10pct=%+.10f min=%+.10f max=%+.10f%n",
                label, sorted.length, sum / sorted.length, median, trimmed / tn,
                sorted[0], sorted[sorted.length - 1]);
    }

    private static double expectedV46Delta(long seed, Type type, ScoreVariant variant, int bin) {
        if (seed == 20261119L && type == Type.RIDGE && variant == ScoreVariant.RATIO_125 && bin == 2)
            return -0.06074588;
        if (seed == 20261119L && type == Type.TRENCH && variant == ScoreVariant.RATIO_110 && bin == 2)
            return 0.01291663;
        if (seed == 314159265L && type == Type.TRENCH &&
                (variant == ScoreVariant.RATIO_080 || variant == ScoreVariant.RATIO_090) && bin == 1)
            return -0.07924597;
        return Double.NaN;
    }

    private static void runType(long worldSeed, Type type, List<Anchor> allAnchors) {
        List<Anchor> anchors = allAnchors.stream().filter(a -> a.type == type).toList();
        if (anchors.size() < 2) {
            System.out.printf("  %s SKIP anchors=%d%n", type, anchors.size());
            return;
        }

        int[] product = select(anchors, ScoreVariant.PRODUCT);
        Layout productLayout = buildFixedAxisLayout(anchors, product, product);
        @SuppressWarnings("unchecked")
        List<PairIndex>[] fixedPairsByBin = new List[EDGES.length - 1];
        for (int b = 0; b < fixedPairsByBin.length; b++) fixedPairsByBin[b] = new ArrayList<>();
        for (PairIndex pair : buildCommonPairUniverse(anchors.size())) {
            int bin = distanceBin(pairDistanceKm(productLayout, pair));
            if (bin >= 1 && bin <= 4) fixedPairsByBin[bin].add(pair);
        }

        System.out.printf(Locale.ROOT, "\n  TYPE %s anchors=%d%n", type, anchors.size());
        printScoreFactorizationCheck(anchors);
        printSelectionStats("PRODUCT", anchors, product, productLayout);
        System.out.println("    FIXED_BIN_RULE: pair identities and bins determined once from PRODUCT positions");
        System.out.println("    METRIC: same pair-level alignment observations compared in both layouts");
        for (int bin = 1; bin <= 4; bin++)
            System.out.printf(Locale.ROOT, "      %-12s fixedPairs=%d%n", binLabel(bin), fixedPairsByBin[bin].size());

        ScoreVariant[] variants = {
                ScoreVariant.RATIO_080, ScoreVariant.RATIO_090,
                ScoreVariant.RATIO_110, ScoreVariant.RATIO_125
        };
        for (ScoreVariant variant : variants) {
            int[] selected = select(anchors, variant);
            Layout alternativeLayout = buildFixedAxisLayout(anchors, selected, product);
            BinObservation[] observations = observeFixedBins(fixedPairsByBin, productLayout, alternativeLayout);
            BinInference[] inference = pairedAnchorRandomization(worldSeed, type, variant,
                    fixedPairsByBin, anchors.size(), productLayout, alternativeLayout, observations);

            System.out.printf(Locale.ROOT,
                    "    %-12s b=%.4f m=%.4f ratioBtoM=%.3f shiftKm=%.2f%n",
                    variant.name(), variant.boundaryExponent, variant.motionExponent,
                    variant.boundaryExponent / variant.motionExponent,
                    meanPositionShiftKm(productLayout, alternativeLayout));
            for (int bin = 1; bin <= 4; bin++) {
                BinObservation o = observations[bin];
                BinInference t = inference[bin];
                if (o.n == 0) {
                    System.out.printf("      %-12s n=0 SKIP%n", binLabel(bin));
                    continue;
                }
                System.out.printf(Locale.ROOT,
                        "      %-12s n=%d Pmean=%.6f Amean=%.6f deltaPminusA=%+.8f " +
                                "pairSigns(+/−/0)=%d/%d/%d pTwoSided=%.6f%n",
                        binLabel(bin), o.n, o.productMean, o.alternativeMean, o.delta,
                        o.positive, o.negative, o.zero, t.pValue);
                if (o.n >= 2) ALL_TESTS.add(new TestResult(worldSeed, type, variant,
                        bin, o.n, o.delta, t.pValue, Double.NaN));
            }
            printSelectionStats(variant.name(), anchors, selected, alternativeLayout);
        }
    }

    private static BinObservation[] observeFixedBins(List<PairIndex>[] pairsByBin,
                                                      Layout product, Layout alternative) {
        BinObservation[] out = new BinObservation[EDGES.length - 1];
        for (int b = 1; b <= 4; b++) {
            double pSum = 0.0, aSum = 0.0;
            int positive = 0, negative = 0, zero = 0;
            for (PairIndex pair : pairsByBin[b]) {
                double p = pairAlignment(product, pair);
                double a = pairAlignment(alternative, pair);
                if (!Double.isFinite(p) || !Double.isFinite(a)) continue;
                pSum += p; aSum += a;
                double d = p - a;
                if (d > 1e-12) positive++; else if (d < -1e-12) negative++; else zero++;
            }
            int n = positive + negative + zero;
            out[b] = new BinObservation(n, n == 0 ? Double.NaN : pSum / n,
                    n == 0 ? Double.NaN : aSum / n,
                    n == 0 ? Double.NaN : (pSum - aSum) / n, positive, negative, zero);
        }
        return out;
    }

    /**
     * Conditional paired randomization at the anchor level. For each replicate,
     * independently choose at every anchor whether layout A receives its PRODUCT
     * or alternative position; layout B receives the complementary position.
     * Pair identities and PRODUCT-derived distance-bin membership never change.
     * PRODUCT axes are held fixed in both layouts. This preserves shared-anchor
     * dependence among pairs; interpretation relies on exchangeability under the
     * sharp null and is not a randomized physical experiment.
     */
    private static BinInference[] pairedAnchorRandomization(long worldSeed, Type type,
            ScoreVariant variant, List<PairIndex>[] pairsByBin, int anchorCount,
            Layout product, Layout alternative, BinObservation[] observed) {
        BinInference[] result = new BinInference[EDGES.length - 1];
        int[] exceed = new int[EDGES.length - 1];
        int[] valid = new int[EDGES.length - 1];
        SplittableRandom random = new SplittableRandom(worldSeed ^ 0x9E3779B97F4A7C15L
                ^ ((long) type.ordinal() << 40) ^ ((long) variant.ordinal() << 24)
                ^ 0xD1B54A32D192ED03L);
        boolean[] swap = new boolean[anchorCount];

        for (int rep = 0; rep < RANDOMIZATIONS; rep++) {
            for (int i = 0; i < anchorCount; i++) swap[i] = random.nextBoolean();
            for (int bin = 1; bin <= 4; bin++) {
                BinObservation obs = observed[bin];
                if (obs == null || obs.n < 2) continue;
                double deltaSum = 0.0;
                int n = 0;
                for (PairIndex pair : pairsByBin[bin]) {
                    int i = pair.a, j = pair.b;
                    double ax = swap[i] ? alternative.positions[i][0] : product.positions[i][0];
                    double az = swap[i] ? alternative.positions[i][1] : product.positions[i][1];
                    double bx = swap[j] ? alternative.positions[j][0] : product.positions[j][0];
                    double bz = swap[j] ? alternative.positions[j][1] : product.positions[j][1];
                    double dxA = bx - ax, dzA = bz - az;
                    double lenA = Math.hypot(dxA, dzA);
                    double cx = swap[i] ? product.positions[i][0] : alternative.positions[i][0];
                    double cz = swap[i] ? product.positions[i][1] : alternative.positions[i][1];
                    double dx = swap[j] ? product.positions[j][0] : alternative.positions[j][0];
                    double dz = swap[j] ? product.positions[j][1] : alternative.positions[j][1];
                    double dxB = dx - cx, dzB = dz - cz;
                    double lenB = Math.hypot(dxB, dzB);
                    if (lenA <= 0.0 || lenB <= 0.0) continue;
                    double aix = product.axes[i][0], aiz = product.axes[i][1];
                    double ajx = product.axes[j][0], ajz = product.axes[j][1];
                    double alignA = 0.5 * (Math.abs((aix * dxA + aiz * dzA) / lenA)
                            + Math.abs((ajx * dxA + ajz * dzA) / lenA));
                    double alignB = 0.5 * (Math.abs((aix * dxB + aiz * dzB) / lenB)
                            + Math.abs((ajx * dxB + ajz * dzB) / lenB));
                    deltaSum += alignA - alignB;
                    n++;
                }
                if (n == 0) continue;
                double randomizedDelta = deltaSum / n;
                valid[bin]++;
                if (Math.abs(randomizedDelta) + 1e-15 >= Math.abs(obs.delta)) exceed[bin]++;
            }
        }
        for (int bin = 1; bin <= 4; bin++) {
            if (valid[bin] > 0) result[bin] = new BinInference(
                    (exceed[bin] + 1.0) / (valid[bin] + 1.0), valid[bin]);
            else result[bin] = new BinInference(Double.NaN, 0);
        }
        return result;
    }

    private static void printGlobalBh() {
        if (ALL_TESTS.isEmpty()) {
            System.out.println("\nGLOBAL BH: no valid tests");
            return;
        }
        List<TestResult> sorted = new ArrayList<>(ALL_TESTS);
        sorted.sort(Comparator.comparingDouble(TestResult::pValue));
        int m = sorted.size();
        double running = 1.0;
        double[] q = new double[m];
        for (int i = m - 1; i >= 0; i--) {
            double adjusted = sorted.get(i).pValue * m / (i + 1.0);
            running = Math.min(running, adjusted);
            q[i] = Math.min(1.0, running);
        }
        Map<TestKey, Double> qByKey = new HashMap<>();
        for (int i = 0; i < m; i++) {
            TestResult t = sorted.get(i);
            qByKey.put(new TestKey(t.seed, t.type, t.variant, t.bin), q[i]);
        }
        System.out.printf(Locale.ROOT, "\nGLOBAL BENJAMINI-HOCHBERG: m=%d tests; threshold q<0.05%n", m);
        int discoveries = 0;
        for (TestResult t : ALL_TESTS) {
            double adjusted = qByKey.get(new TestKey(t.seed, t.type, t.variant, t.bin));
            if (adjusted < 0.05) discoveries++;
            System.out.printf(Locale.ROOT,
                    "  seed=%d type=%-6s variant=%-10s bin=%-12s n=%d delta=%+.8f p=%.6f q=%.6f%n",
                    t.seed, t.type, t.variant, binLabel(t.bin), t.n, t.delta, t.pValue, adjusted);
        }
        System.out.printf(Locale.ROOT, "GLOBAL_BH_SUMMARY discoveries_q_lt_0.05=%d/%d%n", discoveries, m);
    }

    private static List<PairIndex> buildCommonPairUniverse(int anchorCount) {
        List<PairIndex> pairs = new ArrayList<>(anchorCount * (anchorCount - 1) / 2);
        for (int i = 0; i < anchorCount; i++)
            for (int j = i + 1; j < anchorCount; j++) pairs.add(new PairIndex(i, j));
        return List.copyOf(pairs);
    }

    private static void printCommonLayoutMetrics(String label, List<PairIndex> pairs, Layout layout) {
        double sum = 0.0;
        int n = 0;
        int[] counts = new int[EDGES.length];
        double[] sums = new double[EDGES.length];
        for (PairIndex pair : pairs) {
            double distanceKm = pairDistanceKm(layout, pair);
            int bin = distanceBin(distanceKm);
            if (bin < 0) continue;
            double alignment = pairAlignment(layout, pair);
            counts[bin]++;
            sums[bin] += alignment;
            sum += alignment;
            n++;
        }
        System.out.printf(Locale.ROOT, "    %s COMMON_PAIR_METRIC n=%d meanAlignment=%.6f%n",
                label, n, n == 0 ? Double.NaN : sum / n);
        for (int b = 0; b < EDGES.length; b++)
            System.out.printf(Locale.ROOT, "      %-12s n=%d meanAlignment=%s%n",
                    binLabel(b), counts[b], fmt(counts[b] == 0 ? Double.NaN : sums[b] / counts[b]));
    }

    private static PairAudit auditCommonPairs(List<PairIndex> pairs, Layout product, Layout alternative) {
        int bins = EDGES.length;
        int[] pCounts = new int[bins], aCounts = new int[bins];
        double[] pSums = new double[bins], aSums = new double[bins];
        int[][] migration = new int[bins][bins];
        double pOverall = 0.0, aOverall = 0.0, delta = 0.0;
        int n = 0, positive = 0, negative = 0, zero = 0;
        for (PairIndex pair : pairs) {
            double pDistance = pairDistanceKm(product, pair);
            double aDistance = pairDistanceKm(alternative, pair);
            int pBin = distanceBin(pDistance), aBin = distanceBin(aDistance);
            if (pBin < 0 || aBin < 0) continue;
            double pAlignment = pairAlignment(product, pair);
            double aAlignment = pairAlignment(alternative, pair);
            if (!Double.isFinite(pAlignment) || !Double.isFinite(aAlignment)) continue;
            migration[pBin][aBin]++;
            pCounts[pBin]++; aCounts[aBin]++;
            pSums[pBin] += pAlignment; aSums[aBin] += aAlignment;
            pOverall += pAlignment; aOverall += aAlignment;
            double d = pAlignment - aAlignment;
            delta += d;
            if (d > 1e-12) positive++; else if (d < -1e-12) negative++; else zero++;
            n++;
        }
        double[] pMeans = new double[bins], aMeans = new double[bins];
        for (int b = 0; b < bins; b++) {
            pMeans[b] = pCounts[b] == 0 ? Double.NaN : pSums[b] / pCounts[b];
            aMeans[b] = aCounts[b] == 0 ? Double.NaN : aSums[b] / aCounts[b];
        }
        return new PairAudit(n, n == 0 ? Double.NaN : pOverall / n,
                n == 0 ? Double.NaN : aOverall / n, n == 0 ? Double.NaN : delta / n,
                positive, negative, zero, pCounts, aCounts, pMeans, aMeans, migration);
    }

    private static double pairDistanceKm(Layout layout, PairIndex pair) {
        double dx = layout.positions[pair.b][0] - layout.positions[pair.a][0];
        double dz = layout.positions[pair.b][1] - layout.positions[pair.a][1];
        return Math.hypot(dx, dz) / 1000.0;
    }

    private static double pairAlignment(Layout layout, PairIndex pair) {
        double dx = layout.positions[pair.b][0] - layout.positions[pair.a][0];
        double dz = layout.positions[pair.b][1] - layout.positions[pair.a][1];
        double len = Math.hypot(dx, dz);
        if (len <= 0.0) return Double.NaN;
        double ax = layout.axes[pair.a][0], az = layout.axes[pair.a][1];
        double bx = layout.axes[pair.b][0], bz = layout.axes[pair.b][1];
        return 0.5 * (Math.abs((ax * dx + az * dz) / len)
                + Math.abs((bx * dx + bz * dz) / len));
    }

    // Bin 0..4 are the configured intervals; bin 5 is >=2000 km.
    private static int distanceBin(double km) {
        if (!Double.isFinite(km) || km < 0.0) return -1;
        for (int b = 0; b < EDGES.length - 1; b++)
            if (km >= EDGES[b] && km < EDGES[b + 1]) return b;
        return km >= EDGES[EDGES.length - 1] ? EDGES.length - 1 : -1;
    }

    private static String binLabel(int bin) {
        if (bin == EDGES.length - 1) return ">=2000km";
        return String.format(Locale.ROOT, "%.0f-%.0fkm", EDGES[bin], EDGES[bin + 1]);
    }

    private static void printMigrationMatrix(int[][] matrix) {
        System.out.print("          FROM-TO      ");
        for (int c = 0; c < EDGES.length; c++) System.out.printf(Locale.ROOT, "%11s", shortBinLabel(c));
        System.out.println();
        for (int r = 0; r < EDGES.length; r++) {
            System.out.printf(Locale.ROOT, "          %-12s", shortBinLabel(r));
            for (int c = 0; c < EDGES.length; c++) System.out.printf(Locale.ROOT, "%11d", matrix[r][c]);
            System.out.println();
        }
    }

    private static void printMigrationMatrixPercent(int[][] matrix) {
        System.out.print("          FROM-TO      ");
        for (int c = 0; c < EDGES.length; c++) System.out.printf(Locale.ROOT, "%11s", shortBinLabel(c));
        System.out.println();
        for (int r = 0; r < EDGES.length; r++) {
            int total = Arrays.stream(matrix[r]).sum();
            System.out.printf(Locale.ROOT, "          %-12s", shortBinLabel(r));
            for (int c = 0; c < EDGES.length; c++)
                System.out.printf(Locale.ROOT, "%10.1f%%", total == 0 ? 0.0 : matrix[r][c] * 100.0 / total);
            System.out.println();
        }
    }

    private static String shortBinLabel(int bin) {
        return switch (bin) {
            case 0 -> "0-100"; case 1 -> "100-250"; case 2 -> "250-500";
            case 3 -> "500-1000"; case 4 -> "1000-2000"; default -> ">=2000";
        };
    }

    private static double[] alignmentColumn(double[][] metrics) {
        double[] out = new double[metrics.length];
        for (int i = 0; i < metrics.length; i++) out[i] = metrics[i][1];
        return out;
    }

    // Columns: mean delta, sample SD, min delta, max delta across pair samples.
    private static double[][] summarizeNativeDeltas(double[][] product, double[][] alternative) {
        int bins = EDGES.length - 1;
        double[][] out = new double[bins][4];
        for (int bin = 0; bin < bins; bin++) {
            double sum = 0, sumSq = 0, min = Double.POSITIVE_INFINITY;
            double max = Double.NEGATIVE_INFINITY;
            int n = 0;
            for (int sample = 0; sample < product.length; sample++) {
                double delta = diff(product[sample][bin], alternative[sample][bin]);
                if (!Double.isFinite(delta)) continue;
                sum += delta;
                sumSq += delta * delta;
                min = Math.min(min, delta);
                max = Math.max(max, delta);
                n++;
            }
            if (n == 0) {
                Arrays.fill(out[bin], Double.NaN);
            } else {
                double mean = sum / n;
                out[bin][0] = mean;
                out[bin][1] = n < 2 ? 0.0 : Math.sqrt(Math.max(0.0, (sumSq - n * mean * mean) / (n - 1)));
                out[bin][2] = min;
                out[bin][3] = max;
            }
        }
        return out;
    }

    private static int[] selectWeighted(List<Anchor> anchors, double boundaryExponent, double motionExponent) {
        int[] out = new int[anchors.size()];
        for (int i = 0; i < out.length; i++) {
            Candidate[] candidates = anchors.get(i).candidates;
            int best = 0;
            double bestScore = weightedScore(candidates[0], boundaryExponent, motionExponent);
            for (int c = 1; c < candidates.length; c++) {
                double score = weightedScore(candidates[c], boundaryExponent, motionExponent);
                if (score > bestScore) { best = c; bestScore = score; }
            }
            out[i] = best;
        }
        return out;
    }

    private static double weightedScore(Candidate c, double b, double m) {
        double bs = b == 0.0 ? 1.0 : Math.pow(c.boundary, b);
        double ms = m == 0.0 ? 1.0 : Math.pow(c.motion, m);
        return bs * ms;
    }

    // Rank 0 is best. Stable candidate-index tie-break makes rankings reproducible.
    private static double[][] candidateRanks(List<Anchor> anchors, double b, double m) {
        double[][] out = new double[anchors.size()][CANDIDATES];
        for (int i = 0; i < anchors.size(); i++) {
            Integer[] order = new Integer[CANDIDATES];
            for (int c = 0; c < CANDIDATES; c++) order[c] = c;
            final int anchorIndex = i;
            Arrays.sort(order, (x, y) -> {
                int cmp = Double.compare(weightedScore(anchors.get(anchorIndex).candidates[y], b, m),
                        weightedScore(anchors.get(anchorIndex).candidates[x], b, m));
                return cmp != 0 ? cmp : Integer.compare(x, y);
            });
            for (int rank = 0; rank < CANDIDATES; rank++) out[i][order[rank]] = rank;
        }
        return out;
    }

    private static double meanSpearman(double[][] a, double[][] b) {
        double sum = 0.0; int n = 0;
        for (int i = 0; i < a.length; i++) {
            double meanA = (CANDIDATES - 1) * 0.5, meanB = meanA;
            double numerator = 0, da = 0, db = 0;
            for (int c = 0; c < CANDIDATES; c++) {
                double x = a[i][c] - meanA, y = b[i][c] - meanB;
                numerator += x * y; da += x * x; db += y * y;
            }
            if (da > 0 && db > 0) { sum += numerator / Math.sqrt(da * db); n++; }
        }
        return n == 0 ? Double.NaN : sum / n;
    }

    /*
     * Randomization unit is the anchor, not the pair. Each replicate independently
     * swaps PRODUCT/alternative position assignments at each anchor, then recomputes
     * the complete pair metric. This preserves dependence among pairs sharing anchors.
     * PRODUCT axes remain fixed in both layouts.
     */
    private static void printSelectionStats(String label, List<Anchor> anchors,
                                            int[] indices, Layout layout) {
        double boundary = 0, motion = 0, selectedScore = 0, radius = 0;
        for (int i = 0; i < anchors.size(); i++) {
            Candidate c = anchors.get(i).candidates[indices[i]];
            boundary += c.boundary;
            motion += c.motion;
            selectedScore += c.score;
            radius += c.radius;
        }
        int n = anchors.size();
        System.out.printf(Locale.ROOT,
                "    SELECT %-9s meanBoundary=%.4f meanMotion=%.4f meanProduct=%.4f meanRadius=%.2fkm shift=%.2fkm%n",
                label, boundary / n, motion / n, selectedScore / n, radius / n / 1000.0,
                meanPositionShiftKm(buildLayout(anchors, bestProductIndices(anchors)), layout));
    }

    private static void printPairCounts(DistancePairSet[] sets) {
        System.out.println("    PAIR COUNTS (sample 0 / candidate universe):");
        for (int b = 0; b < EDGES.length - 1; b++) {
            System.out.printf(Locale.ROOT, "      %4.0f-%4.0f km selected=%d universe=%d%n",
                    EDGES[b], EDGES[b + 1], sets[0].counts[b], sets[0].candidateCounts[b]);
        }
    }

    private static int[] select(List<Anchor> anchors, ScoreVariant variant) {
        int[] out = new int[anchors.size()];
        for (int i = 0; i < out.length; i++) {
            Anchor a = anchors.get(i);
            int best = 0;
            double bestScore = componentScore(a.candidates[0], variant);
            for (int c = 1; c < CANDIDATES; c++) {
                double score = componentScore(a.candidates[c], variant);
                if (score > bestScore) { best = c; bestScore = score; }
            }
            out[i] = best;
        }
        return out;
    }

    private static double componentScore(Candidate c, ScoreVariant variant) {
        if (variant == ScoreVariant.PRODUCT) return c.score;
        // B and M are the V39 factorization components. Larger exponents penalize
        // low values more strongly; fractional exponents soften that component.
        return Math.pow(c.boundary, variant.boundaryExponent)
                * Math.pow(c.motion, variant.motionExponent);
    }

    private static void printScoreFactorizationCheck(List<Anchor> anchors) {
        double maxAbsError = 0.0;
        int nonExact = 0;
        int total = 0;
        for (Anchor anchor : anchors) {
            for (Candidate candidate : anchor.candidates) {
                double reconstructed = candidate.boundary * candidate.motion;
                double error = Math.abs(candidate.score - reconstructed);
                maxAbsError = Math.max(maxAbsError, error);
                if (error > 1.0e-9) nonExact++;
                total++;
            }
        }
        System.out.printf(Locale.ROOT,
                "    FACTORIZATION_CHECK maxAbsError=%.8f nonExactCandidates=%d/%d%n",
                maxAbsError, nonExact, total);
    }

    private static int[] bestProductIndices(List<Anchor> anchors) {
        int[] out = new int[anchors.size()];
        for (int i = 0; i < out.length; i++) out[i] = anchors.get(i).bestIndex;
        return out;
    }

    private static Layout buildLayout(List<Anchor> anchors, int[] indices) {
        double[][] positions = new double[anchors.size()][2];
        double[][] axes = new double[anchors.size()][2];
        for (int i = 0; i < anchors.size(); i++) {
            Candidate c = anchors.get(i).candidates[indices[i]];
            positions[i][0] = c.x;
            positions[i][1] = c.z;
            axes[i][0] = c.tx;
            axes[i][1] = c.tz;
        }
        return new Layout(positions, axes);
    }

    private static Layout buildFixedAxisLayout(List<Anchor> anchors, int[] positionIndices,
                                               int[] productAxisIndices) {
        double[][] positions = new double[anchors.size()][2];
        double[][] axes = new double[anchors.size()][2];
        for (int i = 0; i < anchors.size(); i++) {
            Candidate position = anchors.get(i).candidates[positionIndices[i]];
            Candidate axis = anchors.get(i).candidates[productAxisIndices[i]];
            positions[i][0] = position.x;
            positions[i][1] = position.z;
            axes[i][0] = axis.tx;
            axes[i][1] = axis.tz;
        }
        return new Layout(positions, axes);
    }

    private static double meanPositionShiftKm(Layout base, Layout other) {
        double sum = 0;
        for (int i = 0; i < base.positions.length; i++) {
            sum += Math.hypot(other.positions[i][0] - base.positions[i][0],
                    other.positions[i][1] - base.positions[i][1]) / 1000.0;
        }
        return sum / Math.max(1, base.positions.length);
    }

    private static double[][] ensemble(DistancePairSet[] sets, Layout layout) {
        double[][] sum = new double[EDGES.length - 1][2];
        int[][] count = new int[EDGES.length - 1][2];
        for (DistancePairSet set : sets) {
            double[][] values = distanceMetrics(set, layout);
            for (int b = 0; b < values.length; b++) for (int m = 0; m < 2; m++) {
                if (Double.isFinite(values[b][m])) { sum[b][m] += values[b][m]; count[b][m]++; }
            }
        }
        for (int b = 0; b < sum.length; b++) for (int m = 0; m < 2; m++)
            sum[b][m] = count[b][m] == 0 ? Double.NaN : sum[b][m] / count[b][m];
        return sum;
    }

    private static double[][] distanceMetrics(DistancePairSet set, Layout layout) {
        double[][] out = new double[set.pairs.length][2];
        for (int b = 0; b < set.pairs.length; b++) {
            double coherence = 0, alignment = 0;
            int count = 0;
            for (PairIndex pair : set.pairs[b]) {
                double ax = layout.axes[pair.a][0], az = layout.axes[pair.a][1];
                double bx = layout.axes[pair.b][0], bz = layout.axes[pair.b][1];
                double dot = ax * bx + az * bz;
                coherence += dot * dot;
                double dx = layout.positions[pair.b][0] - layout.positions[pair.a][0];
                double dz = layout.positions[pair.b][1] - layout.positions[pair.a][1];
                double len = Math.hypot(dx, dz);
                if (len > 0) alignment += 0.5 * (Math.abs((ax * dx + az * dz) / len)
                        + Math.abs((bx * dx + bz * dz) / len));
                count++;
            }
            out[b][0] = count == 0 ? Double.NaN : coherence / count;
            out[b][1] = count == 0 ? Double.NaN : alignment / count;
        }
        return out;
    }

    private static DistancePairSet buildDistancePairSet(List<Anchor> anchors, Layout layout, long seed) {
        @SuppressWarnings("unchecked")
        List<PairIndex>[][] strata = new List[EDGES.length - 1][DIRECTION_SECTORS];
        for (int b = 0; b < strata.length; b++)
            for (int s = 0; s < DIRECTION_SECTORS; s++) strata[b][s] = new ArrayList<>();
        SplittableRandom random = new SplittableRandom(seed ^ 0xD1B54A32D192ED03L);
        for (int i = 0; i < anchors.size(); i++) for (int j = i + 1; j < anchors.size(); j++) {
            double dx = layout.positions[j][0] - layout.positions[i][0];
            double dz = layout.positions[j][1] - layout.positions[i][1];
            double km = Math.hypot(dx, dz) / 1000.0;
            int bin = -1;
            for (int k = 0; k < EDGES.length - 1; k++)
                if (km >= EDGES[k] && km < EDGES[k + 1]) { bin = k; break; }
            if (bin < 0) continue;
            double bearing = Math.atan2(dz, dx);
            if (bearing < 0) bearing += Math.PI;
            if (bearing >= Math.PI) bearing -= Math.PI;
            int sector = Math.min(DIRECTION_SECTORS - 1,
                    (int) (bearing / Math.PI * DIRECTION_SECTORS));
            strata[bin][sector].add(new PairIndex(i, j));
        }

        @SuppressWarnings("unchecked")
        List<PairIndex>[] compact = new List[strata.length];
        int[] counts = new int[strata.length], candidates = new int[strata.length];
        for (int bin = 0; bin < strata.length; bin++) {
            int total = 0;
            for (int s = 0; s < DIRECTION_SECTORS; s++) total += strata[bin][s].size();
            candidates[bin] = total;
            if (total == 0) { compact[bin] = List.of(); continue; }
            int target = Math.min(MAX_PAIRS_PER_BIN,
                    Math.max(1, (int) Math.floor(total * PAIR_FRACTION)));
            int[] quota = new int[DIRECTION_SECTORS];
            double[] remainder = new double[DIRECTION_SECTORS];
            int assigned = 0;
            for (int s = 0; s < DIRECTION_SECTORS; s++) {
                double exact = target * (strata[bin][s].size() / (double) total);
                quota[s] = Math.min(strata[bin][s].size(), (int) Math.floor(exact));
                remainder[s] = exact - Math.floor(exact);
                assigned += quota[s];
            }
            List<Integer> order = new ArrayList<>();
            for (int s = 0; s < DIRECTION_SECTORS; s++) order.add(s);
            for (int i = order.size() - 1; i > 0; i--) Collections.swap(order, i, random.nextInt(i + 1));
            order.sort((a, b) -> Double.compare(remainder[b], remainder[a]));
            while (assigned < target) {
                boolean progressed = false;
                for (int s : order) if (quota[s] < strata[bin][s].size()) {
                    quota[s]++; assigned++; progressed = true;
                    if (assigned == target) break;
                }
                if (!progressed) break;
            }
            List<PairIndex> selected = new ArrayList<>(target);
            for (int s = 0; s < DIRECTION_SECTORS; s++) {
                List<PairIndex> list = strata[bin][s];
                for (int i = list.size() - 1; i > 0; i--) Collections.swap(list, i, random.nextInt(i + 1));
                selected.addAll(list.subList(0, quota[s]));
            }
            for (int i = selected.size() - 1; i > 0; i--) Collections.swap(selected, i, random.nextInt(i + 1));
            compact[bin] = List.copyOf(selected);
            counts[bin] = selected.size();
        }
        return new DistancePairSet(compact, counts, candidates);
    }

    private static List<Anchor> sampleAnchors(long worldSeed, GeographyConfig cfg) {
        GeographyEngine engine = new GeographyEngine(worldSeed, cfg);
        long islandSeed = engine.seeds().islandSeed();
        TectonicPlateGenerator tect = new TectonicPlateGenerator(
                engine.seeds().oceanSeed() ^ TECTONIC_SALT,
                cfg.oceanBasinSizeKm() * 1000.0 * 0.62);
        double cellSize = cfg.islandSizeKm() * 1000.0 * 2.8;
        List<Anchor> out = new ArrayList<>();
        for (long cz = MIN_CELL; cz <= MAX_CELL; cz++) for (long cx = MIN_CELL; cx <= MAX_CELL; cx++) {
            long cellHash = hash(islandSeed ^ CELL_SALT, cx, cz);
            if (unit(cellHash) >= cfg.islandDensity()) continue;
            long shapeHash = hash(cellHash ^ SHAPE_SALT, cx, cz);
            double mode = unit(hash(shapeHash ^ MODE_SALT, cx, cz));
            if (mode < 0.50) continue;
            Type type = mode < 0.80 ? Type.TRENCH : Type.RIDGE;
            Candidate[] candidates = new Candidate[CANDIDATES];
            int bestIndex = 0;
            for (int c = 0; c < CANDIDATES; c++) {
                long ch = hash(shapeHash ^ CANDIDATE_SALT, cx + c, cz - c);
                double x = (cx + 0.08 + unit(ch) * 0.84) * cellSize;
                double z = (cz + 0.08 + unit(ch ^ 0x9E3779B97F4A7C15L) * 0.84) * cellSize;
                TectonicPlateGenerator.Sample sample = tect.sample((int) Math.round(x), (int) Math.round(z));
                double boundary = clamp01(sample.boundaryFactor());
                double product = clamp01(type == Type.TRENCH
                        ? sample.trenchFactor() : sample.ridgeFactor());
                double motion = boundary > 1e-12 ? clamp01(product / boundary) : 0.0;
                double wrongMotion = boundary > 1e-12
                        ? clamp01((type == Type.TRENCH ? sample.ridgeFactor() : sample.trenchFactor()) / boundary)
                        : 0.0;
                double tx = -sample.boundaryNormalZ(), tz = sample.boundaryNormalX();
                double norm = Math.hypot(tx, tz);
                if (norm > 1e-12) { tx /= norm; tz /= norm; } else { tx = 1; tz = 0; }
                double[] axis = {tx, tz};
                canonicalize(axis);
                double dx = x - (cx + 0.5) * cellSize;
                double dz = z - (cz + 0.5) * cellSize;
                candidates[c] = new Candidate(x, z, product, boundary, motion,
                        wrongMotion, axis[0], axis[1], Math.hypot(dx, dz));
                if (product > candidates[bestIndex].score || c == 0) bestIndex = c;
            }
            if (candidates[bestIndex].score < ORIGINAL_VALID_THRESHOLD) continue;
            Candidate best = candidates[bestIndex];
            out.add(new Anchor(cx, cz, cellSize, best.x, best.z, best.tx, best.tz,
                    type, candidates, bestIndex));
        }
        return out;
    }

    private static double clamp01(double value) { return Math.max(0.0, Math.min(1.0, value)); }
    private static double diff(double a, double b) { return Double.isFinite(a) && Double.isFinite(b) ? a - b : Double.NaN; }
    private static String fmt(double v) { return Double.isFinite(v) ? String.format(Locale.ROOT, "%.5f", v) : "NaN"; }
    private static void canonicalize(double[] a) {
        if (a[0] < 0 || (a[0] == 0 && a[1] < 0)) { a[0] = -a[0]; a[1] = -a[1]; }
    }
    private static long hash(long base, long x, long z) {
        return mix64(base ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL));
    }
    private static long mix64(long v) {
        v = (v ^ (v >>> 30)) * 0xBF58476D1CE4E5B9L;
        v = (v ^ (v >>> 27)) * 0x94D049BB133111EBL;
        return v ^ (v >>> 31);
    }
    private static double unit(long v) { return (v >>> 11) * 0x1.0p-53; }

    private enum Type { TRENCH, RIDGE }
    private enum ScoreVariant {
        PRODUCT(1.0, 1.0),
        RATIO_080(8.0 / 9.0, 10.0 / 9.0),
        RATIO_090(18.0 / 19.0, 20.0 / 19.0),
        RATIO_110(22.0 / 21.0, 20.0 / 21.0),
        RATIO_125(10.0 / 9.0, 8.0 / 9.0);

        final double boundaryExponent;
        final double motionExponent;

        ScoreVariant(double boundaryExponent, double motionExponent) {
            this.boundaryExponent = boundaryExponent;
            this.motionExponent = motionExponent;
        }
    }
    private record Candidate(double x, double z, double score, double boundary, double motion,
                             double wrongMotion, double tx, double tz, double radius) {}
    private record Anchor(long cellX, long cellZ, double cellSize, double x, double z,
                          double tx, double tz, Type type, Candidate[] candidates, int bestIndex) {}
    private record Layout(double[][] positions, double[][] axes) {}
    private record PairIndex(int a, int b) {}
    private record DistancePairSet(List<PairIndex>[] pairs, int[] counts, int[] candidateCounts) {}
    private record PairAudit(int totalPairs, double productOverall, double alternativeOverall,
                             double overallDelta, int positiveDelta, int negativeDelta, int zeroDelta,
                             int[] productBinCounts, int[] alternativeBinCounts,
                             double[] productBinMeans, double[] alternativeBinMeans,
                             int[][] migration) {}
    private record BinObservation(int n, double productMean, double alternativeMean,
                                  double delta, int positive, int negative, int zero) {}
    private record BinInference(double pValue, int validRandomizations) {}
    private record TestResult(long seed, Type type, ScoreVariant variant, int bin,
                              int n, double delta, double pValue, double qValue) {}
    private record TestKey(long seed, Type type, ScoreVariant variant, int bin) {}

    private record PairTerms(double alignment, double termA, double termB, double distanceKm) {}
    private record PairDelta(int a, int b, double productDistanceKm, double alternativeDistanceKm,
                             double productAlignment, double alternativeAlignment, double delta,
                             double productTermA, double productTermB,
                             double alternativeTermA, double alternativeTermB) {}
    private record LeaveOneOut(int anchor, int remainingPairs, double delta, double change) {}

}