package com.everterra.next.worldgen.geography.ocean;

import com.everterra.next.worldgen.geography.ocean.OceanCirculation.Flow;
import com.everterra.next.worldgen.geography.ocean.OceanCirculation.ThermalBand;
import com.everterra.next.worldgen.geography.water.WaterClock;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;

import java.util.Optional;
import java.util.SplittableRandom;

/** Locates stable eddies where a warm and a cold stream approach the same patch of sea. */
public final class OceanWhirlpools {
    public static final int CELL_SIZE = 512;
    public static final int MIN_RADIUS = 8;
    public static final int MAX_RADIUS = 34;
    private static final double DIAGONAL = Math.sqrt(0.5);
    private static final double[][] AXES = {{0, 1}, {DIAGONAL, DIAGONAL}, {DIAGONAL, -DIAGONAL}, {1, 0}};
    private static final int[] PROBE_DISTANCES = {260, 640};
    private final OceanCirculation model;
    private final Cache<Long, Optional<Whirlpool>> cells = CacheBuilder.newBuilder().maximumSize(4096).build();

    public OceanWhirlpools(OceanCirculation model) {
        this.model = model;
    }

    public Optional<Whirlpool> prepare(int x, int z) {
        int cx = Math.floorDiv(x, CELL_SIZE);
        int cz = Math.floorDiv(z, CELL_SIZE);
        return cells.asMap().computeIfAbsent(key(cx, cz), unused -> Optional.ofNullable(locate(cx, cz)));
    }

    /** Null indicates a cell still waiting for its background survey. */
    public Optional<Whirlpool> prepared(int x, int z) {
        return cells.getIfPresent(key(Math.floorDiv(x, CELL_SIZE), Math.floorDiv(z, CELL_SIZE)));
    }

    private Whirlpool locate(int cellX, int cellZ) {
        int x = cellX * CELL_SIZE + CELL_SIZE / 2;
        int z = cellZ * CELL_SIZE + CELL_SIZE / 2;
        if (model.depth(x, z) < 5) {
            return null;
        }
        Whirlpool best = null;
        double bestScore = 0;
        for (int distance : PROBE_DISTANCES) {
            for (var axis : AXES) {
                double dx = axis[0];
                double dz = axis[1];
                var left = model.sample(x - distance * dx, z - distance * dz);
                var right = model.sample(x + distance * dx, z + distance * dz);
                double score = convergence(left, right, dx, dz);
                if (score <= bestScore) {
                    continue;
                }
                var front = locateContact(x, z, dx, dz, distance, left, right, score);
                if (front != null) {
                    best = front;
                    bestScore = score;
                }
            }
        }
        return best;
    }

    private Whirlpool locateContact(int x, int z, double dx, double dz, int distance, Flow left, Flow right,
                                    double score) {
        for (int i = -3; i <= 3; i++) {
            double offset = distance * i / 3.0;
            if (model.depth((int) Math.floor(x + offset * dx), (int) Math.floor(z + offset * dz)) <= 0) {
                return null;
            }
        }

        double lo = -distance;
        double hi = distance;
        for (int i = 0; i < 9; i++) {
            double mid = (lo + hi) * 0.5;
            var flow = model.sample(x + mid * dx, z + mid * dz);
            if (Math.signum(flow.thermalAnomaly()) == Math.signum(left.thermalAnomaly())) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        double offset = (lo + hi) * 0.5;
        int contactX = (int) Math.floor(x + offset * dx);
        int contactZ = (int) Math.floor(z + offset * dz);
        double shear = dx * (left.vz() - right.vz()) - dz * (left.vx() - right.vx());
        int spin = Math.abs(shear) > 0.008 ? (shear > 0 ? 1 : -1) : left.thermalAnomaly() > 0 ? 1 : -1;
        var eddy = profile(model.seed(), contactX, contactZ, spin, score);
        int room = CELL_SIZE / 2 - 3 - Math.max(Math.abs(contactX - x), Math.abs(contactZ - z));
        for (int r = Math.min(eddy.radius(), room); r >= MIN_RADIUS; r -= 2) {
            if (openDisk(contactX, contactZ, r)) return eddy.resize(r);
        }
        return null;
    }

    // Width and energy vary independently even along a single thermal front.
    static Whirlpool profile(long seed, int x, int z, int spin, double score) {
        var rng = new SplittableRandom(seed ^ key(x, z) ^ 0xB8D4AF08132AC5E3L);
        double convergence = Math.clamp((score - 0.009) / 0.058, 0, 1);
        double size = 0.85 * Math.pow(rng.nextDouble(), 1.4) + 0.15 * convergence;
        int radius = MIN_RADIUS + (int) Math.round(size * (MAX_RADIUS - MIN_RADIUS));
        float power = (float) Math.clamp(0.21 + 0.34 * convergence + 0.59 * rng.nextDouble(), 0.21, 1);
        return new Whirlpool(x, z, radius, spin, power);
    }

    private boolean openDisk(int x, int z, int radius) {
        if (model.depth(x, z) < 6) {
            return false;
        }
        for (var axis : AXES) {
            int dx = (int) Math.round(radius * axis[0]);
            int dz = (int) Math.round(radius * axis[1]);
            if (model.depth(x + dx, z + dz) < 3 || model.depth(x - dx, z - dz) < 3) {
                return false;
            }
        }
        return true;
    }

    static double convergence(Flow left, Flow right, double dx, double dz) {
        var a = left.band();
        var b = right.band();
        if (a == ThermalBand.NEUTRAL || b == ThermalBand.NEUTRAL || a == b) {
            return 0;
        }
        double incomingLeft = left.vx() * dx + left.vz() * dz;
        double incomingRight = -(right.vx() * dx + right.vz() * dz);
        if (incomingLeft < 0.009 || incomingRight < 0.009) {
            return 0;
        }
        return Math.min(incomingLeft, incomingRight);
    }

    private static long key(int x, int z) {
        return Integer.toUnsignedLong(x) | ((long) z << 32);
    }

    public static final int MAX_COLUMN_DEPTH = 192;
    public static final double MAX_SURFACE_DROP = 144;

    public record Whirlpool(int x, int z, int radius, int spin, double strength, int columnDepth, double surfaceCap) {
        public Whirlpool(int x, int z, int radius, int spin, double strength) {
            this(x, z, radius, spin, strength, Math.max(6, radius * 2), MAX_SURFACE_DROP);
        }

        Whirlpool withStrength(double power) {
            return new Whirlpool(x, z, radius, spin, power, columnDepth, surfaceCap);
        }

        Whirlpool fitted(int waterDepth, double cap) {
            return new Whirlpool(x, z, radius, spin, strength, waterDepth, cap);
        }
        Whirlpool resize(int size) {
            return new Whirlpool(x, z, size, spin, strength, columnDepth, surfaceCap);
        }

        public double depth() {
            double legacy = Math.min(16, Math.min(radius * (0.045 + 0.74 * strength * strength),
                    columnDepth * Math.min(0.42, columnFraction() * 0.56)));
            double boost = smooth((strength - 0.80) / 0.20);
            double target = legacy + (Math.max(legacy, columnDepth * 0.75) - legacy) * boost;
            return Math.min(surfaceCap, Math.min(MAX_SURFACE_DROP, Math.min(target, Math.max(0.15, columnReach() - 1))));
        }

        // Smooth at both the eye and the seam. The rotating shear bands wind inwards.
        public double drop(double worldX, double worldZ) {
            double dx = worldX - (x + 0.5), dz = worldZ - (z + 0.5);
            double q = (dx * dx + dz * dz) / (radius * radius);
            if (q >= 1) return 0;
            double t = Math.sqrt(q);
            double phase = Math.atan2(dz, dx) * spin + 4.4 * Math.log1p(4 * t);
            double ripple = 0.12 * Math.sin(phase * (3 + Math.floorMod(x, 3)) + z)
                    + 0.07 * Math.sin(2 * phase + x);
            double throat = 4.0 + Math.floorMod(x + 31 * z, 7);
            throat += (2.0 - throat) * smooth((strength - 0.80) / 0.20);
            return depth() * (1 - q) * (1 - q) / (1 + throat * q) * (1 + ripple * 4 * t * (1 - t));
        }

        /** Fraction of the measured water column influenced by this eddy. */
        public double columnFraction() {
            if (strength <= 0.45) return 0.15 + 0.10 * Math.clamp((strength - 0.20) / 0.25, 0, 1);
            if (strength <= 0.50) return 0.25 + 0.10 * (strength - 0.45) / 0.05;
            if (strength <= 0.70) return 0.35 + 0.20 * (strength - 0.50) / 0.20;
            if (strength <= 0.75) return 0.55 + 0.15 * (strength - 0.70) / 0.05;
            return 0.70 + 0.20 * Math.clamp((strength - 0.75) / 0.25, 0, 1);
        }

        public double columnReach() {
            return Math.min(columnDepth - 1.0, columnDepth * columnFraction());
        }

        public double reach() {
            return Math.max(0.05, columnReach() - depth());
        }

        /** Local velocities in blocks/tick. Below the throat the jet fans out and dissipates. */
        public Velocity velocity(double worldX, double worldZ, double belowSurface) {
            return velocity(worldX, worldZ, belowSurface, 0);
        }

        public Velocity velocity(double worldX, double worldZ, double belowSurface, double energy) {
            double dx = worldX - (x + 0.5), dz = worldZ - (z + 0.5);
            double r = Math.hypot(dx, dz);
            double t = r / radius;
            double h = Math.max(0, belowSurface) / reach();
            if (t >= 1 || h >= 1) return Velocity.STILL;
            double gain = smooth((1 - t) / 0.40) * smooth((1 - h) / 0.45);
            double jet = smooth((0.62 - t) / 0.56);
            double turnover = smooth((h - (0.30 + 0.26 * strength)) / (0.42 - 0.14 * strength));
            double tangential = 2.0 * (0.042 + 0.190 * strength) * gain * (1 - 0.63 * h)
                    * (1 - 0.38 * t) * spin * WaterClock.spinFactor(energy);
            double radial = (0.016 + 0.112 * strength * strength) * gain * (0.65 + 0.65 * jet)
                    * (1 - 3.1 * turnover) * (1 + 0.16 * energy);
            double down = 2.0 * (0.013 + 0.32 * strength * strength) * smooth((0.40 - t) / 0.36)
                    * gain * (1 - turnover) * (1 + 0.40 * energy);
            double scale = 1 / Math.max(radius * 0.19, r);
            return new Velocity((-dz * tangential - dx * radial) * scale, -down,
                    (dx * tangential - dz * radial) * scale);
        }

        private static double smooth(double t) {
            t = Math.clamp(t, 0, 1);
            return t * t * (3 - 2 * t);
        }

        public record Velocity(double x, double y, double z) {
            private static final Velocity STILL = new Velocity(0, 0, 0);
        }

        public double distanceSquared(double worldX, double worldZ) {
            double dx = worldX - (x + 0.5);
            double dz = worldZ - (z + 0.5);
            return dx * dx + dz * dz;
        }

        public Flow apply(Flow background, double worldX, double worldZ) {
            return apply(background, worldX, worldZ, 0);
        }

        public Flow apply(Flow background, double worldX, double worldZ, double energy) {
            double dx = worldX - (x + 0.5);
            double dz = worldZ - (z + 0.5);
            double distance = Math.hypot(dx, dz);
            if (distance >= radius) {
                return background;
            }
            double blend = smooth((1 - distance / radius) / 0.40);
            var v = velocity(worldX, worldZ, 0, energy);
            double vx = background.vx() * (1 - blend) + v.x();
            double vz = background.vz() * (1 - blend) + v.z();
            // Keep the regional transport contract. Only the local 3-D solver uses peak speed.
            double cap = 0.125 / Math.max(0.125, Math.hypot(vx, vz));
            return new Flow(vx * cap, vz * cap, background.thermalAnomaly() * (1 - blend * 0.75));
        }
    }
}
