package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/** Server-authoritative Legendary relic skills; distinct mechanics and transient mesh visuals. */
public final class OlympianLegendarySkills {
    private OlympianLegendarySkills(){}
    private static final int ZEUS=2,POSEIDON=3,HADES=4,MAX_CHARGE=5,MAX_TARGETS=16;
    private static final Vec3 UP=new Vec3(0,1,0),DOWN=new Vec3(0,-1,0);
    private record Soul(UUID owner,long expires){}
    private static final Map<ServerLevel,LinkedHashMap<UUID,Soul>> MARKS=new WeakHashMap<>();
    public static boolean isBoundWraith(LivingEntity entity){return entity instanceof BoundWraith;}

    public static boolean cast(ServerLevel l,ServerPlayer p,ItemStack stack,int kind,boolean alt,int charge){
        return switch(kind){case ZEUS->zeus(l,p,stack,alt,charge);case POSEIDON->poseidon(l,p,stack,alt,charge);
            case HADES->hades(l,p,stack,alt,charge);default->false;};
    }
    public static void hit(ServerLevel l,ServerPlayer p,LivingEntity target,ItemStack stack,int kind,int charge){
        if(kind<ZEUS||kind>HADES||!valid(p,target))return;
        if(kind==HADES){mark(l,p,target,200);LegendarySounds.play(l,mid(target),"hades.bident_hit",.78f);}
        else if(kind==POSEIDON)LegendarySounds.play(l,mid(target),"poseidon.trident_hit",.72f);
    }
    public static void kill(ServerLevel l,ServerPlayer p,LivingEntity target,ItemStack stack,int kind){
        if(kind==HADES&&marked(l,p,target)){
            marks(l).remove(target.getUUID());
        }
    }
    private static boolean valid(ServerPlayer p,LivingEntity e){return !(e instanceof BoundWraith)&&OlympianAbilities.valid(p,e);}
    private static boolean active(ServerLevel l,ServerPlayer p,Vec3 at){
        return p.isAlive()&&!p.isRemoved()&&p.level()==l&&p.position().distanceToSqr(at)<=96*96&&l.hasChunkAt(BlockPos.containing(at));
    }
    private static Vec3 mid(Entity e){return e.position().add(0,e.getBbHeight()*.50,0);}
    private static void fx(ServerLevel l,ParticleOptions type,Vec3 at,int n,double spread,double sy,double speed){
        if(l.hasChunkAt(BlockPos.containing(at)))l.sendParticles(type,at.x,at.y,at.z,n,spread,sy,spread,speed);
    }
    private static void cue(ServerLevel l,Vec3 at,SoundEvent sound,float volume,float pitch){
        if(l.hasChunkAt(BlockPos.containing(at)))l.playSound(null,BlockPos.containing(at),sound,SoundSource.PLAYERS,volume,pitch);
    }
    private static void visual(ServerLevel l,ServerPlayer p,int kind,int style,Vec3 at,Vec3 dir,float radius,int ticks){
        if(active(l,p,at))OlympianSpellVisualPayload.send(l,p,kind,style,at,dir,radius,ticks);
    }
    private static Vec3 flat(Vec3 d){Vec3 v=new Vec3(d.x,0,d.z);return v.lengthSqr()<.0001?new Vec3(0,0,1):v.normalize();}
    private static List<LivingEntity> nearby(ServerLevel l,ServerPlayer p,Vec3 at,double radius){
        return OlympianAbilities.targets(l,p,at,radius).stream().filter(e->valid(p,e)).limit(MAX_TARGETS).toList();
    }
    private static LinkedHashMap<UUID,Soul> marks(ServerLevel l){
        var m=MARKS.computeIfAbsent(l,x->new LinkedHashMap<>());
        m.entrySet().removeIf(e->e.getValue().expires()<=l.getGameTime());
        while(m.size()>512)m.remove(m.keySet().iterator().next());
        return m;
    }
    private static void mark(ServerLevel l,ServerPlayer p,LivingEntity e,int ticks){
        if(!valid(p,e))return;
        var m=marks(l);m.put(e.getUUID(),new Soul(p.getUUID(),l.getGameTime()+ticks));
        while(m.size()>512)m.remove(m.keySet().iterator().next());
        e.addEffect(new MobEffectInstance(MobEffects.GLOWING,ticks,0,false,false));
    }
    private static boolean marked(ServerLevel l,ServerPlayer p,LivingEntity e){
        Soul m=marks(l).get(e.getUUID());return m!=null&&m.owner().equals(p.getUUID());
    }
    private static void info(ServerPlayer p,String msg){p.sendOverlayMessage(Component.literal(msg));}

    // Zeus: right click is a delayed, piercing Thunder Lance; sneak right click
    // invokes a targeted storm of sequential vertical strikes, not another javelin.
    private static boolean zeus(ServerLevel l,ServerPlayer p,ItemStack stack,boolean alt,int charge){
        if(alt){
            Vec3 center=OlympianAbilities.aim(l,p,28);
            float radius=5.5f+charge*.7f;
            int strikes=4+charge;
            Map<UUID,Integer> hitCounts=new HashMap<>();
            visual(l,p,ZEUS,1,center,DOWN,radius,12+strikes*7);
            LegendarySounds.play(l,center,"zeus.celestial_storm.cast",1.08f);
            for(int i=0;i<strikes;i++){
                int index=i;
                OlympianAbilities.schedule(l,8+i*7,()->skyStrike(l,p,center,radius,charge,index,hitCounts));
            }
            return true;
        }
        Vec3 from=p.getEyePosition().add(p.getLookAngle().scale(.75));
        Vec3 end=from.add(p.getLookAngle().scale(30));
        HitResult wall=p.pick(30,1,false);
        if(wall.getType()==HitResult.Type.BLOCK)end=wall.getLocation();
        if(from.distanceToSqr(end)<.25)end=from.add(p.getLookAngle().scale(.6));
        Vec3 to=end;int steps=Math.clamp((int)Math.ceil(from.distanceTo(to)/2.3),1,14);
        Vec3 axis=to.subtract(from).normalize();
        visual(l,p,ZEUS,0,from,axis,2.15f,9);
        LegendarySounds.play(l,from,"zeus.thunderbolt.cast",.95f);
        // Flash the charging weapon first, then release the heavy lance.
        OlympianAbilities.schedule(l,6,()->{
            if(!active(l,p,from))return;
            visual(l,p,ZEUS,2,from,axis,(float)from.distanceTo(to),steps);
            LegendarySounds.play(l,from,"zeus.thunderbolt.release",.9f);
            lance(l,p,stack,from,to,steps,0,new HashSet<>());
        });
        return true;
    }
    private static double distanceToSegment(Vec3 pt,Vec3 a,Vec3 b){
        Vec3 v=b.subtract(a);double t=Math.clamp(pt.subtract(a).dot(v)/Math.max(.0001,v.lengthSqr()),0,1);
        return pt.distanceTo(a.add(v.scale(t)));
    }
    private static void lance(ServerLevel l,ServerPlayer p,ItemStack stack,Vec3 from,Vec3 to,int steps,int i,Set<UUID> hit){
        Vec3 a=from.lerp(to,i/(double)steps),b=from.lerp(to,(i+1)/(double)steps);
        if(!active(l,p,b))return;
        Vec3 d=b.subtract(a).normalize();
        boolean firstPierceThisSegment=false;
        for(LivingEntity e:nearby(l,p,a.lerp(b,.5),3)){
            if(hit.size()>=6||hit.contains(e.getUUID())||distanceToSegment(mid(e),a,b)>Math.max(1.1,e.getBbWidth()*.72))continue;
            boolean first=hit.isEmpty();hit.add(e.getUUID());
            if(first){firstPierceThisSegment=true;LegendarySounds.play(l,mid(e),"zeus.thunderbolt.impact",.90f);}
            OlympianAbilities.damage(l,p,e,first?38:27);
            e.igniteForSeconds(5);
            if(e.isInWater())thermalImpact(l,p,mid(e),3.5);
            OlympianAbilities.push(e,d,.8,.17);
            visual(l,p,ZEUS,3,mid(e),d,1.65f,12);
        }
        if(i+1>=steps||!l.getBlockState(BlockPos.containing(b)).getCollisionShape(l,BlockPos.containing(b)).isEmpty()){
            visual(l,p,ZEUS,3,b,d,4.5f,25);
            thermalImpact(l,p,b,5);
            for(LivingEntity e:nearby(l,p,b,5))OlympianAbilities.push(e,e.position().subtract(b),.6,.28);
            if(!firstPierceThisSegment)LegendarySounds.play(l,b,"zeus.thunderbolt.impact",1.15f);
            // At most two nearby residual arcs, never a second damage to pierced targets.
            int chains=0;
            for(LivingEntity e:nearby(l,p,b,4.0)){
                if(hit.contains(e.getUUID())||chains>=2||hit.size()>=8)continue;
                chains++;hit.add(e.getUUID());
                Vec3 axis=mid(e).subtract(b);visual(l,p,ZEUS,2,b,axis,(float)axis.length(),5);
                OlympianAbilities.damage(l,p,e,20);
                e.igniteForSeconds(4);
            }
            return;
        }
        OlympianAbilities.schedule(l,1,()->lance(l,p,stack,from,to,steps,i+1,hit));
    }
    private static void skyStrike(ServerLevel l,ServerPlayer p,Vec3 center,float radius,int energy,int index,Map<UUID,Integer> hits){
        if(!active(l,p,center))return;
        var pool=nearby(l,p,center,radius);
        // Seek a victim not already twice hit; alternate a central and perimeter strike.
        LivingEntity chosen=pool.stream().filter(e->hits.getOrDefault(e.getUUID(),0)<2)
            .min(Comparator.comparingInt(e->hits.getOrDefault(e.getUUID(),0))).orElse(null);
        double ang=index*2.399963;
        Vec3 at=chosen!=null?mid(chosen):center.add(Math.cos(ang)*radius*.74,0,Math.sin(ang)*radius*.74);
        if(!active(l,p,at))return;
        Vec3 high=at.add(0,Math.min(19,10+energy+index%4),0);
        visual(l,p,ZEUS,2,high,DOWN,(float)high.distanceTo(at),3);
        OlympianAbilities.schedule(l,3,()->{
            if(!active(l,p,at))return;
            visual(l,p,ZEUS,3,at,DOWN,2.3f+energy*.18f,18);
            LegendarySounds.play(l,at,"zeus.celestial_storm.strike",.92f);
            if(index==3+energy)LegendarySounds.play(l,at,"zeus.celestial_storm.tail",.82f);
            thermalImpact(l,p,at,4.5+energy*.35);
            int victims=0;
            for(LivingEntity e:nearby(l,p,at,2.9+energy*.12)){
                int count=hits.getOrDefault(e.getUUID(),0);
                if(count>=2||victims>=4||hits.size()>=MAX_TARGETS&&!hits.containsKey(e.getUUID()))continue;
                victims++;hits.put(e.getUUID(),count+1);
                OlympianAbilities.damage(l,p,e,26+energy*1.7f);
                e.igniteForSeconds(6);
                OlympianAbilities.push(e,e.position().subtract(at),.48,.24);
                Vec3 branch=mid(e).subtract(at);
                if(branch.lengthSqr()>.3)visual(l,p,ZEUS,2,at,branch,(float)branch.length(),4);
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,16,1,false,false));
            }
        });
    }

    /** A lightning impact heats existing connected water locally. It is a timed steam-pressure
     * field, not permanent water deletion, fire spread or world destruction. */
    private static void thermalImpact(ServerLevel l,ServerPlayer p,Vec3 at,double radius){
        boolean wet=false;
        BlockPos base=BlockPos.containing(at);
        for(int x=-2;x<=2&&!wet;x++)for(int z=-2;z<=2&&!wet;z++)for(int y=-2;y<=1&&!wet;y++){
            BlockPos q=base.offset(x,y,z);
            if(l.hasChunkAt(q)&&l.getFluidState(q).is(FluidTags.WATER))wet=true;
        }
        if(!wet)return;
        LegendarySounds.steam(l,p,at);
        for(int i=0;i<4;i++){
            final int pulse=i;
            OlympianAbilities.schedule(l,1+i*8,()->{
                if(!active(l,p,at))return;
                visual(l,p,ZEUS,3,at,UP,(float)radius,9);
                // Steam is the only soft particle here; the principal shockfront is 3D geometry.
                fx(l,ParticleTypes.CLOUD,at.add(0,.7,0),10,radius*.35,.35,.025);
                for(LivingEntity target:nearby(l,p,at,radius)){
                    if(!target.isInWater())continue;
                    OlympianAbilities.push(target,target.position().subtract(at),.34,.55);
                    if(pulse==1||pulse==3)OlympianAbilities.damage(l,p,target,8);
                }
            });
        }
    }

    // Poseidon: Earth Shaker sends genuine outward concussion fronts and short
    // upward water jets; Ocean Dominion is a traveling wall with backwash.
    private static boolean poseidon(ServerLevel l,ServerPlayer p,ItemStack stack,boolean alt,int charge){
        if(OlympianOceanDominion.cast(l,p,stack,alt,charge))return true;
        Vec3 center=p.position().add(0,.12,0);
        if(alt){
            Vec3 heading=flat(p.getLookAngle());
            double reach=16+charge*2.0,width=3.6+charge*.48;
            int steps=13;
            boolean wet=p.isInWater()||p.getVehicle() instanceof AbstractBoat;
            visual(l,p,POSEIDON,1,center,heading,(float)width,18);
            cue(l,center,SoundEvents.CONDUIT_ACTIVATE,1.4f,.65f);
            cue(l,center,SoundEvents.PLAYER_SPLASH_HIGH_SPEED,1.5f,.64f);
            Set<UUID> swept=new HashSet<>(),backwashed=new HashSet<>();
            OlympianAbilities.schedule(l,7,()->{
                if(!active(l,p,center))return;
                visual(l,p,POSEIDON,2,center,heading,(float)reach,steps*2);
                for(int i=0;i<=steps;i++){int n=i;OlympianAbilities.schedule(l,i*2+1,()->wave(l,p,center,heading,reach,width,charge,n,steps,false,wet,swept));}
                // Backwash travels from far crest toward caster, pulling entities seawards.
                for(int i=0;i<=steps;i++){int n=i;OlympianAbilities.schedule(l,steps*2+12+i*2,()->wave(l,p,center,heading,reach,width,charge,steps-n,steps,true,wet,backwashed));}
            });
        }else{
            Set<UUID> hit=new HashSet<>(),jets=new HashSet<>();
            visual(l,p,POSEIDON,0,center,UP,8.7f,27);
            cue(l,center,SoundEvents.WARDEN_SONIC_BOOM,1.15f,.59f);
            for(int i=0;i<5;i++){int n=i;OlympianAbilities.schedule(l,3+i*3,()->breaker(l,p,center,n,hit));}
            for(int j=0;j<3;j++){
                double a=j*Math.PI*2/3;Vec3 at=center.add(Math.cos(a)*2.7,0,Math.sin(a)*2.7);
                OlympianAbilities.schedule(l,10,()->{
                    visual(l,p,POSEIDON,3,at,UP,2.1f,26);
                    for(int i=0;i<5;i++)OlympianAbilities.schedule(l,1+i*4,()->spring(l,p,at,jets));
                });
            }
        }
        return true;
    }
    private static List<Entity> movable(ServerLevel l,ServerPlayer p,Vec3 at,double radius,double vertical){
        return l.getEntities(p,new AABB(at,at).inflate(radius,vertical,radius),
            e->e.isAlive()&&!e.isSpectator()&&!e.isPassenger()&&
               (e instanceof ItemEntity||e instanceof AbstractBoat||e instanceof LivingEntity le&&valid(p,le)))
            .stream().sorted(Comparator.comparingDouble(e->e.position().distanceToSqr(at))).limit(48).toList();
    }
    private static void fluidPush(Entity e,Vec3 desired){
        Vec3 n=e.getDeltaMovement().add(desired);
        e.setDeltaMovement(Math.clamp(n.x,-1.5,1.5),Math.clamp(n.y,-.75,1.0),Math.clamp(n.z,-1.5,1.5));
        e.push(0,0,0);
    }
    private static void breaker(ServerLevel l,ServerPlayer p,Vec3 at,int n,Set<UUID> hit){
        if(!active(l,p,at))return;
        double r=2+n*1.55;
        if(n==1||n==3||n==4)visual(l,p,POSEIDON,3,at,UP,(float)r,10);
        if(n==0||n==4)cue(l,at,SoundEvents.GENERIC_SPLASH,1.1f,.73f+n*.06f);
        // Surface debris only, sampled from loaded terrain; no block displacement.
        for(int j=0;j<8;j++){
            double a=j*Math.PI/4+n*.3;
            Vec3 q=at.add(Math.cos(a)*r,-.2,Math.sin(a)*r);
            BlockPos pos=BlockPos.containing(q).below();
            if(!l.hasChunkAt(pos))continue;
            var state=l.getBlockState(pos);
            if(!state.isAir()&&state.getFluidState().isEmpty())
                fx(l,new BlockParticleOption(ParticleTypes.BLOCK,state),q.add(0,.5,0),4,.15,.12,.14);
        }
        for(Entity e:movable(l,p,at,r+1.4,3)){
            Vec3 d=e.position().subtract(at);double dist=Math.hypot(d.x,d.z);
            if(dist>r+1.2||dist<Math.max(0,r-1.7))continue;
            fluidPush(e,flat(d).scale(e.isInWater()?1.0:.77).add(0,.37,0));
            if(e instanceof LivingEntity le&&hit.add(e.getUUID()))OlympianAbilities.damage(l,p,le,e.isInWater()?34:29);
        }
    }
    private static void spring(ServerLevel l,ServerPlayer p,Vec3 at,Set<UUID> hit){
        if(!active(l,p,at))return;
        for(Entity e:movable(l,p,at,1.55,3.3)){
            fluidPush(e,new Vec3(0,.42,0));
            if(e instanceof LivingEntity le&&hit.add(le.getUUID()))OlympianAbilities.damage(l,p,le,9);
        }
        fx(l,ParticleTypes.SPLASH,at.add(0,1.3,0),8,.27,1.0,.08);
    }
    private static void wave(ServerLevel l,ServerPlayer p,Vec3 start,Vec3 heading,double reach,double width,int energy,
                             int n,int steps,boolean recede,boolean wet,Set<UUID> hit){
        double distance=reach*n/steps;
        Vec3 at=start.add(heading.scale(distance));
        if(!active(l,p,at))return;
        Vec3 side=new Vec3(-heading.z,0,heading.x);
        double span=width+(wet?1:0);
        if(n==steps&&!recede){
            visual(l,p,POSEIDON,3,at,heading,(float)span,18);
            cue(l,at,SoundEvents.PLAYER_SPLASH_HIGH_SPEED,1.4f,.57f);
        }
        if(n==steps&&recede){
            visual(l,p,POSEIDON,2,at,heading.scale(-1),(float)reach,steps*2);
            cue(l,at,SoundEvents.CONDUIT_DEACTIVATE,1.1f,.75f);
        }
        for(Entity e:movable(l,p,at,span+2.2,wet?5.0:3.1)){
            Vec3 delta=e.position().subtract(at);
            if(Math.abs(delta.dot(side))>span||Math.abs(delta.dot(heading))>2.6)continue;
            double scale=(e.isInWater()||wet)?1.19:.88;
            Vec3 push=heading.scale(recede?-scale*.68:scale);
            fluidPush(e,push.add(0,recede?.04:.34,0));
            if(e instanceof LivingEntity le&&hit.add(e.getUUID()))
                OlympianAbilities.damage(l,p,le,recede?15+energy*2:30+energy*2+(wet||le.isInWater()?4:0));
        }
    }

    // The wraith is an actual tracked vanilla Vex-derived entity with no vanilla
    // AI, cannot persist or drop loot, and attacks only its caster's marked targets.
    private static final class BoundWraith extends Vex {
        BoundWraith(Level l){super(EntityTypes.VEX,l);setNoAi(true);setSilent(true);setNoGravity(true);setCanPickUpLoot(false);setGlowingTag(true);}
        @Override public void tick(){super.tick();if(tickCount>=90)discard();}
        @Override public boolean shouldBeSaved(){return false;}
        @Override public boolean hurtServer(ServerLevel l,DamageSource source,float amount){return false;}
        @Override protected void dropAllDeathLoot(ServerLevel l,DamageSource source){}
    }
    private static boolean hades(ServerLevel l,ServerPlayer p,ItemStack stack,boolean alt,int charge){
        Vec3 at=OlympianAbilities.aim(l,p,16);
        if(alt){
            var targets=nearby(l,p,at,5.5);
            if(targets.isEmpty()){
                visual(l,p,HADES,1,p.position(),UP,2.2f,25);
                oreSight(l,p);
                return true;
            }
            double radius=5+charge*.35;
            visual(l,p,HADES,1,at,DOWN,(float)radius,49);
            cue(l,at,SoundEvents.END_PORTAL_SPAWN,1.4f,.55f);
            Set<UUID> bound=new HashSet<>();
            for(int i=0;i<11;i++){int n=i;OlympianAbilities.schedule(l,i*4+2,()->judgment(l,p,at,radius,charge,n,bound));}
            return true;
        }
        var targets=nearby(l,p,at,5.4);
        if(targets.isEmpty())targets=nearby(l,p,p.position(),6.5);
        if(targets.isEmpty()){info(p,"No souls nearby.");return false;}
        List<LivingEntity> chosen=targets.stream().limit(3).toList();
        boolean empowered=chosen.stream().anyMatch(e->marked(l,p,e));
        visual(l,p,HADES,0,p.position(),UP,3.2f,24);
        cue(l,p.position(),SoundEvents.EVOKER_CAST_SPELL,1.1f,.56f);
        for(int j=0;j<chosen.size();j++){
            LivingEntity target=chosen.get(j);
            mark(l,p,target,200);
            // Soul traps root a target briefly while visible manifestations emerge.
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,32,2,false,false));
            visual(l,p,HADES,3,target.position(),UP,1.6f,32);
            double angle=j*Math.PI*2/3;
            Vec3 spawn=target.position().add(Math.cos(angle)*2.0,1.0,Math.sin(angle)*2.0);
            OlympianAbilities.schedule(l,5,()->summon(l,p,target,spawn,empowered));
        }
        return true;
    }
    private static void summon(ServerLevel l,ServerPlayer p,LivingEntity target,Vec3 spawn,boolean empowered){
        if(!active(l,p,spawn)||!valid(p,target)||!marked(l,p,target))return;
        BoundWraith w=new BoundWraith(l);
        w.setPos(spawn);w.setBoundOrigin(BlockPos.containing(spawn));
        w.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
        w.setDropChance(EquipmentSlot.MAINHAND,0);
        if(!l.addFreshEntity(w))return;
        visual(l,p,HADES,3,spawn,UP,1.5f,15);
        shade(l,p,w,target,empowered,0,0);
    }
    private static void shade(ServerLevel l,ServerPlayer p,BoundWraith w,LivingEntity target,boolean empowered,int age,int attacks){
        if(w.isRemoved())return;
        if(age>=80||attacks>=3||!active(l,p,w.position())||!valid(p,target)||!marked(l,p,target)){w.discard();return;}
        Vec3 pos=w.position(),toward=mid(target).subtract(pos);
        double distance=toward.length();
        Vec3 move=toward.normalize().scale(empowered?.66:.53);
        w.setDeltaMovement(move);
        // Actual visual entity follows independent of hostile AI; only our script attacks.
        w.setPos(pos.add(move));
        float yaw=(float)(Math.atan2(-move.x,move.z)*180/Math.PI);
        w.setYRot(yaw);w.setYHeadRot(yaw);w.setIsCharging(distance<2.5);
        int done=attacks;
        if(distance<1.8&&age%12==0){
            visual(l,p,HADES,3,mid(target),toward,1.3f,10);
            cue(l,mid(target),SoundEvents.CONDUIT_ATTACK_TARGET,.65f,.49f);
            OlympianAbilities.damage(l,p,target,empowered?13:11);
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,24,0,false,false));
            done++;
        }
        int next=done;
        OlympianAbilities.schedule(l,2,()->shade(l,p,w,target,empowered,age+2,next));
    }
    private static void judgment(ServerLevel l,ServerPlayer p,Vec3 at,double radius,int energy,int n,Set<UUID> bound){
        if(!active(l,p,at))return;
        if(n==0||n==6)cue(l,at,n==0?SoundEvents.WARDEN_SONIC_CHARGE:SoundEvents.ENDER_DRAGON_GROWL,1.1f,.65f);
        if(n==0||n==6||n==10)visual(l,p,HADES,3,at,DOWN,(float)radius,16);
        for(LivingEntity e:nearby(l,p,at,radius)){
            if(n<3&&bound.size()<MAX_TARGETS&&bound.add(e.getUUID())){
                mark(l,p,e,200);
                Vec3 chain=mid(e).subtract(at);
                visual(l,p,HADES,2,at,chain,(float)Math.max(1,chain.length()),8);
            }
            if(!bound.contains(e.getUUID()))continue;
            // Anchored in place, not pulled to centre. Chains first, judgment later.
            e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,10,n<6?5:2,false,false));
            Vec3 v=e.getDeltaMovement();e.setDeltaMovement(v.x*.10,Math.min(v.y,.05),v.z*.10);
            if(n==2)OlympianAbilities.damage(l,p,e,14);
            if(n==6)OlympianAbilities.damage(l,p,e,18+energy*2);
            if(n==10){
                OlympianAbilities.damage(l,p,e,20+energy);
                marks(l).remove(e.getUUID());
                OlympianAbilities.push(e,e.position().subtract(at),.85,.18);
            }
        }
    }
    private static boolean oreSight(ServerLevel l,ServerPlayer p){
        BlockPos center=p.blockPosition(),best=null;double dist=Double.POSITIVE_INFINITY;
        for(int dy=-8;dy<=4;dy++)for(int dz=-10;dz<=10;dz++)for(int dx=-10;dx<=10;dx++){
            int ds=dx*dx+dy*dy+dz*dz;if(ds>100||ds>=dist)continue;
            BlockPos q=center.offset(dx,dy,dz);
            if(!l.isInWorldBounds(q)||!l.hasChunkAt(q))continue;
            var state=l.getBlockState(q);String path=BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            if(!state.is(BlockTags.ORES)&&!path.endsWith("_ore")&&!path.equals("ancient_debris")&&!path.contains("stormvein"))continue;
            best=q.immutable();dist=ds;
        }
        if(best==null){info(p,"Chthonic Sight: no ore within 10 blocks.");return false;}
        Vec3 end=Vec3.atCenterOf(best),begin=p.getEyePosition();
        for(int j=1;j<=12;j++){
            Vec3 q=begin.lerp(end,j/13.0);
            l.sendParticles(p,ParticleTypes.SOUL_FIRE_FLAME,true,true,q.x,q.y,q.z,2,.025,.025,.025,0);
        }
        cue(l,p.position(),SoundEvents.BEACON_POWER_SELECT,.6f,.72f);
        info(p,"Chthonic Sight: ore detected "+Math.round(Math.sqrt(dist))+" blocks away.");
        return true;
    }
}

