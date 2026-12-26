package com.everterra.next.client;

import com.everterra.next.EverTerraNext;
import com.everterra.next.worldgen.geography.ocean.OceanSurfacePayload;
import com.everterra.next.worldgen.geography.water.WaterSurfacePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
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
import java.util.Map;
import java.util.Set;

/** Shows the movement of the water at fixed world positions for every watched chunk. */
final class WaterFlowAnimation {
    private static final Identifier MARINE_SPRITE =
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "particle/ocean_motion");
    private static final Identifier RIVER_SPRITE =
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "particle/river_flow");
    private static final Map<BlockPos, FlowTrace> TRACES = new HashMap<>();
    private static final Map<ChunkPos, Set<BlockPos>> COLUMNS = new HashMap<>();
    private static ClientLevel activeLevel;

    private WaterFlowAnimation() {}

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> useLevel(client.level));
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
            if (level != activeLevel) return;
            removeChunk(chunk.getPos(), Set.of());
            WindWaveAnimation.unload(chunk.getPos());
        });
        ClientPlayNetworking.registerGlobalReceiver(WaterSurfacePayload.TYPE, (surface, context) -> {
            var client = context.client();
            if (client.level == null || client.particleEngine == null) return;
            useLevel(client.level);

            var columns = new HashSet<BlockPos>();
            for (var current : surface.currents()) {
                var water = current.water();
                if ((water.getX() >> 4) == surface.chunk().x() && (water.getZ() >> 4) == surface.chunk().z()
                        && add(client, current)) columns.add(water);
            }
            removeChunk(surface.chunk(), columns);
            if (!columns.isEmpty()) COLUMNS.put(surface.chunk(), columns);
            com.everterra.next.worldgen.geography.water.MarineWorld.synchronize(client.level,surface.marineSalt());
            WindWaveAnimation.updateChunk(client, surface.chunk(), surface.waves());
        });
        ClientPlayNetworking.registerGlobalReceiver(OceanSurfacePayload.TYPE, (sample, context) -> {
            var client = context.client();
            useLevel(client.level);
            if (add(client, new WaterSurfacePayload.Current(sample.water(), sample.vx(), sample.vz(), sample.thermal(), true))) {
                var chunk = new ChunkPos(sample.water().getX() >> 4, sample.water().getZ() >> 4);
                COLUMNS.computeIfAbsent(chunk, unused -> new HashSet<>()).add(sample.water());
            }
        });
    }

    private static void useLevel(ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        TRACES.clear();
        COLUMNS.clear();
    }

    private static void removeChunk(ChunkPos chunk, Set<BlockPos> retained) {
        var old = COLUMNS.remove(chunk);
        if (old == null) return;
        for (var water : old) {
            if (!retained.contains(water)) {
                var trace = TRACES.remove(water);
                if (trace != null) trace.release();
            }
        }
    }

    private static boolean add(Minecraft client, WaterSurfacePayload.Current sample) {
        var level = client.level;
        var water = sample.water();
        double speed = Math.hypot(sample.vx(), sample.vz());
        if (level == null || client.particleEngine == null || !(speed > 0 && speed <= 0.181)
                || !Float.isFinite(sample.hue()) || !level.isLoaded(water)) return false;

        var existing = TRACES.get(water);
        if (existing != null && existing.isAlive() && existing.ocean == sample.ocean()) {
            existing.target = sample;
            return true;
        }
        if (existing != null) existing.release();
        var id = sample.ocean() ? MARINE_SPRITE : RIVER_SPRITE;
        var sprite = client.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(id);
        if (!id.equals(sprite.contents().name())) return false;

        var trace = new FlowTrace(level, sample, sprite);
        TRACES.put(water, trace);
        client.particleEngine.add(trace);
        return true;
    }

    private static final class FlowTrace extends SingleQuadParticle {
        private final BlockPos water;
        private final BlockPos.MutableBlockPos neighbor;
        private final boolean ocean;
        private final double anchorX;
        private final double anchorZ;
        private final double phaseOffset;
        private final float variation;
        private final long created;
        private WaterSurfacePayload.Current target;
        private double vx;
        private double vz;
        private float heading;
        private float previousHeading;
        private double turn;
        private float opacity;
        private int releaseTicks = -1;

        FlowTrace(ClientLevel level, WaterSurfacePayload.Current sample, TextureAtlasSprite sprite) {
            super(level, sample.water().getX() + 0.5, sample.water().getY() + 0.89,
                    sample.water().getZ() + 0.5, sprite);
            target = sample;
            water = sample.water();
            neighbor = water.mutable();
            ocean = sample.ocean();
            double jitter = ocean ? 4.6 : 1.35;
            anchorX = x + (WaterSurfaceVisual.random(water, 317) - 0.5) * jitter;
            anchorZ = z + (WaterSurfaceVisual.random(water, 619) - 0.5) * jitter;
            phaseOffset = WaterSurfaceVisual.random(water, 971);
            variation = (float) WaterSurfaceVisual.random(water, 1093);
            created = level.getGameTime();
            vx = sample.vx();
            vz = sample.vz();
            heading = previousHeading = (float) Math.atan2(vz, vx);
            float diameter = ocean ? 25 : 7;
            setSize(diameter, 0.18f);
            hasPhysics = false;
        }

        void release() {
            if (releaseTicks < 0) releaseTicks = 10;
        }

        @Override
        public void tick() {
            if (releaseTicks == 0 || !level.isLoaded(water)) {
                remove();
                return;
            }
            float release = releaseTicks < 0 ? 1 : releaseTicks-- / 10f;
            long tick = level.getGameTime();
            double cycle = ocean ? 90 + 50 * variation : 45 + 21 * variation;
            double phase = Mth.frac(tick / cycle + phaseOffset);
            float envelope = (float) Math.sin(Math.PI * phase);
            envelope *= envelope;

            vx = Mth.lerp(0.11, vx, target.vx());
            vz = Mth.lerp(0.11, vz, target.vz());
            double speed = Math.hypot(vx, vz);
            double dx = vx / Math.max(speed, 0.0001);
            double dz = vz / Math.max(speed, 0.0001);
            double travel = (phase - 0.5) * Math.min(ocean ? 12 : 5.5, speed * cycle);
            double base = Math.atan2(vz, vx);
            double nearby = flowHeading(anchorX + dx * travel, anchorZ + dz * travel, base);
            turn = Mth.lerp(0.20, turn, Math.clamp(Math.IEEEremainder(nearby - base, Math.TAU), -1.15, 1.15));
            previousHeading = heading;
            heading = (float) (base + turn);
            double x = anchorX + Math.cos(base + turn * 0.5) * travel;
            double z = anchorZ + Math.sin(base + turn * 0.5) * travel;
            dx = Math.cos(heading);
            dz = Math.sin(heading);
            double surface = WaterSurfaceVisual.surface(level, water, x, z);
            xo = this.x;
            yo = y;
            zo = this.z;
            if (!Double.isFinite(surface)) {
                opacity = 0;
                return;
            }

            float length = ocean ? 5.9f + 2.4f * variation : 1.5f + 0.9f * variation;
            double end = length * 0.69;
            while (length > 0.7f && (!Double.isFinite(WaterSurfaceVisual.surface(level, water, x + dx * end, z + dz * end))
                    || !Double.isFinite(WaterSurfaceVisual.surface(level, water, x - dx * end, z - dz * end)))) {
                length *= 0.66f;
                end = length * 0.69;
            }
            quadSize = length;
            if ((this.x - x) * (this.x - x) + (this.z - z) * (this.z - z) > 4) {
                xo = x;
                zo = z;
            }
            setPos(x, surface + 0.012, z);
            if (ocean) {
                float warmth = Math.clamp(target.hue() * 2, -1, 1);
                setColor(0.77f + warmth * 0.08f, 0.88f, 0.96f - Math.max(0, warmth) * 0.09f);
            } else {
                float sediment = Math.clamp(target.hue(), 0, 1);
                setColor(Mth.lerp(sediment, 0.79f, 0.80f), Mth.lerp(sediment, 0.92f, 0.65f),
                        Mth.lerp(sediment, 1, 0.38f));
            }
            float strength = (float) Math.clamp(speed * 10, 0.12, 1);
            opacity = release * Math.clamp((tick - created) / 14f, 0, 1) * envelope
                    * (ocean ? 0.135f + 0.16f * strength : 0.26f + 0.32f * strength);
        }

        private double flowHeading(double x, double z, double fallback) {
            int spacing = ocean ? 8 : 2;
            int offset = ocean ? 4 : 0;
            double gx = (x - offset - 0.5) / spacing;
            double gz = (z - offset - 0.5) / spacing;
            int minX = (int) Math.floor(gx);
            int minZ = (int) Math.floor(gz);
            double fx = gx - minX;
            double fz = gz - minZ;
            double summedX = 0;
            double summedZ = 0;
            for (int j = 0; j <= 1; j++) for (int i = 0; i <= 1; i++) {
                var next = TRACES.get(neighbor.set((minX + i) * spacing + offset, water.getY(),
                        (minZ + j) * spacing + offset));
                if (next == null || next.ocean != ocean) continue;
                double weight = (i == 0 ? 1 - fx : fx) * (j == 0 ? 1 - fz : fz);
                summedX += next.target.vx() * weight;
                summedZ += next.target.vz() * weight;
            }
            return Math.hypot(summedX, summedZ) > 0.003 ? Math.atan2(summedZ, summedX) : fallback;
        }

        @Override
        public void extract(QuadParticleRenderState state, Camera camera, float delta) {
            var density = Minecraft.getInstance().options.particles().get();
            if (opacity <= 0.008f || density == ParticleStatus.MINIMAL) return;
            float fade = WaterSurfaceVisual.fade(camera, x, y, z, ocean ? 142 : 92);
            if (fade <= 0) return;
            setAlpha(opacity * fade * (density == ParticleStatus.DECREASED ? 0.72f : 1));
            super.extract(state, camera, delta);
        }

        @Override
        public FacingCameraMode getFacingCameraMode() {
            return (rotation, camera, delta) -> {
                float angle = previousHeading + delta * (float) Math.IEEEremainder(heading - previousHeading, Math.TAU);
                rotation.rotationY(-angle).rotateX(-Mth.HALF_PI);
            };
        }

        @Override
        protected Layer getLayer() { return Layer.TRANSLUCENT; }
    }
}