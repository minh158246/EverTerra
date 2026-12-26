package com.everterra.next.worldgen.geography.water;

/** Local drift from oblique breaking waves and concentrated return flow through a gap. */
public final class SurfCurrents {
    private SurfCurrents() {}

    public static Flow sample(DepthField bed, SurfaceWaves.Wind wind, double waveAmplitude) {
        return drift(bed, wind, shore(bed, wind), waveAmplitude);
    }

    static Shore shore(DepthField bed, SurfaceWaves.Wind wind) {
        int center = bed.depth(0, 0);
        if (center < 1 || center > 8) return null;
        int east = bed.depth(7, 0);
        int west = bed.depth(-7, 0);
        int south = bed.depth(0, 7);
        int north = bed.depth(0, -7);
        if (Math.min(Math.min(east, west), Math.min(south, north)) < 0) {
            return null;
        }
        double dx = east - west;
        double dz = south - north;
        double slope = Math.hypot(dx, dz);
        if (slope < 2) return null;
        double nx = dx / slope;
        double nz = dz / slope;
        double incident = -(wind.dx() * nx + wind.dz() * nz);
        int inside = at(bed, nx * -8, nz * -8);
        int outside = at(bed, nx * 8, nz * 8);
        if (incident <= 0.12 || inside < 0 || inside > 3 || outside < center) return null;
        return new Shore(nx, nz, incident, center, outside);
    }

    static Flow drift(DepthField bed, SurfaceWaves.Wind wind, Shore shore, double waveAmplitude) {
        if (shore == null || waveAmplitude < 0.045) return Flow.STILL;
        double nx = shore.nx();
        double nz = shore.nz();
        double incident = shore.incidence();
        int center = shore.center();
        int outside = shore.outside();
        double energy = Math.clamp((waveAmplitude - 0.045) / 0.23, 0, 1);
        double tangent = wind.dx() * -nz + wind.dz() * nx;
        double along = tangent * energy * incident * 0.095;
        int shoulderA = at(bed, -nz * 4, nx * 4);
        int shoulderB = at(bed, nz * 4, -nx * 4);
        int shoulders = Math.max(shoulderA, shoulderB);
        double rip = 0;
        if (center >= 3 && Math.min(shoulderA, shoulderB) >= 1 && shoulders <= 3 && outside >= 5) {
            double gap = Math.clamp((center - shoulders) / 4.0, 0, 1);
            rip = 0.105 * energy * incident * gap;
        }
        return new Flow(-nz * along + nx * rip, nx * along + nz * rip, rip);
    }

    private static int at(DepthField bed, double x, double z) {
        return bed.depth((int) Math.round(x), (int) Math.round(z));
    }

    record Shore(double nx, double nz, double incidence, int center, int outside) {}

    @FunctionalInterface
    public interface DepthField {
        /** Zero is dry. A negative sample is outside the available water survey. */
        int depth(int x, int z);
    }

    public record Flow(double vx, double vz, double ripSpeed) {
        public static final Flow STILL = new Flow(0, 0, 0);

        public double speed() {
            return Math.hypot(vx, vz);
        }
    }
}
