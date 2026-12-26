package com.everterra.next.client;

import com.everterra.next.EverTerraNext;
import com.everterra.next.worldgen.geography.ocean.OceanWhirlpoolPayload;
import com.everterra.next.worldgen.geography.ocean.OceanWhirlpools;
import com.everterra.next.worldgen.geography.ocean.OceanWhirlpools.Whirlpool;
import com.everterra.next.worldgen.geography.ocean.WhirlpoolWater;
import com.everterra.next.worldgen.geography.water.WaterClock;
import com.everterra.next.worldgen.geography.water.WaterClockWorld;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/** One immutable snapshot for the chunk mesh workers, local physics and foam. */
public final class OceanWhirlpoolAnimation {
    private static final Identifier FOAM = Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "particle/boat_wake");
    private static final Identifier STREAK = Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "particle/ocean_motion");
    private static final Map<BlockPos, Long> refreshed = new HashMap<>();
    private static final Map<BlockPos, Whirlpool> fronts = new HashMap<>();
    private static final Map<BlockPos, Rebuild> pending = new HashMap<>();
    private record Rebuild(long tick, int radius, int depth) {}
    private static volatile Whirlpool[] visible = new Whirlpool[0];
    private static ClientLevel activeLevel;
    private static WaterClock received;
    private static WaterClock current;
    private static final Map<BlockPos, Long> lastFoam = new HashMap<>();
    private static volatile int surfaceY;

    private OceanWhirlpoolAnimation() {}

    static void register() {
        ClientPlayNetworking.registerGlobalReceiver(WaterClockWorld.Sync.TYPE, (packet, context) -> {
            useLevel(context.client().level);
            received = new WaterClock(packet.tick(), packet.energy(), packet.integral(), packet.forcing());
            current = null;
        });
        WaterClockWorld.setClient(level -> {
            long now = level.getGameTime();
            if (activeLevel != level || received == null) return WaterClock.calm(now);
            if (current == null || current.tick() != now) current = received.advance(now, received.forcing());
            return current;
        });
        WhirlpoolWater.clientField((level, x, z) -> level == activeLevel ? at(x, z, 0) : null);
        ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
            if (activeLevel != level) return;
            for (var center : fronts.keySet().toArray(BlockPos[]::new)) {
                if ((center.getX() >> 4) == chunk.getPos().x() && (center.getZ() >> 4) == chunk.getPos().z()) {
                    change(level, center, null);
                }
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            useLevel(client.level);
            if (activeLevel == null || client.isPaused()) return;
            long now = activeLevel.getGameTime();
            if (!pending.isEmpty()) {
                pending.entrySet().removeIf(entry -> {
                    if (now < entry.getValue().tick()) return false;
                    dirty(activeLevel, entry.getKey(), entry.getValue().radius(), entry.getValue().depth());
                    return true;
                });
            }
            if (fronts.isEmpty()) return;
            for (var center : fronts.keySet().toArray(BlockPos[]::new)) {
                if (now - refreshed.get(center) > 360 || !open(activeLevel, center)) {
                    change(activeLevel, center, null);
                } else {
                    foam(client, center, fronts.get(center), now);
                }
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(OceanWhirlpoolPayload.TYPE, (payload, context) -> {
            var level = context.client().level;
            var center = payload.center();
            if (level == null) return;
            useLevel(level);
            if (payload.radius() == 0) {
                change(level, center, null);
                return;
            }
            if (payload.radius() < OceanWhirlpools.MIN_RADIUS || payload.radius() > OceanWhirlpools.MAX_RADIUS
                    || Math.abs(payload.spin()) != 1 || !(payload.strength() >= 0.20f && payload.strength() <= 1f)
                    || payload.columnDepth() < 5 || payload.columnDepth() > OceanWhirlpools.MAX_COLUMN_DEPTH
                    || !(payload.surfaceCap() > 0.15f && payload.surfaceCap() <= OceanWhirlpools.MAX_SURFACE_DROP)
                    || center.getY() != surfaceY || !open(level, center)
                    || (!fronts.containsKey(center) && fronts.size() >= 12)) return;
            refreshed.put(center, level.getGameTime());
            change(level, center, new Whirlpool(center.getX(), center.getZ(), payload.radius(),
                    payload.spin(), payload.strength(), payload.columnDepth(), payload.surfaceCap()));
        });
    }

    private static void useLevel(ClientLevel level) {
        if (activeLevel == level) return;
        fronts.clear();
        lastFoam.clear();
        current = received = null;
        refreshed.clear();
        pending.clear();
        visible = new Whirlpool[0];
        activeLevel = level;
        surfaceY = level == null ? 0 : level.getSeaLevel() - 1;
    }

    private static void change(ClientLevel level, BlockPos center, Whirlpool next) {
        var old = fronts.get(center);
        if (java.util.Objects.equals(next, old)) return;
        if (next == null) {
            fronts.remove(center);
            lastFoam.remove(center);
            refreshed.remove(center);
        } else {
            fronts.put(center, next);
        }
        visible = fronts.values().toArray(Whirlpool[]::new);
        int r = Math.max(old == null ? 0 : old.radius(), next == null ? 0 : next.radius()) + 1;
        int d = (int)Math.ceil(Math.max(old == null ? 0 : old.depth(), next == null ? 0 : next.depth())) + 2;
        dirty(level, center, r, d);
        // A section queued before the first packet can finish after this invalidation.
        // Reconcile once after the teleport burst, never on ordinary packet refreshes.
        var previous = pending.get(center);
        pending.put(center, new Rebuild(level.getGameTime() + 24,
                previous == null ? r : Math.max(r, previous.radius()), previous == null ? d : Math.max(d, previous.depth())));
    }

    private static void dirty(ClientLevel level, BlockPos center, int r, int d) {
        int x = center.getX(), z = center.getZ(), y = center.getY() >> 4;
        level.setSectionRangeDirty((x - r) >> 4, (center.getY() - d) >> 4, (z - r) >> 4, (x + r) >> 4, y, (z + r) >> 4);
    }

    public static Whirlpool mesh(BlockPos pos) {
        if (pos.getY() > surfaceY || pos.getY() < surfaceY - OceanWhirlpools.MAX_SURFACE_DROP - 1) return null;
        var front = at(pos.getX() + 0.5, pos.getZ() + 0.5, 1);
        if (front == null || pos.getY() == surfaceY) return front;
        if (front.depth() <= 16 || Math.abs(pos.getY() - waterline(front, pos.getX()+0.5, pos.getZ()+0.5)) > 12) return null;
        for (int i=0;i<2;i++) for(int j=0;j<2;j++)
            if (patchAnchor(front, pos.getX()+i*0.5, pos.getZ()+j*0.5) == pos.getY()) return front;
        return null;
    }

    // A deep funnel is rendered in its actual vertical sections, rather than offsetting
    // surface-section vertices beyond Sodium's [-8,24) compact position range.
    public static int patchAnchor(Whirlpool front, double x, double z) {
        double y = (waterline(front,x,z)+waterline(front,x+0.5,z)+waterline(front,x,z+0.5)
                +waterline(front,x+0.5,z+0.5))*0.25;
        return (int)Math.floor(y);
    }

    public static int surfaceY() { return surfaceY; }

    public static Whirlpool at(double x, double z, int extra) {
        for (var front : visible) {
            int r = front.radius() + extra;
            if (front.distanceSquared(x, z) < r * r) return front;
        }
        return null;
    }

    public static double waterline(Whirlpool front, double x, double z) {
        return surfaceY + 8.0 / 9 - front.drop(x, z);
    }

    private static boolean open(ClientLevel level, BlockPos center) {
        return level.isLoaded(center) && level.getFluidState(center).is(FluidTags.WATER)
                && level.getBlockState(center.above()).isAir();
    }

    private static void foam(Minecraft client, BlockPos center, Whirlpool front, long now) {
        var density = client.options.particles().get();
        if (density == ParticleStatus.MINIMAL || client.player == null || client.particleEngine == null
                || front.distanceSquared(client.player.getX(), client.player.getZ()) > 128 * 128) return;
        var atlas = client.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
        var sprite = atlas.getSprite(FOAM);
        var streak = atlas.getSprite(STREAK);
        if (!FOAM.equals(sprite.contents().name()) || !STREAK.equals(streak.contents().name())) return;
        int arms = 3 + Math.floorMod(front.x(), 3);
        var clock = WaterClockWorld.sample(activeLevel);
        int count = density == ParticleStatus.DECREASED ? 2 : 1 + front.radius() / 6 + (int) (clock.energy() * 3);
        var previous = lastFoam.put(center, now);
        if (previous != null && previous == now) return;
        // On arrival show an established spiral at the world's current angle, including older foam.
        boolean entering = previous == null || now - previous > 60;
        int fresh = count;
        if (entering) count *= 18;
        var random = new java.util.SplittableRandom(center.asLong() ^ (now * 0x9e3779b97f4a7c15L));
        double phase = 2.0 * clock.spinTicks() * (0.045 + 0.055 * front.strength()) / front.radius();
        for (int i = 0; i < count; i++) {
            int age = i < fresh ? 0 : random.nextInt(12, 44);
            double t = (age == 0 ? 0.18 : 0.08) + 0.68 * random.nextDouble();
            double angle = front.spin() * (phase - 3.0 * Math.log1p(t * 4)
                    + (random.nextInt(arms) + random.nextGaussian() * 0.028) * Math.TAU / arms);
            double x = front.x() + 0.5 + t * front.radius() * Math.cos(angle);
            double z = front.z() + 0.5 + t * front.radius() * Math.sin(angle);
            client.particleEngine.add(new Foam(activeLevel, random.nextBoolean() ? sprite : streak, front, x, z, age));
        }
        // Seed a sparse submerged helix throughout the measured active column. Parcels
        // follow the same velocity field as entities, and stop on non-water blocks.
        if (density == ParticleStatus.ALL && now % 2 == 0 && front.reach() > 2) {
            int deepCount = 1 + (int) (front.strength() * 5);
            for (int i = 0; i < deepCount; i++) {
                double h = 0.06 + 0.87 * random.nextDouble();
                double t = (0.25 + 0.15 * random.nextDouble()) * (1 - 0.55 * h);
                // The same seed and phase as surface arms, with a depth-dependent
                // angle and taper; this draws an actual submerged corkscrew.
                double angle = front.spin() * (phase + 5.2 * h - 3.0 * Math.log1p(t * 4)
                        + (random.nextInt(arms) + random.nextGaussian() * 0.025) * Math.TAU / arms);
                double x = front.x() + 0.5 + t * front.radius() * Math.cos(angle);
                double z = front.z() + 0.5 + t * front.radius() * Math.sin(angle);
                double y = waterline(front, x, z) - h * front.reach();
                if (activeLevel.getFluidState(BlockPos.containing(x,y,z)).is(FluidTags.WATER))
                    client.particleEngine.add(new DeepStreak(activeLevel, streak, front, x, y, z));
            }
        }
    }

    private static final class DeepStreak extends SingleQuadParticle {
        private final Whirlpool front;
        private float heading, pitch;
        DeepStreak(ClientLevel level, TextureAtlasSprite sprite, Whirlpool front, double x, double y, double z) {
            super(level, x, y, z, sprite);
            this.front = front;
            lifetime = 36 + random.nextInt(34);
            quadSize = 0.55f + random.nextFloat() * 0.85f;
            hasPhysics = false;
            setColor(0.66f, 0.87f, 1);
            setAlpha(0);
        }
        @Override public void tick() {
            if (++age >= lifetime || !front.equals(at(x,z,0))) { remove(); return; }
            double below = waterline(front,x,z)-y;
            if (below <= 0 || below >= front.reach()) { remove(); return; }
            var v = front.velocity(x,z,below,WaterClockWorld.sample(level).energy());
            double nx=x+v.x(), ny=y+v.y(), nz=z+v.z();
            if (!level.getFluidState(BlockPos.containing(nx,ny,nz)).is(FluidTags.WATER)) { remove(); return; }
            xo=x; yo=y; zo=z; setPos(nx,ny,nz);
            heading=(float)Math.atan2(v.z(),v.x());
            pitch=(float)Math.atan2(v.y(),Math.hypot(v.x(),v.z()));
            setAlpha((float)(0.85 * front.strength()) * Math.min(1f,Math.min(age/9f,(lifetime-age)/12f)));
        }
        @Override public FacingCameraMode getFacingCameraMode() {
            return (rotation,camera,delta) -> rotation.rotationY(-heading).rotateZ(pitch).rotateX(-Mth.HALF_PI);
        }
        @Override protected Layer getLayer() { return Layer.TRANSLUCENT; }
    }

    /** Small parcels advected by the local field. Their slope follows the actual water mesh. */
    private static final class Foam extends SingleQuadParticle {
        private final Whirlpool front;
        private final float opacity;
        private float heading, pitch, bank;

        Foam(ClientLevel level, TextureAtlasSprite sprite, Whirlpool front, double x, double z, int initialAge) {
            super(level, x, waterline(front, x, z) + 0.05, z, sprite);
            this.front = front;
            lifetime = 52 + random.nextInt(54);
            quadSize = (0.44f + random.nextFloat() * 0.85f) * Math.min(1.5f, front.radius() / 14f);
            hasPhysics = false;
            opacity = (float) (0.50 + 0.50 * front.strength());
            setColor(0.82f, 0.96f, 1);
            age = initialAge;
            setAlpha(age == 0 ? 0 : opacity);
            if (age != 0) heading = (float) (Math.atan2(z - front.z() - 0.5, x - front.x() - 0.5)
                    + Mth.HALF_PI * front.spin());
        }

        @Override
        public void tick() {
            if (++age >= lifetime || at(x, z, 0) != front || front.distanceSquared(x, z) < 0.64) {
                remove();
                return;
            }
            xo = x;
            yo = y;
            zo = z;
            var v = front.velocity(x, z, 0, WaterClockWorld.sample(level).energy());
            double nx = x + v.x(), nz = z + v.z();
            setPos(nx, waterline(front, nx, nz) + 0.065, nz);
            heading = (float) Math.atan2(v.z(), v.x());
            double dx = Math.cos(heading) * 0.5, dz = Math.sin(heading) * 0.5;
            pitch = (float) Math.atan(front.drop(nx - dx, nz - dz) - front.drop(nx + dx, nz + dz));
            bank = (float) Math.atan(front.drop(nx + dz, nz - dx) - front.drop(nx - dz, nz + dx));
            setAlpha(opacity * Math.min(1f, Math.min(age / 12f, (lifetime - age) / 16f)));
        }

        @Override
        public FacingCameraMode getFacingCameraMode() {
            return (rotation, camera, delta) -> rotation.rotationY(-heading).rotateZ(pitch).rotateX(-Mth.HALF_PI - bank);
        }

        @Override
        protected Layer getLayer() {
            return Layer.TRANSLUCENT;
        }
    }
}
