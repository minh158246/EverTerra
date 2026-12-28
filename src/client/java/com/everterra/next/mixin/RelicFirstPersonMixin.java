package com.everterra.next.mixin;
import com.everterra.next.client.RelicVisuals;
import com.everterra.next.client.Artemis106FirstPersonPose;
import com.everterra.next.client.Artemis105AimPose;
import com.everterra.next.client.Artemis106NativeHands;
import com.everterra.next.client.Artemis107FlightVisual;



import com.everterra.next.client.Artemis98MoonfallVisual;

import net.minecraft.client.Minecraft;


import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class RelicFirstPersonMixin {
 @Shadow private void renderPlayerHand(PoseStack matrix,SubmitNodeCollector nodes,int light,HumanoidArm arm,PlayerRenderState player){throw new AssertionError();}
 @Shadow private void renderMapHand(PoseStack matrix,SubmitNodeCollector nodes,int light,HumanoidArm arm,PlayerRenderState player){throw new AssertionError();}

 /** Reuse Minecraft's real skinned hand renderer, not untextured arm cubes.
  * Both hands frame the same native Apeiron model; only active H-mode with
  * a free support hand replaces the vanilla first-person item placement. */
 @Inject(method="submitArmWithItem",at=@At("HEAD"),cancellable=true)
 private void everterra$spatialGateHands(PlayerRenderState player,FirstPersonHandsAndItemsRenderState state,float tick,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,PoseStack pose,SubmitNodeCollector nodes,int light,CallbackInfo ci){
  if(hand!=InteractionHand.MAIN_HAND||state.isScoping||player.avatarRenderState==null||player.avatarRenderState.isInvisible)return;
  var frame=com.everterra.next.client.OlympianCastPoseClient.gateFirstPerson(stack,state.offHandItem,tick);
  if(frame==null)return;
  float w=frame.weight(),side=player.avatarRenderState.mainArm==HumanoidArm.RIGHT?1:-1;
  // The orb travels from the conventional equipped side into the center,
  // rises between the hands, is pushed forward, then returns to the grip.
  float x=.43f*side*(1-w),y=-.40f+(frame.orbLift()+.12f)*w,z=-.90f+frame.orbAdvance()*w;
  pose.pushPose();
  pose.translate(x,y,z);
  for(HumanoidArm arm:HumanoidArm.values()){
   float sign=arm==HumanoidArm.RIGHT?1:-1,free=arm==player.avatarRenderState.mainArm?0:1;
   pose.pushPose();
   // Independent skin/sleeve from the real avatar. The supporting hand
   // rises from below the frame and opens outward at release.
   pose.translate(sign*(frame.palmSpread()*w+.065f),frame.palmLift()*w-.08f-(1-w)*(.27f+free*.85f),-.14f);
   pose.rotateDegrees(Axis.ZP,-sign*(8+frame.palmSpread()*35)*w);
   pose.scale(.74f,.74f,.74f);
   pose.rotateDegrees(Axis.YP,90);
   renderMapHand(pose,nodes,light,arm,player);
   pose.popPose();
  }
  pose.pushPose();
  pose.rotateDegrees(Axis.YP,side*(-10+15*w));pose.rotateDegrees(Axis.XP,10*w);
  pose.scale(.82f,.82f,.82f);
  state.mainHandRenderState.submit(pose,nodes,light,OverlayTexture.NO_OVERLAY,0);
  pose.popPose();pose.popPose();
  com.everterra.next.client.OlympianCastPoseClient.noteGateFirstPerson();ci.cancel();
 }
 private static final String SUBMIT="Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V";
 @Inject(method="submitArmWithItem",at=@At(value="INVOKE",target=SUBMIT))
 private void everterra$before(PlayerRenderState player,FirstPersonHandsAndItemsRenderState state,float tick,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,PoseStack pose,SubmitNodeCollector nodes,int light,CallbackInfo ci){
  int mode=RelicVisuals.mode(stack,ItemDisplayContext.FIRST_PERSON_RIGHT_HAND);
  boolean casting=com.everterra.next.client.OlympianCastPoseClient.active(stack,hand);
  boolean moon=com.everterra.next.client.Moonhunter98Visual.transforms(stack);
  if(mode!=0||casting||moon){pose.pushPose();if(moon)com.everterra.next.client.Moonhunter98Visual.firstPerson(pose,stack,hand,tick);if(mode!=0&&(mode<10||swing<=0))RelicVisuals.transform(pose,mode);if(casting)com.everterra.next.client.OlympianCastPoseClient.firstPerson(pose,stack,hand,tick);}
 }
 @Inject(method="submitArmWithItem",at=@At(value="INVOKE",target=SUBMIT,shift=At.Shift.AFTER))
 private void everterra$after(PlayerRenderState player,FirstPersonHandsAndItemsRenderState state,float tick,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,PoseStack pose,SubmitNodeCollector nodes,int light,CallbackInfo ci){
  // Read the exact native submit pose while the applied item transform is
  // still on the stack; the normal hand/item pipeline remains untouched.
  if(hand==InteractionHand.MAIN_HAND&&com.everterra.next.client.Moonhunter98Visual.transforms(stack)){
   var mc=Minecraft.getInstance();var local=mc.player;
   if(local!=null&&mc.getCameraEntity()==local){
    var frame=Artemis106FirstPersonPose.frame(local,stack,hand,tick);
    if(frame!=null){
     Artemis105AimPose.noteNativeFrame(frame);
     Artemis107FlightVisual.submitHeldGlow(pose,nodes,frame,tick);
     everterra$submitOriginalArms(player,state,pose,nodes,light,frame);
     if(frame.mode()==Artemis106FirstPersonPose.R)
      Artemis98MoonfallVisual.captureNativeSubmittedBowFrame(local.getId(),frame,pose,tick);
    }
   }
  }
  if(RelicVisuals.mode(stack,ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)!=0||com.everterra.next.client.OlympianCastPoseClient.active(stack,hand)||com.everterra.next.client.Moonhunter98Visual.transforms(stack))pose.popPose();
 }
 // Draw the original skin/sleeve through vanilla's actual renderer.
 // Recover the same camera-relative basis from the exact submitted
 // model transform, so hands track the real item even during equip and bob.
 private void everterra$submitOriginalArms(PlayerRenderState player,FirstPersonHandsAndItemsRenderState state,PoseStack pose,SubmitNodeCollector nodes,int light,Artemis106FirstPersonPose.Frame frame){
  if(state.isScoping||player.avatarRenderState==null||player.avatarRenderState.isInvisible)return;
  var arm=frame.right()?HumanoidArm.RIGHT:HumanoidArm.LEFT;
  boolean slim=player.avatarRenderState.skin.model()==net.minecraft.world.entity.player.PlayerModelType.SLIM;
  var baked=Artemis105AimPose.bakedGrip(frame.stage(),frame.right());
  var g=frame.grip();
  pose.pushPose();
  pose.translate(baked.x,baked.y,baked.z);pose.rotate(Artemis105AimPose.bakedRotation(frame.stage(),frame.right()));
  float inverse=Artemis105AimPose.SCALE/frame.scale();pose.scale(inverse,inverse,inverse);
  pose.rotate(new org.joml.Quaternionf(frame.rotation()).invert());pose.translate(-g.x,-g.y,-g.z);
  pose.pushPose();
  if(Artemis106NativeHands.apply(pose,frame.gripHand(),arm,slim,false)){
   renderPlayerHand(pose,nodes,light,arm,player);Artemis106NativeHands.notePrimary(frame.mode());
  }
  pose.popPose();
  if(frame.supportVisible()){
   pose.pushPose();
   if(Artemis106NativeHands.apply(pose,frame.supportHand(),arm.getOpposite(),slim,true)){
    renderPlayerHand(pose,nodes,light,arm.getOpposite(),player);Artemis106NativeHands.noteSupport(frame.mode());
   }
   pose.popPose();
  }
  pose.popPose();
 }

}
