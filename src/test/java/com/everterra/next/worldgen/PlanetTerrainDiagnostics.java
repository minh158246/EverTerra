package com.everterra.next.worldgen;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

import java.util.ArrayDeque;

public final class PlanetTerrainDiagnostics {
    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        require(PlanetTerrainDensity.modelCoordinate(-32768) == -4_194_304, "Local scale changed");
        require(PlanetTerrainDensity.modelCoordinate(32768) == 4_194_304, "Local scale changed");
        int previous = 0;
        for (int world = 1_000; world <= 30_000_000; world += 1_000) {
            int projected = PlanetTerrainDensity.modelCoordinate(world);
            require(projected > previous, "Non-increasing model coordinate at " + world);
            require(projected < 2_100_000_000, "Projection exceeded the model range");
            require(PlanetTerrainDensity.modelCoordinate(-world) == -projected, "Asymmetric projection");
            previous = projected;
        }
        for (long seed : new long[]{12345, 42, 987654321}) {
            var first = new PlanetTerrainDensity.Terrain(seed);
            var second = new PlanetTerrainDensity.Terrain(seed);
            for (var field : new PlanetTerrainDensity[]{PlanetTerrainDensity.MOUNTAIN_HEIGHT,
                    PlanetTerrainDensity.ALPINE_HEIGHT, PlanetTerrainDensity.ALPINE_PEAKS_HEIGHT,
                    PlanetTerrainDensity.LINKED_RANGES_HEIGHT, PlanetTerrainDensity.SCATTERED_RANGES_HEIGHT,
                    PlanetTerrainDensity.BASIN_HEIGHT}) {
                for (int boundary : new int[]{-29_999_984, -8_000_000, 0, 8_000_000, 29_999_984}) {
                    float west = first.sample(field, boundary - 1, 0, boundary);
                    float east = first.sample(field, boundary, 0, boundary);
                    require(east == second.sample(field, boundary, 0, boundary), field + ": seed repeated differently");
                    require(west == second.sample(field, boundary - 1, 0, boundary), field + ": order changed the seam");
                    require(Float.isFinite(west) && Float.isFinite(east), field + ": non-finite elevation");
                }
            }
        }
        var terrain = new PlanetTerrainDensity.Terrain(12345);
        double legacy = relief(terrain, PlanetTerrainDensity.HEIGHT, 32790, -28672);
        double revised = relief(terrain, PlanetTerrainDensity.MOUNTAIN_HEIGHT, 32790, -28672);
        require(revised >= 18 && revised >= legacy * 1.5, "The former flat test site still lacks local relief");
        double ocean = relief(terrain, PlanetTerrainDensity.MOUNTAIN_HEIGHT, -33026, -32527);
        require(ocean >= 5 && ocean <= 38, "The former deep-ocean site lacks bounded seabed relief");
        System.out.printf(java.util.Locale.ROOT, "Visual regression transects: inland %.1f -> %.1f, seabed %.1f blocks%n",
                legacy, revised, ocean);
        var wall = new PlanetTerrainDensity.Terrain(-4248324556238751128L);
        float before = steepest(wall, PlanetTerrainDensity.RELIEF_HEIGHT);
        float after = steepest(wall, PlanetTerrainDensity.MOUNTAIN_HEIGHT);
        double span = relief(wall, PlanetTerrainDensity.MOUNTAIN_HEIGHT, 131, -12307);
        System.out.printf(java.util.Locale.ROOT, "Wall fixture: maximum one-block step %.2f -> %.2f, regional rise %.1f%n", before, after, span);
        require(after <= 4.0 && after <= 0.4 * before, "The mountain still has a near-vertical step");
        require(span >= 40, "Smoothing flattened the mountain");
        float alpineStep = steepest(wall, PlanetTerrainDensity.ALPINE_HEIGHT);
        double alpineSpan = relief(wall, PlanetTerrainDensity.ALPINE_HEIGHT, 131, -12307);
        System.out.printf(java.util.Locale.ROOT, "Alpine fixture: maximum one-block step %.2f, regional rise %.1f%n",
                alpineStep, alpineSpan);
        require(alpineStep <= 4 && alpineSpan >= 30, "The alpine range must retain relief without walls");
        compareAlpinePeaks(wall);
        compareLinkedRanges(wall);
        checkScatteredRanges();
        checkOceanFloor();
        System.out.println("PASS planet projection, three seeds and chunk seams through both world borders");
    }

    private static void checkOceanFloor() {
        for (long seed : new long[]{-4248324556238751128L, 42L, 12345L}) {
            var model = new PlanetTerrainDensity.Terrain(seed);
            var repeat = new PlanetTerrainDensity.Terrain(seed);
            int deep = 0, shallow = 0, trenches = 0, shelf = 0, land = 0;
            int deepest = 0, atX = 0, atZ = 0;
            for (int i = -40; i <= 40; i++) for (int k = -40; k <= 40; k++) {
                int x = 864 * i, z = 864 * k;
                float height = model.sample(PlanetTerrainDensity.BASIN_HEIGHT, x, 0, z);
                float c = model.sample(PlanetTerrainDensity.BASIN_CONTINENTALNESS, x, 0, z);
                int d = PlanetTerrainDensity.SEA_LEVEL - (int) Math.ceil(height);
                require(height >= -48 && height <= 305, "basin exceeded dimension limits");
                if (c < -0.455f) {
                    require(d >= 50, "deep ocean at shallow water");
                    deep++;
                    if (d <= 71) shallow++;
                    if (d >= 100) trenches++;
                    if (d > deepest) { deepest = d; atX = x; atZ = z; }
                } else if (c < -0.19f) {
                    require(d >= 4 && d < 50, "ocean outside the shelf");
                    shelf++;
                } else if (c < -0.11f) {
                    require(d >= -3 && d <= 3, "shore biome far above or below waterline");
                }
                float old = model.sample(PlanetTerrainDensity.SCATTERED_RANGES_HEIGHT, x, 0, z);
                if (old > 100) {
                    require(old == height, "coastal change altered inland mountains");
                    land++;
                }
                if (i % 9 == 0 && k % 5 == 0) {
                    float west = repeat.sample(PlanetTerrainDensity.BASIN_HEIGHT, x-1, 0, z);
                    require(height == repeat.sample(PlanetTerrainDensity.BASIN_HEIGHT, x, 0, z), "basin repeatability");
                    if (d > 10) require(Math.abs(height - west) < 4, "discontinuous seabed at chunk seam");
                    require(Math.abs(model.sample(PlanetTerrainDensity.BASIN_DEPTH, x, (int) height, z)
                            - (height - (int) height) / 32) < 1e-5, "density and ocean floor disagree");
                }
            }
            require(deep>400 && shallow>20 && trenches>60 && shelf>50 && land>200, "missing basin relief or land");
            System.out.printf("PASS basin seed=%d deep=%d shelf=%d deep50-71=%d trenches100+=%d max=%d at=[%d,%d] inland=%d%n",
                    seed, deep, shelf, shallow, trenches, deepest, atX, atZ, land);
        }
    }

    private static void checkScatteredRanges() {
        int size = 129;
        var first = new MountainRanges(42L);
        var repeat = new MountainRanges(42L);
        var other = new MountainRanges(12345L);
        boolean[] uplands = new boolean[size * size];
        int high = 0, changed = 0;
        for (int i = 0; i < uplands.length; i++) {
            int x = (i % size - size / 2) * 32;
            int z = (i / size - size / 2) * 32;
            double elevation = first.elevation(x, z);
            uplands[i] = elevation >= 55;
            if (uplands[i]) high++;
            if (uplands[i] != (other.elevation(x, z) >= 55)) changed++;
            require(elevation == repeat.elevation(x, z), "Range layout changes across the same seed");
        }
        int chains = 0;
        var pending = new ArrayDeque<Integer>();
        int[] offsets = {-1, 1, -size, size};
        for (int i = 0; i < uplands.length; i++) {
            if (!uplands[i]) continue;
            pending.add(i);
            uplands[i] = false;
            int count = 0;
            while (!pending.isEmpty()) {
                int at = pending.remove();
                count++;
                for (int offset : offsets) {
                    int next = at + offset;
                    if (next < 0 || next >= uplands.length || !uplands[next]
                            || (offset == -1 && at % size == 0) || (offset == 1 && at % size == size - 1)) continue;
                    uplands[next] = false;
                    pending.add(next);
                }
            }
            if (count >= 24) chains++;
        }
        System.out.printf(java.util.Locale.ROOT, "Scattered ranges: %d separate high footprints, %.1f%% high terrain, %.1f%% changed by seed%n",
                chains, 100.0 * high / uplands.length, 100.0 * changed / uplands.length);
        require(chains >= 6, "A regional sample must contain several separate mountain chains");
        require(high > uplands.length * 0.05 && high < uplands.length * 0.40, "Ranges leave lowland between chains");
        require(changed > uplands.length * 0.10, "Changing the seed needs to change the layout");
    }

    private static void compareLinkedRanges(PlanetTerrainDensity.Terrain terrain) {
        var oldField = PlanetTerrainDensity.ALPINE_PEAKS_HEIGHT;
        var field = PlanetTerrainDensity.LINKED_RANGES_HEIGHT;
        float oldSaddle = Float.POSITIVE_INFINITY;
        float saddle = Float.POSITIVE_INFINITY;
        for (int i = 1; i < 20; i++) {
            int x = 379 - 60 * i / 20, z = -12083 - 312 * i / 20;
            oldSaddle = Math.min(oldSaddle, terrain.sample(oldField, x, 0, z));
            saddle = Math.min(saddle, terrain.sample(field, x, 0, z));
        }
        float step = Math.max(steepest(terrain, field, -560, -12669), steepest(terrain, field, -565, -13060));
        double oldShoulder = terrain.sample(oldField, 245, 0, -12218);
        double shoulder = terrain.sample(field, 245, 0, -12218);
        System.out.printf(java.util.Locale.ROOT, "Linked ranges: saddle %.1f -> %.1f, lower shoulder %.1f -> %.1f, maximum site step %.2f%n",
                oldSaddle, saddle, oldShoulder, shoulder, step);
        require(saddle >= oldSaddle + 8, "The saddle must carry the crest between the peaks");
        require(shoulder > oldShoulder, "The lower mountain needs a broader shoulder");
        require(step < 2.5, "The reported sites must not form steep block steps");
    }

    private static void compareAlpinePeaks(PlanetTerrainDensity.Terrain terrain) {
        var legacy = PlanetTerrainDensity.ALPINE_HEIGHT;
        var peaks = PlanetTerrainDensity.ALPINE_PEAKS_HEIGHT;
        int oldHigh = 0;
        int newHigh = 0;
        for (int z = -14147; z <= -10051; z += 64) {
            for (int x = -1669; x <= 2427; x += 64) {
                float oldElevation = terrain.sample(legacy, x, 0, z);
                float newElevation = terrain.sample(peaks, x, 0, z);
                if (oldElevation >= 180) oldHigh++;
                if (newElevation >= 180) newHigh++;
                if (oldElevation < PlanetTerrainDensity.SEA_LEVEL - 8) {
                    require(oldElevation == newElevation, "Alpine summit layout changed the seabed");
                }
            }
        }
        float oldSummit = terrain.sample(legacy, 379, 0, -12099);
        float newSummit = terrain.sample(peaks, 379, 0, -12099);
        float oldFlank = terrain.sample(legacy, 339, 0, -12099);
        float newFlank = terrain.sample(peaks, 339, 0, -12099);
        float step = Math.max(steepest(terrain, peaks, 131, -12307), steepest(terrain, peaks, 379, -12099));
        System.out.printf(java.util.Locale.ROOT,
                "Alpine Peaks: Y180+ columns %d -> %d of 4225, summit %.1f -> %.1f, 40-block drop %.1f -> %.1f, max step %.2f%n",
                oldHigh, newHigh, oldSummit, newSummit, oldSummit - oldFlank, newSummit - newFlank, step);
        require(newHigh > oldHigh && newHigh <= oldHigh * 1.5, "High mountain terrain must gain moderate coverage");
        require(newSummit - newFlank > oldSummit - oldFlank + 4, "The tested summit did not get sharper");
        require(step <= 4, "The sharper summit or former wall gained a steep step");
    }

    private static float steepest(PlanetTerrainDensity.Terrain terrain, PlanetTerrainDensity field) {
        return steepest(terrain, field, 131, -12307);
    }

    private static float steepest(PlanetTerrainDensity.Terrain terrain, PlanetTerrainDensity field, int centerX, int centerZ) {
        int nonFinite = 0;
        float steepest = 0;
        for (int z = centerZ - 64; z <= centerZ + 64; z++) {
            for (int x = centerX - 64; x <= centerX + 64; x++) {
                float h = terrain.sample(field, x, 0, z);
                float nextX = terrain.sample(field, x + 1, 0, z);
                float nextZ = terrain.sample(field, x, 0, z + 1);
                if (!Float.isFinite(h)) nonFinite++;
                if (Float.isFinite(h) && Float.isFinite(nextX)) steepest = Math.max(steepest, Math.abs(h - nextX));
                if (Float.isFinite(h) && Float.isFinite(nextZ)) steepest = Math.max(steepest, Math.abs(h - nextZ));
            }
        }
        require(nonFinite == 0, "A column elevation is non-finite");
        return steepest;
    }

    private static double relief(PlanetTerrainDensity.Terrain terrain, PlanetTerrainDensity field, int x, int z) {
        float low = Float.POSITIVE_INFINITY;
        float high = Float.NEGATIVE_INFINITY;
        for (int dz = -128; dz <= 128; dz += 8) {
            for (int dx = -128; dx <= 128; dx += 8) {
                float elevation = terrain.sample(field, x + dx, 0, z + dz);
                low = Math.min(low, elevation);
                high = Math.max(high, elevation);
            }
        }
        return high - low;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
