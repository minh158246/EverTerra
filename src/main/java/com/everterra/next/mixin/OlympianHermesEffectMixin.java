package com.everterra.next.mixin;

import com.everterra.next.mining.OlympianArmor98ForgeHermes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
abstract class OlympianHermesEffectMixin {
    /** Change the incoming instance rather than repeatedly removing an active effect. */
    @ModifyVariable(method="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private MobEffectInstance everterra$untouchableTraveler(MobEffectInstance incoming){
        return (Object)this instanceof ServerPlayer p?OlympianArmor98ForgeHermes.shortenSlowness(p,incoming):incoming;
    }
}