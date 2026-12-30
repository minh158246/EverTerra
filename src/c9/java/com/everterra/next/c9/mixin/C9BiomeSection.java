package com.everterra.next.c9.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LevelChunkSection.class)
public interface C9BiomeSection {
    @Accessor("biomes") void c9$setBiomes(PalettedContainerRO<Holder<Biome>> value);
}
