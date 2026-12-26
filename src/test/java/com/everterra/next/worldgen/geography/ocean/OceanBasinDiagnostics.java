package com.everterra.next.worldgen.geography.ocean;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographySeed;

public final class OceanBasinDiagnostics {

    private static final long[] SEEDS = {
            123456789L,
            987654321L,
            20261112L
    };

    private static final int GRID_SIZE = 481;
    private static final int STEP_BLOCKS = 50_000;
    private static final int MAP_STRIDE = 4;

    private OceanBasinDiagnostics() {}

    public static void main(String[] args) {
        GeographyConfig config = new GeographyConfig(
                6000.0, 9000.0, 500.0, 200.0, 150.0, 0.35
        );

        System.out.println("========== OCEAN BASIN DIAGNOSTICS ==========");
        System.out.println("Grid: " + GRID_SIZE + " x " + GRID_SIZE);
        System.out.println("Analysis spacing: " + STEP_BLOCKS / 1000 + " km");
        System.out.println("Map display spacing: "
                + STEP_BLOCKS * MAP_STRIDE / 1000 + " km");
        System.out.println("Area: 24000 x 24000 km");

        OceanBasinGenerator.Sample[][] baseline = null;

        for (long worldSeed : SEEDS) {
            long oceanSeed = new GeographySeed(worldSeed).oceanSeed();

            OceanBasinGenerator generator =
                    new OceanBasinGenerator(oceanSeed, config);

            TectonicPlateGenerator tectonic =
                    new TectonicPlateGenerator(
                            oceanSeed ^ 0x6A09E667F3BCC909L,
                            config.oceanBasinSizeKm() * 1000.0 * 0.62
                    );

            OceanBasinGenerator.Sample[][] samples =
                    new OceanBasinGenerator.Sample[GRID_SIZE][GRID_SIZE];

            boolean[][] ridgeActive = new boolean[GRID_SIZE][GRID_SIZE];
            boolean[][] trenchActive = new boolean[GRID_SIZE][GRID_SIZE];

            double basinSum = 0;
            double depthSum = 0;
            double abyssalSum = 0;
            double ridgeSum = 0;
            double trenchSum = 0;

            double boundarySum = 0;
            double transformSum = 0;

            int abyssalCount = 0;
            int ridgeCount = 0;
            int trenchCount = 0;
            int boundaryCount = 0;
            int transformCount = 0;

            double minDepth = Double.POSITIVE_INFINITY;
            double maxDepth = Double.NEGATIVE_INFINITY;

            for (int z = 0; z < GRID_SIZE; z++) {
                for (int x = 0; x < GRID_SIZE; x++) {
                    int blockX = (x - GRID_SIZE / 2) * STEP_BLOCKS;
                    int blockZ = (z - GRID_SIZE / 2) * STEP_BLOCKS;

                    OceanBasinGenerator.Sample sample =
                            generator.sample(blockX, blockZ);

                    TectonicPlateGenerator.Sample tectonicSample =
                            tectonic.sample(blockX, blockZ);

                    samples[z][x] = sample;

                    basinSum += sample.basinStructure();
                    depthSum += sample.depthFactor();
                    abyssalSum += sample.abyssalPlainFactor();
                    ridgeSum += sample.ridgeFactor();
                    trenchSum += sample.trenchFactor();

                    boundarySum += tectonicSample.boundaryFactor();
                    transformSum += tectonicSample.transformFactor();

                    if (sample.abyssalPlainFactor() >= 0.60) {
                        abyssalCount++;
                    }

                    if (sample.ridgeFactor() >= 0.50) {
                        ridgeCount++;
                        ridgeActive[z][x] = true;
                    }

                    if (sample.trenchFactor() >= 0.50) {
                        trenchCount++;
                        trenchActive[z][x] = true;
                    }

                    if (tectonicSample.boundaryFactor() >= 0.50) {
                        boundaryCount++;
                    }

                    if (tectonicSample.transformFactor() >= 0.50) {
                        transformCount++;
                    }

                    minDepth = Math.min(minDepth, sample.depthFactor());
                    maxDepth = Math.max(maxDepth, sample.depthFactor());
                }
            }

            int total = GRID_SIZE * GRID_SIZE;

            System.out.println();
            System.out.println("----- WORLD SEED " + worldSeed + " -----");

            System.out.printf("Mean basin structure: %.4f%n", basinSum / total);
            System.out.printf("Mean depth factor:    %.4f%n", depthSum / total);
            System.out.printf("Depth range:          %.4f .. %.4f%n",
                    minDepth, maxDepth);
            System.out.printf("Mean abyssal factor:  %.4f%n", abyssalSum / total);
            System.out.printf("Mean ridge factor:    %.4f%n", ridgeSum / total);
            System.out.printf("Mean trench factor:   %.4f%n", trenchSum / total);

            System.out.printf("Abyssal coverage:     %.2f%%%n",
                    100.0 * abyssalCount / total);
            System.out.printf("Ridge coverage:       %.2f%%%n",
                    100.0 * ridgeCount / total);
            System.out.printf("Trench coverage:      %.2f%%%n",
                    100.0 * trenchCount / total);

            System.out.println();
            System.out.println("----- TECTONIC BOUNDARY ANALYSIS -----");

            System.out.printf("Mean boundary factor:  %.4f%n",
                    boundarySum / total);
            System.out.printf("Mean transform factor: %.4f%n",
                    transformSum / total);

            System.out.printf("Boundary coverage:     %.2f%%%n",
                    100.0 * boundaryCount / total);
            System.out.printf("Transform coverage:    %.2f%%%n",
                    100.0 * transformCount / total);

            System.out.println();
            System.out.println("----- SPATIAL CONTINUITY -----");

            printComponents("Ridge", ridgeActive, ridgeCount);
            printComponents("Trench", trenchActive, trenchCount);

            printMap(samples);

            if (baseline == null) {
                baseline = samples;
            } else {
                compareSeeds(baseline, samples);
            }

            verifyDeterminism(generator);
        }
    }

    private static void printComponents(
            String name,
            boolean[][] active,
            int activeCount
    ) {
        int total = GRID_SIZE * GRID_SIZE;
        boolean[][] visited = new boolean[GRID_SIZE][GRID_SIZE];
        int[] queue = new int[total];

        int componentCount = 0;
        int largestComponent = 0;
        long componentSizeSum = 0;

        for (int z = 0; z < GRID_SIZE; z++) {
            for (int x = 0; x < GRID_SIZE; x++) {
                if (!active[z][x] || visited[z][x]) {
                    continue;
                }

                componentCount++;

                int head = 0;
                int tail = 0;

                queue[tail++] = z * GRID_SIZE + x;
                visited[z][x] = true;

                while (head < tail) {
                    int index = queue[head++];
                    int currentZ = index / GRID_SIZE;
                    int currentX = index % GRID_SIZE;

                    int[][] neighbors = {
                            {currentX - 1, currentZ},
                            {currentX + 1, currentZ},
                            {currentX, currentZ - 1},
                            {currentX, currentZ + 1}
                    };

                    for (int[] neighbor : neighbors) {
                        int nx = neighbor[0];
                        int nz = neighbor[1];

                        if (nx < 0 || nx >= GRID_SIZE
                                || nz < 0 || nz >= GRID_SIZE) {
                            continue;
                        }

                        if (active[nz][nx] && !visited[nz][nx]) {
                            visited[nz][nx] = true;
                            queue[tail++] = nz * GRID_SIZE + nx;
                        }
                    }
                }

                componentSizeSum += tail;
                largestComponent = Math.max(largestComponent, tail);
            }
        }

        System.out.println(name + " components (4-neighbor): "
                + componentCount);

        if (componentCount > 0) {
            System.out.printf("  Largest component:       %d cells%n",
                    largestComponent);
            System.out.printf("  Largest / active cells:  %.2f%%%n",
                    100.0 * largestComponent / activeCount);
            System.out.printf("  Mean component size:     %.2f cells%n",
                    (double) componentSizeSum / componentCount);
        } else {
            System.out.println("  No active components.");
        }
    }

    private static void printMap(
            OceanBasinGenerator.Sample[][] samples
    ) {
        System.out.println();
        System.out.println("----- BASIN MAP -----");
        System.out.println("North (+Z) at top; west (-X) at left");
        System.out.println("Display spacing: "
                + STEP_BLOCKS * MAP_STRIDE / 1000 + " km");
        System.out.println("V = trench, ^ = ridge, . = abyssal, ~ = other");

        for (int z = GRID_SIZE - 1; z >= 0; z -= MAP_STRIDE) {
            StringBuilder line = new StringBuilder();

            for (int x = 0; x < GRID_SIZE; x += MAP_STRIDE) {
                OceanBasinGenerator.Sample sample = samples[z][x];

                char symbol;

                if (sample.trenchFactor() >= 0.50) {
                    symbol = 'V';
                } else if (sample.ridgeFactor() >= 0.50) {
                    symbol = '^';
                } else if (sample.abyssalPlainFactor() >= 0.60) {
                    symbol = '.';
                } else {
                    symbol = '~';
                }

                line.append(symbol);
            }

            System.out.println(line);
        }
    }

    private static void compareSeeds(
            OceanBasinGenerator.Sample[][] baseline,
            OceanBasinGenerator.Sample[][] current
    ) {
        int different = 0;
        int total = GRID_SIZE * GRID_SIZE;

        for (int z = 0; z < GRID_SIZE; z++) {
            for (int x = 0; x < GRID_SIZE; x++) {
                if (!baseline[z][x].equals(current[z][x])) {
                    different++;
                }
            }
        }

        System.out.printf(
                "Seed variation against first seed: %d/%d (%.2f%%)%n",
                different, total, 100.0 * different / total
        );
    }

    private static void verifyDeterminism(
            OceanBasinGenerator generator
    ) {
        int[][] points = {
                {0, 0},
                {1_000_000, -2_000_000},
                {-12_000_000, 8_000_000},
                {24_000_000, -24_000_000}
        };

        boolean passed = true;

        for (int[] point : points) {
            var first = generator.sample(point[0], point[1]);
            var second = generator.sample(point[0], point[1]);

            if (!first.equals(second)) {
                passed = false;
                break;
            }
        }

        System.out.println("Determinism: " + (passed ? "PASS" : "FAIL"));
    }
}