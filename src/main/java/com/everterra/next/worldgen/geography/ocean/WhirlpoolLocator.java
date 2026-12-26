package com.everterra.next.worldgen.geography.ocean;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Searches only the existing seeded whirlpool field; the cell bound proves distance order. */
final class WhirlpoolLocator {
    static final int MAX_DISTANCE = 32_768;
    private static final int CELL = OceanWhirlpools.CELL_SIZE;
    private final OceanWhirlpools whirlpools;
    private final double originX, originZ;
    private final OceanLocator.Bounds bounds;
    private final PriorityQueue<Cell> pending = new PriorityQueue<>(Comparator
            .comparingDouble(Cell::distanceSquared).thenComparingInt(Cell::x).thenComparingInt(Cell::z));
    private final PriorityQueue<OceanWhirlpools.Whirlpool> candidates;

    WhirlpoolLocator(OceanWhirlpools whirlpools, double originX, double originZ, OceanLocator.Bounds bounds) {
        this.whirlpools = whirlpools;
        this.originX = originX;
        this.originZ = originZ;
        this.bounds = bounds;
        candidates = new PriorityQueue<>(Comparator
                .comparingDouble((OceanWhirlpools.Whirlpool w) -> w.distanceSquared(originX, originZ))
                .thenComparingInt(OceanWhirlpools.Whirlpool::x).thenComparingInt(OceanWhirlpools.Whirlpool::z));
        int minX = Math.floorDiv((int) Math.floor(originX - MAX_DISTANCE), CELL);
        int maxX = Math.floorDiv((int) Math.floor(originX + MAX_DISTANCE), CELL);
        int minZ = Math.floorDiv((int) Math.floor(originZ - MAX_DISTANCE), CELL);
        int maxZ = Math.floorDiv((int) Math.floor(originZ + MAX_DISTANCE), CELL);
        for (int cz = minZ; cz <= maxZ; cz++) {
            for (int cx = minX; cx <= maxX; cx++) {
                int x = cx * CELL;
                int z = cz * CELL;
                double dx = axisDistance(originX, x + 0.5, x + CELL - 0.5);
                double dz = axisDistance(originZ, z + 0.5, z + CELL - 0.5);
                double distance = dx * dx + dz * dz;
                if (distance <= (double) MAX_DISTANCE * MAX_DISTANCE) {
                    pending.add(new Cell(x, z, distance));
                }
            }
        }
    }

    private static double axisDistance(double point, double lo, double hi) {
        return Math.max(0, Math.max(lo - point, point - hi));
    }

    // Only accessed by a single background task at a time. A candidate is emitted
    // after all cells that could possibly contain a nearer center have been sampled.
    OceanWhirlpools.Whirlpool next() {
        while (!pending.isEmpty() && (candidates.isEmpty()
                || pending.peek().distanceSquared() <= candidates.peek().distanceSquared(originX, originZ))) {
            var cell = pending.remove();
            var front = whirlpools.prepare(cell.x(), cell.z()).orElse(null);
            if (front != null && bounds.contains(front.x(), front.z())
                    && front.distanceSquared(originX, originZ) <= (double) MAX_DISTANCE * MAX_DISTANCE) {
                candidates.add(front);
            }
        }
        return candidates.poll();
    }

    CompletableFuture<OceanWhirlpools.Whirlpool> findVerified(ServerLevel level, TicketType ticket) {
        return CompletableFuture.supplyAsync(this::next, Util.backgroundExecutor())
                .thenComposeAsync(front -> front == null ? CompletableFuture.completedFuture(null)
                        : verify(level, ticket, front).thenCompose(active -> active != null
                                ? CompletableFuture.completedFuture(active) : findVerified(level, ticket)),
                        level.getServer());
    }

    private static CompletableFuture<OceanWhirlpools.Whirlpool> verify(
            ServerLevel level, TicketType ticket, OceanWhirlpools.Whirlpool front) {
        var chunks = level.getChunkSource();
        var requested = new ArrayList<ChunkPos>();
        var loads = new ArrayList<CompletableFuture<?>>();
        int radius = front.radius();
        for (int z = (front.z() - radius) >> 4; z <= (front.z() + radius) >> 4; z++) {
            for (int x = (front.x() - radius) >> 4; x <= (front.x() + radius) >> 4; x++) {
                var chunk = new ChunkPos(x, z);
                if (chunks.getChunkNow(x, z) == null) {
                    requested.add(chunk);
                    loads.add(chunks.addTicketAndLoadWithRadius(ticket, chunk, 0));
                }
            }
        }
        return CompletableFuture.allOf(loads.toArray(CompletableFuture[]::new))
                .orTimeout(60, TimeUnit.SECONDS)
                .thenApplyAsync(none -> OceanCurrentWorld.verifyWhirlpool(level, front), level.getServer())
                .whenCompleteAsync((none, failure) -> requested.forEach(chunk ->
                        chunks.removeTicketWithRadius(ticket, chunk, 0)), level.getServer());
    }

    private record Cell(int x, int z, double distanceSquared) {}
}