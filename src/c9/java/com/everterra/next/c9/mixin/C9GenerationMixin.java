package com.everterra.next.c9.mixin;
import com.everterra.next.c9.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.util.StaticCache2D;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.chunk.status.*;
import java.util.concurrent.CompletableFuture;

@Mixin(ChunkStatusTasks.class)
abstract class C9GenerationMixin {
    @Inject(method="generateFeatures",at=@At("RETURN"),cancellable=true)
    private static void c9$finish(WorldGenContext context,ChunkStep step,
             StaticCache2D<GenerationChunkHolder> neighbors,ChunkAccess chunk,
             CallbackInfoReturnable<CompletableFuture<ChunkAccess>> cb){
        var world=C9World.of(context.level());
        if(world!=null&&chunk instanceof ProtoChunk proto&&proto.getBelowZeroRetrogen()==null)
            cb.setReturnValue(cb.getReturnValue().thenApply(built->{world.terrain.generate(built);return built;}));
    }
}
