package com.everterra.next.simulation;

import com.everterra.next.integration.MinecraftIntegration;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Dispatches loaded-world simulation at game tick boundaries on the server thread. */
public final class SimulationScheduler {
    private static final Map<String, ScheduledJob> JOBS = new LinkedHashMap<>();

    private SimulationScheduler() {}

    public static void add(String name, int interval, Scope scope, Job job) {
        if (interval <= 0 || JOBS.putIfAbsent(name, new ScheduledJob(interval, scope, job)) != null) {
            throw new IllegalArgumentException("Invalid or duplicate simulation job: " + name);
        }
    }

    public static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(level -> {
            if (!level.tickRateManager().runsNormally() || !MinecraftIntegration.scheduledSimulationEnabled(level)) {
                return;
            }
            long now = gameTick(level);
            for (var job : JOBS.values()) {
                if (job.scope().includes(level) && now % job.interval() == 0) job.task().tick(level, now);
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("simulation").executes(command -> {
                            var source = command.getSource();
                            var level = source.getLevel();
                            long now = gameTick(level);
                            if (!MinecraftIntegration.scheduledSimulationEnabled(level)) {
                                source.sendSuccess(() -> Component.literal("Simulation game tick " + now
                                        + ", scheduled jobs paused."), false);
                                return 1;
                            }
                            String queue = JOBS.entrySet().stream()
                                    .filter(entry -> entry.getValue().scope().includes(level))
                                    .map(entry -> {
                                        int interval = entry.getValue().interval();
                                        long next = now + interval - Math.floorMod(now, interval);
                                        return entry.getKey() + "=" + next;
                                    })
                                    .collect(Collectors.joining(", "));
                            source.sendSuccess(() -> Component.literal("Simulation game tick " + now
                                    + ", next scheduled ticks " + queue), false);
                            return 1;
                        }))));
    }

    private static long gameTick(ServerLevel level) {
        // Minecraft persists game time separately from adjustable daylight time.
        return level.getGameTime();
    }

    public enum Scope {
        OVERWORLD,
        EACH_DIMENSION;

        boolean includes(ServerLevel level) {
            return this == EACH_DIMENSION || level.dimension().equals(Level.OVERWORLD);
        }
    }

    @FunctionalInterface
    public interface Job {
        void tick(ServerLevel level, long gameTick);
    }

    private record ScheduledJob(int interval, Scope scope, Job task) {}
}
