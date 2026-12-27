package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** A native pathfinder mob with an original spectral renderer. No vanilla wolf
 * mesh or AI controller; navigation, collision and gravity remain native. */
public final class Artemis98Hound extends PathfinderMob {
    private static final EntityDataAccessor<Integer> LIFE=SynchedEntityData.defineId(Artemis98Hound.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION=SynchedEntityData.defineId(Artemis98Hound.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> THIRD=SynchedEntityData.defineId(Artemis98Hound.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FULL=SynchedEntityData.defineId(Artemis98Hound.class,EntityDataSerializers.BOOLEAN);
    private UUID owner;
    private final LinkedHashMap<UUID,Integer> rejected=new LinkedHashMap<>();
    private int failedPaths;
    private long born;
    private int hits,attackReady,lastNav=-100,lastStep=-100,lastTarget=-100,leapDelay;
    private boolean firstHit=true,dissolveSound;
    public Artemis98Hound(EntityType<? extends Artemis98Hound> type,Level l){super(type,l);}
    public static AttributeSupplier.Builder attributes(){return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,16).add(Attributes.MOVEMENT_SPEED,.38).add(Attributes.FOLLOW_RANGE,32).add(Attributes.ATTACK_DAMAGE,3.6).add(Attributes.STEP_HEIGHT,.85);}
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        super.defineSynchedData(b);b.define(LIFE,0).define(ACTION,0).define(THIRD,false).define(FULL,false);
    }
    @Override protected void registerGoals(){goalSelector.addGoal(0,new FloatGoal(this));}
    public void configure(ServerPlayer p,boolean full,boolean third){owner=p.getUUID();born=p.level().getGameTime();entityData.set(FULL,full);entityData.set(THIRD,third);setPersistenceRequired();}
    public boolean enhanced(){return entityData.get(FULL);}
    public boolean third(){return entityData.get(THIRD);}
    public int life(){return entityData.get(LIFE);}
    public int action(){return entityData.get(ACTION);}
    @Override public boolean canBeLeashed(){return false;}
    @Override public boolean isPushable(){return false;}
    @Override public boolean removeWhenFarAway(double distance){return false;}
    @Override protected void customServerAiStep(ServerLevel l){
        super.customServerAiStep(l);
        ServerPlayer p=owner==null?null:l.getServer().getPlayerList().getPlayer(owner);
        if(p==null||!p.isAlive()||p.isSpectator()||p.level()!=l||distanceToSqr(p)>38*38){discard();return;}
        int age=(int)Math.max(0,Math.min(Artemis98PhantomHunt.DURATION,l.getGameTime()-born));entityData.set(LIFE,age);
        if(age>=Artemis98PhantomHunt.DURATION){discard();return;}
        if(age>=146){
            getNavigation().stop();setTarget(null);entityData.set(ACTION,0);
            if(!dissolveSound){dissolveSound=true;Artemis98PhantomHunt.sound(l,position(),"dissolve",.34f,third()?.81f:1.1f);Artemis98PhantomHunt.note(4);}
            if(age%3==0)l.sendParticles(Artemis98PhantomHunt.SILVER,getX(),getY()+Math.max(.1,(age-146)*.065),getZ(),3,.19,.08,.24,.025);
            return;
        }
        if(age<9){getNavigation().stop();return;}
        if(attackReady>0)attackReady--;if(leapDelay>0)leapDelay--;
        int act=action();if(act>0)entityData.set(ACTION,act-1);
        LivingEntity target=getTarget();
        if(age-lastTarget>=6||!Artemis98PhantomHunt.eligible(p,target)){
            lastTarget=age;
            rejected.entrySet().removeIf(e->age>=e.getValue());
            UUID pref=Artemis98PhantomHunt.preferred(p);
            target=l.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(32,8,32),t->Artemis98PhantomHunt.eligible(p,t)&&l.hasChunkAt(t.blockPosition())&&distanceToSqr(t)<34*34&&!rejected.containsKey(t.getUUID()))
                .stream().min(Comparator.comparingDouble(t->distanceToSqr(t)+(Artemis98PhantomHunt.marked(p,t)?-350:0)+(pref!=null&&pref.equals(t.getUUID())?-600:0))).orElse(null);
            setTarget(target);
        }
        LivingEntity follow=target==null?p:target;
        getLookControl().setLookAt(follow,28,25);
        // Native navigation only; no direct teleport to prey or through walls.
        if(age-lastNav>=5){lastNav=age;
            if(target==null&&distanceToSqr(p)<=5.5)getNavigation().stop();
            else if(l.hasChunkAt(follow.blockPosition())){
                boolean path=getNavigation().moveTo(follow,enhanced()?1.29:1.14);
                if(path||target==null)failedPaths=0;
                else if(distanceToSqr(target)>5&&++failedPaths>=2){
                    if(rejected.size()>=8)rejected.remove(rejected.keySet().iterator().next());
                    rejected.put(target.getUUID(),age+24);setTarget(null);target=null;failedPaths=0;
                }
            }
        }
        if(onGround()&&getDeltaMovement().horizontalDistance()>.09&&age-lastStep>7){
            lastStep=age;Artemis98PhantomHunt.sound(l,position(),"step",.15f,third()?.86f:1.14f);
            l.sendParticles(Artemis98PhantomHunt.SILVER,getX(),getY()+.06,getZ(),2,.12,.01,.12,.014);
        }
        if(target==null)return;
        double d2=distanceToSqr(target);
        if(attackReady==0&&leapDelay==0&&onGround()&&d2>2.15&&d2<11&&hasLineOfSight(target)&&Math.abs(target.getY()-getY())<1.10&&hits<5){
            Vec3 dir=target.position().subtract(position());Vec3 flat=new Vec3(dir.x,0,dir.z).normalize();
            if(flat.lengthSqr()>.5){setDeltaMovement(flat.scale(.36).add(0,.31,0));entityData.set(ACTION,10);leapDelay=21;Artemis98PhantomHunt.sound(l,position(),"leap",.32f,1.2f);Artemis98PhantomHunt.note(2);}
        }
        double reach=Math.min(2.2,1.1+target.getBbWidth()*.65);
        if(hits<5&&attackReady==0&&d2<reach*reach&&Math.abs(target.getY()-getY())<1.8&&hasLineOfSight(target)){
            attackReady=28;entityData.set(ACTION,7);getNavigation().stop();
            // Five hits per hound maximum: two normal hunters versus three at
            // 93% per-hound damage, a bounded 39.5% Full Moon budget increase.
            boolean mark=Artemis98PhantomHunt.marked(p,target);
            float damage=(float)(3.6*(enhanced()?.93:1)*(mark?1.12:1));
            if(target.hurtServer(l,l.damageSources().indirectMagic(this,p),damage)){
                hits++;Artemis98PhantomHunt.note(3);
                if(enhanced()&&firstHit)target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,30,0,false,true),p);
                firstHit=false;
                Vec3 c=target.position().add(0,target.getBbHeight()*.48,0);l.sendParticles(Artemis98PhantomHunt.SILVER,c.x,c.y,c.z,7,.16,.16,.16,.045);
            }
            Artemis98PhantomHunt.sound(l,position(),"bite",.40f,third()?.91f:1.08f);
        }
    }
}