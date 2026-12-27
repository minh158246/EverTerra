package com.everterra.next.worldgen.geography.water;

import com.everterra.next.worlddata.WorldData;
import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.WeakHashMap;

public final class LakeSeicheWorld {
    public static final int TICK_INTERVAL = 20;
    private static final int GRID = 3;
    private static final int MAX_CELLS = 550;
    private static final long MAX_AGE = 5_100;
    private static final Map<ServerLevel, State> LEVELS = new WeakHashMap<>();

    private LakeSeicheWorld() {}

    public static void tick(ServerLevel level, long time) {
        if (!PlanetTerrainDensity.usesPlanetTerrain(level.getChunkSource().getGenerator())) return;

        var state = LEVELS.computeIfAbsent(level, unused -> new State());
        double rain = level.getRainLevel(1);
        double thunder = level.getThunderLevel(1);
        boolean driving = rain >= 0.74 && thunder >= 0.58;
        if (driving) {
            state.charge += (rain * thunder - state.charge) * 0.10;
            state.releasedAt = Long.MIN_VALUE;
        } else if (state.charge > 0) {
            if (state.charge >= 0.28) {
                state.releasedAt = time;
                state.stress = state.charge;
            }
            state.charge = 0;
        }
    }

    public static Flow sample(ServerLevel level, BlockPos pos) {
        var state = LEVELS.get(level);
        long time = level.getGameTime();
        if (state == null || state.releasedAt == Long.MIN_VALUE || time < state.releasedAt
                || time - state.releasedAt >= MAX_AGE) return Flow.STILL;

        if (WorldData.loadedChunk(level, pos) == null) return Flow.STILL;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - 1;
        var surface = pos.atY(y);
        if (Math.abs(y - pos.getY()) > 1 || openAt(level, surface) != Cell.WATER) return Flow.STILL;

        var cell = new BlockPos(Math.floorDiv(pos.getX(), GRID) * GRID + 1, surface.getY(),
                Math.floorDiv(pos.getZ(), GRID) * GRID + 1);
        var cached = state.basins.getIfPresent(cell);
        if (cached == null || time - cached.surveyedAt() >= 200 || cached.surveyedAt() > time) {
            if (time < state.nextSurvey && time >= state.nextSurvey - 12) return Flow.STILL;
            state.nextSurvey = time + 12;
            survey(level, state, cell, time);
            cached = state.basins.getIfPresent(cell);
        }
        var basin = cached == null ? null : cached.basin();
        if (basin == null || openAt(level, surface.offset(cell.getX() - pos.getX(), 0, 0)) != Cell.WATER
                && openAt(level, surface.offset(0, 0, cell.getZ() - pos.getZ())) != Cell.WATER) return Flow.STILL;

        var wind = SurfaceWaves.wind(level.getSeed(), basin.centerX(), basin.centerZ(), state.releasedAt, 1, 1);
        double stress = state.stress * (basin.eastWest() ? wind.dx() : wind.dz());
        double coordinate = basin.eastWest() ? pos.getX() : pos.getZ();
        var motion = LakeSeiche.sample(basin.length(), basin.depth(), (coordinate - basin.start()) / basin.length(),
                stress, time - state.releasedAt);
        return basin.eastWest()
                ? new Flow(motion.height(), motion.current(), 0, motion.period())
                : new Flow(motion.height(), 0, motion.current(), motion.period());
    }

    static void showRunup(ServerLevel level, ServerPlayer player, BlockPos water, Flow flow) {
        if (flow.height() < 0.055 || level.getRandom().nextDouble() > flow.height() * 0.55) return;
        if (level.getFluidState(water.below(3)).is(FluidTags.WATER)) return;
        for (var direction : Direction.Plane.HORIZONTAL) {
            var bank = water.relative(direction);
            if (openAt(level, bank) == Cell.DRY && level.getBlockState(bank).isCollisionShapeFullBlock(level, bank)) {
                if(player.blockPosition().distSqr(water)<22*22)
                    com.everterra.next.worldgen.WorldSounds.seiche(level,water,flow.height());
                level.sendParticles(player, ParticleTypes.SPLASH, false, false,
                        water.getX() + 0.5 + direction.getStepX() * 0.32,
                        water.getY() + 0.88 + flow.height(),
                        water.getZ() + 0.5 + direction.getStepZ() * 0.32, 2, 0.16, 0.04, 0.16, 0.07);
            }
        }
    }

    private static void survey(ServerLevel level, State state, BlockPos origin, long time) {
        var seen = new HashSet<BlockPos>();
        seen.add(origin);
        Basin basin = openAt(level, origin) == Cell.WATER ? traceBasin(level, origin, seen) : null;
        var value = new Survey(time, basin);
        for (var point : seen) state.basins.put(point, value);
    }

    private static Basin traceBasin(ServerLevel level, BlockPos origin, HashSet<BlockPos> seen) {
        var queue = new ArrayDeque<BlockPos>();
        queue.add(origin);
        int minX = origin.getX(), maxX = minX, minZ = origin.getZ(), maxZ = minZ;
        int totalDepth = 0;
        while (!queue.isEmpty()) {
            var point = queue.removeFirst();
            minX = Math.min(minX, point.getX());
            maxX = Math.max(maxX, point.getX());
            minZ = Math.min(minZ, point.getZ());
            maxZ = Math.max(maxZ, point.getZ());
            totalDepth += depth(level, point);
            for (var direction : Direction.Plane.HORIZONTAL) {
                var next = point.relative(direction, GRID);
                if (seen.contains(next)) continue;

                Cell cell = Cell.WATER;
                for (int step = 1; step <= GRID && cell == Cell.WATER; step++) {
                    cell = openAt(level, point.relative(direction, step));
                }
                if (cell == Cell.OUTSIDE) return null;
                if (cell == Cell.WATER) {
                    seen.add(next);
                    if (seen.size() > MAX_CELLS) return null;
                    queue.addLast(next);
                }
            }
        }
        int spanX = maxX - minX + GRID;
        int spanZ = maxZ - minZ + GRID;
        if (Math.min(spanX, spanZ) < Math.max(12, 0.20 * Math.max(spanX, spanZ))
                || Math.max(spanX, spanZ) < 24 || seen.size() < 30) return null;
        boolean eastWest = spanX >= spanZ;
        return new Basin(eastWest, eastWest ? minX - 1 : minZ - 1, Math.max(spanX, spanZ),
                (double) totalDepth / seen.size(), (minX + maxX) / 2, (minZ + maxZ) / 2);
    }

    private static int depth(ServerLevel level, BlockPos surface) {
        var chunk = WorldData.loadedChunk(level, surface);
        var point = surface.mutable();
        int count = 0;
        while (count < 24 && surface.getY() - count >= level.getMinY()
                && chunk.getFluidState(point.setY(surface.getY() - count)).is(FluidTags.WATER)) {
            count++;
        }
        return count;
    }

    private static Cell openAt(ServerLevel level, BlockPos pos) {
        var chunk = WorldData.loadedChunk(level, pos);
        if (chunk == null) return Cell.OUTSIDE;
        if (!chunk.getFluidState(pos).isSource() || !chunk.getFluidState(pos).is(FluidTags.WATER)
                || !chunk.getBlockState(pos.above()).isAir()) return Cell.DRY;
        return Math.abs(pos.getY() - (level.getSeaLevel() - 1)) <= 2 && level.getBiome(pos).is(BiomeTags.IS_OCEAN)
                ? Cell.OUTSIDE : Cell.WATER;
    }

    private enum Cell { DRY, WATER, OUTSIDE }

    public record Flow(double height, double vx, double vz, int period) {
        public static final Flow STILL = new Flow(0, 0, 0, 0);
        public double speed() { return Math.hypot(vx, vz); }
    }

    private record Basin(boolean eastWest, int start, int length, double depth, int centerX, int centerZ) {}
    private record Survey(long surveyedAt, Basin basin) {}

    private static final class State {
        private final Cache<BlockPos, Survey> basins = CacheBuilder.newBuilder().maximumSize(4096).build();
        private double charge;
        private double stress;
        private long releasedAt = Long.MIN_VALUE;
        private long nextSurvey = Long.MIN_VALUE;
    }
}