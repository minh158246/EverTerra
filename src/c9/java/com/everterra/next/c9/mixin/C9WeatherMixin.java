package com.everterra.next.c9.mixin;

import com.everterra.next.client.C9Horizon;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Realm-specific effects come from the server. Do not also show an Overworld
 * rain curtain in the realms or change vanilla weather for anyone outside. */
@Mixin(WeatherEffectRenderer.class)
abstract class C9WeatherMixin {
    @Inject(method="extractRenderState",at=@At("HEAD"),cancellable=true)
    private void c9$precipitation(ClientLevel level,float partial,Vec3 eye,WeatherRenderState state,CallbackInfo ci){
        if(C9Horizon.realmFor(level,eye)<0)return;
        state.reset();
        ci.cancel();
    }
}
