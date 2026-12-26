package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyConfig;

public final class ContinentalDiagnosticsCheck {

    public static void main(String[] args) {
        ContinentalGenerator generator =
                new ContinentalGenerator(
                        123456789L,
                        GeographyConfig.defaults()
                );

        int[][] points = {
                {0, 0},
                {30000, 30000},
                {-150000, 240000},
                {900000, -1200000},
                {-18000000, 18000000}
        };

        for (int[] point : points) {
            double normal = generator.sample(point[0], point[1]);

            ContinentalGenerator.DiagnosticsSample diagnostic =
                    generator.sampleDiagnostics(point[0], point[1]);

            double difference =
                    Math.abs(normal - diagnostic.influenceAfterWarp());

            System.out.println(
                    "Point=(" + point[0] + "," + point[1] + ")"
                    + " normal=" + normal
                    + " diagnostic=" + diagnostic.influenceAfterWarp()
                    + " difference=" + difference
            );

            if (difference != 0.0) {
                throw new IllegalStateException(
                        "Diagnostics changed the generated result!"
                );
            }
        }

        System.out.println("DIAGNOSTICS CHECK PASSED");
    }
}