package com.everterra.next.c9.mixin;
import com.everterra.next.client.C9Horizon;
import com.everterra.next.client.C9SkyStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.*;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.OptionsRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
@Mixin(LevelRenderer.class)
abstract class C9SectionMixin {
    @Shadow @Final private LevelRenderState levelRenderState;
    @Shadow @Final private OptionsRenderState optionsRenderState;
    @Unique private int c9$cloudRealm=-1;
    @Unique private int c9$lastCloudRealm=-1;
    @Unique private boolean c9$loggedForeign;
    @Redirect(method="extractSectionDrawGroups",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;getSectionMesh()Lnet/minecraft/client/renderer/chunk/SectionMesh;"))
    private SectionMesh c9$hideForeignLayer(SectionRenderDispatcher.RenderSection section){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level!=null&&!C9Horizon.sectionVisible(mc.level,mc.gameRenderer.mainCamera().position(),section.getRenderOrigin().getY())){
            if(!c9$loggedForeign&&Boolean.getBoolean("c9.auditLighting")){
                c9$loggedForeign=true;
                System.out.println("C9 VANILLA SECTION CULL PASS cameraY="+mc.gameRenderer.mainCamera().position().y+" sectionY="+section.getRenderOrigin().getY());
            }
            return CompiledSectionMesh.EMPTY;
        }
        return section.getSectionMesh();
    }
    /** Prepare the existing native cloud render state, unchanged in non-C9 and Cloud Off modes.
     * Sodium 0.9.3 changes CloudRenderer's mesh generation, not the inputs to prepare(). */
    @Inject(method="prepareTranslucents",at=@At("HEAD"))
    private void c9$cloudState(CallbackInfo ci){
        c9$cloudRealm=-1;
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||optionsRenderState.cloudStatus==CloudStatus.OFF){c9$lastCloudRealm=-1;return;}
        var camera=levelRenderState.cameraRenderState;
        if(camera==null)return;
        int id=C9Horizon.realmFor(mc.level,camera.pos);
        if(id<0){c9$lastCloudRealm=-1;return;}
        var local=C9Horizon.cycle(mc.level,id);
        if(local==null)return;
        c9$cloudRealm=id;
        levelRenderState.cloudHeight=C9Horizon.cloudHeight(id);
        levelRenderState.cloudColor=C9SkyStyle.cloudColor(id,local.daylight(),local.intensity());
    }
    @ModifyArgs(method="prepareTranslucents",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/CloudRenderer;prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V"))
    private void c9$cloudInputs(Args a){
        if(c9$cloudRealm<0)return;
        var cloud=C9SkyStyle.cloud(c9$cloudRealm);
        a.set(3,Math.min((int)a.get(3),cloud.rangeChunks()));
        a.set(5,(long)a.get(5)+cloud.driftTicks());
        if(Boolean.getBoolean("c9.auditLighting")&&c9$lastCloudRealm!=c9$cloudRealm){
            c9$lastCloudRealm=c9$cloudRealm;
            System.out.println("C9 NATIVE CLOUD PASS realm="+c9$cloudRealm+" height="+levelRenderState.cloudHeight+" color="+
                Integer.toHexString(levelRenderState.cloudColor)+" chunks="+a.get(3));
        }
    }
}
