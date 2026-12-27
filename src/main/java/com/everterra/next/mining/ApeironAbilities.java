package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.mining.DivineAscendantSystem.*;

/**
 * Twelve distinct server-authoritative Apeiron casts. The common ascendant
 * state machine owns cooldown, item identity, permissions and cancellation.
 * No block mutation, permanent debuff, enemy spawning, or kill-charge gate.
 */
public final class ApeironAbilities {
    private static final int KIND=1;
    private static final double TAU=Math.PI*2;
    private ApeironAbilities(){}
    public static boolean cast(ServerLevel l,ServerPlayer p,int mode){
        if(l!=p.level()||!active(p,KIND,mode)||mode<0||mode>=12)return false;
        Vec3 look=p.getLookAngle(),direction=flat(look);
        Vec3 a=OlympianAbilities.aim(l,p,mode==11?24:mode==4?28:26);
        Vec3 at=ground(l,a);
        if(mode==4&&at.distanceToSqr(p.position())<49)at=ground(l,p.position().add(direction.scale(10)));
        if(!available(l,p,at))return false;
        final Vec3 center=at;
        visual(l,p,KIND,mode,0,center,direction,RADIUS[KIND][mode],DURATION[KIND][mode]);
        castAudio(l,center,mode);
        switch(mode){
            case 0->astral(l,p,center,direction);
            case 1->disorder(l,p,center);
            case 2->horizon(l,p,center);
            case 3->unmaking(l,p,center);
            case 4->seam(l,p,center,direction);
            case 5->genesis(l,p,center);
            case 6->sea(l,p,center);
            case 7->laws(l,p,center);
            case 8->causality(l,p,center,direction);
            case 9->probability(l,p,center,direction);
            case 10->convergence(l,p,center);
            case 11->before(l,p,center);
            default->{return false;}
        }
        return true;
    }
    private static Vec3 flat(Vec3 d){Vec3 h=new Vec3(d.x,0,d.z);return h.lengthSqr()<1e-6?new Vec3(0,0,1):h.normalize();}
    private static Vec3 ground(ServerLevel l,Vec3 at){
        BlockPos b=BlockPos.containing(at);
        for(int i=0;i<=5;i++){
            BlockPos q=b.below(i);if(!l.hasChunkAt(q))break;
            if(l.getBlockState(q).isAir()&&l.getBlockState(q.below()).isFaceSturdy(l,q.below(),net.minecraft.core.Direction.UP))
                return new Vec3(at.x,q.getY()+.08,at.z);
        }
        return at;
    }
    private static boolean available(ServerLevel l,ServerPlayer p,Vec3 c){
        return c.distanceToSqr(p.position())<=60*60&&l.hasChunkAt(BlockPos.containing(c))&&l.getWorldBorder().isWithinBounds(BlockPos.containing(c));
    }
    private static Vec3 radial(Vec3 c,double theta,double r){return c.add(Math.cos(theta)*r,0,Math.sin(theta)*r);}
    private static void later(ServerLevel l,ServerPlayer p,int mode,int tick,Runnable action){schedule(l,p,KIND,mode,tick,action);}
    private static void cue(ServerLevel l,ServerPlayer p,int mode,int stage,Vec3 at,Vec3 d,float radius,int ticks){if(available(l,p,at))visual(l,p,KIND,mode,stage,at,d,radius,ticks);}
    private static void sound(ServerLevel l,Vec3 at,SoundEvent event,float volume,float pitch){if(l.hasChunkAt(BlockPos.containing(at)))l.playSound(null,at.x,at.y,at.z,event,SoundSource.PLAYERS,volume,pitch);}
    /** Each primordial category has a different vanilla-compatible timbral signature.
     * No custom audio asset, music, or volume setting mutation is required. */
    private static void castAudio(ServerLevel l,Vec3 at,int mode){
        SoundEvent cue=switch(mode){
            case 0->SoundEvents.BEACON_POWER_SELECT;
            case 1->SoundEvents.AMETHYST_BLOCK_CHIME;
            case 2->SoundEvents.WARDEN_SONIC_CHARGE;
            case 3->SoundEvents.RESPAWN_ANCHOR_DEPLETE.value();
            case 4->SoundEvents.PORTAL_TRIGGER;
            case 5->SoundEvents.BEACON_ACTIVATE;
            case 6->SoundEvents.GENERIC_SPLASH;
            case 7->SoundEvents.ANVIL_LAND;
            case 8->SoundEvents.CHAIN_BREAK;
            case 9->SoundEvents.CHORUS_FLOWER_GROW;
            case 10->SoundEvents.RESPAWN_ANCHOR_DEPLETE.value();
            default->SoundEvents.WARDEN_SONIC_CHARGE;
        };
        float[] pitch={1.20f,.84f,.52f,.61f,.85f,1.20f,.70f,.75f,.61f,1.12f,.50f,.40f};
        sound(l,at,cue,mode>=10?1.75f:1.35f,pitch[mode]);
        if(mode==10)sound(l,at,SoundEvents.BEACON_ACTIVATE,1.10f,1.25f);
        if(mode==11)sound(l,at,SoundEvents.AMETHYST_BLOCK_CHIME,1.15f,.51f);
    }
    private static void impactAudio(ServerLevel l,Vec3 at,int mode){
        SoundEvent primary=switch(mode){
            case 0->SoundEvents.LIGHTNING_BOLT_IMPACT;
            case 1->SoundEvents.AMETHYST_BLOCK_BREAK;
            case 2->SoundEvents.WARDEN_SONIC_BOOM;
            case 3->SoundEvents.RESPAWN_ANCHOR_DEPLETE.value();
            case 4->SoundEvents.ENDERMAN_TELEPORT;
            case 5->SoundEvents.BEACON_ACTIVATE;
            case 6->SoundEvents.PLAYER_SPLASH_HIGH_SPEED;
            case 7->SoundEvents.ANVIL_LAND;
            case 8->SoundEvents.CHAIN_BREAK;
            case 9->SoundEvents.CHORUS_FLOWER_GROW;
            case 10->SoundEvents.GENERIC_EXPLODE.value();
            default->SoundEvents.WARDEN_SONIC_BOOM;
        };
        float[] pitch={.83f,1.02f,.45f,.66f,.69f,1.22f,.52f,.73f,.56f,1.04f,.48f,.40f};
        sound(l,at,primary,mode>=10?1.85f:1.35f,pitch[mode]);
        if(mode==0||mode==3||mode==4)sound(l,at,SoundEvents.GENERIC_EXPLODE.value(),.72f,.72f);
        if(mode==1||mode==5||mode==9)sound(l,at,SoundEvents.AMETHYST_BLOCK_CHIME,.82f,1.18f);
        if(mode==10||mode==11)sound(l,at,SoundEvents.BEACON_ACTIVATE,.93f,1.04f);
    }
    private static List<LivingEntity> hostiles(ServerLevel l,ServerPlayer p,Vec3 c,double r){return available(l,p,c)?targets(l,p,c,r):List.of();}
    private static void impact(ServerLevel l,ServerPlayer p,int mode,Vec3 c,float radius,float damage,double push,Set<UUID> once){
        if(!available(l,p,c))return;
        cue(l,p,mode,1,c,p.getLookAngle(),radius,Math.min(26,DURATION[KIND][mode]-RELEASE[KIND][mode]));
        for(LivingEntity e:hostiles(l,p,c,radius)){
            if(once!=null&&!once.add(e.getUUID()))continue;
            damage(l,p,e,damage);
            if(Math.abs(push)>.01){Vec3 delta=e.position().subtract(c);OlympianAbilities.push(e,push<0?delta.scale(-1):delta,Math.abs(push),.12);}
        }
        impactAudio(l,c,mode);
    }
    private static Vec3 center(LivingEntity e){return e.position().add(0,.10,0);}
    private static Vec3 clamp(Vec3 v,double max){return v.lengthSqr()>max*max?v.normalize().scale(max):v;}
    private static void force(LivingEntity e,Vec3 delta,double power){
        if(delta.lengthSqr()<1e-5)return;
        e.setDeltaMovement(clamp(e.getDeltaMovement().scale(.78).add(delta.normalize().scale(power)),1.4));
        e.push(0,0,0);e.resetFallDistance();
    }
    private static void slow(LivingEntity e,int ticks,int amp){e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,ticks,amp,false,false));}

    /** Ten sequential celestial locks sampled from living hostile positions.
     * Every individual impact is aimed at a recorded point, not a tracking missile. */
    private static void astral(ServerLevel l,ServerPlayer p,Vec3 c,Vec3 dir){
        for(int i=0;i<10;i++){
            final int index=i;
            later(l,p,0,14+i*8,()->{
                List<LivingEntity> enemies=hostiles(l,p,c,22);
                if(enemies.isEmpty())return;
                LivingEntity target=enemies.get(index%enemies.size());
                Vec3 locked=center(target);float radius=3.4f+(index%3)*.55f;
                cue(l,p,0,2,locked,dir,radius,21);
                sound(l,locked,SoundEvents.AMETHYST_BLOCK_CHIME,1.05f,.70f+index*.055f);
                later(l,p,0,21,()->impact(l,p,0,locked,radius,31+index%3*4,.46,null));
            });
        }
    }
    /** Individually locked polymorphic seeds and bounded reversible local disorder. */
    private static void disorder(ServerLevel l,ServerPlayer p,Vec3 c){
        later(l,p,1,16,()->{
            List<LivingEntity> enemies=hostiles(l,p,c,20);
            int count=Math.min(6,enemies.size());Set<UUID> wave1=new HashSet<>(),wave2=new HashSet<>();
            for(int i=0;i<count;i++){
                Vec3 at=center(enemies.get(i));cue(l,p,1,2,at,p.getLookAngle(),4.7f,34);
                later(l,p,1,24+i*3,()->{
                    for(LivingEntity e:hostiles(l,p,at,4.7))if(wave1.add(e.getUUID())){
                        damage(l,p,e,25);slow(e,58,1);e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,64,0,false,false));
                        force(e,e.position().subtract(at).add(0,.45,0),.55);
                    }
                    cue(l,p,1,1,at,p.getLookAngle(),4.7f,24);
                });
                later(l,p,1,83+i*3,()->impact(l,p,1,at,5.8f,40,.84,wave2));
            }
            sound(l,c,SoundEvents.AMETHYST_BLOCK_BREAK,1.35f,.62f);
        });
    }
    /** Inverse-distance local attraction: allies, tames, own projectiles and
     * items are never deleted; velocity is bounded and all damage is gated. */
    private static void horizon(ServerLevel l,ServerPlayer p,Vec3 c){
        Vec3 well=c.add(0,1.3,0);
        for(int n=0;n<22;n++){
            final int time=20+n*4;
            later(l,p,2,time,()->{
                for(LivingEntity e:hostiles(l,p,well,16)){
                    Vec3 delta=well.subtract(e.getBoundingBox().getCenter());double d=delta.length();
                    if(d<.10||!clear(l,p,well,e.getBoundingBox().getCenter()))continue;
                    double power=Math.min(.68,(.35+time*.0038)*4.5/(d+1.8));
                    force(e,d<1.0?new Vec3(-delta.z,.08,delta.x):delta,power);
                    if(time%20==0&&d<7){damage(l,p,e,16);slow(e,24,1);}
                }
                for(Entity e:l.getEntities(p,new AABB(well,well).inflate(16),q->
                        q.isAlive()&&!q.isPassenger()&&(q instanceof ItemEntity||q instanceof Projectile pr&&pr.getOwner()!=p&&(!(pr.getOwner() instanceof LivingEntity owner)||OlympianAbilities.valid(p,owner))))
                        .stream().sorted(Comparator.comparingDouble(e->e.position().distanceToSqr(well))).limit(32).toList()){
                    Vec3 d=well.subtract(e.position());double len=d.length();if(len<.1||len>16||!clear(l,p,e.position(),well))continue;
                    e.setDeltaMovement(clamp(e.getDeltaMovement().scale(.81).add(d.normalize().scale(Math.min(.60,2.3/(len+1.4)))),1.15));
                }
            });
        }
        later(l,p,2,108,()->{impact(l,p,2,c,16,58,1.20,null);sound(l,c,SoundEvents.GENERIC_EXPLODE.value(),1.8f,.53f);
            for(Entity e:l.getEntities(p,new AABB(well,well).inflate(6),q->q instanceof ItemEntity).stream().limit(24).toList()){
                Vec3 d=e.position().subtract(well);if(d.lengthSqr()<.02)d=new Vec3(0,1,0);
                e.setDeltaMovement(clamp(d.normalize().scale(.44).add(0,.19,0),.65));
            }
        });
    }
    /** Dissolution is temporary, not block or inventory deletion. Distinct
     * extraction pulses weaken physical form before core collapse. */
    private static void unmaking(ServerLevel l,ServerPlayer p,Vec3 c){
        for(int i=0;i<3;i++){
            final int stage=i;
            later(l,p,3,24+i*29,()->{
                for(LivingEntity e:hostiles(l,p,c,16)){slow(e,44,stage==2?2:0);e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,54,Math.min(1,stage),false,false));damage(l,p,e,15+stage*6);force(e,c.subtract(e.position()).add(0,.3,0),.35+.10*stage);}
                for(int k=0;k<3;k++){Vec3 at=radial(c,k*TAU/3+stage*.6,5.5);cue(l,p,3,1,at,p.getLookAngle(),4.5f,22);}
            });
        }
        later(l,p,3,128,()->impact(l,p,3,c,16,61,1.15,null));
    }
    /** World Seam opens at the selected arena, no forced point-blank teleport.
     * Thick curved fissures culminate in five distinct collisions. */
    private static void seam(ServerLevel l,ServerPlayer p,Vec3 c,Vec3 dir){
        Vec3 side=new Vec3(dir.z,0,-dir.x);
        for(int i=0;i<5;i++){
            final int j=i;
            later(l,p,4,26+i*13,()->{
                double a=(j-2)*.68;Vec3 at=c.add(side.scale(Math.sin(a)*10)).add(dir.scale(Math.cos(a)*3.4));
                cue(l,p,4,2,at,dir,4.8f,24);sound(l,at,SoundEvents.ENDERMAN_TELEPORT,1.2f,.65f+j*.065f);
                later(l,p,4,24,()->impact(l,p,4,at,6.0f,42,.72,null));
            });
        }
        later(l,p,4,147,()->impact(l,p,4,c,17,60,1.05,null));
    }
    /** Newborn stars ignite above actual selected enemies; their local
     * creation explosions occur only after recorded indicators. */
    private static void genesis(ServerLevel l,ServerPlayer p,Vec3 c){
        later(l,p,5,18,()->{
            var list=hostiles(l,p,c,16);Set<UUID> appeared=new HashSet<>();
            for(int i=0;i<Math.min(7,list.size());i++){
                Vec3 at=center(list.get(i));cue(l,p,5,2,at,p.getLookAngle(),4.3f,32+i*3);
                later(l,p,5,32+i*3,()->impact(l,p,5,at,5.4f,42,.55,appeared));
            }
        });
        later(l,p,5,93,()->impact(l,p,5,c,14,40,.45,null));
    }
    /** Three moving wave fronts and local currents. Their force is physical
     * motion on nearby hostiles, never fake water blocks. */
    private static void sea(ServerLevel l,ServerPlayer p,Vec3 c){
        for(int i=0;i<26;i++){
            final int step=i;
            later(l,p,6,20+i*4,()->{
                for(LivingEntity e:hostiles(l,p,c,22)){
                    Vec3 d=e.position().subtract(c);double len=d.length();
                    if(len<.1)continue;
                    double front=22*(.25+.20*Math.sin(step*.18)+.20*(step%3));
                    Vec3 tangent=new Vec3(-d.z,.20,d.x);
                    force(e,tangent.add(d.scale(Math.sin(step*.21)*.45)),.36+.15*Math.sin(step*.21));
                    if(step%5==0&&Math.abs(len-front)<5){damage(l,p,e,22);slow(e,25,0);}
                }
            });
        }
        later(l,p,6,58,()->impact(l,p,6,c,10,32,.55,null));
        later(l,p,6,98,()->impact(l,p,6,c,16,38,.74,null));
        later(l,p,6,130,()->impact(l,p,6,c,22,44,1.06,null));
    }
    /** Temporary local combat-rule effects, never global game rules or attributes. */
    private static void laws(ServerLevel l,ServerPlayer p,Vec3 c){
        for(int i=0;i<4;i++){
            final int rule=i;
            later(l,p,7,16+i*20,()->{
                for(LivingEntity e:hostiles(l,p,c,18)){
                    switch(rule){
                        case 0->{force(e,new Vec3(0,1,0),.42);e.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,44,0,false,false));}
                        case 1->{e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,55,1,false,false));slow(e,40,1);}
                        case 2->{force(e,c.subtract(e.position()),.7);damage(l,p,e,22);}
                        case 3->{damage(l,p,e,34);OlympianAbilities.push(e,e.position().subtract(c),.80,.16);}
                    }
                }
                if(rule==1)for(Entity e:l.getEntities(p,new AABB(c,c).inflate(18),q->q instanceof Projectile pr&&pr.getOwner()!=p&&(!(pr.getOwner() instanceof LivingEntity owner)||OlympianAbilities.valid(p,owner))).stream().limit(20).toList())
                    if(clear(l,p,c.add(0,1,0),e.position()))e.setDeltaMovement(clamp(e.getDeltaMovement().scale(.42),.65));
                cue(l,p,7,1,c,p.getLookAngle(),(float)(8+rule*2),22);
                sound(l,c,SoundEvents.AMETHYST_BLOCK_CHIME,1.1f,.6f+rule*.2f);
            });
        }
        later(l,p,7,101,()->impact(l,p,7,c,16,36,.42,null));
    }
    /** Cause/effect anchors are recorded attack locations and delayed bursts,
     * not rewind, duplicated damage, or modification of history. */
    private static void causality(ServerLevel l,ServerPlayer p,Vec3 c,Vec3 dir){
        for(int i=0;i<3;i++){
            final int pulse=i;
            later(l,p,8,18+i*12,()->{
                var enemies=hostiles(l,p,c,18);Set<UUID> once=new HashSet<>();
                for(int j=0;j<Math.min(3,enemies.size());j++){
                    Vec3 at=center(enemies.get(j));cue(l,p,8,2,at,dir,4.3f,29+pulse*4);
                    later(l,p,8,29+pulse*4,()->impact(l,p,8,at,5.4f,37+pulse*5,.67,once));
                }
            });
        }
    }
    /** Potential patterns are cosmetic until one server-selected branch is
     * locked. Exactly one branch creates hitboxes and damage. */
    private static void probability(ServerLevel l,ServerPlayer p,Vec3 c,Vec3 dir){
        long seed=p.getUUID().getLeastSignificantBits()^l.getGameTime()^Double.doubleToLongBits(c.x);
        int pattern=new Random(seed).nextInt(3);
        later(l,p,9,26,()->{
            List<Vec3> points=new ArrayList<>();
            if(pattern==0){for(int i=0;i<6;i++)points.add(radial(c,i*TAU/6,9));}
            else if(pattern==1){for(LivingEntity e:hostiles(l,p,c,18).stream().limit(6).toList())points.add(center(e));if(points.isEmpty())points.add(c);}
            else{double angle=Math.atan2(dir.z,dir.x);for(int i=0;i<5;i++)points.add(radial(c,angle-.95+i*.475,11));}
            Set<UUID> affected=new HashSet<>();
            for(int i=0;i<points.size();i++){Vec3 at=points.get(i);cue(l,p,9,2,at,dir,4.8f,36+i*2);later(l,p,9,36+i*2,()->impact(l,p,9,at,6.0f,49,.78,affected));}
            sound(l,c,SoundEvents.AMETHYST_BLOCK_CHIME,1.45f,.9f);
        });
    }
    /** Two opposing creation/annihilation spheres converge, drawing enemies
     * toward the collision rather than overlapping independent giant blasts. */
    private static void convergence(ServerLevel l,ServerPlayer p,Vec3 c){
        for(int i=0;i<21;i++){
            final int q=i;later(l,p,10,32+i*4,()->{
                double angle=q*.132;Vec3 a=radial(c,angle,11*(1-q/24.0)),b=radial(c,angle+Math.PI,11*(1-q/24.0));
                for(LivingEntity e:hostiles(l,p,c,24)){
                    Vec3 pole=e.position().distanceToSqr(a)<e.position().distanceToSqr(b)?a:b;
                    force(e,pole.subtract(e.position()).add(0,.25,0),.40);
                    if(q%6==0)damage(l,p,e,18);
                }
            });
        }
        later(l,p,10,136,()->impact(l,p,10,c,19,56,.65,null));
        later(l,p,10,160,()->impact(l,p,10,c,24,63,1.18,null));
    }
    /** The ultimate unfolds six local manifestations, then one bounded
     * central creation-destruction impact. It never destroys terrain. */
    private static void before(ServerLevel l,ServerPlayer p,Vec3 c){
        for(int i=0;i<6;i++){
            final int j=i;
            later(l,p,11,38+i*23,()->{
                Vec3 at=radial(c,j*TAU/6,21);cue(l,p,11,2,at,p.getLookAngle(),8.5f,22);
                later(l,p,11,22,()->impact(l,p,11,at,10,54,.86,null));
            });
        }
        // Four distinct central collapse pulses, spaced beyond damage immunity windows.
        later(l,p,11,156,()->impact(l,p,11,c,16,55,.52,null));
        later(l,p,11,178,()->impact(l,p,11,c,22,60,.65,null));
        later(l,p,11,194,()->{
            for(LivingEntity e:hostiles(l,p,c,34)){force(e,c.subtract(e.position()).add(0,.16,0),.68);slow(e,35,1);}
            cue(l,p,11,2,c,p.getLookAngle(),28,10);
        });
        later(l,p,11,204,()->impact(l,p,11,c,28,64,.92,null));
        later(l,p,11,232,()->{impact(l,p,11,c,34,64,1.32,null);sound(l,c,SoundEvents.GENERIC_EXPLODE.value(),2.1f,.45f);});
    }
}



