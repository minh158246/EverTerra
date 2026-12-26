package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.worldgen.geography.GeographyEngine;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;

/** Measures how unconditioned terrain drains on a bounded D8 grid. */
public final class HydrologyDiagnostics {
    private static final int OCEAN = -1;
    private static final int EDGE = -2;
    private static final int SINK = -3;

    public static void main(String[] args) {
        checkSyntheticTerrain();
        checkAlpineChannel();
        checkValleyRiver();
        checkTerrainSurveyRiver();
        checkBroadMeanders();
        checkTributaryBends();
        checkCurrentGuide();
        checkObstacleGuide();
        for (long seed : new long[]{42L, 12345L, 987654321L}) {
            GeographyEngine engine = new GeographyEngine(seed);
            // Coarse regional survey. Boundary outlets may continue outside the sample.
            int size = 65;
            int step = 25_000;
            double[] elevation = new double[size * size];
            boolean[] land = new boolean[elevation.length];
            for (int i = 0; i < elevation.length; i++) {
                var sample = engine.sampleTerrain(
                        (i % size - size / 2) * step,
                        (i / size - size / 2) * step);
                elevation[i] = sample.elevationMeters();
                land[i] = sample.continentalness() >= 0.0;
            }
            Result result = analyze(size, elevation, land);
            System.out.printf(Locale.ROOT,
                    "seed=%d step=%d land=%d oceanDrainage=%d edgeDrainage=%d "
                            + "sinkDrainage=%d sinks=%d largestSinkCatchment=%d%n",
                    seed, step, result.land(), result.ocean(), result.edge(),
                    result.sink(), result.sinkCount(), result.largestSinkCatchment());
        }
    }

    private static void checkTributaryBends() {
        var from = channelCell(0, 400, 111, 4);
        var to = channelCell(32, 400, 109, 9);
        var underSlope = new AlpineChannel(from, to, 63, true, true, true, (x, z) -> 120 - z * 2.0);
        var straightMiddle = underSlope.point(0.5, 0);
        var curvedMiddle = underSlope.point(0.5, underSlope.centerOffset(0.5));
        require(curvedMiddle.z() >= straightMiddle.z() + 3, "The tributary should bend toward the lower side of the valley");
        require(underSlope.centerOffset(0) == 0 && underSlope.centerOffset(1) == 0,
                "Terrain-sensitive bends keep shared drainage nodes connected");
        var ocean = new HydrologyMap.Cell(32, 8, 60, 60, -1, 0, HydrologyMap.Outlet.OCEAN, 18, 1, FreshwaterEcology.OCEAN);
        var outlet = new AlpineChannel(channelCell(0, 8, 68, 14), ocean, 63, true, true, true,
                (x, z) -> x >= 32 && z < 8 ? 60 : 65);
        var branch = outlet.forkSea();
        require(outlet.hasMouthFork() && branch.z() < 3, "The secondary mouth must seek the open side of the shoreline");
        require(outlet.sample(branch.x(), branch.z()).water() == 62, "The secondary mouth reaches sea level");
        var pool = new AlpineChannel(channelCell(0, 8, 68, 14), ocean, 63, true, true, true,
                (x, z) -> x >= 32 && z < 8 ? 60 : 65, (x, z) -> false);
        require(!pool.hasMouthFork(), "An inland basin below sea level cannot receive a marine fork");
        require(AlpineChannel.connectingBed(104, 106, 101) == 100,
                "A steep river step has wet volume shared with the downstream column");
        require(AlpineChannel.connectingBed(104, 106, 105) == 104
                        && AlpineChannel.connectingBed(104, 106, 80) == 94,
                "The steep step keeps normal depth and bounds maximum incision");
        var meander = new AlpineChannel(channelCell(0, 400, 111, 145), channelCell(32, 400, 109, 160),
                63, true, true, true, (x, z) -> 120 - z * 2.0);
        double center = meander.centerOffset(0.5);
        double innerSign = -Math.signum(center);
        int inner = bankSpan(meander, center, innerSign);
        int outer = bankSpan(meander, center, -innerSign);
        require(inner >= outer + 2, "An inner bend needs room for a gentler dry bank");
        var toe = new AlpineChannel.Bank(80, 0.75, 0.016, 0.72, 0, 0);
        require(toe.surface(91, 80) == 80 && toe.surface(76, 80) == 76,
                "The bank meets the water without a ledge or raising low ground");
        var hillside = new AlpineChannel.Bank(80, 7.0, 0.98, 0.56, 0, 0);
        require(hillside.surface(93, 80) >= 92, "The upper bank rejoins its surrounding ground");
        System.out.printf(Locale.ROOT, "PASS bend banks inner %d outer %d blocks; inland pool fork suppressed%n", inner, outer);
        System.out.printf(Locale.ROOT, "PASS terrain-sensitive tributary bends %d blocks downhill at the center%n",
                curvedMiddle.z() - straightMiddle.z());
    }

    private static int bankSpan(AlpineChannel channel, double center, double sign) {
        int span = 0;
        double lastBlend = 0;
        for (int offset = 1; offset <= 34; offset++) {
            var point = channel.point(0.5, center + offset * sign);
            var bank = channel.bank(point.x(), point.z());
            if (bank == null) continue;
            require(bank.blend() >= lastBlend, "The bank must rise toward the surrounding ground");
            lastBlend = bank.blend();
            span++;
        }
        return span;
    }

    private static void checkBroadMeanders() {
        var reaches = new AlpineChannel[12];
        for (int i = 0; i < reaches.length; i++) {
            reaches[i] = new AlpineChannel(channelCell(i * 32, 400, 104, 52),
                    channelCell((i + 1) * 32, 400, 103, 55), 63, true, true, true);
        }
        int minCenter = Integer.MAX_VALUE, maxCenter = Integer.MIN_VALUE;
        for (int x = 48; x <= 336; x += 8) {
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
            for (int z = 350; z <= 450; z++) {
                for (var reach : reaches) {
                    if (reach.sample(x, z) != null) {
                        low = Math.min(low, z);
                        high = Math.max(high, z);
                    }
                }
            }
            require(low <= high, "The broad river must remain connected between bends");
            minCenter = Math.min(minCenter, (low + high) / 2);
            maxCenter = Math.max(maxCenter, (low + high) / 2);
        }
        var ocean = new HydrologyMap.Cell(32, 8, 60, 60, -1, 0, HydrologyMap.Outlet.OCEAN, 100, 1, FreshwaterEcology.OCEAN);
        var outlet = new AlpineChannel(channelCell(0, 8, 66, 85), ocean, 63, true, true, true);
        int passages = 0;
        boolean wet = false;
        for (int z = -36; z <= 52; z++) {
            var section = outlet.sample(32, z);
            if (section != null && !wet) passages++;
            if (section != null) require(section.water() == 62, "The fork shares the coastal water level");
            wet = section != null;
        }
        System.out.printf(Locale.ROOT, "PASS broad meanders lateral span %d over 288 blocks, coastal mouth passages %d%n",
                maxCenter - minCenter, passages);
        require(maxCenter - minCenter >= 26 && passages == 2, "The new shape needs broad curves and a coastal split");
    }

    private static void checkTerrainSurveyRiver() {
        var upstream = channelCell(0, 8, 110, 5);
        var junction = channelCell(32, 8, 104, 55);
        var downstream = channelCell(64, 8, 98, 80);
        var stream = new AlpineChannel(upstream, junction, 63, true, true);
        var trunk = new AlpineChannel(junction, downstream, 63, true, true);
        int streamWidth = 0, trunkWidth = 0, junctionOverlap = 0;
        for (int z = -28; z <= 44; z++) {
            if (stream.sample(0, z) != null) streamWidth++;
            if (trunk.sample(64, z) != null) trunkWidth++;
        }
        for (int x = 19; x <= 45; x++) {
            int overlap = 0;
            for (int z = -12; z <= 28; z++) {
                if (stream.sample(x, z) != null && trunk.sample(x, z) != null) overlap++;
            }
            junctionOverlap = Math.max(junctionOverlap, overlap);
        }
        require(junctionOverlap >= 5, "Both survey reaches share a wet junction after meandering");
        require(streamWidth >= 4 && trunkWidth >= 2 * streamWidth, "The survey has visibly distinct headwater and trunk widths");
        System.out.printf(Locale.ROOT, "PASS terrain survey waterway widths %d and %d, junction overlap %d blocks%n",
                streamWidth, trunkWidth, junctionOverlap);
    }

    private static void checkValleyRiver() {
        int minCenter = Integer.MAX_VALUE, maxCenter = Integer.MIN_VALUE;
        int minWidth = Integer.MAX_VALUE;
        for (int x = 0; x < 128; x += 16) {
            var river = new AlpineChannel(channelCell(x, 8, 103, 160), channelCell(x + 16, 8, 102, 165), 63, true);
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
            for (int z = -24; z <= 40; z++) {
                if (river.sample(x + 8, z) != null) {
                    low = Math.min(low, z);
                    high = Math.max(high, z);
                }
            }
            require(low <= high, "Each valley reach has a wet center");
            minWidth = Math.min(minWidth, high - low + 1);
            minCenter = Math.min(minCenter, (low + high) / 2);
            maxCenter = Math.max(maxCenter, (low + high) / 2);
        }
        var stream = new AlpineChannel(channelCell(0, 8, 103, 8), channelCell(16, 8, 102, 10), 63, true);
        int streamWidth = 0;
        for (int z = -24; z <= 40; z++) if (stream.sample(8, z) != null) streamWidth++;
        require(streamWidth >= 2 && minWidth >= 2 * streamWidth, "The valley trunk is wider than the tributary");
        require(maxCenter - minCenter >= 8, "The river curves over successive reaches");
        System.out.printf(Locale.ROOT, "PASS valley river width stream %d, trunk at least %d, center displacement %d blocks%n",
                streamWidth, minWidth, maxCenter - minCenter);
    }

    private static void checkAlpineChannel() {
        var headwater = channelCell(-8, 8, 116, 7);
        var tributary = channelCell(8, -8, 112, 10);
        var junction = channelCell(8, 8, 109, 38);
        var downstream = channelCell(24, 8, 105, 95);
        var west = new AlpineChannel(headwater, junction, 63);
        var north = new AlpineChannel(tributary, junction, 63);
        var trunk = new AlpineChannel(junction, downstream, 63);
        require(west.sample(-1, 8) != null && west.sample(0, 8) != null,
                "Headwater crosses the two sides of a chunk and drainage tile boundary");
        require(west.sample(8, 8).water() == 107 && north.sample(8, 8).water() == 107 && trunk.sample(8, 8).water() == 107,
                "Both headwaters and the channel share a water grade at their confluence");
        require(trunk.sample(24, 8).water() < trunk.sample(8, 8).water(), "Downstream river grade drops");
        require(trunk.sample(24, 8).depth() > west.sample(-8, 8).depth(), "Main river deepens as discharge grows");
        require(trunk.sample(24, 13) != null && west.sample(-8, 13) == null, "Main river is wider than a headwater");
        var mouth = new AlpineChannel(channelCell(8, 8, 66, 95), channelCell(24, 8, 52, 140), 63);
        require(mouth.sample(24, 8).water() == 62, "Coastal outlet joins the ocean at its water surface");
        require(west.sample(1, 8).equals(new AlpineChannel(headwater, junction, 63).sample(1, 8)),
                "The sample is independent of which chunk builds first");
        System.out.println("PASS alpine headwater crossing, confluence, downstream grade, widening and coastal outlet");
    }

    private static HydrologyMap.Cell channelCell(int x, int z, int height, int contributors) {
        return new HydrologyMap.Cell(x, z, height, height, -1, 0, HydrologyMap.Outlet.OCEAN, contributors, 1,
                new FreshwaterEcology.Ecosystem(FreshwaterEcology.Habitat.RIVER,
                        new FreshwaterEcology.FoodWeb(0, 0, 0, 0, 0)));
    }

    private static void checkCurrentGuide() {
        var beforeTurn = RiverCurrentGuide.follow(1, 0, 0.4, 0, 16, 0, 0);
        var approaching = RiverCurrentGuide.follow(1, 0, 0.8, 0, 16, 0, 0);
        var atJunction = RiverCurrentGuide.follow(1, 0, 1, 0, 16, 0, 0);
        require(beforeTurn.x == 1 && beforeTurn.z == 0, "Current follows the incoming reach");
        require(approaching.x > 0 && approaching.z > 0, "Current turns before the junction");
        require(atJunction.x == 0 && atJunction.z == 1, "Current meets the outgoing reach");

        var bank = RiverCurrentGuide.follow(1, 0, 0.2, 0, 0, -10, 3);
        require(bank.x > 0 && bank.z > 0, "Bank correction preserves downstream progress");
        var opposite = RiverCurrentGuide.follow(1, 0, 0.95, -16, 0, 0, 0);
        require(opposite.x > 0 && opposite.z == 0, "Inconsistent adjacent direction does not reverse the current");
        System.out.println("PASS current follows a connected turn and keeps downstream progress near the bank");
    }

    private static void checkObstacleGuide() {
        var unobstructed = RiverCurrentGuide.aroundObstacles(1, 0, (x, z) -> RiverCurrentGuide.Cell.WATER);
        var bypass = RiverCurrentGuide.aroundObstacles(1, 0, (x, z) ->
                x >= 1 && z <= 0.52 ? RiverCurrentGuide.Cell.BLOCKED : RiverCurrentGuide.Cell.WATER);
        var wall = RiverCurrentGuide.aroundObstacles(1, 0, (x, z) ->
                x >= 0.75 ? RiverCurrentGuide.Cell.BLOCKED : RiverCurrentGuide.Cell.WATER);
        var unloaded = RiverCurrentGuide.aroundObstacles(1, 0, (x, z) ->
                x >= 1 ? RiverCurrentGuide.Cell.UNKNOWN : RiverCurrentGuide.Cell.WATER);
        require(unobstructed.dx() == 1 && unobstructed.dz() == 0 && unobstructed.speedFactor() == 1,
                "open river retains its generated current");
        require(bypass.dx() > 0.5 && bypass.dz() > 0.30 && bypass.speedFactor() >= 0.8,
                "the open right branch carries water around a boulder with downstream progress");
        require(wall.dx() == 1 && wall.dz() == 0 && wall.speedFactor() < 0.6,
                "a cross-stream wall lowers drift without returning it upstream");
        require(unloaded.dx() == 1 && unloaded.dz() == 0 && unloaded.speedFactor() == 1,
                "an unloaded chunk is not treated as a bank");
        System.out.println("PASS river current bypass, wall slowdown, and unloaded boundaries");
    }

    private static void checkSyntheticTerrain() {
        boolean[] land = new boolean[9];
        Arrays.fill(land, true);
        require(analyze(3, new double[]{3, 2, 1, 3, 2, 1, 3, 2, 1}, land)
                .equals(new Result(9, 0, 9, 0, 0, 0)), "open slope");
        require(analyze(3, new double[]{3, 3, 3, 3, 1, 3, 3, 3, 3}, land)
                .equals(new Result(9, 0, 0, 9, 1, 9)), "closed bowl");
        require(analyze(3, new double[9], land)
                .equals(new Result(9, 0, 8, 1, 1, 1)), "flat interior");
        land[4] = false;
        require(analyze(3, new double[]{3, 3, 3, 3, -1, 3, 3, 3, 3}, land)
                .equals(new Result(8, 8, 0, 0, 0, 0)), "marine outlet");
        System.out.println("PASS synthetic open slope, closed bowl, flat interior and marine outlet");
    }

    private static Result analyze(int size, double[] elevation, boolean[] land) {
        int[] downstream = new int[elevation.length];
        int[] upstreamCells = new int[elevation.length];
        Integer[] highestFirst = new Integer[elevation.length];
        int landCount = 0;
        for (int i = 0; i < elevation.length; i++) {
            require(Double.isFinite(elevation[i]), "non-finite elevation at cell " + i);
            if (land[i]) {
                downstream[i] = receiver(i, size, elevation, land);
                upstreamCells[i] = 1;
                highestFirst[landCount++] = i;
            }
        }

        // Strictly decreasing edges make elevation order a valid topological order.
        Arrays.sort(highestFirst, 0, landCount, Comparator.comparingDouble(
                (Integer index) -> elevation[index]).reversed());
        int ocean = 0;
        int edge = 0;
        int sink = 0;
        int sinkCount = 0;
        int largestSinkCatchment = 0;
        for (int j = 0; j < landCount; j++) {
            int cell = highestFirst[j];
            int count = upstreamCells[cell];
            switch (downstream[cell]) {
                case OCEAN -> ocean += count;
                case EDGE -> edge += count;
                case SINK -> {
                    sink += count;
                    sinkCount++;
                    largestSinkCatchment = Math.max(largestSinkCatchment, count);
                }
                default -> upstreamCells[downstream[cell]] += count;
            }
        }
        require(ocean + edge + sink == landCount, "drainage must conserve land cells");
        return new Result(landCount, ocean, edge, sink, sinkCount, largestSinkCatchment);
    }

    private static int receiver(int cell, int size, double[] elevation, boolean[] land) {
        int x = cell % size;
        int z = cell / size;
        int selected = x == 0 || z == 0 || x == size - 1 || z == size - 1 ? EDGE : SINK;
        double bestSlope = 0;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int nx = x + dx;
                int nz = z + dz;
                if ((dx == 0 && dz == 0) || nx < 0 || nx >= size || nz < 0 || nz >= size) {
                    continue;
                }
                int neighbor = nx + nz * size;
                double slope = (elevation[cell] - elevation[neighbor]) / Math.hypot(dx, dz);
                if (slope > bestSlope) {
                    bestSlope = slope;
                    selected = land[neighbor] ? neighbor : OCEAN;
                }
            }
        }
        return selected;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    private record Result(
            int land, int ocean, int edge, int sink, int sinkCount, int largestSinkCatchment
    ) {}
}
