package com.everterra.next.c9.mixin;
import com.everterra.next.c9.C9LightPages;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets={"net.minecraft.world.level.lighting.BlockLightSectionStorage$BlockDataLayerStorageMap",
    "net.minecraft.world.level.lighting.SkyLightSectionStorage$SkyDataLayerStorageMap"})
abstract class C9LightPublishMixin {
    @Inject(method="copy",at=@At("RETURN"))
    private void c9$publish(CallbackInfoReturnable<?> ci){
        var pages=((C9LightPages.Owner)this).c9$pages();
        var out=(C9LightPages.Owner)ci.getReturnValue();
        if(pages!=null&&out.c9$pages()==null)out.c9$pages(pages.publish());
    }
}
