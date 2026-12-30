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

/**
 * Vanilla flush queues all loaded chunks at once. For a 1027-section column,
 * each copy/NBT task is huge. Wait for a bounded batch to drain before copying more.
 * Only applies during synchronous saveAllChunks(true), never ordinary gameplay ticks.
 */
@Mixin(ChunkMap.class)
abstract class C9SaveBackpressureMixin {
    @Shadow @Final private AtomicInteger activeChunkWrites;
    @Shadow @Final private ServerLevel level;
    @Unique private boolean c9Flushing;
    @Unique private int c9Batches;
    @Unique private int c9HighWater;
    @Unique private long c9WaitNanos;
    @Inject(method="saveAllChunks",at=@At("HEAD"))
    private void c9$beginFlush(boolean flush,CallbackInfo ci){
        c9Flushing=flush&&level.getHeight()>4096&&!Boolean.getBoolean("everterra.c9.disableSaveThrottle");
        c9Batches=0;c9HighWater=0;c9WaitNanos=0;
    }
    @Inject(method="save",at=@At("HEAD"))
    private void c9$boundQueue(ChunkAccess chunk,CallbackInfoReturnable<Boolean> ci){
        if(!c9Flushing)return;
        int pending=activeChunkWrites.get();
        c9HighWater=Math.max(c9HighWater,pending);
        if(pending<32)return;
        long t=System.nanoTime();
        ((SimpleRegionStorage)(Object)this).synchronize(false).join();
        c9WaitNanos+=System.nanoTime()-t;c9Batches++;
    }
    @Inject(method="saveAllChunks",at=@At("RETURN"))
    private void c9$endFlush(boolean flush,CallbackInfo ci){
        if(c9Flushing)System.out.printf("C9 FLUSH QUEUE peak=%d batches=%d boundedWaitMs=%.1f%n",c9HighWater,c9Batches,c9WaitNanos/1e6);
        c9Flushing=false;
    }
}