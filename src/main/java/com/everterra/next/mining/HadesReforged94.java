package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import java.util.*;
import static com.everterra.next.mining.OlympianAbilities.*;

/** Five server-owned Legendary bident skills. No fake damage from client
 * geometry, terrain destruction, teleporting victims, persistent world objects,
 * or kill-charge prerequisite. Delayed operations belong to cast controller. */
public final class HadesReforged94 {
    public static final int[] DURATION={54,100,116,110,160},RELEASE={12,16,20,26,24},COOLDOWN={220,360,500,400,800};
    public static final String[] NAMES={"Stygian Cleave","Soul Chain","Underworld Gate","Styx Procession","King's Sentence"};
    private static final int KIND=4;
    private HadesReforged94(){}
    public static boolean cast(ServerLevel l,ServerPlayer p,ItemStack stack,int mode){
        if(mode<0||mode>=5||p.level()!=l||!p.isAlive()||OlympianWeapons.kind(stack)!=KIND)return false;
        Vec3 d=flat(p.getLookAngle()),pos=p.position(),o=ground(l,pos);
        if(o==null)return false;
        Vec3 at=mode==0?o:ground(l,aim(l,p,mode==1?15:mode==4?20:24));
        if(at==null||at.distanceToSqr(pos)>26*26||!clear(l,p,p.getEyePosition(),at.add(0,.65,0)))at=ground(l,pos.add(d.scale(mode==1?5:8)));
        if(at==null||!available(l,p,at)||!clear(l,p,p.getEyePosition(),at.add(0,.65,0)))return false;
        switch(mode){
            case 0->cleave(l,p,o,d);
            case 1->chain(l,p,o,at,d);
            case 2->gate(l,p,at,d);
            case 3->{return styx(l,p,at,d);}
            case 4->sentence(l,p,at,d);
            default->{return false;}
        }
        return true;
    }
    private static Vec3 flat(Vec3 d){Vec3 q=new Vec3(d.x,0,d.z);return q.lengthSqr()<.001?new Vec3(0,0,1):q.normalize();}
    private static Vec3 side(Vec3 d){return new Vec3(-d.z,0,d.x);}
    private static Vec3 torso(LivingEntity e){return e.position().add(0,e.getBbHeight()*.54,0);}
    private static Vec3 ground(ServerLevel l,Vec3 at){
        if(at==null||!Double.isFinite(at.x)||!Double.isFinite(at.y)||!Double.isFinite(at.z))return null;
        BlockPos b=BlockPos.containing(at);
        for(int dy:new int[]{0,1,-1,-2,-3,-4,-5,-6}){
            BlockPos q=b.offset(0,dy,0);
            if(!l.isInWorldBounds(q)||!l.getWorldBorder().isWithinBounds(q)||!l.hasChunkAt(q))continue;
            if(l.getBlockState(q).getCollisionShape(l,q).isEmpty()&&l.getFluidState(q).isEmpty()&&l.getBlockState(q.below()).isFaceSturdy(l,q.below(),Direction.UP))
                return new Vec3(at.x,q.getY()+.06,at.z);
        }
        return null;
    }
    private static boolean available(ServerLevel l,ServerPlayer p,Vec3 c){
        return p.level()==l&&p.isAlive()&&c.distanceToSqr(p.position())<=56*56&&l.isInWorldBounds(BlockPos.containing(c))&&l.getWorldBorder().isWithinBounds(BlockPos.containing(c))&&l.hasChunkAt(BlockPos.containing(c));
    }
    private static boolean clear(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){
        if(a.distanceToSqr(b)>56*56)return false;
        int n=Math.max(1,(int)Math.ceil(a.distanceTo(b)/3));
        for(int i=0;i<=n;i++)if(!l.hasChunkAt(BlockPos.containing(a.lerp(b,i/(double)n))))return false;
        var hit=l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return hit.getType()!=HitResult.Type.BLOCK||hit.getLocation().distanceToSqr(b)<.055;
    }
    private static boolean visible(ServerLevel l,ServerPlayer p,Vec3 c,LivingEntity e){
        return valid(p,e)&&available(l,p,e.position())&&clear(l,p,c.add(0,.65,0),torso(e))&&clear(l,p,p.getEyePosition(),torso(e));
    }
    private static List<LivingEntity> area(ServerLevel l,ServerPlayer p,Vec3 c,double r,double height){
        if(!available(l,p,c))return List.of();
        return targets(l,p,c,r).stream().filter(e->Math.abs(e.getY()-c.y)<=height&&visible(l,p,c,e)).toList();
    }
    private static void later(ServerLevel l,ServerPlayer p,int mode,int tick,Vec3 c,Runnable action){
        LegendaryReforged94.schedule(l,p,KIND,mode,tick,()->{if(available(l,p,c))action.run();});
    }
    private static void gfx(ServerLevel l,ServerPlayer p,int mode,int stage,Vec3 c,Vec3 d,double r,int ticks){
        OlympianSpellVisualPayload.send(l,p,KIND,40+mode+5*stage,c,d,(float)r,ticks);
    }
    private static void sound(ServerLevel l,Vec3 c,int mode,String stage,float volume){
        HadesReforged94Sounds.play(l,c,mode,stage,volume);
    }
    private static void force(LivingEntity e,Vec3 toward,double amount,double up){
        push(e,toward,amount,up);
        e.push(0,0,0); // mark ordinary velocity update, no custom client position.
    }
    private static boolean drain(ServerLevel l,ServerPlayer p,LivingEntity e,float hit,float heal){
        float previous=e.getHealth();damage(l,p,e,hit);
        if(e.getHealth()<previous){p.heal(Math.min(heal,(previous-e.getHealth())*.18f));return true;}return false;
    }
    // Twin merging fissure corridors: first strike travels along the two paths,
    // then a distinct radial shock from their convergence point.
    private static void cleave(ServerLevel l,ServerPlayer p,Vec3 o,Vec3 d){
        int mode=0;Vec3 end=ground(l,o.add(d.scale(6)));
        if(end==null||!clear(l,p,o.add(0,.65,0),end.add(0,.65,0)))end=o;
        final Vec3 c=end;double span=Math.max(.25,o.distanceTo(c));gfx(l,p,mode,0,o,d,span,54);sound(l,o,mode,"cast",1.0f);
        later(l,p,mode,12,o,()->{
            gfx(l,p,mode,2,o,d,span,18);sound(l,o,mode,"active",1.0f);
            double length=o.distanceTo(c);
            for(LivingEntity e:area(l,p,o,9,3.3)){
                Vec3 delta=e.position().subtract(o);double z=delta.dot(d),x=delta.dot(side(d));
                double w=length<.5?0:2.35*Math.sin(Math.PI*Math.clamp(z/Math.max(1,length),0,1));
                if(z>=-.8&&z<=length+1.1&&Math.abs(Math.abs(x)-w)<1.35||delta.horizontalDistanceSqr()<=4){
                    damage(l,p,e,24);force(e,e.position().subtract(o),.36,.20);
                }
            }
        });
        later(l,p,mode,24,c,()->{
            gfx(l,p,mode,1,c,d,9,22);sound(l,c,mode,"impact",1.18f);
            for(LivingEntity e:area(l,p,c,9,3.6)){damage(l,p,e,34);force(e,e.position().subtract(c),.70,.24);}
        });
        later(l,p,mode,39,c,()->{gfx(l,p,mode,3,c,d,9,15);sound(l,c,mode,"after",.82f);});
    }
    // Two independent drawn links per victim, refreshed from real positions.
    // Break when LOS/distance fails or the caster takes cumulative 5 HP
    // after binding. No unconditional heal on resisted/blocked damage.
    private static void chain(ServerLevel l,ServerPlayer p,Vec3 o,Vec3 target,Vec3 d){
        int mode=1;Set<UUID> bound=new LinkedHashSet<>();boolean[] snapped={false};float[] hp={p.getHealth(),0};
        gfx(l,p,mode,0,o,d,16,100);sound(l,o,mode,"cast",1.0f);
        later(l,p,mode,16,target,()->{
            for(LivingEntity e:area(l,p,target,8,5)){
                if(p.position().distanceToSqr(e.position())<=16*16&&bound.size()<4){bound.add(e.getUUID());damage(l,p,e,16);}
            }
            hp[0]=p.getHealth();sound(l,p.position(),mode,"active",.95f);
        });
        for(int tick=18;tick<=90;tick+=6){
            int age=tick;later(l,p,mode,tick,o,()->{
                if(snapped[0])return;
                float now=p.getHealth();hp[1]+=Math.max(0,hp[0]-now);hp[0]=now;
                if(hp[1]>=5){
                    snapped[0]=true;bound.clear();gfx(l,p,mode,3,p.position(),d,4,10);sound(l,p.position(),mode,"after",.92f);return;
                }
                int before=bound.size();boolean struck=false;
                for(var it=bound.iterator();it.hasNext();){
                    Entity x=l.getEntity(it.next());
                    if(!(x instanceof LivingEntity e)||!visible(l,p,p.position(),e)||e.position().distanceToSqr(p.position())>16*16){it.remove();continue;}
                    Vec3 from=p.position().add(0,1.22,0).add(d.scale(.28)),delta=torso(e).subtract(from);
                    if(delta.length()>.27)gfx(l,p,mode,2,from,delta,delta.length(),7);
                    double dist=e.position().distanceTo(p.position());
                    if(dist>2.5)force(e,p.position().subtract(e.position()),Math.min(.42,.09+dist*.022),.04);
                    e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,9,1,false,false));
                    if((age-18)%18==0&&drain(l,p,e,9,1.6f)){
                        struck=true;Vec3 source=torso(e),toward=from.subtract(source);if(toward.length()>.25)gfx(l,p,mode,1,source,toward,toward.length(),15);
                    }
                }
                if(struck)sound(l,p.position(),mode,"impact",.75f);
                if(before>0&&bound.isEmpty()){snapped[0]=true;sound(l,p.position(),mode,"after",.82f);}
            });
        }
        later(l,p,mode,92,o,()->{
            if(!snapped[0]){gfx(l,p,mode,3,p.position(),d,4,8);sound(l,p.position(),mode,"after",.80f);}bound.clear();
        });
    }
    private static boolean loose(ServerLevel l,ServerPlayer p,Vec3 c,Entity q,double r){
        if(!q.isAlive()||q.isRemoved()||q.position().distanceToSqr(c)>r*r||!available(l,p,q.position())||!clear(l,p,c.add(0,1.15,0),q.position()))return false;
        if(q instanceof ItemEntity)return true;
        if(q instanceof Projectile pr){Entity owner=pr.getOwner();return owner!=p&&(!(owner instanceof LivingEntity e)||valid(p,e));}
        return false;
    }
    private static List<Entity> loose(ServerLevel l,ServerPlayer p,Vec3 c,double r){
        return l.getEntities(p,new AABB(c,c).inflate(r),q->loose(l,p,c,q,r)).stream().sorted(Comparator.comparingDouble(q->q.position().distanceToSqr(c))).limit(30).toList();
    }
    private static Vec3 limit(Vec3 v,double max){return v.lengthSqr()>max*max?v.normalize().scale(max):v;}
    // The combat gate is a gravitational doorway, not a forced dimension
    // transition. Loose items and eligible projectiles physically move;
    // no owner reassignment, item consumption, fake block or victim teleport.
    private static void gate(ServerLevel l,ServerPlayer p,Vec3 c,Vec3 d){
        int mode=2;double r=11;Set<UUID> affected=new HashSet<>();Vec3 mouth=c.add(0,1.45,0);
        gfx(l,p,mode,0,c,d,r,116);sound(l,c,mode,"cast",1.06f);
        later(l,p,mode,20,c,()->{gfx(l,p,mode,2,c,d,r,73);sound(l,c,mode,"active",1.07f);});
        for(int tick=24;tick<=84;tick+=4){
            int age=tick;later(l,p,mode,tick,c,()->{
                for(LivingEntity e:area(l,p,c,r,6)){
                    affected.add(e.getUUID());Vec3 delta=mouth.subtract(torso(e));if(delta.lengthSqr()>.50)force(e,delta,Math.min(.58,.13+delta.length()*.035),.045);
                    if((age-24)%20==0)damage(l,p,e,10);
                }
                for(Entity q:loose(l,p,c,r)){
                    if(affected.size()<160)affected.add(q.getUUID());Vec3 delta=mouth.subtract(q.position());
                    if(delta.lengthSqr()>.07){q.setDeltaMovement(limit(q.getDeltaMovement().scale(.62).add(delta.normalize().scale(Math.min(.61,.16+delta.length()*.05))),1.05));q.push(0,0,0);}
                }
            });
        }
        later(l,p,mode,92,c,()->{
            gfx(l,p,mode,1,c,d,r,24);sound(l,c,mode,"impact",1.23f);
            for(LivingEntity e:area(l,p,c,r,6)){if(affected.contains(e.getUUID()))damage(l,p,e,30);Vec3 out=e.position().subtract(c);force(e,out.horizontalDistanceSqr()<.08?d:out,.94,.42);}
            for(Entity q:loose(l,p,c,r)){if(!affected.contains(q.getUUID()))continue;Vec3 out=q.position().subtract(mouth);Vec3 dir=out.horizontalDistanceSqr()<.08?d:flat(out);q.setDeltaMovement(dir.scale(.92).add(0,.27,0));q.push(0,0,0);}
        });
        later(l,p,mode,108,c,()->{gfx(l,p,mode,3,c,d,r,8);sound(l,c,mode,"after",.88f);});
    }
    // Styx Procession: only validated, connected channels carry an actual
    // directional current. It is a river, not circle damage or a tether.
    private record Reach(Vec3 start,Vec3 end){
        Vec3 direction(){return end.subtract(start).normalize();}
        double length(){return start.distanceTo(end);}
        Vec3 nearest(Vec3 q){Vec3 v=end.subtract(start);return start.add(v.scale(Math.clamp(q.subtract(start).dot(v)/v.lengthSqr(),0,1)));}
    }
    private static boolean styx(ServerLevel l,ServerPlayer p,Vec3 c,Vec3 d){
        int mode=3;List<Reach> channel=new ArrayList<>();Vec3 n=side(d),prev=null;
        // From caster side to distant bank, staggered meanders; break at
        // unloaded/obstructed terrain rather than extending through walls.
        for(int i=0;i<=8;i++){
            double t=i/8.0;
            Vec3 q=ground(l,c.add(d.scale(-10+20*t)).add(n.scale(3.7*Math.sin(t*Math.PI*2))));
            if(q==null||!available(l,p,q)||!clear(l,p,p.getEyePosition(),q.add(0,.65,0))) {prev=null;continue;}
            if(prev!=null&&Math.abs(q.y-prev.y)<=1.15&&clear(l,p,prev.add(0,.65,0),q.add(0,.65,0)))channel.add(new Reach(prev,q));
            prev=q;
        }
        if(channel.isEmpty()){
            Vec3 q=ground(l,c.add(d.scale(2)));
            if(q==null||!available(l,p,q)||!clear(l,p,c.add(0,.65,0),q.add(0,.65,0)))return false;
            channel.add(new Reach(c,q));
        }
        Map<UUID,Integer> tolls=new HashMap<>();
        for(Reach s:channel)gfx(l,p,mode,0,s.start(),s.direction(),s.length(),26);
        sound(l,c,mode,"cast",1.04f);
        later(l,p,mode,26,c,()->{
            for(Reach s:channel)gfx(l,p,mode,2,s.start(),s.direction(),s.length(),78);
            sound(l,c,mode,"active",1.12f);
        });
        for(int tick=26;tick<=98;tick+=4){
            int age=tick;later(l,p,mode,tick,c,()->{
                // Deduplicate at segment joints: at most one toll per victim
                // per pulse, not eight overlapping AOE hits.
                for(LivingEntity e:area(l,p,c,17,4)){
                    Reach closest=null;Vec3 point=null;double distance=Double.POSITIVE_INFINITY;
                    for(Reach s:channel){Vec3 q=s.nearest(e.position());double ds=q.distanceToSqr(e.position());if(ds<distance){distance=ds;closest=s;point=q;}}
                    if(closest==null||distance>2.1*2.1||!clear(l,p,point.add(0,.65,0),torso(e)))continue;
                    Vec3 flow=closest.direction().scale(.72).add(point.subtract(e.position()).scale(.11));
                    force(e,flow,.30,.035);e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,12,1,false,false));
                    if((age-26)%16==0&&tolls.getOrDefault(e.getUUID(),0)<5){
                        tolls.merge(e.getUUID(),1,Integer::sum);
                        drain(l,p,e,13,.7f);
                        e.addEffect(new MobEffectInstance(MobEffects.WITHER,24,0,false,true));
                    }
                }
                if((age-26)%16==0){
                    Reach s=channel.get(Math.min(channel.size()-1,(age-26)/16*channel.size()/5));
                    Vec3 at=s.start().lerp(s.end(),.5);
                    gfx(l,p,mode,1,at,s.direction(),2.1,15);
                    sound(l,at,mode,"impact",.84f);
                }
            });
        }
        later(l,p,mode,99,c,()->{for(Reach s:channel)gfx(l,p,mode,3,s.start(),s.direction(),s.length(),11);sound(l,c,mode,"after",.88f);});
        return true;
    }
    // King's Sentence: a planted bident establishes a bounded arena, three
    // soul-ring judgments, grasping spectral hands and a final twin blast.
    private static void sentence(ServerLevel l,ServerPlayer p,Vec3 c,Vec3 d){
        int mode=4;double r=18;Map<UUID,Integer> hit=new HashMap<>();
        gfx(l,p,mode,0,c,d,r,160);sound(l,c,mode,"cast",1.14f);
        later(l,p,mode,24,c,()->{gfx(l,p,mode,2,c,d,r,95);sound(l,c,mode,"active",1.15f);});
        for(int tick=28;tick<=108;tick+=4){
            int age=tick;later(l,p,mode,tick,c,()->{
                for(LivingEntity e:area(l,p,c,r,6)){
                    double dist=e.position().distanceTo(c);
                    if(dist>3)force(e,c.subtract(e.position()),Math.min(.18,dist*.012),.01);
                    e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,8,0,false,false));
                    if((age==40||age==64||age==88)&&hit.getOrDefault(e.getUUID(),0)<3){
                        hit.merge(e.getUUID(),1,Integer::sum);drain(l,p,e,13,.65f);
                    }
                }
                if(age==40||age==64||age==88)sound(l,c,mode,"active",.72f);
            });
        }
        later(l,p,mode,116,c,()->{
            gfx(l,p,mode,1,c,d,r,28);sound(l,c,mode,"impact",1.35f);
            for(LivingEntity e:area(l,p,c,r,6)){damage(l,p,e,40);force(e,e.position().subtract(c),.95,.38);}
        });
        for(int tick:new int[]{128,144})later(l,p,mode,tick,c,()->{
            for(LivingEntity e:area(l,p,c,13,4)){drain(l,p,e,7,.55f);e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,20,1,false,false));}
        });
        later(l,p,mode,142,c,()->{gfx(l,p,mode,3,c,d,13,18);sound(l,c,mode,"after",.95f);});
    }
}
