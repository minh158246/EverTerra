package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.coastal.ContinentalMarginGenerator;
import com.everterra.next.worldgen.geography.continental.ContinentalGenerator;
import com.everterra.next.worldgen.geography.ocean.OceanBasinGenerator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class AbyssalCoastalOutlierDiagnostics {

    private static final int GRID = 481;
    private static final int HALF = GRID / 2;
    private static final int STEP = 50_000;

    private AbyssalCoastalOutlierDiagnostics() {}

    public static void main(String[] args) {
        long[] seeds = {123456789L, 987654321L, 20261112L};

        System.out.println("========== ABYSSAL COASTAL OUTLIER DIAGNOSTICS ==========");

        for (long seed : seeds) {
            analyze(seed);
        }

        System.out.println("\nABYSSAL COASTAL OUTLIER DIAGNOSTICS: COMPLETE");
    }

    private static void analyze(long seed) {
        GeographyConfig config = GeographyConfig.defaults();
        GeographyEngine engine = new GeographyEngine(seed);

        OceanBasinGenerator ocean =
                new OceanBasinGenerator(engine.seeds().oceanSeed(), config);

        ContinentalGenerator continental =
                new ContinentalGenerator(engine.seeds().continentalSeed(), config);

        ContinentalMarginGenerator margin =
                new ContinentalMarginGenerator(config, continental);

        double[][] depth = new double[GRID][GRID];
        double[][] cont = new double[GRID][GRID];
        double[][] abyssal = new double[GRID][GRID];
        double[][] ridge = new double[GRID][GRID];
        double[][] trench = new double[GRID][GRID];
        boolean[][] valid = new boolean[GRID][GRID];

        for (int z = 0; z < GRID; z++) {
            for (int x = 0; x < GRID; x++) {
                int bx = (x - HALF) * STEP;
                int bz = (z - HALF) * STEP;

                var terrain = engine.sampleTerrain(bx, bz);
                var structure = ocean.sample(bx, bz);

                double d = -terrain.elevationMeters();
                double c = terrain.continentalness();

                if (!Double.isFinite(d) || !Double.isFinite(c)
                        || !Double.isFinite(structure.abyssalPlainFactor())
                        || !Double.isFinite(structure.ridgeFactor())
                        || !Double.isFinite(structure.trenchFactor())) {
                    continue;
                }

                depth[z][x] = d;
                cont[z][x] = c;
                abyssal[z][x] = structure.abyssalPlainFactor();
                ridge[z][x] = structure.ridgeFactor();
                trench[z][x] = structure.trenchFactor();
                valid[z][x] = true;
            }
        }

        List<Outlier> outliers = new ArrayList<>();

        for (int z = 1; z < GRID - 1; z++) {
            for (int x = 1; x < GRID - 1; x++) {
                boolean strict = true;
                double min = Double.POSITIVE_INFINITY;
                double max = Double.NEGATIVE_INFINITY;
                double maxCont = Double.NEGATIVE_INFINITY;

                for (int dz = -1; dz <= 1 && strict; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx;
                        int nz = z + dz;

                        if (!valid[nz][nx]
                                || cont[nz][nx] > -0.35
                                || abyssal[nz][nx] < 0.75
                                || ridge[nz][nx] >= 0.10
                                || trench[nz][nx] >= 0.10) {
                            strict = false;
                            break;
                        }

                        min = Math.min(min, depth[nz][nx]);
                        max = Math.max(max, depth[nz][nx]);
                        maxCont = Math.max(maxCont, cont[nz][nx]);
                    }
                }

                if (strict) {
                    outliers.add(new Outlier(
                            (x - HALF) * STEP,
                            (z - HALF) * STEP,
                            max - min,
                            min,
                            max,
                            cont[z][x]
                    ));
                }
            }
        }

        outliers.sort(
                Comparator.comparingDouble(Outlier::relief).reversed()
        );

        System.out.println("\n----- SEED " + seed + " -----");
        System.out.println("Top outliers: " + Math.min(12, outliers.size()));
        System.out.println(
                "X km | Z km | Relief | Actual depth | Margin distance | " +
                "Margin depth | Shelf | Slope | Rise | Center C"
        );

        for (int i = 0; i < Math.min(12, outliers.size()); i++) {
            Outlier o = outliers.get(i);

            var structure = ocean.sample(o.x, o.z);

            double basinDepthScale =
                    0.55 + structure.depthFactor() * 0.90;

            double abyssalFlattening =
                    structure.abyssalPlainFactor() * 0.30;

            double oceanDepthScale = basinDepthScale
                    + (1.0 - basinDepthScale) * abyssalFlattening;

            double deepOceanDepth = 2700.0 * oceanDepthScale;

            var marginSample = margin.sample(
                    o.x, o.z, o.centerCont, deepOceanDepth
            );

            System.out.printf(
                    "%5d | %5d | %7.2f | %12.2f | %14.2f | %12.2f | " +
                    "%.3f | %.3f | %.3f | %.3f%n",
                    o.x / 1000,
                    o.z / 1000,
                    o.relief,
                    (o.minDepth + o.maxDepth) * 0.5,
                    marginSample.coastalDistanceMeters(),
                    marginSample.depthMeters(),
                    marginSample.shelfFactor(),
                    marginSample.slopeFactor(),
                    marginSample.riseFactor(),
                    o.centerCont
            );

            if (i < 3) {
                System.out.println("  -- 3x3 WINDOW DETAILS --");
                System.out.println("  dx dz | Actual depth | Margin distance | Expected depth | Difference | C");

                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int bx = o.x + dx * STEP;
                        int bz = o.z + dz * STEP;

                        var cellTerrain = engine.sampleTerrain(bx, bz);
                        var cellOcean = ocean.sample(bx, bz);

                        double cellDepth = -cellTerrain.elevationMeters();
                        double cellC = cellTerrain.continentalness();

                        double depthScale =
                                0.55 + cellOcean.depthFactor() * 0.90;

                        double flattening =
                                cellOcean.abyssalPlainFactor() * 0.30;

                        double oceanScale = depthScale
                                + (1.0 - depthScale) * flattening;

                        double deepDepth = 2700.0 * oceanScale;

                        var cellMargin = margin.sample(
                                bx, bz, cellC, deepDepth
                        );

                        System.out.printf(
                                "  %2d %2d | %12.2f | %14.2f | %14.2f | %10.2f | %.3f%n",
                                dx, dz,
                                cellDepth,
                                cellMargin.coastalDistanceMeters(),
                                cellMargin.depthMeters(),
                                cellDepth - cellMargin.depthMeters(),
                                cellC
                        );
                    }
                }
            }
        }

        System.out.println("Invalid-free outlier count: " + outliers.size());
    }

    private record Outlier(
            int x, int z, double relief,
            double minDepth, double maxDepth,
            double centerCont
    ) {}
}