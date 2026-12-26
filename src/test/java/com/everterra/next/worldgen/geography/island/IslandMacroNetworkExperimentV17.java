package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.*;

/**
 * V17 diagnostic only: reconstructs candidate trench/ridge arc graphs from
 * production anchor positions and strike axes. No production source modified.
 */
public final class IslandMacroNetworkExperimentV17 {
    private static final long CELL_SALT = 0x243F6A8885A308D3L;
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;
    private static final long TECTONIC_SALT = 0x6A09E667F3BCC909L;
    private static final long[] SEEDS = {123456789L, 987654321L, 20261112L, 8675309L, 314159265L};
    private static final int CANDIDATES = 24;
    private static final int MIN_CELL = -80, MAX_CELL = 80;
    private static final double[] RADII_KM = {500.0, 1000.0, 2000.0};
    private static final double[] ANGLES_DEG = {20.0, 30.0, 40.0};
    private static final int TOP_COMPONENTS = 5;

    private IslandMacroNetworkExperimentV17() {}

    public static void main(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V17 - CANDIDATE ARC RECONSTRUCTION");
        System.out.println("Seeds=" + Arrays.toString(SEEDS) + " threshold=0.025 domain=161x161");
        System.out.println("An edge requires distance <= radius AND BOTH endpoint strike axes within angle threshold.");
        System.out.println("Components are graph hypotheses, not verified continuous geological arcs.");
        System.out.println("Angles=20/30/40 degrees; radii=500/1000/2000km. Diagnostic only; no production source modified.");

        for (long seed : SEEDS) {
            List<Anchor> all = sampleAnchors(seed, cfg);
            long trenchCount = all.stream().filter(a -> a.type == Type.TRENCH).count();
            long ridgeCount = all.stream().filter(a -> a.type == Type.RIDGE).count();
            System.out.printf("%nSEED %d anchors=%d trench=%d ridge=%d%n", seed, all.size(), trenchCount, ridgeCount);
            for (Type type : Type.values()) {
                List<Anchor> anchors = all.stream().filter(a -> a.type == type).toList();
                for (double radius : RADII_KM) {
                    List<CandidateEdge> candidates = candidateEdges(anchors, radius);
                    for (double angle : ANGLES_DEG) {
                        List<Edge> edges = filterEdges(candidates, angle);
                        List<Component> components = components(anchors, edges);
                        report(type, radius, angle, anchors.size(), candidates.size(), edges, components);
                    }
                }
            }
        }
        System.out.println("\nV17 ARC RECONSTRUCTION COMPLETE");
    }

    private static List<Anchor> sampleAnchors(long worldSeed, GeographyConfig cfg) {
        GeographyEngine engine = new GeographyEngine(worldSeed, cfg);
        long islandSeed = engine.seeds().islandSeed();
        TectonicPlateGenerator tect = new TectonicPlateGenerator(
                engine.seeds().oceanSeed() ^ TECTONIC_SALT,
                cfg.oceanBasinSizeKm() * 1000.0 * 0.62);
        double islandSize = cfg.islandSizeKm() * 1000.0;
        double cellSize = islandSize * 2.8;
        List<Anchor> out = new ArrayList<>();

        for (long cz = MIN_CELL; cz <= MAX_CELL; cz++) {
            for (long cx = MIN_CELL; cx <= MAX_CELL; cx++) {
                long cellHash = hash(islandSeed ^ CELL_SALT, cx, cz);
                if (unit(cellHash) >= cfg.islandDensity()) continue;
                long shapeHash = hash(cellHash ^ SHAPE_SALT, cx, cz);
                double mode = unit(hash(shapeHash ^ MODE_SALT, cx, cz));
                if (mode < 0.50) continue;

                boolean trenchMode = mode < 0.80;
                double best = Double.NEGATIVE_INFINITY;
                double bx = 0, bz = 0, tx = 0, tz = 1;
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
                        if (tx < 0 || (tx == 0 && tz < 0)) { tx = -tx; tz = -tz; }
                    }
                }
                if (best < 0.025) continue;
                double norm = Math.hypot(tx, tz);
                if (!(norm > 0) || !Double.isFinite(norm)) continue;
                out.add(new Anchor(out.size(), cx, cz, bx, bz, tx / norm, tz / norm,
                        trenchMode ? Type.TRENCH : Type.RIDGE));
            }
        }
        return out;
    }

    private static List<CandidateEdge> candidateEdges(List<Anchor> anchors, double radiusKm) {
        double max2 = radiusKm * 1000.0;
        max2 *= max2;
        List<CandidateEdge> out = new ArrayList<>();
        for (int i = 0; i < anchors.size(); i++) {
            Anchor a = anchors.get(i);
            for (int j = i + 1; j < anchors.size(); j++) {
                Anchor b = anchors.get(j);
                double dx = b.x - a.x, dz = b.z - a.z;
                double d2 = dx * dx + dz * dz;
                if (d2 == 0 || d2 > max2) continue;
                double inv = 1.0 / Math.sqrt(d2);
                double ux = dx * inv, uz = dz * inv;
                double alignA = Math.abs(ux * a.tx + uz * a.tz);
                double alignB = Math.abs(ux * b.tx + uz * b.tz);
                out.add(new CandidateEdge(i, j, Math.sqrt(d2) / 1000.0, alignA, alignB));
            }
        }
        return out;
    }

    private static List<Edge> filterEdges(List<CandidateEdge> candidates, double angleDeg) {
        double min = Math.cos(Math.toRadians(angleDeg));
        List<Edge> out = new ArrayList<>();
        for (CandidateEdge c : candidates) {
            if (c.alignA >= min && c.alignB >= min) {
                out.add(new Edge(c.a, c.b, c.distanceKm, c.alignA, c.alignB));
            }
        }
        return out;
    }

    private static List<Component> components(List<Anchor> anchors, List<Edge> edges) {
        List<List<Edge>> adjacency = new ArrayList<>(anchors.size());
        for (int i = 0; i < anchors.size(); i++) adjacency.add(new ArrayList<>());
        for (Edge e : edges) {
            adjacency.get(e.a).add(e);
            adjacency.get(e.b).add(e);
        }
        boolean[] seen = new boolean[anchors.size()];
        List<Component> result = new ArrayList<>();
        for (int start = 0; start < anchors.size(); start++) {
            if (seen[start] || adjacency.get(start).isEmpty()) continue;
            List<Integer> nodes = new ArrayList<>();
            Set<Integer> nodeSet = new HashSet<>();
            List<Edge> compEdges = new ArrayList<>();
            ArrayDeque<Integer> q = new ArrayDeque<>();
            q.add(start); seen[start] = true; nodeSet.add(start);
            while (!q.isEmpty()) {
                int v = q.removeFirst();
                nodes.add(v);
                for (Edge e : adjacency.get(v)) {
                    compEdges.add(e);
                    int w = e.a == v ? e.b : e.a;
                    if (!seen[w]) { seen[w] = true; q.addLast(w); nodeSet.add(w); }
                }
            }
            // Each undirected edge is encountered twice in adjacency.
            compEdges = uniqueEdges(compEdges);
            if (nodes.size() >= 2) result.add(measure(nodes, compEdges, anchors, adjacency));
        }
        result.sort(Comparator.comparingDouble((Component c) -> c.diameterKm).reversed());
        return result;
    }

    private static List<Edge> uniqueEdges(List<Edge> edges) {
        Map<Long, Edge> unique = new LinkedHashMap<>();
        for (Edge e : edges) {
            int a = Math.min(e.a, e.b), b = Math.max(e.a, e.b);
            unique.put((((long) a) << 32) ^ (b & 0xffffffffL), e);
        }
        return new ArrayList<>(unique.values());
    }

    private static Component measure(List<Integer> nodes, List<Edge> edges, List<Anchor> anchors,
                                     List<List<Edge>> globalAdjacency) {
        Map<Integer, Integer> degree = new HashMap<>();
        double totalLength = 0, meanAlignment = 0;
        for (int n : nodes) degree.put(n, 0);
        for (Edge e : edges) {
            degree.merge(e.a, 1, Integer::sum);
            degree.merge(e.b, 1, Integer::sum);
            totalLength += e.distanceKm;
            meanAlignment += (e.alignA + e.alignB) * 0.5;
        }
        int endpoints = 0, branches = 0, maxDegree = 0;
        for (int d : degree.values()) {
            if (d == 1) endpoints++;
            if (d >= 3) branches++;
            maxDegree = Math.max(maxDegree, d);
        }
        int cycleRank = Math.max(0, edges.size() - nodes.size() + 1);
        boolean simplePath = nodes.size() >= 3 && edges.size() == nodes.size() - 1
                && endpoints == 2 && maxDegree <= 2;
        int seedNode = nodes.get(0);
        DijkstraResult first = farthest(seedNode, nodes, edges);
        DijkstraResult second = farthest(first.node, nodes, edges);
        double chord = distance(anchors.get(first.node), anchors.get(second.node)) / 1000.0;
        double tortuosity = chord <= 1e-9 ? 0 : second.distance / chord;

        double mx = 0, mz = 0;
        for (int n : nodes) { mx += anchors.get(n).x; mz += anchors.get(n).z; }
        mx /= nodes.size(); mz /= nodes.size();
        double xx = 0, zz = 0, xz = 0;
        for (int n : nodes) {
            double dx = anchors.get(n).x - mx, dz = anchors.get(n).z - mz;
            xx += dx * dx; zz += dz * dz; xz += dx * dz;
        }
        double trace = xx + zz;
        double disc = Math.sqrt(Math.max(0, (xx - zz) * (xx - zz) + 4 * xz * xz));
        double major = (trace + disc) * 0.5, minor = (trace - disc) * 0.5;
        double elongation = minor <= 1e-9 ? 999.0 : Math.sqrt(major / minor);

        return new Component(nodes.size(), edges.size(), endpoints, branches, maxDegree, cycleRank,
                totalLength, second.distance, chord, tortuosity, elongation,
                edges.isEmpty() ? 0 : meanAlignment / edges.size(), simplePath,
                first.node, second.node);
    }

    private static DijkstraResult farthest(int start, List<Integer> nodes, List<Edge> edges) {
        Map<Integer, List<Edge>> adj = new HashMap<>();
        for (int n : nodes) adj.put(n, new ArrayList<>());
        for (Edge e : edges) { adj.get(e.a).add(e); adj.get(e.b).add(e); }
        Map<Integer, Double> dist = new HashMap<>();
        PriorityQueue<NodeDistance> pq = new PriorityQueue<>(Comparator.comparingDouble(x -> x.distance));
        dist.put(start, 0.0); pq.add(new NodeDistance(start, 0.0));
        while (!pq.isEmpty()) {
            NodeDistance cur = pq.poll();
            if (cur.distance != dist.getOrDefault(cur.node, Double.POSITIVE_INFINITY)) continue;
            for (Edge e : adj.get(cur.node)) {
                int next = e.a == cur.node ? e.b : e.a;
                double nd = cur.distance + e.distanceKm;
                if (nd < dist.getOrDefault(next, Double.POSITIVE_INFINITY)) {
                    dist.put(next, nd); pq.add(new NodeDistance(next, nd));
                }
            }
        }
        int best = start; double bestD = 0;
        for (Map.Entry<Integer, Double> e : dist.entrySet()) {
            if (e.getValue() > bestD) { bestD = e.getValue(); best = e.getKey(); }
        }
        return new DijkstraResult(best, bestD);
    }

    private static void report(Type type, double radius, double angle, int anchorCount,
                               int candidateCount, List<Edge> edges, List<Component> comps) {
        long substantial = comps.stream().filter(c -> c.nodes >= 3).count();
        long paths = comps.stream().filter(c -> c.simplePath).count();
        long branched = comps.stream().filter(c -> c.nodes >= 3 && c.branches > 0).count();
        Component largest = comps.isEmpty() ? null : comps.get(0);
        double medianNodes = median(comps.stream().filter(c -> c.nodes >= 3).mapToDouble(c -> c.nodes).toArray());
        System.out.printf("  %s radius=%.0fkm angle=%.0f anchors=%d radiusPairs=%d acceptedEdges=%d components=%d comps>=3=%d simplePaths=%d branched=%d medianNodes>=3=%.1f",
                type, radius, angle, anchorCount, candidateCount, edges.size(), comps.size(),
                substantial, paths, branched, medianNodes);
        if (largest != null) {
            System.out.printf(" largest[n=%d e=%d diameter=%.1fkm chord=%.1fkm tortuosity=%.3f elongation=%.2f cycleRank=%d]",
                    largest.nodes, largest.edges, largest.diameterKm, largest.chordKm,
                    largest.tortuosity, largest.elongation, largest.cycleRank);
        }
        System.out.println();

        int shown = 0;
        for (Component c : comps) {
            if (c.nodes < 3 || shown >= TOP_COMPONENTS) continue;
            System.out.printf("    CANDIDATE_%d nodes=%d edges=%d endpoints=%d branches=%d maxDegree=%d cycleRank=%d totalEdge=%.1fkm diameter=%.1fkm chord=%.1fkm tortuosity=%.3f elongation=%.2f meanMutualAlignment=%.4f simplePath=%s diameterEndpointAnchorIds=%d->%d%n",
                    shown + 1, c.nodes, c.edges, c.endpoints, c.branches, c.maxDegree, c.cycleRank,
                    c.totalLengthKm, c.diameterKm, c.chordKm, c.tortuosity, c.elongation,
                    c.meanAlignment, c.simplePath,
                    c.startNode, c.endNode);
            shown++;
        }
    }

    private static double median(double[] values) {
        if (values.length == 0) return 0;
        Arrays.sort(values);
        int m = values.length / 2;
        return values.length % 2 == 0 ? (values[m - 1] + values[m]) * 0.5 : values[m];
    }

    private static double distance(Anchor a, Anchor b) {
        return Math.hypot(a.x - b.x, a.z - b.z);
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
    private record Anchor(int id, long cellX, long cellZ, double x, double z,
                          double tx, double tz, Type type) {}
    private record CandidateEdge(int a, int b, double distanceKm, double alignA, double alignB) {}
    private record Edge(int a, int b, double distanceKm, double alignA, double alignB) {}
    private record NodeDistance(int node, double distance) {}
    private record DijkstraResult(int node, double distance) {}
    private record Component(int nodes, int edges, int endpoints, int branches, int maxDegree,
                             int cycleRank, double totalLengthKm, double diameterKm, double chordKm,
                             double tortuosity, double elongation, double meanAlignment,
                             boolean simplePath, int startNode, int endNode) {
    }
}
