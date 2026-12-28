package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import java.util.*;

/** A swept server-authoritative moonlight projectile. Its guided curve is
 * bounded, clipped against native blocks, and never targets through cover. */
public final class Artemis99Comet extends Projectile{
    private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(Artemis99Comet.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> BURST=SynchedEntityData.defineId(Artemis99Comet.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LOCK=SynchedEntityData.defineId(Artemis99Comet.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FULL=SynchedEntityData.defineId(Artemis99Comet.class,EntityDataSerializers.BOOLEAN);
    private UUID target;
    private boolean guided; private final ArrayDeque<Vec3> history=new ArrayDeque<>(); public List<Vec3> trail(){return List.copyOf(history);}
    public Artemis99Comet(EntityType<? extends Artemis99Comet> t,Level l){super(t,l);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){b.define(AGE,0).define(BURST,0).define(LOCK,-1).define(FULL,false);}
    public void configure(ServerPlayer p,boolean full,int index){setOwner(p);entityData.set(FULL,full);}
    public int age(){return entityData.get(AGE);}
    public int burst(){return entityData.get(BURST);} public int lockId(){return entityData.get(LOCK);}
    public boolean enhanced(){return entityData.get(FULL);}
    @Override protected boolean canHitEntity(Entity e){
        return getOwner() instanceof ServerPlayer p&&e instanceof LivingEntity t&&Artemis98PhantomHunt.eligible(p,t);
    }
    @Override public void tick(){
        super.tick();
        if(level().isClientSide()){if(burst()==0){history.addFirst(position());while(history.size()>12)history.removeLast();setPos(position().add(getDeltaMovement()));}return;}
        ServerLevel l=(ServerLevel)level();
        if(!(getOwner() instanceof ServerPlayer p)||!p.isAlive()||p.isSpectator()||p.level()!=l||p.distanceToSqr(this)>76*76){discard();return;}
        int a=age()+1;entityData.set(AGE,a);
        if(burst()>0){int n=burst()+1;entityData.set(BURST,n);if(n>=20)discard();return;}
        if(a>65){impact(l,position(),false);return;}
        Vec3 old=getDeltaMovement();if(old.lengthSqr()<.01){impact(l,position(),false);return;}
        Vec3 d=old.normalize();
        LivingEntity t=target==null?null:(l.getEntity(target) instanceof LivingEntity v?v:null);
        if(a%3==1||!Artemis98PhantomHunt.eligible(p,t)||!ArtemisTargets.clear(l,p,position(),ArtemisTargets.aim(t))){
            t=Artemis98PhantomHunt.target(p,position(),d);target=t==null?null:t.getUUID();entityData.set(LOCK,t==null?-1:t.getId());
        }
        if(t!=null){
            Vec3 want=t.getBoundingBox().getCenter().subtract(position()).normalize();
            if(want.dot(d)>-.30){
                Vec3 curved=Artemis100ArrowHoming.steer(d,want,.50);
                if(!guided&&curved.dot(d)<.997){guided=true;Artemis98PhantomHunt.note(2);Artemis98PhantomHunt.sound(l,position(),"curve",.26f,1.17f);}
                d=curved;
            }
        }
        Vec3 speed=d.scale(enhanced()?1.80:1.65),next=position().add(speed);
        BlockPos b=BlockPos.containing(next);
        if(!l.hasChunkAt(b)||!l.isInWorldBounds(b)||!l.getWorldBorder().isWithinBounds(b)){discard();return;}
        setDeltaMovement(speed);
        if(!ArtemisTargets.loaded(l,position(),next)){discard();return;}
        HitResult block=l.clip(new net.minecraft.world.level.ClipContext(position(),next,net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
        Vec3 end=block.getType()==HitResult.Type.BLOCK?block.getLocation():next;
        EntityHitResult entity=ArtemisTargets.sweep(l,p,position(),end,.22,tgt->Artemis98PhantomHunt.eligible(p,tgt));
        HitResult hit=entity!=null?entity:block;
        if(hit.getType()!=HitResult.Type.MISS){
            boolean applied=false;
            if(hit instanceof EntityHitResult h&&h.getEntity() instanceof LivingEntity prey&&Artemis98PhantomHunt.eligible(p,prey)){
                float damage=(enhanced()?26f:20f)*(Artemis98PhantomHunt.marked(p,prey)?1.18f:1f);
                applied=prey.hurtServer(l,l.damageSources().indirectMagic(this,p),damage);
                if(applied)Artemis98PhantomHunt.note(3);
            }
            impact(l,hit.getLocation(),applied);return;
        }
        setPos(next);updateRotation();
        if(a%3==0)l.sendParticles(Artemis98PhantomHunt.BLUE,getX(),getY(),getZ(),1,.055,.055,.055,0);
    }
    private void impact(ServerLevel l,Vec3 v,boolean hit){
        setPos(v);setDeltaMovement(Vec3.ZERO);entityData.set(BURST,1);entityData.set(LOCK,-1);
        Artemis98PhantomHunt.note(4);Artemis98PhantomHunt.sound(l,v,hit?"impact":"fade",hit?.66f:.40f,hit?1.08f:1.19f);
        l.sendParticles(Artemis98PhantomHunt.SILVER,v.x,v.y,v.z,hit?12:5,.21,.21,.21,.04);
    }
}
