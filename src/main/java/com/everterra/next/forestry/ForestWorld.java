package com.everterra.next.forestry;

import com.everterra.next.EverTerraNext;
import com.everterra.next.history.WorldHistory;
import com.everterra.next.simulation.SimulationScheduler;
import com.everterra.next.worlddata.WorldData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.HashMap;
import java.util.Map;

public final class ForestWorld {
    private static final Identifier PACK = Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "forestry");
    private static final TagKey<Block> SOIL = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "forest_soil"));
    private static final TagKey<Block> RIPARIAN_COVER = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "riparian_cover"));
    static final int REGENERATION_TICKS = 6_000;
    private static final int MAX_PER_CHUNK = 64;
    private static final Map<Block, Species> TREES = Map.of(
            Blocks.OAK_LOG, new Species(Blocks.OAK_LEAVES, Blocks.OAK_SAPLING),
            Blocks.BIRCH_LOG, new Species(Blocks.BIRCH_LEAVES, Blocks.BIRCH_SAPLING),
            Blocks.SPRUCE_LOG, new Species(Blocks.SPRUCE_LEAVES, Blocks.SPRUCE_SAPLING),
            Blocks.JUNGLE_LOG, new Species(Blocks.JUNGLE_LEAVES, Blocks.JUNGLE_SAPLING),
            Blocks.ACACIA_LOG, new Species(Blocks.ACACIA_LEAVES, Blocks.ACACIA_SAPLING));
    static final AttachmentType<Map<String, Replant>> PENDING = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "forest_regeneration"),
            Codec.unboundedMap(Codec.STRING, Replant.CODEC));

    private ForestWorld() {}

    public static void register() {
        var mod = FabricLoader.getInstance().getModContainer(EverTerraNext.MOD_ID).orElseThrow();
        if (!ResourceLoader.registerBuiltinPack(PACK, mod, PackActivationType.NORMAL)) {
            throw new IllegalStateException("Forestry data pack is missing");
        }
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world instanceof ServerLevel level && !player.isCreative()) {
                recordHarvest(level, pos, state);
            }
        });
        SimulationScheduler.add("forestry", 200, SimulationScheduler.Scope.EACH_DIMENSION, (level, tick) -> {
            if (!active(level)) {
                return;
            }
            var player = level.getRandomPlayer();
            if (player == null || player.isSpectator()) {
                return;
            }
            int x = player.getBlockX() >> 4;
            int z = player.getBlockZ() >> 4;
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    var chunk = level.getChunkSource().getChunkNow(x + dx, z + dz);
                    if (chunk != null && processOne(level, chunk, tick)) {
                        return;
                    }
                }
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra_forest").executes(command -> {
                    var source = command.getSource();
                    var p = BlockPos.containing(source.getPosition());
                    var chunk = source.getLevel().getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
                    if (chunk == null || !active(source.getLevel())) {
                        return 0;
                    }
                    int queued = chunk.getAttachedOrElse(PENDING, Map.of()).size();
                    source.sendSuccess(() -> Component.literal("Forest regeneration sites in this chunk: " + queued), false);
                    return 1;
                })));
    }

    private static boolean active(ServerLevel level) {
        return level.getServer().getPackRepository().getSelectedIds().contains(PACK.toString());
    }

    static boolean recordHarvest(ServerLevel level, BlockPos pos, BlockState original) {
        var species = TREES.get(original.getBlock());
        if (species == null || !active(level) || original.getValue(BlockStateProperties.AXIS) != Direction.Axis.Y
                || !level.getBlockState(pos.below()).is(SOIL) || !level.getBlockState(pos.above()).is(original.getBlock())
                || !hasLivingCanopy(level, pos, species.leaves())) {
            return false;
        }
        var chunk = level.getChunkAt(pos);
        var queued = new HashMap<>(chunk.getAttachedOrElse(PENDING, Map.of()));
        if (queued.size() >= MAX_PER_CHUNK || queued.putIfAbsent(Long.toString(pos.asLong()),
                new Replant(species.sapling().defaultBlockState(), level.getGameTime() + REGENERATION_TICKS)) != null) {
            return false;
        }
        saveQueue(chunk, queued);
        return true;
    }

    private static boolean hasLivingCanopy(ServerLevel level, BlockPos pos, Block leaves) {
        for (int dy = 2; dy <= 7; dy++) {
            for (var direction : Direction.Plane.HORIZONTAL) {
                var next = pos.above(dy).relative(direction);
                var chunk = level.getChunkSource().getChunkNow(next.getX() >> 4, next.getZ() >> 4);
                if (chunk != null) {
                    var state = chunk.getBlockState(next);
                    if (state.is(leaves) && !state.getValue(BlockStateProperties.PERSISTENT)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Observes living ground cover or a tree near freshly disturbed bank material. */
    public static boolean hasRiparianCover(ServerLevel level, BlockPos bank) {
        for (var direction : Direction.Plane.HORIZONTAL) {
            var foot = bank.relative(direction).above();
            var cover = WorldData.loadedBlock(level, foot);
            if (cover == null) continue;
            if (cover.is(RIPARIAN_COVER)) return true;
            var species = TREES.get(cover.getBlock());
            if (species != null && hasLivingCanopy(level, foot, species.leaves())) return true;
        }
        return false;
    }

    static boolean processOne(ServerLevel level, LevelChunk chunk, long tick) {
        if (!active(level) || !level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            return false;
        }
        var owned = chunk.getAttachedOrElse(PENDING, Map.of());
        for (var entry : owned.entrySet()) {
            if (tick < entry.getValue().due()) {
                continue;
            }
            var pos = BlockPos.of(Long.parseLong(entry.getKey()));
            if (pos.getX() >> 4 == chunk.getPos().x() && pos.getZ() >> 4 == chunk.getPos().z()
                    && level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                    && level.getBlockState(pos.below()).is(SOIL) && level.getBrightness(LightLayer.SKY, pos) >= 8
                    && entry.getValue().sapling().canSurvive(level, pos)) {
                if (level.setBlock(pos, entry.getValue().sapling(), Block.UPDATE_ALL)) {
                    WorldHistory.record(level, pos, "forest_replanted", 1);
                }
            }
            var pending = new HashMap<>(owned);
            pending.remove(entry.getKey());
            saveQueue(chunk, pending);
            return true;
        }
        return false;
    }

    private static void saveQueue(LevelChunk chunk, Map<String, Replant> queued) {
        chunk.setAttached(PENDING, queued.isEmpty() ? null : Map.copyOf(queued));
        chunk.markUnsaved();
    }

    private record Species(Block leaves, Block sapling) {}

    record Replant(BlockState sapling, long due) {
        static final Codec<Replant> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockState.CODEC.fieldOf("sapling").forGetter(Replant::sapling),
                Codec.LONG.fieldOf("due").forGetter(Replant::due)
        ).apply(instance, Replant::new));
    }
}
