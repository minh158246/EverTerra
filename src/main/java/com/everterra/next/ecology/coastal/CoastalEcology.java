package com.everterra.next.ecology.coastal;

import java.util.Arrays;

/** Estimates mixing along connected water paths on a horizontal slice. */
public final class CoastalEcology {
    public enum Cell { UNLOADED, LAND, WATER, OCEAN, RIVER }
    public enum Habitat { OPEN_OCEAN, COASTAL, ESTUARY, INLAND_WATER, UNRESOLVED }
    public record Step(int dx, int dz) {}
    public record Sample(Habitat habitat, double salinityPpt, int oceanDistance, int riverDistance,
                         Step towardOcean, Step towardRiver) {}

    @FunctionalInterface
    public interface WaterSlice {
        Cell sample(int x, int z);
    }

    private static final int RADIUS = 20;
    private static final int SIZE = 2 * RADIUS + 1;
    private static final int[] DX = {1, -1, 0, 0};
    private static final int[] DZ = {0, 0, 1, -1};
    private static final ThreadLocal<Search> SEARCH = ThreadLocal.withInitial(Search::new);

    private CoastalEcology() {}

    /** Returns null when the origin is not known to be water. */
    public static Sample sample(WaterSlice water, double tide) {
        if (!(tide >= 0 && tide <= 1)) {
            throw new IllegalArgumentException("Tide must be in [0, 1]");
        }
        var start = water.sample(0, 0);
        if (start == Cell.LAND || start == Cell.UNLOADED) {
            return null;
        }
        var reusable = SEARCH.get();
        // The public sampler may itself query a different water slice.
        if (reusable.inUse) return search(water, tide, start, new Search());
        reusable.inUse = true;
        try {
            return search(water, tide, start, reusable);
        } finally {
            reusable.inUse = false;
        }
    }

    private static Sample search(WaterSlice water, double tide, Cell start, Search workspace) {
        int center = RADIUS * SIZE + RADIUS;
        var cells = workspace.cells;
        var distance = workspace.distance;
        var parent = workspace.parent;
        var queue = workspace.queue;
        Arrays.fill(cells, null);
        int end = 1;
        queue[0] = center;
        cells[center] = start;
        distance[center] = 0;
        int ocean = -1, river = -1, shore = -1, oceanEnd = -1, riverEnd = -1;
        boolean incomplete = false;
        for (int head = 0; head < end; head++) {
            int index = queue[head];
            int x = index % SIZE, z = index / SIZE;
            int steps = distance[index];
            var cell = cells[index];
            if (cell == Cell.OCEAN && ocean < 0) {
                ocean = steps;
                oceanEnd = index;
            } else if (cell == Cell.RIVER && river < 0) {
                river = steps;
                riverEnd = index;
            }
            if (ocean >= 0 && river >= 0) {
                break;
            }
            if (steps == RADIUS) {
                continue;
            }
            for (int i = 0; i < DX.length; i++) {
                int nx = x + DX[i], nz = z + DZ[i];
                int next = nz * SIZE + nx;
                if (cells[next] != null) {
                    continue;
                }
                var neighbor = water.sample(nx - RADIUS, nz - RADIUS);
                cells[next] = neighbor;
                if (neighbor == Cell.UNLOADED) {
                    incomplete = true;
                } else if (neighbor == Cell.LAND) {
                    if (shore < 0) {
                        shore = steps + 1;
                    }
                } else {
                    distance[next] = steps + 1;
                    parent[next] = index;
                    queue[end++] = next;
                }
            }
        }
        if (ocean >= 0 && river >= 0) {
            double sea = (0.75 + tide * 0.5) / (ocean + 4);
            double fresh = 1.0 / (river + 4);
            return new Sample(Habitat.ESTUARY, 35 * sea / (sea + fresh), ocean, river,
                    waypoint(oceanEnd, distance, parent), waypoint(riverEnd, distance, parent));
        }
        if (ocean >= 0) {
            return new Sample(shore >= 0 && shore <= 6 ? Habitat.COASTAL : Habitat.OPEN_OCEAN, 35, ocean, river,
                    waypoint(oceanEnd, distance, parent), null);
        }
        return new Sample(incomplete ? Habitat.UNRESOLVED : Habitat.INLAND_WATER,
                incomplete ? Double.NaN : 0, ocean, river, null, waypoint(riverEnd, distance, parent));
    }

    private static Step waypoint(int endpoint, int[] distance, int[] parent) {
        if (endpoint < 0 || distance[endpoint] == 0) {
            return null;
        }
        while (distance[endpoint] > 4) {
            endpoint = parent[endpoint];
        }
        return new Step(endpoint % SIZE - RADIUS, endpoint / SIZE - RADIUS);
    }

    private static final class Search {
        final Cell[] cells = new Cell[SIZE * SIZE];
        final int[] distance = new int[SIZE * SIZE];
        final int[] parent = new int[SIZE * SIZE];
        final int[] queue = new int[SIZE * SIZE];
        boolean inUse;
    }
}
