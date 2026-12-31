package com.everterra.next.c9.mixin;

import com.everterra.next.c9.C9LightPages;
import com.everterra.next.c9.NineHeavens;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LayerLightSectionStorage.class)
abstract class C9LightStorageMixin {
    @Inject(method="<init>",at=@At("RETURN"))
    private void c9$emptyIndex(LightLayer layer,LightChunkGetter source,DataLayerStorageMap<?> map,CallbackInfo ci){
        var level=source.getLevel();
        if(level!=null&&level.getMinY()==NineHeavens.MIN&&level.getMaxY()==NineHeavens.MAX
            &&!Boolean.getBoolean("everterra.c9.disableLightPages"))
            ((C9LightPages.Owner)map).c9$pages(new C9LightPages());
    }
}
