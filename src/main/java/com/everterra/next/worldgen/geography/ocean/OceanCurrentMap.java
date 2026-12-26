package com.everterra.next.worldgen.geography.ocean;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Exports the same surface velocities used by players and water rendering. */
public final class OceanCurrentMap {
    private static final int WIDTH = 1_120;
    private static final int HEIGHT = 680;
    private static final int LEFT = 34;
    private static final int TOP = 70;
    private static final int MAP_WIDTH = 1_052;
    private static final int MAP_HEIGHT = 540;
    private static final int CELL = 5;
    private static final Color BACKGROUND = new Color(12, 26, 39);
    private static final Color TEXT = new Color(221, 239, 240);
    private static final Color WARM = new Color(255, 150, 105);
    private static final Color COLD = new Color(105, 214, 248);
    private static final Color NEUTRAL = new Color(191, 229, 209);

    private OceanCurrentMap() {}

    public static void write(Path target, OceanCirculation model, long seed, int centerX, int centerZ,
                             int blocksPerPixel) throws IOException {
        var image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(BACKGROUND);
            graphics.fillRect(0, 0, WIDTH, HEIGHT);
            drawTerrain(graphics, model, centerX, centerZ, blocksPerPixel);
            graphics.setClip(LEFT, TOP, MAP_WIDTH, MAP_HEIGHT);
            drawCurrents(graphics, model, centerX, centerZ, blocksPerPixel);
            graphics.setClip(null);
            drawLabels(graphics, seed, centerX, centerZ, blocksPerPixel);
        } finally {
            graphics.dispose();
        }
        Files.createDirectories(target.toAbsolutePath().getParent());
        var temporary = Files.createTempFile(target.toAbsolutePath().getParent(), "ocean-currents-", ".png");
        try {
            ImageIO.write(image, "png", temporary.toFile());
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void drawTerrain(Graphics2D g, OceanCirculation model, int centerX, int centerZ, int scale) {
        for (int row = 0; row < MAP_HEIGHT; row += CELL) {
            int z = centerZ + (row + CELL / 2 - MAP_HEIGHT / 2) * scale;
            for (int col = 0; col < MAP_WIDTH; col += CELL) {
                int x = centerX + (col + CELL / 2 - MAP_WIDTH / 2) * scale;
                double depth = model.depth(x, z);
                if (depth <= 0) {
                    double height = Math.clamp(-depth / 210, 0, 1);
                    g.setColor(new Color(62 + (int) (height * 64), 81 + (int) (height * 49),
                            67 + (int) (height * 36)));
                } else {
                    double shelf = 1 - Math.clamp(depth / 95, 0, 1);
                    g.setColor(new Color(13 + (int) (shelf * 17), 51 + (int) (shelf * 46),
                            78 + (int) (shelf * 40)));
                }
                g.fillRect(LEFT + col, TOP + row, Math.min(CELL, MAP_WIDTH - col), CELL);
            }
        }
    }

    private static void drawCurrents(Graphics2D g, OceanCirculation model, int centerX, int centerZ, int scale) {
        for (int row = 18; row < MAP_HEIGHT; row += 24) {
            for (int col = 18 + (row % 48 == 18 ? 0 : 12); col < MAP_WIDTH; col += 24) {
                double x = centerX + (col - MAP_WIDTH / 2) * (double) scale;
                double z = centerZ + (row - MAP_HEIGHT / 2) * (double) scale;
                var flow = model.sample(x, z);
                double speed = flow.speed();
                if (speed < 0.010) {
                    continue;
                }
                g.setColor(switch (flow.band()) {
                    case WARM -> WARM;
                    case COLD -> COLD;
                    case NEUTRAL -> NEUTRAL;
                });
                g.setStroke(new BasicStroke((float) (0.9 + speed * 9), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                drawArrow(g, model, centerX, centerZ, scale, x, z, 9 + 165 * speed);
            }
        }
    }

    private static void drawArrow(Graphics2D g, OceanCirculation model, int centerX, int centerZ,
                                  int scale, double x, double z, double length) {
        var path = new Path2D.Double();
        path.moveTo(pixelX(x, centerX, scale), pixelY(z, centerZ, scale));
        double dx = 0;
        double dz = 0;
        int steps = 0;
        // Advance in short steps so a curved arrow cannot cut across an island.
        int count = (int) Math.ceil(length / 3);
        for (int i = 0; i < count; i++) {
            var flow = model.sample(x, z);
            double speed = flow.speed();
            if (speed < 0.006) {
                break;
            }
            double nextDx = flow.vx() / speed;
            double nextDz = flow.vz() / speed;
            double step = scale * length / count;
            double nextX = x + nextDx * step;
            double nextZ = z + nextDz * step;
            if (model.depth((int) Math.floor((x + nextX) / 2), (int) Math.floor((z + nextZ) / 2)) <= 0
                    || model.depth((int) Math.floor(nextX), (int) Math.floor(nextZ)) <= 0) {
                break;
            }
            dx = nextDx;
            dz = nextDz;
            x = nextX;
            z = nextZ;
            path.lineTo(pixelX(x, centerX, scale), pixelY(z, centerZ, scale));
            steps++;
        }
        if (steps < 2) {
            return;
        }
        g.draw(path);
        double px = pixelX(x, centerX, scale);
        double py = pixelY(z, centerZ, scale);
        var head = new Path2D.Double();
        head.moveTo(px - dx * 5 - dz * 2.5, py - dz * 5 + dx * 2.5);
        head.lineTo(px, py);
        head.lineTo(px - dx * 5 + dz * 2.5, py - dz * 5 - dx * 2.5);
        g.draw(head);
    }

    private static double pixelX(double worldX, int centerX, int scale) {
        return LEFT + MAP_WIDTH / 2.0 + (worldX - centerX) / scale;
    }

    private static double pixelY(double worldZ, int centerZ, int scale) {
        return TOP + MAP_HEIGHT / 2.0 + (worldZ - centerZ) / scale;
    }

    private static void drawLabels(Graphics2D g, long seed, int centerX, int centerZ, int scale) {
        g.setStroke(new BasicStroke(1));
        g.setColor(new Color(66, 111, 122));
        g.drawRect(LEFT, TOP, MAP_WIDTH, MAP_HEIGHT);
        g.setColor(TEXT);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 28));
        g.drawString("EverTerra ocean currents", LEFT, 44);
        g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        g.drawString("N ↑", WIDTH - 65, 44);
        g.drawString("Seed " + seed + "   Center X " + centerX + " Z " + centerZ
                + "   " + (scale * 100) + " blocks / 100 px", LEFT, HEIGHT - 25);
        drawLegend(g, WARM, "Warm transport", LEFT, HEIGHT - 46);
        drawLegend(g, COLD, "Cold transport", LEFT + 173, HEIGHT - 46);
        drawLegend(g, NEUTRAL, "Near local temperature", LEFT + 347, HEIGHT - 46);
    }

    private static void drawLegend(Graphics2D g, Color color, String label, int x, int y) {
        g.setColor(color);
        g.fillRect(x, y - 8, 14, 4);
        g.setColor(TEXT);
        g.drawString(label, x + 21, y);
    }
}
