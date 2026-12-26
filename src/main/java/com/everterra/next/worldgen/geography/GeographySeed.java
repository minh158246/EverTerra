package com.everterra.next.worldgen.geography;

/**
 * Provides deterministic, independent seeds for planetary geography systems.
 */
public final class GeographySeed {

    private static final long CONTINENTAL_SALT = 0x4F1BBCDCBFA54001L;
    private static final long OCEAN_SALT       = 0x6A09E667F3BCC909L;
    private static final long COASTAL_SALT     = 0x3C6EF372FE94F82BL;
    private static final long ISLAND_SALT      = 0x510E527FADE682D1L;
    private static final long TERRAIN_SALT     = 0x9B05688C2B3E6C1FL;

    private final long worldSeed;

    public GeographySeed(long worldSeed) {
        this.worldSeed = worldSeed;
    }

    public long worldSeed() {
        return worldSeed;
    }

    public long continentalSeed() {
        return derive(CONTINENTAL_SALT);
    }

    public long oceanSeed() {
        return derive(OCEAN_SALT);
    }

    public long coastalSeed() {
        return derive(COASTAL_SALT);
    }

    public long islandSeed() {
        return derive(ISLAND_SALT);
    }

    public long terrainSeed() {
        return derive(TERRAIN_SALT);
    }

    private long derive(long salt) {
        return mix64(worldSeed ^ salt);
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
