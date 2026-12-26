import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

public class TerrainSlopeAsciiViewer {
    static int rgb(int r, int g, int b) {
        return (r << 16) | (g << 8) | b;
    }

    static int rampColor(int step) {
        double t = step / 250.0;

        if (t < 0.5) {
            double u = t * 2.0;
            return rgb(
                (int)Math.round(25 + (235 - 25) * u),
                (int)Math.round(65 + (205 - 65) * u),
                (int)Math.round(140 + (85 - 140) * u)
            );
        }

        double u = (t - 0.5) * 2.0;
        return rgb(
            (int)Math.round(235 + (175 - 235) * u),
            (int)Math.round(205 + (40 - 205) * u),
            (int)Math.round(85 + (35 - 85) * u)
        );
    }

    static double decodeSlope(int pixel) {
        int bestDistance = Integer.MAX_VALUE;
        int bestStep = 0;

        int r = (pixel >> 16) & 255;
        int g = (pixel >> 8) & 255;
        int b = pixel & 255;

        for (int i = 0; i <= 250; i++) {
            int c = rampColor(i);

            int dr = r - ((c >> 16) & 255);
            int dg = g - ((c >> 8) & 255);
            int db = b - (c & 255);

            int distance = dr * dr + dg * dg + db * db;

            if (distance < bestDistance) {
                bestDistance = distance;
                bestStep = i;
            }
        }

        // Bỏ pixel không thuộc thang màu độ dốc.
        if (bestDistance > 55 * 55) return -1.0;

        return bestStep / 10.0;
    }

    static char symbol(double slope) {
        if (slope < 1.0) return '.';
        if (slope < 2.0) return ':';
        if (slope < 4.0) return '+';
        if (slope < 7.0) return '*';
        if (slope < 10.0) return '#';
        if (slope < 15.0) return '%';
        return 'A';
    }

    static void printMap(File file) throws Exception {
        BufferedImage image = ImageIO.read(file);

        if (image == null) {
            throw new IllegalArgumentException("Cannot read " + file);
        }

        int outputWidth = 100;
        int outputHeight = 50;

        System.out.println();
        System.out.println("==================================================");
        System.out.println(file.getName());
        System.out.println("==================================================");

        for (int row = 0; row < outputHeight; row++) {
            StringBuilder line = new StringBuilder();

            int y0 = row * image.getHeight() / outputHeight;
            int y1 = (row + 1) * image.getHeight() / outputHeight;

            for (int col = 0; col < outputWidth; col++) {
                int x0 = col * image.getWidth() / outputWidth;
                int x1 = (col + 1) * image.getWidth() / outputWidth;

                double sum = 0.0;
                int count = 0;

                for (int y = y0; y < y1; y++) {
                    for (int x = x0; x < x1; x++) {
                        double slope = decodeSlope(image.getRGB(x, y));

                        if (slope >= 0.0) {
                            sum += slope;
                            count++;
                        }
                    }
                }

                int area = (x1 - x0) * (y1 - y0);

                if (count < area * 0.15) {
                    line.append(' ');
                } else {
                    line.append(symbol(sum / count));
                }
            }

            System.out.println(line);
        }
    }

    public static void main(String[] args) throws Exception {
        for (String arg : args) {
            printMap(new File(arg));
        }

        System.out.println();
        System.out.println("LEGEND:");
        System.out.println("Blank = no slope data");
        System.out.println(". < 1 deg | : 1-2 deg | + 2-4 deg");
        System.out.println("* 4-7 deg | # 7-10 deg | % 10-15 deg");
        System.out.println("A >= 15 deg");
    }
}