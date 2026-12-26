package com.everterra.next.mixin;
import com.everterra.next.mining.FrostRelicWorld;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(Player.class)
abstract class FrostDamageMixin {
    // Modify the remaining real-HP damage after armor, resistance and absorption bookkeeping.
    @ModifyVariable(method="actuallyHurt",at=@At(value="INVOKE",target="Lnet/minecraft/world/damagesource/DamageSource;getFoodExhaustion()F"),argsOnly=true,index=3)
    private float everterra$frostWard(float amount,ServerLevel level,DamageSource source,float original){
        return (Object)this instanceof ServerPlayer p?FrostRelicWorld.onHealthDamage(p,source,amount):amount;
    }
}