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
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static com.everterra.next.mining.OlympianAbilities.*;

/** Titan time control and primordial creation. Timed phases are independent of the render layer. */
public final class OlympianMythicSkills {
    private OlympianMythicSkills(){}
    public static boolean isPrimordialAvatar(LivingEntity entity){return entity instanceof ErebusAvatar||entity instanceof NyxAvatar;}
    private static final class ErebusAvatar extends Enderman {
        ErebusAvatar(Level level){super(EntityTypes.ENDERMAN,level);setNoAi(true);setNoGravity(true);setSilent(true);setCustomName(Component.literal("Erebus").withStyle(ChatFormatting.DARK_PURPLE));setCustomNameVisible(true);}
        @Override public boolean shouldBeSaved(){return false;}
        @Override public boolean hurtServer(ServerLevel level,DamageSource source,float amount){return false;}
        @Override public void tick(){super.tick();if(tickCount>145)discard();}
    }
    private static final class NyxAvatar extends Phantom {
        NyxAvatar(Level level){super(EntityTypes.PHANTOM,level);setNoAi(true);setNoGravity(true);setSilent(true);setPhantomSize(3);setCustomName(Component.literal("Nyx").withStyle(ChatFormatting.DARK_AQUA));setCustomNameVisible(true);}
        @Override public boolean shouldBeSaved(){return false;}
        @Override public boolean hurtServer(ServerLevel level,DamageSource source,float amount){return false;}
        @Override public void tick(){super.tick();if(tickCount>145)discard();}
    }
    private static boolean present(ServerLevel l,ServerPlayer p,Vec3 at,double distance){
        return p.isAlive()&&!p.isRemoved()&&p.level()==l&&p.position().distanceToSqr(at)<=distance*distance&&l.hasChunkAt(BlockPos.containing(at));
    }
    private static Vec3 torso(LivingEntity e){return e.position().add(0,e.getBbHeight()*.55,0);}
    private static void sound(ServerLevel l,Vec3 at,SoundEvent event,float volume,float pitch){
        l.playSound(null,BlockPos.containing(at),event,SoundSource.PLAYERS,volume,pitch);
    }
    private static void visual(ServerLevel l,ServerPlayer p,int kind,int style,Vec3 at,Vec3 dir,float radius,int ticks){
        OlympianSpellVisualPayload.send(l,p,kind,style,at,dir,radius,ticks);
    }
    private static void slow(LivingEntity e,int ticks,int strength){
        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,ticks,strength,true,true));
    }
    public static boolean cast(ServerLevel l,ServerPlayer p,ItemStack stack,int kind,boolean alt,int charge){
        Vec3 dir=p.getLookAngle().normalize();
        if(kind==0){
            if(alt){
                Vec3 target=aim(l,p,14);
                visual(l,p,0,0,p.position(),dir,2.0f,18);
                chronology(l,p,target,dir);
            }else{
                windupCrescent(l,p,dir);
            }
            return true;
        }
        if(kind==1){
            Vec3 target=aim(l,p,alt?18:16);
            if(alt){
                visual(l,p,1,0,p.position(),dir,2.3f,18);
                fusion(l,p,target,dir);
            }else{
                singularity(l,p,target,dir);
            }
            return true;
        }
        return false;
    }
    /** Windup then a genuine outbound energy blade, followed by a time-reversed return. */
    private static void windupCrescent(ServerLevel l,ServerPlayer p,Vec3 dir){
        Vec3 origin=p.getEyePosition().add(0,-.55,0);
        HitResult block=p.pick(16,1,false);
        double dist=block.getType()==HitResult.Type.BLOCK?Math.min(16,block.getLocation().distanceTo(origin)):16;
        dist=Math.max(1.0,dist);
        final double range=dist;
        final Vec3 far=origin.add(dir.scale(range));
        visual(l,p,0,0,p.position(),dir,1.8f,10);
        sound(l,p.position(),SoundEvents.BEACON_POWER_SELECT,.8f,.74f);
        schedule(l,4,()->{
            if(!present(l,p,origin,32))return;
            sound(l,origin,SoundEvents.PLAYER_ATTACK_SWEEP,1.55f,.62f);
            crescent(l,p,origin,dir,range,36,false);
        });
        schedule(l,20,()->{
            if(!present(l,p,far,48))return;
            sound(l,far,SoundEvents.BEACON_DEACTIVATE,1.1f,1.35f);
            crescent(l,p,far,dir.scale(-1),range,25,true);
        });
    }
    private static void crescent(ServerLevel l,ServerPlayer p,Vec3 origin,Vec3 look,double range,float damageAmount,boolean echo){
        Vec3 side=new Vec3(-look.z,0,look.x).normalize();
        if(side.lengthSqr()<.01)side=new Vec3(1,0,0);
        Vec3 lateral=side;
        visual(l,p,0,2,origin,look,(float)range,10);
        Set<UUID> hit=new HashSet<>();
        for(int i=1;i<=10;i++){
            Vec3 center=origin.add(look.scale(range*i/10.0));
            schedule(l,i,()->{
                if(!present(l,p,center,48))return;
                for(var e:targets(l,p,center,3.0)){
                    Vec3 rel=torso(e).subtract(center);
                    if(Math.abs(rel.dot(look))>1.6||Math.abs(rel.y)>2.1||Math.abs(rel.dot(lateral))>2.7||!hit.add(e.getUUID()))continue;
                    damage(l,p,e,damageAmount);
                    slow(e,echo?90:45,echo?2:1);
                    if(e.isAlive())push(e,look,echo?.18:.55,.10);
                    visual(l,p,0,3,torso(e),look,echo?1.6f:2.3f,12);
                }
            });
        }
    }
    /** Local time arrest then rewind captured mobs to safe original positions and deliver a delayed rupture. */
    private record TimeAnchor(Vec3 position,Vec3 velocity){}
    private static void chronology(ServerLevel l,ServerPlayer p,Vec3 center,Vec3 look){
        final double radius=8.5;
        final Map<UUID,Vec3> heldProjectiles=new HashMap<>();
        final Map<UUID,TimeAnchor> anchors=new LinkedHashMap<>();
        final float healthAtCast=p.getHealth();
        visual(l,p,0,1,center,look,(float)radius,102);
        sound(l,center,SoundEvents.BEACON_ACTIVATE,1.6f,.48f);
        for(int i=0;i<23;i++){
            final int phase=i;
            schedule(l,1+i*4,()->{
                if(!present(l,p,center,48))return;
                for(var e:targets(l,p,center,radius)){
                    if(!anchors.containsKey(e.getUUID())&&anchors.size()<24){
                        anchors.put(e.getUUID(),new TimeAnchor(e.position(),e.getDeltaMovement()));
                        damage(l,p,e,16);
                    }
                    slow(e,16,9);
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,20,3,true,true));
                    e.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE,20,2,true,true));
                    Vec3 motion=e.getDeltaMovement();e.setDeltaMovement(0,Math.min(0,motion.y),0);
                    if(phase==22){
                        var anchor=anchors.get(e.getUUID());
                        if(anchor!=null&&!(e instanceof Player)&&l.hasChunkAt(BlockPos.containing(anchor.position()))
                              &&l.noCollision(e,e.getBoundingBox().move(anchor.position().subtract(e.position())))){
                            e.teleportTo(anchor.position().x,anchor.position().y,anchor.position().z);
                            e.setDeltaMovement(anchor.velocity().scale(.25));
                        }
                        damage(l,p,e,40);
                        schedule(l,12,()->{if(present(l,p,center,48)&&valid(p,e)){damage(l,p,e,29);visual(l,p,0,3,torso(e),look,3f,14);}});
                    }
                }
                for(var e:l.getEntities(p,new AABB(center,center).inflate(radius),e->e instanceof Projectile&&e.isAlive())){
                    var projectile=(Projectile)e;
                    if(projectile.getOwner()==p||heldProjectiles.size()>=32&&!heldProjectiles.containsKey(e.getUUID()))continue;
                    heldProjectiles.putIfAbsent(e.getUUID(),e.getDeltaMovement());
                    if(phase<22)e.setDeltaMovement(Vec3.ZERO);
                }
                if(phase==6||phase==12||phase==18)sound(l,center,SoundEvents.BEACON_POWER_SELECT,.8f,.58f+phase*.045f);
                if(phase==22){
                    p.heal(Math.min(12,Math.max(0,healthAtCast-p.getHealth())));
                    visual(l,p,0,3,center,look,9f,28);
                    sound(l,center,SoundEvents.WARDEN_SONIC_BOOM,1.5f,.58f);
                }
            });
        }
        schedule(l,96,()->heldProjectiles.forEach((id,velocity)->{
            Entity e=l.getEntity(id);if(e instanceof Projectile&&e.isAlive())e.setDeltaMovement(velocity);
        }));
    }
    /** The primordial abyss grows, draws in matter, then compresses to a rupture. */
    private static void singularity(ServerLevel l,ServerPlayer p,Vec3 center,Vec3 dir){
        final float radius=10f;
        visual(l,p,1,0,center,dir,radius,75);
        sound(l,center,SoundEvents.WARDEN_SONIC_CHARGE,1.45f,.55f);
        for(int i=0;i<14;i++){
            final int phase=i;
            schedule(l,1+i*5,()->{
                if(!present(l,p,center,48))return;
                pullMatter(l,p,center,radius,.18+phase*.045);
                for(var e:targets(l,p,center,radius)){
                    slow(e,20,phase>7?3:1);
                    if(phase==0||phase==6||phase==13)damage(l,p,e,phase==13?40:18);
                    if(phase==13)push(e,e.position().subtract(center),.85,.33);
                }
                if(phase==13){
                    visual(l,p,1,3,center,dir,radius,22);
                    sound(l,center,SoundEvents.WARDEN_SONIC_BOOM,1.6f,.5f);
                }
            });
        }
    }
    private static void pullMatter(ServerLevel l,ServerPlayer p,Vec3 at,double radius,double strength){
        for(Entity e:l.getEntities(p,new AABB(at,at).inflate(radius),e->e.isAlive()&&!e.isSpectator()&&!e.isPassenger()
                &&(e instanceof ItemEntity||e instanceof AbstractBoat||e instanceof Projectile projectile&&projectile.getOwner()!=p||e instanceof LivingEntity le&&valid(p,le))).stream().limit(40).toList()){
            Vec3 delta=at.subtract(e.position());double d=delta.length();
            if(d<=.3||d>radius)continue;
            Vec3 v=e.getDeltaMovement().scale(.65).add(delta.normalize().scale(strength));
            e.setDeltaMovement(Math.clamp(v.x,-1.5,1.5),Math.clamp(v.y,-.75,.75),Math.clamp(v.z,-1.5,1.5));
        }
    }
    /** Two actual finite primordial avatars command domains while the center evolves to a terminal collapse. */
    private static void fusion(ServerLevel l,ServerPlayer p,Vec3 center,Vec3 dir){
        final float radius=12f;
        visual(l,p,1,1,center,dir,radius,126);
        sound(l,center,SoundEvents.END_PORTAL_SPAWN,1.9f,.48f);
        var erebus=new ErebusAvatar(l);var nyx=new NyxAvatar(l);
        erebus.setPos(center.add(-3,.2,0));nyx.setPos(center.add(3,3,0));
        l.addFreshEntity(erebus);l.addFreshEntity(nyx);
        for(int frame=0;frame<30;frame++){
            final int n=frame;
            schedule(l,4+frame*4,()->{
                if(!present(l,p,center,64)){erebus.discard();nyx.discard();return;}
                double angle=n*Math.PI/15;
                Vec3 shadow=center.add(Math.cos(angle)*4,.1,Math.sin(angle)*4);
                Vec3 night=center.add(-Math.cos(angle)*5,2.6+.7*Math.sin(angle*2),-Math.sin(angle)*5);
                if(erebus.isAlive())erebus.setPos(shadow);
                if(nyx.isAlive())nyx.setPos(night);
                if(n%5==0){
                    if(erebus.isAlive())targets(l,p,shadow,5).stream().findFirst().ifPresent(e->{damage(l,p,e,12);});
                    if(nyx.isAlive())targets(l,p,night,6).stream().findFirst().ifPresent(e->{damage(l,p,e,9);e.addEffect(new MobEffectInstance(MobEffects.DARKNESS,60,0));slow(e,45,3);});
                }
            });
        }
        for(int phase=0;phase<6;phase++){
            final int step=phase;
            schedule(l,5+phase*16,()->{
                if(!present(l,p,center,64))return;
                var mobs=targets(l,p,center,radius);
                if(step%3==0){
                    // The singularity itself represents the lightning infusion.
                    for(var e:mobs)damage(l,p,e,23);
                    sound(l,center,SoundEvents.LIGHTNING_BOLT_THUNDER,1.55f,.65f);
                }else if(step%3==1){
                    // Water infusion shares the same central visual.
                    pullMatter(l,p,center,radius,1.1);
                    for(var e:mobs){slow(e,45,4);damage(l,p,e,14);}
                    sound(l,center,SoundEvents.PLAYER_SPLASH_HIGH_SPEED,1.5f,.60f);
                }else{
                    // Underworld infusion does not add a second visual field.
                    for(var e:mobs){slow(e,45,6);e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,75,3));damage(l,p,e,25);}
                    if(!mobs.isEmpty())p.heal(5f);
                    sound(l,center,SoundEvents.ENDER_DRAGON_GROWL,1.1f,.55f);
                }
            });
        }
        schedule(l,112,()->{
            if(present(l,p,center,64)){
                visual(l,p,1,3,center,dir,radius,38);
                sound(l,center,SoundEvents.WARDEN_SONIC_BOOM,2f,.45f);
                for(var e:targets(l,p,center,radius)){
                    damage(l,p,e,40);
                    push(e,e.position().subtract(center),1.6,.65);
                    schedule(l,12,()->{if(present(l,p,center,64)&&valid(p,e)&&e.distanceToSqr(center)<radius*radius)damage(l,p,e,35);});
                }
            }
            erebus.discard();nyx.discard();
        });
    }
    public static void hit(ServerLevel l,ServerPlayer p,LivingEntity e,ItemStack stack,int kind,int charge){
        if(kind!=0||!valid(p,e))return;
        float pierce=Math.min(15,5+e.getArmorValue()*.27f+Math.min(5,e.getMaxHealth()*.03f));
        visual(l,p,0,3,torso(e),p.getLookAngle(),1.25f,9);
        slow(e,35,0);
        schedule(l,11,()->{if(present(l,p,e.position(),24)&&valid(p,e))damage(l,p,e,pierce);});
    }
    public static void kill(ServerLevel l,ServerPlayer p,LivingEntity target,ItemStack stack,int kind){
        if(kind<0||kind>1)return;
        visual(l,p,kind,3,torso(target),p.getLookAngle(),1.35f,13);
        if(kind==0)p.heal(4);
    }
}
