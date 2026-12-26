package com.everterra.next.mixin;

import com.everterra.next.integration.NewWorldPacks;
import net.minecraft.server.dedicated.DedicatedServerProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(DedicatedServerProperties.class)
abstract class DedicatedWorldPacksMixin {
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/dedicated/DedicatedServerProperties;get(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;"),
            slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=initial-enabled-packs"),
                    to = @At(value = "CONSTANT", args = "stringValue=initial-disabled-packs")), index = 1)
    private String everterra$defaultInitialPacks(String initial) {
        return NewWorldPacks.withDefaults(initial);
    }
}
