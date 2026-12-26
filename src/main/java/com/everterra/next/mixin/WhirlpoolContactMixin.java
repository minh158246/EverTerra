package com.everterra.next.mixin;

import com.everterra.next.worldgen.geography.ocean.WhirlpoolWater;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityFluidInteraction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityFluidInteraction.class)
abstract class WhirlpoolContactMixin {
    @WrapOperation(method = "update", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;getHeight(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/material/FluidState;getHeightForCamera(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F")})
    private float everterra$waterline(FluidState fluid, BlockGetter view, BlockPos pos,
                                      Operation<Float> original, Entity entity, boolean skipCurrent) {
        return com.everterra.next.worldgen.geography.water.OceanSwellWorld.recedingHeight(entity,pos,fluid,
                WhirlpoolWater.height(entity, pos, fluid, original.call(fluid, view, pos)));
    }
}
