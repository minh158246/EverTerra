package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Read-only diagnostic. Reconstructs the private plate-pair calculation
 * through reflection; does not modify production generator code.
 */
public final class TectonicBoundaryFieldDiagnostics {
    private static final long TARGET_SEED = 20261112L;
    private static final int CENTER_X = 334;
    private static final int CENTER_Z = 268;
    private static final int RADIUS = 8;
    private static final int GRID_SIZE = 481;
    private static final int STEP = 50_000;

    private TectonicBoundaryFieldDiagnostics() {}

    public static void main(String[] args) throws Exception {
        GeographyConfig config = GeographyConfig.defaults();
        GeographyEngine engine = new GeographyEngine(TARGET_SEED);
        long generatorSeed = engine.seeds().oceanSeed()
                ^ 0x6A09E667F3BCC909L;
        double plateScale = config.oceanBasinSizeKm() * 1000.0 * 0.62;
        TectonicPlateGenerator generator =
                new TectonicPlateGenerator(generatorSeed, plateScale);

        Class<?> generatorClass = TectonicPlateGenerator.class;
        Method createPlate = generatorClass.getDeclaredMethod(
                "createPlate", long.class, long.class);
        createPlate.setAccessible(true);

        Class<?> plateClass = Class.forName(
                "com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator$Plate");
        Method powerDistance = plateClass.getDeclaredMethod(
                "powerDistance", double.class, double.class);
        Method gradient = plateClass.getDeclaredMethod(
                "gradient", double.class, double.class);
        powerDistance.setAccessible(true);
        gradient.setAccessible(true);

        var centerXMethod = plateClass.getDeclaredMethod("centerX");
        var centerZMethod = plateClass.getDeclaredMethod("centerZ");
        var velocityXMethod = plateClass.getDeclaredMethod("velocityX");
        var velocityZMethod = plateClass.getDeclaredMethod("velocityZ");
        centerXMethod.setAccessible(true);
        centerZMethod.setAccessible(true);
        velocityXMethod.setAccessible(true);
        velocityZMethod.setAccessible(true);

        System.out.printf(
                "BOUNDARY FIELD DIAGNOSTICS | seed=%d | generatorSeed=%d"
                        + " | plateScale=%.3f | boundaryWidth=%.3f%n",
                TARGET_SEED, generatorSeed, plateScale, plateScale * 0.055);
        System.out.printf(
                "TARGET GRID=(%d,%d) BLOCK=(%d,%d), radius=%d%n",
                CENTER_X, CENTER_Z,
                (CENTER_X - GRID_SIZE / 2) * STEP,
                (CENTER_Z - GRID_SIZE / 2) * STEP, RADIUS);

        System.out.println("\nLegend: B=boundaryFactor, D=divergence, "
                + "M=divergentMotion, R=Ridge; N=boundary normal; "
                + "pair=nearest/second plate cell");

        List<Row> rows = new ArrayList<>();
        for (int z = CENTER_Z - RADIUS; z <= CENTER_Z + RADIUS; z++) {
            for (int x = CENTER_X - RADIUS; x <= CENTER_X + RADIUS; x++) {
                int blockX = (x - GRID_SIZE / 2) * STEP;
                int blockZ = (z - GRID_SIZE / 2) * STEP;
                TectonicPlateGenerator.Sample actual =
                        generator.sample(blockX, blockZ);

                double warpX = warp(blockX, blockZ, generatorSeed,
                        plateScale, true);
                double warpZ = warp(blockX, blockZ, generatorSeed,
                        plateScale, false);
                double warpedX = blockX + warpX * plateScale * 0.20;
                double warpedZ = blockZ + warpZ * plateScale * 0.20;

                long cellX = (long) Math.floor(warpedX / plateScale);
                long cellZ = (long) Math.floor(warpedZ / plateScale);

                Object nearest = null, second = null;
                double nearestPower = Double.POSITIVE_INFINITY;
                double secondPower = Double.POSITIVE_INFINITY;
                long nearestCellX = 0, nearestCellZ = 0;
                long secondCellX = 0, secondCellZ = 0;

                for (long dz = -2; dz <= 2; dz++) {
                    for (long dx = -2; dx <= 2; dx++) {
                        long cx = cellX + dx, cz = cellZ + dz;
                        Object plate = createPlate.invoke(generator, cx, cz);
                        double px = warpedX - (double) centerXMethod.invoke(plate);
                        double pz = warpedZ - (double) centerZMethod.invoke(plate);
                        double power = (double) powerDistance.invoke(plate, px, pz);
                        if (power < nearestPower) {
                            second = nearest;
                            secondPower = nearestPower;
                            secondCellX = nearestCellX;
                            secondCellZ = nearestCellZ;
                            nearest = plate;
                            nearestPower = power;
                            nearestCellX = cx;
                            nearestCellZ = cz;
                        } else if (power < secondPower) {
                            second = plate;
                            secondPower = power;
                            secondCellX = cx;
                            secondCellZ = cz;
                        }
                    }
                }

                double nox = warpedX - (double) centerXMethod.invoke(nearest);
                double noz = warpedZ - (double) centerZMethod.invoke(nearest);
                double sox = warpedX - (double) centerXMethod.invoke(second);
                double soz = warpedZ - (double) centerZMethod.invoke(second);
                double[] ng = (double[]) gradient.invoke(nearest, nox, noz);
                double[] sg = (double[]) gradient.invoke(second, sox, soz);
                double gx = sg[0] - ng[0], gz = sg[1] - ng[1];
                double gl = Math.hypot(gx, gz);

                double normalX, normalZ, boundaryDistance;
                if (gl > 1.0e-9) {
                    boundaryDistance = Math.abs(secondPower - nearestPower) / gl;
                    normalX = -gx / gl;
                    normalZ = -gz / gl;
                } else {
                    double dx = (double) centerXMethod.invoke(second)
                            - (double) centerXMethod.invoke(nearest);
                    double dz = (double) centerZMethod.invoke(second)
                            - (double) centerZMethod.invoke(nearest);
                    double length = Math.hypot(dx, dz);
                    boundaryDistance = Math.abs(secondPower - nearestPower)
                            / (2.0 * length);
                    normalX = dx / length;
                    normalZ = dz / length;
                }

                double boundary = 1.0 - smoothstep(
                        0.0, plateScale * 0.055, boundaryDistance);
                double rvx = (double) velocityXMethod.invoke(second)
                        - (double) velocityXMethod.invoke(nearest);
                double rvz = (double) velocityZMethod.invoke(second)
                        - (double) velocityZMethod.invoke(nearest);
                double divergence = rvx * normalX + rvz * normalZ;
                double motion = smoothstep(0.12, 0.90, divergence);
                double ridge = clamp01(boundary * motion);

                rows.add(new Row(x, z, actual.ridgeFactor(), boundary,
                        divergence, motion, ridge, normalX, normalZ,
                        boundaryDistance, nearestCellX, nearestCellZ,
                        secondCellX, secondCellZ));
            }
        }

        System.out.println("\n--- ROWS (x,z | actualRidge | B | D | M | reconstructedRidge"
                + " | normalX,Z | boundaryDistance | platePair) ---");
        for (Row r : rows) {
            System.out.printf(
                    "(%d,%d) | %.4f | %.4f | %+.4f | %.4f | %.4f"
                            + " | %+.3f,%+.3f | %.1f | (%d,%d)/(%d,%d)%n",
                    r.x, r.z, r.actualRidge, r.boundary, r.divergence,
                    r.motion, r.reconstructedRidge, r.nx, r.nz,
                    r.boundaryDistance, r.ncx, r.ncz, r.scx, r.scz);
        }

        System.out.println("\n--- CENTER CROSS ---");
        rows.stream().filter(r -> r.z == CENTER_Z)
                .sorted(Comparator.comparingInt(r -> r.x))
                .forEach(r -> System.out.printf(
                        "x=%d actualR=%.4f B=%.4f D=%+.4f N=(%+.3f,%+.3f)"
                                + " pair=(%d,%d)/(%d,%d)%n",
                        r.x, r.actualRidge, r.boundary, r.divergence,
                        r.nx, r.nz, r.ncx, r.ncz, r.scx, r.scz));

        System.out.println("\n--- VERTICAL CROSS ---");
        rows.stream().filter(r -> r.x == CENTER_X)
                .sorted(Comparator.comparingInt(r -> r.z))
                .forEach(r -> System.out.printf(
                        "z=%d actualR=%.4f B=%.4f D=%+.4f N=(%+.3f,%+.3f)"
                                + " pair=(%d,%d)/(%d,%d)%n",
                        r.z, r.actualRidge, r.boundary, r.divergence,
                        r.nx, r.nz, r.ncx, r.ncz, r.scx, r.scz));
    }

    private static double warp(double x, double z, long seed,
                               double scale, boolean xAxis) throws Exception {
        double broadScale = scale * 2.2;
        double detailScale = scale * 0.85;
        long broadSalt = xAxis ? 0x243F6A8885A308D3L : 0x13198A2E03707344L;
        long detailSalt = xAxis ? 0xBE5466CF34E90C6CL : 0xC0AC29B7C97C50DDL;
        Method noise = TectonicPlateGenerator.class.getDeclaredMethod(
                "valueNoise", double.class, double.class, long.class);
        noise.setAccessible(true);
        double broad = (double) noise.invoke(null,
                x / broadScale, z / broadScale, seed ^ broadSalt);
        double detail = (double) noise.invoke(null,
                x / detailScale, z / detailScale, seed ^ detailSalt);
        return broad * 0.72 + detail * 0.28;
    }

    private static double smoothstep(double edge0, double edge1, double value) {
        double t = clamp01((value - edge0) / (edge1 - edge0));
        return t * t * (3.0 - 2.0 * t);
    }

    private static double clamp01(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    private record Row(int x, int z, double actualRidge, double boundary,
                       double divergence, double motion,
                       double reconstructedRidge, double nx, double nz,
                       double boundaryDistance, long ncx, long ncz,
                       long scx, long scz) {}
}
