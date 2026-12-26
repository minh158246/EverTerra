package com.everterra.next.ecology.coastal;

import com.everterra.next.ecology.coastal.CoastalEcology.Cell;
import com.everterra.next.ecology.coastal.CoastalEcology.Step;

import java.util.Arrays;
import java.util.Random;

public final class CoastalReferenceDiagnostics {
    private static final int RADIUS = 20;
    private static final int SIDE = RADIUS * 2 + 1;
    private static final int UNREACHED = RADIUS + 1;

    private CoastalReferenceDiagnostics() {}

    public static void main(String[] args) {
        for (long seed : new long[]{42, 12345, 987654321}) {
            var random = new Random(seed);
            for (int trial = 0; trial < 64; trial++) {
                var water = new Cell[SIDE][SIDE];
                for (int z = 0; z < SIDE; z++) {
                    for (int x = 0; x < SIDE; x++) {
                        int percentile = random.nextInt(100);
                        water[z][x] = percentile < 28 ? Cell.LAND : percentile < 31 ? Cell.UNLOADED
                                : percentile < 35 && x < 12 ? Cell.RIVER
                                : percentile < 35 && x > 28 ? Cell.OCEAN : Cell.WATER;
                    }
                }
                water[RADIUS][RADIUS] = Cell.WATER;
                var distances = referenceDistances(water);
                double tide = random.nextDouble();
                CoastalEcology.WaterSlice slice = (x, z) -> water[z + RADIUS][x + RADIUS];
                var result = CoastalEcology.sample(slice, tide);
                String context = "seed " + seed + ", trial " + trial;
                require(result.equals(CoastalEcology.sample(slice, tide)), "Repeated sample: " + context);
                compare(water, distances, Cell.OCEAN, result.oceanDistance(), result.towardOcean(), context);
                compare(water, distances, Cell.RIVER, result.riverDistance(), result.towardRiver(), context);
                if (result.oceanDistance() >= 0 && result.riverDistance() >= 0) {
                    double salinity = result.salinityPpt();
                    require(salinity > 0 && salinity < 35, "Mixing range: " + context);
                    require(CoastalEcology.sample(slice, 0).salinityPpt() < CoastalEcology.sample(slice, 1).salinityPpt(),
                            "Tidal response: " + context);
                }
            }
        }
        System.out.println("PASS 192 seeded coastal slices against independent distance relaxation");
    }

    // Independent oracle: sweep the full grid until every reachable shortest path settles.
    private static int[][] referenceDistances(Cell[][] cells) {
        var distances = new int[SIDE][SIDE];
        for (var row : distances) Arrays.fill(row, UNREACHED);
        distances[RADIUS][RADIUS] = 0;
        boolean changed;
        do {
            changed = false;
            for (int z = 0; z < SIDE; z++) {
                for (int x = 0; x < SIDE; x++) {
                    if (cells[z][x] == Cell.LAND || cells[z][x] == Cell.UNLOADED) continue;
                    int shortest = distances[z][x];
                    if (x > 0) shortest = Math.min(shortest, distances[z][x - 1] + 1);
                    if (x + 1 < SIDE) shortest = Math.min(shortest, distances[z][x + 1] + 1);
                    if (z > 0) shortest = Math.min(shortest, distances[z - 1][x] + 1);
                    if (z + 1 < SIDE) shortest = Math.min(shortest, distances[z + 1][x] + 1);
                    changed |= shortest != distances[z][x];
                    distances[z][x] = shortest;
                }
            }
        } while (changed);
        return distances;
    }

    private static void compare(Cell[][] cells, int[][] distances, Cell target, int path, Step waypoint, String context) {
        int closest = UNREACHED;
        for (int z = 0; z < SIDE; z++) {
            for (int x = 0; x < SIDE; x++) {
                if (cells[z][x] == target) closest = Math.min(closest, distances[z][x]);
            }
        }
        int expected = closest == UNREACHED ? -1 : closest;
        require(expected == path, "Shortest path to " + target + ": " + context);
        if (expected > 0) {
            require(waypoint != null && distances[waypoint.dz() + RADIUS][waypoint.dx() + RADIUS] == Math.min(4, expected),
                    "Reachable waypoint to " + target + ": " + context);
        } else {
            require(waypoint == null, "Absent waypoint to " + target + ": " + context);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
