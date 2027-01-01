package com.everterra.next.c9.mixin;
import com.everterra.next.worldgen.OlympusRegion;
import com.everterra.next.worldgen.OlympusTemples;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import java.util.List;

@Mixin(OlympusTemples.class)
public interface C9TempleAccess {
    @Invoker("halls") static List<?> plans(OlympusRegion.Site site){throw new AssertionError();}
    @Invoker("layout") static BlockState block(OlympusRegion.Site site,List<?> halls,int x,int y,int z){throw new AssertionError();}
    @Invoker("footprint") static boolean footprint(OlympusRegion.Site site,int x,int z){throw new AssertionError();}
}
