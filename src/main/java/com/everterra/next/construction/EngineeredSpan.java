package com.everterra.next.construction;

import com.everterra.next.worlddata.WorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.Orientation;

import java.util.ArrayDeque;
import java.util.HashSet;

final class EngineeredSpan extends Block {
    private static final int MAX_DISTANCE = 6;
    private static final int CHECK_DELAY = 5;
    private static final int RETRY_DELAY = 80;

    EngineeredSpan(Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moved) {
        if (level instanceof ServerLevel server && ConstructionWorld.active(server)) {
            server.scheduleTick(pos, this, CHECK_DELAY);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor,
                                   Orientation orientation, boolean moved) {
        if (!(level instanceof ServerLevel server) || !ConstructionWorld.active(server)) return;

        // Every span relying on this position is within the diamond, including branches.
        for (int dx = -MAX_DISTANCE; dx <= MAX_DISTANCE; dx++) {
            int remaining = MAX_DISTANCE - Math.abs(dx);
            for (int dz = -remaining; dz <= remaining; dz++) {
                var candidate = pos.offset(dx, 0, dz);
                var candidateState = WorldData.loadedBlock(server, candidate);
                if (candidateState != null && candidateState.is(this)) {
                    server.scheduleTick(candidate, this, CHECK_DELAY);
                }
            }
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!ConstructionWorld.active(level)) return;
        switch (support(level, pos)) {
            case STABLE -> {}
            case UNLOADED -> level.scheduleTick(pos, this, RETRY_DELAY);
            case UNSUPPORTED -> level.destroyBlock(pos, true);
        }
    }

    private Support support(ServerLevel level, BlockPos start) {
        var queue = new ArrayDeque<Step>();
        var seen = new HashSet<BlockPos>();
        queue.add(new Step(start, 0));
        seen.add(start);
        boolean unloaded = false;
        while (!queue.isEmpty()) {
            var step = queue.removeFirst();
            var foot = step.pos().below();
            var base = WorldData.loadedBlock(level, foot);
            if (base != null && !base.is(this) && base.isFaceSturdy(level, foot, Direction.UP)) {
                return Support.STABLE;
            }
            if (step.distance() == MAX_DISTANCE) continue;
            for (var direction : Direction.Plane.HORIZONTAL) {
                var next = step.pos().relative(direction);
                if (!seen.add(next)) continue;
                var candidate = WorldData.loadedBlock(level, next);
                if (candidate == null) {
                    unloaded = true;
                } else if (candidate.is(this)) {
                    queue.addLast(new Step(next, step.distance() + 1));
                }
            }
        }
        return unloaded ? Support.UNLOADED : Support.UNSUPPORTED;
    }

    private enum Support { STABLE, UNLOADED, UNSUPPORTED }

    private record Step(BlockPos pos, int distance) {}
}
