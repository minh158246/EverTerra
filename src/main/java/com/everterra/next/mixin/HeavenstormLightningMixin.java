package com.everterra.next.mixin;
import com.everterra.next.mining.HeavenstormWorld;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject; import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Entity.class)
abstract class HeavenstormLightningMixin { @ModifyArg(method="thunderHit",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"),index=2) private float everterra$markedLightning(float original){return com.everterra.next.mining.StormveinWorld.lightningDamage((Entity)(Object)this,original);}
    @Inject(method="thunderHit",at=@At("HEAD"),cancellable=true)
    private void everterra$absorbLightning(ServerLevel level,LightningBolt bolt,CallbackInfo ci){
        if((Object)this instanceof ServerPlayer player && HeavenstormWorld.absorb(player,bolt))ci.cancel();
    }
}
