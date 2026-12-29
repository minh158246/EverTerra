package com.everterra.next.mixin;
import com.everterra.next.client.OlympianEarthquakeVisual;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shake the extracted render rotation, never the player's server look direction. */
@Mixin(Camera.class)
abstract class EarthquakeCameraMixin {
    @Inject(method="extractRenderState(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/DeltaTracker;)V",at=@At("TAIL"))
    private void everterra$earthquake(CameraRenderState camera,DeltaTracker delta,CallbackInfo ci){
        if(camera==null||camera.pos==null||camera.viewRotationMatrix==null)return;
        com.everterra.next.client.CollapseVisual.shake(camera);
        com.everterra.next.client.ChronosLawCamera.shake(camera);
        com.everterra.next.client.ChaosOriginCamera.shake(camera);
        com.everterra.next.client.OlympianMiniBossCamera.shake(camera);
        com.everterra.next.client.OlympianSpellVisuals.shakeLegendary94(camera);
        var shake=OlympianEarthquakeVisual.shake(camera.pos,camera.cameraEntityPartialTicks);
        if(shake.lengthSqr()<.0001)return;
        camera.viewRotationMatrix.rotateLocalX((float)Math.toRadians(shake.x)).rotateLocalZ((float)Math.toRadians(shake.z));
        OlympianEarthquakeVisual.markShake();
    }
}
