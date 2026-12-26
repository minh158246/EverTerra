package com.everterra.next.worldgen.geography.hydrology;

import java.util.Objects;

/** Regional habitat and potential trophic support from terrain, water and climate. */
public final class FreshwaterEcology {
    private FreshwaterEcology() {}

    public enum Habitat {
        OCEAN, DRY_LAND, STREAM, RIVER, LAKE, FLOODPLAIN, MARSH, SWAMP, PEATLAND
    }

    /** Annual effective runoff and normalized growing-season climate inputs. */
    public record Climate(double runoffMillimeters, double warmth, double moisture) {
        public Climate {
            if (!Double.isFinite(runoffMillimeters) || runoffMillimeters < 0 || runoffMillimeters > 100_000
                    || !Double.isFinite(warmth) || warmth < 0 || warmth > 1
                    || !Double.isFinite(moisture) || moisture < 0 || moisture > 1) {
                throw new IllegalArgumentException("Invalid freshwater climate");
            }
        }
    }

    @FunctionalInterface
    public interface ClimateSampler {
        Climate sample(int blockX, int blockZ);
    }

    /** Relative support in [0, 1]. Guild scores model suitability rather than population. */
    public record FoodWeb(double producers, double grazers, double detritivores,
                          double smallPredators, double apexPredators) {}

    public record Ecosystem(Habitat habitat, FoodWeb foodWeb) {}

    static final Ecosystem OCEAN = empty(Habitat.OCEAN);
    private static final Ecosystem DRY = empty(Habitat.DRY_LAND);

    private static Ecosystem empty(Habitat habitat) {
        return new Ecosystem(habitat, new FoodWeb(0, 0, 0, 0, 0));
    }

    static boolean isChannel(Habitat habitat) {
        return habitat == Habitat.RIVER || habitat == Habitat.STREAM;
    }

    static Habitat aquatic(double fillDepth, double discharge, int contributingLandCells, Climate climate) {
        Objects.requireNonNull(climate);
        if (fillDepth >= 2.0 && climate.moisture() >= 0.35 && discharge > 0) {
            return Habitat.LAKE;
        }
        if (contributingLandCells >= 5 && discharge >= 20.0) {
            return Habitat.RIVER;
        }
        return contributingLandCells >= 2 && discharge >= 0.25 ? Habitat.STREAM : Habitat.DRY_LAND;
    }

    static Ecosystem classify(Habitat aquatic, double slope, boolean besideChannel, Climate climate) {
        Habitat habitat = aquatic;
        if (habitat == Habitat.DRY_LAND && slope <= 0.015) {
            if (climate.moisture() >= 0.8 && slope <= 0.005) {
                habitat = climate.warmth() < 0.35 ? Habitat.PEATLAND
                        : climate.warmth() >= 0.65 ? Habitat.SWAMP : Habitat.MARSH;
            } else if (besideChannel && climate.moisture() >= 0.55) {
                habitat = Habitat.FLOODPLAIN;
            }
        }
        if (habitat == Habitat.DRY_LAND) {
            return DRY;
        }
        double light = habitat == Habitat.SWAMP ? 0.65 : 1.0;
        double producers = light * (0.2 + 0.8 * climate.warmth()) * climate.moisture();
        double grazers = producers * 0.65;
        double detritivores = producers * (isChannel(habitat) ? 0.45 : 0.8);
        double smallPredators = (grazers + detritivores) * 0.35;
        double apexPredators = smallPredators * (habitat == Habitat.LAKE
                || habitat == Habitat.RIVER ? 0.55 : 0.25);
        return new Ecosystem(habitat,
                new FoodWeb(producers, grazers, detritivores, smallPredators, apexPredators));
    }
}