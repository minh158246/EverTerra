package com.everterra.next.worldgen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;

/** Assigns vanilla seeded chest loot tables while the owning chunk is generated.
 * Loot opens once, through vanilla chest persistence. No runtime restocking. */
public final class PenglaiLoot {
    private PenglaiLoot(){}
    public static ResourceKey<LootTable> key(String path){return ResourceKey.create(Registries.LOOT_TABLE,Identifier.parse("everterra_next:chests/"+path));}
    public static boolean assign(WorldGenLevel world,BlockPos pos,String path){
        if(!com.everterra.next.ModuleRuntime.mythology())return false;
        if(!(world.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest))return false;
        if(chest.getLootTable()!=null)return true;
        chest.setLootTable(key(path));
        chest.setLootTableSeed(world.getSeed()^Mth.getSeed(pos.getX(),pos.getY(),pos.getZ())^path.hashCode());
        chest.setChanged();
        return true;
    }
}

