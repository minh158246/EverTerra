package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyConfig;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Arrays;

public final class ContinentalWarpStrengthDiagnostics {

    private static final int WIDTH = 241;
    private static final int HEIGHT = 241;
    private static final int GRID_STEP = 150_000;
    private static final int DIFFERENCE_STEP = 1_000;

    private static final double[] STRENGTHS = {
            1.0, 0.9, 0.8, 0.7, 0.6,
            0.5, 0.4, 0.3, 0.2, 0.0
    };

    private static final long[] SEEDS = {
            123456789L,
            987654321L,
            20261112L,
            42L,
            777L
    };

    private static final class Stats {
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        double sum;
        int negative;
        int belowPointOne;
        final double[] values = new double[WIDTH * HEIGHT];
        int count;

        void add(double value) {
            values[count++] = value;
            min = Math.min(min, value);
            max = Math.max(max, value);
            sum += value;

            if (value <= 0.0) negative++;
            if (value < 0.1) belowPointOne++;
        }

        double percentile(double p) {
            double[] sorted = values.clone();
            Arrays.sort(sorted);

            double position = p * (sorted.length - 1);
            int lower = (int) Math.floor(position);
            int upper = (int) Math.ceil(position);

            if (lower == upper) return sorted[lower];

            double fraction = position - lower;

            return sorted[lower] * (1.0 - fraction)
                    + sorted[upper] * fraction;
        }

        double mean() {
            return sum / count;
        }

        double negativePercent() {
            return 100.0 * negative / count;
        }

        double belowPointOnePercent() {
            return 100.0 * belowPointOne / count;
        }
    }

    public static void main(String[] args) throws IOException {

        File directory = new File("continental-warp-strength-diagnostics");

        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("Cannot create output directory");
        }

        File csv = new File(directory, "warp-strength-results.csv");

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(csv))) {

            writer.write(
                    "seed,strength,min,p01,median,p95,max,mean,"
                    + "negativePercent,belowPointOnePercent"
            );
            writer.newLine();

            for (long seed : SEEDS) {

                ContinentalGenerator generator =
                        new ContinentalGenerator(
                                seed,
                                GeographyConfig.defaults()
                        );

                Stats[] results = new Stats[STRENGTHS.length];

                for (int i = 0; i < results.length; i++) {
                    results[i] = new Stats();
                }

                for (int gz = 0; gz < HEIGHT; gz++) {

                    int z = (gz - HEIGHT / 2) * GRID_STEP;

                    for (int gx = 0; gx < WIDTH; gx++) {

                        int x = (gx - WIDTH / 2) * GRID_STEP;
                        int h = DIFFERENCE_STEP;

                        var xp = generator.sampleDiagnostics(x + h, z);
                        var xm = generator.sampleDiagnostics(x - h, z);
                        var zp = generator.sampleDiagnostics(x, z + h);
                        var zm = generator.sampleDiagnostics(x, z - h);

                        double dWxDx =
                                (xp.warpXBlocks() - xm.warpXBlocks()) / (2.0 * h);

                        double dWzDx =
                                (xp.warpZBlocks() - xm.warpZBlocks()) / (2.0 * h);

                        double dWxDz =
                                (zp.warpXBlocks() - zm.warpXBlocks()) / (2.0 * h);

                        double dWzDz =
                                (zp.warpZBlocks() - zm.warpZBlocks()) / (2.0 * h);

                        for (int i = 0; i < STRENGTHS.length; i++) {

                            double a = STRENGTHS[i];

                            double determinant =
                                    (1.0 + a * dWxDx)
                                    * (1.0 + a * dWzDz)
                                    - (a * dWxDz) * (a * dWzDx);

                            results[i].add(determinant);
                        }
                    }
                }

                for (int i = 0; i < STRENGTHS.length; i++) {

                    Stats s = results[i];
                    double a = STRENGTHS[i];

                    writer.write(
                            seed + ","
                            + a + ","
                            + s.min + ","
                            + s.percentile(0.01) + ","
                            + s.percentile(0.50) + ","
                            + s.percentile(0.95) + ","
                            + s.max + ","
                            + s.mean() + ","
                            + s.negativePercent() + ","
                            + s.belowPointOnePercent()
                    );

                    writer.newLine();

                    System.out.println(
                            "Seed=" + seed
                            + " | strength=" + a
                            + " | min=" + s.min
                            + " | p01=" + s.percentile(0.01)
                            + " | median=" + s.percentile(0.50)
                            + " | negative=" + s.negativePercent() + "%"
                            + " | below0.1=" + s.belowPointOnePercent() + "%"
                    );
                }

                writer.flush();
            }
        }

        System.out.println("WARP STRENGTH DIAGNOSTICS COMPLETE");
        System.out.println("CSV: " + csv.getAbsolutePath());
    }
}