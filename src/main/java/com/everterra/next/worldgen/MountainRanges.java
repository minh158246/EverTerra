package com.everterra.next.worldgen;

import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

/** Finite mountain chains with seed-owned origins, bearings, and profiles in block coordinates. */
final class MountainRanges {
    private static final int SPACING = 1176;
    private final long seed;
    private final ThreadLocal<Range[]> cache = ThreadLocal.withInitial(() -> new Range[16]);

    MountainRanges(long seed) {
        this.seed = seed;
    }

    double elevation(int x, int z) {
        int cellX = Math.floorDiv(x, SPACING);
        int cellZ = Math.floorDiv(z, SPACING);
        var ranges = cache.get();
        double highest = 0;
        for (int row = cellZ - 1; row <= cellZ + 1; row++) {
            for (int col = cellX - 1; col <= cellX + 1; col++) {
                int slot = (col & 3) + (row & 3) * 4;
                Range range = ranges[slot];
                if (range == null || range.cellX() != col || range.cellZ() != row) {
                    range = create(col, row);
                    ranges[slot] = range;
                }
                highest = Math.max(highest, range.elevation(x, z));
            }
        }
        return highest;
    }

    private Range create(int cellX, int cellZ) {
        Origin origin = origin(cellX, cellZ);
        boolean hasRoom = true;
        for (int row = cellZ - 1; row <= cellZ + 1; row++) {
            for (int col = cellX - 1; col <= cellX + 1; col++) {
                if (col == cellX && row == cellZ) continue;
                Origin nearby = origin(col, row);
                double dx = origin.x() - nearby.x(), dz = origin.z() - nearby.z();
                if (dx * dx + dz * dz < 645 * 645 && Long.compareUnsigned(nearby.priority(), origin.priority()) < 0) {
                    hasRoom = false;
                }
            }
        }
        var random = new LegacyRandomSource(seed ^ Mth.getSeed(cellX, 19273, cellZ));
        double angle = random.nextDouble() * Math.PI;
        double halfLength = 345 + random.nextDouble() * 195;
        double width = 185 + random.nextDouble() * 102;
        double height = 105 + random.nextDouble() * 48;
        double peakSpacing = 160 + random.nextDouble() * 112;
        return new Range(cellX, cellZ, origin.x(), origin.z(), Math.sin(angle), Math.cos(angle), halfLength, width,
                hasRoom ? height : 0, peakSpacing, random.nextDouble() * Math.TAU);
    }

    private Origin origin(int cellX, int cellZ) {
        var random = new LegacyRandomSource(seed ^ Mth.getSeed(cellX, 14219, cellZ));
        return new Origin((cellX + 0.5) * SPACING + random.nextDouble() * 790 - 395,
                (cellZ + 0.5) * SPACING + random.nextDouble() * 790 - 395, random.nextLong());
    }

    private record Origin(double x, double z, long priority) {}

    record Range(int cellX, int cellZ, double x, double z, double sine, double cosine, double halfLength,
                 double width, double height, double peakSpacing, double phase) {
        double elevation(int blockX, int blockZ) {
            if (height == 0) return 0;
            double dx = blockX - x, dz = blockZ - z;
            double along = dx * cosine + dz * sine;
            if (Math.abs(along) >= halfLength) return 0;
            double u = along / halfLength;
            double turn = 68 * Math.sin(u * 2.8 + phase) + 25 * Math.sin(u * 6.0 - phase);
            double across = dz * cosine - dx * sine - turn;
            // The toe disappears before touching the next range in open terrain.
            if (Math.abs(across) >= width) return 0;
            double toes = 1 - smooth(Math.abs(across) / width);
            double taper = 1 - smooth((Math.abs(u) - 0.38) / 0.62);
            double corridor = 1 - smooth(Math.abs(across) / (width * 0.60));
            double crestPhase = (along - across * 0.46) * Math.TAU / peakSpacing + phase;
            double peak = 1 - Math.abs(Math.IEEEremainder(crestPhase, Math.TAU)) / Math.PI;
            double summit = peak * peak * (0.90 + 0.10 * Math.cos(along / 116 + phase));
            double spur = 0.5 + 0.5 * Math.cos(crestPhase - across / 37);
            return height * taper * (0.48 * toes + (0.18 + 0.38 * summit) * corridor
                    + 0.09 * toes * (1 - corridor) * spur);
        }
    }

    private static double smooth(double value) {
        double t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
