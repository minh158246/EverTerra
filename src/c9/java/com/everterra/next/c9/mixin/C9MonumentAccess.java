package com.everterra.next.c9.mixin;
import com.everterra.next.worldgen.MythicFrontierWorld;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MythicFrontierWorld.class)
public interface C9MonumentAccess {
    @Invoker("design") static BlockState block(MythicFrontierWorld.Site s,int x,int y,int z){throw new AssertionError();}
}
