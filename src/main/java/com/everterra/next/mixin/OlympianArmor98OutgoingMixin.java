package com.everterra.next.mixin;
import com.everterra.next.mining.OlympianArmor98System;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
/** Outgoing modifiers precede ordinary armor and invulnerability checks. */
@Mixin(LivingEntity.class)
abstract class OlympianArmor98OutgoingMixin {
    @ModifyVariable(method="hurtServer",at=@At("HEAD"),argsOnly=true,index=3)
    private float everterra$armor98(float amount,ServerLevel l,DamageSource source,float original){return source.getEntity() instanceof ServerPlayer p?OlympianArmor98System.outgoing(p,(LivingEntity)(Object)this,source,amount):amount;}
}