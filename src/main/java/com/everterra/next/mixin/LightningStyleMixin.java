package com.everterra.next.mixin;
import com.everterra.next.mining.LightningStyle;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightningBolt.class)
abstract class LightningStyleMixin implements LightningStyle {
    @Unique private static final EntityDataAccessor<Boolean> EVERTERRA_ARCANE =
        SynchedEntityData.defineId(LightningBolt.class,EntityDataSerializers.BOOLEAN);
    @Unique private static final EntityDataAccessor<Integer> EVERTERRA_STORM_STRENGTH=SynchedEntityData.defineId(LightningBolt.class,EntityDataSerializers.INT);
    @Shadow private int life;
    @Inject(method="defineSynchedData",at=@At("TAIL"))
    private void everterra$defineStyle(SynchedEntityData.Builder builder, CallbackInfo ci) {
        builder.define(EVERTERRA_ARCANE,false);builder.define(EVERTERRA_STORM_STRENGTH,0);
    }
    @Override public boolean everterra$isArcane(){return ((LightningBolt)(Object)this).getEntityData().get(EVERTERRA_ARCANE);}
    @Override public void everterra$setArcane(boolean arcane){((LightningBolt)(Object)this).getEntityData().set(EVERTERRA_ARCANE,arcane);}
    @Override public int everterra$flashLife(){return life;}
    @Override public int everterra$stormStrength(){return ((LightningBolt)(Object)this).getEntityData().get(EVERTERRA_STORM_STRENGTH);}
    @Override public void everterra$setStormStrength(int strength){((LightningBolt)(Object)this).getEntityData().set(EVERTERRA_STORM_STRENGTH,Math.clamp(strength,0,2));}
}