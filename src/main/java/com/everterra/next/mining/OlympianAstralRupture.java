package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Chaos V: a spatial cross of independently aimed astral projectiles. Every transit
 * step clips blocks and living entities on the server, and detonates once.
 * No persistent blocks, explosions that break terrain, or forced chunk loads. */
public final class OlympianAstralRupture {
    public static final int RIFT=33, STAR=34, IMPACT=35;
    public static final int COUNT=5; // four side rifts + one overhead, optional sixth beneath airborne target
    private static final double IMPACT_RADIUS=4.5;
    private static long launched,impacts,lateral,overhead,below;
    public static long launched(){return launched;}
    public static long impacts(){return impacts;}
    public static long lateral(){return lateral;}
    public static long overhead(){return overhead;}
    public static long below(){return below;}
    private record Fall(Vec3 start,Vec3 end,int openTick,int launchTick,int flight,int type){}
    private OlympianAstralRupture(){}
    public static double progress(double fraction){return Math.pow(Math.clamp(fraction,0,1),1.42);}
    public static Vec3 point(Vec3 start,Vec3 end,double fraction){return start.lerp(end,progress(fraction));}
    private static boolean loaded(ServerLevel l,Vec3 v){
        BlockPos q=BlockPos.containing(v);return l.hasChunkAt(q)&&l.isInWorldBounds(q)&&l.getWorldBorder().isWithinBounds(q);
    }
    private static boolean active(ServerLevel l,ServerPlayer p,Vec3 at){
        return p.isAlive()&&p.level()==l&&p.position().distanceToSqr(at)<80*80&&loaded(l,at);
    }
    private static Vec3 flat(Vec3 d){Vec3 f=new Vec3(d.x,0,d.z);return f.lengthSqr()<.001?new Vec3(0,0,1):f.normalize();}
    private static Vec3 torso(LivingEntity e){return e.position().add(0,e.getBbHeight()*.55,0);}
    private static HitResult block(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){
        return l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
    }
    public static boolean cast(ServerLevel l,ServerPlayer p,Vec3 focus,Vec3 look){
        if(!active(l,p,focus))return false;
        Vec3 forward=flat(look),side=new Vec3(-forward.z,0,forward.x);
        Random rnd=new Random(l.getGameTime()*0x9E3779B97F4A7C15L^p.getUUID().getLeastSignificantBits()^BlockPos.containing(focus).asLong());
        List<Fall> stars=new ArrayList<>();double orientation=rnd.nextDouble()*Math.PI*2;
        // A full spatial cross: one above and four around the aimed zone. The sixth
        // below is only permitted when that space is genuinely open (for airborne targets).
        for(int i=0;i<=COUNT;i++){
            int type=i==0?0:i==COUNT?2:1;
            double theta=orientation+(i-1)*Math.PI/2;
            if(type==2)theta=orientation+.7;
            double spread=type==1?1.6+rnd.nextDouble()*1.5:0;
            Vec3 outward=side.scale(Math.cos(theta)).add(forward.scale(Math.sin(theta)));
            Vec3 goal=focus.add(outward.scale(spread));
            if(!loaded(l,goal)||!loaded(l,goal.add(0,2,0))||!loaded(l,goal.add(0,-7,0)))continue;
            HitResult ground=block(l,p,goal.add(0,1.7,0),goal.add(0,-6,0));
            // Side stars aim at torso height, overhead stars at the surface.
            // Below is available only in genuine free space, never conjured through a floor.
            Vec3 end=type==2?goal:ground.getType()==HitResult.Type.BLOCK?ground.getLocation().add(0,type==0?.25:1.10,0):goal;
            double longSide=8.2+rnd.nextDouble()*3.1;
            Vec3 start;
            if(type==0)start=end.add(outward.scale(1.1+rnd.nextDouble()*1.8)).add(0,11.5+rnd.nextDouble()*2.7,0);
            else if(type==2)start=end.add(outward.scale(1.7)).add(0,-7.1-rnd.nextDouble()*1.5,0);
            else start=end.add(outward.scale(longSide)).add(0,new double[]{1.25,3.7,1.9,4.55}[i-1]+rnd.nextDouble()*.55,0);
            if(!loaded(l,start)||!loaded(l,end))continue;
            Vec3 outwardRay=start.subtract(end).normalize();
            HitResult wall=block(l,p,end.add(outwardRay.scale(.24)),start);
            if(wall.getType()==HitResult.Type.BLOCK){
                if(type==2)continue;
                start=wall.getLocation().subtract(outwardRay.scale(.95));
            }
            if(!loaded(l,start)||start.distanceTo(end)<4.15)continue;
            if(type==2&&start.y>end.y-4.2)continue;
            // Actual inbound obstruction is the final hit point instead of a star
            // ghosting through terrain. Further obstructions are checked every tick.
            HitResult route=block(l,p,start,end);
            if(route.getType()==HitResult.Type.BLOCK)end=route.getLocation().add(outwardRay.scale(.12));
            if(start.distanceTo(end)<4.1)continue;
            int flight=Math.clamp((int)Math.round(start.distanceTo(end)*.80)+6,11,19);
            stars.add(new Fall(start,end,1+(i%3)*3,12+i*3,flight,type));
        }
        if(stars.isEmpty()){p.sendOverlayMessage(Component.literal("Astral Rupture needs clear space around the target."));return false;}
        p.sendOverlayMessage(Component.literal("Astral Rupture"));
        l.playSound(null,focus.x,focus.y,focus.z,SoundEvents.WARDEN_SONIC_CHARGE,SoundSource.PLAYERS,1.2f,.56f);
        Map<UUID,Integer> hitCounts=new HashMap<>();
        for(Fall star:stars){
            Vec3 direction=star.end.subtract(star.start).normalize();
            double distance=star.start.distanceTo(star.end);
            boolean[] done={false};
            OlympianAbilities.schedule(l,star.openTick,()->{
                if(active(l,p,star.start))
                    OlympianSpellVisualPayload.send(l,p,1,RIFT,star.start,direction,2.55f,38);
            });
            OlympianAbilities.schedule(l,star.launchTick,()->{
                if(!active(l,p,star.start)){done[0]=true;return;}
                launched++;if(star.type==0)overhead++;else if(star.type==1)lateral++;else below++;
                OlympianSpellVisualPayload.send(l,p,1,STAR,star.start,direction,(float)distance,star.flight);
                l.playSound(null,star.start.x,star.start.y,star.start.z,SoundEvents.ENDERMAN_TELEPORT,SoundSource.PLAYERS,.8f,.62f);
            });
            for(int i=1;i<=star.flight;i++){
                final int step=i;
                OlympianAbilities.schedule(l,star.launchTick+step,()->{
                    if(done[0])return;
                    Vec3 a=point(star.start,star.end,(step-1)/(double)star.flight);
                    Vec3 b=point(star.start,star.end,step/(double)star.flight);
                    if(!active(l,p,a)||!loaded(l,b)){done[0]=true;return;}
                    HitResult wall=block(l,p,a,b);
                    Vec3 stop=wall.getType()==HitResult.Type.BLOCK?wall.getLocation():b;
                    Vec3 delta=stop.subtract(a);
                    double best=Double.POSITIVE_INFINITY;Vec3 contact=null;
                    for(LivingEntity e:OlympianAbilities.targets(l,p,a.lerp(stop,.5),a.distanceTo(stop)*.5+2.2)){
                        Vec3 body=torso(e);
                        double fraction=Math.clamp(body.subtract(a).dot(delta)/Math.max(.000001,delta.lengthSqr()),0,1);
                        Vec3 near=a.add(delta.scale(fraction));
                        double collision=Math.clamp(e.getBbWidth()*.5+.85,.95,1.95);
                        if(body.distanceToSqr(near)<=collision*collision&&fraction<best&&block(l,p,near,body).getType()!=HitResult.Type.BLOCK){
                            best=fraction;contact=near;
                        }
                    }
                    if(contact!=null||wall.getType()==HitResult.Type.BLOCK||step==star.flight){
                        done[0]=true;impact(l,p,contact!=null?contact:stop,direction,hitCounts);
                    }
                });
            }
        }
        return true;
    }
    private static void impact(ServerLevel l,ServerPlayer p,Vec3 at,Vec3 d,Map<UUID,Integer> hits){
        if(!active(l,p,at))return;impacts++;
        Vec3 center=at.add(0,.14,0);
        OlympianSpellVisualPayload.send(l,p,1,IMPACT,center,d,(float)IMPACT_RADIUS,24);
        l.playSound(null,center.x,center.y,center.z,SoundEvents.GENERIC_EXPLODE.value(),SoundSource.PLAYERS,1.25f,.76f);
        for(LivingEntity e:OlympianAbilities.targets(l,p,center,IMPACT_RADIUS)){
            Vec3 target=torso(e);if(block(l,p,center,target).getType()==HitResult.Type.BLOCK)continue;
            UUID id=e.getUUID();if(hits.getOrDefault(id,0)>=3||hits.size()>=48&&!hits.containsKey(id))continue;
            double distance=e.position().distanceToSqr(center);
            float dmg=distance<3.0?36:distance<9?28:20;
            if(e.hurtServer(l,l.damageSources().indirectMagic(p,p),dmg)){
                hits.merge(id,1,Integer::sum);OlympianAbilities.push(e,e.position().subtract(center),.64,.24);
                if(e.isAlive())e.addEffect(new MobEffectInstance(MobEffects.GLOWING,38,0,false,false));
            }
        }
        for(Entity e:l.getEntities(p,new AABB(center,center).inflate(IMPACT_RADIUS),q->q instanceof ItemEntity&&q.isAlive()).stream().limit(16).toList()){
            Vec3 away=e.position().subtract(center);
            if(away.lengthSqr()<.01||away.lengthSqr()>IMPACT_RADIUS*IMPACT_RADIUS)continue;
            e.setDeltaMovement(e.getDeltaMovement().scale(.42).add(away.normalize().scale(.43)).add(0,.22,0));
        }
    }
}
