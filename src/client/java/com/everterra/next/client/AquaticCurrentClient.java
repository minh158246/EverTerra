package com.everterra.next.client;

import com.everterra.next.worldgen.geography.hydrology.AquaticCurrentPayload;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterCurrent;
import com.everterra.next.worldgen.geography.ocean.WhirlpoolWater;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;

final class AquaticCurrentClient {
    private static final int SAMPLE_LIFETIME = 6;
    private static AquaticCurrentPayload swimmerCurrent;
    private static ClientLevel sampleLevel;
    private static int remainingTicks;

    private AquaticCurrentClient() {}

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(AquaticCurrentPayload.TYPE, (current, context) -> {
            var player = context.player();
            if (current.entityId() == player.getId()) {
                swimmerCurrent = current;
                sampleLevel = context.client().level;
                remainingTicks = SAMPLE_LIFETIME;
            } else if (player.getVehicle() instanceof AbstractBoat boat && boat.getId() == current.entityId()
                    && boat.isLocalInstanceAuthoritative() && !boat.onGround() && !boat.isUnderWater()
                    && boat.blockPosition().distSqr(current.water()) <= 9 && !WhirlpoolWater.inVortex(boat)
                    && boat.level().getFluidState(current.water()).is(FluidTags.WATER)) {
                FreshwaterCurrent.pushBoat(boat, current.dx(), current.dz(), current.speed());
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            var player = client.player;
            if (swimmerCurrent == null || client.isPaused() || player == null || client.level != sampleLevel
                    || remainingTicks == 0 || swimmerCurrent.entityId() != player.getId() || !player.isInWater()
                    || player.isSpectator() || player.isPassenger() || player.getAbilities().flying || WhirlpoolWater.inVortex(player)
                    || player.blockPosition().distSqr(swimmerCurrent.water()) > 4
                    || !player.level().getFluidState(player.blockPosition()).is(FluidTags.WATER)) {
                swimmerCurrent = null;
                sampleLevel = null;
                FreshwaterCurrent.setClientSwimmer(null, null);
                return;
            }
            remainingTicks--;
            FreshwaterCurrent.setClientSwimmer(player, swimmerCurrent.water());
            FreshwaterCurrent.pushSwimmer(player, swimmerCurrent.dx(), swimmerCurrent.dz(), swimmerCurrent.speed());
        });
    }
}
