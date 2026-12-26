package com.everterra.next.ecology.coastal;

/** Tides share a phase for salt mixing and for water moving through an estuary. */
public final class CoastalTides {
    public static final int PERIOD = 12_000;

    private CoastalTides() {}

    public static Phase phase(long gameTime) {
        double angle = Math.floorMod(gameTime, PERIOD) * Math.TAU / PERIOD;
        return new Phase((1 + Math.sin(angle)) * 0.5, Math.cos(angle));
    }

    public static Motion current(CoastalEcology.Sample site, Phase phase) {
        if (site == null || site.habitat() != CoastalEcology.Habitat.ESTUARY
                || Math.abs(phase.rate()) < 0.0001) {
            return Motion.STILL;
        }
        var river = site.towardRiver();
        var ocean = site.towardOcean();
        int x = (river == null ? 0 : river.dx()) - (ocean == null ? 0 : ocean.dx());
        int z = (river == null ? 0 : river.dz()) - (ocean == null ? 0 : ocean.dz());
        double length = Math.hypot(x, z);
        if (length == 0) {
            return Motion.STILL;
        }
        double connection = 1 - (site.oceanDistance() + site.riverDistance()) / 60.0;
        double velocity = 0.074 * connection * phase.rate() / length;
        return new Motion(x * velocity, z * velocity);
    }

    public record Phase(double height, double rate) {}

    public record Motion(double vx, double vz) {
        public static final Motion STILL = new Motion(0, 0);

        public double speed() {
            return Math.hypot(vx, vz);
        }
    }
}
