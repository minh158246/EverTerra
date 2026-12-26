package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyConfig;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

public final class ContinentalImageDiagnostics {

    private static final int WIDTH = 1200;
    private static final int HEIGHT = 1200;

    private static final int STEP = 30_000;

    private static final long SEED = 123456789L;

    public static void main(String[] args) throws Exception {
        ContinentalGenerator generator =
                new ContinentalGenerator(
                        SEED,
                        GeographyConfig.defaults()
                );

        BufferedImage image = new BufferedImage(
                WIDTH,
                HEIGHT,
                BufferedImage.TYPE_INT_RGB
        );

        for (int z = 0; z < HEIGHT; z++) {
            for (int x = 0; x < WIDTH; x++) {
                int blockX = (x - WIDTH / 2) * STEP;
                int blockZ = (z - HEIGHT / 2) * STEP;

                double value = generator.sample(blockX, blockZ);

                image.setRGB(x, z, color(value));
            }
        }

        File output = new File("continental-map.png");

        ImageIO.write(image, "png", output);

        System.out.println("Image exported: " + output.getAbsolutePath());
        System.out.println("Seed: " + SEED);
        System.out.println("Map size: "
                + ((WIDTH - 1) * STEP / 1000)
                + " x "
                + ((HEIGHT - 1) * STEP / 1000)
                + " km");
    }

    private static int color(double value) {
        if (value > 0.0) {
            int green = (int) (100 + Math.min(1.0, value) * 100);
            return (35 << 16) | (green << 8) | 35;
        }

        int blue = (int) (90 + Math.min(1.0, -value) * 100);
        return (15 << 16) | (45 << 8) | blue;
    }
}