package com.everterra.next.client;

import com.everterra.next.mining.OlympianRangedCombat;
import com.everterra.next.mining.OlympianWeapons;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/** Consumes caster relic attack input even when the crosshair points at air. */
public final class OlympianRangedInput {
    private static LocalPlayer lastPlayer;
    private static long nextCast;
    private OlympianRangedInput() {}

    public static void register() {
        ClientPreAttackCallback.EVENT.register((client, player, clicks) -> {
            ItemStack stack = player.getMainHandItem();
            if (!OlympianRangedCombat.isRanged(stack)) return false;
            // A server without the channel cannot run this attack. Never send a
            // vanilla melee swing on behalf of a spell weapon in its place.
            if (!ClientPlayNetworking.canSend(OlympianRangedCombat.FirePayload.TYPE)) return true;
            if (lastPlayer != player) { lastPlayer = player; nextCast = 0; }
            if (client.level == null || client.gui.screen() != null || player.isSpectator()) return true;
            long now = client.level.getGameTime();
            if ((clicks > 0 || client.options.keyAttack.isDown()) && now >= nextCast) {
                nextCast = now + OlympianRangedCombat.cooldown(OlympianWeapons.kind(stack));
                ClientPlayNetworking.send(OlympianRangedCombat.FirePayload.INSTANCE);
            }
            return true;
        });
    }
}