package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.impact.SedimentWorld;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/** Stores the storm response independently from terrain and river routing. */
public final class RiverWeatherWorld {
    public static final int TICK_INTERVAL = 20;
    private static final Map<ServerLevel, RiverRunoff.State> STATES = new WeakHashMap<>();

    private RiverWeatherWorld() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("runoff").executes(call -> {
                            var source = call.getSource();
                            var level = source.getLevel();
                            var pos = BlockPos.containing(source.getPosition());
                            var response = sample(level, pos);
                            source.sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                                    "Storm runoff %.0f%%, river speed ×%.2f, suspended sediment %.0f%%.",
                                    response.runoff() * 100, response.speedMultiplier(),
                                    turbidity(level, pos, response) * 100)), false);
                            return 1;
                        }))));
    }

    public static void tick(ServerLevel level, long time) {
        double rain = level.getRainLevel(1);
        double thunder = level.getThunderLevel(1);
        double rainfall = Math.min(1, rain * (0.62 + 0.38 * thunder));
        STATES.put(level, RiverRunoff.advance(STATES.getOrDefault(level, RiverRunoff.CLEAR),
                rainfall, TICK_INTERVAL));
    }

    public static RiverRunoff.State sample(ServerLevel level, BlockPos pos) {
        var state = STATES.getOrDefault(level, RiverRunoff.CLEAR);
        if (!level.isLoaded(pos)) {
            return RiverRunoff.CLEAR;
        }
        if (state == RiverRunoff.CLEAR) {
            return state;
        }
        return level.getBiome(pos).value().hasPrecipitation() ? state : state.scaled(0.24);
    }

    public static double speed(ServerLevel level, BlockPos water, double base) {
        return Math.min(Math.max(0.16, base), base * sample(level, water).speedMultiplier());
    }

    public static float turbidity(ServerLevel level, BlockPos water, RiverRunoff.State state) {
        return (float) Math.clamp(state.sediment() + SedimentWorld.turbidity(level, water) * 0.45, 0, 1);
    }
}
