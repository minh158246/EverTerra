package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyConfig;

import java.util.Arrays;

public final class ContinentalWarpTopologyComparison {

    private static final int WIDTH = 1201;
    private static final int HEIGHT = 601;
    private static final int STEP = 100_000;
    private static final double[] STRENGTHS = {0.7, 0.65, 0.6};

    public static void main(String[] args) {
        long seed = args.length > 0 ? Long.parseLong(args[0]) : 123456789L;

        ContinentalGenerator generator = new ContinentalGenerator(
                seed, GeographyConfig.defaults()
        );

        double cellAreaKm2 = (STEP / 1000.0) * (STEP / 1000.0);

        System.out.println("=== WARP TOPOLOGY COMPARISON ===");
        System.out.println("Seed: " + seed);
        System.out.println("Grid: " + WIDTH + " x " + HEIGHT);
        System.out.println("Resolution: " + STEP / 1000 + " km");

        for (double strength : STRENGTHS) {
            analyze(generator, strength, cellAreaKm2);
        }
    }

    private static void analyze(
            ContinentalGenerator generator,
            double strength,
            double cellAreaKm2
    ) {
        boolean[][] land = new boolean[HEIGHT][WIDTH];
        boolean[][] visited = new boolean[HEIGHT][WIDTH];

        long landCells = 0;
        long oceanCells = 0;

        for (int row = 0; row < HEIGHT; row++) {
            int z = (row - HEIGHT / 2) * STEP;

            for (int column = 0; column < WIDTH; column++) {
                int x = (column - WIDTH / 2) * STEP;

                land[row][column] =
                        generator.sampleDiagnostics(x, z, strength)
                                .influenceAfterWarp() > 0.0;

                if (land[row][column]) landCells++;
                else oceanCells++;
            }
        }

        int[] queue = new int[WIDTH * HEIGHT];
        long[] sizes = new long[WIDTH * HEIGHT];

        int componentCount = 0;
        long isolatedCells = 0;

        for (int row = 0; row < HEIGHT; row++) {
            for (int column = 0; column < WIDTH; column++) {
                if (!land[row][column] || visited[row][column]) continue;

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
                            if (dx == 0 && dz == 0) continue;

                            int nr = currentRow + dz;
                            int nc = currentColumn + dx;

                            if (nr < 0 || nr >= HEIGHT || nc < 0 || nc >= WIDTH)
                                continue;

                            if (!land[nr][nc] || visited[nr][nc]) continue;

                            visited[nr][nc] = true;
                            queue[tail++] = nr * WIDTH + nc;
                        }
                    }
                }

                sizes[componentCount++] = size;
                if (size <= 5) isolatedCells += size;
            }
        }

        Arrays.sort(sizes, 0, componentCount);

        System.out.println();
        System.out.println("----------------------------------------");
        System.out.println("Warp strength: " + strength);
        System.out.printf("Land coverage: %.2f%%%n",
                landCells * 100.0 / (landCells + oceanCells));
        System.out.printf("Ocean coverage: %.2f%%%n",
                oceanCells * 100.0 / (landCells + oceanCells));
        System.out.println("Connected landmasses: " + componentCount);
        System.out.println("Isolated land cells: " + isolatedCells);
        System.out.println("Largest landmasses:");

        for (int i = 0; i < Math.min(5, componentCount); i++) {
            long cells = sizes[componentCount - 1 - i];
            System.out.printf("  %d. %d cells | %.0f km2%n",
                    i + 1, cells, cells * cellAreaKm2);
        }
    }
}