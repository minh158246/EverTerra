package com.everterra.next.mixin;
import com.everterra.next.mining.JadeAccessoryWorld;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(LivingEntity.class)
abstract class JadeLivingEffectsMixin {
    @ModifyVariable(method="heal",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float everterra$jadeHeal(float amount){return JadeAccessoryWorld.healing((LivingEntity)(Object)this,amount);}
    @ModifyVariable(method="hurtServer",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private float everterra$jadeRange(float amount,ServerLevel level,DamageSource source,float original){return JadeAccessoryWorld.ranged(source,amount);}
}