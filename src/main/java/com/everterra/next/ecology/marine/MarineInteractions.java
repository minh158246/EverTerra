package com.everterra.next.ecology.marine;

import com.everterra.next.EverTerraNext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.dolphin.Dolphin;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.Comparator;
import java.util.Set;

/** Applies feeding to marine recruits while keeping native entity navigation and damage. */
final class MarineInteractions {
    private static final Set<EntityType<?>> PREY = Set.of(
            EntityTypes.COD, EntityTypes.TROPICAL_FISH, EntityTypes.SQUID, EntityTypes.GLOW_SQUID);
    private static final boolean TRACE = Boolean.getBoolean("everterra.marine.trace");

    private MarineInteractions() {}

    static MarineFeeding.Action hunt(ServerLevel level, Dolphin dolphin) {
        if (!managed(dolphin) || dolphin.isBaby()) {
            return MarineFeeding.Action.REST;
        }
        long now = level.getGameTime();
        long elapsed = now - dolphin.getAttachedOrElse(
                MarineWorld.LAST_FEED, now - MarineFeeding.FEED_INTERVAL_TICKS);
        if (elapsed < MarineFeeding.FEED_INTERVAL_TICKS) {
            return MarineFeeding.Action.REST;
        }
        AABB search = dolphin.getBoundingBox().inflate(MarineFeeding.SEARCH_DISTANCE);
        var prey = level.getEntitiesOfClass(Mob.class, search,
                mob -> managed(mob) && PREY.contains(mob.getType())
                        && (!(mob instanceof AbstractFish fish) || !fish.fromBucket())
                        && dolphin.distanceToSqr(mob) <= MarineFeeding.SEARCH_DISTANCE * MarineFeeding.SEARCH_DISTANCE);
        var target = prey.stream().filter(mob -> !inRefuge(level, mob) && dolphin.hasLineOfSight(mob))
                .min(Comparator.comparingDouble(dolphin::distanceToSqr)).orElse(null);
        if (target == null) {
            return MarineFeeding.Action.REST;
        }
        var action = MarineFeeding.decide(prey.size(), dolphin.distanceToSqr(target), true, false, elapsed);
        if (action == MarineFeeding.Action.PURSUE) {
            dolphin.getNavigation().moveTo(target, 1.1);
        } else if (action == MarineFeeding.Action.FEED) {
            if (!target.hurtServer(level, level.damageSources().mobAttack(dolphin), 2)) {
                return MarineFeeding.Action.REST;
            }
            dolphin.setAttached(MarineWorld.LAST_FEED, now);
            if (!target.isAlive()) {
                dolphin.heal(1);
            }
            if (TRACE) {
                EverTerraNext.LOGGER.info("Marine feeding seed={} prey={} health={}",
                        level.getSeed(), target.getType(), target.getHealth());
            }
        }
        return action;
    }

    private static boolean managed(Mob mob) {
        return mob.isAlive() && mob.isInWater() && !mob.hasCustomName() && mob.entityTags().contains(MarineWorld.TAG);
    }

    private static boolean inRefuge(ServerLevel level, Mob mob) {
        var origin = mob.blockPosition();
        for (int dy = -1; dy <= 0; dy++) {
            var block = level.getBlockState(origin.offset(0, dy, 0));
            if (block.is(Blocks.SEAGRASS) || block.is(Blocks.TALL_SEAGRASS) || block.is(Blocks.KELP)
                    || block.is(Blocks.KELP_PLANT)) {
                return true;
            }
        }
        return false;
    }
}
