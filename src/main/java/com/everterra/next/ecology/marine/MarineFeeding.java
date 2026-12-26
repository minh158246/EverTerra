package com.everterra.next.ecology.marine;

/** Local feeding decisions, independent of entity movement and damage in Minecraft. */
final class MarineFeeding {
    enum Action { REST, PURSUE, FEED }

    static final double SEARCH_DISTANCE = 8;
    static final double FEED_DISTANCE = 2;
    static final int FEED_INTERVAL_TICKS = 200;

    private MarineFeeding() {}

    static Action decide(int availablePrey, double distanceSquared, boolean clearPath,
                         boolean inRefuge, long ticksSinceFeeding) {
        if (availablePrey < 3 || !clearPath || inRefuge || ticksSinceFeeding < FEED_INTERVAL_TICKS
                || distanceSquared > SEARCH_DISTANCE * SEARCH_DISTANCE) {
            return Action.REST;
        }
        return distanceSquared <= FEED_DISTANCE * FEED_DISTANCE ? Action.FEED : Action.PURSUE;
    }
}
