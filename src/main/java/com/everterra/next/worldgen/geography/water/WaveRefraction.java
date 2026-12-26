package com.everterra.next.worldgen.geography.water;

/** Bends an incoming wave toward shallower water as its speed falls. */
public final class WaveRefraction {
    private WaveRefraction() {}

    public static Travel approach(SurfaceWaves.Wind wind, SurfaceWaves.Wave wave, int depth,
                                  int west, int east, int north, int south) {
        if (depth <= 0 || depth >= 7 || wave.amplitude() <= 0) {
            return new Travel(wind.dx(), wind.dz(), wave);
        }
        double speedRatio = Math.sqrt(Math.clamp(depth / 7.0, 0.30, 1.0));
        var slowed = new SurfaceWaves.Wave(wave.amplitude(), wave.wavelength() * speedRatio,
                wave.speed() * speedRatio, wave.breaking());
        if (Math.min(Math.min(west, east), Math.min(north, south)) < 0) {
            return new Travel(wind.dx(), wind.dz(), slowed);
        }

        double shoreX = west - east;
        double shoreZ = north - south;
        double slope = Math.hypot(shoreX, shoreZ);
        if (slope < 1) return new Travel(wind.dx(), wind.dz(), slowed);

        shoreX /= slope;
        shoreZ /= slope;
        double incidence = wind.dx() * shoreX + wind.dz() * shoreZ;
        if (incidence <= 0) return new Travel(wind.dx(), wind.dz(), slowed);

        double incomingTangent = wind.dx() * -shoreZ + wind.dz() * shoreX;
        double weight = Math.clamp(slope / 6, 0, 1) * Math.clamp(incidence / 0.35, 0, 1);
        double tangent = incomingTangent * (1 - weight * (1 - speedRatio));
        double normal = Math.sqrt(Math.max(0, 1 - tangent * tangent));
        return new Travel(shoreX * normal - shoreZ * tangent, shoreZ * normal + shoreX * tangent, slowed);
    }

    public record Travel(double dx, double dz, SurfaceWaves.Wave wave) {}
}