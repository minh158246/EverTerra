package com.everterra.next.client;

import com.everterra.next.EverTerraNext;
import com.everterra.next.worldgen.geography.water.WindWavePayload;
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
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class WindWaveAnimation {
    private static final Identifier SPRITE =
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "particle/wave_surface");
    private static final Map<BlockPos, WaveCrest> CRESTS = new HashMap<>();
    private static final Map<ChunkPos, Set<BlockPos>> COLUMNS = new HashMap<>();
    private static ClientLevel activeLevel;

    private WindWaveAnimation() {}

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            useLevel(client.level);
            CRESTS.values().removeIf(crest -> !crest.isAlive());
        });
        ClientPlayNetworking.registerGlobalReceiver(WindWavePayload.TYPE,
                (wave, context) -> add(context.client(), new WindWavePayload.Murky(wave, 0, 0), false));
        ClientPlayNetworking.registerGlobalReceiver(WindWavePayload.SurfaceLevel.TYPE,
                (surface, context) -> add(context.client(), new WindWavePayload.Murky(surface.wave(), surface.height(), 0), false));
        ClientPlayNetworking.registerGlobalReceiver(WindWavePayload.Murky.TYPE,
                (surface, context) -> add(context.client(), surface, false));
    }

    static void updateChunk(Minecraft client, ChunkPos chunk, List<WindWavePayload.Murky> waves) {
        useLevel(client.level);
        if(client.level != null) OceanSwellAnimation.update(client.level, chunk, waves);
        var columns = new HashSet<BlockPos>();
        for (var wave : waves) {
            var water = wave.wave().water();
            if ((water.getX() >> 4) == chunk.x() && (water.getZ() >> 4) == chunk.z() && add(client, wave, true)) {
                columns.add(water);
            }
        }
        removeChunk(chunk, columns);
        if (!columns.isEmpty()) COLUMNS.put(chunk, columns);
    }

    static void unload(ChunkPos chunk) {
        removeChunk(chunk, Set.of());
        OceanSwellAnimation.unload(chunk);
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

    private static void useLevel(ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        CRESTS.clear();
        COLUMNS.clear();
    }

    private static boolean add(Minecraft client, WindWavePayload.Murky data, boolean watched) {
        var level = client.level;
        var wave = data.wave();
        var water = wave.water();
        if (level == null || client.particleEngine == null || !level.isLoaded(water)
                || !Float.isFinite(wave.direction()) || !(wave.amplitude() >= 0.012f && wave.amplitude() <= 0.36f)
                || !(wave.wavelength() >= 1.8f && wave.wavelength() <= 10)
                || !(wave.speed() >= 0.07f && wave.speed() <= 0.35f)
                || !(data.height() >= -0.43f && data.height() <= 0.43f)
                || !(data.turbidity() >= 0 && data.turbidity() <= 1)) return false;

        useLevel(level);
        var crest = CRESTS.get(water);
        if (crest == null || !crest.isAlive()) {
            var sprite = client.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(SPRITE);
            if (!SPRITE.equals(sprite.contents().name())) return false;
            crest = new WaveCrest(level, data, sprite);
            CRESTS.put(water, crest);
            client.particleEngine.add(crest);
        }
        crest.refresh(data, watched);
        return true;
    }

    private static final class WaveCrest extends SingleQuadParticle {
        private final BlockPos water;
        private final double anchorX;
        private final double anchorZ;
        private final double variation;
        private final long created;
        private WindWavePayload.Murky target;
        private double dx;
        private double dz;
        private double speed;
        private double wavelength;
        private double phase;
        private float amplitude;
        private float surfaceShift;
        private float turbidity;
        private float opacity;
        private long expires;

        WaveCrest(ClientLevel level, WindWavePayload.Murky wave, TextureAtlasSprite sprite) {
            super(level, wave.wave().water().getX() + 0.5, wave.wave().water().getY() + 0.89,
                    wave.wave().water().getZ() + 0.5, sprite);
            water = wave.wave().water();
            anchorX = x + (WaterSurfaceVisual.random(water, 783) - 0.5) * 3.1;
            anchorZ = z + (WaterSurfaceVisual.random(water, 851) - 0.5) * 3.1;
            variation = WaterSurfaceVisual.random(water, 995);
            created = level.getGameTime();
            dx = Math.cos(wave.wave().direction());
            dz = Math.sin(wave.wave().direction());
            amplitude = wave.wave().amplitude();
            wavelength = wave.wave().wavelength();
            speed = wave.wave().speed();
            phase = Mth.frac(created * speed / wavelength + WaterSurfaceVisual.random(water, 935));
            setSize(21, 0.17f);
            hasPhysics = false;
        }

        void refresh(WindWavePayload.Murky data, boolean watched) {
            target = data;
            expires = watched ? Long.MAX_VALUE : level.getGameTime() + 135;
        }

        void release() {
            expires = Math.min(expires, level.getGameTime() + 12);
        }

        @Override
        public void tick() {
            long time = level.getGameTime();
            if (time >= expires || !level.isLoaded(water)) {
                remove();
                return;
            }
            var wave = target.wave();
            dx = Mth.lerp(0.07, dx, Math.cos(wave.direction()));
            dz = Mth.lerp(0.07, dz, Math.sin(wave.direction()));
            wavelength = Mth.lerp(0.08, wavelength, wave.wavelength());
            speed = Mth.lerp(0.09, speed, wave.speed());
            amplitude = Mth.lerp(0.10f, amplitude, wave.amplitude());
            turbidity = Mth.lerp(0.10f, turbidity, target.turbidity());
            surfaceShift = Mth.lerp(0.12f, surfaceShift, target.height());

            // A new wind reading changes propagation speed without resetting the crests.
            phase = Mth.frac(phase + speed / (wavelength * (1.00 + 0.16 * variation)));
            double amount = phase - 0.5;
            double x = anchorX + dx * amount * wavelength * 0.95;
            double z = anchorZ + dz * amount * wavelength * 0.95;
            double surface = WaterSurfaceVisual.surface(level, water, x, z);
            xo = this.x;
            yo = y;
            zo = this.z;
            if (!Double.isFinite(surface)) {
                opacity = 0;
                return;
            }

            double envelope = Math.sin(Math.PI * phase);
            envelope *= envelope;
            if ((this.x - x) * (this.x - x) + (this.z - z) * (this.z - z) > 3) {
                xo = x;
                zo = z;
            }
            setPos(x, surface + 0.020 + amplitude * envelope * 0.38 + Math.max(0, surfaceShift) * 0.43, z);
            float length = (float) (2.0 + wavelength * (0.37 + 0.31 * variation));
            double end = 0.66 * length;
            while (length > 0.75f && (!Double.isFinite(WaterSurfaceVisual.surface(level, water, x - dz * end, z + dx * end))
                    || !Double.isFinite(WaterSurfaceVisual.surface(level, water, x + dz * end, z - dx * end)))) {
                length *= 0.64f;
                end = 0.66 * length;
            }
            quadSize = length;
            float sediment = Math.min(1, turbidity * 1.4f);
            setColor(Mth.lerp(sediment, 0.84f, 0.94f), Mth.lerp(sediment, 0.94f, 0.74f), Mth.lerp(sediment, 1, 0.44f));
            double foam = wave.breaking() ? 0.062 : 0;
            opacity = (float) (Math.min(0.53, 0.022 + amplitude * 0.91 + foam + sediment * 0.25)
                    * envelope * Math.min(1, (time - created) / 14.0)
                    * Math.min(1, (expires - time) / 12.0) * (1 + Math.min(0, surfaceShift)));
        }

        @Override
        public void extract(QuadParticleRenderState state, Camera camera, float delta) {
            var density = Minecraft.getInstance().options.particles().get();
            if (opacity <= 0.006f || density == ParticleStatus.MINIMAL) return;
            float fade = WaterSurfaceVisual.fade(camera, x, y, z, 115);
            if (fade <= 0) return;
            setAlpha(opacity * fade * (density == ParticleStatus.DECREASED ? 0.70f : 1));
            super.extract(state, camera, delta);
        }

        @Override
        public FacingCameraMode getFacingCameraMode() {
            return (rotation, camera, delta) ->
                    rotation.rotationY((float) (-Math.atan2(dz, dx) + Math.PI / 2)).rotateX(-Mth.HALF_PI);
        }

        @Override
        protected Layer getLayer() { return Layer.TRANSLUCENT; }
    }
}