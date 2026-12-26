package com.everterra.next.client;

import com.everterra.next.EverTerraNext;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Camera;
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
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** Water crests that spread out behind a moving rowboat and fade on the surface. */
final class BoatWakeAnimation {
    private static final Identifier SPRITE =
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "particle/boat_wake");
    private static final Map<AbstractBoat, Position> POSITIONS = new HashMap<>();
    private static ClientLevel activeLevel;

    private BoatWakeAnimation() {}

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            var level = client.level;
            if (activeLevel != level) {
                activeLevel = level;
                POSITIONS.clear();
            }
            if (level == null || client.player == null || client.particleEngine == null || client.isPaused()) return;

            var density = client.options.particles().get();
            if (density == ParticleStatus.MINIMAL) {
                POSITIONS.clear();
                return;
            }
            int interval = density == ParticleStatus.DECREASED ? 4 : 2;
            long time = level.getGameTime();
            if (time % interval != 0) return;
            POSITIONS.values().removeIf(position -> position.tick() < time - interval || position.tick() > time);
            var atlas = client.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
            var sprite = atlas.getSprite(SPRITE);
            if (!SPRITE.equals(sprite.contents().name())) return;

            int emitted = 0;
            var bounds = client.player.getBoundingBox().inflate(28, 9, 28);
            for (var boat : level.getEntitiesOfClass(AbstractBoat.class, bounds)) {
                Vec3 now = boat.position();
                var before = POSITIONS.put(boat, new Position(now, time));
                if (before == null || before.tick() != time - interval || boat.isUnderWater()
                        || !boat.getPaddleState(AbstractBoat.PADDLE_LEFT) && !boat.getPaddleState(AbstractBoat.PADDLE_RIGHT)
                        || Double.isNaN(waterSurface(level, now.x, now.y, now.z))) continue;

                var displacement = now.subtract(before.point());
                double distance = displacement.horizontalDistance();
                double speed = distance / interval;
                if (speed < 0.055 || speed > 0.85) continue;

                double dx = displacement.x / distance;
                double dz = displacement.z / distance;
                float strength = (float) Math.clamp((speed - 0.04) * 2.4, 0.10, 0.88);
                for (int side = -1; side <= 1; side += 2) {
                    double x = now.x - dx * 0.84 - side * dz * 0.31;
                    double z = now.z - dz * 0.84 + side * dx * 0.31;
                    double surface = waterSurface(level, x, now.y, z);
                    if (Double.isFinite(surface)) {
                        client.particleEngine.add(new WakeCrest(level, sprite, x, surface, z, dx, dz, side, strength));
                    }
                }
                if (++emitted >= 8) break;
            }
        });
    }

    private static double waterSurface(ClientLevel level, double x, double y, double z) {
        var front = OceanWhirlpoolAnimation.at(x, z, 0);
        if (front != null) return OceanWhirlpoolAnimation.waterline(front, x, z);
        var block = BlockPos.containing(x, y, z);
        if (!level.isLoaded(block)) return Double.NaN;
        if (!level.getFluidState(block).is(FluidTags.WATER)) block = block.below();
        var fluid = level.getFluidState(block);
        return fluid.is(FluidTags.WATER) && level.getBlockState(block.above()).isAir()
                ? block.getY() + fluid.getHeight(level, block) : Double.NaN;
    }

    private record Position(Vec3 point, long tick) {}

    private static final class WakeCrest extends SingleQuadParticle {
        private final float direction;
        private final float strength;
        private final double sideX;
        private final double sideZ;

        WakeCrest(ClientLevel level, TextureAtlasSprite sprite, double x, double surface, double z,
                  double dx, double dz, int side, float strength) {
            super(level, x, surface + 0.032, z, sprite);
            this.strength = strength;
            sideX = -dz * side;
            sideZ = dx * side;
            direction = (float) (Math.atan2(dz, dx) - side * 0.51);
            lifetime = 27 + Math.round(17 * strength);
            quadSize = 0.50f;
            setSize(1.2f, 0.12f);
            setColor(0.81f, 0.93f, 1);
            setAlpha(0);
            hasPhysics = false;
        }

        @Override
        public void tick() {
            if (++age >= lifetime) {
                remove();
                return;
            }
            xo = x;
            yo = y;
            zo = z;
            float progress = age / (float) lifetime;
            double spreading = (0.042 + 0.082 * strength) * (1 - 0.52 * progress);
            double nextX = x + sideX * spreading;
            double nextZ = z + sideZ * spreading;
            double surface = waterSurface(level, nextX, y, nextZ);
            if (!Double.isFinite(surface) || Math.abs(surface - y) > 0.49) {
                remove();
                return;
            }
            setPos(nextX, surface + 0.025 + 0.095 * strength * (1 - progress), nextZ);
            quadSize = 0.44f + progress * 0.35f + strength * 0.15f;
            setAlpha((0.32f + 0.58f * strength) * Math.min(1, age / 4f) * Mth.square(1 - progress));
        }

        @Override
        public void extract(QuadParticleRenderState state, Camera camera, float delta) {
            if (camera.position().y >= y) super.extract(state, camera, delta);
        }

        @Override
        public FacingCameraMode getFacingCameraMode() {
            return (rotation, camera, delta) -> rotation.rotationY(-direction).rotateX(-Mth.HALF_PI);
        }

        @Override
        protected Layer getLayer() {
            return Layer.TRANSLUCENT;
        }
    }
}
