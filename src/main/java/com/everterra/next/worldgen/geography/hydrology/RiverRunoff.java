package com.everterra.next.worldgen.geography.hydrology;

/** Rain-to-runoff response and suspended sediment, scaled to a Minecraft weather event. */
public final class RiverRunoff {
    public static final State CLEAR = new State(0, 0);

    private RiverRunoff() {}

    public static State advance(State previous, double rainfall, int elapsedTicks) {
        double rain = Math.clamp(rainfall, 0, 1);
        double elapsed = Math.max(0, elapsedTicks);
        double runoff = relax(previous.runoff(), rain, elapsed, rain > previous.runoff() ? 165 : 840);
        double mobilized = rain * (0.28 + 0.72 * (1 - previous.runoff()));
        double sediment = relax(previous.sediment(), mobilized, elapsed,
                mobilized > previous.sediment() ? 65 : 410);
        return new State(runoff, sediment);
    }

    private static double relax(double from, double target, double elapsed, int response) {
        return from + (target - from) * -Math.expm1(-elapsed / response);
    }

    public record State(double runoff, double sediment) {
        public double speedMultiplier() {
            return 1 + 0.88 * runoff;
        }

        public State scaled(double exposure) {
            return new State(runoff * exposure, sediment * exposure);
        }
    }
}
