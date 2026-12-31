package com.everterra.next.c9.mixin;
import com.everterra.next.c9.C9;
import com.everterra.next.client.C9Horizon;
import com.everterra.next.client.C9SkyStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Real upper realms obstruct ordinary Overworld skylight. Respect each realm's
 * configured ambient brightness in the native lightmap, only while viewing that
 * realm. The vanilla shader still applies block light, night vision, darkness,
 * boss darkening and gamma; server light/spawning physics are not modified. */
@Mixin(LightmapRenderStateExtractor.class)
abstract class C9LightmapMixin {
    @Unique private int c9$auditRealm=-2;
    @Inject(method="extract",at=@At("RETURN"))
    private void c9$realmAmbient(LightmapRenderState state,float partial,CallbackInfo ci){
        var mc=Minecraft.getInstance();
        if(!state.needsUpdate||state.ambientColor==null||mc.level==null)return;
        int id=C9Horizon.realmFor(mc.level,mc.gameRenderer.mainCamera().position());
        if(id<0){c9$auditRealm=-2;return;}
        int level=C9.layout.layer(id).rule().light();
        float value=.015f+.34f*(float)Math.pow(level/15.,2.1);
        // Preserve the dark cycle while keeping rock faces readable under the upper islands.
        value=Math.max(value,switch(id){case 0,7->.205f;case 1->.158f;case 3->.175f;default->0f;});
        var local=C9Horizon.cycle(mc.level,id);
        if(local!=null)value*=.94f+.12f*local.daylight()-.05f*local.intensity();
        int tint=C9SkyStyle.of(id).ambient();
        var original=state.ambientColor;
        state.ambientColor=new Vector3f(
            Math.max(original.x(),value*(.72f+.28f*((tint>>16)&255)/255f)),
            Math.max(original.y(),value*(.72f+.28f*((tint>>8)&255)/255f)),
            Math.max(original.z(),value*(.72f+.28f*(tint&255)/255f)));
        if(Boolean.getBoolean("c9.auditLighting")&&id!=c9$auditRealm){
            System.out.println("C9 LIGHTMAP PASS realm="+id+" configured="+level+" original="+original+" ambient="+state.ambientColor);
            c9$auditRealm=id;
        }
    }
}
