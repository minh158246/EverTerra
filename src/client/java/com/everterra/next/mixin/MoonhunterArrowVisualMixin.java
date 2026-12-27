package com.everterra.next.mixin;

import com.everterra.next.client.Moonhunter98Visual;
import com.everterra.next.mining.Moonhunter96;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Replaces only Artemis's cosmetic vanilla crit trail. Server crit flag and damage remain untouched. */
@Mixin(AbstractArrow.class)
abstract class MoonhunterArrowVisualMixin {
    @Redirect(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
    private void everterra$moonCrit(Level level,ParticleOptions particle,double x,double y,double z,double vx,double vy,double vz){
        AbstractArrow arrow=(AbstractArrow)(Object)this;
        if(particle==ParticleTypes.CRIT&&level.isClientSide()){
            var weapon=arrow.getWeaponItem();
            if(Moonhunter98Visual.trackedArrow(arrow.getId())||(weapon!=null&&weapon.is(Moonhunter96.BOW))
              ||(arrow.tickCount<=8&&arrow.getOwner() instanceof LivingEntity shooter&&(shooter.getMainHandItem().is(Moonhunter96.BOW)||shooter.getOffhandItem().is(Moonhunter96.BOW))))return;
        }
        level.addParticle(particle,x,y,z,vx,vy,vz);
    }
}
