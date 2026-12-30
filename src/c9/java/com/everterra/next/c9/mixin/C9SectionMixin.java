package com.everterra.next.c9.mixin;
import com.everterra.next.client.C9Horizon;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
@Mixin(LevelRenderer.class)
abstract class C9SectionMixin {
    @Redirect(method="extractSectionDrawGroups",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/chunk/SectionRenderDispatcher$RenderSection;getSectionMesh()Lnet/minecraft/client/renderer/chunk/SectionMesh;"))
    private SectionMesh c9$hideForeignLayer(SectionRenderDispatcher.RenderSection section){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level!=null&&!C9Horizon.sectionVisible(mc.level,mc.gameRenderer.mainCamera().position(),section.getRenderOrigin().getY()))
            return CompiledSectionMesh.EMPTY;
        return section.getSectionMesh();
    }
}