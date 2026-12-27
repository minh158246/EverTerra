package com.everterra.next.mixin;
import com.everterra.next.client.RelicVisuals;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ItemStackRenderState.class)
abstract class RelicRenderStateMixin {
    @Inject(method="submit",at=@At("HEAD"),cancellable=true)
    private void everterra$begin(PoseStack pose,SubmitNodeCollector nodes,int light,int overlay,int outline,CallbackInfo ci){
        var state=(ItemStackRenderState)(Object)this;if(com.everterra.next.client.AionWeaponModel.submit(pose,nodes,state.getDataOrDefault(com.everterra.next.client.AionWeaponModel.STATE,null))||com.everterra.next.client.ApeironWeaponModel.submit(pose,nodes,state.getDataOrDefault(com.everterra.next.client.ApeironWeaponModel.STATE,null))){ci.cancel();return;}int mode=state.getDataOrDefault(RelicVisuals.MODE,0);
        if(mode!=0){pose.pushPose();RelicVisuals.transform(pose,mode);}
    }
    @Inject(method="submit",at=@At("RETURN"))
    private void everterra$end(PoseStack pose,SubmitNodeCollector nodes,int light,int overlay,int outline,CallbackInfo ci){
        if(((ItemStackRenderState)(Object)this).getDataOrDefault(RelicVisuals.MODE,0)!=0)pose.popPose();
    }
}
