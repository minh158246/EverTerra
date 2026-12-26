package com.everterra.next.worldgen.geography.continental;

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

public final class ContinentalMorphologyRefinedDiagnostics {

    private static final int WIDTH = 1201;
    private static final int HEIGHT = 601;
    private static final int STEP_KM = 100;

    private static final long[] SEEDS = {
            123456789L, 987654321L, 20261112L, 42L, 777L
    };

    private static final int REGION_COUNT = 3;

    private static final int[] BOX_SCALES = {2, 4, 8, 16};

    private static final String INPUT =
            "continental-morphology-survey";

    private static final String OUTPUT =
            "continental-morphology-refined";

    private ContinentalMorphologyRefinedDiagnostics() {
    }

    public static void main(String[] args) throws Exception {

        Locale.setDefault(Locale.US);

        File inputDirectory = new File(INPUT);
        File outputDirectory = new File(OUTPUT);

        if (!inputDirectory.isDirectory()) {
            throw new IllegalStateException(
                    "Original morphology survey directory not found: "
                            + inputDirectory.getAbsolutePath()
            );
        }

        if (!outputDirectory.exists()
                && !outputDirectory.mkdirs()) {
            throw new IllegalStateException(
                    "Cannot create output directory"
            );
        }

        File csvFile = new File(
                outputDirectory,
                "morphology-refined.csv"
        );

        try (BufferedWriter csv = Files.newBufferedWriter(
                csvFile.toPath(),
                StandardCharsets.UTF_8
        )) {

            csv.write(
                    "seed,region,land_percent,ocean_percent,"
                    + "real_coastline_km,artificial_boundary_km,"
                    + "coastline_km_per_1000km2,"
                    + "components_4,components_8,"
                    + "complete_8,clipped_8,"
                    + "small_components_le_5,"
                    + "land_in_small_components_percent,"
                    + "land_in_components_le_25_percent,"
                    + "largest_component_km2,"
                    + "largest_component_land_share_percent,"
                    + "largest_complete_km2,"
                    + "second_largest_complete_km2,"
                    + "median_compactness,"
                    + "median_aspect_ratio,"
                    + "mixed_boxes_200km,"
                    + "mixed_boxes_400km,"
                    + "mixed_boxes_800km,"
                    + "mixed_boxes_1600km"
            );

            csv.newLine();

            System.out.println(
                    "=== EVER TERRA: REFINED MORPHOLOGY SURVEY ==="
            );

            System.out.println("Source: " + inputDirectory.getAbsolutePath());
            System.out.println("Resolution: 100 km per pixel");
            System.out.println("Seeds: " + SEEDS.length);
            System.out.println("Regions: " + REGION_COUNT);
            System.out.println();

            for (long seed : SEEDS) {
                for (int region = 0;
                     region < REGION_COUNT;
                     region++) {

                    String filename = String.format(
                            Locale.US,
                            "seed_%d_region_%d.png",
                            seed,
                            region
                    );

                    File imageFile = new File(
                            inputDirectory,
                            filename
                    );

                    if (!imageFile.isFile()) {
                        throw new IllegalStateException(
                                "Missing map: " + imageFile.getAbsolutePath()
                        );
                    }

                    boolean[][] land = readMap(imageFile);

                    analyze(
                            land,
                            seed,
                            region,
                            csv
                    );

                    System.gc();
                }
            }
        }

        System.out.println();
        System.out.println("=== REFINED SURVEY COMPLETE ===");
        System.out.println("CSV: " + csvFile.getAbsolutePath());
    }

    private static boolean[][] readMap(File file) throws Exception {

        BufferedImage image = ImageIO.read(file);

        if (image == null
                || image.getWidth() != WIDTH
                || image.getHeight() != HEIGHT) {
            throw new IllegalStateException(
                    "Unexpected image dimensions: " + file
            );
        }

        boolean[][] land = new boolean[HEIGHT][WIDTH];

        for (int row = 0; row < HEIGHT; row++) {
            for (int column = 0; column < WIDTH; column++) {

                int value = image.getRaster().getSample(
                        column,
                        row,
                        0
                );

                land[row][column] = value > 127;
            }
        }

        return land;
    }

    private static void analyze(
            boolean[][] land,
            long seed,
            int region,
            BufferedWriter csv
    ) throws Exception {

        int landCells = 0;
        long realCoastEdges = 0;
        long artificialEdges = 0;

        for (int row = 0; row < HEIGHT; row++) {
            for (int column = 0; column < WIDTH; column++) {

                if (!land[row][column]) {
                    continue;
                }

                landCells++;

                if (row == 0) {
                    artificialEdges++;
                } else if (!land[row - 1][column]) {
                    realCoastEdges++;
                }

                if (row == HEIGHT - 1) {
                    artificialEdges++;
                } else if (!land[row + 1][column]) {
                    realCoastEdges++;
                }

                if (column == 0) {
                    artificialEdges++;
                } else if (!land[row][column - 1]) {
                    realCoastEdges++;
                }

                if (column == WIDTH - 1) {
                    artificialEdges++;
                } else if (!land[row][column + 1]) {
                    realCoastEdges++;
                }
            }
        }

        double totalCells = WIDTH * (double) HEIGHT;
        double landPercent = landCells * 100.0 / totalCells;
        double oceanPercent = 100.0 - landPercent;

        double totalAreaKm2 = totalCells * STEP_KM * STEP_KM;

        double realCoastlineKm =
                realCoastEdges * STEP_KM;

        double artificialBoundaryKm =
                artificialEdges * STEP_KM;

        double coastlineDensity =
                realCoastlineKm / (totalAreaKm2 / 1000.0);

        Result four = components(land, 4);
        Result eight = components(land, 8);

        double largestShare = landCells == 0
                ? 0.0
                : eight.largestAll * 100.0 / landCells;

        double smallLandPercent = landCells == 0
                ? 0.0
                : eight.smallLandCells * 100.0 / landCells;

        double small25LandPercent = landCells == 0
                ? 0.0
                : eight.small25LandCells * 100.0 / landCells;

        int[] mixedBoxes = new int[BOX_SCALES.length];

        for (int i = 0; i < BOX_SCALES.length; i++) {
            mixedBoxes[i] = countMixedBoxes(
                    land,
                    BOX_SCALES[i]
            );
        }

        double cellAreaKm2 = STEP_KM * STEP_KM;

        System.out.println("----------------------------------------");
        System.out.println("Seed: " + seed + " | Region: " + region);
        System.out.printf(
                "Land: %.2f%% | Ocean: %.2f%%%n",
                landPercent,
                oceanPercent
        );

        System.out.printf(
                "Real coastline: %.0f km%n",
                realCoastlineKm
        );

        System.out.printf(
                "Artificial boundary: %.0f km%n",
                artificialBoundaryKm
        );

        System.out.printf(
                "Coastline density: %.5f km / 1000 km2%n",
                coastlineDensity
        );

        System.out.println(
                "Components: 4-way=" + four.components
                        + " | 8-way=" + eight.components
        );

        System.out.println(
                "Complete=" + eight.complete
                        + " | Clipped=" + eight.clipped
        );

        System.out.println(
                "Small components <= 5 cells: " + eight.small
        );

        System.out.printf(
                "Land in components <= 5 cells: %.3f%%%n",
                smallLandPercent
        );

        System.out.printf(
                "Land in components <= 25 cells: %.3f%%%n",
                small25LandPercent
        );

        System.out.printf(
                "Largest component: %.0f km2 (%.2f%% of land)%n",
                eight.largestAll * cellAreaKm2,
                largestShare
        );

        System.out.printf(
                "Largest complete: %.0f km2%n",
                eight.largestComplete * cellAreaKm2
        );

        System.out.printf(
                "Median compactness: %.5f%n",
                eight.medianCompactness
        );

        System.out.printf(
                "Median aspect ratio: %.5f%n",
                eight.medianAspect
        );

        System.out.println(
                "Boundary boxes: 200/400/800/1600 km = "
                        + Arrays.toString(mixedBoxes)
        );

        csv.write(String.format(
                Locale.US,
                "%d,%d,%.5f,%.5f,%.2f,%.2f,%.6f,"
                        + "%d,%d,%d,%d,%d,%.5f,%.5f,"
                        + "%.0f,%.5f,%.0f,%.0f,%.6f,%.6f,"
                        + "%d,%d,%d,%d",
                seed,
                region,
                landPercent,
                oceanPercent,
                realCoastlineKm,
                artificialBoundaryKm,
                coastlineDensity,
                four.components,
                eight.components,
                eight.complete,
                eight.clipped,
                eight.small,
                smallLandPercent,
                small25LandPercent,
                eight.largestAll * cellAreaKm2,
                largestShare,
                eight.largestComplete * cellAreaKm2,
                eight.secondLargestComplete * cellAreaKm2,
                eight.medianCompactness,
                eight.medianAspect,
                mixedBoxes[0],
                mixedBoxes[1],
                mixedBoxes[2],
                mixedBoxes[3]
        ));

        csv.newLine();
    }

    private static Result components(
            boolean[][] land,
            int connectivity
    ) {

        boolean[][] visited = new boolean[HEIGHT][WIDTH];

        int[] queue = new int[WIDTH * HEIGHT];

        List<Long> compactSizes = new ArrayList<>();
        List<Double> compactnessValues = new ArrayList<>();
        List<Double> aspectValues = new ArrayList<>();

        int components = 0;
        int complete = 0;
        int clipped = 0;
        int small = 0;

        long smallLandCells = 0;
        long small25LandCells = 0;

        long largestAll = 0;
        long largestComplete = 0;
        long secondLargestComplete = 0;

        for (int row = 0; row < HEIGHT; row++) {
            for (int column = 0; column < WIDTH; column++) {

                if (!land[row][column] || visited[row][column]) {
                    continue;
                }

                int head = 0;
                int tail = 0;

                queue[tail++] = row * WIDTH + column;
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

                    int r = current / WIDTH;
                    int c = current % WIDTH;

                    size++;

                    minRow = Math.min(minRow, r);
                    maxRow = Math.max(maxRow, r);
                    minColumn = Math.min(minColumn, c);
                    maxColumn = Math.max(maxColumn, c);

                    if (r == 0 || r == HEIGHT - 1
                            || c == 0 || c == WIDTH - 1) {
                        touchesBoundary = true;
                    }

                    if (r > 0 && !land[r - 1][c]) perimeterEdges++;
                    if (r < HEIGHT - 1 && !land[r + 1][c]) perimeterEdges++;
                    if (c > 0 && !land[r][c - 1]) perimeterEdges++;
                    if (c < WIDTH - 1 && !land[r][c + 1]) perimeterEdges++;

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

                            if (nr < 0 || nr >= HEIGHT
                                    || nc < 0 || nc >= WIDTH) {
                                continue;
                            }

                            if (!land[nr][nc] || visited[nr][nc]) {
                                continue;
                            }

                            visited[nr][nc] = true;
                            queue[tail++] = nr * WIDTH + nc;
                        }
                    }
                }

                components++;

                largestAll = Math.max(largestAll, size);

                if (size <= 5) {
                    small++;
                    smallLandCells += size;
                }

                if (size <= 25) {
                    small25LandCells += size;
                }

                if (touchesBoundary) {
                    clipped++;
                    continue;
                }

                complete++;

                if (size > largestComplete) {
                    secondLargestComplete = largestComplete;
                    largestComplete = size;
                } else if (size > secondLargestComplete) {
                    secondLargestComplete = size;
                }

                double areaKm2 = size * STEP_KM * STEP_KM;
                double perimeterKm = perimeterEdges * STEP_KM;

                double compactness =
                        4.0 * Math.PI * areaKm2
                                / (perimeterKm * perimeterKm);

                double boxWidth = maxColumn - minColumn + 1.0;
                double boxHeight = maxRow - minRow + 1.0;

                double aspect = Math.max(
                        boxWidth / boxHeight,
                        boxHeight / boxWidth
                );

                compactSizes.add(size);
                compactnessValues.add(compactness);
                aspectValues.add(aspect);
            }
        }

        return new Result(
                components,
                complete,
                clipped,
                small,
                smallLandCells,
                small25LandCells,
                largestAll,
                largestComplete,
                secondLargestComplete,
                median(compactnessValues),
                median(aspectValues)
        );
    }

    private static int countMixedBoxes(
            boolean[][] land,
            int boxSize
    ) {

        int count = 0;

        for (int startRow = 0;
             startRow < HEIGHT;
             startRow += boxSize) {

            for (int startColumn = 0;
                 startColumn < WIDTH;
                 startColumn += boxSize) {

                boolean hasLand = false;
                boolean hasOcean = false;

                int endRow = Math.min(
                        HEIGHT,
                        startRow + boxSize
                );

                int endColumn = Math.min(
                        WIDTH,
                        startColumn + boxSize
                );

                for (int row = startRow; row < endRow; row++) {
                    for (int column = startColumn;
                         column < endColumn;
                         column++) {

                        if (land[row][column]) {
                            hasLand = true;
                        } else {
                            hasOcean = true;
                        }

                        if (hasLand && hasOcean) {
                            count++;
                            row = endRow;
                            break;
                        }
                    }
                }
            }
        }

        return count;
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

    private record Result(
            int components,
            int complete,
            int clipped,
            int small,
            long smallLandCells,
            long small25LandCells,
            long largestAll,
            long largestComplete,
            long secondLargestComplete,
            double medianCompactness,
            double medianAspect
    ) {
    }
}