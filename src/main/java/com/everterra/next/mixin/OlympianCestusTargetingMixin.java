package com.everterra.next.mixin;

import com.everterra.next.mining.OlympianAccessories96;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Cestus reduces only genuine hostile combat acquisition; original valid-target tests still run. */
@Mixin(TargetingConditions.class)
abstract class OlympianCestusTargetingMixin {
    @Shadow @Final private boolean isCombat;
    @Inject(method="test",at=@At("RETURN"),cancellable=true)
    private void everterra$cestusRange(ServerLevel level,LivingEntity source,LivingEntity target,CallbackInfoReturnable<Boolean> cir){
        if(isCombat&&cir.getReturnValueZ()&&OlympianAccessories96.repelDetection(level,source,target))cir.setReturnValue(false);
    }
}
