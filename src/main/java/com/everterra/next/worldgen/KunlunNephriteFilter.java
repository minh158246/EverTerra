package com.everterra.next.worldgen;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.*;

/** Deep nephrite stays below the surface's geological contact even when the cave biome differs. */
public final class KunlunNephriteFilter implements PlacementFilter {
    public static final MapCodec<KunlunNephriteFilter> CODEC=MapCodec.unit(new KunlunNephriteFilter());
    public static void register(){Registry.register(BuiltInRegistries.PLACEMENT_MODIFIER_TYPE,Identifier.parse("everterra_next:kunlun_nephrite"),CODEC);}
    @Override public MapCodec<KunlunNephriteFilter> codec(){return CODEC;}
    @Override public boolean shouldPlace(PlacementContext context,RandomSource random,BlockPos pos){
        return context.getLevel() instanceof WorldGenRegion world && KunlunWorld.zoneAt(world.getLevel(),pos.getX(),pos.getZ())==KunlunRegion.Zone.JADE;
    }
}