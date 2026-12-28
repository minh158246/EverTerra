package com.everterra.next.integration;

import com.everterra.next.ecology.simulation.AquaticSimulation;
import com.everterra.next.settlement.SettlementWorld;
import com.everterra.next.worlddata.WorldData;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** Presents a coherent observation without moving state out of its owning modules. */
public final class WorldSystem {
    private WorldSystem() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("overview").executes(command -> {
                            var source = command.getSource();
                            var level = source.getLevel();
                            var pos = BlockPos.containing(source.getPosition());
                            var environment = WorldData.observe(level, pos);
                            var address = environment.address();
                            var aquatic = com.everterra.next.ModuleRuntime.ocean() ? AquaticSimulation.observe(level, pos) : null;
                            int census = com.everterra.next.ModuleRuntime.world() ? SettlementWorld.census(level).size() : 0;
                            boolean scheduled = MinecraftIntegration.scheduledSimulationEnabled(level);
                            source.sendSuccess(() -> Component.literal("EverTerra overview, " + address.dimension().identifier()
                                    + " at tick " + environment.gameTick() + ", region (" + address.regionX()
                                    + ", " + address.regionZ() + "), chunk (" + address.chunk().x()
                                    + ", " + address.chunk().z() + "), local chunk "
                                    + (environment.block() == null ? "unloaded" : "loaded")
                                    + ", sea level " + environment.seaLevel()), false);
                            source.sendSuccess(() -> Component.literal((aquatic == null ? "Aquatic module off" : "Aquatic marine=" + aquatic.marine()
                                    + ", freshwater=" + aquatic.freshwater() + ", coastal salinity=" + aquatic.salinityLabel()
                                    + ", sediment gate=" + (aquatic.sedimentAllows() ? "open" : "closed"))
                                    + ", registered settlements=" + census
                                    + ", scheduled simulation=" + (scheduled ? "enabled" : "paused")
                                    + ", active optional packs=" + MinecraftIntegration.activePacks(level).size()), false);
                            return 1;
                        }))));
    }
}

