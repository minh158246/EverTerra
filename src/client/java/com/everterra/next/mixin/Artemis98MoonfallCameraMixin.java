package com.everterra.next.mixin;
import com.everterra.next.client.Artemis98MoonfallVisual;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Moonfall only; render rotation is never written to the player's aim. */
@Mixin(Camera.class)
abstract class Artemis98MoonfallCameraMixin {
    @Inject(method="extractRenderState(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/DeltaTracker;)V",at=@At("TAIL"))
    private void everterra$moonfall(CameraRenderState camera,DeltaTracker delta,CallbackInfo ci){Artemis98MoonfallVisual.camera(camera);com.everterra.next.client.Artemis110LunarVisual.camera(camera);com.everterra.next.client.Artemis112SyzygyVisual.camera(camera);}
}