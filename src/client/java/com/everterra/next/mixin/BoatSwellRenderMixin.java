package com.everterra.next.mixin;

import com.everterra.next.client.OceanSwellAnimation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.AbstractBoatRenderer;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The hull follows the local surface normal, rolling and pitching on crests. */
@Mixin(AbstractBoatRenderer.class)
abstract class BoatSwellRenderMixin {
    @Inject(method="submit(Lnet/minecraft/client/renderer/entity/state/BoatRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V",ordinal=0,shift=At.Shift.AFTER))
    private void everterra$tilt(BoatRenderState state,PoseStack pose,SubmitNodeCollector submits,CameraRenderState camera,CallbackInfo ci){
        var l=Minecraft.getInstance().level;
        if(l==null||state.isUnderWater||state.y<l.getSeaLevel()-1.5||state.y>l.getSeaLevel()+16
                ||!OceanSwellAnimation.replaces(BlockPos.containing(state.x,l.getSeaLevel()-1,state.z)))return;
        double t=l.getGameTime()+camera.cameraEntityPartialTicks;
        double gx=(OceanSwellAnimation.height(state.x+0.8,state.z,t)-OceanSwellAnimation.height(state.x-0.8,state.z,t))/1.6;
        double gz=(OceanSwellAnimation.height(state.x,state.z+0.8,t)-OceanSwellAnimation.height(state.x,state.z-0.8,t))/1.6;
        pose.rotateDegrees(Axis.XP,(float)Math.clamp(-Math.toDegrees(Math.atan(gz)),-27,27));
        pose.rotateDegrees(Axis.ZP,(float)Math.clamp(Math.toDegrees(Math.atan(gx)),-27,27));
    }
}
