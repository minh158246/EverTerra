package com.everterra.next.worldgen;

import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/** Block-scale relief layered onto the geographic model before the surface is quantized. */
final class PlanetLocalRelief {
    private final SimplexNoise broad;
    private final SimplexNoise ridge;
    private final SimplexNoise detail;
    private final double rangeCos;
    private final double rangeSin;
    private final double rangePhase;
    private final MountainRanges scatteredRanges;

    PlanetLocalRelief(long seed) {
        broad = new SimplexNoise(new LegacyRandomSource(seed ^ 0x597F6B7D08CE1035L));
        ridge = new SimplexNoise(new LegacyRandomSource(seed ^ 0x763A5791AB102D72L));
        detail = new SimplexNoise(new LegacyRandomSource(seed ^ 0x6754BD719715ACBFL));
        var layout = new LegacyRandomSource(seed ^ 0x6CB8B774A002F93BL);
        double rangeAngle = layout.nextDouble() * Math.TAU;
        rangeCos = Math.cos(rangeAngle);
        rangeSin = Math.sin(rangeAngle);
        rangePhase = layout.nextDouble() * Math.TAU;
        scatteredRanges = new MountainRanges(seed);
    }

    double heightAboveSea(double base, double mountainFactor, int x, int z, boolean roundedMountains,
                          boolean alpineRange, boolean alpinePeaks, boolean linkedRanges, boolean scattered) {
        double coast = 3.8 * detail.get(x / 46.0, z / 46.0) + 1.8 * broad.get(x / 135.0, z / 135.0);
        if (base < 0) {
            double seabed = 9 * broad.get(x / 215.0, z / 215.0) + 3 * detail.get(x / 47.0, z / 47.0);
            // Blend at the waterline so the seabed and land meet continuously.
            return base + Mth.lerp(smooth(0, 14, -base), coast + fine(x, z), seabed);
        }

        if (scattered) {
            double regional = smooth(-0.62, 0.50, unit(broad, x, z, 2100));
            double uplift = 0.68 + 0.32 * smooth(0.09, 0.56, Math.max(mountainFactor, regional * 0.68));
            double hills = 17 * unit(broad, x, z, 320) + 6 * unit(detail, x, z, 92);
            double mountains = scatteredRanges.elevation(x, z);
            double spurs = Math.min(1, mountains / 45) * (5 * unit(ridge, x, z, 110) + 3 * unit(detail, x, z, 42));
            return base + Mth.lerp(smooth(8, 38, base), coast, hills + uplift * mountains + spurs) + fine(x, z);
        }
        if (linkedRanges) return linkedRangeHeight(base, mountainFactor, x, z, coast);
        if (alpineRange) return alpineHeight(base, mountainFactor, x, z, coast, alpinePeaks);
        if (roundedMountains) return mountainHeight(base, mountainFactor, x, z, coast);

        double inland = smooth(2, 24, base);
        double warpedX = x + 92 * broad.get(x / 274.0, z / 274.0);
        double warpedZ = z + 92 * detail.get(x / 274.0, z / 274.0);
        double hills = 18 * broad.get(warpedX / 220, warpedZ / 220) + 7 * detail.get(x / 54.0, z / 54.0);
        double province = smooth(-0.28, 0.54, broad.get(x / 790.0, z / 790.0));
        double mountain = smooth(0.05, 0.47, Math.max(mountainFactor, province * 0.65));
        double crest = 1 - Math.abs(ridge.get(warpedX / 170, warpedZ / 170));
        double ridges = Math.pow(crest, 2.7) * 105 + 32 * broad.get(x / 340.0, z / 340.0);
        return base + Mth.lerp(inland, coast, hills + mountain * ridges) + fine(x, z);
    }

    private double linkedRangeHeight(double base, double mountainFactor, int x, int z, double coast) {
        double across = -x * rangeSin + z * rangeCos + 225 * unit(broad, x, z, 1720)
                + 54 * unit(ridge, x, z, 520);
        double along = x * rangeCos + z * rangeSin + 117 * unit(detail, x, z, 800)
                + 49 * unit(broad, x, z, 440);
        double axis = Math.IEEEremainder(across, 960);
        double distance = Math.abs(axis);
        double shoulder = Math.exp(-square(axis / 285));
        double skyline = Math.exp(-square(axis / 124));
        double alongCrest = along + rangePhase * 365 / Math.TAU - axis * 0.42;
        double crestOffset = Math.IEEEremainder(alongCrest, 365);
        // A broad apron and continuous crest carry the range across the saddles.
        // The summit has different slopes along and across the ridge, with a small rounded tip.
        double side = axis - 22 * unit(detail, x, z, 150);
        double summit = Math.max(0, 1 - softenedDistance(side, 6) / 142
                - softenedDistance(crestOffset, 8) / 172);
        double amplitude = 0.91 + 0.42 * unit(ridge, x, z, 680);
        double spurPhase = alongCrest * Math.TAU / 365 - axis * (axis < 0 ? -0.017 : 0.012);
        double spur = square(0.5 + 0.5 * Math.cos(spurPhase));
        double flank = smooth(24, 102, distance) * (1 - smooth(155, 310, distance));
        double foothills = 17 * unit(broad, x, z, 255) + 4 * unit(detail, x, z, 65);
        double regional = smooth(-0.56, 0.50, unit(broad, x, z, 1500));
        double uplift = smooth(0.035, 0.56, Math.max(mountainFactor, regional * 0.76));
        double height = 67 * shoulder + 62 * skyline + 75 * amplitude * Math.pow(summit, 1.3)
                + 28 * flank * (spur - 0.39);
        return base + Mth.lerp(smooth(5, 42, base), coast, foothills + uplift * height) + fine(x, z);
    }

    private static double softenedDistance(double value, double radius) {
        return Math.sqrt(square(value) + square(radius)) - radius;
    }

    private static double square(double value) {
        return value * value;
    }

    private double alpineHeight(double base, double mountainFactor, int x, int z, double coast, boolean sharpened) {
        double across = -x * rangeSin + z * rangeCos;
        double along = x * rangeCos + z * rangeSin;
        across += 220 * unit(broad, x, z, 1700);
        along += 72 * unit(detail, x, z, 670);
        if (sharpened) along += 32 * unit(broad, x, z, 385);

        // Repeating ranges are bent by regional noise, with broad space for valleys between them.
        double axis = Math.IEEEremainder(across, 960);
        double shoulder = Math.exp(-Math.pow(axis / (sharpened ? 185 : 175), 2));
        double spine = Math.exp(-Math.pow(axis / 86, 2));
        double peakPhase = along * Math.TAU / 340 + rangePhase;
        double wave = 0.5 + 0.5 * Math.cos(peakPhase);
        double peaks = Math.pow(wave, 1.8);
        double summitVariation = 0.84 + 0.30 * unit(broad, x, z, 550);

        // Oblique spur crests separate tributary hollows and fade into the lower shoulder.
        double spurPhase = peakPhase - axis * (axis < 0 ? -0.022 : 0.017);
        double spur = Math.pow(0.5 + 0.5 * Math.cos(spurPhase), 2);
        double flank = smooth(20, 80, Math.abs(axis)) * (1 - smooth(125, 240, Math.abs(axis)));
        double foothills = 22 * unit(broad, x, z, 260) + 5 * unit(detail, x, z, 65);
        double province = smooth(-0.53, 0.50, unit(broad, x, z, 1500));
        double regionalUplift = Math.max(mountainFactor, province * 0.76);
        double uplift = sharpened ? smooth(0.035, 0.55, regionalUplift) : smooth(0.06, 0.58, regionalUplift);
        double range = 44 * shoulder + (22 + 106 * peaks * summitVariation) * spine
                + 31 * flank * (spur - 0.30);
        if (sharpened) {
            // Give each broad peak a narrower, slightly offset summit, leaving the saddles open.
            double summitAxis = axis - 16 * unit(detail, x, z, 165);
            double crown = Math.pow(wave, 8) * Math.exp(-Math.pow(summitAxis / 39, 2));
            range += 5 * shoulder + 23 * summitVariation * crown - 7 * flank * (1 - spur);
        }
        return base + Mth.lerp(smooth(5, 34, base), coast, foothills + uplift * range) + fine(x, z);
    }

    private double mountainHeight(double base, double mountainFactor, int x, int z, double coast) {
        double warpedX = x + 60 * unit(broad, x, z, 420);
        double warpedZ = z + 60 * unit(detail, x, z, 420);
        double foothills = 26 * unit(broad, warpedX, warpedZ, 270)
                + 6 * unit(detail, x, z, 68);
        double province = smooth(-0.47, 0.43, unit(broad, x, z, 1000));
        double uplift = smooth(0.06, 0.48, Math.max(mountainFactor, province * 0.72));

        // Round the ridge crest and vary its elevation along the range with a separate field.
        double axis = unit(ridge, warpedX, warpedZ, 320);
        double ridgeProfile = Math.exp(-3.5 * axis * axis);
        double massif = smooth(-0.65, 0.50, unit(detail, warpedX, warpedZ, 490));
        double range = 12 + (40 + 92 * massif) * ridgeProfile - 14 * smooth(0.24, 0.80, Math.abs(axis));
        double gullies = 6 * unit(ridge, x, z, 81) * uplift;
        return base + Mth.lerp(smooth(5, 33, base), coast, foothills + uplift * range + gullies) + fine(x, z);
    }

    private static double unit(SimplexNoise noise, double x, double z, double wavelength) {
        return Mth.clamp(noise.get(x / wavelength, z / wavelength) * 0.5, -1, 1);
    }

    private double fine(int x, int z) {
        return 1.15 * detail.get(x / 16.0, z / 16.0);
    }

    private static double smooth(double start, double end, double value) {
        double t = Mth.clamp((value - start) / (end - start), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
