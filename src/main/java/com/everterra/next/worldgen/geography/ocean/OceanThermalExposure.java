package com.everterra.next.worldgen.geography.ocean;

import com.everterra.next.worldgen.geography.ocean.OceanCirculation.ThermalBand;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;

import java.util.Map;
import java.util.WeakHashMap;

/** Tracks uninterrupted immersion in a hot or cold surface current. */
public final class OceanThermalExposure {
    public static final int TICK_INTERVAL = 10;
    private static final int BURN_DELAY = 60;
    private static final int BURN_INTERVAL = 40;
    private static final int CHILL_DELAY = 30;
    private static final int FREEZE_PER_STEP = 34;
    private static final Map<ServerPlayer, Exposure> EXPOSURES = new WeakHashMap<>();

    private OceanThermalExposure() {}

    public static void tick(ServerLevel level, long time) {
        if (!OceanCurrentWorld.enabled(level)) {
            return;
        }
        for (var player : level.players()) {
            update(level, player, time);
        }
    }

    private static void update(ServerLevel level, ServerPlayer player, long time) {
        if (!player.isAlive() || !player.isInWater() || player.isPassenger() || player.getAbilities().invulnerable) {
            EXPOSURES.remove(player);
            return;
        }
        var flow = OceanCurrentWorld.sampleWater(level, player.blockPosition(), false);
        var band = flow == null || flow.speed() < 0.008 ? ThermalBand.NEUTRAL : flow.band();
        if (band == ThermalBand.NEUTRAL) {
            EXPOSURES.remove(player);
            return;
        }

        var previous = EXPOSURES.get(player);
        int ticks = previous != null && previous.band() == band && time - previous.lastTick() == TICK_INTERVAL
                ? previous.ticks() + TICK_INTERVAL : TICK_INTERVAL;
        EXPOSURES.put(player, new Exposure(band, ticks, time));
        if (band == ThermalBand.WARM) {
            if (player.hasEffect(MobEffects.FIRE_RESISTANCE)) {
                return;
            }
            if (ticks == TICK_INTERVAL) {
                player.sendOverlayMessage(Component.translatable("message.everterra_next.current.warm"));
            }
            if (ticks >= BURN_DELAY && (ticks - BURN_DELAY) % BURN_INTERVAL == 0) {
                player.hurtServer(level, level.damageSources().onFire(), 2);
            }
        } else if (player.canFreeze()) {
            if (ticks == TICK_INTERVAL) {
                player.sendOverlayMessage(Component.translatable("message.everterra_next.current.cold"));
            }
            if (ticks >= CHILL_DELAY) {
                int limit = player.getTicksRequiredToFreeze();
                int current = Math.min(limit, player.getTicksFrozen() + FREEZE_PER_STEP);
                player.setTicksFrozen(current);
                if (current == limit && ticks % BURN_INTERVAL == 0) {
                    player.hurtServer(level, level.damageSources().freeze(), 1);
                }
            }
        }
    }

    private record Exposure(ThermalBand band, int ticks, long lastTick) {}
}
