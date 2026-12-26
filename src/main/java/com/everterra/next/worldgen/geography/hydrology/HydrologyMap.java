package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Ecosystem;

/** Immutable regional routing and ecosystem results. Basin IDs are outlet cell indexes. */
public final class HydrologyMap {
    public enum Outlet { OCEAN, REGION_EDGE }

    /** Downstream is -1 at an outlet. Discharge is annual mean in cubic meters per second. */
    public record Cell(int blockX, int blockZ, double elevationMeters, double filledMeters,
                       int downstream, int outletIndex, Outlet outlet, int contributingLandCells,
                       double discharge, Ecosystem ecosystem) {
        public double fillDepthMeters() {
            return filledMeters - elevationMeters;
        }
    }

    private final HydrologyRegion region;
    private final Cell[] cells;

    HydrologyMap(HydrologyRegion region, Cell[] cells) {
        this.region = region;
        this.cells = cells;
    }

    public HydrologyRegion region() {
        return region;
    }

    public Cell cell(int index) {
        return cells[index];
    }

    public Cell cell(int column, int row) {
        return cell(region.index(column, row));
    }
}