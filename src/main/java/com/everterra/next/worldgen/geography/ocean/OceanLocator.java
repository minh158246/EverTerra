package com.everterra.next.worldgen.geography.ocean;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Narrows an ocean search in base terrain, then checks the real columns before reporting a site. */
final class OceanLocator {
    private static final int STEP = 512;
    private static final int MAX_DISTANCE = 32_768;
    private static final int RINGS = MAX_DISTANCE / STEP;
    private static final int REFINE_STEP = 64;
    private static final int OPEN_RADIUS = 64;
    private static final int MIN_WATER_DEPTH = 10;
    private static final int CANDIDATE_LIMIT = 8;
    private final OceanCirculation model;
    private final ChunkGenerator generator;
    private final RandomState randomState;
    private final LevelHeightAccessor height;
    private final BiomeResolver biomes;
    private final int sea;
    private final Bounds bounds;

    OceanLocator(OceanCirculation model, ChunkGenerator generator, RandomState randomState,
                 LevelHeightAccessor height, Bounds bounds) {
        this.model = model;
        this.generator = generator;
        this.randomState = randomState;
        this.height = height;
        this.biomes = generator.getBiomeSource().createUncachedResolver(randomState);
        this.sea = generator.getSeaLevel();
        this.bounds = bounds;
    }

    List<Site> find(int originX, int originZ) {
        var sites = new ArrayList<Site>(CANDIDATE_LIMIT + 1);
        for (int ring = 0; ring <= RINGS; ring++) {
            long minDistance = (long) ring * STEP * ring * STEP;
            if (sites.size() == CANDIDATE_LIMIT && minDistance >= sites.getLast().distanceSquared()) {
                break;
            }
            for (int z = -ring; z <= ring; z++) {
                for (int x = -ring; x <= ring; x++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != ring) {
                        continue;
                    }
                    var cutoff = sites.size() == CANDIDATE_LIMIT ? sites.getLast() : null;
                    var site = nearer(cutoff, originX, originZ, originX + x * STEP, originZ + z * STEP);
                    if (site != null && site != cutoff) {
                        sites.add(site);
                        sites.sort(Comparator.comparingLong(Site::distanceSquared));
                        if (sites.size() > CANDIDATE_LIMIT) sites.removeLast();
                    }
                }
            }
        }
        if (sites.isEmpty()) {
            return sites;
        }

        var nearest = sites.getFirst();
        var coarse = nearest.position();
        for (int z = -STEP; z <= STEP; z += REFINE_STEP) {
            for (int x = -STEP; x <= STEP; x += REFINE_STEP) {
                nearest = nearer(nearest, originX, originZ, coarse.getX() + x, coarse.getZ() + z);
            }
        }
        if (!nearest.equals(sites.getFirst()) && !sites.contains(nearest)) {
            sites.addFirst(nearest);
        }
        return sites;
    }

    static CompletableFuture<Site> verify(ServerLevel level, TicketType ticket, Iterator<Site> sites) {
        if (!sites.hasNext()) {
            return CompletableFuture.completedFuture(null);
        }
        var site = sites.next();
        return checkColumns(level, ticket, List.of(site.position()), site.position(), 1).thenCompose(center ->
                center ? checkColumns(level, ticket, surveyColumns(site.position()), site.position(), 7)
                        : CompletableFuture.completedFuture(false)).thenCompose(open ->
                open ? CompletableFuture.completedFuture(site) : verify(level, ticket, sites));
    }

    private static List<BlockPos> surveyColumns(BlockPos center) {
        var columns = new ArrayList<BlockPos>(9);
        for (int z = -OPEN_RADIUS; z <= OPEN_RADIUS; z += OPEN_RADIUS) {
            for (int x = -OPEN_RADIUS; x <= OPEN_RADIUS; x += OPEN_RADIUS) {
                columns.add(center.offset(x, 0, z));
            }
        }
        return columns;
    }

    private static CompletableFuture<Boolean> checkColumns(ServerLevel level, TicketType ticket, List<BlockPos> sites,
                                                           BlockPos center, int minimum) {
        var chunks = level.getChunkSource();
        var requested = new ArrayList<ChunkPos>();
        var pending = new ArrayList<CompletableFuture<?>>();
        for (var site : sites) {
            var chunk = new ChunkPos(site.getX() >> 4, site.getZ() >> 4);
            if (chunks.getChunkNow(chunk.x(), chunk.z()) == null) {
                requested.add(chunk);
                pending.add(chunks.addTicketAndLoadWithRadius(ticket, chunk, 0));
            }
        }
        return CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new)).orTimeout(25, TimeUnit.SECONDS)
                .handleAsync((unused, failure) -> {
                    try {
                        int seaLevel = level.getSeaLevel();
                        if (failure != null || !deepWater(level, center)
                                || !level.getBiome(center.atY(seaLevel - 1)).is(BiomeTags.IS_OCEAN)) {
                            return false;
                        }
                        return sites.stream().filter(site -> deepWater(level, site)).count() >= minimum;
                    } finally {
                        requested.forEach(chunk -> chunks.removeTicketWithRadius(ticket, chunk, 0));
                    }
                }, level.getServer());
    }

    private static boolean deepWater(ServerLevel level, BlockPos site) {
        var chunk = level.getChunkSource().getChunkNow(site.getX() >> 4, site.getZ() >> 4);
        if (chunk == null) {
            return false;
        }
        int seaLevel = level.getSeaLevel();
        var pos = site.mutable().setY(seaLevel);
        if (!chunk.getBlockState(pos).isAir()) {
            return false;
        }
        for (int y = seaLevel - 1; y >= seaLevel - MIN_WATER_DEPTH; y--) {
            if (!chunk.getFluidState(pos.setY(y)).is(FluidTags.WATER)) {
                return false;
            }
        }
        return true;
    }

    private Site nearer(Site nearest, int originX, int originZ, int x, int z) {
        long dx = (long) x - originX;
        long dz = (long) z - originZ;
        long distance = dx * dx + dz * dz;
        if (distance > (long) MAX_DISTANCE * MAX_DISTANCE
                || (nearest != null && distance >= nearest.distanceSquared()) || !bounds.contains(x, z)
                || model.depth(x, z) < 16 || model.sample(x + 0.5, z + 0.5).speed() < 0.018
                || !biomes.getNoiseBiome(x >> 2, (sea - 1) >> 2, z >> 2).is(BiomeTags.IS_OCEAN)
                || !openWater(x, z)) {
            return nearest;
        }
        return new Site(new BlockPos(x, Math.min(sea + 10, height.getMinY() + height.getHeight() - 2), z), distance);
    }

    private boolean openWater(int x, int z) {
        for (int dz = -OPEN_RADIUS; dz <= OPEN_RADIUS; dz += OPEN_RADIUS) {
            for (int dx = -OPEN_RADIUS; dx <= OPEN_RADIUS; dx += OPEN_RADIUS) {
                var column = generator.getBaseColumn(x + dx, z + dz, height, randomState);
                if (!column.getBlock(sea).isAir()) {
                    return false;
                }
                for (int y = sea - 1; y >= sea - MIN_WATER_DEPTH; y--) {
                    if (!column.getBlock(y).getFluidState().is(FluidTags.WATER)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    record Site(BlockPos position, long distanceSquared) {}

    record Bounds(double minX, double minZ, double maxX, double maxZ) {
        boolean contains(int x, int z) {
            return x + 0.5 >= minX && x + 0.5 < maxX && z + 0.5 >= minZ && z + 0.5 < maxZ;
        }
    }
}
