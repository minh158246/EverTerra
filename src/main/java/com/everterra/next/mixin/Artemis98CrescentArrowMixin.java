package com.everterra.next.mixin;
import com.everterra.next.mining.Artemis98CrescentHunt;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractArrow.class)
abstract class Artemis98CrescentArrowMixin {
    @Inject(method="canHitEntity",at=@At("RETURN"),cancellable=true)
    private void artemis98$target(Entity e,CallbackInfoReturnable<Boolean> cir){
        if(cir.getReturnValueZ()&&!Artemis98CrescentHunt.shouldHit((AbstractArrow)(Object)this,e))cir.setReturnValue(false);
    }
    @Inject(method="onHitEntity",at=@At("HEAD"),cancellable=true)
    private void artemis98$hit(EntityHitResult h,CallbackInfo ci){if(Artemis98CrescentHunt.hit((AbstractArrow)(Object)this,h))ci.cancel();}
    @Inject(method="onHitBlock",at=@At("HEAD"),cancellable=true)
    private void artemis98$block(BlockHitResult h,CallbackInfo ci){if(Artemis98CrescentHunt.block((AbstractArrow)(Object)this,h))ci.cancel();}
    @Inject(method="tick",at=@At("HEAD"))
    private void artemis98$prune(CallbackInfo ci){Artemis98CrescentHunt.prune((AbstractArrow)(Object)this);}
}