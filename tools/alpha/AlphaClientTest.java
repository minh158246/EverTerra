package everterra.alpha;

import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterPopulation;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterWorldFeature;
import com.mojang.blaze3d.platform.InputConstants;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.structures.OceanMonumentStructure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AlphaClientTest implements FabricClientGameTest {
    private static final Logger LOG = LoggerFactory.getLogger("everterra_alpha_test");
    private static final BlockPos BELL = new BlockPos(2051, 220, 2049);
    private static final BlockPos PLACEMENT = new BlockPos(2052, 220, 2049);
    private static final List<String> PACKS = List.of("freshwater", "marine", "survival", "agriculture", "husbandry",
            "forestry", "mining", "construction", "settlements", "human_impact").stream()
            .map(name -> "everterra_next:" + name).toList();

    @Override
    public void runTest(ClientGameTestContext context) {
        String selectedProfile = System.getProperty("everterra.alpha.profile");
        if ("renderer-control".equals(selectedProfile)) {
            context.waitTicks(60);
            context.takeScreenshot("renderer-control-title");
            LOG.info("ALPHA PASS renderer-control");
            return;
        }
        if ("new-defaults".equals(selectedProfile)) {
            runNewDefaults(context);
            return;
        }
        if ("relief-review".equals(selectedProfile)) {
            runNewDefaults(context);
            runPlanet(context, true);
            LOG.info("ALPHA PASS relief-review");
            return;
        }
        if ("wall".equals(selectedProfile)) {
            runWall(context);
            return;
        }
        if ("rivers".equals(selectedProfile)) {
            runRivers(context);
            return;
        }
        if ("freshwater-scheduler".equals(selectedProfile)) {
            runFreshwaterScheduler(context);
            return;
        }
        if ("terrain-survey".equals(selectedProfile) || "coastal-forks".equals(selectedProfile)) {
            runTerrainSurvey(context, "coastal-forks".equals(selectedProfile));
            return;
        }
        if ("planet".equals(selectedProfile) || "planet-smoke".equals(selectedProfile)) {
            runPlanet(context, "planet-smoke".equals(selectedProfile));
            return;
        }
        if ("both".equals(selectedProfile)) {
            runProfile(context, false);
            runProfile(context, true);
        } else {
            runProfile(context, "packs".equals(selectedProfile));
        }
    }

    private static void runFreshwaterScheduler(ClientGameTestContext context) {
        var anchor = new BlockPos(-424, 224, -380);
        var fresh = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
            settings.setName("EverTerra freshwater scheduler");
            settings.setSeed("12345");
            settings.setGameMode(SelectedGameMode.CREATIVE);
            settings.setAllowCommands(true);
        }).create();
        var save = fresh.getWorldSave();
        try (fresh) {
            var reload = fresh.getServer().computeOnServer(minecraft -> {
                var selected = new ArrayList<>(minecraft.getPackRepository().getSelectedIds());
                selected.removeAll(PACKS);
                selected.add("everterra_next:freshwater");
                return minecraft.reloadResources(selected);
            });
            context.waitFor(client -> reload.isDone(), 2400);
            reload.join();
        }

        try (var world = save.open()) {
            var server = world.getServer();
            check(server.computeOnServer(minecraft -> FreshwaterWorldFeature.enabledFeature(minecraft.overworld()) != null),
                    "Freshwater is enabled in the scheduler fixture");
            server.runCommand("gamerule minecraft:spawn_mobs false");
            server.runCommand("gamemode spectator @a");
            server.runCommand("tp @a -423.5 224 -379.5");
            world.getConnection().waitForChunksDownload(1200);
            server.runCommand("forceload add -464 -420 -384 -340");
            server.waitFor(minecraft -> minecraft.overworld().areEntitiesLoaded(
                    ChunkPos.pack(-28, -24)), 1200);
            var existingWater = server.computeOnServer(minecraft -> freshwaterColumns(minecraft.overworld(), anchor));
            check(existingWater.size() >= 60, "Scheduler fixture needs at least 60 natural freshwater columns");
            LOG.info("Freshwater scheduler prepared {} eligible test columns", existingWater.size());

            server.runCommand("fill -461 219 -417 -387 222 -343 minecraft:glass");
            server.runCommand("setblock -424 223 -380 minecraft:glass");
            server.computeOnServer(minecraft -> {
                var level = minecraft.overworld();
                for (var pos : existingWater) {
                    level.setBlockAndUpdate(pos.atY(219), Blocks.CLAY.defaultBlockState());
                    level.setBlockAndUpdate(pos.atY(220), Blocks.WATER.defaultBlockState());
                    level.setBlockAndUpdate(pos.atY(221), Blocks.WATER.defaultBlockState());
                    level.setBlockAndUpdate(pos.atY(222), Blocks.AIR.defaultBlockState());
                }
                return null;
            });
            var tank = new AABB(-461, 219, -417, -386, 223, -342);
            server.runCommand("gamerule minecraft:spawn_mobs true");

            long start = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
            server.waitFor(minecraft -> minecraft.overworld().getGameTime() >= start + 250, 800);
            check(server.computeOnServer(minecraft -> taggedTadpoles(minecraft.overworld(), tank)) == 0,
                    "A spectator must not anchor freshwater recruitment");

            var queuedSite = new BlockPos(-454, 220, -384);
            Runnable stale = server.computeOnServer(minecraft -> {
                var player = minecraft.getPlayerList().getPlayers().getFirst();
                player.setGameMode(GameType.CREATIVE);
                Runnable job = holdRecruitment(minecraft.overworld(), queuedSite, player);
                player.setGameMode(GameType.SPECTATOR);
                return job;
            });
            stale.run();
            long released = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
            server.waitFor(minecraft -> minecraft.overworld().getGameTime() >= released + 4, 120);
            check(server.computeOnServer(minecraft -> taggedTadpoles(minecraft.overworld(), tank)) == 0,
                    "A player who switches to spectator during sampling must not spawn a tadpole");

            for (var destination : List.of(Level.OVERWORLD, Level.NETHER)) {
                Runnable displaced = server.computeOnServer(minecraft -> {
                    var player = minecraft.getPlayerList().getPlayers().getFirst();
                    player.setGameMode(GameType.CREATIVE);
                    Runnable job = holdRecruitment(minecraft.overworld(), queuedSite, player);
                    // The Nether case preserves X/Z so it checks the dimension guard independently.
                    var target = java.util.Objects.requireNonNull(minecraft.getLevel(destination));
                    double x = anchor.getX() + (destination.equals(Level.OVERWORLD) ? 96.5 : 0.5);
                    check(player.teleportTo(target, x, 224, anchor.getZ() + 0.5, Set.of(), 0, 0, false),
                            "The player must move before the pending sample completes");
                    return job;
                });
                displaced.run();
                long moved = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
                server.waitFor(minecraft -> minecraft.overworld().getGameTime() >= moved + 4, 120);
                check(server.computeOnServer(minecraft -> taggedTadpoles(minecraft.overworld(), tank)) == 0,
                        "A departed player must not recruit in the original tank: " + destination.identifier());
                server.computeOnServer(minecraft -> {
                    var player = minecraft.getPlayerList().getPlayers().getFirst();
                    player.setGameMode(GameType.SPECTATOR);
                    check(player.teleportTo(minecraft.overworld(), anchor.getX() + 0.5, 224, anchor.getZ() + 0.5,
                            Set.of(), 0, 0, false), "The player must return to the fixture");
                    return null;
                });
            }
            LOG.info("Freshwater scheduler rejected pending spawns after an out-of-range teleport and a dimension switch");

            var site = new AABB(queuedSite).inflate(1.0);
            Runnable drained = server.computeOnServer(minecraft -> {
                var level = minecraft.overworld();
                var player = minecraft.getPlayerList().getPlayers().getFirst();
                player.setGameMode(GameType.CREATIVE);
                Runnable job = holdRecruitment(level, queuedSite, player);
                // Enclose the column so neighboring source blocks cannot refill it.
                for (var neighbor : List.of(queuedSite.north(), queuedSite.south(), queuedSite.east(), queuedSite.west())) {
                    level.setBlockAndUpdate(neighbor, Blocks.GLASS.defaultBlockState());
                    level.setBlockAndUpdate(neighbor.above(), Blocks.GLASS.defaultBlockState());
                }
                level.setBlockAndUpdate(queuedSite, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(queuedSite.above(), Blocks.AIR.defaultBlockState());
                return job;
            });
            drained.run();
            long drainedAt = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
            server.waitFor(minecraft -> minecraft.overworld().getGameTime() >= drainedAt + 4, 120);
            server.computeOnServer(minecraft -> {
                var level = minecraft.overworld();
                check(level.getBlockState(queuedSite).isAir() && level.getBlockState(queuedSite.above()).isAir(),
                        "Drained source column must stay empty during the check");
                check(taggedTadpoles(level, site) == 0,
                        "Removing both water blocks during sampling must prevent recruitment at the dry site");
                return null;
            });
            LOG.info("Freshwater scheduler rejected recruitment after both source blocks were removed");

            Runnable valid = server.computeOnServer(minecraft -> {
                var player = minecraft.getPlayerList().getPlayers().getFirst();
                player.setGameMode(GameType.CREATIVE);
                var level = minecraft.overworld();
                level.setBlockAndUpdate(queuedSite, Blocks.WATER.defaultBlockState());
                level.setBlockAndUpdate(queuedSite.above(), Blocks.WATER.defaultBlockState());
                return holdRecruitment(level, queuedSite, player);
            });
            valid.run();
            server.waitFor(minecraft -> taggedTadpoles(minecraft.overworld(), site) > 0, 120);
            server.computeOnServer(minecraft -> {
                var level = minecraft.overworld();
                minecraft.getPlayerList().getPlayers().getFirst().setGameMode(GameType.SPECTATOR);
                level.getEntities(EntityTypes.TADPOLE, tank,
                        entity -> entity.entityTags().contains("everterra_freshwater")).forEach(net.minecraft.world.entity.Entity::discard);
                return null;
            });
            LOG.info("Freshwater scheduler rejected an in-flight spectator switch and recruited at the same site with an active player");

            server.runCommand("gamerule everterra_next:simulation_ticks false");
            server.runCommand("gamemode creative @a");
            long paused = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
            server.waitFor(minecraft -> minecraft.overworld().getGameTime() >= paused + 250, 800);
            check(server.computeOnServer(minecraft -> taggedTadpoles(minecraft.overworld(), tank)) == 0,
                    "Paused simulation must not recruit");

            server.runCommand("gamerule everterra_next:simulation_ticks true");
            long resumed = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
            server.waitFor(minecraft -> taggedTadpoles(minecraft.overworld(), tank) > 0, 1800);
            long elapsed = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) - resumed;
            LOG.info("Freshwater scheduler recruited a tagged tadpole within {} game ticks after resuming", elapsed);
        }
        LOG.info("ALPHA PASS freshwater-scheduler");
    }

    private static Runnable holdRecruitment(ServerLevel level, BlockPos position, ServerPlayer player) {
        var task = new AtomicReference<Runnable>();
        Executor hold = task::set;
        try {
            var method = FreshwaterPopulation.class.getDeclaredMethod(
                    "refresh", ServerLevel.class, int.class, int.class, ServerPlayer.class, Executor.class);
            method.setAccessible(true);
            check((boolean) method.invoke(null, level, position.getX(), position.getZ(), player, hold),
                    "The live freshwater recruitment accepted the fixture");
            return java.util.Objects.requireNonNull(task.get(), "The sampler was not scheduled");
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not hold the scheduled freshwater sample for the test", exception);
        }
    }

    private static List<BlockPos> freshwaterColumns(ServerLevel level, BlockPos anchor) {
        var columns = new ArrayList<BlockPos>();
        var pos = new BlockPos.MutableBlockPos();
        for (int dz = -36; dz <= 36; dz++) {
            for (int dx = -36; dx <= 36; dx++) {
                if (dx * dx + dz * dz < 144) {
                    continue;
                }
                int x = anchor.getX() + dx;
                int z = anchor.getZ() + dz;
                if (!level.areEntitiesLoaded(ChunkPos.pack(x >> 4, z >> 4))) {
                    continue;
                }
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                for (int y = top; y >= Math.max(level.getMinY() + 1, top - 24); y--) {
                    pos.set(x, y, z);
                    var fluid = level.getFluidState(pos);
                    if (!fluid.is(FluidTags.WATER) || !fluid.isSource()) {
                        continue;
                    }
                    var bed = level.getBlockState(pos.below());
                    if (bed.is(Blocks.CLAY) || bed.is(Blocks.MUD)) {
                        columns.add(pos.immutable());
                        break;
                    }
                }
            }
        }
        return columns;
    }

    private static int taggedTadpoles(ServerLevel level, AABB bounds) {
        return level.getEntities(EntityTypes.TADPOLE, bounds,
                entity -> entity.isAlive() && entity.entityTags().contains("everterra_freshwater")).size();
    }

    private static void runTerrainSurvey(ClientGameTestContext context, boolean verifyCoast) {
        var preset = ResourceKey.create(Registries.WORLD_PRESET, Identifier.parse("everterra_next:terrain_survey"));
        context.runOnClient(client -> {
            client.options.renderDistance().set(8);
            client.options.simulationDistance().set(5);
        });
        long seed = Long.getLong("everterra.survey.seed", -4248324556238751128L);
        var fresh = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
            settings.setName("EverTerra bare terrain survey");
            settings.setSeed(Long.toString(seed));
            settings.setGameMode(SelectedGameMode.CREATIVE);
            settings.setAllowCommands(true);
            settings.setWorldType(settings.getNormalPresetList().stream()
                    .filter(entry -> entry.preset().is(preset)).findFirst().orElseThrow());
        }).create();
        var save = fresh.getWorldSave();
        int[] before;
        try (fresh) {
            var server = fresh.getServer();
            check(server.computeOnServer(minecraft -> PlanetTerrainDensity.usesTerrainSurvey(minecraft.overworld().getChunkSource().getGenerator())
                    && FreshwaterWorldFeature.enabledFeature(minecraft.overworld()) != null), "Survey terrain and native rivers were selected");
            server.runCommand("gamemode spectator @a");
            server.runCommand("weather clear");
            server.runCommand("time set noon");
            context.getInput().pressKey(InputConstants.KEY_F1);
            captureRiverView(context, fresh, "survey-overhead", new BlockPos(-71, 248, -12708),
                    new BlockPos(-71, 143, -12708), 0, 83);
            var site = server.computeOnServer(minecraft -> writeTerrainSurvey(minecraft.overworld(), false, 200));
            LOG.info("TERRAIN SURVEY reported 200-block area trees {} water {} minimum Y{} maximum Y{} largest wet footprint {} longest span {}",
                    site[0], site[1], site[2], site[3], site[4], site[5]);
            before = server.computeOnServer(minecraft -> writeTerrainSurvey(minecraft.overworld(), true, 320));
            LOG.info("TERRAIN SURVEY before trees {} water {} minimum Y{} maximum Y{} largest wet footprint {} longest span {}",
                    before[0], before[1], before[2], before[3], before[4], before[5]);
            check(before[0] == 0, "No trees or giant mushrooms in the reported forest area");
            check(before[4] >= 100 && before[5] >= 40, "Visible water forms a reach across the survey area");
            if (verifyCoast) {
                var fork = server.computeOnServer(minecraft -> findGeneratedFork(minecraft.overworld()));
                check(fork != null, "Both generated branches connect to the sea with dry land between them");
                LOG.info("COASTAL FORK verified main {} arm {} main sea {} arm sea {} upstream {}",
                        fork.main(), fork.arm(), fork.mainSea(), fork.armSea(), fork.upstream());
                captureRiverView(context, fresh, "coastal-fork", fork.upstream().offset(0, 79, 0), fork.main(), 0, 88);
                server.computeOnServer(minecraft -> writeTerrainSurvey(minecraft.overworld(), true, 128,
                        fork.main().getX(), fork.main().getZ(), "coastal-fork-map.png"));
            }
            context.runOnClient(client -> client.options.renderDistance().set(4));
            context.waitTicks(25);
        }
        if (verifyCoast) {
            LOG.info("ALPHA PASS coastal-forks");
            return;
        }
        try (var reopened = save.open()) {
            var after = reopened.getServer().computeOnServer(minecraft -> writeTerrainSurvey(minecraft.overworld(), false, 320));
            LOG.info("TERRAIN SURVEY reloaded trees {} water {} minimum Y{} maximum Y{} largest wet footprint {} longest span {}",
                    after[0], after[1], after[2], after[3], after[4], after[5]);
            check(after[0] == 0 && after[5] >= 40, "Tree-free terrain and river persist after reload");
        }
        LOG.info("ALPHA PASS terrain-survey");
    }

    private static FreshwaterWorldFeature.CoastalFork findGeneratedFork(ServerLevel level) {
        var shore = new BlockPos(-406, 62, -10469);
        for (int radius : new int[]{1, 3}) {
            var forks = FreshwaterWorldFeature.coastalForks(level, shore, radius);
            LOG.info("COASTAL FORK model candidates {} at tile radius {}", forks.size(), radius);
            for (var fork : forks) {
                if (!visibleWater(level, fork.main()) || !visibleWater(level, fork.arm()) || !visibleWater(level, fork.upstream())) continue;
                if (!visibleWater(level, fork.mainSea()) || !visibleWater(level, fork.armSea())) continue;
                if (level.getHeight(Heightmap.Types.OCEAN_FLOOR, fork.mainSea().getX(), fork.mainSea().getZ()) >= 63
                        || level.getHeight(Heightmap.Types.OCEAN_FLOOR, fork.armSea().getX(), fork.armSea().getZ()) >= 63) continue;
                var middle = new BlockPos((fork.main().getX() + fork.arm().getX()) / 2, 62,
                        (fork.main().getZ() + fork.arm().getZ()) / 2);
                if (visibleWater(level, middle)) continue;
                if (connectedWater(level, fork.upstream(), fork.main(), null, null)
                        && connectedWater(level, fork.upstream(), fork.arm(), null, null)
                        && connectedWater(level, fork.main(), fork.mainSea(), fork.mainSea(), fork.arm())
                        && connectedWater(level, fork.arm(), fork.armSea(), fork.armSea(), fork.main())) return fork;
            }
        }
        return null;
    }

    private static boolean connectedWater(ServerLevel level, BlockPos start, BlockPos end, BlockPos downstream, BlockPos otherArm) {
        var pending = new ArrayDeque<BlockPos>();
        var visited = new java.util.HashSet<BlockPos>();
        var columns = new java.util.HashMap<BlockPos, WetColumn>();
        pending.add(start);
        visited.add(start);
        while (!pending.isEmpty()) {
            var at = pending.remove();
            if (at.equals(end)) return true;
            var here = columns.computeIfAbsent(at, point -> wetColumn(level, point));
            for (var direction : Direction.Plane.HORIZONTAL) {
                var next = at.relative(direction);
                if (Math.abs(next.getX() - start.getX()) > 44 || Math.abs(next.getZ() - start.getZ()) > 44) continue;
                if (downstream != null && (next.getX() - start.getX()) * (downstream.getX() - start.getX())
                        + (next.getZ() - start.getZ()) * (downstream.getZ() - start.getZ()) < -8) continue;
                if (otherArm != null && horizontalDistanceSquared(next, otherArm) < horizontalDistanceSquared(next, start)) continue;
                if (visited.contains(next)) continue;
                var there = columns.computeIfAbsent(next, point -> wetColumn(level, point));
                if (there.bottom() <= here.top() && here.bottom() <= there.top()) {
                    visited.add(next);
                    pending.add(next);
                }
            }
        }
        return false;
    }

    private static int horizontalDistanceSquared(BlockPos a, BlockPos b) {
        int dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }

    private static boolean visibleWater(ServerLevel level, BlockPos point) {
        return wetColumn(level, point).top() >= 0;
    }

    private record WetColumn(int bottom, int top) {}

    private static WetColumn wetColumn(ServerLevel level, BlockPos point) {
        var chunk = level.getChunk(point.getX() >> 4, point.getZ() >> 4);
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, point.getX(), point.getZ());
        var probe = point.mutable();
        for (int y = top; y >= Math.max(53, top - 18); y--) {
            var state = chunk.getBlockState(probe.setY(y));
            if (state.getFluidState().is(FluidTags.WATER) || state.is(Blocks.ICE)) {
                int bottom = y;
                while (bottom > 49 && chunk.getFluidState(probe.setY(bottom - 1)).is(FluidTags.WATER)) bottom--;
                return new WetColumn(bottom, y);
            }
            if (state.isSolid()) break;
        }
        return new WetColumn(Integer.MAX_VALUE, Integer.MIN_VALUE);
    }

    private static int[] writeTerrainSurvey(ServerLevel level, boolean image, int size) {
        return writeTerrainSurvey(level, image, size, -71, -12708, "terrain-survey-map.png");
    }

    private static int[] writeTerrainSurvey(ServerLevel level, boolean image, int size, int centerX, int centerZ, String name) {
        int minX = centerX - size / 2, minZ = centerZ - size / 2;
        int[] ground = new int[size * size];
        boolean[] wet = new boolean[ground.length];
        int trees = 0, water = 0, low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < ground.length; i++) {
            int x = minX + i % size, z = minZ + i / size;
            var chunk = level.getChunk(x >> 4, z >> 4);
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            ground[i] = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
            low = Math.min(low, ground[i]);
            high = Math.max(high, ground[i]);
            for (int layer = y; layer >= ground[i] - 5; layer--) {
                var state = chunk.getBlockState(pos.set(x, layer, z));
                if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) || state.is(Blocks.MUSHROOM_STEM)
                        || state.is(Blocks.RED_MUSHROOM_BLOCK) || state.is(Blocks.BROWN_MUSHROOM_BLOCK)
                        || state.is(Blocks.BAMBOO)) {
                    trees++;
                    break;
                }
            }
            // The terrain pass can leave the heightmap above the excavated river surface.
            for (int layer = y + 2; layer >= ground[i] - 24; layer--) {
                var state = chunk.getBlockState(pos.set(x, layer, z));
                if (state.getFluidState().is(FluidTags.WATER) || state.is(Blocks.ICE)) {
                    wet[i] = true;
                    break;
                }
                if (state.isSolid()) break;
            }
            if (wet[i]) water++;
        }
        if (image) saveTerrainMap(ground, wet, size, name);
        int[] extent = largestWetFootprint(wet, size);
        return new int[]{trees, water, low, high, extent[0], extent[1]};
    }

    private static void saveTerrainMap(int[] ground, boolean[] wet, int size, String name) {
        int scale = 3;
        var map = new BufferedImage(size * scale, size * scale, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < ground.length; i++) {
            int x = i % size, z = i / size;
            int dx = x > 0 ? ground[i] - ground[i - 1] : 0;
            int dz = z > 0 ? ground[i] - ground[i - size] : 0;
            int shade = Math.clamp((dx + dz) * 12, -40, 40);
            int base = Math.clamp(ground[i] - 85, 0, 130);
            int color = wet[i] ? 0x2587C0 : (Math.clamp(74 + base + shade, 0, 255) << 16)
                    | (Math.clamp(105 + base + shade, 0, 255) << 8) | Math.clamp(58 + base + shade, 0, 255);
            for (int row = 0; row < scale; row++) {
                for (int col = 0; col < scale; col++) map.setRGB(x * scale + col, z * scale + row, color);
            }
        }
        try {
            ImageIO.write(map, "png", Path.of(name).toFile());
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static int[] largestWetFootprint(boolean[] wet, int size) {
        var remaining = wet.clone();
        var queue = new ArrayDeque<Integer>();
        int largest = 0, span = 0;
        int[] offsets = {-1, 1, -size, size};
        for (int i = 0; i < remaining.length; i++) {
            if (!remaining[i]) continue;
            queue.add(i);
            remaining[i] = false;
            int count = 0, minX = size, maxX = 0, minZ = size, maxZ = 0;
            while (!queue.isEmpty()) {
                int next = queue.remove();
                int x = next % size, z = next / size;
                count++;
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minZ = Math.min(minZ, z);
                maxZ = Math.max(maxZ, z);
                for (int offset : offsets) {
                    int neighbor = next + offset;
                    if (offset == -1 && x == 0 || offset == 1 && x == size - 1
                            || neighbor < 0 || neighbor >= remaining.length || !remaining[neighbor]) continue;
                    queue.add(neighbor);
                    remaining[neighbor] = false;
                }
            }
            largest = Math.max(largest, count);
            span = Math.max(span, Math.max(maxX - minX, maxZ - minZ) + 1);
        }
        return new int[]{largest, span};
    }

    private static void runRivers(ClientGameTestContext context) {
        var preset = ResourceKey.create(Registries.WORLD_PRESET, Identifier.parse("everterra_next:everterra"));
        context.runOnClient(client -> {
            client.options.renderDistance().set(8);
            client.options.simulationDistance().set(5);
        });
        var fresh = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
            settings.setName("EverTerra Alpine Rivers smoke test");
            settings.setSeed("-4248324556238751128");
            settings.setGameMode(SelectedGameMode.CREATIVE);
            settings.setAllowCommands(true);
            settings.setWorldType(settings.getNormalPresetList().stream()
                    .filter(entry -> entry.preset().is(preset)).findFirst().orElseThrow());
        }).create();
        var save = fresh.getWorldSave();
        RiverSurvey first;
        boolean useReportedValley;
        try (fresh) {
            var server = fresh.getServer();
            check(server.computeOnServer(minecraft -> PlanetTerrainDensity.usesAlpineRivers(minecraft.overworld().getChunkSource().getGenerator())
                    && FreshwaterWorldFeature.enabledFeature(minecraft.overworld()) != null), "The new preset activates the river system");
            boolean linkedRanges = server.computeOnServer(minecraft -> PlanetTerrainDensity.usesLinkedRanges(
                    minecraft.overworld().getChunkSource().getGenerator()));
            RiverSurvey reported = null;
            BlockPos firstCrest = BlockPos.ZERO;
            BlockPos secondCrest = BlockPos.ZERO;
            if (linkedRanges) {
                reported = server.computeOnServer(minecraft -> surveyReportedValley(minecraft.overworld()));
                LOG.info("RANGES reported valley {}", reported);
                var terrain = new PlanetTerrainDensity.Terrain(-4248324556238751128L);
                firstCrest = findCrest(terrain, 319, -12395);
                secondCrest = findAdjacentCrest(terrain, firstCrest);
                var west = firstCrest;
                var east = secondCrest;
                var heights = server.computeOnServer(minecraft -> {
                    var level = minecraft.overworld();
                    int firstPeak = groundTop(level, west.getX(), west.getZ());
                    int secondPeak = groundTop(level, east.getX(), east.getZ());
                    int saddle = Integer.MAX_VALUE;
                    for (int i = 1; i < 20; i++) {
                        int x = west.getX() + (east.getX() - west.getX()) * i / 20;
                        int z = west.getZ() + (east.getZ() - west.getZ()) * i / 20;
                        saddle = Math.min(saddle, groundTop(level, x, z));
                    }
                    return List.of(firstPeak, secondPeak, saddle, groundTop(level, 245, -12218),
                            groundTop(level, -560, -12669), groundTop(level, -565, -13060));
                });
                LOG.info("RANGES world crest probes {} ground {}, {} ground {}, saddle {}, foothill {}, reported elevations {}, {}",
                        firstCrest, heights.get(0), secondCrest, heights.get(1), heights.get(2), heights.get(3), heights.get(4), heights.get(5));
                check(heights.get(2) >= 165 && heights.get(2) <= Math.min(heights.get(0), heights.get(1)) - 10,
                        "Minecraft generates a raised saddle with two summits above it");
            }
            var reference = server.computeOnServer(minecraft -> surveyRiver(minecraft.overworld()));
            useReportedValley = reported != null && reported.connected() > reference.connected();
            var generated = useReportedValley ? reported : reference;
            LOG.info("ALPINE RIVERS generated {}", generated);
            check(generated.connected() >= 25 && generated.tileCrossings() > 0,
                    "A wet channel is connected across a drainage tile boundary");
            server.runCommand("gamemode spectator @a");
            server.runCommand("weather clear");
            server.runCommand("time set noon");
            int x = generated.sample().getX();
            int y = generated.sample().getY();
            int z = generated.sample().getZ();
            context.getInput().pressKey(InputConstants.KEY_F1);
            captureRiverView(context, fresh, "alpine-river-valley", new BlockPos(x, y + 55, z - 35), generated.sample(), 0, 56);
            if (linkedRanges) {
                captureRiverView(context, fresh, "reported-valley", new BlockPos(-225, 206, -12731),
                        new BlockPos(-96, 104, -12686), -70, 43);
                context.runOnClient(client -> {
                    client.options.renderDistance().set(16);
                    client.options.fov().set(100);
                });
                int dx = secondCrest.getX() - firstCrest.getX(), dz = secondCrest.getZ() - firstCrest.getZ();
                double length = Math.hypot(dx, dz);
                int midX = firstCrest.getX() + dx / 2, midZ = firstCrest.getZ() + dz / 2;
                int cameraX = midX + (int) Math.round(dz * 128 / length);
                int cameraZ = midZ - (int) Math.round(dx * 128 / length);
                int yaw = (int) Math.round(Math.toDegrees(Math.atan2(cameraX - midX, midZ - cameraZ)));
                captureRiverView(context, fresh, "joined-crest", new BlockPos(cameraX, 304, cameraZ),
                        new BlockPos(midX, 190, midZ), yaw, 33);
                captureRiverView(context, fresh, "reported-mountain", new BlockPos(-714, 269, -12774),
                        new BlockPos(-560, 215, -12669), -56, 25);
            } else {
                captureRiverView(context, fresh, "alpine-river-foothills", new BlockPos(165, 155, -12363),
                        new BlockPos(178, 113, -12330), -23, 42);
            }
            server.runCommand("everterra freshwater");
            server.runCommand("everterra freshwater regional");
            first = server.computeOnServer(minecraft -> useReportedValley
                    ? surveyReportedValley(minecraft.overworld()) : surveyRiver(minecraft.overworld()));
        }
        try (var reopened = save.open()) {
            var second = reopened.getServer().computeOnServer(minecraft -> useReportedValley
                    ? surveyReportedValley(minecraft.overworld()) : surveyRiver(minecraft.overworld()));
            LOG.info("ALPINE RIVERS reloaded {}", second);
            check(first.sourceHash() == second.sourceHash(), "River source blocks and their beds survive saving and reloading");
            check(second.tileCrossings() > 0, "The river remains connected after reload");
        }
        LOG.info("ALPHA PASS rivers");
    }

    private static BlockPos findCrest(PlanetTerrainDensity.Terrain terrain, int centerX, int centerZ) {
        BlockPos best = new BlockPos(centerX, Integer.MIN_VALUE, centerZ);
        for (int z = centerZ - 96; z <= centerZ + 96; z += 8) {
            for (int x = centerX - 96; x <= centerX + 96; x += 8) {
                int y = Math.round(terrain.sample(PlanetTerrainDensity.LINKED_RANGES_HEIGHT, x, 0, z));
                if (y > best.getY()) best = new BlockPos(x, y, z);
            }
        }
        return best;
    }

    private static BlockPos findAdjacentCrest(PlanetTerrainDensity.Terrain terrain, BlockPos first) {
        var field = PlanetTerrainDensity.LINKED_RANGES_HEIGHT;
        BlockPos best = null;
        for (int dz = -416; dz <= 416; dz += 16) {
            if (Math.abs(dz) < 208) continue;
            for (int dx = -112; dx <= 112; dx += 16) {
                int x = first.getX() + dx, z = first.getZ() + dz;
                int height = Math.round(terrain.sample(field, x, 0, z));
                if (height < 200 || best != null && height <= best.getY()) continue;
                float saddle = Float.POSITIVE_INFINITY;
                for (int i = 1; i < 20; i++) {
                    saddle = Math.min(saddle, terrain.sample(field, first.getX() + dx * i / 20, 0, first.getZ() + dz * i / 20));
                }
                if (saddle >= 169 && saddle <= Math.min(first.getY(), height) - 14) best = new BlockPos(x, height, z);
            }
        }
        check(best != null, "The range has a neighboring summit connected by a raised saddle");
        return best;
    }

    private static void captureRiverView(ClientGameTestContext context, TestSingleplayerContext world, String name,
                                         BlockPos camera, BlockPos channel, int yaw, int pitch) {
        world.getServer().runCommand("tp @a " + camera.getX() + " " + camera.getY() + " " + camera.getZ() + " " + yaw + " " + pitch);
        waitForPlanetPosition(context, camera);
        context.waitFor(client -> client.level != null && client.level.hasChunk(channel.getX() >> 4, channel.getZ() >> 4), 1200);
        context.waitTicks(120);
        context.takeScreenshot(name);
    }

    private static RiverSurvey surveyRiver(ServerLevel level) {
        return surveyRiver(level, 96, -48, -12512);
    }

    private static RiverSurvey surveyReportedValley(ServerLevel level) {
        return surveyRiver(level, 144, -264, -12768);
    }

    private static RiverSurvey surveyRiver(ServerLevel level, int side, int minX, int minZ) {
        int[] top = new int[side * side];
        int[] bottom = new int[top.length];
        long sourceHash = 0;
        int sources = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < top.length; i++) {
            int x = minX + i % side, z = minZ + i / side;
            var chunk = level.getChunk(x >> 4, z >> 4);
            int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            for (int y = surface; y > surface - 24; y--) {
                var fluid = chunk.getFluidState(pos.set(x, y, z));
                if (!fluid.is(FluidTags.WATER)) continue;
                int floor = y - 1;
                while (floor > y - 12 && chunk.getFluidState(pos.set(x, floor, z)).is(FluidTags.WATER)) floor--;
                var bed = chunk.getBlockState(pos.set(x, floor, z));
                if (bed.is(Blocks.MUD) || bed.is(Blocks.CLAY)) {
                    top[i] = y;
                    bottom[i] = floor + 1;
                    if (fluid.isSource()) {
                        sources++;
                        sourceHash = 31 * sourceHash + pos.asLong() * 3 + y;
                    }
                }
                break;
            }
        }
        boolean[] visited = new boolean[top.length];
        int largest = 0, crossings = 0, largestWater = 0, isolatedPatches = 0;
        BlockPos sample = BlockPos.ZERO;
        var pending = new ArrayDeque<Integer>();
        int[] offsets = {-1, 1, -side, side};
        for (int i = 0; i < top.length; i++) {
            if (top[i] == 0 || visited[i]) continue;
            pending.add(i);
            visited[i] = true;
            int size = 0, boundary = 0, crossing = i;
            while (!pending.isEmpty()) {
                int at = pending.remove();
                int column = at % side, row = at / side;
                size++;
                for (int offset : offsets) {
                    int next = at + offset;
                    if (offset == -1 && column == 0 || offset == 1 && column == side - 1 || next < 0 || next >= top.length
                            || top[next] == 0 || Math.min(top[at], top[next]) < Math.max(bottom[at], bottom[next])) continue;
                    if (offset == 1 && Math.floorMod(minX + column + 1, 256) == 0
                            || offset == side && Math.floorMod(minZ + row + 1, 256) == 0) {
                        boundary++;
                        crossing = at;
                    }
                    if (!visited[next]) {
                        visited[next] = true;
                        pending.add(next);
                    }
                }
            }
            largestWater = Math.max(largestWater, size);
            if (size < 6) isolatedPatches++;
            if (boundary > 0 && size > largest) {
                largest = size;
                crossings = boundary;
                sample = new BlockPos(minX + crossing % side, top[crossing], minZ + crossing / side);
            }
        }
        return new RiverSurvey(sources, sourceHash, largest, crossings, sample, largestWater, isolatedPatches);
    }

    private record RiverSurvey(int sources, long sourceHash, int connected, int tileCrossings, BlockPos sample,
                               int largestWater, int isolatedPatches) {}

    private static void runWall(ClientGameTestContext context) {
        long seed = -4248324556238751128L;
        var preset = ResourceKey.create(Registries.WORLD_PRESET, Identifier.parse("everterra_next:everterra"));
        context.runOnClient(client -> {
            client.options.renderDistance().set(7);
            client.options.simulationDistance().set(5);
        });
        var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
            settings.setName("EverTerra mountain wall comparison");
            settings.setSeed(Long.toString(seed));
            settings.setGameMode(SelectedGameMode.CREATIVE);
            settings.setAllowCommands(true);
            settings.setWorldType(settings.getNormalPresetList().stream()
                    .filter(entry -> entry.preset().is(preset)).findFirst().orElseThrow());
        }).create();
        try (world) {
            var server = world.getServer();
            server.runCommand("gamemode spectator @a");
            server.runCommand("weather clear");
            server.runCommand("time set noon");
            int cameraHeight = server.computeOnServer(minecraft ->
                    groundTop(minecraft.overworld(), 131, -12307) + 31);
            server.runCommand("tp @a 131 " + cameraHeight + " -12307 -90 54");
            captureMountainView(context, "wall-site", new BlockPos(131, cameraHeight, -12307),
                    new BlockPos(131, cameraHeight - 32, -12307));
            var slopes = server.computeOnServer(minecraft -> wallSlopes(minecraft.overworld(), seed));
            LOG.info("WALL site max block step {}, model step {}, terrain range {}..{}, model error {}, base height error {}",
                    slopes[0], slopes[1], slopes[2], slopes[3], slopes[4], slopes[5]);
            var field = server.computeOnServer(minecraft -> PlanetTerrainDensity.surfaceField(
                    minecraft.overworld().getChunkSource().getGenerator()));
            LOG.info("WALL active terrain field {}", field);
            if (field == PlanetTerrainDensity.ALPINE_HEIGHT || field == PlanetTerrainDensity.ALPINE_PEAKS_HEIGHT) {
                check(slopes[5] <= 2, "Minecraft base heights match the rounded mountain model");
                check(slopes[0] <= 10 && slopes[4] <= 10, "Generated ground matches the slope envelope");
                var terrain = new PlanetTerrainDensity.Terrain(seed);
                BlockPos foot = mountainProbe(terrain, field, false);
                BlockPos peak = mountainProbe(terrain, field, true);
                int rise = server.computeOnServer(minecraft -> groundTop(minecraft.overworld(), peak.getX(), peak.getZ())
                        - groundTop(minecraft.overworld(), foot.getX(), foot.getZ()));
                LOG.info("WALL regional rise {} blocks from {} to {} in the 512-block survey", rise, foot, peak);
                check(rise >= 40, "The surrounding mountain retained vertical relief");
                if (field == PlanetTerrainDensity.ALPINE_PEAKS_HEIGHT) {
                    int rockColumns = server.computeOnServer(minecraft -> {
                        var level = minecraft.overworld();
                        int rocks = 0;
                        for (int z = peak.getZ() - 24; z <= peak.getZ() + 24; z += 4) {
                            for (int x = peak.getX() - 24; x <= peak.getX() + 24; x += 4) {
                                int ground = groundTop(level, x, z) - 1;
                                if (ground >= 205 && level.getBlockState(new BlockPos(x, ground, z)).is(Blocks.STONE)) {
                                    rocks++;
                                }
                            }
                        }
                        return rocks;
                    });
                    LOG.info("ALPINE high stone surfaces {} of 169 sampled columns", rockColumns);
                    check(rockColumns > 0, "The summit has exposed stone surfaces");
                }
                server.runCommand("tp @a " + (peak.getX() - 38) + " " + (peak.getY() + 26) + " " + (peak.getZ() - 38) + " -45 26");
                captureMountainView(context, "mountain-profile", peak.offset(-38, 26, -38), peak.below());
                BlockPos neighboringPeak = neighboringSummit(terrain, field, peak);
                int dx = neighboringPeak.getX() - peak.getX();
                int dz = neighboringPeak.getZ() - peak.getZ();
                double distance = Math.hypot(dx, dz);
                int midX = (peak.getX() + neighboringPeak.getX()) / 2;
                int midZ = (peak.getZ() + neighboringPeak.getZ()) / 2;
                int cameraX = midX + (int) Math.round(dz * 132 / distance);
                int cameraZ = midZ - (int) Math.round(dx * 132 / distance);
                int viewY = Math.min(310, Math.max(peak.getY(), neighboringPeak.getY()) + 70);
                int yaw = (int) Math.round(Math.toDegrees(Math.atan2(cameraX - midX, midZ - cameraZ)));
                int[] profile = server.computeOnServer(minecraft -> {
                    int minimum = Integer.MAX_VALUE;
                    for (int i = 1; i < 24; i++) {
                        minimum = Math.min(minimum, groundTop(minecraft.overworld(),
                                peak.getX() + dx * i / 24, peak.getZ() + dz * i / 24));
                    }
                    return new int[]{groundTop(minecraft.overworld(), peak.getX(), peak.getZ()),
                            groundTop(minecraft.overworld(), neighboringPeak.getX(), neighboringPeak.getZ()), minimum};
                });
                LOG.info("ALPINE summit heights Y{} and Y{}, separation {} blocks, low point between them Y{}",
                        profile[0], profile[1], Math.round(distance), profile[2]);
                check(profile[2] <= Math.min(profile[0], profile[1]) - 12,
                        "The tested summits have a visible dip between them");
                context.runOnClient(client -> {
                    client.options.renderDistance().set(15);
                    client.options.fov().set(100);
                });
                server.runCommand("tp @a " + cameraX + " " + viewY + " " + cameraZ + " " + yaw + " 42");
                LOG.info("ALPINE range view tp @s {} {} {} {} 42 from {} toward {}", cameraX, viewY, cameraZ,
                        yaw, peak, neighboringPeak);
                waitForPlanetPosition(context, new BlockPos(cameraX, viewY, cameraZ));
                context.waitFor(client -> client.level != null
                        && client.level.hasChunk(peak.getX() >> 4, peak.getZ() >> 4)
                        && client.level.hasChunk(neighboringPeak.getX() >> 4, neighboringPeak.getZ() >> 4), 1800);
                context.waitTicks(180);
                context.takeScreenshot("alpine-range");
            }
        }
        LOG.info("ALPHA PASS wall");
    }

    private static BlockPos neighboringSummit(PlanetTerrainDensity.Terrain terrain, PlanetTerrainDensity field, BlockPos first) {
        BlockPos best = null;
        float bestHeight = Float.NEGATIVE_INFINITY;
        for (int dz = -360; dz <= 360; dz += 12) {
            for (int dx = -360; dx <= 360; dx += 12) {
                int distance = dx * dx + dz * dz;
                if (distance < 170 * 170 || distance > 360 * 360) continue;
                int x = first.getX() + dx, z = first.getZ() + dz;
                float height = terrain.sample(field, x, 0, z);
                if (height > bestHeight) {
                    best = new BlockPos(x, Math.round(height), z);
                    bestHeight = height;
                }
            }
        }
        return best;
    }

    private static void captureMountainView(ClientGameTestContext context, String name, BlockPos camera, BlockPos terrain) {
        waitForPlanetPosition(context, camera);
        context.waitFor(client -> client.levelRenderer.isSectionCompiledAndVisible(terrain, 500), 1200);
        context.waitTicks(50);
        context.takeScreenshot(name);
    }

    private static BlockPos mountainProbe(PlanetTerrainDensity.Terrain terrain, PlanetTerrainDensity field, boolean highest) {
        BlockPos selected = null;
        float best = highest ? Float.NEGATIVE_INFINITY : Float.POSITIVE_INFINITY;
        for (int z = -12563; z <= -12051; z += 8) {
            for (int x = -125; x <= 387; x += 8) {
                float height = terrain.sample(field, x, 0, z);
                if (highest ? height > best : height < best) {
                    best = height;
                    selected = new BlockPos(x, Math.round(height), z);
                }
            }
        }
        return selected;
    }

    private static int[] wallSlopes(ServerLevel level, long seed) {
        var field = PlanetTerrainDensity.surfaceField(level.getChunkSource().getGenerator());
        var generator = level.getChunkSource().getGenerator();
        var state = level.getChunkSource().randomState();
        var terrain = new PlanetTerrainDensity.Terrain(seed);
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, step = 0, modelStep = 0, error = 0, baseError = 0;
        int[][] ground = new int[65][97];
        for (int row = 0; row < ground.length; row++) {
            for (int col = 0; col < ground[row].length; col++) {
                int x = 100 + col, z = -12336 + row;
                int height = groundTop(level, x, z);
                ground[row][col] = height;
                int model = Math.round(terrain.sample(field, x, 0, z));
                int base = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, state);
                baseError = Math.max(baseError, Math.abs(model - base));
                min = Math.min(min, height);
                max = Math.max(max, height);
                error = Math.max(error, Math.abs(height - model));
                if (col > 0) step = Math.max(step, Math.abs(height - ground[row][col - 1]));
                if (row > 0) step = Math.max(step, Math.abs(height - ground[row - 1][col]));
                modelStep = Math.max(modelStep, Math.abs(model - Math.round(terrain.sample(field, x + 1, 0, z))));
                modelStep = Math.max(modelStep, Math.abs(model - Math.round(terrain.sample(field, x, 0, z + 1))));
            }
        }
        return new int[]{step, modelStep, min, max, error, baseError};
    }

    private static int groundTop(ServerLevel level, int x, int z) {
        var chunk = level.getChunk(x >> 4, z >> 4);
        var pos = new BlockPos.MutableBlockPos();
        for (int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1; y >= level.getMinY(); y--) {
            var block = chunk.getBlockState(pos.set(x, y, z));
            if (block.is(BlockTags.BASE_STONE_OVERWORLD) || block.is(BlockTags.DIRT) || block.is(BlockTags.SAND)
                    || block.is(Blocks.CLAY) || block.is(Blocks.GRAVEL) || block.is(Blocks.MUD)) return y + 1;
        }
        return level.getMinY();
    }

    private static void runPlanet(ClientGameTestContext context, boolean smoke) {
        context.getInput().resizeWindow(960, 540);
        context.runOnClient(client -> {
            client.options.renderDistance().set(4);
            client.options.simulationDistance().set(5);
        });
        List<Integer> first = createPlanet(context, 12345, "first");
        if (!smoke) {
            check(first.equals(createPlanet(context, 12345, "repeat")), "Same seed regenerated the same probe heights");
            createPlanet(context, 42, "other-seed");
        }
        LOG.info("ALPHA PASS planet");
    }

    private static List<Integer> createPlanet(ClientGameTestContext context, long seed, String label) {
        var preset = ResourceKey.create(Registries.WORLD_PRESET, Identifier.parse("everterra_next:everterra"));
        var fresh = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
            settings.setName("EverTerra Planet " + label);
            settings.setSeed(Long.toString(seed));
            settings.setGameMode(SelectedGameMode.CREATIVE);
            settings.setAllowCommands(true);
            settings.setWorldType(settings.getNormalPresetList().stream()
                    .filter(entry -> entry.preset().is(preset)).findFirst().orElseThrow());
        }).create();
        var save = fresh.getWorldSave();
        var terrain = new PlanetTerrainDensity.Terrain(seed);
        var land = findColumn(terrain, true);
        var ocean = findColumn(terrain, false);
        var shore = findShore(terrain, land, ocean);
        List<Integer> heights;
        try (fresh) {
            var server = fresh.getServer();
            BlockPos spawn = context.computeOnClient(client -> client.player.blockPosition());
            check(terrain.sample(PlanetTerrainDensity.MOUNTAIN_HEIGHT, spawn.getX(), 0, spawn.getZ()) > 63,
                    "Player starts over land in the EverTerra preset: " + spawn);
            heights = server.computeOnServer(minecraft -> planetHeights(minecraft.overworld(), terrain, land, ocean, shore));
            LOG.info("PLANET seed {} label {} spawn {} land {} ocean {} shore {} heights {}",
                    seed, label, spawn, land, ocean, shore, heights);
            server.runCommand("gamemode spectator @a");
            server.runCommand("tp @a " + land.getX() + " " + (heights.getFirst() + 25) + " " + land.getZ() + " 0 20");
            waitForPlanetPosition(context, land);
            fresh.getConnection().waitForChunksRender(1800);
            context.takeScreenshot("planet-" + label);
            if (label.equals("first")) {
                context.getInput().pressKey(InputConstants.KEY_F8);
                context.waitTicks(5);
                context.takeScreenshot("planet-hud");
                context.getInput().pressKey(InputConstants.KEY_F8);
                server.runCommand("everterra freshwater");
                server.runCommand("everterra freshwater regional");
                server.runCommand("tp @a " + shore.getX() + " 95 " + shore.getZ() + " 0 30");
                waitForPlanetPosition(context, shore);
                fresh.getConnection().waitForChunksRender(1800);
                context.takeScreenshot("planet-shore");
                if (seed == 12345) {
                    check(server.computeOnServer(minecraft -> {
                        var chunk = minecraft.overworld().getChunk(-2057, -2037);
                        return chunk.getAllStarts().entrySet().stream().noneMatch(entry ->
                                entry.getKey() instanceof OceanMonumentStructure && entry.getValue().isValid());
                    }), "The recorded deep-ocean monument start is rejected");
                    int landSurface = Math.round(terrain.sample(PlanetTerrainDensity.MOUNTAIN_HEIGHT, 32790, 0, -28672));
                    capturePlanetSite(context, fresh, "regression-land", 32790, landSurface + 36, -28672, 20);
                    capturePlanetSite(context, fresh, "regression-coast", 24721, 112, -29031, 90);
                    server.runCommand("effect give @a minecraft:night_vision 240 0 true");
                    int seabed = Math.round(terrain.sample(PlanetTerrainDensity.MOUNTAIN_HEIGHT, -33026, 0, -32527));
                    capturePlanetSite(context, fresh, "regression-seabed", -33026, seabed + 18, -32527, -90);
                }
            }
        }
        if (label.equals("first")) {
            try (var reopened = save.open()) {
                var actual = reopened.getServer().computeOnServer(minecraft ->
                        planetHeights(minecraft.overworld(), terrain, land, ocean, shore));
                check(heights.equals(actual), "Generated terrain matched after reloading the world");
            }
        }
        return heights;
    }

    private static void capturePlanetSite(ClientGameTestContext context, TestSingleplayerContext world,
                                          String name, int x, int y, int z, int yaw) {
        world.getServer().runCommand("tp @a " + x + " " + y + " " + z + " " + yaw + " 54");
        waitForPlanetPosition(context, new BlockPos(x, y, z));
        world.getConnection().waitForChunksDownload(1800);
        world.getConnection().waitForChunksRender(1800);
        context.waitTicks(12);
        context.takeScreenshot(name);
    }

    private static void waitForPlanetPosition(ClientGameTestContext context, BlockPos position) {
        context.waitFor(client -> client.player != null && Math.abs(client.player.getX() - position.getX()) < 2
                && Math.abs(client.player.getZ() - position.getZ()) < 2, 1200);
    }

    private static BlockPos findShore(PlanetTerrainDensity.Terrain terrain, BlockPos land, BlockPos ocean) {
        while (land.distManhattan(ocean) > 2) {
            var middle = new BlockPos((land.getX() + ocean.getX()) / 2, 0, (land.getZ() + ocean.getZ()) / 2);
            if (terrain.sample(PlanetTerrainDensity.MOUNTAIN_HEIGHT, middle.getX(), 0, middle.getZ()) >= 63) {
                land = middle;
            } else {
                ocean = middle;
            }
        }
        return land;
    }

    private static BlockPos findColumn(PlanetTerrainDensity.Terrain terrain, boolean land) {
        for (int z = -32768; z <= 32768; z += 4096) {
            for (int x = -32768; x <= 32768; x += 4096) {
                float height = terrain.sample(PlanetTerrainDensity.MOUNTAIN_HEIGHT, x, 0, z);
                if (land ? height > 82 : height < 45) return new BlockPos(x, 0, z);
            }
        }
        throw new AssertionError("Missing probe for " + (land ? "land" : "ocean"));
    }

    private static List<Integer> planetHeights(ServerLevel level, PlanetTerrainDensity.Terrain terrain,
                                                BlockPos land, BlockPos ocean, BlockPos shore) {
        var key = PlanetTerrainDensity.MOUNTAIN_SETTINGS;
        var state = level.getChunkSource().randomState();
        var generator = (NoiseBasedChunkGenerator) level.getChunkSource().getGenerator();
        check(generator.stable(key), "World selected the real EverTerra settings");
        List<Integer> heights = new ArrayList<>();
        for (BlockPos position : List.of(land, land.west(), ocean, ocean.west(), shore)) {
            int x = position.getX();
            int z = position.getZ();
            level.getChunk(position);
            int base = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, state);
            int actual = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
            float expected = terrain.sample(PlanetTerrainDensity.MOUNTAIN_HEIGHT, x, 0, z);
            check(Math.abs(expected - base) <= 2, "Base height follows the seeded model: " + expected + " vs " + base);
            check(Math.abs(actual - base) <= 8, "Generated floor tracks model at " + position + ": " + actual + " vs " + base);
            if (position.getZ() == ocean.getZ() && Math.abs(x - ocean.getX()) <= 1) {
                check(level.getBlockState(new BlockPos(x, 62, z)).is(Blocks.WATER), "Ocean has water at sea level");
            }
            heights.add(actual);
        }
        return heights;
    }

    private static void runNewDefaults(ClientGameTestContext context) {
        context.getInput().resizeWindow(960, 540);
        context.runOnClient(client -> {
            client.options.renderDistance().set(4);
            client.options.simulationDistance().set(5);
        });
        var fresh = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
            settings.setName("EverTerra New Defaults");
            settings.setSeed("12345");
            settings.setAllowCommands(true);
            check(settings.getSettings().dataConfiguration().dataPacks().getEnabled().containsAll(PACKS),
                    "All packs preselected before creating a world");
        }).create();
        var save = fresh.getWorldSave();
        try (fresh) {
            var server = fresh.getServer();
            check(server.computeOnServer(minecraft -> minecraft.overworld().getChunkSource().getGenerator()
                    instanceof NoiseBasedChunkGenerator noise && noise.stable(NoiseGeneratorSettings.OVERWORLD)),
                    "Default worlds keep the vanilla Overworld terrain settings");
            LOG.info("ALPHA Default world still uses minecraft:overworld terrain settings");
            var selected = server.computeOnServer(minecraft -> List.copyOf(minecraft.getPackRepository().getSelectedIds()));
            check(selected.containsAll(PACKS), "All packs active on first entry");
            LOG.info("ALPHA all ten packs active on first entry without editing pack selection");
            context.runOnClient(client -> client.getConnection().sendCommand("everterra integration"));
            context.waitTicks(12);
            var reload = server.computeOnServer(minecraft -> {
                var reduced = new ArrayList<>(selected);
                reduced.remove("everterra_next:survival");
                return minecraft.reloadResources(reduced);
            });
            context.waitFor(client -> reload.isDone(), 2400);
            reload.join();
        }
        try (var reopened = save.open()) {
            var selected = reopened.getServer().computeOnServer(minecraft ->
                    List.copyOf(minecraft.getPackRepository().getSelectedIds()));
            check(!selected.contains("everterra_next:survival") && selected.containsAll(PACKS.stream()
                    .filter(pack -> !pack.equals("everterra_next:survival")).toList()), "Pack disabled before save stays disabled");
            LOG.info("ALPHA reopened with nine packs and survival still disabled");
        }
        LOG.info("ALPHA PASS new-defaults");
    }

    private static void runProfile(ClientGameTestContext context, boolean packs) {
        String profile = packs ? "packs" : "default";
        context.getInput().resizeWindow(960, 540);
        context.runOnClient(client -> {
            client.options.renderDistance().set(4);
            client.options.simulationDistance().set(5);
            client.options.enableVsync().set(false);
            client.options.framerateLimit().set(120);
        });
        var fresh = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
            settings.setName("EverTerra Alpha " + profile);
            settings.setSeed("12345");
            settings.setGameMode(SelectedGameMode.CREATIVE);
            settings.setAllowCommands(true);
        }).create();
        var save = fresh.getWorldSave();
        boolean changedPacks = fresh.getServer().computeOnServer(minecraft -> {
            var selected = minecraft.getPackRepository().getSelectedIds();
            return packs ? !selected.containsAll(PACKS) : PACKS.stream().anyMatch(selected::contains);
        });
        if (changedPacks) {
            try (fresh) {
                var server = fresh.getServer();
                var reload = server.computeOnServer(minecraft -> {
                    var selected = new ArrayList<>(minecraft.getPackRepository().getSelectedIds());
                    check(minecraft.getPackRepository().getAvailableIds().containsAll(PACKS), "Ten packs available");
                    selected.removeAll(PACKS);
                    if (packs) selected.addAll(PACKS);
                    return minecraft.reloadResources(selected);
                });
                context.waitFor(client -> reload.isDone(), 2400);
                reload.join();
                LOG.info("ALPHA applied {} pack profile through native reload before reopening", profile);
            }
        }
        try (var world = changedPacks ? save.open() : fresh) {
            var server = world.getServer();
            var selected = server.computeOnServer(minecraft -> List.copyOf(minecraft.getPackRepository().getSelectedIds()));
            check(packs ? selected.containsAll(PACKS) : PACKS.stream().noneMatch(selected::contains), "Active packs");
            LOG.info("ALPHA entered {} with packs {}", profile, selected);
            world.getConnection().waitForChunksRender(1200);
            context.runOnClient(client -> LOG.info("ALPHA options render={} simulation={} vsync={} limit={}",
                    client.options.renderDistance().get(), client.options.simulationDistance().get(),
                    client.options.enableVsync().get(), client.options.framerateLimit().get()));
            context.getInput().pressKey(InputConstants.KEY_F8);
            context.waitTicks(15);
            context.takeScreenshot(profile + "-tectonic-hud");
            context.getInput().pressKey(InputConstants.KEY_F8);
            context.waitTicks(20);
            measureStanding(context, profile);
            travel(context, world, profile, 2048);
            travel(context, world, profile, 4096);
            travel(context, world, profile, 6144);
            server.runCommand("tp @a 2052.5 220 2047.5 0 0");
            context.waitFor(client -> client.player != null && Math.abs(client.player.getX() - 2052.5) < 2
                    && client.level.hasChunk(127, 127) && client.level.hasChunk(128, 128), 1200);
            world.getConnection().waitForChunksDownload(1200);
            server.runCommand("fill 2047 219 2044 2056 219 2052 minecraft:stone");
            context.waitFor(client -> client.level.getBlockState(PLACEMENT.below()).is(Blocks.STONE), 300);
            server.runCommand("tp @a 2052.5 220 2047.5 0 0");
            context.waitFor(client -> client.player.onGround(), 300);
            Vec3 beforeWalk = context.computeOnClient(client -> client.player.position());
            context.getInput().holdKeyFor(options -> options.keyUp, 5);
            check(context.computeOnClient(client -> client.player.position().distanceTo(beforeWalk)) > 0.15,
                    "Player responds to movement input");
            server.runCommand("tp @a 2052.5 220 2047.5 0 0");
            Block placed = packs ? BuiltInRegistries.BLOCK.getValue(Identifier.parse("everterra_next:engineered_span"))
                    : Blocks.COBBLESTONE;
            String item = packs ? "everterra_next:engineered_span" : "minecraft:cobblestone";
            server.runCommand("item replace entity @a weapon.mainhand with " + item);
            context.waitFor(client -> client.player.getMainHandItem().is(placed.asItem()), 300);
            interact(context, PLACEMENT.below(), Direction.UP);
            server.waitFor(minecraft -> minecraft.overworld().getBlockState(PLACEMENT).is(placed), 300);
            context.waitFor(client -> client.level.getBlockState(PLACEMENT).is(placed), 300);
            LOG.info("ALPHA server acknowledged placement of {}", item);
            if (packs) {
                server.runCommand("setblock 2051 220 2049 minecraft:bell");
                server.runCommand("everterra_settlement register 2051 220 2049");
                server.runCommand("gamemode survival @a");
                server.runCommand("item replace entity @a weapon.mainhand with minecraft:bread 3");
                context.waitFor(client -> client.level.getBlockState(BELL).is(Blocks.BELL)
                        && client.player.getMainHandItem().is(Items.BREAD), 300);
                context.getInput().holdKey(options -> options.keyShift);
                try {
                    context.waitFor(client -> client.player.isShiftKeyDown(), 120);
                    interact(context, BELL, Direction.NORTH);
                    context.waitFor(client -> client.player.getMainHandItem().getCount() == 2, 300);
                } finally {
                    context.getInput().releaseKey(options -> options.keyShift);
                }
                server.waitFor(minecraft -> minecraft.getPlayerList().getPlayers().getFirst()
                        .getMainHandItem().getCount() == 2, 300);
                LOG.info("ALPHA client deposited a ration via bell interaction");
            }
            check(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(PLACEMENT).is(placed)),
                    "Placed block remains authoritative before exit");
            context.runOnClient(client -> client.getConnection().sendCommand("everterra overview"));
            context.waitTicks(12);
            context.takeScreenshot(profile + "-interaction");
        }
        try (var reopened = save.open()) {
            reopened.getConnection().waitForChunksDownload(1200);
            Block placed = packs ? BuiltInRegistries.BLOCK.getValue(Identifier.parse("everterra_next:engineered_span"))
                    : Blocks.COBBLESTONE;
            reopened.getServer().waitFor(minecraft -> minecraft.overworld().getBlockState(PLACEMENT).is(placed), 600);
            context.waitFor(client -> client.level.getBlockState(PLACEMENT).is(placed)
                    && (!packs || client.player.getMainHandItem().getCount() == 2), 600);
            if (packs) context.runOnClient(client -> client.getConnection().sendCommand("everterra_settlement 2051 220 2049"));
            context.waitTicks(20);
            LOG.info("ALPHA saved and reopened {}", profile);
        }
        LOG.info("ALPHA PASS {}", profile);
    }

    private static void interact(ClientGameTestContext context, BlockPos pos, Direction face) {
        context.runOnClient(client -> client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.5)),
                        face, pos, false)));
    }

    private static void measureStanding(ClientGameTestContext context, String profile) {
        var fps = new ArrayList<Integer>();
        for (int sample = 0; sample < 12; sample++) {
            context.waitTicks(20);
            fps.add(context.computeOnClient(client -> client.getFps()));
        }
        Collections.sort(fps);
        LOG.info("ALPHA {} idle sampled FPS min={} median={} max={}", profile, fps.getFirst(),
                (fps.get(5) + fps.get(6)) / 2.0, fps.getLast());
    }

    private static void travel(ClientGameTestContext context, TestSingleplayerContext world, String profile, int x) {
        var start = System.nanoTime();
        world.getServer().runCommand("tp @a " + (x + 0.5) + " 220 2048.5");
        context.waitFor(client -> client.player != null && Math.abs(client.player.getX() - x) < 2
                && client.level.hasChunk(x >> 4, 2048 >> 4), 1600);
        world.getConnection().waitForChunksRender(1600);
        LOG.info("ALPHA {} route x={} download and render {} ms ({})", profile, x,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start),
                context.computeOnClient(client -> String.format(Locale.ROOT, "%d FPS", client.getFps())));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

