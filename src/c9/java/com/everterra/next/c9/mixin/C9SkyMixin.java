package com.everterra.next.c9.mixin;
import com.everterra.next.client.C9Horizon;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(SkyRenderer.class)
abstract class C9SkyMixin {
    @Unique private int c9$lastSky=-1;
    @Inject(method="extractRenderState",at=@At("RETURN"))
    private void c9$realmSky(ClientLevel level,float partial,Camera camera,SkyRenderState state,CallbackInfo ci){
        int id=C9Horizon.realmFor(level,camera.position());
        if(id<0||state.skyColor==null){c9$lastSky=-1;return;}
        var local=C9Horizon.cycle(level,id);
        if(local==null)return;
        int tint=C9Horizon.skyTint(id);float blend=id<=1||id==3||id==9?.88f:.65f;
        state.skyColor=new Vector3f(state.skyColor).lerp(new Vector3f(((tint>>16)&255)/255f,((tint>>8)&255)/255f,(tint&255)/255f),blend);
        state.skyColor=new Vector3f(state.skyColor).mul((.62f+.38f*local.daylight())*(1-.19f*local.intensity()));
        state.sunAngle=local.angle();
        state.moonAngle=state.sunAngle+(float)Math.PI;
        state.starAngle=state.sunAngle;
        state.starBrightness=(1-local.daylight())*(id==9?1f:.82f);
        state.rainBrightness=1-.38f*local.intensity();
        float horizon=1-Math.abs(local.daylight()*2-1);
        state.sunriseAndSunsetColor=new org.joml.Vector4f(1,.46f,.24f,.56f*horizon*horizon);
        if(Boolean.getBoolean("c9.auditLighting")&&c9$lastSky!=id){
            c9$lastSky=id;
            System.out.println("C9 SKY PASS realm="+id+" solar="+local.solarTick()+" strength="+local.intensity()+" angle="+state.sunAngle);
        }
    }
}
