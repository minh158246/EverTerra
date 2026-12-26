package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyConfig;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

public final class ContinentalRawDiagnostics {

    private static final int WIDTH = 1200;
    private static final int HEIGHT = 1200;
    private static final int STEP = 30_000;

    private static final long SEED = 123456789L;

    public static void main(String[] args) throws IOException {
        ContinentalGenerator generator =
                new ContinentalGenerator(
                        SEED,
                        GeographyConfig.defaults()
                );

        BufferedImage image = new BufferedImage(
                WIDTH,
                HEIGHT,
                BufferedImage.TYPE_BYTE_GRAY
        );

        File directory = new File("continental-diagnostics");
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("Cannot create output directory");
        }

        File csvFile = new File(directory, "continental-raw.csv");
        File pngFile = new File(directory, "continental-raw.png");

        long landCount = 0;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        double sum = 0.0;

        try (BufferedWriter writer =
                     new BufferedWriter(new FileWriter(csvFile))) {

            writer.write("# seed=" + SEED
                    + ",width=" + WIDTH
                    + ",height=" + HEIGHT
                    + ",stepBlocks=" + STEP
                    + ",originX=" + (-WIDTH / 2 * STEP)
                    + ",originZ=" + (-HEIGHT / 2 * STEP));
            writer.newLine();

            for (int z = 0; z < HEIGHT; z++) {
                for (int x = 0; x < WIDTH; x++) {
                    int blockX = (x - WIDTH / 2) * STEP;
                    int blockZ = (z - HEIGHT / 2) * STEP;

                    double value = generator.sample(blockX, blockZ);

                    if (x > 0) {
                        writer.write(',');
                    }

                    writer.write(Double.toString(value));

                    int gray = (int) Math.round(
                            (value + 1.0) * 127.5
                    );

                    int rgb = (gray << 16) | (gray << 8) | gray;
                    image.setRGB(x, z, rgb);

                    if (value > 0.0) {
                        landCount++;
                    }

                    min = Math.min(min, value);
                    max = Math.max(max, value);
                    sum += value;
                }

                writer.newLine();
            }
        }

        ImageIO.write(image, "png", pngFile);

        long total = (long) WIDTH * HEIGHT;

        System.out.println("RAW DATA EXPORTED");
        System.out.println("Seed: " + SEED);
        System.out.println("Dimensions: " + WIDTH + " x " + HEIGHT);
        System.out.println("Sampling interval: " + STEP + " blocks");
        System.out.println("Land ratio: "
                + (100.0 * landCount / total) + "%");
        System.out.println("Ocean ratio: "
                + (100.0 * (total - landCount) / total) + "%");
        System.out.println("Minimum influence: " + min);
        System.out.println("Maximum influence: " + max);
        System.out.println("Mean influence: " + (sum / total));
        System.out.println("CSV: " + csvFile.getAbsolutePath());
        System.out.println("PNG: " + pngFile.getAbsolutePath());
    }
}