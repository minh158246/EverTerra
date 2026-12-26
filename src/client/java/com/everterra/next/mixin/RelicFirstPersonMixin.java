package com.everterra.next.mixin;
import com.everterra.next.client.RelicVisuals;
import com.mojang.blaze3d.vertex.PoseStack;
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
 private static final String SUBMIT="Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V";
 @Inject(method="submitArmWithItem",at=@At(value="INVOKE",target=SUBMIT))
 private void everterra$before(PlayerRenderState player,FirstPersonHandsAndItemsRenderState state,float tick,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,PoseStack pose,SubmitNodeCollector nodes,int light,CallbackInfo ci){
  int mode=RelicVisuals.mode(stack,ItemDisplayContext.FIRST_PERSON_RIGHT_HAND);
  boolean casting=com.everterra.next.client.OlympianCastPoseClient.active(stack,hand);
  if(mode!=0||casting){pose.pushPose();if(mode!=0&&(mode<10||swing<=0))RelicVisuals.transform(pose,mode);if(casting)com.everterra.next.client.OlympianCastPoseClient.firstPerson(pose,stack,hand,tick);}
 }
 @Inject(method="submitArmWithItem",at=@At(value="INVOKE",target=SUBMIT,shift=At.Shift.AFTER))
 private void everterra$after(PlayerRenderState player,FirstPersonHandsAndItemsRenderState state,float tick,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,PoseStack pose,SubmitNodeCollector nodes,int light,CallbackInfo ci){
  if(RelicVisuals.mode(stack,ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)!=0||com.everterra.next.client.OlympianCastPoseClient.active(stack,hand))pose.popPose();
 }
}