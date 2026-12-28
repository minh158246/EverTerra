package com.everterra.next.worldgen.geography.ocean;

import com.everterra.next.EverTerraNext;
import com.everterra.next.ecology.coastal.CoastalWorld;
import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.everterra.next.worldgen.geography.ocean.OceanCirculation.Flow;
import com.everterra.next.worldgen.geography.ocean.OceanWhirlpools.Whirlpool;
import com.everterra.next.worldgen.geography.water.SurfCurrentWorld;
import com.everterra.next.worldgen.geography.water.WaterSurfacePayload;
import com.everterra.next.worldgen.geography.water.WaterClockWorld;
import com.everterra.next.worldgen.geography.water.WindWaveWorld;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;

/** Adapts circulation to loaded seawater and keeps terrain sampling off the server thread. */
public final class OceanCurrentWorld {
    public static final int SURFACE_TICK_INTERVAL = 6;
    private static final int STANDALONE_CELL = 160;
    private static final int PATCH_SPACING = 3;
    private static final int PATCH_COLUMNS = 7;
    private static final int PATCHES_PER_TICK = 8;
    private static final Map<ServerLevel, State> WORLDS = new WeakHashMap<>();

    // One persistent per-dimension map keyed by the deterministic center.
    private static AttachmentType<Map<String, Integer>> WHIRLPOOL_POWER;

    private OceanCurrentWorld() {}

    static void registerPowerOverrides() {
        // Register only in the Fabric runtime; pure terrain diagnostics do not load mixins.
        if (WHIRLPOOL_POWER == null) WHIRLPOOL_POWER =
                AttachmentRegistry.createPersistent(Identifier.fromNamespaceAndPath(EverTerraNext.MOD_ID, "whirlpool_power"),
                        Codec.unboundedMap(Codec.STRING, Codec.intRange(21, 100)));
    }

    private static String powerKey(ServerLevel level, Whirlpool front) {
        return Long.toString(new BlockPos(front.x(), level.getSeaLevel() - 1, front.z()).asLong());
    }

    static Whirlpool profileWithPower(ServerLevel level, Whirlpool front) {
        if (WHIRLPOOL_POWER == null) return front;
        var saved = level.getAttached(WHIRLPOOL_POWER);
        Integer power = saved == null ? null : saved.get(powerKey(level, front));
        return power == null ? front : front.withStrength(power / 100.0);
    }

    // Select only a verified, nearby loaded front, never change every eddy in the world.
    static Whirlpool nearbyWhirlpool(ServerLevel level, double x, double z) {
        var state = state(level);
        if (standalone(level)) return findLoadedWhirlpool(level,x,z,24,true);
        int px = (int) Math.floor(x), pz = (int) Math.floor(z), cellSize = OceanWhirlpools.CELL_SIZE;
        Whirlpool nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
            var cell = state.whirlpools.prepared(px + dx * cellSize, pz + dz * cellSize);
            if (cell == null || cell.isEmpty()) continue;
            var base = cell.get();
            double d = base.distanceSquared(x, z);
            if (d >= best || d > (base.radius() + 24.0) * (base.radius() + 24.0)) continue;
            var active = activeWhirlpool(level, state, base);
            if (active == null || d > (active.radius() + 24.0) * (active.radius() + 24.0)) continue;
            nearest = base; best = d;
        }
        return nearest;
    }

    static Whirlpool setWhirlpoolPower(ServerLevel level, Whirlpool base, Integer power) {
        var state = state(level);
        var center = new BlockPos(base.x(), level.getSeaLevel() - 1, base.z());
        var before = level.getAttached(WHIRLPOOL_POWER);
        var changed = new HashMap<String, Integer>();
        if (before != null) changed.putAll(before);
        String key = powerKey(level, base);
        if (power == null) changed.remove(key); else changed.put(key, power);
        level.setAttached(WHIRLPOOL_POWER, Map.copyOf(changed));
        state.whirlpoolChecks.invalidate(center.asLong());
        var active = activeWhirlpool(level, state, base);
        if (active == null) {
            level.setAttached(WHIRLPOOL_POWER, before == null ? Map.of() : before);
            state.whirlpoolChecks.invalidate(center.asLong());
            return null;
        }
        var chunk = new ChunkPos(center.getX() >> 4, center.getZ() >> 4);
        state.sent.values().forEach(sent -> sent.remove(chunk));
        var payload = new OceanWhirlpoolPayload(center, active.radius(), active.spin(),
                (float) active.strength(), active.columnDepth(), (float) active.surfaceCap());
        for (var player : PlayerLookup.tracking(level, chunk)) {
            if (ServerPlayNetworking.canSend(player, OceanWhirlpoolPayload.TYPE))
                ServerPlayNetworking.send(player, payload);
        }
        return active;
    }

    public static boolean enabled(ServerLevel level) {
        return level.dimension().equals(Level.OVERWORLD)
                && com.everterra.next.ModuleRuntime.ocean()
                && (PlanetTerrainDensity.usesPlanetTerrain(level.getChunkSource().getGenerator()) || standalone(level));
    }

    /** The modular Ocean can be installed on any ordinary Overworld without inventing a planet map. */
    public static boolean standalone(ServerLevel level) {
        return com.everterra.next.ModuleRuntime.modular() && com.everterra.next.ModuleRuntime.ocean()
                && level.dimension().equals(Level.OVERWORLD)
                && !PlanetTerrainDensity.usesPlanetTerrain(level.getChunkSource().getGenerator());
    }

    /** Small deterministic local eddies. Each candidate is activated only after the same
     * loaded-water, open-disk and depth fit used for planetary currents. Never generates chunks. */
    private static Whirlpool standaloneCandidate(ServerLevel level,int x,int z) {
        int cx=Math.floorDiv(x,STANDALONE_CELL),cz=Math.floorDiv(z,STANDALONE_CELL);
        long key=((long)cx<<32)^(cz&0xffffffffL);
        var random=new java.util.SplittableRandom(level.getSeed() ^ key ^ 0x5c5dc1ae84999c25L);
        if (random.nextInt(4)!=0) return null;
        int ox=cx*STANDALONE_CELL+STANDALONE_CELL/2+random.nextInt(-30,31);
        int oz=cz*STANDALONE_CELL+STANDALONE_CELL/2+random.nextInt(-30,31);
        return new Whirlpool(ox,oz,random.nextInt(8,15),random.nextBoolean()?1:-1,random.nextDouble(.24,.75));
    }

    /** Loaded water only; no hidden voxel scans or off-thread world access. */
    public static Whirlpool findLoadedWhirlpool(ServerLevel level,double x,double z,int reach,boolean baseOnly) {
        if (!standalone(level)) return null;
        var state=state(level); Whirlpool result=null; double best=Double.POSITIVE_INFINITY;
        int px=(int)Math.floor(x),pz=(int)Math.floor(z),cells=Math.min(3,1+(reach+31)/STANDALONE_CELL);
        for(int dz=-cells;dz<=cells;dz++)for(int dx=-cells;dx<=cells;dx++){
            var front=standaloneCandidate(level,px+dx*STANDALONE_CELL,pz+dz*STANDALONE_CELL);
            if(front==null)continue;
            double dist=front.distanceSquared(x,z); double limit=reach+(baseOnly?front.radius():0);
            if(dist>=best||dist>limit*limit)continue;
            var active=activeWhirlpool(level,state,front);
            if(active!=null){best=dist;result=baseOnly?front:active;}
        }
        return result;
    }

    private static Flow standaloneFlow(ServerLevel level,int x,int z) {
        var p=new BlockPos(x,level.getSeaLevel()-1,z);
        if(!water(level,p)||!oceanBiome(level,p)||!level.getFluidState(p).isSource()||!level.getBlockState(p.above()).isAir())return null;
        // Wind-driven circulation plus gradually varying local gyre; constant in space/time across clients
        // via the existing authoritative packet. Project out any direction blocked by real shoreline.
        long seed=level.getSeed(); double phase=((seed>>>11)&0xffff)*(.0001);
        double angle=phase+Math.sin(x/154.0+phase)*.66+Math.cos(z/177.0-phase)*.69;
        var wind=com.everterra.next.worldgen.geography.water.MarineWorld.wind(level,x,z,level.getGameTime(),true);
        double vx=.033*Math.cos(angle)+wind.dx()*.035*wind.strength(),vz=.033*Math.sin(angle)+wind.dz()*.035*wind.strength();
        if(!water(level,p.offset(vx<0?-1:1,0,0)))vx=0;
        if(!water(level,p.offset(0,0,vz<0?-1:1)))vz=0;
        double thermal=.23*Math.sin(z/220.0+phase)*Math.cos(x/340.0-phase);
        var flow=new Flow(vx,vz,thermal);
        var front=standaloneCandidate(level,x,z);
        if(front!=null&&front.distanceSquared(x+.5,z+.5)<front.radius()*front.radius()) {
            var active=activeWhirlpool(level,state(level),front);
            if(active!=null)return active.apply(flow,x+.5,z+.5,WaterClockWorld.sample(level).energy());
        }
        return flow;
    }

    public static OceanCirculation model(ServerLevel level) {
        return state(level).model;
    }

    public static OceanWhirlpools whirlpools(ServerLevel level) {
        return state(level).whirlpools;
    }

    public static OceanCirculation createModel(long seed, PlanetTerrainDensity surface) {
        var terrain = new PlanetTerrainDensity.Terrain(seed);
        return new OceanCirculation(seed,
                (x, z) -> PlanetTerrainDensity.SEA_LEVEL - terrain.sample(surface, x, 0, z));
    }

    public static Flow sampleWater(ServerLevel level, BlockPos pos, boolean riverMouth) {
        var layer=layer(level,pos,riverMouth);
        return layer==null?null:new Flow(layer.vx(),layer.vz(),layer.thermalAnomaly());
    }

    public static com.everterra.next.worldgen.geography.water.MarineDynamics.Layer layer(ServerLevel level, BlockPos pos, boolean riverMouth) {
        int seaSurface = level.getSeaLevel() - 1;
        if (pos.getY() > seaSurface || pos.getY() < seaSurface - 145 || !enabled(level)) {
            return null;
        }
        var surface = pos.atY(seaSurface);
        if (!water(level, surface) || (!riverMouth && !oceanBiome(level, surface))) {
            return null;
        }
        var cursor = pos.mutable();
        for (int y = pos.getY(); y < seaSurface; y++) {
            if (!water(level, cursor.setY(y))) {
                return null;
            }
        }
        var flow = localFlow(level, pos.getX(), pos.getZ());
        if (flow == null) {
            return null;
        }
        int column=com.everterra.next.worldgen.geography.water.MarineCoast.columnDepth(level,surface);
        var veil=com.everterra.next.worldgen.PenglaiWorld.drift(level,surface);
        return com.everterra.next.worldgen.geography.water.MarineDynamics.layer(
                com.everterra.next.worldgen.geography.water.MarineWorld.salt(level),pos.getX(),pos.getZ(),
                seaSurface-pos.getY(),column,flow.vx()+veil.vx(),
                flow.vz()+veil.vz(),flow.thermalAnomaly());
    }

    public static void showSurface(ServerLevel level, long tick) {
        var players = level.players();
        if (players.isEmpty() || !enabled(level)) {
            return;
        }
        long round = tick / SURFACE_TICK_INTERVAL;
        var player = players.get(Math.floorMod(round, players.size()));
        if (ServerPlayNetworking.canSend(player, OceanWhirlpoolPayload.TYPE)) {
            approach(level, player, tick);
        }
        if (!ServerPlayNetworking.canSend(player, OceanSurfacePayload.TYPE)
                || ServerPlayNetworking.canSend(player, WaterSurfacePayload.TYPE)
                || Math.abs(player.getY() - level.getSeaLevel()) > 32) {
            return;
        }
        var position = player.blockPosition();

        int cx = Math.floorDiv(position.getX(), PATCH_SPACING);
        int cz = Math.floorDiv(position.getZ(), PATCH_SPACING);
        int cells = PATCH_COLUMNS * PATCH_COLUMNS;
        int start = Math.floorMod(round / players.size(), cells) * PATCHES_PER_TICK;
        for (int i = 0; i < PATCHES_PER_TICK; i++) {
            int cell = (start + i) % cells;
            int x = (cx + cell % PATCH_COLUMNS - PATCH_COLUMNS / 2) * PATCH_SPACING;
            int z = (cz + cell / PATCH_COLUMNS - PATCH_COLUMNS / 2) * PATCH_SPACING;
            var surface = new BlockPos(x, level.getSeaLevel() - 1, z);
            if (!openPatch(level, surface)) {
                continue;
            }
            var flow = visibleFlow(level, surface);
            if (flow != null && flow.speed() >= 0.008) {
                ServerPlayNetworking.send(player, new OceanSurfacePayload(surface, (float) flow.vx(),
                        (float) flow.vz(), (float) flow.thermalAnomaly()));
            }
        }
    }

    // Only the geographic model runs off-thread. No chunk tickets or block access here.
    static void prepareFront(ServerLevel level, int x, int z) {
        var state = state(level);
        if (standalone(level)) return;
        int size = OceanWhirlpools.CELL_SIZE;
        long key = ChunkPos.pack(Math.floorDiv(x, size), Math.floorDiv(z, size));
        if (state.surveys.size() >= 2 || state.whirlpools.prepared(x, z) != null || !state.surveys.add(key)) return;
        CompletableFuture.runAsync(() -> state.whirlpools.prepare(x, z), Util.backgroundExecutor())
                .whenComplete((ignored, failure) -> level.getServer().execute(() -> {
                    state.surveys.remove(key);
                    if (failure != null) EverTerraNext.LOGGER.warn("Could not survey whirlpool", failure);
                }));
    }

    // Four neighboring regions cover 256 blocks ahead, even above the normal surface survey.
    private static void approach(ServerLevel level, ServerPlayer player, long tick) {
        int px = player.getBlockX(), pz = player.getBlockZ();
        var state = state(level);
        int size = standalone(level) ? STANDALONE_CELL : OceanWhirlpools.CELL_SIZE;
        for (int x = px - size / 2; x <= px + size / 2; x += size) {
            for (int z = pz - size / 2; z <= pz + size / 2; z += size) {
                var cell = standalone(level) ? java.util.Optional.ofNullable(standaloneCandidate(level,x,z)) : state.whirlpools.prepared(x, z);
                if (cell == null) {
                    prepareFront(level, x, z);
                    continue;
                }
                if (cell.isEmpty()) continue;
                var front = cell.get();
                var center = new ChunkPos(front.x() >> 4, front.z() >> 4);
                if (!PlayerLookup.tracking(level, center).contains(player)) continue;
                var sent = state.sent.computeIfAbsent(player, unused -> new HashMap<>());
                sent.values().removeIf(time -> tick - time >= 40);
                if (sent.containsKey(center)) continue;
                var packet = whirlpoolPayload(level, state, front);
                if (packet != null) {
                    ServerPlayNetworking.send(player, packet);
                    if (player.position().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(packet.center())) < Math.pow(packet.radius()+22,2))
                        com.everterra.next.worldgen.WorldSounds.whirlpool(level,packet.center(),packet.strength());
                    sent.put(center, tick);
                }
            }
        }
    }

    public static OceanWhirlpoolPayload whirlpoolSurface(ServerLevel level, ChunkPos chunk) {
        var state = state(level);
        var cached = standalone(level) ? java.util.Optional.ofNullable(standaloneCandidate(level,chunk.getMinBlockX(),chunk.getMinBlockZ())) : state.whirlpools.prepared(chunk.getMinBlockX(), chunk.getMinBlockZ());
        if (cached == null || cached.isEmpty()) return null;

        var front = cached.get();
        return (front.x() >> 4) == chunk.x() && (front.z() >> 4) == chunk.z()
                ? whirlpoolPayload(level, state, front) : null;
    }

    private static OceanWhirlpoolPayload whirlpoolPayload(ServerLevel level, State state, Whirlpool front) {
        var active = activeWhirlpool(level, state, front);
        return active == null ? null : new OceanWhirlpoolPayload(
                new BlockPos(active.x(), level.getSeaLevel() - 1, active.z()),
                active.radius(), active.spin(), (float) active.strength(), active.columnDepth(), (float) active.surfaceCap());
    }

    public static Flow visibleFlow(ServerLevel level, BlockPos surface) {
        var current = localFlow(level, surface.getX(), surface.getZ());
        if (current == null) return null;

        var tide = CoastalWorld.tidalMotion(level, surface);
        var surf = SurfCurrentWorld.current(level, surface);
        var drift = WindWaveWorld.drift(level, surface);
        var veil=com.everterra.next.worldgen.PenglaiWorld.drift(level,surface); double vx = current.vx() + tide.vx() + surf.vx() + drift.vx()+veil.vx();
        double vz = current.vz() + tide.vz() + surf.vz() + drift.vz()+veil.vz();
        double scale = Math.min(1, 0.18 / Math.max(0.001, Math.hypot(vx, vz)));
        return new Flow(vx * scale, vz * scale, current.thermalAnomaly());
    }

    private static Flow localFlow(ServerLevel level, int x, int z) {
        if(standalone(level)) return standaloneFlow(level,x,z);
        var state = state(level);
        var flow = state.model.samplePrepared(x + 0.5, z + 0.5);
        var cached = state.whirlpools.prepared(x, z);
        if ((flow == null || cached == null) && !state.preparing) {
            state.preparing = true;
            CompletableFuture.runAsync(() -> {
                state.model.prepare(x, z, 144);
                state.whirlpools.prepare(x, z);
            }, Util.backgroundExecutor()).whenComplete((none, failure) -> level.getServer().execute(() -> {
                state.preparing = false;
                if (failure != null) {
                    EverTerraNext.LOGGER.warn("Could not sample ocean circulation", failure);
                }
            }));
        }
        if (flow == null || cached == null || cached.isEmpty()) {
            return flow;
        }
        var front = cached.get();
        if (front.distanceSquared(x + 0.5, z + 0.5) >= front.radius() * front.radius()) {
            return flow;
        }
        var whirlpool = activeWhirlpool(level, state, front);
        return whirlpool == null ? flow : whirlpool.apply(flow, x + 0.5, z + 0.5, WaterClockWorld.sample(level).energy());
    }

    /** Checks the same loaded-water conditions used by the live visual and current simulation. */
    static Whirlpool verifyWhirlpool(ServerLevel level, Whirlpool front) {
        return activeWhirlpool(level, state(level), front);
    }
    static Whirlpool at(ServerLevel level, double x, double z) {
        if(!enabled(level))return null;
        if(standalone(level)) {
            var base=standaloneCandidate(level,(int)Math.floor(x),(int)Math.floor(z));
            if(base==null||base.distanceSquared(x,z)>=base.radius()*base.radius())return null;
            var active=activeWhirlpool(level,state(level),base);
            return active!=null&&active.distanceSquared(x,z)<active.radius()*active.radius()?active:null;
        }
        var state = WORLDS.get(level);
        if (state == null) return null;
        var cell = state.whirlpools.prepared((int) Math.floor(x), (int) Math.floor(z));
        if (cell == null || cell.isEmpty()) return null;
        var front = cell.get();
        double d = front.distanceSquared(x, z);
        if (d >= front.radius() * front.radius()) return null;
        var active = activeWhirlpool(level, state, front);
        return active != null && d < active.radius() * active.radius() ? active : null;
    }

    private static Whirlpool activeWhirlpool(ServerLevel level, State state, Whirlpool front) {
        var center = new BlockPos(front.x(), level.getSeaLevel() - 1, front.z());
        long key = center.asLong();
        long window = level.getGameTime() / 20;
        var check = state.whirlpoolChecks.getIfPresent(key);
        if (check != null && check.tick() == level.getGameTime()) return check.whirlpool();
        int radius = front.radius();
        var corner = center.mutable();
        for (int z = (front.z() - radius) >> 4; z <= (front.z() + radius) >> 4; z++) {
            for (int x = (front.x() - radius) >> 4; x <= (front.x() + radius) >> 4; x++) {
                if (!level.isLoaded(corner.set(x << 4, center.getY(), z << 4))) return null;
            }
        }
        if (check != null && check.tick() / 20 == window) {
            state.whirlpoolChecks.put(key, new WaterCheck(level.getGameTime(), check.whirlpool()));
            return check.whirlpool();
        }
        Whirlpool active = null;
        front = profileWithPower(level, front);
        // The geographic seabed does not include vanilla icebergs or later construction.
        if (water(level, center) && oceanBiome(level, center) && level.getBlockState(center.above()).isAir()) {
            for (int size = radius; size >= OceanWhirlpools.MIN_RADIUS; size--) {
                var candidate = front.resize(size);
                if (!oceanDisk(level, center, size)) continue;
                int waterDepth = throatDepth(level, center, size);
                if (waterDepth < 5) continue;
                candidate = candidate.fitted(waterDepth, OceanWhirlpools.MAX_SURFACE_DROP);
                double cap = clearFunnelCap(level, center, candidate);
                if (cap > 0.15) {
                    active = candidate.fitted(waterDepth, cap);
                    break;
                }
            }
        }
        state.whirlpoolChecks.put(key, new WaterCheck(level.getGameTime(), active));
        return active;
    }

    // Sample the loaded central throat rather than estimating the seabed from radius.
    private static int throatDepth(ServerLevel level, BlockPos center, int radius) {
        int step = Math.max(1, radius / 5);
        int result = OceanWhirlpools.MAX_COLUMN_DEPTH;
        for (int[] offset : new int[][] {{0,0},{step,0},{-step,0},{0,step},{0,-step}}) {
            var pos = center.mutable();
            int d = 0;
            while (d < result && water(level, pos.set(center.getX() + offset[0], center.getY() - d,
                    center.getZ() + offset[1]))) d++;
            result = Math.min(result, d);
        }
        return result;
    }

    // Fit the surface without displacing solids or plants. Preserve the deeper fluid column.
    private static double clearFunnelCap(ServerLevel level, BlockPos center, Whirlpool front) {
        int radius = front.radius();
        var pos = center.mutable();
        double cap = front.depth();
        double original = front.depth();
        for (int z = -radius; z <= radius; z++) {
            for (int x = -radius; x <= radius; x++) {
                if (x * x + z * z >= radius * radius) continue;
                int wx = center.getX() + x, wz = center.getZ() + z;
                if (!level.getBlockState(pos.set(wx, center.getY() + 1, wz)).isAir()) return 0;
                double drop = front.drop(wx + 0.5, wz + 0.5);
                for (int cx = 0; cx <= 2; cx++) for (int cz = 0; cz <= 2; cz++)
                    drop = Math.max(drop, front.drop(wx + cx * 0.5, wz + cz * 0.5));
                double fraction = drop / original;
                int needed = (int) Math.ceil(cap * fraction) + 1;
                int available = 0;
                while (available < needed && level.getBlockState(pos.setY(center.getY() - available))
                        .is(net.minecraft.world.level.block.Blocks.WATER)) available++;
                if (available < 1) return 0;
                if (available < needed && fraction > 1e-6)
                    cap = Math.min(cap, (available - 1.0) / fraction);
                if (cap <= 0.15) return 0;
            }
        }
        return cap;
    }

    private static boolean oceanDisk(ServerLevel level, BlockPos center, int radius) {
        for (int ring : new int[] {radius / 2, radius}) {
            for (int i = 0; i < 8; i++) {
                double angle = i * Math.PI / 4;
                var pos = center.offset((int) Math.round(ring * Math.cos(angle)), 0,
                        (int) Math.round(ring * Math.sin(angle)));
                if (!water(level, pos) || !level.getBlockState(pos.above()).isAir()) {
                    return false;
                }
            }
        }
        return true;
    }

    private static State state(ServerLevel level) {
        return WORLDS.computeIfAbsent(level, world -> new State(
                standalone(world)?null:createModel(world.getSeed(), PlanetTerrainDensity.surfaceField(world.getChunkSource().getGenerator()))));
    }

    private static boolean oceanBiome(ServerLevel level, BlockPos pos) {
        return level.getBiome(pos).is(BiomeTags.IS_OCEAN);
    }

    private static boolean openPatch(ServerLevel level, BlockPos pos) {
        if (!water(level, pos) || !oceanBiome(level, pos) || !level.getBlockState(pos.above()).isAir()) {
            return false;
        }
        var column = pos.mutable();
        for (int z = -2; z <= 2; z++) {
            for (int x = -2; x <= 2; x++) {
                column.set(pos.getX() + x, pos.getY(), pos.getZ() + z);
                if (!water(level, column) || !level.getBlockState(column.above()).isAir()) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean water(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && level.getFluidState(pos).is(FluidTags.WATER);
    }

    private record WaterCheck(long tick, Whirlpool whirlpool) {}

    private static final class State {
        private final OceanCirculation model;
        private final OceanWhirlpools whirlpools;
        private final Set<Long> surveys = new HashSet<>();
        private final Map<ServerPlayer, Map<ChunkPos, Long>> sent = new WeakHashMap<>();
        private final Cache<Long, WaterCheck> whirlpoolChecks = CacheBuilder.newBuilder().maximumSize(256).build();
        private boolean preparing;

        private State(OceanCirculation model) {
            this.model = model;
            this.whirlpools = model==null?null:new OceanWhirlpools(model);
        }
    }
}

