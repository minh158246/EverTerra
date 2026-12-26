package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.OceanBasinGenerator;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class OceanSpatialDiagnostics {

    private static final int GRID = 481;
    private static final int STEP = 50_000;
    private static final int HALF = GRID / 2;
    private static final double DEEP_LIMIT = -0.35;
    private static final double RIDGE_LIMIT = 0.50;
    private static final double TRENCH_LIMIT = 0.50;
    private static final int PROFILE_RADIUS_KM = 600;
    private static final int PROFILE_STEP_KM = 50;

    private OceanSpatialDiagnostics() {}

    public static void main(String[] args) {
        long[] seeds = {123456789L, 987654321L, 20261112L};

        System.out.println("========== OCEAN SPATIAL DIAGNOSTICS ==========");
        System.out.println("Grid: " + GRID + " x " + GRID);
        System.out.println("Spacing: " + STEP / 1000 + " km");

        for (long seed : seeds) {
            analyzeSeed(seed);
        }

        System.out.println("\nOCEAN SPATIAL DIAGNOSTICS: COMPLETE");
    }

    private static void analyzeSeed(long seed) {
        GeographyConfig config = GeographyConfig.defaults();
        GeographyEngine engine = new GeographyEngine(seed);
        OceanBasinGenerator ocean =
                new OceanBasinGenerator(engine.seeds().oceanSeed(), config);

        double[][] depth = new double[GRID][GRID];
        double[][] ridge = new double[GRID][GRID];
        double[][] trench = new double[GRID][GRID];
        double[][] abyssal = new double[GRID][GRID];

        boolean[][] deep = new boolean[GRID][GRID];
        boolean[][] ridgeMask = new boolean[GRID][GRID];
        boolean[][] trenchMask = new boolean[GRID][GRID];
        boolean[][] abyssalMask = new boolean[GRID][GRID];

        Stats abyssalDepth = new Stats();
        Stats abyssalLocalRelief = new Stats();
        Stats normalLocalRelief = new Stats();

        int invalid = 0;

        for (int z = 0; z < GRID; z++) {
            for (int x = 0; x < GRID; x++) {
                int bx = (x - HALF) * STEP;
                int bz = (z - HALF) * STEP;

                var terrain = engine.sampleTerrain(bx, bz);
                var structure = ocean.sample(bx, bz);

                double d = -terrain.elevationMeters();
                double r = structure.ridgeFactor();
                double t = structure.trenchFactor();
                double a = structure.abyssalPlainFactor();

                if (!Double.isFinite(d) || !Double.isFinite(r)
                        || !Double.isFinite(t) || !Double.isFinite(a)) {
                    invalid++;
                    continue;
                }

                depth[z][x] = d;
                ridge[z][x] = r;
                trench[z][x] = t;
                abyssal[z][x] = a;

                if (terrain.continentalness() <= DEEP_LIMIT) {
                    deep[z][x] = true;
                    ridgeMask[z][x] = r >= RIDGE_LIMIT;
                    trenchMask[z][x] = t >= TRENCH_LIMIT;
                    abyssalMask[z][x] = a >= 0.75 && r < 0.10 && t < 0.10;
                }
            }
        }

        System.out.println("\n----- SEED " + seed + " -----");

        Components ridgeComponents = components(ridgeMask);
        Components trenchComponents = components(trenchMask);

        printComponents("Ridge", ridgeComponents);
        printComponents("Trench", trenchComponents);

        int abyssalCount = 0;
        int normalCount = 0;

        for (int z = 1; z < GRID - 1; z++) {
            for (int x = 1; x < GRID - 1; x++) {
                if (!deep[z][x]) continue;

                boolean isAbyssal = abyssalMask[z][x];
                boolean isNormal = ridge[z][x] < 0.10 && trench[z][x] < 0.10;

                if (!isAbyssal && !isNormal) continue;

                double localMin = Double.POSITIVE_INFINITY;
                double localMax = Double.NEGATIVE_INFINITY;

                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (!deep[z + dz][x + dx]) continue;
                        double value = depth[z + dz][x + dx];
                        localMin = Math.min(localMin, value);
                        localMax = Math.max(localMax, value);
                    }
                }

                if (!Double.isFinite(localMin) || !Double.isFinite(localMax)) {
                    continue;
                }

                double relief = localMax - localMin;

                if (isAbyssal) {
                    abyssalDepth.add(depth[z][x]);
                    abyssalLocalRelief.add(relief);
                    abyssalCount++;
                } else if (isNormal) {
                    normalLocalRelief.add(relief);
                    normalCount++;
                }
            }
        }

        System.out.println("\n----- ABYSSAL PLAIN FLATNESS -----");
        System.out.printf("Abyssal samples: %d%n", abyssalCount);
        printStats("Abyssal depth", abyssalDepth);
        printStats("Abyssal local relief (3x3)", abyssalLocalRelief);
        printStats("Normal ocean local relief", normalLocalRelief);

        System.out.println("\n----- RIDGE CROSS-SECTION -----");
        printProfiles(engine, ridge, depth, deep, true);

        System.out.println("\n----- TRENCH CROSS-SECTION -----");
        printProfiles(engine, trench, depth, deep, false);

        System.out.println("\nInvalid samples: " + invalid);
        System.out.println("Seed validation: "
                + (invalid == 0 && ridgeComponents.count > 0
                && trenchComponents.count > 0 ? "PASS" : "CHECK"));
    }

    private static void printComponents(String name, Components c) {
        System.out.println("\n----- " + name.toUpperCase() + " CONTINUITY -----");
        System.out.println("Components: " + c.count);
        System.out.println("Active cells: " + c.activeCells);
        System.out.println("Largest component: " + c.largest);
        System.out.printf("Largest / active: %.2f%%%n",
                c.activeCells == 0 ? 0.0 : 100.0 * c.largest / c.activeCells);
        System.out.printf("Mean component size: %.2f%n",
                c.count == 0 ? 0.0 : (double) c.activeCells / c.count);
        System.out.println("Largest component X span: " + c.largestSpanX + " cells");
        System.out.println("Largest component Z span: " + c.largestSpanZ + " cells");
        System.out.printf("Largest component aspect ratio: %.2f%n",
                c.aspectRatio);
    }

    private static Components components(boolean[][] mask) {
        boolean[][] visited = new boolean[GRID][GRID];
        int[] dx = {1, -1, 0, 0};
        int[] dz = {0, 0, 1, -1};

        Components result = new Components();
        ArrayDeque<Integer> queue = new ArrayDeque<>();

        for (int z = 0; z < GRID; z++) {
            for (int x = 0; x < GRID; x++) {
                if (!mask[z][x]) continue;
                result.activeCells++;

                if (visited[z][x]) continue;

                result.count++;
                int size = 0;
                int minX = x, maxX = x, minZ = z, maxZ = z;

                visited[z][x] = true;
                queue.add(z * GRID + x);

                while (!queue.isEmpty()) {
                    int index = queue.removeFirst();
                    int cx = index % GRID;
                    int cz = index / GRID;

                    size++;
                    minX = Math.min(minX, cx);
                    maxX = Math.max(maxX, cx);
                    minZ = Math.min(minZ, cz);
                    maxZ = Math.max(maxZ, cz);

                    for (int i = 0; i < 4; i++) {
                        int nx = cx + dx[i];
                        int nz = cz + dz[i];

                        if (nx < 0 || nx >= GRID || nz < 0 || nz >= GRID
                                || visited[nz][nx] || !mask[nz][nx]) {
                            continue;
                        }

                        visited[nz][nx] = true;
                        queue.add(nz * GRID + nx);
                    }
                }

                if (size > result.largest) {
                    result.largest = size;
                    result.largestSpanX = maxX - minX + 1;
                    result.largestSpanZ = maxZ - minZ + 1;

                    int small = Math.min(result.largestSpanX, result.largestSpanZ);
                    int large = Math.max(result.largestSpanX, result.largestSpanZ);
                    result.aspectRatio = (double) large / Math.max(1, small);
                }
            }
        }

        return result;
    }

    private static void printProfiles(
            GeographyEngine engine,
            double[][] factor,
            double[][] depth,
            boolean[][] deep,
            boolean isRidge
    ) {
        List<Point> candidates = new ArrayList<>();

        for (int z = 2; z < GRID - 2; z++) {
            for (int x = 2; x < GRID - 2; x++) {
                if (!deep[z][x] || factor[z][x] < 0.65) continue;
                candidates.add(new Point(x, z, factor[z][x]));
            }
        }

        candidates.sort(Comparator.comparingDouble(Point::strength).reversed());

        List<Point> selected = new ArrayList<>();
        for (Point candidate : candidates) {
            boolean separated = true;

            for (Point existing : selected) {
                int dx = candidate.x - existing.x;
                int dz = candidate.z - existing.z;

                if (dx * dx + dz * dz < 64) {
                    separated = false;
                    break;
                }
            }

            if (separated) selected.add(candidate);
            if (selected.size() >= 12) break;
        }

        System.out.println("Selected cross-sections: " + selected.size());

        int steps = PROFILE_RADIUS_KM / PROFILE_STEP_KM;
        Stats[] profile = new Stats[steps * 2 + 1];

        for (int i = 0; i < profile.length; i++) {
            profile[i] = new Stats();
        }

        for (Point point : selected) {
            double gx = factor[point.z][point.x + 1]
                    - factor[point.z][point.x - 1];
            double gz = factor[point.z + 1][point.x]
                    - factor[point.z - 1][point.x];

            double length = Math.sqrt(gx * gx + gz * gz);
            if (length < 1.0e-8) continue;

            double nx = gx / length;
            double nz = gz / length;

            int centerX = (point.x - HALF) * STEP;
            int centerZ = (point.z - HALF) * STEP;

            for (int i = -steps; i <= steps; i++) {
                double offset = i * PROFILE_STEP_KM * 1000.0;

                int bx = (int) Math.round(centerX + nx * offset);
                int bz = (int) Math.round(centerZ + nz * offset);

                var terrain = engine.sampleTerrain(bx, bz);
                if (terrain.continentalness() > DEEP_LIMIT) continue;

                double d = -terrain.elevationMeters();
                if (Double.isFinite(d)) profile[i + steps].add(d);
            }
        }

        System.out.println("Offset km | Mean depth m | Samples");
        for (int i = 0; i < profile.length; i++) {
            int offset = (i - steps) * PROFILE_STEP_KM;
            Stats s = profile[i];

            if (s.count == 0) {
                System.out.printf("%9d | %12s | %d%n", offset, "N/A", 0);
            } else {
                System.out.printf("%9d | %12.2f | %d%n",
                        offset, s.mean(), s.count);
            }
        }

        Stats center = profile[steps];
        Stats edges = new Stats();

        for (int i = 0; i < profile.length; i++) {
            if (Math.abs(i - steps) >= steps - 2) {
                edges.merge(profile[i]);
            }
        }

        System.out.printf("Center mean: %.2f m%n", center.mean());
        System.out.printf("Outer profile mean: %.2f m%n", edges.mean());
        System.out.printf("Center - outer: %.2f m%n",
                center.mean() - edges.mean());
    }

    private record Point(int x, int z, double strength) {}

    private static final class Components {
        int count;
        int activeCells;
        int largest;
        int largestSpanX;
        int largestSpanZ;
        double aspectRatio;
    }

    private static final class Stats {
        int count;
        double sum;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;

        void add(double value) {
            count++;
            sum += value;
            min = Math.min(min, value);
            max = Math.max(max, value);
        }

        void merge(Stats other) {
            if (other.count == 0) return;
            count += other.count;
            sum += other.sum;
            min = Math.min(min, other.min);
            max = Math.max(max, other.max);
        }

        double mean() {
            return count == 0 ? 0.0 : sum / count;
        }
    }

    private static void printStats(String name, Stats s) {
        System.out.printf("%-36s count=%7d | mean=%9.2f m | range=%9.2f..%9.2f m%n",
                name, s.count, s.mean(),
                s.count == 0 ? 0.0 : s.min,
                s.count == 0 ? 0.0 : s.max);
    }
}