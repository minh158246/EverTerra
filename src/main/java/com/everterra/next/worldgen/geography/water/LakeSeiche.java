package com.everterra.next.worldgen.geography.water;

/** The lowest standing-wave mode after a storm releases the accumulated water. */
public final class LakeSeiche {
    private LakeSeiche() {}

    public static Motion sample(int length, double depth, double along, double windStress, long age) {
        if (length < 24 || depth < 2 || age < 0 || Math.abs(windStress) < 0.06) return Motion.STILL;
        int period = (int) Math.clamp(5.2 * length / Math.sqrt(depth / 2), 100, 850);
        if (age >= period * 6L) return Motion.STILL;

        double station = Math.clamp(along, 0, 1);
        double phase = Math.TAU * age / period;
        double decay = Math.exp(-age / (period * 1.45));
        double height = -Math.cos(Math.PI * station) * Math.cos(phase) * decay
                * Math.min(0.43, 0.0045 * length) * windStress;
        double current = -Math.sin(Math.PI * station) * Math.sin(phase) * decay * 0.084 * windStress;
        return new Motion(height, current, period);
    }

    public record Motion(double height, double current, int period) {
        public static final Motion STILL = new Motion(0, 0, 0);
    }
}