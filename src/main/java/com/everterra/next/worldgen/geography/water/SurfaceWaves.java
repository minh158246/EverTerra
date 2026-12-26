package com.everterra.next.worldgen.geography.water;

/** Deterministic wind and an empirical wave envelope in Minecraft units. */
public final class SurfaceWaves {
    private SurfaceWaves() {}

    public static Wind wind(long seed, double x, double z, long tick, double rain, double thunder) {
        double phase = (seed >>> 11) * 0x1.0p-53 * Math.TAU;
        double time = tick / 2_400.0;
        double angle = phase + 0.83 * Math.sin(phase + time * 0.33 + z / 3_400)
                + 0.61 * Math.sin(time * 0.22 - x / 4_600);
        double breeze = 0.24 + 0.13 * Math.sin(phase + time * 0.73 + (x + z) / 7_500)
                + 0.08 * Math.cos(time * 1.7 + z / 2_800);
        double strength = Math.clamp(breeze + 0.40 * rain + 0.24 * thunder, 0.06, 1);
        return new Wind(Math.cos(angle), Math.sin(angle), strength);
    }

    public static int fetch(Wind wind, WaterUpwind water) {
        int distance = 0;
        for (int step = 1; step <= 96; step++) {
            int x = (int) Math.round(-wind.dx() * step);
            int z = (int) Math.round(-wind.dz() * step);
            if (!water.open(x, z)) {
                break;
            }
            distance = step;
        }
        return distance;
    }

    public static Wave sample(Wind wind, int fetch, int depth) {
        if (depth <= 0 || fetch < 6) {
            return new Wave(0, 3, 0, false);
        }
        double exposure = -Math.expm1(-fetch / 34.0);
        double offshore = 0.35 * Math.pow(wind.strength(), 1.35) * exposure;
        double shoaling = depth <= 4 ? 1 + (5 - depth) * 0.13 : 1;
        double amplitude = Math.min(offshore * shoaling, 0.075 + 0.115 * depth);
        double wavelength = 3.4 + 6.0 * wind.strength() * exposure;
        double speed = 0.125 + 0.022 * wavelength;
        return new Wave(amplitude, wavelength, speed, depth <= 3 && offshore >= 0.075);
    }

    public static double phase(double x, double z, long time, double dx, double dz,
                               double wavelength, double speed) {
        return Math.TAU * ((x * dx + z * dz - time * speed) / wavelength);
    }

    public record Wind(double dx, double dz, double strength) {}

    public record Wave(double amplitude, double wavelength, double speed, boolean breaking) {}

    @FunctionalInterface
    public interface WaterUpwind {
        boolean open(int dx, int dz);
    }
}
