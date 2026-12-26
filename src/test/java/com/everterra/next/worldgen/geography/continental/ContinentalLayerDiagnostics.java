package com.everterra.next.worldgen.geography.continental;

import com.everterra.next.worldgen.geography.GeographyConfig;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

public final class ContinentalLayerDiagnostics {

    private static final int WIDTH = 600;
    private static final int HEIGHT = 600;
    private static final int STEP = 60_000;
    private static final long SEED = 123456789L;

    private static final String[] FIELDS = {
            "macro_before",
            "regional_before",
            "detail_before",
            "macro_after",
            "regional_after",
            "detail_after",
            "warp_x_km",
            "warp_z_km",
            "field_before",
            "field_after",
            "influence_before",
            "influence_after"
    };

    public static void main(String[] args) throws IOException {
        ContinentalGenerator generator =
                new ContinentalGenerator(
                        SEED,
                        GeographyConfig.defaults()
                );

        File directory = new File("continental-layer-diagnostics");

        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("Cannot create output directory");
        }

        BufferedImage[] images = new BufferedImage[FIELDS.length];

        for (int i = 0; i < images.length; i++) {
            images[i] = new BufferedImage(
                    WIDTH,
                    HEIGHT,
                    BufferedImage.TYPE_BYTE_GRAY
            );
        }

        File csv = new File(directory, "continental-layers.csv");

        double[] minimum = new double[FIELDS.length];
        double[] maximum = new double[FIELDS.length];
        double[] sum = new double[FIELDS.length];

        java.util.Arrays.fill(minimum, Double.POSITIVE_INFINITY);
        java.util.Arrays.fill(maximum, Double.NEGATIVE_INFINITY);

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(csv))) {
            writer.write("# seed=" + SEED
                    + ",width=" + WIDTH
                    + ",height=" + HEIGHT
                    + ",stepBlocks=" + STEP);
            writer.newLine();

            writer.write("x_km,z_km");

            for (String field : FIELDS) {
                writer.write("," + field);
            }

            writer.newLine();

            for (int z = 0; z < HEIGHT; z++) {
                for (int x = 0; x < WIDTH; x++) {
                    int blockX = (x - WIDTH / 2) * STEP;
                    int blockZ = (z - HEIGHT / 2) * STEP;

                    ContinentalGenerator.DiagnosticsSample d =
                            generator.sampleDiagnostics(blockX, blockZ);

                    double[] values = {
                            d.macroBeforeWarp(),
                            d.regionalBeforeWarp(),
                            d.detailBeforeWarp(),
                            d.macroAfterWarp(),
                            d.regionalAfterWarp(),
                            d.detailAfterWarp(),
                            d.warpXBlocks() / 1000.0,
                            d.warpZBlocks() / 1000.0,
                            d.fieldBeforeWarp(),
                            d.fieldAfterWarp(),
                            d.influenceBeforeWarp(),
                            d.influenceAfterWarp()
                    };

                    writer.write((blockX / 1000.0) + ","
                            + (blockZ / 1000.0));

                    for (int i = 0; i < values.length; i++) {
                        double value = values[i];

                        writer.write("," + Double.toString(value));

                        minimum[i] = Math.min(minimum[i], value);
                        maximum[i] = Math.max(maximum[i], value);
                        sum[i] += value;

                        double normalized;

                        if (i == 6 || i == 7) {
                            normalized = 0.5 + 0.5 * Math.tanh(value / 1000.0);
                        } else {
                            normalized = (value + 1.0) * 0.5;
                        }

                        int gray = (int) Math.round(
                                Math.max(0.0, Math.min(1.0, normalized)) * 255.0
                        );

                        int rgb = (gray << 16) | (gray << 8) | gray;
                        images[i].setRGB(x, z, rgb);
                    }

                    writer.newLine();
                }
            }
        }

        for (int i = 0; i < FIELDS.length; i++) {
            File png = new File(
                    directory,
                    FIELDS[i] + ".png"
            );

            ImageIO.write(images[i], "png", png);

            long total = (long) WIDTH * HEIGHT;

            System.out.println(
                    FIELDS[i]
                    + " | min=" + minimum[i]
                    + " | max=" + maximum[i]
                    + " | mean=" + (sum[i] / total)
            );
        }

        System.out.println("CSV: " + csv.getAbsolutePath());
        System.out.println("OUTPUT: " + directory.getAbsolutePath());
        System.out.println("LAYER EXPORT COMPLETE");
    }
}