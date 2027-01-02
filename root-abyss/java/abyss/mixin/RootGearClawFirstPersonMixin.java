package abyss.mixin;
import abyss.RootGear;
import abyss.RootGearClawClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Own only Rootgnawer first-person representation. Actual BC combat still
 * controls hit timing, combo and third-person animations. */
@Mixin(value=FirstPersonHandsAndItemsRenderer.class,priority=2000)
public abstract class RootGearClawFirstPersonMixin {
    @Redirect(method="submitArmWithItem",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"),require=0)
    private void everterra$skipDoubleMesh(ItemStackRenderState original,PoseStack pose,SubmitNodeCollector nodes,int light,int overlay,int seed,
        PlayerRenderState prs,FirstPersonHandsAndItemsRenderState hands,float partial,float pitch,InteractionHand hand,float swing,ItemStack stack,float equip,PoseStack outer,SubmitNodeCollector outerNodes,int outerLight){
        if(!stack.is(RootGear.CLAW))original.submit(pose,nodes,light,overlay,seed);
    }
}
