package com.everterra.next.worldgen.geography.hydrology;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Guides floating entities through a bend using its connected downstream reach. */
final class RiverCurrentGuide {
    private static final double LOOK_AHEAD = 3.0;
    private static final double STEP = 0.5;
    private static final double[] BYPASS_TURNS = {0.45, -0.45, 0.75, -0.75, 1.04, -1.04};

    private RiverCurrentGuide() {}

    static Vec3 follow(double dx, double dz, double along, double nextX, double nextZ,
                       double towardCenterX, double towardCenterZ) {
        var direction = new Vec3(dx, 0, dz);
        var next = new Vec3(nextX, 0, nextZ).normalize();
        if (direction.dot(next) >= -0.2 && next.lengthSqr() > 0) {
            double turn = Mth.clamp((along - 0.72) / 0.28, 0, 1);
            direction = direction.lerp(next, turn * turn * (3 - 2 * turn)).normalize();
        }

        // Correct only the cross-channel offset, so the current never pulls back to the start.
        double offset = towardCenterX * -direction.z + towardCenterZ * direction.x;
        double lateral = Math.copySign(Mth.clamp((Math.abs(offset) - 2.0) * 0.07, 0, 0.25), offset);
        double bankCorrection = 1 - Mth.clamp((along - 0.80) / 0.20, 0, 1);
        return direction.add(-direction.z * lateral * bankCorrection, 0, direction.x * lateral * bankCorrection).normalize();
    }

    static Steering aroundObstacles(double dx, double dz, Channel channel) {
        double straight = wetSpan(dx, dz, channel);
        if (straight < 0 || straight >= LOOK_AHEAD) return new Steering(dx, dz, 1);

        double bestProgress = straight + 0.30;
        double bestX = dx;
        double bestZ = dz;
        double bestSpan = straight;
        for (double turn : BYPASS_TURNS) {
            double cos = Math.cos(turn), sin = Math.sin(turn);
            double x = dx * cos - dz * sin;
            double z = dz * cos + dx * sin;
            double wet = wetSpan(x, z, channel);
            double progress = wet * cos;
            if (wet > 0 && progress > bestProgress) {
                bestProgress = progress;
                bestSpan = wet;
                bestX = x;
                bestZ = z;
            }
        }
        if (bestX == dx && bestZ == dz) return new Steering(dx, dz, 0.35 + 0.65 * straight / LOOK_AHEAD);

        double bend = Math.clamp(1.20 - straight / LOOK_AHEAD, 0.35, 1);
        double x = dx * (1 - bend) + bestX * bend;
        double z = dz * (1 - bend) + bestZ * bend;
        double length = Math.hypot(x, z);
        return new Steering(x / length, z / length, 0.65 + 0.35 * bestSpan / LOOK_AHEAD);
    }

    private static double wetSpan(double dx, double dz, Channel channel) {
        for (double distance = STEP; distance <= LOOK_AHEAD; distance += STEP) {
            Cell cell = channel.at(dx * distance, dz * distance);
            if (cell == Cell.UNKNOWN) return -1;
            if (cell == Cell.BLOCKED) return distance - STEP;
        }
        return LOOK_AHEAD;
    }

    enum Cell { WATER, BLOCKED, UNKNOWN }

    @FunctionalInterface
    interface Channel {
        Cell at(double x, double z);
    }

    record Steering(double dx, double dz, double speedFactor) {}
}
