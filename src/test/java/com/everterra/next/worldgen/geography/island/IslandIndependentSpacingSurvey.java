package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/** Diagnostic only. Reconstructs production island anchors and measures spacing
 * between independent groups; component queries exclude their own group. */
public final class IslandIndependentSpacingSurvey {
    private static final long CELL_SALT = 0x243F6A8885A308D3L;
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long AXIS_SALT = 0xA4093822299F31D0L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;
    private static final long TECTONIC_SALT = 0x6A09E667F3BCC909L;
    private static final long[] SEEDS = {123456789L, 987654321L, 20261112L, 8675309L, 314159265L};
    private static final double[] THRESHOLDS = {0.025, 0.075};
    private static final int CANDIDATE_COUNT = 24;

    private IslandIndependentSpacingSurvey() {}

    public static void main(String[] args) {
        GeographyConfig config = GeographyConfig.defaults();
        System.out.println("ISLAND INDEPENDENT GROUP SPACING SURVEY");
        System.out.println("Seeds=" + Arrays.toString(SEEDS));
        System.out.println("Thresholds=" + Arrays.toString(THRESHOLDS));
        System.out.println("Window: source cells -40..40 on each axis; distances in km");
        System.out.println("Anchor NN: one anchor per group. Component NN: excludes all components of same group.");
        System.out.println("No production source is modified.");

        for (double threshold : THRESHOLDS) {
            List<Double> allAnchorDistances = new ArrayList<>();
            List<Double> allPartDistances = new ArrayList<>();
            List<Double> trenchAnchorDistances = new ArrayList<>();
            List<Double> ridgeAnchorDistances = new ArrayList<>();
            List<Double> hotspotAnchorDistances = new ArrayList<>();
            int totalGroups = 0, totalHotspot = 0, totalTrench = 0, totalRidge = 0;

            System.out.printf("\n========== THRESHOLD %.3f ==========%n", threshold);
            for (long worldSeed : SEEDS) {
                SeedResult result = surveySeed(worldSeed, config, threshold);
                totalGroups += result.groups.size();
                totalHotspot += result.hotspot;
                totalTrench += result.trench;
                totalRidge += result.ridge;
                allAnchorDistances.addAll(result.anchorNn);
                allPartDistances.addAll(result.partNn);
                trenchAnchorDistances.addAll(result.trenchNn);
                ridgeAnchorDistances.addAll(result.ridgeNn);
                hotspotAnchorDistances.addAll(result.hotspotNn);
                System.out.printf("\nSEED %d | groups=%d hotspot=%d trench=%d ridge=%d components=%d%n",
                    worldSeed, result.groups.size(), result.hotspot, result.trench, result.ridge,
                    result.groups.size() * 3);
                printStats("GROUP-ANCHOR inter-group NN", result.anchorNn);
                printStats("ISLAND-COMPONENT inter-group NN", result.partNn);
                printStats("HOTSPOT anchor NN (same type)", result.hotspotNn);
                printStats("TRENCH anchor NN (same type)", result.trenchNn);
                printStats("RIDGE anchor NN (same type)", result.ridgeNn);
            }
            System.out.printf("\nAGGREGATE threshold=%.3f groups=%d hotspot=%d trench=%d ridge=%d%n",
                threshold, totalGroups, totalHotspot, totalTrench, totalRidge);
            printStats("GROUP-ANCHOR inter-group NN", allAnchorDistances);
            printStats("ISLAND-COMPONENT inter-group NN", allPartDistances);
            printStats("HOTSPOT anchor NN (same type)", hotspotAnchorDistances);
            printStats("TRENCH anchor NN (same type)", trenchAnchorDistances);
            printStats("RIDGE anchor NN (same type)", ridgeAnchorDistances);
        }
        System.out.println("\nSURVEY COMPLETE");
    }

    private static SeedResult surveySeed(long worldSeed, GeographyConfig config, double threshold) {
        GeographyEngine engine = new GeographyEngine(worldSeed, config);
        long islandSeed = engine.seeds().islandSeed();
        TectonicPlateGenerator tectonics = new TectonicPlateGenerator(
            engine.seeds().oceanSeed() ^ TECTONIC_SALT,
            config.oceanBasinSizeKm() * 1000.0 * 0.62);
        double islandSize = config.islandSizeKm() * 1000.0;
        double cellSize = islandSize * 2.8;
        List<Group> groups = new ArrayList<>();

        for (long cz = -40; cz <= 40; cz++) {
            for (long cx = -40; cx <= 40; cx++) {
                long cellHash = hash(islandSeed ^ CELL_SALT, cx, cz);
                if (unit(cellHash) >= config.islandDensity()) continue;
                long shapeHash = hash(cellHash ^ SHAPE_SALT, cx, cz);
                double mode = unit(hash(shapeHash ^ MODE_SALT, cx, cz));
                String type;
                double ax, az, tx, tz;

                if (mode < 0.50) {
                    type = "HOTSPOT";
                    double[] h = hotspot(cx, cz, shapeHash, cellSize);
                    ax = h[0]; az = h[1]; tx = h[2]; tz = h[3];
                } else {
                    boolean trench = mode < 0.80;
                    double bestScore = Double.NEGATIVE_INFINITY;
                    double bestX = 0, bestZ = 0, bestTx = 0, bestTz = 1;
                    for (int candidate = 0; candidate < CANDIDATE_COUNT; candidate++) {
                        long ch = hash(shapeHash ^ CANDIDATE_SALT, cx + candidate, cz - candidate);
                        double x = (cx + 0.08 + unit(ch) * 0.84) * cellSize;
                        double z = (cz + 0.08 + unit(ch ^ 0x9E3779B97F4A7C15L) * 0.84) * cellSize;
                        TectonicPlateGenerator.Sample s = tectonics.sample((int)Math.round(x), (int)Math.round(z));
                        double score = trench ? s.trenchFactor() : s.ridgeFactor();
                        if (score > bestScore) {
                            bestScore = score;
                            bestX = x; bestZ = z;
                            bestTx = -s.boundaryNormalZ();
                            bestTz = s.boundaryNormalX();
                            if (bestTx < 0.0 || (bestTx == 0.0 && bestTz < 0.0)) {
                                bestTx = -bestTx; bestTz = -bestTz;
                            }
                        }
                    }
                    if (bestScore < threshold) {
                        type = "HOTSPOT";
                        double[] h = hotspot(cx, cz, shapeHash, cellSize);
                        ax = h[0]; az = h[1]; tx = h[2]; tz = h[3];
                    } else {
                        type = trench ? "TRENCH" : "RIDGE";
                        ax = bestX; az = bestZ; tx = bestTx; tz = bestTz;
                    }
                }

                long groupId = (((worldSeed * 0x9E3779B97F4A7C15L) ^ cx) * 31L) ^ cz;
                Group g = new Group(groupId, type, ax, az);
                for (int part = 0; part < 3; part++) {
                    long ph = hash(shapeHash ^ (0xD1B54A32D192ED03L * (part + 1L)), cx + part, cz - part);
                    double offset = part == 0 ? 0.0 : (part == 1 ? -1.0 : 1.0)
                        * islandSize * (0.22 + unit(ph) * 0.12);
                    g.parts[part] = new Point(groupId, ax + tx * offset, az + tz * offset);
                }
                groups.add(g);
            }
        }

        List<Point> anchorPoints = new ArrayList<>(groups.size());
        List<Point> componentPoints = new ArrayList<>(groups.size() * 3);
        List<Point> hotspotPoints = new ArrayList<>(), trenchPoints = new ArrayList<>(), ridgePoints = new ArrayList<>();
        int hotspot = 0, trench = 0, ridge = 0;
        for (Group g : groups) {
            Point a = new Point(g.id, g.x, g.z);
            anchorPoints.add(a);
            componentPoints.addAll(Arrays.asList(g.parts));
            switch (g.type) {
                case "HOTSPOT" -> { hotspot++; hotspotPoints.add(a); }
                case "TRENCH" -> { trench++; trenchPoints.add(a); }
                case "RIDGE" -> { ridge++; ridgePoints.add(a); }
            }
        }
        return new SeedResult(groups, hotspot, trench, ridge,
            nearest(anchorPoints, false), nearest(componentPoints, true),
            nearest(hotspotPoints, false), nearest(trenchPoints, false), nearest(ridgePoints, false));
    }

    private static double[] hotspot(long cx, long cz, long shapeHash, double cellSize) {
        double x = (cx + 0.22 + unit(hash(shapeHash ^ 0x9E3779B97F4A7C15L, cx, cz)) * 0.56) * cellSize;
        double z = (cz + 0.22 + unit(hash(shapeHash ^ 0xC2B2AE3D27D4EB4FL, cz, cx)) * 0.56) * cellSize;
        double axis = unit(hash(shapeHash ^ AXIS_SALT, cx, cz)) * Math.PI;
        return new double[]{x, z, Math.cos(axis), Math.sin(axis)};
    }

    private static List<Double> nearest(List<Point> points, boolean excludeSameGroup) {
        if (points.size() < 2) return List.of();
        KdNode root = build(new ArrayList<>(points), 0);
        List<Double> distances = new ArrayList<>(points.size());
        for (Point p : points) {
            Best best = new Best();
            query(root, p, excludeSameGroup, best);
            if (Double.isFinite(best.distanceSquared)) distances.add(Math.sqrt(best.distanceSquared) / 1000.0);
        }
        return distances;
    }

    private static KdNode build(List<Point> pts, int depth) {
        if (pts.isEmpty()) return null;
        int axis = depth & 1;
        pts.sort(axis == 0 ? Comparator.comparingDouble(p -> p.x) : Comparator.comparingDouble(p -> p.z));
        int mid = pts.size() / 2;
        return new KdNode(pts.get(mid), axis,
            build(new ArrayList<>(pts.subList(0, mid)), depth + 1),
            build(new ArrayList<>(pts.subList(mid + 1, pts.size())), depth + 1));
    }

    private static void query(KdNode node, Point target, boolean excludeSameGroup, Best best) {
        if (node == null) return;
        Point p = node.point;
        if (!excludeSameGroup || p.groupId != target.groupId) {
            double dx = target.x - p.x, dz = target.z - p.z;
            double d2 = dx * dx + dz * dz;
            if (d2 > 0 && d2 < best.distanceSquared) best.distanceSquared = d2;
        }
        double delta = node.axis == 0 ? target.x - p.x : target.z - p.z;
        KdNode near = delta <= 0 ? node.left : node.right;
        KdNode far = delta <= 0 ? node.right : node.left;
        query(near, target, excludeSameGroup, best);
        if (delta * delta < best.distanceSquared) query(far, target, excludeSameGroup, best);
    }

    private static void printStats(String label, List<Double> values) {
        if (values.isEmpty()) { System.out.println(label + ": n=0"); return; }
        double[] a = values.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        double sum = 0; int lt50 = 0, lt100 = 0, lt200 = 0;
        for (double v : a) { sum += v; if (v < 50) lt50++; if (v < 100) lt100++; if (v < 200) lt200++; }
        System.out.printf("%-39s n=%-6d min=%7.1f p10=%7.1f median=%7.1f p90=%7.1f mean=%7.1f max=%7.1f | <50=%d <100=%d <200=%d%n",
            label, a.length, q(a,.00), q(a,.10), q(a,.50), q(a,.90), sum/a.length, a[a.length-1], lt50, lt100, lt200);
    }

    private static double q(double[] a, double p) {
        double index = p * (a.length - 1); int lo = (int)Math.floor(index), hi = (int)Math.ceil(index);
        return a[lo] + (a[hi] - a[lo]) * (index - lo);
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

    private record Point(long groupId, double x, double z) {}
    private static final class Group {
        final long id; final String type; final double x, z; final Point[] parts = new Point[3];
        Group(long id, String type, double x, double z) { this.id=id; this.type=type; this.x=x; this.z=z; }
    }
    private record KdNode(Point point, int axis, KdNode left, KdNode right) {}
    private static final class Best { double distanceSquared = Double.POSITIVE_INFINITY; }
    private record SeedResult(List<Group> groups, int hotspot, int trench, int ridge,
        List<Double> anchorNn, List<Double> partNn, List<Double> hotspotNn,
        List<Double> trenchNn, List<Double> ridgeNn) {}
}
