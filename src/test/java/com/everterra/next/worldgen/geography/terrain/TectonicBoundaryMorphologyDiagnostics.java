package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

public final class TectonicBoundaryMorphologyDiagnostics {

    private static final int GRID = 481;
    private static final int STEP = 50_000;
    private static final double[] THRESHOLDS = {0.25, 0.50, 0.75};
    private static final long[] SEEDS = {
            123456789L, 987654321L, 20261112L
    };

    private static final int[] DX4 = {-1, 1, 0, 0};
    private static final int[] DZ4 = {0, 0, -1, 1};
    private static final int[] DX8 = {-1, 1, 0, 0, -1, 1, -1, 1};
    private static final int[] DZ8 = {0, 0, -1, 1, -1, -1, 1, 1};

    private TectonicBoundaryMorphologyDiagnostics() {}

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
                    int i = z * GRID + x;
                    TectonicPlateGenerator.Sample s = generator.sample(
                            (x - GRID / 2) * STEP,
                            (z - GRID / 2) * STEP
                    );

                    ridge[i] = s.ridgeFactor();
                    trench[i] = s.trenchFactor();
                    nx[i] = s.boundaryNormalX();
                    nz[i] = s.boundaryNormalZ();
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
        int count = 0;

        for (int i = 0; i < values.length; i++) {
            active[i] = values[i] >= threshold;
            if (active[i]) count++;
        }

        Components four = components(active, false);
        Components eight = components(active, true);

        double normalCoherence = 0.0;
        double tangentAlignment = 0.0;
        int pairs = 0;
        int tangentPairs = 0;

        int[] pairDx = {1, 0, 1, -1};
        int[] pairDz = {0, 1, 1, 1};

        for (int z = 0; z < GRID; z++) {
            for (int x = 0; x < GRID; x++) {
                int i = z * GRID + x;
                if (!active[i]) continue;

                for (int d = 0; d < 4; d++) {
                    int xx = x + pairDx[d];
                    int zz = z + pairDz[d];

                    if (xx < 0 || xx >= GRID || zz >= GRID) continue;

                    int j = zz * GRID + xx;
                    if (!active[j]) continue;

                    double dot = nx[i] * nx[j] + nz[i] * nz[j];
                    normalCoherence += Math.abs(dot);

                    double sign = dot < 0.0 ? -1.0 : 1.0;
                    double ax = nx[i] + nx[j] * sign;
                    double az = nz[i] + nz[j] * sign;
                    double length = Math.sqrt(ax * ax + az * az);

                    if (length > 1.0e-9) {
                        ax /= length;
                        az /= length;

                        double dx = pairDx[d];
                        double dz = pairDz[d];
                        double distance = Math.sqrt(dx * dx + dz * dz);
                        double cross = Math.abs(
                                ax * dz / distance - az * dx / distance
                        );

                        tangentAlignment += cross;
                        if (cross >= 0.70) tangentPairs++;
                    }

                    pairs++;
                }
            }
        }

        double coherence = pairs == 0 ? 0.0 : normalCoherence / pairs;
        double tangent = pairs == 0 ? 0.0 : tangentAlignment / pairs;
        double tangentPercent = pairs == 0
                ? 0.0 : tangentPairs * 100.0 / pairs;

        System.out.printf(
                "%s T=%.2f | active=%d (%.2f%%)%n",
                name, threshold, count,
                count * 100.0 / values.length
        );

        printComponents("4-connected", four);
        printComponents("8-connected", eight);

        System.out.printf(
                "  Neighbor pairs=%d | normal coherence=%.4f"
                        + " | tangent alignment=%.4f"
                        + " | tangent-like pairs=%.2f%%%n",
                pairs, coherence, tangent, tangentPercent
        );
    }

    private static Components components(boolean[] active, boolean diagonal) {
        boolean[] visited = new boolean[active.length];
        int[] queue = new int[active.length];

        int componentCount = 0;
        int largest = 0;
        int largestSpanX = 0;
        int largestSpanZ = 0;
        double largestAspect = 0.0;

        int[] dx = diagonal ? DX8 : DX4;
        int[] dz = diagonal ? DZ8 : DZ4;

        for (int start = 0; start < active.length; start++) {
            if (!active[start] || visited[start]) continue;

            componentCount++;
            int head = 0;
            int tail = 0;
            queue[tail++] = start;
            visited[start] = true;

            int minX = GRID, maxX = -1;
            int minZ = GRID, maxZ = -1;

            double sumX = 0.0, sumZ = 0.0;
            double sumXX = 0.0, sumZZ = 0.0, sumXZ = 0.0;

            while (head < tail) {
                int current = queue[head++];
                int x = current % GRID;
                int z = current / GRID;

                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minZ = Math.min(minZ, z);
                maxZ = Math.max(maxZ, z);

                sumX += x;
                sumZ += z;
                sumXX += x * (double) x;
                sumZZ += z * (double) z;
                sumXZ += x * (double) z;

                for (int d = 0; d < dx.length; d++) {
                    int xx = x + dx[d];
                    int zz = z + dz[d];

                    if (xx < 0 || xx >= GRID || zz < 0 || zz >= GRID) {
                        continue;
                    }

                    int next = zz * GRID + xx;
                    if (active[next] && !visited[next]) {
                        visited[next] = true;
                        queue[tail++] = next;
                    }
                }
            }

            if (tail > largest) {
                largest = tail;
                largestSpanX = maxX - minX + 1;
                largestSpanZ = maxZ - minZ + 1;

                double meanX = sumX / tail;
                double meanZ = sumZ / tail;
                double varX = sumXX / tail - meanX * meanX;
                double varZ = sumZZ / tail - meanZ * meanZ;
                double cov = sumXZ / tail - meanX * meanZ;

                double discriminant = Math.sqrt(
                        Math.max(0.0,
                                (varX - varZ) * (varX - varZ)
                                        + 4.0 * cov * cov)
                );

                double lambdaMax = Math.max(
                        0.0, (varX + varZ + discriminant) * 0.5
                );
                double lambdaMin = Math.max(
                        1.0e-9, (varX + varZ - discriminant) * 0.5
                );

                largestAspect = Math.sqrt(lambdaMax / lambdaMin);
            }
        }

        return new Components(
                componentCount, largest,
                largestSpanX, largestSpanZ, largestAspect
        );
    }

    private static void printComponents(String label, Components c) {
        System.out.printf(
                "  %s | components=%d | largest=%d"
                        + " | span=%dx%d | PCA aspect=%.2f%n",
                label, c.count, c.largest,
                c.spanX, c.spanZ, c.aspect
        );
    }

    private record Components(
            int count,
            int largest,
            int spanX,
            int spanZ,
            double aspect
    ) {}
}