package com.everterra.next.survival;

import com.mojang.serialization.JsonOps;

public final class PhysiologyDiagnostics {
    public static void main(String[] args) {
        var warm = Physiology.State.RESTED;
        for (int i = 0; i < 480; i++) {
            warm = Physiology.advance(warm, 0.9, true, false, false);
        }
        require(warm.water() < 0.16 && Physiology.strained(warm), "Hot sprinting produces strain");
        var hydrated = Physiology.drink(warm);
        require(hydrated.water() > warm.water() && hydrated.heat() == warm.heat(), "Water replenishes hydration");
        var resting = hydrated;
        for (int i = 0; i < 100; i++) {
            resting = Physiology.advance(resting, 0.5, false, false, true);
        }
        require(resting.fatigue() < hydrated.fatigue() && resting.heat() < hydrated.heat(), "Rest reduces strain");
        var wet = Physiology.advance(resting, 0.2, false, true, false);
        var dry = Physiology.advance(resting, 0.2, false, false, false);
        require(wet.heat() < dry.heat(), "Immersion increases cooling");
        var encoded = Physiology.State.CODEC.encodeStart(JsonOps.INSTANCE, wet).getOrThrow();
        require(wet.equals(Physiology.State.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow()), "Save round trip");
        System.out.println("PASS survival hydration, thermal load, fatigue recovery and persistence");
    }

    private static void require(boolean passed, String context) {
        if (!passed) throw new IllegalStateException(context);
    }
}
