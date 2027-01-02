package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.everterra.next.worldgen.KunlunWorld;

import com.everterra.next.EverTerraNext;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Climate;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Ecosystem;
import com.everterra.next.worldgen.geography.hydrology.FreshwaterEcology.Habitat;
import com.everterra.next.worldgen.geography.hydrology.HydrologyMap.Cell;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.Fluids;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Projects finite drainage maps onto the native Overworld surface, one chunk at a time. */
public final class FreshwaterWorldFeature implements Feature {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("everterra_next", "freshwater");
    private static final ResourceKey<Feature> CONFIGURED = ResourceKey.create(Registries.FEATURE, ID);
    private static final MapCodec<FreshwaterWorldFeature> CODEC = MapCodec.unit(FreshwaterWorldFeature::new);
    private static final int STEP = 16;
    private static final int TILE = 256;
    private static final int SURVEY_STEP = 32;
    private static final int SURVEY_TILE = 512;
    private static final int HALO = 2;
    private static final int ALPINE_HALO = 6;
    private static final int VALLEY_HALO = 10;
    private static final FreshwaterWorldFeature ALPINE_FEATURE = new FreshwaterWorldFeature();
    // Calibrate visible rivers to tens of contributing cells and wetlands to gentle block gradients.
    private static final double HABITAT_DISCHARGE_SCALE = Math.pow(4_000.0 / STEP, 2);
    private static final double HABITAT_SLOPE_SCALE = 0.08;
    private static final Map<ServerLevel, Cache<Long, HydrologyMap>> MAPS = new WeakHashMap<>();
    private static final boolean TRACE = Boolean.getBoolean("everterra.freshwater.trace");
    private static final Map<ServerLevel, BasinNetwork> BASINS = new WeakHashMap<>();

    public static void register() {
        Registry.register(BuiltInRegistries.FEATURE_TYPE, ID, CODEC);
        var mod = FabricLoader.getInstance().getModContainer("everterra_next").orElseThrow();
        if (!ResourceLoader.registerBuiltinPack(ID, mod, PackActivationType.NORMAL)) {
            throw new IllegalStateException("Freshwater data pack is missing");
        }
    }

    public static Feature enabledFeature(ServerLevel level) {
        if (!level.dimension().equals(Level.OVERWORLD)) {
            return null;
        }
        if (PlanetTerrainDensity.usesAlpineRivers(level.getChunkSource().getGenerator())) {
            return ALPINE_FEATURE;
        }
        return level.registryAccess().lookupOrThrow(Registries.FEATURE).get(CONFIGURED)
                .map(holder -> holder.value()).orElse(null);
    }

    @Override
    public MapCodec<FreshwaterWorldFeature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if (!(level instanceof WorldGenRegion world) || !world.getLevel().dimension().equals(Level.OVERWORLD)
                || !(generator instanceof NoiseBasedChunkGenerator)) {
            return false;
        }
        long started = TRACE ? System.nanoTime() : 0;
        ChunkPos chunk = world.getCenter();
        boolean localRelief = PlanetTerrainDensity.usesLocalRelief(generator);
        boolean alpineRivers = PlanetTerrainDensity.usesAlpineRivers(generator);
        boolean valleyRivers = PlanetTerrainDensity.usesLinkedRanges(generator);
        boolean terrainSurvey = PlanetTerrainDensity.usesTerrainSurvey(generator);
        boolean broadMeanders = PlanetTerrainDensity.usesScatteredRanges(generator);
        boolean curved = PlanetTerrainDensity.usesCurvedTributaries(generator);
        int sea = generator.getSeaLevel();
        var terrainState = world.getLevel().getChunkSource().randomState();
        var surfaceField = PlanetTerrainDensity.surfaceField(generator);
        AlpineChannel.Terrain originalTerrain = (x, z) -> terrainState.sampleBlockValueUncached(surfaceField, x, 0, z);
        Route[] routes = null;
        boolean specialPool=com.everterra.next.worldgen.KunlunWorld.specialPoolChunk(world.getLevel(),chunk); boolean spiritIsland=com.everterra.next.worldgen.PenglaiWorld.islandChunk(world.getLevel(),chunk);
        var counts = TRACE ? new EnumMap<Habitat, Integer>(Habitat.class) : null;
        var samples = TRACE ? new EnumMap<Habitat, BlockPos>(Habitat.class) : null;
        int[] edges = TRACE ? new int[4] : null;
        boolean frontier=com.everterra.next.worldgen.MythicFrontierWorld.protectedChunk(world.getLevel(),chunk);
        boolean olympus=com.everterra.next.worldgen.OlympusRegion.protectedChunk(world.getLevel(),chunk);
        boolean changed = false;
        boolean spawnMobs = world.getLevel().getGameRules().get(GameRules.SPAWN_MOBS);
        boolean stockSelected = false;
        boolean stocked = false;
        long fingerprint = 0;
        for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
            for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
                if(olympus&&com.everterra.next.worldgen.OlympusRegion.protectedColumn(world.getLevel(),x,z))continue;
                if(frontier&&com.everterra.next.worldgen.MythicFrontierWorld.protectedColumn(world.getLevel(),x,z))continue; if(specialPool&&com.everterra.next.worldgen.KunlunWorld.protectedPoolColumn(world.getLevel(),x,z))continue; if(spiritIsland&&com.everterra.next.worldgen.PenglaiWorld.protectedColumn(world.getLevel(),x,z))continue;
                int surface = world.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
                if (surface < sea - (curved ? 1 : 0) || surface < world.getMinY() + 10
                        || world.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) > surface + 1) {
                    continue;
                }
                if (routes == null) {
                    routes = routesNearChunk(world.getLevel(), generator, chunk, alpineRivers, valleyRivers, terrainSurvey, broadMeanders);
                }
                double mountain=KunlunWorld.riverConstraint(world.getLevel(),x,z);
                int incision = mountain>.3 ? 8 : broadMeanders ? 27 : terrainSurvey ? 14 : 8;
                var shape = profile(routes, x, z, surface, localRelief, sea, alpineRivers, valleyRivers);
                if (shape == null) {
                    if (curved && mountain<.35) {
                        changed |= gradeBank(world, routes, x, z, surface, sea, incision, originalTerrain);
                    }
                    continue;
                }
                int water = shape.lake() ? shape.lakeSurface()
                        : channelWater(surface, incision, shape.channelGrade(), sea, curved);
                if(mountain>.35&&!shape.lake())water=Math.min(water,surface-2);
                if (shape.lake() && (valleyRivers ? water - surface > 12 || surface > water
                        : Math.abs(water - surface) > 5 || (alpineRivers && surface > water + 1))) {
                    continue;
                }
                int bed = Math.min(surface - 1, water - (mountain>.35?Math.min(3,shape.depth()):shape.depth()));
                int usualBed = bed;
                if (curved && mountain<.35 && shape.currentSection() != null && shape.depth() >= 2
                        && shape.currentSection().centerDistance() <= shape.depth()) {
                    bed = joinDownstreamBed(routes, x, z, bed, water, sea, incision,
                            shape.currentSection(), originalTerrain);
                }
                var pos = new BlockPos(x, bed, z);
                boolean replace = canShape(world, pos, surface, water, alpineRivers, broadMeanders);
                if (!replace && bed < usualBed) {
                    // A spring, cave aquifer or protected block can stop extra incision.
                    bed = usualBed;
                    pos = pos.atY(bed);
                    replace = canShape(world, pos, surface, water, alpineRivers, broadMeanders);
                }
                if (!replace) {
                    continue;
                }
                var ecosystem = shape.ecosystem();
                double detritus = ecosystem.foodWeb().detritivores();
                var sediment = (mountain>.35 ? Blocks.GRAVEL : detritus >= 0.25 ? Blocks.MUD : Blocks.CLAY).defaultBlockState();
                if (curved && shape.currentSection() != null && water - bed <= 2) {
                    var originalCover = world.getBlockState(pos.atY(surface));
                    sediment = shoreSediment(world, pos, originalCover, sediment);
                }
                setBlock(world, pos, sediment);
                for (int y = bed + 1; y <= Math.max(surface, water); y++) {
                    setBlock(world, new BlockPos(x, y, z),
                            (y <= water ? Blocks.WATER : Blocks.AIR).defaultBlockState());
                }
                boolean plant = random.nextDouble() < ecosystem.foodWeb().producers() * (mountain>.35 ? .045 : .38);
                if (plant) {
                    setBlock(world, pos.above(), Blocks.SEAGRASS.defaultBlockState());
                } else if (mountain<.35 && !stockSelected && water - bed >= 2) {
                    var type = selectStock(random, ecosystem);
                    if (type != null) {
                        // Keep the planting random sequence the same when mob spawning is disabled.
                        stockSelected = true;
                        stocked = spawnMobs && stock(world, pos.above(), type);
                    }
                }
                if (FreshwaterEcology.isChannel(ecosystem.habitat())) {
                    // Seed the fluid update at intervals on large reaches; nearby columns receive neighbor updates.
                    int tickMask = shape.depth() <= 3 ? 3 : 15;
                    if (bed < usualBed || !broadMeanders || ((x * 13 + z * 7) & tickMask) == 0) {
                        world.scheduleTick(new BlockPos(x, water, z), Fluids.WATER, Fluids.WATER.getTickDelay(world));
                    }
                }
                changed = true;
                if (counts != null) {
                    counts.merge(ecosystem.habitat(), 1, Integer::sum);
                    samples.putIfAbsent(ecosystem.habitat(), new BlockPos(x, water, z));
                    fingerprint = fingerprint * 31 + pos.asLong() * 7 + water * 3L
                            + ecosystem.habitat().ordinal() + (plant ? 13 : 0);
                    if (FreshwaterEcology.isChannel(ecosystem.habitat())) {
                        markEdges(edges, chunk, x, z);
                    }
                }
            }
        }
        if (counts != null && changed) {
            EverTerraNext.LOGGER.info(
                    "Freshwater worldgen seed={} chunk={} columns={} stocked={} hash={} micros={} edges={} samples={}",
                    world.getSeed(), chunk, counts, stocked, fingerprint, (System.nanoTime() - started) / 1000,
                    Arrays.toString(edges), samples);
        }
        return changed;
    }

    private boolean gradeBank(WorldGenRegion world, Route[] routes, int x, int z, int surface, int sea, int incision,
                              AlpineChannel.Terrain originalTerrain) {
        int target = surface;
        int shoreWater = sea - 1;
        for (var route : routes) {
            if (route == null || route.alpine() == null) continue;
            var bank = route.alpine().bank(x, z);
            if (bank == null) continue;
            // Anchor the dry slope to nearby water at its actual grade, including shallow side arms.
            int edgeSurface = Mth.ceil(originalTerrain.height(bank.shoreX(), bank.shoreZ())) - 1;
            int water = edgeSurface < sea - 1 ? sea - 1
                    : channelWater(edgeSurface, incision, bank.grade(), sea, true);
            int sloped = bank.surface(surface, water);
            if (sloped < target) {
                target = sloped;
                shoreWater = water;
            }
        }
        if (target >= surface) return false;
        var pos = new BlockPos(x, target, z);
        if (!canShape(world, pos, surface, surface, true, true)) return false;
        var state = world.getBlockState(pos);
        var cover = world.getBlockState(new BlockPos(x, surface, z));
        if (target <= shoreWater + 1) {
            double turf = AlpineChannel.shoreVariation(x, z);
            if (cover.is(Blocks.GRASS_BLOCK) && turf > (target > shoreWater ? -0.22 : 0.34)) {
                setBlock(world, pos, cover);
            } else {
                setBlock(world, pos, shoreSediment(world, pos, cover, Blocks.COARSE_DIRT.defaultBlockState()));
            }
        } else if (state.isAir() || cover.is(BlockTags.DIRT) || cover.is(BlockTags.SAND)) {
            setBlock(world, pos, naturalSurface(cover) ? cover : Blocks.GRAVEL.defaultBlockState());
        }
        for (int y = target + 1; y <= surface; y++) {
            setBlock(world, new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
        }
        return true;
    }

    private static BlockState shoreSediment(WorldGenRegion world, BlockPos pos, BlockState cover, BlockState fallback) {
        int x = pos.getX(), z = pos.getZ();
        double patch = 0.42 * AlpineChannel.shoreVariation(x, z)
                + 0.38 * Math.sin(x * 0.417 + z * 0.323) + 0.20 * Math.sin(x * 0.137 - z * 0.482);
        if ((cover.is(BlockTags.SAND) && patch > 0.10) || patch > 0.42) {
            if (!world.getBlockState(pos.below()).isSolid()) return fallback;
            return cover.is(BlockTags.SAND) && patch < 0.58 ? cover : Blocks.GRAVEL.defaultBlockState();
        }
        if (patch < -0.35 && (fallback.is(Blocks.COARSE_DIRT) || cover.is(BlockTags.DIRT))) {
            return Blocks.MUD.defaultBlockState();
        }
        return fallback;
    }

    private static int channelWater(int surface, int incision, int grade, int sea, boolean curved) {
        // A dry shelf at the sea surface needs a navigable opening through its top block.
        int cap = curved && surface == sea - 1 ? surface : surface - 1;
        return Math.min(cap, Math.max(surface - incision, grade));
    }

    private static int joinDownstreamBed(Route[] routes, int x, int z, int bed, int water, int sea, int incision,
                                         AlpineChannel.Section section, AlpineChannel.Terrain terrain) {
        double dx = section.downstreamX();
        double dz = section.downstreamZ();
        double threshold = Math.max(Math.abs(dx), Math.abs(dz)) * 0.36;
        if (Math.abs(dx) > threshold) {
            bed = joinNeighbor(routes, x + (dx > 0 ? 1 : -1), z, bed, water, sea, incision, terrain);
        }
        if (Math.abs(dz) > threshold) {
            bed = joinNeighbor(routes, x, z + (dz > 0 ? 1 : -1), bed, water, sea, incision, terrain);
        }
        return bed;
    }

    private static int joinNeighbor(Route[] routes, int x, int z, int bed, int water, int sea, int incision,
                                    AlpineChannel.Terrain terrain) {
        // Read the same pre-feature terrain on either side of a chunk border.
        int surface = Mth.ceil(terrain.height(x, z)) - 1;
        if (surface >= bed + incision + 1) return bed;
        var next = profile(routes, x, z, surface, true, sea, true, true);
        if (next == null || next.currentSection() == null) return bed;
        int nextWater = surface < sea - 1 ? sea - 1 : channelWater(surface, incision, next.channelGrade(), sea, true);
        return AlpineChannel.connectingBed(bed, water, nextWater);
    }

    // West/east masks use local Z, north/south masks use local X.
    private static void markEdges(int[] edges, ChunkPos chunk, int x, int z) {
        int localX = x - chunk.getMinBlockX();
        int localZ = z - chunk.getMinBlockZ();
        if (localX == 0) edges[0] |= 1 << localZ;
        if (localX == STEP - 1) edges[1] |= 1 << localZ;
        if (localZ == 0) edges[2] |= 1 << localX;
        if (localZ == STEP - 1) edges[3] |= 1 << localX;
    }

    private static HydrologyMap mapFor(ServerLevel level, ChunkGenerator generator, int tileX, int tileZ, int step, int tile) {
        Cache<Long, HydrologyMap> cache;
        synchronized (MAPS) {
            cache = MAPS.computeIfAbsent(level, unused -> CacheBuilder.newBuilder().maximumSize(64).build());
        }
        return cache.asMap().computeIfAbsent(ChunkPos.pack(tileX, tileZ), unused -> {
            int halo = PlanetTerrainDensity.usesLinkedRanges(generator) ? VALLEY_HALO
                    : PlanetTerrainDensity.usesAlpineRivers(generator) ? ALPINE_HALO : HALO;
            int offset = halo * step - step / 2;
            int size = tile / step + 2 * halo;
            var region = new HydrologyRegion(tileX * tile - offset, tileZ * tile - offset, size, size, step);
            var state = level.getChunkSource().randomState();
            var climateSampler = state.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
            var biomes = generator.getBiomeSource().createResolver(climateSampler);
            int sea = generator.getSeaLevel();
            boolean curved = PlanetTerrainDensity.usesCurvedTributaries(generator);
            boolean localRelief = PlanetTerrainDensity.usesLocalRelief(generator);
            var surfaceField = PlanetTerrainDensity.surfaceField(generator);
            HydrologyGenerator.TerrainSampler terrainSampler = localRelief ? (x, z) -> {
                    float surface = state.sampleBlockValueUncached(surfaceField, x, 0, z);
                    if (curved && surface <= sea - 1) {
                        if (marineBiome(biomes, sea, x, z)) {
                            return new HydrologyGenerator.Terrain(surface, false);
                        }
                        // An inland pool is a through-flow or retention area, never a marine sink.
                        return new HydrologyGenerator.Terrain(sea - 1 + 0.01, true);
                    }
                    return new HydrologyGenerator.Terrain(surface, surface > sea || curved);
                } : (x, z) -> {
                int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, state) - 1;
                return new HydrologyGenerator.Terrain(floor, floor >= sea);
            };
            FreshwaterEcology.ClimateSampler climateInput = (x, z) -> {
                var climate = climateSampler.sample(x >> 2, sea >> 2, z >> 2);
                double moisture = Mth.clamp(0.78 + climate.humidity() / 24_000.0, 0.35, 0.99);
                double warmth = Mth.clamp(0.5 + climate.temperature() / 20_000.0, 0.1, 0.95);
                return new Climate(180 + 650 * moisture, warmth, moisture);
            };
            if (step == SURVEY_STEP && localRelief) {
                BasinNetwork network;
                synchronized (BASINS) {
                    network = BASINS.computeIfAbsent(level, ignored -> new BasinNetwork(
                            terrainSampler, climateInput, HABITAT_DISCHARGE_SCALE, HABITAT_SLOPE_SCALE));
                }
                return network.window(region);
            }
            return HydrologyGenerator.generate(region, terrainSampler, climateInput,
                    HABITAT_DISCHARGE_SCALE, HABITAT_SLOPE_SCALE);
        });
    }

    private static boolean marineBiome(BiomeResolver biomes, int sea, int x, int z) {
        return biomes.getNoiseBiome(x >> 2, (sea - 1) >> 2, z >> 2).is(BiomeTags.IS_OCEAN);
    }

    private static Route[] routesNearChunk(ServerLevel level, ChunkGenerator generator, ChunkPos chunk,
                                           boolean alpineRivers, boolean valleyRivers, boolean terrainSurvey, boolean broadMeanders) {
        boolean curved = PlanetTerrainDensity.usesCurvedTributaries(generator);
        boolean coarseNetwork = terrainSurvey || broadMeanders;
        int radius = broadMeanders ? 4 : terrainSurvey ? 2 : valleyRivers ? 3 : alpineRivers ? 2 : 1;
        int step = coarseNetwork ? SURVEY_STEP : STEP;
        int tile = coarseNetwork ? SURVEY_TILE : TILE;
        int centerX = Math.floorDiv(chunk.getMiddleBlockX(), step) * step + step / 2;
        int centerZ = Math.floorDiv(chunk.getMiddleBlockZ(), step) * step + step / 2;
        int size = 2 * radius + 1;
        var routes = new Route[size * size];
        // Each segment has one owner. Adjacent chunks use that same segment even across a tile border.
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                int x = centerX + dx * step;
                int z = centerZ + dz * step;
                var map = mapFor(level, generator, Math.floorDiv(x, tile), Math.floorDiv(z, tile), step, tile);
                var region = map.region();
                int column = (x - region.originX()) / step;
                int row = (z - region.originZ()) / step;
                var from = map.cell(column, row);
                Cell to = from.downstream() < 0 ? null : map.cell(from.downstream());
                var habitat = from.ecosystem().habitat();
                boolean lake = habitat == Habitat.LAKE && (coarseNetwork
                        ? from.outlet() == HydrologyMap.Outlet.INLAND_BASIN
                        : (!valleyRivers || sustainedBasin(map, column, row, from)));
                boolean draining = coarseNetwork ? habitat != Habitat.OCEAN
                        : FreshwaterEcology.isChannel(habitat) || (valleyRivers && habitat == Habitat.LAKE && !lake);
                int minCatchment = coarseNetwork ? 5 : valleyRivers ? 12 : 5;
                double mountain=KunlunWorld.riverConstraint(level,from.blockX(),from.blockZ());
                // Alpine source streams need a meaningful drainage area; preserve lowland routing.
                if(mountain>.12){int highlandMinimum=(int)Math.round(4+mountain*12);
                    if(to!=null&&from.filledMeters()-to.filledMeters()>10)highlandMinimum+=5;
                    minCatchment=Math.max(minCatchment,highlandMinimum);
                }
                var channel = alpineRivers && to != null && draining && from.contributingLandCells() >= minCatchment
                        && (!valleyRivers || reachesMainChannel(map, from, coarseNetwork ? 24 : 30))
                        ? curved ? curvedChannel(level, generator, from, to)
                        : new AlpineChannel(from, to, generator.getSeaLevel(), valleyRivers, coarseNetwork, broadMeanders) : null;
                if (broadMeanders && !lake && (channel == null || !channel.touches(chunk.getMinBlockX(), chunk.getMinBlockZ(),
                        chunk.getMaxBlockX(), chunk.getMaxBlockZ()))) continue;
                var ecosystem = !lake && (coarseNetwork || valleyRivers && habitat == Habitat.LAKE)
                        ? new Ecosystem(from.contributingLandCells() >= (coarseNetwork ? 24 : 60) ? Habitat.RIVER : Habitat.STREAM,
                        from.ecosystem().foodWeb()) : from.ecosystem();
                routes[(dz + radius) * size + dx + radius] = new Route(from, to, channel, lake, ecosystem);
            }
        }
        return routes;
    }

    private static final Map<ServerLevel, Cache<Long, AlpineChannel>> CURVES = new WeakHashMap<>();

    private static AlpineChannel curvedChannel(ServerLevel level, ChunkGenerator generator, Cell from, Cell to) {
        Cache<Long, AlpineChannel> cache;
        synchronized (CURVES) {
            cache = CURVES.computeIfAbsent(level, unused -> CacheBuilder.newBuilder().maximumSize(8192).build());
        }
        return cache.asMap().computeIfAbsent(ChunkPos.pack(from.blockX(), from.blockZ()), unused -> {
            var state = level.getChunkSource().randomState();
            var field = PlanetTerrainDensity.surfaceField(generator);
            int sea = generator.getSeaLevel();
            AlpineChannel.Terrain height = (x, z) -> state.sampleBlockValueUncached(field, x, 0, z);
            var biomes = generator.getBiomeSource().createUncachedResolver(state);
            return new AlpineChannel(from, to, sea, true, true, true, height,
                    (x, z) -> height.height(x, z) < sea - 1.15 && marineBiome(biomes, sea, x, z),
                    KunlunWorld.riverConstraint(level,from.blockX(),from.blockZ()),
                    KunlunWorld.riverConstraint(level,to.blockX(),to.blockZ()));
        });
    }

    public record CoastalFork(BlockPos upstream, BlockPos main, BlockPos arm, BlockPos mainSea, BlockPos armSea) {}

    /** Returns routed coastal forks, with independent probes for inspecting the generated water. */
    public static java.util.List<CoastalFork> coastalForks(ServerLevel level, BlockPos center, int radiusInTiles) {
        var generator = level.getChunkSource().getGenerator();
        if (!PlanetTerrainDensity.usesCurvedTributaries(generator)) return java.util.List.of();
        var result = new java.util.ArrayList<CoastalFork>();
        int cx = Math.floorDiv(center.getX(), SURVEY_TILE), cz = Math.floorDiv(center.getZ(), SURVEY_TILE);
        int sea = generator.getSeaLevel();
        for (int tz = cz - radiusInTiles; tz <= cz + radiusInTiles; tz++) {
            for (int tx = cx - radiusInTiles; tx <= cx + radiusInTiles; tx++) {
                var map = mapFor(level, generator, tx, tz, SURVEY_STEP, SURVEY_TILE);
                int cells = SURVEY_TILE / SURVEY_STEP;
                for (int z = VALLEY_HALO; z < VALLEY_HALO + cells; z++) {
                    for (int x = VALLEY_HALO; x < VALLEY_HALO + cells; x++) {
                        var from = map.cell(x, z);
                        if (from.downstream() < 0) continue;
                        var to = map.cell(from.downstream());
                        if (!AlpineChannel.eligibleMouth(from, to, sea, true)) continue;
                        var channel = curvedChannel(level, generator, from, to);
                        if (!channel.hasMouthFork()) continue;
                        for (double cut : new double[]{0.62, 0.73, 0.84, 0.94}) {
                            result.add(new CoastalFork(position(channel.point(0.15, channel.centerOffset(0.15)), sea),
                                    position(channel.point(cut, channel.centerOffset(cut)), sea),
                                    position(channel.point(cut, channel.forkOffset(cut)), sea),
                                    position(channel.point(1, 0), sea), position(channel.forkSea(), sea)));
                        }
                    }
                }
            }
        }
        return java.util.List.copyOf(result);
    }

    private static BlockPos position(AlpineChannel.Point point, int sea) {
        return new BlockPos(point.x(), sea - 1, point.z());
    }

    private static boolean reachesMainChannel(HydrologyMap map, Cell from, int catchment) {
        var cell = from;
        for (int i = 0; i <= 10; i++) {
            if (cell.contributingLandCells() >= catchment || cell.ecosystem().habitat() == Habitat.OCEAN) return true;
            if (cell.downstream() < 0) return false;
            cell = map.cell(cell.downstream());
        }
        return false;
    }

    private static boolean sustainedBasin(HydrologyMap map, int column, int row, Cell center) {
        if (center.fillDepthMeters() < 3.5) return false;
        int neighbors = 0;
        int catchment = center.contributingLandCells();
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx == 0 && dz == 0) continue;
                var other = map.cell(column + dx, row + dz);
                if (other.fillDepthMeters() >= 3.0 && Math.abs(other.filledMeters() - center.filledMeters()) <= 0.25) {
                    neighbors++;
                    catchment = Math.max(catchment, other.contributingLandCells());
                }
            }
        }
        return neighbors >= 4 && catchment >= 90;
    }

    private static Profile profile(Route[] routes, int x, int z, int surface, boolean localRelief, int sea,
                                   boolean alpineRivers, boolean valleyRivers) {
        var centerRoute = routes[routes.length / 2];
        var center = centerRoute == null ? null : centerRoute.from();
        var ecosystem = center == null ? FreshwaterEcology.OCEAN : center.ecosystem();
        if (ecosystem.habitat() == Habitat.OCEAN && !alpineRivers) {
            return null;
        }
        Profile channel = null;
        for (var route : routes) {
            if (route == null) continue;
            var from = route.from();
            var habitat = route.ecosystem().habitat();
            if (route.lake() && distanceSquared(x, z, from) <= (from.outlet() == HydrologyMap.Outlet.INLAND_BASIN ? 625 : valleyRivers ? 144 : 100)) {
                int lakeWater = (int) from.filledMeters() - 1;
                if (!valleyRivers || lakeWater >= surface && lakeWater - surface <= 12) {
                    return new Profile(from.ecosystem(), 3, lakeWater);
                }
            }
            if (alpineRivers) {
                if (route.alpine() == null) continue;
                var section = route.alpine().sample(x, z);
                if (section != null) {
                    var reach = channel == null || habitat == Habitat.RIVER ? route.ecosystem() : channel.ecosystem();
                    int depth = channel == null ? section.depth() : Math.max(section.depth(), channel.depth());
                    int grade = channel == null ? section.water() : Math.min(section.water(), channel.channelGrade());
                    boolean prefer = channel == null || preferCurrent(route, section, channel);
                    channel = new Profile(reach, depth, Integer.MIN_VALUE, grade,
                            prefer ? route : channel.currentRoute(), prefer ? section : channel.currentSection());
                }
                continue;
            }
            int width = habitat == Habitat.RIVER ? 4 : 2;
            if (FreshwaterEcology.isChannel(habitat) && route.to() != null
                    && (channel == null || channel.depth() < 3)
                    && (!localRelief || visibleChannel(from, route.to(), habitat, sea))
                    && withinChannel(x, z, from, route.to(), width, localRelief)) {
                channel = new Profile(from.ecosystem(), width == 4 ? 3 : 2, Integer.MIN_VALUE, Integer.MAX_VALUE, route, null);
            }
        }
        if (channel != null) {
            return channel;
        }
        if (valleyRivers) return null;
        return switch (ecosystem.habitat()) {
            case MARSH, SWAMP, PEATLAND, FLOODPLAIN -> distanceSquared(x, z, center) <= 25
                    ? new Profile(ecosystem, 1, Integer.MIN_VALUE) : null;
            default -> null;
        };
    }

    private static boolean preferCurrent(Route route, AlpineChannel.Section section, Profile chosen) {
        var previous = chosen.currentRoute();
        double difference = section.centerDistance() - chosen.currentSection().centerDistance();
        if (Math.abs(difference) <= 0.35) {
            if (sameNode(route.from(), previous.to())) return true;
            if (sameNode(previous.from(), route.to())) return false;
        }
        return route.from().discharge() > previous.from().discharge();
    }

    private static boolean sameNode(Cell first, Cell second) {
        return second != null && first.blockX() == second.blockX() && first.blockZ() == second.blockZ();
    }

    private static boolean visibleChannel(Cell from, Cell to, Habitat habitat, int sea) {
        // Filter shallow coastal rivulets created when a gentle slope routes every cell toward the sea.
        if (habitat == Habitat.RIVER && from.contributingLandCells() >= 16) return true;
        return from.elevationMeters() >= sea + 5 && from.contributingLandCells() >= 5
                && (from.elevationMeters() - to.elevationMeters() >= 0.7 || to.ecosystem().habitat() == Habitat.LAKE);
    }

    private static int distanceSquared(int x, int z, Cell cell) {
        int dx = x - cell.blockX();
        int dz = z - cell.blockZ();
        return dx * dx + dz * dz;
    }

    private static boolean withinChannel(int x, int z, Cell from, Cell to, int width, boolean localRelief) {
        int dx = to.blockX() - from.blockX();
        int dz = to.blockZ() - from.blockZ();
        int offsetX = x - from.blockX();
        int offsetZ = z - from.blockZ();
        int lengthSquared = dx * dx + dz * dz;
        double along = Mth.clamp((double) (offsetX * dx + offsetZ * dz) / lengthSquared, 0, 1);
        double crossX = offsetX - along * dx;
        double crossZ = offsetZ - along * dz;
        if (localRelief) {
            int side = (Mth.getSeed(from.blockX(), 0, from.blockZ()) & 1) == 0 ? -1 : 1;
            double bend = side * 9 * along * (1 - along) / Math.sqrt(lengthSquared);
            crossX += dz * bend;
            crossZ -= dx * bend;
        }
        return crossX * crossX + crossZ * crossZ <= width * width;
    }

    private static boolean canShape(WorldGenRegion world, BlockPos bed, int surface, int water, boolean alpineRivers, boolean broadMeanders) {
        int top = Math.max(surface, water);
        if (world.isOutsideBuildHeight(bed) || world.isOutsideBuildHeight(top)) {
            return false;
        }
        var cursor = bed.mutable();
        for (int y = bed.getY(); y <= top; y++) {
            cursor.setY(y);
            if (!canReplace(world.getBlockState(cursor), y > surface, alpineRivers, broadMeanders)) {
                return false;
            }
        }
        return true;
    }

    static boolean canReplace(BlockState state, boolean aboveSurface, boolean alpineRivers, boolean broadMeanders) {
        if (aboveSurface) {
            return state.isAir();
        }
        // Protect existing waterlogged blocks and block entities even in a broad river corridor.
        if (!state.getFluidState().isEmpty() || state.hasBlockEntity() || state.is(Blocks.BEDROCK)) {
            return false;
        }
        boolean snow = alpineRivers && (state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK));
        // This pass runs before decoration and can bridge small cave voids in broad river corridors.
        return naturalSurface(state) || snow || broadMeanders && (state.isAir() || state.isSolid());
    }

    private static boolean naturalSurface(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.MUD);
    }

    private static EntityType<?> selectStock(RandomSource random, Ecosystem ecosystem) {
        var food = ecosystem.foodWeb();
        double roll = random.nextDouble();
        if (ecosystem.habitat() == Habitat.LAKE && roll < food.apexPredators() * 0.01) {
            return EntityTypes.AXOLOTL;
        }
        if (roll < food.smallPredators() * 0.025) {
            return EntityTypes.SALMON;
        }
        return roll < (food.grazers() + food.detritivores()) * 0.035 ? EntityTypes.TADPOLE : null;
    }

    private static boolean stock(WorldGenRegion world, BlockPos pos, EntityType<?> type) {
        var entity = type.create(world.getLevel(), EntitySpawnReason.CHUNK_GENERATION);
        if (entity == null) {
            return false;
        }
        entity.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        entity.addTag(FreshwaterPopulation.TAG);
        return world.addFreshEntity(entity);
    }

    static Ecosystem habitatAt(ServerLevel level, ChunkGenerator generator, int x, int z) {
        boolean alpineRivers = PlanetTerrainDensity.usesAlpineRivers(generator);
        boolean valleyRivers = PlanetTerrainDensity.usesLinkedRanges(generator);
        int surface = valleyRivers ? Mth.ceil(level.getChunkSource().randomState()
                .sampleBlockValueUncached(PlanetTerrainDensity.surfaceField(generator), x, 0, z)) - 1 : 0;
        var shape = profile(routesNearChunk(level, generator, new ChunkPos(x >> 4, z >> 4), alpineRivers, valleyRivers,
                PlanetTerrainDensity.usesTerrainSurvey(generator), PlanetTerrainDensity.usesScatteredRanges(generator)), x, z,
                surface, PlanetTerrainDensity.usesLocalRelief(generator), generator.getSeaLevel(), alpineRivers, valleyRivers);
        return shape == null ? null : shape.ecosystem();
    }

    static FreshwaterCurrent.Reach[] currents(ServerLevel level, ChunkGenerator generator, ChunkPos chunk) {
        boolean localRelief = PlanetTerrainDensity.usesLocalRelief(generator);
        boolean alpine = PlanetTerrainDensity.usesAlpineRivers(generator);
        boolean valley = PlanetTerrainDensity.usesLinkedRanges(generator);
        boolean survey = PlanetTerrainDensity.usesTerrainSurvey(generator);
        boolean broad = PlanetTerrainDensity.usesScatteredRanges(generator);
        boolean curved = PlanetTerrainDensity.usesCurvedTributaries(generator);
        var routes = routesNearChunk(level, generator, chunk, alpine, valley, survey, broad);
        var state = level.getChunkSource().randomState();
        var surfaceField = PlanetTerrainDensity.surfaceField(generator);
        int sea = generator.getSeaLevel();
        int incision = broad ? 27 : survey ? 14 : 8;
        var outgoing = new HashMap<Long, Route>();
        for (var route : routes) {
            if (route != null && route.to() != null && (alpine ? route.alpine() != null
                    : FreshwaterEcology.isChannel(route.ecosystem().habitat()))) {
                outgoing.put(ChunkPos.pack(route.from().blockX(), route.from().blockZ()), route);
            }
        }
        var currents = new FreshwaterCurrent.Reach[256];
        for (int z = chunk.getMinBlockZ(); z <= chunk.getMaxBlockZ(); z++) {
            for (int x = chunk.getMinBlockX(); x <= chunk.getMaxBlockX(); x++) {
                int surface = localRelief
                        ? Mth.ceil(state.sampleBlockValueUncached(surfaceField, x, 0, z)) - 1 : 0;
                var shape = profile(routes, x, z, surface, localRelief, sea, alpine, valley);
                if (shape == null || shape.currentRoute() == null) {
                    continue;
                }
                if (!localRelief) {
                    surface = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, state) - 1;
                }
                if (surface < sea - (curved ? 1 : 0)) {
                    continue;
                }
                double mountain=KunlunWorld.riverConstraint(level,x,z);
                int top = channelWater(surface, mountain>.3?8:incision, shape.channelGrade(), sea, curved);
                if(mountain>.35)top=Math.min(top,surface-2);
                var route = shape.currentRoute();
                var section = shape.currentSection();
                double dx = section != null ? section.downstreamX() : route.to().blockX() - route.from().blockX();
                double dz = section != null ? section.downstreamZ() : route.to().blockZ() - route.from().blockZ();
                double length = Math.hypot(dx, dz);
                if (length <= 0.01) {
                    continue;
                }
                var next = outgoing.get(ChunkPos.pack(route.to().blockX(), route.to().blockZ()));
                if (next != null && sameNode(route.from(), next.to())) {
                    continue; // Reciprocal links at a drainage tile edge have no downstream outlet.
                }
                double nextX = next == null ? 0 : next.to().blockX() - next.from().blockX();
                double nextZ = next == null ? 0 : next.to().blockZ() - next.from().blockZ();
                double along = section != null ? section.along() : Mth.clamp(
                        ((x - route.from().blockX()) * dx + (z - route.from().blockZ()) * dz) / (length * length), 0, 1);
                var direction = RiverCurrentGuide.follow(dx / length, dz / length, along, nextX, nextZ,
                        section == null ? 0 : section.towardCenterX(), section == null ? 0 : section.towardCenterZ());
                double speed = Mth.clamp(0.025 + 0.012 * Math.log1p(route.from().contributingLandCells()), 0.04, 0.12);
                currents[(z & 15) * 16 + (x & 15)] =
                        new FreshwaterCurrent.Reach(top - (mountain>.35?Math.min(3,shape.depth()):shape.depth()) + 1, top, direction.x, direction.z, speed);
            }
        }
        return currents;
    }

    private record Profile(Ecosystem ecosystem, int depth, int lakeSurface, int channelGrade,
                           Route currentRoute, AlpineChannel.Section currentSection) {
        Profile(Ecosystem ecosystem, int depth, int lakeSurface) {
            this(ecosystem, depth, lakeSurface, Integer.MAX_VALUE, null, null);
        }

        boolean lake() {
            return lakeSurface != Integer.MIN_VALUE;
        }
    }

    private record Route(Cell from, Cell to, AlpineChannel alpine, boolean lake, Ecosystem ecosystem) {}
}

