package com.everterra.next.ecology.marine;

public final class MarineFeedingDiagnostics {
    public static void main(String[] args) {
        check(3, 4, true, false, 200, MarineFeeding.Action.FEED);
        check(3, 9, true, false, 200, MarineFeeding.Action.PURSUE);
        check(2, 1, true, false, 300, MarineFeeding.Action.REST);
        check(3, 1, true, false, 199, MarineFeeding.Action.REST);
        check(3, 1, false, false, 300, MarineFeeding.Action.REST);
        check(3, 1, true, true, 300, MarineFeeding.Action.REST);
        check(3, 65, true, false, 300, MarineFeeding.Action.REST);
        System.out.println("PASS marine feeding distance, minimum prey, cooldown, line of sight and refuge");
    }

    private static void check(int prey, double distanceSquared, boolean visible, boolean refuge, long elapsed,
                              MarineFeeding.Action expected) {
        var actual = MarineFeeding.decide(prey, distanceSquared, visible, refuge, elapsed);
        if (actual != expected) {
            throw new IllegalStateException("Expected " + expected + ", got " + actual);
        }
    }
}
