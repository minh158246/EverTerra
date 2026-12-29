package com.everterra.next.client;

import com.everterra.next.ModuleRuntime;
import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.everterra.next.worldgen.geography.GeographySeed;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class EverTerraNextClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("everterra_next");

    private static final int GRID_SIZE = 21;
    private static final int HALF_GRID = GRID_SIZE / 2;
    private static final int TILE_SIZE = 7;
    private static final int TILE_GAP = 1;
    private static final int MAP_SIZE = GRID_SIZE * (TILE_SIZE + TILE_GAP) - TILE_GAP;

    private static final int BLOCKS_PER_TILE = 60_000;
    private static final long OCEAN_SALT = 0x6A09E667F3BCC909L;
    private static final double PLATE_SCALE = 9_000_000.0 * 0.62;

    private static final int BACKGROUND = 0xFF101923;
    private static final int RIDGE_COLOR = 0xFF35C8FF;
    private static final int TRENCH_COLOR = 0xFFFF5968;
    private static final int TRANSFORM_COLOR = 0xFFFFC857;

    private static KeyMapping toggleKey;
    private static boolean visible;
    private static int[][] mapColors = new int[GRID_SIZE][GRID_SIZE];

    private static long cachedSeed = Long.MIN_VALUE;
    private static int cachedCenterX = Integer.MIN_VALUE;
    private static int cachedCenterZ = Integer.MIN_VALUE;
    private static int cachedModelScale;
    private static boolean mapReady;

    @Override
    public void onInitializeClient() {
        if (ModuleRuntime.mythology()) {
            OlympusBossRenderer.register();
            OlympianMiniBossQuality.register();
            OlympianMiniBossRenderer.register();
            ChaosOriginScore.register();
            RelicVisuals.register();
            KunlunRelicVisuals.register();
            OlympianRangedInput.register();
            OlympianChronoInput.register(); ApeironSpatialGateClient.register();
            OlympianWaterLiftClient.register();
            OlympianPalCastBridge.register();
            OlympianCastPoseClient.register();
            OlympianPoseidonRebornVisual.register();
            OlympianEarthquakeVisual.register();
            OlympianSpellVisuals.register();
            OlympianActive96Visual.register();
            Moonhunter98Visual.register();
            Artemis98Quality.register();
            Artemis98Client.register();
            Artemis98CrescentHuntVisual.setQuality(Artemis98Quality::get);
            Artemis98CrescentHuntVisual.register();
            Artemis98PhantomRenderer.register();
            Artemis98MoonfallVisual.bindQuality(Artemis98Quality::get);
            Artemis98MoonfallVisual.register();
            OlympianArmor98Status.register();
            OlympianArmor96Client.register();
            OlympianSeaControlClient.register();
            PenglaiAuraVisuals.register();
        }
        if (ModuleRuntime.ocean()) {
            AquaticCurrentClient.register();
            RiverSurfaceParticle.register();
            RiverCascadeAnimation.register();
            RiverRapidsAnimation.register();
            RiverSceneAnimation.register();
            WaterFlowAnimation.register();
            OceanWhirlpoolAnimation.register();
            WindWaveAnimation.register();
            OceanSwellAnimation.register();
            BoatWakeAnimation.register();
            RainRippleAnimation.register();
        }
        if (!ModuleRuntime.world()) return;
        toggleKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping(
                        "key.everterra_next.toggle_tectonic_map",
                        InputConstants.Type.KEYBOARD,
                        InputConstants.KEY_F8,
                        KeyMapping.Category.MISC
                )
        );

        HudElementRegistry.addLast(
                Identifier.fromNamespaceAndPath("everterra_next", "tectonic_map"),
                (graphics, deltaTracker) -> renderHud(graphics)
        );

        LOGGER.info("EverTerra tectonic map HUD initialized. Press F8 to toggle.");
    }

    private static void renderHud(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();

        while (toggleKey.consumeClick()) {
            visible = !visible;
        }

        if (!visible || minecraft.player == null || minecraft.level == null) {
            return;
        }

        ClientLevel clientLevel = minecraft.level;

        if (!clientLevel.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) {
            drawUnavailable(graphics, minecraft, "Overworld only");
            return;
        }

        if (minecraft.getSingleplayerServer() == null) {
            drawUnavailable(graphics, minecraft, "Singleplayer seed required");
            return;
        }

        ServerLevel serverLevel = minecraft.getSingleplayerServer().overworld();
        long worldSeed = serverLevel.getSeed();

        int playerX = minecraft.player.blockPosition().getX();
        int playerZ = minecraft.player.blockPosition().getZ();

        int modelScale = PlanetTerrainDensity.usesPlanetTerrain(serverLevel.getChunkSource().getGenerator())
                ? PlanetTerrainDensity.MODEL_BLOCKS_PER_WORLD_BLOCK : 1;
        int tileBlocks = modelScale == 1 ? BLOCKS_PER_TILE : 512;
        int centerX = Math.floorDiv(playerX, tileBlocks) * tileBlocks;
        int centerZ = Math.floorDiv(playerZ, tileBlocks) * tileBlocks;

        if (!mapReady || cachedSeed != worldSeed
                || cachedCenterX != centerX || cachedCenterZ != centerZ || cachedModelScale != modelScale) {
            rebuildMap(worldSeed, centerX, centerZ, tileBlocks, modelScale);
        }

        drawMap(graphics, minecraft, playerX, playerZ, tileBlocks);
    }

    private static void rebuildMap(long worldSeed, int centerX, int centerZ, int tileBlocks, int modelScale) {
        long oceanSeed = new GeographySeed(worldSeed).oceanSeed();
        TectonicPlateGenerator generator = new TectonicPlateGenerator(
                oceanSeed ^ OCEAN_SALT,
                PLATE_SCALE
        );

        for (int row = 0; row < GRID_SIZE; row++) {
            for (int col = 0; col < GRID_SIZE; col++) {
                int sampleX = centerX + (col - HALF_GRID) * tileBlocks + tileBlocks / 2;
                int sampleZ = centerZ + (row - HALF_GRID) * tileBlocks + tileBlocks / 2;
                if (modelScale != 1) {
                    sampleX = PlanetTerrainDensity.modelCoordinate(sampleX);
                    sampleZ = PlanetTerrainDensity.modelCoordinate(sampleZ);
                }

                TectonicPlateGenerator.Sample sample =
                        generator.sample(sampleX, sampleZ);

                mapColors[row][col] = classify(sample);
            }
        }

        cachedSeed = worldSeed;
        cachedCenterX = centerX;
        cachedCenterZ = centerZ;
        cachedModelScale = modelScale;
        mapReady = true;
    }

    private static int classify(TectonicPlateGenerator.Sample sample) {
        double boundary = sample.boundaryFactor();

        if (boundary < 0.08) {
            return BACKGROUND;
        }

        double ridge = sample.ridgeFactor();
        double trench = sample.trenchFactor();
        double transform = sample.transformFactor();

        int color;
        double strength;

        if (ridge >= trench && ridge >= transform) {
            color = RIDGE_COLOR;
            strength = ridge;
        } else if (trench >= ridge && trench >= transform) {
            color = TRENCH_COLOR;
            strength = trench;
        } else {
            color = TRANSFORM_COLOR;
            strength = transform;
        }

        if (strength < 0.035) {
            return BACKGROUND;
        }

        return blend(BACKGROUND, color, Math.min(1.0, strength * 1.8));
    }

    private static int blend(int from, int to, double amount) {
        int r = mix((from >> 16) & 255, (to >> 16) & 255, amount);
        int g = mix((from >> 8) & 255, (to >> 8) & 255, amount);
        int b = mix(from & 255, to & 255, amount);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int mix(int a, int b, double amount) {
        return (int) Math.round(a + (b - a) * amount);
    }

    private static void drawMap(
            GuiGraphicsExtractor graphics,
            Minecraft minecraft,
            int playerX,
            int playerZ,
            int tileBlocks
    ) {
        int x = 12;
        int y = 12;
        int panelWidth = MAP_SIZE + 20;
        int panelHeight = MAP_SIZE + 83;

        graphics.fill(x, y, x + panelWidth, y + panelHeight, 0xD9101722);
        graphics.outline(x, y, x + panelWidth, y + panelHeight, 0xFF526777);

        graphics.text(minecraft.font, "EVERTERRA | TECTONIC FIELD",
                x + 8, y + 7, 0xFFFFFFFF);

        int mapX = x + 10;
        int mapY = y + 23;

        for (int row = 0; row < GRID_SIZE; row++) {
            for (int col = 0; col < GRID_SIZE; col++) {
                int tileX = mapX + col * (TILE_SIZE + TILE_GAP);
                int tileY = mapY + row * (TILE_SIZE + TILE_GAP);

                graphics.fill(
                        tileX, tileY,
                        tileX + TILE_SIZE, tileY + TILE_SIZE,
                        mapColors[row][col]
                );
            }
        }

        int centerPixel = mapX + HALF_GRID * (TILE_SIZE + TILE_GAP);
        int centerY = mapY + HALF_GRID * (TILE_SIZE + TILE_GAP);

        graphics.fill(centerPixel + 2, centerY - 2,
                centerPixel + 5, centerY + 9, 0xFFFFFFFF);
        graphics.fill(centerPixel - 2, centerY + 2,
                centerPixel + 9, centerY + 5, 0xFFFFFFFF);

        int legendY = mapY + MAP_SIZE + 8;
        graphics.fill(x + 10, legendY, x + 17, legendY + 7, RIDGE_COLOR);
        graphics.text(minecraft.font, "RIDGE", x + 22, legendY, 0xFFBFEFFF);

        graphics.fill(x + 78, legendY, x + 85, legendY + 7, TRENCH_COLOR);
        graphics.text(minecraft.font, "TRENCH", x + 90, legendY, 0xFFFFC4C9);

        graphics.fill(x + 10, legendY + 14, x + 17, legendY + 21, TRANSFORM_COLOR);
        graphics.text(minecraft.font, "TRANSFORM", x + 22, legendY + 14, 0xFFFFE5A8);

        graphics.text(minecraft.font,
                "X " + playerX + "  Z " + playerZ,
                x + 10, legendY + 29, 0xFFFFFFFF);

        graphics.text(minecraft.font,
                "F8: Hide map | 1 tile = " + tileBlocks + " blocks",
                x + 10, legendY + 42, 0xFFB0BEC5);
    }

    private static void drawUnavailable(
            GuiGraphicsExtractor graphics,
            Minecraft minecraft,
            String message
    ) {
        int x = 12;
        int y = 12;
        graphics.fill(x, y, x + 220, y + 38, 0xD9101722);
        graphics.outline(x, y, x + 220, y + 38, 0xFF526777);
        graphics.text(minecraft.font, "EVERTERRA TECTONIC MAP",
                x + 8, y + 6, 0xFFFFFFFF);
        graphics.text(minecraft.font, message,
                x + 8, y + 20, 0xFFFFC857);
    }
}

