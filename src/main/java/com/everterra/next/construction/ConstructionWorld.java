package com.everterra.next.construction;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ConstructionWorld {
    private static final Identifier PACK = Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "construction");

    private ConstructionWorld() {}

    public static void register() {
        var id = Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "engineered_span");
        var blockKey = ResourceKey.create(Registries.BLOCK, id);
        var itemKey = ResourceKey.create(Registries.ITEM, id);
        var span = Registry.register(BuiltInRegistries.BLOCK, blockKey,
                new EngineeredSpan(BlockBehaviour.Properties.of().strength(3.5f, 6).setId(blockKey)));
        Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(span,
                new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
        var mod = FabricLoader.getInstance().getModContainer(EverTerraNext.MOD_ID).orElseThrow();
        if (!ResourceLoader.registerBuiltinPack(PACK, mod, PackActivationType.NORMAL)) {
            throw new IllegalStateException("Construction data pack is missing");
        }
    }

    static boolean active(ServerLevel level) {
        return level.getServer().getPackRepository().getSelectedIds().contains(PACK.toString());
    }
}
