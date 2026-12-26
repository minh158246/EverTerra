package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.EverTerraNext;
import com.everterra.next.ecology.coastal.CoastalWorld;
import com.everterra.next.ecology.marine.MarineWorld;
import com.everterra.next.impact.SedimentWorld;
import com.everterra.next.integration.MinecraftIntegration;
import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Climate;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Habitat;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.stream.Collectors;

public final class FreshwaterSurveyCommand {
    private static final int GRID_SIZE = 33;
    private static final boolean TRACE = Boolean.getBoolean("everterra.freshwater.trace");
    private static final Climate REFERENCE_CLIMATE = new Climate(500, 0.5, 0.75);

    private static final Set<ServerLevel> PENDING_LOCAL = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<ServerLevel> PENDING_REGIONAL = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<ServerLevel> PENDING_RECRUITMENT = Collections.newSetFromMap(new WeakHashMap<>());

    // A single on-demand worker avoids both worldgen starvation and parallel survey CPU spikes.
    private static final Executor SURVEY_EXECUTOR = new ThreadPoolExecutor(0, 1, 30, TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(), Thread.ofPlatform().name("EverTerra freshwater survey").daemon().factory());

    private FreshwaterSurveyCommand() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("rapids").executes(command -> {
                            var source = command.getSource();
                            double strength = FreshwaterCurrent.rapidAt(source.getLevel(), BlockPos.containing(source.getPosition()));
                            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                    "River whitewater strength %.0f%%.", strength * 100)), false);
                            return 1;
                        }))
                        .then(Commands.literal("freshwater")
                                .executes(command -> survey(command.getSource(), 1_000))
                                .then(Commands.literal("regional")
                                        .executes(command -> survey(command.getSource(), 25_000)))
                                .then(Commands.literal("loaded")
                                        .executes(command -> surveyLoadedChunk(command.getSource())))
                                .then(Commands.literal("recruitment")
                                        .executes(command -> surveyRecruitment(command.getSource()))))));
    }

    private static int survey(CommandSourceStack source, int step) {
        var level = source.getLevel();
        if (!level.dimension().equals(Level.OVERWORLD)) {
            source.sendFailure(Component.literal("EverTerra freshwater surveys require the Overworld."));
            return 0;
        }

        var pending = step == 1_000 ? PENDING_LOCAL : PENDING_REGIONAL;
        var generator = level.getChunkSource().getGenerator();
        boolean planet = PlanetTerrainDensity.usesPlanetTerrain(generator);
        if (planet) {
            step = Math.round((float) step / PlanetTerrainDensity.MODEL_BLOCKS_PER_WORLD_BLOCK);
        }
        int x = (int) Math.floor(source.getPosition().x());
        int z = (int) Math.floor(source.getPosition().z());
        int radius = GRID_SIZE / 2 * step;
        HydrologyRegion region = new HydrologyRegion(x - radius, z - radius, GRID_SIZE, GRID_SIZE, step);
        Supplier<HydrologyMap> sample;
        if (planet) {
            var state = level.getChunkSource().randomState();
            var surface = PlanetTerrainDensity.surfaceField(generator);
            sample = () -> HydrologyGenerator.generate(region, (blockX, blockZ) -> {
                double height = state.sampleBlockValueUncached(surface, blockX, 0, blockZ)
                        - PlanetTerrainDensity.SEA_LEVEL;
                return new HydrologyGenerator.Terrain(height, height >= 0);
            }, (blockX, blockZ) -> REFERENCE_CLIMATE);
        } else {
            long seed = level.getSeed();
            sample = () -> new GeographyEngine(seed).sampleHydrology(region, (blockX, blockZ) -> REFERENCE_CLIMATE);
        }
        if (!pending.add(level)) {
            source.sendFailure(Component.literal("A freshwater survey of this scale is already running in this world."));
            return 0;
        }
        // The worker uses only the seed or uncached density sampler, and never reads live chunks.
        long queued = TRACE ? System.nanoTime() : 0;
        CompletableFuture.supplyAsync(() -> {
            long started = TRACE ? System.nanoTime() : 0;
            var map = sample.get();
            if (TRACE) {
                EverTerraNext.LOGGER.info("Freshwater survey x={} z={} step={} queueMicros={} sampleMicros={}",
                        x, z, region.stepBlocks(), (started - queued) / 1_000, (System.nanoTime() - started) / 1_000);
            }
            return map;
        }, SURVEY_EXECUTOR).whenComplete((map, failure) ->
                level.getServer().execute(() -> {
                    pending.remove(level);
                    if (failure != null) {
                        EverTerraNext.LOGGER.warn("Could not sample the freshwater model", failure);
                        source.sendFailure(Component.literal("Could not sample the freshwater model."));
                    } else {
                        if (TRACE) {
                            EverTerraNext.LOGGER.info("Freshwater survey reply x={} z={} step={} totalMicros={}",
                                    x, z, region.stepBlocks(), (System.nanoTime() - queued) / 1_000);
                        }
                        showProjection(source, map, x, z);
                    }
                }));
        source.sendSuccess(() -> Component.literal("Sampling the freshwater model at " + x + ", " + z + "."), false);
        return 1;
    }

    private static void showProjection(CommandSourceStack source, HydrologyMap map, int x, int z) {
        var region = map.region();
        var habitats = new EnumMap<Habitat, Integer>(Habitat.class);
        for (int i = 0; i < region.cellCount(); i++) {
            habitats.merge(map.cell(i).ecosystem().habitat(), 1, Integer::sum);
        }
        String distribution = habitats.entrySet().stream()
                .map(entry -> habitatName(entry.getKey()) + " " + entry.getValue())
                .collect(Collectors.joining(", "));
        var center = map.cell(GRID_SIZE / 2, GRID_SIZE / 2);
        var outlet = map.cell(center.outletIndex());
        String summary = String.format(Locale.ROOT,
                "EverTerra freshwater model at (%d, %d), %dx%d grid, %d blocks per cell, "
                        + "reference runoff %.0f mm/year: %s, %.2f m³/s, %d upstream land cells including this cell. "
                        + "Outlet: %s at (%d, %d).",
                x, z, region.width(), region.height(), region.stepBlocks(), REFERENCE_CLIMATE.runoffMillimeters(),
                habitatName(center.ecosystem().habitat()), center.discharge(),
                center.contributingLandCells(), center.outlet().name().toLowerCase(Locale.ROOT).replace('_', ' '),
                outlet.blockX(), outlet.blockZ());
        source.sendSuccess(() -> Component.literal(summary), false);
        source.sendSuccess(() -> Component.literal("Habitat cells: " + distribution), false);
        var web = center.ecosystem().foodWeb();
        if (web.producers() > 0) {
            String foodWeb = String.format(Locale.ROOT,
                    "Food web support (0–1): producers %.2f, grazers %.2f, detritivores %.2f, "
                            + "small predators %.2f, apex predators %.2f.",
                    web.producers(), web.grazers(), web.detritivores(), web.smallPredators(), web.apexPredators());
            source.sendSuccess(() -> Component.literal(foodWeb), false);
        }
    }

    private static int surveyLoadedChunk(CommandSourceStack source) {
        var level = source.getLevel();
        if (!level.dimension().equals(Level.OVERWORLD)) {
            source.sendFailure(Component.literal("EverTerra freshwater surveys require the Overworld."));
            return 0;
        }

        var origin = BlockPos.containing(source.getPosition());
        var chunk = new ChunkPos(origin.getX() >> 4, origin.getZ() >> 4);
        if (!level.isLoaded(origin) || !level.areEntitiesLoaded(chunk.pack())) {
            source.sendFailure(Component.literal("The survey needs a loaded chunk with active entities."));
            return 0;
        }

        int surfaceWater = 0;
        int candidateBeds = 0;
        BlockPos deepestBed = null;
        int maxDepth = 0;
        var surface = new BlockPos.MutableBlockPos();
        for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
            for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
                int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
                if (y >= level.getMinY() && level.getFluidState(surface.set(x, y, z)).is(FluidTags.WATER)) {
                    surfaceWater++;
                }
                var water = FreshwaterPopulation.waterOverFreshwaterBed(level, x, z);
                if (water == null) {
                    continue;
                }
                candidateBeds++;
                int depth = 0;
                for (int waterY = water.getY(); waterY <= y; waterY++) {
                    if (!level.getFluidState(surface.set(x, waterY, z)).is(FluidTags.WATER)) {
                        break;
                    }
                    depth++;
                }
                if (depth > maxDepth) {
                    maxDepth = depth;
                    deepestBed = water;
                }
            }
        }
        String summary = String.format(Locale.ROOT,
                "Loaded chunk [%d, %d]: %d surface-water columns, %d columns with source water over mud or clay.",
                chunk.x(), chunk.z(), surfaceWater, candidateBeds);
        source.sendSuccess(() -> Component.literal(summary), false);
        if (deepestBed != null) {
            String depth = String.format(Locale.ROOT, "Deepest source-water column over mud or clay: %d blocks at %s.",
                    maxDepth, deepestBed.toShortString());
            source.sendSuccess(() -> Component.literal(depth), false);
        }
        return 1;
    }

    private static int surveyRecruitment(CommandSourceStack source) {
        var level = source.getLevel();
        if (!level.dimension().equals(Level.OVERWORLD)) {
            source.sendFailure(Component.literal("EverTerra freshwater surveys require the Overworld."));
            return 0;
        }
        if (FreshwaterWorldFeature.enabledFeature(level) == null
                || !(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator)) {
            source.sendFailure(Component.literal("Freshwater population is unavailable in this world configuration."));
            return 0;
        }
        if (!canSurveyRecruitment(source)) {
            return 0;
        }
        var origin = BlockPos.containing(source.getPosition());
        int x = origin.getX();
        int z = origin.getZ();
        if (FreshwaterPopulation.waterOverFreshwaterBed(level, x, z) == null) {
            source.sendFailure(Component.literal("No eligible water over mud or clay in this loaded column."));
            return 0;
        }
        if (!PENDING_RECRUITMENT.add(level)) {
            source.sendFailure(Component.literal("A freshwater recruitment survey is already running in this world."));
            return 0;
        }
        FreshwaterPopulation.sampleHabitat(level, generator, x, z, SURVEY_EXECUTOR).whenComplete((ecosystem, failure) ->
                level.getServer().execute(() -> {
                    PENDING_RECRUITMENT.remove(level);
                    if (failure != null) {
                        EverTerraNext.LOGGER.warn("Could not survey freshwater recruitment", failure);
                        source.sendFailure(Component.literal("Could not sample freshwater habitat."));
                        return;
                    }
                    var water = FreshwaterPopulation.waterOverFreshwaterBed(level, x, z);
                    if (water == null || ecosystem == null) {
                        source.sendFailure(Component.literal("The column no longer qualifies or has no freshwater habitat."));
                        return;
                    }
                    if (!canSurveyRecruitment(source)) {
                        return;
                    }
                    String result;
                    if (!CoastalWorld.allowsFreshwater(level, water, MarineWorld.active(level))) {
                        result = "blocked by salinity";
                    } else if (!SedimentWorld.permitsRecruitment(level, water)) {
                        result = "blocked by sediment";
                    } else {
                        var candidate = FreshwaterPopulation.candidate(level, water, ecosystem);
                        result = candidate == null ? "no candidate under current habitat and population rules"
                                : "candidate " + candidate.getDescription().getString();
                    }
                    String summary = "Freshwater recruitment at " + water.toShortString() + " ("
                            + habitatName(ecosystem.habitat()) + "): " + result + ".";
                    source.sendSuccess(() -> Component.literal(summary), false);
                }));
        source.sendSuccess(() -> Component.literal("Sampling freshwater recruitment at " + x + ", " + z + "."), false);
        return 1;
    }

    private static boolean canSurveyRecruitment(CommandSourceStack source) {
        var level = source.getLevel();
        if (!level.getGameRules().get(GameRules.SPAWN_MOBS)) {
            source.sendFailure(Component.literal("Freshwater recruitment is blocked by the spawn mobs game rule."));
            return false;
        }
        if (!level.tickRateManager().runsNormally() || !MinecraftIntegration.scheduledSimulationEnabled(level)) {
            source.sendFailure(Component.literal("Freshwater recruitment is paused by the simulation tick settings."));
            return false;
        }
        return true;
    }

    private static String habitatName(Habitat habitat) {
        return habitat.name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
