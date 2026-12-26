package com.everterra.next.mixin;

import com.everterra.next.survival.SurvivalWorld;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Consumable.class)
abstract class WaterConsumptionMixin {
    @Inject(method = "onConsume", at = @At("HEAD"))
    private void everterra$drinkWater(Level level, LivingEntity consumer, ItemStack stack,
                                      CallbackInfoReturnable<ItemStack> callback) {
        if (!(consumer instanceof ServerPlayer player) || !stack.is(Items.POTION)) {
            return;
        }
        var potion = stack.get(DataComponents.POTION_CONTENTS);
        if (potion != null && potion.is(Potions.WATER)) {
            SurvivalWorld.drinkWater(player);
        }
    }
}
