package com.everterra.next.mixin;

import com.everterra.next.client.Moonhunter98Visual;
import com.everterra.next.mining.Moonhunter96;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Suppress only the owner's close-up arrow fletching in first person, not collision or ranged visuals. */
@Mixin(EntityRenderer.class)
abstract class MoonhunterArrowNearCameraMixin {
    @Inject(method="shouldRender",at=@At("HEAD"),cancellable=true)
    private void everterra$keepAimClear(Entity entity,Frustum frustum,double x,double y,double z,float partial,CallbackInfoReturnable<Boolean> cir){
        if(!(entity instanceof AbstractArrow arrow))return;
        var mc=Minecraft.getInstance();
        if(mc.player==null||mc.getCameraEntity()!=mc.player||!mc.options.getCameraType().isFirstPerson())return;
        if(arrow.position().distanceToSqr(mc.player.getEyePosition())>=10)return;
        var weapon=arrow.getWeaponItem();
        boolean local=Moonhunter98Visual.localArrow(arrow.getId())||(arrow.getOwner()==mc.player&&(weapon!=null&&weapon.is(Moonhunter96.BOW)||arrow.tickCount<=8&&(mc.player.getMainHandItem().is(Moonhunter96.BOW)||mc.player.getOffhandItem().is(Moonhunter96.BOW))));
        if(local)cir.setReturnValue(false);
    }
}
