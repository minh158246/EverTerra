package com.everterra.next.worldgen.geography.water;

import com.everterra.next.worlddata.WorldData;
import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Map;
import java.util.WeakHashMap;

/** Evaluates the surf field over loaded seawater and actual beach geometry. */
public final class SurfCurrentWorld {
    public static final int STORM_TICK_INTERVAL = 20;
    private static final Map<ServerLevel, Sites> LEVELS = new WeakHashMap<>();

    private SurfCurrentWorld() {}

    public static void tickStorm(ServerLevel level, long time) {
        if (!com.everterra.next.worldgen.geography.ocean.OceanCurrentWorld.enabled(level)) return;
        var state = LEVELS.computeIfAbsent(level, unused -> new Sites());
        double forcing = level.getRainLevel(1) * level.getThunderLevel(1);
        state.storm = CoastalStormSurge.advance(state.storm, forcing, STORM_TICK_INTERVAL);
    }

    public static SurfCurrents.Flow current(ServerLevel level, BlockPos pos) {
        return sample(level, pos).flow();
    }

    static Surface sample(ServerLevel level, BlockPos pos) {
        return sample(level, pos, null);
    }

    static Surface sample(ServerLevel level, BlockPos pos, WindWaveWorld.Sample knownWaves) {
        int sea = level.getSeaLevel() - 1;
        if (pos.getY() > sea || pos.getY() < sea - 6
                || !com.everterra.next.worldgen.geography.ocean.OceanCurrentWorld.enabled(level)) {
            return Surface.STILL;
        }
        var surface = pos.atY(sea);
        int center = depth(level, surface);
        if (center < 1 || center > 8 || !level.getBiome(surface).is(BiomeTags.IS_OCEAN)) {
            return Surface.STILL;
        }

        long tick = level.getGameTime();
        var world = LEVELS.computeIfAbsent(level, unused -> new Sites());
        var cached = world.cache.getIfPresent(surface);
        if (cached == null || tick - cached.tick() >= 32 || tick < cached.tick()) {
            if (tick != world.tick) {
                world.tick = tick;
                world.samples = 0;
            }
            if (world.samples++ >= 8) return Surface.STILL;
            var waves = knownWaves == null ? WindWaveWorld.sample(level, pos.getX(), pos.getZ()) : knownWaves;
            if (waves == null || !waves.water().equals(surface)) return Surface.STILL;

            SurfCurrents.DepthField bed = (x, z) -> depth(level, surface.offset(x, 0, z));
            var shore = SurfCurrents.shore(bed, waves.wind());
            var current = SurfCurrents.drift(bed, waves.wind(), shore, waves.wave().amplitude());
            cached = new Cached(tick, current, shore, waves.fetch());
            world.cache.put(surface, cached);
        }
        double influence = 1 - (sea - pos.getY()) * 0.10;
        var flow = cached.drift();
        var storm = CoastalStormSurge.sample(world.storm, cached.shore(), cached.fetch());
        return new Surface(new SurfCurrents.Flow((flow.vx() + storm.vx()) * influence,
                (flow.vz() + storm.vz()) * influence, flow.ripSpeed() * influence), storm.height());
    }

    private static int depth(ServerLevel level, BlockPos surface) {
        var chunk = WorldData.loadedChunk(level, surface);
        if (chunk == null) return -1;
        if (!chunk.getFluidState(surface).is(FluidTags.WATER)
                || !chunk.getBlockState(surface.above()).isAir()) return 0;
        int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, surface.getX(), surface.getZ()) - 1;
        return Math.clamp(surface.getY() - floor, 1, 12);
    }

    record Surface(SurfCurrents.Flow flow, double surgeHeight) {
        static final Surface STILL = new Surface(SurfCurrents.Flow.STILL, 0);
    }

    private record Cached(long tick, SurfCurrents.Flow drift, SurfCurrents.Shore shore, int fetch) {}

    private static final class Sites {
        private final Cache<BlockPos, Cached> cache = CacheBuilder.newBuilder().maximumSize(4096).build();
        private long tick = Long.MIN_VALUE;
        private int samples;
        private CoastalStormSurge.State storm = CoastalStormSurge.CLEAR;
    }
}

