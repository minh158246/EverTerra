package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import static com.everterra.next.mining.OlympianAbilities.*;

/** The Titan's temporal dominion. No physical blade waves, no resource meter,
 * and no world-clock mutation or permanent alteration of blocks or entities. */
public final class OlympianCronusReborn {
    public static final int HOURGLASS_COST=0, HOURGLASS_COOLDOWN=100;
    public static final int EPOCH_COST=0, EPOCH_COOLDOWN=260;
    public static final int END_COST=0, END_COOLDOWN=420;
    private static final int CRONUS=0, MAX_TARGETS=24;
    private OlympianCronusReborn(){}

    public static int minCharge(int mode){return switch(mode){case 0->HOURGLASS_COST;case 2->EPOCH_COST;case 3->END_COST;default->Integer.MAX_VALUE;};}
    public static int cooldown(int mode){return switch(mode){case 0->HOURGLASS_COOLDOWN;case 2->EPOCH_COOLDOWN;case 3->END_COOLDOWN;default->0;};}

    public static boolean cast(ServerLevel l,ServerPlayer p,ItemStack stack,int mode,int ignoredCharge){
        if(!owns(l,p,stack))return false;
        return switch(mode){
            case 0->decay(l,p,stack);
            case 2->epoch(l,p,stack);
            case 3->endOfAges(l,p,stack);
            default->false;
        };
    }
    private static boolean owns(ServerLevel l,ServerPlayer p,ItemStack stack){
        return p.level()==l&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&OlympianWeapons.kind(stack)==CRONUS
                &&(p.getMainHandItem()==stack||p.getOffhandItem()==stack);
    }
    private static boolean present(ServerLevel l,ServerPlayer p,ItemStack stack,Vec3 at){
        return owns(l,p,stack)&&p.position().distanceToSqr(at)<=48*48&&loaded(l,at);
    }
    private static boolean loaded(ServerLevel l,Vec3 at){
        BlockPos b=BlockPos.containing(at);
        return l.isInWorldBounds(b)&&l.getWorldBorder().isWithinBounds(b)&&l.hasChunkAt(b);
    }
    private static void sound(ServerLevel l,Vec3 at,SoundEvent event,float volume,float pitch){
        if(loaded(l,at))l.playSound(null,BlockPos.containing(at),event,SoundSource.PLAYERS,volume,pitch);
    }
    private static void fx(ServerLevel l,ServerPlayer p,int style,Vec3 at,Vec3 dir,float size,int ticks){
        if(loaded(l,at))OlympianSpellVisualPayload.send(l,p,CRONUS,style,at,dir,size,ticks);
    }
    private static Vec3 horizontal(Vec3 d){
        Vec3 flat=new Vec3(d.x,0,d.z);
        return flat.lengthSqr()>.001?flat.normalize():new Vec3(0,0,1);
    }
    private static Vec3 torso(LivingEntity e){return e.position().add(0,e.getBbHeight()*.52,0);}
    private static Vec3 clip(ServerLevel l,ServerPlayer p,Vec3 from,Vec3 to){
        if(!loaded(l,from)||!loaded(l,to))return from;
        var block=l.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return block.getType()==HitResult.Type.BLOCK?block.getLocation():to;
    }
    private static boolean visible(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){
        return loaded(l,a)&&loaded(l,b)&&clip(l,p,a,b).distanceToSqr(b)<.04;
    }
    private static Vec3 destination(ServerLevel l,ServerPlayer p,double range){
        Vec3 from=p.getEyePosition(),point=aim(l,p,range),delta=point.subtract(from);
        if(delta.lengthSqr()<.2)delta=p.getLookAngle().scale(Math.min(range,2.5));
        Vec3 requested=from.add(delta);
        if(!loaded(l,requested))return null;
        var block=l.clip(new ClipContext(from,requested,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        Vec3 clipped=block.getType()==HitResult.Type.BLOCK?block.getLocation():requested;
        if(clipped.distanceTo(from)<1.25)return null;
        return block.getType()==HitResult.Type.BLOCK?clipped.subtract(delta.normalize().scale(.32)):clipped;
    }
    private static void arrest(LivingEntity target,int ticks){
        // A local temporal inhibition, independent of the world's normal clock.
        target.setDeltaMovement(Vec3.ZERO);
        target.push(0,0,0);
        target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,ticks,8,true,false));
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,ticks,1,true,false));
    }
    private static List<LivingEntity> seen(ServerLevel l,ServerPlayer p,Vec3 center,double radius){
        return targets(l,p,center,radius).stream()
                .filter(e->torso(e).distanceToSqr(center)<=radius*radius&&visible(l,p,center,torso(e)))
                .limit(MAX_TARGETS).toList();
    }

    /** V - capture the targeted instant, force it to age three times,
     * and leave targets debilitated. The frame is a fixed temporal cage. */
    private static boolean decay(ServerLevel l,ServerPlayer p,ItemStack stack){
        Vec3 focus=destination(l,p,18);
        if(focus==null)return false;
        Vec3 forward=horizontal(focus.subtract(p.position()));
        Set<UUID> marked=new LinkedHashSet<>();
        fx(l,p,12,focus,forward,3.7f,52);
        sound(l,p.position(),SoundEvents.BEACON_POWER_SELECT,.85f,.61f);
        p.sendOverlayMessage(Component.literal("Moment of Decay"));
        for(int pulse=0;pulse<12;pulse++){
            final int phase=pulse;
            schedule(l,6+pulse*4,()->{
                if(!present(l,p,stack,focus))return;
                for(LivingEntity e:seen(l,p,focus,3.7)){
                    if(marked.size()>=MAX_TARGETS&&!marked.contains(e.getUUID()))continue;
                    if(phase==0||phase==3||phase==7)marked.add(e.getUUID());
                    if(!marked.contains(e.getUUID()))continue;
                    arrest(e,10);
                    if(phase==0||phase==3||phase==7){
                        float power=phase==0?24:23;
                        if(e.hurtServer(l,l.damageSources().indirectMagic(p,p),power)&&e.isAlive())
                            e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,80,1,true,false));
                        fx(l,p,13,torso(e),forward,(float)Math.max(.9,Math.min(2.1,e.getBbHeight()*.58)),16);
                    }
                }
                if(phase==0||phase==3||phase==7){
                    sound(l,focus,SoundEvents.AMETHYST_BLOCK_RESONATE,1.15f,.55f+phase*.065f);
                    if(phase==7)fx(l,p,13,focus,forward,3.8f,18);
                }
            });
        }
        return true;
    }

    /** Z - accelerate the Titan's own timeline. Movement leaves real
     * temporal wakes which slow and age nearby opponents once per epoch. */
    private static boolean epoch(ServerLevel l,ServerPlayer p,ItemStack stack){
        Vec3 start=p.position();
        fx(l,p,14,start,horizontal(p.getLookAngle()),1.5f,24);
        sound(l,start,SoundEvents.BEACON_POWER_SELECT,.9f,1.25f);
        p.addEffect(new MobEffectInstance(MobEffects.SPEED,120,2,true,true));
        p.addEffect(new MobEffectInstance(MobEffects.HASTE,120,3,true,true));
        p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,120,0,true,true));
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,100,0,true,true));
        p.sendOverlayMessage(Component.literal("Epoch Acceleration"));
        Map<UUID,Integer> hits=new HashMap<>();
        final Vec3[] last={start};
        for(int pulse=0;pulse<20;pulse++){
            final int i=pulse;
            schedule(l,5+pulse*6,()->{
                if(!owns(l,p,stack))return;
                Vec3 now=p.position();
                Vec3 move=now.subtract(last[0]),d=move.lengthSqr()>.04?horizontal(move):horizontal(p.getLookAngle());
                // A snapshot is independent of the player's current position. Moving
                // casts a trail; stopping leaves only a subtle footfall echo.
                if(move.lengthSqr()>.04||i%4==0){
                    fx(l,p,14,last[0],d,1.45f,21);
                    last[0]=now;
                    if(i%4==0)sound(l,now,SoundEvents.AMETHYST_BLOCK_CHIME,.58f,1.45f);
                }
                if(i%4!=0)return;
                // Target-independent acceleration; temporal wake affects only
                // enemies actually close enough to intersect the accelerated caster.
                Vec3 center=now.add(0,1,0);
                for(LivingEntity e:seen(l,p,center,4.8)){
                    UUID id=e.getUUID();
                    if(hits.size()>=MAX_TARGETS&&!hits.containsKey(id)||hits.getOrDefault(id,0)>=3)continue;
                    if(e.hurtServer(l,l.damageSources().indirectMagic(p,p),22f)){
                        hits.merge(id,1,Integer::sum);
                        if(e.isAlive())e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,40,2,true,false));
                        fx(l,p,13,torso(e),d,1.15f,14);
                    }
                }
            });
        }
        return true;
    }

    private record StoppedProjectile(Projectile projectile,Vec3 velocity){}

    /** X - establish a stasis sanctuary, then compress the victims' lost
     * time into two bursts of aging. Projectile motion is suspended only
     * while it stays inside that bounded domain, and restored afterward. */
    private static boolean endOfAges(ServerLevel l,ServerPlayer p,ItemStack stack){
        Vec3 focus=destination(l,p,20);
        if(focus==null)return false;
        Vec3 forward=horizontal(focus.subtract(p.position()));
        double radius=7.4;
        if(!visible(l,p,focus,focus.add(0,7.5,0))){
            p.sendOverlayMessage(Component.literal("End of Ages requires seven and a half blocks of clear overhead space."));
            return false;
        }
        fx(l,p,15,focus,forward,(float)radius,105);
        sound(l,focus,SoundEvents.BEACON_POWER_SELECT,1.1f,.51f);
        p.sendOverlayMessage(Component.literal("End of Ages"));
        Map<UUID,StoppedProjectile> frozen=new LinkedHashMap<>();
        Set<UUID> touched=new LinkedHashSet<>();
        for(int pulse=0;pulse<27;pulse++){
            final int phase=pulse;
            schedule(l,3+pulse*4,()->{
                boolean active=phase<25&&present(l,p,stack,focus);
                if(active){
                    for(LivingEntity e:seen(l,p,focus,radius)){
                        UUID id=e.getUUID();
                        if(touched.size()>=MAX_TARGETS&&!touched.contains(id))continue;
                        if(phase>=3)touched.add(id);
                        if(!touched.contains(id))continue;
                        arrest(e,10);
                        if(phase==6||phase==20){
                            if(e.hurtServer(l,l.damageSources().indirectMagic(p,p),phase==6?38f:40f)&&e.isAlive()){
                                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,100,1,true,true));
                            }
                            fx(l,p,13,torso(e),forward,(float)Math.max(.9,Math.min(2.4,e.getBbHeight()*.68)),18);
                        }
                    }
                    for(Entity ent:l.getEntities(p,new AABB(focus,focus).inflate(radius),
                            e->e instanceof Projectile pr&&pr.getOwner()!=p&&e.position().distanceToSqr(focus)<=radius*radius).stream().limit(32).toList()){
                        Projectile pr=(Projectile)ent;
                        if(!frozen.containsKey(pr.getUUID())&&frozen.size()<32){
                            frozen.put(pr.getUUID(),new StoppedProjectile(pr,pr.getDeltaMovement()));
                            fx(l,p,13,pr.position(),forward,.65f,13);
                        }
                        if(frozen.containsKey(pr.getUUID())){pr.setDeltaMovement(Vec3.ZERO);pr.push(0,0,0);}
                    }
                    if(phase==6||phase==20){
                        fx(l,p,16,focus,forward,(float)radius,phase==6?28:25);
                        sound(l,focus,phase==6?SoundEvents.WARDEN_SONIC_CHARGE:SoundEvents.WARDEN_SONIC_BOOM,1.4f,phase==6?.53f:.62f);
                    }
                }
                // Do not trap projectiles permanently or mutate noGravity;
                // restore a captured velocity once when the domain ends.
                var it=frozen.entrySet().iterator();
                while(it.hasNext()){
                    var saved=it.next().getValue();Projectile pr=saved.projectile;
                    if(!active||pr.isRemoved()||pr.level()!=l||pr.position().distanceToSqr(focus)>radius*radius){
                        if(!pr.isRemoved()&&pr.level()==l){
                            Vec3 v=saved.velocity;
                            if(v.lengthSqr()>16)v=v.normalize().scale(4);
                            pr.setDeltaMovement(v);
                            pr.push(0,0,0);
                        }
                        it.remove();
                    }
                }
            });
        }
        return true;
    }
}

