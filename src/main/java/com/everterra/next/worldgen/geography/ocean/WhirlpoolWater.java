package com.everterra.next.worldgen.geography.ocean;

import com.everterra.next.integration.MinecraftIntegration;
import com.everterra.next.worldgen.geography.water.WaterClockWorld;
import com.everterra.next.worldgen.geography.ocean.OceanWhirlpools.Whirlpool;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;

/** Water contact and local current share the same free surface on both sides of the network. */
public final class WhirlpoolWater {
    private WhirlpoolWater() {}

    @FunctionalInterface
    public interface ClientField {
        Whirlpool at(Level level, double x, double z);
    }

    private static ClientField client = (level, x, z) -> null;

    public static void clientField(ClientField field) {
        client = field;
    }

    private static Whirlpool at(Entity entity) {
        var level = entity.level();
        double dy = level.getSeaLevel() - entity.getY();
        if (dy < -2 || dy > OceanWhirlpools.MAX_COLUMN_DEPTH || !Level.OVERWORLD.equals(level.dimension())) return null;
        if (level instanceof ServerLevel server) {
            var front = OceanCurrentWorld.at(server, entity.getX(), entity.getZ());
            return front != null && MinecraftIntegration.scheduledSimulationEnabled(server) ? front : null;
        }
        return client.at(level, entity.getX(), entity.getZ());
    }

    public static float height(Entity entity, BlockPos pos, FluidState fluid, float original) {
        int sea = entity.level().getSeaLevel() - 1;
        if (pos.getY() > sea || pos.getY() < sea - (int) OceanWhirlpools.MAX_SURFACE_DROP - 2 || !fluid.is(FluidTags.WATER)) return original;
        var front = at(entity);
        if (front == null) return original;
        // Signed offset: a submerged block above the free surface must fail even the feet test.
        return (float) Math.min(original, sea + 8.0 / 9 - pos.getY() - front.drop(entity.getX(), entity.getZ()));
    }

    public static boolean inVortex(Entity entity) {
        return at(entity) != null;
    }

    /** Called by the side that owns movement. Never pulls a flying player or a passenger twice. */
    public static boolean entrain(Entity entity) {
        if (!entity.isLocalInstanceAuthoritative() || entity.isPassenger() || entity.isSpectator()
                || entity instanceof Player player && player.getAbilities().flying
                || !entity.level().tickRateManager().runsNormally()) return false;
        var front = at(entity);
        if (front == null) return false;
        double x = entity.getX(), z = entity.getZ();
        double below = entity.level().getSeaLevel() - 1.0 / 9 - front.drop(x, z) - entity.getY();
        if (below < -0.12 || !entity.level().getFluidState(BlockPos.containing(x, entity.getY(), z)).is(FluidTags.WATER)) return false;
        // A boat carried below the jet must recover buoyancy, not fall indefinitely
        // under vanilla submerged hull gravity after leaving the current field.
        if (below >= front.reach()) {
            if (!(entity instanceof AbstractBoat)) return false;
            var old = entity.getDeltaMovement();
            entity.setDeltaMovement(old.x * 0.82, old.y + (0.16 - old.y) * 0.85, old.z * 0.82);
            return true;
        }
        double energy = WaterClockWorld.sample(entity.level()).energy();
        var v = front.velocity(x, z, below, energy);
        var old = entity.getDeltaMovement();
        double coupling = entity instanceof Player ? 0.27 + 0.08 * front.strength() : 0.38 + 0.08 * front.strength();
        double drag = Math.min(1, (1 - Math.sqrt(front.distanceSquared(x, z)) / front.radius()) * 5)
                * Math.clamp((1 - below / front.reach()) * 4, 0, 1);
        // Water arrests incoming fall speed. Let buoyancy win outside the throat.
        double dy = 0;
        if (entity instanceof AbstractBoat || entity instanceof ItemEntity) {
            double draft = entity instanceof AbstractBoat ? 0.34 : 0.08;
            double buoyancy = Math.clamp((below - draft) * 0.12, 0, 0.052);
            if (entity instanceof AbstractBoat) {
                // Vanilla sharply increases hull drag under water. Keep it turning with the jet
                // and let it recover in the outflow instead of sinking out of the current.
                double immersed = Math.clamp((below - 0.55) / 0.55, 0, 1);
                coupling += (0.22 + 0.14 * energy) * immersed;
                buoyancy += 0.032 * immersed;
                buoyancy += 0.16 * Math.clamp((below / front.reach() - 0.65) / 0.30, 0, 1);
            }
            double target = v.y() + buoyancy;
            dy = (target - old.y) * 0.66 * drag;
        } else if (old.y < v.y() - 0.03 && !entity.isShiftKeyDown()) {
            dy = (v.y() - 0.03 - old.y) * 0.60 * drag;
        } else if (v.y() < 0 && old.y > v.y()) {
            dy = Math.max(v.y() - old.y, v.y() * 0.55);
        }
        // The velocity field is defined in polar space. A discrete entity step
        // with a rapidly turning tangential velocity otherwise drifts outwards.
        // Compensate the chord/response lag without scaling the modeled radial flow.
        double dx = x - (front.x() + 0.5), dz = z - (front.z() + 0.5);
        double r = Math.hypot(dx, dz);
        double targetX = v.x(), targetZ = v.z();
        if (r > 0.25) {
            double tangential = (dx * v.z() - dz * v.x()) / r;
            double correction = Math.min(0.14, tangential * tangential / (Math.max(1, r) * Math.max(0.25, coupling)));
            targetX -= dx / r * correction;
            targetZ -= dz / r * correction;
        }
        entity.setDeltaMovement(old.x + coupling * (targetX - drag * old.x), old.y + dy,
                old.z + coupling * (targetZ - drag * old.z));
        return true;
    }
}
