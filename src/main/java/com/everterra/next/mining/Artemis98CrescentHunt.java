package com.everterra.next.mining;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import java.util.*;
import java.util.function.BiPredicate;

/** Crescent Hunt: native swept projectile collision and a server-side shared cast ledger.
 * All quantities are bounded; no forced chunks, ammo creation, or ordinary arrow passives.
 * Primary travel is measured from actual movement, including a split at roughly 10 blocks.
 */
public final class Artemis98CrescentHunt {
    public static final String TAG="everterra_artemis_z98";
    private static final double BASE_BOW_DAMAGE=7, RANGE=64, SPLIT=9.5, SHOT_SPEED=2.45;
    private static final int WINDUP=9;
    private static final Map<ServerLevel,WorldState> WORLDS=new WeakHashMap<>();
    private static BiPredicate<ServerPlayer,LivingEntity> marked=(p,t)->false;
    private static final long[] COUNTS=new long[6];
    public static long eventCount(int i){return i>=0&&i<COUNTS.length?COUNTS[i]:0;}
    public static void setMarked(BiPredicate<ServerPlayer,LivingEntity> fn){marked=Objects.requireNonNull(fn);}
    private static final class WorldState {
        final Map<UUID,Pending> windups=new HashMap<>();
        final Map<UUID,Shot> shots=new HashMap<>();
    }
    private record Pending(UUID owner,long release,boolean full){}
    private static final class Cast {
        final UUID owner;final boolean full;final Vec3 origin;final Set<UUID> hit=new HashSet<>();
        double budget;
        Cast(UUID owner,boolean full,Vec3 origin){this.owner=owner;this.full=full;this.origin=origin;budget=BASE_BOW_DAMAGE*(2+2*.8)*(full?1.35:1);}
        // Full Moon five projectiles share a single 135% nominal damage budget.
        double weightScale(){return full?(2+2*.8)*1.35/(2+4*.8):1;}
    }
    private static final class Shot {
        final Cast cast;final Arrow arrow;final int variant;final Vec3 initial;final double cost;
        Vec3 previous;double travelled;int ticks,hits;boolean split;UUID target;
        Shot(Cast cast,Arrow arrow,int variant,Vec3 dir,Vec3 center,double travelled){
            this.cast=cast;this.arrow=arrow;this.variant=variant;initial=dir;
            this.travelled=travelled;previous=center;cost=BASE_BOW_DAMAGE*(variant==0?2:.8)*cast.weightScale();split=variant!=0;
        }
    }
    private Artemis98CrescentHunt(){}
    private static WorldState state(ServerLevel l){return WORLDS.computeIfAbsent(l,k->new WorldState());}
    public static void register(){
        Artemis98CrescentPayload.register();Artemis98CrescentSounds.register();
        ServerTickEvents.END_LEVEL_TICK.register(Artemis98CrescentHunt::tick);
        ServerLevelEvents.UNLOAD.register((s,l)->WORLDS.remove(l));
    }
    /** Root owns cooldowns/focus. True only means the server accepted the 9-tick windup. */
    public static boolean cast(ServerPlayer p,boolean full){
        if(!(p.level() instanceof ServerLevel l)||!usable(p))return false;
        var w=state(l);
        if(w.windups.size()>=64||w.shots.size()>240||w.windups.containsKey(p.getUUID()))return false;
        w.windups.put(p.getUUID(),new Pending(p.getUUID(),l.getGameTime()+WINDUP,full));
        Artemis98CrescentSounds.play(l,p.position(),0,.65f);
        Artemis98CrescentPayload.send(l,p,0,0,p.getEyePosition(),p.getLookAngle(),0,full,WINDUP+2);
        COUNTS[0]++;return true;
    }
    private static boolean usable(ServerPlayer p){return p.isAlive()&&!p.isSpectator()&&p.getMainHandItem().is(Moonhunter96.BOW);}
    private static ServerPlayer owner(ServerLevel l,UUID id){
        for(ServerPlayer p:l.players())if(p.getUUID().equals(id)&&p.isAlive()&&!p.isSpectator())return p;
        return null;
    }
    private static void tick(ServerLevel l){
        var w=WORLDS.get(l);if(w==null)return;
        long now=l.getGameTime();
        for(var p:new ArrayList<>(w.windups.values())){
            ServerPlayer caster=owner(l,p.owner());
            if(caster==null||!usable(caster)){
                w.windups.remove(p.owner());
                if(caster!=null)Artemis98CrescentPayload.send(l,caster,4,0,caster.position(),caster.getLookAngle(),0,p.full(),1);
            }else if(now>=p.release()){
                w.windups.remove(p.owner());Vec3 d=caster.getLookAngle().normalize();
                Vec3 origin=caster.getEyePosition().add(d.scale(.35));
                // A wall at the hand must stop the spell; never spawn beyond geometry.
                if(!clear(l,caster,caster.getEyePosition(),origin))continue;
                Cast cast=new Cast(caster.getUUID(),p.full(),origin);
                if(spawn(l,w,caster,cast,0,origin,d,0)!=null){Artemis98CrescentSounds.play(l,origin,1,1);COUNTS[1]++;}
            }
        }
        for(var a:new ArrayList<>(w.shots.values())){
            Arrow arrow=a.arrow;
            ServerPlayer p=owner(l,a.cast.owner);
            if(arrow.isRemoved()||p==null||arrow.getOwner()!=p){w.shots.remove(arrow.getUUID());if(!arrow.isRemoved())arrow.discard();continue;}
            Vec3 pos=arrow.position();a.travelled+=pos.distanceTo(a.previous);a.previous=pos;a.ticks++;
            if(a.travelled>=RANGE||a.ticks>80||a.cast.budget<=.001||!l.hasChunkAt(BlockPos.containing(pos.add(arrow.getDeltaMovement())))){
                w.shots.remove(arrow.getUUID());arrow.discard();continue;
            }
            if(a.ticks%8==4&&(a.variant==0||Math.abs(a.variant)==1&&a.ticks==4))Artemis98CrescentSounds.play(l,pos,4,.30f);
            Vec3 d=arrow.getDeltaMovement().normalize();if(d.lengthSqr()<.01)d=a.initial;
            if(!a.split&&a.travelled>=SPLIT){
                a.split=true;COUNTS[2]++;
                Artemis98CrescentSounds.play(l,pos,2,.9f);
                Artemis98CrescentPayload.send(l,p,2,arrow.getId(),pos,d,0,a.cast.full,15);
                int spread=a.cast.full?2:1;
                Vec3 side=side(d);
                // Fan branches physically begin at the parent's current location and move outward.
                for(int i=-spread;i<=spread;i++)if(i!=0&&w.shots.size()<256){
                    double angle=.31*Math.abs(i);
                    Vec3 fan=d.scale(Math.cos(angle)).add(side.scale(Math.signum(i)*Math.sin(angle))).normalize();
                    spawn(l,w,p,a.cast,i,pos,fan,a.travelled);
                }
            }
            if(a.variant!=0&&a.ticks>=3){
                LivingEntity t=target(l,a.target);
                if(t==null||!canHit(p,a.cast,t)||!clear(l,p,pos,aim(t))||t.position().distanceToSqr(pos)>16*16||a.ticks%4==0){
                    t=choose(l,p,a.cast,pos,d);a.target=t==null?null:t.getUUID();
                }
                if(t!=null){
                    Vec3 wanted=aim(t).subtract(pos).normalize();d=turn(d,wanted,.19);
                }
            }
            // Bounded curved steering. Native arrow still performs real block/entity sweeps.
            double speed=Math.min(RANGE-a.travelled,a.variant==0?SHOT_SPEED:2.10);
            if(speed<.01||!l.hasChunkAt(BlockPos.containing(pos.add(d.scale(speed))))){w.shots.remove(arrow.getUUID());arrow.discard();continue;}
            Vec3 velocity=d.scale(speed);if(velocity.distanceToSqr(arrow.getDeltaMovement())>.0064)arrow.needsSync=true;arrow.setDeltaMovement(velocity);
        }
        if(w.shots.isEmpty()&&w.windups.isEmpty())WORLDS.remove(l);
    }
    private static Shot spawn(ServerLevel l,WorldState w,ServerPlayer p,Cast cast,int variant,Vec3 pos,Vec3 d,double path){
        if(w.shots.size()>=256||!l.hasChunkAt(BlockPos.containing(pos)))return null;
        Arrow arrow=new Arrow(EntityTypes.ARROW,l);arrow.setOwner(p);arrow.setPos(pos);arrow.setNoGravity(true);
        arrow.pickup=AbstractArrow.Pickup.DISALLOWED;arrow.setBaseDamage(0);arrow.setCritArrow(false);arrow.addTag(TAG);
        arrow.shoot(d.x,d.y,d.z,(float)(variant==0?SHOT_SPEED:2.10),0);
        Shot s=new Shot(cast,arrow,variant,d,pos,path);w.shots.put(arrow.getUUID(),s);
        if(!l.addFreshEntity(arrow)){w.shots.remove(arrow.getUUID());return null;}
        Artemis98CrescentPayload.send(l,p,1,arrow.getId(),pos,d,variant,cast.full,88);COUNTS[3]++;
        return s;
    }
    private static Vec3 aim(LivingEntity t){return t.position().add(0,t.getBbHeight()*.60,0);}
    private static LivingEntity target(ServerLevel l,UUID id){
        if(id==null)return null;
        var t=l.getEntity(id);return t instanceof LivingEntity living?living:null;
    }
    private static boolean clear(ServerLevel l,ServerPlayer p,Vec3 from,Vec3 to){
        if(!l.hasChunkAt(BlockPos.containing(from))||!l.hasChunkAt(BlockPos.containing(to)))return false;
        return l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    private static boolean hostile(ServerPlayer p,LivingEntity t){
        if(!OlympianAbilities.valid(p,t))return false;
        return t instanceof Enemy||t instanceof Player||t instanceof Mob m&&m.getTarget()==p||marked.test(p,t);
    }
    private static boolean canHit(ServerPlayer p,Cast c,LivingEntity t){
        return hostile(p,t)&&!c.hit.contains(t.getUUID())&&c.budget>.001;
    }
    private static LivingEntity choose(ServerLevel l,ServerPlayer p,Cast c,Vec3 pos,Vec3 d){
        var candidates=l.getEntitiesOfClass(LivingEntity.class,new AABB(pos,pos).inflate(14),t->canHit(p,c,t)&&aim(t).distanceToSqr(pos)<=14*14
            &&d.dot(aim(t).subtract(pos).normalize())>-.12
            &&(!(t instanceof Player)||marked.test(p,t)));
        return candidates.stream().sorted(Comparator.comparingInt((LivingEntity t)->marked.test(p,t)?0:1)
            .thenComparingDouble(t->t.distanceToSqr(pos)).thenComparingInt(Entity::getId)).limit(12).filter(t->clear(l,p,pos,aim(t))).findFirst().orElse(null);
    }
    private static Vec3 side(Vec3 d){
        Vec3 s=d.cross(new Vec3(0,1,0));return s.lengthSqr()<.01?new Vec3(1,0,0):s.normalize();
    }
    static Vec3 turn(Vec3 from,Vec3 to,double limit){
        double a=Math.acos(Math.clamp(from.dot(to),-1,1));
        if(a<limit||a<.0001)return to;
        Vec3 tangent=to.subtract(from.scale(from.dot(to))).normalize();
        if(tangent.lengthSqr()<.01)tangent=side(from);
        return from.scale(Math.cos(limit)).add(tangent.scale(Math.sin(limit))).normalize();
    }
    public static boolean tagged(AbstractArrow a){return a.entityTags().contains(TAG);}
    private static Shot shot(AbstractArrow a){return a.level() instanceof ServerLevel l&&WORLDS.containsKey(l)?WORLDS.get(l).shots.get(a.getUUID()):null;}
    /** Native Arrow.canHitEntity tail. Previously damaged targets are ignored, not hit again. */
    public static boolean shouldHit(AbstractArrow a,Entity e){
        if(!(a.level() instanceof ServerLevel l)||!tagged(a))return true;
        Shot s=shot(a);if(s==null||!(e instanceof LivingEntity t))return false;
        ServerPlayer p=owner(l,s.cast.owner);
        return p!=null&&canHit(p,s.cast,t);
    }
    /** Native collision callback; returns true to suppress ordinary arrow attack logic. */
    public static boolean hit(AbstractArrow a,EntityHitResult result){
        if(!(a.level() instanceof ServerLevel l)||!tagged(a))return false;
        Shot s=shot(a);if(s==null){a.discard();return true;}
        ServerPlayer p=owner(l,s.cast.owner);
        if(s.travelled+result.getLocation().distanceTo(s.previous)>RANGE+.01){WORLDS.get(l).shots.remove(a.getUUID());a.discard();return true;}
        if(p==null||a.getOwner()!=p||!(result.getEntity() instanceof LivingEntity t)||!canHit(p,s.cast,t))return true;
        // Shared reservation stops overlapping siblings even when hurt hooks call one another.
        s.cast.hit.add(t.getUUID());
        double raw=Math.min(s.cast.budget,s.cost*(s.hits==0?1:.40));
        s.hits++;
        s.cast.budget-=raw;
        float damage=(float)(raw*(marked.test(p,t)?1.12:1));
        if(t.hurtServer(l,l.damageSources().arrow(a,p),damage))COUNTS[4]++;
        Vec3 d=a.getDeltaMovement().normalize(),at=result.getLocation();
        Artemis98CrescentPayload.send(l,p,3,a.getId(),at,d,s.variant,s.cast.full,12);
        Artemis98CrescentSounds.play(l,at,3,.75f);
        if(!s.cast.full||s.hits>=2||s.cast.budget<=.001){WORLDS.get(l).shots.remove(a.getUUID());a.discard();}
        return true;
    }
    public static boolean block(AbstractArrow a,BlockHitResult result){
        if(!(a.level() instanceof ServerLevel l)||!tagged(a))return false;
        Shot s=shot(a);if(s!=null){
            ServerPlayer p=owner(l,s.cast.owner);if(p!=null){
                Artemis98CrescentPayload.send(l,p,3,a.getId(),result.getLocation(),a.getDeltaMovement().normalize(),s.variant,s.cast.full,12);
                Artemis98CrescentSounds.play(l,result.getLocation(),3,.55f);
            }
            WORLDS.get(l).shots.remove(a.getUUID());COUNTS[5]++;
        }
        a.discard();return true;
    }
    /** Deliberately discard stray saved skill arrows after restart or unloaded state. */
    public static void prune(AbstractArrow a){if(a.level() instanceof ServerLevel&&tagged(a)&&shot(a)==null)a.discard();}
}