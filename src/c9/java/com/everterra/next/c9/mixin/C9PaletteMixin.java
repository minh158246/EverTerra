package com.everterra.next.c9.mixin;

import net.minecraft.util.ThreadingDetector;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

/** Avoid two locks and their synchronizers for every untouched palette.
 * Each palette gets its own vanilla detector before the first guarded access.
 * No palette, storage or active lock is shared. */
@Mixin(PalettedContainer.class)
abstract class C9PaletteMixin {
    @Shadow @Final private ThreadingDetector threadingDetector;
    @Unique private volatile ThreadingDetector c9$active;
    @Unique private static final ThreadingDetector C9_UNUSED=new ThreadingDetector("Unused C9 palette");
    @Redirect(method={
        "<init>(Lnet/minecraft/world/level/chunk/Strategy;Lnet/minecraft/world/level/chunk/Configuration;Lnet/minecraft/util/BitStorage;Lnet/minecraft/world/level/chunk/Palette;)V",
        "<init>(Lnet/minecraft/world/level/chunk/PalettedContainer;)V",
        "<init>(Ljava/lang/Object;Lnet/minecraft/world/level/chunk/Strategy;)V"},at=@At(value="NEW",target="net/minecraft/util/ThreadingDetector"),require=3)
    private ThreadingDetector c9$later(String name){
        return Boolean.getBoolean("everterra.c9.eagerDetector")?new ThreadingDetector(name):C9_UNUSED;
    }
    @Redirect(method={"acquire","release"},at=@At(value="FIELD",target="Lnet/minecraft/world/level/chunk/PalettedContainer;threadingDetector:Lnet/minecraft/util/ThreadingDetector;"),require=2)
    private ThreadingDetector c9$guard(PalettedContainer<?> owner){
        if(threadingDetector!=C9_UNUSED)return threadingDetector;
        var d=c9$active;
        if(d!=null)return d;
        synchronized(this){
            if(c9$active==null)c9$active=new ThreadingDetector("PalettedContainer");
            return c9$active;
        }
    }
}
