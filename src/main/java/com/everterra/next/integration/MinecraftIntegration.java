package com.everterra.next.integration;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;

import java.util.List;

/** The Minecraft-facing controls for EverTerra's scheduled systems. */
public final class MinecraftIntegration {
    public static final GameRule<Boolean> SIMULATION_TICKS = GameRuleBuilder.forBoolean(true)
            .category(GameRuleCategory.MISC)
            .buildAndRegister(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "simulation_ticks"));

    private MinecraftIntegration() {}

    public static boolean scheduledSimulationEnabled(ServerLevel level) {
        return level.getGameRules().get(SIMULATION_TICKS);
    }

    public static List<String> activePacks(ServerLevel level) {
        return level.getServer().getPackRepository().getSelectedIds().stream()
                .filter(id -> id.startsWith(EverTerraNext.MOD_ID + ":"))
                .sorted()
                .toList();
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("integration").executes(command -> {
                            var source = command.getSource();
                            var level = source.getLevel();
                            var packs = String.join(", ", activePacks(level));
                            source.sendSuccess(() -> Component.literal("EverTerra integration, scheduled simulation "
                                    + (scheduledSimulationEnabled(level) ? "enabled" : "paused")
                                    + ", active optional packs " + (packs.isEmpty() ? "none" : packs)), false);
                            return 1;
                        }))));
    }
}
