package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.*;

/**
 * V39 - PAIRED COMPONENT VALIDATION for island macro-network anchor selection.
 * Diagnostic experiment only. Does not modify production world generation.
 *
 * Fixed design:
 *  - Same world seeds, cell population, 24 candidate coordinates, plate samples,
 *    tectonic axes, and pair sets across all score variants.
 *  - Anchor inclusion is determined once by the original product score, as in V37.
 *  - PRODUCT-selected axes are fixed for every selector; only anchor positions vary.
 *  - Each selector then chooses among ALL 24 candidates, avoiding variant-specific
 *    validity filtering that would confound the ablation.
 *  - Pair identities/distance bins are fixed from original PRODUCT positions.
 *  - Paired randomization swaps PRODUCT/alternative positions at the anchor level,
 *    preserving dependence among pairs that share an anchor.
 *
 * Variants:
 *  PRODUCT       = boundaryFactor * directionally-correct motion (original factor)
 *  BOUNDARY      = boundaryFactor only
 *  MOTION        = directionally-correct motion only
 *  INVERTED      = boundaryFactor * directionally-wrong motion
 */
public final class IslandMacroNetworkExperimentV39 {
    private static final long CELL_SALT = 0x243F6A8885A308D3L;
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;
    private static final long TECTONIC_SALT = 0x6A09E667F3BCC909L;
    private static final long PAIR_SALT = 0x632BE59BD9B4E019L;
    private static final long RANDOM_SALT = 0x9E3779B97F4A7C15L;

    private static final long[] SEEDS = {
            123456789L, 987654321L, 20261112L, 8675309L, 314159265L
    };
    private static final int CANDIDATES = 24;
    private static final int MIN_CELL = -80;
    private static final int MAX_CELL = 80;
    private static final int REPLICATES = 499;
    private static final int RANDOMIZATION_REPLICATES = 4999;
    private static final int PAIR_SAMPLES = 8;
    private static final int MAX_PAIRS_PER_BIN = 256;
    private static final double PAIR_FRACTION = 0.70;
    private static final int DIRECTION_SECTORS = 8;
    private static final double ORIGINAL_VALID_THRESHOLD = 0.025;
    private static final double[] EDGES = {0, 100, 250, 500, 1000, 2000};

    private IslandMacroNetworkExperimentV39() {}

    public static void main(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();
        System.out.println("============================================================");
        System.out.println("V39 - PAIRED COMPONENT VALIDATION");
        System.out.println("Fixed anchors/candidates/pairs; PRODUCT axes fixed; positions vary by selector");
        System.out.println("Paired anchor-level randomization; split by TRENCH/RIDGE and distance band");
        System.out.println("Seeds=" + SEEDS.length + " candidates=" + CANDIDATES
                + " randomizationReplicates=" + RANDOMIZATION_REPLICATES + " pairSamples=" + PAIR_SAMPLES);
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
        System.out.println("\nV39 COMPLETE");
    }

    private static void runType(long worldSeed, Type type, List<Anchor> allAnchors) {
        List<Anchor> anchors = allAnchors.stream().filter(a -> a.type == type).toList();
        if (anchors.size() < 2) {
            System.out.printf("  %s SKIP anchors=%d%n", type, anchors.size());
            return;
        }

        int[] product = select(anchors, Variant.PRODUCT);
        Layout baseline = buildFixedAxisLayout(anchors, product, product);
        DistancePairSet[] pairSets = new DistancePairSet[PAIR_SAMPLES];
        for (int s = 0; s < PAIR_SAMPLES; s++) {
            long pairSeed = worldSeed ^ (type.ordinal() * 0xD1B54A32D192ED03L)
                    ^ (PAIR_SALT * (s + 1L));
            pairSets[s] = buildDistancePairSet(anchors, pairSeed);
        }

        double[][] base = ensemble(pairSets, baseline);
        System.out.printf(Locale.ROOT, "\n  TYPE %s anchors=%d%n", type, anchors.size());
        System.out.println("    AXES: fixed to PRODUCT-selected candidate at every anchor");
        printSelectionStats("PRODUCT", anchors, product, baseline);

        for (Variant variant : Variant.values()) {
            if (variant == Variant.PRODUCT) continue;
            int[] selected = select(anchors, variant);
            Layout alternative = buildFixedAxisLayout(anchors, selected, product);
            double[][] metrics = ensemble(pairSets, alternative);
            printSelectionStats(variant.name(), anchors, selected, alternative);
            System.out.printf(Locale.ROOT, "    PAIRED PRODUCT - %s (same pair identities):%n", variant);
            double[] pValues = pairedRandomization(worldSeed, type, variant, anchors,
                    product, selected, pairSets, base);
            for (int b = 0; b < EDGES.length - 1; b++) {
                double delta = diff(base[b][1], metrics[b][1]);
                System.out.printf(Locale.ROOT,
                        "      %4.0f-%4.0f km n=%4d productMinusAlt=%+.5f pOneSided=%.5f reps=%d%n",
                        EDGES[b], EDGES[b + 1], pairSets[0].counts[b], delta,
                        pValues[b], RANDOMIZATION_REPLICATES);
            }
        }
        printPairCounts(pairSets);
    }

    /*
     * Randomization unit is the anchor, not the pair. Each replicate independently
     * swaps PRODUCT/alternative position assignments at each anchor, then recomputes
     * the complete pair metric. This preserves dependence among pairs sharing anchors.
     * PRODUCT axes remain fixed in both layouts.
     */
    private static double[] pairedRandomization(long worldSeed, Type type, Variant variant,
                                                List<Anchor> anchors, int[] product,
                                                int[] alternative, DistancePairSet[] pairSets,
                                                double[][] observedProduct) {
        int bins = EDGES.length - 1;
        int[] exceed = new int[bins];
        int[] valid = new int[bins];
        double[][] observedAlt = ensemble(pairSets,
                buildFixedAxisLayout(anchors, alternative, product));
        double[] observedDelta = new double[bins];
        for (int b = 0; b < bins; b++)
            observedDelta[b] = diff(observedProduct[b][1], observedAlt[b][1]);

        long seed = worldSeed ^ RANDOM_SALT
                ^ (type.ordinal() * 0xD1B54A32D192ED03L)
                ^ (variant.ordinal() * 0x94D049BB133111EBL);
        for (int r = 0; r < RANDOMIZATION_REPLICATES; r++) {
            SplittableRandom random = new SplittableRandom(seed
                    ^ (r * 0x9E3779B97F4A7C15L));
            int[] layoutA = new int[anchors.size()];
            int[] layoutB = new int[anchors.size()];
            for (int i = 0; i < anchors.size(); i++) {
                boolean swap = random.nextBoolean();
                layoutA[i] = swap ? alternative[i] : product[i];
                layoutB[i] = swap ? product[i] : alternative[i];
            }
            double[][] a = ensemble(pairSets,
                    buildFixedAxisLayout(anchors, layoutA, product));
            double[][] b = ensemble(pairSets,
                    buildFixedAxisLayout(anchors, layoutB, product));
            for (int bin = 0; bin < bins; bin++) {
                double delta = diff(a[bin][1], b[bin][1]);
                if (Double.isFinite(delta) && Double.isFinite(observedDelta[bin])) {
                    valid[bin]++;
                    if (delta >= observedDelta[bin]) exceed[bin]++;
                }
            }
        }
        double[] p = new double[bins];
        for (int b = 0; b < bins; b++)
            p[b] = valid[b] == 0 ? Double.NaN : (exceed[b] + 1.0) / (valid[b] + 1.0);
        return p;
    }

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

    private static void runRandomAllCandidateBenchmark(long worldSeed, Type type,
                                                        List<Anchor> anchors,
                                                        DistancePairSet[] pairSets,
                                                        double[][] baseline) {
        double[][] sum = new double[EDGES.length - 1][2];
        int[][] count = new int[EDGES.length - 1][2];
        int[] exceedAlignment = new int[EDGES.length - 1];
        int[] validReplicates = new int[EDGES.length - 1];
        for (int r = 0; r < REPLICATES; r++) {
            SplittableRandom random = new SplittableRandom(worldSeed ^ RANDOM_SALT
                    ^ (type.ordinal() * 0xD1B54A32D192ED03L) ^ (r * 0x94D049BB133111EBL));
            int[] indices = new int[anchors.size()];
            for (int i = 0; i < indices.length; i++) indices[i] = random.nextInt(CANDIDATES);
            double[][] values = ensemble(pairSets, buildLayout(anchors, indices));
            for (int b = 0; b < values.length; b++) {
                if (Double.isFinite(values[b][0])) { sum[b][0] += values[b][0]; count[b][0]++; }
                if (Double.isFinite(values[b][1])) {
                    sum[b][1] += values[b][1]; count[b][1]++;
                    validReplicates[b]++;
                    if (values[b][1] >= baseline[b][1]) exceedAlignment[b]++;
                }
            }
        }
        System.out.println("    RANDOM_ALL_24 benchmark (499 independent layouts):");
        for (int b = 0; b < EDGES.length - 1; b++) {
            double meanC = count[b][0] == 0 ? Double.NaN : sum[b][0] / count[b][0];
            double meanA = count[b][1] == 0 ? Double.NaN : sum[b][1] / count[b][1];
            double p = validReplicates[b] == 0 ? Double.NaN
                    : (exceedAlignment[b] + 1.0) / (validReplicates[b] + 1.0);
            System.out.printf(Locale.ROOT,
                    "      %4.0f-%4.0f km randomC=%.5f randomA=%.5f productA=%s pUpper=%.4f reps=%d%n",
                    EDGES[b], EDGES[b + 1], meanC, meanA,
                    fmt(baseline[b][1]), p, validReplicates[b]);
        }
    }

    private static void printPairCounts(DistancePairSet[] sets) {
        System.out.println("    PAIR COUNTS (sample 0 / candidate universe):");
        for (int b = 0; b < EDGES.length - 1; b++) {
            System.out.printf(Locale.ROOT, "      %4.0f-%4.0f km selected=%d universe=%d%n",
                    EDGES[b], EDGES[b + 1], sets[0].counts[b], sets[0].candidateCounts[b]);
        }
    }

    private static int[] select(List<Anchor> anchors, Variant variant) {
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

    private static double componentScore(Candidate c, Variant variant) {
        return switch (variant) {
            case PRODUCT -> c.score;
            case BOUNDARY -> c.boundary;
            case MOTION -> c.motion;
            case INVERTED -> c.boundary * c.wrongMotion;
        };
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

    private static DistancePairSet buildDistancePairSet(List<Anchor> anchors, long seed) {
        @SuppressWarnings("unchecked")
        List<PairIndex>[][] strata = new List[EDGES.length - 1][DIRECTION_SECTORS];
        for (int b = 0; b < strata.length; b++)
            for (int s = 0; s < DIRECTION_SECTORS; s++) strata[b][s] = new ArrayList<>();
        SplittableRandom random = new SplittableRandom(seed ^ 0xD1B54A32D192ED03L);
        for (int i = 0; i < anchors.size(); i++) for (int j = i + 1; j < anchors.size(); j++) {
            Anchor a = anchors.get(i), b = anchors.get(j);
            double dx = b.x - a.x, dz = b.z - a.z;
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
    private enum Variant { PRODUCT, BOUNDARY, MOTION, INVERTED }
    private record Candidate(double x, double z, double score, double boundary, double motion,
                             double wrongMotion, double tx, double tz, double radius) {}
    private record Anchor(long cellX, long cellZ, double cellSize, double x, double z,
                          double tx, double tz, Type type, Candidate[] candidates, int bestIndex) {}
    private record Layout(double[][] positions, double[][] axes) {}
    private record PairIndex(int a, int b) {}
    private record DistancePairSet(List<PairIndex>[] pairs, int[] counts, int[] candidateCounts) {}
}
