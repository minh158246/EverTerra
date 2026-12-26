package com.everterra.next.ecology.marine;

import com.everterra.next.EverTerraNext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;

/** Local seagrass recolonization and an abstract heritable salinity preference. */
final class MarineSuccession {
    private MarineSuccession() {}

    static boolean canColonize(double light, int propaguleNeighbors, double roll) {
        return light >= 0.25 && propaguleNeighbors > 0
                && roll < Math.min(0.65, propaguleNeighbors * light * 0.32);
    }

    static int inherit(int first, int second, double salinity, int variation) {
        int parent = Math.abs(first - salinity) <= Math.abs(second - salinity) ? first : second;
        return Math.clamp(parent + variation, 5, 25);
    }

    static boolean colonize(ServerLevel level, BlockPos pos, MarineEcology.Sample habitat, double roll) {
        if (!MarineWorld.active(level) || !level.getGameRules().get(GameRules.MOB_GRIEFING)
                || habitat.habitat() != MarineEcology.Habitat.SHELF
                || level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null
                || !level.getBlockState(pos).is(Blocks.WATER) || !level.getFluidState(pos).isSource()
                || level.getBrightness(LightLayer.SKY, pos) < 8) {
            return false;
        }
        var substrate = level.getBlockState(pos.below());
        if (!substrate.is(Blocks.SAND) && !substrate.is(Blocks.GRAVEL) && !substrate.is(Blocks.CLAY)) {
            return false;
        }
        int neighbors = 0;
        for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var adjacent = pos.relative(direction);
            var chunk = level.getChunkSource().getChunkNow(adjacent.getX() >> 4, adjacent.getZ() >> 4);
            if (chunk != null && chunk.getBlockState(adjacent).is(Blocks.SEAGRASS)) {
                neighbors++;
            }
        }
        var plant = Blocks.SEAGRASS.defaultBlockState();
        if (!canColonize(habitat.light(), neighbors, roll) || !plant.canSurvive(level, pos)) {
            return false;
        }
        boolean changed = level.setBlock(pos, plant, Block.UPDATE_ALL);
        if (changed && Boolean.getBoolean("everterra.marine.trace")) {
            EverTerraNext.LOGGER.info("Marine succession restored seagrass at {}", pos);
        }
        return changed;
    }
}
