package com.everterra.next.mixin;
import com.everterra.next.mining.Moonhunter96;
import com.everterra.next.mining.Artemis100ArrowHoming;
import com.everterra.next.mining.ArtemisTargets;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractArrow.class)
abstract class MoonhunterArrowMixin{
    @Shadow private double baseDamage;
    @Shadow protected abstract boolean isInGround();
    @Unique private double everterra$moonBase;
    @Unique private boolean everterra$moonModified;
    @Inject(method="onHitEntity",at=@At("HEAD"),cancellable=true)
    private void everterra$moonHit(EntityHitResult hit,CallbackInfo ci){
        AbstractArrow a=(AbstractArrow)(Object)this;
        if(!(a.level() instanceof ServerLevel)||!Moonhunter96.isMoonhunter(a)||!(a.getOwner() instanceof ServerPlayer p)||!(hit.getEntity() instanceof LivingEntity target))return;
        if(!ArtemisTargets.valid(p,target)){a.discard();ci.cancel();return;}
        everterra$moonBase=baseDamage;everterra$moonModified=true;
        baseDamage*=Moonhunter96.hitMultiplier(a,target);
    }
    @Inject(method="onHitEntity",at=@At("RETURN"))
    private void everterra$moonRestore(EntityHitResult hit,CallbackInfo ci){if(everterra$moonModified){baseDamage=everterra$moonBase;everterra$moonModified=false;}}
    @Inject(method="tick",at=@At("HEAD"))
    private void everterra$moonHoming(CallbackInfo ci){
        AbstractArrow a=(AbstractArrow)(Object)this;
        if(a.level() instanceof ServerLevel l&&Moonhunter96.isMoonhunter(a)){
            if(isInGround())Artemis100ArrowHoming.stop(a);else Artemis100ArrowHoming.tick(a,l);
        }
    }
    @Inject(method="tick",at=@At("TAIL"))
    private void everterra$moonTrail(CallbackInfo ci){
        AbstractArrow a=(AbstractArrow)(Object)this;
        if(a.level() instanceof ServerLevel l)Moonhunter96.trail(a,l);
    }
}
