package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.*;

/**
 * V33 diagnostic only: shuffles complete within-block orientation profiles among blocks
 * matched by occupancy, broad quadrant, and local neighborhood-density class.
 */
public final class IslandMacroNetworkExperimentV33 {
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

    private IslandMacroNetworkExperimentV33() {}

    private static final int NULL_REPLICATES = 499;
    private static final double[] DISTANCE_EDGES_KM = {0, 100, 250, 500, 1000, 2000};
    private static final int MAX_PAIRS_PER_BIN = 256;
    private static final double PAIR_SAMPLE_FRACTION = 0.70;
    private static final int DIRECTION_SECTORS = 8;
    private static final int[] BLOCK_WIDTHS = {4, 8, 16};
    private static final int[][] OFFSET_FACTORS = {{0,0},{1,0},{0,1},{1,1}};
    private static final long NULL_SALT = 0xBB67AE8584CAA73BL;

    public static void main(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V33 - DIRECTION-STRATIFIED PAIR-SAMPLING ROBUSTNESS");
        System.out.println("Seeds=" + Arrays.toString(SEEDS) + " threshold=0.025 domain=161x161 profilePermutations=" + NULL_REPLICATES);
        System.out.println("V33 repairs V32 pair sampling: every sample is a genuine without-replacement subset, stratified by undirected geographic bearing within each distance bin.");
        System.out.println("Empirical p-values use only finite null replicates; missing observations return NA. Zero null SD is explicitly flagged DEGENERATE.");
        System.out.println("Raw p-values are exploratory and not corrected for the family of correlated lag/configuration tests.");
        System.out.println("Eight pair samples are sensitivity replicates, not independent worlds; each uses 70% of eligible pairs (capped at 256) and is stratified across eight undirected displacement-bearing sectors.");
        System.out.println("Null: permute complete rank-ordered strike-axis profiles among blocks matched by exact occupancy, broad quadrant, and local neighborhood-density tercile.");
        System.out.println("Regional coherence: block-mean axial orientations at Chebyshev lags 1, 2, and 4; similarity=(1+cos(2*delta))/2.");
        System.out.println("Distance metrics use eight independent direction-stratified samples per bin, 70% of eligible pairs up to 256; observed and null use identical pair indices.");
        System.out.println("PAIR_SAMPLE overlap diagnostics report unique sampled pairs and pairwise Jaccard; small candidate bins can still have limited distinctness.");
        System.out.println("Each null replicate averages the eight pair samples; pair counts are equal across samples within a bin. Partition sensitivity uses widths 4, 8, 16 and four half-width grid origins.");
        System.out.println("Block widths in source cells=" + Arrays.toString(BLOCK_WIDTHS) + "; four grid origins per width.");
        System.out.println("Anchor positions, types, counts, pair distances and radius candidate sets remain fixed.");
        System.out.println("Profiles are ranked by (cellX, cellZ, id). Local density is the total anchor occupancy in the eight adjacent blocks, categorized into terciles within each broad quadrant. Each null replicate independently permutes profiles only within exact matched strata.");
        System.out.println("Axes are undirected (period 180 degrees). Whole profiles move as units; anchor positions, types, counts, pair distances, block occupancy, quadrant and coarse local-density class remain fixed.");
        System.out.println("Upper-tail empirical p=(1+null>=observed)/(N+1). This tests whether regional orientation coherence exceeds the neighborhood-conditioned profile-permutation null; it is not unrestricted spatial randomness.");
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
        System.out.println("\nV33 SPATIAL ORIENTATION VALIDATION COMPLETE");
    }



    private static void runType(long worldSeed, Type type, List<Anchor> anchors) {
        System.out.printf("  TYPE=%s anchors=%d baselineNearest6AxialCoherence=%.5f%n",
                type, anchors.size(), nearestNeighborAxialCoherence(anchors, 6));

        final int SAMPLE_COUNT = 8;
        DistancePairSet[] pairSamples = new DistancePairSet[SAMPLE_COUNT];
        for (int sample = 0; sample < SAMPLE_COUNT; sample++) {
            long sampleSeed = worldSeed ^ (type.ordinal() * 0x9E3779B97F4A7C15L)
                    ^ (0x632BE59BD9B4E019L * (sample + 1L));
            pairSamples[sample] = buildDistancePairSet(anchors, sampleSeed);
        }
        double[][][] observedSamples = new double[SAMPLE_COUNT][][];
        for (int sample = 0; sample < SAMPLE_COUNT; sample++)
            observedSamples[sample] = distanceOrientation(anchors, pairSamples[sample]);

        System.out.println("    PAIR_SAMPLE_STABILITY samples=" + SAMPLE_COUNT
                + " fraction=" + PAIR_SAMPLE_FRACTION + " capPerBin=" + MAX_PAIRS_PER_BIN
                + " directionSectors=" + DIRECTION_SECTORS
                + " method=direction_stratified_uniform_without_replacement");
        for (int bin = 0; bin < DISTANCE_EDGES_KM.length - 1; bin++) {
            double[] coh = new double[SAMPLE_COUNT], along = new double[SAMPLE_COUNT];
            for (int sample = 0; sample < SAMPLE_COUNT; sample++) {
                coh[sample] = observedSamples[sample][bin][0];
                along[sample] = observedSamples[sample][bin][1];
            }
            double[] overlap = pairSampleOverlap(pairSamples, bin);
            System.out.printf("      bin=%.0f-%.0fkm eligiblePairs=%d pairsPerSample=%d "
                            + "uniquePairsAcrossSamples=%d meanPairwiseJaccard=%.4f minPairwiseJaccard=%.4f "
                            + "axisCoherence[mean=%.5f sd=%.5f min=%.5f max=%.5f] "
                            + "axisAlongDisplacement[mean=%.5f sd=%.5f min=%.5f max=%.5f]%n",
                    DISTANCE_EDGES_KM[bin], DISTANCE_EDGES_KM[bin + 1],
                    pairSamples[0].candidateCounts[bin], pairSamples[0].counts[bin],
                    (int) overlap[2], overlap[0], overlap[1],
                    meanFinite(coh), sdFinite(coh), minFinite(coh), maxFinite(coh),
                    meanFinite(along), sdFinite(along), minFinite(along), maxFinite(along));
        }

        int[] lags = {1, 2, 4};
        for (int width : BLOCK_WIDTHS) {
            for (int[] factor : OFFSET_FACTORS) {
                int offsetX = factor[0] * (width / 2);
                int offsetZ = factor[1] * (width / 2);
                long offsetCode = ((long) offsetX << 32) ^ (offsetZ & 0xffffffffL);
                BlockPartition partition = partition(anchors, width, offsetX, offsetZ);
                NeighborhoodStats stats = neighborhoodStats(anchors, partition);
                RegionalCoherence observedRegional = regionalCoherence(anchors, partition, lags);

                double[][][] nullDistance = new double[NULL_REPLICATES][DISTANCE_EDGES_KM.length - 1][2];
                double[][] nullRegionalU = new double[NULL_REPLICATES][lags.length];
                double[][] nullRegionalW = new double[NULL_REPLICATES][lags.length];
                SplittableRandom random = new SplittableRandom(mix64(worldSeed ^ NULL_SALT
                        ^ (type.ordinal() * 0x9E3779B97F4A7C15L)
                        ^ ((long) width << 16) ^ offsetCode));

                for (int rep = 0; rep < NULL_REPLICATES; rep++) {
                    List<Anchor> shuffled = shuffleNeighborhoodMatchedProfiles(anchors, partition, random, stats);
                    RegionalCoherence regionalNull = regionalCoherence(shuffled, partition, lags);
                    nullRegionalU[rep] = regionalNull.unweighted;
                    nullRegionalW[rep] = regionalNull.weighted;

                    double[][] accum = new double[DISTANCE_EDGES_KM.length - 1][2];
                    int[][] counts = new int[DISTANCE_EDGES_KM.length - 1][2];
                    for (DistancePairSet pairSample : pairSamples) {
                        double[][] values = distanceOrientation(shuffled, pairSample);
                        for (int bin = 0; bin < values.length; bin++) {
                            for (int metric = 0; metric < 2; metric++) {
                                if (Double.isFinite(values[bin][metric])) {
                                    accum[bin][metric] += values[bin][metric];
                                    counts[bin][metric]++;
                                }
                            }
                        }
                    }
                    for (int bin = 0; bin < accum.length; bin++)
                        for (int metric = 0; metric < 2; metric++)
                            nullDistance[rep][bin][metric] = counts[bin][metric] == 0
                                    ? Double.NaN : accum[bin][metric] / counts[bin][metric];
                }

                System.out.printf("    PARTITION width=%d offset=(%d,%d) reps=%d blocks=%d "
                                + "movableBlocks=%d/%d movableAnchors=%d/%d(%.1f%%) "
                                + "movableStrata=%d singletonStrata=%d maxStratum=%d%n",
                        width, offsetX, offsetZ, NULL_REPLICATES, partition.groups.size(),
                        stats.movableBlocks, stats.totalBlocks, stats.movableAnchors, anchors.size(),
                        100.0 * stats.movableAnchors / Math.max(1, anchors.size()),
                        countMovableStrata(stats), countSingletonStrata(stats), maxStratum(stats));

                System.out.print("      REGIONAL ");
                for (int li = 0; li < lags.length; li++) {
                    if (li > 0) System.out.print(" | ");
                    printRegionalMetric("lag" + lags[li], observedRegional.unweighted[li],
                            column(nullRegionalU, li), observedRegional.weighted[li],
                            column(nullRegionalW, li), observedRegional.pairCounts[li]);
                }
                System.out.println();

                for (int bin = 0; bin < DISTANCE_EDGES_KM.length - 1; bin++) {
                    double[] obsCoh = new double[SAMPLE_COUNT], obsAlong = new double[SAMPLE_COUNT];
                    for (int sample = 0; sample < SAMPLE_COUNT; sample++) {
                        obsCoh[sample] = observedSamples[sample][bin][0];
                        obsAlong[sample] = observedSamples[sample][bin][1];
                    }
                    double obsC = meanFinite(obsCoh), obsA = meanFinite(obsAlong);
                    System.out.printf("      DISTANCE bin=%.0f-%.0fkm pairsPerSample=%d axisCoherenceEnsemble=%.5f ",
                            DISTANCE_EDGES_KM[bin], DISTANCE_EDGES_KM[bin + 1],
                            pairSamples[0].counts[bin], obsC);
                    printFiniteMetric("nullTest", obsC, column3(nullDistance, bin, 0));
                    System.out.printf(" axisAlongDisplacementEnsemble=%.5f ", obsA);
                    printFiniteMetric("nullTest", obsA, column3(nullDistance, bin, 1));
                    System.out.println();
                }
            }
        }
    }

    private static double meanFinite(double[] values) {
        return Arrays.stream(values).filter(Double::isFinite).average().orElse(Double.NaN);
    }
    private static double sdFinite(double[] values) {
        double mean = meanFinite(values);
        if (!Double.isFinite(mean)) return Double.NaN;
        double[] finite = Arrays.stream(values).filter(Double::isFinite).toArray();
        if (finite.length < 2) return 0;
        double sum = 0;
        for (double value : finite) sum += (value - mean) * (value - mean);
        return Math.sqrt(sum / (finite.length - 1));
    }
    private static double minFinite(double[] values) {
        return Arrays.stream(values).filter(Double::isFinite).min().orElse(Double.NaN);
    }
    private static double maxFinite(double[] values) {
        return Arrays.stream(values).filter(Double::isFinite).max().orElse(Double.NaN);
    }
    private static int countMovableStrata(NeighborhoodStats stats) {
        return (int) stats.strata.values().stream().filter(v -> v.size() > 1).count();
    }
    private static int countSingletonStrata(NeighborhoodStats stats) {
        return (int) stats.strata.values().stream().filter(v -> v.size() == 1).count();
    }
    private static int maxStratum(NeighborhoodStats stats) {
        return stats.strata.values().stream().mapToInt(List::size).max().orElse(0);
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




    private static NeighborhoodStats neighborhoodStats(List<Anchor> anchors, BlockPartition partition) {
        Map<BlockKey, Integer> occupancy = new HashMap<>();
        for (Map.Entry<BlockKey, List<Integer>> e : partition.groups.entrySet()) occupancy.put(e.getKey(), e.getValue().size());
        Map<BlockKey, Integer> localDensity = new HashMap<>();
        Map<BlockKey, Integer> region = new HashMap<>();
        for (Map.Entry<BlockKey, List<Integer>> e : partition.groups.entrySet()) {
            BlockKey key=e.getKey();
            int density=0;
            for (int dx=-1;dx<=1;dx++) for (int dz=-1;dz<=1;dz++) {
                if (dx==0 && dz==0) continue;
                density += occupancy.getOrDefault(new BlockKey(key.x+dx,key.z+dz),0);
            }
            localDensity.put(key,density);
            double mx=e.getValue().stream().mapToDouble(i->anchors.get(i).cellX).average().orElse(0);
            double mz=e.getValue().stream().mapToDouble(i->anchors.get(i).cellZ).average().orElse(0);
            region.put(key,(mx>=0?1:0)|(mz>=0?2:0));
        }
        Map<Integer,List<Integer>> densitiesByRegion=new HashMap<>();
        for (BlockKey key:partition.groups.keySet()) densitiesByRegion.computeIfAbsent(region.get(key),k->new ArrayList<>()).add(localDensity.get(key));
        Map<Integer,int[]> cuts=new HashMap<>();
        for (Map.Entry<Integer,List<Integer>> e:densitiesByRegion.entrySet()) {
            List<Integer> values=e.getValue(); values.sort(Integer::compareTo);
            int q1=values.get((int)Math.floor((values.size()-1)*0.3333333333));
            int q2=values.get((int)Math.floor((values.size()-1)*0.6666666667));
            cuts.put(e.getKey(),new int[]{q1,q2});
        }
        Map<StratumKey,List<List<Integer>>> strata=new TreeMap<>(Comparator
                .comparingInt(StratumKey::region).thenComparingInt(StratumKey::occupancy).thenComparingInt(StratumKey::densityClass));
        for (Map.Entry<BlockKey,List<Integer>> e:partition.groups.entrySet()) {
            int r=region.get(e.getKey()), d=localDensity.get(e.getKey()); int[] c=cuts.get(r);
            int dc=d<=c[0]?0:(d<=c[1]?1:2);
            List<Integer> sorted=new ArrayList<>(e.getValue());
            sorted.sort(Comparator.comparingLong((Integer i)->anchors.get(i).cellX)
                    .thenComparingLong(i->anchors.get(i).cellZ).thenComparingInt(i->anchors.get(i).id));
            StratumKey key=new StratumKey(r,sorted.size(),dc);
            strata.computeIfAbsent(key,k->new ArrayList<>()).add(sorted);
        }
        int movableBlocks=0,movableAnchors=0;
        for (Map.Entry<StratumKey,List<List<Integer>>> e:strata.entrySet()) if(e.getValue().size()>1) {
            movableBlocks+=e.getValue().size(); movableAnchors+=e.getKey().occupancy*e.getValue().size();
        }
        return new NeighborhoodStats(strata,movableBlocks,partition.groups.size(),movableAnchors,strata.size());
    }

    /**
     * V32 conditional null: shuffle complete rank-ordered orientation profiles only
     * among blocks with identical occupancy, the same broad geographic quadrant,
     * and the same tercile of eight-neighbor anchor density within that quadrant.
     * The profile itself is preserved; only its finer geographic destination changes.
     */
    private static List<Anchor> shuffleNeighborhoodMatchedProfiles(List<Anchor> anchors,
            BlockPartition partition, SplittableRandom random, NeighborhoodStats stats) {
        Anchor[] out=anchors.toArray(new Anchor[0]);
        for (Map.Entry<StratumKey,List<List<Integer>>> entry:stats.strata.entrySet()) {
            List<List<Integer>> blocks=entry.getValue();
            if(blocks.size()<2) continue;
            List<List<double[]>> profiles=new ArrayList<>(blocks.size());
            for(List<Integer> block:blocks) {
                List<double[]> profile=new ArrayList<>(block.size());
                for(int index:block) { Anchor a=anchors.get(index); profile.add(new double[]{a.tx,a.tz}); }
                profiles.add(profile);
            }
            // Fisher-Yates; avoid fixed points where possible so a replicate actually relocates profiles.
            List<Integer> permutation=new ArrayList<>();
            for(int i=0;i<blocks.size();i++) permutation.add(i);
            for(int i=permutation.size()-1;i>0;i--) { int j=random.nextInt(i+1); Collections.swap(permutation,i,j); }
            boolean identity=true;
            for(int i=0;i<permutation.size();i++) if(permutation.get(i)!=i) { identity=false; break; }
            if(identity && permutation.size()>1) Collections.swap(permutation,0,1);
            for(int b=0;b<blocks.size();b++) {
                List<Integer> destination=blocks.get(b);
                List<double[]> profile=profiles.get(permutation.get(b));
                for(int rank=0;rank<destination.size();rank++) {
                    int index=destination.get(rank); Anchor p=anchors.get(index); double[] axis=profile.get(rank);
                    out[index]=new Anchor(p.id,p.cellX,p.cellZ,p.x,p.z,axis[0],axis[1],p.type);
                }
            }
        }
        return Arrays.asList(out);
    }


    /**
     * Regional axial coherence at exact Chebyshev block-grid lags.
     * Unweighted gives each valid block pair equal influence. Weighted uses
     * sqrt(nA*nB), reducing domination by the largest blocks while accounting
     * for unequal block sample sizes. Pair counts are explicit for every lag.
     */
    private static RegionalCoherence regionalCoherence(List<Anchor> anchors, BlockPartition partition, int[] lags) {
        Map<BlockKey, double[]> means = new HashMap<>();
        Map<BlockKey, Integer> sizes = new HashMap<>();
        for (Map.Entry<BlockKey, List<Integer>> e : partition.groups.entrySet()) {
            double ax = 0, az = 0;
            for (int index : e.getValue()) {
                Anchor a = anchors.get(index);
                ax += a.tx * a.tx - a.tz * a.tz;
                az += 2.0 * a.tx * a.tz;
            }
            double norm = Math.hypot(ax, az);
            if (norm > 1e-12) {
                means.put(e.getKey(), new double[]{ax / norm, az / norm});
                sizes.put(e.getKey(), e.getValue().size());
            }
        }
        double[] sums = new double[lags.length], weightedSums = new double[lags.length];
        double[] weights = new double[lags.length];
        long[] counts = new long[lags.length];
        for (Map.Entry<BlockKey, double[]> entry : means.entrySet()) {
            BlockKey origin = entry.getKey();
            for (int i = 0; i < lags.length; i++) {
                int lag = lags[i];
                for (int dx = -lag; dx <= lag; dx++) {
                    for (int dz = -lag; dz <= lag; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != lag) continue;
                        BlockKey target = new BlockKey(origin.x + dx, origin.z + dz);
                        if (target.x < origin.x || (target.x == origin.x && target.z <= origin.z)) continue;
                        double[] other = means.get(target);
                        if (other == null) continue;
                        double similarity = (1.0 + entry.getValue()[0] * other[0]
                                + entry.getValue()[1] * other[1]) * 0.5;
                        double pairWeight = Math.sqrt((double)sizes.get(origin) * sizes.get(target));
                        sums[i] += similarity;
                        weightedSums[i] += similarity * pairWeight;
                        weights[i] += pairWeight;
                        counts[i]++;
                    }
                }
            }
        }
        double[] unweighted = new double[lags.length], weighted = new double[lags.length];
        for (int i = 0; i < lags.length; i++) {
            unweighted[i] = counts[i] == 0 ? Double.NaN : sums[i] / counts[i];
            weighted[i] = weights[i] == 0 ? Double.NaN : weightedSums[i] / weights[i];
        }
        return new RegionalCoherence(unweighted, weighted, counts);
    }

    private static double[] column(double[][] values, int index) {
        double[] out = new double[values.length];
        for (int i = 0; i < values.length; i++) out[i] = values[i][index];
        return out;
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

    private static void printRegionalMetric(String name, double observed, double[] nullUnweighted,
            double observedWeighted, double[] nullWeighted, long pairCount) {
        System.out.printf("%s pairs=%d ", name, pairCount);
        printFiniteMetric("unweighted", observed, nullUnweighted);
        System.out.print(" ");
        printFiniteMetric("weighted", observedWeighted, nullWeighted);
    }

    private static void printFiniteMetric(String name, double observed, double[] nullValues) {
        if (!Double.isFinite(observed)) {
            System.out.printf("%s=NA status=NO_OBSERVED_PAIRS pUpper=NA", name);
            return;
        }
        double[] finite = Arrays.stream(nullValues).filter(Double::isFinite).toArray();
        if (finite.length == 0) {
            System.out.printf("%s=%.5f nullFinite=0 status=NO_VALID_NULL pUpper=NA", name, observed);
            return;
        }
        double mean = Arrays.stream(finite).average().orElse(Double.NaN);
        double variance = 0;
        int ge = 0;
        for (double v : finite) {
            variance += (v - mean) * (v - mean);
            if (v >= observed) ge++;
        }
        double sd = Math.sqrt(variance / Math.max(1, finite.length - 1));
        double p = (ge + 1.0) / (finite.length + 1.0);
        String status = sd <= 1e-12 ? "DEGENERATE_NULL_SD" : "OK";
        double z = sd <= 1e-12 ? Double.NaN : (observed - mean) / sd;
        System.out.printf("%s=%.5f nullMean=%.5f nullSD=%.7f nullFinite=%d delta=%.5f z=%s pUpper=%.5f status=%s",
                name, observed, mean, sd, finite.length, observed - mean,
                Double.isFinite(z) ? String.format(Locale.ROOT, "%.3f", z) : "NA", p, status);
    }

    private static void printMetric(String name, double observed, double[] nullValues) {
        printFiniteMetric(name, observed, nullValues);
    }

    private static void printStratumMobility(NeighborhoodStats stats, int totalAnchors) {
        int singleton=0, movable=0, maxSize=0, movableAnchors=0;
        for (Map.Entry<StratumKey,List<List<Integer>>> e:stats.strata.entrySet()) {
            int n=e.getValue().size();
            if(n==1) singleton++; else { movable++; movableAnchors += n*e.getKey().occupancy; }
            maxSize=Math.max(maxSize,n);
        }
        System.out.printf("      STRATUM_MOBILITY movableStrata=%d singletonStrata=%d maxBlocksInStratum=%d movableAnchors=%d/%d (%.1f%%)%n",
                movable,singleton,maxSize,movableAnchors,totalAnchors,
                100.0*movableAnchors/Math.max(1,totalAnchors));
    }

    private static double[] column3(double[][][] values, int bin, int metric) {
        double[] flat=new double[values.length];
        for(int i=0;i<values.length;i++) flat[i]=values[i][bin][metric];
        return flat;
    }

    /**
     * Builds a genuine subset for every sample. Candidate pairs are first divided by
     * distance bin and undirected displacement bearing (0..180 degrees). A fixed
     * fraction is then sampled without replacement from those bearing strata, with
     * proportional quotas and randomized tie-breaking. This prevents the V32 failure
     * mode where every eligible pair was retained whenever a bin contained <=384 pairs.
     */
    private static DistancePairSet buildDistancePairSet(List<Anchor> anchors, long seed) {
        @SuppressWarnings("unchecked") List<PairIndex>[][] strata = new List[DISTANCE_EDGES_KM.length - 1][DIRECTION_SECTORS];
        for (int bin = 0; bin < strata.length; bin++)
            for (int sector = 0; sector < DIRECTION_SECTORS; sector++)
                strata[bin][sector] = new ArrayList<>();

        SplittableRandom random = new SplittableRandom(seed ^ 0xD1B54A32D192ED03L);
        for (int i = 0; i < anchors.size(); i++) {
            for (int j = i + 1; j < anchors.size(); j++) {
                Anchor a = anchors.get(i), b = anchors.get(j);
                double dx = b.x - a.x, dz = b.z - a.z;
                double km = Math.hypot(dx, dz) / 1000.0;
                int bin = -1;
                for (int k = 0; k < DISTANCE_EDGES_KM.length - 1; k++) {
                    if (km >= DISTANCE_EDGES_KM[k] && km < DISTANCE_EDGES_KM[k + 1]) {
                        bin = k;
                        break;
                    }
                }
                if (bin < 0) continue;

                // Pair direction is axial/undirected: theta and theta+180 are equivalent.
                double bearing = Math.atan2(dz, dx);
                if (bearing < 0.0) bearing += Math.PI;
                if (bearing >= Math.PI) bearing -= Math.PI;
                int sector = Math.min(DIRECTION_SECTORS - 1,
                        (int) (bearing / Math.PI * DIRECTION_SECTORS));
                strata[bin][sector].add(new PairIndex(i, j));
            }
        }

        @SuppressWarnings("unchecked") List<PairIndex>[] compact = new List[strata.length];
        int[] counts = new int[strata.length];
        int[] candidateCounts = new int[strata.length];
        for (int bin = 0; bin < strata.length; bin++) {
            int total = 0;
            for (int sector = 0; sector < DIRECTION_SECTORS; sector++)
                total += strata[bin][sector].size();
            candidateCounts[bin] = total;
            if (total == 0) {
                compact[bin] = List.of();
                continue;
            }

            int target = Math.min(MAX_PAIRS_PER_BIN,
                    Math.max(1, (int) Math.floor(total * PAIR_SAMPLE_FRACTION)));
            int[] quota = new int[DIRECTION_SECTORS];
            double[] remainder = new double[DIRECTION_SECTORS];
            int assigned = 0;
            for (int sector = 0; sector < DIRECTION_SECTORS; sector++) {
                double exact = target * (strata[bin][sector].size() / (double) total);
                quota[sector] = Math.min(strata[bin][sector].size(), (int) Math.floor(exact));
                remainder[sector] = exact - Math.floor(exact);
                assigned += quota[sector];
            }

            // Randomize equal-remainder ties so small directional strata are not
            // systematically favored by their numeric sector index.
            List<Integer> order = new ArrayList<>();
            for (int sector = 0; sector < DIRECTION_SECTORS; sector++) order.add(sector);
            for (int i = order.size() - 1; i > 0; i--) {
                int j = random.nextInt(i + 1);
                Collections.swap(order, i, j);
            }
            order.sort((a, b) -> Double.compare(remainder[b], remainder[a]));
            while (assigned < target) {
                boolean progressed = false;
                for (int sector : order) {
                    if (quota[sector] < strata[bin][sector].size()) {
                        quota[sector]++;
                        assigned++;
                        progressed = true;
                        if (assigned == target) break;
                    }
                }
                if (!progressed) break;
            }

            List<PairIndex> selected = new ArrayList<>(target);
            for (int sector = 0; sector < DIRECTION_SECTORS; sector++) {
                List<PairIndex> candidates = strata[bin][sector];
                for (int i = candidates.size() - 1; i > 0; i--) {
                    int j = random.nextInt(i + 1);
                    Collections.swap(candidates, i, j);
                }
                selected.addAll(candidates.subList(0, quota[sector]));
            }
            for (int i = selected.size() - 1; i > 0; i--) {
                int j = random.nextInt(i + 1);
                Collections.swap(selected, i, j);
            }
            compact[bin] = List.copyOf(selected);
            counts[bin] = selected.size();
        }
        return new DistancePairSet(compact, counts, candidateCounts);
    }

    /** Returns mean Jaccard, minimum Jaccard, and union size for one distance bin. */
    private static double[] pairSampleOverlap(DistancePairSet[] samples, int bin) {
        List<Set<Long>> sets = new ArrayList<>();
        Set<Long> union = new HashSet<>();
        for (DistancePairSet sample : samples) {
            Set<Long> set = new HashSet<>();
            for (PairIndex pair : sample.pairs[bin]) {
                long key = (((long) pair.a) << 32) ^ (pair.b & 0xffffffffL);
                set.add(key);
                union.add(key);
            }
            sets.add(set);
        }
        double sum = 0.0, min = Double.POSITIVE_INFINITY;
        int comparisons = 0;
        for (int i = 0; i < sets.size(); i++) {
            for (int j = i + 1; j < sets.size(); j++) {
                Set<Long> a = sets.get(i), b = sets.get(j);
                Set<Long> intersection = new HashSet<>(a);
                intersection.retainAll(b);
                Set<Long> combined = new HashSet<>(a);
                combined.addAll(b);
                double jaccard = combined.isEmpty() ? Double.NaN
                        : intersection.size() / (double) combined.size();
                if (Double.isFinite(jaccard)) {
                    sum += jaccard;
                    min = Math.min(min, jaccard);
                    comparisons++;
                }
            }
        }
        return new double[]{comparisons == 0 ? Double.NaN : sum / comparisons,
                comparisons == 0 ? Double.NaN : min, union.size()};
    }

    // [distance bin][0=axial orientation similarity, 1=axis alignment with pair displacement]
    private static double[][] distanceOrientation(List<Anchor> anchors, DistancePairSet pairs) {
        double[][] out=new double[pairs.pairs.length][2];
        for(int b=0;b<pairs.pairs.length;b++) {
            double coherence=0, along=0; int count=0;
            for(PairIndex pair:pairs.pairs[b]) {
                Anchor a=anchors.get(pair.a), c=anchors.get(pair.b);
                double dot=a.tx*c.tx+a.tz*c.tz;
                coherence += dot*dot; // axial similarity: cos(delta)^2, invariant to 180-degree flips
                double dx=c.x-a.x, dz=c.z-a.z, len=Math.hypot(dx,dz);
                if(len>0) along += 0.5*(Math.abs((a.tx*dx+a.tz*dz)/len)
                        +Math.abs((c.tx*dx+c.tz*dz)/len));
                count++;
            }
            out[b][0]=count==0?Double.NaN:coherence/count;
            out[b][1]=count==0?Double.NaN:along/count;
        }
        return out;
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

    private record RegionalCoherence(double[] unweighted, double[] weighted, long[] pairCounts) {}
    private record PairIndex(int a,int b) {}
    private record DistancePairSet(List<PairIndex>[] pairs, int[] counts, int[] candidateCounts) {}
    private record BlockKey(long x, long z) {}
    private record BlockPartition(Map<BlockKey, List<Integer>> groups) {}
    private record StratumKey(int region, int occupancy, int densityClass) {}
    private record NeighborhoodStats(Map<StratumKey,List<List<Integer>>> strata, int movableBlocks, int totalBlocks, int movableAnchors, int strataCount) {}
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
