package com.everterra.next.simulation;

import com.everterra.next.settlement.SettlementWorld;
import com.everterra.next.worlddata.WorldData;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

/** Computes settlement totals from the owner census without loading chunks or duplicating save state. */
public final class PopulationScale {
    private static final int PERIOD_TICKS = 200;
    private static final Map<ServerLevel, Snapshot> SNAPSHOTS = new IdentityHashMap<>();

    private PopulationScale() {}

    public static void register() {
        ServerLevelEvents.UNLOAD.register((server, level) -> SNAPSHOTS.remove(level));
        SimulationScheduler.add("population_scale", PERIOD_TICKS,
                SimulationScheduler.Scope.EACH_DIMENSION, PopulationScale::aggregate);
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("everterra")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("scale")
                                .then(Commands.literal("local").executes(command -> show(command.getSource(), false)))
                                .then(Commands.literal("regional").executes(command -> show(command.getSource(), true)))
                                .then(Commands.literal("global").executes(command -> showGlobal(command.getSource()))))));
    }

    private static void aggregate(ServerLevel level, long tick) {
        var census = SettlementWorld.census(level);
        if (census.isEmpty()) {
            SNAPSHOTS.put(level, new Snapshot(tick, Map.of(), Map.of(), Totals.EMPTY));
            return;
        }
        var chunks = new HashMap<ChunkPos, Totals>();
        var regions = new HashMap<Region, Totals>();
        var dimension = Totals.EMPTY;
        for (var site : census) {
            var address = WorldData.address(level.dimension(), site.position());
            var total = new Totals(1, site.loadedBell() ? 1 : 0, site.residents(), site.bread(), site.shortfall());
            chunks.merge(address.chunk(), total, Totals::plus);
            regions.merge(new Region(address.regionX(), address.regionZ()), total, Totals::plus);
            dimension = dimension.plus(total);
        }
        SNAPSHOTS.put(level, new Snapshot(tick, Map.copyOf(chunks), Map.copyOf(regions), dimension));
    }

    private static int show(CommandSourceStack source, boolean regional) {
        var level = source.getLevel();
        var address = WorldData.address(level.dimension(), BlockPos.containing(source.getPosition()));
        var snapshot = SNAPSHOTS.get(level);
        if (snapshot == null) {
            source.sendFailure(Component.literal("The first population snapshot is pending."));
            return 0;
        }
        Totals totals;
        String scope;
        if (regional) {
            var region = new Region(address.regionX(), address.regionZ());
            scope = "region (" + region.x() + ", " + region.z() + ")";
            totals = snapshot.regions().getOrDefault(region, Totals.EMPTY);
        } else {
            scope = "chunk (" + address.chunk().x() + ", " + address.chunk().z() + ")";
            totals = snapshot.chunks().getOrDefault(address.chunk(), Totals.EMPTY);
        }
        return report(source, scope, totals, snapshot.tick());
    }

    private static int showGlobal(CommandSourceStack source) {
        var totals = Totals.EMPTY;
        long oldestTick = Long.MAX_VALUE;
        for (var level : source.getServer().getAllLevels()) {
            var snapshot = SNAPSHOTS.get(level);
            if (snapshot == null) continue;
            totals = totals.plus(snapshot.dimension());
            oldestTick = Math.min(oldestTick, snapshot.tick());
        }
        if (oldestTick == Long.MAX_VALUE) {
            source.sendFailure(Component.literal("The first population snapshot is pending."));
            return 0;
        }
        return report(source, "global", totals, oldestTick);
    }

    private static int report(CommandSourceStack source, String scope, Totals totals, long tick) {
        source.sendSuccess(() -> Component.literal("Scale " + scope + " at tick " + tick
                + ", sites " + totals.sites() + ", loaded bells " + totals.loaded()
                + ", last census " + totals.residents() + ", bread " + totals.bread()
                + ", last shortfall " + totals.shortfall()), false);
        return totals.sites();
    }

    private record Region(int x, int z) {}

    private record Snapshot(long tick, Map<ChunkPos, Totals> chunks, Map<Region, Totals> regions, Totals dimension) {}

    private record Totals(int sites, int loaded, long residents, long bread, long shortfall) {
        static final Totals EMPTY = new Totals(0, 0, 0, 0, 0);

        Totals plus(Totals other) {
            return new Totals(sites + other.sites, loaded + other.loaded, residents + other.residents,
                    bread + other.bread, shortfall + other.shortfall);
        }
    }
}
