package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.OceanBasinGenerator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class AbyssalFlatnessDiagnostics {

    private static final int GRID = 481;
    private static final int HALF = GRID / 2;
    private static final int STEP = 50_000;

    private AbyssalFlatnessDiagnostics() {}

    public static void main(String[] args) {
        long[] seeds = {123456789L, 987654321L, 20261112L};

        System.out.println("========== ABYSSAL FLATNESS DIAGNOSTICS ==========");
        System.out.println("Grid: " + GRID + " x " + GRID);
        System.out.println("Spacing: " + STEP / 1000 + " km");
        System.out.println("Window: 3 x 3 cells (100 km)");

        for (long seed : seeds) {
            analyze(seed);
        }

        System.out.println("\nABYSSAL FLATNESS DIAGNOSTICS: COMPLETE");
    }

    private static void analyze(long seed) {
        GeographyConfig config = GeographyConfig.defaults();
        GeographyEngine engine = new GeographyEngine(seed);
        OceanBasinGenerator ocean =
                new OceanBasinGenerator(engine.seeds().oceanSeed(), config);

        double[][] depth = new double[GRID][GRID];
        double[][] abyssal = new double[GRID][GRID];
        double[][] ridge = new double[GRID][GRID];
        double[][] trench = new double[GRID][GRID];
        boolean[][] deep = new boolean[GRID][GRID];

        int invalid = 0;

        for (int z = 0; z < GRID; z++) {
            for (int x = 0; x < GRID; x++) {
                int bx = (x - HALF) * STEP;
                int bz = (z - HALF) * STEP;

                var terrain = engine.sampleTerrain(bx, bz);
                var structure = ocean.sample(bx, bz);

                double d = -terrain.elevationMeters();

                if (!Double.isFinite(d)
                        || !Double.isFinite(structure.abyssalPlainFactor())
                        || !Double.isFinite(structure.ridgeFactor())
                        || !Double.isFinite(structure.trenchFactor())) {
                    invalid++;
                    continue;
                }

                depth[z][x] = d;
                abyssal[z][x] = structure.abyssalPlainFactor();
                ridge[z][x] = structure.ridgeFactor();
                trench[z][x] = structure.trenchFactor();
                deep[z][x] = terrain.continentalness() <= -0.35;
            }
        }

        Stats abyssalStats = new Stats();
        Stats deepOceanStats = new Stats();
        Stats transitionStats = new Stats();

        int abyssalCenters = 0;
        int deepCenters = 0;
        int transitionCenters = 0;

        for (int z = 1; z < GRID - 1; z++) {
            for (int x = 1; x < GRID - 1; x++) {
                if (!deep[z][x]) continue;

                double min = Double.POSITIVE_INFINITY;
                double max = Double.NEGATIVE_INFINITY;

                boolean allDeep = true;
                boolean allAbyssal = true;
                boolean allNormal = true;

                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx;
                        int nz = z + dz;

                        if (!deep[nz][nx]) {
                            allDeep = false;
                            continue;
                        }

                        min = Math.min(min, depth[nz][nx]);
                        max = Math.max(max, depth[nz][nx]);

                        if (abyssal[nz][nx] < 0.75
                                || ridge[nz][nx] >= 0.10
                                || trench[nz][nx] >= 0.10) {
                            allAbyssal = false;
                        }

                        if (ridge[nz][nx] >= 0.10
                                || trench[nz][nx] >= 0.10) {
                            allNormal = false;
                        }
                    }
                }

                if (!allDeep || !Double.isFinite(min) || !Double.isFinite(max)) {
                    continue;
                }

                double relief = max - min;
                deepOceanStats.add(relief);
                deepCenters++;

                if (allAbyssal) {
                    abyssalStats.add(relief);
                    abyssalCenters++;
                } else if (allNormal) {
                    transitionStats.add(relief);
                    transitionCenters++;
                }
            }
        }

        System.out.println("\n----- SEED " + seed + " -----");
        print("Strict abyssal interior", abyssalStats, abyssalCenters);
        print("Non-tectonic deep ocean", transitionStats, transitionCenters);
        print("All deep-ocean interior", deepOceanStats, deepCenters);

        System.out.println("Invalid samples: " + invalid);
        System.out.println("Validation: "
                + (invalid == 0 && abyssalCenters > 0 ? "PASS" : "CHECK"));
    }

    private static void print(String label, Stats stats, int centers) {
        System.out.println("\n" + label);
        System.out.println("Samples: " + centers);

        if (stats.values.isEmpty()) {
            System.out.println("Insufficient samples.");
            return;
        }

        System.out.printf("Mean local relief: %.2f m%n", stats.mean());
        System.out.printf("Median: %.2f m%n", stats.percentile(50));
        System.out.printf("P90: %.2f m%n", stats.percentile(90));
        System.out.printf("P95: %.2f m%n", stats.percentile(95));
        System.out.printf("Maximum: %.2f m%n", stats.max);

        System.out.printf("Relief <= 25 m: %.2f%%%n", stats.ratioAtMost(25));
        System.out.printf("Relief <= 50 m: %.2f%%%n", stats.ratioAtMost(50));
        System.out.printf("Relief <= 100 m: %.2f%%%n", stats.ratioAtMost(100));
    }

    private static final class Stats {
        final List<Double> values = new ArrayList<>();
        double sum;
        double max = Double.NEGATIVE_INFINITY;

        void add(double value) {
            values.add(value);
            sum += value;
            max = Math.max(max, value);
        }

        double mean() {
            return values.isEmpty() ? 0 : sum / values.size();
        }

        double percentile(double percentile) {
            if (values.isEmpty()) return 0;

            List<Double> sorted = new ArrayList<>(values);
            Collections.sort(sorted);

            double index = percentile / 100.0 * (sorted.size() - 1);
            int lower = (int) Math.floor(index);
            int upper = (int) Math.ceil(index);

            if (lower == upper) return sorted.get(lower);

            double fraction = index - lower;
            return sorted.get(lower)
                    + (sorted.get(upper) - sorted.get(lower)) * fraction;
        }

        double ratioAtMost(double limit) {
            if (values.isEmpty()) return 0;

            long count = values.stream().filter(v -> v <= limit).count();
            return 100.0 * count / values.size();
        }
    }
}