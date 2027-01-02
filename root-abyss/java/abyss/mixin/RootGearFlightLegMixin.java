package abyss.mixin;
import abyss.RootGearFlightClient;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Airborne legs should not inherit vanilla or animation-library running cycle.
 * Applied after the player model's normal setup; separate from flight physics. */
@Mixin(value=PlayerModel.class,priority=500)
public abstract class RootGearFlightLegMixin {
    @Inject(method="setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V",at=@At("TAIL"))
    private void everterra$stableFlightLegs(AvatarRenderState state,CallbackInfo ci){
        RootGearFlightClient.applyLegPose((PlayerModel)(Object)this,state);
        abyss.RootGearClawClient.applyCastPose((PlayerModel)(Object)this,state);
    }
}
