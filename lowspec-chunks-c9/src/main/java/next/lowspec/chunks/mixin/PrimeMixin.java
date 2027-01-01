package next.lowspec.chunks.mixin;

import java.util.Set;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import next.lowspec.chunks.SparseHeights;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Heightmap.class)
abstract class PrimeMixin {
    @Inject(method="primeHeightmaps", at=@At("HEAD"), cancellable=true)
    private static void lsChunks$prime(ChunkAccess chunk, Set<Heightmap.Types> types, CallbackInfo ci) {
        // Wrappers (including ImposterProtoChunk) may provide a virtual block view.
        if (chunk.getClass() == ProtoChunk.class && !types.isEmpty() && SparseHeights.ENABLED) {
            SparseHeights.prime((ProtoChunk)chunk, types);
            ci.cancel();
        }
    }
}
