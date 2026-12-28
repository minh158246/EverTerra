package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import java.util.*;

/** Artemis-specific target policy, collision and bounded steering. Does not alter other relics. */
public final class ArtemisTargets{
    private ArtemisTargets(){}
    /** Explicit attack / area damage may hit opponents allowed by vanilla PVP. Pets and allies are excluded. */
    public static boolean valid(ServerPlayer p,LivingEntity t){
        if(t==null||t.level()!=p.level()||!OlympianAbilities.valid(p,t))return false;
        if(t instanceof OwnableEntity own){
            LivingEntity owner=own.getOwner(),root=own.getRootOwner();
            if(owner==p||root==p||owner!=null&&(p.isAlliedTo(owner)||owner.isAlliedTo(p))||root!=null&&(p.isAlliedTo(root)||root.isAlliedTo(p)))return false;
        }
        return true;
    }
    /** Automatic aim targets every eligible mob, including passive animals, but never auto-locks players. */
    public static boolean canLock(ServerPlayer p,LivingEntity t){return valid(p,t)&&t instanceof Mob&&!(t instanceof Player)&&t.isPickable();}
    public static Vec3 aim(LivingEntity e){return e.getBoundingBox().getCenter();}
    public static boolean loaded(ServerLevel l,Vec3 a,Vec3 b){
        int n=Math.max(1,(int)Math.ceil(a.distanceTo(b)/3));
        for(int i=0;i<=n;i++){BlockPos q=BlockPos.containing(a.lerp(b,i/(double)n));if(!l.isInWorldBounds(q)||!l.hasChunkAt(q)||!l.getWorldBorder().isWithinBounds(q))return false;}return true;
    }
    public static boolean clear(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){return loaded(l,a,b)&&l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;}
    public static LivingEntity acquire(ServerLevel l,ServerPlayer p,Vec3 pos,Vec3 dir,double range,double minDot){
        return l.getEntitiesOfClass(LivingEntity.class,new AABB(pos,pos).inflate(range),t->canLock(p,t)&&aim(t).distanceToSqr(pos)<=range*range&&aim(t).subtract(pos).lengthSqr()>.001&&dir.dot(aim(t).subtract(pos).normalize())>=minDot)
        .stream().sorted(Comparator.comparingDouble(t->aim(t).distanceTo(pos)+(1-dir.dot(aim(t).subtract(pos).normalize()))*20-(Artemis98Passive.marked(p,t)?6:0)))
        .limit(16).filter(t->clear(l,p,pos,aim(t))).findFirst().orElse(null);
    }
    /** Sweep against actual entity AABBs plus a bounded magical-arrow edge; first obstruction wins. */
    public static EntityHitResult sweep(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b,double margin,java.util.function.Predicate<LivingEntity> filter){
        double best=a.distanceToSqr(b)+.000001;LivingEntity target=null;Vec3 contact=null;
        for(LivingEntity t:l.getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(margin+1),t->valid(p,t)&&t.isPickable()&&filter.test(t))){
            AABB box=t.getBoundingBox().inflate(margin);
            Vec3 hit=box.contains(a)?a:box.clip(a,b).orElse(null);if(hit==null)continue;
            double d=a.distanceToSqr(hit);if(d<best&&clear(l,p,hit,aim(t))){best=d;target=t;contact=hit;}
        }
        return target==null?null:new EntityHitResult(target,contact);
    }
}
