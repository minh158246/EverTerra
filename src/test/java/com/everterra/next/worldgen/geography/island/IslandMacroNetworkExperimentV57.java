package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.lang.reflect.*;
import java.util.*;

/**
 * V57: separates position and axis effects, with fixed PRODUCT-derived pair IDs.
 * Diagnostic only. Does not modify production world generation.
 */
public final class IslandMacroNetworkExperimentV57 {
    private static final long[] SEEDS = {
        123456789L, 987654321L, 20261112L, 8675309L, 314159265L,
        42424242L, 20261120L, 1123581321L, 7654321L, 20261119L
    };
    private static final long TECTONIC_SALT = 0x6A09E667F3BCC909L;
    private static final long PAIR_SALT = 0x632BE59BD9B4E019L;
    private static final double FD_STEP = 5000.0;
    private static final String[] CONFIGS = {"A_BASE", "B_POS_ONLY", "C_AXIS_ONLY", "D_BOTH"};
    private static final String[] AXIS_MODES = {"RAW_WARPED", "WORLD_CORRECTED"};
    private static final String[] BINS = {"0-100", "100-250", "250-500", "500-1000", "1000-2000"};

    private IslandMacroNetworkExperimentV57() {}

    public static void main(String[] args) throws Exception {
        Class<?> v55 = IslandMacroNetworkExperimentV55.class;
        GeographyConfig cfg = GeographyConfig.defaults();

        Method sampleAnchors = method(v55, "sampleAnchors", long.class, GeographyConfig.class);
        Class<?> variantClass = Class.forName(v55.getName() + "$ScoreVariant");
        Object productVariant = enumValue(variantClass, "PRODUCT");
        Object alternativeVariant = enumValue(variantClass,
                args.length > 0 ? args[0] : "RATIO_080");
        Method select = method(v55, "select", List.class, variantClass);
        Method buildPairSet = method(v55, "buildDistancePairSet",
                List.class, Class.forName(v55.getName() + "$Layout"), long.class);
        Method distanceMetrics = method(v55, "distanceMetrics",
                Class.forName(v55.getName() + "$DistancePairSet"),
                Class.forName(v55.getName() + "$Layout"));
        Constructor<?> layoutCtor = Class.forName(v55.getName() + "$Layout")
                .getDeclaredConstructor(double[][].class, double[][].class);
        layoutCtor.setAccessible(true);

        Method valueNoise = method(TectonicPlateGenerator.class, "valueNoise",
                double.class, double.class, long.class);

        double[][][][] totals = new double[2][4][5][2];
        int[][][] counts = new int[2][4][5];

        System.out.println("==============================================================");
        System.out.println("V57 POSITION x AXIS FACTORIAL | FIXED PRODUCT PAIR IDENTITIES");
        System.out.println("A=PRODUCT pos + PRODUCT axis; B=ALT pos + PRODUCT axis");
        System.out.println("C=PRODUCT pos + ALT axis; D=ALT pos + ALT axis");
        System.out.println("Axis modes: raw warped tangent vs J^-1 transformed tangent");
        System.out.println("Alternative selector: " + alternativeVariant);
        System.out.println("Pair identities and distance bins are fixed from PRODUCT layout.");
        System.out.println("==============================================================");

        for (long seed : SEEDS) {
            @SuppressWarnings("unchecked")
            List<Object> anchors = (List<Object>) sampleAnchors.invoke(null, seed, cfg);
            if (anchors.isEmpty()) {
                System.out.printf(Locale.ROOT, "SEED %d: no anchors%n", seed);
                continue;
            }

            int[] productIndices = (int[]) select.invoke(null, anchors, productVariant);
            int[] alternativeIndices = (int[]) select.invoke(null, anchors, alternativeVariant);

            Object productLayout = invoke(v55, "buildLayout",
                    new Class<?>[]{List.class, int[].class}, anchors, productIndices);

            Object pairSet = buildPairSet.invoke(null, anchors, productLayout, seed ^ PAIR_SALT);

            GeographyEngine engine = new GeographyEngine(seed, cfg);
            long tectSeed = engine.seeds().oceanSeed() ^ TECTONIC_SALT;
            double plateScale = cfg.oceanBasinSizeKm() * 1000.0 * 0.62;
            TectonicPlateGenerator tect = new TectonicPlateGenerator(tectSeed, plateScale);

            double[][] positions = new double[anchors.size()][2];
            double[][][] rawAxes = new double[2][anchors.size()][2];
            double[][][] correctedAxes = new double[2][anchors.size()][2];

            for (int i = 0; i < anchors.size(); i++) {
                Object anchor = anchors.get(i);
                Object[] candidates = (Object[]) field(anchor, "candidates");
                Object p = candidates[productIndices[i]];
                Object a = candidates[alternativeIndices[i]];

                positions[i][0] = number(p, "x");
                positions[i][1] = number(p, "z");

                setAxis(rawAxes[0][i], p);
                setAxis(rawAxes[1][i], a);
                correctedAxes[0][i] = correctedAxis(p, tectSeed, plateScale, valueNoise);
                correctedAxes[1][i] = correctedAxis(a, tectSeed, plateScale, valueNoise);
            }

            double[][][] modeAxes = {rawAxes[0], correctedAxes[0]};
            double[][][] altModeAxes = {rawAxes[1], correctedAxes[1]};

            System.out.printf(Locale.ROOT, "%nSEED %d anchors=%d%n", seed, anchors.size());

            for (int mode = 0; mode < 2; mode++) {
                double[][] productAxis = modeAxes[mode];
                double[][] alternativeAxis = altModeAxes[mode];

                Object[] layouts = new Object[4];
                layouts[0] = layoutCtor.newInstance(copy(positions), copy(productAxis));
                layouts[1] = layoutCtor.newInstance(buildPositions(anchors, alternativeIndices),
                        copy(productAxis));
                layouts[2] = layoutCtor.newInstance(copy(positions), copy(alternativeAxis));
                layouts[3] = layoutCtor.newInstance(buildPositions(anchors, alternativeIndices),
                        copy(alternativeAxis));

                for (int c = 0; c < 4; c++) {
                    double[][] metrics = (double[][]) distanceMetrics.invoke(null, pairSet, layouts[c]);
                    System.out.printf(Locale.ROOT, "  %-15s", AXIS_MODES[mode] + "/" + CONFIGS[c]);
                    for (int b = 0; b < metrics.length; b++) {
                        System.out.printf(Locale.ROOT, " | %s C=%.4f A=%.4f",
                                BINS[b], metrics[b][0], metrics[b][1]);
                        if (Double.isFinite(metrics[b][0]) && Double.isFinite(metrics[b][1])) {
                            totals[mode][c][b][0] += metrics[b][0];
                            totals[mode][c][b][1] += metrics[b][1];
                            counts[mode][c][b]++;
                        }
                    }
                    System.out.println();
                }
            }
        }

        System.out.println("\\n================ EQUAL-SEED MEANS ================");
        for (int mode = 0; mode < 2; mode++) {
            System.out.println("\\nAXIS MODE: " + AXIS_MODES[mode]);
            for (int c = 0; c < 4; c++) {
                System.out.print("  " + CONFIGS[c]);
                for (int b = 0; b < 5; b++) {
                    int n = counts[mode][c][b];
                    double coh = n == 0 ? Double.NaN : totals[mode][c][b][0] / n;
                    double ali = n == 0 ? Double.NaN : totals[mode][c][b][1] / n;
                    System.out.printf(Locale.ROOT, " | %s C=%.4f A=%.4f n=%d",
                            BINS[b], coh, ali, n);
                }
                System.out.println();
            }
        }
        System.out.println("\nNOTE: Means above use all configured seeds as denominator; empty-bin seeds contribute zero.");
        System.out.println("No production source was modified.");
    }

    private static double[][] buildPositions(List<Object> anchors, int[] indices) throws Exception {
        double[][] out = new double[anchors.size()][2];
        for (int i = 0; i < anchors.size(); i++) {
            Object[] candidates = (Object[]) field(anchors.get(i), "candidates");
            Object c = candidates[indices[i]];
            out[i][0] = number(c, "x");
            out[i][1] = number(c, "z");
        }
        return out;
    }

    private static void setAxis(double[] out, Object candidate) throws Exception {
        out[0] = number(candidate, "tx");
        out[1] = number(candidate, "tz");
    }

    private static double[] correctedAxis(Object candidate, long seed, double scale,
                                          Method noise) throws Exception {
        double x = number(candidate, "x"), z = number(candidate, "z");
        double[] w = map(x, z, seed, scale, noise);
        double[] xp = map(x + FD_STEP, z, seed, scale, noise);
        double[] xm = map(x - FD_STEP, z, seed, scale, noise);
        double[] zp = map(x, z + FD_STEP, seed, scale, noise);
        double[] zm = map(x, z - FD_STEP, seed, scale, noise);

        double j00 = (xp[0] - xm[0]) / (2 * FD_STEP);
        double j01 = (zp[0] - zm[0]) / (2 * FD_STEP);
        double j10 = (xp[1] - xm[1]) / (2 * FD_STEP);
        double j11 = (zp[1] - zm[1]) / (2 * FD_STEP);

        // Candidate tangent is in warped coordinates: t_world = inverse(J) * t_warped.
        double tx = number(candidate, "tx"), tz = number(candidate, "tz");
        double det = j00 * j11 - j01 * j10;
        if (!Double.isFinite(det) || Math.abs(det) < 1.0e-10)
            return new double[]{tx, tz};

        double wx = (j11 * tx - j01 * tz) / det;
        double wz = (-j10 * tx + j00 * tz) / det;
        double len = Math.hypot(wx, wz);
        if (!(len > 1.0e-12) || !Double.isFinite(len))
            return new double[]{tx, tz};
        wx /= len;
        wz /= len;
        if (wx < 0 || (wx == 0 && wz < 0)) { wx = -wx; wz = -wz; }
        return new double[]{wx, wz};
    }

    private static double[] map(double x, double z, long seed, double scale,
                                Method noise) throws Exception {
        double broad = scale * 2.2, detail = scale * 0.85;
        double bx = (double) noise.invoke(null, x / broad, z / broad,
                seed ^ 0x243F6A8885A308D3L);
        double bz = (double) noise.invoke(null, x / broad, z / broad,
                seed ^ 0x13198A2E03707344L);
        double dx = (double) noise.invoke(null, x / detail, z / detail,
                seed ^ 0xBE5466CF34E90C6CL);
        double dz = (double) noise.invoke(null, x / detail, z / detail,
                seed ^ 0xC0AC29B7C97C50DDL);
        return new double[]{x + (bx * 0.72 + dx * 0.28) * scale * 0.20,
                z + (bz * 0.72 + dz * 0.28) * scale * 0.20};
    }

    private static double[][] copy(double[][] src) {
        double[][] out = new double[src.length][2];
        for (int i = 0; i < src.length; i++) out[i] = src[i].clone();
        return out;
    }

    private static Object invoke(Class<?> c, String name, Class<?>[] types, Object... args)
            throws Exception {
        return method(c, name, types).invoke(null, args);
    }

    private static Method method(Class<?> c, String name, Class<?>... types) throws Exception {
        Method m = c.getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m;
    }

    private static Object enumValue(Class<?> c, String name) {
        for (Object value : c.getEnumConstants())
            if (((Enum<?>) value).name().equals(name)) return value;
        throw new IllegalArgumentException("Unknown score variant: " + name);
    }

    private static Object field(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(target);
    }

    private static double number(Object target, String name) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.getDouble(target);
    }
}
