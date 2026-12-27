package com.everterra.next.mining;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.*;
import java.util.*;

/** A bounded, moving fluid volume. Real entity motion; no persistent water placement or terrain damage. */
public final class OlympianWaterLift {
    private static final int LIMIT=4,COST=1,MAX_AGE=320;
    private static final Map<UUID,Lift> ACTIVE=new HashMap<>();
    private static final Map<UUID,Long> COOLDOWN=new HashMap<>();
    private static final class Lift {
        final ServerLevel level; final UUID owner; final Vec3 source; final ItemStack stack; final double radius;
        final long born; final int shape; final boolean condensed; final Set<UUID> struck=new HashSet<>(),entrained=new HashSet<>();
        Vec3 center,velocity=Vec3.ZERO,heading=Vec3.ZERO;int phase=0;long release;
        Lift(ServerPlayer p,OlympianOceanDominion.LiftSource s,long now){
            level=p.level();owner=p.getUUID();source=s.center();stack=p.getMainHandItem();radius=s.radius();born=now;condensed=s.connectedColumns()==0;shape=s.connectedColumns()<4?0:s.waters()==OlympianOceanDominion.Waters.RIVER?2:s.waters()==OlympianOceanDominion.Waters.SEA?3:1;
            center=source.add(0,-radius*.5,0);
        }
    }
    public record Packet(String dimension,UUID owner,Vec3 source,Vec3 center,Vec3 velocity,float radius,int phase,int age,int shape,Vec3 heading) implements CustomPacketPayload {
        public static final Type<Packet> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","water_lift"));
        public static final StreamCodec<FriendlyByteBuf,Packet> CODEC=new StreamCodec<>(){
            public Packet decode(FriendlyByteBuf b){return new Packet(b.readUtf(128),b.readUUID(),read(b),read(b),read(b),b.readFloat(),b.readVarInt(),b.readVarInt(),b.readVarInt(),read(b));}
            public void encode(FriendlyByteBuf b,Packet p){b.writeUtf(p.dimension,128);b.writeUUID(p.owner);write(b,p.source);write(b,p.center);write(b,p.velocity);b.writeFloat(p.radius);b.writeVarInt(p.phase);b.writeVarInt(p.age);b.writeVarInt(p.shape);write(b,p.heading);}
        };
        public Type<Packet> type(){return TYPE;}
        private static Vec3 read(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
        private static void write(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
        public boolean valid(){return radius>=.5&&radius<=7.5&&shape>=0&&shape<=3&&Double.isFinite(heading.lengthSqr())&&phase>=0&&phase<=3&&age>=0&&age<400&&Double.isFinite(center.lengthSqr())&&Double.isFinite(source.lengthSqr())&&Double.isFinite(velocity.lengthSqr());}
    }
    private OlympianWaterLift(){}
    public static void register(){
        PayloadTypeRegistry.clientboundPlay().register(Packet.TYPE,Packet.CODEC);
        ServerTickEvents.END_SERVER_TICK.register(server->{
            for(Lift f:List.copyOf(ACTIVE.values())){
                ServerPlayer p=server.getPlayerList().getPlayer(f.owner);
                long now=f.level.getGameTime();
                if(p==null||!p.isAlive()||p.level()!=f.level||p.getMainHandItem()!=f.stack||now-f.born>(f.condensed?145:MAX_AGE)||p.position().distanceToSqr(f.center)>56*56){
                    finish(f,now);continue;
                }
                tick(f,p,now);
            }
            COOLDOWN.entrySet().removeIf(e->e.getValue()<server.overworld().getGameTime()-1200);
        });
    }
    public static boolean cast(ServerPlayer p){
        if(p.isSpectator()||!p.isAlive()||OlympianWeapons.kind(p.getMainHandItem())!=3)return false;
        Lift f=ACTIVE.get(p.getUUID());long now=p.level().getGameTime();
        if(f!=null){
            if(f.phase!=0||now-f.born<12)return false;
            OlympianCastPosePayload.send(p,3,3,20,4);f.phase=p.isShiftKeyDown()?2:1;f.release=now;f.heading=p.getLookAngle().normalize();
            p.sendOverlayMessage(Component.literal(f.phase==1?"Tidal Grasp — release":"Tidal Grasp — return"));liftSound(f,f.center,f.phase==1?"release":"return",.94f);return true;
        }
        if(COOLDOWN.getOrDefault(p.getUUID(),0L)>now)return fail(p,"Tidal Grasp is recharging.");
        if(ACTIVE.size()>=LIMIT)return fail(p,"Too many active water volumes.");
        ItemStack stack=p.getMainHandItem();
        var source=OlympianOceanDominion.liftSource(p.level(),p);
        if(source==null){Vec3 point=p.getEyePosition().add(p.getLookAngle().scale(1.4)).add(0,-.5,0);source=new OlympianOceanDominion.LiftSource(point,OlympianOceanDominion.Waters.LAKE,.78,0,0);}
        OlympianCastPosePayload.send(p,3,2,42,16);f=new Lift(p,source,now);ACTIVE.put(p.getUUID(),f);
        liftSound(f,f.source,"cast",.98f);
        p.sendOverlayMessage(Component.literal((f.condensed?"Condensed Brine":"Tidal Grasp")+" — look to steer; R to launch; sneak + R to return"));
        sync(f,now,0);return true;
    }
    private static boolean fail(ServerPlayer p,String message){p.sendOverlayMessage(Component.literal(message));return false;}
    private static void tick(Lift f,ServerPlayer p,long now){
        long age=now-f.born;Vec3 next;
        if(f.phase==0){
            if(age<24){double u=Math.clamp(age/24.0,0,1);u=u*u*(3-2*u);next=f.source.add(0,-f.radius*.5+u*(f.radius*1.65+2),0);}
            else{
                Vec3 goal=p.getEyePosition().add(p.getLookAngle().scale(5+f.radius*1.2));
                goal=new Vec3(goal.x,Math.clamp(goal.y,f.source.y+f.radius*.7,f.source.y+22),goal.z);
                next=f.center.add(goal.subtract(f.center).scale(.16));if(next.distanceToSqr(f.center)>1.44)next=f.center.add(next.subtract(f.center).normalize().scale(1.2));
            }
            if(age>=(f.condensed?105:270)){f.phase=2;f.release=now;liftSound(f,f.center,"return",.82f);}
        }else if(f.phase==1){next=f.center.add(f.heading.scale(1.38)).add(0,-.025*(now-f.release),0);if(now-f.release>=28){finish(f,now);return;}}
        else{Vec3 goal=f.source.add(0,-f.radius*.55,0);next=f.center.add(goal.subtract(f.center).scale(.19));if(now-f.release>=32||next.distanceToSqr(goal)<.5){finish(f,now);return;}}
        if(!f.level.hasChunkAt(BlockPos.containing(next))||!f.level.isInWorldBounds(BlockPos.containing(next))){finish(f,now);return;}
        var hit=f.level.clip(new ClipContext(f.center,next,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        if(hit.getType()==HitResult.Type.BLOCK){if(f.phase==1){finish(f,now);return;}next=f.center;}
        f.velocity=next.subtract(f.center);f.center=next;if(f.phase==0)f.heading=p.getLookAngle().normalize();
        influence(f,p,now);
        if(age%3==0)sync(f,now,f.phase);
    }
    private static void influence(Lift f,ServerPlayer p,long now){
        double r=f.radius;double stretch=f.shape==2?1.45:1;AABB box=new AABB(f.center,f.center).inflate(r*stretch,r*.84,r*stretch);
        AABB sourceBox=new AABB(f.source,f.source).inflate(r*1.1,r*.9,r*1.1);
        if(now-f.born<26)for(Entity e:f.level.getEntities((Entity)null,sourceBox,e->e!=p&&!e.isRemoved()&&!e.isSpectator()&&e.getVehicle()==null)){
            if(f.entrained.size()<48)f.entrained.add(e.getUUID());
        }
        var nearby=new ArrayList<Entity>(f.level.getEntities((Entity)null,box,e->e!=p&&!e.isRemoved()&&!e.isSpectator()&&e.getVehicle()==null));
        for(UUID id:f.entrained){Entity e=f.level.getEntity(id);if(e!=null&&!e.isRemoved()&&!nearby.contains(e)&&e.position().distanceToSqr(f.center)<r*r*16)nearby.add(e);}
        for(Entity e:nearby.stream()
                .sorted(Comparator.comparingDouble(e->e.position().distanceToSqr(f.center))).limit(64).toList()){
            Vec3 torso=e.position().add(0,e.getBbHeight()*.45,0);Vec3 delta=torso.subtract(f.center);
            Vec3 axis=new Vec3(f.heading.x,0,f.heading.z).normalize();double along=delta.dot(axis),cross=delta.dot(new Vec3(-axis.z,0,axis.x));double radial=f.shape==2?along*along/2.10+cross*cross/.72:delta.x*delta.x+delta.z*delta.z;if(radial+delta.y*delta.y/.7056>r*r*1.2&&!f.entrained.contains(e.getUUID()))continue;
            if(f.entrained.size()<64)f.entrained.add(e.getUUID()); Vec3 flow=f.velocity.scale(1.08).add(delta.scale(-.16)).add(0,.21,0);
            if(f.phase==1){flow=flow.add(f.heading.scale(.55));if(e instanceof LivingEntity live&&OlympianAbilities.valid(p,live)&&f.struck.add(e.getUUID()))live.hurtServer(f.level,f.level.damageSources().playerAttack(p),(float)Math.clamp(r*3.4,4,26));}
            Vec3 motion=e.getDeltaMovement().scale(.28).add(flow);
            if(motion.lengthSqr()>6.25)motion=motion.normalize().scale(2.5);
            e.setDeltaMovement(motion);e.push(0,0,0);e.resetFallDistance();
            if(e instanceof ServerPlayer swimmer)swimmer.connection.send(new ClientboundSetEntityMotionPacket(e));
            else if(e instanceof AbstractBoat&&e.getControllingPassenger() instanceof ServerPlayer driver)driver.connection.send(new ClientboundSetEntityMotionPacket(e));
        }
    }
    private static void finish(Lift f,long now){ACTIVE.remove(f.owner);COOLDOWN.put(f.owner,now+100);sync(f,now,3);liftSound(f,f.center,"splash",.82f);}
    private static void liftSound(Lift f,Vec3 at,String phase,float volume){
        LegendarySounds.play(f.level,at,"poseidon."+(f.condensed?"condensed_brine":"tidal_grasp")+"."+phase,volume);
    }
    private static void sync(Lift f,long now,int phase){
        Packet packet=new Packet(f.level.dimension().identifier().toString(),f.owner,f.source,f.center,f.velocity,(float)f.radius,phase,(int)Math.clamp(now-f.born,0,300),f.shape,f.heading);
        for(ServerPlayer view:f.level.players())if((phase==3||view.position().distanceToSqr(f.center)<120*120)&&ServerPlayNetworking.canSend(view,Packet.TYPE))ServerPlayNetworking.send(view,packet);
    }
    public static double drawdown(ServerLevel level,double x,double z,double tick){double h=0;for(Lift f:ACTIVE.values())if(f.level==level&&!f.condensed){h+=drawdown(f.source,f.radius,x,z,tick-f.born,f.phase);}return h;}
    public static double drawdown(Vec3 source,double radius,double x,double z,double age,int phase){double k=Math.max(0,1-Math.hypot(x-source.x,z-source.z)/(radius*1.65));return -Math.min(1.55,radius*.28)*k*k*Math.clamp(age/20,0,1)*(phase==2?.5:1);}
    public record Snapshot(Vec3 source,Vec3 center,double radius,int phase,int shape,boolean condensed){}
    public static Snapshot snapshot(ServerPlayer player){Lift f=ACTIVE.get(player.getUUID());return f==null?null:new Snapshot(f.source,f.center,f.radius,f.phase,f.shape,f.condensed);}
}
