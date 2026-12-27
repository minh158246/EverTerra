package com.everterra.next.mixin;
import com.everterra.next.client.OlympianCombatMotion;
import com.everterra.next.mining.OlympianWeapons;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The third-person avatar uses the same normalized swing phase, including remote players. */
@Mixin(HumanoidModel.class)
abstract class OlympianPlayerCombatMixin {
 @Inject(method="setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",at=@At("TAIL"))
 private void everterra$castPose(HumanoidRenderState state,CallbackInfo ci){if(state instanceof AvatarRenderState a){com.everterra.next.client.OlympianSkywalkClient.pose((HumanoidModel<?>)(Object)this,state,a.id);com.everterra.next.client.OlympianCastPoseClient.thirdPerson((HumanoidModel<?>)(Object)this,state,a.id);com.everterra.next.client.Moonhunter98Visual.thirdPerson((HumanoidModel<?>)(Object)this,state,a.id);}}
 @Inject(method="setupAttackAnimation(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V",at=@At("HEAD"),cancellable=true)
 private void everterra$divineAttack(HumanoidRenderState state,CallbackInfo ci){
  if(net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("bettercombat"))return;
  if(!(state instanceof AvatarRenderState)||state.currentSwing==null||state.swingAnimation<=0||state.isUsingItem||state.isFallFlying||state.isVisuallySwimming)return;
  HumanoidArm arm=state.currentSwing.hand().asArm(state.mainArm);
  var stack=arm==HumanoidArm.RIGHT?state.rightHandItemStack:state.leftHandItemStack;
  if(stack==null)return;int kind=OlympianWeapons.kind(stack);if(kind<0)return;
  OlympianCombatMotion.thirdPerson((HumanoidModel<?>)(Object)this,state,kind,arm);
  ci.cancel();
 }
}