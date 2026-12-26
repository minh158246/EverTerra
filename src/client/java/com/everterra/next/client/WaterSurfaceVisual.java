package com.everterra.next.client;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;

final class WaterSurfaceVisual {
    private WaterSurfaceVisual() {}

    static double random(BlockPos water, long salt) {
        long value = water.asLong() ^ salt;
        value = (value ^ (value >>> 30)) * 0xbf58476d1ce4e5b9L;
        value = (value ^ (value >>> 27)) * 0x94d049bb133111ebL;
        return ((value ^ (value >>> 31)) >>> 11) * 0x1.0p-53;
    }

    static double surface(ClientLevel level, BlockPos water, double x, double z) {
        // Long planar wave crests would otherwise bridge the throat.
        if (water.getY() == level.getSeaLevel() - 1 && OceanWhirlpoolAnimation.at(x, z, 0) != null) return Double.NaN;
        var pos = BlockPos.containing(x, water.getY(), z);
        if (!level.isLoaded(pos)) return Double.NaN;
        var fluid = level.getFluidState(pos);
        return fluid.is(FluidTags.WATER) && level.getBlockState(pos.above()).isAir()
                ? pos.getY() + fluid.getHeight(level, pos) : Double.NaN;
    }

    static float fade(Camera camera, double x, double y, double z, double limit) {
        return camera.position().y < y - 0.01 ? 0 : distanceFade(camera, x, y, z, limit);
    }

    static float distanceFade(Camera camera, double x, double y, double z, double limit) {
        double far = Math.min(limit, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16);
        double near = far * 0.64;
        double distance = Math.sqrt(camera.position().distanceToSqr(x, y, z));
        float fade = (float) Math.clamp((far - distance) / (far - near), 0, 1);
        return fade * fade * (3 - 2 * fade);
    }
}
