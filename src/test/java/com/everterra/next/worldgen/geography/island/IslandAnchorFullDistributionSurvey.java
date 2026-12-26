package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

/**
 * Diagnostic-only reconstruction of IslandGenerator anchor selection.
 * Compares the production threshold (0.025) with 0.075 without changing
 * production code. It counts final group anchors and the three island-part
 * centers generated from each anchor.
 */
public final class IslandAnchorFullDistributionSurvey {
    private static final long CELL_SALT = 0x243F6A8885A308D3L;
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;
    private static final long TECTONIC_SALT = 0x6A09E667F3BCC909L;
    private static final long PART_SALT = 0xD1B54A32D192ED03L;
    private static final long[] SEEDS = {
        123456789L, 987654321L, 20261112L, 8675309L, 314159265L
    };
    private static final int CANDIDATE_COUNT = 24;
    private static final int MIN_CELL = -40;
    private static final int MAX_CELL = 40;
    private static final int BINS = 9;
    private static final int TILES = BINS * BINS;
    private static final double[] THRESHOLDS = {0.025, 0.075};

    private IslandAnchorFullDistributionSurvey() {}

    public static void main(String[] args) {
        GeographyConfig config = GeographyConfig.defaults();
        double islandSize = config.islandSizeKm() * 1000.0;
        double cellSize = islandSize * 2.8;
        Totals[] grand = {new Totals(), new Totals()};

        System.out.println("ISLAND FULL DISTRIBUTION SURVEY");
        System.out.println("Reconstructs IslandGenerator selection; production files are untouched.");
        System.out.println("Counts final group anchors and the 3 island-part centers per group.");
        System.out.println("Part centers are geometric centers, not rasterized land area.");

        for (long worldSeed : SEEDS) {
            GeographyEngine engine = new GeographyEngine(worldSeed, config);
            TectonicPlateGenerator tectonics = new TectonicPlateGenerator(
                engine.seeds().oceanSeed() ^ TECTONIC_SALT,
                config.oceanBasinSizeKm() * 1000.0 * 0.62
            );
            Totals[] perSeed = surveySeed(
                engine.seeds().islandSeed(), tectonics, config,
                islandSize, cellSize
            );
            System.out.println("\n========== WORLD SEED " + worldSeed + " ==========");
            for (int i = 0; i < THRESHOLDS.length; i++) {
                grand[i].merge(perSeed[i]);
                printTotals("SEED " + worldSeed, THRESHOLDS[i], perSeed[i]);
            }
        }

        System.out.println("\n========== ALL FIVE SEEDS ==========");
        for (int i = 0; i < THRESHOLDS.length; i++) {
            printTotals("ALL SEEDS", THRESHOLDS[i], grand[i]);
            printHeatmaps("ALL SEEDS", THRESHOLDS[i], grand[i]);
        }
        System.out.println("\nFULL DISTRIBUTION SURVEY COMPLETE");
    }

    private static Totals[] surveySeed(
            long islandSeed,
            TectonicPlateGenerator tectonics,
            GeographyConfig config,
            double islandSize,
            double cellSize
    ) {
        Totals[] result = {new Totals(), new Totals()};

        for (long cz = MIN_CELL; cz <= MAX_CELL; cz++) {
            for (long cx = MIN_CELL; cx <= MAX_CELL; cx++) {
                long cellHash = hash(islandSeed ^ CELL_SALT, cx, cz);
                if (unit(cellHash) >= config.islandDensity()) {
                    continue;
                }

                long shapeHash = hash(cellHash ^ SHAPE_SALT, cx, cz);
                double mode = unit(hash(shapeHash ^ MODE_SALT, cx, cz));

                boolean requestedHotspot = mode < 0.50;
                boolean requestedTrench = mode >= 0.50 && mode < 0.80;
                boolean requestedRidge = mode >= 0.80;

                Anchor selected;
                double bestScore = -1.0;
                if (requestedHotspot) {
                    selected = hotspotAnchor(cx, cz, shapeHash, cellSize);
                } else {
                    selected = bestTectonicAnchor(
                        cx, cz, shapeHash, cellSize, tectonics, requestedTrench
                    );
                    bestScore = selected.score;
                }

                for (int i = 0; i < THRESHOLDS.length; i++) {
                    Anchor finalAnchor = selected;
                    boolean fallback = !requestedHotspot
                        && (selected == null || bestScore < THRESHOLDS[i]);

                    if (fallback) {
                        finalAnchor = hotspotAnchor(cx, cz, shapeHash, cellSize);
                    }

                    String type = requestedHotspot || fallback
                        ? "HOTSPOT"
                        : requestedTrench ? "TRENCH" : "RIDGE";

                    result[i].addGroup(
                        type, requestedHotspot, requestedTrench,
                        requestedRidge, fallback, finalAnchor,
                        cx, cz, shapeHash, islandSize, cellSize
                    );
                }
            }
        }
        return result;
    }

    private static Anchor bestTectonicAnchor(
            long cellX, long cellZ, long shapeHash, double cellSize,
            TectonicPlateGenerator tectonics, boolean trench
    ) {
        double bestScore = Double.NEGATIVE_INFINITY;
        Anchor best = null;

        for (int candidate = 0; candidate < CANDIDATE_COUNT; candidate++) {
            long candidateHash = hash(
                shapeHash ^ CANDIDATE_SALT,
                cellX + candidate, cellZ - candidate
            );
            double x = (
                cellX + 0.08 + unit(candidateHash) * 0.84
            ) * cellSize;
            double z = (
                cellZ + 0.08 + unit(
                    candidateHash ^ 0x9E3779B97F4A7C15L
                ) * 0.84
            ) * cellSize;

            TectonicPlateGenerator.Sample sample = tectonics.sample(
                (int) Math.round(x), (int) Math.round(z)
            );
            double score = trench
                ? sample.trenchFactor()
                : sample.ridgeFactor();

            if (score > bestScore) {
                bestScore = score;
                double axisX = -sample.boundaryNormalZ();
                double axisZ = sample.boundaryNormalX();

                if (axisX < 0.0 || (axisX == 0.0 && axisZ < 0.0)) {
                    axisX = -axisX;
                    axisZ = -axisZ;
                }
                best = new Anchor(x, z, axisX, axisZ, score);
            }
        }
        return best;
    }

    private static Anchor hotspotAnchor(
            long cellX, long cellZ, long shapeHash, double cellSize
    ) {
        double x = (
            cellX + 0.22 + unit(hash(
                shapeHash ^ 0x9E3779B97F4A7C15L, cellX, cellZ
            )) * 0.56
        ) * cellSize;
        double z = (
            cellZ + 0.22 + unit(hash(
                shapeHash ^ 0xC2B2AE3D27D4EB4FL, cellZ, cellX
            )) * 0.56
        ) * cellSize;
        double angle = unit(hash(
            shapeHash ^ 0xA4093822299F31D0L, cellX, cellZ
        )) * Math.PI;

        return new Anchor(x, z, Math.cos(angle), Math.sin(angle), 0.0);
    }

    private static void printTotals(String label, double threshold, Totals t) {
        System.out.printf(
            "%n--- %s | threshold=%.3f ---%n"
            + "groups=%d | directHotspot=%d | requestedTrench=%d | requestedRidge=%d%n"
            + "acceptedTrench=%d | acceptedRidge=%d | trenchFallback=%d | ridgeFallback=%d%n"
            + "finalHotspot=%d (direct + fallback) | finalTrench=%d | finalRidge=%d%n"
            + "partCenters=%d (expected groups x 3)%n",
            label, threshold, t.groups, t.directHotspot, t.requestedTrench,
            t.requestedRidge, t.acceptedTrench, t.acceptedRidge,
            t.trenchFallback, t.ridgeFallback, t.finalHotspot,
            t.finalTrench, t.finalRidge, t.partCenters
        );
        printSpatialLine("ANCHOR ALL", t.anchorTiles[0]);
        printSpatialLine("ANCHOR HOTSPOT", t.anchorTiles[1]);
        printSpatialLine("ANCHOR TRENCH", t.anchorTiles[2]);
        printSpatialLine("ANCHOR RIDGE", t.anchorTiles[3]);
        printSpatialLine("3-PART CENTERS ALL", t.partTiles[0]);
        printSpatialLine("3-PART CENTERS HOTSPOT", t.partTiles[1]);
        printSpatialLine("3-PART CENTERS TRENCH", t.partTiles[2]);
        printSpatialLine("3-PART CENTERS RIDGE", t.partTiles[3]);
    }

    private static void printSpatialLine(String label, long[] counts) {
        long total = 0;
        long max = 0;
        int active = 0;
        double entropy = 0.0;
        double sum = 0.0;
        double sumSq = 0.0;

        for (long count : counts) {
            total += count;
            max = Math.max(max, count);
            if (count > 0) active++;
        }
        for (long count : counts) {
            double p = total == 0 ? 0.0 : (double) count / total;
            if (p > 0.0) entropy -= p * Math.log(p);
            sum += count;
            sumSq += (double) count * count;
        }
        double mean = sum / TILES;
        double variance = Math.max(0.0, sumSq / TILES - mean * mean);
        double cv = mean > 1.0e-12 ? Math.sqrt(variance) / mean : 0.0;
        double normalizedEntropy = active > 1 ? entropy / Math.log(active) : 0.0;

        System.out.printf(
            "%s | total=%d activeTiles=%d/81 CV=%.3f entropy=%.3f maxTileShare=%.3f%n",
            label, total, active, cv, normalizedEntropy,
            total == 0 ? 0.0 : (double) max / total
        );
    }

    private static void printHeatmaps(String label, double threshold, Totals t) {
        System.out.printf("%n--- FINAL GROUP-ANCHOR MAPS: %s threshold=%.3f ---%n",
            label, threshold);
        printMap("ALL", t.anchorTiles[0]);
        printMap("HOTSPOT", t.anchorTiles[1]);
        printMap("TRENCH", t.anchorTiles[2]);
        printMap("RIDGE", t.anchorTiles[3]);

        System.out.printf("%n--- THREE-PART CENTER MAPS: %s threshold=%.3f ---%n",
            label, threshold);
        printMap("ALL", t.partTiles[0]);
        printMap("HOTSPOT", t.partTiles[1]);
        printMap("TRENCH", t.partTiles[2]);
        printMap("RIDGE", t.partTiles[3]);
    }

    private static void printMap(String label, long[] values) {
        System.out.println(label + " (Z north-to-south, X west-to-east)");
        System.out.println("       X: 0 1 2 3 4 5 6 7 8");
        for (int z = BINS - 1; z >= 0; z--) {
            StringBuilder line = new StringBuilder(String.format("    %2d | ", z));
            for (int x = 0; x < BINS; x++) {
                long count = values[z * BINS + x];
                char symbol = count == 0 ? '.'
                    : count < 3 ? '1'
                    : count < 7 ? '2'
                    : count < 13 ? '3'
                    : count < 22 ? '4' : '5';
                line.append(symbol);
            }
            System.out.println(line);
        }
    }

    private static int tile(double blockX, double blockZ, double cellSize) {
        long cellX = (long) Math.floor(blockX / cellSize);
        long cellZ = (long) Math.floor(blockZ / cellSize);
        int x = Math.max(0, Math.min(BINS - 1, (int) ((cellX + 40) / 9)));
        int z = Math.max(0, Math.min(BINS - 1, (int) ((cellZ + 40) / 9)));
        return z * BINS + x;
    }

    private static long hash(long base, long x, long z) {
        return mix64(base
            ^ (x * 0x9E3779B97F4A7C15L)
            ^ (z * 0xC2B2AE3D27D4EB4FL));
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    private static double unit(long value) {
        return (value >>> 11) * 0x1.0p-53;
    }

    private record Anchor(
        double x, double z, double axisX, double axisZ, double score
    ) {}

    private static final class Totals {
        long groups, directHotspot, requestedTrench, requestedRidge;
        long acceptedTrench, acceptedRidge, trenchFallback, ridgeFallback;
        long finalHotspot, finalTrench, finalRidge, partCenters;
        final long[][] anchorTiles = new long[4][TILES];
        final long[][] partTiles = new long[4][TILES];

        void addGroup(
                String type, boolean direct, boolean requestedTrench,
                boolean requestedRidge, boolean fallback, Anchor anchor,
                long cellX, long cellZ, long shapeHash,
                double islandSize, double cellSize
        ) {
            groups++;
            if (direct) directHotspot++;
            if (requestedTrench) this.requestedTrench++;
            if (requestedRidge) this.requestedRidge++;

            int category;
            if ("HOTSPOT".equals(type)) {
                category = 1;
                finalHotspot++;
                if (fallback && requestedTrench) trenchFallback++;
                if (fallback && requestedRidge) ridgeFallback++;
            } else if ("TRENCH".equals(type)) {
                category = 2;
                acceptedTrench++;
                finalTrench++;
            } else {
                category = 3;
                acceptedRidge++;
                finalRidge++;
            }

            int anchorTile = tile(anchor.x, anchor.z, cellSize);
            anchorTiles[0][anchorTile]++;
            anchorTiles[category][anchorTile]++;

            for (int part = 0; part < 3; part++) {
                long partHash = hash(
                    shapeHash ^ (PART_SALT * (part + 1L)),
                    cellX + part, cellZ - part
                );
                double offset;
                if (part == 0) {
                    offset = 0.0;
                } else {
                    offset = (part == 1 ? -1.0 : 1.0)
                        * islandSize * (0.22 + unit(partHash) * 0.12);
                }
                double centerX = anchor.x + anchor.axisX * offset;
                double centerZ = anchor.z + anchor.axisZ * offset;
                int partTile = tile(centerX, centerZ, cellSize);
                partTiles[0][partTile]++;
                partTiles[category][partTile]++;
                partCenters++;
            }
        }

        void merge(Totals other) {
            groups += other.groups;
            directHotspot += other.directHotspot;
            requestedTrench += other.requestedTrench;
            requestedRidge += other.requestedRidge;
            acceptedTrench += other.acceptedTrench;
            acceptedRidge += other.acceptedRidge;
            trenchFallback += other.trenchFallback;
            ridgeFallback += other.ridgeFallback;
            finalHotspot += other.finalHotspot;
            finalTrench += other.finalTrench;
            finalRidge += other.finalRidge;
            partCenters += other.partCenters;
            for (int category = 0; category < 4; category++) {
                for (int tile = 0; tile < TILES; tile++) {
                    anchorTiles[category][tile] += other.anchorTiles[category][tile];
                    partTiles[category][tile] += other.partTiles[category][tile];
                }
            }
        }
    }
}
