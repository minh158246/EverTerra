package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.coastal.ContinentalMarginGenerator;
import com.everterra.next.worldgen.geography.continental.ContinentalGenerator;
import com.everterra.next.worldgen.geography.ocean.OceanBasinGenerator;

/**
 * Generates broad continental elevation and relief.
 *
 * Geography remains the authority for land and ocean placement. This class
 * adds independent, deterministic landform systems on top of it.
 */
public final class ContinentalTerrainGenerator {

    private static final long REGIONAL_SALT       = 0x243F6A8885A308D3L;
    private static final long MOUNTAIN_MASK_SALT  = 0x13198A2E03707344L;
    private static final long MOUNTAIN_RIDGE_SALT = 0xA4093822299F31D0L;
    private static final long MOUNTAIN_FINE_SALT  = 0x082EFA98EC4E6C89L;
    private static final long MOUNTAIN_MASSIF_SALT = 0xBE5466CF34E90C6CL;
    private static final long MOUNTAIN_LOCAL_SALT  = 0x452821E638D01377L;
    private static final long MOUNTAIN_DETAIL_SALT = 0xBE5466CF34E90C6CL ^ 0x9E3779B97F4A7C15L;
    private static final long MOUNTAIN_FLANK_SALT = 0x6A09E667F3BCC909L;
    private static final long MOUNTAIN_FLANK_DETAIL_SALT = 0xBB67AE8584CAA73BL;
    private static final long HILL_SALT           = 0x3C6EF372FE94F82BL;
    private static final long PLATEAU_SALT        = 0xA54FF53A5F1D36F1L;
    private static final long PLATEAU_CORE_SALT   = 0x3F84D5B5B5470917L;
    private static final long BASIN_SALT          = 0x9216D5D98979FB1BL;
    private static final long BASIN_RIM_SALT      = 0xD1310BA698DFB5ACL;
    private static final long DETAIL_SALT         = 0xC0AC29B7C97C50DDL;

    private final ContinentalGenerator continentalGenerator;
    private final OceanBasinGenerator oceanBasinGenerator;
    private final ContinentalMarginGenerator continentalMarginGenerator;
    private final ContinentalTerrainConfig terrainConfig;

    private final long regionalSeed;
    private final long mountainMaskSeed;
    private final long mountainRidgeSeed;
    private final long mountainFineSeed;
    private final long mountainMassifSeed;
    private final long mountainLocalSeed;
    private final long mountainDetailSeed;
    private final long mountainFlankSeed;
    private final long mountainFlankDetailSeed;
    private final long hillSeed;
    private final long plateauSeed;
    private final long plateauCoreSeed;
    private final long basinSeed;
    private final long basinRimSeed;
    private final long detailSeed;

    private final double continentalScaleBlocks;

    /**
     * Compatibility constructor for callers that do not provide
     * an independent ocean seed.
     */
    public ContinentalTerrainGenerator(
            long seed,
            GeographyConfig geographyConfig,
            ContinentalGenerator continentalGenerator,
            ContinentalTerrainConfig terrainConfig
    ) {
        this(
                seed,
                seed,
                geographyConfig,
                continentalGenerator,
                terrainConfig
        );
    }

    public ContinentalTerrainGenerator(
            long seed,
            long oceanSeed,
            GeographyConfig geographyConfig,
            ContinentalGenerator continentalGenerator,
            ContinentalTerrainConfig terrainConfig
    ) {
        if (geographyConfig == null) {
            throw new IllegalArgumentException("GeographyConfig cannot be null");
        }
        if (continentalGenerator == null) {
            throw new IllegalArgumentException(
                    "ContinentalGenerator cannot be null"
            );
        }
        if (terrainConfig == null) {
            throw new IllegalArgumentException(
                    "ContinentalTerrainConfig cannot be null"
            );
        }

        this.continentalGenerator = continentalGenerator;
        this.oceanBasinGenerator = new OceanBasinGenerator(
                oceanSeed,
                geographyConfig
        );
        this.terrainConfig = terrainConfig;

        this.continentalMarginGenerator = new ContinentalMarginGenerator(
                geographyConfig,
                continentalGenerator
        );

        regionalSeed = mix64(seed ^ REGIONAL_SALT);
        mountainMaskSeed = mix64(seed ^ MOUNTAIN_MASK_SALT);
        mountainRidgeSeed = mix64(seed ^ MOUNTAIN_RIDGE_SALT);
        mountainFineSeed = mix64(seed ^ MOUNTAIN_FINE_SALT);
        mountainMassifSeed = mix64(seed ^ MOUNTAIN_MASSIF_SALT);
        mountainLocalSeed = mix64(seed ^ MOUNTAIN_LOCAL_SALT);
        mountainDetailSeed = mix64(seed ^ MOUNTAIN_DETAIL_SALT);
        mountainFlankSeed = mix64(seed ^ MOUNTAIN_FLANK_SALT);
        mountainFlankDetailSeed = mix64(seed ^ MOUNTAIN_FLANK_DETAIL_SALT);
        hillSeed = mix64(seed ^ HILL_SALT);
        plateauSeed = mix64(seed ^ PLATEAU_SALT);
        plateauCoreSeed = mix64(seed ^ PLATEAU_CORE_SALT);
        basinSeed = mix64(seed ^ BASIN_SALT);
        basinRimSeed = mix64(seed ^ BASIN_RIM_SALT);
        detailSeed = mix64(seed ^ DETAIL_SALT);

        continentalScaleBlocks = geographyConfig.continentSizeKm() * 1000.0;
    }

    public ContinentalTerrainSample sample(int blockX, int blockZ) {
        return sample(
                blockX,
                blockZ,
                continentalGenerator.sample(blockX, blockZ)
        );
    }

    public ContinentalTerrainSample sample(
            int blockX,
            int blockZ,
            double continentalness
    ) {
        if (!Double.isFinite(continentalness)
                || continentalness < -1.0
                || continentalness > 1.0) {
            throw new IllegalArgumentException(
                    "continentalness must be between -1.0 and 1.0"
            );
        }

        // Smoothly taper landforms at the coast so they do not create cliffs
        // or leak into the provisional ocean floor.
        double landFactor = smoothstep(0.0, 0.35, continentalness);
        double oceanFactor = smoothstep(0.0, 0.35, -continentalness);

        double x = blockX;
        double z = blockZ;
        double scale = continentalScaleBlocks;

        // Long-wavelength regional elevation foundation.
        double regionalNoise = noise(x, z, scale * 1.10, regionalSeed);
        double regionalUplift = regionalNoise
                * terrainConfig.regionalUpliftMeters()
                * landFactor;

        // Multiscale mountain orogeny:
        // continental belt -> mountain system -> massif -> ridge -> peak.
        // Wavelengths at a 6,000 km continental scale:
        // 5,400 / 1,200 / 450 / 132 / 40 km.
        double mountainDomain = smoothstep(
                0.08, 0.62,
                noise(x, z, scale * 0.90, mountainMaskSeed)
        );

        // A mountain system is a broad geological province, not a single ridge.
        double systemDomain = smoothstep(
                -0.20, 0.48,
                noise(x, z, scale * 0.20, mountainRidgeSeed)
        );

        // Domain warping bends the mountain structures into irregular,
        // connected systems instead of leaving parallel noise contours.
        double warpX = noise(
                x, z, scale * 0.20, mountainMaskSeed
        ) * scale * 0.018;

        double warpZ = noise(
                x, z, scale * 0.20, mountainLocalSeed
        ) * scale * 0.018;

        double warpedX = x + warpX;
        double warpedZ = z + warpZ;

        // Large massifs form the elevated bodies of the mountain system.
        double massifField = noise(
                warpedX, warpedZ, scale * 0.075, mountainFineSeed
        );

        double massifEnvelope = smoothstep(
                0.28, 0.78,
                1.0 - Math.abs(massifField)
        );

        // Major ridge network: approximately 132 km wavelength.
        double ridgeField = noise(
                warpedX, warpedZ, scale * 0.022, mountainMassifSeed
        );

        // Narrow ridge crests create stronger elevation contrasts.
        double ridgeCrest = Math.pow(
                clamp01(1.0 - Math.abs(ridgeField)), 2.2
        );

        double majorValley = smoothstep(
                0.38, 0.88, Math.abs(ridgeField)
        );

        // Local mountain peaks: approximately 40 km wavelength.
        double peakField = noise(
                warpedX, warpedZ, scale * 0.0067, mountainLocalSeed
        );

        double localPeaks = Math.pow(
                clamp01(1.0 - Math.abs(peakField)), 2.0
        );

        // Secondary ridges: approximately 24 km wavelength.
        // This layer gives mountain slopes more local structure.
        double secondaryRidgeField = noise(
                warpedX, warpedZ, scale * 0.004, mountainDetailSeed
        );

        double secondaryRidges = Math.pow(
                clamp01(1.0 - Math.abs(secondaryRidgeField)), 2.4
        );

        double secondaryValleys = smoothstep(
                0.42, 0.90, Math.abs(secondaryRidgeField)
        );

        // Massif body -> major ridges -> peaks -> secondary ridges.
        // Valley cuts prevent the entire mountain province from becoming
        // one uniformly elevated and excessively smooth surface.
        double mountainStructure = systemDomain * clamp01(
                0.12
                + massifEnvelope * 0.18
                + ridgeCrest * 0.34
                + localPeaks * 0.24
                + secondaryRidges * 0.22
                - majorValley * 0.20
                - secondaryValleys * 0.10
        );
        // Mountain flank morphology adds shorter ridges and incised valleys.
        // These wavelengths are approximately 7.8 km and 3.6 km.
        // The centered ridge profiles create both positive crests and
        // negative troughs instead of merely raising the entire mountain.
        double flankField = noise(
                warpedX, warpedZ, scale * 0.0013, mountainFlankSeed
        );

        double flankRidges = 1.0 - Math.abs(flankField);

        double flankDetailField = noise(
                warpedX, warpedZ, scale * 0.0006,
                mountainFlankDetailSeed
        );

        double flankDetailRidges = 1.0 - Math.abs(flankDetailField);

        double mountainFlankRelief = (
                (flankRidges - 0.42) * 1050.0
                + (flankDetailRidges - 0.42) * 320.0
        ) * mountainDomain * systemDomain * landFactor;

        // Broad footprint used by other landform systems for suppression.
        double mountainFactor = clamp01(
                mountainDomain * systemDomain
        );
        // Hills form a separate, broad transitional landform system.
        double hillDomain = smoothstep(
                -0.30, 0.48,
                noise(x, z, scale * 0.48, hillSeed)
        );
        double hillFactor = clamp01(
                hillDomain
                * (1.0 - mountainFactor * 0.82)
        );

        // Plateaus have a broad domain and a separate interior field.
        // The interior field makes the elevated center more coherent;
        // the smooth domain boundary provides the escarpment transition.
        double plateauDomain = smoothstep(
                0.02, 0.62,
                noise(x, z, scale * 0.72, plateauSeed)
        );
        double plateauInterior = smoothstep(
                -0.38, 0.48,
                noise(x, z, scale * 0.22, plateauCoreSeed)
        );
        double plateauFactor = clamp01(
                plateauDomain
                * (0.42 + 0.58 * plateauInterior)
                * (1.0 - mountainFactor * 0.72)
        );

        // Basins are broad depressions. A second field adds a raised rim
        // around portions of the depression rather than using only a
        // negative noise offset.
        double basinDomain = smoothstep(
                0.12, 0.68,
                noise(x, z, scale * 0.82, basinSeed)
        );
        double basinFactor = clamp01(
                basinDomain
                * (1.0 - plateauFactor * 0.78)
                * (1.0 - mountainFactor * 0.48)
        );

        double rimField = noise(
                x, z, scale * 0.30, basinRimSeed
        );
        double basinRimFactor = clamp01(
                basinFactor
                * smoothstep(-0.05, 0.65, rimField)
                * (1.0 - smoothstep(0.62, 0.95, basinDomain))
        );

        // Suppress competing landforms so each broad region has a clearer
        // dominant identity instead of stacking every positive mask.
        hillFactor *= 1.0 - plateauFactor * 0.72;
        hillFactor *= 1.0 - basinFactor * 0.55;

        double baseLand = landFactor * (
                terrainConfig.baseLandElevationMeters()
                * (0.15 + 0.85 * landFactor)
        );

        double mountainRelief = mountainDomain
                * mountainStructure
                * terrainConfig.mountainHeightMeters()
                * landFactor
                + mountainFlankRelief;

        double hillRelief = hillFactor
                * terrainConfig.hillHeightMeters()
                * landFactor;

        double plateauRelief = plateauFactor
                * terrainConfig.plateauHeightMeters()
                * landFactor;

        double basinRelief = basinFactor
                * terrainConfig.basinDepthMeters()
                * landFactor;

        double basinRimRelief = basinRimFactor
                * terrainConfig.basinDepthMeters()
                * 0.32
                * landFactor;

        // Plateaus receive less fine-scale variation to preserve their
        // relatively level interiors. A later terrain-detail layer can
        // add cliffs, gullies and erosion without changing this foundation.
        double detailNoise = noise(
                x, z, scale * 0.025, detailSeed
        );
        double detailSuppression = 1.0 - plateauFactor * 0.78;
        double surfaceDetail = detailNoise
                * terrainConfig.detailAmplitudeMeters()
                * detailSuppression
                * landFactor;

        double landElevation = baseLand
                + regionalUplift
                + mountainRelief
                + hillRelief
                + plateauRelief
                - basinRelief
                + basinRimRelief
                + surfaceDetail;

        // Protect shallow coastal land from being pulled below sea level
        // by regional subsidence and inland basin contributions.
        // The protection fades smoothly toward the continental interior.
        double coastalProtection = 1.0
                - smoothstep(0.12, 0.20, continentalness);

        landElevation += (
                Math.max(0.0, landElevation) - landElevation
        ) * coastalProtection;

        // Oceanic geography supplies basin depth and tectonic structure.
        // Continentalness remains the sole authority for land/ocean placement.
        OceanBasinGenerator.Sample oceanSample =
                oceanBasinGenerator.sample(blockX, blockZ);

        // Convert normalized basin depth into physical depth in meters.
        // The range allows both relatively shallow basins and deep ocean basins.
        double basinDepthScale =
                0.55 + oceanSample.depthFactor() * 0.90;

        // Abyssal plains are comparatively stable, so their depth
        // gradually approaches the reference ocean depth.
        double abyssalFlattening =
                oceanSample.abyssalPlainFactor() * 0.30;

        double oceanDepthScale = basinDepthScale
                + (1.0 - basinDepthScale) * abyssalFlattening;

        double oceanDepthMeters =
                terrainConfig.referenceOceanDepthMeters()
                * oceanDepthScale;

        // Continental margins reshape the shallow ocean floor into
        // shelf, slope and continental rise zones.
        // The existing ocean basin and tectonic depth remain the deep-ocean baseline.
        ContinentalMarginGenerator.Sample marginSample =
                continentalMarginGenerator.sample(
                        blockX,
                        blockZ,
                        continentalness,
                        oceanDepthMeters
                );

        double marginDepthMeters = marginSample.depthMeters();

        // Preserve a smooth transition at the exact coastline.
        double oceanElevation = -oceanFactor * marginDepthMeters;

        double elevation = continentalness >= 0.0
                ? landElevation
                : oceanElevation;

        // Relative relief is the modeled contribution of local landforms
        // above/below the broad regional baseline, excluding regional uplift.
        double relativeRelief = mountainRelief
                + hillRelief
                + plateauRelief
                - basinRelief
                + basinRimRelief
                + surfaceDetail;

        return new ContinentalTerrainSample(
                blockX,
                blockZ,
                continentalness,
                elevation,
                landFactor,
                regionalUplift,
                mountainFactor,
                plateauFactor,
                basinFactor,
                hillFactor,
                relativeRelief
        );
    }

    private static double noise(
            double x, double z, double scale, long seed
    ) {
        return gradientNoise(x / scale, z / scale, seed);
    }

    /**
     * Deterministic two-dimensional gradient noise with quintic interpolation.
     */
    private static double gradientNoise(double x, double z, long seed) {
        long x0 = (long) Math.floor(x);
        long z0 = (long) Math.floor(z);

        double dx = x - x0;
        double dz = z - z0;

        double n00 = gradientDot(x0, z0, dx, dz, seed);
        double n10 = gradientDot(x0 + 1, z0, dx - 1.0, dz, seed);
        double n01 = gradientDot(x0, z0 + 1, dx, dz - 1.0, seed);
        double n11 = gradientDot(
                x0 + 1, z0 + 1, dx - 1.0, dz - 1.0, seed
        );

        double u = fade(dx);
        double v = fade(dz);

        double nx0 = lerp(n00, n10, u);
        double nx1 = lerp(n01, n11, u);

        return clamp(nx0 + (nx1 - nx0) * v, -1.0, 1.0);
    }

    private static double gradientDot(
            long x, long z, double dx, double dz, long seed
    ) {
        long hash = mix64(
                seed
                ^ (x * 0x9E3779B97F4A7C15L)
                ^ (z * 0xC2B2AE3D27D4EB4FL)
        );

        int gradient = (int) (hash & 7L);
        double gx;
        double gz;

        switch (gradient) {
            case 0 -> { gx = 1.0; gz = 0.0; }
            case 1 -> { gx = -1.0; gz = 0.0; }
            case 2 -> { gx = 0.0; gz = 1.0; }
            case 3 -> { gx = 0.0; gz = -1.0; }
            case 4 -> { gx = 0.7071067811865476; gz = 0.7071067811865476; }
            case 5 -> { gx = -0.7071067811865476; gz = 0.7071067811865476; }
            case 6 -> { gx = 0.7071067811865476; gz = -0.7071067811865476; }
            default -> { gx = -0.7071067811865476; gz = -0.7071067811865476; }
        }

        return gx * dx + gz * dz;
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double smoothstep(
            double edge0, double edge1, double value
    ) {
        double t = clamp01((value - edge0) / (edge1 - edge0));
        return t * t * (3.0 - 2.0 * t);
    }

    private static double clamp01(double value) {
        return clamp(value, 0.0, 1.0);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static long mix64(long value) {
        value = (value ^ (value >>> 30))
                * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27))
                * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
