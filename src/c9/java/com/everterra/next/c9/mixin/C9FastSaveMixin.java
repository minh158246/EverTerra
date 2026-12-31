package com.everterra.next.c9.mixin;
import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.*;

/**
 * Cache the vanilla-encoded NBT for uniform palettes during one chunk write.
 * No section is discarded; no serialized tag differs from the normal codec.
 * Never reuse mutable NBT between sections. Non-uniform or uncertain palettes fall back.
 */
@Mixin(SerializableChunkData.class)
abstract class C9FastSaveMixin {
    @Redirect(method="copyOf",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/chunk/LevelChunkSection;copy()Lnet/minecraft/world/level/chunk/LevelChunkSection;"))
    private static net.minecraft.world.level.chunk.LevelChunkSection c9$copy(net.minecraft.world.level.chunk.LevelChunkSection section){
        return com.everterra.next.c9.C9ChunkSnapshot.copy(section);
    }
    @Unique private static final ThreadLocal<Map<String,Map<Object,Tag>>> C9_PALETTE_CACHE=new ThreadLocal<>();
    @Inject(method="write",at=@At("HEAD"))
    private void c9$beginWrite(CallbackInfoReturnable<CompoundTag> ci){
        if(!Boolean.getBoolean("everterra.c9.disableFastSave"))C9_PALETTE_CACHE.set(new HashMap<>());
    }
    @Inject(method="write",at=@At("RETURN"))
    private void c9$finishWrite(CallbackInfoReturnable<CompoundTag> ci){C9_PALETTE_CACHE.remove();}
    @Redirect(method="write",at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;store(Ljava/lang/String;Lcom/mojang/serialization/Codec;Ljava/lang/Object;)V"))
    private <T> void c9$reuseUniform(CompoundTag out,String key,Codec<T> codec,T value){
        var cache=C9_PALETTE_CACHE.get();
        if(cache==null||!key.equals("block_states")&&!key.equals("biomes")||!(value instanceof PalettedContainerRO<?> pal)){
            out.store(key,codec,value);return;
        }
        Object first=pal.get(0,0,0);
        if(first==null){
            out.store(key,codec,value);return;
        }
        // A repeated, read-only edge biome palette may contain multiple
        // biomes. It is valid to reuse the encoding only by identity then.
        Object token=pal.maybeHas(v->!Objects.equals(v,first))?pal:first;
        var byValue=cache.computeIfAbsent(key,k->new HashMap<>());
        Tag prior=byValue.get(token);
        if(prior!=null){out.put(key,prior.copy());return;}
        out.store(key,codec,value);Tag encoded=out.get(key);
        if(encoded!=null&&byValue.size()<128)byValue.put(token,encoded.copy());
    }
}
