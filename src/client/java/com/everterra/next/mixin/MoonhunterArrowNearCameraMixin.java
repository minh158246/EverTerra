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
        // Render culling occurs between ticks. Compare the interpolated
        // arrow position to the actual render camera, not its later game
        // tick position (which could already be beyond the near plane).
        double d2=arrow.getPosition(partial).distanceToSqr(x,y,z);
        if(d2>=42.25)return;
        var weapon=arrow.getWeaponItem();
        boolean owner=arrow.getOwner()==mc.player;
        boolean confirmed=Moonhunter98Visual.localArrow(arrow.getId())||
            (owner&&weapon!=null&&weapon.is(Moonhunter96.BOW));
        // Preserve the pre-existing tiny-range first-packet fallback only
        // before an identifying weapon is available, never a known vanilla
        // bow. The wider range is exclusive to confirmed own Artemis shots.
        boolean early=owner&&arrow.tickCount<=2&&(weapon==null||weapon.isEmpty())&&
            (mc.player.getMainHandItem().is(Moonhunter96.BOW)||mc.player.getOffhandItem().is(Moonhunter96.BOW));
        double radius2=confirmed&&arrow.tickCount<=8&&arrow.getDeltaMovement().lengthSqr()>.05?42.25:10;
        if((confirmed||early)&&d2<radius2)cir.setReturnValue(false);
    }
}
