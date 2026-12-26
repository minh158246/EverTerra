package com.everterra.next.mixin;
import com.everterra.next.mining.JadeAccessoryWorld;
import net.minecraft.client.renderer.item.properties.numeric.UseDuration;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(UseDuration.class)
abstract class JadeBowVisualMixin {
    @Inject(method="useDuration",at=@At("RETURN"),cancellable=true)
    private static void everterra$drawVisual(ItemStack stack,LivingEntity owner,CallbackInfoReturnable<Integer> ci){
        if(stack.is(Items.BOW))ci.setReturnValue(JadeAccessoryWorld.bowTicks(owner,ci.getReturnValue()));
    }
}