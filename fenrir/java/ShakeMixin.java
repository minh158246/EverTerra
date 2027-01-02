package wolf.mixin;
import net.minecraft.client.*;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Camera.class)
abstract class ShakeMixin{
    @Inject(method="extractRenderState",at=@At("TAIL"))
    private void wolf$shake(CameraRenderState state,DeltaTracker timer,CallbackInfo ci){
        wolf.Shake.apply(state);
    }
}
