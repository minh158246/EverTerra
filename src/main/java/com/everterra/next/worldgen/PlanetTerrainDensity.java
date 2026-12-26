package com.everterra.next.worldgen;

import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.terrain.ContinentalTerrainSample;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Interval;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

public enum PlanetTerrainDensity implements DensityFunction {
    HEIGHT("planet_surface", Interval.of(-40, 291), AXIS_X | AXIS_Z),
    CONTINENTALNESS("planet_continents", Interval.of(-1, 1), AXIS_X | AXIS_Z),
    DEPTH("planet_depth", Interval.of(-4, 4), ALL_AXES),
    RELIEF_HEIGHT("relief_surface", Interval.of(-48, 305), AXIS_X | AXIS_Z),
    RELIEF_CONTINENTALNESS("relief_continents", Interval.of(-1, 1), AXIS_X | AXIS_Z),
    RELIEF_DEPTH("relief_depth", Interval.of(-4, 4), ALL_AXES),
    MOUNTAIN_HEIGHT("mountain_surface", Interval.of(-48, 305), AXIS_X | AXIS_Z),
    MOUNTAIN_CONTINENTALNESS("mountain_continents", Interval.of(-1, 1), AXIS_X | AXIS_Z),
    MOUNTAIN_DEPTH("mountain_depth", Interval.of(-4, 4), ALL_AXES),
    ALPINE_HEIGHT("alpine_surface", Interval.of(-48, 305), AXIS_X | AXIS_Z),
    ALPINE_CONTINENTALNESS("alpine_continents", Interval.of(-1, 1), AXIS_X | AXIS_Z),
    ALPINE_DEPTH("alpine_depth", Interval.of(-4, 4), ALL_AXES),
    ALPINE_PEAKS_HEIGHT("alpine_peaks_surface", Interval.of(-48, 305), AXIS_X | AXIS_Z),
    ALPINE_PEAKS_CONTINENTALNESS("alpine_peaks_continents", Interval.of(-1, 1), AXIS_X | AXIS_Z),
    ALPINE_PEAKS_DEPTH("alpine_peaks_depth", Interval.of(-4, 4), ALL_AXES),
    LINKED_RANGES_HEIGHT("linked_ranges_surface", Interval.of(-48, 305), AXIS_X | AXIS_Z),
    LINKED_RANGES_CONTINENTALNESS("linked_ranges_continents", Interval.of(-1, 1), AXIS_X | AXIS_Z),
    LINKED_RANGES_DEPTH("linked_ranges_depth", Interval.of(-4, 4), ALL_AXES),
    SCATTERED_RANGES_HEIGHT("scattered_ranges_surface", Interval.of(-48, 305), AXIS_X | AXIS_Z),
    SCATTERED_RANGES_CONTINENTALNESS("scattered_ranges_continents", Interval.of(-1, 1), AXIS_X | AXIS_Z),
    SCATTERED_RANGES_DEPTH("scattered_ranges_depth", Interval.of(-4, 4), ALL_AXES),
    BASIN_HEIGHT("basin_surface", Interval.of(-48, 305), AXIS_X | AXIS_Z),
    BASIN_CONTINENTALNESS("basin_continents", Interval.of(-1, 1), AXIS_X | AXIS_Z),
    BASIN_DEPTH("basin_depth", Interval.of(-4, 4), ALL_AXES),
    KUNLUN_HEIGHT("kunlun_surface", Interval.of(-48, 305), AXIS_X | AXIS_Z),
    KUNLUN_CONTINENTALNESS("kunlun_continents", Interval.of(-1, 1), AXIS_X | AXIS_Z),
    KUNLUN_DEPTH("kunlun_depth", Interval.of(-4, 4), ALL_AXES),
    MYTHIC_HEIGHT("mythic_surface", Interval.of(-48, 305), AXIS_X | AXIS_Z),
    MYTHIC_CONTINENTALNESS("mythic_continents", Interval.of(-1, 1), AXIS_X | AXIS_Z),
    MYTHIC_DEPTH("mythic_depth", Interval.of(-4, 4), ALL_AXES),
    OLYMPUS_HEIGHT("olympus_surface", Interval.of(-48, 305), AXIS_X | AXIS_Z),
    OLYMPUS_CONTINENTALNESS("olympus_continents", Interval.of(-1, 1), AXIS_X | AXIS_Z),
    OLYMPUS_DEPTH("olympus_depth", Interval.of(-4, 4), ALL_AXES);

    public static final int SEA_LEVEL = 63;
    public static final int MODEL_BLOCKS_PER_WORLD_BLOCK = 128;
    public static final ResourceKey<NoiseGeneratorSettings> SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath("everterra_next", "planet"));
    public static final ResourceKey<NoiseGeneratorSettings> RELIEF_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath("everterra_next", "planet_relief"));
    public static final ResourceKey<NoiseGeneratorSettings> MOUNTAIN_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath("everterra_next", "planet_mountains"));
    public static final ResourceKey<NoiseGeneratorSettings> ALPINE_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath("everterra_next", "planet_alpine"));
    public static final ResourceKey<NoiseGeneratorSettings> ALPINE_PEAKS_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath("everterra_next", "planet_alpine_peaks"));
    public static final ResourceKey<NoiseGeneratorSettings> ALPINE_RIVERS_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath("everterra_next", "planet_alpine_rivers"));
    public static final ResourceKey<NoiseGeneratorSettings> LINKED_RANGES_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath("everterra_next", "planet_linked_ranges"));
    public static final ResourceKey<NoiseGeneratorSettings> TERRAIN_SURVEY_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath("everterra_next", "planet_terrain_survey"));
    public static final ResourceKey<NoiseGeneratorSettings> SCATTERED_RANGES_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath("everterra_next", "planet_scattered_ranges"));
    public static final ResourceKey<NoiseGeneratorSettings> SCATTERED_SURVEY_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath("everterra_next", "planet_scattered_survey"));
    public static final ResourceKey<NoiseGeneratorSettings> VALLEY_RIVERS_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath("everterra_next", "planet_valley_rivers"));
    public static final ResourceKey<NoiseGeneratorSettings> VALLEY_SURVEY_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath("everterra_next", "planet_valley_survey"));
    public static final ResourceKey<NoiseGeneratorSettings> BASIN_RIVERS_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath("everterra_next", "planet_basin_rivers"));
    public static final ResourceKey<NoiseGeneratorSettings> BASIN_SURVEY_SETTINGS = ResourceKey.create(Registries.NOISE_SETTINGS,
            Identifier.fromNamespaceAndPath("everterra_next", "planet_basin_survey"));
    public static final ResourceKey<NoiseGeneratorSettings> KUNLUN_RIVERS_SETTINGS=ResourceKey.create(Registries.NOISE_SETTINGS,Identifier.parse("everterra_next:planet_kunlun_rivers"));
    public static final ResourceKey<NoiseGeneratorSettings> KUNLUN_SURVEY_SETTINGS=ResourceKey.create(Registries.NOISE_SETTINGS,Identifier.parse("everterra_next:planet_kunlun_survey"));
    public static final ResourceKey<NoiseGeneratorSettings> MYTHIC_RIVERS_SETTINGS=ResourceKey.create(Registries.NOISE_SETTINGS,Identifier.parse("everterra_next:planet_mythic_rivers"));
    public static final ResourceKey<NoiseGeneratorSettings> MYTHIC_SURVEY_SETTINGS=ResourceKey.create(Registries.NOISE_SETTINGS,Identifier.parse("everterra_next:planet_mythic_survey"));
    public static final ResourceKey<NoiseGeneratorSettings> OLYMPUS_RIVERS_SETTINGS=ResourceKey.create(Registries.NOISE_SETTINGS,Identifier.parse("everterra_next:planet_olympus_rivers"));
    public static final ResourceKey<NoiseGeneratorSettings> OLYMPUS_SURVEY_SETTINGS=ResourceKey.create(Registries.NOISE_SETTINGS,Identifier.parse("everterra_next:planet_olympus_survey"));
    private static final int SPACING = 8;
    private static final int LINEAR_PROJECTION_LIMIT = 8_000_000;
    private final String id;
    private final Interval bounds;
    private final int axes;
    private final MapCodec<PlanetTerrainDensity> codec = MapCodec.unit(this);

    PlanetTerrainDensity(String id, Interval bounds, int axes) {
        this.id = id;
        this.bounds = bounds;
        this.axes = axes;
    }

    public static void register() {
        for (PlanetTerrainDensity field : values()) {
            Registry.register(BuiltInRegistries.DENSITY_FUNCTION_TYPE,
                    Identifier.fromNamespaceAndPath("everterra_next", field.id), field.codec);
        }
    }

    public static boolean usesPlanetTerrain(ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise && (noise.stable(SETTINGS) || usesLocalRelief(noise));
    }

    public static boolean usesLocalRelief(ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise
                && (noise.stable(RELIEF_SETTINGS) || noise.stable(MOUNTAIN_SETTINGS)
                || noise.stable(ALPINE_SETTINGS) || noise.stable(ALPINE_PEAKS_SETTINGS) || usesAlpineRivers(noise));
    }

    public static boolean usesAlpineRivers(ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise
                && (noise.stable(ALPINE_RIVERS_SETTINGS) || usesLinkedRanges(noise));
    }

    public static boolean usesLinkedRanges(ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise
                && (noise.stable(LINKED_RANGES_SETTINGS) || usesTerrainSurvey(noise) || usesScatteredRanges(noise));
    }

    public static boolean usesTerrainSurvey(ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise
                && (noise.stable(TERRAIN_SURVEY_SETTINGS) || noise.stable(SCATTERED_SURVEY_SETTINGS)
                || noise.stable(VALLEY_SURVEY_SETTINGS) || noise.stable(BASIN_SURVEY_SETTINGS) || noise.stable(KUNLUN_SURVEY_SETTINGS) || noise.stable(MYTHIC_SURVEY_SETTINGS) || noise.stable(OLYMPUS_SURVEY_SETTINGS));
    }

    public static boolean usesScatteredRanges(ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise
                && (noise.stable(SCATTERED_RANGES_SETTINGS) || noise.stable(SCATTERED_SURVEY_SETTINGS) || usesCurvedTributaries(noise));
    }

    public static boolean usesCurvedTributaries(ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise
                && (noise.stable(VALLEY_RIVERS_SETTINGS) || noise.stable(VALLEY_SURVEY_SETTINGS) || usesBasins(noise));
    }

    public static boolean usesBasins(ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise
                && (noise.stable(BASIN_RIVERS_SETTINGS) || noise.stable(BASIN_SURVEY_SETTINGS) || usesKunlun(generator));
    }

    public static boolean usesKunlun(ChunkGenerator generator){return generator instanceof NoiseBasedChunkGenerator noise && (noise.stable(KUNLUN_RIVERS_SETTINGS)||noise.stable(KUNLUN_SURVEY_SETTINGS)||usesMythic(generator));}
    public static boolean usesOlympus(ChunkGenerator generator){return generator instanceof NoiseBasedChunkGenerator noise&&(noise.stable(OLYMPUS_RIVERS_SETTINGS)||noise.stable(OLYMPUS_SURVEY_SETTINGS));}
    public static boolean usesMythic(ChunkGenerator generator){return generator instanceof NoiseBasedChunkGenerator noise&&(noise.stable(MYTHIC_RIVERS_SETTINGS)||noise.stable(MYTHIC_SURVEY_SETTINGS)||usesOlympus(generator));}
    public static PlanetTerrainDensity surfaceField(ChunkGenerator generator) {
        if (usesOlympus(generator)) return OLYMPUS_HEIGHT;
        if (usesMythic(generator)) return MYTHIC_HEIGHT;
        if (usesKunlun(generator)) return KUNLUN_HEIGHT;
        if (usesBasins(generator)) return BASIN_HEIGHT;
        if (usesScatteredRanges(generator)) return SCATTERED_RANGES_HEIGHT;
        if (usesLinkedRanges(generator)) return LINKED_RANGES_HEIGHT;
        if (usesAlpineRivers(generator)) return ALPINE_PEAKS_HEIGHT;
        if (generator instanceof NoiseBasedChunkGenerator noise && noise.stable(ALPINE_PEAKS_SETTINGS)) return ALPINE_PEAKS_HEIGHT;
        if (generator instanceof NoiseBasedChunkGenerator noise && noise.stable(ALPINE_SETTINGS)) return ALPINE_HEIGHT;
        if (generator instanceof NoiseBasedChunkGenerator noise && noise.stable(MOUNTAIN_SETTINGS)) return MOUNTAIN_HEIGHT;
        return usesLocalRelief(generator) ? RELIEF_HEIGHT : HEIGHT;
    }

    public static int modelCoordinate(int worldCoordinate) {
        long distance = Math.abs((long) worldCoordinate);
        if (distance <= LINEAR_PROJECTION_LIMIT) return worldCoordinate * MODEL_BLOCKS_PER_WORLD_BLOCK;
        // Keep the normal scale near the origin and taper it before the model's integer edge.
        int base = LINEAR_PROJECTION_LIMIT * MODEL_BLOCKS_PER_WORLD_BLOCK;
        double remaining = 2_100_000_000.0 - base;
        double excess = (distance - LINEAR_PROJECTION_LIMIT) * MODEL_BLOCKS_PER_WORLD_BLOCK;
        int projected = base + (int) Math.round(remaining * Math.tanh(excess / remaining));
        return worldCoordinate < 0 ? -projected : projected;
    }

    public ChunkPos landOrigin(RandomState state, ChunkPos original) {
        if (aboveWater(state, original)) return original;
        // Continents span tens of thousands of blocks, beyond the normal spawn search.
        for (int ring = 1; ring <= 16; ring++) {
            ChunkPos closest = null;
            int distance = Integer.MAX_VALUE;
            for (int z = -ring; z <= ring; z++) {
                for (int x = -ring; x <= ring; x++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != ring) continue;
                    int squared = x * x + z * z;
                    if (squared >= distance) continue;
                    ChunkPos candidate = new ChunkPos(original.x() + x * 256, original.z() + z * 256);
                    if (aboveWater(state, candidate)) {
                        closest = candidate;
                        distance = squared;
                    }
                }
            }
            if (closest != null) return closest;
        }
        return original;
    }

    private boolean aboveWater(RandomState state, ChunkPos chunk) {
        for (int z : new int[]{-32, 0, 32}) {
            for (int x : new int[]{-32, 0, 32}) {
                if (state.sampleBlockValueUncached(this, chunk.getMiddleBlockX() + x, 0, chunk.getMiddleBlockZ() + z)
                        < SEA_LEVEL + 6) return false;
            }
        }
        return true;
    }

    @Override
    public DensitySampler compileSampler(CompileContext context) {
        Terrain terrain = ((SeededContext) context).everterraTerrain();
        return new DensitySampler() {
            @Override
            public void sampleVolume(SamplerContext context, DensityBuffer buffer, DensityVolume volume) {
                for (int z = 0; z < volume.sizeZ(); z++) {
                    for (int x = 0; x < volume.sizeX(); x++) {
                        float column = terrain.column(PlanetTerrainDensity.this, volume.blockX(x), volume.blockZ(z));
                        int start = volume.indexUnchecked(x, 0, z);
                        for (int y = 0; y < volume.sizeY(); y++) {
                            buffer.set(start + y, density(column, volume.blockY(y)));
                        }
                    }
                }
            }

            @Override
            public float sampleValue(SamplerContext context, int x, int y, int z) {
                return terrain.sample(PlanetTerrainDensity.this, x, y, z);
            }
        };
    }

    private float density(float column, int y) {
        return this == DEPTH || this == RELIEF_DEPTH || this == MOUNTAIN_DEPTH || this == ALPINE_DEPTH
                || this == ALPINE_PEAKS_DEPTH || this == LINKED_RANGES_DEPTH || this == SCATTERED_RANGES_DEPTH || this == BASIN_DEPTH || this == KUNLUN_DEPTH || this == MYTHIC_DEPTH || this == OLYMPUS_DEPTH
                ? Mth.clamp((column - y) / 32f, -4f, 4f) : column;
    }

    @Override public DensityFunction rewriteChildren(DfRewriteRule rule) { return this; }
    @Override public Interval range() { return bounds; }
    @Override public int domainAxes() { return axes; }
    @Override public MapCodec<PlanetTerrainDensity> codec() { return codec; }

    public interface SeededContext {
        Terrain everterraTerrain();
    }

    /** A world owns one model. Worker threads cache lattice samples without sharing mutable arrays. */
    public static final class Terrain {
        private final GeographyEngine geography;
        private final PlanetLocalRelief relief;
        private final PlanetOceanFloor seafloor;
        private final KunlunRegion kunlun; private final PenglaiRegion penglai; private final MythicFrontier frontier; private final OlympusRegion olympus;
        private final ThreadLocal<Lattice> lattice = ThreadLocal.withInitial(Lattice::new);

        public Terrain(long seed) {
            geography = new GeographyEngine(seed);
            relief = new PlanetLocalRelief(seed);
            seafloor = new PlanetOceanFloor(seed);
            kunlun = new KunlunRegion(seed); penglai=new PenglaiRegion(seed); frontier=new MythicFrontier(seed); olympus=OlympusRegion.model(seed);
        }

        public float sample(PlanetTerrainDensity field, int x, int y, int z) {
            return field.density(column(field, x, z), y);
        }

        private float column(PlanetTerrainDensity field, int x, int z) {
            int gridX = Math.floorDiv(x, SPACING);
            int gridZ = Math.floorDiv(z, SPACING);
            float dx = Math.floorMod(x, SPACING) / (float) SPACING;
            float dz = Math.floorMod(z, SPACING) / (float) SPACING;
            Lattice grid = lattice.get();
            Column nw = grid.get(gridX, gridZ, geography);
            Column ne = grid.get(gridX + 1, gridZ, geography);
            Column sw = grid.get(gridX, gridZ + 1, geography);
            Column se = grid.get(gridX + 1, gridZ + 1, geography);
            boolean rounded = field == MOUNTAIN_HEIGHT || field == MOUNTAIN_DEPTH || field == MOUNTAIN_CONTINENTALNESS;
            boolean olympusField=field==OLYMPUS_HEIGHT||field==OLYMPUS_DEPTH||field==OLYMPUS_CONTINENTALNESS;
            boolean mythicField=olympusField||field==MYTHIC_HEIGHT||field==MYTHIC_DEPTH||field==MYTHIC_CONTINENTALNESS;
            boolean kunlunField=mythicField||field==KUNLUN_HEIGHT||field==KUNLUN_DEPTH||field==KUNLUN_CONTINENTALNESS;
            boolean basin = kunlunField || field == BASIN_HEIGHT || field == BASIN_DEPTH || field == BASIN_CONTINENTALNESS;
            boolean scattered = basin || field == SCATTERED_RANGES_HEIGHT || field == SCATTERED_RANGES_DEPTH
                    || field == SCATTERED_RANGES_CONTINENTALNESS;
            boolean linked = field == LINKED_RANGES_HEIGHT || field == LINKED_RANGES_DEPTH || field == LINKED_RANGES_CONTINENTALNESS;
            boolean peaks = field == ALPINE_PEAKS_HEIGHT || field == ALPINE_PEAKS_DEPTH || field == ALPINE_PEAKS_CONTINENTALNESS;
            boolean alpine = peaks || field == ALPINE_HEIGHT || field == ALPINE_DEPTH || field == ALPINE_CONTINENTALNESS;
            if (scattered || linked || alpine || rounded || field == RELIEF_HEIGHT || field == RELIEF_DEPTH || field == RELIEF_CONTINENTALNESS) {
                float base = interpolate(dx, dz, nw.height(), ne.height(), sw.height(), se.height()) - SEA_LEVEL;
                float mountain = interpolate(dx, dz, nw.mountain(), ne.mountain(), sw.mountain(), se.mountain());
                double localRelief = relief.heightAboveSea(base, mountain, x, z, rounded, alpine, peaks, linked, scattered);
                if (basin) {
                    float continents = interpolate(dx, dz, nw.continentalness(), ne.continentalness(),
                            sw.continentalness(), se.continentalness());
                    localRelief = seafloor.heightAboveSea(localRelief, base, continents, x, z);
                    if(kunlunField && base>12) localRelief=kunlun.sample(x,z).elevation(SEA_LEVEL+localRelief,base)-SEA_LEVEL;
                    if(mythicField&&base<-8) localRelief=penglai.sample(x,z).elevation(SEA_LEVEL+localRelief,base)-SEA_LEVEL;
                    if(mythicField){
                        var f=frontier.sample(x,z);
                        if(f.weight()>0){
                            double k=base>12?kunlun.sample(x,z).weight():0;
                            double p=base<-8?penglai.sample(x,z).weight():0;
                            localRelief=f.elevation(SEA_LEVEL+localRelief,base,k,p)-SEA_LEVEL;
                        }
                    }
                    if(olympusField&&base>18){
                        var o=olympus.sample(x,z);
                        if(o.weight()>0){
                            double a=o.blend(base,kunlun.sample(x,z).weight(),frontier.sample(x,z).weight());
                            if(a>0)localRelief=Mth.lerp(a,SEA_LEVEL+localRelief,o.height())-SEA_LEVEL;
                        }
                    }
                    if (field == BASIN_CONTINENTALNESS || field==KUNLUN_CONTINENTALNESS || field==MYTHIC_CONTINENTALNESS || field==OLYMPUS_CONTINENTALNESS) {
                        return PlanetOceanFloor.climate((float) (SEA_LEVEL + localRelief), continents);
                    }
                }
                double adjusted = SEA_LEVEL + localRelief;
                float height = (float) (adjusted > 240 ? 240 + 65 * Math.tanh((adjusted - 240) / 65)
                        : Math.max(-48, adjusted));
                if (field == RELIEF_CONTINENTALNESS || field == MOUNTAIN_CONTINENTALNESS
                        || field == ALPINE_CONTINENTALNESS || field == ALPINE_PEAKS_CONTINENTALNESS
                        || field == LINKED_RANGES_CONTINENTALNESS || field == SCATTERED_RANGES_CONTINENTALNESS) {
                    float continents = interpolate(dx, dz, nw.continentalness(), ne.continentalness(),
                            sw.continentalness(), se.continentalness());
                    float local = Mth.clamp((height - SEA_LEVEL) / 78f - .15f, -1, 1);
                    return Mth.lerp(Mth.clamp(1 - Math.abs(height - SEA_LEVEL) / 24f, 0, 1), continents, local);
                }
                return height;
            }
            return interpolate(dx, dz, value(field, nw), value(field, ne), value(field, sw), value(field, se));
        }

        private static float interpolate(float dx, float dz, float nw, float ne, float sw, float se) {
            return Mth.lerp(dz, Mth.lerp(dx, nw, ne), Mth.lerp(dx, sw, se));
        }

        private static float value(PlanetTerrainDensity field, Column column) {
            return field == CONTINENTALNESS ? column.continentalness() : column.height();
        }
    }

    private static final class Lattice {
        private final Column[] points = new Column[256];

        Column get(int x, int z, GeographyEngine geography) {
            int slot = (x & 15) + (z & 15) * 16;
            Column column = points[slot];
            if (column == null || column.x() != x || column.z() != z) {
                ContinentalTerrainSample sample = geography.sampleTerrain(modelCoordinate(x * SPACING), modelCoordinate(z * SPACING));
                double meters = sample.elevationMeters();
                float height = SEA_LEVEL + (float) Mth.clamp(meters / (meters < 0 ? 30 : 16), -103, 228);
                // Vanilla biome climate expects the coast near -0.15.
                float continents = (float) Mth.clamp(sample.continentalness() * 1.3 - 0.15, -1, 1);
                column = new Column(x, z, height, continents, (float) sample.mountainFactor());
                points[slot] = column;
            }
            return column;
        }
    }

    private record Column(int x, int z, float height, float continentalness, float mountain) {}
}
