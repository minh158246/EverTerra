package com.everterra.next.c9.mixin;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkHolder;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import com.everterra.next.c9.C9ChunkSnapshot;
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
    @Shadow @Final private LongSet chunksToEagerlySave;
    @Unique private boolean c9SoftSave;
    @Unique private long c9SoftDeadline;
    @Unique private int c9SoftDeferred;
    @Unique private int c9SoftStarted;
    @Unique private static final int C9_WRITE_CAP=16;
    @Unique private boolean c9$enabled(){return level.getHeight()>4096 && level.getServer().isRunning() && !Boolean.getBoolean("everterra.c9.disableSaveThrottle");}
    // Vanilla periodic saveAllChunks(false) loops every visible holder with no
    // time/queue budget. Defer BEFORE save() marks the chunk saved or refreshes
    // holder accessibility. Native eager/unload/flush paths then own the write.
    @Inject(method="saveAllChunks(Z)V",at=@At("HEAD"))
    private void c9$softBegin(boolean flush,CallbackInfo ci){
        c9SoftSave=!flush&&c9$enabled();
        c9SoftDeadline=System.nanoTime()+8_000_000L;
        c9SoftDeferred=0;c9SoftStarted=0;
    }
    @Inject(method="saveAllChunks(Z)V",at=@At("RETURN"))
    private void c9$softEnd(boolean flush,CallbackInfo ci){
        if(c9SoftSave&&c9SoftDeferred!=0)System.out.printf("C9 SAVE SOFT deferred=%d started=%d active=%d%n",c9SoftDeferred,c9SoftStarted,activeChunkWrites.get());
        c9SoftSave=false;
    }
    @Inject(method="saveChunkIfNeeded",at=@At("HEAD"),cancellable=true)
    private void c9$deferAutosave(ChunkHolder holder,long now,CallbackInfoReturnable<Boolean> ci){
        if(!c9SoftSave)return;
        if(activeChunkWrites.get()<C9_WRITE_CAP && c9SoftStarted<4 && (c9SoftStarted==0 || System.nanoTime()<c9SoftDeadline))return;
        var chunk=holder.getLatestChunk();
        if(chunk!=null&&chunk.isUnsaved()){
            chunksToEagerlySave.add(chunk.getPos().pack());
            ++c9SoftDeferred;
        }
        ci.setReturnValue(false);
    }
    @Inject(method="saveChunkIfNeeded",at=@At("RETURN"))
    private void c9$softCount(ChunkHolder holder,long now,CallbackInfoReturnable<Boolean> ci){
        if(c9SoftSave&&ci.getReturnValueZ())++c9SoftStarted;
    }
    @Unique private int c9Batches;
    @Unique private long c9WaitNanos;
    @Unique private int c9HighWater;
    @Unique private boolean c9Tick;
    @Unique private int c9Pauses;
    @Inject(method="tick(Ljava/util/function/BooleanSupplier;)V",at=@At("HEAD"))
    private void c9$begin(java.util.function.BooleanSupplier time,CallbackInfo ci){
        c9Tick=c9$enabled();
    }
    @Inject(method="tick(Ljava/util/function/BooleanSupplier;)V",at=@At("RETURN"))
    private void c9$end(java.util.function.BooleanSupplier time,CallbackInfo ci){c9Tick=false;}
    // A waiting column contains 1027 sections. Drain while the IO worker
    // has room, even if the usual tick time allowance is already depleted.
    // Leave the vanilla flush and shutdown paths completely unsliced.
    @ModifyConstant(method="processUnloads",constant=@Constant(intValue=2000))
    private int c9$tail(int original){return c9Tick?32:original;}

    @Redirect(method="save",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/chunk/storage/SerializableChunkData;copyOf(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;)Lnet/minecraft/world/level/chunk/storage/SerializableChunkData;"))
    private SerializableChunkData c9$snapshot(ServerLevel world,ChunkAccess chunk){
        return C9ChunkSnapshot.capture(world,chunk);
    }
    @Redirect(method="processUnloads",at=@At(value="INVOKE",target="Ljava/util/Queue;poll()Ljava/lang/Object;"))
    private Object c9$next(java.util.Queue<?> queue){
        if(c9Tick && activeChunkWrites.get()>=16 && queue.size()<=1800){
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
        // On a mandatory drain one completed write frees a slot. Avoid
        // forcing the IO worker to finish all 16 on every stall.
        while(activeChunkWrites.get()>=16 && System.nanoTime()-t<50_000_000L)
            java.util.concurrent.locks.LockSupport.parkNanos(500_000L);
        if(activeChunkWrites.get()>=16)((SimpleRegionStorage)(Object)this).synchronize(false).join();
        c9WaitNanos+=System.nanoTime()-t;c9Batches++;
        if(c9Batches==1||c9Batches%256==0)
            System.out.printf("C9 SAVE QUEUE peak=%d batches=%d totalWaitMs=%.1f%n",c9HighWater,c9Batches,c9WaitNanos/1e6);
    }
}
