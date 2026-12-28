package com.everterra.next.ecology.coastal;

import com.everterra.next.impact.SedimentWorld;
import com.everterra.next.worlddata.WorldData;
import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.everterra.next.worldgen.geography.hydrology.RiverWeatherWorld;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

public final class CoastalWorld {
    private static final Map<ServerLevel, TideSites> TIDE_SITES = new WeakHashMap<>();
    private static final int TIDE_SURVEYS_PER_TICK = 8;

    private CoastalWorld() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("coastal").executes(command -> {
                            var source = command.getSource();
                            var pos = BlockPos.containing(source.getPosition());
                            var sample = sample(source.getLevel(), pos.getX(), pos.getZ());
                            if (sample == null) {
                                source.sendFailure(Component.literal("Coastal survey requires loaded water at sea level."));
                                return 0;
                            }
                            String salt = Double.isFinite(sample.salinityPpt())
                                    ? String.format(Locale.ROOT, "%.2f ppt", sample.salinityPpt()) : "unknown";
                            var phase = phase(source.getLevel(),pos.getX(),pos.getZ());
                            var current = CoastalTides.current(sample, phase);
                            double sediment = sediment(source.getLevel(), pos.atY(source.getLevel().getSeaLevel() - 1), sample, phase);
                            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                    "Coastal %s, salinity %s, ocean path %d blocks, river path %d blocks, "
                                            + "tidal height %.0f%%, flow %.2f blocks/s and suspended sediment %.0f%%.",
                                    sample.habitat(), salt, sample.oceanDistance(), sample.riverDistance(),
                                    phase.height() * 100, current.speed() * 20, sediment * 100)), false);
                            return 1;
                        }))));
    }

    public static CoastalEcology.Sample sample(ServerLevel level, int x, int z) {
        if (!level.dimension().equals(Level.OVERWORLD)) {
            return null;
        }
        int y = level.getSeaLevel() - 1;
        double tide = phase(level,x,z).height();
        var cursor = new BlockPos.MutableBlockPos();
        return CoastalEcology.sample((dx, dz) -> cellAt(level, cursor.set(x + dx, y, z + dz)), tide);
    }

    public static CoastalTides.Motion tidalMotion(ServerLevel level, BlockPos pos) {
        int surface = level.getSeaLevel() - 1;
        if (pos.getY() > surface || pos.getY() < surface - 8
                || !com.everterra.next.worldgen.geography.ocean.OceanCurrentWorld.enabled(level)) {
            return CoastalTides.Motion.STILL;
        }
        var water = pos.atY(surface);
        var chunk = WorldData.loadedChunk(level, water);
        if (chunk == null || !chunk.getFluidState(water).is(FluidTags.WATER)
                || surface - level.getHeight(Heightmap.Types.OCEAN_FLOOR, pos.getX(), pos.getZ()) > 12) {
            return CoastalTides.Motion.STILL;
        }

        var shape = cachedCoast(level, water);
        var current = CoastalTides.current(shape,phase(level,water.getX(),water.getZ()));
        double depthScale = 1.0 - (surface - pos.getY()) * 0.055;
        return new CoastalTides.Motion(current.vx() * depthScale, current.vz() * depthScale);
    }

    public static double suspendedSediment(ServerLevel level, BlockPos water) {
        if (water.getY() != level.getSeaLevel() - 1 || WorldData.loadedChunk(level, water) == null
                || water.getY() - level.getHeight(Heightmap.Types.OCEAN_FLOOR, water.getX(), water.getZ()) > 18) return 0;
        var weather = RiverWeatherWorld.sample(level, water);
        if (weather.sediment() < 0.045 && weather.runoff() < 0.19 && SedimentWorld.turbidity(level, water) < 0.20) {
            return 0;
        }

        return sediment(level,water,cachedCoast(level,water),phase(level,water.getX(),water.getZ()));
    }

    private static CoastalTides.Phase phase(ServerLevel level,int x,int z){
        long salt=com.everterra.next.worldgen.geography.water.MarineWorld.salt(level);
        if(salt==0)return CoastalTides.phase(level.getGameTime());
        var tide=com.everterra.next.worldgen.geography.water.MarineDynamics.tide(salt,x,z,level.getGameTime());
        return new CoastalTides.Phase(Math.clamp(.5+.43*tide.height(),0,1),Math.clamp(tide.rate(),-1,1));
    }

    private static double sediment(ServerLevel level, BlockPos water, CoastalEcology.Sample coast, CoastalTides.Phase phase) {
        if (coast == null || coast.habitat() != CoastalEcology.Habitat.ESTUARY) return 0;
        var toward = coast.towardRiver();
        var upstream = toward == null ? water : water.offset(toward.dx(), 0, toward.dz());
        return EstuarySediment.concentration(coast, RiverWeatherWorld.sample(level, upstream),
                SedimentWorld.turbidity(level, upstream), phase);
    }

    private static CoastalEcology.Sample cachedCoast(ServerLevel level, BlockPos water) {
        long now = level.getGameTime();
        var sites = TIDE_SITES.computeIfAbsent(level, unused -> new TideSites());
        var location = sites.cache.getIfPresent(water);
        if (location == null || now - location.time() >= 80 || now < location.time()) {
            if (sites.tick != now) {
                sites.tick = now;
                sites.surveys = 0;
            }
            if (sites.surveys++ >= TIDE_SURVEYS_PER_TICK) return null;
            location = new TideSite(now, sample(level, water.getX(), water.getZ()));
            sites.cache.put(water, location);
        }
        return location.shape();
    }

    public static CoastalEcology.Cell cellAt(ServerLevel level, int x, int y, int z) {
        return cellAt(level, new BlockPos(x, y, z));
    }

    private static CoastalEcology.Cell cellAt(ServerLevel level, BlockPos pos) {
        var chunk = WorldData.loadedChunk(level, pos);
        if (chunk == null) {
            return CoastalEcology.Cell.UNLOADED;
        }
        if (!chunk.getFluidState(pos).is(FluidTags.WATER)) {
            return CoastalEcology.Cell.LAND;
        }
        // Source classification uses the saved biome cell, without display interpolation.
        var biome = chunk.getNoiseBiome(pos.getX() >> 2, pos.getY() >> 2, pos.getZ() >> 2);
        if (biome.is(BiomeTags.IS_OCEAN)) {
            return CoastalEcology.Cell.OCEAN;
        }
        return biome.is(BiomeTags.IS_RIVER) ? CoastalEcology.Cell.RIVER : CoastalEcology.Cell.WATER;
    }

    public static boolean allowsFreshwater(ServerLevel level, BlockPos water, boolean marineActive) {
        if(com.everterra.next.worldgen.KunlunWorld.saline(level,water)||com.everterra.next.worldgen.KunlunWorld.thermal(level,water))return false;
        if (!marineActive || Math.abs(water.getY() - (level.getSeaLevel() - 1)) > 3) {
            return true;
        }
        var coast = sample(level, water.getX(), water.getZ());
        return allowsFreshwater(true, coast == null ? Double.NaN : coast.salinityPpt());
    }

    public static boolean allowsFreshwater(boolean marineActive, double salinityPpt) {
        return !marineActive || !Double.isFinite(salinityPpt) || salinityPpt < 5;
    }

    private record TideSite(long time, CoastalEcology.Sample shape) {}

    private static final class TideSites {
        private final Cache<BlockPos, TideSite> cache = CacheBuilder.newBuilder().maximumSize(4096).build();
        private long tick = Long.MIN_VALUE;
        private int surveys;
    }
}

