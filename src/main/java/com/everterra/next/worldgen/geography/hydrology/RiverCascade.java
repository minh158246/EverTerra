package com.everterra.next.worldgen.geography.hydrology;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

import java.util.function.Function;

/** A continuous column feeding a lower pool. */
public record RiverCascade(BlockPos edge, BlockPos impact) {
    public static RiverCascade find(BlockPos edge, Function<BlockPos, FluidState> fluidAt) {
        var entry = fluidAt.apply(edge);
        if (!Fluids.WATER.isSame(entry.getType()) || entry.isSource()) {
            return null;
        }
        for (int drop = 1; drop <= 12; drop++) {
            var position = edge.below(drop);
            var fluid = fluidAt.apply(position);
            if (!Fluids.WATER.isSame(fluid.getType())) {
                return null;
            }
            if (!isFalling(fluid)) {
                return drop > 1 ? new RiverCascade(edge, position) : null;
            }
        }
        return null;
    }

    public static boolean isWaterStep(BlockPos lip, Direction downstream,
                                      Function<BlockPos, FluidState> fluidAt) {
        var next = lip.relative(downstream);
        var upper = fluidAt.apply(lip);
        return Fluids.WATER.isSame(upper.getType()) && upper.isSource()
                && fluidAt.apply(next).isEmpty()
                && Fluids.WATER.isSame(fluidAt.apply(next.below()).getType());
    }

    public static boolean isFalling(FluidState fluid) {
        return Fluids.WATER.isSame(fluid.getType()) && !fluid.isSource() && fluid.getValue(FlowingFluid.FALLING);
    }
}
