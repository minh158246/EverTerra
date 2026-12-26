package com.everterra.next.worlddata;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

public final class WorldDataCommand {
    private WorldDataCommand() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("world").executes(command -> {
                            var source = command.getSource();
                            var observation = WorldData.observe(source.getLevel(), BlockPos.containing(source.getPosition()));
                            var address = observation.address();
                            String block = observation.block() == null ? "unloaded"
                                    : BuiltInRegistries.BLOCK.getKey(observation.block().getBlock()).toString();
                            source.sendSuccess(() -> Component.literal("World " + address.dimension().identifier()
                                    + ", region (" + address.regionX() + ", " + address.regionZ() + ")"
                                    + ", chunk (" + address.chunk().x() + ", " + address.chunk().z() + ")"
                                    + ", block " + block + ", sea level " + observation.seaLevel()
                                    + ", tick " + observation.gameTick()), false);
                            return 1;
                        }))));
    }
}
