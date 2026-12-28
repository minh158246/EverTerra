package com.everterra.next.mining;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import java.util.*;
import java.util.function.BiPredicate;

/** Legacy integration name; X now fires short-lived actual moonlight projectiles.
 * No mob, summon, animal geometry, forced chunks, terrain editing or allied damage. */
public final class Artemis98PhantomHunt {
    public static EntityType<Artemis99Comet> COMET;
    public static final int DURATION=200, MAX_RANGE=64, WINDUP=8;
    static final DustParticleOptions SILVER=new DustParticleOptions(0xeaf5ff,.38f), BLUE=new DustParticleOptions(0x88c9fc,.43f);
    private static final Identifier MOBILITY=id("artemis_phantom_mobility"),DRAW=id("artemis_phantom_draw");
    private static final Map<UUID,Cast> CASTS=new HashMap<>();
    private static final Map<String,SoundEvent> SOUNDS=new HashMap<>();
    private static final String[] CUES={"seal","release","curve","impact","fade"};
    private static BiPredicate<ServerPlayer,LivingEntity> marked=(p,t)->Moonhunter96.marks(p,t)>0;
    private static final long[] COUNTS=new long[5];
    private static final class Cast{
        final ServerLevel level; final long start; final boolean full;
        final List<Artemis99Comet> comets=new ArrayList<>(); UUID preferred;
        int launched,attempted; boolean winding;
        Cast(ServerLevel l,long t,boolean f){level=l;start=t;full=f;}
    }
    private Artemis98PhantomHunt(){}
    private static Identifier id(String s){return Identifier.fromNamespaceAndPath("everterra_next",s);}
    public static long count(int mode){return COUNTS[Math.clamp(mode,0,4)];}
    static void note(int mode){COUNTS[Math.clamp(mode,0,4)]++;}
    public static void setMarkedPredicate(BiPredicate<ServerPlayer,LivingEntity> predicate){marked=Objects.requireNonNull(predicate);}
    public static boolean marked(ServerPlayer p,LivingEntity t){return marked.test(p,t);}
    public static void register(){
        Artemis100PursuitPayload.register();
        var key=ResourceKey.create(Registries.ENTITY_TYPE,id("artemis_lunar_comet"));
        COMET=Registry.register(BuiltInRegistries.ENTITY_TYPE,key,EntityType.Builder.of(Artemis99Comet::new,MobCategory.MISC)
            .sized(.30f,.30f).noSave().noSummon().noLootTable().clientTrackingRange(8).updateInterval(1).build(key));
        for(String cue:CUES){var name=id("artemis.pursuit."+cue);SOUNDS.put(cue,Registry.register(BuiltInRegistries.SOUND_EVENT,name,SoundEvent.createFixedRangeEvent(name,36)));}
        ServerTickEvents.END_LEVEL_TICK.register(Artemis98PhantomHunt::tick);
    }
    static void sound(ServerLevel l,Vec3 v,String cue,float volume,float pitch){
        SoundEvent s=SOUNDS.get(cue);if(s!=null)l.playSound(null,v.x,v.y,v.z,s,SoundSource.PLAYERS,volume,pitch);
    }
    static boolean eligible(ServerPlayer p,LivingEntity t){
        return ArtemisTargets.canLock(p,t)&&p.distanceToSqr(t)<=MAX_RANGE*MAX_RANGE;
    }
    static UUID preferred(ServerPlayer p){Cast c=CASTS.get(p.getUUID());return c==null?null:c.preferred;}
    public static void redirect(ServerPlayer p,LivingEntity t){
        if(!eligible(p,t))return;Cast c=CASTS.get(p.getUUID());if(c!=null&&c.level==p.level())c.preferred=t.getUUID();
    }
    static LivingEntity target(ServerPlayer p,Vec3 at,Vec3 direction){
        ServerLevel l=p.level();UUID pref=preferred(p);
        return l.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(MAX_RANGE,14,MAX_RANGE),t->{
            if(!eligible(p,t)||!l.hasChunkAt(t.blockPosition()))return false;
            Vec3 d=t.getBoundingBox().getCenter().subtract(at);
            if(d.lengthSqr()<.05||d.lengthSqr()>MAX_RANGE*MAX_RANGE)return false;
            // Unmarked candidates require a broadly forward aim; marked or redirect targets may lie off-axis.
            if(d.normalize().dot(direction)<.15&&!marked(p,t)&&!t.getUUID().equals(pref))return false;
            return ArtemisTargets.clear(l,p,at,ArtemisTargets.aim(t));
        }).stream().min(Comparator.comparingDouble(t->t.getBoundingBox().getCenter().distanceToSqr(at)+(marked(p,t)?-600:0)+(t.getUUID().equals(pref)?-900:0))).orElse(null);
    }
    public static boolean cast(ServerPlayer p,boolean full){
        if(COMET==null||!usable(p)||!clearMuzzle(p))return false;
        ServerLevel l=p.level();Cast old=CASTS.get(p.getUUID());
        if(old!=null&&old.level==l&&l.getGameTime()<old.start+DURATION)return false;
        if(old!=null)for(var a:old.comets)if(!a.isRemoved())a.discard();
        Cast c=new Cast(l,l.getGameTime(),full);CASTS.put(p.getUUID(),c);
        beginDraw(p,c);
        sound(l,p.position(),"seal",.85f,full?.92f:1.08f);note(0);return true;
    }
    private static boolean usable(ServerPlayer p){return p.isAlive()&&!p.isSpectator()&&p.getMainHandItem().is(Moonhunter96.BOW);}
    /** Same bow-side geometry used by the client charge effect. No alternating point inside the torso. */
    public static Vec3 muzzle(LivingEntity p,float partial){
        Vec3 f=p.getLookAngle().normalize(),side=f.cross(new Vec3(0,1,0)).normalize();
        if(side.lengthSqr()<.1)side=new Vec3(1,0,0);
        Vec3 up=side.cross(f).normalize();double sign=p.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1;
        return p.getEyePosition(partial).add(f.scale(1.10)).add(side.scale(sign*.39)).add(up.scale(-.23));
    }
    private static boolean clearMuzzle(ServerPlayer p){
        Vec3 v=muzzle(p,1);BlockPos b=BlockPos.containing(v);ServerLevel l=p.level();
        return l.isInWorldBounds(b)&&l.hasChunkAt(b)&&l.getWorldBorder().isWithinBounds(b)
            &&l.clip(new ClipContext(p.getEyePosition(),v,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    private static void beginDraw(ServerPlayer p,Cast c){
        c.winding=true;
        Artemis100PursuitPayload.send(c.level,p,0,c.attempted,WINDUP,c.full,muzzle(p,1),p.getLookAngle());
        if(c.attempted>0)sound(c.level,muzzle(p,1),"seal",.28f,1.23f);
    }
    private static boolean launch(ServerPlayer p,Cast c){
        ServerLevel l=c.level;Vec3 f=p.getLookAngle().normalize(),side=f.cross(new Vec3(0,1,0)).normalize();
        if(side.lengthSqr()<.1)side=new Vec3(1,0,0);
        int index=c.attempted;double lane=index%2==0?.075:-.075;
        Vec3 dir=f.add(side.scale(lane)).add(0,.025,0).normalize(),pos=muzzle(p,1);
        if(!clearMuzzle(p))return false;
        BlockPos b=BlockPos.containing(pos);
        if(!l.isInWorldBounds(b)||!l.hasChunkAt(b)||!l.getWorldBorder().isWithinBounds(b))return false;
        Artemis99Comet a=COMET.create(l,EntitySpawnReason.TRIGGERED);if(a==null)return false;
        LivingEntity prey=target(p,pos,dir);
        if(prey!=null)dir=dir.lerp(ArtemisTargets.aim(prey).subtract(pos).normalize(),.43).normalize();
        a.configure(p,c.full,index);a.setPos(pos);a.setDeltaMovement(dir.scale(1.65));
        if(!l.addFreshEntity(a))return false;
        c.comets.add(a);c.launched++;
        Artemis100PursuitPayload.send(l,p,1,index,7,c.full,pos,dir);
        sound(l,pos,"release",.64f,1.14f+index%3*.08f);note(1);return true;
    }
    public static int activeComets(ServerPlayer p){Cast c=CASTS.get(p.getUUID());if(c==null||c.level!=p.level())return 0;return (int)c.comets.stream().filter(e->!e.isRemoved()).count();}
    /** Legacy diagnostics alias, NOT a summon counter. */
    @Deprecated public static int activeHounds(ServerPlayer p){return activeComets(p);}
    private static void mod(AttributeInstance a,Identifier key,double value){
        if(a==null)return;var old=a.getModifier(key);
        if(value==0){if(old!=null)a.removeModifier(key);return;}
        if(old==null||Double.compare(old.amount(),value)!=0){a.removeModifier(key);a.addTransientModifier(new AttributeModifier(key,value,AttributeModifier.Operation.ADD_MULTIPLIED_BASE));}
    }
    private static void tick(ServerLevel l){
        long t=l.getGameTime();
        for(var it=CASTS.entrySet().iterator();it.hasNext();){var e=it.next();Cast c=e.getValue();if(c.level!=l)continue;
            ServerPlayer p=l.getServer().getPlayerList().getPlayer(e.getKey());long age=t-c.start;
            if(p==null||!usable(p)||p.level()!=l||age>=DURATION){
                if(c.winding&&p!=null&&p.level()==l)Artemis100PursuitPayload.send(l,p,2,Math.min(c.attempted,6),1,c.full,muzzle(p,1),p.getLookAngle());
                for(var a:c.comets)if(!a.isRemoved())a.discard();it.remove();continue;
            }
            c.comets.removeIf(a->a.isRemoved());
            int interval=c.full?20:26,total=c.full?7:5;
            if(age>0&&age%interval==0&&c.attempted<total)beginDraw(p,c);
            if(age%interval==WINDUP&&c.winding&&c.attempted<total){
                c.winding=false;if(!launch(p,c))Artemis100PursuitPayload.send(l,p,2,c.attempted,1,c.full,muzzle(p,1),p.getLookAngle());c.attempted++;
            }
        }
        for(ServerPlayer p:l.players()){
            Cast c=CASTS.get(p.getUUID());boolean active=c!=null&&c.level==l&&p.isAlive()&&!p.isSpectator();
            var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
            mod(speed,MOBILITY,active?.15:0);
            mod(speed,DRAW,active&&p.isUsingItem()&&p.getUseItem().is(Moonhunter96.BOW)?.45:0);
        }
    }
}
