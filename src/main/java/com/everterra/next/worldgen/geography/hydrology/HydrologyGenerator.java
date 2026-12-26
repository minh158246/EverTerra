package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Climate;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Habitat;
import com.everterra.next.worldgen.geography.hydrology.HydrologyMap.Cell;
import com.everterra.next.worldgen.geography.hydrology.HydrologyMap.Outlet;

import java.util.Comparator;
import java.util.Objects;
import java.util.PriorityQueue;

public final class HydrologyGenerator {
    private static final int[] DX = {-1, 0, 1, -1, 1, -1, 0, 1};
    private static final int[] DZ = {-1, -1, -1, 0, 0, 1, 1, 1};
    private static final double SECONDS_PER_YEAR = 365.25 * 24 * 60 * 60;

    private HydrologyGenerator() {}

    @FunctionalInterface
    public interface TerrainSampler {
        Terrain sample(int blockX, int blockZ);
    }

    public record Terrain(double elevationMeters, boolean land) {
        public Terrain {
            if (!Double.isFinite(elevationMeters)) {
                throw new IllegalArgumentException("Elevation must be finite");
            }
        }
    }

    public static HydrologyMap generate(HydrologyRegion region, TerrainSampler terrainSampler,
                                        FreshwaterEcology.ClimateSampler climateSampler) {
        return generate(region, terrainSampler, climateSampler, 1.0, 1.0);
    }

    // Habitat rules can be calibrated to game terrain while retaining physical routing and discharge.
    static HydrologyMap generate(HydrologyRegion region, TerrainSampler terrainSampler,
                                 FreshwaterEcology.ClimateSampler climateSampler,
                                 double habitatDischargeScale, double habitatSlopeScale) {
        int count = region.cellCount();
        Terrain[] terrain = new Terrain[count];
        Climate[] climate = new Climate[count];
        double[] filled = new double[count];
        int[] receivers = new int[count];
        int[] order = new int[count];
        int[] rank = new int[count];
        boolean[] visited = new boolean[count];
        PriorityQueue<Integer> frontier = new PriorityQueue<>(
                Comparator.<Integer>comparingDouble(i -> terrain[i].land()
                        ? filled[i] : Double.NEGATIVE_INFINITY).thenComparingInt(i -> i));

        for (int i = 0; i < count; i++) {
            int x = region.blockX(i);
            int z = region.blockZ(i);
            terrain[i] = Objects.requireNonNull(terrainSampler.sample(x, z));
            filled[i] = terrain[i].elevationMeters();
            if (terrain[i].land()) {
                climate[i] = Objects.requireNonNull(climateSampler.sample(x, z));
            }
            if (!terrain[i].land() || region.onEdge(i)) {
                receivers[i] = -1;
                visited[i] = true;
                frontier.add(i);
            }
        }

        // Priority flood yields the minimum spill elevation and an acyclic fallback across flats.
        for (int position = 0; position < count; position++) {
            int cell = frontier.remove();
            order[position] = cell;
            rank[cell] = position;
            for (int direction = 0; direction < DX.length; direction++) {
                int next = neighbor(region, cell, direction);
                if (next >= 0 && !visited[next]) {
                    visited[next] = true;
                    if (terrain[cell].land()) {
                        filled[next] = Math.max(filled[next], filled[cell]);
                    }
                    receivers[next] = cell;
                    frontier.add(next);
                }
            }
        }

        int[] outlet = new int[count];
        int[] contributing = new int[count];
        double[] discharge = new double[count];
        double[] slopes = new double[count];
        double cellArea = (double) region.stepBlocks() * region.stepBlocks();
        for (int cell : order) {
            if (terrain[cell].land()) {
                double bestSlope = 0;
                for (int direction = 0; direction < DX.length; direction++) {
                    int next = neighbor(region, cell, direction);
                    if (next < 0) {
                        continue;
                    }
                    double distance = region.stepBlocks() * Math.hypot(DX[direction], DZ[direction]);
                    if (terrain[next].land()) {
                        slopes[cell] = Math.max(slopes[cell],
                                Math.abs(terrain[cell].elevationMeters() - terrain[next].elevationMeters()) / distance);
                    }
                    double drop = (filled[cell] - filled[next]) / distance;
                    if (receivers[cell] >= 0 && rank[next] < rank[cell] && drop > bestSlope) {
                        bestSlope = drop;
                        receivers[cell] = next;
                    }
                }
                contributing[cell] = 1;
                discharge[cell] = climate[cell].runoffMillimeters() / 1000 / SECONDS_PER_YEAR * cellArea;
            }
            int next = receivers[cell];
            outlet[cell] = next < 0 ? cell : outlet[next];
        }

        for (int i = count - 1; i >= 0; i--) {
            int cell = order[i];
            int next = receivers[cell];
            if (next >= 0) {
                contributing[next] += contributing[cell];
                discharge[next] += discharge[cell];
            }
        }

        Habitat[] aquatic = new Habitat[count];
        for (int i = 0; i < count; i++) {
            aquatic[i] = terrain[i].land() ? FreshwaterEcology.aquatic(
                    filled[i] - terrain[i].elevationMeters(), discharge[i] * habitatDischargeScale,
                    contributing[i], climate[i]) : Habitat.OCEAN;
        }
        Cell[] cells = new Cell[count];
        for (int i = 0; i < count; i++) {
            boolean besideChannel = false;
            for (int direction = 0; direction < DX.length; direction++) {
                int next = neighbor(region, i, direction);
                if (next >= 0 && FreshwaterEcology.isChannel(aquatic[next])) {
                    besideChannel = true;
                    break;
                }
            }
            var ecosystem = terrain[i].land()
                    ? FreshwaterEcology.classify(aquatic[i], slopes[i] * habitatSlopeScale, besideChannel, climate[i])
                    : FreshwaterEcology.OCEAN;
            cells[i] = new Cell(region.blockX(i), region.blockZ(i), terrain[i].elevationMeters(),
                    filled[i], receivers[i], outlet[i], terrain[outlet[i]].land()
                    ? Outlet.REGION_EDGE : Outlet.OCEAN, contributing[i], discharge[i], ecosystem);
        }
        return new HydrologyMap(region, cells);
    }

    private static int neighbor(HydrologyRegion region, int cell, int direction) {
        int column = cell % region.width() + DX[direction];
        int row = cell / region.width() + DZ[direction];
        return column < 0 || row < 0 || column >= region.width() || row >= region.height()
                ? -1 : row * region.width() + column;
    }
}
