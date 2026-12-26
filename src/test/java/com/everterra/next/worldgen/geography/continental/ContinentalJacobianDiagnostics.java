package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyConfig;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.Arrays;

public final class ContinentalJacobianDiagnostics {

    private static final int WIDTH = 241;
    private static final int HEIGHT = 241;
    private static final int GRID_STEP = 150_000;

    private static final int[] DIFFERENCE_STEPS = {
            60_000,
            30_000,
            10_000,
            1_000
    };

    private static final long[] SEEDS = {
            123456789L,
            987654321L,
            20261112L,
            42L,
            777L
    };

    private record Result(
            double min,
            double p01,
            double p05,
            double median,
            double p95,
            double max,
            double mean,
            double negativePercent,
            double belowPointOnePercent
    ) {
    }

    public static void main(String[] args) throws IOException {

        File directory = new File("continental-jacobian-diagnostics");

        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("Cannot create output directory");
        }

        File csv = new File(directory, "jacobian-results.csv");

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(csv))) {

            writer.write(
                    "seed,differenceStepBlocks,min,p01,p05,median,p95,max,"
                    + "mean,negativePercent,belowPointOnePercent"
            );
            writer.newLine();

            for (long seed : SEEDS) {

                ContinentalGenerator generator =
                        new ContinentalGenerator(
                                seed,
                                GeographyConfig.defaults()
                        );

                for (int h : DIFFERENCE_STEPS) {

                    double[] determinants =
                            new double[WIDTH * HEIGHT];

                    double sum = 0.0;
                    double min = Double.POSITIVE_INFINITY;
                    double max = Double.NEGATIVE_INFINITY;

                    int negative = 0;
                    int belowPointOne = 0;
                    int index = 0;

                    for (int gz = 0; gz < HEIGHT; gz++) {

                        int z = (gz - HEIGHT / 2) * GRID_STEP;

                        for (int gx = 0; gx < WIDTH; gx++) {

                            int x = (gx - WIDTH / 2) * GRID_STEP;

                            var xp = generator.sampleDiagnostics(x + h, z);
                            var xm = generator.sampleDiagnostics(x - h, z);

                            var zp = generator.sampleDiagnostics(x, z + h);
                            var zm = generator.sampleDiagnostics(x, z - h);

                            double dWxDx =
                                    (xp.warpXBlocks() - xm.warpXBlocks())
                                    / (2.0 * h);

                            double dWzDx =
                                    (xp.warpZBlocks() - xm.warpZBlocks())
                                    / (2.0 * h);

                            double dWxDz =
                                    (zp.warpXBlocks() - zm.warpXBlocks())
                                    / (2.0 * h);

                            double dWzDz =
                                    (zp.warpZBlocks() - zm.warpZBlocks())
                                    / (2.0 * h);

                            double determinant =
                                    (1.0 + dWxDx) * (1.0 + dWzDz)
                                    - dWxDz * dWzDx;

                            determinants[index++] = determinant;

                            sum += determinant;
                            min = Math.min(min, determinant);
                            max = Math.max(max, determinant);

                            if (determinant <= 0.0) {
                                negative++;
                            }

                            if (determinant < 0.1) {
                                belowPointOne++;
                            }
                        }
                    }

                    double[] sorted = determinants.clone();
                    Arrays.sort(sorted);

                    Result result = new Result(
                            min,
                            percentile(sorted, 0.01),
                            percentile(sorted, 0.05),
                            percentile(sorted, 0.50),
                            percentile(sorted, 0.95),
                            max,
                            sum / determinants.length,
                            100.0 * negative / determinants.length,
                            100.0 * belowPointOne / determinants.length
                    );

                    writer.write(
                            seed + ","
                            + h + ","
                            + result.min() + ","
                            + result.p01() + ","
                            + result.p05() + ","
                            + result.median() + ","
                            + result.p95() + ","
                            + result.max() + ","
                            + result.mean() + ","
                            + result.negativePercent() + ","
                            + result.belowPointOnePercent()
                    );

                    writer.newLine();
                    writer.flush();

                    System.out.println(
                            "Seed=" + seed
                            + " | h=" + (h / 1000.0) + " km"
                            + " | min=" + result.min()
                            + " | p01=" + result.p01()
                            + " | median=" + result.median()
                            + " | p95=" + result.p95()
                            + " | max=" + result.max()
                            + " | negative=" + result.negativePercent() + "%"
                            + " | below0.1=" + result.belowPointOnePercent() + "%"
                    );
                }
            }
        }

        System.out.println("JACOBIAN DIAGNOSTICS COMPLETE");
        System.out.println("CSV: " + csv.getAbsolutePath());
    }

    private static double percentile(double[] sorted, double percentile) {

        double position = percentile * (sorted.length - 1);

        int lower = (int) Math.floor(position);
        int upper = (int) Math.ceil(position);

        if (lower == upper) {
            return sorted[lower];
        }

        double fraction = position - lower;

        return sorted[lower] * (1.0 - fraction)
                + sorted[upper] * fraction;
    }
}