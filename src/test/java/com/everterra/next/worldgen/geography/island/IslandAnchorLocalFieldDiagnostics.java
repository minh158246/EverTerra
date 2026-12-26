package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

public final class IslandAnchorLocalFieldDiagnostics {
    private static final long CELL_SALT = 0x243F6A8885A308D3L;
    private static final long SHAPE_SALT = 0x13198A2E03707344L;
    private static final long CANDIDATE_SALT = 0x082EFA98EC4E6C89L;
    private static final long MODE_SALT = 0x452821E638D01377L;
    private static final long TECTONIC_SALT = 0x6A09E667F3BCC909L;
    private static final long[] SEEDS = {
        123456789L, 987654321L, 20261112L, 8675309L, 314159265L
    };

    private IslandAnchorLocalFieldDiagnostics() {}

    public static void main(String[] args) {
        GeographyConfig config = GeographyConfig.defaults();
        double cellSize = config.islandSizeKm() * 1000.0 * 2.8;
        List<Anchor> all = new ArrayList<>();

        for (long seed : SEEDS) {
            all.addAll(findAnchors(seed, config, cellSize));
        }

        List<Anchor> turns = all.stream()
            .filter(a -> a.turn > 20.0)
            .sorted(Comparator.comparingDouble(Anchor::turn).reversed())
            .limit(8).toList();

        List<Anchor> coverage = all.stream()
            .filter(a -> a.coverage < 0.50)
            .sorted(Comparator.comparingDouble(Anchor::coverage))
            .limit(8).toList();

        Map<String, Anchor> selected = new LinkedHashMap<>();
        for (Anchor a : turns) selected.put(a.key(), a);
        for (Anchor a : coverage) selected.put(a.key(), a);

        System.out.println("ISLAND LOCAL FIELD DIAGNOSTICS");
        System.out.println("Selected high-turn and low-coverage production anchors");
        System.out.println("Dense transect step=2km | cross-section step=5km");

        for (Anchor a : selected.values()) {
            inspect(a, config);
        }

        System.out.println("\nLOCAL FIELD DIAGNOSTICS COMPLETE");
    }

    private static List<Anchor> findAnchors(
            long worldSeed, GeographyConfig config, double cellSize) {
        GeographyEngine engine = new GeographyEngine(worldSeed, config);
        long islandSeed = engine.seeds().islandSeed();
        long oceanSeed = engine.seeds().oceanSeed();

        TectonicPlateGenerator gen = new TectonicPlateGenerator(
            oceanSeed ^ TECTONIC_SALT,
            config.oceanBasinSizeKm() * 1000.0 * 0.62
        );

        List<Anchor> result = new ArrayList<>();

        for (long cz = -40; cz <= 40; cz++) {
            for (long cx = -40; cx <= 40; cx++) {
                long cellHash = hash(islandSeed ^ CELL_SALT, cx, cz);
                if (unit(cellHash) >= config.islandDensity()) continue;

                long shapeHash = hash(cellHash ^ SHAPE_SALT, cx, cz);
                double mode = unit(hash(shapeHash ^ MODE_SALT, cx, cz));
                if (mode < 0.50) continue;

                boolean trench = mode < 0.80;
                double best = -1.0;
                double bx = 0.0, bz = 0.0;
                int candidate = -1;
                TectonicPlateGenerator.Sample center = null;

                for (int i = 0; i < 24; i++) {
                    long h = hash(shapeHash ^ CANDIDATE_SALT, cx + i, cz - i);
                    double x = (cx + 0.08 + unit(h) * 0.84) * cellSize;
                    double z = (cz + 0.08 + unit(
                        h ^ 0x9E3779B97F4A7C15L) * 0.84) * cellSize;

                    TectonicPlateGenerator.Sample s =
                        gen.sample((int)Math.round(x), (int)Math.round(z));
                    double score = trench ? s.trenchFactor() : s.ridgeFactor();

                    if (score > best) {
                        best = score;
                        bx = x;
                        bz = z;
                        candidate = i;
                        center = s;
                    }
                }

                if (best < 0.025 || center == null) continue;

                double tx = -center.boundaryNormalZ();
                double tz = center.boundaryNormalX();
                if (tx < 0.0 || (tx == 0.0 && tz < 0.0)) {
                    tx = -tx;
                    tz = -tz;
                }

                double[] stats = coarseMeasure(gen, bx, bz, tx, tz, trench);
                if (stats[0] < 0.50 || stats[1] > 20.0) {
                    result.add(new Anchor(
                        worldSeed, cx, cz, candidate, trench,
                        bx, bz, tx, tz, best, stats[0], stats[1]
                    ));
                }
            }
        }
        return result;
    }

    // Same 7x5 sampling layout as IslandAnchorDeepSurvey.
    private static double[] coarseMeasure(
            TectonicPlateGenerator gen, double x, double z,
            double tx, double tz, boolean trench) {
        TectonicPlateGenerator.Sample center =
            gen.sample((int)Math.round(x), (int)Math.round(z));

        int active = 0;
        double maxTurn = 0.0;

        for (int along = -75; along <= 75; along += 25) {
            for (int across = -40; across <= 40; across += 20) {
                double px = x + tx * along * 1000.0 - tz * across * 1000.0;
                double pz = z + tz * along * 1000.0 + tx * across * 1000.0;
                TectonicPlateGenerator.Sample s =
                    gen.sample((int)Math.round(px), (int)Math.round(pz));

                double target = trench ? s.trenchFactor() : s.ridgeFactor();
                if (target >= 0.10) {
                    active++;
                    maxTurn = Math.max(maxTurn, angleBetween(
                        center.boundaryNormalX(), center.boundaryNormalZ(),
                        s.boundaryNormalX(), s.boundaryNormalZ()
                    ));
                }
            }
        }
        return new double[] { active / 35.0, maxTurn };
    }

    private static void inspect(Anchor a, GeographyConfig config) {
        GeographyEngine engine = new GeographyEngine(a.seed, config);
        TectonicPlateGenerator gen = new TectonicPlateGenerator(
            engine.seeds().oceanSeed() ^ TECTONIC_SALT,
            config.oceanBasinSizeKm() * 1000.0 * 0.62
        );

        TectonicPlateGenerator.Sample center =
            gen.sample((int)Math.round(a.x), (int)Math.round(a.z));

        System.out.printf(
            "%n=== %s seed=%d cell=(%d,%d) candidate=%d ===%n",
            a.trench ? "TRENCH" : "RIDGE",
            a.seed, a.cx, a.cz, a.candidate
        );
        System.out.printf(
            "score=%.3f coarseCoverage=%.2f coarseMaxTurn=%.1fdeg "
            + "position=(%.0f,%.0f)%n",
            a.score, a.coverage, a.turn, a.x, a.z
        );
        System.out.printf(
            "center: B=%.3f R=%.3f T=%.3f X=%.3f normal=(%.3f,%.3f)%n",
            center.boundaryFactor(), center.ridgeFactor(),
            center.trenchFactor(), center.transformFactor(),
            center.boundaryNormalX(), center.boundaryNormalZ()
        );

        System.out.println("CENTERLINE: along_km target boundary opposite turn motion");
        for (int km = -100; km <= 100; km += 2) {
            TectonicPlateGenerator.Sample s = sample(
                gen, a, km, 0.0
            );
            double target = target(s, a.trench);
            double opposite = opposite(s, a.trench);
            double turn = angleBetween(
                center.boundaryNormalX(), center.boundaryNormalZ(),
                s.boundaryNormalX(), s.boundaryNormalZ()
            );

            if (km % 10 == 0 || turn >= 15.0
                    || (target < 0.10 && km % 4 == 0)) {
                System.out.printf(
                    "%4d  %.3f  %.3f  %.3f  %5.1f  %s%n",
                    km, target, s.boundaryFactor(), opposite,
                    turn, motion(s)
                );
            }
        }

        System.out.println("CROSS-SECTION at anchor: across_km target boundary turn");
        for (int km = -60; km <= 60; km += 5) {
            TectonicPlateGenerator.Sample s = sample(gen, a, 0.0, km);
            double turn = angleBetween(
                center.boundaryNormalX(), center.boundaryNormalZ(),
                s.boundaryNormalX(), s.boundaryNormalZ()
            );
            System.out.printf(
                "%4d  %.3f  %.3f  %5.1f%n",
                km, target(s, a.trench), s.boundaryFactor(), turn
            );
        }
    }

    private static TectonicPlateGenerator.Sample sample(
            TectonicPlateGenerator gen, Anchor a,
            double alongKm, double acrossKm) {
        double px = a.x + a.tx * alongKm * 1000.0
            - a.tz * acrossKm * 1000.0;
        double pz = a.z + a.tz * alongKm * 1000.0
            + a.tx * acrossKm * 1000.0;
        return gen.sample((int)Math.round(px), (int)Math.round(pz));
    }

    private static double target(TectonicPlateGenerator.Sample s, boolean trench) {
        return trench ? s.trenchFactor() : s.ridgeFactor();
    }

    private static double opposite(TectonicPlateGenerator.Sample s, boolean trench) {
        return trench ? s.ridgeFactor() : s.trenchFactor();
    }

    private static String motion(TectonicPlateGenerator.Sample s) {
        double r = s.ridgeFactor();
        double t = s.trenchFactor();
        double x = s.transformFactor();
        if (r >= t && r >= x && r >= 0.10) return "RIDGE";
        if (t >= r && t >= x && t >= 0.10) return "TRENCH";
        if (x >= 0.10) return "TRANSFORM";
        return "QUIET";
    }

    private static double angleBetween(
            double ax, double az, double bx, double bz) {
        double dot = Math.abs(ax * bx + az * bz);
        return Math.toDegrees(Math.acos(Math.max(0.0, Math.min(1.0, dot))));
    }

    private static long hash(long base, long x, long z) {
        return mix64(base ^ (x * 0x9E3779B97F4A7C15L)
            ^ (z * 0xC2B2AE3D27D4EB4FL));
    }

    private static long mix64(long v) {
        v = (v ^ (v >>> 30)) * 0xBF58476D1CE4E5B9L;
        v = (v ^ (v >>> 27)) * 0x94D049BB133111EBL;
        return v ^ (v >>> 31);
    }

    private static double unit(long v) {
        return (mix64(v) >>> 11) * 0x1.0p-53;
    }

    private record Anchor(
        long seed, long cx, long cz, int candidate, boolean trench,
        double x, double z, double tx, double tz,
        double score, double coverage, double turn
    ) {
        String key() { return seed + ":" + cx + ":" + cz; }
    }
}
