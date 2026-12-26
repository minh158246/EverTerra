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

public final class ContinentalMorphologySurveyDiagnostics {

    private static final int WIDTH = 641;
    private static final int HEIGHT = 641;
    private static final int STEP = 25_000;

    private static final long[] SEEDS = {
            123456789L,
            987654321L,
            20261112L,
            42L,
            777L
    };

    private static final int[][] REGIONS = {
            {0, 0},
            {100_000_000, 80_000_000},
            {-100_000_000, 70_000_000}
    };

    private static final String OUTPUT =
            "continental-morphology-fine-survey";

    private ContinentalMorphologySurveyDiagnostics() {
    }

    public static void main(String[] args) throws Exception {

        Locale.setDefault(Locale.US);

        File directory = new File(OUTPUT);

        if (!directory.exists() && !directory.mkdirs()) {
            throw new IllegalStateException(
                    "Cannot create output directory"
            );
        }

        File csvFile = new File(directory, "morphology-survey.csv");

        System.out.println("=== CONTINENTAL MORPHOLOGY SURVEY ===");
        System.out.println("Grid: " + WIDTH + " x " + HEIGHT);
        System.out.println("Resolution: " + STEP / 1000 + " km");
        System.out.println("Seeds: " + SEEDS.length);
        System.out.println("Regions: " + REGIONS.length);
        System.out.println();

        try (BufferedWriter csv = Files.newBufferedWriter(
                csvFile.toPath(),
                StandardCharsets.UTF_8
        )) {

            csv.write(
                    "seed,region,center_x,center_z,"
                    + "land_percent,ocean_percent,"
                    + "coastline_km,coastline_per_1000km2,"
                    + "components_4,components_8,"
                    + "complete_8,clipped_8,"
                    + "tiny_complete_components,"
                    + "largest_complete_km2,"
                    + "second_largest_complete_km2,"
                    + "largest_land_share_percent,"
                    + "median_compactness,"
                    + "median_aspect_ratio,"
                    + "all_p50_km2,all_p90_km2,all_p99_km2,largest_observed_km2,"
                    + "complete_p50_km2,complete_p90_km2,complete_p99_km2,"
                    + "clipped_p50_km2,clipped_p90_km2,clipped_p99_km2,"
                    + "largest_clipped_observed_km2"
            );

            csv.newLine();

            for (long seed : SEEDS) {

                GeographyEngine engine = new GeographyEngine(seed);

                for (int region = 0; region < REGIONS.length; region++) {

                    survey(
                            engine,
                            seed,
                            region,
                            REGIONS[region][0],
                            REGIONS[region][1],
                            directory,
                            csv
                    );
                }
            }
        }

        System.out.println();
        System.out.println("=== MORPHOLOGY SURVEY COMPLETE ===");
        System.out.println("Output: " + directory.getAbsolutePath());
        System.out.println("CSV: " + csvFile.getAbsolutePath());
    }

    private static void survey(
            GeographyEngine engine,
            long seed,
            int region,
            int centerX,
            int centerZ,
            File directory,
            BufferedWriter csv
    ) throws Exception {

        boolean[][] land = new boolean[HEIGHT][WIDTH];

        long landCells = 0;
        long coastlineEdges = 0;

        for (int row = 0; row < HEIGHT; row++) {

            int z = centerZ + (row - HEIGHT / 2) * STEP;

            for (int column = 0; column < WIDTH; column++) {

                int x = centerX + (column - WIDTH / 2) * STEP;

                boolean value =
                        engine.sampleContinentalness(x, z) > 0.0;

                land[row][column] = value;

                if (value) {
                    landCells++;
                }
            }

            if ((row + 1) % 200 == 0) {
                System.out.printf(
                        "Seed %d | Region %d | Sampling %d/%d%n",
                        seed, region, row + 1, HEIGHT
                );
            }
        }

        double totalCells = WIDTH * (double) HEIGHT;
        double landPercent = landCells * 100.0 / totalCells;
        double oceanPercent = 100.0 - landPercent;

        for (int row = 0; row < HEIGHT; row++) {
            for (int column = 0; column < WIDTH; column++) {

                if (!land[row][column]) {
                    continue;
                }

                if (!isLand(land, row - 1, column)
                        || !isLand(land, row + 1, column)
                        || !isLand(land, row, column - 1)
                        || !isLand(land, row, column + 1)) {
                    coastlineEdges++;
                }
            }
        }

        double cellAreaKm2 =
                (STEP / 1000.0) * (STEP / 1000.0);

        double totalAreaKm2 = totalCells * cellAreaKm2;
        double coastlineKm = coastlineEdges * (STEP / 1000.0);

        double coastlineDensity =
                coastlineKm / (totalAreaKm2 / 1000.0);

        Result four = analyze(land, 4, cellAreaKm2);
        Result eight = analyze(land, 8, cellAreaKm2);

        double largestShare = landCells == 0
                ? 0.0
                : eight.largestCells * 100.0 / landCells;

        String imageName = String.format(
                Locale.US,
                "seed_%d_region_%d.png",
                seed,
                region
        );

        File imageFile = new File(directory, imageName);
        writeMap(land, imageFile);

        System.out.println();
        System.out.println("----------------------------------------");
        System.out.println("Seed: " + seed);
        System.out.println("Region: " + region);
        System.out.printf("Land: %.2f%% | Ocean: %.2f%%%n",
                landPercent, oceanPercent);
        System.out.printf("Coastline: %.0f km%n", coastlineKm);
        System.out.printf("Coastline density: %.4f km / 1000 km2%n",
                coastlineDensity);

        System.out.println("4-connectivity components: "
                + four.components);

        System.out.println("8-connectivity components: "
                + eight.components);

        System.out.println("Complete components: "
                + eight.complete);

        System.out.println("Boundary-clipped components: "
                + eight.clipped);

        System.out.println("Tiny complete components (<= 5 cells): "
                + eight.tiny);

        System.out.printf("Largest complete: %.0f km2%n",
                eight.largestCells * cellAreaKm2);

        System.out.printf("All observed components P50/P90/P99: %.0f / %.0f / %.0f km2%n",
                eight.allP50 * cellAreaKm2,
                eight.allP90 * cellAreaKm2,
                eight.allP99 * cellAreaKm2);

        System.out.printf("Largest observed component: %.0f km2%n",
                eight.largestObservedCells * cellAreaKm2);

        System.out.printf("Complete components P50/P90/P99: %.0f / %.0f / %.0f km2%n",
                eight.completeP50 * cellAreaKm2,
                eight.completeP90 * cellAreaKm2,
                eight.completeP99 * cellAreaKm2);

        System.out.printf("Clipped components P50/P90/P99 (observed only): %.0f / %.0f / %.0f km2%n",
                eight.clippedP50 * cellAreaKm2,
                eight.clippedP90 * cellAreaKm2,
                eight.clippedP99 * cellAreaKm2);

        System.out.printf("Largest clipped observed component: %.0f km2%n",
                eight.largestClippedCells * cellAreaKm2);

        System.out.printf("Second largest complete: %.0f km2%n",
                eight.secondLargestCells * cellAreaKm2);

        System.out.printf("Largest share of sampled land: %.2f%%%n",
                largestShare);

        System.out.printf("Median compactness: %.5f%n",
                eight.medianCompactness);

        System.out.printf("Median aspect ratio: %.5f%n",
                eight.medianAspectRatio);

        System.out.println("Map: " + imageFile.getAbsolutePath());

        csv.write(String.format(
                Locale.US,
                "%d,%d,%d,%d,%.5f,%.5f,%.2f,%.6f,"
                        + "%d,%d,%d,%d,%d,%.0f,%.0f,%.5f,%.6f,%.6f,"
                        + "%.0f,%.0f,%.0f,%.0f,"
                        + "%.0f,%.0f,%.0f,"
                        + "%.0f,%.0f,%.0f,%.0f",
                seed,
                region,
                centerX,
                centerZ,
                landPercent,
                oceanPercent,
                coastlineKm,
                coastlineDensity,
                four.components,
                eight.components,
                eight.complete,
                eight.clipped,
                eight.tiny,
                eight.largestCells * cellAreaKm2,
                eight.secondLargestCells * cellAreaKm2,
                largestShare,
                eight.medianCompactness,
                eight.medianAspectRatio,
                eight.allP50 * cellAreaKm2,
                eight.allP90 * cellAreaKm2,
                eight.allP99 * cellAreaKm2,
                eight.largestObservedCells * cellAreaKm2,
                eight.completeP50 * cellAreaKm2,
                eight.completeP90 * cellAreaKm2,
                eight.completeP99 * cellAreaKm2,
                eight.clippedP50 * cellAreaKm2,
                eight.clippedP90 * cellAreaKm2,
                eight.clippedP99 * cellAreaKm2,
                eight.largestClippedCells * cellAreaKm2
        ));

        csv.newLine();
    }

    private static boolean isLand(
            boolean[][] land,
            int row,
            int column
    ) {
        return row >= 0 && row < HEIGHT
                && column >= 0 && column < WIDTH
                && land[row][column];
    }

    private static Result analyze(
            boolean[][] land,
            int connectivity,
            double cellAreaKm2
    ) {

        int height = land.length;
        int width = land[0].length;

        boolean[][] visited = new boolean[height][width];

        int[] queue = new int[width * height];

        List<Long> completeSizes = new ArrayList<>();
        List<Long> clippedSizes = new ArrayList<>();
        List<Long> allSizes = new ArrayList<>();
        List<Double> compactnessValues = new ArrayList<>();
        List<Double> aspectValues = new ArrayList<>();

        int components = 0;
        int complete = 0;
        int clipped = 0;
        int tiny = 0;

        long largest = 0;
        long secondLargest = 0;
        long largestObserved = 0;
        long largestClipped = 0;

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
                long perimeterEdges = 0;

                int minRow = row;
                int maxRow = row;
                int minColumn = column;
                int maxColumn = column;

                boolean touchesBoundary = false;

                while (head < tail) {

                    int current = queue[head++];

                    int r = current / width;
                    int c = current % width;

                    size++;

                    minRow = Math.min(minRow, r);
                    maxRow = Math.max(maxRow, r);
                    minColumn = Math.min(minColumn, c);
                    maxColumn = Math.max(maxColumn, c);

                    if (r == 0 || r == height - 1
                            || c == 0 || c == width - 1) {
                        touchesBoundary = true;
                    }

                    if (!isLand(land, r - 1, c)) perimeterEdges++;
                    if (!isLand(land, r + 1, c)) perimeterEdges++;
                    if (!isLand(land, r, c - 1)) perimeterEdges++;
                    if (!isLand(land, r, c + 1)) perimeterEdges++;

                    for (int dz = -1; dz <= 1; dz++) {
                        for (int dx = -1; dx <= 1; dx++) {

                            if (dx == 0 && dz == 0) {
                                continue;
                            }

                            if (connectivity == 4
                                    && Math.abs(dx) + Math.abs(dz) != 1) {
                                continue;
                            }

                            int nr = r + dz;
                            int nc = c + dx;

                            if (nr < 0 || nr >= height
                                    || nc < 0 || nc >= width) {
                                continue;
                            }

                            if (!land[nr][nc] || visited[nr][nc]) {
                                continue;
                            }

                            visited[nr][nc] = true;
                            queue[tail++] = nr * width + nc;
                        }
                    }
                }

                components++;

                allSizes.add(size);
                largestObserved = Math.max(largestObserved, size);

                if (touchesBoundary) {
                    clipped++;
                    clippedSizes.add(size);
                    largestClipped = Math.max(largestClipped, size);
                    continue;
                }

                complete++;

                if (size <= 5) {
                    tiny++;
                }

                completeSizes.add(size);

                double perimeterKm =
                        perimeterEdges * (STEP / 1000.0);

                double areaKm2 = size * cellAreaKm2;

                double compactness =
                        4.0 * Math.PI * areaKm2
                                / (perimeterKm * perimeterKm);

                double boxWidth = maxColumn - minColumn + 1.0;
                double boxHeight = maxRow - minRow + 1.0;

                double aspect = Math.max(
                        boxWidth / boxHeight,
                        boxHeight / boxWidth
                );

                compactnessValues.add(compactness);
                aspectValues.add(aspect);

                if (size > largest) {
                    secondLargest = largest;
                    largest = size;
                } else if (size > secondLargest) {
                    secondLargest = size;
                }
            }
        }

        double medianCompactness = median(compactnessValues);
        double medianAspect = median(aspectValues);

        return new Result(
                components,
                complete,
                clipped,
                tiny,
                largest,
                secondLargest,
                medianCompactness,
                medianAspect,
                percentile(allSizes, 0.50),
                percentile(allSizes, 0.90),
                percentile(allSizes, 0.99),
                largestObserved,
                percentile(completeSizes, 0.50),
                percentile(completeSizes, 0.90),
                percentile(completeSizes, 0.99),
                percentile(clippedSizes, 0.50),
                percentile(clippedSizes, 0.90),
                percentile(clippedSizes, 0.99),
                largestClipped
        );
    }

    private static double percentile(List<Long> values, double percentile) {

        if (values.isEmpty()) {
            return 0.0;
        }

        long[] sorted = new long[values.size()];

        for (int i = 0; i < values.size(); i++) {
            sorted[i] = values.get(i);
        }

        Arrays.sort(sorted);

        int index = (int) Math.ceil(percentile * sorted.length) - 1;
        index = Math.max(0, Math.min(index, sorted.length - 1));

        return sorted[index];
    }

    private static double median(List<Double> values) {

        if (values.isEmpty()) {
            return 0.0;
        }

        double[] sorted = new double[values.size()];

        for (int i = 0; i < values.size(); i++) {
            sorted[i] = values.get(i);
        }

        Arrays.sort(sorted);

        int middle = sorted.length / 2;

        if (sorted.length % 2 == 1) {
            return sorted[middle];
        }

        return (sorted[middle - 1] + sorted[middle]) / 2.0;
    }

    private static void writeMap(
            boolean[][] land,
            File output
    ) throws Exception {

        BufferedImage image = new BufferedImage(
                WIDTH,
                HEIGHT,
                BufferedImage.TYPE_BYTE_GRAY
        );

        for (int row = 0; row < HEIGHT; row++) {
            for (int column = 0; column < WIDTH; column++) {

                image.getRaster().setSample(
                        column,
                        row,
                        0,
                        land[row][column] ? 235 : 35
                );
            }
        }

        ImageIO.write(image, "png", output);
    }

    private record Result(
            int components,
            int complete,
            int clipped,
            int tiny,
            long largestCells,
            long secondLargestCells,
            double medianCompactness,
            double medianAspectRatio,
            double allP50,
            double allP90,
            double allP99,
            long largestObservedCells,
            double completeP50,
            double completeP90,
            double completeP99,
            double clippedP50,
            double clippedP90,
            double clippedP99,
            long largestClippedCells
    ) {
    }
}