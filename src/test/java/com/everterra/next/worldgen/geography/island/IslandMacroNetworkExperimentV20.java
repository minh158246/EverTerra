package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.*;

/**
 * V20 diagnostic only: reconstructs candidate trench/ridge arc graphs from
 * production anchor positions and strike axes. No production source modified.
 */
public final class IslandMacroNetworkExperimentV20 {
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

    private IslandMacroNetworkExperimentV20() {}

    private static final int NULL_REPLICATES = 64;
    private static final int[] BLOCK_SIZES = {4, 8, 16, 32};
    private static final long NULL_SALT = 0xD1B54A32D192ED03L;

    public static void main(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V20 - BLOCK GRID ORIGIN SENSITIVITY");
        System.out.println("Seeds=" + Arrays.toString(SEEDS) + " threshold=0.025 domain=161x161 replicatesPerOffset=" + NULL_REPLICATES);
        System.out.println("Block widths in macro cells=" + Arrays.toString(BLOCK_SIZES));
        System.out.println("Offsets per width: (0,0), (w/2,0), (0,w/2), (w/2,w/2) in macro-cell coordinates.");
        System.out.println("Null: shuffle strike axes ONLY among same-type anchors in the same spatial block; grid origin is shifted.");
        System.out.println("Positions and each shifted block strike-axis multiset are preserved; fine-scale anchor-axis assignment is randomized.");
        System.out.println("Each offset has independent deterministic permutations; one permutation is reused across radii/angles.");
        System.out.println("Read robustness across offsets first; pooled offsets are not treated as identical null designs.");
        System.out.println("Upper-tail empirical p=(1+null>=observed)/(N+1); descriptive across correlated metrics/configurations.");
        System.out.println("Diagnostic only. This is not a geological truth test and does not modify production source.");

        for (long seed : SEEDS) {
            List<Anchor> all = sampleAnchors(seed, cfg);
            long trenchCount = all.stream().filter(a -> a.type == Type.TRENCH).count();
            long ridgeCount = all.stream().filter(a -> a.type == Type.RIDGE).count();
            System.out.printf("%nSEED %d anchors=%d trench=%d ridge=%d%n", seed, all.size(), trenchCount, ridgeCount);
            for (Type type : Type.values()) {
                List<Anchor> anchors = all.stream().filter(a -> a.type == type).toList();
                runType(seed, type, anchors);
            }
        }
        System.out.println("\nV20 BLOCK GRID ORIGIN SENSITIVITY TEST COMPLETE");
    }

    private static void runType(long worldSeed, Type type, List<Anchor> anchors) {
        List<List<CandidateEdge>> observedCandidates = new ArrayList<>();
        for (double radius : RADII_KM) observedCandidates.add(candidateEdges(anchors, radius));

        Metric[][] observed = new Metric[RADII_KM.length][ANGLES_DEG.length];
        for (int r = 0; r < RADII_KM.length; r++) {
            for (int a = 0; a < ANGLES_DEG.length; a++) {
                List<Edge> edges = filterEdges(observedCandidates.get(r), ANGLES_DEG[a]);
                observed[r][a] = metric(edges, components(anchors, edges));
            }
        }

        for (int blockSize : BLOCK_SIZES) {
            int half = blockSize / 2;
            int[][] offsets = {{0,0},{half,0},{0,half},{half,half}};
            for (int offsetIndex = 0; offsetIndex < offsets.length; offsetIndex++) {
                int ox = offsets[offsetIndex][0], oz = offsets[offsetIndex][1];
                BlockStats stats = blockStats(anchors, blockSize, ox, oz);
                @SuppressWarnings("unchecked")
                List<Metric>[][] nullMetrics = new List[RADII_KM.length][ANGLES_DEG.length];
                for (int r = 0; r < RADII_KM.length; r++) {
                    for (int a = 0; a < ANGLES_DEG.length; a++) {
                        nullMetrics[r][a] = new ArrayList<>(NULL_REPLICATES);
                    }
                }
                long offsetSalt = ((long) ox << 32) ^ (oz & 0xffffffffL);
                SplittableRandom root = new SplittableRandom(mix64(worldSeed ^ NULL_SALT
                        ^ (type.ordinal() * 0x9E3779B97F4A7C15L)
                        ^ (blockSize * 0xC2B2AE3D27D4EB4FL) ^ offsetSalt));
                for (int rep = 0; rep < NULL_REPLICATES; rep++) {
                    List<Anchor> shuffled = permuteAxesWithinBlocks(anchors, blockSize, ox, oz, root.split());
                    for (int r = 0; r < RADII_KM.length; r++) {
                        List<CandidateEdge> candidates = candidateEdges(shuffled, RADII_KM[r]);
                        for (int a = 0; a < ANGLES_DEG.length; a++) {
                            List<Edge> edges = filterEdges(candidates, ANGLES_DEG[a]);
                            nullMetrics[r][a].add(metric(edges, components(shuffled, edges)));
                        }
                    }
                }
                System.out.printf("  TYPE=%s BLOCK=%d OFFSET=(%d,%d) blocks=%d multiAnchorBlocks=%d movableAnchors=%d/%d (%.1f%%) reps=%d%n",
                        type, blockSize, ox, oz, stats.blocks, stats.multiAnchorBlocks, stats.movableAnchors,
                        anchors.size(), 100.0 * stats.movableAnchors / Math.max(1, anchors.size()), NULL_REPLICATES);
                for (int r = 0; r < RADII_KM.length; r++) {
                    for (int a = 0; a < ANGLES_DEG.length; a++) {
                        Metric obs = observed[r][a];
                        List<Metric> nul = nullMetrics[r][a];
                        System.out.printf("    radius=%.0f angle=%.0f | ", RADII_KM[r], ANGLES_DEG[a]);
                        printMetric("edges", obs.edges, nul.stream().mapToDouble(m -> m.edges).toArray());
                        System.out.print(" | ");
                        printMetric("components3+", obs.components3, nul.stream().mapToDouble(m -> m.components3).toArray());
                        System.out.print(" | ");
                        printMetric("simplePaths", obs.simplePaths, nul.stream().mapToDouble(m -> m.simplePaths).toArray());
                        System.out.println();
                    }
                }
            }
        }
    }

    private static List<Anchor> permuteAxesWithinBlocks(List<Anchor> anchors, int blockSize, int offsetX, int offsetZ,
                                                         SplittableRandom random) {
        Map<BlockKey, List<Integer>> groups = new LinkedHashMap<>();
        for (int i = 0; i < anchors.size(); i++) {
            Anchor a = anchors.get(i);
            BlockKey key = new BlockKey(Math.floorDiv(a.cellX - offsetX, blockSize), Math.floorDiv(a.cellZ - offsetZ, blockSize));
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(i);
        }

        double[] tx = new double[anchors.size()];
        double[] tz = new double[anchors.size()];
        for (int i = 0; i < anchors.size(); i++) {
            tx[i] = anchors.get(i).tx;
            tz[i] = anchors.get(i).tz;
        }

        for (List<Integer> members : groups.values()) {
            if (members.size() < 2) continue;
            int[] order = new int[members.size()];
            for (int i = 0; i < order.length; i++) order[i] = i;
            for (int i = order.length - 1; i > 0; i--) {
                int j = random.nextInt(i + 1);
                int tmp = order[i]; order[i] = order[j]; order[j] = tmp;
            }
            for (int i = 0; i < members.size(); i++) {
                int target = members.get(i);
                int source = members.get(order[i]);
                tx[target] = anchors.get(source).tx;
                tz[target] = anchors.get(source).tz;
            }
        }

        List<Anchor> shuffled = new ArrayList<>(anchors.size());
        for (int i = 0; i < anchors.size(); i++) {
            Anchor p = anchors.get(i);
            shuffled.add(new Anchor(p.id, p.cellX, p.cellZ, p.x, p.z, tx[i], tz[i], p.type));
        }
        return shuffled;
    }

    private static BlockStats blockStats(List<Anchor> anchors, int blockSize, int offsetX, int offsetZ) {
        Map<BlockKey, Integer> counts = new HashMap<>();
        for (Anchor a : anchors) {
            BlockKey key = new BlockKey(Math.floorDiv(a.cellX - offsetX, blockSize), Math.floorDiv(a.cellZ - offsetZ, blockSize));
            counts.merge(key, 1, Integer::sum);
        }
        int multi = 0, movable = 0;
        for (int count : counts.values()) {
            if (count >= 2) {
                multi++;
                movable += count;
            }
        }
        return new BlockStats(counts.size(), multi, movable);
    }

    private static Metric metric(List<Edge> edges, List<Component> comps) {
        int components3 = 0, paths = 0, largestNodes = 0;
        double largestDiameter = 0;
        for (Component c : comps) {
            if (c.nodes >= 3) components3++;
            if (c.simplePath) paths++;
            if (c.nodes > largestNodes || (c.nodes == largestNodes && c.diameterKm > largestDiameter)) {
                largestNodes = c.nodes;
                largestDiameter = c.diameterKm;
            }
        }
        return new Metric(edges.size(), components3, paths, largestNodes, largestDiameter);
    }

    private static void printMetric(String name, double observed, double[] nullValues) {
        double mean = Arrays.stream(nullValues).average().orElse(0);
        double variance = 0;
        int ge = 0;
        for (double v : nullValues) {
            variance += (v - mean) * (v - mean);
            if (v >= observed) ge++;
        }
        double sd = Math.sqrt(variance / Math.max(1, nullValues.length - 1));
        Arrays.sort(nullValues);
        int p95Index = Math.min(nullValues.length - 1, (int) Math.ceil(0.95 * nullValues.length) - 1);
        double p95 = nullValues[p95Index];
        double p = (ge + 1.0) / (nullValues.length + 1.0);
        double z = sd > 1e-12 ? (observed - mean) / sd : (observed == mean ? 0 : Double.POSITIVE_INFINITY);
        System.out.printf("%s=%.1f nullMean=%.2f nullSD=%.2f nullP95=%.1f delta=%.1f z=%.2f pUpper=%.5f",
                name, observed, mean, sd, p95, observed - mean, z, p);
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
    private record BlockKey(long x, long z) {}
    private record BlockStats(int blocks, int multiAnchorBlocks, int movableAnchors) {}
    private record Metric(int edges, int components3, int simplePaths, int largestNodes, double largestDiameterKm) {}
    private record Component(int nodes, int edges, int endpoints, int branches, int maxDegree,
                             int cycleRank, double totalLengthKm, double diameterKm, double chordKm,
                             double tortuosity, double elongation, double meanAlignment,
                             boolean simplePath, int startNode, int endNode) {
    }
}
