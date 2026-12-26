package com.everterra.next.ecology.marine;

import com.everterra.next.worldgen.geography.terrain.ContinentalTerrainSample;

import java.util.Optional;

/** Static habitat and relative food-web support at a point in a marine column. */
public final class MarineEcology {
    private static final double SUNLIT_DEPTH = 200;

    public enum Habitat { SHELF, OPEN_OCEAN, DEEP_PELAGIC, DEEP_BENTHIC }

    /** The environment owns depth and the two normalized surface climate inputs. */
    public record Column(double depthMeters, double warmth, double nutrients) {
        public Column {
            if (!Double.isFinite(depthMeters) || depthMeters <= 0
                    || !(warmth >= 0 && warmth <= 1) || !(nutrients >= 0 && nutrients <= 1)) {
                throw new IllegalArgumentException("Invalid marine column");
            }
        }
    }

    public record Sample(Habitat habitat, double light, double producers, double detritus,
                         double grazers, double detritivores, double forage, double predators) {}

    private MarineEcology() {}

    public static Optional<Column> fromTerrain(ContinentalTerrainSample terrain, double warmth, double nutrients) {
        return terrain.continentalness() < 0 && terrain.elevationMeters() < 0
                ? Optional.of(new Column(-terrain.elevationMeters(), warmth, nutrients))
                : Optional.empty();
    }

    public static Sample sample(Column column, double depthBelowSurface) {
        if (!(depthBelowSurface >= 0 && depthBelowSurface <= column.depthMeters())) {
            throw new IllegalArgumentException("Sample outside marine column");
        }
        boolean sunlit = depthBelowSurface < SUNLIT_DEPTH;
        Habitat habitat = sunlit
                ? (column.depthMeters() <= SUNLIT_DEPTH ? Habitat.SHELF : Habitat.OPEN_OCEAN)
                : (column.depthMeters() - depthBelowSurface <= 20 ? Habitat.DEEP_BENTHIC : Habitat.DEEP_PELAGIC);
        double surfaceProduction = column.nutrients() * (0.55 + 0.45 * column.warmth());
        double light = sunlit ? Math.exp(-4.0 * depthBelowSurface / SUNLIT_DEPTH)
                * (1 - depthBelowSurface / SUNLIT_DEPTH) : 0;
        double producers = surfaceProduction * light;
        double detritus = surfaceProduction * 0.25 / (1 + depthBelowSurface / 250);
        double grazers = producers * 0.45;
        double detritivores = detritus * (habitat == Habitat.DEEP_BENTHIC ? 0.65 : 0.35);
        double forage = (grazers + detritivores) * 0.55;
        return new Sample(habitat, light, producers, detritus, grazers, detritivores, forage, forage * 0.25);
    }
}
