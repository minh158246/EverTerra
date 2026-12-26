package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Climate;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Habitat;
import com.everterra.next.worldgen.geography.hydrology.HydrologyGenerator.Terrain;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;

import java.util.EnumMap;

public final class FreshwaterEcologyDiagnostics {
    private static final Climate WET = new Climate(500, 0.5, 0.9);
    private static final Climate DRY = new Climate(0, 0.5, 0.1);
    private static final Climate SURVEY_CLIMATE = new Climate(500, 0.5, 0.75);

    public static void main(String[] args) {
        checkSynthetic();
        checkVariableRunoff();
        checkRecruitment();
        checkCarvingProtection();
        checkCascade();
        for (long seed : new long[]{42, 12345, 987654321}) {
            GeographyEngine engine = new GeographyEngine(seed);
            checkSurvey(seed, engine, 0, 0, 65, 25_000, WET);
            var regional = checkSurvey(seed, engine, 0, 0, 33, 25_000, SURVEY_CLIMATE);
            var land = nearestLandToOrigin(regional);
            checkSurvey(seed, engine, land.blockX(), land.blockZ(), 33, 1_000, SURVEY_CLIMATE);
        }
    }

    private static HydrologyMap checkSurvey(long seed, GeographyEngine engine, int x, int z,
                                             int size, int step, Climate climate) {
        int radius = size / 2 * step;
        var region = new HydrologyRegion(x - radius, z - radius, size, size, step);
        var map = engine.sampleHydrology(region, (blockX, blockZ) -> climate);
        var repeat = engine.sampleHydrology(region, (blockX, blockZ) -> climate);
        checkRouting(map, climate);
        var habitats = new EnumMap<Habitat, Integer>(Habitat.class);
        var drainage = new EnumMap<HydrologyMap.Outlet, Integer>(HydrologyMap.Outlet.class);
        for (int i = 0; i < region.cellCount(); i++) {
            var cell = map.cell(i);
            require(cell.equals(repeat.cell(i)), "Non-deterministic generation");
            require(cell.outlet() == map.cell(cell.outletIndex()).outlet(), "Incorrect outlet type");
            habitats.merge(cell.ecosystem().habitat(), 1, Integer::sum);
            if (cell.ecosystem().habitat() != Habitat.OCEAN) {
                drainage.merge(cell.outlet(), 1, Integer::sum);
            }
        }
        System.out.printf("seed=%d center=(%d,%d) grid=%dx%d step=%d habitat cells=%s land cells by outlet=%s%n",
                seed, x, z, size, size, step, habitats, drainage);
        return map;
    }

    private static HydrologyMap.Cell nearestLandToOrigin(HydrologyMap map) {
        HydrologyMap.Cell nearest = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (int i = 0; i < map.region().cellCount(); i++) {
            var cell = map.cell(i);
            if (cell.ecosystem().habitat() == Habitat.OCEAN) {
                continue;
            }
            double distance = Math.hypot(cell.blockX(), cell.blockZ());
            if (distance < bestDistance) {
                nearest = cell;
                bestDistance = distance;
            }
        }
        require(nearest != null, "Regional survey fixture must contain land");
        return nearest;
    }

    private static void checkSynthetic() {
        var region = new HydrologyRegion(0, 0, 5, 5, 1000);
        HydrologyMap lake = HydrologyGenerator.generate(region, (x, z) ->
                new Terrain(x == 2000 && z == 2000 ? 0 : x == 0 ? 5 : 10, true), (x, z) -> WET);
        require(lake.cell(2, 2).fillDepthMeters() == 10, "Bowl must fill to its spill");
        require(lake.cell(2, 2).ecosystem().habitat() == Habitat.LAKE, "Wet bowl must support lake");
        checkRouting(lake, WET);

        HydrologyMap flat = HydrologyGenerator.generate(region,
                (x, z) -> new Terrain(10, true), (x, z) -> DRY);
        require(flat.cell(2, 2).ecosystem().habitat() == Habitat.DRY_LAND, "Dry flat stays dry");
        checkRouting(flat, DRY);

        HydrologyMap coast = HydrologyGenerator.generate(region,
                (x, z) -> new Terrain(x == 2000 && z == 2000 ? -5 : 10, x != 2000 || z != 2000),
                (x, z) -> WET);
        require(coast.cell(2, 2).contributingLandCells() == 8, "Marine outlet must receive adjacent runoff");
        require(coast.cell(2, 2).ecosystem().habitat() == Habitat.OCEAN, "Marine classification");
        checkRouting(coast, WET);

        var climate = new Climate(10, 0.2, 0.95);
        require(FreshwaterEcology.classify(Habitat.DRY_LAND, 0, false, climate).habitat()
                == Habitat.PEATLAND, "Cold saturated flat");
        require(FreshwaterEcology.classify(Habitat.DRY_LAND, 0, false, new Climate(10, 0.8, 0.95))
                .habitat() == Habitat.SWAMP, "Warm saturated flat");
        require(FreshwaterEcology.classify(Habitat.DRY_LAND, 0, false, WET).habitat()
                == Habitat.MARSH, "Temperate saturated flat");
        require(FreshwaterEcology.classify(Habitat.DRY_LAND, 0.01, true, new Climate(10, 0.5, 0.6))
                .habitat() == Habitat.FLOODPLAIN, "Moist low-slope land beside channel");
        require(FreshwaterEcology.aquatic(0, 1, 2, WET) == Habitat.STREAM, "Stream threshold");
        require(FreshwaterEcology.aquatic(0, 25, 5, WET) == Habitat.RIVER, "River threshold");
        require(FreshwaterEcology.aquatic(0, 100, 1, WET) == Habitat.DRY_LAND,
                "A large coarse cell cannot form a river from its own runoff");
        System.out.println("PASS synthetic routing, conservation and habitat checks");
    }

    private static void checkVariableRunoff() {
        var region = new HydrologyRegion(-400_000, 150_000, 7, 5, 50_000);
        int ocean = region.index(2, 2);
        int regionOutlet = region.index(6, 2);
        int dryReach = region.index(5, 2);
        double[] runoff = new double[region.cellCount()];
        double[] elevations = new double[region.cellCount()];
        for (int i = 0; i < region.cellCount(); i++) {
            runoff[i] = (i % 7 + i % 5) * 65.5;
            elevations[i] = 30;
        }
        runoff[dryReach] = 0;
        elevations[ocean] = -5;
        elevations[regionOutlet] = 0;
        elevations[dryReach] = 3;
        elevations[region.index(4, 2)] = 8;
        elevations[region.index(3, 2)] = 15;

        var map = HydrologyGenerator.generate(region, (x, z) -> {
            int i = fixtureIndex(region, x, z);
            return new Terrain(elevations[i], i != ocean);
        }, (x, z) -> new Climate(runoff[fixtureIndex(region, x, z)], 0.5, 0.75));

        // Trace each source to its outlet independently of the production accumulation order.
        double[] upstreamRunoff = new double[region.cellCount()];
        int[] upstreamCells = new int[region.cellCount()];
        for (int i = 0; i < region.cellCount(); i++) {
            if (i == ocean) {
                continue;
            }
            int at = i;
            for (int hops = 0; at >= 0; hops++) {
                require(hops < region.cellCount(), "Variable runoff fixture contains a cycle");
                upstreamRunoff[at] += runoff[i];
                upstreamCells[at]++;
                var cell = map.cell(at);
                int next = cell.downstream();
                if (next >= 0) {
                    var downstream = map.cell(next);
                    int dx = Math.abs(cell.blockX() - downstream.blockX());
                    int dz = Math.abs(cell.blockZ() - downstream.blockZ());
                    require(dx <= region.stepBlocks() && dz <= region.stepBlocks(),
                            "Flow must go to an adjacent cell at index " + at);
                    require(downstream.filledMeters() <= cell.filledMeters(),
                            "Flow must not climb filled terrain at index " + at);
                }
                at = next;
            }
        }

        double cellArea = Math.pow(region.stepBlocks(), 2);
        for (int i = 0; i < region.cellCount(); i++) {
            var cell = map.cell(i);
            double expected = upstreamRunoff[i] * cellArea / (1000 * 365.25 * 86400);
            require(cell.contributingLandCells() == upstreamCells[i], "Upstream land count at index " + i);
            require(Math.abs(cell.discharge() - expected) <= Math.max(1, expected) * 1e-10,
                    "Variable runoff discharge at index " + i + ": " + cell.discharge() + " != " + expected);
        }
        require(map.cell(ocean).outlet() == HydrologyMap.Outlet.OCEAN
                        && map.cell(ocean).downstream() == -1 && map.cell(ocean).discharge() > 0,
                "Interior marine cell must receive land runoff as an ocean outlet");
        require(map.cell(regionOutlet).outlet() == HydrologyMap.Outlet.REGION_EDGE
                        && map.cell(regionOutlet).downstream() == -1
                        && map.cell(dryReach).downstream() == regionOutlet && map.cell(dryReach).discharge() > 0,
                "Zero-runoff reach must carry upstream water to the region edge");
        System.out.printf("PASS variable runoff for %d cells, ocean outlet %.2f m³/s, edge outlet %.2f m³/s%n",
                region.cellCount(), map.cell(ocean).discharge(), map.cell(regionOutlet).discharge());
    }

    private static int fixtureIndex(HydrologyRegion region, int blockX, int blockZ) {
        return region.index((blockX - region.blockX(0)) / region.stepBlocks(),
                (blockZ - region.blockZ(0)) / region.stepBlocks());
    }

    private static void checkRecruitment() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var stream = FreshwaterEcology.classify(Habitat.STREAM, 0.01, false, WET);
        var lake = FreshwaterEcology.classify(Habitat.LAKE, 0.01, false, WET);
        require(FreshwaterPopulation.recruit(stream, false, true, 0, 0, 0) == EntityTypes.TADPOLE,
                "Shallow planted stream supports tadpoles");
        require(FreshwaterPopulation.recruit(stream, true, false, 0, 0, 0) == EntityTypes.TADPOLE,
                "Unplanted stream recruits prey before salmon");
        require(FreshwaterPopulation.recruit(stream, true, false, 0, 1, 0) == EntityTypes.SALMON,
                "Deep stream with prey supports salmon");
        require(FreshwaterPopulation.recruit(lake, true, true, 1, 2, 0) == EntityTypes.AXOLOTL,
                "Planted lake with enough prey supports an apex predator");
        require(FreshwaterPopulation.recruit(lake, true, true, 1, 2, 1) != EntityTypes.AXOLOTL,
                "An existing apex predator suppresses additional apex recruitment");
        require(FreshwaterPopulation.recruit(lake, true, true, 2, 5, 1) == null,
                "Eight resident aquatic animals reach the local population cap");
        require(FreshwaterPopulation.recruit(FreshwaterEcology.OCEAN, true, true, 0, 0, 0) == null,
                "The freshwater food web cannot recruit in ocean habitat");
        System.out.println("PASS freshwater prey, salmon, apex recruitment and local capacity");
    }

    private static void checkCarvingProtection() {
        var slab = Blocks.OAK_SLAB.defaultBlockState();
        var waterloggedSlab = slab.setValue(BlockStateProperties.WATERLOGGED, true);
        require(!FreshwaterWorldFeature.canReplace(waterloggedSlab, false, true, true),
                "Broad rivers must preserve waterlogged terrain");
        var floodedRoots = Blocks.MANGROVE_ROOTS.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, true);
        require(floodedRoots.isSolid() && !FreshwaterWorldFeature.canReplace(floodedRoots, false, true, true),
                "Existing water must be protected even when its block passes the broad river solid check");
        for (var block : new Block[]{Blocks.WATER, Blocks.LAVA, Blocks.CHEST, Blocks.BEDROCK}) {
            require(!FreshwaterWorldFeature.canReplace(block.defaultBlockState(), false, true, true),
                    "Broad rivers must preserve existing fluid, block entities and bedrock: " + block);
        }
        require(FreshwaterWorldFeature.canReplace(Blocks.MUD.defaultBlockState(), false, false, false),
                "Freshwater can replace ordinary mud in a channel bed");
        require(FreshwaterWorldFeature.canReplace(Blocks.SNOW.defaultBlockState(), false, true, false),
                "Alpine rivers can clear snow along their course");
        require(FreshwaterWorldFeature.canReplace(Blocks.AIR.defaultBlockState(), false, true, true),
                "Broad rivers preserve support for shaping across native cave voids");
        require(!FreshwaterWorldFeature.canReplace(Blocks.DIRT.defaultBlockState(), true, true, true),
                "Filling lake water above the floor cannot erase protruding blocks");
        System.out.println("PASS freshwater carving protects fluids, waterlogged blocks, block entities and bedrock");
    }

    private static void checkCascade() {
        var lip = new BlockPos(-8, 80, -16);
        var edge = lip.south();
        var impact = edge.below(3);
        var flowing = Fluids.FLOWING_WATER.getFlowing(7, false);
        var falling = Fluids.FLOWING_WATER.getFlowing(8, true);
        var source = Fluids.WATER.defaultFluidState();
        var empty = Fluids.EMPTY.defaultFluidState();
        var column = new java.util.HashMap<>(java.util.Map.of(
                edge, flowing, edge.below(), falling, edge.below(2), falling, impact, source));
        require(impact.equals(FreshwaterCurrent.cascadeFoot(lip, 0, 1, p -> column.getOrDefault(p, empty))),
                "Downstream falling water reaches the lower pool");
        require(impact.equals(FreshwaterCurrent.cascadeFoot(lip, 0.8, 0.6, p -> column.getOrDefault(p, empty))),
                "A diagonal reach can use the matching cardinal flow");
        require(FreshwaterCurrent.cascadeFoot(lip, 0, -1, p -> column.getOrDefault(p, empty)) == null,
                "Upstream water must not generate cascade spray");
        column.remove(edge.below(2));
        require(FreshwaterCurrent.cascadeFoot(lip, 0, 1, p -> column.getOrDefault(p, empty)) == null,
                "A gap must disconnect the lower pool");
        column.put(edge.below(), source);
        require(FreshwaterCurrent.cascadeFoot(lip, 0, 1, p -> column.getOrDefault(p, empty)) == null,
                "A shallow wet step with no falling column must not spray");
        column.put(lip, source);
        require(!RiverCascade.isWaterStep(lip, Direction.SOUTH, p -> column.getOrDefault(p, empty)),
                "Water at the same height must not generate a vertical face");
        column.remove(edge);
        require(RiverCascade.isWaterStep(lip, Direction.SOUTH, p -> column.getOrDefault(p, empty)),
                "A downstream step connects two water surfaces one block apart");
        require(!RiverCascade.isWaterStep(lip, Direction.NORTH, p -> column.getOrDefault(p, empty)),
                "A step must connect in the downstream direction");
        column.remove(edge.below());
        require(!RiverCascade.isWaterStep(lip, Direction.SOUTH, p -> column.getOrDefault(p, empty)),
                "A dry drop must not generate a vertical face");
        System.out.println("PASS downstream cascade and shallow-step detection");
    }

    private static void checkRouting(HydrologyMap map, Climate climate) {
        int count = map.region().cellCount();
        int land = 0;
        int outletContributing = 0;
        double outletDischarge = 0;
        for (int i = 0; i < count; i++) {
            var cell = map.cell(i);
            require(cell.fillDepthMeters() >= 0, "Routing must preserve or raise terrain");
            if (cell.ecosystem().habitat() != Habitat.OCEAN) {
                land++;
            }
            if (cell.downstream() < 0) {
                require(cell.outletIndex() == i, "Terminal cell must identify itself as outlet");
                outletContributing += cell.contributingLandCells();
                outletDischarge += cell.discharge();
            }
            int next = i;
            int traversed = 0;
            while (map.cell(next).downstream() >= 0) {
                next = map.cell(next).downstream();
                require(++traversed < count, "Flow cycle");
            }
            require(next == cell.outletIndex(), "Incorrect basin outlet");
            var web = cell.ecosystem().foodWeb();
            for (double score : new double[]{web.producers(), web.grazers(), web.detritivores(),
                    web.smallPredators(), web.apexPredators()}) {
                require(score >= 0 && score <= 1, "Food web score out of range");
            }
            require(web.apexPredators() <= web.smallPredators()
                    && web.smallPredators() <= web.producers(), "Trophic support increases upstream");
        }
        require(outletContributing == land, "Land cell mass balance");
        double step = map.region().stepBlocks();
        double expected = land * step * step * climate.runoffMillimeters() / 1000 / (365.25 * 86400);
        require(Math.abs(outletDischarge - expected) <= Math.max(1, expected) * 1e-10,
                "Discharge mass balance");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
