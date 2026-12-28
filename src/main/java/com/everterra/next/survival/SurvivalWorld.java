package com.everterra.next.survival;

import com.everterra.next.EverTerraNext;
import com.everterra.next.worldgen.geography.water.LakeWaterWorld;
import com.everterra.next.simulation.SimulationScheduler;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.biome.Biome;

import java.util.Locale;

public final class SurvivalWorld {
    private static final Identifier PACK = Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "survival");
    private static final TagKey<Biome> HOT = TagKey.create(Registries.BIOME,
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "hot"));
    static final AttachmentType<Physiology.State> NEEDS = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "survival_needs"), Physiology.State.CODEC);

    private SurvivalWorld() {}

    public static void register() {
        var mod = FabricLoader.getInstance().getModContainer(EverTerraNext.MOD_ID).orElseThrow();
        if (!ResourceLoader.registerBuiltinPack(PACK, mod, PackActivationType.NORMAL)) {
            throw new IllegalStateException("Survival data pack is missing");
        }
        SimulationScheduler.add("survival", 20, SimulationScheduler.Scope.EACH_DIMENSION, (level, tick) -> {
            if (active(level)) {
                for (var player : level.players()) {
                    update(player, tick);
                }
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra_survival").executes(command -> {
                            var source = command.getSource();
                            if (!(source.getEntity() instanceof ServerPlayer player) || !active(player.level())) {
                                source.sendFailure(Component.literal("Survival status requires a player and the survival pack."));
                                return 0;
                            }
                            source.sendSuccess(() -> status(state(player)), false);
                            return 1;
                        })));
    }

    private static boolean active(ServerLevel level) {
        return level.getServer().getPackRepository().getSelectedIds().contains(PACK.toString());
    }

    static Physiology.State state(ServerPlayer player) {
        return player.getAttachedOrElse(NEEDS, Physiology.State.RESTED);
    }

    static void update(ServerPlayer player, long tick) {
        if (player.isCreative() || player.isSpectator() || !player.isAlive()) {
            return;
        }
        var biome = player.level().getBiome(player.blockPosition());
        double ambient = Math.clamp(0.20 + biome.value().getBaseTemperature() * 0.38, 0.07, 0.90);
        if (biome.is(HOT)) {
            ambient = Math.max(ambient, 0.78);
        }
        if (com.everterra.next.ModuleRuntime.ocean() && player.isInWater()) {
            var lake = LakeWaterWorld.sample(player.level(), player.blockPosition(), false);
            if (lake != null) {
                double waterTemperature = lake.atY(player.blockPosition().getY()).temperatureCelsius();
                double lakeAmbient = Math.clamp(0.22 + waterTemperature * 0.020, 0.14, 0.90);
                ambient = 0.22 * ambient + 0.78 * lakeAmbient;
            }
        }
        var next = Physiology.advance(state(player), ambient, player.isSprinting(), player.isInWater(), player.isSleeping());
        player.setAttached(NEEDS, next);
        if (Physiology.strained(next)) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 45, 0, true, false));
            player.causeFoodExhaustion(0.025f);
            if (tick % 100 == 0) {
                player.sendOverlayMessage(status(next));
            }
        }
    }

    public static void drinkWater(ServerPlayer player) {
        if (active(player.level()) && !player.isCreative() && !player.isSpectator()) {
            var next = Physiology.drink(state(player));
            player.setAttached(NEEDS, next);
            player.sendOverlayMessage(status(next));
        }
    }

    private static Component status(Physiology.State state) {
        return Component.literal(String.format(Locale.ROOT, "Hydration %.0f%% · Heat %.0f%% · Fatigue %.0f%%",
                state.water() * 100, state.heat() * 100, state.fatigue() * 100));
    }
}

