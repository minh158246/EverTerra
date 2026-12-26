package com.everterra.next.mining;

/** Local ore continuity from observed adjacent ore blocks, in gameplay categories. */
public final class MineralAssessment {
    public enum Grade { ISOLATED, CONNECTED, DENSE }

    private MineralAssessment() {}

    public static Grade grade(int adjacent) {
        if (adjacent < 0 || adjacent > 6) throw new IllegalArgumentException("Expected 0 to 6 adjacent blocks");
        return adjacent >= 3 ? Grade.DENSE : adjacent > 0 ? Grade.CONNECTED : Grade.ISOLATED;
    }
}
