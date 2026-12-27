package com.everterra.next.mining;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.function.BiPredicate;

/** Artemis X. A short-lived, server-owned pack of real navigating spectral hunters.
 * No forced chunks, player hostility, drops, duplicate summons or terrain edits. */
public final class Artemis98PhantomHunt {
    public static EntityType<Artemis98Hound> HOUND;
    public static final int DURATION=160,MAX_RANGE=32;
    static final DustParticleOptions SILVER=new DustParticleOptions(0xd9edff,.40f),BLUE=new DustParticleOptions(0x85c9eb,.48f);
    private static final Identifier MOBILITY=id("artemis_phantom_mobility"),DRAW=id("artemis_phantom_draw");
    private static final Map<UUID,Pack> PACKS=new HashMap<>();
    private static final Map<String,SoundEvent> SOUNDS=new HashMap<>();
    private static final String[] CUES={"formation","step","leap","bite","dissolve"};
    private static BiPredicate<ServerPlayer,LivingEntity> marked=(p,t)->Moonhunter96.marks(p,t)>0;
    private static final long[] COUNTS=new long[5];
    record Pack(ServerLevel level,long end,List<Artemis98Hound> hounds,UUID preferred){}
    private Artemis98PhantomHunt(){}
    private static Identifier id(String s){return Identifier.fromNamespaceAndPath("everterra_next",s);}
    public static long count(int mode){return COUNTS[Math.clamp(mode,0,4)];}
    static void note(int mode){COUNTS[Math.clamp(mode,0,4)]++;}
    public static void setMarkedPredicate(BiPredicate<ServerPlayer,LivingEntity> predicate){marked=Objects.requireNonNull(predicate);}
    public static boolean marked(ServerPlayer p,LivingEntity t){return marked.test(p,t);}
    public static void register(){
        var key=ResourceKey.create(Registries.ENTITY_TYPE,id("artemis_phantom_hound"));
        HOUND=Registry.register(BuiltInRegistries.ENTITY_TYPE,key,EntityType.Builder.of(Artemis98Hound::new,MobCategory.MISC)
            .sized(.77f,1.12f).noSave().noSummon().noLootTable().clientTrackingRange(10).updateInterval(2).build(key));
        FabricDefaultAttributeRegistry.register(HOUND,Artemis98Hound.attributes());
        for(String cue:CUES){var name=id("artemis.phantom."+cue);SOUNDS.put(cue,Registry.register(BuiltInRegistries.SOUND_EVENT,name,SoundEvent.createFixedRangeEvent(name,32)));}
        ServerTickEvents.END_LEVEL_TICK.register(Artemis98PhantomHunt::tick);
    }
    static void sound(ServerLevel l,Vec3 v,String cue,float volume,float pitch){
        SoundEvent sound=SOUNDS.get(cue);if(sound!=null)l.playSound(null,v.x,v.y,v.z,sound,SoundSource.PLAYERS,volume,pitch);
    }
    static boolean eligible(ServerPlayer p,LivingEntity t){
        return t!=null&&t instanceof Enemy&&!(t instanceof Player)&&!(t instanceof Artemis98Hound)
            &&t.level()==p.level()&&OlympianAbilities.valid(p,t)&&!(t instanceof net.minecraft.world.entity.OwnableEntity)
            &&p.distanceToSqr(t)<=MAX_RANGE*MAX_RANGE;
    }
    static UUID preferred(ServerPlayer p){Pack pack=PACKS.get(p.getUUID());return pack==null?null:pack.preferred;}
    /** Called only on a confirmed real arrow hit, never from client targeting input. */
    public static void redirect(ServerPlayer p,LivingEntity t){
        if(!eligible(p,t))return;Pack pack=PACKS.get(p.getUUID());
        if(pack!=null&&pack.level==p.level())PACKS.put(p.getUUID(),new Pack(pack.level,pack.end,pack.hounds,t.getUUID()));
    }
    private static boolean free(ServerLevel l,ServerPlayer p,BlockPos b,List<Vec3> selected){
        if(!l.isInWorldBounds(b)||!l.isInWorldBounds(b.above())||!l.isInWorldBounds(b.below())
            ||!l.getWorldBorder().isWithinBounds(b)||!l.hasChunkAt(b))return false;
        var floor=l.getBlockState(b.below());
        if(!floor.isFaceSturdy(l,b.below(),Direction.UP)||!floor.getFluidState().isEmpty()||!l.getFluidState(b).isEmpty())return false;
        Vec3 v=Vec3.atBottomCenterOf(b);for(Vec3 q:selected)if(q.distanceToSqr(v)<1.3)return false;
        return p.position().distanceToSqr(v)<36&&l.noCollision(p,new AABB(v.x-.40,v.y,v.z-.4,v.x+.4,v.y+1.14,v.z+.4));
    }
    private static Vec3 summonPoint(ServerLevel l,ServerPlayer p,Vec3 wish,List<Vec3> selected){
        BlockPos b=BlockPos.containing(wish);
        for(int r=0;r<=2;r++)for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++)if(r==0||Math.max(Math.abs(dx),Math.abs(dz))==r)
            for(int dy:new int[]{0,1,-1,2,-2}){BlockPos q=b.offset(dx,dy,dz);if(free(l,p,q,selected))return Vec3.atBottomCenterOf(q);}
        return null;
    }
    public static boolean cast(ServerPlayer p,boolean full){
        if(HOUND==null||!p.isAlive()||p.isSpectator())return false;
        ServerLevel l=p.level();Pack old=PACKS.get(p.getUUID());if(old!=null&&l==old.level&&l.getGameTime()<old.end)return false;
        Vec3 forward=new Vec3(p.getLookAngle().x,0,p.getLookAngle().z).normalize();if(forward.lengthSqr()<.1)forward=new Vec3(0,0,1);
        Vec3 side=new Vec3(forward.z,0,-forward.x);
        List<Vec3> positions=new ArrayList<>(3);
        for(int i=0;i<(full?3:2);i++){
            Vec3 wish=i==2?p.position().subtract(forward.scale(2.15)):p.position().add(side.scale(i==0?1.65:-1.65)).add(forward.scale(.55));
            Vec3 spot=summonPoint(l,p,wish,positions);if(spot==null)return false;positions.add(spot);
        }
        List<Artemis98Hound> hounds=new ArrayList<>(positions.size());
        for(int i=0;i<positions.size();i++){
            Artemis98Hound h=HOUND.create(l,EntitySpawnReason.TRIGGERED);
            if(h==null){for(var e:hounds)e.discard();return false;}
            h.configure(p,full,i==2);h.setPos(positions.get(i));h.setYRot(p.getYRot());h.setYBodyRot(p.getYRot());h.setYHeadRot(p.getYRot());
            if(!l.addFreshEntity(h)){for(var e:hounds)e.discard();return false;}
            hounds.add(h);
        }
        if(old!=null)for(var h:old.hounds)h.discard();
        PACKS.put(p.getUUID(),new Pack(l,l.getGameTime()+DURATION,List.copyOf(hounds),null));
        sound(l,p.position(),"formation",.75f,1f);
        for(Vec3 v:positions){
            // Narrow arrows drive into each spawn point before the hound's layered
            // strands assemble. No portal, circle, or screen-wide particle cloud.
            for(int n=0;n<9;n++){Vec3 s=v.add(0,1.55-n*.16,0);l.sendParticles(n%3==0?BLUE:SILVER,s.x,s.y,s.z,1,.015,.03,.015,0);}
            l.sendParticles(ParticleTypes.CLOUD,v.x,v.y+.08,v.z,5,.20,.035,.20,.015);
        }
        note(0);return true;
    }
    public static int activeHounds(ServerPlayer p){Pack a=PACKS.get(p.getUUID());if(a==null||a.level!=p.level()||a.end<=p.level().getGameTime())return 0;return (int)a.hounds.stream().filter(LivingEntity::isAlive).count();}
    private static void mod(AttributeInstance a,Identifier key,double value){
        if(a==null)return;var old=a.getModifier(key);
        if(value==0){if(old!=null)a.removeModifier(key);return;}
        if(old==null||Double.compare(old.amount(),value)!=0){a.removeModifier(key);a.addTransientModifier(new AttributeModifier(key,value,AttributeModifier.Operation.ADD_MULTIPLIED_BASE));}
    }
    private static void tick(ServerLevel l){
        long t=l.getGameTime();
        for(var it=PACKS.entrySet().iterator();it.hasNext();){var entry=it.next();Pack a=entry.getValue();if(a.level!=l)continue;
            ServerPlayer p=l.getServer().getPlayerList().getPlayer(entry.getKey());
            if(p==null||!p.isAlive()||p.isSpectator()||p.level()!=l||t>=a.end||a.hounds.stream().noneMatch(LivingEntity::isAlive)){
                for(var h:a.hounds)if(!h.isRemoved())h.discard();it.remove();
            }
        }
        for(ServerPlayer p:l.players()){
            boolean active=activeHounds(p)>0&&p.isAlive()&&!p.isSpectator();
            var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
            mod(speed,MOBILITY,active?.15:0);
            // Scaling the native movement attribute while drawing a Moonhunter
            // offsets part of vanilla's use slowdown, on both server and client.
            mod(speed,DRAW,active&&p.isUsingItem()&&p.getUseItem().is(Moonhunter96.BOW)?.45:0);
        }
    }
}