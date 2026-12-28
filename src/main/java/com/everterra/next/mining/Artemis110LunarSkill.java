package com.everterra.next.mining;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLevelEvents;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import java.util.*;

/** Selene's Verdict: a server-owned fictional magical bow technique.
 * Client input supplies press/release/cancel only, never damage or positions. */
public final class Artemis110LunarSkill {
 public static final int START=0, QUICK=1, CHARGED=2, SHOT=3, IMPACT=4, CANCEL=5;
 public static final int HOLD=5,FULL=56,MAX_HOLD=180,RAPID_SHOTS=20,RAPID_INTERVAL=4,RAPID_DURATION=RAPID_SHOTS*RAPID_INTERVAL;
 private static final Map<ServerLevel,World> WORLDS=new WeakHashMap<>();
 private static final Map<ServerPlayer,Long> READY=new WeakHashMap<>();
 private static final long[] counts=new long[8];
 private record Charge(ServerPlayer owner,long start,int serial){}
 private record Volley(ServerPlayer owner,long release,int serial,int shots,boolean charged,float power,boolean full){}
 private record Bolt(ServerPlayer owner,int serial,Vec3 pos,Vec3 direction,long born,double travelled,float power,boolean charged,boolean full){}
 private static final class World {final Map<UUID,Charge> charges=new HashMap<>();final ArrayList<Volley> volleys=new ArrayList<>();final ArrayList<Bolt> bolts=new ArrayList<>();}
 private static int serial;
 private static final String[] SOUND_NAMES={"charge_open","charge_ready","quick_release","charged_release","quick_impact","charged_impact"};
 private static final net.minecraft.sounds.SoundEvent[] SOUNDS=new net.minecraft.sounds.SoundEvent[SOUND_NAMES.length];
 private static void sound(ServerLevel l,Vec3 pos,int index,float gain){var cue=SOUNDS[index];if(cue!=null)l.playSound(null,pos.x,pos.y,pos.z,cue,net.minecraft.sounds.SoundSource.PLAYERS,gain,1);}

 private Artemis110LunarSkill(){}
 public static long count(int i){return counts[i];}
 public static int cooldown(ServerPlayer p){return (int)Math.clamp(READY.getOrDefault(p,0L)-p.level().getGameTime(),0,1200);}
 public static boolean active(ServerPlayer p){return p.level() instanceof ServerLevel l&&WORLDS.containsKey(l)&&WORLDS.get(l).charges.containsKey(p.getUUID());}
 private static boolean usable(ServerPlayer p){return p.isAlive()&&!p.isSpectator()&&p.getMainHandItem().is(Moonhunter96.BOW)&&!p.isUsingItem();}
 public static void register(){
  PayloadTypeRegistry.clientboundPlay().register(Event.TYPE,Event.CODEC);
  for(int i=0;i<SOUND_NAMES.length;i++){Identifier id=Identifier.fromNamespaceAndPath("everterra_next","artemis_selene."+SOUND_NAMES[i]);SOUNDS[i]=net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT,id,net.minecraft.sounds.SoundEvent.createFixedRangeEvent(id,64));}
  ServerTickEvents.END_LEVEL_TICK.register(Artemis110LunarSkill::tick);
  ServerLevelEvents.UNLOAD.register((s,l)->WORLDS.remove(l));
 }
 public static boolean press(ServerPlayer p){
  if(!(p.level() instanceof ServerLevel l)||!usable(p)||Artemis112Syzygy.active(p)||cooldown(p)>0)return false;
  World w=WORLDS.computeIfAbsent(l,k->new World());
  if(w.charges.size()>=16||w.charges.containsKey(p.getUUID())||w.volleys.stream().anyMatch(v->v.owner==p))return false;
  Charge q=new Charge(p,l.getGameTime(),++serial);w.charges.put(p.getUUID(),q);
  send(l,p,START,q.serial,p.position(),p.getLookAngle(),0,MAX_HOLD);sound(l,p.position(),0,.85f);counts[0]++;return true;
 }
 public static boolean release(ServerPlayer p){
  if(!(p.level() instanceof ServerLevel l))return false;World w=WORLDS.get(l);
  if(w==null)return false;Charge q=w.charges.remove(p.getUUID());if(q==null)return false;
  long held=l.getGameTime()-q.start;
  if(!usable(p)||held>=MAX_HOLD||w.volleys.size()>=32||w.bolts.size()>=96){send(l,p,CANCEL,q.serial,p.position(),p.getLookAngle(),0,1);return false;}
  boolean charged=held>=HOLD,full=Artemis98Passive.full(p);
  float power=charged?(float)Math.clamp((held-HOLD)/(double)(FULL-HOLD),0,1):0;
  if(full)Artemis98Passive.consume(p);
  int cd=charged?20*(12+(int)(power*8)):280;READY.put(p,l.getGameTime()+cd);
  w.volleys.add(new Volley(p,l.getGameTime()+1,q.serial,charged?1:RAPID_SHOTS,charged,power,full));
  send(l,p,charged?CHARGED:QUICK,q.serial,p.position(),p.getLookAngle(),power,cd);counts[charged?2:1]++;
  return true;
 }
 public static void cancel(ServerPlayer p){
  if(!(p.level() instanceof ServerLevel l))return;World w=WORLDS.get(l);if(w==null)return;
  Charge q=w.charges.remove(p.getUUID());if(q!=null){send(l,p,CANCEL,q.serial,p.position(),p.getLookAngle(),0,1);counts[5]++;}
 }
 private static boolean loaded(ServerLevel l,Vec3 v){BlockPos at=BlockPos.containing(v);return l.isInWorldBounds(at)&&l.hasChunkAt(at)&&l.getWorldBorder().isWithinBounds(at);}
 private static boolean loaded(ServerLevel l,Vec3 a,Vec3 b){int n=Math.clamp((int)Math.ceil(a.distanceTo(b)/3),1,24);for(int i=0;i<=n;i++)if(!loaded(l,a.lerp(b,i/(double)n)))return false;return true;}
 private static HitResult clip(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){return l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));}
 private static boolean clear(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){return loaded(l,a,b)&&clip(l,p,a,b).getType()!=HitResult.Type.BLOCK;}
 private static boolean hostile(ServerPlayer p,LivingEntity e){return ArtemisTargets.valid(p,e);}
 private static void tick(ServerLevel l){
  World w=WORLDS.get(l);if(w==null)return;long now=l.getGameTime();
  for(var q:new ArrayList<>(w.charges.values())){
   if(q.owner.level()!=l||!usable(q.owner)||now-q.start>=MAX_HOLD){w.charges.remove(q.owner.getUUID());if(q.owner.level()==l)send(l,q.owner,CANCEL,q.serial,q.owner.position(),q.owner.getLookAngle(),0,1);counts[5]++;}else if(now-q.start==FULL)sound(l,q.owner.position(),1,.85f);
  }
  for(var v:new ArrayList<>(w.volleys)){
   if(v.owner.level()!=l||!usable(v.owner)){w.volleys.remove(v);continue;}
   if(now<v.release)continue;w.volleys.remove(v);
   Vec3 origin=Artemis98CrescentHunt.muzzle(v.owner,1),dir=v.owner.getEyePosition().add(v.owner.getLookAngle().scale(24)).subtract(origin).normalize();
   if(clear(l,v.owner,v.owner.getEyePosition(),origin)&&w.bolts.size()<96){
    int shot=++serial;float power=v.charged?Math.max(.12f,v.power):(v.shots%5==1?.08f:0);
    LivingEntity target=ArtemisTargets.acquire(l,v.owner,origin,dir,v.charged?56:42,.65);
    if(target!=null)dir=Artemis100ArrowHoming.steer(dir,ArtemisTargets.aim(target).subtract(origin).normalize(),.48);
    w.bolts.add(new Bolt(v.owner,shot,origin,dir,now,0,power,v.charged,v.full));
    send(l,v.owner,SHOT,shot,origin,dir,power,v.charged?36:24);
    sound(l,origin,v.charged?3:2,v.charged?1f:.80f);counts[3]++;
   }
   if(v.shots>1)w.volleys.add(new Volley(v.owner,now+RAPID_INTERVAL,v.serial,v.shots-1,false,0,v.full));
  }
  for(var b:new ArrayList<>(w.bolts)){
   w.bolts.remove(b);if(b.owner.level()!=l||!b.owner.isAlive())continue;
   double speed=b.charged?2.6:2.25,range=b.charged?72:48;
   if(now-b.born>=36||b.travelled>=range)continue;
   Vec3 next=b.pos.add(b.direction.scale(Math.min(speed,range-b.travelled)));
   if(!loaded(l,b.pos,next))continue;
   HitResult block=clip(l,b.owner,b.pos,next);Vec3 end=block.getType()==HitResult.Type.BLOCK?block.getLocation():next;
   var hit=ArtemisTargets.sweep(l,b.owner,b.pos,end,b.charged?.27:.18,t->true);
   if(hit!=null&&hit.getEntity() instanceof LivingEntity target){impact(l,b,hit.getLocation(),target);continue;}
   if(block.getType()==HitResult.Type.BLOCK){impact(l,b,end,null);continue;}
   w.bolts.add(new Bolt(b.owner,b.serial,next,b.direction,b.born,b.travelled+b.pos.distanceTo(next),b.power,b.charged,b.full));
  }
  if(w.charges.isEmpty()&&w.volleys.isEmpty()&&w.bolts.isEmpty())WORLDS.remove(l);
 }
 private static void impact(ServerLevel l,Bolt b,Vec3 at,LivingEntity direct){
  float mul=b.full?1.25f:1,base=(b.charged?50+90*b.power:(b.power>0?36:24))*mul;
  if(direct!=null&&direct.hurtServer(l,l.damageSources().indirectMagic(b.owner,b.owner),base)){counts[4]++;Artemis98Passive.mark(b.owner,direct);if(b.charged)direct.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS,60,1,false,true));}
  if(b.charged){
   double rad=2.5+3*b.power;
   for(var t:l.getEntitiesOfClass(LivingEntity.class,new AABB(at.add(-rad,-rad,-rad),at.add(rad,rad,rad)),e->e!=direct&&hostile(b.owner,e)&&e.distanceToSqr(at)<rad*rad).stream().limit(16).toList()){
    if(clear(l,b.owner,at,t.getEyePosition())&&t.hurtServer(l,l.damageSources().indirectMagic(b.owner,b.owner),(28+28*b.power)*mul)){counts[4]++;t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS,45,0,false,true));}
   }
  }
  send(l,b.owner,IMPACT,b.serial,at,b.direction,b.power,b.charged?24:10);sound(l,at,b.charged?5:4,b.charged?1f:.65f);
 }
 private static void send(ServerLevel l,ServerPlayer p,int phase,int serial,Vec3 at,Vec3 dir,float power,int ticks){
  Event e=new Event(l.dimension().identifier().toString(),phase,p.getId(),serial,at,dir.normalize(),power,ticks);
  for(ServerPlayer v:l.players())if((v==p||v.position().distanceToSqr(at)<=10000)&&ServerPlayNetworking.canSend(v,Event.TYPE))ServerPlayNetworking.send(v,e);
 }
 public record Event(String dimension,int phase,int caster,int serial,Vec3 at,Vec3 direction,float power,int ticks) implements CustomPacketPayload{
  public static final Type<Event> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","artemis110_selene"));
  private static Vec3 read(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
  private static void write(FriendlyByteBuf b,Vec3 p){b.writeDouble(p.x);b.writeDouble(p.y);b.writeDouble(p.z);}
  public static final StreamCodec<FriendlyByteBuf,Event> CODEC=new StreamCodec<>(){
   public Event decode(FriendlyByteBuf b){return new Event(b.readUtf(128),b.readVarInt(),b.readVarInt(),b.readVarInt(),read(b),read(b),b.readFloat(),b.readVarInt());}
   public void encode(FriendlyByteBuf b,Event p){b.writeUtf(p.dimension,128);b.writeVarInt(p.phase);b.writeVarInt(p.caster);b.writeVarInt(p.serial);write(b,p.at);write(b,p.direction);b.writeFloat(p.power);b.writeVarInt(p.ticks);}
  };
  public Type<Event> type(){return TYPE;}
  public boolean valid(){return phase>=0&&phase<=5&&caster>=0&&serial>0&&Double.isFinite(at.x)&&Double.isFinite(at.y)&&Double.isFinite(at.z)&&Double.isFinite(direction.lengthSqr())&&direction.lengthSqr()<=1.01&&Float.isFinite(power)&&power>=0&&power<=1&&ticks>=1&&ticks<=1200;}
 }
}
