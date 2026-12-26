package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyConfig;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

public final class ContinentalWarpMapComparison {

    private static final int WIDTH = 1201;
    private static final int HEIGHT = 601;
    private static final int STEP = 100_000;

    private static final double[] STRENGTHS = {
            1.0, 0.8, 0.7, 0.6
    };

    public static void main(String[] args) throws Exception {

        long seed = args.length > 0
                ? Long.parseLong(args[0])
                : 123456789L;

        ContinentalGenerator generator = new ContinentalGenerator(
                seed,
                GeographyConfig.defaults()
        );

        File directory = new File("continental-warp-map-comparison");

        if (!directory.exists() && !directory.mkdirs()) {
            throw new IllegalStateException("Cannot create output directory");
        }

        System.out.println("=== CONTINENTAL WARP MAP COMPARISON ===");
        System.out.println("Seed: " + seed);
        System.out.println("Resolution: 100 km per pixel");

        for (double strength : STRENGTHS) {

            BufferedImage image = new BufferedImage(
                    WIDTH,
                    HEIGHT,
                    BufferedImage.TYPE_INT_RGB
            );

            for (int row = 0; row < HEIGHT; row++) {

                int z = (row - HEIGHT / 2) * STEP;

                for (int column = 0; column < WIDTH; column++) {

                    int x = (column - WIDTH / 2) * STEP;

                    double influence = generator.sampleDiagnostics(
                            x, z, strength
                    ).influenceAfterWarp();

                    int gray = (int) Math.round(
                            (influence + 1.0) * 127.5
                    );

                    gray = Math.max(0, Math.min(255, gray));

                    int rgb = (gray << 16) | (gray << 8) | gray;

                    image.setRGB(column, row, rgb);
                }
            }

            String filename = String.format(
                    "warp_%.1f.png",
                    strength
            );

            File output = new File(directory, filename);

            ImageIO.write(image, "png", output);

            System.out.println("Created: " + output.getAbsolutePath());
        }

        System.out.println("MAP COMPARISON COMPLETE");
    }
}