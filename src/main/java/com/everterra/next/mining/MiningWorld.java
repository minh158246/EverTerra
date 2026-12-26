package com.everterra.next.mining;

import com.everterra.next.EverTerraNext;
import com.everterra.next.worlddata.WorldData;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.Map;

public final class MiningWorld {
    private static final Identifier PACK = Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "mining");
    static final ResourceKey<Item> CONCENTRATE = ResourceKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "copper_concentrate"));
    private static final Map<Block, String> ORES = Map.of(
            Blocks.COPPER_ORE, "copper", Blocks.DEEPSLATE_COPPER_ORE, "copper",
            Blocks.IRON_ORE, "iron", Blocks.DEEPSLATE_IRON_ORE, "iron",
            Blocks.GOLD_ORE, "gold", Blocks.DEEPSLATE_GOLD_ORE, "gold",
            NephriteOreWorld.ORE,"nephrite", NephriteOreWorld.DEEP_ORE,"nephrite");

    private MiningWorld() {}

    public static void register() {
        Registry.register(BuiltInRegistries.ITEM, CONCENTRATE, new Item(new Item.Properties().setId(CONCENTRATE)));
        var mod = FabricLoader.getInstance().getModContainer(EverTerraNext.MOD_ID).orElseThrow();
        if (!ResourceLoader.registerBuiltinPack(PACK, mod, PackActivationType.NORMAL)) {
            throw new IllegalStateException("Mining data pack is missing");
        }
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra_assay").executes(command -> {
                    var source = command.getSource();
                    var level = source.getLevel();
                    if (!active(level)) {
                        source.sendFailure(Component.literal("The EverTerra mining pack is disabled."));
                        return 0;
                    }
                    var pos = BlockPos.containing(source.getPosition());
                    if (source.getEntity() != null) {
                        var hit = source.getEntity().pick(5, 1, false);
                        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
                            source.sendFailure(Component.literal("Aim at a nearby ore block."));
                            return 0;
                        }
                        pos = block.getBlockPos();
                    }
                    var result = assess(level, pos);
                    if (result == null) {
                        source.sendFailure(Component.literal("No supported ore at the selected position."));
                        return 0;
                    }
                    source.sendSuccess(() -> Component.literal("Ore " + result.ore() + " " + result.grade()
                            + ", matching neighbors " + result.adjacent() + "/" + result.observed()
                            + " (loaded faces)."), false);
                    return 1;
                })));
    }

    private static boolean active(ServerLevel level) {
        return level.getServer().getPackRepository().getSelectedIds().contains(PACK.toString());
    }

    static Assay assess(ServerLevel level, BlockPos pos) {
        var center = loadedBlock(level, pos);
        String ore = center == null ? null : ORES.get(center);
        if (ore == null) return null;
        int observed = 0;
        int adjacent = 0;
        for (var direction : Direction.values()) {
            var neighbor = loadedBlock(level, pos.relative(direction));
            if (neighbor != null) {
                observed++;
                if (ore.equals(ORES.get(neighbor))) adjacent++;
            }
        }
        return new Assay(ore, MineralAssessment.grade(adjacent), adjacent, observed);
    }

    private static Block loadedBlock(ServerLevel level, BlockPos pos) {
        var state = WorldData.loadedBlock(level, pos);
        return state == null ? null : state.getBlock();
    }

    record Assay(String ore, MineralAssessment.Grade grade, int adjacent, int observed) {}
}
