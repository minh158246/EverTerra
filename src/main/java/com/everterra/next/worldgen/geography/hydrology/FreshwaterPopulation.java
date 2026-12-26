package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.impact.SedimentWorld;
import com.everterra.next.integration.MinecraftIntegration;

import com.everterra.next.EverTerraNext;
import com.everterra.next.ecology.coastal.CoastalWorld;
import com.everterra.next.ecology.marine.MarineWorld;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Ecosystem;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Habitat;
import com.everterra.next.worldgen.geography.water.LakeWaterWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.phys.AABB;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/** Replenishes nearby aquatic guilds using living prey, plant cover and local habitat. */
public final class FreshwaterPopulation {
    static final String TAG = "everterra_freshwater";
    private static final int TICK_INTERVAL = 100;
    private static final int SAMPLE_ATTEMPTS = 16;
    private static final int MAX_SAMPLE_OFFSET = 36;
    private static final int MIN_SAMPLE_DISTANCE_SQUARED = 144;
    private static final int SURFACE_SEARCH_DEPTH = 24;
    private static final Set<ServerLevel> PENDING = Collections.newSetFromMap(new WeakHashMap<>());

    private FreshwaterPopulation() {}

    public static void tick(ServerLevel level, ServerPlayer player, long tick) {
        if (tick % TICK_INTERVAL != 0 || !enabled(level) || PENDING.contains(level)) {
            return;
        }
        var anchor = player.blockPosition();
        var random = level.getRandom();
        for (int i = 0; i < SAMPLE_ATTEMPTS; i++) {
            int dx = random.nextInt(2 * MAX_SAMPLE_OFFSET + 1) - MAX_SAMPLE_OFFSET;
            int dz = random.nextInt(2 * MAX_SAMPLE_OFFSET + 1) - MAX_SAMPLE_OFFSET;
            if (dx * dx + dz * dz >= MIN_SAMPLE_DISTANCE_SQUARED
                    && refresh(level, anchor.getX() + dx, anchor.getZ() + dz, player, Util.backgroundExecutor())) {
                return;
            }
        }
    }

    private static boolean enabled(ServerLevel level) {
        return level.tickRateManager().runsNormally() && MinecraftIntegration.scheduledSimulationEnabled(level)
                && FreshwaterWorldFeature.enabledFeature(level) != null && level.getGameRules().get(GameRules.SPAWN_MOBS);
    }

    // This method and the completion handler only read or mutate live chunks on the server thread.
    static boolean refresh(ServerLevel level, int x, int z) {
        return refresh(level, x, z, null, Util.backgroundExecutor());
    }

    static boolean refresh(ServerLevel level, int x, int z, ServerPlayer player, Executor executor) {
        if (!(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator)
                || !enabled(level) || PENDING.contains(level) || waterOverFreshwaterBed(level, x, z) == null) {
            return false;
        }
        PENDING.add(level);
        sampleHabitat(level, generator, x, z, executor).whenComplete((ecosystem, failure) -> level.getServer().execute(() -> {
                    PENDING.remove(level);
                    if (failure != null) {
                        EverTerraNext.LOGGER.warn("Could not sample freshwater habitat", failure);
                    } else if (ecosystem != null && enabled(level) && remainsInRange(level, player, x, z)) {
                        var water = waterOverFreshwaterBed(level, x, z);
                        if (water != null && CoastalWorld.allowsFreshwater(level, water, MarineWorld.active(level))) {
                            replenish(level, water, ecosystem);
                        }
                    }
                }));
        return true;
    }

    private static boolean remainsInRange(ServerLevel level, ServerPlayer player, int x, int z) {
        if (player == null) {
            return true; // Explicit verification calls have no player anchor.
        }
        if (player.level() != level || player.hasDisconnected() || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        var anchor = player.blockPosition();
        long dx = (long) anchor.getX() - x;
        long dz = (long) anchor.getZ() - z;
        return Math.abs(dx) <= MAX_SAMPLE_OFFSET && Math.abs(dz) <= MAX_SAMPLE_OFFSET
                && dx * dx + dz * dz >= MIN_SAMPLE_DISTANCE_SQUARED;
    }

    static CompletableFuture<Ecosystem> sampleHabitat(ServerLevel level, NoiseBasedChunkGenerator generator,
                                                      int x, int z, Executor executor) {
        return CompletableFuture.supplyAsync(() -> FreshwaterWorldFeature.habitatAt(level, generator, x, z), executor);
    }

    /** Finds source water over mud or clay in an entity-loaded column on the server thread. */
    public static BlockPos waterOverFreshwaterBed(ServerLevel level, int x, int z) {
        if (!level.isLoaded(new BlockPos(x, level.getMinY(), z))
                || !level.areEntitiesLoaded(ChunkPos.pack(x >> 4, z >> 4))) {
            return null;
        }
        // Leave the search bounded below the water surface even when a tall canopy is present.
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        int bottom = Math.max(level.getMinY() + 1, top - SURFACE_SEARCH_DEPTH);
        var water = new BlockPos.MutableBlockPos();
        for (int y = top; y >= bottom; y--) {
            water.set(x, y, z);
            var fluid = level.getFluidState(water);
            if (!fluid.is(FluidTags.WATER) || !fluid.isSource()) {
                continue;
            }
            if (isFreshwaterBed(level, water.below())) {
                return water.immutable();
            }
        }
        return null;
    }

    static boolean isFreshwaterBed(ServerLevel level, BlockPos pos) {
        var bed = level.getBlockState(pos);
        return bed.is(Blocks.MUD) || bed.is(Blocks.CLAY);
    }

    private static void replenish(ServerLevel level, BlockPos water, Ecosystem ecosystem) {
        if (!SedimentWorld.permitsRecruitment(level, water)) return;
        if (ecosystem.habitat() == Habitat.LAKE) {
            var lake = LakeWaterWorld.sample(level, water, true);
            if (lake != null && lake.atY(water.getY()).oxygenMgPerL() < 3.0) return;
        }
        boolean deep = level.getFluidState(water.above()).is(FluidTags.WATER);
        var type = candidate(level, water, ecosystem, deep);
        if (type == null) {
            return;
        }
        var spawn = level.getBlockState(water).is(Blocks.SEAGRASS) && deep ? water.above() : water;
        var mob = type.create(level, EntitySpawnReason.NATURAL);
        if (mob != null) {
            mob.snapTo(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5);
            if (level.noCollision(mob)) {
                mob.addTag(TAG);
                level.addFreshEntity(mob);
            }
        }
    }

    static EntityType<?> candidate(ServerLevel level, BlockPos water, Ecosystem ecosystem) {
        boolean deep = level.getFluidState(water.above()).is(FluidTags.WATER);
        return candidate(level, water, ecosystem, deep);
    }

    private static EntityType<?> candidate(ServerLevel level, BlockPos water, Ecosystem ecosystem, boolean deep) {
        var vicinity = new AABB(water).inflate(16, 5, 16);
        int salmon = level.getEntities(EntityTypes.SALMON, vicinity, entity -> entity.isAlive()).size();
        int tadpoles = level.getEntities(EntityTypes.TADPOLE, vicinity, entity -> entity.isAlive()).size();
        int apex = level.getEntities(EntityTypes.AXOLOTL, vicinity, entity -> entity.isAlive()).size();
        return recruit(ecosystem, deep, hasPlants(level, water), salmon, tadpoles, apex);
    }

    private static boolean hasPlants(ServerLevel level, BlockPos water) {
        for (int dz = -2; dz <= 2; dz++) {
            for (int dx = -2; dx <= 2; dx++) {
                var pos = water.offset(dx, 0, dz);
                if (level.isLoaded(pos) && (level.getBlockState(pos).is(Blocks.SEAGRASS)
                        || level.getBlockState(pos).is(Blocks.TALL_SEAGRASS))) {
                    return true;
                }
            }
        }
        return false;
    }

    static EntityType<?> recruit(Ecosystem ecosystem, boolean deep, boolean plants, int salmon, int tadpoles, int apex) {
        var food = ecosystem.foodWeb();
        boolean lake = ecosystem.habitat() == Habitat.LAKE;
        if (food.producers() <= 0 || salmon + tadpoles + apex >= 8) {
            return null;
        }
        int preyTarget = 1 + (int) Math.ceil(food.grazers() + food.detritivores());
        if (plants) {
            preyTarget += 2;
        }
        if (lake && deep && plants && food.apexPredators() > 0 && salmon >= 1 && salmon + tadpoles >= 3 && apex == 0) {
            return EntityTypes.AXOLOTL;
        }
        if (deep && food.smallPredators() > 0 && salmon < preyTarget / 2 && (plants || tadpoles > 0)) {
            return EntityTypes.SALMON;
        }
        return tadpoles < preyTarget ? EntityTypes.TADPOLE : null;
    }
}
