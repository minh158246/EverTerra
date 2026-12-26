package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.*;

/**
 * V48 - CANDIDATE RANKING STABILITY & SPATIAL DISCONTINUITY AUDIT.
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
public final class IslandMacroNetworkExperimentV55 {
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


    private IslandMacroNetworkExperimentV55() {}

    // Dense local sweep around PRODUCT. Ratios are B:M; exponents are normalized
    // to b+m=2 so changes represent ratio sensitivity, not overall score scaling.
    private static final double[] B_TO_M_RATIOS = {
            0.800, 0.825, 0.850, 0.875, 0.900, 0.925, 0.950, 0.975,
            1.000, 1.025, 1.050, 1.075, 1.100, 1.125, 1.150, 1.175,
            1.200, 1.225, 1.250
    };
    private static final double[] JUMP_THRESHOLDS_KM = {50, 100, 200};

    private static void v54AuditMain(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();
        System.out.println("============================================================");
        System.out.println("V53 - CANDIDATE GENERATION AUDIT");
        System.out.println("Observed coordinates vs independent uniform baseline");
        System.out.println("Diagnostic only; production worldgen unchanged");
        System.out.println("============================================================");

        long anchorsTotal = 0;
        long candidatesTotal = 0;
        long observedPairs = 0, baselinePairs = 0;
        long[] observedNear = new long[3], baselineNear = new long[3];
        double observedNearest = 0, baselineNearest = 0;
        long[] observedQuadrants = new long[4], baselineQuadrants = new long[4];

        double sx = 0, sz = 0, sx2 = 0, sz2 = 0, sxz = 0;
        double bsx = 0, bsz = 0, bsx2 = 0, bsz2 = 0, bsxz = 0;
        long n = 0, bn = 0;

        for (long seed : SEEDS) {
            List<Anchor> anchors = sampleAnchors(seed, cfg);
            printScoreFactorizationCheck(anchors);
            System.out.printf(Locale.ROOT, "%nSEED %d anchors=%d%n", seed, anchors.size());

            for (Anchor a : anchors) {
                anchorsTotal++;
                candidatesTotal += a.candidates.length;

                double[] ux = new double[a.candidates.length];
                double[] uz = new double[a.candidates.length];

                for (int i = 0; i < a.candidates.length; i++) {
                    Candidate c = a.candidates[i];
                    ux[i] = c.x / a.cellSize - a.cellX;
                    uz[i] = c.z / a.cellSize - a.cellZ;

                    sx += ux[i]; sz += uz[i];
                    sx2 += ux[i] * ux[i]; sz2 += uz[i] * uz[i];
                    sxz += ux[i] * uz[i]; n++;

                    int quadrant = (ux[i] >= 0.5 ? 1 : 0) + (uz[i] >= 0.5 ? 2 : 0);
                    observedQuadrants[quadrant]++;
                }

                for (int i = 0; i < ux.length; i++) {
                    double nearest = Double.POSITIVE_INFINITY;
                    for (int j = 0; j < ux.length; j++) {
                        if (i == j) continue;
                        double d = Math.hypot(ux[i] - ux[j], uz[i] - uz[j])
                                * a.cellSize / 1000.0;
                        nearest = Math.min(nearest, d);
                    }
                    observedNearest += nearest;

                    for (int j = i + 1; j < ux.length; j++) {
                        double d = Math.hypot(ux[i] - ux[j], uz[i] - uz[j])
                                * a.cellSize / 1000.0;
                        observedPairs++;
                        if (d < 1) observedNear[0]++;
                        if (d < 5) observedNear[1]++;
                        if (d < 10) observedNear[2]++;
                    }
                }

                // Independent uniform baseline, using the same cell and candidate count.
                long randomSeed = seed ^ (a.cellX * 0x9E3779B97F4A7C15L)
                        ^ (a.cellZ * 0xC2B2AE3D27D4EB4FL);
                java.util.Random random = new java.util.Random(randomSeed);
                double[] rx = new double[ux.length];
                double[] rz = new double[uz.length];

                for (int i = 0; i < rx.length; i++) {
                    rx[i] = 0.08 + random.nextDouble() * 0.84;
                    rz[i] = 0.08 + random.nextDouble() * 0.84;

                    bsx += rx[i]; bsz += rz[i];
                    bsx2 += rx[i] * rx[i]; bsz2 += rz[i] * rz[i];
                    bsxz += rx[i] * rz[i]; bn++;

                    int quadrant = (rx[i] >= 0.5 ? 1 : 0) + (rz[i] >= 0.5 ? 2 : 0);
                    baselineQuadrants[quadrant]++;
                }

                for (int i = 0; i < rx.length; i++) {
                    double nearest = Double.POSITIVE_INFINITY;
                    for (int j = 0; j < rx.length; j++) {
                        if (i == j) continue;
                        double d = Math.hypot(rx[i] - rx[j], rz[i] - rz[j])
                                * a.cellSize / 1000.0;
                        nearest = Math.min(nearest, d);
                    }
                    baselineNearest += nearest;

                    for (int j = i + 1; j < rx.length; j++) {
                        double d = Math.hypot(rx[i] - rx[j], rz[i] - rz[j])
                                * a.cellSize / 1000.0;
                        baselinePairs++;
                        if (d < 1) baselineNear[0]++;
                        if (d < 5) baselineNear[1]++;
                        if (d < 10) baselineNear[2]++;
                    }
                }
            }
        }

        double corr = (n * sxz - sx * sz) /
                Math.sqrt(Math.max(1e-30,
                        (n * sx2 - sx * sx) * (n * sz2 - sz * sz)));
        double baseCorr = (bn * bsxz - bsx * bsz) /
                Math.sqrt(Math.max(1e-30,
                        (bn * bsx2 - bsx * bsx) * (bn * bsz2 - bsz * bsz)));

        System.out.printf(Locale.ROOT,
                "%nTOTAL anchors=%d candidates=%d%n", anchorsTotal, candidatesTotal);
        System.out.printf(Locale.ROOT,
                "XY_CORRELATION observed=%.8f independentUniform=%.8f%n", corr, baseCorr);
        System.out.printf(Locale.ROOT,
                "MEAN_NEAREST_KM observed=%.6f independentUniform=%.6f%n",
                observedNearest / candidatesTotal, baselineNearest / candidatesTotal);

        System.out.printf(Locale.ROOT,
                "NEAR_DUPLICATE_PAIRS observed <1km=%d <5km=%d <10km=%d total=%d%n",
                observedNear[0], observedNear[1], observedNear[2], observedPairs);
        System.out.printf(Locale.ROOT,
                "NEAR_DUPLICATE_PAIRS baseline <1km=%d <5km=%d <10km=%d total=%d%n",
                baselineNear[0], baselineNear[1], baselineNear[2], baselinePairs);

        System.out.println("QUADRANTS order=lowerLeft,lowerRight,upperLeft,upperRight");
        System.out.println("  observed=" + Arrays.toString(observedQuadrants));
        System.out.println("  baseline=" + Arrays.toString(baselineQuadrants));

        System.out.println("V53 COMPLETE");
    }
    public static void main(String[] args) {
        v52Main(args);
    }
    private static void v52Main(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();
        System.out.println("============================================================");
        System.out.println("V52 - CANDIDATE SPATIAL DISTRIBUTION AUDIT");
        System.out.println("Same seeds, anchors, candidates and scoring as V51");
        System.out.println("Cell geometry + spatial clusters + score-space continuity");
        System.out.println("Diagnostic only; production worldgen unchanged");
        System.out.println("============================================================");

        long totalAnchors = 0, totalCandidates = 0;
        long totalTransitions = 0, largeJumps = 0;
        double globalMaxJump = 0.0;

        for (long seed : SEEDS) {
            List<Anchor> anchors = sampleAnchors(seed, cfg);
            printScoreFactorizationCheck(anchors);
            System.out.printf(Locale.ROOT, "%nSEED %d anchors=%d%n", seed, anchors.size());

            for (Type type : Type.values()) {
                List<Anchor> typed = anchors.stream().filter(a -> a.type == type).toList();
                if (typed.isEmpty()) continue;

                long candidates = 0;
                double nearestSum = 0, centerSum = 0;
                double[] nearestValues = new double[typed.size() * CANDIDATES];
                int nearestN = 0;
                int[] component50 = new int[typed.size()];
                int[] component100 = new int[typed.size()];
                int[] component150 = new int[typed.size()];
                int multi50 = 0, multi100 = 0, multi150 = 0;
                int topQuartileMulti100 = 0;
                int topQuartileCount = 0;

                List<TransitionRecord> transitions = new ArrayList<>();
                for (int ai = 0; ai < typed.size(); ai++) {
                    Anchor a = typed.get(ai);
                    candidates += a.candidates.length;

                    SpatialStats s = spatialStats(a);
                    nearestSum += s.meanNearestKm;
                    centerSum += s.meanCenterKm;
                    for (double d : s.nearestKm) nearestValues[nearestN++] = d;

                    component50[ai] = componentCount(a, 50.0, null);
                    component100[ai] = componentCount(a, 100.0, null);
                    component150[ai] = componentCount(a, 150.0, null);
                    if (component50[ai] > 1) multi50++;
                    if (component100[ai] > 1) multi100++;
                    if (component150[ai] > 1) multi150++;

                    int topComponents = componentCount(a, 100.0, topQuartileMask(a, 1.0, 1.0));
                    topQuartileCount++;
                    if (topComponents > 1) topQuartileMulti100++;

                    transitions.addAll(exactWinnerTransitions(a, ai));
                }

                Arrays.sort(nearestValues, 0, nearestN);
                double nearestMedian = nearestN == 0 ? 0 :
                        nearestValues[nearestN / 2];

                System.out.printf(Locale.ROOT,
                        "  TYPE %s anchors=%d candidates=%d%n", type, typed.size(), candidates);
                System.out.printf(Locale.ROOT,
                        "    SPATIAL meanNearest=%.3fkm medianNearest=%.3fkm " +
                        "meanCenterDistance=%.3fkm%n",
                        nearestSum / typed.size(), nearestMedian,
                        centerSum / typed.size());
                System.out.printf(Locale.ROOT,
                        "    COMPONENTS multiCell50km=%d/%d multiCell100km=%d/%d " +
                        "multiCell150km=%d/%d%n",
                        multi50, typed.size(), multi100, typed.size(), multi150, typed.size());
                System.out.printf(Locale.ROOT,
                        "    TOP_QUARTILE multiCluster100km=%d/%d%n",
                        topQuartileMulti100, topQuartileCount);

                printRatioSensitivity(seed, type, typed);

                transitions.sort(Comparator.comparingDouble(TransitionRecord::jumpKm).reversed());
                for (TransitionRecord t : transitions) {
                    totalTransitions++;
                    globalMaxJump = Math.max(globalMaxJump, t.jumpKm);
                    if (t.jumpKm >= 200.0) {
                        largeJumps++;
                        Anchor a = typed.get(t.anchorIndex);
                        printDetailedCell(seed, cfg, a, t);
                    }
                }

                totalAnchors += typed.size();
                totalCandidates += candidates;
            }
        }

        System.out.printf(Locale.ROOT,
                "%nV52 SUMMARY seeds=%d anchors=%d candidates=%d exactTransitions=%d " +
                "jumpsGE200km=%d globalMaxJump=%.3fkm%n",
                SEEDS.length, totalAnchors, totalCandidates,
                totalTransitions, largeJumps, globalMaxJump);
        System.out.println("V52 COMPLETE");
    }

    private static SpatialStats spatialStats(Anchor a) {
        double[] nearest = new double[a.candidates.length];
        double nearestSum = 0, centerSum = 0;
        double centerX = (a.cellX + 0.5) * a.cellSize;
        double centerZ = (a.cellZ + 0.5) * a.cellSize;

        for (int i = 0; i < a.candidates.length; i++) {
            Candidate c = a.candidates[i];
            double min = Double.POSITIVE_INFINITY;
            for (int j = 0; j < a.candidates.length; j++) {
                if (i == j) continue;
                Candidate q = a.candidates[j];
                min = Math.min(min, Math.hypot(c.x - q.x, c.z - q.z) / 1000.0);
            }
            nearest[i] = min;
            nearestSum += min;
            centerSum += Math.hypot(c.x - centerX, c.z - centerZ) / 1000.0;
        }
        return new SpatialStats(nearest, nearestSum / nearest.length,
                centerSum / nearest.length);
    }

    private static int componentCount(Anchor a, double thresholdKm, boolean[] included) {
        int n = a.candidates.length;
        boolean[] visited = new boolean[n];
        int components = 0;

        for (int i = 0; i < n; i++) {
            if (visited[i] || (included != null && !included[i])) continue;
            components++;
            ArrayDeque<Integer> queue = new ArrayDeque<>();
            queue.add(i);
            visited[i] = true;

            while (!queue.isEmpty()) {
                int u = queue.removeFirst();
                Candidate cu = a.candidates[u];
                for (int v = 0; v < n; v++) {
                    if (visited[v] || (included != null && !included[v])) continue;
                    Candidate cv = a.candidates[v];
                    double d = Math.hypot(cu.x - cv.x, cu.z - cv.z) / 1000.0;
                    if (d <= thresholdKm) {
                        visited[v] = true;
                        queue.addLast(v);
                    }
                }
            }
        }
        return components;
    }

    private static boolean[] topQuartileMask(Anchor a, double b, double m) {
        Integer[] order = candidateOrder(a, b, m);
        boolean[] mask = new boolean[a.candidates.length];
        int count = Math.max(1, (int)Math.ceil(mask.length * 0.25));
        for (int i = 0; i < count; i++) mask[order[i]] = true;
        return mask;
    }

    private static void printRatioSensitivity(long seed, Type type, List<Anchor> anchors) {
        int[] previous = null;
        int[] ratiosChanged = new int[B_TO_M_RATIOS.length];
        double[] ratios = B_TO_M_RATIOS;

        System.out.printf(Locale.ROOT,
                "    RATIO_SENSITIVITY seed=%d type=%s%n", seed, type);
        System.out.println("      ratio changedVsPrev jumpsGE100km jumpsGE200km meanShiftFromPRODUCT");

        int[] product = selectWeighted(anchors, 1.0, 1.0);
        for (int ri = 0; ri < ratios.length; ri++) {
            double ratio = ratios[ri];
            double b = 2.0 * ratio / (1.0 + ratio);
            double m = 2.0 / (1.0 + ratio);
            int[] selected = selectWeighted(anchors, b, m);
            int changed = 0, jump100 = 0, jump200 = 0;
            double shift = 0;

            for (int i = 0; i < anchors.size(); i++) {
                Anchor a = anchors.get(i);
                Candidate chosen = a.candidates[selected[i]];
                Candidate baseline = a.candidates[product[i]];
                shift += Math.hypot(chosen.x - baseline.x, chosen.z - baseline.z) / 1000.0;

                if (previous != null && selected[i] != previous[i]) {
                    changed++;
                    Candidate before = a.candidates[previous[i]];
                    double d = Math.hypot(chosen.x - before.x, chosen.z - before.z) / 1000.0;
                    if (d >= 100) jump100++;
                    if (d >= 200) jump200++;
                }
            }
            System.out.printf(Locale.ROOT,
                    "      %.3f %d/%d %d %d %.3fkm%n",
                    ratio, changed, anchors.size(), jump100, jump200,
                    shift / anchors.size());
            previous = selected;
        }
    }

    private static void printWinnerClusterDiagnostics(
            Anchor a, TransitionRecord t, Candidate from, Candidate to) {

        double jumpKm = Math.hypot(from.x - to.x, from.z - to.z) / 1000.0;
        double axisDot = Math.abs(from.tx * to.tx + from.tz * to.tz);

        System.out.printf(Locale.ROOT,
                "      WINNER_GEOGRAPHY distance=%.3fkm axisSimilarity=%.6f " +
                "boundaryDelta=%.9f motionDelta=%.9f%n",
                jumpKm, axisDot,
                Math.abs(from.boundary - to.boundary),
                Math.abs(from.motion - to.motion));

        for (double radiusKm : new double[]{50.0, 100.0, 150.0}) {
            int n = a.candidates.length;
            int[] parent = new int[n];

            for (int i = 0; i < n; i++) parent[i] = i;

            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    Candidate x = a.candidates[i];
                    Candidate y = a.candidates[j];

                    double d = Math.hypot(x.x - y.x, x.z - y.z) / 1000.0;

                    if (d <= radiusKm) {
                        int ri = i;
                        while (parent[ri] != ri) ri = parent[ri];

                        int rj = j;
                        while (parent[rj] != rj) rj = parent[rj];

                        if (ri != rj) parent[Math.max(ri, rj)] = Math.min(ri, rj);
                    }
                }
            }

            Map<Integer, List<Integer>> clusters = new TreeMap<>();

            for (int i = 0; i < n; i++) {
                int root = i;
                while (parent[root] != root) root = parent[root];

                int current = i;
                while (parent[current] != current) {
                    int next = parent[current];
                    parent[current] = root;
                    current = next;
                }

                clusters.computeIfAbsent(root, k -> new ArrayList<>()).add(i);
            }

            int fromRoot = from == null ? -1 : t.fromCandidate;
            int toRoot = t.toCandidate;

            while (parent[fromRoot] != fromRoot) fromRoot = parent[fromRoot];
            while (parent[toRoot] != toRoot) toRoot = parent[toRoot];

            System.out.printf(Locale.ROOT,
                    "        CLUSTER radius=%.0fkm count=%d FROM=%d TO=%d same=%s%n",
                    radiusKm, clusters.size(), fromRoot, toRoot,
                    fromRoot == toRoot);

            for (Map.Entry<Integer, List<Integer>> entry : clusters.entrySet()) {
                System.out.printf("          cluster=%d members=%s%n",
                        entry.getKey(), entry.getValue());
            }
        }
    }
    private static void printDetailedCell(long seed, GeographyConfig cfg, Anchor a, TransitionRecord t) {
        double cx = (a.cellX + 0.5) * a.cellSize;
        double cz = (a.cellZ + 0.5) * a.cellSize;
        double ratio = t.ratio;
        double b = 2.0 * ratio / (1.0 + ratio);
        double m = 2.0 / (1.0 + ratio);
        boolean[] top = topQuartileMask(a, b, m);

        System.out.printf(Locale.ROOT,
                "%n    LARGE_JUMP seed=%d cell=(%d,%d) type=%s ratio=%.12f " +
                "jump=%.3fkm center=(%.3f,%.3f)%n",
                seed, a.cellX, a.cellZ, a.type, ratio, t.jumpKm, cx, cz);
        System.out.printf(Locale.ROOT,
                "      COMPONENTS 50km=%d 100km=%d 150km=%d topQuartile100km=%d%n",
                componentCount(a, 50, null), componentCount(a, 100, null),
                componentCount(a, 150, null), componentCount(a, 100, top));

        Candidate from = a.candidates[t.fromCandidate];
        Candidate to = a.candidates[t.toCandidate];
        printTectonicTransect(seed, cfg, a, t, from, to);
        printWinnerClusterDiagnostics(a, t, from, to);

        System.out.println("      EPSILON_TRANSITION_CHECK:");
        for (double epsilon : new double[]{-1.0e-8, -1.0e-10, 0.0, 1.0e-10, 1.0e-8}) {
            double r = ratio + epsilon;
            double best = Double.NEGATIVE_INFINITY;
            double second = Double.NEGATIVE_INFINITY;
            int winner = -1;

            for (int i = 0; i < a.candidates.length; i++) {
                Candidate q = a.candidates[i];
                double score = q.boundary <= 0.0 || q.motion <= 0.0
                        ? Double.NEGATIVE_INFINITY
                        : r * Math.log(q.boundary) + Math.log(q.motion);

                if (score > best) {
                    second = best;
                    best = score;
                    winner = i;
                } else if (score > second) {
                    second = score;
                }
            }

            System.out.printf(Locale.ROOT,
                    "        epsilon=%+.1e winner=%d best=%.15f gap=%.3e%n",
                    epsilon, winner, best, best - second);
        }
        printCandidate(seed, "FROM", t.fromCandidate, from, cx, cz, b, m);
        printCandidate(seed, "TO", t.toCandidate, to, cx, cz, b, m);

        Integer[] order = candidateOrder(a, b, m);
        System.out.println("      CANDIDATE_LAYOUT (id,xKm,zKm,centerKm,nearestKm,score,top25)");
        for (int i = 0; i < a.candidates.length; i++) {
            Candidate q = a.candidates[i];
            double nearest = Double.POSITIVE_INFINITY;
            for (int j = 0; j < a.candidates.length; j++) {
                if (i == j) continue;
                Candidate r = a.candidates[j];
                nearest = Math.min(nearest, Math.hypot(q.x-r.x, q.z-r.z)/1000.0);
            }
            System.out.printf(Locale.ROOT,
                    "        %d %.3f %.3f %.3f %.3f %.10f %s%n",
                    i, q.x/1000.0, q.z/1000.0,
                    Math.hypot(q.x-cx,q.z-cz)/1000.0, nearest,
                    weightedScore(q,b,m), top[i] ? "*" : "");
        }
    }

    private static void printTectonicTransect(
            long seed, GeographyConfig cfg, Anchor a,
            TransitionRecord t, Candidate from, Candidate to) {

        final int STEPS = 400;

        GeographyEngine engine = new GeographyEngine(seed, cfg);
        TectonicPlateGenerator tect = new TectonicPlateGenerator(
                engine.seeds().oceanSeed() ^ TECTONIC_SALT,
                cfg.oceanBasinSizeKm() * 1000.0 * 0.62);

        double ratio = t.ratio;
        double b = 2.0 * ratio / (1.0 + ratio);
        double m = 2.0 / (1.0 + ratio);

        double minBoundary = Double.POSITIVE_INFINITY;
        double maxBoundaryStep = 0.0;
        double maxTargetStep = 0.0;
        double maxNormalTurn = 0.0;
        double sumBoundary = 0.0;
        double sumTarget = 0.0;

        double previousBoundary = Double.NaN;
        double previousTarget = Double.NaN;
        double previousNx = Double.NaN;
        double previousNz = Double.NaN;

        int abruptBoundary = 0;
        int abruptTarget = 0;
        int abruptNormal = 0;
        int zeroTarget = 0;

        System.out.printf(Locale.ROOT,
                "%n      DENSE_TRANSECT points=%d type=%s ratio=%.12f jumpKm=%.3f%n",
                STEPS + 1, a.type, ratio, t.jumpKm);

        System.out.println(
                "        idx distanceKm xKm zKm boundary target motion transform nx nz dBoundary dTarget dNormalDeg weighted");

        for (int i = 0; i <= STEPS; i++) {
            double f = i / (double) STEPS;
            double x = from.x + (to.x - from.x) * f;
            double z = from.z + (to.z - from.z) * f;

            TectonicPlateGenerator.Sample s = tect.sample(
                    (int) Math.round(x), (int) Math.round(z));

            double boundary = clamp01(s.boundaryFactor());
            double target = clamp01(a.type == Type.TRENCH
                    ? s.trenchFactor() : s.ridgeFactor());
            double motion = boundary > 1.0e-12
                    ? clamp01(target / boundary) : 0.0;

            double weighted = Math.pow(boundary, b)
                    * Math.pow(motion, m);

            double nx = s.boundaryNormalX();
            double nz = s.boundaryNormalZ();

            double dBoundary = Double.isNaN(previousBoundary)
                    ? 0.0 : Math.abs(boundary - previousBoundary);
            double dTarget = Double.isNaN(previousTarget)
                    ? 0.0 : Math.abs(target - previousTarget);

            double dNormal = 0.0;
            if (!Double.isNaN(previousNx)) {
                double cross = previousNx * nz - previousNz * nx;
                double dot = previousNx * nx + previousNz * nz;
                dNormal = Math.toDegrees(Math.atan2(cross, dot));
            }

            maxBoundaryStep = Math.max(maxBoundaryStep, dBoundary);
            maxTargetStep = Math.max(maxTargetStep, dTarget);
            maxNormalTurn = Math.max(maxNormalTurn, Math.abs(dNormal));

            if (dBoundary >= 0.02) abruptBoundary++;
            if (dTarget >= 0.02) abruptTarget++;
            if (Math.abs(dNormal) >= 5.0) abruptNormal++;

            minBoundary = Math.min(minBoundary, boundary);
            sumBoundary += boundary;
            sumTarget += target;
            if (target <= 1.0e-12) zeroTarget++;

            System.out.printf(Locale.ROOT,
                    "        %03d %.4f %.4f %.4f %.9f %.9f %.9f %.9f %.7f %.7f %.9f %.9f %.5f %.12g%n",
                    i, t.jumpKm * f, x / 1000.0, z / 1000.0,
                    boundary, target, motion, s.transformFactor(),
                    nx, nz, dBoundary, dTarget, dNormal, weighted);

            previousBoundary = boundary;
            previousTarget = target;
            previousNx = nx;
            previousNz = nz;
        }

        System.out.printf(Locale.ROOT,
                "      DENSE_SUMMARY minBoundary=%.9f meanBoundary=%.9f meanTarget=%.9f " +
                "maxDeltaBoundary=%.9f maxDeltaTarget=%.9f maxNormalTurnDeg=%.5f " +
                "boundaryEvents=%d targetEvents=%d normalEvents=%d zeroTarget=%d/%d%n",
                minBoundary, sumBoundary / (STEPS + 1),
                sumTarget / (STEPS + 1),
                maxBoundaryStep, maxTargetStep, maxNormalTurn,
                abruptBoundary, abruptTarget, abruptNormal,
                zeroTarget, STEPS + 1);
    }
    private static void printCandidate(long seed, String label, int id, Candidate c,
                                       double cx, double cz, double b, double m) {
        System.out.printf(Locale.ROOT,
                "      %s #%d pos=(%.3f,%.3f) centerDist=%.3fkm " +
                "boundary=%.9f motion=%.9f score=%.12g%n",
                label, id, c.x, c.z,
                Math.hypot(c.x-cx,c.z-cz)/1000.0,
                c.boundary, c.motion, weightedScore(c,b,m));
    }

    private record SpatialStats(double[] nearestKm, double meanNearestKm,
                                double meanCenterKm) {}
    private static void legacyMain(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();

        System.out.println("============================================================");
        System.out.println("V51 - SPATIAL CAUSE DIAGNOSIS");
        System.out.println("Analytical pairwise intersections; no coarse ratio sampling");
        System.out.println("B:M range 0.800-1.250; 24 candidates per anchor");
        System.out.println("Detects hidden intermediate winners and exact transition ratios");
        System.out.println("Diagnostic only; production worldgen unchanged");
        System.out.println("============================================================");

        int seedCount = 0;
        long totalTransitions = 0;
        long totalMultiTransitionBuckets = 0;
        double globalMaxJump = 0.0;

        for (long seed : SEEDS) {
            List<Anchor> anchors = sampleAnchors(seed, cfg);
            printScoreFactorizationCheck(anchors);
            System.out.printf(Locale.ROOT, "%nSEED %d anchors=%d%n", seed, anchors.size());
            if (anchors.isEmpty()) continue;
            seedCount++;

            for (Type type : Type.values()) {
                List<Anchor> typed = anchors.stream().filter(a -> a.type == type).toList();
                if (typed.isEmpty()) continue;

                List<TransitionRecord> all = new ArrayList<>();
                int anchorsWithTransitions = 0;
                int anchorsWithMultipleTransitions = 0;
                int maxTransitionsPerAnchor = 0;
                double maxJump = 0.0;
                double sumJump = 0.0;

                for (int ai = 0; ai < typed.size(); ai++) {
                    Anchor anchor = typed.get(ai);
                    List<TransitionRecord> transitions = exactWinnerTransitions(anchor, ai);
                    if (!transitions.isEmpty()) anchorsWithTransitions++;
                    if (transitions.size() > 1) anchorsWithMultipleTransitions++;
                    maxTransitionsPerAnchor = Math.max(maxTransitionsPerAnchor, transitions.size());

                    for (TransitionRecord t : transitions) {
                        all.add(t);
                        if (t.jumpKm >= 200.0) {
                            diagnoseTransition(anchor, t);
                        }
                        sumJump += t.jumpKm;
                        maxJump = Math.max(maxJump, t.jumpKm);
                    }
                }

                Map<Integer, List<TransitionRecord>> buckets = new TreeMap<>();
                for (TransitionRecord t : all) {
                    int bucket = Math.min(17, Math.max(0,
                            (int) Math.floor((t.ratio - 0.800000000001) / 0.025)));
                    buckets.computeIfAbsent(bucket, k -> new ArrayList<>()).add(t);
                }

                int multiBuckets = 0;
                System.out.printf(Locale.ROOT,
                        "%n  TYPE %s anchors=%d transitions=%d anchorsChanged=%d " +
                        "anchorsMultiChange=%d maxTransitionsPerAnchor=%d%n",
                        type, typed.size(), all.size(), anchorsWithTransitions,
                        anchorsWithMultipleTransitions, maxTransitionsPerAnchor);

                System.out.printf(Locale.ROOT,
                        "    JUMPS mean=%.3fkm max=%.3fkm >50km=%d >100km=%d >200km=%d%n",
                        all.isEmpty() ? 0.0 : sumJump / all.size(),
                        maxJump,
                        all.stream().filter(t -> t.jumpKm > 50).count(),
                        all.stream().filter(t -> t.jumpKm > 100).count(),
                        all.stream().filter(t -> t.jumpKm > 200).count());

                System.out.println("    COARSE_BUCKETS (width=0.025):");
                for (Map.Entry<Integer, List<TransitionRecord>> entry : buckets.entrySet()) {
                    List<TransitionRecord> list = entry.getValue();
                    int bucket = entry.getKey();
                    double lo = 0.800 + bucket * 0.025;
                    double hi = lo + 0.025;
                    System.out.printf(Locale.ROOT,
                            "      %.3f-%.3f transitions=%d%n", lo, hi, list.size());

                    if (list.size() > 1) {
                        multiBuckets++;
                        System.out.println("        MULTI_TRANSITION_BUCKET: intermediate winner(s) exist");
                        for (TransitionRecord t : list) {
                            System.out.printf(Locale.ROOT,
                                    "          ratio=%.12f anchor=%d cell=(%d,%d) " +
                                    "winner=%d->%d jump=%.3fkm%n",
                                    t.ratio, t.anchorIndex, t.cellX, t.cellZ,
                                    t.fromCandidate, t.toCandidate, t.jumpKm);
                        }
                    }
                }

                List<TransitionRecord> largest = new ArrayList<>(all);
                largest.sort(Comparator.comparingDouble(TransitionRecord::jumpKm).reversed());
                System.out.println("    TOP_SPATIAL_JUMPS:");
                for (int i = 0; i < Math.min(10, largest.size()); i++) {
                    TransitionRecord t = largest.get(i);
                    System.out.printf(Locale.ROOT,
                            "      #%d ratio=%.12f anchor=%d cell=(%d,%d) " +
                            "winner=%d->%d jump=%.3fkm%n",
                            i + 1, t.ratio, t.anchorIndex, t.cellX, t.cellZ,
                            t.fromCandidate, t.toCandidate, t.jumpKm);
                }

                System.out.printf(Locale.ROOT,
                        "    TYPE_SUMMARY transitions=%d multiTransitionBuckets=%d%n",
                        all.size(), multiBuckets);

                totalTransitions += all.size();
                totalMultiTransitionBuckets += multiBuckets;
                globalMaxJump = Math.max(globalMaxJump, maxJump);
            }
        }

        System.out.printf(Locale.ROOT,
                "%nV51 SUMMARY seeds=%d exactTransitions=%d multiTransitionBuckets=%d " +
                "globalMaxJump=%.3fkm%n",
                seedCount, totalTransitions, totalMultiTransitionBuckets, globalMaxJump);
        System.out.println("V51 COMPLETE");
    }

    private static void runStability(long seed, Type type, List<Anchor> allAnchors) {
        List<Anchor> anchors = allAnchors.stream().filter(a -> a.type == type).toList();
        if (anchors.size() < 2) {
            System.out.printf("  TYPE %s SKIP anchors=%d%n", type, anchors.size());
            return;
        }

        int[] product = selectWeighted(anchors, 1.0, 1.0);
        double[][] productRanks = candidateRanksForWeights(anchors, 1.0, 1.0);
        int[] previousSelection = null;

        System.out.printf(Locale.ROOT, "\\n  TYPE %s anchors=%d candidatesPerAnchor=%d%n",
                type, anchors.size(), CANDIDATES);
        System.out.println("    ratioB:M  changedVsPrev  jumps>50/100/200km  meanShiftFromPRODUCT  " +
                "medianMargin  meanTop2GapKm  meanSpearmanVsPRODUCT");
        for (int ri = 0; ri < B_TO_M_RATIOS.length; ri++) {
            double ratio = B_TO_M_RATIOS[ri];
            double b = 2.0 * ratio / (1.0 + ratio);
            double m = 2.0 / (1.0 + ratio);
            int[] selected = selectWeighted(anchors, b, m);
            double[][] ranks = candidateRanksForWeights(anchors, b, m);

            int changed = 0;
            int[] jumps = new int[JUMP_THRESHOLDS_KM.length];
            double shiftSum = 0.0;
            double[] margins = new double[anchors.size()];
            double gapSum = 0.0;
            int[] changedIndices = new int[anchors.size()];
            int changedN = 0;
            for (int i = 0; i < anchors.size(); i++) {
                Candidate chosen = anchors.get(i).candidates[selected[i]];
                Candidate productChosen = anchors.get(i).candidates[product[i]];
                double shiftKm = Math.hypot(chosen.x - productChosen.x, chosen.z - productChosen.z) / 1000.0;
                shiftSum += shiftKm;

                Integer[] order = candidateOrder(anchors.get(i), b, m);
                Candidate first = anchors.get(i).candidates[order[0]];
                Candidate second = anchors.get(i).candidates[order[1]];
                double firstScore = weightedScore(first, b, m);
                double secondScore = weightedScore(second, b, m);
                margins[i] = firstScore > 0 ? (firstScore - secondScore) / firstScore : 0.0;
                gapSum += Math.hypot(first.x - second.x, first.z - second.z) / 1000.0;

                if (previousSelection != null && selected[i] != previousSelection[i]) {
                    changed++;
                    changedIndices[changedN++] = i;
                    Candidate prev = anchors.get(i).candidates[previousSelection[i]];
                    double jumpKm = Math.hypot(chosen.x - prev.x, chosen.z - prev.z) / 1000.0;
                    for (int t = 0; t < jumps.length; t++)
                        if (jumpKm >= JUMP_THRESHOLDS_KM[t]) jumps[t]++;
                }
            }
            double spearman = meanSpearmanRanks(productRanks, ranks);
            Arrays.sort(margins);
            double medianMargin = margins[margins.length / 2];
            System.out.printf(Locale.ROOT,
                    "    %7.3f   %5d/%-5d   %4d/%-4d/%-4d      %9.3f km       %.8f    %9.3f km       %.6f%n",
                    ratio, changed, anchors.size(), jumps[0], jumps[1], jumps[2],
                    shiftSum / anchors.size(), medianMargin, gapSum / anchors.size(), spearman);

            // Record largest adjacent-ratio discontinuities for each step.
            if (previousSelection != null && changedN > 0) {
                List<JumpRecord> records = new ArrayList<>();
                for (int k = 0; k < changedN; k++) {
                    int i = changedIndices[k];
                    Candidate from = anchors.get(i).candidates[previousSelection[i]];
                    Candidate to = anchors.get(i).candidates[selected[i]];
                    double distanceKm = Math.hypot(to.x - from.x, to.z - from.z) / 1000.0;
                    double margin = topTwoMargin(anchors.get(i), b, m);
                    records.add(new JumpRecord(i, anchors.get(i).cellX, anchors.get(i).cellZ,
                            previousSelection[i], selected[i], distanceKm, margin));
                }
                records.sort(Comparator.comparingDouble(JumpRecord::distanceKm).reversed());
                int limit = Math.min(5, records.size());
                for (int k = 0; k < limit; k++) {
                    JumpRecord r = records.get(k);
                    System.out.printf(Locale.ROOT,
                            "      TOP_JUMP seed=%d type=%s ratio=%.3f anchorIndex=%d cell=(%d,%d) " +
                                    "candidate=%d->%d jump=%.3fkm currentMargin=%.9f%n",
                            seed, type, ratio, r.anchorIndex, r.cellX, r.cellZ,
                            r.fromCandidate, r.toCandidate, r.distanceKm, r.currentMargin);
                }
            }
            previousSelection = selected;
        }
        printMarginGapAssociation(seed, type, anchors);
    }

    private static List<TransitionRecord> exactWinnerTransitions(Anchor anchor, int anchorIndex) {
        final double MIN_RATIO = 0.800;
        final double MAX_RATIO = 1.250;
        Candidate[] candidates = anchor.candidates;

        TreeSet<Double> points = new TreeSet<>();
        points.add(MIN_RATIO);
        points.add(MAX_RATIO);

        // For positive exponents, maximizing B^b*M^m is equivalent to
        // maximizing r*ln(B)+ln(M), where r=B:M.
        for (int i = 0; i < candidates.length; i++) {
            Candidate a = candidates[i];
            if (a.boundary <= 0.0 || a.motion <= 0.0) continue;
            double logBa = Math.log(a.boundary);
            double logMa = Math.log(a.motion);

            for (int j = i + 1; j < candidates.length; j++) {
                Candidate b = candidates[j];
                if (b.boundary <= 0.0 || b.motion <= 0.0) continue;

                double denominator = logBa - Math.log(b.boundary);
                if (Math.abs(denominator) < 1.0e-14) continue;

                double crossing = (Math.log(b.motion) - logMa) / denominator;
                if (Double.isFinite(crossing) &&
                        crossing > MIN_RATIO && crossing < MAX_RATIO) {
                    points.add(crossing);
                }
            }
        }

        List<Double> sorted = new ArrayList<>(points);
        List<Integer> winners = new ArrayList<>();

        for (int i = 0; i + 1 < sorted.size(); i++) {
            double lo = sorted.get(i);
            double hi = sorted.get(i + 1);
            if (hi - lo < 1.0e-12) continue;

            double ratio = lo + (hi - lo) * 0.5;
            double bestScore = Double.NEGATIVE_INFINITY;
            int best = 0;

            for (int c = 0; c < candidates.length; c++) {
                Candidate candidate = candidates[c];
                double score;
                if (candidate.boundary <= 0.0 || candidate.motion <= 0.0) {
                    score = Double.NEGATIVE_INFINITY;
                } else {
                    score = ratio * Math.log(candidate.boundary) +
                            Math.log(candidate.motion);
                }

                if (score > bestScore + 1.0e-13) {
                    bestScore = score;
                    best = c;
                }
            }

            if (winners.isEmpty() || winners.get(winners.size() - 1) != best) {
                winners.add(best);
            }
        }

        List<TransitionRecord> out = new ArrayList<>();
        if (winners.size() < 2) return out;

        // Recover each actual transition boundary by solving the two
        // consecutive winners' score equality, not by using a grid midpoint.
        for (int k = 1; k < winners.size(); k++) {
            int from = winners.get(k - 1);
            int to = winners.get(k);
            Candidate a = candidates[from];
            Candidate b = candidates[to];

            double denominator = Math.log(a.boundary) - Math.log(b.boundary);
            if (Math.abs(denominator) < 1.0e-14) continue;

            double ratio = (Math.log(b.motion) - Math.log(a.motion)) / denominator;
            if (!Double.isFinite(ratio) || ratio < MIN_RATIO || ratio > MAX_RATIO) continue;

            double jumpKm = Math.hypot(a.x - b.x, a.z - b.z) / 1000.0;
            out.add(new TransitionRecord(anchorIndex, anchor.cellX, anchor.cellZ,
                    from, to, ratio, jumpKm));
        }
        return out;
    }

    private static void diagnoseTransition(Anchor anchor, TransitionRecord t) {
        Candidate[] cs = anchor.candidates;
        double ratio = t.ratio;
        double b = 2.0 * ratio / (1.0 + ratio);
        double m = 2.0 / (1.0 + ratio);

        Candidate from = cs[t.fromCandidate];
        Candidate to = cs[t.toCandidate];
        double fromScore = weightedScore(from, b, m);
        double toScore = weightedScore(to, b, m);
        double centerFrom = Math.hypot(from.x - anchor.x, from.z - anchor.z) / 1000.0;
        double centerTo = Math.hypot(to.x - anchor.x, to.z - anchor.z) / 1000.0;

        System.out.printf(Locale.ROOT,
                "%n    === V51 SPATIAL DIAGNOSIS ===%n" +
                "    seed-anchor=%d cell=(%d,%d) type=%s ratio=%.12f jump=%.3fkm cellSize=%.3fkm%n",
                t.anchorIndex, t.cellX, t.cellZ, anchor.type, ratio,
                t.jumpKm, anchor.cellSize / 1000.0);

        System.out.printf(Locale.ROOT,
                "    FROM #%d pos=(%.3f,%.3f) boundary=%.9f motion=%.9f wrongMotion=%.9f score=%.12g centerDist=%.3fkm%n",
                t.fromCandidate, from.x, from.z, from.boundary, from.motion,
                from.wrongMotion, fromScore, centerFrom);

        System.out.printf(Locale.ROOT,
                "    TO   #%d pos=(%.3f,%.3f) boundary=%.9f motion=%.9f wrongMotion=%.9f score=%.12g centerDist=%.3fkm%n",
                t.toCandidate, to.x, to.z, to.boundary, to.motion,
                to.wrongMotion, toScore, centerTo);

        double logFrom = ratio * Math.log(from.boundary) + Math.log(from.motion);
        double logTo = ratio * Math.log(to.boundary) + Math.log(to.motion);
        System.out.printf(Locale.ROOT,
                "    TRANSITION_CHECK logScoreDelta=%.12g linearScoreDelta=%.12g%n",
                logFrom - logTo, fromScore - toScore);

        Integer[] order = candidateOrder(anchor, b, m);
        System.out.println("    TOP_CANDIDATES_AT_TRANSITION:");
        for (int rank = 0; rank < Math.min(6, order.length); rank++) {
            int index = order[rank];
            Candidate q = cs[index];
            System.out.printf(Locale.ROOT,
                    "      rank=%d id=%d pos=(%.3f,%.3f) boundary=%.9f motion=%.9f wrongMotion=%.9f score=%.12g%n",
                    rank + 1, index, q.x, q.z, q.boundary, q.motion,
                    q.wrongMotion, weightedScore(q, b, m));
        }

        for (int winner : new int[]{t.fromCandidate, t.toCandidate}) {
            Candidate target = cs[winner];
            List<Integer> nearest = new ArrayList<>();
            for (int i = 0; i < cs.length; i++) {
                if (i != winner) nearest.add(i);
            }
            nearest.sort(Comparator.comparingDouble(i ->
                    Math.hypot(cs[i].x - target.x, cs[i].z - target.z)));

            System.out.printf(Locale.ROOT, "    NEAREST_TO_WINNER #%d:%n", winner);
            for (int k = 0; k < Math.min(3, nearest.size()); k++) {
                int i = nearest.get(k);
                Candidate q = cs[i];
                double distance = Math.hypot(q.x - target.x, q.z - target.z) / 1000.0;
                System.out.printf(Locale.ROOT,
                        "      id=%d distance=%.3fkm boundary=%.9f motion=%.9f wrongMotion=%.9f%n",
                        i, distance, q.boundary, q.motion, q.wrongMotion);
            }
        }
        System.out.println("    === END V51 DIAGNOSIS ===");
    }
    private record TransitionRecord(int anchorIndex, long cellX, long cellZ,
                                    int fromCandidate, int toCandidate,
                                    double ratio, double jumpKm) {}
    private static Integer[] candidateOrder(Anchor anchor, double b, double m) {
        Integer[] order = new Integer[CANDIDATES];
        for (int c = 0; c < CANDIDATES; c++) order[c] = c;
        Arrays.sort(order, (x, y) -> {
            int cmp = Double.compare(weightedScore(anchor.candidates[y], b, m),
                    weightedScore(anchor.candidates[x], b, m));
            return cmp != 0 ? cmp : Integer.compare(x, y);
        });
        return order;
    }

    private static double topTwoMargin(Anchor anchor, double b, double m) {
        Integer[] order = candidateOrder(anchor, b, m);
        double first = weightedScore(anchor.candidates[order[0]], b, m);
        double second = weightedScore(anchor.candidates[order[1]], b, m);
        return first > 0 ? (first - second) / first : 0.0;
    }

    private static double[][] candidateRanksForWeights(List<Anchor> anchors, double b, double m) {
        double[][] ranks = new double[anchors.size()][CANDIDATES];
        for (int i = 0; i < anchors.size(); i++) {
            Integer[] order = candidateOrder(anchors.get(i), b, m);
            for (int rank = 0; rank < CANDIDATES; rank++) ranks[i][order[rank]] = rank;
        }
        return ranks;
    }

    private static double meanSpearmanRanks(double[][] a, double[][] b) {
        double sum = 0.0;
        int n = 0;
        for (int i = 0; i < a.length; i++) {
            double mean = (CANDIDATES - 1) * 0.5;
            double numerator = 0.0, da = 0.0, db = 0.0;
            for (int c = 0; c < CANDIDATES; c++) {
                double x = a[i][c] - mean, y = b[i][c] - mean;
                numerator += x * y; da += x * x; db += y * y;
            }
            if (da > 0 && db > 0) { sum += numerator / Math.sqrt(da * db); n++; }
        }
        return n == 0 ? Double.NaN : sum / n;
    }

    private static void printMarginGapAssociation(long seed, Type type, List<Anchor> anchors) {
        double[] margins = new double[anchors.size()];
        double[] gaps = new double[anchors.size()];
        double[] displacements = new double[anchors.size()];
        int[] product = selectWeighted(anchors, 1.0, 1.0);
        int[] nearby = selectWeighted(anchors, 2.0 * 1.025 / 2.025, 2.0 / 2.025);
        for (int i = 0; i < anchors.size(); i++) {
            Anchor a = anchors.get(i);
            Integer[] order = candidateOrder(a, 1.0, 1.0);
            Candidate first = a.candidates[order[0]], second = a.candidates[order[1]];
            double s1 = weightedScore(first, 1.0, 1.0);
            double s2 = weightedScore(second, 1.0, 1.0);
            margins[i] = s1 > 0 ? (s1 - s2) / s1 : 0.0;
            gaps[i] = Math.hypot(first.x - second.x, first.z - second.z) / 1000.0;
            Candidate p = a.candidates[product[i]], q = a.candidates[nearby[i]];
            displacements[i] = Math.hypot(p.x - q.x, p.z - q.z) / 1000.0;
        }
        double corrMarginGap = pearson(margins, gaps);
        double corrMarginShift = pearson(margins, displacements);
        System.out.printf(Locale.ROOT,
                "    ASSOCIATION seed=%d type=%s anchors=%d pearson(topTwoMargin,topTwoGapKm)=%.6f " +
                        "pearson(topTwoMargin,shiftAtRatio1.025Km)=%.6f%n",
                seed, type, anchors.size(), corrMarginGap, corrMarginShift);
        printQuantileBand("MARGIN_BANDS", margins, gaps, displacements);
    }

    private static double pearson(double[] x, double[] y) {
        double mx = Arrays.stream(x).average().orElse(0.0);
        double my = Arrays.stream(y).average().orElse(0.0);
        double num = 0.0, dx = 0.0, dy = 0.0;
        for (int i = 0; i < x.length; i++) {
            double a = x[i] - mx, b = y[i] - my;
            num += a * b; dx += a * a; dy += b * b;
        }
        return dx > 0 && dy > 0 ? num / Math.sqrt(dx * dy) : Double.NaN;
    }

    private static void printQuantileBand(String label, double[] margin, double[] gap, double[] shift) {
        Integer[] order = new Integer[margin.length];
        for (int i = 0; i < order.length; i++) order[i] = i;
        Arrays.sort(order, Comparator.comparingDouble(i -> margin[i]));
        int bands = 4;
        System.out.println("    " + label + " quartiles by PRODUCT top-two normalized score margin:");
        for (int band = 0; band < bands; band++) {
            int from = band * order.length / bands;
            int to = (band + 1) * order.length / bands;
            if (to <= from) continue;
            double[] g = new double[to - from], d = new double[to - from], m = new double[to - from];
            for (int j = from; j < to; j++) {
                int i = order[j];
                g[j - from] = gap[i]; d[j - from] = shift[i]; m[j - from] = margin[i];
            }
            System.out.printf(Locale.ROOT,
                    "      Q%d n=%d medianMargin=%.9f medianTop2Gap=%.3fkm medianShift1.025=%.3fkm%n",
                    band + 1, g.length, median(m), median(g), median(d));
        }
    }

    private static double median(double[] values) {
        double[] copy = values.clone();
        Arrays.sort(copy);
        int n = copy.length;
        return n == 0 ? Double.NaN : (n % 2 == 1 ? copy[n / 2] : 0.5 * (copy[n / 2 - 1] + copy[n / 2]));
    }

    private record JumpRecord(int anchorIndex, long cellX, long cellZ,
                              int fromCandidate, int toCandidate,
                              double distanceKm, double currentMargin) {}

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
                long hx = hash(shapeHash ^ CANDIDATE_SALT ^ 0xD1B54A32D192ED03L, cx + c, cz - c);
                long hz = hash(shapeHash ^ CANDIDATE_SALT ^ 0x94D049BB133111EBL, cx + c, cz - c);
                double x = (cx + 0.08 + unit(hx) * 0.84) * cellSize;
                double z = (cz + 0.08 + unit(hz) * 0.84) * cellSize;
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

}