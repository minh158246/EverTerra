package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import java.util.*;

/** The normal Moonhunter shot, not a spell projectile. Only rotates existing
 * native velocity; vanilla gravity, damage, ammunition and sweep remain untouched. */
public final class Artemis100ArrowHoming {
    private static final double MAX_PATH=64, ACQUIRE=30, CONE=.819152044, LOCK_CONE=.69465837, MIN_SPEED=.35;
    private static final int AGE=50;
    private static final Map<AbstractArrow,Track> SHOTS=new WeakHashMap<>();
    private static final long[] COUNTS=new long[5]; // release, lock, steer, LOS lost, ended
    private static final class Track {
        final UUID owner;
        final Vec3 origin,initial;
        final boolean perfect;
        Vec3 previous;
        double travelled;
        int age,nextSearch;
        UUID target;
        Track(AbstractArrow a,ServerPlayer p,boolean perfect){
            owner=p.getUUID();origin=previous=a.position();initial=a.getDeltaMovement().normalize();this.perfect=perfect;
        }
    }
    private Artemis100ArrowHoming(){}
    public static long eventCount(int i){return i>=0&&i<COUNTS.length?COUNTS[i]:0;}
    public static UUID lockedTarget(AbstractArrow a){Track t=SHOTS.get(a);return t==null?null:t.target;}
    public static boolean tracking(AbstractArrow a){return SHOTS.containsKey(a);}
    /** Called immediately after BowItem's real shot, before world insertion. */
    public static void begin(AbstractArrow a,ServerPlayer p,boolean perfect){
        if(!Moonhunter96.isMoonhunter(a)||a.getDeltaMovement().lengthSqr()<MIN_SPEED*MIN_SPEED||a.level()!=p.level())return;
        SHOTS.put(a,new Track(a,p,perfect));COUNTS[0]++;
    }
    public static void stop(AbstractArrow a){if(SHOTS.remove(a)!=null)COUNTS[4]++;}
    public static void tick(AbstractArrow a,ServerLevel l){
        Track s=SHOTS.get(a);if(s==null)return;
        if(a.isRemoved()||!(a.getOwner() instanceof ServerPlayer p)||!s.owner.equals(p.getUUID())||p.level()!=l||!p.isAlive()||p.isSpectator()){
            stop(a);return;
        }
        Vec3 pos=a.position(),vel=a.getDeltaMovement();
        double speed=vel.length(),moved=pos.distanceTo(s.previous);s.travelled+=moved;s.previous=pos;s.age++;
        if(s.age>AGE||s.travelled>MAX_PATH||moved>8||speed<MIN_SPEED||!Double.isFinite(speed)){stop(a);return;}
        Vec3 direction=vel.scale(1/speed);
        LivingEntity t=null;
        if(s.target!=null){
            var e=l.getEntity(s.target);
            if(e instanceof LivingEntity target&&eligible(p,target)&&inCone(s,pos,direction,aim(target),true)){
                if(clear(l,p,pos,aim(target)))t=target;else COUNTS[3]++;
            }
            if(t==null)s.target=null;
        }
        if(t==null&&s.age>=s.nextSearch){
            s.nextSearch=s.age+3;
            t=acquire(l,p,s,pos,direction);
            if(t!=null){s.target=t.getUUID();COUNTS[1]++;}
        }
        if(t==null)return;
        Vec3 center=aim(t);double distance=pos.distanceTo(center);
        // Lead moderately moving targets, but never lead around walls or beyond the cone.
        double time=Math.min(2.4,distance/Math.max(.35,speed)*.52);
        Vec3 tv=t.getDeltaMovement();if(tv.lengthSqr()>.75*.75)tv=tv.normalize().scale(.75);
        Vec3 desired=center.add(tv.scale(time));
        if(!inCone(s,pos,direction,desired,true)||!clear(l,p,pos,desired))desired=center;
        Vec3 to=desired.subtract(pos);
        if(to.lengthSqr()<.001)return;
        Vec3 corrected=steer(direction,to.normalize(),s.perfect?.245:.21);
        Vec3 next=corrected.scale(speed);
        if(next.distanceToSqr(vel)>.00004){
            a.setDeltaMovement(next);a.needsSync=true;COUNTS[2]++;
        }
    }
    private static Vec3 aim(LivingEntity t){return t.getBoundingBox().getCenter();}
    private static boolean eligible(ServerPlayer p,LivingEntity t){
        return t!=p&&t.level()==p.level()&&!(t instanceof Player)&&!(t instanceof OwnableEntity)
            &&(t instanceof Enemy||t instanceof net.minecraft.world.entity.Mob m&&m.getTarget()==p)
            &&Artemis98Passive.hostile(p,t);
    }
    private static boolean inCone(Track s,Vec3 pos,Vec3 direction,Vec3 point,boolean locked){
        Vec3 delta=point.subtract(pos),initialRay=point.subtract(s.origin);
        double d=delta.lengthSqr(),r=initialRay.lengthSqr();
        if(d<.001||d>ACQUIRE*ACQUIRE||r<.001||r>MAX_PATH*MAX_PATH)return false;
        return s.initial.dot(initialRay.normalize())>=(locked?LOCK_CONE:CONE)
            &&direction.dot(delta.normalize())>=(locked?.10:.50);
    }
    private static LivingEntity acquire(ServerLevel l,ServerPlayer p,Track s,Vec3 pos,Vec3 direction){
        AABB search=new AABB(pos,pos).inflate(ACQUIRE);
        return l.getEntitiesOfClass(LivingEntity.class,search,t->eligible(p,t)&&inCone(s,pos,direction,aim(t),false))
            .stream().sorted(Comparator.comparingDouble((LivingEntity t)->{
                Vec3 delta=aim(t).subtract(pos);
                double angular=1-direction.dot(delta.normalize());
                return delta.length()+angular*18-(Artemis98Passive.marked(p,t)?5:0);
            }).thenComparingInt(LivingEntity::getId)).limit(10)
            .filter(t->clear(l,p,pos,aim(t))).findFirst().orElse(null);
    }
    private static boolean clear(ServerLevel l,ServerPlayer p,Vec3 from,Vec3 to){
        // All sampled columns must already be loaded; no forced chunk acquisition.
        int n=Math.max(1,(int)Math.ceil(from.distanceTo(to)/3.));
        for(int i=0;i<=n;i++)if(!l.hasChunkAt(BlockPos.containing(from.lerp(to,i/(double)n))))return false;
        return l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    static Vec3 steer(Vec3 from,Vec3 to,double limit){
        double dot=Math.clamp(from.dot(to),-1,1),angle=Math.acos(dot);
        if(angle<=limit)return to;
        Vec3 tangent=to.subtract(from.scale(dot)).normalize();
        if(tangent.lengthSqr()<1e-8)tangent=from.cross(Math.abs(from.y)>.9?new Vec3(1,0,0):new Vec3(0,1,0)).normalize();
        return from.scale(Math.cos(limit)).add(tangent.scale(Math.sin(limit))).normalize();
    }
}
