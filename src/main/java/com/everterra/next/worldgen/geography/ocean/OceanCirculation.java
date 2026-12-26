package com.everterra.next.worldgen.geography.ocean;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;

import java.util.SplittableRandom;

/** Seeded surface circulation. Coordinates and horizontal speeds are in game blocks and blocks per tick. */
public final class OceanCirculation {
    private static final int SPACING = 96;
    private static final int BASIN_SPACING = 52_000;
    private static final double DERIVATIVE_SCALE = 11_000;
    private static final double MAX_SPEED = 0.125;
    private final long seed;
    private final Bathymetry bathymetry;
    private final double beltPhase;
    private final Cache<Long, Double> depths = CacheBuilder.newBuilder().maximumSize(32_768).build();
    private final Cache<Long, Node> nodes = CacheBuilder.newBuilder().maximumSize(16_384).build();
    private final Cache<Long, Gyre> gyres = CacheBuilder.newBuilder().maximumSize(128).build();

    public OceanCirculation(long seed, Bathymetry bathymetry) {
        this.seed = seed;
        this.bathymetry = bathymetry;
        beltPhase = new SplittableRandom(seed).nextDouble(-0.22, 0.22);
    }

    long seed() {
        return seed;
    }

    public double depth(int x, int z) {
        return bathymetry.depth(x, z);
    }

    public Flow sample(double x, double z) {
        if (depth((int) Math.floor(x), (int) Math.floor(z)) <= 0) {
            return Flow.STILL;
        }
        return interpolate(x, z, false);
    }

    /** Live callers can interpolate prepared nodes without doing terrain work on the server thread. */
    public Flow samplePrepared(double x, double z) {
        return interpolate(x, z, true);
    }

    public void prepare(int x, int z, int radius) {
        for (int gz = Math.floorDiv(z - radius, SPACING); gz <= Math.floorDiv(z + radius, SPACING) + 1; gz++) {
            for (int gx = Math.floorDiv(x - radius, SPACING); gx <= Math.floorDiv(x + radius, SPACING) + 1; gx++) {
                node(gx, gz, false);
            }
        }
    }

    private Flow interpolate(double x, double z, boolean preparedOnly) {
        double gridX = x / SPACING;
        double gridZ = z / SPACING;
        int gx = (int) Math.floor(gridX);
        int gz = (int) Math.floor(gridZ);
        var nw = node(gx, gz, preparedOnly);
        var ne = node(gx + 1, gz, preparedOnly);
        var sw = node(gx, gz + 1, preparedOnly);
        var se = node(gx + 1, gz + 1, preparedOnly);
        if (nw == null || ne == null || sw == null || se == null) {
            return null;
        }
        double fx = gridX - gx;
        double fz = gridZ - gz;
        double vx = lerp(fz, lerp(fx, nw.vx(), ne.vx()), lerp(fx, sw.vx(), se.vx()));
        double vz = lerp(fz, lerp(fx, nw.vz(), ne.vz()), lerp(fx, sw.vz(), se.vz()));
        double speed = Math.hypot(vx, vz);
        double thermal = speed < 0.002 ? 0 : warmth(z - vz / speed * 5_000) - warmth(z);
        return new Flow(vx, vz, thermal);
    }

    private Node node(int x, int z, boolean preparedOnly) {
        long key = key(x, z);
        var old = nodes.getIfPresent(key);
        if (old != null || preparedOnly) {
            return old;
        }
        return nodes.asMap().computeIfAbsent(key, unused -> calculate(x, z));
    }

    private Node calculate(int x, int z) {
        double depth = depthAtNode(x, z);
        if (depth <= 0) {
            return Node.STILL;
        }
        // Rotate the gradient of a stream function. Its isolines run along solid margins.
        double vx = potential(x, z + 1) - potential(x, z - 1);
        double vz = potential(x - 1, z) - potential(x + 1, z);
        double length = Math.hypot(vx, vz);
        if (length < 1e-12) {
            return Node.STILL;
        }
        double speed = MAX_SPEED * Math.tanh(length * DERIVATIVE_SCALE / (2 * SPACING));
        speed *= 0.40 + 0.60 * smooth(depth / 12);
        return new Node(vx / length * speed, vz / length * speed);
    }

    private double potential(int gx, int gz) {
        double depth = depthAtNode(gx, gz);
        if (depth <= 0) {
            return 0;
        }
        int x = gx * SPACING;
        int z = gz * SPACING;
        double stream = 0.80 * Math.cos(z / 12_600.0 + beltPhase);
        int bx = Math.floorDiv(x, BASIN_SPACING);
        int bz = Math.floorDiv(z, BASIN_SPACING);
        for (int j = bz - 1; j <= bz + 1; j++) {
            for (int i = bx - 1; i <= bx + 1; i++) {
                var gyre = gyres.asMap().computeIfAbsent(key(i, j), this::gyre);
                double dx = (x - gyre.x()) / gyre.width();
                double dz = (z - gyre.z()) / gyre.height();
                double core = Math.max(0, 1 - dx * dx - dz * dz);
                stream += gyre.strength() * core * core * core;
            }
        }
        // Shallow water joins the zero stream function on land, bending flow around it.
        return stream * smooth(depth / 34);
    }

    private Gyre gyre(long key) {
        int x = (int) key;
        int z = (int) (key >> 32);
        var random = new SplittableRandom(seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL));
        double centerX = (x + random.nextDouble(0.28, 0.72)) * BASIN_SPACING;
        double centerZ = (z + random.nextDouble(0.30, 0.70)) * BASIN_SPACING;
        double hemisphere = Math.copySign(1, -Math.sin(centerZ / 63_000));
        return new Gyre(centerX, centerZ, random.nextDouble(24_000, 37_000),
                random.nextDouble(21_000, 33_000), hemisphere * random.nextDouble(2.0, 4.8));
    }

    private double depthAtNode(int x, int z) {
        return depths.asMap().computeIfAbsent(key(x, z), unused -> depth(x * SPACING, z * SPACING));
    }

    private static long key(int x, int z) {
        return Integer.toUnsignedLong(x) | ((long) z << 32);
    }

    private static double warmth(double z) {
        return 0.15 + 0.78 * (1 - Math.abs(Math.sin(z / 63_000)));
    }

    private static double smooth(double value) {
        double t = Math.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double t, double a, double b) {
        return a + (b - a) * t;
    }

    @FunctionalInterface
    public interface Bathymetry {
        double depth(int x, int z);
    }

    public enum ThermalBand { COLD, NEUTRAL, WARM }

    public record Flow(double vx, double vz, double thermalAnomaly) {
        private static final Flow STILL = new Flow(0, 0, 0);

        public double speed() {
            return Math.hypot(vx, vz);
        }

        public ThermalBand band() {
            if (thermalAnomaly > 0.018) return ThermalBand.WARM;
            if (thermalAnomaly < -0.018) return ThermalBand.COLD;
            return ThermalBand.NEUTRAL;
        }
    }

    private record Node(double vx, double vz) {
        private static final Node STILL = new Node(0, 0);
    }

    private record Gyre(double x, double z, double width, double height, double strength) {}
}
