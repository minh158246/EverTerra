package com.everterra.next.mixin;
import com.everterra.next.mining.LightningStyle;
import com.everterra.next.client.LightningVisuals;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LightningBoltRenderer;
import net.minecraft.client.renderer.entity.state.LightningBoltRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightningBoltRenderer.class)
abstract class LightningRendererMixin {
    @Inject(method="extractRenderState(Lnet/minecraft/world/entity/LightningBolt;Lnet/minecraft/client/renderer/entity/state/LightningBoltRenderState;F)V",at=@At("TAIL"))
    private void everterra$extract(LightningBolt bolt,LightningBoltRenderState state,float partial,CallbackInfo ci){
        if (!com.everterra.next.ModuleRuntime.world() && !com.everterra.next.ModuleRuntime.ocean() && !com.everterra.next.ModuleRuntime.mythology()) return;
        LightningStyle style=(LightningStyle)bolt;
        state.setData(LightningVisuals.STYLE,new LightningVisuals.Style(style.everterra$isArcane(),style.everterra$flashLife(),style.everterra$stormStrength()));
    }
    @Inject(method="submit(Lnet/minecraft/client/renderer/entity/state/LightningBoltRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",at=@At("HEAD"),cancellable=true)
    private void everterra$render(LightningBoltRenderState state,PoseStack pose,SubmitNodeCollector nodes,CameraRenderState camera,CallbackInfo ci){
        if (!com.everterra.next.ModuleRuntime.world() && !com.everterra.next.ModuleRuntime.ocean() && !com.everterra.next.ModuleRuntime.mythology()) return;
        LightningVisuals.submit(state,pose,nodes);
        ci.cancel();
    }
}