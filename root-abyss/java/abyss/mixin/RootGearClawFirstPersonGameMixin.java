package abyss.mixin;
import abyss.RootGearClawClient;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Submit custom gauntlets from the enclosing camera pass rather than the
 * vanilla method which Player Animation Lib can cancel during an attack. */
@Mixin(GameRenderer.class)
public abstract class RootGearClawFirstPersonGameMixin {
    @Redirect(method="renderItemInHand",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;submitHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState;)V"))
    private void everterra$submitClaws(FirstPersonHandsAndItemsRenderer renderer,float partial,PoseStack pose,SubmitNodeCollector nodes,PlayerRenderState player,FirstPersonHandsAndItemsRenderState hands){
        RootGearClawClient.firstPersonPair(pose,nodes,player,hands,partial);
        renderer.submitHandsWithItems(partial,pose,nodes,player,hands);
    }
}
