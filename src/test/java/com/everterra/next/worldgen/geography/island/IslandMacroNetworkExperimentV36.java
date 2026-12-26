package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.*;

public final class IslandMacroNetworkExperimentV36 {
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
    private static final double[] EDGES = {0, 100, 250, 500, 1000, 2000};

    private IslandMacroNetworkExperimentV36() {}

    public static void main(String[] args) {
        GeographyConfig cfg = GeographyConfig.defaults();

        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V36");
        System.out.println("FACTORIAL SEPARATION: ANCHOR POSITION vs AXIS ORIENTATION");
        System.out.println("Seeds=" + Arrays.toString(SEEDS)
                + " candidates=" + CANDIDATES
                + " randomReplicates=" + REPLICATES);
        System.out.println("Pair identities and distance bins are fixed from BEST/BEST baseline.");
        System.out.println("Position and orientation candidate donors are selected independently,");
        System.out.println("except COUPLED_RANDOM where both come from the same candidate.");
        System.out.println("Diagnostic only. No production source modified.");

        for (long seed : SEEDS) {
            List<Anchor> all = sampleAnchors(seed, cfg);
            System.out.printf("%nSEED=%d anchors=%d trench=%d ridge=%d%n",
                    seed,
                    all.size(),
                    all.stream().filter(a -> a.type == Type.TRENCH).count(),
                    all.stream().filter(a -> a.type == Type.RIDGE).count());

            for (Type type : Type.values()) {
                List<Anchor> anchors = all.stream()
                        .filter(a -> a.type == type).toList();
                runType(seed, type, anchors);
            }
        }

        System.out.println("\\nV36 COMPLETE");
    }

    private static void runType(long worldSeed, Type type, List<Anchor> anchors) {
        System.out.printf("%n TYPE=%s anchors=%d%n", type, anchors.size());
        if (anchors.size() < 2) {
            System.out.println("  SKIP: insufficient anchors");
            return;
        }

        DistancePairSet[] pairSets = new DistancePairSet[PAIR_SAMPLES];
        for (int sample = 0; sample < PAIR_SAMPLES; sample++) {
            long sampleSeed = worldSeed
                    ^ (type.ordinal() * 0x9E3779B97F4A7C15L)
                    ^ (0x632BE59BD9B4E019L * (sample + 1L));
            pairSets[sample] = buildDistancePairSet(anchors, sampleSeed);
        }

        int[] best = bestCandidateIndices(anchors);
        Layout baseline = buildLayout(anchors, best, best);
        double[][] observed = ensembleLayout(anchors, pairSets, baseline);

        double[][][] bestPosRandomAxis = new double[REPLICATES][][];
        double[][][] randomPosBestAxis = new double[REPLICATES][][];
        double[][][] independentRandom = new double[REPLICATES][][];
        double[][][] coupledRandom = new double[REPLICATES][][];

        SplittableRandom random = new SplittableRandom(
                mix64(worldSeed ^ 0x3C6EF372FE94F82BL
                        ^ (type.ordinal() * 0x9E3779B97F4A7C15L)));

        double[] movementIndependent = new double[REPLICATES];
        double[] movementCoupled = new double[REPLICATES];

        for (int rep = 0; rep < REPLICATES; rep++) {
            int[] randomPosition = randomValidIndices(anchors, random);
            int[] randomOrientation = randomValidIndices(anchors, random);
            int[] coupled = randomValidIndices(anchors, random);

            Layout positionFixed = buildLayout(anchors, best, randomOrientation);
            Layout orientationFixed = buildLayout(anchors, randomPosition, best);
            Layout independent = buildLayout(anchors, randomPosition, randomOrientation);
            Layout coupledLayout = buildLayout(anchors, coupled, coupled);

            bestPosRandomAxis[rep] =
                    ensembleLayout(anchors, pairSets, positionFixed);
            randomPosBestAxis[rep] =
                    ensembleLayout(anchors, pairSets, orientationFixed);
            independentRandom[rep] =
                    ensembleLayout(anchors, pairSets, independent);
            coupledRandom[rep] =
                    ensembleLayout(anchors, pairSets, coupledLayout);

            movementIndependent[rep] = meanPositionShiftKm(baseline, independent);
            movementCoupled[rep] = meanPositionShiftKm(
                    baseline, coupledLayout);
        }

        for (int bin = 0; bin < EDGES.length - 1; bin++) {
            System.out.printf("  BIN=%.0f-%.0fkm baselineEligible=%d baselineSampled=%d%n",
                    EDGES[bin], EDGES[bin + 1],
                    pairSets[0].candidateCounts[bin],
                    pairSets[0].counts[bin]);

            System.out.printf("    BASELINE_BEST_BEST coherence=%.5f alignment=%.5f%n",
                    observed[bin][0], observed[bin][1]);

            printScenario("BEST_POSITION_RANDOM_ORIENTATION",
                    observed[bin], column(bestPosRandomAxis, bin, 0),
                    column(bestPosRandomAxis, bin, 1));
            printScenario("RANDOM_POSITION_BEST_ORIENTATION",
                    observed[bin], column(randomPosBestAxis, bin, 0),
                    column(randomPosBestAxis, bin, 1));
            printScenario("INDEPENDENT_RANDOM_POSITION_ORIENTATION",
                    observed[bin], column(independentRandom, bin, 0),
                    column(independentRandom, bin, 1));
            printScenario("COUPLED_RANDOM_SAME_CANDIDATE",
                    observed[bin], column(coupledRandom, bin, 0),
                    column(coupledRandom, bin, 1));
        }

        System.out.printf("  MEAN_POSITION_SHIFT_KM independent=%.3f coupled=%.3f%n",
                Arrays.stream(movementIndependent).average().orElse(Double.NaN),
                Arrays.stream(movementCoupled).average().orElse(Double.NaN));
    }

    private static void printScenario(String name, double[] baseline,
                                      double[] coherence, double[] alignment) {
        printMetric(name + "_COHERENCE", baseline[0], coherence);
        printMetric(name + "_ALIGNMENT", baseline[1], alignment);
    }

    private static void printMetric(String name, double baseline, double[] values) {
        double[] finite = Arrays.stream(values)
                .filter(Double::isFinite).sorted().toArray();
        if (!Double.isFinite(baseline) || finite.length == 0) {
            System.out.printf("    %s baseline=NA n=%d%n", name, finite.length);
            return;
        }

        double mean = Arrays.stream(finite).average().orElse(Double.NaN);
        double variance = 0;
        int extreme = 0;
        for (double value : finite) {
            variance += (value - mean) * (value - mean);
            if (Math.abs(value - mean) >= Math.abs(baseline - mean))
                extreme++;
        }
        double sd = Math.sqrt(variance / Math.max(1, finite.length - 1));
        double pTwoSided = (1.0 + extreme) / (finite.length + 1.0);
        int q05 = (int) Math.floor((finite.length - 1) * 0.05);
        int q95 = (int) Math.floor((finite.length - 1) * 0.95);

        System.out.printf("    %s baseline=%.5f randomMean=%.5f deltaMean=%.5f "
                        + "sd=%.5f q05=%.5f q95=%.5f pTwoSided=%.5f n=%d%n",
                name, baseline, mean, baseline - mean, sd,
                finite[q05], finite[q95], pTwoSided, finite.length);
    }

    private static int[] bestCandidateIndices(List<Anchor> anchors) {
        int[] result = new int[anchors.size()];
        for (int i = 0; i < anchors.size(); i++) {
            Candidate[] candidates = anchors.get(i).candidates;
            int best = 0;
            for (int c = 1; c < candidates.length; c++) {
                if (candidates[c].score > candidates[best].score) best = c;
            }
            result[i] = best;
        }
        return result;
    }

    private static int[] randomValidIndices(List<Anchor> anchors,
                                            SplittableRandom random) {
        int[] result = new int[anchors.size()];
        for (int i = 0; i < anchors.size(); i++) {
            int[] valid = anchors.get(i).validCandidates;
            result[i] = valid[random.nextInt(valid.length)];
        }
        return result;
    }

    private static Layout buildLayout(List<Anchor> anchors,
                                      int[] positionIndices,
                                      int[] orientationIndices) {
        double[][] positions = new double[anchors.size()][2];
        double[][] axes = new double[anchors.size()][2];

        for (int i = 0; i < anchors.size(); i++) {
            Candidate position = anchors.get(i).candidates[positionIndices[i]];
            Candidate orientation = anchors.get(i).candidates[orientationIndices[i]];
            positions[i][0] = position.x;
            positions[i][1] = position.z;
            axes[i][0] = orientation.tx;
            axes[i][1] = orientation.tz;
        }
        return new Layout(positions, axes);
    }

    private static double meanPositionShiftKm(Layout baseline, Layout other) {
        double total = 0;
        for (int i = 0; i < baseline.positions.length; i++) {
            double dx = other.positions[i][0] - baseline.positions[i][0];
            double dz = other.positions[i][1] - baseline.positions[i][1];
            total += Math.hypot(dx, dz) / 1000.0;
        }
        return total / Math.max(1, baseline.positions.length);
    }

    private static double[][] ensembleLayout(List<Anchor> anchors,
                                             DistancePairSet[] pairSets,
                                             Layout layout) {
        double[][] sum = new double[EDGES.length - 1][2];
        int[][] count = new int[EDGES.length - 1][2];

        for (DistancePairSet pairSet : pairSets) {
            double[][] values = distanceOrientationLayout(pairSet, layout);
            for (int bin = 0; bin < values.length; bin++) {
                for (int metric = 0; metric < 2; metric++) {
                    if (Double.isFinite(values[bin][metric])) {
                        sum[bin][metric] += values[bin][metric];
                        count[bin][metric]++;
                    }
                }
            }
        }

        for (int bin = 0; bin < sum.length; bin++) {
            for (int metric = 0; metric < 2; metric++) {
                sum[bin][metric] = count[bin][metric] == 0
                        ? Double.NaN : sum[bin][metric] / count[bin][metric];
            }
        }
        return sum;
    }

    private static double[][] distanceOrientationLayout(DistancePairSet pairs,
                                                         Layout layout) {
        double[][] out = new double[pairs.pairs.length][2];

        for (int bin = 0; bin < pairs.pairs.length; bin++) {
            double coherence = 0;
            double alignment = 0;
            int count = 0;

            for (PairIndex pair : pairs.pairs[bin]) {
                double ax = layout.axes[pair.a][0];
                double az = layout.axes[pair.a][1];
                double bx = layout.axes[pair.b][0];
                double bz = layout.axes[pair.b][1];

                double dot = ax * bx + az * bz;
                coherence += dot * dot;

                double dx = layout.positions[pair.b][0]
                        - layout.positions[pair.a][0];
                double dz = layout.positions[pair.b][1]
                        - layout.positions[pair.a][1];
                double length = Math.hypot(dx, dz);
                if (length > 0) {
                    alignment += 0.5 * (
                            Math.abs((ax * dx + az * dz) / length)
                            + Math.abs((bx * dx + bz * dz) / length));
                }
                count++;
            }

            out[bin][0] = count == 0 ? Double.NaN : coherence / count;
            out[bin][1] = count == 0 ? Double.NaN : alignment / count;
        }
        return out;
    }

    private static void printDistribution(String name, double[] values) {
        double[] finite = Arrays.stream(values)
                .filter(Double::isFinite).sorted().toArray();

        if (finite.length == 0) {
            System.out.printf("    %s n=0%n", name);
            return;
        }

        double mean = Arrays.stream(finite).average().orElse(Double.NaN);
        double variance = 0;
        for (double v : finite) variance += (v - mean) * (v - mean);
        double sd = Math.sqrt(variance / Math.max(1, finite.length - 1));

        int q05 = (int) Math.floor((finite.length - 1) * 0.05);
        int q95 = (int) Math.floor((finite.length - 1) * 0.95);

        System.out.printf("    %s mean=%.5f sd=%.5f q05=%.5f q95=%.5f n=%d%n",
                name, mean, sd, finite[q05], finite[q95], finite.length);
    }
    private static void printNull(String name, double observed, double[] values) {
        double[] finite = Arrays.stream(values).filter(Double::isFinite).toArray();
        if (!Double.isFinite(observed) || finite.length == 0) {
            System.out.printf("    %s observed=NA nullFinite=%d pUpper=NA%n",
                    name, finite.length);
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
        double p = (1.0 + ge) / (finite.length + 1.0);
        double z = sd > 1e-12 ? (observed - mean) / sd : Double.NaN;

        System.out.printf("    %s observed=%.5f nullMean=%.5f nullSD=%.5f "
                        + "delta=%.5f z=%s pUpper=%.5f n=%d%n",
                name, observed, mean, sd, observed - mean,
                Double.isFinite(z) ? String.format(Locale.ROOT, "%.3f", z) : "NA",
                p, finite.length);
    }

    private static double[][] axesByScore(List<Anchor> anchors,
                                          String strategy,
                                          SplittableRandom random) {
        double[][] out = new double[anchors.size()][2];

        for (int i = 0; i < anchors.size(); i++) {
            Anchor anchor = anchors.get(i);
            int[] valid = anchor.validCandidates;
            Candidate selected;

            switch (strategy) {
                case "BEST" -> selected = anchor.candidates[
                        Arrays.stream(anchor.candidates)
                                .mapToDouble(Candidate::score)
                                .boxed()
                                .toList()
                                .indexOf(Arrays.stream(anchor.candidates)
                                        .mapToDouble(Candidate::score)
                                        .max().orElseThrow())];
                case "LOWEST_VALID" -> {
                    selected = anchor.candidates[valid[0]];
                    for (int index : valid)
                        if (anchor.candidates[index].score < selected.score)
                            selected = anchor.candidates[index];
                }
                case "MEDIAN_VALID" -> {
                    double[] scores = Arrays.stream(valid)
                            .mapToDouble(index -> anchor.candidates[index].score)
                            .sorted().toArray();
                    double target = scores.length % 2 == 1
                            ? scores[scores.length / 2]
                            : (scores[scores.length / 2 - 1]
                            + scores[scores.length / 2]) * 0.5;

                    selected = anchor.candidates[valid[0]];
                    double difference = Math.abs(selected.score - target);
                    for (int index : valid) {
                        Candidate candidate = anchor.candidates[index];
                        double d = Math.abs(candidate.score - target);
                        if (d < difference) {
                            selected = candidate;
                            difference = d;
                        }
                    }
                }
                case "RANDOM_VALID" -> {
                    selected = anchor.candidates[valid[random.nextInt(valid.length)]];
                }
                case "WEIGHTED_VALID" -> {
                    double total = 0;
                    for (int index : valid)
                        total += anchor.candidates[index].score;

                    double roll = random.nextDouble(total);
                    selected = anchor.candidates[valid[valid.length - 1]];
                    for (int index : valid) {
                        Candidate candidate = anchor.candidates[index];
                        roll -= candidate.score;
                        if (roll < 0) {
                            selected = candidate;
                            break;
                        }
                    }
                }
                default -> throw new IllegalArgumentException(
                        "Unknown candidate strategy: " + strategy);
            }

            out[i][0] = selected.tx;
            out[i][1] = selected.tz;
        }

        return out;
    }
    private static double[][] ensemble(List<Anchor> anchors,
                                       DistancePairSet[] pairSets,
                                       double[][] axes) {
        double[][] sum = new double[EDGES.length - 1][2];
        int[][] count = new int[EDGES.length - 1][2];

        for (DistancePairSet pairSet : pairSets) {
            double[][] values = distanceOrientation(anchors, pairSet, axes);
            for (int b = 0; b < values.length; b++) {
                for (int m = 0; m < 2; m++) {
                    if (Double.isFinite(values[b][m])) {
                        sum[b][m] += values[b][m];
                        count[b][m]++;
                    }
                }
            }
        }

        for (int b = 0; b < sum.length; b++)
            for (int m = 0; m < 2; m++)
                sum[b][m] = count[b][m] == 0
                        ? Double.NaN : sum[b][m] / count[b][m];

        return sum;
    }

    private static double[][] distanceOrientation(List<Anchor> anchors,
                                                   DistancePairSet pairs,
                                                   double[][] axes) {
        double[][] out = new double[pairs.pairs.length][2];

        for (int b = 0; b < pairs.pairs.length; b++) {
            double coherence = 0, alignment = 0;
            int count = 0;

            for (PairIndex pair : pairs.pairs[b]) {
                Anchor a = anchors.get(pair.a);
                Anchor c = anchors.get(pair.b);

                double ax = axes[pair.a][0], az = axes[pair.a][1];
                double bx = axes[pair.b][0], bz = axes[pair.b][1];

                double dot = ax * bx + az * bz;
                coherence += dot * dot;

                double dx = c.x - a.x, dz = c.z - a.z;
                double length = Math.hypot(dx, dz);
                if (length > 0) {
                    alignment += 0.5 * (
                            Math.abs((ax * dx + az * dz) / length)
                            + Math.abs((bx * dx + bz * dz) / length));
                }
                count++;
            }

            out[b][0] = count == 0 ? Double.NaN : coherence / count;
            out[b][1] = count == 0 ? Double.NaN : alignment / count;
        }
        return out;
    }

    private static double[][] axesBest(List<Anchor> anchors) {
        double[][] out = new double[anchors.size()][2];
        for (int i = 0; i < anchors.size(); i++) {
            out[i][0] = anchors.get(i).tx;
            out[i][1] = anchors.get(i).tz;
        }
        return out;
    }

    private static double[][] axesGeometry(List<Anchor> anchors, boolean tangent) {
        double[][] out = new double[anchors.size()][2];

        for (int i = 0; i < anchors.size(); i++) {
            Anchor a = anchors.get(i);
            double x = a.x - (a.cellX + 0.5) * a.cellSize;
            double z = a.z - (a.cellZ + 0.5) * a.cellSize;
            double length = Math.hypot(x, z);

            if (length <= 1e-12) {
                x = 1;
                z = 0;
            } else {
                x /= length;
                z /= length;
            }

            if (tangent) {
                double oldX = x;
                x = -z;
                z = oldX;
            }

            canonicalize(out[i] = new double[]{x, z});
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

                Type type = mode < 0.80 ? Type.TRENCH : Type.RIDGE;
                Candidate[] candidates = new Candidate[CANDIDATES];
                int bestIndex = 0;
                double bestScore = Double.NEGATIVE_INFINITY;
                List<Integer> valid = new ArrayList<>();

                for (int c = 0; c < CANDIDATES; c++) {
                    long ch = hash(shapeHash ^ CANDIDATE_SALT,
                            cx + c, cz - c);

                    double x = (cx + 0.08 + unit(ch) * 0.84) * cellSize;
                    double z = (cz + 0.08 + unit(
                            ch ^ 0x9E3779B97F4A7C15L) * 0.84) * cellSize;

                    TectonicPlateGenerator.Sample s = tect.sample(
                            (int) Math.round(x), (int) Math.round(z));

                    double score = type == Type.TRENCH
                            ? s.trenchFactor() : s.ridgeFactor();

                    double tx = -s.boundaryNormalZ();
                    double tz = s.boundaryNormalX();
                    double norm = Math.hypot(tx, tz);

                    if (norm > 1e-12) {
                        tx /= norm;
                        tz /= norm;
                    } else {
                        tx = 1;
                        tz = 0;
                    }

                    double[] axis = {tx, tz};
                    canonicalize(axis);
                    candidates[c] = new Candidate(x, z, score, axis[0], axis[1]);

                    if (score >= 0.025) valid.add(c);
                    if (score > bestScore) {
                        bestScore = score;
                        bestIndex = c;
                    }
                }

                if (bestScore < 0.025 || valid.isEmpty()) continue;

                Candidate best = candidates[bestIndex];
                int[] validIndices = valid.stream().mapToInt(Integer::intValue).toArray();

                out.add(new Anchor(out.size(), cx, cz, best.x, best.z,
                        best.tx, best.tz, type, cellSize, candidates, validIndices));
            }
        }
        return out;
    }

    private static DistancePairSet buildDistancePairSet(List<Anchor> anchors,
                                                        long seed) {
        @SuppressWarnings("unchecked")
        List<PairIndex>[][] strata =
                new List[EDGES.length - 1][DIRECTION_SECTORS];

        for (int b = 0; b < strata.length; b++)
            for (int s = 0; s < DIRECTION_SECTORS; s++)
                strata[b][s] = new ArrayList<>();

        SplittableRandom random = new SplittableRandom(
                seed ^ 0xD1B54A32D192ED03L);

        for (int i = 0; i < anchors.size(); i++) {
            for (int j = i + 1; j < anchors.size(); j++) {
                Anchor a = anchors.get(i), b = anchors.get(j);
                double dx = b.x - a.x, dz = b.z - a.z;
                double km = Math.hypot(dx, dz) / 1000.0;

                int bin = -1;
                for (int k = 0; k < EDGES.length - 1; k++) {
                    if (km >= EDGES[k] && km < EDGES[k + 1]) {
                        bin = k;
                        break;
                    }
                }
                if (bin < 0) continue;

                double bearing = Math.atan2(dz, dx);
                if (bearing < 0) bearing += Math.PI;
                if (bearing >= Math.PI) bearing -= Math.PI;

                int sector = Math.min(DIRECTION_SECTORS - 1,
                        (int) (bearing / Math.PI * DIRECTION_SECTORS));
                strata[bin][sector].add(new PairIndex(i, j));
            }
        }

        @SuppressWarnings("unchecked")
        List<PairIndex>[] compact = new List[strata.length];
        int[] counts = new int[strata.length];
        int[] candidateCounts = new int[strata.length];

        for (int bin = 0; bin < strata.length; bin++) {
            int total = 0;
            for (int s = 0; s < DIRECTION_SECTORS; s++)
                total += strata[bin][s].size();

            candidateCounts[bin] = total;
            if (total == 0) {
                compact[bin] = List.of();
                continue;
            }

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
            for (int i = order.size() - 1; i > 0; i--)
                Collections.swap(order, i, random.nextInt(i + 1));
            order.sort((a, b) -> Double.compare(remainder[b], remainder[a]));

            while (assigned < target) {
                boolean progressed = false;
                for (int s : order) {
                    if (quota[s] < strata[bin][s].size()) {
                        quota[s]++;
                        assigned++;
                        progressed = true;
                        if (assigned == target) break;
                    }
                }
                if (!progressed) break;
            }

            List<PairIndex> selected = new ArrayList<>(target);
            for (int s = 0; s < DIRECTION_SECTORS; s++) {
                List<PairIndex> candidates = strata[bin][s];
                for (int i = candidates.size() - 1; i > 0; i--)
                    Collections.swap(candidates, i, random.nextInt(i + 1));
                selected.addAll(candidates.subList(0, quota[s]));
            }

            for (int i = selected.size() - 1; i > 0; i--)
                Collections.swap(selected, i, random.nextInt(i + 1));

            compact[bin] = List.copyOf(selected);
            counts[bin] = selected.size();
        }

        return new DistancePairSet(compact, counts, candidateCounts);
    }

    private static double[] column(double[][][] values, int bin, int metric) {
        double[] out = new double[values.length];
        for (int i = 0; i < values.length; i++)
            out[i] = values[i][bin][metric];
        return out;
    }

    private static void canonicalize(double[] axis) {
        if (axis[0] < 0 || (axis[0] == 0 && axis[1] < 0)) {
            axis[0] = -axis[0];
            axis[1] = -axis[1];
        }
    }

    private static long hash(long base, long x, long z) {
        return mix64(base
                ^ (x * 0x9E3779B97F4A7C15L)
                ^ (z * 0xC2B2AE3D27D4EB4FL));
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    private static double unit(long value) {
        return (value >>> 11) * 0x1.0p-53;
    }

    private enum Type { TRENCH, RIDGE }

    private record Layout(double[][] positions, double[][] axes) {}

    private record Candidate(double x, double z, double score,
                             double tx, double tz) {}

    private record Anchor(int id, long cellX, long cellZ,
                          double x, double z, double tx, double tz,
                          Type type, double cellSize,
                          Candidate[] candidates, int[] validCandidates) {}

    private record PairIndex(int a, int b) {}

    private record DistancePairSet(List<PairIndex>[] pairs,
                                   int[] counts, int[] candidateCounts) {}
}
