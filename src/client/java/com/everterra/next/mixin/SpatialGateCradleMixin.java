package com.everterra.next.mixin;
import com.everterra.next.client.ApeironWeaponModel;
import com.everterra.next.client.OlympianCastPoseClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A held-item layer specific to the third-person gate gesture. Both PAL
 * and native avatar poses go through the same real model hand transforms. */
@Mixin(ItemInHandLayer.class)
abstract class SpatialGateCradleMixin {
    private static Vector3f palm(HumanoidModel<?> model,AvatarRenderState avatar,HumanoidArm arm){
        PoseStack p=new PoseStack();model.translateToHand(avatar,arm,p);
        // Arm pivot is the shoulder; hand geometry extends 10 pixels down
        // the arm. Offset the palm center toward its actual cuboid center.
        return p.last().pose().transformPosition(new Vector3f(arm==HumanoidArm.RIGHT?-.045f:.045f,.565f,-.015f));
    }
    @Inject(method="submitArmWithItem",at=@At("HEAD"),cancellable=true)
    private void everterra$gateCradle(ArmedEntityRenderState state,ItemStackRenderState item,ItemStack stack,HumanoidArm arm,PoseStack pose,SubmitNodeCollector nodes,int light,CallbackInfo ci){
        if(!(state instanceof AvatarRenderState avatar)||arm!=state.mainArm||avatar.isFallFlying||avatar.isVisuallySwimming||item.isEmpty())return;
        ItemStack support=arm==HumanoidArm.RIGHT?state.leftHandItemStack:state.rightHandItemStack;
        var g=OlympianCastPoseClient.gateThirdPersonFrame(avatar.id,stack,support,Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
        if(g==null)return;
        var itemModel=item.getDataOrDefault(ApeironWeaponModel.STATE,null);
        if(itemModel==null||!(((ItemInHandLayer<?,?>)(Object)this).getParentModel() instanceof HumanoidModel<?> model))return;
        Vector3f right=palm(model,avatar,HumanoidArm.RIGHT),left=palm(model,avatar,HumanoidArm.LEFT);
        var center=new Vector3f(right).add(left).mul(.5f);
        // Orb radius is ~0.22 blocks during cradling; float it just in
        // front of the palms. During release the orb reaches forward with
        // both palms, not upward into an individual cheek.
        center.add(0,-.015f,-.09f-.08f*Math.max(0,g.palmSpread()));
        PoseStack held=new PoseStack();model.translateToHand(avatar,arm,held);
        held.rotateDegrees(Axis.XP,-90);held.rotateDegrees(Axis.YP,180);
        float side=arm==HumanoidArm.LEFT?-1:1;held.translate(side/16f,2/16f,-10/16f);
        // Exact ordinary Apeiron model-local offset forms the fade endpoint.
        held.translate(0,.24f,.06f);held.rotateDegrees(Axis.YP,-26*side);held.rotateDegrees(Axis.XP,18);
        Vector3f normal=held.last().pose().transformPosition(new Vector3f());
        Quaternionf grip=held.last().pose().getNormalizedRotation(new Quaternionf());
        Quaternionf upright=new Quaternionf().rotationX((float)Math.PI);
        float w=g.weight();
        Vector3f at=normal.lerp(center,w);
        pose.pushPose();pose.translate(at.x,at.y,at.z);pose.rotate(grip.slerp(upright,w));
        float size=.76f+(.60f-.76f)*w;pose.scale(size,size,size);
        if(ApeironWeaponModel.submitGateCradle(pose,nodes,itemModel)){OlympianCastPoseClient.noteGateCradle();ci.cancel();}
        pose.popPose();
    }
}