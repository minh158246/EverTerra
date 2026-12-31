package com.everterra.next.c9.mixin;

import com.everterra.next.c9.C9LightPages;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

/** Route the six primitive operations only. Keep the vanilla two-entry
 * lookup cache and copyDataLayer's own invalidation and byte array copy. */
@Mixin(DataLayerStorageMap.class)
abstract class C9LightIndexMixin implements C9LightPages.Owner {
    @Unique private C9LightPages c9$index;
    @Override public C9LightPages c9$pages(){return c9$index;}
    @Override public void c9$pages(C9LightPages pages){c9$index=pages;}
    @Redirect(method={"getLayer","copyDataLayer"},at=@At(value="INVOKE",target="Lit/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap;get(J)Ljava/lang/Object;"),require=2)
    private Object c9$get(Long2ObjectOpenHashMap<DataLayer> map,long k){
        return c9$index==null?map.get(k):c9$index.get(k);
    }
    @Redirect(method={"setLayer","copyDataLayer"},at=@At(value="INVOKE",target="Lit/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap;put(JLjava/lang/Object;)Ljava/lang/Object;"),require=2)
    private Object c9$put(Long2ObjectOpenHashMap<DataLayer> map,long k,Object data){
        return c9$index==null?map.put(k,(DataLayer)data):c9$index.put(k,(DataLayer)data);
    }
    @Redirect(method="hasLayer",at=@At(value="INVOKE",target="Lit/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap;containsKey(J)Z"))
    private boolean c9$has(Long2ObjectOpenHashMap<DataLayer> map,long k){
        return c9$index==null?map.containsKey(k):c9$index.get(k)!=null;
    }
    @Redirect(method="removeLayer",at=@At(value="INVOKE",target="Lit/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap;remove(J)Ljava/lang/Object;"))
    private Object c9$remove(Long2ObjectOpenHashMap<DataLayer> map,long k){
        return c9$index==null?map.remove(k):c9$index.remove(k);
    }
}
