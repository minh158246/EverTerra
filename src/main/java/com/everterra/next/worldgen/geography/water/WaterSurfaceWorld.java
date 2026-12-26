package com.everterra.next.worldgen.geography.water;

import com.everterra.next.ecology.coastal.CoastalWorld;
import com.everterra.next.worlddata.WorldData;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterCurrent;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterWorldFeature;
import com.everterra.next.worldgen.geography.hydrology.RiverScenePayload;
import com.everterra.next.worldgen.geography.ocean.OceanCurrentWorld;
import com.everterra.next.worldgen.geography.ocean.OceanWhirlpoolPayload;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.WeakHashMap;

/** Publishes water surface samples with the chunks in which the water actually lies. */
public final class WaterSurfaceWorld {
    public static final int TICK_INTERVAL = 2;
    private static final int CHUNKS_PER_ROUND = 12;
    private static final Map<ServerLevel, Tracked> LEVELS = new WeakHashMap<>();

    private WaterSurfaceWorld() {}

    public static void watch(ServerLevel level, ServerPlayer player, LevelChunk chunk) {
        if (!ServerPlayNetworking.canSend(player, WaterSurfacePayload.TYPE)) return;
        if (!OceanCurrentWorld.enabled(level) && FreshwaterWorldFeature.enabledFeature(level) == null) return;

        var tracked = LEVELS.computeIfAbsent(level, unused -> new Tracked());
        var pos = chunk.getPos();
        var existing = tracked.chunks.get(pos);
        if (existing == null) {
            var entry = new Entry(pos);
            tracked.chunks.put(pos, entry);
            tracked.schedule(entry, level.getGameTime());
        } else if (existing.payload != null) {
            send(player, existing);
        }
    }

    public static void tick(ServerLevel level, long tick) {
        var tracked = LEVELS.get(level);
        if (tracked == null) return;

        for (int i = 0; i < CHUNKS_PER_ROUND; i++) {
            var entry = tracked.queue.peek();
            if (entry == null || entry.due > tick) break;
            tracked.queue.remove();

            var viewers = PlayerLookup.tracking(level, entry.pos).stream()
                    .filter(player -> ServerPlayNetworking.canSend(player, WaterSurfacePayload.TYPE)).toList();
            if (viewers.isEmpty() || WorldData.loadedChunk(level, entry.pos.getMinBlockX(), entry.pos.getMinBlockZ()) == null) {
                tracked.chunks.remove(entry.pos);
                continue;
            }

            var survey = survey(level, entry.pos);
            var previousWhirlpool = entry.whirlpool;
            entry.whirlpool = survey.whirlpool();
            if (entry.whirlpool != null || previousWhirlpool != null) {
                var update = entry.whirlpool != null ? entry.whirlpool
                        : new OceanWhirlpoolPayload(previousWhirlpool.center(), 0, 0, 0);
                for (var viewer : viewers) sendWhirlpool(viewer, update);
            }
            if (!Objects.equals(entry.scene, survey.scene()) || tick - entry.sceneSentAt >= 120) {
                entry.scene = survey.scene();
                entry.sceneSentAt = tick;
                for (var viewer : viewers) sendScene(viewer, entry.scene);
            }
            if (survey.pending() && entry.payload != null && ++entry.retries <= 5) {
                tracked.schedule(entry, tick + 12);
                continue;
            }
            if (survey.wet() || entry.payload == null || !entry.payload.currents().isEmpty() || !entry.payload.waves().isEmpty()) {
                entry.payload = survey.payload();
                for (var viewer : viewers) ServerPlayNetworking.send(viewer, entry.payload);
            }
            if (!survey.pending()) entry.retries = 0;
            int spread = Math.floorMod(entry.pos.hashCode(), 41);
            tracked.schedule(entry, tick + (survey.pending() ? 12 : (survey.wet() ? 116 : 470) + spread));
        }
    }

    private static void send(ServerPlayer player, Entry entry) {
        ServerPlayNetworking.send(player, entry.payload);
        sendScene(player, entry.scene);
        sendWhirlpool(player, entry.whirlpool);
    }

    private static void sendWhirlpool(ServerPlayer player, OceanWhirlpoolPayload payload) {
        if (payload != null && ServerPlayNetworking.canSend(player, OceanWhirlpoolPayload.TYPE)) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    private static void sendScene(ServerPlayer player, RiverScenePayload scene) {
        if (scene != null && ServerPlayNetworking.canSend(player, RiverScenePayload.TYPE)) {
            ServerPlayNetworking.send(player, scene);
        }
    }

    private static Survey survey(ServerLevel level, ChunkPos chunk) {
        var currents = new ArrayList<WaterSurfacePayload.Current>();
        var waves = new ArrayList<WindWavePayload.Murky>();
        boolean marine = OceanCurrentWorld.enabled(level);
        boolean freshwater = FreshwaterWorldFeature.enabledFeature(level) != null
                && level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator;
        boolean wet = false;
        boolean inland = false;
        boolean pending = false;
        var cursor = new BlockPos.MutableBlockPos();
        for (int dz = 0; dz < 16; dz += 2) for (int dx = 0; dx < 16; dx += 2) {
            boolean patch = dx % 8 == 4 && dz % 8 == 4;
            if (!patch && !freshwater) continue;

            int x = chunk.getMinBlockX() + dx;
            int z = chunk.getMinBlockZ() + dz;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            var water = cursor.set(x, y, z);
            var fluid = level.getFluidState(water);
            if (!fluid.is(FluidTags.WATER) || !level.getBlockState(water.above()).isAir()) continue;

            wet = true;
            boolean ocean = marine && y == level.getSeaLevel() - 1 && level.getBiome(water).is(BiomeTags.IS_OCEAN);
            inland |= !ocean;
            if (!fluid.isSource()) continue;
            if (patch && marine) {
                var wave = WindWaveWorld.surface(level, water, ocean || marine && y == level.getSeaLevel()-1 && OceanSwellWorld.marine(level,water));
                if (wave != null) waves.add(wave);
            }
            if (ocean) {
                if (!patch) continue;
                var current = OceanCurrentWorld.visibleFlow(level, water);
                if (current == null) {
                    pending = true;
                } else if (current.speed() >= 0.003) {
                    currents.add(new WaterSurfacePayload.Current(water.immutable(), (float) current.vx(),
                            (float) current.vz(), (float) current.thermalAnomaly(), true));
                }
            } else if (freshwater) {
                var current = FreshwaterCurrent.surfaceFlow(level, (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator(), water);
                if (current != null) currents.add(current);
                pending |= !FreshwaterCurrent.surfacePrepared(level, chunk);
            }
        }
        var scene = inland && freshwater
                ? FreshwaterCurrent.scene(level, (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator(), chunk)
                : new RiverScenePayload(chunk, List.of(), List.of());
        var whirlpool = marine && wet ? OceanCurrentWorld.whirlpoolSurface(level, chunk) : null;
        return new Survey(new WaterSurfacePayload(chunk, currents, waves, MarineWorld.salt(level)), scene, whirlpool, wet, pending);
    }

    private record Survey(WaterSurfacePayload payload, RiverScenePayload scene, OceanWhirlpoolPayload whirlpool,
                          boolean wet, boolean pending) {}

    private static final class Tracked {
        private final Map<ChunkPos, Entry> chunks = new HashMap<>();
        private final PriorityQueue<Entry> queue = new PriorityQueue<>(
                Comparator.comparingLong((Entry entry) -> entry.due).thenComparingLong(entry -> entry.order));
        private long order;

        void schedule(Entry entry, long time) {
            entry.due = time;
            entry.order = order++;
            queue.add(entry);
        }
    }

    private static final class Entry {
        private final ChunkPos pos;
        private long due;
        private long order;
        private int retries;
        private WaterSurfacePayload payload;
        private RiverScenePayload scene;
        private OceanWhirlpoolPayload whirlpool;
        private long sceneSentAt;

        Entry(ChunkPos pos) {
            this.pos = pos;
        }
    }
}