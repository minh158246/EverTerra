package com.everterra.next.c9;

import java.util.IdentityHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;

/** Only for ChunkMap.save, whose detached snapshot is consumed by write().
 * Never share a mutable block palette between live sections or load results. */
public final class C9ChunkSnapshot {
    private static final ThreadLocal<IdentityHashMap<Object,LevelChunkSection>> AIR=new ThreadLocal<>();
    private C9ChunkSnapshot(){}
    public static SerializableChunkData capture(ServerLevel level,ChunkAccess chunk){
        if(level.getHeight()<=4096 || Boolean.getBoolean("everterra.c9.disableFastSave"))
            return SerializableChunkData.copyOf(level,chunk);
        var previous=AIR.get();
        AIR.set(new IdentityHashMap<>());
        try{return SerializableChunkData.copyOf(level,chunk);}
        finally{if(previous==null)AIR.remove();else AIR.set(previous);}
    }
    public static LevelChunkSection copy(LevelChunkSection section){
        var cache=AIR.get();
        if(cache==null || !section.hasOnlyAir() ||
                section.getStates().maybeHas(state->state!=Blocks.AIR.defaultBlockState()))return section.copy();
        var key=section.getBiomes();
        var prior=cache.get(key);
        if(prior!=null)return prior;
        var copy=section.copy();
        if(cache.size()<128)cache.put(key,copy);
        return copy;
    }
}
