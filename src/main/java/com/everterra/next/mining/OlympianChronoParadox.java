package com.everterra.next.mining;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Temporal Paradox: a bounded, voluntary rewind of the caster only. */
public final class OlympianChronoParadox {
    public static final int COST=0, COOLDOWN=600, WINDUP=12;
    private static final int CRONUS=0, HISTORY=100, REWIND=60, SAMPLE_INTERVAL=2;
    private static final double MAX_REWIND=24, SWEEP_RANGE=2.25;
    private static final int MAX_ECHO_TARGETS=24;
    private static final AttachmentType<Long> READY=AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath("everterra_next","chrono_paradox_ready"), Codec.LONG);
    private static final Map<ServerPlayer,ArrayDeque<Memory>> MEMORIES=new WeakHashMap<>();
    private static final Map<ServerPlayer,Cast> CASTS=new WeakHashMap<>();
    private static final Map<ServerPlayer,Echo> ECHOES=new WeakHashMap<>();
    private static final Map<ServerPlayer,Long> REQUEST_LIMIT=new WeakHashMap<>();

    private record Memory(ResourceKey<Level> dimension, long tick, Vec3 point, float health,
                          float yaw, float pitch, boolean safe) {}
    private record Cast(ServerLevel level, ItemStack stack, int slot, long release) {}
    private record Route(Memory anchor,List<Vec3> reversePoints) {}
    private static final class Echo {
        final ServerLevel level;
        final ItemStack stack;
        final int slot;
        final List<Vec3> points;
        final Set<UUID> hit=new HashSet<>();
        long next;
        int index;
        Echo(ServerLevel level,ItemStack stack,int slot,List<Vec3> points,long next){
            this.level=level;this.stack=stack;this.slot=slot;this.points=points;this.next=next;
        }
    }
    private OlympianChronoParadox(){}

    /** The packet deliberately cannot contain a destination, health or damage. */
    public record CastPayload() implements CustomPacketPayload {
        public static final CastPayload INSTANCE=new CastPayload();
        public static final Type<CastPayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","chrono_paradox_cast"));
        public static final StreamCodec<RegistryFriendlyByteBuf,CastPayload> CODEC=StreamCodec.unit(INSTANCE);
        @Override public Type<CastPayload> type(){return TYPE;}
    }

    public static void register(){
        PayloadTypeRegistry.serverboundPlay().register(CastPayload.TYPE,CastPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CastPayload.TYPE,(payload,context)->{if(OlympianWeapons.kind(context.player().getMainHandItem())==3)OlympianWaterLift.cast(context.player());else if(OlympianWeapons.kind(context.player().getMainHandItem())==0)DivineAscendantSystem.cast(context.player(),2);});
        ServerTickEvents.END_SERVER_TICK.register(OlympianChronoParadox::tick);
    }
    private static long clock(ServerPlayer p){return p.level().getServer().overworld().getGameTime();}
    public static long cooldownRemaining(ServerPlayer p){return Math.max(0,p.getAttachedOrElse(READY,0L)-clock(p));}
    public static boolean windingUp(ServerPlayer p){return CASTS.containsKey(p);}
    public static int rememberedSamples(ServerPlayer p){var q=MEMORIES.get(p);return q==null?0:q.size();}

    public static boolean cast(ServerPlayer p){
        if(!eligible(p))return false;
        long now=clock(p);
        if(REQUEST_LIMIT.getOrDefault(p,Long.MIN_VALUE)>now)return false;
        REQUEST_LIMIT.put(p,now+6);
        if(windingUp(p)||ECHOES.containsKey(p))return false;
        ItemStack stack=p.getMainHandItem();
        if(OlympianWeapons.kind(stack)!=CRONUS)return false;
        long cd=cooldownRemaining(p);
        if(cd>0)return fail(p,"Temporal Paradox recharges in "+((cd+19)/20)+"s.");
        Route preview=route(p,now);if(preview==null)return fail(p,"No safe temporal anchor in the last three seconds.");
        OlympianSpellVisualPayload.send(p.level(),p,CRONUS,11,preview.anchor().point(),p.getLookAngle(),2.4f,WINDUP+10);
        OlympianCastPosePayload.send(p,CRONUS,2,26,WINDUP);
        CASTS.put(p,new Cast(p.level(),stack,p.getInventory().getSelectedSlot(),now+WINDUP));
        OlympianSpellVisualPayload.send(p.level(),p,CRONUS,0,p.position(),p.getLookAngle(),2.7f,WINDUP+3);
        sound(p.level(),p.position(),SoundEvents.BEACON_POWER_SELECT,.82f,.66f);
        p.sendOverlayMessage(Component.literal("Temporal Paradox"));
        return true;
    }

    private static boolean eligible(ServerPlayer p){
        return p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&!p.isPassenger()&&!p.isSleeping()
                &&!p.isInWater()&&!p.isInLava();
    }
    private static boolean owns(ServerPlayer p,ServerLevel l,ItemStack stack,int slot){
        return eligible(p)&&p.level()==l&&p.getMainHandItem()==stack
                &&p.getInventory().getSelectedSlot()==slot&&OlympianWeapons.kind(stack)==CRONUS;
    }
    private static void tick(MinecraftServer server){
        for(ServerPlayer p:List.copyOf(server.getPlayerList().getPlayers())){
            long now=clock(p);
            if(!eligible(p)){
                MEMORIES.remove(p);CASTS.remove(p);ECHOES.remove(p);continue;
            }
            if(now%SAMPLE_INTERVAL==0)remember(p,now);
            Cast cast=CASTS.get(p);
            if(cast!=null){
                if(!owns(p,cast.level(),cast.stack(),cast.slot())){
                    CASTS.remove(p);fail(p,"Temporal Paradox cancelled.");
                } else if(now>=cast.release()){
                    CASTS.remove(p);release(p,cast,now);
                }
            }
            Echo echo=ECHOES.get(p);
            if(echo!=null){
                if(!owns(p,echo.level,echo.stack,echo.slot)||now-echo.next>40){
                    ECHOES.remove(p);
                } else if(now>=echo.next){
                    echoPulse(p,echo,now);
                    if(echo.index>=echo.points.size())ECHOES.remove(p);
                }
            }
        }
    }
    private static void remember(ServerPlayer p,long now){
        ServerLevel l=p.level();
        ArrayDeque<Memory> history=MEMORIES.computeIfAbsent(p,ignored->new ArrayDeque<>());
        Memory prev=history.peekLast();
        Vec3 at=p.position();
        // A discontinuity (teleport, lagged position gap, dimension change)
        // invalidates old path rather than making it a shortcut through walls.
        if(prev!=null&&(!prev.dimension().equals(l.dimension())||now-prev.tick()>6
                ||prev.point().distanceToSqr(at)>3.5*3.5))history.clear();
        boolean safe=p.onGround()&&safeLanding(l,p,at);
        history.addLast(new Memory(l.dimension(),now,at,p.getHealth(),p.getYRot(),p.getXRot(),safe));
        while(history.size()>HISTORY/SAMPLE_INTERVAL+1
                ||(!history.isEmpty()&&now-history.peekFirst().tick()>HISTORY))history.removeFirst();
    }

    private static Route route(ServerPlayer p,long now){
        ArrayDeque<Memory> history=MEMORIES.get(p);
        if(history==null||history.isEmpty())return null;
        ServerLevel l=p.level();
        List<Memory> list=List.copyOf(history);
        // Nearest safe frame to the 60-tick lookback; never choose a remote
        // moment outside 2.4–3.6 seconds simply because no safe frame exists.
        List<Memory> candidates=list.stream().filter(m->m.safe()&&m.dimension().equals(l.dimension())
                &&Math.abs((now-m.tick())-REWIND)<=12&&m.point().distanceToSqr(p.position())<=MAX_REWIND*MAX_REWIND)
                .sorted(Comparator.comparingLong(m->Math.abs(now-m.tick()-REWIND))).toList();
        for(Memory anchor:candidates){
            if(!safeLanding(l,p,anchor.point()))continue;
            ArrayList<Vec3> reverse=new ArrayList<>();
            Vec3 prev=p.position();
            reverse.add(prev);
            boolean valid=true;
            for(int i=list.size()-1;i>=0;i--){
                Memory m=list.get(i);
                if(m.tick()<anchor.tick())break;
                Vec3 at=m.point();
                if(!m.dimension().equals(l.dimension())||p.position().distanceToSqr(at)>MAX_REWIND*MAX_REWIND
                        ||prev.distanceToSqr(at)>3.5*3.5||!clearPath(l,p,prev,at)){
                    valid=false;break;
                }
                reverse.add(at);prev=at;
            }
            if(valid&&reverse.size()>=2&&prev.distanceToSqr(anchor.point())<.01)
                return new Route(anchor,List.copyOf(reverse));
        }
        return null;
    }

    private static boolean loaded(ServerLevel l,AABB box){
        return l.getWorldBorder().isWithinBounds(box)
                &&l.hasChunkAt(BlockPos.containing(box.minX,box.minY,box.minZ))
                &&l.hasChunkAt(BlockPos.containing(box.maxX,box.minY,box.maxZ))
                &&l.hasChunkAt(BlockPos.containing(box.minX,box.minY,box.maxZ))
                &&l.hasChunkAt(BlockPos.containing(box.maxX,box.minY,box.minZ));
    }
    private static AABB body(Vec3 at){
        // Standing-sized clearance even for crouching/flying caster: avoid
        // rewinding into a slot that would suffocate the player on standing.
        return new AABB(at.x-.29,at.y+.03,at.z-.29,at.x+.29,at.y+1.82,at.z+.29);
    }
    private static boolean safeLanding(ServerLevel l,ServerPlayer p,Vec3 at){
        AABB playerBox=body(at);
        BlockPos floor=BlockPos.containing(at.x,at.y-.06,at.z),feet=BlockPos.containing(at);
        if(!l.isInWorldBounds(feet)||!l.isInWorldBounds(feet.above())||!loaded(l,playerBox))return false;
        var state=l.getBlockState(floor);
        if(!state.isFaceSturdy(l,floor,Direction.UP)||!state.getFluidState().isEmpty()
                ||state.is(Blocks.MAGMA_BLOCK)||state.is(Blocks.CACTUS)||state.is(Blocks.CAMPFIRE)
                ||state.is(Blocks.SOUL_CAMPFIRE)||state.is(Blocks.POWDER_SNOW)||state.is(Blocks.POINTED_DRIPSTONE)
                ||state.is(Blocks.WITHER_ROSE)||!l.getFluidState(feet).isEmpty()||!l.getFluidState(feet.above()).isEmpty())
            return false;
        // Exclude noncolliding hazards such as fire in the standing volume.
        var legs=l.getBlockState(feet);var head=l.getBlockState(feet.above());
        if(legs.is(Blocks.FIRE)||legs.is(Blocks.SOUL_FIRE)||head.is(Blocks.FIRE)||head.is(Blocks.SOUL_FIRE))return false;
        return l.noCollision(p,playerBox);
    }
    private static boolean clearPath(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){
        // Recheck the actual historical path, not a straight line through a
        // wall. Samples at <=0.25 block avoid crossing thin block collisions.
        int steps=Math.clamp((int)Math.ceil(a.distanceTo(b)/.25),1,16);
        for(int i=1;i<=steps;i++){
            AABB box=body(a.lerp(b,i/(double)steps));
            if(!loaded(l,box)||!l.noCollision(p,box))return false;
        }
        return true;
    }

    private static void release(ServerPlayer p,Cast cast,long now){
        if(!owns(p,cast.level(),cast.stack(),cast.slot())
                ||cooldownRemaining(p)>0)return;
        Route route=route(p,now);
        if(route==null){fail(p,"Temporal anchor obstructed.");return;}
        Memory anchor=route.anchor(); ServerLevel l=cast.level();
        Vec3 before=p.position(),at=anchor.point();
        boolean moved=p.teleportTo(l,at.x,at.y,at.z,Set.of(),anchor.yaw(),anchor.pitch(),false);
        if(!moved){fail(p,"Temporal anchor failed.");return;}
        p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
        // Restore only previously lost health, never absorption, inventory,
        // saturation, XP, world time, status effects, block/events or reputation.
        float returned=Math.min(12.0f,Math.max(0,anchor.health()-p.getHealth()));
        if(returned>0)p.heal(returned);
        p.setAttached(READY,now+COOLDOWN);
        if(!p.isCreative())cast.stack().hurtAndBreak(1,p,InteractionHand.MAIN_HAND);
        p.awardStat(Stats.ITEM_USED.get(cast.stack().getItem()));
        MEMORIES.remove(p); // the teleport itself must not become a new route
        OlympianSpellVisualPayload.send(l,p,CRONUS,3,before,new Vec3(0,1,0),3.4f,16);
        OlympianSpellVisualPayload.send(l,p,CRONUS,3,at,new Vec3(0,1,0),3.7f,20);
        sound(l,at,SoundEvents.BEACON_ACTIVATE,.9f,.64f);
        sound(l,before,SoundEvents.AMETHYST_BLOCK_RESONATE,1f,.75f);
        // The time echoes run backward along the recorded path. Even a
        // stationary caster gets one dramatic origin strike, never infinite hits.
        ArrayList<Vec3> points=new ArrayList<>();
        List<Vec3> path=route.reversePoints();
        int stride=Math.max(1,(path.size()-1)/9);
        for(int i=0;i<path.size();i+=stride){
            Vec3 point=path.get(i);
            if(points.isEmpty()||points.getLast().distanceToSqr(point)>.16)points.add(point);
        }
        if(points.isEmpty()||points.getLast().distanceToSqr(at)>.04)points.add(at);
        ECHOES.put(p,new Echo(l,cast.stack(),cast.slot(),List.copyOf(points),now+1));
        p.sendOverlayMessage(Component.literal("Temporal Paradox · rewind "+((now-anchor.tick())/20.0)+"s · "+Math.round(returned)+" HP restored"));
    }
    private static void echoPulse(ServerPlayer p,Echo echo,long now){
        if(echo.index>=echo.points.size())return;
        Vec3 feet=echo.points.get(echo.index++),center=feet.add(0,1.0,0);
        ServerLevel l=echo.level;echo.next=now+3;
        if(!l.hasChunkAt(BlockPos.containing(center))||p.position().distanceToSqr(feet)>MAX_REWIND*MAX_REWIND)return;
        if(echo.index>1){
            Vec3 from=echo.points.get(echo.index-2).add(0,1.0,0),delta=center.subtract(from);
            double length=delta.length();
            var block=l.clip(new ClipContext(from,center,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if(length>=.25&&length<=24&&block.getType()!=HitResult.Type.BLOCK)
                OlympianSpellVisualPayload.send(l,p,CRONUS,2,from,delta,(float)length,3);
        }
        OlympianSpellVisualPayload.send(l,p,CRONUS,3,feet,new Vec3(0,1,0),2.2f,9);
        for(LivingEntity target:OlympianAbilities.targets(l,p,feet,SWEEP_RANGE)){
            if(echo.hit.size()>=MAX_ECHO_TARGETS)break;
            if(echo.hit.contains(target.getUUID()))continue;
            Vec3 torso=target.position().add(0,target.getBbHeight()*.5,0);
            var block=l.clip(new ClipContext(center,torso,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if(block.getType()==HitResult.Type.BLOCK)continue;
            echo.hit.add(target.getUUID());
            if(target.hurtServer(l,l.damageSources().indirectMagic(p,p),28f)&&target.isAlive())
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,45,1,true,true));
        }
    }
    private static boolean fail(ServerPlayer p,String msg){p.sendOverlayMessage(Component.literal(msg));return false;}
    private static void sound(ServerLevel l,Vec3 at,net.minecraft.sounds.SoundEvent sound,float volume,float pitch){
        l.playSound(null,at.x,at.y,at.z,sound,SoundSource.PLAYERS,volume,pitch);
    }
}