package com.everterra.next.agriculture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Farmland nutrient availability and rotation effects in normalized gameplay units. */
public final class SoilModel {
    public record Soil(double fertility, String lastCrop, long lastHarvest) {
        public static final Codec<Soil> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.doubleRange(0, 1).fieldOf("fertility").forGetter(Soil::fertility),
                Codec.STRING.fieldOf("last_crop").forGetter(Soil::lastCrop),
                Codec.LONG.fieldOf("last_harvest").forGetter(Soil::lastHarvest)
        ).apply(instance, Soil::new));
    }

    private SoilModel() {}

    public static double fertilityAt(Soil soil, long tick) {
        return soil == null ? 1 : Math.min(1, soil.fertility() + Math.max(0, tick - soil.lastHarvest()) / 120_000.0);
    }

    public static Soil harvest(Soil soil, String crop, long tick) {
        double delta = soil != null && crop.equals(soil.lastCrop()) ? -0.22 : -0.08;
        return new Soil(Math.max(0.08, fertilityAt(soil, tick) + delta), crop, tick);
    }

    public static double growthChance(double fertility, int moisture, double temperature) {
        double warmth = Math.clamp(1 - Math.max(0, Math.abs(temperature - 0.75) - 0.35) * 0.65, 0.2, 1);
        return (0.30 + 0.70 * fertility) * (0.55 + 0.45 * moisture / 7.0) * warmth;
    }
}
