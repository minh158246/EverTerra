package com.everterra.next.mixin;

import com.everterra.next.agriculture.AgricultureWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CropBlock.class)
abstract class CropGrowthMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void everterra$applySoil(BlockState state, ServerLevel level, BlockPos pos, RandomSource random,
                                    CallbackInfo callback) {
        double chance = AgricultureWorld.growthChance(level, pos, state);
        if (chance < 1 && random.nextDouble() >= chance) {
            callback.cancel();
        }
    }
}
