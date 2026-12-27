package com.everterra.next.mining;

import com.everterra.next.boss.OlympusBossEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Player-owned Aion time abilities. Server-authoritative targets/impacts,
 * local reversible control, cooldown and lifetime enforced by the shared director.
 * No boss skill or global tick/terrain rewinding. */
public final class AionAbilities {
    private static final int KIND=0;
    private static final int[] DURATION=DivineAscendantSystem.DURATION[KIND], RADIUS=DivineAscendantSystem.RADIUS[KIND],
        RELEASE=DivineAscendantSystem.RELEASE[KIND];
    private static final Identifier WALK=Identifier.fromNamespaceAndPath("everterra_next","aion_epoch_movement"),
        HASTE=Identifier.fromNamespaceAndPath("everterra_next","aion_epoch_attack");
    private record Memory(ServerLevel level,Vec3 pos,Vec3 direction,float damage,long tick){}
    private static final Map<ServerPlayer,ArrayDeque<Memory>> HISTORY=new WeakHashMap<>();
    /** Shared ownership avoids restoring a projectile to zero when two
     * independent, simultaneous domains capture the same projectile. */
    private static final class Frozen {
        final Vec3 velocity; final boolean noGravity; final Set<UUID> owners=new HashSet<>();
        Frozen(Projectile p){velocity=p.getDeltaMovement();noGravity=p.isNoGravity();}
    }
    private static final Map<Projectile,Frozen> FROZEN=new WeakHashMap<>();
    private AionAbilities(){}
    public static boolean cast(ServerLevel l,ServerPlayer p,int mode){
        if(mode<0||mode>=DURATION.length||!DivineAscendantSystem.active(p,KIND,mode))return false;
        return switch(mode){
            case 0->decay(l,p);
            case 1->lock(l,p);
            case 2->paradox(l,p);
            case 3->epoch(l,p);
            case 4->ages(l,p);
            case 5->reversal(l,p);
            case 6->step(l,p);
            case 7->future(l,p);
            case 8->recurrence(l,p);
            case 9->zero(l,p);
            default->false;
        };
    }
    private static Vec3 dir(Vec3 v){Vec3 flat=new Vec3(v.x,0,v.z);return flat.lengthSqr()>.001?flat.normalize():new Vec3(0,0,1);}
    private static Vec3 facing(ServerPlayer p){return dir(p.getLookAngle());}
    private static boolean loaded(ServerLevel l,Vec3 c){
        BlockPos b=BlockPos.containing(c);return l.hasChunkAt(b)&&l.getWorldBorder().isWithinBounds(b)&&l.isInWorldBounds(b);
    }
    private static Vec3 target(ServerLevel l,ServerPlayer p,double range){
        Vec3 view=facing(p),origin=p.position(),ray=OlympianAbilities.aim(l,p,range);
        // Aimed positions remain valid in empty terrain (no kill gate), but
        // hostile/eligible nearby targets in the player's arc are preferred.
        var close=DivineAscendantSystem.targets(l,p,origin,range).stream()
            .filter(e->e.position().subtract(origin).horizontalDistanceSqr()>.4&&dir(e.position().subtract(origin)).dot(view)>.42)
            .min(Comparator.comparingDouble(e->e.position().distanceToSqr(ray)+.18*e.position().distanceToSqr(origin)));
        Vec3 center=close.map(Entity::position).orElse(new Vec3(ray.x,Math.clamp(ray.y,origin.y-2.0,origin.y+2.0),ray.z));
        if(center.distanceToSqr(origin)<2.25)center=origin.add(view.scale(Math.min(5,range)));
        if(!loaded(l,center))center=origin;
        return center;
    }
    private static void visual(ServerLevel l,ServerPlayer p,int mode,int stage,Vec3 at,Vec3 d,double radius,int ticks){
        if(!loaded(l,at))return;DivineAscendantSystem.visual(l,p,KIND,mode,stage,at,d,(float)radius,ticks);
    }
    private static void sound(ServerLevel l,Vec3 at,SoundEvent e,float volume,float pitch){
        if(loaded(l,at))l.playSound(null,BlockPos.containing(at),e,SoundSource.PLAYERS,volume,pitch);
    }
    private static void job(ServerLevel l,ServerPlayer p,int mode,int tick,Runnable r){DivineAscendantSystem.schedule(l,p,KIND,mode,tick,r);}
    private static List<LivingEntity> targets(ServerLevel l,ServerPlayer p,Vec3 c,double r){
        if(!loaded(l,c))return List.of();return DivineAscendantSystem.targets(l,p,c,r);
    }
    private static boolean major(LivingEntity e){return e instanceof OlympusBossEntity||e.getMaxHealth()>120||e instanceof Player;}
    private static void arrest(LivingEntity e,int ticks){
        // Players/major bosses are slowed, not immobile. Effects are short
        // lived and never write a base attribute or affect the world clock.
        if(!major(e)){e.setDeltaMovement(new Vec3(0,Math.clamp(e.getDeltaMovement().y,-.10,.10),0));e.push(0,0,0);}
        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,ticks,major(e)?1:5,true,false));
        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,ticks,major(e)?0:1,true,false));
    }
    private static void hit(ServerLevel l,ServerPlayer p,LivingEntity e,float amount){
        DivineAscendantSystem.damage(l,p,e,amount);
    }
    private static void burst(ServerLevel l,ServerPlayer p,int mode,Vec3 c,Vec3 d,double r,float damage,int soundPitch){
        for(LivingEntity e:targets(l,p,c,r))hit(l,p,e,damage);
        visual(l,p,mode,1,c,d,r,22);
        sound(l,c,SoundEvents.WARDEN_SONIC_BOOM,1.10f,Math.clamp(soundPitch*.1f,.5f,1.6f));
    }
    private static void modify(AttributeInstance instance,Identifier key,double value){
        if(instance==null)return;
        instance.removeModifier(key);
        instance.addTransientModifier(new AttributeModifier(key,value,AttributeModifier.Operation.ADD_VALUE));
    }
    private static void remove(AttributeInstance instance,Identifier key){if(instance!=null)instance.removeModifier(key);}
    private static Identifier unique(String prefix,ServerPlayer p){return Identifier.fromNamespaceAndPath("everterra_next",prefix+"_"+p.getUUID().toString());}
    /** Real melee memory, never captures recursively played attacks. */
    public static void recordMelee(ServerPlayer p,LivingEntity target){
        if(!p.isAlive()||p.isSpectator()||p.level()!=target.level()||OlympianWeapons.kind(p.getMainHandItem())!=KIND)return;
        float dmg=(float)Math.clamp(p.getAttributeValue(Attributes.ATTACK_DAMAGE)*.65,10,26);
        remember(p,target.position(),dir(target.position().subtract(p.position())),dmg);
    }
    /** Shared actual hit callback; mode 8 replay cannot become new history. */
    public static void recordImpact(ServerPlayer p,LivingEntity target,float amount,int mode){
        if(mode==8||mode<0||mode>9||!Float.isFinite(amount)||amount<=0||p.level()!=target.level())return;
        remember(p,target.position(),dir(target.position().subtract(p.position())),Math.clamp(amount*.55f,8,26));
    }
    private static void remember(ServerPlayer p,Vec3 at,Vec3 d,float amount){
        var q=HISTORY.computeIfAbsent(p,k->new ArrayDeque<>());
        long tick=p.level().getGameTime();
        q.removeIf(x->x.level()!=p.level()||tick-x.tick()>280);
        if(q.peekLast()!=null&&q.peekLast().tick()==tick&&q.peekLast().pos().distanceToSqr(at)<1)return;
        q.addLast(new Memory(p.level(),at,d,amount,tick));
        while(q.size()>8)q.removeFirst();
    }
    /** V: five progressive aging marks, each lowers armor temporarily
     * and deals damage; entire field remains at recorded world position. */
    private static boolean decay(ServerLevel l,ServerPlayer p){
        int mode=0;Vec3 center=target(l,p,19),d=dir(center.subtract(p.position()));double radius=RADIUS[mode];
        visual(l,p,mode,0,center,d,radius,DURATION[mode]);
        sound(l,center,SoundEvents.AMETHYST_BLOCK_RESONATE,1.04f,.62f);
        Identifier key=unique("aion_decay",p);Map<LivingEntity,Integer> marks=new LinkedHashMap<>();
        DivineAscendantSystem.onCleanup(p,()->marks.keySet().forEach(e->remove(e.getAttribute(Attributes.ARMOR),key)));
        for(int k=0;k<5;k++){
            int step=k;job(l,p,mode,28+k*16,()->{
                for(LivingEntity e:targets(l,p,center,radius)){
                    if(!marks.containsKey(e)&&marks.size()>=32)continue;
                    int n=Math.min(5,marks.getOrDefault(e,0)+1);marks.put(e,n);
                    double cap=major(e)?-.6*n:-1.4*n;
                    modify(e.getAttribute(Attributes.ARMOR),key,cap);
                    arrest(e,18);hit(l,p,e,step==4?33:17+step);
                    visual(l,p,mode,1,e.position(),d,Math.max(1.15,e.getBbHeight()*.7),18);
                }
                if(step==4){visual(l,p,mode,1,center,d,radius,22);sound(l,center,SoundEvents.WARDEN_SONIC_BOOM,1.1f,.72f);}
                else sound(l,center,SoundEvents.AMETHYST_BLOCK_CHIME,.92f,.72f+step*.11f);
            });
        }
        return true;
    }
    /** B: local time prison arrests movement and hostile projectiles.
     * Concurrent freeze ownership and cleanup are independent of cast success. */
    private static boolean lock(ServerLevel l,ServerPlayer p){
        int mode=1;Vec3 center=target(l,p,18),d=dir(center.subtract(p.position()));double radius=RADIUS[mode];
        visual(l,p,mode,0,center,d,radius,DURATION[mode]);
        sound(l,center,SoundEvents.BEACON_POWER_SELECT,1.12f,.61f);
        Set<Projectile> held=new LinkedHashSet<>();DivineAscendantSystem.onCleanup(p,()->releaseAll(held,p.getUUID()));
        for(int t=RELEASE[mode];t<96;t+=2)job(l,p,mode,t,()->{
            for(LivingEntity e:targets(l,p,center,radius))arrest(e,7);
            freeze(l,p,center,radius,held);
        });
        job(l,p,mode,96,()->{
            releaseAll(held,p.getUUID());burst(l,p,mode,center,d,radius,30,8);
        });
        return true;
    }
    /** R: five recorded, spatially separate afterimage attacks plus
     * final convergence. Target overlap is capped, not recursive. */
    private static boolean paradox(ServerLevel l,ServerPlayer p){
        int mode=2;Vec3 center=target(l,p,18),d=dir(center.subtract(p.position()));double radius=RADIUS[mode];
        visual(l,p,mode,0,center,d,radius,DURATION[mode]);
        sound(l,center,SoundEvents.AMETHYST_BLOCK_RESONATE,1.10f,.67f);
        Map<UUID,Integer> hits=new HashMap<>();
        for(int i=0;i<5;i++){
            int k=i;double q=i*2*Math.PI/5+.34;
            Vec3 at=center.add(Math.cos(q)*radius*.36,0,Math.sin(q)*radius*.36);
            job(l,p,mode,18+i*16,()->{
                for(LivingEntity e:targets(l,p,at,radius*.62)){
                    int n=hits.getOrDefault(e.getUUID(),0);if(n>=3||hits.size()>=32&&n==0)continue;
                    hits.put(e.getUUID(),n+1);hit(l,p,e,21+k);arrest(e,10);
                }
                visual(l,p,mode,1,at,d,radius*.60,18);
                sound(l,at,SoundEvents.AMETHYST_BLOCK_CHIME,.92f,.9f+k*.09f);
            });
        }
        job(l,p,mode,104,()->burst(l,p,mode,center,d,radius,34,7));
        return true;
    }
    /** Z: actual accelerated attributes with cancellation-safe cleanup.
     * The field tracks real movement via fresh synchronized snapshots. */
    private static boolean epoch(ServerLevel l,ServerPlayer p){
        int mode=3;double radius=RADIUS[mode];
        AttributeInstance walk=p.getAttribute(Attributes.MOVEMENT_SPEED),att=p.getAttribute(Attributes.ATTACK_SPEED);
        DivineAscendantSystem.onCleanup(p,()->{remove(walk,WALK);remove(att,HASTE);});
        visual(l,p,mode,0,p.position(),facing(p),radius,24);
        Map<UUID,Integer> marks=new HashMap<>();
        job(l,p,mode,RELEASE[mode],()->{
            modify(walk,WALK,.055);modify(att,HASTE,1.4);DivineAscendantSystem.accelerateCooldowns(p,20);
            sound(l,p.position(),SoundEvents.BEACON_POWER_SELECT,.9f,1.40f);
        });
        for(int t=16;t<148;t+=16){
            int phase=t;
            job(l,p,mode,t,()->{
                Vec3 at=p.position(),d=dir(p.getDeltaMovement().lengthSqr()>.02?p.getDeltaMovement():p.getLookAngle());
                visual(l,p,mode,0,at,d,radius,26);
                if(phase%32==0){
                    if(phase==64)DivineAscendantSystem.accelerateCooldowns(p,20);
                    for(LivingEntity e:targets(l,p,at,radius*.76)){
                        int count=marks.getOrDefault(e.getUUID(),0);
                        if(count>=3||count==0&&marks.size()>=32)continue;
                        marks.put(e.getUUID(),count+1);hit(l,p,e,19);arrest(e,16);
                        visual(l,p,mode,1,e.position(),d,1.55,13);
                    }
                    sound(l,at,SoundEvents.AMETHYST_BLOCK_CHIME,.68f,1.6f);
                }
            });
        }
        job(l,p,mode,148,()->{
            remove(walk,WALK);remove(att,HASTE);
            visual(l,p,mode,1,p.position(),facing(p),radius,11);
            sound(l,p.position(),SoundEvents.AMETHYST_BLOCK_RESONATE,.82f,.83f);
        });
        return true;
    }
    /** X: monumental end-of-age sanctuary, actual progressively aging
     * hits, late localized stasis, then two bounded radial collapses. */
    private static boolean ages(ServerLevel l,ServerPlayer p){
        int mode=4;Vec3 center=target(l,p,24),d=dir(center.subtract(p.position()));double radius=RADIUS[mode];
        visual(l,p,mode,0,center,d,radius,DURATION[mode]);
        sound(l,center,SoundEvents.BEACON_POWER_SELECT,1.35f,.52f);
        Set<Projectile> held=new LinkedHashSet<>();DivineAscendantSystem.onCleanup(p,()->releaseAll(held,p.getUUID()));
        for(int tick:new int[]{54,90,123})job(l,p,mode,tick,()->{
            for(LivingEntity e:targets(l,p,center,radius)){
                arrest(e,24);hit(l,p,e,17);visual(l,p,mode,1,e.position(),d,Math.max(1.1,e.getBbHeight()*.8),18);
            }sound(l,center,SoundEvents.AMETHYST_BLOCK_RESONATE,1.08f,.65f);
        });
        for(int t=125;t<169;t+=2)job(l,p,mode,t,()->{for(LivingEntity e:targets(l,p,center,radius))arrest(e,6);freeze(l,p,center,radius,held);});
        job(l,p,mode,170,()->{
            releaseAll(held,p.getUUID());burst(l,p,mode,center,d,radius,46,6);
        });
        job(l,p,mode,190,()->burst(l,p,mode,center,d,radius*.77,38,8));
        return true;
    }
    /** Dedicated Reversal: a previously validated grounded server snapshot,
     * no inventory/equipment/XP restore and no resurrection. */
    private static boolean reversal(ServerLevel l,ServerPlayer p){
        int mode=5;var snapshot=DivineAscendantSystem.historical(p,65);
        if(snapshot==null)snapshot=DivineAscendantSystem.historical(p,45);
        if(snapshot==null||!loaded(l,snapshot.pos())){p.sendOverlayMessage(Component.literal("No safe time anchor yet. Hold Aion on stable ground."));return false;}
        var saved=snapshot;Vec3 source=p.position(),d=dir(source.subtract(saved.pos()));
        visual(l,p,mode,0,saved.pos(),d,Math.clamp(source.distanceTo(saved.pos()),2,10),DURATION[mode]);
        sound(l,source,SoundEvents.AMETHYST_BLOCK_RESONATE,1.05f,.53f);
        job(l,p,mode,RELEASE[mode],()->{
            Vec3 before=p.position();
            if(!DivineAscendantSystem.safeMove(l,p,saved.pos())){
                p.sendOverlayMessage(Component.literal("Time anchor interrupted by unsafe ground."));return;
            }
            // Restore health only from the bounded past sample; never revive.
            p.setHealth(Math.max(1,Math.min(p.getMaxHealth(),saved.hp())));
            Vec3 motion=saved.motion();if(motion.lengthSqr()>4)motion=motion.normalize().scale(2);
            p.setDeltaMovement(motion);p.resetFallDistance();p.push(0,0,0);
            visual(l,p,mode,1,before,d,3.1,20);visual(l,p,mode,1,p.position(),d,4.2,20);
            sound(l,p.position(),SoundEvents.AMETHYST_BLOCK_CHIME,1.07f,1.45f);
        });
        return true;
    }
    /** Chrono Step moves to a real recent safe position, not through
     * arbitrary client-provided coordinates. */
    private static boolean step(ServerLevel l,ServerPlayer p){
        int mode=6;var snapshot=DivineAscendantSystem.historical(p,24);
        if(snapshot==null||snapshot.pos().distanceToSqr(p.position())<.16)snapshot=DivineAscendantSystem.historical(p,42);
        if(snapshot==null||!loaded(l,snapshot.pos())||snapshot.pos().distanceToSqr(p.position())<.16){
            p.sendOverlayMessage(Component.literal("No recent distinct time step."));return false;}
        var saved=snapshot;Vec3 source=p.position(),d=dir(saved.pos().subtract(source));
        double distance=source.distanceTo(saved.pos());
        visual(l,p,mode,0,source,d,Math.clamp(distance*1.33,1,12),DURATION[mode]);
        sound(l,source,SoundEvents.AMETHYST_BLOCK_CHIME,.8f,1.30f);
        job(l,p,mode,RELEASE[mode],()->{
            Vec3 before=p.position();
            if(!DivineAscendantSystem.safeMove(l,p,saved.pos())){p.sendOverlayMessage(Component.literal("Time step blocked."));return;}
            p.setDeltaMovement(Vec3.ZERO);p.push(0,0,0);
            visual(l,p,mode,1,before,d,2.2,18);visual(l,p,mode,1,p.position(),d,2.8,23);
            sound(l,p.position(),SoundEvents.ENDERMAN_TELEPORT,.84f,1.34f);
        });
        return true;
    }
    /** Future Severance: no damage at charge; delayed hit in the recorded
     * region, with a visible curved breach before it manifests. */
    private static boolean future(ServerLevel l,ServerPlayer p){
        int mode=7;Vec3 center=target(l,p,20),d=dir(center.subtract(p.position()));double radius=RADIUS[mode];
        visual(l,p,mode,0,center,d,radius,DURATION[mode]);
        sound(l,center,SoundEvents.AMETHYST_BLOCK_RESONATE,1.10f,.57f);
        job(l,p,mode,RELEASE[mode],()->sound(l,center,SoundEvents.AMETHYST_BLOCK_CHIME,.86f,1.27f));
        job(l,p,mode,72,()->burst(l,p,mode,center,d,radius,52,8));
        return true;
    }
    /** Replay up to four actual eligible earlier hits at recorded locations.
     * Only current eligible targets receive reduced damage. No recursive
     * recording, terrain restoration or duplicated inventory. */
    private static boolean recurrence(ServerLevel l,ServerPlayer p){
        int mode=8;var q=HISTORY.get(p);long now=l.getGameTime();
        if(q==null){p.sendOverlayMessage(Component.literal("Record an Aion attack before using Eternal Recurrence."));return false;}
        List<Memory> records=q.stream().filter(e->e.level()==l&&now-e.tick()<=280&&loaded(l,e.pos())&&p.position().distanceToSqr(e.pos())<=38*38).toList();
        if(records.isEmpty()){p.sendOverlayMessage(Component.literal("No recent eligible time echoes."));return false;}
        records=List.copyOf(records.subList(Math.max(0,records.size()-4),records.size()));
        Vec3 focus=records.getLast().pos(),d=facing(p);
        visual(l,p,mode,0,focus,d,RADIUS[mode],DURATION[mode]);
        sound(l,focus,SoundEvents.BEACON_POWER_SELECT,.9f,.77f);
        Map<UUID,Integer> hits=new HashMap<>();
        int count=records.size();
        for(int k=0;k<count;k++){
            Memory mem=records.get(k);int tick=24+k*25;
            job(l,p,mode,tick,()->{
                // The recorded impact and visual replay are at the same location.
                double radius=4.5;
                for(LivingEntity e:targets(l,p,mem.pos(),radius)){
                    int n=hits.getOrDefault(e.getUUID(),0);
                    if(n>=3||n==0&&hits.size()>=32)continue;
                    hits.put(e.getUUID(),n+1);hit(l,p,e,mem.damage());arrest(e,12);
                }
                visual(l,p,mode,1,mem.pos(),mem.direction(),radius,22);
                sound(l,mem.pos(),SoundEvents.AMETHYST_BLOCK_CHIME,1.0f,.68f+nPitch(mem.tick()));
            });
        }
        q.clear(); // these attack events have now been consumed once.
        return true;
    }
    private static float nPitch(long tick){return (tick%7)*.08f;}
    /** Local supreme stasis. Captures eligible mobs/projectiles in a fixed
     * domain, lets time resume, then delivers bounded radial consequences.
     * Bosses and players retain movement; no server tick manipulation. */
    private static boolean zero(ServerLevel l,ServerPlayer p){
        int mode=9;Vec3 center=p.position(),d=facing(p);double radius=RADIUS[mode];
        visual(l,p,mode,0,center,d,radius,DURATION[mode]);
        sound(l,center,SoundEvents.WARDEN_SONIC_CHARGE,1.5f,.55f);
        Set<Projectile> held=new LinkedHashSet<>();Set<UUID> caught=new LinkedHashSet<>();
        DivineAscendantSystem.onCleanup(p,()->releaseAll(held,p.getUUID()));
        for(int tick=RELEASE[mode];tick<169;tick+=2)job(l,p,mode,tick,()->{
            for(LivingEntity e:targets(l,p,center,radius)){
                if(caught.size()<48||caught.contains(e.getUUID()))caught.add(e.getUUID());
                arrest(e,7);
            }
            freeze(l,p,center,radius,held);
        });
        job(l,p,mode,169,()->{
            releaseAll(held,p.getUUID());
            for(LivingEntity e:targets(l,p,center,radius))if(caught.contains(e.getUUID()))hit(l,p,e,58);
            visual(l,p,mode,1,center,d,radius,24);sound(l,center,SoundEvents.WARDEN_SONIC_BOOM,1.45f,.54f);
        });
        job(l,p,mode,184,()->burst(l,p,mode,center,d,radius*.96,36,7));
        job(l,p,mode,200,()->burst(l,p,mode,center,d,radius*.90,54,8));
        job(l,p,mode,220,()->burst(l,p,mode,center,d,radius*.74,46,10));
        return true;
    }
    private static void freeze(ServerLevel l,ServerPlayer caster,Vec3 at,double radius,Set<Projectile> held){
        if(!loaded(l,at))return;
        UUID who=caster.getUUID();double r2=radius*radius;
        for(var it=held.iterator();it.hasNext();){
            Projectile q=it.next();if(q.isRemoved()||q.level()!=l||q.position().distanceToSqr(at)>r2){release(q,who);it.remove();}
        }
        for(Entity e:l.getEntities(caster,new AABB(at,at).inflate(radius),x->x instanceof Projectile&&x.position().distanceToSqr(at)<=r2)){
            if(!(e instanceof Projectile p)||p.isRemoved()||held.size()>=24&&!held.contains(p))continue;
            Entity owner=p.getOwner();
            if(owner==null||owner==caster||owner instanceof LivingEntity mob&&!OlympianAbilities.valid(caster,mob))continue;
            Frozen frozen=FROZEN.computeIfAbsent(p,Frozen::new);frozen.owners.add(who);held.add(p);
            p.setNoGravity(true);p.setDeltaMovement(Vec3.ZERO);p.push(0,0,0);
        }
    }
    private static void release(Projectile p,UUID who){
        Frozen f=FROZEN.get(p);if(f==null)return;f.owners.remove(who);if(!f.owners.isEmpty())return;
        FROZEN.remove(p);
        if(!p.isRemoved()){Vec3 motion=f.velocity;if(motion.lengthSqr()>16)motion=motion.normalize().scale(4);
            p.setNoGravity(f.noGravity);p.setDeltaMovement(motion);p.push(0,0,0);}
    }
    private static void releaseAll(Set<Projectile> held,UUID who){for(Projectile p:held)release(p,who);held.clear();}
}
