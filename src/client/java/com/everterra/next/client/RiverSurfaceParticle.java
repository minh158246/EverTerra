package com.everterra.next.client;

import com.everterra.next.EverTerraNext;
import com.everterra.next.worldgen.geography.hydrology.RiverSurfacePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.data.AtlasIds;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;

final class RiverSurfaceParticle extends SingleQuadParticle {
    private static final Identifier SPRITE = Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "particle/river_ripple");
    private static final double SURFACE_OFFSET = 0.022;
    private static final int FADE_OUT_TICKS = 7;

    private final float startHeading;
    private final float totalTurn;
    private final float speed;
    private final float opacity;
    private float heading;
    private float previousHeading;
    private boolean atBank;

    private RiverSurfaceParticle(ClientLevel level, RiverSurfacePayload ripple, float turbidity, TextureAtlasSprite sprite) {
        super(level, ripple.position().x, ripple.position().y, ripple.position().z, sprite);
        startHeading = ripple.heading();
        totalTurn = ripple.turn();
        speed = ripple.speed();
        heading = previousHeading = startHeading;
        lifetime = 28 + random.nextInt(13);
        quadSize = 0.75f + 0.45f * random.nextFloat();
        opacity = 0.48f + 0.18f * random.nextFloat();
        setAlpha(0);
        setColor(Mth.lerp(turbidity, 0.77f, 0.68f), Mth.lerp(turbidity, 0.90f, 0.49f),
                Mth.lerp(turbidity, 0.98f, 0.27f));
        hasPhysics = false;
    }

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(RiverSurfacePayload.TYPE,
                (ripple, context) -> add(ripple, 0, context));
        ClientPlayNetworking.registerGlobalReceiver(RiverSurfacePayload.Tinted.TYPE,
                (tinted, context) -> add(tinted.ripple(), tinted.turbidity(), context));
    }

    private static void add(RiverSurfacePayload ripple, float turbidity, ClientPlayNetworking.Context context) {
        var client = context.client();
        var level = client.level;
        var engine = client.particleEngine;
        if (level == null || engine == null || !Float.isFinite(ripple.heading()) || !Float.isFinite(ripple.turn())
                || !(ripple.speed() > 0 && ripple.speed() <= 0.10f) || !(turbidity >= 0 && turbidity <= 1)
                || client.options.particles().get() == ParticleStatus.MINIMAL
                || (client.options.particles().get() == ParticleStatus.DECREASED && engine.getRandom().nextBoolean())) {
            return;
        }

        var sprite = client.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(SPRITE);
        if (SPRITE.equals(sprite.contents().name())) {
            engine.add(new RiverSurfaceParticle(level, ripple, turbidity, sprite));
        }
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        previousHeading = heading;
        if (++age >= lifetime) {
            remove();
            return;
        }
        if (!atBank) {
            float progress = age / (float) lifetime;
            heading = startHeading + totalTurn * progress * progress * (3 - 2 * progress);
            double nextX = x + Math.cos(heading) * speed;
            double nextZ = z + Math.sin(heading) * speed;
            double nextY = surfaceAt(nextX, nextZ);
            if (Double.isNaN(nextY) || Math.abs(nextY - y) > 0.32) {
                atBank = true;
                lifetime = Math.min(lifetime, age + FADE_OUT_TICKS);
            } else {
                setPos(nextX, nextY, nextZ);
            }
        }
        setAlpha(opacity * Math.min(1, Math.min(age / 6f, (lifetime - age) / (float) FADE_OUT_TICKS)));
    }

    private double surfaceAt(double x, double z) {
        var water = BlockPos.containing(x, y - SURFACE_OFFSET, z);
        if (!level.isLoaded(water)) {
            return Double.NaN;
        }
        if (level.getFluidState(water.above()).is(FluidTags.WATER)) {
            water = water.above();
        } else if (!level.getFluidState(water).is(FluidTags.WATER)) {
            water = water.below();
        }
        var fluid = level.getFluidState(water);
        return fluid.is(FluidTags.WATER) && level.getBlockState(water.above()).isAir()
                ? water.getY() + fluid.getHeight(level, water) + SURFACE_OFFSET : Double.NaN;
    }

    @Override
    public FacingCameraMode getFacingCameraMode() {
        return (rotation, camera, delta) -> {
            // The sprite's long axis follows the flow in the XZ plane.
            float angle = Mth.lerp(delta, previousHeading, heading);
            rotation.rotationY(-angle).rotateX(camera.position().y < y ? Mth.HALF_PI : -Mth.HALF_PI);
        };
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT;
    }
}
