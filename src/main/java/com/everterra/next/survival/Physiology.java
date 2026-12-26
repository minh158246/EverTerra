package com.everterra.next.survival;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Normalized gameplay needs, advanced once per second of active play. */
public final class Physiology {
    public record State(double water, double heat, double fatigue) {
        public static final State RESTED = new State(1, 0.5, 0);
        private static final Codec<Double> UNIT = Codec.doubleRange(0, 1);
        public static final Codec<State> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UNIT.fieldOf("water").forGetter(State::water),
                UNIT.fieldOf("heat").forGetter(State::heat),
                UNIT.fieldOf("fatigue").forGetter(State::fatigue)
        ).apply(instance, State::new));
    }

    private Physiology() {}

    public static State advance(State state, double ambient, boolean sprinting, boolean wet, boolean resting) {
        double target = Math.clamp(ambient + (sprinting ? 0.10 : 0) - (wet ? 0.14 : 0), 0, 1);
        double heat = state.heat() + (target - state.heat()) * (wet ? 0.06 : 0.025);
        double water = Math.max(0, state.water() - (resting ? 0.00015
                : 0.00042 + (sprinting ? 0.001 : 0) + Math.max(0, heat - 0.6) * 0.002));
        double load = sprinting ? 0.006 : -0.002;
        double fatigue = Math.clamp(state.fatigue() + (resting ? -0.018
                : load + (water < 0.2 ? 0.004 : 0) + (heat < 0.18 || heat > 0.82 ? 0.003 : 0)), 0, 1);
        return new State(water, heat, fatigue);
    }

    public static State drink(State state) {
        return new State(Math.min(1, state.water() + 0.40), state.heat(), state.fatigue());
    }

    public static boolean strained(State state) {
        return state.water() < 0.16 || state.heat() < 0.14 || state.heat() > 0.86 || state.fatigue() > 0.85;
    }
}
