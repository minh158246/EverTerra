package next.lowspec.chunks.mixin;

import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Heightmap.class)
public interface HeightSetter {
    @Invoker("setHeight") void lsChunks$set(int x, int z, int firstFree);
}
