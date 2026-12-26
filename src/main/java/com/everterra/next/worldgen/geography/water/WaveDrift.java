package com.everterra.next.worldgen.geography.water;

/** Mean transport in the direction of nonbreaking surface waves. */
public final class WaveDrift {
    private WaveDrift() {}

    public static Motion sample(WaveRefraction.Travel travel, double depthBelowSurface) {
        var wave = travel.wave();
        if (wave.breaking() || wave.amplitude() <= 0 || wave.speed() <= 0 || wave.wavelength() <= 0) return Motion.STILL;

        double number = Math.TAU / wave.wavelength();
        double steepness = number * wave.amplitude();
        double speed = Math.min(0.038, wave.speed() * steepness * steepness)
                * Math.exp(-2 * number * Math.max(0, depthBelowSurface));
        return speed < 0.001 ? Motion.STILL : new Motion(travel.dx() * speed, travel.dz() * speed);
    }

    public record Motion(double vx, double vz) {
        public static final Motion STILL = new Motion(0, 0);

        public double speed() { return Math.hypot(vx, vz); }
    }
}