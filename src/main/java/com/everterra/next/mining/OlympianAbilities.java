package com.everterra.next.mining;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Server-authoritative relic skills shared by Vanilla and Better Combat melee.
 * Physical attacks call Item.postHurtEnemy once; abilities use indirect magic, never attack events. */
public final class OlympianAbilities {
    private record Job(long tick,Runnable action){}
    private static final Map<ServerLevel,ArrayList<Job>> JOBS=new WeakHashMap<>();
    private OlympianAbilities(){}
    public static void register(){
        ServerTickEvents.END_LEVEL_TICK.register(OlympianAbilities::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents.UNLOAD.register((server,level)->JOBS.remove(level));
        ServerLivingEntityEvents.AFTER_DEATH.register((target,source)->{
            if(!source.is(DamageTypes.PLAYER_ATTACK)||!(source.getEntity() instanceof ServerPlayer player)||!eligible(player,target))return;
            ItemStack stack=player.getMainHandItem();int kind=OlympianWeapons.kind(stack);
            if(kind<0)return;
            if(kind<2)OlympianMythicSkills.kill(player.level(),player,target,stack,kind);
            else OlympianLegendarySkills.kill(player.level(),player,target,stack,kind);
        });
    }
    /** Fixed peak spell power; no consumable resource, no kills required. */
    public static int fullPower(int kind){return kind<0?0:kind<2?10:5;}
    // Legacy diagnostics compatibility: old item charge is ignored, never written.
    @Deprecated public static int charge(ItemStack stack){return 0;}
    @Deprecated public static int maxCharge(ItemStack stack){return 0;}
    @Deprecated public static void setCharge(ItemStack stack,int ignored){}
    private static boolean eligible(ServerPlayer p,LivingEntity e){
        if(e==p||e.isSpectator()||OlympianLegendarySkills.isBoundWraith(e)||OlympianMythicSkills.isPrimordialAvatar(e)||p.isAlliedTo(e)||e.isAlliedTo(p))return false;
        if(e instanceof TamableAnimal tame && tame.isOwnedBy(p))return false;
        if(e instanceof Player target&&(target.isCreative()||!p.canHarmPlayer(target)))return false;
        return true;
    }
    public static boolean valid(ServerPlayer p,LivingEntity e){return e.isAlive()&&!e.isRemoved()&&eligible(p,e);}
    public static List<LivingEntity> targets(ServerLevel level,ServerPlayer p,Vec3 at,double radius){
        double r=Math.clamp(radius,0,32),r2=r*r;
        return level.getEntitiesOfClass(LivingEntity.class,new AABB(at.add(-r,-r,-r),at.add(r,r,r)),e->valid(p,e)&&e.position().distanceToSqr(at)<=r2)
            .stream().sorted(Comparator.comparingDouble(e->e.position().distanceToSqr(at))).limit(24).toList();
    }
    public static Vec3 aim(ServerLevel level,ServerPlayer p,double range){
        double dist=Math.clamp(range,1,48);
        Vec3 start=p.getEyePosition(),view=p.getViewVector(1),end=start.add(view.scale(dist));
        HitResult block=p.pick(dist,1,false);
        if(block.getType()==HitResult.Type.BLOCK)end=block.getLocation();
        var hit=ProjectileUtil.getEntityHitResult(p,start,end,p.getBoundingBox().expandTowards(view.scale(dist)).inflate(1),
            e->e instanceof LivingEntity l&&valid(p,l)&&e.isPickable(),start.distanceToSqr(end));
        return hit!=null?hit.getEntity().position().add(0,hit.getEntity().getBbHeight()*.5,0):end;
    }
    public static void damage(ServerLevel level,ServerPlayer p,LivingEntity e,float amount){
        if(p.level()!=level||!p.isAlive()||!valid(p,e)||!Float.isFinite(amount)||amount<=0)return;
        e.hurtServer(level,level.damageSources().indirectMagic(p,p),Math.min(40,amount));
    }
    public static void push(LivingEntity e,Vec3 direction,double horizontal,double vertical){
        if(!e.isAlive())return;
        double length=Math.hypot(direction.x,direction.z);
        Vec3 old=e.getDeltaMovement();
        double x=length>1e-5?direction.x/length*horizontal:0,z=length>1e-5?direction.z/length*horizontal:0;
        e.setDeltaMovement(Math.clamp(old.x+x,-2.5,2.5),Math.clamp(old.y+vertical,-1.8,1.8),Math.clamp(old.z+z,-2.5,2.5));
    }
    public static void line(ServerLevel level,ParticleOptions particle,Vec3 a,Vec3 b,int count){
        int n=Math.clamp(count,2,64);
        for(int i=0;i<n;i++){Vec3 v=a.lerp(b,i/(double)(n-1));if(level.hasChunkAt(BlockPos.containing(v)))level.sendParticles(particle,v.x,v.y,v.z,1,0,0,0,0);}
    }
    public static void ring(ServerLevel level,ParticleOptions particle,Vec3 center,double radius,int count){
        int n=Math.clamp(count,6,80);double r=Math.clamp(radius,0,32);
        for(int i=0;i<n;i++){double a=2*Math.PI*i/n;Vec3 v=center.add(Math.cos(a)*r,0,Math.sin(a)*r);if(level.hasChunkAt(BlockPos.containing(v)))level.sendParticles(particle,v.x,v.y,v.z,1,0,0,0,0);}
    }
    public static void schedule(ServerLevel level,int ticks,Runnable action){
        var list=JOBS.computeIfAbsent(level,l->new ArrayList<>());
        if(list.size()<1024)list.add(new Job(level.getGameTime()+Math.clamp(ticks,1,600),action));
    }
    private static void tick(ServerLevel level){
        var list=JOBS.get(level);if(list==null)return;
        var due=new ArrayList<Job>();long now=level.getGameTime();
        for(var it=list.iterator();it.hasNext()&&due.size()<128;){var job=it.next();if(job.tick<=now){it.remove();due.add(job);}}
        if(list.isEmpty())JOBS.remove(level);
        for(var job:due)job.action.run();
    }
    public static void onHit(ItemStack stack,LivingEntity target,LivingEntity attacker,int kind){
        if(!(attacker instanceof ServerPlayer p)||!eligible(p,target)||kind<0)return;
        int before=fullPower(kind);
        if(kind<2){DivineAscendantSystem.onMelee(p,kind);if(kind==0)AionAbilities.recordMelee(p,target);OlympianMythicSkills.hit(p.level(),p,target,stack,kind,before);}
        else OlympianLegendarySkills.hit(p.level(),p,target,stack,kind,before);
    }
    public static InteractionResult use(Level level,Player player,InteractionHand hand,int kind){
        ItemStack stack=player.getItemInHand(hand);
        boolean alt=player.isShiftKeyDown();
        boolean gate=kind==4&&alt&&player.getXRot()>45;
        boolean magic=kind==1||kind==2||gate||kind==0&&!alt;
        if(!(level instanceof ServerLevel server))return magic?InteractionResult.CONSUME:InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer p))return InteractionResult.FAIL;
        return castSkill(server,p,hand,kind,alt,gate);
    }
    /** Dedicated key input shares exactly the same server validation and cooldowns as item use. */
    public static InteractionResult castSkill(ServerLevel server,ServerPlayer p,InteractionHand hand,int kind,boolean alt,boolean gate){
        Player player=p;
        ItemStack stack=player.getItemInHand(hand);
        if(p.isSpectator()||!p.isAlive()||kind<0||OlympianWeapons.kind(stack)!=kind||gate&&kind!=4)return InteractionResult.FAIL;
        if(kind<2)return hand==InteractionHand.MAIN_HAND&&DivineAscendantSystem.cast(p,alt?1:0)?InteractionResult.CONSUME:InteractionResult.FAIL;
        if(LegendaryReforged94.handles(kind)&&!gate)return hand==InteractionHand.MAIN_HAND&&LegendaryReforged94.cast(p,alt?1:0)?InteractionResult.CONSUME:InteractionResult.FAIL;
        if(gate&&LegendaryReforged94.busy(p))return InteractionResult.FAIL;
        boolean magic=kind==1||kind==2||gate||kind==0&&!alt;
        if(gate){
            boolean returning=OlympianUnderworldGate.hasReturnAnchor(p);
            if(!returning&&player.getCooldowns().isOnCooldown(stack))return InteractionResult.FAIL;
            if(!OlympianUnderworldGate.open(server,p,stack))return InteractionResult.FAIL;
            if(!returning){player.getCooldowns().addCooldown(stack,100);if(!player.isCreative())stack.hurtAndBreak(1,player,hand);}
            return InteractionResult.CONSUME;
        }
        if(player.getCooldowns().isOnCooldown(stack))return InteractionResult.FAIL;
        var skill=OlympianSkillRegistry.active(kind,alt);
        int before=fullPower(kind);
        boolean cast=kind==2?OlympianLegendarySkills.cast(server,p,stack,kind,alt,before):kind==0&&!alt?OlympianCronusReborn.cast(server,p,stack,0,before):kind==3?OlympianPoseidonReborn.cast(server,p,stack,alt?1:0,before):OlympianReforgedSkills.cast(server,p,stack,kind,alt,before);
        if(!cast)return InteractionResult.FAIL;
        if(kind!=2)OlympianCastPosePayload.send(p,kind,alt?1:0,alt?36:24,kind==0&&!alt?6:alt?12:7);
        var sea=kind==3?OlympianOceanDominion.profile(server,p):null;
        int cooldown=sea!=null?Math.max(skill.cooldown(),sea.duration()+60):skill.cooldown();
        player.getCooldowns().addCooldown(stack,cooldown);
        if(!player.isCreative())stack.hurtAndBreak(1,player,hand);
        p.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        if(!magic)p.swing(hand,SwingAnimation.DEFAULT,true);
        return magic?InteractionResult.CONSUME:InteractionResult.SUCCESS;
    }
    public static int cooldown(int kind,boolean alternate){return LegendaryReforged94.handles(kind)?LegendaryReforged94.cooldown(kind,alternate?1:0):OlympianSkillRegistry.active(kind,alternate).cooldown();}
}

