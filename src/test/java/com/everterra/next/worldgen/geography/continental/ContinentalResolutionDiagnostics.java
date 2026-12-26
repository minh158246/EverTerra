package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyEngine;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.BufferedWriter;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class ContinentalResolutionDiagnostics {

    private static final int BASE_WIDTH = 4801;
    private static final int BASE_HEIGHT = 2401;
    private static final int BASE_STEP = 25_000;

    private static final long SEED = 123456789L;
    private static final int CENTER_X = 0;
    private static final int CENTER_Z = 0;

    private static final int[] FACTORS = {1, 2, 4};

    private static final String OUTPUT_DIRECTORY =
            "continental-resolution-diagnostics";

    private ContinentalResolutionDiagnostics() {
    }

    public static void main(String[] args) throws Exception {

        Locale.setDefault(Locale.US);

        long seed = args.length > 0
                ? Long.parseLong(args[0])
                : SEED;

        int centerX = args.length > 1
                ? Integer.parseInt(args[1])
                : CENTER_X;

        int centerZ = args.length > 2
                ? Integer.parseInt(args[2])
                : CENTER_Z;

        File directory = new File(OUTPUT_DIRECTORY);

        if (!directory.exists() && !directory.mkdirs()) {
            throw new IllegalStateException(
                    "Cannot create output directory"
            );
        }

        System.out.println("=== CONTINENTAL RESOLUTION DIAGNOSTICS ===");
        System.out.println("Seed: " + seed);
        System.out.println("Center: " + centerX + ", " + centerZ);
        System.out.println("Base grid: "
                + BASE_WIDTH + " x " + BASE_HEIGHT);
        System.out.println("Base resolution: 25 km");
        System.out.println();

        GeographyEngine engine = new GeographyEngine(seed);

        boolean[][] baseLand =
                new boolean[BASE_HEIGHT][BASE_WIDTH];

        long landCells = 0;

        long start = System.nanoTime();

        for (int row = 0; row < BASE_HEIGHT; row++) {

            int z = centerZ
                    + (row - BASE_HEIGHT / 2) * BASE_STEP;

            for (int column = 0; column < BASE_WIDTH; column++) {

                int x = centerX
                        + (column - BASE_WIDTH / 2) * BASE_STEP;

                boolean land =
                        engine.sampleContinentalness(x, z) > 0.0;

                baseLand[row][column] = land;

                if (land) {
                    landCells++;
                }
            }

            if ((row + 1) % 200 == 0) {
                System.out.printf(
                        "Sampling: %d / %d rows%n",
                        row + 1,
                        BASE_HEIGHT
                );
            }
        }

        System.out.printf(
                "Sampling complete: %.1f seconds%n",
                (System.nanoTime() - start) / 1.0E9
        );

        File csvFile = new File(
                directory,
                "resolution-topology.csv"
        );

        try (BufferedWriter csv = Files.newBufferedWriter(
                csvFile.toPath(),
                StandardCharsets.UTF_8
        )) {

            csv.write(
                    "resolution_km,connectivity,land_percent,"
                    + "components,complete_components,"
                    + "clipped_components,isolated_cells,"
                    + "complete_p50_km2,complete_p90_km2,"
                    + "complete_p99_km2,largest_km2,"
                    + "second_largest_km2,largest_share_percent"
            );

            csv.newLine();

            for (int factor : FACTORS) {

                int width = (BASE_WIDTH - 1) / factor + 1;
                int height = (BASE_HEIGHT - 1) / factor + 1;
                int step = BASE_STEP * factor;

                boolean[][] land = factor == 1
                        ? baseLand
                        : downsample(baseLand, width, height, factor);

                String resolution = step / 1000 + "km";

                File imageFile = new File(
                        directory,
                        "continental-" + resolution + ".png"
                );

                writeImage(land, imageFile);

                double coverage = countLand(land)
                        * 100.0 / (width * (double) height);

                System.out.println();
                System.out.println("----------------------------------------");
                System.out.println("Resolution: " + resolution);
                System.out.println("Grid: " + width + " x " + height);
                System.out.printf(
                        "Land coverage: %.2f%%%n",
                        coverage
                );
                System.out.println("Map: " + imageFile.getAbsolutePath());

                analyzeConnectivity(
                        land,
                        step,
                        4,
                        coverage,
                        csv
                );

                analyzeConnectivity(
                        land,
                        step,
                        8,
                        coverage,
                        csv
                );

                if (factor != 4) {
                    land = null;
                }
            }
        }

        System.out.println();
        System.out.println("=== DIAGNOSTICS COMPLETE ===");
        System.out.println("Output: " + directory.getAbsolutePath());
        System.out.println("CSV: " + csvFile.getAbsolutePath());
    }

    private static boolean[][] downsample(
            boolean[][] source,
            int width,
            int height,
            int factor
    ) {

        boolean[][] result = new boolean[height][width];

        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                result[row][column] =
                        source[row * factor][column * factor];
            }
        }

        return result;
    }

    private static long countLand(boolean[][] land) {

        long count = 0;

        for (boolean[] row : land) {
            for (boolean cell : row) {
                if (cell) {
                    count++;
                }
            }
        }

        return count;
    }

    private static void writeImage(
            boolean[][] land,
            File output
    ) throws Exception {

        int height = land.length;
        int width = land[0].length;

        BufferedImage image = new BufferedImage(
                width,
                height,
                BufferedImage.TYPE_BYTE_GRAY
        );

        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {

                int value = land[row][column] ? 235 : 35;

                image.getRaster().setSample(
                        column,
                        row,
                        0,
                        value
                );
            }
        }

        ImageIO.write(image, "png", output);
    }

    private static void analyzeConnectivity(
            boolean[][] land,
            int step,
            int connectivity,
            double coverage,
            BufferedWriter csv
    ) throws Exception {

        int height = land.length;
        int width = land[0].length;
        int totalCells = width * height;

        boolean[][] visited = new boolean[height][width];

        int[] queue = new int[totalCells];
        long[] completeSizes = new long[totalCells];

        int components = 0;
        int completeComponents = 0;
        int clippedComponents = 0;

        long isolatedCells = 0;
        long totalLandCells = 0;

        for (boolean[] row : land) {
            for (boolean cell : row) {
                if (cell) {
                    totalLandCells++;
                }
            }
        }

        for (int row = 0; row < height; row++) {

            for (int column = 0; column < width; column++) {

                if (!land[row][column] || visited[row][column]) {
                    continue;
                }

                int head = 0;
                int tail = 0;

                queue[tail++] = row * width + column;
                visited[row][column] = true;

                long size = 0;
                boolean touchesBoundary = false;

                while (head < tail) {

                    int current = queue[head++];

                    int currentRow = current / width;
                    int currentColumn = current % width;

                    size++;

                    if (currentRow == 0
                            || currentRow == height - 1
                            || currentColumn == 0
                            || currentColumn == width - 1) {
                        touchesBoundary = true;
                    }

                    for (int dz = -1; dz <= 1; dz++) {
                        for (int dx = -1; dx <= 1; dx++) {

                            if (dx == 0 && dz == 0) {
                                continue;
                            }

                            if (connectivity == 4
                                    && Math.abs(dx) + Math.abs(dz) != 1) {
                                continue;
                            }

                            int nextRow = currentRow + dz;
                            int nextColumn = currentColumn + dx;

                            if (nextRow < 0 || nextRow >= height
                                    || nextColumn < 0
                                    || nextColumn >= width) {
                                continue;
                            }

                            if (!land[nextRow][nextColumn]
                                    || visited[nextRow][nextColumn]) {
                                continue;
                            }

                            visited[nextRow][nextColumn] = true;
                            queue[tail++] =
                                    nextRow * width + nextColumn;
                        }
                    }
                }

                components++;

                if (touchesBoundary) {
                    clippedComponents++;
                } else {
                    completeSizes[completeComponents++] = size;

                    if (size <= 5) {
                        isolatedCells += size;
                    }
                }
            }
        }

        Arrays.sort(completeSizes, 0, completeComponents);

        double cellAreaKm2 =
                (step / 1000.0) * (step / 1000.0);

        double p50 = percentile(
                completeSizes,
                completeComponents,
                0.50
        ) * cellAreaKm2;

        double p90 = percentile(
                completeSizes,
                completeComponents,
                0.90
        ) * cellAreaKm2;

        double p99 = percentile(
                completeSizes,
                completeComponents,
                0.99
        ) * cellAreaKm2;

        double largest = completeComponents > 0
                ? completeSizes[completeComponents - 1] * cellAreaKm2
                : 0.0;

        double secondLargest = completeComponents > 1
                ? completeSizes[completeComponents - 2] * cellAreaKm2
                : 0.0;

        double largestShare = totalLandCells > 0
                ? (largest / cellAreaKm2)
                    * 100.0 / totalLandCells
                : 0.0;

        System.out.println("Connectivity: " + connectivity);
        System.out.println("  Components: " + components);
        System.out.println("  Complete: " + completeComponents);
        System.out.println("  Boundary-clipped: " + clippedComponents);
        System.out.println("  Isolated complete cells: " + isolatedCells);

        System.out.printf("  Complete P50: %.0f km2%n", p50);
        System.out.printf("  Complete P90: %.0f km2%n", p90);
        System.out.printf("  Complete P99: %.0f km2%n", p99);
        System.out.printf("  Largest complete: %.0f km2%n", largest);
        System.out.printf("  Second largest: %.0f km2%n", secondLargest);
        System.out.printf("  Largest share of sampled land: %.2f%%%n",
                largestShare);

        csv.write(String.format(
                Locale.US,
                "%d,%d,%.5f,%d,%d,%d,%d,%.0f,%.0f,%.0f,%.0f,%.0f,%.5f",
                step / 1000,
                connectivity,
                coverage,
                components,
                completeComponents,
                clippedComponents,
                isolatedCells,
                p50,
                p90,
                p99,
                largest,
                secondLargest,
                largestShare
        ));

        csv.newLine();
    }

    private static double percentile(
            long[] sorted,
            int length,
            double percentile
    ) {

        if (length == 0) {
            return 0.0;
        }

        int index = (int) Math.ceil(percentile * length) - 1;
        index = Math.max(0, Math.min(length - 1, index));

        return sorted[index];
    }
}