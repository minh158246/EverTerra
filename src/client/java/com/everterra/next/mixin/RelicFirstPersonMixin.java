package com.everterra.next.mixin;
import com.everterra.next.client.RelicVisuals;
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
  if(RelicVisuals.mode(stack,ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)!=0||com.everterra.next.client.OlympianCastPoseClient.active(stack,hand)||com.everterra.next.client.Moonhunter98Visual.transforms(stack))pose.popPose();
 }
}