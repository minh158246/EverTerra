package com.everterra.next.c9.mixin;

import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Heightmap.class)
public interface C9HeightAccess {
    @Invoker("setHeight") void c9$height(int x,int z,int firstFreeY);
}
