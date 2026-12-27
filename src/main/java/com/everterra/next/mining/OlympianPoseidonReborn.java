package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Original Poseidon combat volumes: condensed jet, undulating sea serpent,
 * ocean breaker and breaching leviathan, plus a dry terrestrial earthquake. */
public final class OlympianPoseidonReborn {
    private OlympianPoseidonReborn(){}
    public static final int JET=23,SERPENT=24,BREAKER=25,LEVIATHAN=26,FAULT=27;
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final int MAX_ACTORS=6,MAX_HITS=24;
    private static final Map<ServerLevel,Map<UUID,Actor>> ACTIVE=new WeakHashMap<>();
    private record Actor(UUID owner,Vec3 origin,Vec3 direction,double range,int style,int duration,long born,int charge,boolean sea,boolean condensed,
                         String soundKey,Set<UUID> hit,Set<UUID> backwash){}
    public static boolean cast(ServerLevel l,ServerPlayer p,ItemStack stack,int mode,int charge){
        boolean alt=mode==1,pulse=mode==2;
        var water=OlympianOceanDominion.liftSource(l,p);
        boolean dry=water==null;
        int style,duration;double range;Vec3 from,dir;
        boolean sea=water!=null&&water.waters()==OlympianOceanDominion.Waters.SEA;
        Vec3 aim=OlympianAbilities.aim(l,p,alt?40:34);
        if(pulse){style=JET;duration=22;range=dry?6.5:Math.clamp(7+water.radius()*1.9,8,15);from=dry?p.getEyePosition().add(p.getLookAngle().scale(.65)).add(0,-.4,0):water.center().add(0,.15,0);dir=p.getLookAngle().normalize();range=clipLoaded(l,p,style,from,dir,range);if(range<.8)return false;
        }else if(dry){
            style=FAULT;duration=alt?36:28;range=alt?12.0:8.5;from=p.position().add(0,.16,0);dir=flat(p.getLookAngle());
        }else{
            from=water.center().add(0,.03,0);Vec3 delta=aim.subtract(from);
            dir=delta.lengthSqr()<1?p.getLookAngle().normalize():delta.normalize();
            boolean tiny=water.connectedColumns()<=5||water.radius()<1.35;
            if(!alt){
                style=tiny?JET:SERPENT;
                range=tiny?Math.clamp(7+water.radius()*4,8,14):sea?Math.clamp(24+water.radius()*2,26,36):Math.clamp(12+water.radius()*3.2,15,27);
                duration=style==JET?17:32;
                // Measured source controls range; do not overshoot a wall far behind the intended aim.
                range=Math.min(range,Math.max(2.0,delta.length()));
            }else if(sea){
                style=BREAKER;dir=flat(dir);range=Math.clamp(24+charge*2.8,28,38);duration=68;
            }else{
                style=tiny?JET:LEVIATHAN;range=tiny?8+charge*.7:Math.clamp(9+water.radius()*2+charge,13,24);
                duration=tiny?24:46;
                range=Math.min(range,Math.max(3,delta.length()));
            }
            range=clipLoaded(l,p,style,from,dir,range);
            if(range<.8){info(p,"Water's path is blocked.");return false;}
        }
        var actors=ACTIVE.computeIfAbsent(l,k->new HashMap<>());
        long now=l.getGameTime();actors.values().removeIf(a->now-a.born>=a.duration+20L);
        if(actors.containsKey(p.getUUID())){info(p,"Your water is still in motion.");return false;}
        if(actors.size()>=MAX_ACTORS){info(p,"Too many active divine currents.");return false;}
        String soundKey=pulse?(dry?"brine_pulse":"current_pulse"):switch(style){
            case JET->"aquifer_spear";case SERPENT->"thalassic_serpent";case BREAKER->"ocean_breaker";
            case LEVIATHAN->"leviathans_maw";default->alt?"earth_shaker_wrath":"earth_shaker";
        };
        Actor a=new Actor(p.getUUID(),from,dir,range,style,duration,now,alt?charge:0,sea,dry&&pulse,soundKey,new HashSet<>(),new HashSet<>());
        actors.put(p.getUUID(),a);
        OlympianSpellVisualPayload.send(l,p,3,style,from,dir,(float)range,duration);
        LegendarySounds.play(l,from,"poseidon."+a.soundKey+".cast",style==BREAKER?1.2f:.95f);
        info(p,pulse?(dry?"Brine Pulse":"Current Pulse"):style==FAULT&&alt?"Earth-Shaker Wrath":switch(style){case JET->"Aquifer Spear";case SERPENT->"Thalassic Serpent";case BREAKER->"Sea Sovereign: Ocean Breaker";case LEVIATHAN->"Leviathan's Maw";default->"Earth-Shaker";});
        tick(l,p,stack,a,0);
        return true;
    }
    public static Vec3 flat(Vec3 d){Vec3 f=new Vec3(d.x,0,d.z);return f.lengthSqr()<.0001?new Vec3(0,0,1):f.normalize();}
    private static void info(ServerPlayer p,String message){p.sendOverlayMessage(Component.literal(message));}
    private static void cue(ServerLevel l,Vec3 at,SoundEvent s,float volume,float pitch){
        if(l.hasChunkAt(BlockPos.containing(at)))l.playSound(null,BlockPos.containing(at),s,SoundSource.PLAYERS,volume,pitch);
    }
    private static boolean active(ServerLevel l,ServerPlayer p,Actor a){return p.level()==l&&p.isAlive()&&!p.isRemoved()&&p.position().distanceToSqr(a.origin)<128*128;}
    /** Same trajectory for world-space water mesh and server swept collision. */
    public static Vec3 path(int style,Vec3 origin,Vec3 d,double distance,double fraction){
        double t=Math.clamp(fraction,0,1);
        Vec3 side=flat(d).cross(UP).normalize();
        if(style==BREAKER)return origin.add(flat(d).scale(distance*t));
        double height=switch(style){case JET->.2;case SERPENT->1.25+distance*.085;case LEVIATHAN->2.1+distance*.36;default->0;};
        double curve=(style==SERPENT?Math.sin(t*Math.PI*3)*Math.sin(Math.PI*t)*Math.min(1.7,distance*.065):0);
        return origin.add(d.scale(distance*t)).add(0,Math.sin(Math.PI*t)*height,0).add(side.scale(curve));
    }
    public static double travelFraction(int style,double age,double duration){
        if(style==BREAKER)return Math.clamp((age-9)/(duration-26),0,1);
        if(style==JET)return Math.clamp((age-2)/(duration-5),0,1);
        return Math.clamp((age-5)/(duration-11),0,1);
    }
    public static double serpentRadius(int style,double range){
        return switch(style){case JET->Math.clamp(range*.045,.45,.72);case SERPENT->Math.clamp(range*.069,.85,2.45);
            case LEVIATHAN->Math.clamp(range*.105,1.05,2.6);default->1;};
    }
    public static double waveWidth(double range){return Math.clamp(range*.42,4,16);}
    public static double waveHeight(double range){return Math.clamp(range*.22,2.5,8.5);}
    /** Signed native free-surface offset of the moving tsunami. Both native
     * ocean sides call the same function; MarineCoast independently gates wet terrain. */
    public static double tsunamiHeight(Vec3 origin,Vec3 direction,double range,double duration,double age,double x,double z){
        if(age<7||age>=duration)return 0;
        Vec3 d=flat(direction),side=d.cross(UP);Vec3 delta=new Vec3(x-origin.x,0,z-origin.z);
        double along=delta.dot(d),cross=delta.dot(side),width=waveWidth(range);
        if(along< -6||along>range+9||Math.abs(cross)>width+3)return 0;
        double fade=Math.clamp(Math.min((age-7)/5,(duration-age)/10),0,1);
        double lateral=Math.clamp((width+3-Math.abs(cross))/5,0,1);lateral=lateral*lateral*(3-2*lateral);
        boolean recede=age>duration-17;
        double f=recede?Math.clamp(1-(age-(duration-17))/17.0,0,1):travelFraction(BREAKER,age,duration);
        double distance=along-range*f,crest=Math.exp(-distance*distance/12.5);
        double trailing=Math.exp(-Math.pow(distance+5,2)/24.0);
        return fade*lateral*(recede?-1.4*crest:waveHeight(range)*.88*crest-.72*trailing);
    }
    public static double seaHeightOffset(ServerLevel level,double x,double z,double tick){
        var actors=ACTIVE.get(level);if(actors==null)return 0;
        double result=0;
        for(Actor a:actors.values())if(a.sea&&a.style==BREAKER)
            result+=tsunamiHeight(a.origin,a.direction,a.range,a.duration,tick-a.born,x,z);
        return Math.clamp(result,-2.5,8.5);
    }
    /** Confirm the advertised arc traverses already-loaded terrain. Recompute
     * shorter paths when a solid wall clips the planned arc. No chunk tickets. */
    private static double clipLoaded(ServerLevel l,ServerPlayer p,int style,Vec3 origin,Vec3 d,double range){
        for(int attempt=0;attempt<3;attempt++){
            double full=range;Vec3 before=origin.add(0,.14,0);
            int n=Math.clamp((int)Math.ceil(full*1.5),6,64);
            for(int i=1;i<=n;i++){
                Vec3 q=path(style,origin,d,full,i/(double)n).add(0,.14,0);
                if(style==BREAKER)q=q.add(0,.45,0);
                if(!l.hasChunkAt(BlockPos.containing(q))){range=Math.min(range,full*(i-1)/(double)n);break;}
                // Crest may wash onto low banks; its base cannot burst through tall obstacles.
                var block=l.clip(new ClipContext(before,q,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
                if(block.getType()==HitResult.Type.BLOCK){range=Math.min(range,full*Math.max(.10,(i-1)/(double)n));break;}
                before=q;
            }
            if(range>=full-.04||range<1)break;
        }
        return range;
    }
    private static void tick(ServerLevel l,ServerPlayer p,ItemStack stack,Actor a,int age){
        var map=ACTIVE.get(l);
        if(map==null||map.get(a.owner)!=a)return;
        if(!active(l,p,a)||age>=a.duration){map.remove(a.owner,a);return;}
        if(a.style==FAULT)fault(l,p,stack,a,age);
        else if(a.style==BREAKER)breaker(l,p,a,age);
        else serpent(l,p,stack,a,age);
        OlympianAbilities.schedule(l,2,()->tick(l,p,stack,a,age+2));
    }
    private static List<Entity> entities(ServerLevel l,ServerPlayer p,Vec3 center,double width,double vertical){
        return l.getEntities(p,new AABB(center,center).inflate(width,vertical,width),e->eligible(p,e)).stream()
            .sorted(Comparator.comparingDouble(e->e.position().distanceToSqr(center))).limit(48).toList();
    }
    private static boolean eligible(ServerPlayer p,Entity e){
        if(!e.isAlive()||e.isRemoved()||e.isSpectator()||e.isPassenger())return false;
        if(e instanceof Player u&&u.getAbilities().flying)return false;
        if(e instanceof AbstractBoat||e instanceof ItemEntity||e instanceof ExperienceOrb)return true;
        return e instanceof LivingEntity le&&!OlympianLegendarySkills.isBoundWraith(le)&&OlympianAbilities.valid(p,le);
    }
    private static void impulse(Entity e,Vec3 force){
        Vec3 next=e.getDeltaMovement().add(force);
        e.setDeltaMovement(Math.clamp(next.x,-1.8,1.8),Math.clamp(next.y,-.7,1.15),Math.clamp(next.z,-1.8,1.8));e.push(0,0,0);
        if(e instanceof ServerPlayer sp)sp.connection.send(new ClientboundSetEntityMotionPacket(e));
        else if(e instanceof AbstractBoat&&e.getControllingPassenger() instanceof ServerPlayer sp)
            sp.connection.send(new ClientboundSetEntityMotionPacket(e));
    }
    private static Vec3 mid(Entity e){return e.position().add(0,e.getBbHeight()*.5,0);}
    private static double distance(Vec3 q,Vec3 a,Vec3 b){Vec3 d=b.subtract(a);double t=Math.clamp(q.subtract(a).dot(d)/Math.max(.0001,d.lengthSqr()),0,1);return q.distanceTo(a.add(d.scale(t)));}
    private static void serpent(ServerLevel l,ServerPlayer p,ItemStack stack,Actor a,int age){
        double t=travelFraction(a.style,age,a.duration),prev=travelFraction(a.style,Math.max(0,age-2),a.duration);
        if(t<=0)return;
        Vec3 tip=path(a.style,a.origin,a.direction,a.range,t),last=path(a.style,a.origin,a.direction,a.range,prev);
        if(!l.hasChunkAt(BlockPos.containing(tip)))return;
        double radius=serpentRadius(a.style,a.range);
        Vec3 mid=tip.lerp(last,.5),forward=flat(tip.subtract(last));
        for(Entity e:entities(l,p,mid,radius+2.2,radius+2.1)){
            if(distance(mid(e),last,tip)>radius+Math.max(.28,e.getBbWidth()*.4))continue;
            impulse(e,forward.scale(a.condensed?.52:a.style==JET?.84:1.12).add(0,a.condensed?.13:a.style==LEVIATHAN?.55:.27,0));
            if(e instanceof LivingEntity le&&a.hit.size()<MAX_HITS&&a.hit.add(e.getUUID())){
                float damage=a.condensed?16:a.style==JET?28:a.style==SERPENT?33:40;
                OlympianAbilities.damage(l,p,le,damage);
                if(a.hit.size()==1)LegendarySounds.play(l,mid(e),"poseidon."+a.soundKey+".impact",.95f);
            }
        }
        if(t>=1&&prev<1){if(a.hit.isEmpty())LegendarySounds.play(l,tip,"poseidon."+a.soundKey+".impact",.9f);
            if(a.style==LEVIATHAN)for(Entity e:entities(l,p,tip,radius*2.1,radius*1.5)){
                if(e.position().distanceToSqr(tip)>radius*radius*4)continue;
                impulse(e,flat(e.position().subtract(tip)).scale(.95).add(0,.34,0));
                if(e instanceof LivingEntity le&&a.backwash.size()<MAX_HITS&&a.backwash.add(e.getUUID()))
                    OlympianAbilities.damage(l,p,le,20+a.charge*2);
            }
        }
    }
    private static void breaker(ServerLevel l,ServerPlayer p,Actor a,int age){
        double f=travelFraction(BREAKER,age,a.duration);if(age<9)return;
        boolean back=age>a.duration-17;
        if(back)f=Math.clamp(1-(age-(a.duration-17))/17.0,0,1);
        Vec3 d=flat(a.direction),side=d.cross(UP).normalize(),at=a.origin.add(d.scale(a.range*f));
        if(!l.hasChunkAt(BlockPos.containing(at)))return;
        double width=waveWidth(a.range),height=waveHeight(a.range);
        if(age==10)LegendarySounds.play(l,at,"poseidon.ocean_breaker.impact",1.25f);
        if(age==a.duration-16)LegendarySounds.play(l,at,"poseidon.ocean_breaker.backwash",1.05f);
        for(Entity e:entities(l,p,at.add(0,height*.35,0),width+2.4,height+1.6)){
            Vec3 delta=mid(e).subtract(at);
            if(Math.abs(delta.dot(side))>width||Math.abs(delta.dot(d))>2.8||delta.y>height||delta.y< -2.8)continue;
            double waveForce=(e.isInWater()||e instanceof AbstractBoat)?1.12:.8;
            impulse(e,d.scale(back?-waveForce*.71:waveForce).add(0,back?.02:.48,0));
            Set<UUID> ledger=back?a.backwash:a.hit;
            if(e instanceof LivingEntity le&&ledger.size()<MAX_HITS&&ledger.add(e.getUUID()))
                OlympianAbilities.damage(l,p,le,back?18+2*a.charge:34+Math.min(6,a.charge*2));
        }
    }
    private static void fault(ServerLevel l,ServerPlayer p,ItemStack stack,Actor a,int age){
        if(age<4)return;
        double rad=a.range*Math.clamp((age-4)/(double)(a.duration-7),0,1);
        for(Entity e:entities(l,p,a.origin,rad+1.8,2.5)){
            double dist=Math.hypot(e.getX()-a.origin.x,e.getZ()-a.origin.z);
            if(Math.abs(dist-rad)>1.8)continue;
            Vec3 away=flat(e.position().subtract(a.origin));
            boolean charged=a.charge>=2;impulse(e,away.scale(a.hit.contains(e.getUUID())?.18:charged?1.45:1.08).add(0,a.hit.contains(e.getUUID())?.08:charged?.92:.62,0));
            if(e instanceof LivingEntity le&&a.hit.size()<MAX_HITS&&a.hit.add(e.getUUID())){
                OlympianAbilities.damage(l,p,le,a.charge>=2?34:30);if(a.charge>=2)OlympianAbilities.schedule(l,12,()->{if(active(l,p,a)&&OlympianAbilities.valid(p,le)&&le.position().distanceToSqr(a.origin)<a.range*a.range*1.5){OlympianAbilities.damage(l,p,le,12);impulse(le,flat(le.position().subtract(a.origin)).scale(.85).add(0,.40,0));}});
            }
        }
        // Actual terrain fragments are sampled, not removed.
        if(age%6==0){
            if(age==6)LegendarySounds.play(l,a.origin,"poseidon."+a.soundKey+".impact",a.charge>=2?1.2f:.98f);
            if(age==24&&a.charge>=2)LegendarySounds.play(l,a.origin,"poseidon.earth_shaker_wrath.tail",.88f);
            for(int j=0;j<7;j++){
                double theta=j*Math.PI*2/7+age*.2;Vec3 q=a.origin.add(Math.cos(theta)*rad,-.15,Math.sin(theta)*rad);
                BlockPos b=BlockPos.containing(q).below();if(!l.hasChunkAt(b))continue;
                var state=l.getBlockState(b);if(!state.isAir())l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,state),q.x,q.y+.4,q.z,2,.2,.23,.2,.15);
            }
        }
    }
}

