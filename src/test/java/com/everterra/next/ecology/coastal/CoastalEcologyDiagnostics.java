package com.everterra.next.ecology.coastal;

public final class CoastalEcologyDiagnostics {
    public static void main(String[] args) {
        require(CoastalEcology.sample((x, z) -> CoastalEcology.Cell.LAND, 0) == null, "Dry origin");
        require(CoastalEcology.sample((x, z) -> CoastalEcology.Cell.WATER, 0).salinityPpt() == 0, "Inland water");
        require(CoastalEcology.sample((x, z) -> CoastalEcology.Cell.OCEAN, 0).salinityPpt() == 35, "Ocean");
        require(CoastalEcology.sample((x, z) -> x == 1 ? CoastalEcology.Cell.UNLOADED : CoastalEcology.Cell.WATER, 0)
                .habitat() == CoastalEcology.Habitat.UNRESOLVED, "Unloaded boundary");
        var blocked = CoastalEcology.sample((x, z) -> x == 1 ? CoastalEcology.Cell.LAND
                : x < 1 ? CoastalEcology.Cell.RIVER : CoastalEcology.Cell.OCEAN, 0.5);
        require(blocked.habitat() == CoastalEcology.Habitat.INLAND_WATER, "Land barrier blocks marine mixing");
        for (int seam : new int[]{0, 16, -16}) {
            var upstream = at(seam - 4, seam, 0.5);
            var downstream = at(seam + 3, seam, 0.5);
            require(upstream.habitat() == CoastalEcology.Habitat.ESTUARY, "Connected estuary");
            require(upstream.salinityPpt() < downstream.salinityPpt(), "Salinity gradient across chunk border");
            require(upstream.towardOcean().dx() == 4 && downstream.towardRiver().dx() == -4,
                    "Each migration waypoint follows the water across the chunk border");
            require(at(seam - 4, seam, 0).salinityPpt() < at(seam - 4, seam, 1).salinityPpt(), "Tidal phase");
            require(upstream.equals(at(seam - 4, seam, 0.5)), "Deterministic at fixed phase");
        }
        require(blocked.towardOcean() == null, "No migration waypoint through a barrier");
        require(!CoastalWorld.allowsFreshwater(true, 5), "Brackish water prevents freshwater recruitment");
        require(CoastalWorld.allowsFreshwater(true, 0) && CoastalWorld.allowsFreshwater(true, Double.NaN),
                "Fresh and unresolved water preserve freshwater recruitment");
        require(CoastalWorld.allowsFreshwater(false, 35), "Marine pack remains opt-in");
        var nested = CoastalEcology.sample((x, z) -> {
            if (x == 1 && z == 0) {
                require(at(3, 0, 0.5).habitat() == CoastalEcology.Habitat.ESTUARY, "Nested survey");
            }
            return x == 2 ? CoastalEcology.Cell.OCEAN : CoastalEcology.Cell.WATER;
        }, 0.5);
        require(nested.oceanDistance() == 2 && nested.riverDistance() == -1,
                "Nested survey preserves the outer search");
        System.out.println("PASS coastal connectivity, salinity gradient, tide, blocked water and chunk seams");
    }

    private static CoastalEcology.Sample at(int origin, int seam, double tide) {
        return CoastalEcology.sample((x, z) -> {
            if (z != 0) return CoastalEcology.Cell.LAND;
            int worldX = origin + x;
            if (worldX <= seam - 8) return CoastalEcology.Cell.RIVER;
            return worldX >= seam + 8 ? CoastalEcology.Cell.OCEAN : CoastalEcology.Cell.WATER;
        }, tide);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
