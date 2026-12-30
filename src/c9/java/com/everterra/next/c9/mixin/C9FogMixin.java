package com.everterra.next.c9.mixin;
import com.everterra.next.client.C9Horizon;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(FogRenderer.class)
abstract class C9FogMixin {
    @Inject(method="setupFog",at=@At("RETURN"))
    private void c9$realmFog(Camera camera,int distance,DeltaTracker tick,float dark,ClientLevel level,CallbackInfoReturnable<FogData> ci){
        int realm=C9Horizon.realmFor(level,camera.position());
        if(realm<0||camera.getFluidInCamera()!=FogType.NONE)return;
        if(camera.entity() instanceof LivingEntity e&&(e.hasEffect(MobEffects.BLINDNESS)||e.hasEffect(MobEffects.DARKNESS)))return;
        FogData f=ci.getReturnValue();
        if(f==null||f.color==null)return;
        int tint=C9Horizon.skyTint(realm);
        float sr=((tint>>16)&255)/255f,sg=((tint>>8)&255)/255f,sb=(tint&255)/255f;
        float blend=switch(realm){
            case 0,1,3,9->.73f;case 5,7,8->.42f;case 4,6->.38f;default->.32f;
        };
        var local=C9Horizon.cycle(level,realm);
        float intensity=local==null?0:local.intensity();
        blend=Math.min(.93f,blend+.13f*intensity);
        f.color.set(f.color.x*(1-blend)+sr*blend,f.color.y*(1-blend)+sg*blend,f.color.z*(1-blend)+sb*blend,f.color.w);
        // Preserve stronger vanilla status/fluid effects, and bound distant visibility.
        f.environmentalEnd=Math.min(f.environmentalEnd,480-200*intensity);
        f.environmentalStart=Math.min(f.environmentalStart,f.environmentalEnd*.6f);
    }
}
