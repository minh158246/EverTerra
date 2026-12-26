package com.everterra.next.ecology.marine;

import com.mojang.serialization.JsonOps;

public final class SalmonMigrationDiagnostics {
    public static void main(String[] args) {
        require(SalmonMigration.nurseryCapacity(0) == 0, "Freshwater outside estuary recruitment");
        require(SalmonMigration.nurseryCapacity(35) == 0, "Seawater outside estuary recruitment");
        require(SalmonMigration.nurseryCapacity(15) > SalmonMigration.nurseryCapacity(5), "Nursery density curve");
        var outbound = new SalmonMigration.State(true, 0);
        var marineResidence = outbound.arrive(120);
        require(!marineResidence.towardOcean() && marineResidence.departAt() > 120, "Ocean residence and return");
        var json = SalmonMigration.State.CODEC.encodeStart(JsonOps.INSTANCE, marineResidence).getOrThrow();
        require(SalmonMigration.State.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().equals(marineResidence),
                "Persistent migration state round trip");
        require(marineResidence.arrive(10_000).towardOcean(), "Next outbound migration");
        System.out.println("PASS salmon nursery capacity, phase changes and persistent migration state");
    }

    private static void require(boolean ok, String context) {
        if (!ok) throw new IllegalStateException(context);
    }
}
