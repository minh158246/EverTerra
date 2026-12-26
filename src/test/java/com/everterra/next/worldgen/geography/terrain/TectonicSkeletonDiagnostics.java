package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;

import java.util.Arrays;

public final class TectonicSkeletonDiagnostics {

    private static final int N = 481;
    private static final int STEP = 50_000;
    private static final double THRESHOLD = 0.50;
    private static final long[] SEEDS = {
            123456789L, 987654321L, 20261112L
    };

    private TectonicSkeletonDiagnostics() {}

    public static void main(String[] args) {
        GeographyConfig config = GeographyConfig.defaults();

        for (long seed : SEEDS) {
            GeographyEngine engine = new GeographyEngine(seed);
            TectonicPlateGenerator generator =
                    new TectonicPlateGenerator(
                            engine.seeds().oceanSeed()
                                    ^ 0x6A09E667F3BCC909L,
                            config.oceanBasinSizeKm() * 1000.0 * 0.62
                    );

            int size = N * N;
            boolean[] ridge = new boolean[size];
            boolean[] trench = new boolean[size];
            double[] nx = new double[size];
            double[] nz = new double[size];
            double[] ridgeField = new double[size];
            double[] trenchField = new double[size];
            for (int z = 0; z < N; z++) {
                for (int x = 0; x < N; x++) {
                    int i = z * N + x;
                    TectonicPlateGenerator.Sample s = generator.sample(
                            (x - N / 2) * STEP,
                            (z - N / 2) * STEP
                    );

                    ridgeField[i] = s.ridgeFactor();
                    trenchField[i] = s.trenchFactor();
                    ridge[i] = ridgeField[i] >= THRESHOLD;
                    trench[i] = trenchField[i] >= THRESHOLD;
                    nx[i] = s.boundaryNormalX();
                    nz[i] = s.boundaryNormalZ();
                }
            }

            printTopologyReport("RIDGE", ridgeField, seed);
            printTopologyReport("TRENCH", trenchField, seed);
            printComponentLineage("RIDGE", ridgeField, seed);
            printComponentLineage("TRENCH", trenchField, seed);



            System.out.println("\n========== SEED " + seed + " ==========");
            analyze("RIDGE", ridge, ridgeField, nx, nz, seed);
            analyze("TRENCH", trench, trenchField, nx, nz, seed);
        }
    }

    private static void analyze(
            String name, boolean[] source, double[] field,
            double[] nx, double[] nz, long seed
    ) {
        boolean[] skeleton = thin(source);

        int sourceComponents8 = countComponents8(source);
        int skeletonComponents8 = countComponents8(skeleton);
        System.out.printf(
                "  CONNECTIVITY_8 | source=%d | skeleton=%d | delta=%+d | %s%n",
                sourceComponents8,
                skeletonComponents8,
                skeletonComponents8 - sourceComponents8,
                sourceComponents8 == skeletonComponents8 ? "PRESERVED" : "CHANGED"
        );

        if (seed == 20261112L && name.equals("RIDGE")) {
            // Interior curvature candidate: RIDGE path 7, around (334,268).
            printSourceSkeletonField(source, skeleton, field, 334, 268, 10);
            printThresholdSensitivity(field, 334, 268, 10);
            printNumericFieldEvidence(
                    "RIDGE path 7 candidate", source, skeleton, field,
                    334, 268, 6
            );

            // Separate weak-saddle candidate retained for threshold analysis.
            printSourceSkeletonField(source, skeleton, field, 330, 358, 24);
            printThresholdSensitivity(field, 330, 358, 24);
        }
        if (seed == 123456789L && name.equals("TRENCH")) {
            // Interior curvature candidate: TRENCH path 21, around (419,244).
            printSourceSkeletonField(source, skeleton, field, 421, 245, 10);
            printThresholdSensitivity(field, 421, 245, 10);
            printNumericFieldEvidence(
                    "TRENCH path 21 candidate", source, skeleton, field,
                    419, 244, 6
            );
        }
        if (seed == 987654321L && name.equals("RIDGE")) {
            printSourceSkeletonField(source, skeleton, field, 241, 50, 9);
            printThresholdSensitivity(field, 241, 50, 9);
            printSourceSkeletonField(source, skeleton, field, 229, 26, 18);
            printThresholdSensitivity(field, 229, 26, 18);
        }
        if (seed == 987654321L && name.equals("TRENCH")) {
            printSourceSkeletonField(source, skeleton, field, 127, 365, 25);
            printThresholdSensitivity(field, 127, 365, 25);
            printSourceSkeletonField(source, skeleton, field, 200, 465, 25);
            printThresholdSensitivity(field, 200, 465, 25);
        }
        int pixels = 0;
        int endpoints = 0;
        int branchPixels = 0;
        int edges = 0;

        double lengthKm = 0.0;

        for (int z = 0; z < N; z++) {
            for (int x = 0; x < N; x++) {
                int i = z * N + x;
                if (!skeleton[i]) continue;

                pixels++;
                int neighbors = neighborCount(skeleton, x, z);

                if (neighbors == 1) endpoints++;
                if (neighbors >= 3) branchPixels++;

                if (x + 1 < N && skeleton[i + 1]) {
                    lengthKm += STEP / 1000.0;
                    edges++;
                }
                if (z + 1 < N && skeleton[i + N]) {
                    lengthKm += STEP / 1000.0;
                    edges++;
                }
                if (x + 1 < N && z + 1 < N && skeleton[i + N + 1]) {
                    lengthKm += STEP * Math.sqrt(2.0) / 1000.0;
                    edges++;
                }
                if (x > 0 && z + 1 < N && skeleton[i + N - 1]) {
                    lengthKm += STEP * Math.sqrt(2.0) / 1000.0;
                    edges++;
                }
            }
        }

        double alignment = 0.0;
        int alignmentCount = 0;

        int[] branchStats = analyzeBranchClusters(skeleton);
        double[] graphStats = analyzeSkeletonGraph(skeleton);
        analyzeMultiScaleBend(skeleton);
        analyzePathAwareCurvature(name, skeleton);

        for (int z = 5; z < N - 5; z++) {
            for (int x = 5; x < N - 5; x++) {
                int i = z * N + x;
                if (!skeleton[i]) continue;

                double sx = 0.0, sz = 0.0;
                double sxx = 0.0, szz = 0.0, sxz = 0.0;
                int count = 0;

                for (int dz = -5; dz <= 5; dz++) {
                    for (int dx = -5; dx <= 5; dx++) {
                        if (dx * dx + dz * dz > 25) continue;
                        if (!skeleton[i + dz * N + dx]) continue;

                        sx += dx;
                        sz += dz;
                        sxx += dx * dx;
                        szz += dz * dz;
                        sxz += dx * dz;
                        count++;
                    }
                }

                if (count < 3) continue;

                double vx = sxx / count - (sx / count) * (sx / count);
                double vz = szz / count - (sz / count) * (sz / count);
                double cov = sxz / count - (sx / count) * (sz / count);

                double angle = 0.5 * Math.atan2(
                        2.0 * cov, vx - vz
                );

                double tx = Math.cos(angle);
                double tz = Math.sin(angle);

                double tangentX = -nz[i];
                double tangentZ = nx[i];

                alignment += Math.abs(
                        tx * tangentX + tz * tangentZ
                );
                alignmentCount++;
            }
        }

        System.out.printf(
                "%s T=%.2f | source=%d | skeleton=%d"
                        + " | length=%.1f km | edges=%d%n",
                name, THRESHOLD, countTrue(source), pixels,
                lengthKm, edges
        );

        System.out.printf(
                "  Endpoints=%d | branch pixels=%d"
                        + " | local tangent agreement=%.4f"
                        + " | measured points=%d%n",
                endpoints, branchPixels,
                alignmentCount == 0 ? 0.0 : alignment / alignmentCount,
                alignmentCount
        );

        System.out.printf(
                "  Branch clusters=%d | external exits=%d | avg cluster size=%.2f | largest=%d%n",
                branchStats[0], branchStats[3],
                branchStats[0] == 0 ? 0.0 : (double) branchStats[1] / branchStats[0],
                branchStats[2]
        );


    }

    private static void analyzeMultiScaleBend(boolean[] skeleton) {
        double[] turns = new double[countTrue(skeleton)];
        int[] pointX = new int[turns.length];
        int[] pointZ = new int[turns.length];
        int[] neighborDegrees = new int[turns.length];

        int used = 0;
        int excluded = 0;

        for (int z = 8; z < N - 8; z++) {
            for (int x = 8; x < N - 8; x++) {
                int i = z * N + x;
                if (!skeleton[i]) continue;

                double[] shortTangent = principalTangent(skeleton, x, z, 3);
                double[] longTangent = principalTangent(skeleton, x, z, 8);

                if (shortTangent == null || longTangent == null) {
                    excluded++;
                    continue;
                }

                double dot = Math.abs(
                        shortTangent[0] * longTangent[0]
                        + shortTangent[1] * longTangent[1]
                );

                dot = Math.max(-1.0, Math.min(1.0, dot));
                double turn = Math.toDegrees(Math.acos(dot));

                int degree = 0;
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;

                        int nx = x + dx;
                        int nz = z + dz;

                        if (nx < 0 || nx >= N || nz < 0 || nz >= N) continue;
                        if (skeleton[nz * N + nx]) degree++;
                    }
                }

                turns[used] = turn;
                pointX[used] = x;
                pointZ[used] = z;
                neighborDegrees[used] = degree;
                used++;
            }
        }

        if (used == 0) {
            System.out.println("  MULTISCALE BEND | no valid measurements");
            return;
        }

        double[] sortedTurns = Arrays.copyOf(turns, used);
        Arrays.sort(sortedTurns);

        double sum = 0.0;
        int over30 = 0;
        int over45 = 0;
        int over60 = 0;

        for (int i = 0; i < used; i++) {
            sum += turns[i];
            if (turns[i] > 30.0) over30++;
            if (turns[i] > 45.0) over45++;
            if (turns[i] > 60.0) over60++;
        }

        double average = sum / used;
        double p95 = sortedTurns[Math.min(
                used - 1, (int) Math.ceil(used * 0.95) - 1
        )];
        double maximum = sortedTurns[used - 1];

        System.out.printf(
                "  MULTISCALE BEND | measured=%d | excluded=%d"
                        + " | mean=%.2f deg | P95=%.2f deg | max=%.2f deg%n",
                used, excluded, average, p95, maximum
        );

        System.out.printf(
                "  TURN DISTRIBUTION | >30deg=%d (%.2f%%)"
                        + " | >45deg=%d (%.2f%%) | >60deg=%d (%.2f%%)%n",
                over30, 100.0 * over30 / used,
                over45, 100.0 * over45 / used,
                over60, 100.0 * over60 / used
        );

        System.out.println("  TOP BEND POINTS | gridX gridZ | angle | 8-neighbor-degree");

        boolean[] reported = new boolean[used];
        int limit = Math.min(10, used);

        for (int rank = 0; rank < limit; rank++) {
            int best = -1;

            for (int i = 0; i < used; i++) {
                if (reported[i]) continue;
                if (best < 0 || turns[i] > turns[best]) best = i;
            }

            if (best < 0) break;
            reported[best] = true;

            System.out.printf(
                    "    #%d | (%d,%d) | %.2f deg | degree=%d%s%n",
                    rank + 1,
                    pointX[best],
                    pointZ[best],
                    turns[best],
                    neighborDegrees[best],
                    neighborDegrees[best] >= 3 ? " [BRANCH/CONTACT]" : ""
            );

            if (turns[best] > 30.0) {
                printSkeletonNeighborhood(
                        skeleton, pointX[best], pointZ[best], 5
                );
            }
        }
    }
    private static void analyzePathAwareCurvature(String name, boolean[] skeleton) {
        final boolean pruneDiagonal = true;
        int size = N * N;
        int skeletonCount = countTrue(skeleton);

        int[] degree = new int[size];
        for (int i = 0; i < size; i++) {
            if (!skeleton[i]) continue;

            int x = i % N;
            int z = i / N;
            int d = 0;

            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dz == 0) continue;
                    if (graphConnection(skeleton, x, z, dx, dz, pruneDiagonal)) {
                        d++;
                    }
                }
            }
            degree[i] = d;
        }

        boolean[] visitedEdges = new boolean[size * 8];
        int[] path = new int[skeletonCount + 2];
        double[] turns = new double[skeletonCount];
        double[] physical100 = new double[skeletonCount * 8];
        double[] physical200 = new double[skeletonCount * 8];
        double[] physical400 = new double[skeletonCount * 8];
        double[] physical600 = new double[skeletonCount * 8];
        int physical100Count = 0;
        int physical200Count = 0;
        int physical400Count = 0;
        int physical600Count = 0;
        int turnCount = 0;

        int endpointEndpoint = 0;
        int endpointBranch = 0;
        int branchBranch = 0;
        int loopCount = 0;
        int otherCount = 0;
        int pathCount = 0;
        int boundaryPathCount = 0;
        int internalPathCount = 0;
        double[] pathLengths = new double[skeletonCount * 4 + 1];
        int pathLengthCount = 0;

        double[] boundaryPathLengths = new double[skeletonCount * 4 + 1];
        int boundaryPathLengthCount = 0;

        double[] internalPathLengths = new double[skeletonCount * 4 + 1];
        int internalPathLengthCount = 0;

        // Trace paths beginning at endpoints or junctions.
        for (int start = 0; start < size; start++) {
            if (!skeleton[start] || degree[start] == 0 || degree[start] == 2) {
                continue;
            }

            int x = start % N;
            int z = start / N;

            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dz == 0) continue;
                    if (!graphConnection(skeleton, x, z, dx, dz, pruneDiagonal)) {
                        continue;
                    }

                    int next = (z + dz) * N + x + dx;
                    if (isPathEdgeVisited(visitedEdges, start, next)) continue;

                    int length = traceSkeletonPath(
                            skeleton, degree, visitedEdges, start, next, path
                    );
                    if (length < 2) continue;

                    pathCount++;
                    if (pathTouchesBoundary(path, length)) {
                        boundaryPathCount++;
                    } else {
                        internalPathCount++;
                    }
                    double pathLengthKm = calculatePathLengthKm(path, length);
                    pathLengths[pathLengthCount++] = pathLengthKm;

                    if (pathTouchesBoundary(path, length)) {
                        boundaryPathLengths[boundaryPathLengthCount++] = pathLengthKm;
                    } else {
                        internalPathLengths[internalPathLengthCount++] = pathLengthKm;
                        printInternalPathDetail(name, pathCount, path, length, degree);
                    }
                    if (pathLengths[pathLengthCount - 1] < 250.0) {
                        printShortPathDetail(name, pathCount, path, length, degree);
                    }

                    int end = path[length - 1];
                    boolean startBranch = degree[start] > 2;
                    boolean endBranch = degree[end] > 2;
                    boolean startEnd = degree[start] == 1;
                    boolean endEnd = degree[end] == 1;

                    if (startEnd && endEnd) {
                        endpointEndpoint++;
                    } else if ((startEnd && endBranch) || (startBranch && endEnd)) {
                        endpointBranch++;
                    } else if (startBranch && endBranch) {
                        branchBranch++;
                    } else {
                        otherCount++;
                    }

                    turnCount += collectPathCurvature(
                            path, length, turns, turnCount
                    );
                    physical100Count += collectPhysicalPathCurvature(
                            path, length, physical100, physical100Count, 100.0,
                            name, pathCount
                    );
                    physical200Count += collectPhysicalPathCurvature(
                            path, length, physical200, physical200Count, 200.0,
                            name, pathCount
                    );
                    physical400Count += collectPhysicalPathCurvature(
                            path, length, physical400, physical400Count, 400.0,
                            name, pathCount
                    );
                    physical600Count += collectPhysicalPathCurvature(
                            path, length, physical600, physical600Count, 600.0,
                            name, pathCount
                    );
                }
            }
        }

        // Remaining unvisited degree-2 edges belong to closed loops.
        for (int start = 0; start < size; start++) {
            if (!skeleton[start] || degree[start] != 2) continue;

            int x = start % N;
            int z = start / N;

            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dz == 0) continue;
                    if (!graphConnection(skeleton, x, z, dx, dz, pruneDiagonal)) {
                        continue;
                    }

                    int next = (z + dz) * N + x + dx;
                    if (isPathEdgeVisited(visitedEdges, start, next)) continue;

                    int length = traceSkeletonPath(
                            skeleton, degree, visitedEdges, start, next, path
                    );
                    if (length < 2) continue;

                    loopCount++;
                    pathCount++;
                    if (pathTouchesBoundary(path, length)) {
                        boundaryPathCount++;
                    } else {
                        internalPathCount++;
                    }
                    double pathLengthKm = calculatePathLengthKm(path, length);
                    pathLengths[pathLengthCount++] = pathLengthKm;

                    if (pathTouchesBoundary(path, length)) {
                        boundaryPathLengths[boundaryPathLengthCount++] = pathLengthKm;
                    } else {
                        internalPathLengths[internalPathLengthCount++] = pathLengthKm;
                        printInternalPathDetail(name, pathCount, path, length, degree);
                    }
                    if (pathLengths[pathLengthCount - 1] < 250.0) {
                        printShortPathDetail(name, pathCount, path, length, degree);
                    }

                    turnCount += collectPathCurvature(
                            path, length, turns, turnCount
                    );
                    physical100Count += collectPhysicalPathCurvature(
                            path, length, physical100, physical100Count, 100.0,
                            name, pathCount
                    );
                    physical200Count += collectPhysicalPathCurvature(
                            path, length, physical200, physical200Count, 200.0,
                            name, pathCount
                    );
                    physical400Count += collectPhysicalPathCurvature(
                            path, length, physical400, physical400Count, 400.0,
                            name, pathCount
                    );
                    physical600Count += collectPhysicalPathCurvature(
                            path, length, physical600, physical600Count, 600.0,
                            name, pathCount
                    );
                }
            }
        }

        System.out.printf(
                "      PATH-AWARE GRAPH | PRUNED_8 | paths=%d | loops=%d%n",
                pathCount, loopCount
        );
        System.out.printf(
                "      PATH CLASSES | endpoint-endpoint=%d | endpoint-branch=%d"
                        + " | branch-branch=%d | other=%d%n",
                endpointEndpoint, endpointBranch, branchBranch, otherCount
        );
        printPathLengthStats("ALL", pathLengths, pathLengthCount, loopCount);
        printPathLengthStats("BOUNDARY", boundaryPathLengths, boundaryPathLengthCount, 0);
        printPathLengthStats("INTERNAL", internalPathLengths, internalPathLengthCount, 0);
        System.out.printf(
                "      PATH BOUNDARY DISTRIBUTION | boundary=%d | internal=%d | total=%d%n",
                boundaryPathCount, internalPathCount, pathCount
        );

        if (turnCount == 0) {
            System.out.println("      PATH CURVATURE | insufficient path samples");
            return;
        }

        Arrays.sort(turns, 0, turnCount);

        double sum = 0.0;
        int over15 = 0;
        int over30 = 0;

        for (int i = 0; i < turnCount; i++) {
            sum += turns[i];
            if (turns[i] > 15.0) over15++;
            if (turns[i] > 30.0) over30++;
        }

        double mean = sum / turnCount;
        double median = turns[(int) Math.floor((turnCount - 1) * 0.50)];
        double p95 = turns[(int) Math.floor((turnCount - 1) * 0.95)];
        double max = turns[turnCount - 1];

        System.out.printf(
                "      PATH CURVATURE | samples=%d | mean=%.2f deg"
                        + " | median=%.2f deg | P95=%.2f deg | max=%.2f deg%n",
                turnCount, mean, median, p95, max
        );
        System.out.printf(
                "      PATH TURN DISTRIBUTION | >15deg=%d (%.2f%%)"
                        + " | >30deg=%d (%.2f%%)%n",
                over15, 100.0 * over15 / turnCount,
                over30, 100.0 * over30 / turnCount
        );
        System.out.println("      PHYSICAL PATH CURVATURE | grid spacing="
                + (STEP / 1000.0) + " km");
        printCurvatureStats("100km half-window", physical100, physical100Count);
        printCurvatureStats("200km half-window", physical200, physical200Count);
        printCurvatureStats("400km half-window", physical400, physical400Count);
        printCurvatureStats("600km half-window", physical600, physical600Count);
    }

    private static void printInternalPathDetail(
            String featureName, int pathId,
            int[] path, int length, int[] degree
    ) {
        int start = path[0];
        int end = path[length - 1];
        int mid = path[length / 2];

        int startDegree = degree[start];
        int endDegree = degree[end];

        String pathClass;
        if (startDegree == 1 && endDegree == 1) {
            pathClass = "ENDPOINT-ENDPOINT";
        } else if ((startDegree == 1 && endDegree > 2)
                || (startDegree > 2 && endDegree == 1)) {
            pathClass = "ENDPOINT-JUNCTION";
        } else if (startDegree > 2 && endDegree > 2) {
            pathClass = "JUNCTION-JUNCTION";
        } else {
            pathClass = "OTHER";
        }

        int minX = N;
        int minZ = N;
        int maxX = 0;
        int maxZ = 0;
        int junctions = 0;

        for (int i = 0; i < length; i++) {
            int node = path[i];
            int x = node % N;
            int z = node / N;

            minX = Math.min(minX, x);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxZ = Math.max(maxZ, z);

            if (degree[node] > 2) {
                junctions++;
            }
        }

        System.out.printf(
                "      INTERNAL PATH DETAIL | feature=%s | id=%d"
                        + " | km=%.1f | nodes=%d | class=%s"
                        + " | junctions=%d"
                        + " | start=(%d,%d,d=%d)"
                        + " | mid=(%d,%d)"
                        + " | end=(%d,%d,d=%d)"
                        + " | bounds=(%d,%d)-(%d,%d)%n",
                featureName, pathId,
                calculatePathLengthKm(path, length),
                length, pathClass, junctions,
                start % N, start / N, startDegree,
                mid % N, mid / N,
                end % N, end / N, endDegree,
                minX, minZ, maxX, maxZ
        );
    }
    private static void printShortPathDetail(
            String featureName, int pathId,
            int[] path, int length, int[] degree
    ) {
        int start = path[0];
        int end = path[length - 1];

        int startDegree = degree[start];
        int endDegree = degree[end];

        String pathClass;
        if (startDegree == 1 && endDegree == 1) {
            pathClass = "ENDPOINT-ENDPOINT";
        } else if ((startDegree == 1 && endDegree > 2)
                || (startDegree > 2 && endDegree == 1)) {
            pathClass = "ENDPOINT-JUNCTION";
        } else if (startDegree > 2 && endDegree > 2) {
            pathClass = "JUNCTION-JUNCTION";
        } else {
            pathClass = "OTHER";
        }

        double lengthKm = calculatePathLengthKm(path, length);

        int startX = start % N;
        int startZ = start / N;
        int endX = end % N;
        int endZ = end / N;

        boolean touchesBoundary =
                startX == 0 || startZ == 0 || startX == N - 1 || startZ == N - 1
                || endX == 0 || endZ == 0 || endX == N - 1 || endZ == N - 1;

        System.out.printf(
                "      SHORT PATH DETAIL | feature=%s | id=%d"
                        + " | km=%.1f | nodes=%d | class=%s | region=%s"
                        + " | start=(%d,%d,d=%d) | end=(%d,%d,d=%d)%n",
                featureName, pathId, lengthKm, length, pathClass,
                touchesBoundary ? "BOUNDARY" : "INTERNAL",
                startX, startZ, startDegree,
                endX, endZ, endDegree
        );
    }
    private static boolean pathTouchesBoundary(int[] path, int length) {
        for (int i = 0; i < length; i++) {
            int x = path[i] % N;
            int z = path[i] / N;

            if (x == 0 || z == 0 || x == N - 1 || z == N - 1) {
                return true;
            }
        }
        return false;
    }
    private static double calculatePathLengthKm(int[] path, int length) {
        double distance = 0.0;

        for (int i = 1; i < length; i++) {
            int x1 = path[i - 1] % N;
            int z1 = path[i - 1] / N;
            int x2 = path[i] % N;
            int z2 = path[i] / N;

            int dx = x2 - x1;
            int dz = z2 - z1;

            distance += Math.hypot(dx, dz) * (STEP / 1000.0);
        }

        return distance;
    }

    private static void printPathLengthStats(
            String group, double[] lengths, int count, int loopCount
    ) {
        System.out.printf(
                "      PATH LENGTH DISTRIBUTION | group=%s | paths=%d | loops=%d%n",
                group, count, loopCount
        );

        if (count == 0) {
            System.out.println("        insufficient path samples");
            return;
        }

        Arrays.sort(lengths, 0, count);

        double sum = 0.0;
        int under250 = 0;
        int from250To1000 = 0;
        int from1000To5000 = 0;
        int over5000 = 0;

        for (int i = 0; i < count; i++) {
            double km = lengths[i];
            sum += km;

            if (km < 250.0) {
                under250++;
            } else if (km < 1000.0) {
                from250To1000++;
            } else if (km < 5000.0) {
                from1000To5000++;
            } else {
                over5000++;
            }
        }

        double mean = sum / count;
        double median = lengths[(int) Math.floor((count - 1) * 0.50)];
        double p95 = lengths[(int) Math.floor((count - 1) * 0.95)];
        double max = lengths[count - 1];

        System.out.printf(
                "        length-km | mean=%.1f | median=%.1f"
                        + " | P95=%.1f | max=%.1f%n",
                mean, median, p95, max
        );
        System.out.printf(
                "        bins | <250km=%d | 250-1000km=%d"
                        + " | 1000-5000km=%d | >=5000km=%d%n",
                under250, from250To1000, from1000To5000, over5000
        );
    }
    private static int collectPhysicalPathCurvature(
            int[] path, int length, double[] turns,
            int offset, double halfWindowKm,
            String featureName, int pathId
    ) {
        if (length < 3) return 0;

        double[] distance = new double[length];

        for (int i = 1; i < length; i++) {
            int ax = path[i - 1] % N;
            int az = path[i - 1] / N;
            int bx = path[i] % N;
            int bz = path[i] / N;

            double dx = bx - ax;
            double dz = bz - az;

            distance[i] = distance[i - 1]
                    + Math.sqrt(dx * dx + dz * dz) * STEP / 1000.0;
        }

        int added = 0;

        for (int center = 1; center < length - 1; center++) {
            int left = center - 1;
            while (left >= 0
                    && distance[center] - distance[left] < halfWindowKm) {
                left--;
            }

            int right = center + 1;
            while (right < length
                    && distance[right] - distance[center] < halfWindowKm) {
                right++;
            }

            if (left < 0 || right >= length) continue;

            int lx = path[left] % N;
            int lz = path[left] / N;
            int cx = path[center] % N;
            int cz = path[center] / N;
            int rx = path[right] % N;
            int rz = path[right] / N;

            double ax = cx - lx;
            double az = cz - lz;
            double bx = rx - cx;
            double bz = rz - cz;

            double aLength = Math.hypot(ax, az);
            double bLength = Math.hypot(bx, bz);

            if (aLength == 0.0 || bLength == 0.0) continue;

            double dot = (ax * bx + az * bz) / (aLength * bLength);
            dot = Math.max(-1.0, Math.min(1.0, dot));

            double turn = Math.toDegrees(Math.acos(dot));
            turns[offset + added] = turn;
            added++;

            if (halfWindowKm >= 399.0 && turn > 30.0) {
                System.out.printf(
                        "      CURVATURE OUTLIER | %s | path=%d"
                                + " | window=%.0fkm | angle=%.2f deg"
                                + " | left=(%d,%d) center=(%d,%d)"
                                + " right=(%d,%d)"
                                + " | centerDistance=%.1f km%n",
                        featureName, pathId, halfWindowKm, turn,
                        lx, lz, cx, cz, rx, rz, distance[center]
                );

                if (halfWindowKm >= 599.0 && turn > 60.0) {
                    printPathWindow(path, length, center, 8);
                }
            }


        }

        return added;
    }

    private static void printPathWindow(
            int[] path, int length, int center, int radius
    ) {
        System.out.printf(
                "        PATH TRACE | centerIndex=%d | length=%d%n",
                center, length
        );

        int from = Math.max(0, center - radius);
        int to = Math.min(length - 1, center + radius);

        for (int i = from; i <= to; i++) {
            int x = path[i] % N;
            int z = path[i] / N;

            double step = i == 0 ? 0.0 : Math.hypot(
                    x - path[i - 1] % N,
                    z - path[i - 1] / N
            );

            System.out.printf(
                    "          [%d] (%d,%d) step=%.3f%n",
                    i, x, z, step
            );
        }
    }

    private static void printCurvatureStats(
            String label, double[] values, int count
    ) {
        if (count == 0) {
            System.out.println("        " + label + " | insufficient samples");
            return;
        }

        Arrays.sort(values, 0, count);

        double sum = 0.0;
        int over15 = 0;
        int over30 = 0;

        for (int i = 0; i < count; i++) {
            sum += values[i];
            if (values[i] > 15.0) over15++;
            if (values[i] > 30.0) over30++;
        }

        double mean = sum / count;
        double median = values[(int) Math.floor((count - 1) * 0.50)];
        double p95 = values[(int) Math.floor((count - 1) * 0.95)];
        double max = values[count - 1];

        System.out.printf(
                "        %s | samples=%d | mean=%.2f deg"
                        + " | median=%.2f deg | P95=%.2f deg | max=%.2f deg%n",
                label, count, mean, median, p95, max
        );
        System.out.printf(
                "          >15deg=%d (%.2f%%) | >30deg=%d (%.2f%%)%n",
                over15, 100.0 * over15 / count,
                over30, 100.0 * over30 / count
        );
    }
    private static int safeNeighborIndex(int x, int z, int dx, int dz) {
        int nx = x + dx;
        int nz = z + dz;

        if (x < 0 || x >= N || z < 0 || z >= N) return -1;
        if (nx < 0 || nx >= N || nz < 0 || nz >= N) return -1;

        return nz * N + nx;
    }
    private static int traceSkeletonPath(
            boolean[] skeleton,
            int[] degree,
            boolean[] visitedEdges,
            int start,
            int next,
            int[] path
    ) {
        int length = 0;
        path[length++] = start;
        path[length++] = next;
        markPathEdgeVisited(visitedEdges, start, next);

        int previous = start;
        int current = next;

        while (length < path.length && degree[current] == 2) {
            int x = current % N;
            int z = current / N;
            int candidate = -1;

            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dz == 0) continue;
                    if (!graphConnection(skeleton, x, z, dx, dz, true)) {
                        continue;
                    }

                    int neighbor = safeNeighborIndex(x, z, dx, dz);
                    if (neighbor < 0 || neighbor >= skeleton.length) continue;
                    if (neighbor == previous) continue;
                    if (isPathEdgeVisited(visitedEdges, current, neighbor)) continue;

                    candidate = neighbor;
                    break;
                }
                if (candidate >= 0) break;
            }

            if (candidate < 0) break;

            markPathEdgeVisited(visitedEdges, current, candidate);
            path[length++] = candidate;

            previous = current;
            current = candidate;
        }

        return length;
    }

    private static boolean isPathEdgeVisited(
            boolean[] visitedEdges, int from, int to
    ) {
        if (from < 0 || from >= N * N || to < 0 || to >= N * N) {
            return true;
        }
        return visitedEdges[edgeSlot(from, to)];
    }

    private static void markPathEdgeVisited(
            boolean[] visitedEdges, int from, int to
    ) {
        if (from < 0 || from >= N * N || to < 0 || to >= N * N) {
            throw new IllegalStateException(
                    "Invalid skeleton edge: from=" + from + ", to=" + to
            );
        }
        visitedEdges[edgeSlot(from, to)] = true;
        visitedEdges[edgeSlot(to, from)] = true;
    }

    private static int collectPathCurvature(
            int[] path, int length, double[] turns, int offset
    ) {
        int added = 0;

        // Two-pixel chords; ignore the two positions nearest each path end.
        for (int i = 2; i <= length - 3; i++) {
            int ax = path[i] % N - path[i - 2] % N;
            int az = path[i] / N - path[i - 2] / N;

            int bx = path[i + 2] % N - path[i] % N;
            int bz = path[i + 2] / N - path[i] / N;

            double aLength = Math.sqrt(ax * ax + az * az);
            double bLength = Math.sqrt(bx * bx + bz * bz);

            if (aLength == 0.0 || bLength == 0.0) continue;

            double dot = (ax * bx + az * bz) / (aLength * bLength);
            dot = Math.max(-1.0, Math.min(1.0, dot));

            double turn = Math.toDegrees(Math.acos(dot));
            turns[offset + added] = turn;
            added++;
        }

        return added;
    }
    private static int countComponents8(boolean[] mask) {
        int width = N;
        int height = mask.length / width;
        boolean[] visited = new boolean[mask.length];
        int[] queue = new int[mask.length];
        int components = 0;

        for (int start = 0; start < mask.length; start++) {
            if (!mask[start] || visited[start]) continue;

            components++;
            int head = 0;
            int tail = 0;
            queue[tail++] = start;
            visited[start] = true;

            while (head < tail) {
                int current = queue[head++];
                int x = current % width;
                int z = current / width;

                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;

                        int nx = x + dx;
                        int nz = z + dz;
                        if (nx < 0 || nx >= width || nz < 0 || nz >= height) continue;

                        int next = nz * width + nx;
                        if (mask[next] && !visited[next]) {
                            visited[next] = true;
                            queue[tail++] = next;
                        }
                    }
                }
            }
        }
        return components;
    }
    private static void printThresholdSensitivity(
            double[] field, int centerX, int centerZ, int radius
    ) {
        final double[] thresholds = {
                0.40, 0.45, 0.50, 0.55, 0.60
        };

        System.out.printf(
                "%n========== THRESHOLD SENSITIVITY"
                        + " | center=(%d,%d) | radius=%d ==========%n",
                centerX, centerZ, radius
        );

        System.out.printf("%-5s", "z");
        for (double threshold : thresholds) {
            System.out.printf(" | T=%.2f", threshold);
        }
        System.out.println();

        int width = radius * 2 + 1;

        for (int z = centerZ - radius; z <= centerZ + radius; z++) {
            System.out.printf("%-5d", z);

            for (double threshold : thresholds) {
                StringBuilder mask = new StringBuilder();

                for (int x = centerX - radius;
                     x <= centerX + radius; x++) {

                    if (x < 0 || x >= N || z < 0 || z >= N) {
                        mask.append(' ');
                        continue;
                    }

                    double value = field[z * N + x];
                    mask.append(value >= threshold ? '#' : '.');
                }

                System.out.printf(" | %-" + width + "s", mask);
            }

            System.out.println();
        }

        System.out.println("Legend: # = field >= threshold; . = below threshold");
    }
    private static void printSourceSkeletonField(
            boolean[] source, boolean[] skeleton, double[] field,
            int centerX, int centerZ, int radius
    ) {
        final char[] levels = " .:-=+*#%@".toCharArray();

        System.out.printf(
                "%n========== SOURCE / SKELETON / FIELD"
                        + " | center=(%d,%d) | radius=%d ==========%n",
                centerX, centerZ, radius
        );

        System.out.println(
                "          SOURCE                 SKELETON               FIELD"
        );

        for (int z = centerZ - radius; z <= centerZ + radius; z++) {
            StringBuilder src = new StringBuilder();
            StringBuilder skel = new StringBuilder();
            StringBuilder heat = new StringBuilder();

            for (int x = centerX - radius; x <= centerX + radius; x++) {
                if (x < 0 || x >= N || z < 0 || z >= N) {
                    src.append(' ');
                    skel.append(' ');
                    heat.append(' ');
                    continue;
                }

                int i = z * N + x;

                src.append(source[i] ? '#' : '.');
                skel.append(skeleton[i] ? 'X' : '.');

                double value = Math.max(0.0, Math.min(1.0, field[i]));
                int level = (int) Math.round(value * (levels.length - 1));

                heat.append(levels[level]);
            }

            System.out.printf(
                    "z=%3d  %-21s %-21s %s%n",
                    z, src, skel, heat
            );
        }

        System.out.println(
                "          FIELD scale: ' ' low -> '@' high"
        );
    }
    private static void printNumericFieldEvidence(
            String label,
            boolean[] source,
            boolean[] skeleton,
            double[] field,
            int centerX,
            int centerZ,
            int radius
    ) {
        int sourceCount = 0;
        int skeletonCount = 0;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;

        System.out.printf(
                "%n========== NUMERIC FIELD EVIDENCE | %s"
                        + " | center=(%d,%d) | radius=%d | threshold=%.2f ==========%n",
                label, centerX, centerZ, radius, THRESHOLD
        );
        System.out.println(
                "Each cell: field-value + source marker + skeleton marker; "
                        + "# = inside source mask, X = retained skeleton pixel"
        );

        for (int z = centerZ - radius; z <= centerZ + radius; z++) {
            StringBuilder row = new StringBuilder();
            for (int x = centerX - radius; x <= centerX + radius; x++) {
                if (x < 0 || x >= N || z < 0 || z >= N) {
                    row.append("       ");
                    continue;
                }

                int index = z * N + x;
                double value = field[index];
                min = Math.min(min, value);
                max = Math.max(max, value);

                boolean inSource = source[index];
                boolean inSkeleton = skeleton[index];
                if (inSource) sourceCount++;
                if (inSkeleton) skeletonCount++;

                row.append(String.format(
                        "%5.3f%c%c ",
                        value,
                        inSource ? '#' : '.',
                        inSkeleton ? 'X' : '.'
                ));
            }

            System.out.printf("z=%3d | %s%n", z, row);
        }

        System.out.printf(
                "LOCAL EVIDENCE SUMMARY | source-pixels=%d | skeleton-pixels=%d"
                        + " | field-min=%.4f | field-max=%.4f%n",
                sourceCount, skeletonCount, min, max
        );
        System.out.println(
                "Interpretation key: # = field >= threshold; X = skeleton pixel"
        );
    }

    private static void printSkeletonNeighborhood(
            boolean[] skeleton, int centerX, int centerZ, int radius
    ) {
        System.out.printf("      LOCAL MAP | center=(%d,%d)%n", centerX, centerZ);

        for (int z = centerZ - radius; z <= centerZ + radius; z++) {
            StringBuilder row = new StringBuilder();
            row.append(String.format("%4d ", z));

            for (int x = centerX - radius; x <= centerX + radius; x++) {
                if (x == centerX && z == centerZ) {
                    row.append('X');
                } else if (x < 0 || x >= N || z < 0 || z >= N) {
                    row.append(' ');
                } else {
                    row.append(skeleton[z * N + x] ? '#' : '.');
                }
            }

            System.out.println(row);
        }
    }
    private static double[] principalTangent(
            boolean[] skeleton, int centerX, int centerZ, int radius
    ) {
        double sx = 0.0;
        double sz = 0.0;
        double sxx = 0.0;
        double szz = 0.0;
        double sxz = 0.0;
        int count = 0;

        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                if (dx * dx + dz * dz > radius * radius) continue;

                int x = centerX + dx;
                int z = centerZ + dz;

                if (x < 0 || x >= N || z < 0 || z >= N) continue;
                if (!skeleton[z * N + x]) continue;

                sx += dx;
                sz += dz;
                sxx += dx * dx;
                szz += dz * dz;
                sxz += dx * dz;
                count++;
            }
        }

        if (count < 3) return null;

        double vx = sxx / count - (sx / count) * (sx / count);
        double vz = szz / count - (sz / count) * (sz / count);
        double cov = sxz / count - (sx / count) * (sz / count);

        double trace = vx + vz;
        double discriminant = Math.sqrt(
                Math.max(0.0, (vx - vz) * (vx - vz) + 4.0 * cov * cov)
        );

        double largestEigenvalue = (trace + discriminant) * 0.5;
        if (largestEigenvalue < 1.0e-9) return null;

        double anisotropy = discriminant / largestEigenvalue;
        if (anisotropy < 0.25) return null;

        double angle = 0.5 * Math.atan2(2.0 * cov, vx - vz);

        return new double[] {
                Math.cos(angle),
                Math.sin(angle)
        };
    }
    private static void printTopologyReport(
            String name, double[] field, long seed
    ) {
        final double[] thresholds = {
                0.40, 0.45, 0.50, 0.55, 0.60
        };

        System.out.printf(
                "%n========== TOPOLOGY | SEED %d | %s ==========%n",
                seed, name
        );

        for (double threshold : thresholds) {
            System.out.printf(
                    "%n--- THRESHOLD %.2f ---%n", threshold
            );

            analyzeComponents(field, threshold, false);
            analyzeComponents(field, threshold, true);
        }
    }

    private static void analyzeComponents(
            double[] field, double threshold, boolean diagonal
    ) {
        boolean[] visited = new boolean[field.length];
        int[] queue = new int[field.length];
        int[] componentSizes = new int[field.length];

        int componentCount = 0;
        int pixelCount = 0;
        int largest = 0;
        int singletonCount = 0;
        int tinyCount = 0;

        for (double value : field) {
            if (value >= threshold) pixelCount++;
        }

        final int[] dx = {
                -1, 0, 1, -1, 1, -1, 0, 1
        };
        final int[] dz = {
                -1, -1, -1, 0, 0, 1, 1, 1
        };

        for (int start = 0; start < field.length; start++) {
            if (visited[start] || field[start] < threshold) {
                continue;
            }

            int head = 0;
            int tail = 0;

            queue[tail++] = start;
            visited[start] = true;

            while (head < tail) {
                int current = queue[head++];
                int x = current % N;
                int z = current / N;

                int neighborLimit = diagonal ? 8 : 8;

                for (int d = 0; d < neighborLimit; d++) {
                    if (!diagonal && dx[d] != 0 && dz[d] != 0) {
                        continue;
                    }

                    int nx = x + dx[d];
                    int nz = z + dz[d];

                    if (nx < 0 || nx >= N || nz < 0 || nz >= N) {
                        continue;
                    }

                    int next = nz * N + nx;

                    if (visited[next] || field[next] < threshold) {
                        continue;
                    }

                    visited[next] = true;
                    queue[tail++] = next;
                }
            }

            componentSizes[componentCount++] = tail;

            if (tail > largest) largest = tail;
            if (tail == 1) singletonCount++;
            if (tail <= 3) tinyCount++;
        }

        Arrays.sort(componentSizes, 0, componentCount);

        String connectivity = diagonal ? "8-CONNECTED" : "4-CONNECTED";

        System.out.printf(
                "%s | pixels=%d | components=%d"
                        + " | largest=%d | singleton=%d | size<=3=%d%n",
                connectivity,
                pixelCount,
                componentCount,
                largest,
                singletonCount,
                tinyCount
        );

        System.out.print("Top 5 component sizes: ");

        int printed = 0;

        for (int i = componentCount - 1;
             i >= 0 && printed < 5; i--, printed++) {
            if (printed > 0) System.out.print(", ");
            System.out.print(componentSizes[i]);
        }

        if (printed == 0) System.out.print("none");

        System.out.println();
    }
    private static void printComponentLineage(
            String name, double[] field, long seed
    ) {
        final double[] thresholds = {
                0.40, 0.45, 0.50, 0.55, 0.60
        };

        int levels = thresholds.length;
        int size = N * N;

        int[][] labels = new int[levels][];
        int[][] sizes = new int[levels][];
        int[][] minX = new int[levels][];
        int[][] maxX = new int[levels][];
        int[][] minZ = new int[levels][];
        int[][] maxZ = new int[levels][];
        int[] counts = new int[levels];

        System.out.printf(
                "%n========== COMPONENT LINEAGE | SEED %d | %s ==========%n",
                seed, name
        );

        for (int level = 0; level < levels; level++) {
            labels[level] = new int[size];
            sizes[level] = new int[size + 1];
            minX[level] = new int[size + 1];
            maxX[level] = new int[size + 1];
            minZ[level] = new int[size + 1];
            maxZ[level] = new int[size + 1];

            counts[level] = labelComponents8(
                    field,
                    thresholds[level],
                    labels[level],
                    sizes[level],
                    minX[level],
                    maxX[level],
                    minZ[level],
                    maxZ[level]
            );

            System.out.printf(
                    "%nLEVEL T=%.2f | components=%d%n",
                    thresholds[level], counts[level]
            );

            if (level == 0) {
                for (int id = 1; id <= counts[level]; id++) {
                    printLineageComponent(
                            id, sizes[level], minX[level], maxX[level],
                            minZ[level], maxZ[level],
                            "parent=ROOT"
                    );
                }
                continue;
            }

            int previousCount = counts[level - 1];
            int currentCount = counts[level];

            int[] parentOf = new int[currentCount + 1];
            int[] childCount = new int[previousCount + 1];
            int[] retained = new int[previousCount + 1];
            boolean[] mixedParent = new boolean[currentCount + 1];

            int[] previousLabels = labels[level - 1];
            int[] currentLabels = labels[level];

            for (int i = 0; i < size; i++) {
                int child = currentLabels[i];
                if (child == 0) continue;

                int parent = previousLabels[i];

                if (parent == 0) {
                    mixedParent[child] = true;
                } else if (parentOf[child] == 0) {
                    parentOf[child] = parent;
                } else if (parentOf[child] != parent) {
                    mixedParent[child] = true;
                }
            }

            for (int child = 1; child <= currentCount; child++) {
                int parent = parentOf[child];

                if (parent > 0) {
                    childCount[parent]++;
                    retained[parent] += sizes[level][child];
                }
            }

            for (int child = 1; child <= currentCount; child++) {
                int parent = parentOf[child];
                String relation;

                if (mixedParent[child]) {
                    relation = "parent=MIXED";
                } else if (parent > 0) {
                    double retainedPercent =
                            100.0 * retained[parent] / sizes[level - 1][parent];

                    relation = String.format(
                            "parent=#%02d siblings=%d parentRetained=%.1f%%",
                            parent,
                            childCount[parent],
                            retainedPercent
                    );
                } else {
                    relation = "parent=NONE";
                }

                printLineageComponent(
                        child, sizes[level], minX[level], maxX[level],
                        minZ[level], maxZ[level], relation
                );
            }

            for (int parent = 1; parent <= previousCount; parent++) {
                if (childCount[parent] > 1) {
                    double retainedPercent =
                            100.0 * retained[parent] / sizes[level - 1][parent];

                    System.out.printf(
                            "PARENT_SPLIT #%02d children=%d retained=%.1f%%"
                                    + " oldSize=%d newTotal=%d%n",
                            parent,
                            childCount[parent],
                            retainedPercent,
                            sizes[level - 1][parent],
                            retained[parent]
                    );
                }
            }
        }
    }

    private static int labelComponents8(
            double[] field,
            double threshold,
            int[] labels,
            int[] sizes,
            int[] minX,
            int[] maxX,
            int[] minZ,
            int[] maxZ
    ) {
        int[] queue = new int[N * N];
        int count = 0;

        for (int start = 0; start < field.length; start++) {
            if (labels[start] != 0 || field[start] < threshold) {
                continue;
            }

            int id = ++count;
            int head = 0;
            int tail = 0;

            queue[tail++] = start;
            labels[start] = id;

            int lowX = N;
            int highX = 0;
            int lowZ = N;
            int highZ = 0;

            while (head < tail) {
                int current = queue[head++];
                int x = current % N;
                int z = current / N;

                lowX = Math.min(lowX, x);
                highX = Math.max(highX, x);
                lowZ = Math.min(lowZ, z);
                highZ = Math.max(highZ, z);

                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;

                        int nx = x + dx;
                        int nz = z + dz;

                        if (nx < 0 || nx >= N || nz < 0 || nz >= N) {
                            continue;
                        }

                        int next = nz * N + nx;

                        if (labels[next] != 0 || field[next] < threshold) {
                            continue;
                        }

                        labels[next] = id;
                        queue[tail++] = next;
                    }
                }
            }

            sizes[id] = tail;
            minX[id] = lowX;
            maxX[id] = highX;
            minZ[id] = lowZ;
            maxZ[id] = highZ;
        }

        return count;
    }

    private static void printLineageComponent(
            int id,
            int[] sizes,
            int[] minX,
            int[] maxX,
            int[] minZ,
            int[] maxZ,
            String relation
    ) {
        System.out.printf(
                "COMP #%02d size=%d bbox=x[%d..%d],z[%d..%d] %s%n",
                id,
                sizes[id],
                minX[id],
                maxX[id],
                minZ[id],
                maxZ[id],
                relation
        );
    }
                private static boolean[] thin(boolean[] input) {
        boolean[] image = Arrays.copyOf(input, input.length);
        boolean changed;

        do {
            changed = false;

            for (int phase = 0; phase < 2; phase++) {
                boolean[] remove = new boolean[image.length];

                for (int z = 1; z < N - 1; z++) {
                    for (int x = 1; x < N - 1; x++) {
                        int i = z * N + x;
                        if (!image[i]) continue;

                        boolean p2 = image[i - N];
                        boolean p3 = image[i - N + 1];
                        boolean p4 = image[i + 1];
                        boolean p5 = image[i + N + 1];
                        boolean p6 = image[i + N];
                        boolean p7 = image[i + N - 1];
                        boolean p8 = image[i - 1];
                        boolean p9 = image[i - N - 1];

                        boolean[] p = {
                                p2, p3, p4, p5, p6, p7, p8, p9, p2
                        };

                        int neighbors = 0;
                        int transitions = 0;

                        for (int k = 0; k < 8; k++) {
                            if (p[k]) neighbors++;
                            if (!p[k] && p[k + 1]) transitions++;
                        }

                        if (neighbors < 2 || neighbors > 6
                                || transitions != 1) continue;

                        boolean conditionA = phase == 0
                                ? !(p2 && p4 && p6)
                                && !(p4 && p6 && p8)
                                : !(p2 && p4 && p8)
                                && !(p2 && p6 && p8);

                        if (conditionA) remove[i] = true;
                    }
                }

                for (int i = 0; i < image.length; i++) {
                    if (remove[i]) {
                        image[i] = false;
                        changed = true;
                    }
                }
            }
        } while (changed);

        return image;
    }

    private static int neighborCount(boolean[] image, int x, int z) {
        int count = 0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dz == 0) continue;

                int nx = x + dx;
                int nz = z + dz;
                if (nx < 0 || nx >= N || nz < 0 || nz >= N) continue;

                if (image[nz * N + nx]) count++;
            }
        }
        return count;
    }

    private static int[] analyzeBranchClusters(boolean[] skeleton) {
        boolean[] branch = new boolean[N * N];
        boolean[] visited = new boolean[N * N];
        boolean[] externalSeen = new boolean[N * N];

        for (int z = 0; z < N; z++) {
            for (int x = 0; x < N; x++) {
                int i = z * N + x;
                branch[i] = skeleton[i] && neighborCount(skeleton, x, z) >= 3;
            }
        }

        int clusters = 0;
        int totalPixels = 0;
        int largest = 0;
        int totalExits = 0;
        int[] queue = new int[N * N];

        for (int start = 0; start < branch.length; start++) {
            if (!branch[start] || visited[start]) continue;

            clusters++;
            int head = 0, tail = 0, size = 0;
            queue[tail++] = start;
            visited[start] = true;

            while (head < tail) {
                int current = queue[head++];
                size++;

                int x = current % N;
                int z = current / N;

                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;

                        int nx = x + dx;
                        int nz = z + dz;
                        if (nx < 0 || nx >= N || nz < 0 || nz >= N) continue;

                        int ni = nz * N + nx;

                        if (branch[ni] && !visited[ni]) {
                            visited[ni] = true;
                            queue[tail++] = ni;
                        } else if (skeleton[ni] && !branch[ni] && !externalSeen[ni]) {
                            externalSeen[ni] = true;
                            totalExits++;
                        }
                    }
                }
            }

            totalPixels += size;
            largest = Math.max(largest, size);
        }

        return new int[] {clusters, totalPixels, largest, totalExits};
    }
    private static double[] analyzeSkeletonGraph(boolean[] skeleton) {
        double[] raw = analyzeTopology(skeleton, false, "RAW_8");
        analyzeTopology(skeleton, true, "PRUNED_8");

        return raw;
    }

    private static double[] analyzeTopology(
            boolean[] skeleton, boolean pruneDiagonal, String label
    ) {
        int size = N * N;
        int[] degree = new int[size];
        boolean[] visited = new boolean[size];
        int[] queue = new int[size];

        int vertices = 0;
        int edges = 0;
        int endpoints = 0;
        int branches = 0;
        int isolated = 0;
        int degreeSum = 0;
        double totalLength = 0.0;

        for (int z = 0; z < N; z++) {
            for (int x = 0; x < N; x++) {
                int i = z * N + x;
                if (!skeleton[i]) continue;

                vertices++;

                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        if (!graphConnection(skeleton, x, z, dx, dz, pruneDiagonal)) continue;

                        degree[i]++;

                        if (dz > 0 || (dz == 0 && dx > 0)) {
                            edges++;
                            totalLength += Math.hypot(dx, dz) * STEP / 1000.0;
                        }
                    }
                }

                degreeSum += degree[i];

                if (degree[i] == 1) endpoints++;
                else if (degree[i] >= 3) branches++;
                else if (degree[i] == 0) isolated++;
            }
        }

        int components = 0;

        for (int start = 0; start < size; start++) {
            if (!skeleton[start] || visited[start]) continue;

            components++;
            int head = 0;
            int tail = 0;
            queue[tail++] = start;
            visited[start] = true;

            while (head < tail) {
                int current = queue[head++];
                int x = current % N;
                int z = current / N;

                for (int dz = -1; dz <= 1; dz++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx == 0 && dz == 0) continue;
                        if (!graphConnection(skeleton, x, z, dx, dz, pruneDiagonal)) continue;

                        int next = (z + dz) * N + x + dx;
                        if (visited[next]) continue;

                        visited[next] = true;
                        queue[tail++] = next;
                    }
                }
            }
        }

        int cycleRank = edges - vertices + components;
        double meanDegree = vertices == 0 ? 0.0 : (2.0 * edges) / vertices;

        System.out.printf(
                "  %s CHECK | vertices=%d | edges=%d | degree-sum=%d | expected=%d%n",
                label, vertices, edges, degreeSum, 2 * edges
        );

        System.out.printf(
                "  %s TOPOLOGY | components=%d | endpoints=%d | branches=%d | isolated=%d | cycle-rank=%d%n",
                label, components, endpoints, branches, isolated, cycleRank
        );

        System.out.printf(
                "  %s GEOMETRY | length=%.1f km | mean-degree=%.3f%n",
                label, totalLength, meanDegree
        );

        return new double[] {
                components, endpoints, branches, edges,
                cycleRank, meanDegree, totalLength
        };
    }

    private static boolean graphConnection(
            boolean[] skeleton, int x, int z,
            int dx, int dz, boolean pruneDiagonal
    ) {
        int nx = x + dx;
        int nz = z + dz;

        if (nx < 0 || nx >= N || nz < 0 || nz >= N) return false;

        if (!skeleton[nz * N + nx]) return false;

        if (pruneDiagonal && dx != 0 && dz != 0) {
            boolean horizontal = skeleton[z * N + nx];
            boolean vertical = skeleton[nz * N + x];

            if (horizontal || vertical) return false;
        }

        return true;
    }
    private static int edgeSlot(int from, int to) {
        int dx = Integer.compare(to % N, from % N);
        int dz = Integer.compare(to / N, from / N);

        int direction;
        if (dz < 0) direction = dx < 0 ? 0 : dx == 0 ? 1 : 2;
        else if (dz == 0) direction = dx < 0 ? 3 : 4;
        else direction = dx < 0 ? 5 : dx == 0 ? 6 : 7;

        return from * 8 + direction;
    }
    private static long edgeKey(int a, int b) {
        int low = Math.min(a, b);
        int high = Math.max(a, b);
        return ((long) low << 32) | (high & 0xffffffffL);
    }
    private static int countTrue(boolean[] values) {
        int count = 0;
        for (boolean value : values) if (value) count++;
        return count;
    }
}