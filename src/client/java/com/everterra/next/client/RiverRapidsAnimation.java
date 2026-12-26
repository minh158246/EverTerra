package com.everterra.next.client;

import com.everterra.next.EverTerraNext;
import com.everterra.next.worldgen.geography.hydrology.RiverRapidPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class RiverRapidsAnimation {
    private static final Identifier SPRITE =
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "particle/river_foam");
    private static final int LEGACY_LIFETIME = 155;
    private static final int LIMIT = 640;
    private static final Map<BlockPos, FoamCrest> CRESTS = new HashMap<>();
    private static final Map<ChunkPos, Set<BlockPos>> COLUMNS = new HashMap<>();
    private static ClientLevel activeLevel;

    private RiverRapidsAnimation() {}

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            useLevel(client.level);
            CRESTS.values().removeIf(crest -> !crest.isAlive());
        });
        ClientPlayNetworking.registerGlobalReceiver(RiverRapidPayload.TYPE,
                (rapid, context) -> add(context.client(), rapid, false));
    }

    static void updateChunk(Minecraft client, ChunkPos chunk, List<RiverRapidPayload> rapids) {
        useLevel(client.level);
        var waters = new HashSet<BlockPos>();
        for (var rapid : rapids) {
            var water = rapid.water();
            if ((water.getX() >> 4) == chunk.x() && (water.getZ() >> 4) == chunk.z() && add(client, rapid, true)) {
                waters.add(water);
            }
        }
        removeChunk(chunk, waters);
        if (!waters.isEmpty()) COLUMNS.put(chunk, waters);
    }

    static void unload(ChunkPos chunk) {
        removeChunk(chunk, Set.of());
    }

    private static void useLevel(ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        CRESTS.clear();
        COLUMNS.clear();
    }

    private static void removeChunk(ChunkPos chunk, Set<BlockPos> retained) {
        var old = COLUMNS.remove(chunk);
        if (old == null) return;
        for (var water : old) {
            if (!retained.contains(water)) {
                var crest = CRESTS.remove(water);
                if (crest != null) crest.release();
            }
        }
    }

    private static boolean add(Minecraft client, RiverRapidPayload rapid, boolean watched) {
        var level = client.level;
        var water = rapid.water();
        if (level == null || client.particleEngine == null || !Float.isFinite(rapid.heading())
                || !(rapid.strength() > 0 && rapid.strength() <= 1) || !open(level, water)) return false;

        useLevel(level);
        var foam = CRESTS.get(water);
        if (foam == null || !foam.isAlive()) {
            if (CRESTS.size() >= LIMIT) return false;
            var sprite = client.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(SPRITE);
            if (!SPRITE.equals(sprite.contents().name())) return false;
            foam = new FoamCrest(level, rapid, sprite);
            CRESTS.put(water, foam);
            client.particleEngine.add(foam);
        }
        foam.refresh(rapid.strength(), watched);
        return true;
    }

    private static boolean open(ClientLevel level, BlockPos water) {
        return level.isLoaded(water) && level.getFluidState(water).is(FluidTags.WATER)
                && level.getBlockState(water.above()).isAir();
    }

    private static final class FoamCrest extends SingleQuadParticle {
        private final BlockPos water;
        private final float heading;
        private final double phase;
        private final double directionX;
        private final double directionZ;
        private long expires;
        private float opacity;
        private float strength;
        private float target;
        private float scroll;

        FoamCrest(ClientLevel level, RiverRapidPayload rapid, TextureAtlasSprite sprite) {
            super(level, rapid.water().getX() + 0.5, rapid.water().getY() + 0.94,
                    rapid.water().getZ() + 0.5, sprite);
            water = rapid.water();
            heading = rapid.heading();
            phase = WaterSurfaceVisual.random(water, 167);
            directionX = Math.cos(heading);
            directionZ = Math.sin(heading);
            quadSize = 0.70f;
            setSize(2.2f, 0.25f);
            setColor(0.85f, 0.94f, 1);
            setAlpha(0);
            hasPhysics = false;
        }

        void refresh(float value, boolean watched) {
            expires = watched ? Long.MAX_VALUE : level.getGameTime() + LEGACY_LIFETIME;
            target = value;
        }

        void release() {
            expires = Math.min(expires, level.getGameTime() + 12);
        }

        @Override
        public void tick() {
            long time = level.getGameTime();
            long remaining = expires - time;
            if (remaining <= 0 || !open(level, water)) {
                remove();
                return;
            }
            strength = Mth.lerp(0.14f, strength, target);
            double period = 19 + 11 * phase - 5 * strength;
            scroll = (float) Mth.frac(time / period + phase);
            double distance = (scroll - 0.44) * (0.86 + 0.66 * strength);
            double nextX = water.getX() + 0.5 + directionX * distance;
            double nextZ = water.getZ() + 0.5 + directionZ * distance;
            double surface = WaterSurfaceVisual.surface(level, water, nextX, nextZ);
            if (!Double.isFinite(surface)) {
                opacity = 0;
                return;
            }
            // A crest disappears before the next tongue of water rolls over the sill.
            float envelope = Mth.square(Mth.sin(scroll * Mth.PI));
            boolean wrapped = Math.abs(x - nextX) + Math.abs(z - nextZ) > 0.6;
            xo = wrapped ? nextX : x;
            yo = wrapped ? surface : y;
            zo = wrapped ? nextZ : z;
            quadSize = 0.62f + 0.26f * strength + 0.12f * scroll;
            setPos(nextX, surface + 0.019 + strength * (0.035 + 0.075 * envelope), nextZ);
            opacity = (0.26f + 0.55f * strength) * envelope * Math.min(1, remaining / 14f);
        }

        @Override
        public void extract(QuadParticleRenderState state, Camera camera, float delta) {
            if (Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL) return;
            float fade = WaterSurfaceVisual.fade(camera, x, y, z, 79);
            if (fade <= 0) return;
            setAlpha(opacity * fade);
            super.extract(state, camera, delta);
        }

        @Override
        public FacingCameraMode getFacingCameraMode() {
            return (rotation, camera, delta) -> rotation.rotationY(-heading).rotateX(-Mth.HALF_PI);
        }

        @Override
        protected float getU0() { return sprite.getU(scroll * 0.05f); }

        @Override
        protected float getU1() { return sprite.getU(0.95f + scroll * 0.05f); }

        @Override
        protected Layer getLayer() { return Layer.TRANSLUCENT; }
    }
}