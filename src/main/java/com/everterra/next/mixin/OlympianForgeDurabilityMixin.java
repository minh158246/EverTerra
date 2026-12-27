package com.everterra.next.mixin;

import com.everterra.next.mining.OlympianArmor98ForgeHermes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
abstract class OlympianForgeDurabilityMixin {
    /** Runs once, after vanilla Unbreaking and creative exemptions. */
    @Inject(method="processDurabilityChange",at=@At("RETURN"),cancellable=true)
    private void everterra$forgeMetallurgy(int amount,ServerLevel level,ServerPlayer owner,CallbackInfoReturnable<Integer> cir){
        int consumed=cir.getReturnValueI();
        if(consumed>0&&owner!=null)cir.setReturnValue(OlympianArmor98ForgeHermes.durabilityUse(owner,(ItemStack)(Object)this,consumed));
    }
}