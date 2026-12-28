package com.everterra.next.worldgen.geography.hydrology;

import com.everterra.next.EverTerraNext;
import com.everterra.next.ecology.coastal.CoastalWorld;
import com.everterra.next.integration.MinecraftIntegration;
import com.everterra.next.worlddata.WorldData;
import com.everterra.next.worldgen.geography.ocean.OceanCurrentWorld;
import com.everterra.next.worldgen.geography.ocean.WhirlpoolWater;
import com.everterra.next.worldgen.geography.water.LakeSeicheWorld;
import com.everterra.next.worldgen.geography.water.SurfCurrentWorld;
import com.everterra.next.worldgen.geography.water.WaterSurfacePayload;
import com.everterra.next.worldgen.geography.water.WindWaveWorld;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;

/** Applies the downstream direction of generated freshwater channels to floating entities. */
public final class FreshwaterCurrent {
    public static final int SURFACE_TICK_INTERVAL = 6;
    private static final int SURFACE_RANGE = 16;
    private static final int SURFACE_ATTEMPTS = 14;
    private static final int SURFACE_EFFECTS = 3;
    private static final int SURFACE_RISE_ALLOWANCE = 4;
    private static final int STEP_SCAN_RADIUS = 8;
    private static final int STEP_SCAN_WIDTH = STEP_SCAN_RADIUS * 2 + 1;
    private static final int STEP_SCAN_BATCH = 24;
    private static final double[] SWIM_BANK_TURNS = {0.70, -0.70, 1.22, -1.22, Math.PI / 2, -Math.PI / 2};
    private static final Map<ServerLevel, LevelCurrents> LEVELS = new WeakHashMap<>();
    private static ClientSwimmer clientSwimmer;

    private FreshwaterCurrent() {}

    public static void setClientSwimmer(Player player, BlockPos water) {
        clientSwimmer = player == null ? null : new ClientSwimmer(player, water);
    }

    public static void replaceHorizontalWaterPush(Entity entity, Vec3 before) {
        if (entity instanceof ItemEntity item && entity.level() instanceof ServerLevel) {
            var flow = sample(item, item.blockPosition());
            if (flow != null) {
                double lateral = (before.z * flow.dx() - before.x * flow.dz()) * 0.12;
                item.setDeltaMovement(before.x + lateral * flow.dz(), item.getDeltaMovement().y,
                        before.z - lateral * flow.dx());
                push(item, flow.dx(), flow.dz(), flow.speed(), 0.014);
            }
        } else if (entity.level().isClientSide() && clientSwimmer != null
                && clientSwimmer.player() == entity && !clientSwimmer.player().isPassenger()
                && !clientSwimmer.player().isSpectator() && !clientSwimmer.player().getAbilities().flying
                && entity.blockPosition().distSqr(clientSwimmer.water()) <= 4
                && entity.level().getFluidState(entity.blockPosition()).is(FluidTags.WATER)) {
            entity.setDeltaMovement(before.x, entity.getDeltaMovement().y, before.z);
        }
    }

    public static void moveBoat(AbstractBoat boat, ServerLevel level) {
        BlockPos pos = boat.blockPosition();
        if (!level.isLoaded(pos)) {
            return;
        }
        if (!level.getFluidState(pos).is(FluidTags.WATER)) {
            pos = pos.below();
        }
        var current = sample(boat, pos);
        if (current == null) {
            return;
        }
        if (boat.getControllingPassenger() instanceof ServerPlayer player) {
            if (ServerPlayNetworking.canSend(player, AquaticCurrentPayload.TYPE)) {
                ServerPlayNetworking.send(player, new AquaticCurrentPayload(boat.getId(), pos,
                        (float) current.dx(), (float) current.dz(), (float) current.speed()));
            }
        } else {
            pushBoat(boat, current.dx(), current.dz(), current.speed());
        }
    }

    public static void moveSwimmers(ServerLevel level, long tick) {
        for (var player : level.players()) {
            if (!player.isInWater() || player.isSpectator() || player.isPassenger()
                    || player.getAbilities().flying || !isSampleTick(player, level) || WhirlpoolWater.inVortex(player)
                    || !ServerPlayNetworking.canSend(player, AquaticCurrentPayload.TYPE)) {
                continue;
            }
            var pos = player.blockPosition();
            var current = sample(player, pos);
            if (current != null) {
                ServerPlayNetworking.send(player, new AquaticCurrentPayload(player.getId(), pos,
                        (float) current.dx(), (float) current.dz(), (float) current.speed()));
            }
        }
    }

    public static void pushSwimmer(Player player, double dx, double dz, double speed) {
        double probe = 0.55;
        if (canDrift(player, dx * probe, 0, dz * probe)) {
            push(player, dx, dz, speed, 0.013);
            return;
        }

        // A submerged step can block the swimmer at their feet while leaving water above.
        double step = 1.02;
        if (canDrift(player, 0, step, 0) && canDrift(player, dx * probe, step, dz * probe)) {
            var velocity = player.getDeltaMovement();
            player.setDeltaMovement(velocity.x, Math.max(velocity.y, 0.10), velocity.z);
            return;
        }

        for (double angle : SWIM_BANK_TURNS) {
            double sideX = dx * Math.cos(angle) - dz * Math.sin(angle);
            double sideZ = dz * Math.cos(angle) + dx * Math.sin(angle);
            if (canDrift(player, sideX * probe, 0, sideZ * probe)) {
                push(player, sideX, sideZ, speed * 0.7, 0.013);
                return;
            }
        }
    }

    private static boolean canDrift(Player player, double dx, double dy, double dz) {
        var level = player.level();
        var target = BlockPos.containing(player.getX() + dx, player.getY() + dy, player.getZ() + dz);
        return level.isLoaded(target) && level.getFluidState(target).is(FluidTags.WATER)
                && level.noCollision(player, player.getBoundingBox().move(dx, dy, dz));
    }

    public static void pushBoat(AbstractBoat boat, double dx, double dz, double speed) {
        push(boat, dx, dz, 0.85 * speed, 0.028);
    }

    private static Motion sample(Entity entity, BlockPos pos) {
        if (!(entity.level() instanceof ServerLevel level) || !level.dimension().equals(Level.OVERWORLD)
                || !entity.isAlive()
                || !level.tickRateManager().runsNormally() || !MinecraftIntegration.scheduledSimulationEnabled(level)
                || !(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator)
                || !level.isLoaded(pos) || !level.getFluidState(pos).is(FluidTags.WATER)) {
            return null;
        }
        var river = FreshwaterWorldFeature.enabledFeature(level) == null ? null : sample(level, generator, pos);
        var ocean = OceanCurrentWorld.sampleWater(level, pos, river != null);
        double riverSpeed = river == null ? 0 : RiverWeatherWorld.speed(level, pos, river.speed());
        if (river != null && riverSpeed >= RiverRapids.MIN_SPEED) {
            var surface = openSurfaceNear(level, pos, pos.getX(), pos.getZ());
            if (surface != null && surface.getY() - pos.getY() <= 1) {
                riverSpeed = Math.min(0.18, riverSpeed + 0.037 * rapidStrength(level, surface, river, riverSpeed));
            }
        }
        var riverHeading = river == null ? null : steerRiver(level, pos, entity.getX(), entity.getZ(), river);
        boolean hasOcean = ocean != null && ocean.speed() >= 0.005;
        var tide = CoastalWorld.tidalMotion(level, pos);
        var surf = SurfCurrentWorld.current(level, pos);
        var seiche = hasOcean ? LakeSeicheWorld.Flow.STILL : LakeSeicheWorld.sample(level, pos);
        var waveDrift = WindWaveWorld.drift(level, pos);
         double vx = tide.vx() + surf.vx() + seiche.vx() + waveDrift.vx();
        double vz = tide.vz() + surf.vz() + seiche.vz() + waveDrift.vz();
        if (hasOcean) {
            double oceanWeight = river == null ? 1 : 0.35;
            vx += ocean.vx() * oceanWeight;
            vz += ocean.vz() * oceanWeight;
        }
        if (riverHeading != null) {
            double riverWeight = (hasOcean ? 0.65 : 1) * riverHeading.speedFactor();
            vx += riverHeading.dx() * riverSpeed * riverWeight;
            vz += riverHeading.dz() * riverSpeed * riverWeight;
        }
        if(com.everterra.next.ModuleRuntime.mythology()&&level.getBiome(pos).is(com.everterra.next.worldgen.PenglaiWorld.SEA)){var rider=entity instanceof ServerPlayer p1?p1:entity instanceof AbstractBoat boat&&boat.getControllingPassenger() instanceof ServerPlayer p2?p2:null;if(rider!=null&&com.everterra.next.mining.PenglaiRelicsWorld.warded(rider)){vx*=.45;vz*=.45;}} double speed = Math.hypot(vx, vz);
        return speed < 0.005 ? null : new Motion(vx / speed, vz / speed, Math.min(0.18, speed));
    }

    public static void showSurface(ServerLevel level, long tick) {
        var players = level.players();
        if (players.isEmpty() || FreshwaterWorldFeature.enabledFeature(level) == null
                || !(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator)) {
            return;
        }
        long surfaceTick = tick / SURFACE_TICK_INTERVAL;
        var player = players.get(Math.floorMod(surfaceTick, players.size()));
        BlockPos center = player.blockPosition();
        boolean legacyFeatures = !ServerPlayNetworking.canSend(player, RiverScenePayload.TYPE);
        boolean canAnimateCascade = legacyFeatures && ServerPlayNetworking.canSend(player, RiverCascadePayload.TYPE);
        boolean canAnimateRapids = legacyFeatures && ServerPlayNetworking.canSend(player, RiverRapidPayload.TYPE);
        if (canAnimateCascade || canAnimateRapids) {
            showNearbyWaterFeatures(level, player, generator, center, surfaceTick / players.size(),
                    canAnimateCascade, canAnimateRapids);
        }

        boolean legacySurface = !ServerPlayNetworking.canSend(player, WaterSurfacePayload.TYPE);
        var random = ThreadLocalRandom.current();
        int emitted = 0;
        for (int i = 0; i < SURFACE_ATTEMPTS && emitted < SURFACE_EFFECTS; i++) {
            int range = i < SURFACE_ATTEMPTS / 2 ? SURFACE_RANGE / 2 : SURFACE_RANGE;
            int x = center.getX() + random.nextInt(-range, range + 1);
            int z = center.getZ() + random.nextInt(-range, range + 1);
            var water = openSurfaceNear(level, center, x, z);
            if (water == null) {
                continue;
            }
            var current = sample(level, generator, water);
            if (current != null && showEffect(level, player, water, current, generator, random, canAnimateCascade, legacySurface)) {
                emitted++;
            }
        }
    }

    private static BlockPos openSurfaceNear(ServerLevel level, BlockPos center, int x, int z) {
        if (!level.isLoaded(new BlockPos(x, center.getY(), z))) {
            return null;
        }
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        var water = new BlockPos(x, y, z);
        return Math.abs(y - center.getY()) <= SURFACE_RANGE && isOpenSurface(level, water) ? water : null;
    }

    private static void showNearbyWaterFeatures(ServerLevel level, ServerPlayer player, NoiseBasedChunkGenerator generator,
                                                BlockPos center, long scanTick, boolean cascades, boolean rapids) {
        int cells = STEP_SCAN_WIDTH * STEP_SCAN_WIDTH;
        int start = Math.floorMod(scanTick, cells) * STEP_SCAN_BATCH;
        int emitted = 0;
        // Visit the nearby columns in order so a narrow ledge refreshes even on a wide river.
        for (int i = 0; i < STEP_SCAN_BATCH && emitted < SURFACE_EFFECTS; i++) {
            int column = (start + i) % cells;
            int x = center.getX() + column % STEP_SCAN_WIDTH - STEP_SCAN_RADIUS;
            int z = center.getZ() + column / STEP_SCAN_WIDTH - STEP_SCAN_RADIUS;
            var water = openSurfaceNear(level, center, x, z);
            if (water == null) {
                continue;
            }
            var current = sample(level, generator, water);
            if (current != null && (cascades && sendWaterStep(level, player, generator, water, current)
                    || rapids && sendRapids(level, player, water, current))) {
                emitted++;
            }
        }
    }

    public static WaterSurfacePayload.Current surfaceFlow(ServerLevel level, NoiseBasedChunkGenerator generator, BlockPos water) {
        var reach = sample(level, generator, water);
        if (reach == null) return null;

        var weather = RiverWeatherWorld.sample(level, water);
        double speed = Math.min(0.18, reach.speed() * weather.speedMultiplier());
        var direction = steerRiver(level, water, water.getX() + 0.5, water.getZ() + 0.5, reach);
        speed *= direction.speedFactor();
        return new WaterSurfacePayload.Current(water.immutable(), (float) (direction.dx() * speed), (float) (direction.dz() * speed),
                RiverWeatherWorld.turbidity(level, water, weather), false);
    }

    private static RiverCurrentGuide.Steering steerRiver(ServerLevel level, BlockPos water, double x, double z, Reach reach) {
        var cursor = water.mutable();
        return RiverCurrentGuide.aroundObstacles(reach.dx(), reach.dz(), (dx, dz) -> {
            cursor.set(Mth.floor(x + dx), water.getY(), Mth.floor(z + dz));
            var chunk = WorldData.loadedChunk(level, cursor);
            if (chunk == null) return RiverCurrentGuide.Cell.UNKNOWN;
            var block = chunk.getBlockState(cursor);
            if (block.getFluidState().is(FluidTags.WATER) && block.getCollisionShape(level, cursor).isEmpty()) {
                return RiverCurrentGuide.Cell.WATER;
            }
            boolean lowerStep = block.getCollisionShape(level, cursor).isEmpty()
                    && chunk.getFluidState(cursor.below()).is(FluidTags.WATER);
            return lowerStep ? RiverCurrentGuide.Cell.WATER : RiverCurrentGuide.Cell.BLOCKED;
        });
    }

    public static boolean surfacePrepared(ServerLevel level, ChunkPos chunk) {
        var state = LEVELS.get(level);
        return state != null && state.chunks.getIfPresent(chunk.pack()) != null;
    }

    public static RiverScenePayload scene(ServerLevel level, NoiseBasedChunkGenerator generator, ChunkPos chunk) {
        var state = LEVELS.get(level);
        var reaches = state == null ? null : state.chunks.getIfPresent(chunk.pack());
        var falls = new LinkedHashSet<RiverCascadePayload>();
        var rapids = new ArrayList<RiverRapidPayload>();
        for (int index = 0; index < 256; index++) {
            var reach = reaches == null ? null : reaches[index];
            int x = chunk.getMinBlockX() + index % 16;
            int z = chunk.getMinBlockZ() + index / 16;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
            var water = new BlockPos(x, y, z);
            var physicalFall = exposedFall(level, water);
            if (physicalFall != null) falls.add(physicalFall);
            if (reach == null || !isOpenSurface(level, water) || sample(level, generator, water) == null) continue;

            var drop = findCascade(water, reach.dx(), reach.dz(), pos ->
                    level.isLoaded(pos) ? level.getFluidState(pos) : Fluids.EMPTY.defaultFluidState());
            if (drop != null) {
                var direction = Direction.getApproximateNearest(drop.edge().getX() - x, 0, drop.edge().getZ() - z);
                falls.add(new RiverCascadePayload(drop.edge(), direction));
            } else {
                var step = waterStep(level, generator, water, reach);
                if (step != null) falls.add(step);
            }

            double strength = rapidStrength(level, water, reach, RiverWeatherWorld.speed(level, water, reach.speed()));
            if (strength >= 0.06) rapids.add(new RiverRapidPayload(water,
                    (float) Math.atan2(reach.dz(), reach.dx()), (float) strength));
        }
        return new RiverScenePayload(chunk, List.copyOf(falls), rapids);
    }

    private static RiverCascadePayload exposedFall(ServerLevel level, BlockPos edge) {
        var fluid = level.getFluidState(edge);
        if (!fluid.is(FluidTags.WATER) || fluid.isSource() || !level.getBlockState(edge.above()).isAir()) return null;
        var cascade = RiverCascade.find(edge, pos ->
                level.isLoaded(pos) ? level.getFluidState(pos) : Fluids.EMPTY.defaultFluidState());
        if (cascade == null) return null;

        for (var direction : Direction.Plane.HORIZONTAL) {
            var upstream = edge.relative(direction.getOpposite());
            var downstream = edge.relative(direction);
            if (!level.isLoaded(upstream) || !level.isLoaded(downstream)) continue;
            var upper = level.getFluidState(upstream);
            if (upper.is(FluidTags.WATER) && !RiverCascade.isFalling(upper)
                    && !level.getFluidState(downstream).is(FluidTags.WATER)
                    && level.getBlockState(downstream).getCollisionShape(level, downstream).isEmpty()) {
                return new RiverCascadePayload(edge, direction);
            }
        }
        return null;
    }

    static double rapidAt(ServerLevel level, BlockPos pos) {
        if (FreshwaterWorldFeature.enabledFeature(level) == null
                || !(level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator generator)) {
            return 0;
        }
        var water = openSurfaceNear(level, pos, pos.getX(), pos.getZ());
        var reach = water == null ? null : sample(level, generator, water);
        return reach == null ? 0 : rapidStrength(level, water, reach, RiverWeatherWorld.speed(level, water, reach.speed()));
    }

    private static boolean sendRapids(ServerLevel level, ServerPlayer player, BlockPos water, Reach reach) {
        double strength = rapidStrength(level, water, reach, RiverWeatherWorld.speed(level, water, reach.speed()));
        if (strength < 0.06) return false;

        ServerPlayNetworking.send(player, new RiverRapidPayload(water, (float) Math.atan2(reach.dz(), reach.dx()),
                (float) strength));
        if (ThreadLocalRandom.current().nextDouble() < strength) {
            level.sendParticles(player, ParticleTypes.SPLASH, false, false,
                    water.getX() + 0.5, water.getY() + 0.96, water.getZ() + 0.5,
                    2, 0.20, 0.045, 0.20, 0.09);
        }
        return true;
    }

    private static double rapidStrength(ServerLevel level, BlockPos water, Reach reach, double speed) {
        if (speed < RiverRapids.MIN_SPEED) return 0;

        var upstream = Direction.getApproximateNearest(-reach.dx(), 0, -reach.dz());
        var lip = water.relative(upstream);
        if (!isOpenSurface(level, lip)) return 0;

        int lipDepth = waterDepth(level, lip);
        if (lipDepth < 1 || lipDepth > 2) return 0;
        return RiverRapids.strength(lipDepth, waterDepth(level, water), speed);
    }

    private static int waterDepth(ServerLevel level, BlockPos surface) {
        var chunk = WorldData.loadedChunk(level, surface);
        if (chunk == null) return 0;
        var cursor = surface.mutable();
        int depth = 0;
        while (depth < 7 && surface.getY() - depth >= level.getMinY()
                && chunk.getFluidState(cursor.setY(surface.getY() - depth)).is(FluidTags.WATER)) {
            depth++;
        }
        return depth;
    }

    private static boolean sendWaterStep(ServerLevel level, ServerPlayer player, NoiseBasedChunkGenerator generator,
                                         BlockPos water, Reach current) {
        var step = waterStep(level, generator, water, current);
        if (step == null) return false;
        ServerPlayNetworking.send(player, step);
        return true;
    }

    private static RiverCascadePayload waterStep(ServerLevel level, NoiseBasedChunkGenerator generator,
                                                 BlockPos water, Reach current) {
        var downstream = Direction.getApproximateNearest(current.dx(), 0, current.dz());
        var outside = water.relative(downstream);
        if (!RiverCascade.isWaterStep(water, downstream,
                pos -> level.isLoaded(pos) ? level.getFluidState(pos) : Fluids.EMPTY.defaultFluidState())
                || !level.getBlockState(outside).getCollisionShape(level, outside).isEmpty()) {
            return null;
        }
        var nextCurrent = sample(level, generator, outside.below());
        if (nextCurrent == null || current.dx() * nextCurrent.dx() + current.dz() * nextCurrent.dz() <= 0.35) {
            return null;
        }
        return new RiverCascadePayload(water, downstream);
    }

    private static boolean showEffect(ServerLevel level, ServerPlayer player, BlockPos water, Reach current,
                                      NoiseBasedChunkGenerator generator, ThreadLocalRandom random,
                                      boolean canAnimateCascade, boolean legacySurface) {
        var cascade = findCascade(water, current.dx(), current.dz(),
                pos -> level.isLoaded(pos) ? level.getFluidState(pos) : Fluids.EMPTY.defaultFluidState());
        if (cascade != null) {
            if (canAnimateCascade) {
                ServerPlayNetworking.send(player, new RiverCascadePayload(cascade.edge(),
                        Direction.getApproximateNearest(cascade.edge().getX() - water.getX(), 0, cascade.edge().getZ() - water.getZ())));
            }
            var impact = cascade.impact();
            if(player.blockPosition().distSqr(impact)<26*26)
                com.everterra.next.worldgen.WorldSounds.cascade(level,impact,true);
            double y = impact.getY() + level.getFluidState(impact).getHeight(level, impact) + 0.04;
            level.sendParticles(player, ParticleTypes.SPLASH, false, false,
                    impact.getX() + 0.5, y, impact.getZ() + 0.5, 4, 0.15, 0.04, 0.15, 0.12);
            return true;
        }
        if(player.blockPosition().distSqr(water)<22*22){
            // Reuse the already sampled, loaded river reach in both networking paths.
            double observedRapid=rapidStrength(level,water,current,RiverWeatherWorld.speed(level,water,current.speed()));
            if(observedRapid>=.06)com.everterra.next.worldgen.WorldSounds.rapid(level,water,observedRapid);
            else if(waterStep(level,generator,water,current)!=null)
                com.everterra.next.worldgen.WorldSounds.cascade(level,water,false);
        }
        return (canAnimateCascade && sendWaterStep(level, player, generator, water, current))
                || (legacySurface && sendStreak(level, player, water, current, generator, random));
    }

    static BlockPos cascadeFoot(BlockPos lip, double dx, double dz, Function<BlockPos, FluidState> fluidAt) {
        var cascade = findCascade(lip, dx, dz, fluidAt);
        return cascade == null ? null : cascade.impact();
    }

    private static RiverCascade findCascade(BlockPos lip, double dx, double dz, Function<BlockPos, FluidState> fluidAt) {
        boolean xDominant = Math.abs(dx) >= Math.abs(dz);
        var x = dx > 0 ? Direction.EAST : Direction.WEST;
        var z = dz > 0 ? Direction.SOUTH : Direction.NORTH;
        var cascade = RiverCascade.find(lip.relative(xDominant ? x : z), fluidAt);
        if (cascade == null && Math.min(Math.abs(dx), Math.abs(dz)) >= 0.38) {
            cascade = RiverCascade.find(lip.relative(xDominant ? z : x), fluidAt);
        }
        return cascade;
    }

    private static boolean isOpenSurface(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && level.getFluidState(pos).isSource()
                && level.getFluidState(pos).is(FluidTags.WATER) && level.getBlockState(pos.above()).isAir();
    }

    private static boolean sendStreak(ServerLevel level, ServerPlayer player, BlockPos water, Reach initial,
                                      NoiseBasedChunkGenerator generator, ThreadLocalRandom random) {
        double lateral = random.nextDouble(-0.29, 0.29);
        double x = water.getX() + 0.5 - lateral * initial.dz();
        double z = water.getZ() + 0.5 + lateral * initial.dx();
        if (ServerPlayNetworking.canSend(player, RiverSurfacePayload.TYPE)) {
            return sendRipple(level, player, water, initial, generator, random, x, z);
        }
        var current = initial;
        var column = water;
        int count = random.nextBoolean() ? 3 : 2;
        double speedScale = random.nextDouble(0.45, 0.78);
        boolean sent = false;
        for (int i = 0; i < count; i++) {
            // Keep both the path and its initial drift over the same connected surface.
            if (!hasSurfaceAhead(level, x, water.getY(), z, current)) {
                break;
            }
            double y = column.getY() + level.getFluidState(column).getHeight(level, column) + 0.02;
            // A zero particle count sends an exact velocity instead of random offsets.
            sent |= level.sendParticles(player, ParticleTypes.FISHING, false, false,
                    x, y, z, 0, current.dx(), 0, current.dz(), Math.min(0.065, speedScale * current.speed()));
            double spacing = random.nextDouble(0.32, 0.68);
            x += spacing * current.dx();
            z += spacing * current.dz();
            var next = BlockPos.containing(x, water.getY(), z);
            if (!next.equals(column)) {
                if (!isOpenSurface(level, next)) {
                    break;
                }
                current = sample(level, generator, next);
                if (current == null) {
                    break;
                }
                column = next;
            }
        }
        return sent;
    }

    private static boolean sendRipple(ServerLevel level, ServerPlayer player, BlockPos water, Reach current,
                                      NoiseBasedChunkGenerator generator, ThreadLocalRandom random, double x, double z) {
        if (!hasSurfaceAhead(level, x, water.getY(), z, current)) {
            return false;
        }
        var ahead = BlockPos.containing(x + 1.45 * current.dx(), water.getY(), z + 1.45 * current.dz());
        var next = sample(level, generator, ahead);
        double turn = next == null ? 0 : Math.atan2(current.dx() * next.dz() - current.dz() * next.dx(),
                current.dx() * next.dx() + current.dz() * next.dz());
        double y = water.getY() + level.getFluidState(water).getHeight(level, water) + 0.022;
        var response = RiverWeatherWorld.sample(level, water);
        float speed = (float) Mth.clamp(current.speed() * response.speedMultiplier()
                * random.nextDouble(0.65, 0.95), 0.03, 0.08 + 0.02 * response.runoff());
        var ripple = new RiverSurfacePayload(new Vec3(x, y, z), (float) Math.atan2(current.dz(), current.dx()),
                (float) Mth.clamp(turn, -0.72, 0.72), speed);
        float turbidity = RiverWeatherWorld.turbidity(level, water, response);
        if (turbidity > 0.05f && ServerPlayNetworking.canSend(player, RiverSurfacePayload.Tinted.TYPE)) {
            ServerPlayNetworking.send(player, new RiverSurfacePayload.Tinted(ripple, turbidity));
        } else {
            ServerPlayNetworking.send(player, ripple);
        }
        return true;
    }

    private static boolean hasSurfaceAhead(ServerLevel level, double x, int y, double z, Reach current) {
        return isOpenSurface(level, BlockPos.containing(x + 0.65 * current.dx(), y, z + 0.65 * current.dz()))
                && isOpenSurface(level, BlockPos.containing(x + 1.45 * current.dx(), y, z + 1.45 * current.dz()));
    }

    private static Reach sample(ServerLevel level, NoiseBasedChunkGenerator generator, BlockPos pos) {
        var state = LEVELS.computeIfAbsent(level, unused -> new LevelCurrents());
        var chunk = new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4);
        long key = chunk.pack();
        var currents = state.chunks.getIfPresent(key);
        if (currents == null) {
            if (!state.pending) {
                state.pending = true;
                CompletableFuture.supplyAsync(() -> FreshwaterWorldFeature.currents(level, generator, chunk),
                        Util.backgroundExecutor()).whenComplete((reaches, failure) -> level.getServer().execute(() -> {
                    state.pending = false;
                    if (failure != null) {
                        EverTerraNext.LOGGER.warn("Could not sample the freshwater current", failure);
                    } else {
                        state.chunks.put(key, reaches);
                    }
                }));
            }
            return null;
        }
        var current = currents[(pos.getZ() & 15) * 16 + (pos.getX() & 15)];
        if (current == null || pos.getY() < current.bottom() - 1 || pos.getY() > current.top() + SURFACE_RISE_ALLOWANCE) {
            return null;
        }
        return hasChannelBed(level, pos, current.bottom() - 1) ? current : null;
    }

    public static boolean isSampleTick(Entity entity, ServerLevel level) {
        return ((level.getGameTime() + entity.getId()) & 3) == 0;
    }

    private static void push(Entity entity, double dx, double dz, double speed, double maxAcceleration) {
        var motion = entity.getDeltaMovement();
        double forward = motion.x * dx + motion.z * dz;
        double acceleration = Math.min(speed - forward, maxAcceleration);
        if (acceleration > 0) {
            entity.setDeltaMovement(motion.add(dx * acceleration, 0, dz * acceleration));
        }
    }

    private static boolean hasChannelBed(ServerLevel level, BlockPos pos, int minimumY) {
        var cursor = pos.mutable();
        for (int y = pos.getY(); y >= minimumY; y--) {
            cursor.setY(y);
            var fluid = level.getFluidState(cursor);
            if (!fluid.is(FluidTags.WATER)) {
                return false;
            }
            if (fluid.isSource() && FreshwaterPopulation.isFreshwaterBed(level, cursor.below())) {
                return true;
            }
        }
        return false;
    }

    record Reach(int bottom, int top, double dx, double dz, double speed) {}

    private record Motion(double dx, double dz, double speed) {}

    private record ClientSwimmer(Player player, BlockPos water) {}

    private static final class LevelCurrents {
        private final Cache<Long, Reach[]> chunks = CacheBuilder.newBuilder().maximumSize(512).build();
        private boolean pending;
    }
}

