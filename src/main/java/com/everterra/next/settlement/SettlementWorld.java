package com.everterra.next.settlement;

import com.everterra.next.EverTerraNext;
import com.everterra.next.history.WorldHistory;
import com.everterra.next.simulation.SimulationScheduler;
import com.everterra.next.worlddata.WorldData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class SettlementWorld {
    private static final Identifier PACK = Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "settlements");
    private static final TagKey<Item> RATIONS = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "settlement_rations"));
    private static final int RADIUS = 12;
    private static final int HEIGHT = 6;
    private static final int MAX_SITES = 128;
    private static final int CAPACITY = 256;
    static final int RATION_INTERVAL = 1_200;
    private static final Codec<BlockPos> POSITION_KEY = Codec.STRING.comapFlatMap(key -> {
        try {
            return DataResult.success(BlockPos.of(Long.parseLong(key)));
        } catch (NumberFormatException error) {
            return DataResult.error(() -> "Invalid settlement position: " + key);
        }
    }, pos -> Long.toString(pos.asLong()));
    static final AttachmentType<Map<BlockPos, Reserve>> RESERVES = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "settlement_reserves"),
            Codec.unboundedMap(POSITION_KEY, Reserve.CODEC));

    private SettlementWorld() {}

    public static void register() {
        var mod = FabricLoader.getInstance().getModContainer(EverTerraNext.MOD_ID).orElseThrow();
        if (!ResourceLoader.registerBuiltinPack(PACK, mod, PackActivationType.NORMAL)) {
            throw new IllegalStateException("Settlements data pack is missing");
        }
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra_settlement")
                        .then(Commands.argument("bell", BlockPosArgument.blockPos())
                                .executes(command -> status(command.getSource(),
                                        BlockPosArgument.getBlockPos(command, "bell"))))
                        .then(Commands.literal("register").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.argument("bell", BlockPosArgument.blockPos())
                                        .executes(command -> registerBell(command.getSource(),
                                                BlockPosArgument.getBlockPos(command, "bell")))))
                        .then(Commands.literal("unregister").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.argument("bell", BlockPosArgument.blockPos())
                                        .executes(command -> unregisterBell(command.getSource(),
                                                BlockPosArgument.getBlockPos(command, "bell")))))));
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!player.isShiftKeyDown() || player.isSpectator() || !(world instanceof ServerLevel level)
                    || !active(level) || !isBell(level, hit.getBlockPos())) {
                return InteractionResult.PASS;
            }
            var stack = player.getItemInHand(hand);
            var pos = hit.getBlockPos();
            var reserve = owned(level).get(pos);
            if (!stack.is(RATIONS) || reserve == null) return InteractionResult.PASS;
            if (reserve.food() < CAPACITY) {
                stack.shrink(1);
                update(level, pos, reserve.withFood(reserve.food() + 1));
                player.sendOverlayMessage(Component.literal("Settlement bread " + (reserve.food() + 1)
                        + "/" + CAPACITY));
            } else {
                player.sendOverlayMessage(Component.literal("Settlement reserve is full."));
            }
            return InteractionResult.SUCCESS_SERVER;
        });
        SimulationScheduler.add("settlements", 20, SimulationScheduler.Scope.EACH_DIMENSION, (level, tick) -> {
            if (active(level)) tick(level, tick);
        });
    }

    private static boolean active(ServerLevel level) {
        return level.getServer().getPackRepository().getSelectedIds().contains(PACK.toString());
    }

    private static int registerBell(CommandSourceStack source, BlockPos pos) {
        var level = source.getLevel();
        if (!active(level) || !isBell(level, pos)) {
            source.sendFailure(Component.literal("A loaded bell and the EverTerra settlements pack are required."));
            return 0;
        }
        var sites = owned(level);
        if (sites.size() >= MAX_SITES || sites.keySet().stream().anyMatch(other ->
                Math.abs(pos.getX() - other.getX()) <= RADIUS * 2 + 1
                        && Math.abs(pos.getZ() - other.getZ()) <= RADIUS * 2 + 1
                        && Math.abs(pos.getY() - other.getY()) <= HEIGHT * 2 + 1)) {
            source.sendFailure(Component.literal("The settlement overlaps a registered bell or the site limit was reached."));
            return 0;
        }
        update(level, pos, new Reserve(0, 0, 0, level.getGameTime() + RATION_INTERVAL));
        WorldHistory.record(level, pos, "settlement_registered", 0);
        source.sendSuccess(() -> Component.literal("Settlement bell registered. Crouch and use bread on the bell to supply it."), false);
        return 1;
    }

    private static int unregisterBell(CommandSourceStack source, BlockPos pos) {
        var level = source.getLevel();
        var reserve = owned(level).get(pos);
        if (reserve == null || reserve.food() > 0) {
            source.sendFailure(Component.literal("Only a registered bell with an empty reserve can be unregistered."));
            return 0;
        }
        var updated = new HashMap<>(owned(level));
        updated.remove(pos);
        save(level, updated);
        WorldHistory.record(level, pos, "settlement_unregistered", 0);
        source.sendSuccess(() -> Component.literal("Settlement bell unregistered."), false);
        return 1;
    }

    private static int status(CommandSourceStack source, BlockPos pos) {
        var level = source.getLevel();
        var reserve = owned(level).get(pos);
        if (!active(level) || reserve == null) {
            source.sendFailure(Component.literal("No active settlement at this bell position."));
            return 0;
        }
        String state = isBell(level, pos) ? "active" : "bell missing or unloaded";
        source.sendSuccess(() -> Component.literal("Settlement " + state + ", bread " + reserve.food() + "/" + CAPACITY
                + ", last census " + reserve.residents() + ", last shortfall " + reserve.shortfall()), false);
        return 1;
    }

    private static void tick(ServerLevel level, long now) {
        Map<BlockPos, Reserve> updated = null;
        for (var entry : owned(level).entrySet()) {
            var pos = entry.getKey();
            var reserve = entry.getValue();
            if (now < reserve.due() || !isBell(level, pos) || !loadedCensus(level, pos)) continue;
            var bounds = new AABB(pos).inflate(RADIUS, HEIGHT, RADIUS);
            int residents = level.getEntities(EntityTypes.VILLAGER, bounds, villager -> villager.isAlive()).size();
            var next = new Reserve(Math.max(0, reserve.food() - residents), residents,
                    Math.max(0, residents - reserve.food()), now + RATION_INTERVAL);
            if (updated == null) updated = new HashMap<>(owned(level));
            updated.put(pos, next);
            if (next.shortfall() != reserve.shortfall()) {
                WorldHistory.record(level, pos, "settlement_shortfall", next.shortfall());
            }
        }
        if (updated != null) save(level, updated);
    }

    private static boolean loadedCensus(ServerLevel level, BlockPos pos) {
        for (int x = (pos.getX() - RADIUS) >> 4; x <= (pos.getX() + RADIUS + 1) >> 4; x++) {
            for (int z = (pos.getZ() - RADIUS) >> 4; z <= (pos.getZ() + RADIUS + 1) >> 4; z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null || !level.areEntitiesLoaded(ChunkPos.pack(x, z))) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isBell(ServerLevel level, BlockPos pos) {
        var block = WorldData.loadedBlock(level, pos);
        return block != null && block.is(Blocks.BELL);
    }

    private static Map<BlockPos, Reserve> owned(ServerLevel level) {
        return level.getAttachedOrElse(RESERVES, Map.of());
    }

    /** Supplies a bounded, detached census view to the regional simulation. */
    public static List<CensusSite> census(ServerLevel level) {
        if (!active(level)) return List.of();
        return owned(level).entrySet().stream().map(entry -> {
            var pos = entry.getKey();
            var reserve = entry.getValue();
            return new CensusSite(pos, isBell(level, pos), reserve.residents(), reserve.food(), reserve.shortfall());
        }).toList();
    }

    public record CensusSite(BlockPos position, boolean loadedBell, int residents, int bread, int shortfall) {}

    private static void update(ServerLevel level, BlockPos pos, Reserve reserve) {
        var updated = new HashMap<>(owned(level));
        updated.put(pos, reserve);
        save(level, updated);
    }

    private static void save(ServerLevel level, Map<BlockPos, Reserve> updated) {
        level.setAttached(RESERVES, updated.isEmpty() ? null : Map.copyOf(updated));
    }

    record Reserve(int food, int residents, int shortfall, long due) {
        static final Codec<Reserve> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, CAPACITY).fieldOf("food").forGetter(Reserve::food),
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("residents").forGetter(Reserve::residents),
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("shortfall").forGetter(Reserve::shortfall),
                Codec.LONG.fieldOf("due").forGetter(Reserve::due)
        ).apply(instance, Reserve::new));

        Reserve withFood(int amount) {
            return new Reserve(amount, residents, shortfall, due);
        }
    }
}
