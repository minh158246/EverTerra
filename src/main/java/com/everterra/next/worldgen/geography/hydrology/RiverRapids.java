package com.everterra.next.worldgen.geography.hydrology;

/** Whitewater where a fast, shallow reach runs into a deeper pool. */
public final class RiverRapids {
    static final double MIN_SPEED = 0.055;

    private RiverRapids() {}

    public static double strength(int upstreamDepth, int poolDepth, double speed) {
        if (upstreamDepth < 1 || upstreamDepth > 2 || poolDepth < upstreamDepth + 2 || speed < MIN_SPEED) {
            return 0;
        }
        double constriction = Math.min(1, (poolDepth - upstreamDepth) / 4.0);
        double momentum = Math.clamp((speed - 0.04) / 0.105, 0, 1);
        return constriction * momentum * (upstreamDepth == 1 ? 1 : 0.78);
    }
}