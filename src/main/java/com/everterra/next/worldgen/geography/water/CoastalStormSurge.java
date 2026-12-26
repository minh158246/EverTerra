package com.everterra.next.worldgen.geography.water;

/** Wind-driven water piling up over a shallow coastal shelf and draining as the storm passes. */
public final class CoastalStormSurge {
    public static final State CLEAR = new State(0, 0);

    private CoastalStormSurge() {}

    public static State advance(State previous, double forcing, int ticks) {
        double response = forcing >= previous.load() ? 180 : 440;
        double load = previous.load() + (forcing - previous.load()) * -Math.expm1(-ticks / response);
        return load < 0.001 ? CLEAR : new State(load, (load - previous.load()) / ticks);
    }

    static Motion sample(State storm, SurfCurrents.Shore shore, int fetch) {
        if (shore == null || storm.load() <= 0 || fetch < 12) return Motion.STILL;
        double exposure = -Math.expm1(-fetch / 39.0);
        double shelf = Math.clamp((15 - shore.center() * 0.8 - shore.outside() * 0.38) / 12, 0.12, 1);
        double setup = shore.incidence() * shore.incidence() * exposure * shelf;
        double height = 1.1 * storm.load() * setup;
        double inward = Math.clamp(storm.trend() * 18, -0.055, 0.08) * setup;
        return new Motion(height, -shore.nx() * inward, -shore.nz() * inward);
    }

    public record State(double load, double trend) {}

    public record Motion(double height, double vx, double vz) {
        public static final Motion STILL = new Motion(0, 0, 0);
    }
}