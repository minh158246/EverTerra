package com.everterra.next.mixin;

import com.everterra.next.worldgen.geography.hydrology.FreshwaterCurrent;
import com.everterra.next.worldgen.geography.ocean.WhirlpoolWater;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityFluidInteraction;
import net.minecraft.world.level.material.Fluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.everterra.next.worldgen.geography.water.OceanSwellWorld;

@Mixin(Entity.class)
abstract class RiverFluidCurrentMixin {
    @Shadow protected boolean wasTouchingWater;
    @Shadow protected boolean wasEyeInWater;
    @Unique private double everterra$crestDepth;
    @Inject(method="updateFluidInteraction",at=@At("RETURN"),cancellable=true)
    private void everterra$swellForEntities(CallbackInfoReturnable<Boolean> cir){
        Entity entity=(Entity)(Object)this;
        everterra$crestDepth=OceanSwellWorld.virtualDepth(entity);
        if(everterra$crestDepth>0.02){
            wasTouchingWater=true;
            if(everterra$crestDepth>entity.getEyeY()-entity.getY())wasEyeInWater=true;
            entity.resetFallDistance();
            cir.setReturnValue(true);
        }
        OceanSwellWorld.entrain(entity);
        com.everterra.next.worldgen.geography.water.MarineWorld.moveDeep(entity);
    }

    @Inject(method="getFluidHeight",at=@At("RETURN"),cancellable=true)
    private void everterra$crestFluidHeight(TagKey<Fluid> fluid,CallbackInfoReturnable<Double> cir){
        if(fluid==FluidTags.WATER&&everterra$crestDepth>cir.getReturnValue())cir.setReturnValue(everterra$crestDepth);
    }

    @Inject(method="isEyeInFluid",at=@At("RETURN"),cancellable=true)
    private void everterra$crestEye(TagKey<Fluid> fluid,CallbackInfoReturnable<Boolean> cir){
        Entity entity=(Entity)(Object)this;
        if(fluid==FluidTags.WATER&&everterra$crestDepth>entity.getEyeY()-entity.getY()&&everterra$crestDepth>0.02)
            cir.setReturnValue(true);
    }
    @WrapOperation(method = "updateFluidInteraction", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/EntityFluidInteraction;applyCurrentTo(Lnet/minecraft/tags/TagKey;Lnet/minecraft/world/entity/Entity;D)V"))
    private void everterra$applyRiverCurrent(EntityFluidInteraction interaction, TagKey<Fluid> fluid,
                                              Entity entity, double intensity, Operation<Void> original) {
        var before = entity.getDeltaMovement();
        original.call(interaction, fluid, entity, intensity);
        if (fluid == FluidTags.WATER) {
            if (!(entity instanceof AbstractBoat) && WhirlpoolWater.entrain(entity)) return;
            FreshwaterCurrent.replaceHorizontalWaterPush(entity, before);
        }
    }
}
