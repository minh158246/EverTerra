package com.everterra.next.c9.mixin;

import com.everterra.next.c9.Frontier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
abstract class C9FrontierDormancy {
    // A cancelled scheduled event would be lost on disk. Requeue it instead.
    @Inject(method="tickBlock",at=@At("HEAD"),cancellable=true)
    private void frontier$block(BlockPos p,Block b,CallbackInfo ci){
        var l=(ServerLevel)(Object)this;
        if(Frontier.asleep(l,p.getY())){
            if(l.getBlockState(p).is(b))l.scheduleTick(p,b,40);
            ci.cancel();
        }
    }
    @Inject(method="tickFluid",at=@At("HEAD"),cancellable=true)
    private void frontier$flow(BlockPos p,Fluid f,CallbackInfo ci){
        var l=(ServerLevel)(Object)this;
        if(Frontier.asleep(l,p.getY())){
            if(l.getFluidState(p).getType()==f)l.scheduleTick(p,f,40);
            ci.cancel();
        }
    }
    @Inject(method="tickNonPassenger",at=@At("HEAD"),cancellable=true)
    private void frontier$mob(Entity e,CallbackInfo ci){
        if(e instanceof Mob && !e.isVehicle() && Frontier.asleep((ServerLevel)(Object)this,e.getBlockY()))ci.cancel();
    }
    @Redirect(method="tickChunk",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/state/BlockState;randomTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private void frontier$plant(BlockState state,ServerLevel l,BlockPos p,RandomSource r){
        if(!Frontier.asleep(l,p.getY()))state.randomTick(l,p,r);
    }
    @Redirect(method="tickChunk",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/material/FluidState;randomTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;)V"))
    private void frontier$fluid(FluidState state,ServerLevel l,BlockPos p,RandomSource r){
        if(!Frontier.asleep(l,p.getY()))state.randomTick(l,p,r);
    }
}
