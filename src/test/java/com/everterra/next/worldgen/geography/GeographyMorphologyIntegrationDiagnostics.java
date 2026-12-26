package com.everterra.next.worldgen.geography;

import com.everterra.next.worldgen.geography.continental.ContinentalGenerator;
import com.everterra.next.worldgen.geography.ocean.OceanBasinGenerator;

import java.util.Locale;

public final class GeographyMorphologyIntegrationDiagnostics {

    private static final int GRID = 321;
    private static final int STEP = 100_000;

    private static final long[] SEEDS = {
            123456789L, 987654321L, 20261112L
    };

    private GeographyMorphologyIntegrationDiagnostics() {}

    public static void main(String[] args) {
        Locale.setDefault(Locale.US);

        GeographyConfig config = new GeographyConfig(
                6000.0, 9000.0, 500.0, 200.0, 150.0, 0.35
        );

        System.out.println("========== GEOGRAPHY MORPHOLOGY INTEGRATION ==========");
        System.out.println("Grid: " + GRID + " x " + GRID);
        System.out.println("Spacing: " + STEP / 1000 + " km");
        System.out.println("Area: 32000 x 32000 km");

        for (long worldSeed : SEEDS) {
            scan(worldSeed, config);
        }

        System.out.println();
        System.out.println("GEOGRAPHY MORPHOLOGY INTEGRATION: COMPLETE");
    }

    private static void scan(long worldSeed, GeographyConfig config) {
        GeographySeed seeds = new GeographySeed(worldSeed);

        ContinentalGenerator continental =
                new ContinentalGenerator(seeds.continentalSeed(), config);

        OceanBasinGenerator ocean =
                new OceanBasinGenerator(seeds.oceanSeed(), config);

        long[] counts = new long[3];
        double[] ridgeSum = new double[3];
        double[] trenchSum = new double[3];
        double[] ridgeMax = new double[3];
        double[] trenchMax = new double[3];
        long[] strongRidges = new long[3];
        long[] strongTrenches = new long[3];

        long coastlineTransitions = 0;
        int previousRegion = -1;

        for (int z = 0; z < GRID; z++) {
            int bz = (z - GRID / 2) * STEP;

            for (int x = 0; x < GRID; x++) {
                int bx = (x - GRID / 2) * STEP;

                double c = continental.sample(bx, bz);
                OceanBasinGenerator.Sample feature = ocean.sample(bx, bz);

                int region = c >= 0.0 ? 0 : c > -0.35 ? 1 : 2;

                counts[region]++;
                ridgeSum[region] += feature.ridgeFactor();
                trenchSum[region] += feature.trenchFactor();

                ridgeMax[region] = Math.max(
                        ridgeMax[region], feature.ridgeFactor()
                );
                trenchMax[region] = Math.max(
                        trenchMax[region], feature.trenchFactor()
                );

                if (feature.ridgeFactor() >= 0.25) {
                    strongRidges[region]++;
                }
                if (feature.trenchFactor() >= 0.25) {
                    strongTrenches[region]++;
                }

                if (x > 0 && region != previousRegion) {
                    coastlineTransitions++;
                }
                previousRegion = region;
            }
        }

        System.out.println();
        System.out.println("----- WORLD SEED " + worldSeed + " -----");

        String[] names = {"LAND", "SHALLOW OCEAN", "DEEP OCEAN"};

        for (int i = 0; i < 3; i++) {
            double n = Math.max(1, counts[i]);

            System.out.printf(
                    "%-14s points=%6d | ridge mean=%.4f max=%.4f strong=%d"
                            + " | trench mean=%.4f max=%.4f strong=%d%n",
                    names[i], counts[i],
                    ridgeSum[i] / n, ridgeMax[i], strongRidges[i],
                    trenchSum[i] / n, trenchMax[i], strongTrenches[i]
            );
        }

        System.out.println("Horizontal region transitions: "
                + coastlineTransitions);

        System.out.println();
        System.out.println("COMBINED MAP (north at top)");
        System.out.println("# land | s shallow ocean | V trench | ^ ridge | . abyssal | ~ other");

        for (int z = GRID - 1; z >= 0; z -= 4) {
            StringBuilder line = new StringBuilder();

            for (int x = 0; x < GRID; x += 4) {
                int bx = (x - GRID / 2) * STEP;
                int bz = (z - GRID / 2) * STEP;

                double c = continental.sample(bx, bz);
                OceanBasinGenerator.Sample feature = ocean.sample(bx, bz);

                char symbol;

                if (c >= 0.0) {
                    symbol = '#';
                } else if (c > -0.35) {
                    symbol = 's';
                } else if (feature.trenchFactor() >= 0.25) {
                    symbol = 'V';
                } else if (feature.ridgeFactor() >= 0.25) {
                    symbol = '^';
                } else if (feature.abyssalPlainFactor() >= 0.60) {
                    symbol = '.';
                } else {
                    symbol = '~';
                }

                line.append(symbol);
            }

            System.out.println(line);
        }
    }
}