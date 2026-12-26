package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.*;

/**
 * V27 diagnostic only: tests cyclic phase-shift sensitivity to four deterministic
 * within-block spatial ordering conventions.
 */
public final class IslandMacroNetworkExperimentV27 {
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

    private IslandMacroNetworkExperimentV27() {}

    private static final int NULL_REPLICATES = 64;
    private static final int[] BLOCK_WIDTHS = {4, 8, 16, 32};
    private static final int[][] OFFSET_FACTORS = {{0,0},{1,0},{0,1},{1,1}};
    private static final long NULL_SALT = 0xDB4F0B9175AE2165L;

    public static void main(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V27 - ORDERING-SENSITIVITY CYCLIC PHASE-SHIFT NULL");
        System.out.println("Seeds=" + Arrays.toString(SEEDS) + " threshold=0.025 domain=161x161 profilePermutations=" + NULL_REPLICATES);
        System.out.println("Null: for each of four spatial orderings, independently apply non-zero cyclic shifts to each block's strike-axis sequence; preserve each block's exact axis multiset.");
        System.out.println("Block widths in source cells=" + Arrays.toString(BLOCK_WIDTHS) + "; four grid origins per width.");
        System.out.println("Anchor positions, types, counts, pair distances and radius candidate sets remain fixed.");
        System.out.println("Within each block, test four rank conventions: X_THEN_Z, Z_THEN_X, DIAGONAL (X+Z then X-Z), and RADIAL_ANGLE (distance from block centroid then polar angle). Each convention gets 64 null replicates.");
        System.out.println("Axes are undirected (period 180 degrees); each replicate chooses a non-zero cyclic offset for every block with at least two anchors.");
        System.out.println("Upper-tail empirical p=(1+null>=observed)/(N+1). This tests sensitivity to the arbitrary convention used to order anchors within blocks, not unrestricted spatial randomness.");
        System.out.println("Diagnostic only. No production source modified.");

        for (long seed : SEEDS) {
            List<Anchor> all = sampleAnchors(seed, cfg);
            long trenchCount = all.stream().filter(a -> a.type == Type.TRENCH).count();
            long ridgeCount = all.stream().filter(a -> a.type == Type.RIDGE).count();
            System.out.printf("\nSEED %d anchors=%d trench=%d ridge=%d%n", seed, all.size(), trenchCount, ridgeCount);
            for (Type type : Type.values()) {
                List<Anchor> anchors = all.stream().filter(a -> a.type == type).toList();
                runType(seed, type, anchors);
            }
        }
        System.out.println("\nV27 ORDERING-SENSITIVITY CYCLIC PHASE-SHIFT TEST COMPLETE");
    }


    private static void runType(long worldSeed, Type type, List<Anchor> anchors) {
        double baseCoherence = nearestNeighborAxialCoherence(anchors, 6);
        System.out.printf("  TYPE=%s anchors=%d baselineNearest6AxialCoherence=%.5f%n", type, anchors.size(), baseCoherence);
        for (int width : BLOCK_WIDTHS) {
            for (int[] factor : OFFSET_FACTORS) {
                int offsetX = factor[0] * (width / 2);
                int offsetZ = factor[1] * (width / 2);
                Metric[][] observed = new Metric[RADII_KM.length][ANGLES_DEG.length];
                List<CandidateEdge> observedCandidates = candidateEdges(anchors, RADII_KM[RADII_KM.length - 1]);
                for (int r=0;r<RADII_KM.length;r++) {
                    for (int a=0;a<ANGLES_DEG.length;a++) {
                        List<Edge> edges = filterEdges(observedCandidates, RADII_KM[r], ANGLES_DEG[a]);
                        observed[r][a] = metric(edges, components(anchors, edges));
                    }
                }
                long offsetCode = ((long)offsetX << 32) ^ (offsetZ & 0xffffffffL);
                BlockPartition partition = partition(anchors, width, offsetX, offsetZ);
                ProfileShuffleStats shuffleStats = profileShuffleStats(partition);
                int movableAnchors = shuffleStats.movableAnchors;

                for (OrderMode orderMode : OrderMode.values()) {
                    @SuppressWarnings("unchecked")
                    List<Metric>[][] nullMetrics = new List[RADII_KM.length][ANGLES_DEG.length];
                    for (int r=0;r<RADII_KM.length;r++) for (int a=0;a<ANGLES_DEG.length;a++)
                        nullMetrics[r][a]=new ArrayList<>(NULL_REPLICATES);

                    SplittableRandom random = new SplittableRandom(mix64(worldSeed ^ NULL_SALT
                            ^ (type.ordinal() * 0x9E3779B97F4A7C15L) ^ ((long)width << 16)
                            ^ offsetCode ^ ((long)orderMode.ordinal() * 0xD1B54A32D192ED03L)));
                    for (int rep=0; rep<NULL_REPLICATES; rep++) {
                        List<Anchor> shifted = cyclicallyShiftBlockProfiles(anchors, partition, random, orderMode);
                        List<CandidateEdge> candidates = candidateEdges(shifted, RADII_KM[RADII_KM.length - 1]);
                        for (int r=0;r<RADII_KM.length;r++) {
                            for (int a=0;a<ANGLES_DEG.length;a++) {
                                List<Edge> edges=filterEdges(candidates,RADII_KM[r],ANGLES_DEG[a]);
                                nullMetrics[r][a].add(metric(edges,components(shifted,edges)));
                            }
                        }
                    }
                    System.out.printf("    BLOCK width=%d offset=(%d,%d) order=%s reps=%d blocks=%d movableBlocks=%d/%d movableAnchors=%d/%d (%.1f%%)%n",
                            width,offsetX,offsetZ,orderMode.label,NULL_REPLICATES,partition.groups.size(),
                            shuffleStats.movableBlocks,shuffleStats.totalBlocks,movableAnchors,anchors.size(),
                            100.0*movableAnchors/Math.max(1,anchors.size()));
                    for (int r=0;r<RADII_KM.length;r++) for (int a=0;a<ANGLES_DEG.length;a++) {
                        Metric obs=observed[r][a]; List<Metric> nul=nullMetrics[r][a];
                        System.out.printf("      radius=%.0f angle=%.0f | ",RADII_KM[r],ANGLES_DEG[a]);
                        printMetric("edges",obs.edges,nul.stream().mapToDouble(m->m.edges).toArray());
                        System.out.print(" | ");
                        printMetric("components3+",obs.components3,nul.stream().mapToDouble(m->m.components3).toArray());
                        System.out.print(" | ");
                        printMetric("simplePaths",obs.simplePaths,nul.stream().mapToDouble(m->m.simplePaths).toArray());
                        System.out.println();
                    }
                }
            }
        }
    }

    private static BlockPartition partition(List<Anchor> anchors, int width, int ox, int oz) {
        Map<BlockKey, List<Integer>> groups = new LinkedHashMap<>();
        for (int i=0;i<anchors.size();i++) {
            Anchor p=anchors.get(i);
            BlockKey key=new BlockKey(Math.floorDiv(p.cellX-ox,width),Math.floorDiv(p.cellZ-oz,width));
            groups.computeIfAbsent(key,k->new ArrayList<>()).add(i);
        }
        return new BlockPartition(groups);
    }




    private static ProfileShuffleStats profileShuffleStats(BlockPartition partition) {
        int movableBlocks = 0;
        int movableAnchors = 0;
        for (List<Integer> block : partition.groups.values()) {
            if (block.size() > 1) {
                movableBlocks++;
                movableAnchors += block.size();
            }
        }
        return new ProfileShuffleStats(movableBlocks, partition.groups.size(), movableAnchors);
    }

    /**
     * V27 conditional null:
     * - keep every anchor in its original spatial block;
     * - sort each block deterministically by (cellX, cellZ, id);
     * - cyclically shift that block's complete axis sequence by a random non-zero offset.
     *
     * This preserves each block's exact axis multiset and its cyclic sequence adjacency,
     * changing only the phase/alignment of that sequence relative to physical positions.
     * A block with one anchor cannot be shifted and remains fixed.
     */

    private static List<Anchor> cyclicallyShiftBlockProfiles(List<Anchor> anchors,
                                                               BlockPartition partition,
                                                               SplittableRandom random,
                                                               OrderMode orderMode) {
        Anchor[] out = anchors.toArray(new Anchor[0]);
        for (List<Integer> raw : partition.groups.values()) {
            if (raw.size() < 2) continue;
            List<Integer> block = new ArrayList<>(raw);
            block.sort(orderComparator(anchors, block, orderMode));

            List<double[]> axes = new ArrayList<>(block.size());
            for (int index : block) {
                Anchor a = anchors.get(index);
                axes.add(new double[]{a.tx, a.tz});
            }
            int shift = 1 + random.nextInt(block.size() - 1);
            for (int rank = 0; rank < block.size(); rank++) {
                int sourceRank = Math.floorMod(rank - shift, block.size());
                int destinationIndex = block.get(rank);
                Anchor position = anchors.get(destinationIndex);
                double[] axis = axes.get(sourceRank);
                out[destinationIndex] = new Anchor(position.id, position.cellX, position.cellZ,
                        position.x, position.z, axis[0], axis[1], position.type);
            }
        }
        return Arrays.asList(out);
    }

    private static Comparator<Integer> orderComparator(List<Anchor> anchors, List<Integer> block,
                                                         OrderMode mode) {
        double meanX = block.stream().mapToDouble(i -> anchors.get(i).cellX).average().orElse(0);
        double meanZ = block.stream().mapToDouble(i -> anchors.get(i).cellZ).average().orElse(0);
        Comparator<Integer> byId = Comparator.comparingInt(i -> anchors.get(i).id);
        return switch (mode) {
            case X_THEN_Z -> Comparator
                    .comparingLong((Integer i) -> anchors.get(i).cellX)
                    .thenComparingLong(i -> anchors.get(i).cellZ).thenComparing(byId);
            case Z_THEN_X -> Comparator
                    .comparingLong((Integer i) -> anchors.get(i).cellZ)
                    .thenComparingLong(i -> anchors.get(i).cellX).thenComparing(byId);
            case DIAGONAL -> Comparator
                    .comparingLong((Integer i) -> anchors.get(i).cellX + anchors.get(i).cellZ)
                    .thenComparingLong(i -> anchors.get(i).cellX - anchors.get(i).cellZ).thenComparing(byId);
            case RADIAL_ANGLE -> Comparator
                    .comparingDouble((Integer i) -> {
                        Anchor a = anchors.get(i);
                        double dx = a.cellX - meanX, dz = a.cellZ - meanZ;
                        return dx * dx + dz * dz;
                    })
                    .thenComparingDouble(i -> Math.atan2(anchors.get(i).cellZ - meanZ,
                                                         anchors.get(i).cellX - meanX))
                    .thenComparing(byId);
        };
    }

    private enum OrderMode {
        X_THEN_Z("X_THEN_Z"),
        Z_THEN_X("Z_THEN_X"),
        DIAGONAL("DIAGONAL"),
        RADIAL_ANGLE("RADIAL_ANGLE");
        final String label;
        OrderMode(String label) { this.label = label; }
    }

    private static double nearestNeighborAxialCoherence(List<Anchor> anchors, int k) {
        if (anchors.size() < 2) return 0;
        double sum = 0; long count = 0;
        for (int i = 0; i < anchors.size(); i++) {
            Anchor a = anchors.get(i);
            double[] best = new double[Math.min(k, anchors.size() - 1)];
            Arrays.fill(best, Double.POSITIVE_INFINITY);
            double[] similarity = new double[best.length];
            for (int j = 0; j < anchors.size(); j++) {
                if (i == j) continue;
                Anchor b = anchors.get(j);
                double d2 = (a.x-b.x)*(a.x-b.x) + (a.z-b.z)*(a.z-b.z);
                int at = -1;
                for (int q = 0; q < best.length; q++) if (d2 < best[q]) { at=q; break; }
                if (at >= 0) {
                    for (int q = best.length-1; q > at; q--) { best[q]=best[q-1]; similarity[q]=similarity[q-1]; }
                    best[at]=d2;
                    similarity[at]=Math.abs(a.tx*b.tx+a.tz*b.tz);
                }
            }
            for (double v : similarity) { sum += v; count++; }
        }
        return count == 0 ? 0 : sum / count;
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

    private static List<Edge> filterEdges(List<CandidateEdge> candidates, double radiusKm, double angleDeg) {
        double min = Math.cos(Math.toRadians(angleDeg));
        List<Edge> out = new ArrayList<>();
        for (CandidateEdge c : candidates) {
            if (c.distanceKm <= radiusKm && c.alignA >= min && c.alignB >= min) {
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

    private record BlockKey(long x, long z) {}
    private record BlockPartition(Map<BlockKey, List<Integer>> groups) {}
    private record ProfileShuffleStats(int movableBlocks, int totalBlocks, int movableAnchors) {}
    private record RegionOccupancy(int region, int occupancy) {}
    private enum Type { TRENCH, RIDGE }
    private record Anchor(int id, long cellX, long cellZ, double x, double z,
                          double tx, double tz, Type type) {}
    private record CandidateEdge(int a, int b, double distanceKm, double alignA, double alignB) {}
    private record Edge(int a, int b, double distanceKm, double alignA, double alignB) {}
    private record NodeDistance(int node, double distance) {}
    private record DijkstraResult(int node, double distance) {}
    private record Metric(int edges, int components3, int simplePaths, int largestNodes, double largestDiameterKm) {}
    private record Component(int nodes, int edges, int endpoints, int branches, int maxDegree,
                             int cycleRank, double totalLengthKm, double diameterKm, double chordKm,
                             double tortuosity, double elongation, double meanAlignment,
                             boolean simplePath, int startNode, int endNode) {
    }
}
