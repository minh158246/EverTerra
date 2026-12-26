package com.everterra.next.mixin;
import com.everterra.next.mining.LightningAuraCarrier;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class LightningAuraCarrierMixin implements LightningAuraCarrier {
    @Unique private static final EntityDataAccessor<Integer> EVERTERRA_AURA=
        SynchedEntityData.defineId(Player.class,EntityDataSerializers.INT);
    @Inject(method="defineSynchedData",at=@At("TAIL"))
    private void everterra$define(SynchedEntityData.Builder b,CallbackInfo ci){b.define(EVERTERRA_AURA,0);}
    public int everterra$auraCounts(){return ((Player)(Object)this).getEntityData().get(EVERTERRA_AURA);}
    public void everterra$setAuraCounts(int packed){((Player)(Object)this).getEntityData().set(EVERTERRA_AURA,packed);}
}