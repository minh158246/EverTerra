package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.*;

/**
 * V44 - NATIVE-DISTANCE BINNING AND PAIR-SAMPLE STABILITY AUDIT.
 * Diagnostic experiment only. Does not modify production world generation.
 *
 * Reuses V43's seeds, anchor population, 24 candidates, PRODUCT axes, selectors,
 * and deterministic pair-sampling procedure.
 *
 * For every selector, reports two distinct estimands:
 *  1) FIXED: evaluate PRODUCT and alternative positions on the same pair identities
 *     and distance bins derived from PRODUCT positions (controlled V43 comparison).
 *  2) NATIVE: evaluate PRODUCT on pairs/bins derived from PRODUCT positions and
 *     alternative on pairs/bins derived from alternative positions. This describes
 *     each selected network in its own geographic distance classes; it is NOT a
 *     paired causal test because pair identities and bin membership may differ.
 *
 * Eight independent pair samples are retained. Native per-sample deltas, standard
 * deviation, min/max, and pair counts expose sensitivity to sampled pair sets.
 * PRODUCT axes remain fixed for every selector; only anchor positions vary.
 *
 * No inferential p-values are emitted for NATIVE comparisons because their pair
 * populations/bin membership differ between layouts. No production changes.
 */
public final class IslandMacroNetworkExperimentV44 {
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
    private static final int PAIR_SAMPLES = 8;
    private static final int MAX_PAIRS_PER_BIN = 256;
    private static final double PAIR_FRACTION = 0.70;
    private static final int DIRECTION_SECTORS = 8;
    private static final double ORIGINAL_VALID_THRESHOLD = 0.025;
    private static final double[] EDGES = {0, 100, 250, 500, 1000, 2000};


    private IslandMacroNetworkExperimentV44() {}

    public static void main(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();
        System.out.println("============================================================");
        System.out.println("V44 - NATIVE-DISTANCE BINNING VALIDATION");
        System.out.println("Fixed anchors/candidates; PRODUCT axes fixed; fixed-bin vs native-bin evaluation");
        System.out.println("Eight deterministic pair samples; native-bin sample stability audit");
        System.out.println("Focused ratios B:M = {0.80, 0.90, 1.10, 1.25}; b+m=2");
        System.out.println("Native comparisons are descriptive, not paired inferential tests");
        System.out.println("Seeds=" + SEEDS.length + " candidates=" + CANDIDATES
                + " pairSamples=" + PAIR_SAMPLES);
        System.out.println("============================================================");

        for (long seed : SEEDS) {
            List<Anchor> anchors = sampleAnchors(seed, cfg);
            System.out.printf(Locale.ROOT, "\nSEED %d anchors=%d%n", seed, anchors.size());
            if (anchors.size() < 2) {
                System.out.println("SKIP: insufficient anchors");
                continue;
            }
            for (Type type : Type.values()) runType(seed, type, anchors);
        }
        System.out.println("\nV44 COMPLETE");
    }

    private static void runType(long worldSeed, Type type, List<Anchor> allAnchors) {
        List<Anchor> anchors = allAnchors.stream().filter(a -> a.type == type).toList();
        if (anchors.size() < 2) {
            System.out.printf("  %s SKIP anchors=%d%n", type, anchors.size());
            return;
        }

        int[] product = select(anchors, ScoreVariant.PRODUCT);
        Layout productLayout = buildFixedAxisLayout(anchors, product, product);

        DistancePairSet[] fixedPairSets = new DistancePairSet[PAIR_SAMPLES];
        for (int sample = 0; sample < PAIR_SAMPLES; sample++) {
            long pairSeed = worldSeed ^ (type.ordinal() * 0xD1B54A32D192ED03L)
                    ^ (PAIR_SALT * (sample + 1L));
            fixedPairSets[sample] = buildDistancePairSet(anchors, productLayout, pairSeed);
        }
        double[][] productFixed = ensemble(fixedPairSets, productLayout);

        System.out.printf(Locale.ROOT, "\\n  TYPE %s anchors=%d%n", type, anchors.size());
        printScoreFactorizationCheck(anchors);
        printSelectionStats("PRODUCT", anchors, product, productLayout);
        System.out.println("    FIXED: both layouts measured on PRODUCT-derived pair identities/bins");
        System.out.println("    NATIVE: each layout measured on its own positions' pair identities/bins");
        System.out.println("    dFixed = PRODUCT-fixed - alternative-fixed; dNative = PRODUCT-native - alternative-native");
        System.out.println("    NATIVE is descriptive only; pair populations differ, so no paired p-values");

        ScoreVariant[] variants = {
                ScoreVariant.RATIO_080, ScoreVariant.RATIO_090,
                ScoreVariant.RATIO_110, ScoreVariant.RATIO_125
        };
        for (ScoreVariant variant : variants) {
            int[] selected = select(anchors, variant);
            Layout alternativeLayout = buildFixedAxisLayout(anchors, selected, product);
            double[][] alternativeFixed = ensemble(fixedPairSets, alternativeLayout);

            double[][] nativeProductBySample = new double[PAIR_SAMPLES][];
            double[][] nativeAlternativeBySample = new double[PAIR_SAMPLES][];
            double[][] fixedProductBySample = new double[PAIR_SAMPLES][];
            double[][] fixedAlternativeBySample = new double[PAIR_SAMPLES][];
            int[][] productNativeCounts = new int[PAIR_SAMPLES][];
            int[][] alternativeNativeCounts = new int[PAIR_SAMPLES][];
            for (int sample = 0; sample < PAIR_SAMPLES; sample++) {
                long pairSeed = worldSeed ^ (type.ordinal() * 0xD1B54A32D192ED03L)
                        ^ (PAIR_SALT * (sample + 1L));
                DistancePairSet productNativeSet = buildDistancePairSet(anchors, productLayout, pairSeed);
                DistancePairSet alternativeNativeSet = buildDistancePairSet(anchors, alternativeLayout, pairSeed);
                double[][] pNative = distanceMetrics(productNativeSet, productLayout);
                double[][] aNative = distanceMetrics(alternativeNativeSet, alternativeLayout);
                double[][] pFixed = distanceMetrics(fixedPairSets[sample], productLayout);
                double[][] aFixed = distanceMetrics(fixedPairSets[sample], alternativeLayout);
                nativeProductBySample[sample] = alignmentColumn(pNative);
                nativeAlternativeBySample[sample] = alignmentColumn(aNative);
                fixedProductBySample[sample] = alignmentColumn(pFixed);
                fixedAlternativeBySample[sample] = alignmentColumn(aFixed);
                productNativeCounts[sample] = productNativeSet.counts;
                alternativeNativeCounts[sample] = alternativeNativeSet.counts;
            }

            double[][] nativeSummary = summarizeNativeDeltas(
                    nativeProductBySample, nativeAlternativeBySample);
            System.out.printf(Locale.ROOT,
                    "      %-12s b=%.4f m=%.4f ratioBtoM=%.3f shiftKm=%.2f%n",
                    variant.name(), variant.boundaryExponent, variant.motionExponent,
                    variant.boundaryExponent / variant.motionExponent,
                    meanPositionShiftKm(productLayout, alternativeLayout));
            for (int bin = 0; bin < EDGES.length - 1; bin++) {
                double dFixed = diff(productFixed[bin][1], alternativeFixed[bin][1]);
                int fixedN = 0, productNativeN = 0, alternativeNativeN = 0;
                for (int sample = 0; sample < PAIR_SAMPLES; sample++) {
                    fixedN += fixedPairSets[sample].counts[bin];
                    productNativeN += productNativeCounts[sample][bin];
                    alternativeNativeN += alternativeNativeCounts[sample][bin];
                }
                System.out.printf(Locale.ROOT,
                        "        %3.0f-%3.0fkm dFixed=%+.5f dNative=%+.5f sdNative=%.5f rangeNative=[%+.5f,%+.5f] nFixed=%d nPNative=%d nANative=%d%n",
                        EDGES[bin], EDGES[bin + 1], dFixed,
                        nativeSummary[bin][0], nativeSummary[bin][1],
                        nativeSummary[bin][2], nativeSummary[bin][3],
                        fixedN, productNativeN, alternativeNativeN);
            }
            printSelectionStats(variant.name(), anchors, selected, alternativeLayout);
        }
        printPairCounts(fixedPairSets);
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
}