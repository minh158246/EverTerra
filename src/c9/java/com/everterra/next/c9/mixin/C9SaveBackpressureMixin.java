package com.everterra.next.c9.mixin;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Bound pending high-world writes before allocating another full 1027-section snapshot.
 * Applies to saveAllChunks and unloading after flush. Never drops or delays a save to
 * an unspecified future tick: waits for the engine's own futures to complete. */
@Mixin(ChunkMap.class)
abstract class C9SaveBackpressureMixin {
    @Shadow @Final private AtomicInteger activeChunkWrites;
    @Shadow @Final private ServerLevel level;
    @Unique private int c9Batches;
    @Unique private long c9WaitNanos;
    @Unique private int c9HighWater;
    @Unique private boolean c9Tick;
    @Unique private int c9Pauses;
    @Inject(method="tick(Ljava/util/function/BooleanSupplier;)V",at=@At("HEAD"))
    private void c9$begin(java.util.function.BooleanSupplier time,CallbackInfo ci){
        c9Tick=level.getHeight()>4096 && level.getServer().isRunning() && !Boolean.getBoolean("everterra.c9.disableSaveThrottle");
    }
    @Inject(method="tick(Ljava/util/function/BooleanSupplier;)V",at=@At("RETURN"))
    private void c9$end(java.util.function.BooleanSupplier time,CallbackInfo ci){c9Tick=false;}
    // A large teleport can exceed the vanilla forced-drain limit, bypassing its
    // time supplier. Keep the jobs on the original queue. Under extreme pressure
    // use the original synchronous safety cap instead of retaining more chunks.
    @Redirect(method="processUnloads",at=@At(value="INVOKE",target="Ljava/util/Queue;poll()Ljava/lang/Object;"))
    private Object c9$next(java.util.Queue<?> queue){
        if(c9Tick && activeChunkWrites.get()>=16 && queue.size()<=2600){
            if((++c9Pauses&127)==1 && Boolean.getBoolean("c9.auditLighting"))
                System.out.println("C9 SAVE SLICE queued="+queue.size()+" pauses="+c9Pauses);
            return null;
        }
        return queue.poll();
    }
    // Limit eager saves too. The explicit flush path does not call tick.
    @ModifyArg(method="tick(Ljava/util/function/BooleanSupplier;)V",at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ChunkMap;processUnloads(Ljava/util/function/BooleanSupplier;)V"),index=0)
    private java.util.function.BooleanSupplier c9$budget(java.util.function.BooleanSupplier available){
        if(!c9Tick)return available;
        return ()->activeChunkWrites.get()<16 && available.getAsBoolean();
    }
    @Inject(method="save",at=@At("HEAD"))
    private void c9$boundQueue(ChunkAccess chunk,CallbackInfoReturnable<Boolean> ci){
        if(level.getHeight()<=4096||Boolean.getBoolean("everterra.c9.disableSaveThrottle"))return;
        int pending=activeChunkWrites.get();
        c9HighWater=Math.max(c9HighWater,pending);
        if(pending<16)return;
        long t=System.nanoTime();
        ((SimpleRegionStorage)(Object)this).synchronize(false).join();
        c9WaitNanos+=System.nanoTime()-t;c9Batches++;
        if(c9Batches==1||c9Batches%16==0)
            System.out.printf("C9 SAVE QUEUE peak=%d batches=%d totalWaitMs=%.1f%n",c9HighWater,c9Batches,c9WaitNanos/1e6);
    }
}
