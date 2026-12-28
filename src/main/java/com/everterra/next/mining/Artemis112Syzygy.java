package com.everterra.next.mining;

import net.fabricmc.fabric.api.event.lifecycle.v1.*;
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
import net.minecraft.world.effect.*;
import net.minecraft.sounds.*;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import java.util.*;

/** The Final Eclipse: independent bounded fictional combat timeline. */
public final class Artemis112Syzygy {
 public static final int START=0,LAUNCH=1,IMPACT=2,PULSE=3,END=4,RELEASE=130,LIFE=360,COOLDOWN=3600;
 private static final Map<ServerLevel,Map<UUID,Cast>> ACTIVE=new WeakHashMap<>();
 private static final Map<ServerPlayer,Long> READY=new WeakHashMap<>();
 private static final long[] COUNTS=new long[9];
 private static int serial;
 public static final double RANGE=192,SPEED=3.4;
 public static final int AFTERMATH=168,DETONATION=20;
 private static double radius=80,inner=5,outer=10;
 public static double radius(){return radius;}
 private static double readRadius(){
  try{
   var path=net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("everterra-artemis113.properties");
   var props=new Properties();
   if(java.nio.file.Files.exists(path)){try(var in=java.nio.file.Files.newBufferedReader(path)){props.load(in);}}
   else{props.setProperty("ultimate.radius","80");try(var out=java.nio.file.Files.newBufferedWriter(path)){props.store(out,"Final Eclipse radius, 40-100 blocks. No block destruction.");}}
   inner=bounded(props.getProperty("ultimate.corridor.inner","5"),5,4,6);outer=bounded(props.getProperty("ultimate.corridor.outer","10"),10,8,12);double r=Double.parseDouble(props.getProperty("ultimate.radius","80"));return Double.isFinite(r)?Math.clamp(r,40,100):80;
  }catch(Exception ignored){return 80;}
 }
 private static double bounded(String s,double fallback,double a,double b){try{double v=Double.parseDouble(s);return Double.isFinite(v)?Math.clamp(v,a,b):fallback;}catch(Exception ignored){return fallback;}}
 private static final String[] CUES={"awaken","moon","sun","ascension","converge","eclipse","release","impact","fade","compression","detonation","shockfront"};
 private static final SoundEvent[] SFX=new SoundEvent[CUES.length];
 private static final class Cast{
  final ServerPlayer p;final int id;final long born;final Vec3 origin,heading;
  final double floor;
  Vec3 shot,dir,impact,contact;long impactTime;double distance,maxLift;boolean released;
  final Map<UUID,Float> damage=new HashMap<>();final Set<UUID> corridor=new HashSet<>();
  Cast(ServerPlayer player,int id){p=player;this.id=id;born=p.level().getGameTime();origin=p.position();Vec3 d=p.getLookAngle();Vec3 f=new Vec3(d.x,0,d.z);heading=f.lengthSqr()>.001?f.normalize():new Vec3(0,0,1);floor=p.getY();}
 }
 private Artemis112Syzygy(){}
 public static long count(int i){return COUNTS[i];}
 public static int cooldown(ServerPlayer p){return (int)Math.clamp(READY.getOrDefault(p,0L)-p.level().getGameTime(),0,COOLDOWN);}
 public static boolean active(ServerPlayer p){return p.level() instanceof ServerLevel l&&ACTIVE.containsKey(l)&&ACTIVE.get(l).containsKey(p.getUUID());}
 public static void register(){
  radius=readRadius();PayloadTypeRegistry.clientboundPlay().register(Event.TYPE,Event.CODEC);
  for(int i=0;i<CUES.length;i++){var id=Identifier.fromNamespaceAndPath("everterra_next","artemis_syzygy."+CUES[i]);SFX[i]=net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT,id,SoundEvent.createFixedRangeEvent(id,140));}
  ServerTickEvents.END_LEVEL_TICK.register(Artemis112Syzygy::tick);
  ServerLevelEvents.UNLOAD.register((s,l)->ACTIVE.remove(l));
 }
 private static boolean usable(ServerPlayer p){return p.isAlive()&&!p.isSpectator()&&!p.isUsingItem()&&p.getMainHandItem().is(Moonhunter96.BOW);}
 public static boolean cast(ServerPlayer p){
  if(!(p.level() instanceof ServerLevel l)||!usable(p)||active(p)||Artemis110LunarSkill.active(p)||cooldown(p)>0)return false;
  if(!Artemis98Passive.full(p)){p.sendOverlayMessage(Component.literal("The Final Eclipse requires Lunar Focus 5/5").withStyle(ChatFormatting.AQUA));return false;}
  var w=ACTIVE.computeIfAbsent(l,k->new HashMap<>());if(w.size()>=4)return false;
  Cast c=new Cast(p,++serial);w.put(p.getUUID(),c);Artemis98Passive.consume(p);READY.put(p,l.getGameTime()+COOLDOWN);
  sound(l,c.origin,0,.90f);send(l,c,START,c.origin,c.heading,0,LIFE);counts(0);return true;
 }
 private static void counts(int i){COUNTS[i]++;}
 private static void sound(ServerLevel l,Vec3 at,int i,float volume){l.playSound(null,at.x,at.y,at.z,SFX[i],SoundSource.PLAYERS,volume,1);}
 private static double smooth(double x){x=Math.clamp(x,0,1);return x*x*(3-2*x);}
 private static boolean loaded(ServerLevel l,Vec3 v){BlockPos b=BlockPos.containing(v);return l.isInWorldBounds(b)&&l.hasChunkAt(b)&&l.getWorldBorder().isWithinBounds(b);}
 private static boolean loaded(ServerLevel l,Vec3 a,Vec3 b){int n=Math.clamp((int)Math.ceil(a.distanceTo(b)/3),1,32);for(int i=0;i<=n;i++)if(!loaded(l,a.lerp(b,i/(double)n)))return false;return true;}
 private static HitResult clip(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){return l.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));}
 private static boolean clear(ServerLevel l,ServerPlayer p,Vec3 a,Vec3 b){return loaded(l,a,b)&&clip(l,p,a,b).getType()!=HitResult.Type.BLOCK;}
 private static boolean hostile(ServerPlayer p,LivingEntity e){return OlympianAbilities.valid(p,e)&&(e instanceof Enemy||e instanceof Player t&&p.canHarmPlayer(t));}
 private static void tick(ServerLevel l){
  var map=ACTIVE.get(l);if(map==null)return;long now=l.getGameTime();
  for(var c:new ArrayList<>(map.values())){
   ServerPlayer p=c.p;int age=(int)(now-c.born);
   if(p.level()!=l||!p.isAlive()||p.isSpectator()||(!c.released&&!usable(p))){finish(l,map,c,true);continue;}
   if(age==16)sound(l,c.origin,1,.83f);
   if(age==36)sound(l,c.origin,2,.88f);
   if(age==44)sound(l,p.position(),3,.86f);
   if(age==70)sound(l,p.position(),4,.88f);
   if(age==100)sound(l,p.position(),5,.90f);if(age==122)sound(l,p.position(),9,.73f);
   if(age>=44&&age<RELEASE){
    // No flight toggles or permanent gravity edits. A local collision-
    // checked rise targets at most four blocks relative to the starting Y.
    double dy=(c.floor+4*smooth((age-44)/28.)-p.getY())*.28;
    dy=Math.clamp(dy,-.28,.24);
    Vec3 pos=p.position().add(0,dy,0);
    if(loaded(l,pos)&&l.noCollision(p,p.getBoundingBox().move(0,dy,0))){
      if(Math.abs(dy)>.018)p.teleportTo(l,p.getX(),p.getY()+dy,p.getZ(),Set.of(),p.getYRot(),p.getXRot(),false);
      p.setDeltaMovement(new Vec3(p.getDeltaMovement().x,0,p.getDeltaMovement().z));p.needsSync=true;p.resetFallDistance();
      c.maxLift=Math.max(c.maxLift,p.getY()-c.floor);
    }else if(dy>0){p.setDeltaMovement(new Vec3(p.getDeltaMovement().x,0,p.getDeltaMovement().z));p.needsSync=true;}
   }
   if(age==RELEASE&&!c.released){
    c.released=true;c.shot=Artemis98CrescentHunt.muzzle(p,1);
    c.dir=p.getEyePosition().add(p.getLookAngle().scale(28)).subtract(c.shot).normalize();
    send(l,c,LAUNCH,c.shot,c.dir,age,65);sound(l,c.shot,6,1.25f);counts(1);
    p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,75,0,false,false));p.resetFallDistance();
    if(!clear(l,p,p.getEyePosition(),c.shot)){impact(l,c,p.getEyePosition(),null);continue;}
   }
   if(c.released&&c.impact==null){
    Vec3 next=c.shot.add(c.dir.scale(SPEED));
    if(!loaded(l,c.shot,next)){impact(l,c,c.shot,null);continue;}
    HitResult block=clip(l,p,c.shot,next);Vec3 end=block.getType()==HitResult.Type.BLOCK?block.getLocation():next;
    var hit=ProjectileUtil.getEntityHitResult(p,c.shot,end,new AABB(c.shot,end).inflate(.65),e->e instanceof LivingEntity t&&hostile(p,t)&&t.isPickable(),c.shot.distanceToSqr(end));
    if(hit!=null&&hit.getEntity() instanceof LivingEntity t){corridor(l,c,c.shot,hit.getLocation(),t);impact(l,c,hit.getLocation(),t);continue;}
    corridor(l,c,c.shot,end,null);
    c.distance+=c.shot.distanceTo(end);c.shot=end;
    if(block.getType()==HitResult.Type.BLOCK||c.distance>=RANGE){impact(l,c,end,null);continue;}
   }
   if(c.impact!=null){long t=now-c.impactTime;if(t>=1&&t<DETONATION&&t%2==1)pull(l,c,t);if(t==DETONATION||t==DETONATION+16||t==DETONATION+36){wave(l,c,t==DETONATION?85:t==DETONATION+16?22:14,null);sound(l,c.impact,t==DETONATION?10:11,t==DETONATION?1.25f:.85f);send(l,c,PULSE,c.impact,c.dir,(int)t,32);counts(3);}}
   if(c.impact!=null&&now-c.impactTime>=AFTERMATH||age>=LIFE+30)finish(l,map,c,false);
  }
  if(map.isEmpty())ACTIVE.remove(l);
 }
 private static void impact(ServerLevel l,Cast c,Vec3 at,LivingEntity target){
  if(c.impact!=null)return;c.contact=at;
  // Preserve the actual swept arrow hit. A grounded entity's contact
  // projects straight down onto its nearby support surface, not a remote
  // point: the blossom, attraction and detonation all share that root.
  Vec3 root=at;
  if(target!=null){
   Vec3 bottom=at.add(0,-2.6,0),top=at.add(0,.12,0);
   if(loaded(l,top,bottom)){
    HitResult ground=clip(l,c.p,top,bottom);
    if(ground.getType()==HitResult.Type.BLOCK&&ground.getLocation().y<=at.y+.01&&Math.abs(target.getY()-ground.getLocation().y)<.5)
     root=ground.getLocation().add(0,.045,0);
   }
  }else if(c.dir!=null&&target==null){
   // A tiny surface-side epsilon leaves the origin outside a struck block.
   Vec3 near=at.subtract(c.dir.scale(.035));if(loaded(l,near))root=near;
  }
  c.impact=root;c.impactTime=l.getGameTime();send(l,c,IMPACT,root,c.dir,(int)Math.round(radius),AFTERMATH);
  sound(l,root,7,.92f);counts(2);wave(l,c,35,target);
 }
 private static void corridor(ServerLevel l,Cast c,Vec3 a,Vec3 b,LivingEntity direct){
  if(c.corridor.size()>=128)return;Vec3 delta=b.subtract(a);double len=delta.lengthSqr();if(len<1e-8)return;
  var p=c.p;for(var e:l.getEntitiesOfClass(LivingEntity.class,new AABB(a,b).inflate(outer),x->x!=direct&&hostile(p,x)&&!c.corridor.contains(x.getUUID()))){
   if(c.corridor.size()>=128)break;Vec3 near=a.add(delta.scale(Math.clamp(e.getBoundingBox().getCenter().subtract(a).dot(delta)/len,0,1)));
   double d=e.getBoundingBox().getCenter().distanceTo(near);if(d>outer||!clear(l,p,near,e.getEyePosition()))continue;
   c.corridor.add(e.getUUID());apply(l,c,e,d<=inner?42:18);
  }
 }
 private static void apply(ServerLevel l,Cast c,LivingEntity e,float amount){
  float prior=c.damage.getOrDefault(e.getUUID(),0f);amount=Math.min(amount,240-prior);
  if(amount>0&&e.hurtServer(l,l.damageSources().indirectMagic(c.p,c.p),amount)){
   c.damage.put(e.getUUID(),prior+amount);e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,75,1,false,true));counts(4);
  }
 }
 public static float zone(double distance,double radius){
  double f=distance/radius;
  return f<=.15?2f:f<=.3125?1f:f<=.65?.65f:f<=1?.25f:0;
 }
 /** Game-only local gravity tether. Retains player permissions, server
  * collision and loaded chunk checks. No teleports or permanent properties. */
 private static void pull(ServerLevel l,Cast c,long age){
  Vec3 center=c.impact.add(0,.72,0);double r=radius;
  List<LivingEntity> targets=l.getEntitiesOfClass(LivingEntity.class,new AABB(center.add(-r,-r,-r),center.add(r,r,r)),e->hostile(c.p,e)&&e.distanceToSqr(c.impact)<=r*r)
      .stream().sorted(Comparator.comparingDouble(e->e.distanceToSqr(c.impact))).limit(64).toList();
  for(LivingEntity e:targets){
   Vec3 pos=e.getBoundingBox().getCenter(),delta=center.subtract(pos);
   double distance=delta.length();if(distance<1.25||!clear(l,c.p,center,e.getEyePosition()))continue;
   Vec3 d=new Vec3(delta.x,0,delta.z);double flat=d.length();if(flat<.35)continue;
   double intensity=(.48+.46*Math.sin(Math.PI*age/(double)DETONATION))*Math.max(.32,1-.52*distance/r);
   double speed=Math.min(Math.min(1.18,flat*.22),intensity);
   Vec3 motion=d.scale(speed/flat).add(0,Math.clamp(delta.y*.038,0,.14),0);
   Vec3 next=e.position().add(motion);
   if(!loaded(l,next)||!l.noCollision(e,e.getBoundingBox().move(motion)))continue;
   if(e instanceof ServerPlayer){e.setDeltaMovement(motion);e.needsSync=true;counts(8);}
   else{
    // NoAI mobs can discard ordinary velocity each movement tick. Move by a
    // small collision-resolved step so the attraction acts even on them.
    Vec3 before=e.position();e.move(MoverType.SELF,motion);
    if(e.position().distanceToSqr(before)>.0001){e.setDeltaMovement(motion.scale(.22));e.needsSync=true;counts(8);}
   }
  }
 }
 private static void wave(ServerLevel l,Cast c,float power,LivingEntity direct){
  double r=radius;Vec3 at=c.impact;var p=c.p;
  List<LivingEntity> targets=l.getEntitiesOfClass(LivingEntity.class,new AABB(at.add(-r,-r,-r),at.add(r,r,r)),e->hostile(p,e)&&e.distanceToSqr(at)<=r*r)
  .stream().sorted(Comparator.comparingDouble(e->e.distanceToSqr(at))).limit(128).toList();
  // Offload neither chunks nor collision: only already loaded candidates with clear sight.
  for(var e:targets){
   if(e!=direct&&!clear(l,p,at,e.getEyePosition()))continue;
   float amount=power*zone(Math.sqrt(e.distanceToSqr(at)),r);
   if(e==direct)amount=Math.max(120,amount);
   apply(l,c,e,amount);
  }
 }
 private static void finish(ServerLevel l,Map<UUID,Cast> map,Cast c,boolean canceled){
  map.remove(c.p.getUUID());if(c.p.level()==l){if(c.p.isAlive()&&c.maxLift>1){c.p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING,70,0,false,false));c.p.resetFallDistance();}send(l,c,END,c.p.position(),c.heading,canceled?1:0,20);sound(l,c.p.position(),8,.50f);}
  if(canceled)counts(5);else counts(6);if(c.maxLift>=2)counts(7);
 }
 private static void send(ServerLevel l,Cast c,int phase,Vec3 at,Vec3 d,int age,int ticks){Event e=new Event(l.dimension().identifier().toString(),phase,c.p.getId(),c.id,at,d.normalize(),age,ticks);for(var p:l.players())if((p==c.p||p.distanceToSqr(at.x,at.y,at.z)<=320*320)&&ServerPlayNetworking.canSend(p,Event.TYPE))ServerPlayNetworking.send(p,e);}
 public record Event(String dimension,int phase,int caster,int serial,Vec3 at,Vec3 direction,int age,int ticks) implements CustomPacketPayload{
  public static final Type<Event> TYPE=new Type<>(Identifier.fromNamespaceAndPath("everterra_next","artemis112_syzygy"));
  private static Vec3 read(FriendlyByteBuf b){return new Vec3(b.readDouble(),b.readDouble(),b.readDouble());}
  private static void write(FriendlyByteBuf b,Vec3 v){b.writeDouble(v.x);b.writeDouble(v.y);b.writeDouble(v.z);}
  public static final StreamCodec<FriendlyByteBuf,Event> CODEC=new StreamCodec<>(){
   public Event decode(FriendlyByteBuf b){return new Event(b.readUtf(128),b.readVarInt(),b.readVarInt(),b.readVarInt(),read(b),read(b),b.readVarInt(),b.readVarInt());}
   public void encode(FriendlyByteBuf b,Event e){b.writeUtf(e.dimension,128);b.writeVarInt(e.phase);b.writeVarInt(e.caster);b.writeVarInt(e.serial);write(b,e.at);write(b,e.direction);b.writeVarInt(e.age);b.writeVarInt(e.ticks);}
  };
  public Type<Event> type(){return TYPE;}
  public boolean valid(){return phase>=0&&phase<=4&&caster>=0&&serial>0&&Double.isFinite(at.x)&&Double.isFinite(at.y)&&Double.isFinite(at.z)&&Double.isFinite(direction.lengthSqr())&&direction.lengthSqr()<=1.01&&age>=0&&age<=390&&ticks>0&&ticks<=400;}
 }
}
