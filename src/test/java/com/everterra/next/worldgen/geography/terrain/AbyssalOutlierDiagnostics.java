package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.OceanBasinGenerator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class AbyssalOutlierDiagnostics {

    private static final int GRID = 481;
    private static final int HALF = GRID / 2;
    private static final int STEP = 50_000;
    private static final double[] LIMITS = {-0.35, -0.50, -0.65, -0.80};

    private AbyssalOutlierDiagnostics() {}

    public static void main(String[] args) {
        long[] seeds = {123456789L, 987654321L, 20261112L};

        System.out.println("========== ABYSSAL OUTLIER DIAGNOSTICS ==========");

        for (long seed : seeds) {
            analyze(seed);
        }

        System.out.println("\nABYSSAL OUTLIER DIAGNOSTICS: COMPLETE");
    }

    private static void analyze(long seed) {
        GeographyConfig config = GeographyConfig.defaults();
        GeographyEngine engine = new GeographyEngine(seed);
        OceanBasinGenerator ocean =
                new OceanBasinGenerator(engine.seeds().oceanSeed(), config);

        double[][] depth = new double[GRID][GRID];
        double[][] continentalness = new double[GRID][GRID];
        double[][] abyssal = new double[GRID][GRID];
        double[][] ridge = new double[GRID][GRID];
        double[][] trench = new double[GRID][GRID];

        boolean[][] valid = new boolean[GRID][GRID];

        int invalid = 0;

        for (int z = 0; z < GRID; z++) {
            for (int x = 0; x < GRID; x++) {
                int bx = (x - HALF) * STEP;
                int bz = (z - HALF) * STEP;

                var terrain = engine.sampleTerrain(bx, bz);
                var structure = ocean.sample(bx, bz);

                double d = -terrain.elevationMeters();
                double c = terrain.continentalness();
                double a = structure.abyssalPlainFactor();
                double r = structure.ridgeFactor();
                double t = structure.trenchFactor();

                if (!Double.isFinite(d) || !Double.isFinite(c)
                        || !Double.isFinite(a) || !Double.isFinite(r)
                        || !Double.isFinite(t)) {
                    invalid++;
                    continue;
                }

                depth[z][x] = d;
                continentalness[z][x] = c;
                abyssal[z][x] = a;
                ridge[z][x] = r;
                trench[z][x] = t;
                valid[z][x] = true;
            }
        }

        Stats[] stats = new Stats[LIMITS.length];
        for (int i = 0; i < stats.length; i++) stats[i] = new Stats();

        List<Outlier> outliers = new ArrayList<>();

        for (int z = 1; z < GRID - 1; z++) {
            for (int x = 1; x < GRID - 1; x++) {
                boolean strictAbyssal = true;
                double minDepth = Double.POSITIVE_INFINITY;
                double maxDepth = Double.NEGATIVE_INFINITY;
                double minCont = Double.POSITIVE_INFINITY;
                double maxCont = Double.NEGATIVE_INFINITY;

                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx;
                        int nz = z + dz;

                        if (!valid[nz][nx]
                                || continentalness[nz][nx] > -0.35
                                || abyssal[nz][nx] < 0.75
                                || ridge[nz][nx] >= 0.10
                                || trench[nz][nx] >= 0.10) {
                            strictAbyssal = false;
                            break;
                        }

                        minDepth = Math.min(minDepth, depth[nz][nx]);
                        maxDepth = Math.max(maxDepth, depth[nz][nx]);
                        minCont = Math.min(minCont, continentalness[nz][nx]);
                        maxCont = Math.max(maxCont, continentalness[nz][nx]);
                    }

                    if (!strictAbyssal) break;
                }

                if (!strictAbyssal) continue;

                double relief = maxDepth - minDepth;

                for (int i = 0; i < LIMITS.length; i++) {
                    if (maxCont <= LIMITS[i]) {
                        stats[i].add(relief);
                    }
                }

                outliers.add(new Outlier(
                        (x - HALF) * STEP / 1000,
                        (z - HALF) * STEP / 1000,
                        relief,
                        minDepth,
                        maxDepth,
                        minCont,
                        maxCont,
                        continentalness[z][x]
                ));
            }
        }

        System.out.println("\n----- SEED " + seed + " -----");

        for (int i = 0; i < LIMITS.length; i++) {
            System.out.printf("%nAll 9 cells continentalness <= %.2f%n", LIMITS[i]);
            stats[i].print();
        }

        outliers.sort(Comparator.comparingDouble(Outlier::relief).reversed());

        System.out.println("\n----- TOP 12 STRICT ABYSSAL OUTLIERS -----");
        System.out.println("Center X/Z are in km relative to map center.");
        System.out.println("X km | Z km | Relief m | Min depth | Max depth | Min C | Max C | Center C");

        for (int i = 0; i < Math.min(12, outliers.size()); i++) {
            Outlier o = outliers.get(i);

            System.out.printf(
                    "%5d | %5d | %8.2f | %9.2f | %9.2f | %6.3f | %6.3f | %8.3f%n",
                    o.xKm, o.zKm, o.relief,
                    o.minDepth, o.maxDepth,
                    o.minCont, o.maxCont, o.centerCont
            );
        }

        System.out.println("Strict abyssal windows: " + outliers.size());
        System.out.println("Invalid samples: " + invalid);
    }

    private record Outlier(
            int xKm, int zKm, double relief,
            double minDepth, double maxDepth,
            double minCont, double maxCont, double centerCont
    ) {}

    private static final class Stats {
        final List<Double> values = new ArrayList<>();

        void add(double value) {
            values.add(value);
        }

        void print() {
            if (values.isEmpty()) {
                System.out.println("Samples: 0");
                return;
            }

            values.sort(Double::compare);

            System.out.println("Samples: " + values.size());
            System.out.printf("Mean: %.2f m%n",
                    values.stream().mapToDouble(Double::doubleValue).average().orElse(0));
            System.out.printf("Median: %.2f m%n", percentile(50));
            System.out.printf("P90: %.2f m%n", percentile(90));
            System.out.printf("P95: %.2f m%n", percentile(95));
            System.out.printf("Maximum: %.2f m%n", values.get(values.size() - 1));
            System.out.printf("<= 25 m: %.2f%%%n", ratio(25));
            System.out.printf("<= 50 m: %.2f%%%n", ratio(50));
            System.out.printf("<= 100 m: %.2f%%%n", ratio(100));
        }

        double percentile(double p) {
            double index = p / 100.0 * (values.size() - 1);
            int low = (int) index;
            int high = Math.min(low + 1, values.size() - 1);
            double fraction = index - low;
            return values.get(low) * (1 - fraction) + values.get(high) * fraction;
        }

        double ratio(double limit) {
            long count = values.stream().filter(v -> v <= limit).count();
            return 100.0 * count / values.size();
        }
    }
}