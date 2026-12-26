package com.everterra.next.worlddata;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Read access to loaded Minecraft data. Owners keep their simulation state and persistence. */
public final class WorldData {
    private WorldData() {}

    public static Address address(ResourceKey<Level> dimension, BlockPos pos) {
        var chunk = ChunkPos.containing(pos);
        return new Address(dimension, pos.immutable(), chunk, chunk.getRegionX(), chunk.getRegionZ());
    }

    /** Returns null when the chunk is absent. This never adds a chunk ticket. */
    public static LevelChunk loadedChunk(ServerLevel level, int blockX, int blockZ) {
        return level.getChunkSource().getChunkNow(blockX >> 4, blockZ >> 4);
    }

    public static LevelChunk loadedChunk(ServerLevel level, BlockPos pos) {
        return loadedChunk(level, pos.getX(), pos.getZ());
    }

    public static BlockState loadedBlock(ServerLevel level, BlockPos pos) {
        var chunk = loadedChunk(level, pos);
        return chunk == null ? null : chunk.getBlockState(pos);
    }

    public static Observation observe(ServerLevel level, BlockPos pos) {
        var block = loadedBlock(level, pos);
        return new Observation(address(level.dimension(), pos), level.getGameTime(), level.getSeaLevel(), block);
    }

    /** Absolute positions are dimension scoped. A regional cell is 32 chunks on a side. */
    public record Address(ResourceKey<Level> dimension, BlockPos block, ChunkPos chunk, int regionX, int regionZ) {}

    /** A live snapshot. A null block means the local state is unavailable at the sampled tick. */
    public record Observation(Address address, long gameTick, int seaLevel, BlockState block) {}
}
