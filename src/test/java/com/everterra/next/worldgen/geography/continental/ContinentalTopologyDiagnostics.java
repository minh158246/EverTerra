package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyEngine;

import java.util.Arrays;

public final class ContinentalTopologyDiagnostics {

    private static final int WIDTH = 1201;
    private static final int HEIGHT = 601;
    private static final int STEP = 100_000;

    private ContinentalTopologyDiagnostics() {
    }

    public static void main(String[] args) {
        long seed = args.length > 0 ? Long.parseLong(args[0]) : 123456789L;

        GeographyEngine engine = new GeographyEngine(seed);

        boolean[][] land = new boolean[HEIGHT][WIDTH];
        boolean[][] visited = new boolean[HEIGHT][WIDTH];

        long landCells = 0;
        long oceanCells = 0;

        for (int row = 0; row < HEIGHT; row++) {
            int z = (row - HEIGHT / 2) * STEP;

            for (int column = 0; column < WIDTH; column++) {
                int x = (column - WIDTH / 2) * STEP;

                land[row][column] =
                        engine.sampleContinentalness(x, z) > 0.0;

                if (land[row][column]) {
                    landCells++;
                } else {
                    oceanCells++;
                }
            }
        }

        int[] queue = new int[WIDTH * HEIGHT];
        long[] componentSizes = new long[WIDTH * HEIGHT];

        int componentCount = 0;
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

                while (head < tail) {
                    int current = queue[head++];

                    int currentRow = current / WIDTH;
                    int currentColumn = current % WIDTH;

                    size++;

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

                componentSizes[componentCount++] = size;

                if (size <= 5) {
                    isolatedCells += size;
                }
            }
        }

        Arrays.sort(componentSizes, 0, componentCount);

        double cellAreaKm2 = (STEP / 1000.0) * (STEP / 1000.0);
        double totalAreaKm2 = WIDTH * (double) HEIGHT * cellAreaKm2;

        System.out.println("=== CONTINENTAL TOPOLOGY ===");
        System.out.println("Seed: " + seed);
        System.out.println("Grid: " + WIDTH + " x " + HEIGHT);
        System.out.println("Resolution: " + STEP / 1000 + " km");
        System.out.printf("Sampled area: %.0f km2%n", totalAreaKm2);

        System.out.printf("Land coverage: %.2f%%%n",
                landCells * 100.0 / (landCells + oceanCells));

        System.out.printf("Ocean coverage: %.2f%%%n",
                oceanCells * 100.0 / (landCells + oceanCells));

        System.out.println("Connected landmasses: " + componentCount);
        System.out.println("Land cells in components of 5 cells or less: "
                + isolatedCells);

        System.out.println();
        System.out.println("=== LARGEST LANDMASSES ===");

        int displayed = Math.min(10, componentCount);

        for (int i = 0; i < displayed; i++) {
            long cells = componentSizes[componentCount - 1 - i];
            double area = cells * cellAreaKm2;

            System.out.printf(
                    "%2d. %d cells | %.0f km2%n",
                    i + 1,
                    cells,
                    area
            );
        }
    }
}