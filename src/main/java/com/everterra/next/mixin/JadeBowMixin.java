package com.everterra.next.mixin;
import com.everterra.next.mining.JadeAccessoryWorld;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BowItem.class)
abstract class JadeBowMixin {
    @ModifyExpressionValue(method="releaseUsing",at=@At(value="INVOKE",target="Lnet/minecraft/world/item/BowItem;getPowerForTime(I)F"))
    private float everterra$draw(float original,ItemStack stack,Level level,LivingEntity owner,int remaining){
        int elapsed=stack.getUseDuration(owner)-remaining;
        int boosted=JadeAccessoryWorld.bowTicks(owner,elapsed);
        return boosted==elapsed?original:BowItem.getPowerForTime(boosted);
    }
}