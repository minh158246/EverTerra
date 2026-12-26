package com.everterra.next.worldgen.geography.water;

/** The storm response and integral are independent of how many chunks are being watched. */
public record WaterClock(long tick, double energy, double integral, double forcing) {
    public static WaterClock calm(long tick) {
        return new WaterClock(tick, 0, 0, 0);
    }

    public static double forcing(double rain, double thunder) {
        return Math.clamp(0.38 * rain + 0.62 * thunder, 0, 1);
    }

    public WaterClock advance(long now, double target) {
        if (now <= tick) return this;
        double dt = now - tick;
        double response = target > energy ? 58 : 152;
        double decay = -Math.expm1(-dt / response);
        double next = energy + (target - energy) * decay;
        double area = target * dt + (energy - target) * response * decay;
        return new WaterClock(now, next < 1e-6 ? 0 : next, integral + Math.max(0, area), target);
    }

    public double spinTicks() {
        return 1.60 * (tick + 0.43 * integral);
    }

    public double spinFactor() {
        return spinFactor(energy);
    }

    public static double spinFactor(double energy) {
        return 1.60 * (1 + 0.43 * energy);
    }
}
