package com.everterra.next.c9.mixin;
import com.everterra.next.c9.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.HitResult;

@Mixin(ThrownEnderpearl.class)
abstract class C9PearlMixin {
    @Inject(method="onHit",at=@At("HEAD"),cancellable=true)
    private void c9$pearl(HitResult hit,CallbackInfo cb){
        var pearl=(ThrownEnderpearl)(Object)this;
        if(pearl.level() instanceof ServerLevel l&&pearl.getOwner() instanceof ServerPlayer p&&
           CelestialSeal.transitionBlocked(p,l,hit.getLocation().x,hit.getLocation().y,hit.getLocation().z)){
            pearl.discard(); cb.cancel();
        }
    }
}
