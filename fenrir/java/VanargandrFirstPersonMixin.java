package wolf.mixin;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class VanargandrFirstPersonMixin {
    // Let the engine (and optional Better Combat) own its arm and idle transform.
    // Extra Fetterbreaker motion is applied at the held-item transform, not the camera.
    @Inject(method="submitArmWithItem",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void fenrir$heldBlade(PlayerRenderState player,FirstPersonHandsAndItemsRenderState state,float partial,float pitch,InteractionHand hand,float attack,ItemStack stack,float equip,PoseStack poses,SubmitNodeCollector submit,int light,CallbackInfo ci){
        if(wolf.VanargandrSkillClient.isSword(stack))wolf.VanargandrSkillClient.applyAtGrip(poses,hand,attack,partial);
    }
}
