package com.everterra.next.mining;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import java.util.*;
import java.util.function.*;

/** Moonfall, a bounded independent server timeline with swept colliding
 * projectiles. No fake damage rays, forced loads, terrain or weather edits. */
public final class Artemis98Moonfall {
    public static final int COOLDOWN=1200, DURATION=160, MAX_CASTS=12;
    private static final double RANGE=48, BASE_BOW_DAMAGE=20.0;
    private static final Map<ServerLevel,ArrayList<Cast>> ACTIVE=new WeakHashMap<>();
    private static final Map<String,Long> COUNTS=new HashMap<>();
    private static final SoundEvent[] SFX=new SoundEvent[6];
    private static final String[] NAMES={"invoke","moonrise","volley","arrow_impact","judgment","aftermath"};
    private static BiPredicate<ServerPlayer,LivingEntity> marked=(p,e)->false;
    private static BiConsumer<ServerPlayer,LivingEntity> applyMark=(p,e)->{};
    private static int serial;
    private Artemis98Moonfall(){}
    public static long count(String name){return COUNTS.getOrDefault(name,0L);}
    private static void countEvent(String key){COUNTS.merge(key,1L,Long::sum);}
    public static List<String> soundIds(){return Arrays.stream(NAMES).map(s->"artemis_moonfall."+s).toList();}
    public static void bindMarks(BiPredicate<ServerPlayer,LivingEntity> query,BiConsumer<ServerPlayer,LivingEntity> apply){marked=Objects.requireNonNull(query);applyMark=Objects.requireNonNull(apply);}
    public static void register(){
        Artemis98MoonfallPayload.register();
        for(int i=0;i<NAMES.length;i++){
            Identifier name=Identifier.fromNamespaceAndPath("everterra_next","artemis_moonfall."+NAMES[i]);
            SFX[i]=Registry.register(BuiltInRegistries.SOUND_EVENT,name,SoundEvent.createFixedRangeEvent(name,64));
        }
        ServerTickEvents.END_LEVEL_TICK.register(Artemis98Moonfall::tick);
        ServerLevelEvents.UNLOAD.register((s,l)->ACTIVE.remove(l));
    }
    private static class Shot {
        final int id,born,delay,duration;
        final Vec3 a;Vec3 b,c;UUID target;
        final boolean finale;
        Vec3 previous;
        Shot(int id,int born,int delay,int duration,Vec3 a,Vec3 b,Vec3 c,boolean finale){this.id=id;this.born=born;this.delay=delay;this.duration=duration;this.a=a;this.b=b;this.c=c;this.previous=a;this.finale=finale;}
        Vec3 at(double t){return Artemis98MoonfallPayload.path(a,b,c,t);}
    }
    private static final class Cast{
        final int id;
        final ServerPlayer owner;
        final long born;
        final Vec3 center,moon,eye;
        final boolean full,compact;
        final double radius;
        final ArrayList<Shot> shots=new ArrayList<>(28);
        final Map<UUID,Double> damage=new HashMap<>();
        int shotId;
        Cast(int id,ServerPlayer p,Vec3 c,Vec3 m,boolean full,boolean compact){this.id=id;owner=p;born=p.level().getGameTime();center=c;moon=m;eye=p.getEyePosition();this.full=full;this.compact=compact;radius=full?22:18;}
    }
    private static boolean loaded(ServerLevel l,Vec3 a,Vec3 b){
        int n=Math.clamp((int)Math.ceil(a.distanceTo(b)/4),1,32);
        for(int i=0;i<=n;i++)if(!l.hasChunkAt(BlockPos.containing(a.lerp(b,i/(double)n))))return false;
        return true;
    }
    private static HitResult clip(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){return l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));}
    private static boolean clear(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){return loaded(l,a,b)&&clip(l,p,a,b).getType()!=HitResult.Type.BLOCK;}
    private static Vec3 ground(ServerLevel l,ServerPlayer p,Vec3 c){
        Vec3 a=c.add(0,.20,0),b=c.add(0,-12,0);
        if(!loaded(l,a,b))return c;
        var hit=clip(l,p,a,b);
        return hit.getType()==HitResult.Type.BLOCK?hit.getLocation().add(0,.15,0):c;
    }
    private static boolean hostile(ServerPlayer p,LivingEntity e){
        return ArtemisTargets.valid(p,e);
    }
    private static List<LivingEntity> prey(ServerLevel l,Cast c){
        double r=c.radius;Vec3 at=c.center;
        return l.getEntitiesOfClass(LivingEntity.class,new AABB(at.add(-r,-8,-r),at.add(r,10,r)),e->ArtemisTargets.canLock(c.owner,e)&&e.position().distanceToSqr(at)<=r*r&&l.hasChunkAt(e.blockPosition()))
          .stream().sorted(Comparator.<LivingEntity,Boolean>comparing(e->!marked.test(c.owner,e)).thenComparingDouble(e->e.position().distanceToSqr(c.center))).limit(24).toList();
    }
    private static void sfx(ServerLevel l,Vec3 v,int i,float volume){l.playSound(null,v.x,v.y,v.z,SFX[i],SoundSource.PLAYERS,volume,1f);}
    private static void packet(ServerLevel l,Cast c,int mode,int shot,Vec3 a,Vec3 b,Vec3 d,int delay,int duration){Artemis98MoonfallPayload.send(l,c.owner,mode,c.id,shot,c.full,c.compact,a,b,d,delay,duration);}
    public static boolean cast(ServerPlayer p,boolean full){
        if(!p.isAlive()||p.isSpectator()||!p.getMainHandItem().is(Moonhunter96.BOW))return false;
        ServerLevel l=p.level();var list=ACTIVE.computeIfAbsent(l,k->new ArrayList<>());
        if(list.size()>=MAX_CASTS||list.stream().anyMatch(c->c.owner==p))return false;
        Vec3 eye=p.getEyePosition();if(!loaded(l,eye,eye.add(p.getLookAngle().scale(RANGE))))return false;
        Vec3 aim=OlympianAbilities.aim(l,p,RANGE);
        if(!loaded(l,p.position(),aim))return false;
        Vec3 c=ground(l,p,aim),low=c.add(0,.55,0),above=c.add(0,27,0);
        // Open sky gets actual 27-block lunar altitude. In a cave the same
        // gameplay uses a compact globe and trajectories launched in free air.
        var ceiling=clip(l,p,low,above);
        double room=ceiling.getType()==HitResult.Type.BLOCK?Math.max(.7,ceiling.getLocation().y-c.y):27;
        boolean compact=room<23;
        // The lunar globe is a real point in the world, not a camera overlay.
        // Compose the rising moon behind the aim point when possible, allowing
        // the complete disk to enter the player's vertical FOV while the damage
        // zone remains fixed at the selected ground position. No chunk loads.
        Vec3 horizontal=new Vec3(c.x-eye.x,0,c.z-eye.z);
        if(horizontal.lengthSqr()<.01)horizontal=new Vec3(p.getLookAngle().x,0,p.getLookAngle().z);
        if(horizontal.lengthSqr()<.01)horizontal=new Vec3(0,0,1);
        double distance=Math.hypot(c.x-eye.x,c.z-eye.z);
        double behind=Math.clamp(32-distance,0,19);
        Vec3 foot=c.add(horizontal.normalize().scale(behind));
        double height=compact?Math.max(.32,Math.min(6.0,room*.58)):Math.clamp((distance+behind)*.43,12,24)-(full?1.1:0);
        Vec3 moon=c.add(0,height,0);
        if(!compact&&behind>0&&loaded(l,foot,foot.add(0,height+7.5,0))&&clear(l,p,foot.add(0,.55,0),foot.add(0,height+7.5,0)))moon=foot.add(0,height,0);
        if(!compact&&!clear(l,p,c.add(0,.55,0),moon))moon=c.add(0,height,0);
        if(!loaded(l,c,moon))return false;
        serial=(serial+1)&0x7fffffff;
        Cast cast=new Cast(serial,p,c,moon,full,compact);list.add(cast);
        packet(l,cast,0,0,c,moon,cast.eye,0,DURATION);
        p.sendOverlayMessage(Component.literal(full?"Moonfall — Absolute Hunt":"Moonfall — The Final Hunt"));
        sfx(l,p.position(),0,.85f);countEvent(full?"cast.full":"cast.normal");return true;
    }
    private static void tick(ServerLevel l){
        var list=ACTIVE.get(l);if(list==null)return;
        for(var iter=list.iterator();iter.hasNext();){
            Cast c=iter.next();ServerPlayer p=c.owner;int t=(int)(l.getGameTime()-c.born);
            if(t>DURATION||p.isRemoved()||!p.isAlive()||p.level()!=l||p.isSpectator()||!l.hasChunkAt(BlockPos.containing(c.center))||(t<24&&!p.getMainHandItem().is(Moonhunter96.BOW))){
                packet(l,c,3,0,c.center,c.moon,c.center,0,1);iter.remove();countEvent("cleanup");continue;
            }
            if(t==24){sfx(l,c.moon,1,.85f);countEvent("moonrise");}
            // A new marked enemy may enter the hunting ground during the volleys.
            // Mark callback enforces six simultaneous targets and duration.
            if(t>=50&&t<=110&&(t-50)%15==0){
                for(var e:prey(l,c).stream().limit(6).toList())if(clear(l,p,eyeAbove(c),e.getEyePosition()))applyMark.accept(p,e);
            }
            if(t==50||t==72||t==94||c.full&&t==105)volley(l,c,t);
            if(t==109){
                // Fixed location, visible silver stakes and giant descending arrow.
                // Player has one second to leave radius six: no following after warning.
                packet(l,c,4,0,c.center,c.moon,c.center,0,24);countEvent("warning");
            }
            if(t==110){
                Vec3 toward=c.center.subtract(c.moon).normalize();
                Vec3 a=c.compact?c.moon:c.moon.add(toward.scale((c.full?7.5:6.5)+.25));
                Vec3 b=a.lerp(c.center,.48).add(.2,.35,0),d=c.center;
                addShot(l,c,t,2,19,a,b,d,true,null);sfx(l,c.moon,2,.80f);
            }
            for(var it=c.shots.iterator();it.hasNext();){
                Shot shot=it.next();int age=t-shot.born-shot.delay;if(age<0)continue;
                if(age>shot.duration){it.remove();continue;}
                if(!shot.finale&&age>0)guide(l,c,shot,age);
                Vec3 next=shot.at(Math.clamp(age/(double)shot.duration,0,1));
                if(!loaded(l,shot.previous,next)){packet(l,c,5,shot.id,shot.previous,shot.previous,shot.previous,0,1);it.remove();continue;}
                Vec3 old=shot.previous;shot.previous=next;
                HitResult block=clip(l,p,old,next);Vec3 hitEnd=block.getType()==HitResult.Type.BLOCK?block.getLocation():next;
                if(!shot.finale&&old.distanceToSqr(hitEnd)>.00001){
                    double inflate=c.full?.35:.25;
                    var hit=ArtemisTargets.sweep(l,p,old,hitEnd,inflate,tgt->true);
                    if(hit!=null&&hit.getEntity() instanceof LivingEntity e){strike(l,c,e);impact(l,c,shot,hit.getLocation());it.remove();continue;}
                }
                if(block.getType()==HitResult.Type.BLOCK||age==shot.duration){
                    if(shot.finale){
                        // If a cave roof or new block intercepted it, never damage
                        // entities through that block. Use the actual collision point.
                        finalImpact(l,c,hitEnd);
                    }
                    impact(l,c,shot,hitEnd);it.remove();
                }
            }
            if(t==148){sfx(l,c.center,5,.6f);countEvent("aftermath");}
        }
        if(list.isEmpty())ACTIVE.remove(l);
    }
    private static Vec3 eyeAbove(Cast c){return c.center.add(0,Math.min(2.2,(c.moon.y-c.center.y)*.7),0);}
    private static void volley(ServerLevel l,Cast c,int tick){
        List<LivingEntity> targets=prey(l,c);
        int count=c.full?6:7; // 21 base / 24 enhanced, one additional staggered volley
        int volley=tick==50?0:tick==72?1:tick==94?2:3;
        for(int i=0;i<count;i++){
            double angle=i*Math.PI*2/count+volley*1.13;
            // Emit from the visible lower crescent rather than forming arrows
            // inside the opaque moon. Separated launch lanes preserve distinct
            // travel even when all arrows converge on a single marked target.
            double rr=2.7+(i%3)*.92;
            LivingEntity target=targets.isEmpty()?null:targets.get((i+volley*2)%targets.size());
            Vec3 ground=c.center.add(Math.cos(angle)*c.radius*(.35+.18*(i%3)),0,Math.sin(angle)*c.radius*(.35+.18*(i%3)));
            Vec3 end=target==null?ground(l,c.owner,ground):target.position().add(0,target.getBbHeight()*.55,0).add(target.getDeltaMovement().scale(Math.min(5,3+i%3)));
            if(end.distanceToSqr(c.center)>c.radius*c.radius)end=c.center.add(end.subtract(c.center).normalize().scale(c.radius*.9));
            double offset=c.compact?.24:rr;
            double moonRadius=c.full?7.5:6.5;
            double lowerRim=Math.sqrt(Math.max(.1,moonRadius*moonRadius-offset*offset))+.28;
            Vec3 a=c.moon.add(Math.cos(angle)*offset,c.compact?0:-lowerRim,Math.sin(angle)*offset);
            Vec3 b=a.lerp(end,.55).add(Math.cos(angle+.95)*(c.compact?.55:3.3),c.compact?.15:1.3,Math.sin(angle+.95)*(c.compact?.55:3.3));
            if(c.compact){
                // Low ceilings: launch along an available straight or shallow
                // route. Every step still tests solid collision.
                a=c.center.add(Math.cos(angle)*.4,Math.max(.35,Math.min(1.7,c.moon.y-c.center.y)),Math.sin(angle)*.4);
                b=a.lerp(end,.52).add(Math.cos(angle+.8)*.7,.12,Math.sin(angle+.8)*.7);
            }
            if(!loaded(l,a,end))continue;
            addShot(l,c,tick,2+i%4,Math.min(18,10+i%4*2),a,b,end,false,target);
        }
        sfx(l,c.moon,2,.65f);countEvent("volley");
    }
    private static void addShot(ServerLevel l,Cast c,int t,int delay,int duration,Vec3 a,Vec3 b,Vec3 end,boolean finale,LivingEntity target){
        if(c.shotId>=32||c.shots.size()>=24)return;
        Shot shot=new Shot(++c.shotId,t,delay,duration,a,b,end,finale);shot.target=target==null?null:target.getUUID();c.shots.add(shot);
        packet(l,c,finale?6:1,shot.id,a,b,end,delay,duration);countEvent(finale?"final.arrow":"arrow");
    }
    /** Live homing follows moving mobs while retaining the original arc at its current point.
     * Updating Bezier control by -delta*t/(2*(1-t)) exactly preserves the previous position.
     * Every actual flight segment remains solid-block clipped. */
    private static void guide(ServerLevel l,Cast c,Shot shot,int age){
        LivingEntity target=shot.target==null?null:(l.getEntity(shot.target) instanceof LivingEntity t?t:null);
        if(!ArtemisTargets.canLock(c.owner,target)||target.position().distanceToSqr(c.center)>c.radius*c.radius||!clear(l,c.owner,shot.previous,ArtemisTargets.aim(target))){
            target=prey(l,c).stream().filter(t->clear(l,c.owner,shot.previous,ArtemisTargets.aim(t))).min(Comparator.comparingDouble(t->t.distanceToSqr(shot.previous))).orElse(null);
            if(target==null){shot.target=null;return;}
            shot.target=target.getUUID();countEvent("homing.lock");
        }
        Vec3 end=ArtemisTargets.aim(target);Vec3 delta=end.subtract(shot.c);
        if(delta.lengthSqr()<.0144)return;
        double t=Math.clamp((age-1)/(double)shot.duration,0,.95);
        Vec3 move=delta.lengthSqr()>25?delta.normalize().scale(5):delta;
        shot.b=shot.b.subtract(move.scale(t/(2*(1-t))));shot.c=shot.c.add(move);
        if(age%2==1||age>=shot.duration-1){
            packet(l,c,1,shot.id,shot.a,shot.b,shot.c,shot.delay,shot.duration);
            countEvent("homing.steer");
        }
    }
    private static void strike(ServerLevel l,Cast c,LivingEntity e){
        if(c.damage.size()>=64&&!c.damage.containsKey(e.getUUID()))return;
        double factor=(c.full?1.4:1)*(marked.test(c.owner,e)?1.12:1);
        double budget=3*BASE_BOW_DAMAGE*factor;
        double before=c.damage.getOrDefault(e.getUUID(),0.);
        double amount=Math.min(BASE_BOW_DAMAGE*factor,Math.max(0,budget-before));
        if(amount<=0)return;
        if(e.hurtServer(l,l.damageSources().indirectMagic(c.owner,c.owner),(float)amount)){
            c.damage.put(e.getUUID(),before+amount);e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,30,0,false,true));countEvent("hit");
        }
    }
    private static void finalImpact(ServerLevel l,Cast c,Vec3 at){
        // Final strike stays at warning point; a barrier intercept never shifts
        // damage to players who were outside the telegraphed zone.
        if(at.distanceToSqr(c.center)<2.0){
            for(var e:l.getEntitiesOfClass(LivingEntity.class,new AABB(c.center,c.center).inflate(6),t->hostile(c.owner,t)))if(e.position().distanceToSqr(c.center)<=36&&clear(l,c.owner,at.add(0,.45,0),e.getEyePosition())){
                float amount=(float)Math.min(110,3.5*BASE_BOW_DAMAGE*(c.full?1.4:1)*(marked.test(c.owner,e)?1.12:1));
                if(e.hurtServer(l,l.damageSources().indirectMagic(c.owner,c.owner),amount))countEvent("final.hit");
            }
        }
        packet(l,c,2,0,at,c.moon,c.center,0,32);sfx(l,at,4,1.15f);countEvent("final.impact");
    }
    private static void impact(ServerLevel l,Cast c,Shot shot,Vec3 at){
        packet(l,c,5,shot.id,at,shot.a,shot.c,0,shot.finale?3:20);
        if(!shot.finale&&shot.id%2==0)sfx(l,at,3,.42f);
        countEvent("impact");
    }
}
