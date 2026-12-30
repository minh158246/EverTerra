package com.everterra.height14400.mixin;
import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(WorldBorder.class)
public abstract class WorldBorderMixin {
    @Inject(method="<init>",at=@At("RETURN"))
    private void height14400$initial(CallbackInfo ci){WorldBorder b=(WorldBorder)(Object)this;b.setAbsoluteMaxSize(8000000);if(b.getSize()>16000000)b.setSize(16000000);}
    @ModifyVariable(method="setAbsoluteMaxSize",at=@At("HEAD"),argsOnly=true)
    private int height14400$max(int n){return Math.min(8000000,n);}
    @ModifyVariable(method="setSize",at=@At("HEAD"),argsOnly=true)
    private double height14400$size(double n){return Math.min(16000000,n);}
    @ModifyVariable(method="setCenter",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private double height14400$cx(double v){return Math.max(-8000000,Math.min(8000000,v));}
    @ModifyVariable(method="setCenter",at=@At("HEAD"),argsOnly=true,ordinal=1)
    private double height14400$cz(double v){return Math.max(-8000000,Math.min(8000000,v));}
}
