package com.everterra.next.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Five original Zeus thunderbolt abilities. Visual and audio cues run on
 * the exact server schedule; damage respects PvP, LOS and loaded terrain.
 * No vanilla explosive block edits, summoned entity storms or kill charge. */
public final class ZeusReforged94 {
    public static final String[] NAMES={"Sky Verdict","Thunderstep","Storm Crown","Heavenfall","Olympian Judgment"};
    public static final int[] DURATION={76,28,116,132,166},RELEASE={18,8,16,22,34},COOLDOWN={260,180,520,700,1050};
    private static final Vec3 UP=new Vec3(0,1,0),DOWN=new Vec3(0,-1,0);
    private static final Map<ServerPlayer,Cast> CASTS=new WeakHashMap<>();
    private static final java.util.concurrent.atomic.AtomicLongArray COUNTS=new java.util.concurrent.atomic.AtomicLongArray(20);
    private ZeusReforged94(){}
    private static final class Cast {
        final ServerLevel level;final ItemStack stack;final int slot,mode;final long start,end;final Vec3 origin,dir;
        final Map<UUID,Integer> hitCounts=new HashMap<>();
        Cast(ServerLevel l,ServerPlayer p,ItemStack s,int m){level=l;stack=s;slot=p.getInventory().getSelectedSlot();mode=m;start=l.getGameTime();end=start+DURATION[m];origin=p.position();dir=flat(p.getLookAngle());}
    }
    public static long eventCount(int mode,int event){return mode<0||mode>=5||event<0||event>=4?0:COUNTS.get(mode*4+event);}
    public static boolean active(ServerPlayer p){var c=CASTS.get(p);return c!=null&&active(p,c);}
    private static boolean active(ServerPlayer p,Cast c){return CASTS.get(p)==c&&p.level()==c.level&&p.isAlive()&&!p.isRemoved()&&!p.isSpectator()&&p.getInventory().getSelectedSlot()==c.slot&&p.getMainHandItem()==c.stack&&!c.stack.isEmpty()&&c.level.getGameTime()<c.end&&LegendaryReforged94.active(p,2,c.mode);}
    public static boolean cast(ServerLevel l,ServerPlayer p,ItemStack stack,int mode){
        if(mode<0||mode>=NAMES.length||l!=p.level()||!p.isAlive()||p.isSpectator()||p.getMainHandItem()!=stack||OlympianWeapons.kind(stack)!=2||!LegendaryReforged94.active(p,2,mode)||active(p))return false;
        Vec3 at=mode==1?blinkTarget(l,p):mode==2?p.position():aimGround(l,p,32);
        if(at==null||!loaded(l,at)||!loaded(l,p.position()))return false;
        var c=new Cast(l,p,stack,mode);CASTS.put(p,c);COUNTS.incrementAndGet(mode*4);
        ZeusReforged94Sounds.play(l,p.position(),mode,"cast",mode==4?1.13f:.92f);
        switch(mode){case 0->verdict(p,c,at);case 1->step(p,c,at);case 2->crown(p,c);case 3->heavenfall(p,c,at);case 4->judgment(p,c,at);default->throw new IllegalStateException();}
        return true;
    }
    private static void later(ServerPlayer p,Cast c,int tick,Runnable r){LegendaryReforged94.schedule(c.level,p,2,c.mode,tick,()->{if(active(p,c))r.run();});}
    private static boolean loaded(ServerLevel l,Vec3 at){if(at==null||!Double.isFinite(at.lengthSqr()))return false;BlockPos p=BlockPos.containing(at);return l.hasChunkAt(p)&&l.isInWorldBounds(p)&&l.getWorldBorder().isWithinBounds(p);}
    private static boolean lineLoaded(ServerLevel l,Vec3 a,Vec3 b){int n=Math.max(1,(int)Math.ceil(a.distanceTo(b)/3));if(n>32)return false;for(int i=0;i<=n;i++)if(!loaded(l,a.lerp(b,i/(double)n)))return false;return true;}
    private static boolean los(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){
        if(!lineLoaded(l,a,b))return false;var hit=l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));return hit.getType()==HitResult.Type.MISS||hit.getLocation().distanceToSqr(b)<.12;
    }
    private static Vec3 flat(Vec3 d){Vec3 f=new Vec3(d.x,0,d.z);return f.lengthSqr()<1e-6?new Vec3(0,0,1):f.normalize();}
    private static Vec3 rotated(Vec3 d,double a){return new Vec3(d.x*Math.cos(a)-d.z*Math.sin(a),0,d.x*Math.sin(a)+d.z*Math.cos(a));}
    private static Vec3 mid(LivingEntity e){return e.getBoundingBox().getCenter();}
    private static Vec3 ground(ServerLevel l,Vec3 at){
        if(!loaded(l,at))return null;BlockPos b=BlockPos.containing(at);
        for(int i=0;i<=8;i++){
            BlockPos q=b.below(i);Vec3 pos=new Vec3(at.x,q.getY()+.07,at.z);
            if(!loaded(l,pos)||!loaded(l,pos.add(0,-.1,0)))return null;
            if(l.getBlockState(q).getCollisionShape(l,q).isEmpty()&&l.getBlockState(q.below()).isFaceSturdy(l,q.below(),Direction.UP))return pos;
        }
        return at.add(0,.15,0);
    }
    private static Vec3 aimGround(ServerLevel l,ServerPlayer p,double range){
        Vec3 eye=p.getEyePosition(),look=p.getLookAngle();double available=range;
        for(double x=2;x<=range;x+=2)if(!loaded(l,eye.add(look.scale(x)))){available=x-2;break;}
        if(available<2)return null;Vec3 at=OlympianAbilities.aim(l,p,available);
        if(at.distanceToSqr(eye)>range*range+.5||!lineLoaded(l,eye,at)||!los(l,p,eye,at))return null;
        Vec3 g=ground(l,at);if(g==null)return null;
        return loaded(l,g)?g:null;
    }
    private static List<LivingEntity> exposed(ServerLevel l,ServerPlayer p,Vec3 center,double radius){
        return OlympianAbilities.targets(l,p,center,radius).stream().filter(e->loaded(l,mid(e))&&los(l,p,center.add(0,.55,0),mid(e))).limit(16).toList();
    }
    private static void visual(ServerPlayer p,Cast c,int style,Vec3 at,Vec3 d,float radius,int ticks){
        if(active(p,c)&&loaded(c.level,at)&&p.position().distanceToSqr(at)<96*96)OlympianSpellVisualPayload.send(c.level,p,2,style,at,d,radius,ticks);
    }
    private static void sound(Cast c,Vec3 at,String phase,float volume){ZeusReforged94Sounds.play(c.level,at,c.mode,phase,volume);}
    private static boolean hit(ServerPlayer p,Cast c,LivingEntity e,Vec3 at,float damage,int max,double horizontal,double vertical,int slow){
        if(!active(p,c)||!OlympianAbilities.valid(p,e)||!loaded(c.level,mid(e))||!los(c.level,p,at.add(0,.3,0),mid(e)))return false;
        int count=c.hitCounts.getOrDefault(e.getUUID(),0);if(count>=max||count==0&&c.hitCounts.size()>=48)return false;
        c.hitCounts.put(e.getUUID(),count+1);
        if(!e.hurtServer(c.level,c.level.damageSources().indirectMagic(p,p),Math.clamp(damage,0,40)))return false;
        OlympianAbilities.push(e,e.position().subtract(at),horizontal,vertical);
        if(slow>0){e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,slow,2,false,false));e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,slow,0,false,false));}
        return true;
    }
    private static void area(ServerPlayer p,Cast c,Vec3 at,double radius,float damage,int max,double h,double v,int slow){
        if(!loaded(c.level,at))return;
        for(LivingEntity e:exposed(c.level,p,at,radius))hit(p,c,e,at,damage,max,h,v,slow);
    }
    /** The visible vertical arc stops below a ceiling rather than striking
     * through an unloaded chunk or a solid roof. */
    private static double skyHeight(ServerPlayer p,Cast c,Vec3 at,double height){
        Vec3 a=at.add(0,.35,0),b=at.add(0,height,0);if(!lineLoaded(c.level,a,b))return 0;
        var hit=c.level.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.MISS?height:Math.max(0,hit.getLocation().y-at.y-.2);
    }
    private static void strike(ServerPlayer p,Cast c,Vec3 at,double radius,float damage,int max,int boltStyle,int burstStyle){
        if(!active(p,c)||!loaded(c.level,at))return;
        double h=skyHeight(p,c,at,c.mode==4?25:19);if(h<2.0)return;
        visual(p,c,boltStyle,at.add(0,h,0),DOWN,(float)h,9);
        visual(p,c,burstStyle,at,UP,(float)radius,22);
        area(p,c,at,radius,damage,max,.60,.40,24);
        sound(c,at,"impact",c.mode==4?1.28f:1.08f);COUNTS.incrementAndGet(c.mode*4+1);
    }
    // V: three independently warned vertical bolts across the aimed area.
    private static void verdict(ServerPlayer p,Cast c,Vec3 center){
        Vec3 side=rotated(c.dir,Math.PI*.5);
        for(int i=0;i<3;i++){
            final int n=i,t=18+i*16;Vec3 raw=i==0?center:center.add(side.scale((i==1?-1:1)*3.25));Vec3 g=ground(c.level,raw);if(g==null)continue;
            final Vec3 at=g;Runnable warn=()->visual(p,c,40,at,c.dir,5.7f,18);
            if(i==0)warn.run();else later(p,c,t-18,warn);
            later(p,c,t,()->strike(p,c,at,5.7,26+4*n,3,41,42));
        }
        later(p,c,61,()->{visual(p,c,43,center,c.dir,7.0f,14);sound(c,center,"after",.76f);COUNTS.incrementAndGet(c.mode*4+2);});
    }
    private static boolean blinkSafe(ServerLevel l,ServerPlayer p,Vec3 at){
        if(!loaded(l,at)||!loaded(l,at.add(0,1.7,0)))return false;BlockPos b=BlockPos.containing(at);
        if(!l.getBlockState(b.below()).isFaceSturdy(l,b.below(),Direction.UP)||!l.getFluidState(b).isEmpty()||!l.getFluidState(b.above()).isEmpty())return false;
        Vec3 from=p.position(),d=at.subtract(from);double len=d.length();if(len>13.0||len<5)return false;
        // Entire moving body is swept through collision-safe loaded space.
        for(int i=1,n=Math.max(1,(int)Math.ceil(len/.70));i<=n;i++){
            Vec3 q=from.add(d.scale(i/(double)n));
            AABB box=p.getBoundingBox().move(q.subtract(from));
            if(!loaded(l,q)||!loaded(l,q.add(0,1.7,0))||!loaded(l,new Vec3(box.minX,box.minY,box.minZ))||!loaded(l,new Vec3(box.maxX,box.maxY,box.maxZ))||!loaded(l,new Vec3(box.minX,box.maxY,box.maxZ))||!loaded(l,new Vec3(box.maxX,box.minY,box.minZ))||!l.noCollision(p,box))return false;
        }
        return true;
    }
    private static Vec3 blinkTarget(ServerLevel l,ServerPlayer p){
        Vec3 d=flat(p.getLookAngle()),from=p.position();
        for(double length=12;length>=8;length-=.5){
            Vec3 raw=from.add(d.scale(length));BlockPos b=BlockPos.containing(raw);
            for(int h:new int[]{0,1,-1,2,-2}){Vec3 at=Vec3.atBottomCenterOf(b.offset(0,h,0));double actual=at.distanceTo(from);if(actual>=7.9&&actual<=12.5&&blinkSafe(l,p,at))return at;}
        }
        return null;
    }
    // B: a safe physical-space blink, source and exit are separately visible.
    private static void step(ServerPlayer p,Cast c,Vec3 at){
        visual(p,c,44,c.origin,c.dir,3.1f,8);
        later(p,c,8,()->{
            Vec3 from=p.position();if(from.distanceToSqr(c.origin)>4||!blinkSafe(c.level,p,at)){sound(c,from,"after",.50f);return;}
            if(!p.teleportTo(c.level,at.x,at.y,at.z,Set.of(),p.getYRot(),p.getXRot(),false)){sound(c,from,"after",.5f);return;}
            p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
            visual(p,c,45,from.add(0,1,0),at.subtract(from),(float)at.distanceTo(from),12);
            visual(p,c,46,at,c.dir,5.4f,16);
            area(p,c,from,3.0,15,1,.38,.20,15);area(p,c,at,5.4,34,2,.85,.44,28);
            sound(c,from,"release",.85f);sound(c,at,"impact",1.10f);
            COUNTS.incrementAndGet(c.mode*4+1);COUNTS.incrementAndGet(c.mode*4+3);
        });
        later(p,c,22,()->{visual(p,c,47,p.position(),c.dir,3.8f,6);sound(c,p.position(),"after",.72f);COUNTS.incrementAndGet(c.mode*4+2);});
    }
    // R: independently orbiting five gold/cyan sigils. Each targets an
    // exposed victim, then at most two legitimate adjacent chain targets.
    private static Vec3 sigil(ServerPlayer p,Cast c,int n,int tick){
        double a=n*Math.PI*2/5+tick*.085;Vec3 q=rotated(c.dir,a);
        return p.position().add(q.scale(4.3)).add(0,2.3+.45*Math.sin(Math.atan2(q.z,q.x)*2),0);
    }
    private static void crown(ServerPlayer p,Cast c){
        visual(p,c,48,p.position(),c.dir,4.3f,16);
        for(int cycle=0;cycle<5;cycle++){
            final int t=16+cycle*20;
            later(p,c,t,()->visual(p,c,48,p.position(),rotated(c.dir,t*.085),4.3f,20));
            for(int k=0;k<5;k++){final int n=k,time=t+k*4;
                later(p,c,time,()->{
                    Vec3 origin=sigil(p,c,n,time);if(!loaded(c.level,origin))return;
                    List<LivingEntity> pool=OlympianAbilities.targets(c.level,p,p.position(),18).stream().filter(e->c.hitCounts.getOrDefault(e.getUUID(),0)<4&&loaded(c.level,mid(e))&&los(c.level,p,origin,mid(e))).toList();
                    if(pool.isEmpty())return;LivingEntity target=pool.stream().min(Comparator.comparingDouble(e->mid(e).distanceToSqr(origin))).orElseThrow();
                    Vec3 at=mid(target),d=at.subtract(origin);visual(p,c,49,origin,d,(float)Math.max(.25,d.length()),7);
                    hit(p,c,target,origin,18,4,.24,.10,15);visual(p,c,50,at,UP,1.8f,10);sound(c,at,"arc",.74f);COUNTS.incrementAndGet(c.mode*4+1);
                    Set<UUID> chain=new HashSet<>();chain.add(target.getUUID());Vec3 prev=at;
                    for(int j=0;j<2;j++){
                        final Vec3 from=prev;
                        LivingEntity next=OlympianAbilities.targets(c.level,p,from,6).stream().filter(e->!chain.contains(e.getUUID())&&c.hitCounts.getOrDefault(e.getUUID(),0)<4&&loaded(c.level,mid(e))&&los(c.level,p,from,mid(e))).findFirst().orElse(null);
                        if(next==null)break;Vec3 to=mid(next);visual(p,c,49,from,to.subtract(from),(float)Math.max(.25,to.distanceTo(from)),6);hit(p,c,next,from,13-3*j,4,.18,.08,12);chain.add(next.getUUID());prev=to;
                    }
                });
            }
        }
        later(p,c,112,()->{visual(p,c,51,p.position(),c.dir,4.8f,4);sound(c,p.position(),"after",.7f);COUNTS.incrementAndGet(c.mode*4+2);});
    }
    private static Vec3 lockStrike(ServerPlayer p,Cast c,Vec3 center,double radius,Random rng,int max){
        var pool=exposed(c.level,p,center,radius).stream().filter(e->c.hitCounts.getOrDefault(e.getUUID(),0)<max).toList();
        if(!pool.isEmpty()&&rng.nextDouble()<.67){Vec3 q=ground(c.level,pool.get(rng.nextInt(pool.size())).position());if(q!=null)return q;}
        double a=rng.nextDouble()*Math.PI*2,r=radius*(.30+.55*rng.nextDouble());return ground(c.level,center.add(Math.cos(a)*r,0,Math.sin(a)*r));
    }
    // Z: a bounded storm dome, 6–10 immutable staggered strike positions.
    private static void heavenfall(ServerPlayer p,Cast c,Vec3 center){
        Random rng=new Random(p.getUUID().getLeastSignificantBits()^c.start);int count=6+rng.nextInt(5);
        visual(p,c,52,center,c.dir,16,130);
        for(int i=0;i<count;i++){
            final int t=22+i*10;
            later(p,c,t-12,()->{
                Vec3 at=lockStrike(p,c,center,16,rng,3);if(at==null)return;
                visual(p,c,40,at,c.dir,4.5f,12);sound(c,at,"charge",.65f);
                later(p,c,12,()->strike(p,c,at,4.5,29,3,53,54));
            });
        }
        later(p,c,122,()->{visual(p,c,55,center,c.dir,16,10);sound(c,center,"after",.85f);COUNTS.incrementAndGet(c.mode*4+2);});
    }
    // X: monumental gilded sky mechanism, falling thunder spear, six
    // secondary strikes and a lingering electrical field. No crater edits.
    private static void judgment(ServerPlayer p,Cast c,Vec3 center){
        visual(p,c,56,center,c.dir,22,160);
        later(p,c,10,()->{double h=skyHeight(p,c,center,29);if(h>2)visual(p,c,57,center.add(0,h,0),DOWN,(float)h,24);sound(c,center,"charge",1.1f);});
        later(p,c,34,()->{
            if(skyHeight(p,c,center,29)<2)return;
            visual(p,c,58,center,UP,18,36);area(p,c,center,18,40,4,1.12,.62,40);sound(c,center,"impact",1.45f);COUNTS.incrementAndGet(c.mode*4+1);
            visual(p,c,59,center,c.dir,22,112);
        });
        for(int i=0;i<6;i++){
            final int n=i,t=48+i*16;
            later(p,c,t-10,()->{
                double a=n*Math.PI/3+.35;Vec3 at=ground(c.level,center.add(Math.cos(a)*13.5,0,Math.sin(a)*13.5));if(at==null)return;
                visual(p,c,40,at,c.dir,5.5f,10);
                later(p,c,10,()->strike(p,c,at,5.5,27,4,53,58));
            });
        }
        for(int t:new int[]{58,86,114,142})later(p,c,t,()->{
            area(p,c,center,22,10,4,.14,.08,16);sound(c,center,"arc",.68f);
        });
        later(p,c,153,()->{sound(c,center,"after",.86f);COUNTS.incrementAndGet(c.mode*4+2);});
    }
}