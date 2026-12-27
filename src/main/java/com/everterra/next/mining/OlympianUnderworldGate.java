package com.everterra.next.mining;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * The Bident's voluntary, paired Underworld passage. No obsidian, portals,
 * permanent blocks, indefinite chunk tickets or global time changes.
 */
public final class OlympianUnderworldGate {
    private static final int HADES = 4, CHARGE_COST = 2, LIFETIME = 600;
    private static final double ENTER_RADIUS = 1.20;
    private static final Map<ServerPlayer, Outbound> OUTBOUND = new WeakHashMap<>();
    private static final Map<ServerPlayer, Boolean> RETURN_ARMED = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> RETRY = new WeakHashMap<>();
    private static final Map<ServerPlayer, Long> OPEN_RETRY = new WeakHashMap<>();

    /** This player attachment survives world saves, logout and dimension changes. */
    public record ReturnAnchor(GlobalPos origin, GlobalPos gate) {
        static final Codec<ReturnAnchor> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                GlobalPos.CODEC.fieldOf("origin").forGetter(ReturnAnchor::origin),
                GlobalPos.CODEC.fieldOf("gate").forGetter(ReturnAnchor::gate)
        ).apply(instance, ReturnAnchor::new));
    }
    private static final AttachmentType<ReturnAnchor> RETURN = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath("everterra_next", "underworld_return_anchor"), ReturnAnchor.CODEC);

    private static final class Outbound {
        final GlobalPos origin;
        final GlobalPos destination;
        final Vec3 normal;
        final long expires;
        boolean armed;
        Outbound(GlobalPos origin, GlobalPos destination, Vec3 normal, long expires) {
            this.origin = origin; this.destination = destination; this.normal = normal; this.expires = expires;
        }
    }
    private OlympianUnderworldGate() {}

    public static void register() { ServerTickEvents.END_SERVER_TICK.register(OlympianUnderworldGate::tick); }

    public static boolean hasReturnAnchor(ServerPlayer player) { return player.hasAttached(RETURN); }
    public static Optional<GlobalPos> pendingEntrance(ServerPlayer player) {
        Outbound gate = OUTBOUND.get(player);
        return gate == null ? Optional.empty() : Optional.of(gate.origin);
    }
    public static Optional<GlobalPos> pendingDestination(ServerPlayer player) {
        Outbound gate = OUTBOUND.get(player);
        return gate == null ? Optional.empty() : Optional.of(gate.destination);
    }
    public static Optional<ReturnAnchor> returnAnchor(ServerPlayer player) {
        return Optional.ofNullable(player.getAttached(RETURN));
    }

    /**
     * Called only from deliberate Bident use or its dedicated skill key.
     */
    public static boolean open(ServerLevel level, ServerPlayer player, ItemStack stack) {
        if (player.level() != level || !player.isAlive()
                || player.isRemoved() || player.isSpectator() || player.isPassenger()
                || OlympianWeapons.kind(stack) != HADES) return false;

        ReturnAnchor existing = player.getAttached(RETURN);
        // A return right is never lost to timeout, logout, other dimension travel,
        // or moving far from the original return gate. Relocate it for free.
        if (existing != null) {
            BlockPos gate = nearEntrance(level, player);
            if (gate == null) return fail(player, "Find clear, solid ground to restore your return gate.");
            player.setAttached(RETURN, new ReturnAnchor(existing.origin(), global(level, gate)));
            RETURN_ARMED.put(player, false);
            RETRY.remove(player);
            visual(level, player, gate, normal(player));
            LegendarySounds.play(level,Vec3.atBottomCenterOf(gate),"hades.underworld_gate.restore",.9f);
            player.sendOverlayMessage(Component.literal("Return Gate restored. Release sneak, then crouch inside it."));
            return true;
        }
        if (level.dimension().equals(Level.NETHER))
            return fail(player, "The Bident needs an outer-world origin before opening the Underworld.");
        if (OUTBOUND.containsKey(player)) return fail(player, "A gate is already open. Release sneak, then crouch inside it.");
        long now = level.getGameTime();
        if (OPEN_RETRY.getOrDefault(player, Long.MIN_VALUE) > now) return false;
        OPEN_RETRY.put(player, now + 20);
        BlockPos portal = nearEntrance(level, player);
        if (portal == null) return fail(player, "No clear, safe ground for the Underworld Gate.");
        GlobalPos destination = resolveDestination(level, player);
        if (destination == null) return fail(player, "No safe landing found in the corresponding Underworld chunk.");

        Outbound gate = new Outbound(global(level, portal), destination, normal(player), now + LIFETIME);
        OUTBOUND.put(player, gate);
        visual(level, player, portal, gate.normal);
        LegendarySounds.play(level,Vec3.atBottomCenterOf(portal),"hades.underworld_gate.open",1.1f);
        player.sendOverlayMessage(Component.literal("Underworld Gate opened for 30s. Release sneak, then crouch inside it."));
        return true;
    }

    // The resolver is intentionally separate so the future stacked-world
    // Underworld can replace this mapping without changing entry/return logic.
    private static GlobalPos resolveDestination(ServerLevel source, ServerPlayer player) {
        ServerLevel nether = source.getServer().getLevel(Level.NETHER);
        if (nether == null) return null;
        BlockPos scaled = BlockPos.containing(player.getX() / 8.0, 64, player.getZ() / 8.0);
        if (!nether.getWorldBorder().isWithinBounds(scaled)) return null;
        // Exactly one canonical portal-mapped chunk. Never force a region,
        // generate candidate chunks in a loop, or keep the Nether loaded.
        if (!loadAnchorChunk(nether, scaled)) return null;
        BlockPos landing = findInChunk(nether, player, scaled, 56, true);
        return landing == null ? null : global(nether, landing);
    }
    private static boolean loadAnchorChunk(ServerLevel level, BlockPos center) {
        if (!level.getWorldBorder().isWithinBounds(center)) return false;
        try {
            return level.getChunkSource().getChunk(center.getX() >> 4, center.getZ() >> 4, ChunkStatus.FULL, true) != null;
        } catch (RuntimeException failure) {
            return false;
        }
    }

    private static BlockPos nearEntrance(ServerLevel level, ServerPlayer player) {
        Vec3 aimed = OlympianAbilities.aim(level, player, 6);
        BlockPos nearAim = BlockPos.containing(aimed);
        BlockPos candidate = findLocal(level, player, nearAim, 2, 3);
        return candidate != null && Vec3.atBottomCenterOf(candidate).distanceToSqr(player.position()) <= 8*8
                ? candidate : findLocal(level, player, player.blockPosition(), 2, 3);
    }
    private static BlockPos findLocal(ServerLevel level, ServerPlayer player, BlockPos center, int radius, int vertical) {
        for (int r=0; r<=radius; r++) for (int dx=-r; dx<=r; dx++) for (int dz=-r; dz<=r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            for (int y=0; y<=vertical; y++) {
                BlockPos high = center.offset(dx, y, dz);
                if (safe(level, player, high)) return high;
                if (y != 0) {
                    BlockPos low = center.offset(dx, -y, dz);
                    if (safe(level, player, low)) return low;
                }
            }
        }
        return null;
    }
    private static BlockPos findInChunk(ServerLevel level, ServerPlayer player, BlockPos center, int vertical, boolean nether) {
        int x0 = (center.getX() >> 4) << 4, z0 = (center.getZ() >> 4) << 4;
        int min = level.getMinY() + 1, max = level.getMaxY() - 2;
        if (nether) { min = Math.max(min, 8); max = Math.min(max, 118); }
        // Prefer the canonical column and altitude, but search the entire
        // already loaded 16x16 target chunk for a legitimate landing.
        for (int dy=0; dy<=vertical; dy++) {
            for (int side=0; side<2; side++) {
                if (dy == 0 && side == 1) continue;
                int y = center.getY() + (side == 0 ? dy : -dy);
                if (y < min || y > max) continue;
                for (int r=0; r<16; r++) for(int dx=-r; dx<=r; dx++) for(int dz=-r; dz<=r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int x = center.getX() + dx, z = center.getZ() + dz;
                    if (x < x0 || x > x0+15 || z < z0 || z > z0+15) continue;
                    BlockPos pos = new BlockPos(x, y, z);
                    if (safe(level, player, pos)) return pos;
                }
            }
        }
        return null;
    }
    private static boolean safe(ServerLevel level, ServerPlayer player, BlockPos p) {
        if (!level.isInWorldBounds(p) || !level.isInWorldBounds(p.above()) || !level.isInWorldBounds(p.below())
                || !level.getWorldBorder().isWithinBounds(p)
                || level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4) == null) return false;
        var feet = level.getBlockState(p);
        var head = level.getBlockState(p.above());
        var floor = level.getBlockState(p.below());
        if (!feet.isAir() || !head.isAir() || !feet.getFluidState().isEmpty() || !head.getFluidState().isEmpty()
                || !floor.getFluidState().isEmpty()
                || floor.is(Blocks.MAGMA_BLOCK) || floor.is(Blocks.CACTUS) || floor.is(Blocks.CAMPFIRE)
                || floor.is(Blocks.SOUL_CAMPFIRE) || floor.is(Blocks.POINTED_DRIPSTONE)
                || floor.is(Blocks.POWDER_SNOW) || floor.is(Blocks.WITHER_ROSE)
                || !floor.isFaceSturdy(level, p.below(), Direction.UP)) return false;
        double x=p.getX()+.5, z=p.getZ()+.5, y=p.getY();
        AABB box = new AABB(x-.31,y,z-.31,x+.31,y+1.86,z+.31);
        return level.getWorldBorder().isWithinBounds(box) && level.noCollision(player, box);
    }

    private static void tick(MinecraftServer server) {
        // Use a snapshot; cross-dimensional teleports can alter level player lists.
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            if (!player.isAlive() || player.isRemoved() || player.isSpectator() || player.isPassenger()) continue;
            ServerLevel level = player.level();
            long now = level.getGameTime();
            ReturnAnchor anchor = player.getAttached(RETURN);
            if (anchor != null) {
                if (!player.isShiftKeyDown()) RETURN_ARMED.put(player, true);
                if (anchor.gate().dimension().equals(level.dimension())) {
                    if (now%10 == 0 && near(player, anchor.gate().pos(), 64))
                        visual(level, player, anchor.gate().pos(), new Vec3(0,0,1));
                    if (Boolean.TRUE.equals(RETURN_ARMED.get(player)) && player.isShiftKeyDown()
                            && near(player, anchor.gate().pos(), ENTER_RADIUS)
                            && RETRY.getOrDefault(player, Long.MIN_VALUE)<=now) {
                        RETRY.put(player, now + 40);
                        returnThrough(server, player, anchor);
                    }
                }
                continue;
            }
            Outbound gate = OUTBOUND.get(player);
            if (gate == null) continue;
            if (!gate.origin.dimension().equals(level.dimension()) || now >= gate.expires) {
                OUTBOUND.remove(player);
                continue;
            }
            if (!player.isShiftKeyDown()) gate.armed = true;
            if (now%10==0) visual(level, player, gate.origin.pos(), gate.normal);
            if (gate.armed && player.isShiftKeyDown() && near(player,gate.origin.pos(),ENTER_RADIUS)) {
                enter(server, player, gate);
            }
        }
    }

    private static void enter(MinecraftServer server, ServerPlayer player, Outbound gate) {
        ServerLevel destination = server.getLevel(gate.destination.dimension());
        ServerLevel from = player.level();
        BlockPos origin = gate.origin.pos();
        BlockPos requested = gate.destination.pos();
        if (!safe(from, player, origin)) { gate.armed=false; fail(player,"The opening is obstructed."); return; }
        if (destination == null || !loadAnchorChunk(destination, requested)) {
            gate.armed=false; fail(player,"The Underworld landing is unavailable. Release sneak to retry."); return;
        }
        BlockPos landing = safe(destination,player,requested) ? requested : findInChunk(destination,player,requested,20,true);
        if (landing == null) { gate.armed=false; fail(player,"The landing became unsafe. Release sneak to retry."); return; }
        // Persist return information BEFORE teleport. Clear it only if travel fails.
        ReturnAnchor anchor = new ReturnAnchor(global(from,origin),global(destination,landing));
        player.setAttached(RETURN, anchor);
        RETURN_ARMED.put(player,false);
        if (travel(player,destination,landing)) {
            OUTBOUND.remove(player);
            visual(destination,player,landing,new Vec3(0,0,1));
            LegendarySounds.play(from,Vec3.atBottomCenterOf(origin),"hades.underworld_gate.depart",.85f);
            LegendarySounds.play(destination,Vec3.atBottomCenterOf(landing),"hades.underworld_gate.arrive",.95f);
            player.sendOverlayMessage(Component.literal("Return Gate is permanent until used. Release sneak, then crouch inside it to return."));
        } else {
            player.removeAttached(RETURN);
            RETURN_ARMED.remove(player);
            gate.armed=false;
            fail(player,"Travel failed; the opening remains available.");
        }
    }

    private static void returnThrough(MinecraftServer server, ServerPlayer player, ReturnAnchor anchor) {
        ServerLevel destination = server.getLevel(anchor.origin().dimension());
        BlockPos origin = anchor.origin().pos(), landing = null;
        // The ONLY additional known chunk we may load is the saved, previously
        // visited origin. This is an explicit return by crouching, not preloading.
        if (destination != null && loadAnchorChunk(destination,origin)) {
            landing = safe(destination,player,origin) ? origin : findInChunk(destination,player,origin,32,false);
        }
        boolean fallback = landing == null;
        if (fallback) {
            // If the original location was destroyed, the world's existing
            // known spawn is a safe fallback, never an arbitrarily chosen chunk.
            destination = server.overworld();
            BlockPos spawn = destination.getWorldBorderAdjustedRespawnData(destination.getRespawnData()).pos();
            if (loadAnchorChunk(destination,spawn)) {
                landing = safe(destination,player,spawn) ? spawn : findInChunk(destination,player,spawn,32,false);
            }
        }
        if (landing == null || !travel(player,destination,landing)) {
            RETURN_ARMED.put(player,false);
            fail(player,"No safe return landing yet. Your return anchor is preserved; release sneak and retry.");
            return;
        }
        player.removeAttached(RETURN);
        RETURN_ARMED.remove(player);
        RETRY.remove(player);
        LegendarySounds.play(destination,Vec3.atBottomCenterOf(landing),"hades.underworld_gate.return",.95f);
        visual(destination,player,landing,new Vec3(0,0,1));
        player.sendOverlayMessage(Component.literal(fallback ? "Original landing blocked; returned to a safe world spawn." : "Returned through the Underworld Gate."));
    }

    private static boolean travel(ServerPlayer player, ServerLevel destination, BlockPos pos) {
        if (destination == null || !safe(destination,player,pos)) return false;
        Vec3 at=Vec3.atBottomCenterOf(pos);
        boolean moved=player.teleportTo(destination,at.x,at.y,at.z,Set.of(),player.getYRot(),player.getXRot(),false);
        if (moved) { player.setDeltaMovement(Vec3.ZERO); player.resetFallDistance(); }
        return moved;
    }
    private static boolean near(ServerPlayer player, BlockPos pos, double radius) {
        return player.position().distanceToSqr(Vec3.atBottomCenterOf(pos)) <= radius*radius;
    }
    private static GlobalPos global(ServerLevel level, BlockPos p) { return new GlobalPos(level.dimension(),p.immutable()); }
    private static Vec3 normal(ServerPlayer p) {
        Vec3 look = p.getLookAngle();
        Vec3 flat = new Vec3(look.x,0,look.z);
        return flat.lengthSqr()>.001 ? flat.normalize() : new Vec3(0,0,1);
    }
    private static boolean fail(ServerPlayer player,String message) {
        player.sendOverlayMessage(Component.literal(message));
        return false;
    }
    private static void visual(ServerLevel level,ServerPlayer player,BlockPos pos,Vec3 direction) {
        OlympianSpellVisualPayload.send(level,player,HADES,6,Vec3.atBottomCenterOf(pos),direction,1.15f,24);
    }

}