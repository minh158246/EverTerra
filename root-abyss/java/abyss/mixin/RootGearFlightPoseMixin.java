package abyss.mixin;
import abyss.RootGearFlightClient;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Client visual only: preserve vanilla geometry and smoothly incline flight posture. */
@Mixin(AvatarRenderer.class)
public abstract class RootGearFlightPoseMixin {
    @Inject(method="extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",at=@At("TAIL"))
    private void everterra$flightPose(Avatar entity,AvatarRenderState state,float partial,CallbackInfo ci){
        RootGearFlightClient.applyPose(state);
    }
}
