package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.ArrayList;
import java.util.List;

/**
 * Fine-scale, diagnostic-only survey of island anchor and component centers.
 * Does not modify production code. Compares selection thresholds 0.025/0.075.
 */
public final class IslandAnchorFineSpatialSurvey {
    private static final long CELL_SALT = 0x243F6A8885A308D3L;
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;
    private static final long TECTONIC_SALT = 0x6A09E667F3BCC909L;
    private static final long PART_SALT = 0xD1B54A32D192ED03L;
    private static final long[] SEEDS = {
        123456789L, 987654321L, 20261112L, 8675309L, 314159265L
    };
    private static final double[] THRESHOLDS = {0.025, 0.075};
    private static final int CANDIDATES = 24;
    private static final int MIN_CELL = -40;
    private static final int MAX_CELL = 40;

    // 3 subdivisions per source cell: 243 x 243 fine spatial bins.
    private static final int SUBDIVISIONS = 3;
    private static final int GRID_SIZE = 81 * SUBDIVISIONS;
    private static final int GRID_TILES = GRID_SIZE * GRID_SIZE;

    private IslandAnchorFineSpatialSurvey() {}

    public static void main(String[] args) {
        GeographyConfig config = GeographyConfig.defaults();
        double islandSize = config.islandSizeKm() * 1000.0;
        double cellSize = islandSize * 2.8;

        System.out.println("ISLAND ANCHOR FINE SPATIAL SURVEY");
        System.out.println("Fine grid: " + GRID_SIZE + " x " + GRID_SIZE
            + " bins; each source cell is split into " + SUBDIVISIONS + " x "
            + SUBDIVISIONS + " bins.");
        System.out.println("Nearest-neighbour distances use geometric centers only, not island edges or land area.");

        for (long worldSeed : SEEDS) {
            GeographyEngine engine = new GeographyEngine(worldSeed, config);
            TectonicPlateGenerator tectonics = new TectonicPlateGenerator(
                engine.seeds().oceanSeed() ^ TECTONIC_SALT,
                config.oceanBasinSizeKm() * 1000.0 * 0.62
            );

            Survey[] surveys = build(
                engine.seeds().islandSeed(), tectonics, config,
                islandSize, cellSize
            );

            System.out.println("\n========== SEED " + worldSeed + " ==========");
            for (int i = 0; i < THRESHOLDS.length; i++) {
                printSurvey(THRESHOLDS[i], surveys[i], cellSize);
            }
        }
        System.out.println("\nFINE SPATIAL SURVEY COMPLETE");
    }

    private static Survey[] build(
            long islandSeed, TectonicPlateGenerator tectonics,
            GeographyConfig config, double islandSize, double cellSize
    ) {
        Survey[] surveys = {new Survey(), new Survey()};

        for (long cz = MIN_CELL; cz <= MAX_CELL; cz++) {
            for (long cx = MIN_CELL; cx <= MAX_CELL; cx++) {
                long cellHash = hash(islandSeed ^ CELL_SALT, cx, cz);
                if (unit(cellHash) >= config.islandDensity()) continue;

                long shapeHash = hash(cellHash ^ SHAPE_SALT, cx, cz);
                double mode = unit(hash(shapeHash ^ MODE_SALT, cx, cz));
                boolean directHotspot = mode < 0.50;
                boolean trench = mode >= 0.50 && mode < 0.80;
                boolean ridge = mode >= 0.80;

                Anchor best = directHotspot ? null : bestTectonic(
                    cx, cz, shapeHash, cellSize, tectonics, trench
                );

                for (int i = 0; i < surveys.length; i++) {
                    boolean fallback = !directHotspot
                        && (best == null || best.score < THRESHOLDS[i]);
                    Anchor anchor = directHotspot || fallback
                        ? hotspot(cx, cz, shapeHash, cellSize)
                        : best;
                    int type = (directHotspot || fallback) ? 0 : trench ? 1 : 2;

                    Survey survey = surveys[i];
                    survey.groups++;
                    if (directHotspot) survey.directHotspot++;
                    if (trench) survey.requestedTrench++;
                    if (ridge) survey.requestedRidge++;
                    if (fallback && trench) survey.trenchFallback++;
                    if (fallback && ridge) survey.ridgeFallback++;
                    if (type == 0) survey.hotspotGroups++;
                    if (type == 1) survey.trenchGroups++;
                    if (type == 2) survey.ridgeGroups++;

                    survey.anchors.add(new Point(anchor.x, anchor.z, type));
                    for (int part = 0; part < 3; part++) {
                        long partHash = hash(
                            shapeHash ^ (PART_SALT * (part + 1L)),
                            cx + part, cz - part
                        );
                        double offset = part == 0 ? 0.0
                            : (part == 1 ? -1.0 : 1.0)
                                * islandSize * (0.22 + unit(partHash) * 0.12);
                        survey.parts.add(new Point(
                            anchor.x + anchor.axisX * offset,
                            anchor.z + anchor.axisZ * offset,
                            type
                        ));
                    }
                }
            }
        }
        return surveys;
    }

    private static Anchor bestTectonic(
            long cellX, long cellZ, long shapeHash, double cellSize,
            TectonicPlateGenerator tectonics, boolean trench
    ) {
        Anchor best = null;
        double bestScore = -1.0;
        for (int candidate = 0; candidate < CANDIDATES; candidate++) {
            long h = hash(shapeHash ^ CANDIDATE_SALT,
                cellX + candidate, cellZ - candidate);
            double x = (cellX + 0.08 + unit(h) * 0.84) * cellSize;
            double z = (cellZ + 0.08 + unit(
                h ^ 0x9E3779B97F4A7C15L) * 0.84) * cellSize;

            TectonicPlateGenerator.Sample s = tectonics.sample(
                (int) Math.round(x), (int) Math.round(z));
            double score = trench ? s.trenchFactor() : s.ridgeFactor();
            if (score > bestScore) {
                bestScore = score;
                double ax = -s.boundaryNormalZ();
                double az = s.boundaryNormalX();
                if (ax < 0.0 || (ax == 0.0 && az < 0.0)) {
                    ax = -ax;
                    az = -az;
                }
                best = new Anchor(x, z, ax, az, score);
            }
        }
        return best;
    }

    private static Anchor hotspot(
            long cx, long cz, long shapeHash, double cellSize
    ) {
        double x = (cx + 0.22 + unit(hash(
            shapeHash ^ 0x9E3779B97F4A7C15L, cx, cz)) * 0.56) * cellSize;
        double z = (cz + 0.22 + unit(hash(
            shapeHash ^ 0xC2B2AE3D27D4EB4FL, cz, cx)) * 0.56) * cellSize;
        double angle = unit(hash(
            shapeHash ^ 0xA4093822299F31D0L, cx, cz)) * Math.PI;
        return new Anchor(x, z, Math.cos(angle), Math.sin(angle), 0.0);
    }

    private static void printSurvey(double threshold, Survey s, double cellSize) {
        System.out.printf("%n--- threshold=%.3f ---%n", threshold);
        System.out.printf(
            "groups=%d | directHotspot=%d | requested T/R=%d/%d | fallback T/R=%d/%d%n",
            s.groups, s.directHotspot, s.requestedTrench, s.requestedRidge,
            s.trenchFallback, s.ridgeFallback
        );
        System.out.printf("final groups: hotspot=%d trench=%d ridge=%d%n",
            s.hotspotGroups, s.trenchGroups, s.ridgeGroups);

        printGridMetrics("ANCHOR ALL", s.anchors, -1, cellSize);
        printGridMetrics("ANCHOR HOTSPOT", s.anchors, 0, cellSize);
        printGridMetrics("ANCHOR TRENCH", s.anchors, 1, cellSize);
        printGridMetrics("ANCHOR RIDGE", s.anchors, 2, cellSize);

        printGridMetrics("PART CENTERS ALL", s.parts, -1, cellSize);
        printGridMetrics("PART CENTERS HOTSPOT", s.parts, 0, cellSize);
        printGridMetrics("PART CENTERS TRENCH", s.parts, 1, cellSize);
        printGridMetrics("PART CENTERS RIDGE", s.parts, 2, cellSize);

        printNearest("ANCHOR ALL", s.anchors, -1, cellSize);
        printNearest("PART CENTERS ALL", s.parts, -1, cellSize);
        printNearest("PART CENTERS HOTSPOT", s.parts, 0, cellSize);
        printNearest("PART CENTERS TRENCH", s.parts, 1, cellSize);
        printNearest("PART CENTERS RIDGE", s.parts, 2, cellSize);

        printWithinGroupSpacing(s.parts, cellSize);
    }

    private static void printGridMetrics(
            String label, List<Point> points, int type, double cellSize
    ) {
        long[] bins = new long[GRID_TILES];
        long total = 0, max = 0;
        int active = 0;
        for (Point p : points) {
            if (type >= 0 && p.type != type) continue;
            int x = fineBin(p.x, cellSize);
            int z = fineBin(p.z, cellSize);
            bins[z * GRID_SIZE + x]++;
            total++;
        }

        double entropy = 0.0, sumSq = 0.0;
        for (long n : bins) {
            if (n > 0) {
                active++;
                double probability = (double) n / total;
                entropy -= probability * Math.log(probability);
            }
            max = Math.max(max, n);
            sumSq += (double) n * n;
        }
        double mean = (double) total / GRID_TILES;
        double cv = mean == 0.0 ? 0.0
            : Math.sqrt(Math.max(0.0, sumSq / GRID_TILES - mean * mean)) / mean;
        double normalizedEntropy = active <= 1 ? 0.0
            : entropy / Math.log(Math.min(active, GRID_TILES));

        System.out.printf(
            "%s | n=%d activeBins=%d/%d CV=%.3f entropy=%.3f maxBinShare=%.4f%n",
            label, total, active, GRID_TILES, cv, normalizedEntropy,
            total == 0 ? 0.0 : (double) max / total
        );
    }

    private static void printNearest(
            String label, List<Point> points, int type, double cellSize
    ) {
        List<Point> filtered = new ArrayList<>();
        for (Point p : points) if (type < 0 || p.type == type) filtered.add(p);
        if (filtered.size() < 2) {
            System.out.println(label + " NN: insufficient points");
            return;
        }

        // Spatial hash bucket width = 1 source cell. Search a 5x5 bucket
        // neighbourhood; if none is found, expand until a neighbour is found.
        SpatialHash hash = new SpatialHash(filtered, cellSize);
        double[] nearest = new double[filtered.size()];
        for (int i = 0; i < filtered.size(); i++) {
            nearest[i] = hash.nearestDistance(i);
        }
        java.util.Arrays.sort(nearest);
        double mean = 0.0;
        for (double d : nearest) mean += d;
        mean /= nearest.length;

        System.out.printf(
            "%s NN distance (km): min=%.2f p10=%.2f median=%.2f p90=%.2f mean=%.2f max=%.2f%n",
            label, nearest[0] / 1000.0,
            percentile(nearest, 0.10) / 1000.0,
            percentile(nearest, 0.50) / 1000.0,
            percentile(nearest, 0.90) / 1000.0,
            mean / 1000.0,
            nearest[nearest.length - 1] / 1000.0
        );
    }

    private static void printWithinGroupSpacing(List<Point> parts, double cellSize) {
        // Every group contributes exactly three consecutive centers.
        double[] d01 = new double[parts.size() / 3];
        double[] d12 = new double[parts.size() / 3];
        double[] d02 = new double[parts.size() / 3];
        for (int i = 0, g = 0; i < parts.size(); i += 3, g++) {
            Point a = parts.get(i), b = parts.get(i + 1), c = parts.get(i + 2);
            d01[g] = distance(a, b);
            d12[g] = distance(b, c);
            d02[g] = distance(a, c);
        }
        printDistanceArray("WITHIN-GROUP part0-part1", d01);
        printDistanceArray("WITHIN-GROUP part1-part2", d12);
        printDistanceArray("WITHIN-GROUP part0-part2", d02);
    }

    private static void printDistanceArray(String label, double[] values) {
        java.util.Arrays.sort(values);
        System.out.printf(
            "%s (km): p10=%.2f median=%.2f p90=%.2f%n",
            label, percentile(values, 0.10) / 1000.0,
            percentile(values, 0.50) / 1000.0,
            percentile(values, 0.90) / 1000.0
        );
    }

    private static double percentile(double[] sorted, double p) {
        int index = (int) Math.floor((sorted.length - 1) * p);
        return sorted[Math.max(0, Math.min(sorted.length - 1, index))];
    }

    private static int fineBin(double block, double cellSize) {
        double cell = block / cellSize;
        int index = (int) Math.floor((cell + 40.0) * SUBDIVISIONS);
        return Math.max(0, Math.min(GRID_SIZE - 1, index));
    }

    private static double distance(Point a, Point b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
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

    private record Anchor(double x, double z, double axisX, double axisZ, double score) {}
    private record Point(double x, double z, int type) {}

    private static final class Survey {
        long groups, directHotspot, requestedTrench, requestedRidge;
        long trenchFallback, ridgeFallback;
        long hotspotGroups, trenchGroups, ridgeGroups;
        final List<Point> anchors = new ArrayList<>();
        final List<Point> parts = new ArrayList<>();
    }

    private static final class SpatialHash {
        private final List<Point> points;
        private final double bucketSize;
        private final java.util.Map<Long, List<Integer>> buckets = new java.util.HashMap<>();

        SpatialHash(List<Point> points, double bucketSize) {
            this.points = points;
            this.bucketSize = bucketSize;
            for (int i = 0; i < points.size(); i++) {
                Point p = points.get(i);
                buckets.computeIfAbsent(key(bucket(p.x), bucket(p.z)),
                    ignored -> new ArrayList<>()).add(i);
            }
        }

        double nearestDistance(int index) {
            Point origin = points.get(index);
            int bx = bucket(origin.x), bz = bucket(origin.z);
            double bestSquared = Double.POSITIVE_INFINITY;
            int maxRadius = 1;

            while (true) {
                for (int dz = -maxRadius; dz <= maxRadius; dz++) {
                    for (int dx = -maxRadius; dx <= maxRadius; dx++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != maxRadius) continue;
                        List<Integer> candidates = buckets.get(key(bx + dx, bz + dz));
                        if (candidates == null) continue;
                        for (int other : candidates) {
                            if (other == index) continue;
                            Point p = points.get(other);
                            double x = p.x - origin.x, z = p.z - origin.z;
                            double d2 = x * x + z * z;
                            if (d2 < bestSquared) bestSquared = d2;
                        }
                    }
                }
                if (Double.isFinite(bestSquared)) {
                    double lowerBound = Math.max(0.0, (maxRadius - 1) * bucketSize);
                    if (lowerBound * lowerBound > bestSquared) break;
                }
                maxRadius++;
                if (maxRadius > 100) return Double.NaN;
            }
            return Math.sqrt(bestSquared);
        }

        private int bucket(double coordinate) {
            return (int) Math.floor(coordinate / bucketSize);
        }

        private long key(int x, int z) {
            return ((long) x << 32) ^ (z & 0xffffffffL);
        }
    }
}
