package com.everterra.next.agriculture;

import com.mojang.serialization.JsonOps;

public final class SoilDiagnostics {
    public static void main(String[] args) {
        var first = SoilModel.harvest(null, "wheat", 0);
        var repeated = SoilModel.harvest(first, "wheat", 0);
        var rotated = SoilModel.harvest(first, "carrots", 0);
        require(repeated.fertility() < rotated.fertility(), "Rotation leaves more fertility");
        require(SoilModel.fertilityAt(repeated, 60_000) > repeated.fertility(), "Fallow recovers soil");
        require(SoilModel.growthChance(1, 7, 0.75) > SoilModel.growthChance(1, 0, 0.75), "Moisture effect");
        require(SoilModel.growthChance(1, 7, 0.75) > SoilModel.growthChance(1, 7, 2.0), "Heat effect");
        var saved = SoilModel.Soil.CODEC.encodeStart(JsonOps.INSTANCE, rotated).getOrThrow();
        require(rotated.equals(SoilModel.Soil.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow()), "Save round trip");
        System.out.println("PASS soil rotation, fallow recovery, moisture, temperature and persistence");
    }

    private static void require(boolean passed, String context) {
        if (!passed) throw new IllegalStateException(context);
    }
}
