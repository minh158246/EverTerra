package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.GeographyEngine;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.util.Locale;

public final class ContinentalTerrainDiagnostics {

    private static final int WIDTH = 1201;
    private static final int HEIGHT = 601;
    private static final int STEP = 100_000;

    private static final long[] SEEDS = {
            123456789L,
            987654321L,
            20261112L
    };

    private ContinentalTerrainDiagnostics() {
    }

    public static void main(String[] args) throws Exception {
        Locale.setDefault(Locale.ROOT);

        File output = new File("continental-terrain-reworked");
        if (!output.exists() && !output.mkdirs()) {
            throw new IllegalStateException("Cannot create output directory");
        }

        File csv = new File(output, "terrain-summary.csv");

        try (PrintWriter writer = new PrintWriter(new FileWriter(csv))) {
            writer.println(
                    "seed,min_elevation,max_elevation,mean_land,mean_ocean,"
                    + "land_percent,ocean_percent,plains_percent,hills_percent,"
                    + "mountains_percent,plateaus_percent,basins_percent,"
                    + "mean_land_slope_degrees,mean_land_roughness_m"
            );

            File regionalCsv = new File(output, "regional-summary.csv");
            if (regionalCsv.exists() && !regionalCsv.delete()) {
                throw new IllegalStateException("Cannot reset regional summary");
            }

            try (PrintWriter regionalHeader = new PrintWriter(
                    new FileWriter(regionalCsv)
            )) {
                regionalHeader.println(
                        "seed,center_x,center_z,region_width_km,step_km,"
                        + "min_land_elevation,max_land_elevation,land_percent,"
                        + "plains_percent,hills_percent,mountains_percent,"
                        + "plateaus_percent,basins_percent,mean_slope_degrees,"
                        + "max_slope_degrees,p90_slope_degrees,p95_slope_degrees,"
                        + "slope_under_1_percent,slope_1_to_4_5_percent,"
                        + "slope_4_5_to_10_percent,slope_10_to_17_percent,"
                        + "slope_over_17_percent,mean_roughness_m"
                );
            }

            for (long seed : SEEDS) {
                analyzeSeed(seed, output, writer);
                analyzeRegionalSeed(seed, output);
            }
        }

        checkDeterminism();
        checkSeedVariation();

        System.out.println();
        System.out.println("Output: " + output.getAbsolutePath());
        System.out.println("Created: terrain-summary.csv and 3 PNG maps");
    }

    private static void analyzeSeed(
            long seed, File output, PrintWriter writer
    ) throws Exception {
        GeographyEngine engine = new GeographyEngine(seed);
        BufferedImage image = new BufferedImage(
                WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB
        );

        double[][] elevations = new double[HEIGHT][WIDTH];
        ContinentalTerrainSample[][] samples =
                new ContinentalTerrainSample[HEIGHT][WIDTH];

        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        double landSum = 0.0;
        double oceanSum = 0.0;
        long landCount = 0;
        long oceanCount = 0;

        for (int z = 0; z < HEIGHT; z++) {
            int blockZ = (z - HEIGHT / 2) * STEP;

            for (int x = 0; x < WIDTH; x++) {
                int blockX = (x - WIDTH / 2) * STEP;
                ContinentalTerrainSample sample =
                        engine.sampleTerrain(blockX, blockZ);

                samples[z][x] = sample;
                double elevation = sample.elevationMeters();
                elevations[z][x] = elevation;

                min = Math.min(min, elevation);
                max = Math.max(max, elevation);

                if (sample.continentalness() >= 0.0) {
                    landCount++;
                    landSum += elevation;
                } else {
                    oceanCount++;
                    oceanSum += elevation;
                }
                image.setRGB(x, z, colorFor(sample));
            }
        }

        long[] classes = new long[5]; // plains, hills, mountains, plateaus, basins
        double slopeSum = 0.0;
        double roughnessSum = 0.0;
        long measuredLand = 0;

        // Derive slope and local roughness from neighboring samples.
        // This keeps per-coordinate production sampling inexpensive.
        for (int z = 1; z < HEIGHT - 1; z++) {
            for (int x = 1; x < WIDTH - 1; x++) {
                ContinentalTerrainSample sample = samples[z][x];
                if (sample.continentalness() < 0.0) {
                    continue;
                }

                double left = elevations[z][x - 1];
                double right = elevations[z][x + 1];
                double up = elevations[z - 1][x];
                double down = elevations[z + 1][x];

                double dx = (right - left) / (2.0 * STEP);
                double dz = (down - up) / (2.0 * STEP);
                double slope = Math.toDegrees(
                        Math.atan(Math.sqrt(dx * dx + dz * dz))
                );

                double mean = 0.0;
                double[] neighbors = {
                        left, right, up, down,
                        elevations[z - 1][x - 1],
                        elevations[z - 1][x + 1],
                        elevations[z + 1][x - 1],
                        elevations[z + 1][x + 1]
                };
                for (double value : neighbors) mean += value;
                mean /= neighbors.length;

                double variance = 0.0;
                for (double value : neighbors) {
                    double delta = value - mean;
                    variance += delta * delta;
                }
                double roughness = Math.sqrt(variance / neighbors.length);

                slopeSum += slope;
                roughnessSum += roughness;
                measuredLand++;

                int category = classify(sample, slope);
                classes[category]++;
            }
        }

        long total = (long) WIDTH * HEIGHT;
        double meanLand = landCount == 0 ? 0.0 : landSum / landCount;
        double meanOcean = oceanCount == 0 ? 0.0 : oceanSum / oceanCount;

        String filename = "terrain_seed_" + seed + ".png";
        ImageIO.write(image, "png", new File(output, filename));

        writer.printf(
                "%d,%.2f,%.2f,%.2f,%.2f,%.3f,%.3f,"
                        + "%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.2f%n",
                seed, min, max, meanLand, meanOcean,
                percent(landCount, total), percent(oceanCount, total),
                percent(classes[0], measuredLand),
                percent(classes[1], measuredLand),
                percent(classes[2], measuredLand),
                percent(classes[3], measuredLand),
                percent(classes[4], measuredLand),
                measuredLand == 0 ? 0.0 : slopeSum / measuredLand,
                measuredLand == 0 ? 0.0 : roughnessSum / measuredLand
        );
        writer.flush();

        System.out.printf(
                "Seed %d | elevation %.1f..%.1f m | land %.2f%%"
                        + " | plains %.1f%% | hills %.1f%% | mountains %.1f%%"
                        + " | plateaus %.1f%% | basins %.1f%%%n",
                seed, min, max, percent(landCount, total),
                percent(classes[0], measuredLand),
                percent(classes[1], measuredLand),
                percent(classes[2], measuredLand),
                percent(classes[3], measuredLand),
                percent(classes[4], measuredLand)
        );
    }

    /**
     * High-resolution regional terrain diagnostics.
     * Samples a 1,200 km x 1,200 km window at 1 km intervals.
     * This is diagnostic-only and does not affect production generation.
     */
    // REGIONAL_AUTO_SCAN
    private static void analyzeRegionalSeed(long seed, File output)
            throws Exception {

        final int width = 1201;
        final int height = 1201;
        final int step = 1_000;

        final int[] offsets = {
                -600_000, -300_000, 0, 300_000, 600_000
        };

        GeographyEngine engine = new GeographyEngine(seed);

        // Find a land-rich region with a strong relief signal.
        double bestScore = -1.0;
        double bestLandFraction = 0.0;
        double bestMountainSignal = 0.0;
        int bestCenterX = 0;
        int bestCenterZ = 0;

        for (int centerZ = -29_400_000;
             centerZ <= 29_400_000;
             centerZ += 3_000_000) {

            for (int centerX = -59_400_000;
                 centerX <= 59_400_000;
                 centerX += 3_000_000) {

                int land = 0;
                double mountainSum = 0.0;
                double mountainCoverageSum = 0.0;
                double minElevation = Double.POSITIVE_INFINITY;
                double maxElevation = Double.NEGATIVE_INFINITY;

                for (int oz : offsets) {
                    for (int ox : offsets) {
                        ContinentalTerrainSample sample =
                                engine.sampleTerrain(
                                        centerX + ox, centerZ + oz
                                );

                        if (sample.continentalness() >= 0.0) {
                            land++;
                            mountainSum += Math.max(
                                    0.0, sample.relativeReliefMeters()
                            );
                            mountainCoverageSum += sample.mountainFactor();

                            minElevation = Math.min(
                                    minElevation, sample.elevationMeters()
                            );
                            maxElevation = Math.max(
                                    maxElevation, sample.elevationMeters()
                            );
                        }
                    }
                }

                double landFraction = land / 25.0;

                double reliefSignal = land == 0 ? 0.0
                        : Math.min(1.0, (mountainSum / land) / 2500.0);

                double mountainCoverage = land == 0 ? 0.0
                        : mountainCoverageSum / land;

                double elevationVariation = land < 2 ? 0.0
                        : Math.min(1.0,
                                (maxElevation - minElevation) / 2200.0);

                double terrainSignal =
                        mountainCoverage * 0.30
                        + reliefSignal * 0.35
                        + elevationVariation * 0.35;

                double score = landFraction
                        * (0.20 + 0.80 * terrainSignal);

                if (landFraction >= 0.20 && score > bestScore) {
                    bestScore = score;
                    bestLandFraction = landFraction;
                    bestMountainSignal = reliefSignal;
                    bestCenterX = centerX;
                    bestCenterZ = centerZ;
                }
            }
        }

        if (bestScore < 0.0) {
            throw new IllegalStateException(
                    "No suitable land region found for seed " + seed
            );
        }

        System.out.printf(
                Locale.ROOT,
                "SELECTED REGION %d | center (%d, %d)"
                        + " | coarse land %.1f%%"
                        + " | terrain signal %.3f%n",
                seed, bestCenterX, bestCenterZ,
                bestLandFraction * 100.0, bestMountainSignal
        );

        double[][] elevations = new double[height][width];
        ContinentalTerrainSample[][] samples =
                new ContinentalTerrainSample[height][width];

        BufferedImage image = new BufferedImage(
                width, height, BufferedImage.TYPE_INT_RGB
        );

        BufferedImage slopeImage = new BufferedImage(
                width, height, BufferedImage.TYPE_INT_RGB
        );

        BufferedImage landformImage = new BufferedImage(
                width, height, BufferedImage.TYPE_INT_RGB
        );

        double minLand = Double.POSITIVE_INFINITY;
        double maxLand = Double.NEGATIVE_INFINITY;
        long landCount = 0;

        for (int z = 0; z < height; z++) {
            int blockZ = bestCenterZ + (z - height / 2) * step;

            for (int x = 0; x < width; x++) {
                int blockX = bestCenterX + (x - width / 2) * step;

                ContinentalTerrainSample sample =
                        engine.sampleTerrain(blockX, blockZ);

                samples[z][x] = sample;
                elevations[z][x] = sample.elevationMeters();

                if (sample.continentalness() >= 0.0) {
                    landCount++;
                    minLand = Math.min(minLand, sample.elevationMeters());
                    maxLand = Math.max(maxLand, sample.elevationMeters());
                }

                image.setRGB(x, z, colorFor(sample));
                landformImage.setRGB(
                        x, z, colorForLandformContribution(
                                sample.relativeReliefMeters()
                        )
                );
                slopeImage.setRGB(
                        x, z,
                        sample.continentalness() < 0.0
                                ? rgb(12, 31, 75)
                                : rgb(48, 48, 48)
                );
            }
        }

        long[] classes = new long[5];
        long[] slopeBins = new long[5];

        double[] slopes = new double[(width - 2) * (height - 2)];
        int slopeCount = 0;

        // Per-landform slope distributions:
        // 0 plains, 1 hills, 2 mountains, 3 plateaus, 4 basins.
        double[][] classSlopes = new double[5][(width - 2) * (height - 2)];
        int[] classSlopeCounts = new int[5];
        double[] classSlopeSums = new double[5];
        long[][] classSteepCounts = new long[5][2];

        double slopeSum = 0.0;
        double roughnessSum = 0.0;
        double maxSlope = 0.0;
        long measuredLand = 0;

        int[][] neighborOffsets = {
                {-1, 0}, {1, 0}, {0, -1}, {0, 1},
                {-1, -1}, {1, -1}, {-1, 1}, {1, 1}
        };

        for (int z = 1; z < height - 1; z++) {
            for (int x = 1; x < width - 1; x++) {
                ContinentalTerrainSample sample = samples[z][x];

                if (sample.continentalness() < 0.0) {
                    continue;
                }

                // Exclude coast-adjacent cells from local relief metrics.
                boolean allLand = true;
                for (int[] offset : neighborOffsets) {
                    if (samples[z + offset[1]][x + offset[0]]
                            .continentalness() < 0.0) {
                        allLand = false;
                        break;
                    }
                }

                if (!allLand) {
                    continue;
                }

                double left = elevations[z][x - 1];
                double right = elevations[z][x + 1];
                double up = elevations[z - 1][x];
                double down = elevations[z + 1][x];

                double dx = (right - left) / (2.0 * step);
                double dz = (down - up) / (2.0 * step);

                double slope = Math.toDegrees(
                        Math.atan(Math.sqrt(dx * dx + dz * dz))
                );
                slopeImage.setRGB(x, z, colorForSlope(slope));

                double mean = 0.0;
                double[] neighbors = new double[8];

                for (int i = 0; i < neighborOffsets.length; i++) {
                    int nx = x + neighborOffsets[i][0];
                    int nz = z + neighborOffsets[i][1];
                    neighbors[i] = elevations[nz][nx];
                    mean += neighbors[i];
                }

                mean /= neighbors.length;

                double variance = 0.0;
                for (double value : neighbors) {
                    double delta = value - mean;
                    variance += delta * delta;
                }

                double roughness = Math.sqrt(
                        variance / neighbors.length
                );

                slopes[slopeCount++] = slope;
                slopeSum += slope;
                roughnessSum += roughness;
                maxSlope = Math.max(maxSlope, slope);
                measuredLand++;

                int terrainClass = classify(sample, slope);
                classes[terrainClass]++;

                classSlopes[terrainClass][classSlopeCounts[terrainClass]++] = slope;
                classSlopeSums[terrainClass] += slope;

                if (slope >= 10.0) {
                    classSteepCounts[terrainClass][0]++;
                }
                if (slope >= 20.0) {
                    classSteepCounts[terrainClass][1]++;
                }

                if (slope < 1.0) {
                    slopeBins[0]++;
                } else if (slope < 4.5) {
                    slopeBins[1]++;
                } else if (slope < 10.0) {
                    slopeBins[2]++;
                } else if (slope < 17.0) {
                    slopeBins[3]++;
                } else {
                    slopeBins[4]++;
                }
            }
        }

        java.util.Arrays.sort(slopes, 0, slopeCount);

        double p90Slope = slopeCount == 0 ? 0.0
                : slopes[Math.max(
                        0, (int) Math.ceil(slopeCount * 0.90) - 1
                )];

        double p95Slope = slopeCount == 0 ? 0.0
                : slopes[Math.max(
                        0, (int) Math.ceil(slopeCount * 0.95) - 1
                )];

        String filename = "terrain_region_seed_" + seed + ".png";
        ImageIO.write(image, "png", new File(output, filename));

        ImageIO.write(
                slopeImage,
                "png",
                new File(output, "terrain_region_slope_seed_" + seed + ".png")
        );

        ImageIO.write(
                landformImage,
                "png",
                new File(output, "terrain_region_landform_seed_" + seed + ".png")
        );

        File csv = new File(output, "regional-summary.csv");

        try (PrintWriter writer = new PrintWriter(
                new FileWriter(csv, true)
        )) {
            writer.printf(
                    Locale.ROOT,
                    "%d,%d,%d,1200,1,%.2f,%.2f,%.3f,"
                            + "%.3f,%.3f,%.3f,%.3f,%.3f,"
                            + "%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.2f%n",
                    seed, bestCenterX, bestCenterZ,
                    minLand == Double.POSITIVE_INFINITY ? 0.0 : minLand,
                    maxLand == Double.NEGATIVE_INFINITY ? 0.0 : maxLand,
                    percent(landCount, (long) width * height),
                    percent(classes[0], measuredLand),
                    percent(classes[1], measuredLand),
                    percent(classes[2], measuredLand),
                    percent(classes[3], measuredLand),
                    percent(classes[4], measuredLand),
                    measuredLand == 0 ? 0.0 : slopeSum / measuredLand,
                    maxSlope,
                    p90Slope,
                    p95Slope,
                    percent(slopeBins[0], measuredLand),
                    percent(slopeBins[1], measuredLand),
                    percent(slopeBins[2], measuredLand),
                    percent(slopeBins[3], measuredLand),
                    percent(slopeBins[4], measuredLand),
                    measuredLand == 0 ? 0.0 : roughnessSum / measuredLand
            );
        }

        System.out.printf(
                Locale.ROOT,
                "REGIONAL %d | center (%d,%d)"
                        + " | land %.1f%% | elevation %.1f..%.1f m"
                        + " | plains %.1f%% | hills %.1f%%"
                        + " | mountains %.1f%% | plateaus %.1f%%"
                        + " | basins %.1f%% | mean slope %.2f deg"
                        + " | p90 %.2f deg | p95 %.2f deg | max %.2f deg"
                        + " | roughness %.2f m%n",
                seed, bestCenterX, bestCenterZ,
                percent(landCount, (long) width * height),
                minLand, maxLand,
                percent(classes[0], measuredLand),
                percent(classes[1], measuredLand),
                percent(classes[2], measuredLand),
                percent(classes[3], measuredLand),
                percent(classes[4], measuredLand),
                measuredLand == 0 ? 0.0 : slopeSum / measuredLand,
                p90Slope, p95Slope, maxSlope,
                measuredLand == 0 ? 0.0 : roughnessSum / measuredLand
        );

        String[] classNames = {
                "PLAINS", "HILLS", "MOUNTAINS", "PLATEAUS", "BASINS"
        };

        for (int i = 0; i < classNames.length; i++) {
            int count = classSlopeCounts[i];

            if (count == 0) {
                System.out.printf(
                        Locale.ROOT,
                        "  %-9s | no samples%n",
                        classNames[i]
                );
                continue;
            }

            java.util.Arrays.sort(classSlopes[i], 0, count);

            double meanSlope = classSlopeSums[i] / count;
            double p90 = classSlopes[i][Math.max(
                    0, (int) Math.ceil(count * 0.90) - 1
            )];
            double p95 = classSlopes[i][Math.max(
                    0, (int) Math.ceil(count * 0.95) - 1
            )];

            double over10 = 100.0 * classSteepCounts[i][0] / count;
            double over20 = 100.0 * classSteepCounts[i][1] / count;

            System.out.printf(
                    Locale.ROOT,
                    "  %-9s | samples %7d | mean %5.2f deg"
                            + " | p90 %5.2f | p95 %5.2f"
                            + " | >=10 deg %5.1f%% | >=20 deg %5.1f%%%n",
                    classNames[i], count,
                    meanSlope, p90, p95, over10, over20
            );
        }

        analyzeRegionalTransects(
                seed, output, engine, bestCenterX, bestCenterZ
        );

        analyzeContinentalRadials(
                seed, output, engine, bestCenterX, bestCenterZ
        );

        analyzeContinentalMap(
                seed, output, engine, bestCenterX, bestCenterZ
        );

        analyzeFineScale(seed, output, engine, bestCenterX, bestCenterZ);
    }

    /**
     * Fine-scale terrain diagnostics over a focused 120 km x 120 km
     * mountain window. Compares 1 km and 250 m sampling.
     */
    /**
     * Samples 16 radial profiles extending 12,000 km from a regional center.
     * Intended to inspect continental-scale land/ocean transitions.
     * Angle 0 points along +X; angle 90 points along +Z.
     */
    private static void analyzeContinentalRadials(
            long seed, File output, GeographyEngine engine,
            int centerX, int centerZ
    ) throws Exception {

        final int radialCount = 16;
        final int step = 20_000;
        final int maxDistance = 12_000_000;
        final int sampleCount = maxDistance / step + 1;

        File csv = new File(
                output,
                "continental_radials_seed_" + seed + ".csv"
        );

        System.out.printf(
                Locale.ROOT,
                "%nCONTINENTAL RADIALS | seed %d"
                        + " | origin (%d,%d)"
                        + " | %d rays | range %d km"
                        + " | spacing %d km%n",
                seed, centerX, centerZ,
                radialCount, maxDistance / 1000, step / 1000
        );

        try (PrintWriter writer = new PrintWriter(new FileWriter(csv))) {
            writer.println(
                    "radial_index,angle_degrees,distance_km,"
                    + "block_x,block_z,elevation_m,continentalness,"
                    + "mountain_factor,hill_factor,plateau_factor,"
                    + "basin_factor,relative_relief_m"
            );

            for (int ray = 0; ray < radialCount; ray++) {
                double angleDegrees = ray * (360.0 / radialCount);
                double angleRadians = Math.toRadians(angleDegrees);

                double dx = Math.cos(angleRadians);
                double dz = Math.sin(angleRadians);

                int landCount = 0;
                int oceanCount = 0;
                int transitions = 0;

                double landMin = Double.POSITIVE_INFINITY;
                double landMax = Double.NEGATIVE_INFINITY;
                double landSum = 0.0;

                boolean previousLand = false;
                boolean hasPrevious = false;

                double firstLandDistance = -1.0;
                double lastLandDistance = -1.0;

                for (int i = 0; i < sampleCount; i++) {
                    int distance = i * step;

                    int blockX = centerX
                            + (int) Math.round(dx * distance);

                    int blockZ = centerZ
                            + (int) Math.round(dz * distance);

                    ContinentalTerrainSample sample =
                            engine.sampleTerrain(blockX, blockZ);

                    boolean land = sample.continentalness() >= 0.0;

                    if (land) {
                        landCount++;
                        landMin = Math.min(
                                landMin, sample.elevationMeters()
                        );
                        landMax = Math.max(
                                landMax, sample.elevationMeters()
                        );
                        landSum += sample.elevationMeters();

                        if (firstLandDistance < 0.0) {
                            firstLandDistance = distance / 1000.0;
                        }

                        lastLandDistance = distance / 1000.0;
                    } else {
                        oceanCount++;
                    }

                    if (hasPrevious && land != previousLand) {
                        transitions++;

                        System.out.printf(
                                Locale.ROOT,
                                "  RAY %02d angle %6.1f deg"
                                        + " | transition at %7.1f km"
                                        + " | %s -> %s%n",
                                ray, angleDegrees,
                                distance / 1000.0,
                                previousLand ? "LAND" : "OCEAN",
                                land ? "LAND" : "OCEAN"
                        );
                    }

                    previousLand = land;
                    hasPrevious = true;

                    writer.printf(
                            Locale.ROOT,
                            "%d,%.1f,%.1f,%d,%d,%.3f,%.6f,"
                                    + "%.6f,%.6f,%.6f,%.6f,%.3f%n",
                            ray,
                            angleDegrees,
                            distance / 1000.0,
                            blockX,
                            blockZ,
                            sample.elevationMeters(),
                            sample.continentalness(),
                            sample.mountainFactor(),
                            sample.hillFactor(),
                            sample.plateauFactor(),
                            sample.basinFactor(),
                            sample.relativeReliefMeters()
                    );
                }

                double landPercent =
                        100.0 * landCount / sampleCount;

                double meanLand = landCount > 0
                        ? landSum / landCount : 0.0;

                System.out.printf(
                        Locale.ROOT,
                        "  RAY %02d | angle %6.1f deg"
                                + " | land %5.1f%%"
                                + " | transitions %2d"
                                + " | land elevation %.1f..%.1f m"
                                + " | mean %.1f m"
                                + " | land span %.1f..%.1f km%n",
                        ray,
                        angleDegrees,
                        landPercent,
                        transitions,
                        landCount > 0 ? landMin : 0.0,
                        landCount > 0 ? landMax : 0.0,
                        meanLand,
                        firstLandDistance,
                        lastLandDistance
                );
            }
        }

        System.out.println(
                "  Continental radial CSV: " + csv.getAbsolutePath()
        );
    }
    /**
     * Builds a two-dimensional continental context map.
     * 24,000 km square, sampled every 100 km.
     * ASCII overview is downsampled to 400 km per character.
     */
    private static void analyzeContinentalMap(
            long seed, File output, GeographyEngine engine,
            int centerX, int centerZ
    ) throws Exception {

        final int size = 241;
        final int step = 100_000;
        final int half = 12_000_000;

        boolean[][] land = new boolean[size][size];
        boolean[][] visited = new boolean[size][size];
        char[][] glyphs = new char[size][size];

        File csv = new File(
                output, "continental_map_seed_" + seed + ".csv"
        );

        File mapFile = new File(
                output, "continental_map_seed_" + seed + ".txt"
        );

        int landCount = 0;
        int oceanCount = 0;

        try (PrintWriter writer = new PrintWriter(new FileWriter(csv))) {
            writer.println(
                    "row,col,block_x,block_z,elevation_m,"
                    + "continentalness,mountain_factor,hill_factor,"
                    + "plateau_factor,basin_factor,relative_relief_m"
            );

            for (int row = 0; row < size; row++) {
                int blockZ = centerZ + half - row * step;

                for (int col = 0; col < size; col++) {
                    int blockX = centerX - half + col * step;

                    ContinentalTerrainSample sample =
                            engine.sampleTerrain(blockX, blockZ);

                    boolean isLand = sample.continentalness() >= 0.0;
                    land[row][col] = isLand;

                    if (isLand) {
                        landCount++;

                        double mountain = sample.mountainFactor();
                        double hill = sample.hillFactor();
                        double plateau = sample.plateauFactor();
                        double basin = sample.basinFactor();

                        double highest = Math.max(
                                Math.max(mountain, hill),
                                Math.max(plateau, basin)
                        );

                        if (highest < 0.35) {
                            glyphs[row][col] = '.';
                        } else if (highest == mountain) {
                            glyphs[row][col] = '^';
                        } else if (highest == plateau) {
                            glyphs[row][col] = '=';
                        } else if (highest == basin) {
                            glyphs[row][col] = 'v';
                        } else {
                            glyphs[row][col] = '+';
                        }
                    } else {
                        oceanCount++;
                        glyphs[row][col] = '~';
                    }

                    writer.printf(
                            Locale.ROOT,
                            "%d,%d,%d,%d,%.3f,%.6f,"
                                    + "%.6f,%.6f,%.6f,%.6f,%.3f%n",
                            row, col, blockX, blockZ,
                            sample.elevationMeters(),
                            sample.continentalness(),
                            sample.mountainFactor(),
                            sample.hillFactor(),
                            sample.plateauFactor(),
                            sample.basinFactor(),
                            sample.relativeReliefMeters()
                    );
                }
            }
        }

        int[] queue = new int[size * size];
        int[] dr = {-1, -1, -1, 0, 0, 1, 1, 1};
        int[] dc = {-1, 0, 1, -1, 1, -1, 0, 1};

        int components = 0;
        int largestComponent = 0;
        int edgeComponents = 0;

        for (int row = 0; row < size; row++) {
            for (int col = 0; col < size; col++) {
                if (!land[row][col] || visited[row][col]) {
                    continue;
                }

                components++;

                int head = 0;
                int tail = 0;
                int componentSize = 0;
                boolean touchesEdge = false;

                queue[tail++] = row * size + col;
                visited[row][col] = true;

                while (head < tail) {
                    int current = queue[head++];
                    int r = current / size;
                    int c = current % size;

                    componentSize++;

                    if (r == 0 || c == 0
                            || r == size - 1 || c == size - 1) {
                        touchesEdge = true;
                    }

                    for (int n = 0; n < 8; n++) {
                        int nr = r + dr[n];
                        int nc = c + dc[n];

                        if (nr < 0 || nr >= size
                                || nc < 0 || nc >= size) {
                            continue;
                        }

                        if (land[nr][nc] && !visited[nr][nc]) {
                            visited[nr][nc] = true;
                            queue[tail++] = nr * size + nc;
                        }
                    }
                }

                largestComponent = Math.max(
                        largestComponent, componentSize
                );

                if (touchesEdge) {
                    edgeComponents++;
                }
            }
        }

        double landPercent =
                100.0 * landCount / (size * size);

        System.out.printf(
                Locale.ROOT,
                "%nCONTINENTAL MAP | seed %d"
                        + " | %d x %d | spacing %d km%n",
                seed, size, size, step / 1000
        );

        System.out.printf(
                Locale.ROOT,
                "  LAND %.2f%% | OCEAN %.2f%%"
                        + " | components %d"
                        + " | largest %d cells (%.2f%% of land)"
                        + " | edge components %d%n",
                landPercent,
                100.0 * oceanCount / (size * size),
                components,
                largestComponent,
                landCount > 0
                        ? 100.0 * largestComponent / landCount : 0.0,
                edgeComponents
        );

        try (PrintWriter writer = new PrintWriter(
                new FileWriter(mapFile))) {

            writer.println("EVER TERRA - CONTINENTAL CONTEXT");
            writer.printf(
                    Locale.ROOT,
                    "Seed: %d | Center: (%d, %d)%n",
                    seed, centerX, centerZ
            );
            writer.println("Top = +Z | Left = -X | Each character = 400 km");
            writer.println("~ Ocean | . Low/neutral | + Hills");
            writer.println("^ Mountains | = Plateaus | v Basins");
            writer.println();

            for (int row = 0; row < size; row += 4) {
                for (int col = 0; col < size; col += 4) {
                    writer.print(glyphs[row][col]);
                }
                writer.println();
            }
        }

        System.out.println("  Map CSV: " + csv.getAbsolutePath());
        System.out.println("  ASCII map: " + mapFile.getAbsolutePath());
    }
    private static void analyzeFineScale(
            long seed, File output, GeographyEngine engine,
            int regionCenterX, int regionCenterZ
    ) throws Exception {

        double bestScore = -1.0;
        int focusX = regionCenterX;
        int focusZ = regionCenterZ;

        // Find a strong mountain location inside the selected 1,200 km region.
        for (int z = -600_000; z <= 600_000; z += 50_000) {
            for (int x = -600_000; x <= 600_000; x += 50_000) {
                ContinentalTerrainSample sample = engine.sampleTerrain(
                        regionCenterX + x, regionCenterZ + z
                );

                if (sample.continentalness() < 0.0) {
                    continue;
                }

                double reliefSignal = Math.max(
                        0.0, Math.min(1.0,
                                sample.relativeReliefMeters() / 3500.0)
                );

                double score = sample.mountainFactor() * 0.55
                        + reliefSignal * 0.45;

                if (score > bestScore) {
                    bestScore = score;
                    focusX = regionCenterX + x;
                    focusZ = regionCenterZ + z;
                }
            }
        }

        System.out.printf(
                Locale.ROOT,
                "%nFINE-SCALE REGION %d | center (%d,%d)"
                        + " | mountain score %.3f%n",
                seed, focusX, focusZ, bestScore
        );

        measureSlopeScale(
                seed, output, engine, focusX, focusZ,
                1_000, 120, false
        );

        measureSlopeScale(
                seed, output, engine, focusX, focusZ,
                500, 240, false
        );

        measureSlopeScale(
                seed, output, engine, focusX, focusZ,
                250, 480, true
        );

        analyzeTerrainTransects(
                seed, output, engine, focusX, focusZ
        );
    }

    /**
     * Samples two perpendicular 240 km terrain profiles at 250 m spacing.
     * Exports raw profile data and reports prominent 1D peaks and troughs.
     */
    private static void analyzeTerrainTransects(
            long seed, File output, GeographyEngine engine,
            int centerX, int centerZ
    ) throws Exception {

        final int step = 250;
        final int intervals = 960;
        final int size = intervals + 1;
        final int featureRadius = 16;
        final double minProminence = 150.0;

        File csv = new File(
                output,
                "terrain_transects_seed_" + seed + ".csv"
        );

        System.out.printf(
                Locale.ROOT,
                "%n  TERRAIN TRANSECTS | seed %d"
                        + " | center (%d,%d) | 250 m sampling%n",
                seed, centerX, centerZ
        );

        try (PrintWriter writer = new PrintWriter(new FileWriter(csv))) {
            writer.println(
                    "axis,distance_km,block_x,block_z,elevation_m,"
                    + "continentalness,mountain_factor,"
                    + "relative_relief_m,profile_slope_degrees"
            );

            for (int axis = 0; axis < 2; axis++) {
                String axisName = axis == 0 ? "X" : "Z";

                double[] elevation = new double[size];
                double[] continentalness = new double[size];
                double[] mountainFactor = new double[size];
                double[] relativeRelief = new double[size];

                for (int i = 0; i < size; i++) {
                    int offset = (i - intervals / 2) * step;

                    int blockX = centerX + (axis == 0 ? offset : 0);
                    int blockZ = centerZ + (axis == 1 ? offset : 0);

                    ContinentalTerrainSample sample =
                            engine.sampleTerrain(blockX, blockZ);

                    elevation[i] = sample.elevationMeters();
                    continentalness[i] = sample.continentalness();
                    mountainFactor[i] = sample.mountainFactor();
                    relativeRelief[i] = sample.relativeReliefMeters();
                }

                for (int i = 0; i < size; i++) {
                    int offset = (i - intervals / 2) * step;

                    int blockX = centerX + (axis == 0 ? offset : 0);
                    int blockZ = centerZ + (axis == 1 ? offset : 0);

                    double profileSlope = 0.0;

                    if (i > 0 && i < intervals) {
                        double gradient = (
                                elevation[i + 1] - elevation[i - 1]
                        ) / (2.0 * step);

                        profileSlope = Math.toDegrees(
                                Math.atan(Math.abs(gradient))
                        );
                    }

                    writer.printf(
                            Locale.ROOT,
                            "%s,%.3f,%d,%d,%.3f,%.6f,%.6f,%.3f,%.4f%n",
                            axisName,
                            offset / 1000.0,
                            blockX,
                            blockZ,
                            elevation[i],
                            continentalness[i],
                            mountainFactor[i],
                            relativeRelief[i],
                            profileSlope
                    );
                }

                double min = Double.POSITIVE_INFINITY;
                double max = Double.NEGATIVE_INFINITY;
                double sum = 0.0;
                int landCount = 0;

                for (int i = 0; i < size; i++) {
                    if (continentalness[i] < 0.0) {
                        continue;
                    }

                    min = Math.min(min, elevation[i]);
                    max = Math.max(max, elevation[i]);
                    sum += elevation[i];
                    landCount++;
                }

                System.out.printf(
                        Locale.ROOT,
                        "    AXIS %s | land samples %d/%d"
                                + " | min %.1f m | max %.1f m"
                                + " | mean %.1f m%n",
                        axisName, landCount, size,
                        landCount == 0 ? 0.0 : min,
                        landCount == 0 ? 0.0 : max,
                        landCount == 0 ? 0.0 : sum / landCount
                );

                int peaks = 0;
                int troughs = 0;

                for (int i = featureRadius;
                     i < size - featureRadius; i++) {

                    if (continentalness[i] < 0.0) {
                        continue;
                    }

                    boolean isPeak = true;
                    boolean isTrough = true;

                    double leftMin = Double.POSITIVE_INFINITY;
                    double rightMin = Double.POSITIVE_INFINITY;
                    double leftMax = Double.NEGATIVE_INFINITY;
                    double rightMax = Double.NEGATIVE_INFINITY;

                    for (int j = 1; j <= featureRadius; j++) {
                        if (elevation[i] <= elevation[i - j]) {
                            isPeak = false;
                        }
                        if (elevation[i] <= elevation[i + j]) {
                            isPeak = false;
                        }

                        if (elevation[i] >= elevation[i - j]) {
                            isTrough = false;
                        }
                        if (elevation[i] >= elevation[i + j]) {
                            isTrough = false;
                        }

                        leftMin = Math.min(leftMin, elevation[i - j]);
                        rightMin = Math.min(rightMin, elevation[i + j]);

                        leftMax = Math.max(leftMax, elevation[i - j]);
                        rightMax = Math.max(rightMax, elevation[i + j]);
                    }

                    double prominence = 0.0;
                    String feature = null;

                    if (isPeak) {
                        prominence = elevation[i]
                                - Math.max(leftMin, rightMin);

                        if (prominence >= minProminence) {
                            feature = "PEAK";
                            peaks++;
                        }
                    } else if (isTrough) {
                        prominence = Math.min(leftMax, rightMax)
                                - elevation[i];

                        if (prominence >= minProminence) {
                            feature = "TROUGH";
                            troughs++;
                        }
                    }

                    if (feature != null) {
                        int offset = (i - intervals / 2) * step;

                        System.out.printf(
                                Locale.ROOT,
                                "      %-6s axis %s | distance %8.2f km"
                                        + " | elevation %8.1f m"
                                        + " | prominence %7.1f m"
                                        + " | mountain %.3f%n",
                                feature,
                                axisName,
                                offset / 1000.0,
                                elevation[i],
                                prominence,
                                mountainFactor[i]
                        );
                    }
                }

                System.out.printf(
                        Locale.ROOT,
                        "    AXIS %s FEATURES | peaks %d"
                                + " | troughs %d"
                                + " | prominence threshold %.0f m"
                                + " | window +/- %.1f km%n",
                        axisName,
                        peaks,
                        troughs,
                        minProminence,
                        featureRadius * step / 1000.0
                );
            }
        }

        System.out.println(
                "  Transect CSV: " + csv.getAbsolutePath()
        );
    }
    /**
     * Samples two perpendicular 1,200 km regional terrain profiles.
     * Uses 1 km spacing to inspect continental and mountain-system structure.
     */
    private static void analyzeRegionalTransects(
            long seed, File output, GeographyEngine engine,
            int centerX, int centerZ
    ) throws Exception {

        final int step = 1_000;
        final int intervals = 1_200;
        final int size = intervals + 1;

        File csv = new File(
                output,
                "terrain_regional_transects_seed_" + seed + ".csv"
        );

        System.out.printf(
                Locale.ROOT,
                "%nREGIONAL TRANSECTS | seed %d"
                        + " | center (%d,%d)"
                        + " | 1,200 km | 1 km sampling%n",
                seed, centerX, centerZ
        );

        try (PrintWriter writer = new PrintWriter(new FileWriter(csv))) {
            writer.println(
                    "axis,distance_km,block_x,block_z,"
                    + "elevation_m,continentalness,"
                    + "mountain_factor,hill_factor,"
                    + "plateau_factor,basin_factor,"
                    + "relative_relief_m"
            );

            for (int axis = 0; axis < 2; axis++) {
                String axisName = axis == 0 ? "X" : "Z";

                ContinentalTerrainSample[] samples =
                        new ContinentalTerrainSample[size];

                double landMin = Double.POSITIVE_INFINITY;
                double landMax = Double.NEGATIVE_INFINITY;
                double landSum = 0.0;
                double oceanSum = 0.0;

                double mountainSum = 0.0;
                double hillSum = 0.0;
                double plateauSum = 0.0;
                double basinSum = 0.0;
                double reliefSum = 0.0;

                int landCount = 0;
                int oceanCount = 0;

                for (int i = 0; i < size; i++) {
                    int offset = (i - intervals / 2) * step;

                    int blockX = centerX
                            + (axis == 0 ? offset : 0);

                    int blockZ = centerZ
                            + (axis == 1 ? offset : 0);

                    ContinentalTerrainSample sample =
                            engine.sampleTerrain(blockX, blockZ);

                    samples[i] = sample;

                    if (sample.continentalness() >= 0.0) {
                        landCount++;

                        landMin = Math.min(
                                landMin, sample.elevationMeters()
                        );

                        landMax = Math.max(
                                landMax, sample.elevationMeters()
                        );

                        landSum += sample.elevationMeters();
                        mountainSum += sample.mountainFactor();
                        hillSum += sample.hillFactor();
                        plateauSum += sample.plateauFactor();
                        basinSum += sample.basinFactor();
                        reliefSum += sample.relativeReliefMeters();
                    } else {
                        oceanCount++;
                        oceanSum += sample.elevationMeters();
                    }
                }

                for (int i = 0; i < size; i++) {
                    int offset = (i - intervals / 2) * step;

                    int blockX = centerX
                            + (axis == 0 ? offset : 0);

                    int blockZ = centerZ
                            + (axis == 1 ? offset : 0);

                    ContinentalTerrainSample sample = samples[i];

                    writer.printf(
                            Locale.ROOT,
                            "%s,%.1f,%d,%d,%.3f,%.6f,"
                                    + "%.6f,%.6f,%.6f,%.6f,%.3f%n",
                            axisName,
                            offset / 1000.0,
                            blockX,
                            blockZ,
                            sample.elevationMeters(),
                            sample.continentalness(),
                            sample.mountainFactor(),
                            sample.hillFactor(),
                            sample.plateauFactor(),
                            sample.basinFactor(),
                            sample.relativeReliefMeters()
                    );
                }

                double landPercent =
                        100.0 * landCount / size;

                System.out.printf(
                        Locale.ROOT,
                        "  AXIS %s | land %d/%d (%.1f%%)"
                                + " | ocean %d/%d (%.1f%%)%n",
                        axisName,
                        landCount, size, landPercent,
                        oceanCount, size,
                        100.0 * oceanCount / size
                );

                if (landCount > 0) {
                    System.out.printf(
                            Locale.ROOT,
                            "    LAND | min %.1f m"
                                    + " | max %.1f m"
                                    + " | mean %.1f m%n",
                            landMin,
                            landMax,
                            landSum / landCount
                    );

                    System.out.printf(
                            Locale.ROOT,
                            "    MEAN FACTORS | mountain %.3f"
                                    + " | hill %.3f"
                                    + " | plateau %.3f"
                                    + " | basin %.3f"
                                    + " | relative relief %.1f m%n",
                            mountainSum / landCount,
                            hillSum / landCount,
                            plateauSum / landCount,
                            basinSum / landCount,
                            reliefSum / landCount
                    );
                }

                if (oceanCount > 0) {
                    System.out.printf(
                            Locale.ROOT,
                            "    OCEAN | mean elevation %.1f m%n",
                            oceanSum / oceanCount
                    );
                }

                // Report land/ocean transitions along the profile.
                int transitions = 0;

                for (int i = 1; i < size; i++) {
                    boolean previousLand =
                            samples[i - 1].continentalness() >= 0.0;

                    boolean currentLand =
                            samples[i].continentalness() >= 0.0;

                    if (previousLand != currentLand) {
                        int offset = (i - intervals / 2) * step;

                        System.out.printf(
                                Locale.ROOT,
                                "    COAST TRANSITION | axis %s"
                                        + " | distance %.1f km"
                                        + " | %s -> %s%n",
                                axisName,
                                offset / 1000.0,
                                previousLand ? "LAND" : "OCEAN",
                                currentLand ? "LAND" : "OCEAN"
                        );

                        transitions++;
                    }
                }

                System.out.printf(
                        Locale.ROOT,
                        "    COAST TRANSITIONS | %d%n",
                        transitions
                );
            }
        }

        System.out.println(
                "  Regional transect CSV: " + csv.getAbsolutePath()
        );
    }
    private static void measureSlopeScale(
            long seed, File output, GeographyEngine engine,
            int centerX, int centerZ,
            int step, int intervals, boolean saveImage
    ) throws Exception {

        int size = intervals + 1;

        double[][] elevations = new double[size][size];
        boolean[][] land = new boolean[size][size];
        boolean[][] mountain = new boolean[size][size];
        boolean[][] steep6 = new boolean[size][size];
        boolean[][] steep8 = new boolean[size][size];
        boolean[][] steep10 = new boolean[size][size];
        boolean[][] steep15 = new boolean[size][size];

        for (int z = 0; z < size; z++) {
            int blockZ = centerZ + (z - intervals / 2) * step;

            for (int x = 0; x < size; x++) {
                int blockX = centerX + (x - intervals / 2) * step;

                ContinentalTerrainSample sample =
                        engine.sampleTerrain(blockX, blockZ);

                elevations[z][x] = sample.elevationMeters();
                land[z][x] = sample.continentalness() >= 0.0;
                mountain[z][x] = sample.mountainFactor() >= 0.30
                        && sample.relativeReliefMeters() >= 1200.0;
            }
        }

        int capacity = (size - 2) * (size - 2);

        double[] allSlopes = new double[capacity];
        double[] mountainSlopes = new double[capacity];

        int allCount = 0;
        int mountainCount = 0;

        long[] allThresholds = new long[4];
        long[] mountainThresholds = new long[4];

        double sum = 0.0;
        double mountainSum = 0.0;
        double maxSlope = 0.0;
        double mountainMaxSlope = 0.0;

        BufferedImage image = saveImage
                ? new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB)
                : null;

        int[][] neighbors = {
                {-1, 0}, {1, 0}, {0, -1}, {0, 1},
                {-1, -1}, {1, -1}, {-1, 1}, {1, 1}
        };

        for (int z = 1; z < size - 1; z++) {
            for (int x = 1; x < size - 1; x++) {
                if (!land[z][x]) {
                    continue;
                }

                boolean allLand = true;

                for (int[] offset : neighbors) {
                    if (!land[z + offset[1]][x + offset[0]]) {
                        allLand = false;
                        break;
                    }
                }

                if (!allLand) {
                    continue;
                }

                double dx = (
                        elevations[z][x + 1] - elevations[z][x - 1]
                ) / (2.0 * step);

                double dz = (
                        elevations[z + 1][x] - elevations[z - 1][x]
                ) / (2.0 * step);

                double slope = Math.toDegrees(
                        Math.atan(Math.sqrt(dx * dx + dz * dz))
                );

                steep6[z][x] = slope >= 6.0;
                steep8[z][x] = slope >= 8.0;
                steep10[z][x] = slope >= 10.0;
                steep15[z][x] = slope >= 15.0;

                allSlopes[allCount++] = slope;
                sum += slope;
                maxSlope = Math.max(maxSlope, slope);

                if (slope >= 5.0) allThresholds[0]++;
                if (slope >= 10.0) allThresholds[1]++;
                if (slope >= 15.0) allThresholds[2]++;
                if (slope >= 20.0) allThresholds[3]++;

                if (mountain[z][x]) {
                    mountainSlopes[mountainCount++] = slope;
                    mountainSum += slope;
                    mountainMaxSlope = Math.max(mountainMaxSlope, slope);

                    if (slope >= 5.0) mountainThresholds[0]++;
                    if (slope >= 10.0) mountainThresholds[1]++;
                    if (slope >= 15.0) mountainThresholds[2]++;
                    if (slope >= 20.0) mountainThresholds[3]++;
                }

                if (saveImage) {
                    image.setRGB(x, z, colorForSlope(slope));
                }
            }
        }

        java.util.Arrays.sort(allSlopes, 0, allCount);
        java.util.Arrays.sort(mountainSlopes, 0, mountainCount);

        double p90 = percentile(allSlopes, allCount, 0.90);
        double p95 = percentile(allSlopes, allCount, 0.95);
        double p99 = percentile(allSlopes, allCount, 0.99);

        double mountainP90 =
                percentile(mountainSlopes, mountainCount, 0.90);
        double mountainP95 =
                percentile(mountainSlopes, mountainCount, 0.95);
        double mountainP99 =
                percentile(mountainSlopes, mountainCount, 0.99);

        System.out.printf(
                Locale.ROOT,
                "%n  SCALE %4dm | valid %7d | mean %6.2f deg"
                        + " | p90 %6.2f | p95 %6.2f | p99 %6.2f"
                        + " | max %6.2f%n",
                step, allCount,
                allCount == 0 ? 0.0 : sum / allCount,
                p90, p95, p99, maxSlope
        );

        System.out.printf(
                Locale.ROOT,
                "       ALL LAND | >=5 %6.2f%% | >=10 %6.2f%%"
                        + " | >=15 %6.2f%% | >=20 %6.2f%%%n",
                percent(allThresholds[0], allCount),
                percent(allThresholds[1], allCount),
                percent(allThresholds[2], allCount),
                percent(allThresholds[3], allCount)
        );

        System.out.printf(
                Locale.ROOT,
                "       MOUNTAIN  | valid %7d | mean %6.2f deg"
                        + " | p90 %6.2f | p95 %6.2f | p99 %6.2f"
                        + " | max %6.2f%n",
                mountainCount,
                mountainCount == 0 ? 0.0 : mountainSum / mountainCount,
                mountainP90, mountainP95, mountainP99,
                mountainMaxSlope
        );

        System.out.printf(
                Locale.ROOT,
                "       MOUNTAIN  | >=5 %6.2f%% | >=10 %6.2f%%"
                        + " | >=15 %6.2f%% | >=20 %6.2f%%%n",
                percent(mountainThresholds[0], mountainCount),
                percent(mountainThresholds[1], mountainCount),
                percent(mountainThresholds[2], mountainCount),
                percent(mountainThresholds[3], mountainCount)
        );

        System.out.println(
                "       NATIVE 8-NEIGHBOR COMPONENTS + 1 km LOCAL SUPPORT"
        );
        printConnectivity(">=6 deg", steep6, step);
        printConnectivity(">=8 deg", steep8, step);
        printConnectivity(">=10 deg", steep10, step);
        printConnectivity(">=15 deg", steep15, step);

        if (saveImage) {
            File imageFile = new File(
                    output,
                    "terrain_fine_slope_250m_seed_" + seed + ".png"
            );

            ImageIO.write(image, "png", imageFile);

            System.out.println(
                    "  Fine slope map: " + imageFile.getAbsolutePath()
            );
        }
    }

    private static double percentile(
            double[] sortedValues, int count, double percentile
    ) {
        if (count <= 0) {
            return 0.0;
        }

        int index = Math.max(
                0,
                Math.min(
                        count - 1,
                        (int) Math.ceil(count * percentile) - 1
                )
        );

        return sortedValues[index];
    }
    /**
     * Measures spatial continuity using a fixed physical neighborhood.
     * The neighborhood is a square with a half-width of approximately 1 km.
     * This keeps connectivity comparable across sampling resolutions.
     */
    private static void printConnectivity(
            String label, boolean[][] mask, int step
    ) {
        int height = mask.length;
        int width = mask[0].length;

        boolean[][] visited = new boolean[height][width];
        int[] queue = new int[width * height];

        int radiusCells = Math.max(1, 1000 / step);

        int totalSteep = 0;
        int componentCount = 0;
        int largestComponent = 0;
        long clusteredCells = 0;

        for (int z = 0; z < height; z++) {
            for (int x = 0; x < width; x++) {
                if (!mask[z][x]) {
                    continue;
                }

                totalSteep++;

                int steepNeighbors = 0;

                for (int dz = -radiusCells; dz <= radiusCells; dz++) {
                    for (int dx = -radiusCells; dx <= radiusCells; dx++) {
                        if (dx == 0 && dz == 0) {
                            continue;
                        }

                        int nx = x + dx;
                        int nz = z + dz;

                        if (nx >= 0 && nx < width
                                && nz >= 0 && nz < height
                                && mask[nz][nx]) {
                            steepNeighbors++;
                        }
                    }
                }

                if (steepNeighbors >= 2) {
                    clusteredCells++;
                }
            }
        }

        for (int z = 0; z < height; z++) {
            for (int x = 0; x < width; x++) {
                if (!mask[z][x] || visited[z][x]) {
                    continue;
                }

                componentCount++;

                int head = 0;
                int tail = 0;

                queue[tail++] = z * width + x;
                visited[z][x] = true;

                while (head < tail) {
                    int current = queue[head++];

                    int currentX = current % width;
                    int currentZ = current / width;

                    for (int dz = -1; dz <= 1; dz++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            if (dx == 0 && dz == 0) {
                                continue;
                            }

                            int nx = currentX + dx;
                            int nz = currentZ + dz;

                            if (nx < 0 || nx >= width
                                    || nz < 0 || nz >= height) {
                                continue;
                            }

                            if (!mask[nz][nx] || visited[nz][nx]) {
                                continue;
                            }

                            visited[nz][nx] = true;
                            queue[tail++] = nz * width + nx;
                        }
                    }
                }

                largestComponent = Math.max(largestComponent, tail);
            }
        }

        double largestShare = totalSteep == 0
                ? 0.0
                : 100.0 * largestComponent / totalSteep;

        double largestAreaKm2 =
                largestComponent * (double) step * step / 1_000_000.0;

        double clusteredPercent = totalSteep == 0
                ? 0.0
                : 100.0 * clusteredCells / totalSteep;

        System.out.printf(
                Locale.ROOT,
                "         %-9s | cells %7d | components %6d"
                        + " | largest %7d (%6.2f%%)"
                        + " | area %9.2f km2"
                        + " | clustered %6.2f%%%n",
                label,
                totalSteep,
                componentCount,
                largestComponent,
                largestShare,
                largestAreaKm2,
                clusteredPercent
        );
    }
    private static int classify(
            ContinentalTerrainSample sample, double slopeDegrees
    ) {
        // Dominant landform classification uses both generated domains and
        // measured slope. Thresholds are diagnostic labels, not hard biome rules.
        if ((sample.mountainFactor() >= 0.30
                && sample.relativeReliefMeters() >= 1200.0)
                || (slopeDegrees >= 12.0
                && sample.relativeReliefMeters() >= 1000.0)) {
            return 2;
        }

        if (sample.plateauFactor() >= 0.38
                && slopeDegrees <= 10.0
                && sample.relativeReliefMeters() >= 220.0) {
            return 3;
        }

        if (sample.basinFactor() >= 0.38
                && sample.relativeReliefMeters() <= -100.0) {
            return 4;
        }

        if (sample.hillFactor() >= 0.30
                || slopeDegrees >= 4.5
                || sample.relativeReliefMeters() >= 280.0) {
            return 1;
        }

        return 0;
    }

    private static int colorForSlope(double slopeDegrees) {
        double t = Math.max(0.0, Math.min(1.0, slopeDegrees / 25.0));

        if (t < 0.5) {
            return blendRgb(
                    rgb(25, 65, 140),
                    rgb(235, 205, 85),
                    t * 2.0
            );
        }

        return blendRgb(
                rgb(235, 205, 85),
                rgb(175, 40, 35),
                (t - 0.5) * 2.0
        );
    }

    private static int colorForLandformContribution(double contribution) {
        if (contribution < 0.0) {
            double t = Math.max(
                    0.0, Math.min(1.0, (contribution + 1200.0) / 1200.0)
            );
            return blendRgb(
                    rgb(25, 65, 135),
                    rgb(220, 220, 205),
                    t
            );
        }

        double t = Math.max(0.0, Math.min(1.0, contribution / 3000.0));
        return blendRgb(
                rgb(220, 220, 205),
                rgb(135, 75, 40),
                t
        );
    }

    private static int blendRgb(int a, int b, double t) {
        int r1 = (a >> 16) & 255;
        int g1 = (a >> 8) & 255;
        int b1 = a & 255;

        int r2 = (b >> 16) & 255;
        int g2 = (b >> 8) & 255;
        int b2 = b & 255;

        int r = (int) Math.round(r1 + (r2 - r1) * t);
        int g = (int) Math.round(g1 + (g2 - g1) * t);
        int blue = (int) Math.round(b1 + (b2 - b1) * t);

        return rgb(r, g, blue);
    }
private static int colorFor(ContinentalTerrainSample sample) {
        double h = sample.elevationMeters();

        if (h < -2200) return rgb(12, 31, 75);
        if (h < -1200) return rgb(20, 65, 125);
        if (h < -300) return rgb(35, 112, 165);
        if (h < 0) return rgb(93, 169, 190);

        if (sample.mountainFactor() >= 0.34 && sample.relativeReliefMeters() >= 1200.0) return rgb(126, 112, 105);
        if (sample.plateauFactor() >= 0.38) return rgb(190, 174, 117);
        if (sample.basinFactor() >= 0.38) return rgb(105, 145, 91);
        if (sample.hillFactor() >= 0.30) return rgb(139, 166, 91);

        if (h < 350) return rgb(105, 155, 83);
        if (h < 800) return rgb(155, 178, 99);
        if (h < 1400) return rgb(190, 174, 117);
        if (h < 2200) return rgb(157, 126, 99);
        if (h < 3200) return rgb(126, 112, 105);
        if (h < 4300) return rgb(183, 181, 174);
        return rgb(239, 238, 230);
    }

    private static int rgb(int r, int g, int b) {
        return (r << 16) | (g << 8) | b;
    }

    private static double percent(long value, long total) {
        return total == 0 ? 0.0 : value * 100.0 / total;
    }

    private static void checkDeterminism() {
        GeographyEngine first = new GeographyEngine(123456789L);
        GeographyEngine second = new GeographyEngine(123456789L);

        int[][] points = {
                {0, 0},
                {1000000, 2000000},
                {-5000000, 8000000},
                {25000000, -15000000},
                {-40000000, -20000000}
        };

        for (int[] point : points) {
            ContinentalTerrainSample a =
                    first.sampleTerrain(point[0], point[1]);
            ContinentalTerrainSample b =
                    second.sampleTerrain(point[0], point[1]);

            if (!a.equals(b)) {
                throw new IllegalStateException("Determinism check FAILED");
            }
        }
        System.out.println("Determinism: PASS");
    }

    private static void checkSeedVariation() {
        GeographyEngine first = new GeographyEngine(123456789L);
        GeographyEngine second = new GeographyEngine(987654321L);

        int[][] points = {
                {0, 0},
                {1000000, 2000000},
                {-5000000, 8000000},
                {25000000, -15000000},
                {-40000000, -20000000}
        };

        int differences = 0;
        for (int[] point : points) {
            double a = first.sampleTerrain(point[0], point[1])
                    .elevationMeters();
            double b = second.sampleTerrain(point[0], point[1])
                    .elevationMeters();
            if (Math.abs(a - b) > 0.001) differences++;
        }

        if (differences == 0) {
            throw new IllegalStateException("Seed variation check FAILED");
        }
        System.out.println(
                "Seed variation: PASS (" + differences + "/"
                        + points.length + " points differ)"
        );
    }
}
