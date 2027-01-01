package com.everterra.next.c9.mixin;
import com.everterra.next.c9.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Relative;
import java.util.Set;

@Mixin(ServerPlayer.class)
abstract class C9TeleportMixin {
    @Inject(method="teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FFZ)Z",at=@At("HEAD"),cancellable=true)
    private void c9$teleport(ServerLevel l,double x,double y,double z,Set<Relative> flags,float yaw,float pitch,
                             boolean camera,CallbackInfoReturnable<Boolean> cb){
        ServerPlayer p=(ServerPlayer)(Object)this;
        if(!C9Travel.relocating(p)&&CelestialSeal.transitionBlocked(p,l,x,y,z))cb.setReturnValue(false);
    }
}
