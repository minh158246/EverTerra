package com.everterra.next.mixin;
import com.everterra.next.client.LightningAuraVisuals;
import com.everterra.next.client.OlympianWeaponAuras;
import com.everterra.next.mining.OlympianWeapons;
import com.everterra.next.mining.LightningAuraCarrier;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class LightningAuraRendererMixin {
    @Inject(method="extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",at=@At("TAIL"))
    private void everterra$extractAura(LivingEntity entity,LivingEntityRenderState state,float partial,CallbackInfo ci){
        if(state instanceof AvatarRenderState){state.setData(LightningAuraVisuals.LAYERS,entity instanceof LightningAuraCarrier carrier?carrier.everterra$auraCounts():0);state.setData(OlympianWeaponAuras.KIND,entity.isSpectator()?-1:OlympianWeapons.heldKind(entity));}
    }
    @Inject(method="submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",at=@At("HEAD"))
    private void everterra$renderAura(LivingEntityRenderState state,PoseStack pose,SubmitNodeCollector nodes,CameraRenderState camera,CallbackInfo ci){
        if(!(state instanceof AvatarRenderState)||state.isInvisible||state.isInvisibleToPlayer)return;
        int layers=state.getDataOrDefault(LightningAuraVisuals.LAYERS,0);
        if(layers!=0)LightningAuraVisuals.submit(pose,nodes,layers,state.ageInTicks,state.boundingBoxHeight);
        int kind=state.getDataOrDefault(OlympianWeaponAuras.KIND,-1);if(kind>=0)OlympianWeaponAuras.submit(pose,nodes,kind,state.ageInTicks,state.boundingBoxHeight);
    }
}