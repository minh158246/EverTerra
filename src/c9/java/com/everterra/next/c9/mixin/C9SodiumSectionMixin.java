package com.everterra.next.c9.mixin;
import com.everterra.next.client.C9Horizon;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Optional Sodium 0.9.3 renderer hook. VisibleChunkCollector is shared by the normal
 * and fallback collectors, after occlusion traversal. No dependency on Sodium classes,
 * asynchronous task cancellation, mesh destruction or changes to section loading. */
@Pseudo
@Mixin(targets="net.caffeinemc.mods.sodium.client.render.chunk.lists.VisibleChunkCollector",remap=false)
abstract class C9SodiumSectionMixin {
    @Unique private static boolean c9$loggedForeign;
    @Inject(method="visit(III)V",at=@At("HEAD"),cancellable=true,require=0,remap=false)
    private void c9$hideForeign(int x,int y,int z,CallbackInfo ci){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null)return;
        var camera=mc.gameRenderer.mainCamera().position();
        if(!C9Horizon.sectionVisible(mc.level,camera,y<<4)){
            if(!c9$loggedForeign&&Boolean.getBoolean("c9.auditLighting")){
                c9$loggedForeign=true;
                System.out.println("C9 SODIUM SECTION CULL PASS cameraY="+camera.y+" sectionY="+(y<<4));
            }
            ci.cancel();
        }
    }
}
