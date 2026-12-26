package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyEngine;

public final class ContinentalMapDiagnostics {

    private static final int WIDTH = 241;
    private static final int HEIGHT = 241;
    private static final int STEP = 150_000;

    private ContinentalMapDiagnostics() {
    }

    public static void main(String[] args) {
        long seed = 123456789L;

        GeographyEngine engine = new GeographyEngine(seed);

        System.out.println("=== CONTINENTAL MAP ===");
        System.out.println("Seed: " + seed);
        System.out.println("Map size: "
                + ((WIDTH - 1) * STEP / 1000) + " x "
                + ((HEIGHT - 1) * STEP / 1000) + " km");
        System.out.println();
        System.out.println("Legend:");
        System.out.println("# = Strong continental influence");
        System.out.println("+ = Continental influence");
        System.out.println(". = Weak continental influence");
        System.out.println("~ = Strong oceanic influence");
        System.out.println();

        for (int row = 0; row < HEIGHT; row++) {
            int z = (row - HEIGHT / 2) * STEP;

            StringBuilder line = new StringBuilder();

            for (int column = 0; column < WIDTH; column++) {
                int x = (column - WIDTH / 2) * STEP;

                double value = engine.sampleContinentalness(x, z);

                char symbol;

                if (value > 0.35) {
                    symbol = '#';
                } else if (value > 0.0) {
                    symbol = '+';
                } else if (value > -0.35) {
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