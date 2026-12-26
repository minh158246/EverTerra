package com.everterra.next.impact;

import com.everterra.next.EverTerraNext;
import com.everterra.next.forestry.ForestWorld;
import com.everterra.next.history.WorldHistory;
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
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

/** Owns disturbance at receiving-water chunks. Values are gameplay units of sediment pressure. */
public final class SedimentWorld {
    private static final Identifier PACK = Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "human_impact");
    private static final TagKey<Block> BANK_MATERIAL = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "disturbable_bank"));
    private static final int MAX_PRESSURE = 24;
    private static final int RECRUITMENT_LIMIT = 8;
    private static final int RECOVERY_TICKS = 200;
    static final AttachmentType<Map<String, Deposit>> DEPOSITS = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "sediment_pressure"),
            Codec.unboundedMap(Codec.STRING, Deposit.CODEC));

    private SedimentWorld() {}

    public static void register() {
        var mod = FabricLoader.getInstance().getModContainer(EverTerraNext.MOD_ID).orElseThrow();
        if (!ResourceLoader.registerBuiltinPack(PACK, mod, PackActivationType.NORMAL)) {
            throw new IllegalStateException("Human impact data pack is missing");
        }
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world instanceof ServerLevel level && !player.isCreative()) disturb(level, pos, state);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra_sediment").executes(command -> {
                    var source = command.getSource();
                    var pos = BlockPos.containing(source.getPosition());
                    if (!active(source.getLevel())) {
                        source.sendFailure(Component.literal("The EverTerra human impact pack is disabled here."));
                        return 0;
                    }
                    int pressure = pressure(source.getLevel(), pos);
                    source.sendSuccess(() -> Component.literal("Sediment pressure " + pressure + "/" + MAX_PRESSURE
                            + ", local aquatic recruitment " + (pressure < RECRUITMENT_LIMIT ? "allowed" : "limited")),
                            false);
                    return 1;
                })));
    }

    private static boolean active(ServerLevel level) {
        return level.dimension().equals(Level.OVERWORLD)
                && level.getServer().getPackRepository().getSelectedIds().contains(PACK.toString());
    }

    public static boolean permitsRecruitment(ServerLevel level, BlockPos water) {
        return pressure(level, water) < RECRUITMENT_LIMIT;
    }

    public static double turbidity(ServerLevel level, BlockPos pos) {
        return pressure(level, pos) / (double) MAX_PRESSURE;
    }

    private static int pressure(ServerLevel level, BlockPos pos) {
        if (!active(level)) return 0;
        var chunk = WorldData.loadedChunk(level, pos);
        if (chunk == null) return 0;
        var deposits = chunk.getAttached(DEPOSITS);
        if (deposits == null) return 0;
        int pressure = 0;
        for (int y = pos.getY() - 4; y <= pos.getY() + 4; y++) {
            var deposit = deposits.get(Integer.toString(y));
            if (deposit != null) pressure = Math.max(pressure, deposit.at(level.getGameTime()));
        }
        return pressure;
    }

    static boolean disturb(ServerLevel level, BlockPos pos, BlockState broken) {
        if (!active(level) || !broken.is(BANK_MATERIAL)) return false;
        for (var direction : Direction.values()) {
            if (direction == Direction.UP) continue;
            var wet = pos.relative(direction);
            var chunk = WorldData.loadedChunk(level, wet);
            if (chunk == null || !chunk.getFluidState(wet).is(FluidTags.WATER)) continue;
            long now = level.getGameTime();
            var updated = new HashMap<>(chunk.getAttachedOrElse(DEPOSITS, Map.of()));
            updated.values().removeIf(deposit -> deposit.at(now) == 0);
            String y = Integer.toString(wet.getY());
            var previous = updated.get(y);
            int increment = disturbanceLoad(level.isRainingAt(pos.above()), ForestWorld.hasRiparianCover(level, pos));
            int prior = previous == null ? 0 : previous.at(now);
            int next = Math.min(MAX_PRESSURE, increment + prior);
            updated.put(y, new Deposit(next, now));
            chunk.setAttached(DEPOSITS, Map.copyOf(updated));
            chunk.markUnsaved();
            if (prior < RECRUITMENT_LIMIT && next >= RECRUITMENT_LIMIT) {
                WorldHistory.record(level, wet, "sediment_recruitment_limited", next);
            }
            return true;
        }
        return false;
    }

    static int disturbanceLoad(boolean rain, boolean cover) {
        return 2 + (rain ? 1 : 0) - (cover ? 1 : 0);
    }

    record Deposit(int units, long updatedTick) {
        static final Codec<Deposit> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.intRange(0, MAX_PRESSURE).fieldOf("units").forGetter(Deposit::units),
                Codec.LONG.fieldOf("tick").forGetter(Deposit::updatedTick)
        ).apply(instance, Deposit::new));

        int at(long now) {
            long elapsed = Math.max(0, now - updatedTick);
            return (int) Math.max(0, units - elapsed / RECOVERY_TICKS);
        }
    }
}
