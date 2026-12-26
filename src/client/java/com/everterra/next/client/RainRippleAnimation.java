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
import net.minecraft.world.level.levelgen.Heightmap;

/** Small rings at rain impacts on exposed water. */
final class RainRippleAnimation {
    private static final Identifier SPRITE =
            Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "particle/rain_ripple");
    private static final int RANGE = 12;

    private RainRippleAnimation() {}

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            var level = client.level;
            var density = client.options.particles().get();
            if (level == null || client.player == null || client.particleEngine == null || client.isPaused()
                    || density == ParticleStatus.MINIMAL || level.getRainLevel(1) < 0.15f) return;

            var atlas = client.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
            var sprite = atlas.getSprite(SPRITE);
            if (!SPRITE.equals(sprite.contents().name())) return;

            var center = client.player.blockPosition();
            var random = level.getRandom();
            int emitted = 0;
            int limit = density == ParticleStatus.DECREASED ? 2 : 5;
            int attempts = Math.round(24 * level.getRainLevel(1));
            for (int i = 0; i < attempts && emitted < limit; i++) {
                int dx = random.nextInt(-RANGE, RANGE + 1);
                int dz = random.nextInt(-RANGE, RANGE + 1);
                if (dx * dx + dz * dz > RANGE * RANGE || !level.isLoaded(center.offset(dx, 0, dz))) continue;

                int x = center.getX() + dx, z = center.getZ() + dz;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
                if (Math.abs(y - center.getY()) > 18) continue;

                var water = new BlockPos(x, y, z);
                var fluid = level.getFluidState(water);
                if (!fluid.is(FluidTags.WATER) || !level.getBlockState(water.above()).isAir()
                        || !level.isRainingAt(water.above())) continue;

                double surface = y + fluid.getHeight(level, water);
                client.particleEngine.add(new RainRing(level, sprite, water,
                        x + random.nextDouble(), surface + 0.026, z + random.nextDouble()));
                emitted++;
            }
        });
    }

    private static final class RainRing extends SingleQuadParticle {
        private final BlockPos water;
        private final float maxRadius;
        private final float rotation;

        RainRing(ClientLevel level, TextureAtlasSprite sprite, BlockPos water, double x, double y, double z) {
            super(level, x, y, z, sprite);
            this.water = water;
            maxRadius = 0.28f + 0.27f * random.nextFloat();
            rotation = random.nextFloat() * Mth.TWO_PI;
            lifetime = 13 + random.nextInt(9);
            quadSize = 0.055f;
            setSize(1.1f, 0.08f);
            setColor(0.77f, 0.90f, 1.0f);
            setAlpha(0);
            hasPhysics = false;
        }

        @Override
        public void tick() {
            if (++age >= lifetime || !level.isLoaded(water) || !level.getFluidState(water).is(FluidTags.WATER)) {
                remove();
                return;
            }
            float progress = age / (float) lifetime;
            float spread = (float) Math.sqrt(progress);
            quadSize = Mth.lerp(spread, 0.055f, maxRadius);
            setAlpha(0.66f * Math.min(1, age / 3f) * Mth.square(1 - progress));
        }

        @Override
        public void extract(QuadParticleRenderState state, Camera camera, float delta) {
            if (camera.position().y >= y) super.extract(state, camera, delta);
        }

        @Override
        public FacingCameraMode getFacingCameraMode() {
            return (value, camera, delta) -> value.rotationY(rotation).rotateX(-Mth.HALF_PI);
        }

        @Override
        protected Layer getLayer() {
            return Layer.TRANSLUCENT;
        }
    }
}