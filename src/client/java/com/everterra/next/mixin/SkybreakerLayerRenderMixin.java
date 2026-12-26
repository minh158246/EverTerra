package com.everterra.next.mixin;
import com.everterra.next.client.SkybreakerPlasmaVisual;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(targets="net.minecraft.client.renderer.item.ItemStackRenderState$LayerRenderState")
abstract class SkybreakerLayerRenderMixin {
    @Shadow @Final private ItemStackRenderState this$0;
    @Inject(method="submit",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/item/ItemStackRenderState$LayerRenderState;applyTransform(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;)V",shift=At.Shift.AFTER))
    private void everterra$plasma(PoseStack pose,SubmitNodeCollector nodes,int light,int overlay,int outline,CallbackInfo ci){
        if(this$0.getDataOrDefault(SkybreakerPlasmaVisual.HELD,false))SkybreakerPlasmaVisual.submit(pose,nodes);
    }
}
