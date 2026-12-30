package com.everterra.height14400.mixin;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(IntegratedServer.class)
public abstract class LanGuardMixin{
    @Inject(method="publishServer",at=@At("HEAD"),cancellable=true)
    private void height14400$lan(CallbackInfoReturnable<Boolean> ci){ci.setReturnValue(false);}
}
