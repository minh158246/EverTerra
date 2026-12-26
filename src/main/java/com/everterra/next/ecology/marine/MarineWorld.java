package com.everterra.next.ecology.marine;

import com.everterra.next.impact.SedimentWorld;
import com.everterra.next.worlddata.WorldData;

import com.everterra.next.EverTerraNext;
import com.everterra.next.ecology.coastal.CoastalEcology;
import com.everterra.next.ecology.coastal.CoastalWorld;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.Locale;

/** Adapts loaded Minecraft ocean columns and native aquatic mobs to the marine model. */
public final class MarineWorld {
    static final String TAG = "everterra_marine";
    static final AttachmentType<Long> LAST_FEED = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "marine_last_feed"), Codec.LONG);
    static final AttachmentType<SalmonMigration.State> SALMON_MIGRATION = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "salmon_migration"), SalmonMigration.State.CODEC);
    static final AttachmentType<Integer> SALMON_SALINITY = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "salmon_salinity"), Codec.intRange(5, 25));
    private static final Identifier PACK = Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "marine");
    private static final TagKey<Biome> RECRUITMENT_BIOMES = TagKey.create(Registries.BIOME, PACK);
    private static final double REFERENCE_METERS_PER_BLOCK = 6;
    private static final boolean TRACE = Boolean.getBoolean("everterra.marine.trace");

    private MarineWorld() {}

    public static void register() {
        var mod = FabricLoader.getInstance().getModContainer(EverTerraNext.MOD_ID).orElseThrow();
        if (!ResourceLoader.registerBuiltinPack(PACK, mod, PackActivationType.NORMAL)) {
            throw new IllegalStateException("Marine data pack is missing");
        }
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("marine").executes(command -> survey(command.getSource())))));
    }

    public static void tick(ServerLevel level, BlockPos anchor, long tick) {
        if (tick % 40 != 0 || !active(level)) {
            return;
        }
        var random = level.getRandom();
        if (tick % 600 == 0) {
            restoreSeagrass(level, anchor.getX() + random.nextInt(33) - 16,
                    anchor.getZ() + random.nextInt(33) - 16, random.nextDouble());
        }
        var nearby = new AABB(anchor).inflate(32, 12, 32);
        var dolphins = level.getEntities(EntityTypes.DOLPHIN, nearby,
                dolphin -> dolphin.entityTags().contains(TAG) && dolphin.isInWater());
        if (!dolphins.isEmpty()) {
            MarineInteractions.hunt(level, dolphins.get(random.nextInt(dolphins.size())));
        }
        var salmon = level.getEntities(EntityTypes.SALMON, nearby,
                fish -> fish.entityTags().contains(TAG) && fish.isInWater());
        if (!salmon.isEmpty()) {
            SalmonMigration.update(level, salmon.get(random.nextInt(salmon.size())));
        }
        if (tick % 200 != 0 || !level.getGameRules().get(GameRules.SPAWN_MOBS)) {
            return;
        }
        for (int i = 0; i < 8; i++) {
            int dx = random.nextInt(73) - 36;
            int dz = random.nextInt(73) - 36;
            if (dx * dx + dz * dz >= 144 && recruit(level, anchor.getX() + dx, anchor.getZ() + dz)) {
                return;
            }
        }
        recruitEstuary(level, anchor.getX() + random.nextInt(33) - 16,
                anchor.getZ() + random.nextInt(33) - 16);
    }

    static boolean recruitEstuary(ServerLevel level, int x, int z) {
        if (!enabled(level) || !level.areEntitiesLoaded(ChunkPos.pack(x >> 4, z >> 4))) {
            return false;
        }
        var surface = new BlockPos(x, level.getSeaLevel() - 1, z);
        if (CoastalWorld.cellAt(level, x, surface.getY(), z) != CoastalEcology.Cell.RIVER
                || !oceanWater(level, surface) || !SedimentWorld.permitsRecruitment(level, surface)) {
            return false;
        }
        var site = CoastalWorld.sample(level, x, z);
        int capacity = site != null && site.habitat() == CoastalEcology.Habitat.ESTUARY
                ? SalmonMigration.nurseryCapacity(site.salinityPpt()) : 0;
        if (capacity == 0) {
            return false;
        }
        var salmon = level.getEntities(EntityTypes.SALMON, new AABB(surface).inflate(16, 5, 16), mob -> mob.isAlive());
        if (salmon.size() >= capacity) {
            return false;
        }
        var parents = salmon.stream()
                .filter(fish -> fish.entityTags().contains(TAG) && !fish.fromBucket() && !fish.hasCustomName())
                .map(fish -> fish.getAttached(SALMON_SALINITY)).filter(java.util.Objects::nonNull).toList();
        var random = level.getRandom();
        int trait;
        if (parents.isEmpty()) {
            trait = 5 + random.nextInt(21);
        } else {
            int first = parents.get(random.nextInt(parents.size()));
            int second = parents.get(random.nextInt(parents.size()));
            int variation = random.nextInt(8) == 0 ? (random.nextBoolean() ? 1 : -1) : 0;
            trait = MarineSuccession.inherit(first, second, site.salinityPpt(), variation);
        }
        return spawn(level, surface.below(), EntityTypes.SALMON, trait);
    }

    private static boolean enabled(ServerLevel level) {
        return active(level) && level.getGameRules().get(GameRules.SPAWN_MOBS);
    }

    public static boolean active(ServerLevel level) {
        return level.dimension().equals(Level.OVERWORLD)
                && level.getServer().getPackRepository().getSelectedIds().contains(PACK.toString());
    }

    private static int survey(CommandSourceStack source) {
        var pos = BlockPos.containing(source.getPosition());
        var site = sampleColumn(source.getLevel(), pos.getX(), pos.getZ());
        if (site == null) {
            source.sendFailure(Component.literal("Marine survey requires a loaded Overworld ocean column."));
            return 0;
        }
        int y = Math.clamp(pos.getY(), site.floor() + 1, site.surface());
        var web = MarineEcology.sample(site.column(), (site.surface() - y) * REFERENCE_METERS_PER_BLOCK);
        source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Marine %s at (%d,%d,%d), water depth %d blocks. Light %.3f, producers %.3f, detritus %.3f, "
                        + "grazers %.3f, detritivores %.3f, forage %.3f, predators %.3f.",
                web.habitat(), pos.getX(), y, pos.getZ(), site.surface() - site.floor(), web.light(),
                web.producers(), web.detritus(), web.grazers(), web.detritivores(), web.forage(), web.predators())), false);
        return 1;
    }

    private static Site sampleColumn(ServerLevel level, int x, int z) {
        if (!level.dimension().equals(Level.OVERWORLD)
                || WorldData.loadedChunk(level, x, z) == null) {
            return null;
        }
        int surface = level.getSeaLevel() - 1;
        var top = new BlockPos(x, surface, z);
        var biome = level.getBiome(top);
        if (!biome.is(BiomeTags.IS_OCEAN) || !oceanWater(level, top)) {
            return null;
        }
        int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
        if (surface - floor < 4 || !oceanWater(level, new BlockPos(x, floor + 1, z))) {
            return null;
        }
        double warmth = biome.is(Biomes.WARM_OCEAN) ? 0.95
                : biome.is(Biomes.LUKEWARM_OCEAN) || biome.is(Biomes.DEEP_LUKEWARM_OCEAN) ? 0.75
                : biome.is(Biomes.COLD_OCEAN) || biome.is(Biomes.DEEP_COLD_OCEAN) ? 0.30
                : biome.is(Biomes.FROZEN_OCEAN) || biome.is(Biomes.DEEP_FROZEN_OCEAN) ? 0.15 : 0.55;
        double depth = (surface - floor) * REFERENCE_METERS_PER_BLOCK;
        return new Site(floor, surface, new MarineEcology.Column(depth, warmth, 0.35 + 0.45 / (1 + depth / 200)));
    }

    static boolean recruit(ServerLevel level, int x, int z) {
        if (!enabled(level) || !level.areEntitiesLoaded(ChunkPos.pack(x >> 4, z >> 4))) {
            return false;
        }
        var site = sampleColumn(level, x, z);
        if (site == null) {
            return false;
        }
        var top = new BlockPos(x, site.surface(), z);
        if (!SedimentWorld.permitsRecruitment(level, top) || !level.getBiome(top).is(RECRUITMENT_BIOMES)) {
            return false;
        }
        var upper = new BlockPos(x, site.surface() - 2, z);
        var lower = new BlockPos(x, site.floor() + 2, z);
        var box = new AABB(x - 16, site.floor(), z - 16, x + 17, site.surface() + 1, z + 17);
        var animals = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, box,
                mob -> mob.isAlive() && (mob.getType() == EntityTypes.COD || mob.getType() == EntityTypes.TROPICAL_FISH
                        || mob.getType() == EntityTypes.SQUID || mob.getType() == EntityTypes.GLOW_SQUID
                        || mob.getType() == EntityTypes.DOLPHIN));
        if (animals.size() >= 10) {
            return false;
        }
        var surface = MarineEcology.sample(site.column(), 2 * REFERENCE_METERS_PER_BLOCK);
        var bottom = MarineEcology.sample(site.column(), (site.surface() - lower.getY()) * REFERENCE_METERS_PER_BLOCK);
        long forage = animals.stream().filter(mob -> mob.getType() == EntityTypes.COD
                || mob.getType() == EntityTypes.TROPICAL_FISH).count();
        if (forage < Math.ceil(surface.forage() * 35)) {
            return spawn(level, upper, site.column().warmth() >= 0.70 ? EntityTypes.TROPICAL_FISH : EntityTypes.COD);
        }
        if (bottom.detritivores() > 0.012 && animals.stream().noneMatch(mob ->
                mob.getType() == EntityTypes.SQUID || mob.getType() == EntityTypes.GLOW_SQUID)) {
            return spawn(level, lower, bottom.habitat() == MarineEcology.Habitat.DEEP_BENTHIC
                    && lower.getY() <= 30 ? EntityTypes.GLOW_SQUID : EntityTypes.SQUID);
        }
        return site.column().warmth() > 0.35 && forage >= 4 && surface.predators() > 0.012
                && animals.stream().noneMatch(mob -> mob.getType() == EntityTypes.DOLPHIN)
                && spawn(level, upper, EntityTypes.DOLPHIN);
    }

    private static boolean oceanWater(ServerLevel level, BlockPos pos) {
        var fluid = level.getFluidState(pos);
        return fluid.is(FluidTags.WATER) && fluid.isSource();
    }

    static boolean restoreSeagrass(ServerLevel level, int x, int z, double roll) {
        var site = sampleColumn(level, x, z);
        if (site == null) {
            return false;
        }
        int y = site.floor() + 1;
        var habitat = MarineEcology.sample(site.column(), (site.surface() - y) * REFERENCE_METERS_PER_BLOCK);
        return MarineSuccession.colonize(level, new BlockPos(x, y, z), habitat, roll);
    }

    private static boolean spawn(ServerLevel level, BlockPos pos, EntityType<?> type) {
        return spawn(level, pos, type, null);
    }

    private static boolean spawn(ServerLevel level, BlockPos pos, EntityType<?> type, Integer salinityTrait) {
        if (!oceanWater(level, pos) || !oceanWater(level, pos.above())) {
            return false;
        }
        var entity = type.create(level, EntitySpawnReason.NATURAL);
        if (entity == null) {
            return false;
        }
        entity.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (!level.noCollision(entity)) {
            return false;
        }
        entity.addTag(TAG);
        if (salinityTrait != null) {
            entity.setAttached(SALMON_SALINITY, salinityTrait);
        }
        boolean added = level.addFreshEntity(entity);
        if (added && TRACE) {
            EverTerraNext.LOGGER.info("Marine recruitment seed={} species={} at {}", level.getSeed(), type, pos);
        }
        return added;
    }

    private record Site(int floor, int surface, MarineEcology.Column column) {}
}
