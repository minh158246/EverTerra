package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyEngine;

import java.util.Arrays;
import java.util.Locale;

public final class ContinentalTopologySurveyDiagnostics {

    private static final int WIDTH = 1201;
    private static final int HEIGHT = 601;
    private static final int STEP = 100_000;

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

    private ContinentalTopologySurveyDiagnostics() {
    }

    public static void main(String[] args) {

        Locale.setDefault(Locale.US);

        System.out.println("=== EVER TERRA: CONTINENTAL TOPOLOGY SURVEY ===");
        System.out.println("Grid: " + WIDTH + " x " + HEIGHT);
        System.out.println("Resolution: " + STEP / 1000 + " km per cell");
        System.out.println("Seeds: " + SEEDS.length);
        System.out.println("Regions: " + REGIONS.length);
        System.out.println();

        for (long seed : SEEDS) {
            GeographyEngine engine = new GeographyEngine(seed);

            for (int regionIndex = 0;
                 regionIndex < REGIONS.length;
                 regionIndex++) {

                survey(
                        engine,
                        seed,
                        regionIndex,
                        REGIONS[regionIndex][0],
                        REGIONS[regionIndex][1]
                );
            }
        }

        System.out.println();
        System.out.println("=== SURVEY COMPLETE ===");
    }

    private static void survey(
            GeographyEngine engine,
            long seed,
            int regionIndex,
            int centerX,
            int centerZ
    ) {

        boolean[][] land = new boolean[HEIGHT][WIDTH];
        boolean[][] visited = new boolean[HEIGHT][WIDTH];

        long landCells = 0;

        for (int row = 0; row < HEIGHT; row++) {

            int z = centerZ + (row - HEIGHT / 2) * STEP;

            for (int column = 0; column < WIDTH; column++) {

                int x = centerX + (column - WIDTH / 2) * STEP;

                land[row][column] =
                        engine.sampleContinentalness(x, z) > 0.0;

                if (land[row][column]) {
                    landCells++;
                }
            }
        }

        int[] queue = new int[WIDTH * HEIGHT];

        long[] completeSizes = new long[WIDTH * HEIGHT];

        int totalComponents = 0;
        int clippedComponents = 0;
        int completeComponents = 0;

        long isolatedCells = 0;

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
                boolean touchesBoundary = false;

                while (head < tail) {

                    int current = queue[head++];

                    int currentRow = current / WIDTH;
                    int currentColumn = current % WIDTH;

                    size++;

                    if (currentRow == 0
                            || currentRow == HEIGHT - 1
                            || currentColumn == 0
                            || currentColumn == WIDTH - 1) {

                        touchesBoundary = true;
                    }

                    for (int dz = -1; dz <= 1; dz++) {
                        for (int dx = -1; dx <= 1; dx++) {

                            if (dx == 0 && dz == 0) {
                                continue;
                            }

                            int nextRow = currentRow + dz;
                            int nextColumn = currentColumn + dx;

                            if (nextRow < 0 || nextRow >= HEIGHT
                                    || nextColumn < 0 || nextColumn >= WIDTH) {
                                continue;
                            }

                            if (!land[nextRow][nextColumn]
                                    || visited[nextRow][nextColumn]) {
                                continue;
                            }

                            visited[nextRow][nextColumn] = true;
                            queue[tail++] = nextRow * WIDTH + nextColumn;
                        }
                    }
                }

                totalComponents++;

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
                (STEP / 1000.0) * (STEP / 1000.0);

        double totalCells = WIDTH * (double) HEIGHT;

        double landCoverage = landCells * 100.0 / totalCells;
        double oceanCoverage = 100.0 - landCoverage;

        System.out.println("--------------------------------------------");
        System.out.println("Seed: " + seed);
        System.out.println("Region: " + regionIndex
                + " | Center: " + centerX + ", " + centerZ);

        System.out.printf("Land coverage: %.2f%%%n", landCoverage);
        System.out.printf("Ocean coverage: %.2f%%%n", oceanCoverage);

        System.out.println("Total connected components: " + totalComponents);
        System.out.println("Complete components: " + completeComponents);
        System.out.println("Boundary-clipped components: " + clippedComponents);

        System.out.println("Isolated complete land cells (<= 5): "
                + isolatedCells);

        if (completeComponents > 0) {

            System.out.printf(
                    "Complete component size P50: %.0f km2%n",
                    percentile(completeSizes, completeComponents, 0.50)
                            * cellAreaKm2
            );

            System.out.printf(
                    "Complete component size P90: %.0f km2%n",
                    percentile(completeSizes, completeComponents, 0.90)
                            * cellAreaKm2
            );

            System.out.printf(
                    "Complete component size P99: %.0f km2%n",
                    percentile(completeSizes, completeComponents, 0.99)
                            * cellAreaKm2
            );

            System.out.println("Largest complete landmasses:");

            int displayed = Math.min(5, completeComponents);

            for (int i = 0; i < displayed; i++) {

                long cells =
                        completeSizes[completeComponents - 1 - i];

                System.out.printf(
                        "  %d. %.0f km2%n",
                        i + 1,
                        cells * cellAreaKm2
                );
            }
        } else {
            System.out.println("No complete landmass inside this sample.");
        }

        System.out.println();
    }

    private static double percentile(
            long[] sorted,
            int length,
            double percentile
    ) {
        int index = (int) Math.ceil(percentile * length) - 1;
        index = Math.max(0, Math.min(length - 1, index));
        return sorted[index];
    }
}
