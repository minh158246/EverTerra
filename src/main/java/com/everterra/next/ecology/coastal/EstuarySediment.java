package com.everterra.next.ecology.coastal;

import com.everterra.next.worldgen.geography.hydrology.RiverRunoff;

/** Dilutes suspended river sediment along a connected tidal path. */
public final class EstuarySediment {
    private EstuarySediment() {}

    public static double concentration(CoastalEcology.Sample coast, RiverRunoff.State runoff,
                                       double localSediment, CoastalTides.Phase tide) {
        if (coast == null || coast.habitat() != CoastalEcology.Habitat.ESTUARY) return 0;

        double travel = coast.riverDistance();
        double riverLoad = Math.clamp(0.08 + 0.87 * runoff.sediment() + 0.22 * runoff.runoff() + 0.35 * localSediment, 0, 1);
        double export = Math.clamp(0.50 - 0.50 * tide.rate(), 0, 1);
        double mixingLength = 4.0 + 4.0 * export + 11.0 * runoff.runoff() + 5.0 * runoff.runoff() * export;
        double edge = Math.clamp((21 - travel) / 5.0, 0, 1);
        return riverLoad * Math.exp(-travel / mixingLength) * edge * edge * (3 - 2 * edge);
    }
}