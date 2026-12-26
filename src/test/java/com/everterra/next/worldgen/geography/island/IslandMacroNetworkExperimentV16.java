package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.*;

/**
 * V16 diagnostic only. Reconstructs production island anchor selection, then
 * audits dependence in pairwise strike-alignment observations using vertex
 * bootstrap and spatial block bootstrap. Does not modify production sources.
 */
public final class IslandMacroNetworkExperimentV16 {
    private static final long CELL_SALT = 0x243F6A8885A308D3L;
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long AXIS_SALT = 0xA4093822299F31D0L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;
    private static final long TECTONIC_SALT = 0x6A09E667F3BCC909L;
    private static final long[] SEEDS = {123456789L, 987654321L, 20261112L, 8675309L, 314159265L};
    private static final int CANDIDATES = 24;
    private static final int MIN_CELL = -80, MAX_CELL = 80;
    private static final int BOOTSTRAPS = 512;
    private static final double[] RADII_KM = {500.0, 1000.0, 2000.0};
    private static final int[] BLOCK_SIZES_CELLS = {4, 8, 16};
    private static final double ALONG_COS = Math.cos(Math.toRadians(30.0));
    private static final double ACROSS_COS = Math.cos(Math.toRadians(60.0));

    private IslandMacroNetworkExperimentV16() {}

    public static void main(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V16 - SPATIAL CORRELATION AUDIT");
        System.out.println("Seeds=" + Arrays.toString(SEEDS) + " threshold=0.025 domain=161x161");
        System.out.println("Pair observations are all same-type anchor pairs within 500/1000/2000 km.");
        System.out.println("Alignment uses the mean absolute projection of pair bearing onto both endpoint strike axes.");
        System.out.println("Dependence audit: vertex-resampling bootstrap and spatial block bootstrap (4/8/16 cell blocks), 512 replicates each.");
        System.out.println("Spatial block bootstrap resamples occupied blocks and preserves within-block pair structure.");
        System.out.println("Diagnostic only; no production source modified.");

        for (long worldSeed : SEEDS) {
            List<Anchor> anchors = sampleAnchors(worldSeed, cfg);
            long trench = anchors.stream().filter(a -> a.type == Type.TRENCH).count();
            long ridge = anchors.stream().filter(a -> a.type == Type.RIDGE).count();
            System.out.printf("%nSEED %d anchors=%d trench=%d ridge=%d%n", worldSeed, anchors.size(), trench, ridge);
            for (Type type : new Type[]{Type.TRENCH, Type.RIDGE}) {
                List<Anchor> typed = anchors.stream().filter(a -> a.type == type).toList();
                for (double radius : RADII_KM) {
                    List<Pair> pairs = buildPairs(typed, radius);
                    report(worldSeed, type, radius, typed, pairs);
                }
            }
        }
        System.out.println("\nV16 AUDIT COMPLETE");
    }

    private static List<Anchor> sampleAnchors(long worldSeed, GeographyConfig cfg) {
        GeographyEngine engine = new GeographyEngine(worldSeed, cfg);
        long islandSeed = engine.seeds().islandSeed();
        long tectonicSeed = engine.seeds().oceanSeed() ^ TECTONIC_SALT;
        double islandSize = cfg.islandSizeKm() * 1000.0;
        double cellSize = islandSize * 2.8;
        TectonicPlateGenerator tect = new TectonicPlateGenerator(
                tectonicSeed, cfg.oceanBasinSizeKm() * 1000.0 * 0.62);
        List<Anchor> out = new ArrayList<>();

        for (long cz = MIN_CELL; cz <= MAX_CELL; cz++) {
            for (long cx = MIN_CELL; cx <= MAX_CELL; cx++) {
                long cellHash = hash(islandSeed ^ CELL_SALT, cx, cz);
                if (unit(cellHash) >= cfg.islandDensity()) continue;
                long shapeHash = hash(cellHash ^ SHAPE_SALT, cx, cz);
                double mode = unit(hash(shapeHash ^ MODE_SALT, cx, cz));
                if (mode < 0.50) continue; // hotspot anchors do not enter trench/ridge pair audit

                boolean trenchMode = mode < 0.80;
                double best = Double.NEGATIVE_INFINITY;
                double bx = 0.0, bz = 0.0, tx = 0.0, tz = 1.0;
                for (int c = 0; c < CANDIDATES; c++) {
                    long ch = hash(shapeHash ^ CANDIDATE_SALT, cx + c, cz - c);
                    double x = (cx + 0.08 + unit(ch) * 0.84) * cellSize;
                    double z = (cz + 0.08 + unit(ch ^ 0x9E3779B97F4A7C15L) * 0.84) * cellSize;
                    TectonicPlateGenerator.Sample s = tect.sample((int) Math.round(x), (int) Math.round(z));
                    double score = trenchMode ? s.trenchFactor() : s.ridgeFactor();
                    if (score > best) {
                        best = score;
                        bx = x; bz = z;
                        tx = -s.boundaryNormalZ();
                        tz = s.boundaryNormalX();
                        if (tx < 0.0 || (tx == 0.0 && tz < 0.0)) { tx = -tx; tz = -tz; }
                    }
                }
                if (best < 0.025) continue; // production falls back to hotspot
                double norm = Math.hypot(tx, tz);
                if (!(norm > 0.0) || !Double.isFinite(norm)) continue;
                out.add(new Anchor(out.size(), cx, cz, bx, bz, tx / norm, tz / norm,
                        trenchMode ? Type.TRENCH : Type.RIDGE));
            }
        }
        return out;
    }

    private static List<Pair> buildPairs(List<Anchor> anchors, double radiusKm) {
        double max = radiusKm * 1000.0;
        double max2 = max * max;
        List<Pair> pairs = new ArrayList<>();
        for (int i = 0; i < anchors.size(); i++) {
            Anchor a = anchors.get(i);
            for (int j = i + 1; j < anchors.size(); j++) {
                Anchor b = anchors.get(j);
                double dx = b.x - a.x, dz = b.z - a.z;
                double d2 = dx * dx + dz * dz;
                if (d2 > max2 || d2 == 0.0) continue;
                double inv = 1.0 / Math.sqrt(d2);
                double ux = dx * inv, uz = dz * inv;
                double da = Math.abs(ux * a.tx + uz * a.tz);
                double db = Math.abs(ux * b.tx + uz * b.tz);
                double alignment = (da + db) * 0.5;
                double axisAgreement = Math.abs(a.tx * b.tx + a.tz * b.tz);
                pairs.add(new Pair(i, j, alignment, axisAgreement));
            }
        }
        return pairs;
    }

    private static void report(long seed, Type type, double radius, List<Anchor> anchors, List<Pair> pairs) {
        if (pairs.isEmpty()) {
            System.out.printf("  %s @%.0fkm anchors=%d pairs=0%n", type, radius, anchors.size());
            return;
        }
        double observed = weightedRate(pairs, null);
        double naiveSe = Math.sqrt(observed * (1.0 - observed) / pairs.size());
        double axisMean = pairs.stream().mapToDouble(p -> p.axisAgreement).average().orElse(0.0);
        int[] degree = new int[anchors.size()];
        for (Pair p : pairs) { degree[p.a]++; degree[p.b]++; }
        int participating = 0, maxDegree = 0, degreeSum = 0;
        for (int d : degree) { if (d > 0) participating++; maxDegree = Math.max(maxDegree, d); degreeSum += d; }
        double meanDegree = participating == 0 ? 0 : (double) degreeSum / participating;

        long bootSeed = mix64(seed ^ ((long) type.ordinal() << 48) ^ Double.doubleToLongBits(radius));
        double[] vertex = vertexBootstrap(pairs, anchors.size(), bootSeed ^ 0x6A09E667F3BCC909L);
        double vertexSe = sd(vertex);
        double vertexNeff = effectiveN(observed, vertexSe);
        System.out.printf("  %s @%.0fkm anchors=%d participating=%d pairs=%d along<=30=%.2f%% meanEndpointAxisAgreement=%.4f%n",
                type, radius, anchors.size(), participating, pairs.size(), observed * 100.0, axisMean);
        System.out.printf("    GRAPH degreeMean=%.2f maxDegree=%d sharedEndpointPairFraction=%.2f%% naiveBinomialSE=%.2f%% vertexBootstrapSE=%.2f%% vertexNeff=%.1f (%.1f%% of pair count) CI95=[%.2f%%, %.2f%%]%n",
                meanDegree, maxDegree, sharedEndpointPairFraction(pairs) * 100.0,
                naiveSe * 100.0, vertexSe * 100.0, vertexNeff,
                100.0 * vertexNeff / pairs.size(), percentile(vertex, .025) * 100.0, percentile(vertex, .975) * 100.0);

        for (int blockSize : BLOCK_SIZES_CELLS) {
            double[] block = blockBootstrap(pairs, anchors, blockSize, bootSeed ^ (0x9E3779B97F4A7C15L * blockSize));
            double se = sd(block);
            double neff = effectiveN(observed, se);
            System.out.printf("    SPATIAL_BLOCK cells=%d SE=%.2f%% Neff=%.1f (%.1f%% of pair count) CI95=[%.2f%%, %.2f%%]%n",
                    blockSize, se * 100.0, neff, 100.0 * neff / pairs.size(),
                    percentile(block, .025) * 100.0, percentile(block, .975) * 100.0);
        }
    }

    private static double[] vertexBootstrap(List<Pair> pairs, int n, long seed) {
        SplittableRandom random = new SplittableRandom(seed);
        double[] out = new double[BOOTSTRAPS];
        int[] weights = new int[n];
        for (int r = 0; r < BOOTSTRAPS; r++) {
            Arrays.fill(weights, 0);
            for (int k = 0; k < n; k++) weights[random.nextInt(n)]++;
            double num = 0.0, den = 0.0;
            for (Pair p : pairs) {
                double w = (double) weights[p.a] * weights[p.b];
                if (w > 0.0) { den += w; if (p.alignment >= ALONG_COS) num += w; }
            }
            out[r] = den == 0.0 ? Double.NaN : num / den;
        }
        return finiteOnly(out);
    }

    private static double[] blockBootstrap(List<Pair> pairs, List<Anchor> anchors, int blockSize, long seed) {
        Map<Long, Integer> blockIndex = new HashMap<>();
        int[] anchorBlock = new int[anchors.size()];
        for (int i = 0; i < anchors.size(); i++) {
            Anchor a = anchors.get(i);
            long bx = Math.floorDiv(a.cellX - MIN_CELL, blockSize);
            long bz = Math.floorDiv(a.cellZ - MIN_CELL, blockSize);
            long key = (bx << 32) ^ (bz & 0xffffffffL);
            int id = blockIndex.computeIfAbsent(key, k -> blockIndex.size());
            anchorBlock[i] = id;
        }
        int blockCount = blockIndex.size();
        List<List<Integer>> members = new ArrayList<>(blockCount);
        for (int i = 0; i < blockCount; i++) members.add(new ArrayList<>());
        for (int i = 0; i < anchorBlock.length; i++) members.get(anchorBlock[i]).add(i);

        SplittableRandom random = new SplittableRandom(seed);
        double[] out = new double[BOOTSTRAPS];
        int[] multiplicity = new int[blockCount];
        for (int r = 0; r < BOOTSTRAPS; r++) {
            Arrays.fill(multiplicity, 0);
            for (int k = 0; k < blockCount; k++) multiplicity[random.nextInt(blockCount)]++;
            double num = 0.0, den = 0.0;
            for (Pair p : pairs) {
                int ba = anchorBlock[p.a], bb = anchorBlock[p.b];
                double w = ba == bb ? multiplicity[ba] : (double) multiplicity[ba] * multiplicity[bb];
                if (w > 0.0) { den += w; if (p.alignment >= ALONG_COS) num += w; }
            }
            out[r] = den == 0.0 ? Double.NaN : num / den;
        }
        return finiteOnly(out);
    }

    private static double sharedEndpointPairFraction(List<Pair> pairs) {
        if (pairs.size() < 2) return 0.0;
        long total = 0, shared = 0;
        for (int i = 0; i < pairs.size(); i++) {
            Pair a = pairs.get(i);
            for (int j = i + 1; j < pairs.size(); j++) {
                Pair b = pairs.get(j); total++;
                if (a.a == b.a || a.a == b.b || a.b == b.a || a.b == b.b) shared++;
            }
        }
        return total == 0 ? 0.0 : (double) shared / total;
    }

    private static double weightedRate(List<Pair> pairs, int[] weights) {
        double n = 0.0, d = 0.0;
        for (Pair p : pairs) {
            double w = weights == null ? 1.0 : (double) weights[p.a] * weights[p.b];
            d += w; if (p.alignment >= ALONG_COS) n += w;
        }
        return d == 0.0 ? 0.0 : n / d;
    }

    private static double[] finiteOnly(double[] values) {
        return Arrays.stream(values).filter(Double::isFinite).toArray();
    }
    private static double sd(double[] values) {
        if (values.length < 2) return 0.0;
        double mean = Arrays.stream(values).average().orElse(0.0), sum = 0.0;
        for (double v : values) sum += (v - mean) * (v - mean);
        return Math.sqrt(sum / (values.length - 1));
    }
    private static double percentile(double[] values, double q) {
        if (values.length == 0) return Double.NaN;
        double[] sorted = values.clone(); Arrays.sort(sorted);
        double pos = q * (sorted.length - 1); int lo = (int) Math.floor(pos), hi = (int) Math.ceil(pos);
        return sorted[lo] + (sorted[hi] - sorted[lo]) * (pos - lo);
    }
    private static double effectiveN(double p, double se) {
        double variance = se * se;
        return variance <= 0.0 ? Double.POSITIVE_INFINITY : p * (1.0 - p) / variance;
    }
    private static long hash(long base, long x, long z) {
        return mix64(base ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL));
    }
    private static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
    private static double unit(long value) { return (value >>> 11) * 0x1.0p-53; }

    private enum Type { TRENCH, RIDGE }
    private record Anchor(int id, long cellX, long cellZ, double x, double z, double tx, double tz, Type type) {}
    private record Pair(int a, int b, double alignment, double axisAgreement) {}
}
