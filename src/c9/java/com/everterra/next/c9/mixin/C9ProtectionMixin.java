package com.everterra.next.c9.mixin;
import com.everterra.next.c9.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;

@Mixin(Level.class)
abstract class C9ProtectionMixin {
    @Inject(method="setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",at=@At("HEAD"),cancellable=true)
    private void c9$guard(BlockPos p,BlockState state,int flags,int depth,CallbackInfoReturnable<Boolean> cb){
        if(!((Object)this instanceof ServerLevel l))return;
        var w=C9World.of(l);
        if(w==null)return;
        if(CelestialSeal.protectedCell(w,p)||CelestialSeal.boundary(w.layout,p.getY()))cb.setReturnValue(false);
        else if(!state.getFluidState().isEmpty()){
            int y=p.getY(),layer=w.layout.realm(y);
            if(layer==0&&state.getFluidState().is(net.minecraft.tags.FluidTags.WATER)||
              layer<0&&(y>320||y< -128))cb.setReturnValue(false);
        }
    }
}
