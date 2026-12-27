package com.everterra.next.mixin;
import com.everterra.next.mining.OlympianArmor98System;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
/** Apply remaining real HP damage once after vanilla armor/absorption. */
@Mixin(Player.class)
abstract class OlympianArmor98IncomingMixin {
    @ModifyVariable(method="actuallyHurt",at=@At(value="INVOKE",target="Lnet/minecraft/world/damagesource/DamageSource;getFoodExhaustion()F"),argsOnly=true,index=3)
    private float everterra$armor98(float amount,ServerLevel l,DamageSource source,float original){return (Object)this instanceof ServerPlayer p?OlympianArmor98System.incoming(p,source,amount):amount;}
}