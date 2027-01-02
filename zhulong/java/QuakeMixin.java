package bell.mixin;
import bell.Heavens;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class QuakeMixin{
    @Inject(method="extractRenderState",at=@At("TAIL"))
    private void zhu$quake(CameraRenderState state,DeltaTracker timer,CallbackInfo ci){Heavens.tremor(state);}
}
