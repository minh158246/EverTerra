package com.everterra.next.client;

import com.everterra.next.EverTerraNext;
import com.everterra.next.worldgen.geography.hydrology.RiverCascade;
import com.everterra.next.worldgen.geography.hydrology.RiverCascadePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

import java.util.HashMap;
import java.util.Map;

final class RiverCascadeAnimation {
    private static final Identifier SPRITE =
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "particle/falling_river");
    private static final int FACES_LIMIT = 1024;
    private static final int REFRESH_LIFETIME = 100;
    private static final int STEP_REFRESH_LIFETIME = 180;
    private static final Map<Face, FallingWaterFace> faces = new HashMap<>();
    private static ClientLevel activeLevel;

    private RiverCascadeAnimation() {}

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (activeLevel != client.level) {
                faces.clear();
                activeLevel = client.level;
            } else {
                faces.values().removeIf(face -> !face.isAlive());
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(RiverCascadePayload.TYPE,
                (cascade, context) -> add(context.client(), cascade, false));
    }

    static void add(Minecraft client, RiverCascadePayload cascade, boolean watched) {
        var level = client.level;
        if (level == null || client.particleEngine == null || cascade.downstream().getAxis().isVertical()) return;
        if (activeLevel != level) {
            faces.clear();
            activeLevel = level;
        }
        var sprite = client.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(SPRITE);
        if (!SPRITE.equals(sprite.contents().name())) return;

        var sideways = cascade.downstream().getClockWise();
        for (int offset = -3; offset <= 3; offset++) {
            var edge = cascade.edge().relative(sideways, offset);
            var connected = RiverCascade.find(edge, pos -> loadedFluid(level, pos));
            if (connected == null) {
                if (RiverCascade.isWaterStep(edge, cascade.downstream(), pos -> loadedFluid(level, pos))) {
                    addFace(client.particleEngine, level, sprite, edge, cascade.downstream(), true, watched);
                }
                continue;
            }
            int bottom = connected.impact().getY();
            for (var pos = edge.below(); pos.getY() > bottom; pos = pos.below()) {
                addFace(client.particleEngine, level, sprite, pos, cascade.downstream(), false, watched);
                addFace(client.particleEngine, level, sprite, pos, sideways, false, watched);
                addFace(client.particleEngine, level, sprite, pos, sideways.getOpposite(), false, watched);
            }
        }
    }

    private static FluidState loadedFluid(ClientLevel level, BlockPos pos) {
        return level.isLoaded(pos) ? level.getFluidState(pos) : Fluids.EMPTY.defaultFluidState();
    }

    private static void addFace(ParticleEngine engine, ClientLevel level, TextureAtlasSprite sprite,
                                BlockPos pos, Direction outward, boolean step, boolean watched) {
        var key = new Face(pos, outward, step);
        if (!isExposed(level, key)) {
            return;
        }
        var face = faces.get(key);
        if (face != null && face.isAlive()) {
            face.refresh(watched);
        } else if (faces.size() < FACES_LIMIT) {
            var created = new FallingWaterFace(level, key, sprite);
            created.refresh(watched);
            faces.put(key, created);
            engine.add(created);
        }
    }

    private static boolean isExposed(ClientLevel level, Face face) {
        var outside = face.water().relative(face.outward());
        return level.isLoaded(face.water()) && level.isLoaded(outside)
                && (face.step()
                        ? RiverCascade.isWaterStep(face.water(), face.outward(), pos -> loadedFluid(level, pos))
                        : RiverCascade.isFalling(level.getFluidState(face.water())) && !level.getFluidState(outside).is(FluidTags.WATER))
                && level.getBlockState(outside).getCollisionShape(level, outside).isEmpty();
    }

    private record Face(BlockPos water, Direction outward, boolean step) {}

    private static final class FallingWaterFace extends SingleQuadParticle {
        private static final float SHEET_HEIGHT = 4f;
        private static final float SHEET_WIDTH = 5f;
        private static final float TICKS_PER_CYCLE = 44f;
        private final Face face;
        private final float orientation;
        private final float textureTop;
        private final float textureLeft;
        private long expires;
        private float opacity;
        private float phase;

        private FallingWaterFace(ClientLevel level, Face face, TextureAtlasSprite sprite) {
            super(level, face.water().getX() + 0.5 + face.outward().getStepX() * 0.501,
                    face.water().getY() + (face.step() ? 0.44 : 0.5),
                    face.water().getZ() + 0.5 + face.outward().getStepZ() * 0.501, sprite);
            this.face = face;
            orientation = (float) Math.atan2(face.outward().getStepX(), face.outward().getStepZ());
            quadSize = face.step() ? 0.44f : 0.5f;
            textureTop = (float) Mth.frac(-(y + quadSize) / SHEET_HEIGHT);
            double across = x * face.outward().getStepZ() - z * face.outward().getStepX();
            textureLeft = (float) Mth.frac((across - quadSize) / SHEET_WIDTH);
            setSize(1, 1);
            setColor(0.70f, 0.88f, 1);
            hasPhysics = false;
        }

        private void refresh(boolean watched) {
            int lifetime = watched ? 290 : face.step() ? STEP_REFRESH_LIFETIME : REFRESH_LIFETIME;
            expires = level.getGameTime() + lifetime;
        }

        @Override
        public void tick() {
            long remaining = expires - level.getGameTime();
            if (remaining <= 0 || !isExposed(level, face)) {
                remove();
                return;
            }
            opacity = 0.60f * Math.min(1f, remaining / 12f);
        }

        @Override
        public void extract(QuadParticleRenderState state, Camera camera, float delta) {
            if ((camera.position().x - x) * face.outward().getStepX()
                    + (camera.position().z - z) * face.outward().getStepZ() <= 0) {
                return;
            }
            if (Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL) return;
            float fade = WaterSurfaceVisual.distanceFade(camera, x, y, z, 88);
            if (fade <= 0) return;
            setAlpha(opacity * fade);
            // Both neighboring vertical faces sample the same point along their shared edge.
            phase = Mth.frac(textureTop - (Math.floorMod(level.getGameTime(), 440) + delta) / TICKS_PER_CYCLE);
            super.extract(state, camera, delta);
        }

        @Override
        public FacingCameraMode getFacingCameraMode() {
            return (rotation, camera, delta) -> rotation.rotationY(orientation);
        }

        @Override
        protected float getU0() {
            return sprite.getU(textureLeft * 0.5f);
        }

        @Override
        protected float getU1() {
            return sprite.getU((textureLeft + 2 * quadSize / SHEET_WIDTH) * 0.5f);
        }

        @Override
        protected float getV0() {
            return sprite.getV(phase * 0.5f);
        }

        @Override
        protected float getV1() {
            return sprite.getV((phase + 2 * quadSize / SHEET_HEIGHT) * 0.5f);
        }

        @Override
        protected Layer getLayer() {
            return Layer.TRANSLUCENT;
        }
    }
}
