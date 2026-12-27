package com.everterra.next.worldgen.geography.water;

import com.everterra.next.ecology.coastal.CoastalWorld;
import com.everterra.next.worlddata.WorldData;
import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/** Samples wind waves on exposed water in loaded chunks. */
public final class WindWaveWorld {
    public static final int TICK_INTERVAL = 8;
    private static final int SPACING = 3;
    private static final int WIDTH = 7;
    private static final int PATCHES_PER_TICK = 8;
    private static final Map<ServerLevel, Cache<BlockPos, Fetch>> FETCHES = new WeakHashMap<>();
    private static final Map<ServerLevel, Cache<BlockPos, DriftSite>> DRIFT_SITES = new WeakHashMap<>();

    private WindWaveWorld() {}

    public static void register() {
        WindWavePayload.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("waves").executes(call -> {
                            var source = call.getSource();
                            var position = BlockPos.containing(source.getPosition());
                            var sample = sample(source.getLevel(), position.getX(), position.getZ());
                            if (sample == null) {
                                source.sendFailure(Component.literal("Wave survey requires a loaded, exposed water surface."));
                                return 0;
                            }
                            var coast = SurfCurrentWorld.sample(source.getLevel(), sample.water(), sample);
                            var surf = coast.flow();
                            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                    "Wind heading %.0f°, wave heading %.0f°, speed %.2f blocks/s, fetch %d blocks, amplitude %.2f blocks, breakers %s, surf flow %.2f blocks/s%s, storm surge %.2f blocks, wave drift %.2f blocks/s.",
                                    Math.toDegrees(Math.atan2(sample.wind().dz(), sample.wind().dx())),
                                    Math.toDegrees(Math.atan2(sample.travel().dz(), sample.travel().dx())),
                                    sample.wave().speed() * 20, sample.fetch(), sample.wave().amplitude(), sample.wave().breaking() ? "active" : "calm",
                                    surf.speed() * 20, surf.ripSpeed() > 0.015 ? ", rip active" : "", coast.surgeHeight(),
                                    drift(source.getLevel(), sample.water()).speed() * 20)), false);
                            return 1;
                        }))));
    }

    public static void showSurface(ServerLevel level, long tick) {
        var players = level.players();
        if (players.isEmpty() || !PlanetTerrainDensity.usesPlanetTerrain(level.getChunkSource().getGenerator())) {
            return;
        }
        long round = tick / TICK_INTERVAL;
        var player = players.get(Math.floorMod(round, players.size()));
        if (!ServerPlayNetworking.canSend(player, WindWavePayload.TYPE)) {
            return;
        }
        boolean legacySurface = !ServerPlayNetworking.canSend(player, WaterSurfacePayload.TYPE);
        var center = player.blockPosition();
        int cellX = Math.floorDiv(center.getX(), SPACING);
        int cellZ = Math.floorDiv(center.getZ(), SPACING);
        int cells = WIDTH * WIDTH;
        int start = Math.floorMod(round / players.size(), cells) * PATCHES_PER_TICK;
        for (int i = 0; i < PATCHES_PER_TICK; i++) {
            int cell = (start + i) % cells;
            int x = (cellX + cell % WIDTH - WIDTH / 2) * SPACING;
            int z = (cellZ + cell / WIDTH - WIDTH / 2) * SPACING;
            var sample = sample(level, x, z);
            if (sample == null || Math.abs(center.getY() - sample.water().getY()) > 26) {
                continue;
            }
            var seiche = LakeSeicheWorld.sample(level, sample.water());
            LakeSeicheWorld.showRunup(level, player, sample.water(), seiche);
            boolean ocean = sample.water().getY() == level.getSeaLevel() - 1
                    && level.getBiome(sample.water()).is(BiomeTags.IS_OCEAN);
            if (!ocean && !broadWater(level, sample.water(), sample.wind())) continue;
            var wave = sample.wave();
            var travel = sample.travel();
            float surfaceShift = surfaceShift(level, sample, seiche);
            if (legacySurface && coverPatch(level, sample.water())) {
                var data = sheet(level, sample, surfaceShift, true);
                if (data != null) sendLegacyWave(player, data);
            }
            if (Math.abs(center.getY()-sample.water().getY())<12 && center.distSqr(sample.water())<24*24)
                com.everterra.next.worldgen.WorldSounds.wave(level,sample.water(),wave.amplitude(),wave.breaking());
            if (wave.breaking() && Math.cos(SurfaceWaves.phase(x, z, tick, travel.dx(), travel.dz(),
                    wave.wavelength(), wave.speed())) > 0.84) {
                level.sendParticles(player, ParticleTypes.SPLASH, false, false,
                        x + 0.5, sample.water().getY() + 0.94 + Math.max(0, surfaceShift) * 0.56,
                        z + 0.5, 2, 0.30, 0.05, 0.30, 0.08);
            }
        }
    }

    private static void sendLegacyWave(net.minecraft.server.level.ServerPlayer player, WindWavePayload.Murky data) {
        var wave = data.wave();
        var compatible = new WindWavePayload(wave.water(), wave.direction(), wave.amplitude(),
                Math.max(3.4f, wave.wavelength()), Math.max(0.12f, wave.speed()), wave.breaking());
        if (data.turbidity() >= 0.055 && ServerPlayNetworking.canSend(player, WindWavePayload.Murky.TYPE)) {
            ServerPlayNetworking.send(player, new WindWavePayload.Murky(compatible, data.height(), data.turbidity()));
        } else if (Math.abs(data.height()) > 0.01 && ServerPlayNetworking.canSend(player, WindWavePayload.SurfaceLevel.TYPE)) {
            ServerPlayNetworking.send(player, new WindWavePayload.SurfaceLevel(compatible, data.height()));
        } else {
            ServerPlayNetworking.send(player, compatible);
        }
    }

    static WindWavePayload.Murky surface(ServerLevel level, BlockPos water, boolean ocean) {
        var sample = sample(level, water.getX(), water.getZ());
        if (sample == null) return null;

        boolean windExposed = ocean || broadWater(level, water, sample.wind());
        var seiche = LakeSeicheWorld.sample(level, water);
        return sheet(level, sample, surfaceShift(level, sample, seiche), windExposed);
    }

    private static float surfaceShift(ServerLevel level, Sample sample, LakeSeicheWorld.Flow seiche) {
        var coast = SurfCurrentWorld.sample(level, sample.water(), sample);
        return (float) Math.clamp(seiche.height() + coast.surgeHeight(), -0.43, 0.43);
    }

    private static WindWavePayload.Murky sheet(ServerLevel level, Sample sample, float offset, boolean windExposed) {
        float turbidity = (float) CoastalWorld.suspendedSediment(level, sample.water());
        var wave = sample.wave();
        if ((!windExposed || wave.amplitude() < 0.012) && turbidity < 0.055 && Math.abs(offset) < 0.02) return null;

        var travel = sample.travel();
        float amplitude = (float) (windExposed ? Math.max(0.012, wave.amplitude()) : 0.012);
        var tile = new WindWavePayload(sample.water(), (float) Math.atan2(travel.dz(), travel.dx()), amplitude,
                (float) Math.max(1.8, wave.wavelength()), (float) Math.max(0.07, wave.speed()), windExposed && wave.breaking());
        return new WindWavePayload.Murky(tile, offset, turbidity);
    }

    private static boolean broadWater(ServerLevel level, BlockPos water, SurfaceWaves.Wind wind) {
        // Wind ripples need room across the water, even if a narrow river has a long fetch downstream.
        int left = crosswindWidth(level, water, -wind.dz(), wind.dx());
        int right = crosswindWidth(level, water, wind.dz(), -wind.dx());
        return left >= 3 && right >= 3 && left + right >= 13;
    }

    private static int crosswindWidth(ServerLevel level, BlockPos water, double dx, double dz) {
        for (int step = 1; step <= 10; step++) {
            if (!openAt(level, water.offset((int) Math.round(dx * step), 0, (int) Math.round(dz * step)))) return step - 1;
        }
        return 10;
    }

    public static Sample sample(ServerLevel level, int x, int z) {
        var chunk = WorldData.loadedChunk(level, x, z);
        if (chunk == null) {
            return null;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        var water = new BlockPos(x, y, z);
        if (!openAt(level, water)) {
            return null;
        }
        int depth = 0;
        var cursor = water.mutable();
        while (depth < 8 && chunk.getFluidState(cursor.setY(y - depth)).is(FluidTags.WATER)) {
            depth++;
        }
        long tick = level.getGameTime();
        var wind = MarineWorld.wind(level,x,z,tick,y==level.getSeaLevel()-1&&OceanSwellWorld.marine(level,water));
        int bearing = Math.floorMod((int) Math.round(Math.atan2(wind.dz(), wind.dx()) * (8 / Math.PI)), 16);
        var cache = FETCHES.computeIfAbsent(level, unused -> CacheBuilder.newBuilder().maximumSize(2048).build());
        var cached = cache.getIfPresent(water);
        if (cached == null || bearing != cached.bearing() || tick - cached.tick() >= 80 || tick < cached.tick()) {
            cached = new Fetch(bearing, tick, SurfaceWaves.fetch(wind, (dx, dz) -> openAt(level, water.offset(dx, 0, dz))));
            cache.put(water, cached);
        }
        var wave = SurfaceWaves.sample(wind, cached.distance(), depth);
        var travel = depth < 7 && wave.amplitude() > 0
                ? WaveRefraction.approach(wind, wave, depth, bottomDepth(level, water.west(4)), bottomDepth(level, water.east(4)),
                        bottomDepth(level, water.north(4)), bottomDepth(level, water.south(4)))
                : new WaveRefraction.Travel(wind.dx(), wind.dz(), wave);
        return new Sample(water, wind, cached.distance(), travel);
    }

    public static WaveDrift.Motion drift(ServerLevel level, BlockPos pos) {
        if (!PlanetTerrainDensity.usesPlanetTerrain(level.getChunkSource().getGenerator())
                || WorldData.loadedChunk(level, pos) == null) return WaveDrift.Motion.STILL;

        int surfaceY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - 1;
        int depth = surfaceY - pos.getY();
        if (depth < 0 || depth > 3) return WaveDrift.Motion.STILL;

        var water = pos.atY(surfaceY);
        long tick = level.getGameTime();
        var cache = DRIFT_SITES.computeIfAbsent(level, unused -> CacheBuilder.newBuilder().maximumSize(3072).build());
        var site = cache.getIfPresent(water);
        if (site == null || tick < site.sampledAt() || tick - site.sampledAt() >= 20) {
            var wind = MarineWorld.wind(level,water.getX(),water.getZ(),tick,surfaceY==level.getSeaLevel()-1&&OceanSwellWorld.marine(level,water));
            boolean ocean = surfaceY == level.getSeaLevel() - 1 && level.getBiome(water).is(BiomeTags.IS_OCEAN);
            var sample = wind.strength() >= 0.25 && openAt(level, water) && (ocean || broadWater(level, water, wind))
                    ? sample(level, water.getX(), water.getZ()) : null;
            site = new DriftSite(tick, sample == null ? null : sample.travel());
            cache.put(water, site);
        }
        return site.travel() == null || !openAt(level, water)
                ? WaveDrift.Motion.STILL : WaveDrift.sample(site.travel(), depth);
    }

    private static int bottomDepth(ServerLevel level, BlockPos water) {
        var chunk = WorldData.loadedChunk(level, water);
        if (chunk == null) return -1;
        if (!chunk.getFluidState(water).is(FluidTags.WATER)) return 0;
        int bottom = level.getHeight(Heightmap.Types.OCEAN_FLOOR, water.getX(), water.getZ()) - 1;
        return Math.clamp(water.getY() - bottom, 1, 12);
    }

    private static boolean coverPatch(ServerLevel level, BlockPos center) {
        return openAt(level, center.north().west()) && openAt(level, center.north().east())
                && openAt(level, center.south().west()) && openAt(level, center.south().east());
    }

    private static boolean openAt(ServerLevel level, BlockPos pos) {
        var chunk = WorldData.loadedChunk(level, pos);
        return chunk != null && chunk.getFluidState(pos).isSource() && chunk.getFluidState(pos).is(FluidTags.WATER)
                && chunk.getBlockState(pos.above()).isAir();
    }

    private record Fetch(int bearing, long tick, int distance) {}
    private record DriftSite(long sampledAt, WaveRefraction.Travel travel) {}

    public record Sample(BlockPos water, SurfaceWaves.Wind wind, int fetch, WaveRefraction.Travel travel) {
        public SurfaceWaves.Wave wave() {
            return travel.wave();
        }
    }
}
