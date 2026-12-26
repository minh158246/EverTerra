package com.everterra.next.ecology.marine;

import com.everterra.next.EverTerraNext;
import com.everterra.next.ecology.coastal.CoastalEcology;
import com.everterra.next.ecology.coastal.CoastalWorld;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.animal.fish.Salmon;

/** Moves existing fish between connected nursery and marine habitat. */
final class SalmonMigration {
    private static final int RESIDENCE_TICKS = 6_000;
    private static final boolean TRACE = Boolean.getBoolean("everterra.marine.trace");

    record State(boolean towardOcean, long departAt) {
        static final Codec<State> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.BOOL.fieldOf("toward_ocean").forGetter(State::towardOcean),
                Codec.LONG.fieldOf("depart_at").forGetter(State::departAt)
        ).apply(instance, State::new));

        State arrive(long now) {
            return new State(!towardOcean, now + RESIDENCE_TICKS);
        }
    }

    private SalmonMigration() {}

    static int nurseryCapacity(double salinityPpt) {
        if (salinityPpt < 5 || salinityPpt > 25 || !Double.isFinite(salinityPpt)) {
            return 0;
        }
        return 2 + (int) (2 * (1 - Math.abs(salinityPpt - 15) / 10));
    }

    static boolean update(ServerLevel level, Salmon fish) {
        if (!fish.isAlive() || !fish.isInWater() || fish.hasCustomName() || fish.fromBucket()
                || !fish.entityTags().contains(MarineWorld.TAG)) {
            return false;
        }
        long now = level.getGameTime();
        var state = fish.getAttached(MarineWorld.SALMON_MIGRATION);
        if (state != null && now < state.departAt()) {
            return false;
        }
        var origin = fish.blockPosition();
        int y = level.getSeaLevel() - 2;
        if (Math.abs(origin.getY() - y) > 3) {
            return false;
        }
        var site = CoastalWorld.sample(level, origin.getX(), origin.getZ());
        if (site == null || site.habitat() != CoastalEcology.Habitat.ESTUARY) {
            return false;
        }
        if (state == null) {
            state = new State(site.oceanDistance() != 0, now);
            fish.setAttached(MarineWorld.SALMON_MIGRATION, state);
        }
        int distance = state.towardOcean() ? site.oceanDistance() : site.riverDistance();
        var step = state.towardOcean() ? site.towardOcean() : site.towardRiver();
        if (distance == 0) {
            arrive(fish, state, now);
            return true;
        }
        if (step == null) {
            return false;
        }
        var target = new BlockPos(origin.getX() + step.dx(), y, origin.getZ() + step.dz());
        if (distance == 1) {
            // Vanilla stops within reach of a node. Aim one node inside the new habitat when possible.
            var inner = target.offset(step.dx(), 0, step.dz());
            var destination = state.towardOcean() ? CoastalEcology.Cell.OCEAN : CoastalEcology.Cell.RIVER;
            if (CoastalWorld.cellAt(level, inner.getX(), y, inner.getZ()) == destination) {
                target = inner;
            } else if (fish.distanceToSqr(target.getX() + 0.5, y, target.getZ() + 0.5) < 1) {
                arrive(fish, state, now);
                return true;
            }
        }
        var chunk = level.getChunkSource().getChunkNow(target.getX() >> 4, target.getZ() >> 4);
        if (chunk == null || !chunk.getFluidState(target).is(FluidTags.WATER)) {
            return false;
        }
        boolean routed = fish.getNavigation().moveTo(target.getX() + 0.5, y, target.getZ() + 0.5, 1.15);
        if (TRACE && routed) {
            EverTerraNext.LOGGER.info("Salmon migration from {} toward {}", origin, target);
        }
        return routed;
    }

    private static void arrive(Salmon fish, State state, long now) {
        fish.setAttached(MarineWorld.SALMON_MIGRATION, state.arrive(now));
        if (TRACE) {
            EverTerraNext.LOGGER.info("Salmon arrived at {} ({})", fish.blockPosition(), state.towardOcean() ? "sea" : "river");
        }
    }
}
