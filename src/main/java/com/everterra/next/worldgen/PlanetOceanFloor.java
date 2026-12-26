package com.everterra.next.worldgen;

import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;

/** Maps the tectonic model onto the available water column. All samples are in world space. */
final class PlanetOceanFloor {
    private final SimplexNoise basin;
    private final SimplexNoise channel;
    private final SimplexNoise bed;

    PlanetOceanFloor(long seed) {
        basin = new SimplexNoise(new LegacyRandomSource(seed ^ 0x36F70851C297E4B1L));
        channel = new SimplexNoise(new LegacyRandomSource(seed ^ 0x58B3C4DE7AC4E2F9L));
        bed = new SimplexNoise(new LegacyRandomSource(seed ^ 0xA8D81E337F51931BL));
    }

    double heightAboveSea(double relief, double base, double continents, int x, int z) {
        // Undo only the climate mapping, preserving the original continental margin and island mask.
        double offshore = (-continents - 0.15) / 1.3;
        if (offshore <= -0.025) return relief;
        double region = basin.get(x / 1560.0, z / 1560.0);
        double shelf = (17 + 5 * region) * smooth(-0.025, 0.092, offshore)
                + 12 * smooth(0.065, 0.21, offshore);
        double margin = -relief + shelf * (1 - smooth(24, 90, -base));
        double open = smooth(0.115, 0.33, offshore);
        if (open <= 0) return -margin;

        // Broad basins and warped narrow troughs run across chunk boundaries. The original
        // seabed includes the plate displacement, the local slopes and the short ripples.
        double wx = x + 145 * channel.get(x / 850.0, z / 850.0);
        double wz = z + 108 * bed.get(x / 730.0, z / 730.0);
        double flank = bed.get(wx / 342.0, wz / 342.0);
        double axis = Math.abs(channel.get(wx / 685.0, wz / 685.0));
        double trough = (1 - smooth(0, 0.21, axis)) * smooth(-0.45, 0.28, region + 0.4 * flank);
        double deep = 86 + 0.62 * (-base - 86) + (base - relief)
                + 21 * region + 11 * flank + 25 * trough;
        double depth = Mth.lerp(open, margin, deep);
        // Leave at least 16 blocks above the bottom of the dimension without a clipped abyssal plain.
        return depth > 96 ? -96 - 15 * Math.tanh((depth - 96) / 15) : -depth;
    }

    static float climate(float height, float continents) {
        float depth = PlanetTerrainDensity.SEA_LEVEL - height;
        // Overworld multi-noise boundaries are -0.455 (deep), -0.19 (ocean), -0.11 (shore).
        // A land basin or an inland lowland is not part of the ocean.
        if (continents > -0.10f || depth < -3) return Math.max(-0.09f, continents);
        if (depth < 4) return -0.15f;
        if (depth < 50) return Mth.lerp((depth - 4) / 46, -0.23f, -0.43f);
        return Mth.lerp(Math.min((depth - 50) / 58, 1), -0.49f, -0.99f);
    }

    private static double smooth(double low, double high, double value) {
        double t = Math.clamp((value - low) / (high - low), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
