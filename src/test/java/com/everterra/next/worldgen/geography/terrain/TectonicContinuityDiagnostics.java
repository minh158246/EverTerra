package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

public final class TectonicContinuityDiagnostics {

    private static final int GRID = 481;
    private static final int STEP = 50_000;
    private static final double[] THRESHOLDS = {0.25, 0.50, 0.75};

    private static final long[] SEEDS = {
            123456789L, 987654321L, 20261112L
    };

    private TectonicContinuityDiagnostics() {}

    public static void main(String[] args) {
        GeographyConfig config = GeographyConfig.defaults();

        for (long seed : SEEDS) {
            GeographyEngine engine = new GeographyEngine(seed);

            TectonicPlateGenerator generator =
                    new TectonicPlateGenerator(
                            engine.seeds().oceanSeed()
                                    ^ 0x6A09E667F3BCC909L,
                            config.oceanBasinSizeKm() * 1000.0 * 0.62
                    );

            int total = GRID * GRID;
            double[] ridge = new double[total];
            double[] trench = new double[total];
            double[] nx = new double[total];
            double[] nz = new double[total];

            for (int z = 0; z < GRID; z++) {
                for (int x = 0; x < GRID; x++) {
                    int index = z * GRID + x;

                    TectonicPlateGenerator.Sample sample =
                            generator.sample(
                                    (x - GRID / 2) * STEP,
                                    (z - GRID / 2) * STEP
                            );

                    ridge[index] = sample.ridgeFactor();
                    trench[index] = sample.trenchFactor();
                    nx[index] = sample.boundaryNormalX();
                    nz[index] = sample.boundaryNormalZ();
                }
            }

            System.out.println("\n========== SEED " + seed + " ==========");

            for (double threshold : THRESHOLDS) {
                analyze("RIDGE", ridge, nx, nz, threshold);
                analyze("TRENCH", trench, nx, nz, threshold);
            }
        }
    }

    private static void analyze(
            String name,
            double[] values,
            double[] nx,
            double[] nz,
            double threshold
    ) {
        boolean[] active = new boolean[values.length];
        boolean[] visited = new boolean[values.length];

        int activeCount = 0;
        double coherenceSum = 0.0;
        int neighborPairs = 0;

        for (int i = 0; i < values.length; i++) {
            active[i] = values[i] >= threshold;
            if (active[i]) activeCount++;
        }

        for (int z = 0; z < GRID; z++) {
            for (int x = 0; x < GRID; x++) {
                int i = z * GRID + x;
                if (!active[i]) continue;

                if (x + 1 < GRID && active[i + 1]) {
                    coherenceSum += Math.abs(
                            nx[i] * nx[i + 1] + nz[i] * nz[i + 1]
                    );
                    neighborPairs++;
                }

                if (z + 1 < GRID && active[i + GRID]) {
                    coherenceSum += Math.abs(
                            nx[i] * nx[i + GRID] + nz[i] * nz[i + GRID]
                    );
                    neighborPairs++;
                }
            }
        }

        int components = 0;
        int largest = 0;
        int largestSpanX = 0;
        int largestSpanZ = 0;
        int[] queue = new int[values.length];

        for (int start = 0; start < values.length; start++) {
            if (!active[start] || visited[start]) continue;

            components++;
            int head = 0;
            int tail = 0;

            queue[tail++] = start;
            visited[start] = true;

            int minX = GRID, maxX = -1;
            int minZ = GRID, maxZ = -1;

            while (head < tail) {
                int current = queue[head++];
                int x = current % GRID;
                int z = current / GRID;

                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minZ = Math.min(minZ, z);
                maxZ = Math.max(maxZ, z);

                int[] neighbors = {
                        x > 0 ? current - 1 : -1,
                        x + 1 < GRID ? current + 1 : -1,
                        z > 0 ? current - GRID : -1,
                        z + 1 < GRID ? current + GRID : -1
                };

                for (int next : neighbors) {
                    if (next >= 0 && active[next] && !visited[next]) {
                        visited[next] = true;
                        queue[tail++] = next;
                    }
                }
            }

            if (tail > largest) {
                largest = tail;
                largestSpanX = maxX - minX + 1;
                largestSpanZ = maxZ - minZ + 1;
            }
        }

        double largestPercent = activeCount == 0
                ? 0.0 : largest * 100.0 / activeCount;

        double coherence = neighborPairs == 0
                ? 0.0 : coherenceSum / neighborPairs;

        double aspect = Math.max(largestSpanX, largestSpanZ)
                / (double) Math.max(1,
                Math.min(largestSpanX, largestSpanZ));

        System.out.printf(
                "%s T=%.2f | active=%d (%.2f%%) | components=%d"
                        + " | largest=%d (%.2f%%) | span=%dx%d"
                        + " | aspect=%.2f | direction coherence=%.4f"
                        + " | neighbor pairs=%d%n",
                name, threshold,
                activeCount,
                activeCount * 100.0 / values.length,
                components,
                largest,
                largestPercent,
                largestSpanX,
                largestSpanZ,
                aspect,
                coherence,
                neighborPairs
        );
    }
}