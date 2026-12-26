package com.everterra.next.mixin;

import com.everterra.next.worldgen.geography.hydrology.FreshwaterCurrent;
import com.everterra.next.worldgen.geography.ocean.WhirlpoolWater;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.everterra.next.worldgen.geography.water.OceanSwellWorld;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractBoat.class)
abstract class BoatCurrentMixin {
    @Shadow
    private AbstractBoat.Status status;
    @Shadow private AbstractBoat.Status oldStatus;
    @Shadow private double waterLevel;
    @Unique private double everterra$swellHeight=Double.NaN;
    @Unique private int everterra$swellRecovery;

    @WrapOperation(method = {"checkInWater", "isUnderwater", "getWaterLevelAbove"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/material/FluidState;getHeight(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F"))
    private float everterra$boatWaterline(FluidState fluid, BlockGetter view, BlockPos pos, Operation<Float> original) {
        return OceanSwellWorld.recedingHeight((AbstractBoat)(Object)this,pos,fluid,
                WhirlpoolWater.height((AbstractBoat) (Object) this, pos, fluid, original.call(fluid, view, pos)));
    }

    @Inject(method="getStatus",at=@At("RETURN"),cancellable=true)
    private void everterra$swellStatus(CallbackInfoReturnable<AbstractBoat.Status> cir){
        var boat=(AbstractBoat)(Object)this;
        everterra$swellHeight=OceanSwellWorld.heightForBoat(boat,everterra$swellRecovery>0);
        if(Double.isFinite(everterra$swellHeight)&&Math.abs(everterra$swellHeight)>0.045)everterra$swellRecovery=80;
        else everterra$swellRecovery=Math.max(0,everterra$swellRecovery-1);
        if(!Double.isFinite(everterra$swellHeight)||(Math.abs(everterra$swellHeight)<0.015&&everterra$swellRecovery==0))return;
        var result=cir.getReturnValue();
        double surface=boat.level().getSeaLevel()-1.0/9+everterra$swellHeight;
        if((result==AbstractBoat.Status.IN_WATER || result==AbstractBoat.Status.IN_AIR
                || (everterra$swellRecovery>0&&(result==AbstractBoat.Status.UNDER_WATER||result==AbstractBoat.Status.UNDER_FLOWING_WATER)))
                &&boat.getY()<=surface+0.14){
            waterLevel=surface;
            // Do not run vanilla's AIR->water snap to the fixed sea block below a virtual crest.
            if(oldStatus==AbstractBoat.Status.IN_AIR)oldStatus=AbstractBoat.Status.IN_WATER;
            cir.setReturnValue(AbstractBoat.Status.IN_WATER);
        }
    }

    @org.spongepowered.asm.mixin.injection.ModifyArg(method="tick",index=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/vehicle/boat/AbstractBoat;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private net.minecraft.world.phys.Vec3 everterra$moveWithSwell(net.minecraft.world.phys.Vec3 original){
        var boat=(AbstractBoat)(Object)this;
        OceanSwellWorld.ride(boat,everterra$swellHeight,everterra$swellRecovery>0);
        return boat.getDeltaMovement();
    }
    @Inject(method = "tick", at = @At("TAIL"))
    private void everterra$carryBoat(CallbackInfo callback) {
        var boat = (AbstractBoat) (Object) this;
        if (status == AbstractBoat.Status.IN_WATER || status == AbstractBoat.Status.UNDER_WATER
                || status == AbstractBoat.Status.UNDER_FLOWING_WATER) {
            if (WhirlpoolWater.entrain(boat) || WhirlpoolWater.inVortex(boat)) return;
        }

        if (status == AbstractBoat.Status.IN_WATER && boat.level() instanceof ServerLevel level
                && FreshwaterCurrent.isSampleTick(boat, level)) {
            FreshwaterCurrent.moveBoat(boat, level);
        }
    }
}
