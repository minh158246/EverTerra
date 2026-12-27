package com.everterra.next.mining;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Server-authoritative, finite ordinary ranged attacks for divine caster relics. */
public final class OlympianRangedCombat {
    private static final int CHAOS = 1, ZEUS = 2;
    private static final int MAX_PROJECTILES = 64;
    private static final Map<ServerPlayer, Long> READY = new WeakHashMap<>();
    private static final Map<ServerLevel, ArrayList<Shot>> SHOTS = new WeakHashMap<>();
    private OlympianRangedCombat() {}

    /** No position, target, weapon, damage or cooldown supplied by the client. */
    public record FirePayload() implements CustomPacketPayload {
        public static final FirePayload INSTANCE = new FirePayload();
        public static final Type<FirePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("everterra_next", "olympian_primary_cast"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FirePayload> CODEC = StreamCodec.unit(INSTANCE);
        @Override public Type<FirePayload> type() { return TYPE; }
    }

    private static final class Shot {
        final ServerPlayer owner;
        final ItemStack stack;
        final Vec3 velocity;
        final Vec3 origin;
        final int kind;
        Vec3 pos;
        int life;
        Shot(ServerPlayer owner, ItemStack stack, Vec3 pos, Vec3 velocity, int kind, int life) {
            this.owner = owner; this.stack = stack; this.origin = pos; this.pos = pos;
            this.velocity = velocity; this.kind = kind; this.life = life;
        }
    }

    public static boolean isRanged(ItemStack stack) {
        int kind = OlympianWeapons.kind(stack);
        return kind == CHAOS || kind == ZEUS;
    }

    public static int cooldown(int kind) { return kind == CHAOS ? 14 : 10; }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(FirePayload.TYPE, FirePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(FirePayload.TYPE, (payload, context) -> fire(context.player()));
        ServerTickEvents.END_LEVEL_TICK.register(OlympianRangedCombat::tick);
        AttackEntityCallback.EVENT.register((player, level, hand, entity, result) ->
                isRanged(player.getItemInHand(hand)) ? InteractionResult.FAIL : InteractionResult.PASS);
    }

    /** Also exposed to a server-side test; validation is identical to packet input. */
    public static boolean fire(ServerPlayer player) {
        if (!player.isAlive() || player.isRemoved() || player.isSpectator() || player.isUsingItem()) return false;
        ItemStack stack = player.getMainHandItem();
        int kind = OlympianWeapons.kind(stack);
        if (kind != CHAOS && kind != ZEUS) return false;
        ServerLevel level = player.level();
        long now = level.getGameTime();
        if (READY.getOrDefault(player, Long.MIN_VALUE) > now) return false;
        ArrayList<Shot> shots = SHOTS.computeIfAbsent(level, ignored -> new ArrayList<>());
        if (shots.size() >= MAX_PROJECTILES) return false;
        Vec3 start = player.getEyePosition();
        Vec3 direction = player.getLookAngle().normalize();
        if (!Double.isFinite(direction.x) || !Double.isFinite(direction.y) || !Double.isFinite(direction.z)
                || direction.lengthSqr() < .5 || !level.hasChunkAt(BlockPos.containing(start))) return false;
        double speed = kind == CHAOS ? 1.35 : 2.2;
        shots.add(new Shot(player, stack, start, direction.scale(speed), kind, kind == CHAOS ? 22 : 15));
        READY.put(player, now + cooldown(kind));
        if (!player.isCreative()) stack.hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
        player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        // A short, distinct cast cue; no generic cloud or screen-filling ring.
        if (kind == CHAOS) {
            level.playSound(null, start.x, start.y, start.z, SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, .55f, .72f);
        } else {
            level.playSound(null, start.x, start.y, start.z, SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, .70f, 1.45f);
        }
        return true;
    }

    private static void tick(ServerLevel level) {
        ArrayList<Shot> list = SHOTS.get(level);
        if (list == null) return;
        for (Iterator<Shot> it = list.iterator(); it.hasNext();) {
            Shot shot = it.next();
            if (!step(level, shot)) it.remove();
        }
        if (list.isEmpty()) SHOTS.remove(level);
    }

    private static boolean step(ServerLevel level, Shot shot) {
        ServerPlayer owner = shot.owner;
        if (--shot.life < 0 || !owner.isAlive() || owner.isRemoved() || owner.level() != level
                || owner.getMainHandItem() != shot.stack || !isRanged(shot.stack)
                || owner.isSpectator() || owner.position().distanceToSqr(shot.origin) > 96*96) return false;
        Vec3 from = shot.pos, end = from.add(shot.velocity);
        if (!level.hasChunkAt(BlockPos.containing(from)) || !level.hasChunkAt(BlockPos.containing(end))) return false;
        var block = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        boolean stopped = block.getType() == HitResult.Type.BLOCK;
        if (stopped) end = block.getLocation();
        LivingEntity target = null;
        Vec3 hit = end;
        double nearest = from.distanceToSqr(end) + (stopped ? -1.e-7 : 1.e-8);
        // Swept collision prevents jumping past a target between ticks. Stop at the
        // first solid block, and only examine a small segment of the loaded world.
        AABB segment = new AABB(from, end).inflate(.24);
        for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class, segment,
                e -> e.isPickable() && OlympianAbilities.valid(owner, e))) {
            AABB bounds = candidate.getBoundingBox().inflate(.10);
            var clipped = bounds.contains(from) ? Optional.of(from) : bounds.clip(from, end);
            if (clipped.isEmpty()) continue;
            double distance = from.distanceToSqr(clipped.get());
            if (distance < nearest) {
                nearest = distance; target = candidate; hit = clipped.get();
            }
        }
        double segmentLength = from.distanceTo(hit);
        if (segmentLength >= .25) OlympianSpellVisualPayload.send(level, owner, shot.kind, 4,
                from, hit.subtract(from), (float) segmentLength, 2);
        if (target != null) {
            float damage = shot.kind == CHAOS ? 32f : 20f;if(shot.kind==CHAOS)DivineAscendantSystem.onMelee(owner,1);
            if (target.hurtServer(level, level.damageSources().indirectMagic(owner, owner), damage)
                    && owner.getMainHandItem() == shot.stack && isRanged(shot.stack)) {
                if (shot.kind == CHAOS && target.isAlive())
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,45,0,true,true));
            }
            impact(level, owner, shot.kind, hit, shot.velocity);
            return false;
        }
        if (stopped) {
            impact(level, owner, shot.kind, hit, shot.velocity);
            return false;
        }
        shot.pos = end;
        return true;
    }

    private static void impact(ServerLevel level, ServerPlayer owner, int kind, Vec3 at, Vec3 direction) {
        // Compact geometric impact, not a repeated spell circle or particle burst.
        OlympianSpellVisualPayload.send(level, owner, kind, 5, at, direction, .8f, 8);
        if (kind == CHAOS)
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDER_EYE_DEATH, SoundSource.PLAYERS, .65f, .68f);
        else
            level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, .42f, 1.40f);
    }
}