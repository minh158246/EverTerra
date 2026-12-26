package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.*;

/**
 * V37 diagnostic only.
 * Holds BEST tectonic-boundary axes fixed and changes only candidate positions.
 * Tests whether the V36 position effect is explained by target score, validity,
 * or simple geometry within the candidate cell.
 */
public final class IslandMacroNetworkExperimentV37 {
    private static final long CELL_SALT = 0x243F6A8885A308D3L;
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;
    private static final long TECTONIC_SALT = 0x6A09E667F3BCC909L;

    private static final long[] SEEDS = {
            123456789L, 987654321L, 20261112L, 8675309L, 314159265L
    };
    private static final int CANDIDATES = 24;
    private static final int MIN_CELL = -80, MAX_CELL = 80;
    private static final int REPLICATES = 499;
    private static final int PAIR_SAMPLES = 8;
    private static final int MAX_PAIRS_PER_BIN = 256;
    private static final double PAIR_FRACTION = 0.70;
    private static final int DIRECTION_SECTORS = 8;
    private static final double VALID_THRESHOLD = 0.025;
    private static final double[] EDGES = {0, 100, 250, 500, 1000, 2000};

    private IslandMacroNetworkExperimentV37() {}

    public static void main(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V37");
        System.out.println("POSITION CAUSALITY: SCORE vs VALIDITY vs CELL GEOMETRY");
        System.out.println("BEST axes are frozen in every scenario; only anchor positions change.");
        System.out.println("Seeds=" + Arrays.toString(SEEDS)
                + " candidates=" + CANDIDATES
                + " randomReplicates=" + REPLICATES
                + " validThreshold=" + VALID_THRESHOLD);
        System.out.println("Pair identities and bins are fixed from BEST_SCORE positions.");
        System.out.println("Diagnostic only. No production source modified.");

        for (long seed : SEEDS) {
            List<Anchor> all = sampleAnchors(seed, cfg);
            System.out.printf("%nSEED=%d anchors=%d trench=%d ridge=%d%n",
                    seed, all.size(),
                    all.stream().filter(a -> a.type == Type.TRENCH).count(),
                    all.stream().filter(a -> a.type == Type.RIDGE).count());
            for (Type type : Type.values()) {
                List<Anchor> anchors = all.stream().filter(a -> a.type == type).toList();
                runType(seed, type, anchors);
            }
        }
        System.out.println("\nV37 COMPLETE");
    }

    private static void runType(long worldSeed, Type type, List<Anchor> anchors) {
        System.out.printf("%n TYPE=%s anchors=%d%n", type, anchors.size());
        if (anchors.size() < 2) {
            System.out.println("  SKIP: insufficient anchors");
            return;
        }

        int[] best = selectedIndices(anchors, Selector.BEST_SCORE);
        Layout baseline = buildLayout(anchors, best);
        DistancePairSet[] pairSets = new DistancePairSet[PAIR_SAMPLES];
        for (int s = 0; s < PAIR_SAMPLES; s++) {
            long pairSeed = worldSeed
                    ^ (type.ordinal() * 0x9E3779B97F4A7C15L)
                    ^ (0x632BE59BD9B4E019L * (s + 1L));
            pairSets[s] = buildDistancePairSet(anchors, pairSeed);
        }
        double[][] observed = ensemble(pairSets, baseline);

        printCandidateDiagnostics(anchors);
        System.out.println("  POSITION SELECTORS (BEST orientation fixed for every selector)");
        printFixedSelector("BEST_SCORE", anchors, pairSets, baseline,
                selectedIndices(anchors, Selector.BEST_SCORE), observed);
        printFixedSelector("LOWEST_VALID_SCORE", anchors, pairSets, baseline,
                selectedIndices(anchors, Selector.LOWEST_VALID_SCORE), observed);
        printFixedSelector("MEDIAN_VALID_SCORE", anchors, pairSets, baseline,
                selectedIndices(anchors, Selector.MEDIAN_VALID_SCORE), observed);
        printFixedSelector("CENTER_NEAREST_VALID", anchors, pairSets, baseline,
                selectedIndices(anchors, Selector.CENTER_NEAREST_VALID), observed);
        printFixedSelector("EDGE_FARTHEST_VALID", anchors, pairSets, baseline,
                selectedIndices(anchors, Selector.EDGE_FARTHEST_VALID), observed);

        SplittableRandom random = new SplittableRandom(mix64(worldSeed
                ^ 0x3C6EF372FE94F82BL
                ^ (type.ordinal() * 0x9E3779B97F4A7C15L)));
        double[][][] randomValid = new double[REPLICATES][][];
        double[][][] randomAll = new double[REPLICATES][][];
        double[][][] weightedValid = new double[REPLICATES][][];
        double[] shiftValid = new double[REPLICATES];
        double[] shiftAll = new double[REPLICATES];
        double[] shiftWeighted = new double[REPLICATES];
        double[] scoreValid = new double[REPLICATES], scoreAll = new double[REPLICATES], scoreWeighted = new double[REPLICATES];
        double[] radiusValid = new double[REPLICATES], radiusAll = new double[REPLICATES], radiusWeighted = new double[REPLICATES];

        for (int rep = 0; rep < REPLICATES; rep++) {
            int[] rv = randomValidIndices(anchors, random);
            int[] ra = randomAllIndices(anchors, random);
            int[] wv = weightedValidIndices(anchors, random);
            Layout lv = buildLayout(anchors, rv);
            Layout la = buildLayout(anchors, ra);
            Layout lw = buildLayout(anchors, wv);
            randomValid[rep] = ensemble(pairSets, lv);
            randomAll[rep] = ensemble(pairSets, la);
            weightedValid[rep] = ensemble(pairSets, lw);
            shiftValid[rep] = meanPositionShiftKm(baseline, lv);
            shiftAll[rep] = meanPositionShiftKm(baseline, la);
            shiftWeighted[rep] = meanPositionShiftKm(baseline, lw);
            scoreValid[rep] = meanSelectedScore(anchors, rv);
            scoreAll[rep] = meanSelectedScore(anchors, ra);
            scoreWeighted[rep] = meanSelectedScore(anchors, wv);
            radiusValid[rep] = meanSelectedRadiusKm(anchors, rv);
            radiusAll[rep] = meanSelectedRadiusKm(anchors, ra);
            radiusWeighted[rep] = meanSelectedRadiusKm(anchors, wv);
        }

        System.out.println("  STOCHASTIC SELECTORS (499 replicates; one-sided upper-tail empirical p)");
        for (int bin = 0; bin < EDGES.length - 1; bin++) {
            System.out.printf("  BIN=%.0f-%.0fkm eligiblePairs=%d sampledPairs=%d "
                            + "BEST_SCORE coherence=%.5f alignment=%.5f%n",
                    EDGES[bin], EDGES[bin + 1],
                    pairSets[0].candidateCounts[bin], pairSets[0].counts[bin],
                    observed[bin][0], observed[bin][1]);
            printRandomMetric("RANDOM_VALID", observed[bin][1], column(randomValid, bin, 1));
            printRandomMetric("RANDOM_ALL_24", observed[bin][1], column(randomAll, bin, 1));
            printRandomMetric("SCORE_WEIGHTED_VALID", observed[bin][1], column(weightedValid, bin, 1));
        }
        System.out.printf("  RANDOM_SELECTION_PROFILE meanScore valid=%.5f all=%.5f weighted=%.5f | meanRadiusKm valid=%.3f all=%.3f weighted=%.3f%n",
                mean(scoreValid), mean(scoreAll), mean(scoreWeighted),
                mean(radiusValid), mean(radiusAll), mean(radiusWeighted));
        System.out.printf("  MEAN_POSITION_SHIFT_KM randomValid=%.3f randomAll=%.3f weightedValid=%.3f%n",
                mean(shiftValid), mean(shiftAll), mean(shiftWeighted));
    }

    private static void printCandidateDiagnostics(List<Anchor> anchors) {
        double bestScore = 0, centerScore = 0, bestRadius = 0, centerRadius = 0;
        double minScore = 0, meanValidScore = 0;
        int validTotal = 0;
        double sumX = 0, sumY = 0, sumXX = 0, sumYY = 0, sumXY = 0;
        long n = 0;
        for (Anchor a : anchors) {
            Candidate best = a.candidates[a.bestIndex];
            int centerIndex = selectedIndex(a, Selector.CENTER_NEAREST_VALID);
            Candidate center = a.candidates[centerIndex];
            bestScore += best.score;
            centerScore += center.score;
            bestRadius += best.radius;
            centerRadius += center.radius;
            double localScore = 0;
            for (int idx : a.validIndices) {
                localScore += a.candidates[idx].score;
                validTotal++;
            }
            meanValidScore += localScore / a.validIndices.length;
            double mx = 0, my = 0;
            for (Candidate c : a.candidates) { mx += c.score; my += c.radius; }
            mx /= a.candidates.length;
            my /= a.candidates.length;
            for (Candidate c : a.candidates) {
                double x = c.score - mx, y = c.radius - my;
                sumX += x; sumY += y; sumXX += x*x; sumYY += y*y; sumXY += x*y; n++;
            }
        }
        int count = anchors.size();
        double corrDenom = Math.sqrt(Math.max(0, sumXX * sumYY));
        double withinCellCorr = corrDenom > 1e-15 ? sumXY / corrDenom : Double.NaN;
        System.out.printf("  CANDIDATE DIAGNOSTICS anchors=%d candidatesPerAnchor=%d validCandidates=%d "
                        + "meanValidPerAnchor=%.2f%n",
                count, CANDIDATES, validTotal, validTotal / (double) count);
        System.out.printf("    bestScoreMean=%.5f validMeanScorePerCell=%.5f centerNearestScoreMean=%.5f%n",
                bestScore/count, meanValidScore/count, centerScore/count);
        System.out.printf("    bestRadiusMeanKm=%.3f centerNearestRadiusMeanKm=%.3f "
                        + "withinCellCorr(score,radius)=%.5f%n",
                bestRadius/count, centerRadius/count, withinCellCorr);
    }

    private static void printFixedSelector(String name, List<Anchor> anchors,
                                           DistancePairSet[] pairSets, Layout baseline,
                                           int[] indices, double[][] observed) {
        Layout layout = buildLayout(anchors, indices);
        double[][] values = ensemble(pairSets, layout);
        double shift = meanPositionShiftKm(baseline, layout);
        double radius = meanSelectedRadiusKm(anchors, indices);
        double score = meanSelectedScore(anchors, indices);
        System.out.printf("    %-22s meanScore=%.5f meanRadiusKm=%.3f shiftKm=%.3f",
                name, score, radius, shift);
        for (int b = 1; b < EDGES.length - 1; b++) {
            System.out.printf(" | %s align=%.5f deltaVsBest=%+.5f",
                    binName(b), values[b][1], values[b][1] - observed[b][1]);
        }
        System.out.println();
    }

    private static void printRandomMetric(String name, double baseline, double[] values) {
        double[] finite = Arrays.stream(values).filter(Double::isFinite).sorted().toArray();
        if (!Double.isFinite(baseline) || finite.length == 0) {
            System.out.printf("    %s baseline=NA n=%d%n", name, finite.length);
            return;
        }
        double avg = mean(finite);
        int ge = 0;
        for (double v : finite) if (v >= baseline) ge++;
        double pUpper = (1.0 + ge) / (finite.length + 1.0);
        int q05 = (int) Math.floor((finite.length - 1) * 0.05);
        int q95 = (int) Math.floor((finite.length - 1) * 0.95);
        System.out.printf("    %-22s randomMean=%.5f deltaBest=%.5f q05=%.5f q95=%.5f pUpper=%.5f n=%d%n",
                name, avg, baseline - avg, finite[q05], finite[q95], pUpper, finite.length);
    }

    private static String binName(int bin) {
        return String.format(Locale.ROOT, "%.0f-%.0fkm", EDGES[bin], EDGES[bin + 1]);
    }

    private static int[] selectedIndices(List<Anchor> anchors, Selector selector) {
        int[] out = new int[anchors.size()];
        for (int i = 0; i < anchors.size(); i++) out[i] = selectedIndex(anchors.get(i), selector);
        return out;
    }

    private static int selectedIndex(Anchor a, Selector selector) {
        int[] valid = a.validIndices;
        switch (selector) {
            case BEST_SCORE: return a.bestIndex;
            case LOWEST_VALID_SCORE: {
                int best = valid[0];
                for (int idx : valid) if (a.candidates[idx].score < a.candidates[best].score) best = idx;
                return best;
            }
            case MEDIAN_VALID_SCORE: {
                double[] scores = Arrays.stream(valid).mapToDouble(i -> a.candidates[i].score).sorted().toArray();
                double median = scores.length % 2 == 1 ? scores[scores.length/2]
                        : 0.5 * (scores[scores.length/2-1] + scores[scores.length/2]);
                int best = valid[0]; double delta = Math.abs(a.candidates[best].score - median);
                for (int idx : valid) {
                    double d = Math.abs(a.candidates[idx].score - median);
                    if (d < delta) { best = idx; delta = d; }
                }
                return best;
            }
            case CENTER_NEAREST_VALID: {
                int best = valid[0];
                for (int idx : valid) if (a.candidates[idx].radius < a.candidates[best].radius) best = idx;
                return best;
            }
            case EDGE_FARTHEST_VALID: {
                int best = valid[0];
                for (int idx : valid) if (a.candidates[idx].radius > a.candidates[best].radius) best = idx;
                return best;
            }
            default: throw new IllegalArgumentException("Unsupported deterministic selector " + selector);
        }
    }

    private static int[] randomValidIndices(List<Anchor> anchors, SplittableRandom random) {
        int[] out = new int[anchors.size()];
        for (int i = 0; i < out.length; i++) {
            int[] valid = anchors.get(i).validIndices;
            out[i] = valid[random.nextInt(valid.length)];
        }
        return out;
    }

    private static int[] randomAllIndices(List<Anchor> anchors, SplittableRandom random) {
        int[] out = new int[anchors.size()];
        for (int i = 0; i < out.length; i++) out[i] = random.nextInt(CANDIDATES);
        return out;
    }

    private static int[] weightedValidIndices(List<Anchor> anchors, SplittableRandom random) {
        int[] out = new int[anchors.size()];
        for (int i = 0; i < out.length; i++) {
            Anchor a = anchors.get(i);
            double total = 0;
            for (int idx : a.validIndices) total += Math.max(1e-9, a.candidates[idx].score);
            double roll = random.nextDouble(total);
            out[i] = a.validIndices[a.validIndices.length - 1];
            for (int idx : a.validIndices) {
                roll -= Math.max(1e-9, a.candidates[idx].score);
                if (roll < 0) { out[i] = idx; break; }
            }
        }
        return out;
    }

    private static Layout buildLayout(List<Anchor> anchors, int[] positionIndices) {
        double[][] positions = new double[anchors.size()][2];
        double[][] axes = new double[anchors.size()][2];
        for (int i = 0; i < anchors.size(); i++) {
            Anchor a = anchors.get(i);
            Candidate p = a.candidates[positionIndices[i]];
            Candidate bestAxis = a.candidates[a.bestIndex];
            positions[i][0] = p.x; positions[i][1] = p.z;
            axes[i][0] = bestAxis.tx; axes[i][1] = bestAxis.tz;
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

    private static double meanSelectedRadiusKm(List<Anchor> anchors, int[] indices) {
        double sum = 0;
        for (int i = 0; i < anchors.size(); i++) sum += anchors.get(i).candidates[indices[i]].radius / 1000.0;
        return sum / anchors.size();
    }

    private static double meanSelectedScore(List<Anchor> anchors, int[] indices) {
        double sum = 0;
        for (int i = 0; i < anchors.size(); i++) sum += anchors.get(i).candidates[indices[i]].score;
        return sum / anchors.size();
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
            double coherence = 0, alignment = 0; int count = 0;
            for (PairIndex pair : set.pairs[b]) {
                double ax = layout.axes[pair.a][0], az = layout.axes[pair.a][1];
                double bx = layout.axes[pair.b][0], bz = layout.axes[pair.b][1];
                double dot = ax * bx + az * bz;
                coherence += dot * dot;
                double dx = layout.positions[pair.b][0] - layout.positions[pair.a][0];
                double dz = layout.positions[pair.b][1] - layout.positions[pair.a][1];
                double len = Math.hypot(dx, dz);
                if (len > 0) alignment += 0.5 * (Math.abs((ax*dx + az*dz)/len)
                        + Math.abs((bx*dx + bz*dz)/len));
                count++;
            }
            out[b][0] = count == 0 ? Double.NaN : coherence / count;
            out[b][1] = count == 0 ? Double.NaN : alignment / count;
        }
        return out;
    }

    private static DistancePairSet buildDistancePairSet(List<Anchor> anchors, long seed) {
        @SuppressWarnings("unchecked") List<PairIndex>[][] strata = new List[EDGES.length - 1][DIRECTION_SECTORS];
        for (int b = 0; b < strata.length; b++) for (int s = 0; s < DIRECTION_SECTORS; s++) strata[b][s] = new ArrayList<>();
        SplittableRandom random = new SplittableRandom(seed ^ 0xD1B54A32D192ED03L);
        for (int i = 0; i < anchors.size(); i++) for (int j = i + 1; j < anchors.size(); j++) {
            Anchor a = anchors.get(i), b = anchors.get(j);
            double dx = b.x - a.x, dz = b.z - a.z;
            double km = Math.hypot(dx, dz) / 1000.0;
            int bin = -1;
            for (int k = 0; k < EDGES.length - 1; k++) if (km >= EDGES[k] && km < EDGES[k+1]) { bin = k; break; }
            if (bin < 0) continue;
            double bearing = Math.atan2(dz, dx);
            if (bearing < 0) bearing += Math.PI;
            if (bearing >= Math.PI) bearing -= Math.PI;
            int sector = Math.min(DIRECTION_SECTORS - 1, (int)(bearing / Math.PI * DIRECTION_SECTORS));
            strata[bin][sector].add(new PairIndex(i, j));
        }
        @SuppressWarnings("unchecked") List<PairIndex>[] compact = new List[strata.length];
        int[] counts = new int[strata.length], candidates = new int[strata.length];
        for (int bin = 0; bin < strata.length; bin++) {
            int total = 0; for (int s = 0; s < DIRECTION_SECTORS; s++) total += strata[bin][s].size();
            candidates[bin] = total;
            if (total == 0) { compact[bin] = List.of(); continue; }
            int target = Math.min(MAX_PAIRS_PER_BIN, Math.max(1, (int)Math.floor(total * PAIR_FRACTION)));
            int[] quota = new int[DIRECTION_SECTORS]; double[] remainder = new double[DIRECTION_SECTORS]; int assigned = 0;
            for (int s = 0; s < DIRECTION_SECTORS; s++) {
                double exact = target * (strata[bin][s].size() / (double)total);
                quota[s] = Math.min(strata[bin][s].size(), (int)Math.floor(exact));
                remainder[s] = exact - Math.floor(exact); assigned += quota[s];
            }
            List<Integer> order = new ArrayList<>(); for (int s = 0; s < DIRECTION_SECTORS; s++) order.add(s);
            for (int i = order.size()-1; i > 0; i--) Collections.swap(order, i, random.nextInt(i+1));
            order.sort((a,b) -> Double.compare(remainder[b], remainder[a]));
            while (assigned < target) {
                boolean progressed = false;
                for (int s : order) if (quota[s] < strata[bin][s].size()) {
                    quota[s]++; assigned++; progressed = true; if (assigned == target) break;
                }
                if (!progressed) break;
            }
            List<PairIndex> selected = new ArrayList<>(target);
            for (int s = 0; s < DIRECTION_SECTORS; s++) {
                List<PairIndex> list = strata[bin][s];
                for (int i = list.size()-1; i > 0; i--) Collections.swap(list, i, random.nextInt(i+1));
                selected.addAll(list.subList(0, quota[s]));
            }
            for (int i = selected.size()-1; i > 0; i--) Collections.swap(selected, i, random.nextInt(i+1));
            compact[bin] = List.copyOf(selected); counts[bin] = selected.size();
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
            List<Integer> valid = new ArrayList<>();
            int bestIndex = 0;
            for (int c = 0; c < CANDIDATES; c++) {
                long ch = hash(shapeHash ^ CANDIDATE_SALT, cx + c, cz - c);
                double x = (cx + 0.08 + unit(ch) * 0.84) * cellSize;
                double z = (cz + 0.08 + unit(ch ^ 0x9E3779B97F4A7C15L) * 0.84) * cellSize;
                TectonicPlateGenerator.Sample s = tect.sample((int)Math.round(x), (int)Math.round(z));
                double score = type == Type.TRENCH ? s.trenchFactor() : s.ridgeFactor();
                double tx = -s.boundaryNormalZ(), tz = s.boundaryNormalX();
                double norm = Math.hypot(tx, tz);
                if (norm > 1e-12) { tx /= norm; tz /= norm; } else { tx = 1; tz = 0; }
                double[] axis = {tx, tz}; canonicalize(axis);
                double dx = x - (cx + 0.5) * cellSize;
                double dz = z - (cz + 0.5) * cellSize;
                candidates[c] = new Candidate(x, z, score, axis[0], axis[1], Math.hypot(dx, dz));
                if (score >= VALID_THRESHOLD) valid.add(c);
                if (score > candidates[bestIndex].score || c == 0) bestIndex = c;
            }
            if (candidates[bestIndex].score < VALID_THRESHOLD || valid.isEmpty()) continue;
            int[] validIndices = valid.stream().mapToInt(Integer::intValue).toArray();
            Candidate best = candidates[bestIndex];
            out.add(new Anchor(cx, cz, cellSize, best.x, best.z, best.tx, best.tz,
                    type, candidates, bestIndex, validIndices));
        }
        return out;
    }

    private static double[] column(double[][][] values, int bin, int metric) {
        double[] out = new double[values.length];
        for (int i = 0; i < values.length; i++) out[i] = values[i][bin][metric];
        return out;
    }
    private static double mean(double[] values) { return Arrays.stream(values).average().orElse(Double.NaN); }
    private static void canonicalize(double[] a) { if (a[0] < 0 || (a[0] == 0 && a[1] < 0)) { a[0] = -a[0]; a[1] = -a[1]; } }
    private static long hash(long base, long x, long z) { return mix64(base ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL)); }
    private static long mix64(long v) { v = (v ^ (v >>> 30)) * 0xBF58476D1CE4E5B9L; v = (v ^ (v >>> 27)) * 0x94D049BB133111EBL; return v ^ (v >>> 31); }
    private static double unit(long v) { return (v >>> 11) * 0x1.0p-53; }

    private enum Type { TRENCH, RIDGE }
    private enum Selector { BEST_SCORE, LOWEST_VALID_SCORE, MEDIAN_VALID_SCORE, CENTER_NEAREST_VALID, EDGE_FARTHEST_VALID }
    private record Candidate(double x, double z, double score, double tx, double tz, double radius) {}
    private record Anchor(long cellX, long cellZ, double cellSize, double x, double z,
                          double tx, double tz, Type type, Candidate[] candidates,
                          int bestIndex, int[] validIndices) {}
    private record Layout(double[][] positions, double[][] axes) {}
    private record PairIndex(int a, int b) {}
    private record DistancePairSet(List<PairIndex>[] pairs, int[] counts, int[] candidateCounts) {}
}
