package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.GeographySeed;
import com.everterra.next.worldgen.geography.ocean.OceanBasinGenerator;

import java.util.Locale;

public final class OceanBathymetryDiagnostics {

    private static final int GRID_SIZE = 481;
    private static final int STEP = 50_000;

    private static final long[] SEEDS = {
            123456789L, 987654321L, 20261112L
    };

    private OceanBathymetryDiagnostics() {}

    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);

        System.out.println("========== OCEAN BATHYMETRY DIAGNOSTICS ==========");
        System.out.println("Grid: " + GRID_SIZE + " x " + GRID_SIZE);
        System.out.println("Spacing: " + STEP / 1000 + " km");

        for (long seed : SEEDS) {
            analyze(seed);
        }

        System.out.println();
        System.out.println("OCEAN BATHYMETRY DIAGNOSTICS: COMPLETE");
    }

    private static void analyze(long seed) {
        GeographyConfig config = GeographyConfig.defaults();

        GeographyEngine engine = new GeographyEngine(seed);
        GeographySeed seeds = engine.seeds();

        OceanBasinGenerator ocean = new OceanBasinGenerator(
                seeds.oceanSeed(), config
        );

        Stats allDeep = new Stats();
        Stats ridge = new Stats();
        Stats strongRidge = new Stats();
        Stats trench = new Stats();
        Stats strongTrench = new Stats();
        Stats normal = new Stats();
        Stats abyssal = new Stats();

        Correlation ridgeCorrelation = new Correlation();
        Correlation trenchCorrelation = new Correlation();

        long invalid = 0;

        for (int z = 0; z < GRID_SIZE; z++) {
            int blockZ = (z - GRID_SIZE / 2) * STEP;

            for (int x = 0; x < GRID_SIZE; x++) {
                int blockX = (x - GRID_SIZE / 2) * STEP;

                ContinentalTerrainSample terrain =
                        engine.sampleTerrain(blockX, blockZ);

                if (terrain.continentalness() > -0.35) {
                    continue;
                }

                double depth = -terrain.elevationMeters();

                if (!Double.isFinite(depth) || depth < 0.0) {
                    invalid++;
                    continue;
                }

                OceanBasinGenerator.Sample structure =
                        ocean.sample(blockX, blockZ);

                double r = structure.ridgeFactor();
                double t = structure.trenchFactor();
                double a = structure.abyssalPlainFactor();

                allDeep.add(depth);
                ridgeCorrelation.add(r, depth);
                trenchCorrelation.add(t, depth);

                if (r >= 0.25) ridge.add(depth);
                if (r >= 0.50) strongRidge.add(depth);

                if (t >= 0.25) trench.add(depth);
                if (t >= 0.50) strongTrench.add(depth);

                if (r < 0.10 && t < 0.10) {
                    normal.add(depth);

                    if (a >= 0.75) {
                        abyssal.add(depth);
                    }
                }
            }
        }

        System.out.println();
        System.out.println("----- SEED " + seed + " -----");

        print("All deep ocean", allDeep);
        print("Normal ocean", normal);
        print("Mid-ocean ridge >= 0.25", ridge);
        print("Strong ridge >= 0.50", strongRidge);
        print("Ocean trench >= 0.25", trench);
        print("Strong trench >= 0.50", strongTrench);
        print("Abyssal plain >= 0.75", abyssal);

        double baseline = normal.mean();

        System.out.println();
        System.out.printf(
                "Ridge vs normal: %.2f m (%+.2f m)%n",
                ridge.mean(), ridge.mean() - baseline
        );

        System.out.printf(
                "Trench vs normal: %.2f m (%+.2f m)%n",
                trench.mean(), trench.mean() - baseline
        );

        System.out.printf(
                "Abyssal vs normal: %.2f m (%+.2f m)%n",
                abyssal.mean(), abyssal.mean() - baseline
        );

        System.out.println();
        System.out.printf(
                "Depth correlation with ridge factor: %.5f%n",
                ridgeCorrelation.coefficient()
        );

        System.out.printf(
                "Depth correlation with trench factor: %.5f%n",
                trenchCorrelation.coefficient()
        );

        System.out.println("Invalid samples: " + invalid);

        if (allDeep.count == 0 || normal.count == 0) {
            throw new IllegalStateException(
                    "Insufficient deep-ocean baseline samples."
            );
        }
    }

    private static void print(String name, Stats stats) {
        System.out.printf(
                "%-28s count=%7d | mean=%9.2f m | range=%9.2f..%9.2f m%n",
                name,
                stats.count,
                stats.mean(),
                stats.min,
                stats.max
        );
    }

    private static final class Stats {
        long count;
        double sum;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;

        void add(double value) {
            count++;
            sum += value;
            min = Math.min(min, value);
            max = Math.max(max, value);
        }

        double mean() {
            return count == 0 ? 0.0 : sum / count;
        }
    }

    private static final class Correlation {
        long count;
        double sumX;
        double sumY;
        double sumXX;
        double sumYY;
        double sumXY;

        void add(double x, double y) {
            count++;
            sumX += x;
            sumY += y;
            sumXX += x * x;
            sumYY += y * y;
            sumXY += x * y;
        }

        double coefficient() {
            if (count < 2) return 0.0;

            double covariance =
                    count * sumXY - sumX * sumY;

            double varianceX =
                    count * sumXX - sumX * sumX;

            double varianceY =
                    count * sumYY - sumY * sumY;

            double denominator =
                    Math.sqrt(varianceX * varianceY);

            return denominator == 0.0
                    ? 0.0
                    : covariance / denominator;
        }
    }
}