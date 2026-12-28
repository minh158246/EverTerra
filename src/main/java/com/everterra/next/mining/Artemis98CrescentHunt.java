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

/** Crescent Hunt: one native moonlight shot, one concentrated terminal burst.
 * Budget, range, loaded chunks, visibility and entity damage are server authoritative.
 * No child arrows, additional ammunition, ordinary arrow passives or block damage.
 */
public final class Artemis98CrescentHunt {
    public static final String TAG="everterra_artemis_z98";
    private static final double BASE_BOW_DAMAGE=18, RANGE=80, SHOT_SPEED=2.32;
    public static final int WINDUP=22, DRAW_TICKS=18;
    private static final Map<ServerLevel,WorldState> WORLDS=new WeakHashMap<>();
    private static BiPredicate<ServerPlayer,LivingEntity> marked=(p,t)->false;
    // accepted, released, bursts, spawned, damaged, block impacts.
    private static final long[] COUNTS=new long[6];
    public static long eventCount(int i){return i>=0&&i<COUNTS.length?COUNTS[i]:0;}
    public static void setMarked(BiPredicate<ServerPlayer,LivingEntity> fn){marked=Objects.requireNonNull(fn);}
    private static final class WorldState {
        final Map<UUID,Pending> windups=new HashMap<>();
        final Map<UUID,Shot> shots=new HashMap<>();
    }
    private record Pending(UUID owner,long release,boolean full){}
    private static final class Shot {
        final UUID owner;final Arrow arrow;final boolean full;Vec3 direction;
        Vec3 previous;double travelled;int ticks;
        Shot(UUID owner,Arrow arrow,boolean full,Vec3 direction,Vec3 origin){
            this.owner=owner;this.arrow=arrow;this.full=full;this.direction=direction;previous=origin;
        }
        double budget(){return BASE_BOW_DAMAGE*3.6*(full?1.35:1);}
        double radius(){return full?4.4:3.4;}
    }
    private Artemis98CrescentHunt(){}
    private static WorldState state(ServerLevel l){return WORLDS.computeIfAbsent(l,k->new WorldState());}
    public static void register(){
        Artemis98CrescentPayload.register();Artemis98CrescentSounds.register();
        ServerTickEvents.END_LEVEL_TICK.register(Artemis98CrescentHunt::tick);
        ServerLevelEvents.UNLOAD.register((s,l)->WORLDS.remove(l));
    }
    /** Root owns cooldown and Focus; true means a server-accepted 22-tick cast. */
    public static boolean cast(ServerPlayer p,boolean full){
        if(!(p.level() instanceof ServerLevel l)||!usable(p)||!clear(l,p,p.getEyePosition(),muzzle(p,1)))return false;
        WorldState w=state(l);
        if(w.windups.size()>=64||w.shots.size()>=64||w.windups.containsKey(p.getUUID()))return false;
        w.windups.put(p.getUUID(),new Pending(p.getUUID(),l.getGameTime()+WINDUP,full));
        Artemis98CrescentSounds.play(l,p.position(),0,.88f);
        Artemis98CrescentPayload.send(l,p,0,0,muzzle(p,1),p.getLookAngle(),0,full,WINDUP+2);
        COUNTS[0]++;return true;
    }
    /** True bow-side launch, shared by the native pose and server sweep. */
    public static Vec3 muzzle(LivingEntity p,float partial){
        Vec3 f=p.getLookAngle().normalize(),side=side(f),up=side.cross(f).normalize();
        double sign=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
        return p.getEyePosition(partial).add(f.scale(1.1)).add(side.scale(sign*.39)).add(up.scale(-.23));
    }
    private static boolean usable(ServerPlayer p){return p.isAlive()&&!p.isSpectator()&&p.getMainHandItem().is(Moonhunter96.BOW);}
    private static ServerPlayer owner(ServerLevel l,UUID id){
        for(ServerPlayer p:l.players())if(p.getUUID().equals(id)&&p.isAlive()&&!p.isSpectator())return p;
        return null;
    }
    private static void cancel(ServerLevel l,ServerPlayer p,boolean full){
        if(p!=null)Artemis98CrescentPayload.send(l,p,4,0,p.position(),p.getLookAngle(),0,full,1);
    }
    private static void tick(ServerLevel l){
        WorldState w=WORLDS.get(l);if(w==null)return;
        long now=l.getGameTime();
        for(Pending pending:new ArrayList<>(w.windups.values())){
            ServerPlayer p=owner(l,pending.owner());
            if(p==null||!usable(p)||p.isUsingItem()){
                w.windups.remove(pending.owner());cancel(l,p,pending.full());
            }else if(now>=pending.release()){
                w.windups.remove(pending.owner());
                Vec3 origin=muzzle(p,1),look=p.getLookAngle().normalize();
                // A single fixed correction brings the nocked arrow onto the aimed lane;
                // no automatic target acquisition or steering afterward.
                Vec3 direction=p.getEyePosition().add(look.scale(20)).subtract(origin).normalize();
                if(!clear(l,p,p.getEyePosition(),origin)||w.shots.size()>=64){cancel(l,p,pending.full());continue;}
                Arrow arrow=new Arrow(EntityTypes.ARROW,l);arrow.setOwner(p);arrow.setPos(origin);arrow.setNoGravity(true);
                arrow.pickup=AbstractArrow.Pickup.DISALLOWED;arrow.setBaseDamage(0);arrow.setCritArrow(false);arrow.addTag(TAG);
                arrow.shoot(direction.x,direction.y,direction.z,(float)SHOT_SPEED,0);
                Shot shot=new Shot(p.getUUID(),arrow,pending.full(),direction,origin);w.shots.put(arrow.getUUID(),shot);
                if(!l.addFreshEntity(arrow)){w.shots.remove(arrow.getUUID());cancel(l,p,pending.full());continue;}
                Artemis98CrescentSounds.play(l,origin,1,1.0f);
                Artemis98CrescentPayload.send(l,p,1,arrow.getId(),origin,direction,0,pending.full(),60);
                // Same event origin as the live arrow, for the restrained muzzle flash.
                Artemis98CrescentPayload.send(l,p,2,arrow.getId(),origin,direction,0,pending.full(),7);
                COUNTS[1]++;COUNTS[3]++;
            }
        }
        for(Shot s:new ArrayList<>(w.shots.values())){
            Arrow arrow=s.arrow;ServerPlayer p=owner(l,s.owner);
            if(arrow.isRemoved()||p==null||arrow.getOwner()!=p){w.shots.remove(arrow.getUUID());if(!arrow.isRemoved())arrow.discard();continue;}
            Vec3 pos=arrow.position();s.travelled+=pos.distanceTo(s.previous);s.previous=pos;s.ticks++;
            double speed=Math.min(RANGE-s.travelled,SHOT_SPEED);
            if(speed<.01||s.ticks>60||!loaded(l,pos.add(s.direction.scale(speed)))){
                w.shots.remove(arrow.getUUID());arrow.discard();continue;
            }
            if(s.ticks==6||s.ticks==15)Artemis98CrescentSounds.play(l,pos,4,.32f);
            LivingEntity target=ArtemisTargets.acquire(l,p,pos,s.direction,Math.min(36,RANGE-s.travelled),.60);
            if(target!=null){s.direction=Artemis100ArrowHoming.steer(s.direction,ArtemisTargets.aim(target).subtract(pos).normalize(),.30);}
            Vec3 velocity=s.direction.scale(speed);
            if(!ArtemisTargets.loaded(l,pos,pos.add(velocity))){w.shots.remove(arrow.getUUID());arrow.discard();continue;}
            if(velocity.distanceToSqr(arrow.getDeltaMovement())>.0064)arrow.needsSync=true;
            arrow.setDeltaMovement(velocity);
        }
        if(w.shots.isEmpty()&&w.windups.isEmpty())WORLDS.remove(l);
    }
    private static boolean loaded(ServerLevel l,Vec3 v){
        BlockPos at=BlockPos.containing(v);
        return l.isInWorldBounds(at)&&l.hasChunkAt(at)&&l.getWorldBorder().isWithinBounds(at);
    }
    private static boolean clear(ServerLevel l,ServerPlayer p,Vec3 from,Vec3 to){
        return loaded(l,from)&&loaded(l,to)&&l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    private static Vec3 aim(LivingEntity t){return t.position().add(0,t.getBbHeight()*.60,0);}
    private static boolean hostile(ServerPlayer p,LivingEntity t){
        return ArtemisTargets.valid(p,t);
    }
    private static Vec3 side(Vec3 d){
        Vec3 s=d.cross(new Vec3(0,1,0));return s.lengthSqr()<.01?new Vec3(1,0,0):s.normalize();
    }
    public static boolean tagged(AbstractArrow a){return a.entityTags().contains(TAG);}
    private static Shot shot(AbstractArrow a){return a.level() instanceof ServerLevel l&&WORLDS.containsKey(l)?WORLDS.get(l).shots.get(a.getUUID()):null;}
    /** Native Arrow.canHitEntity tail: only eligible hostiles cause the burst. */
    public static boolean shouldHit(AbstractArrow a,Entity e){
        if(!(a.level() instanceof ServerLevel l)||!tagged(a))return true;
        Shot s=shot(a);if(s==null||!(e instanceof LivingEntity t))return false;
        ServerPlayer p=owner(l,s.owner);return p!=null&&hostile(p,t);
    }
    private static void damage(ServerLevel l,ServerPlayer p,Shot s,LivingEntity t,double raw){
        if(raw>0&&t.hurtServer(l,l.damageSources().arrow(s.arrow,p),(float)(raw*(marked.test(p,t)?1.12:1))))COUNTS[4]++;
    }
    /** Single native collision => one visual and one bounded, LOS-checked damage bloom.
     * Entity hit gets 70% of the previous aggregate budget; the remaining 30%
     * is divided among eligible nearby targets (never repeated on the main victim).
     * Obstacle contact can damage only the visible near side with <=45% of budget.
     */
    private static void impact(ServerLevel l,ServerPlayer p,Shot s,Vec3 at,LivingEntity main,boolean block){
        // Remove first: reentrant damage hooks cannot produce another impact.
        WorldState w=WORLDS.get(l);if(w==null||w.shots.remove(s.arrow.getUUID())!=s)return;
        if(s.travelled+at.distanceTo(s.previous)>RANGE+.01||!loaded(l,at)){s.arrow.discard();return;}
        if(main!=null)damage(l,p,s,main,s.budget()*.70);
        Vec3 source=at.subtract(s.direction.scale(.15));double radius=s.radius();
        // Nearby players are included only if marked, just like the prior seeking branches.
        var nearby=l.getEntitiesOfClass(LivingEntity.class,new AABB(at,at).inflate(radius),t->t!=main&&hostile(p,t)
            &&(!(t instanceof Player)||marked.test(p,t))&&aim(t).distanceToSqr(at)<=radius*radius)
            .stream().sorted(Comparator.comparingDouble((LivingEntity t)->aim(t).distanceToSqr(at)).thenComparingInt(Entity::getId))
            .limit(12).filter(t->clear(l,p,source,aim(t))).limit(s.full?6:4).toList();
        double residual=s.budget()*(block?.45:.30);
        double total=0;for(var t:nearby)total+=1-.50*Math.sqrt(aim(t).distanceToSqr(at))/radius;
        if(total>0)for(var t:nearby){
            double weight=1-.50*Math.sqrt(aim(t).distanceToSqr(at))/radius;
            damage(l,p,s,t,residual*weight/Math.max(1,total));
        }
        Artemis98CrescentPayload.send(l,p,3,s.arrow.getId(),at,s.direction,0,s.full,25);
        Artemis98CrescentSounds.play(l,at,3,block?.75f:1.0f);
        Artemis98CrescentSounds.play(l,at,2,.55f);
        COUNTS[2]++;if(block)COUNTS[5]++;
        s.arrow.discard();
    }
    /** Native collision callback; suppresses vanilla damage/ammo creation. */
    public static boolean hit(AbstractArrow a,EntityHitResult result){
        if(!(a.level() instanceof ServerLevel l)||!tagged(a))return false;
        Shot s=shot(a);if(s==null){a.discard();return true;}
        ServerPlayer p=owner(l,s.owner);
        if(p==null||a.getOwner()!=p||!(result.getEntity() instanceof LivingEntity t)||!hostile(p,t)){a.discard();return true;}
        impact(l,p,s,result.getLocation(),t,false);return true;
    }
    public static boolean block(AbstractArrow a,BlockHitResult result){
        if(!(a.level() instanceof ServerLevel l)||!tagged(a))return false;
        Shot s=shot(a);if(s!=null){
            ServerPlayer p=owner(l,s.owner);if(p!=null&&a.getOwner()==p)impact(l,p,s,result.getLocation(),null,true);
        }
        a.discard();return true;
    }
    /** Discard saved skill arrows whose cast no longer exists, e.g. after restart. */
    public static void prune(AbstractArrow a){if(a.level() instanceof ServerLevel&&tagged(a)&&shot(a)==null)a.discard();}
}
