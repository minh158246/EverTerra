package com.everterra.next.agriculture;

import com.everterra.next.EverTerraNext;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class AgricultureWorld {
    private static final Identifier PACK = Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "agriculture");
    private static final TagKey<Block> CROPS = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "managed_crops"));
    static final AttachmentType<Map<String, SoilModel.Soil>> SOILS = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "farmland"),
            Codec.unboundedMap(Codec.STRING, SoilModel.Soil.CODEC));

    private AgricultureWorld() {}

    public static void register() {
        var mod = FabricLoader.getInstance().getModContainer(EverTerraNext.MOD_ID).orElseThrow();
        if (!ResourceLoader.registerBuiltinPack(PACK, mod, PackActivationType.NORMAL)) {
            throw new IllegalStateException("Agriculture data pack is missing");
        }
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world instanceof ServerLevel level && !player.isCreative() && active(level)) {
                if (state.is(Blocks.FARMLAND)) {
                    changeSoil(level, pos, null);
                } else {
                    harvest(level, pos, state);
                }
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra_soil").executes(command -> {
                    var source = command.getSource();
                    var level = source.getLevel();
                    var pos = BlockPos.containing(source.getPosition());
                    if (!active(level) || !level.isLoaded(pos)) {
                        return 0;
                    }
                    var soil = level.getBlockState(pos).is(Blocks.FARMLAND) ? pos : pos.below();
                    var state = level.getBlockState(soil);
                    if (!state.is(Blocks.FARMLAND)) {
                        source.sendFailure(Component.literal("Stand over farmland to inspect soil."));
                        return 0;
                    }
                    var record = soilAt(level, soil);
                    source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                            "Soil fertility %.0f%% · Moisture %d/7 · Last crop %s",
                            SoilModel.fertilityAt(record, level.getGameTime()) * 100,
                            state.getValue(BlockStateProperties.MOISTURE), record == null ? "none" : record.lastCrop())), false);
                    return 1;
                })));
    }

    private static boolean active(ServerLevel level) {
        return level.getServer().getPackRepository().getSelectedIds().contains(PACK.toString());
    }

    public static double growthChance(ServerLevel level, BlockPos pos, BlockState crop) {
        if (!active(level) || !crop.is(CROPS)) {
            return 1;
        }
        var soil = pos.below();
        var block = level.getBlockState(soil);
        if (!block.is(Blocks.FARMLAND)) {
            return 1;
        }
        double fertility = SoilModel.fertilityAt(soilAt(level, soil), level.getGameTime());
        double temperature = level.getBiome(pos).value().getBaseTemperature();
        return SoilModel.growthChance(fertility, block.getValue(BlockStateProperties.MOISTURE), temperature);
    }

    static void harvest(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(CROPS) || !(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state)) {
            return;
        }
        var soil = pos.below();
        if (level.getBlockState(soil).is(Blocks.FARMLAND)) {
            var id = BuiltInRegistries.BLOCK.getKey(crop).toString();
            changeSoil(level, soil, SoilModel.harvest(soilAt(level, soil), id, level.getGameTime()));
        }
    }

    static SoilModel.Soil soilAt(ServerLevel level, BlockPos pos) {
        return level.getChunkAt(pos).getAttachedOrElse(SOILS, Map.of()).get(Long.toString(pos.asLong()));
    }

    private static void changeSoil(ServerLevel level, BlockPos pos, SoilModel.Soil value) {
        var chunk = level.getChunkAt(pos);
        var soils = new HashMap<>(chunk.getAttachedOrElse(SOILS, Map.of()));
        String key = Long.toString(pos.asLong());
        if (value != null) {
            soils.put(key, value);
        } else if (soils.remove(key) == null) {
            return;
        }
        chunk.setAttached(SOILS, soils.isEmpty() ? null : Map.copyOf(soils));
        chunk.markUnsaved();
    }
}
