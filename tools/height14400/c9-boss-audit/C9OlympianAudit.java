package com.everterra.next.boss;

import com.everterra.next.worldgen.*;
import com.everterra.next.c9.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import java.util.*;
import java.lang.reflect.Method;

/** Actual generated courts, 6000-tick natural moving-target endurance, then controlled
 * collision/vertical/range tests and one physical victory trophy per god. No user save. */
public final class C9OlympianAudit implements DedicatedServerModInitializer{
 static final UUID ID=UUID.fromString("79fd23db-a2b1-47f0-8984-2529487b0220");
 static final int TRIAL=Integer.getInteger("everterra.qa.combatTicks",4800);
 static final Map<String,Method> TELEMETRY=new HashMap<>();
 ServerLevel l;ServerPlayer p;List<OlympianMiniBossSites.Site> sites;int index,stage,ticks;
 BlockPos at;OlympianMiniBossEntity b;Vec3 prev,death;double travel,maxWalkStep,playerTravel,minRange,maxRange,damageSum;
 int contacts,impulses,collisionTicks,waterTicks,casts,previousCast=-1,previousAge=-1,lastEnd=-1,minGap,maxGap,attackerHits,verticalHits,rangeHits,wallHits;
 int[] naturalUses=new int[5];final Set<Integer> modes=new TreeSet<>();final Set<Integer> seen=new TreeSet<>();
 final ArrayList<String> castLog=new ArrayList<>();final Map<BlockPos,BlockState> terrain=new LinkedHashMap<>(),wall=new LinkedHashMap<>();
 final Set<ChunkPos> forced=new HashSet<>();
 ItemEntity waterProbe;Vec3 waterStart;double maxWaterProbe;int waterProbeSamples,chainTicks;
 static void ck(boolean ok,String m){if(!ok)throw new IllegalStateException(m);}
 static int number(OlympianMiniBossEntity b,String m){
  try{return ((Number)TELEMETRY.computeIfAbsent(m,k->{try{return OlympianMiniBossEntity.class.getMethod(k);}catch(Exception e){throw new IllegalStateException("C9 OLYMPIAN telemetry missing "+k,e);}}).invoke(b)).intValue();}
  catch(Exception e){throw new IllegalStateException("C9 OLYMPIAN telemetry "+m,e);}
 }
 @Override public void onInitializeServer(){
  ServerLifecycleEvents.SERVER_STARTED.register(s->{try{start(s);}catch(Throwable t){fail(s,t);}});
  ServerTickEvents.END_SERVER_TICK.register(s->{try{if(stage>0&&stage<99)tick(s);}catch(Throwable t){fail(s,t);}});
  ServerLivingEntityEvents.AFTER_DAMAGE.register((victim,source,base,actual,blocked)->{
   if(victim!=p||b==null||source.getEntity()!=b||blocked||actual<=0)return;
   if(stage==2){damageSum+=actual;attackerHits++;}
   if(stage==3)wallHits++;if(stage==4)verticalHits++;if(stage==5)rangeHits++;
  });
 }
 void fail(MinecraftServer s,Throwable t){System.err.println("C9 OLYMPIAN SERVER FAIL kind="+index+" stage="+stage+" tick="+ticks+" "+t);stage=99;t.printStackTrace();s.halt(false);}
 void load(BlockPos pos,int r){for(int dz=-r;dz<=r;dz++)for(int dx=-r;dx<=r;dx++){ChunkPos c=new ChunkPos((pos.getX()>>4)+dx,(pos.getZ()>>4)+dz);if(forced.add(c)){l.setChunkForced(c.x(),c.z(),true);l.getChunk(c.x(),c.z());}}}
 void unload(){for(var c:forced)l.setChunkForced(c.x(),c.z(),false);forced.clear();}
 void tp(Vec3 pos){p.teleportTo(l,pos.x,pos.y,pos.z,Set.of(),0,0,false);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);}
 Vec3 home(){return Vec3.atBottomCenterOf(at);}
 static ItemStack enchant(ServerPlayer p,Item item,net.minecraft.resources.ResourceKey<Enchantment> key,int level){var stack=new ItemStack(item);stack.enchant(p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key),level);return stack;}
 void kit(){
  p.getInventory().clearContent();p.setItemSlot(EquipmentSlot.HEAD,enchant(p,Items.NETHERITE_HELMET,Enchantments.PROTECTION,4));p.setItemSlot(EquipmentSlot.CHEST,enchant(p,Items.NETHERITE_CHESTPLATE,Enchantments.PROTECTION,4));p.setItemSlot(EquipmentSlot.LEGS,enchant(p,Items.NETHERITE_LEGGINGS,Enchantments.PROTECTION,4));p.setItemSlot(EquipmentSlot.FEET,enchant(p,Items.NETHERITE_BOOTS,Enchantments.PROTECTION,4));
  p.setItemInHand(InteractionHand.MAIN_HAND,enchant(p,Items.NETHERITE_SWORD,Enchantments.SHARPNESS,5));p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));p.getInventory().setSelectedSlot(0);
  // Endurance-only instrumentation: not used in the normal-HP native client playtest.
  p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);p.setHealth(p.getMaxHealth());p.getFoodData().setFoodLevel(20);p.getFoodData().setSaturation(20);
 }
 void start(MinecraftServer s){
  l=s.overworld();var w=C9World.of(l);ck(w!=null,"C9 world must be active");sites=List.of(C9Terrain.arena(w,6),C9Terrain.arena(w,5),C9Terrain.arena(w,1));
  var profile=new GameProfile(ID,"Olympian120QA");var cookie=CommonListenerCookie.createInitial(profile,false);p=new ServerPlayer(s,l,profile,cookie.clientInformation());var connection=new Connection(PacketFlow.SERVERBOUND);new EmbeddedChannel(connection);s.getPlayerList().placeNewPlayer(connection,p,cookie);p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);kit();
  s.tickRateManager().setTickRate(60f);index=0;next();
 }
 void next(){unload();at=sites.get(index).spawn();var w=C9World.of(l);int realm=w.layout.realm(at.getY());w.state.unlock(p.getUUID(),realm);w.state.put("last:"+p.getUUID(),realm);load(at,3);ck(sites.get(index).generated(l),"actual seed42 court marker absent "+index);
  kit();tp(home().add(0,0,13));b=null;stage=1;ticks=0;
  System.out.println("C9 OLYMPIAN QA FIXTURE "+sites.get(index).kind()+" "+at+" endurance participant temporary 1000 HP; native client normal HP separately");
 }
 void naturalStart(){
  ck(!b.debug()&&b.phase()==1&&b.transitionTicks()==0&&b.getHealth()==b.getMaxHealth(),"natural actor not full one phase");
  ticks=0;stage=2;prev=b.position();travel=maxWalkStep=playerTravel=damageSum=0;contacts=impulses=collisionTicks=waterTicks=casts=attackerHits=0;waterProbeSamples=chainTicks=0;maxWaterProbe=0;
  seen.clear();modes.clear();castLog.clear();previousCast=previousAge=lastEnd=-1;minGap=99999;maxGap=0;minRange=99999;maxRange=0;terrain.clear();
  for(int x=-35;x<=35;x+=5)for(int z=-30;z<=30;z+=5)for(int dy=-1;dy<=1;dy++){
   BlockPos q=at.offset(x,dy,z);if(l.hasChunkAt(q))terrain.put(q,l.getBlockState(q));
  }
  System.out.println("C9 OLYMPIAN NATURAL START "+b.title()+" HP="+b.getHealth()+" sampleTerrain="+terrain.size());
 }
 void scriptMove(){
  Vec3 current=p.position(),c=home();double angle=ticks*.023+(index*.6),r;
  int beat=ticks%520;
  if(beat<95)r=7.5;else if(beat<205)r=13;else if(beat<335)r=23;else if(beat<440)r=index==1?29:32;else r=17;
  // Court centers are deliberately unobstructed; the path varies direction, range and tempo.
  Vec3 target=c.add(Math.cos(angle)*r,0,Math.sin(angle)*r);
  if(beat<40&&b.position().distanceTo(c)<25){Vec3 away=current.subtract(b.position());if(away.horizontalDistanceSqr()>.01)target=b.position().add(new Vec3(away.x,0,away.z).normalize().scale(4));target=new Vec3(target.x,c.y,target.z);}
  Vec3 d=target.subtract(current);Vec3 flat=new Vec3(d.x,0,d.z);Vec3 step=flat.horizontalDistance()>.12?flat.normalize().scale(Math.min(.25,flat.horizontalDistance())):Vec3.ZERO;
  Vec3 impulse=p.getDeltaMovement();if(impulse.horizontalDistance()>.055||Math.abs(impulse.y)>.045)impulses++;
  Vec3 motion=step.add(impulse.scale(.55));if(motion.horizontalDistance()>.75)motion=new Vec3(motion.x,0,motion.z).normalize().scale(.75);
  motion=new Vec3(motion.x,Math.clamp(c.y-current.y,-.18,.18),motion.z);
  if(current.add(motion).distanceTo(c)<38&&l.hasChunkAt(BlockPos.containing(current.add(motion))))p.move(MoverType.SELF,motion);
  p.setDeltaMovement(Vec3.ZERO);playerTravel+=p.position().distanceTo(current);
  double dist=p.distanceTo(b);minRange=Math.min(minRange,dist);maxRange=Math.max(maxRange,dist);
  if(ticks%20==0&&p.getHealth()<150)p.setHealth(p.getMaxHealth());
  if(!p.isAlive())throw new IllegalStateException("endurance participant killed; report test failure");
 }
 void gather(){
  ck(b.isAlive()&&!b.debug()&&b.phase()==1&&b.transitionTicks()==0,"natural boss phase/death invalid "+index);
  int movement=number(b,"movementMode");modes.add(movement);
  Vec3 q=b.position();double step=q.distanceTo(prev);travel+=step;prev=q;
  if(movement==1||movement==2||movement==3)maxWalkStep=Math.max(maxWalkStep,step);
  if(!l.getBlockCollisions(b,b.getBoundingBox().deflate(.04)).iterator().hasNext()){}else collisionTicks++;
  if(b.hasWaterSource())waterTicks++;
  int skill=b.attackIndex(),age=b.attackTick();
  if(index==1&&skill==1&&age>=b.windupTicks()&&age<b.windupTicks()+b.activeTicks()){
   if(waterProbe==null&&b.hasWaterSource()){
    Vec3 pivot=b.attackTarget();Vec3 spawn=pivot.add(3,.45,0);
    if(l.hasChunkAt(BlockPos.containing(spawn))&&l.getBlockState(BlockPos.containing(spawn)).getCollisionShape(l,BlockPos.containing(spawn)).isEmpty()){
      waterProbe=new ItemEntity(l,spawn.x,spawn.y,spawn.z,new ItemStack(Items.COBBLESTONE));waterProbe.setNoGravity(true);waterProbe.setDeltaMovement(Vec3.ZERO);waterProbe.setNeverPickUp();if(l.addFreshEntity(waterProbe)){waterStart=waterProbe.position();waterProbeSamples++;}else waterProbe=null;
    }
   }
   if(waterProbe!=null&&waterProbe.isAlive())maxWaterProbe=Math.max(maxWaterProbe,waterProbe.position().distanceTo(waterStart));
  }else if(waterProbe!=null){waterProbe.discard();waterProbe=null;}
  if(index==2)try{if((Boolean)OlympianMiniBossEntity.class.getMethod("chainAttached").invoke(b))chainTicks++;}catch(Exception e){throw new IllegalStateException("chain telemetry",e);}
  if(skill>=0){seen.add(skill);if(skill!=previousCast||age<previousAge){casts++;if(lastEnd>=0){int gap=ticks-lastEnd;minGap=Math.min(minGap,gap);maxGap=Math.max(maxGap,gap);}castLog.add(ticks+":"+skill);lastEnd=-1;}}
  if(skill<0&&previousCast>=0)lastEnd=ticks;
  previousCast=skill;previousAge=age;
 }
 void naturalEnd(){
  ck(seen.size()==5,"not all five natural skills: "+b.getKind()+" "+seen);
  for(int i=0;i<5;i++)naturalUses[i]=b.skillUses(i);
  ck(Arrays.stream(naturalUses).allMatch(n->n>0),"native skill usage zero "+Arrays.toString(naturalUses));
  ck(travel>10&&playerTravel>100&&modes.size()>1,"insufficient continuous movement");
  ck(attackerHits>0&&damageSum>0,"boss never dealt confirmed damage in endurance");
  ck(maxWalkStep<2.1,"non-special movement teleported "+maxWalkStep);
  if(waterProbe!=null){waterProbe.discard();waterProbe=null;}int changes=0;for(var e:terrain.entrySet())if(l.hasChunkAt(e.getKey())&&!l.getBlockState(e.getKey()).equals(e.getValue()))changes++;
  ck(changes==0,"persistent sampled court block changes "+changes);
  if(index==1){ck(waterTicks>0,"Poseidon never selected a real water source");ck(waterProbeSamples>0&&maxWaterProbe>.05,"Poseidon did not physically move the bounded vortex item probe");}
  System.out.printf(Locale.ROOT,"C9 OLYMPIAN NATURAL PASS %s ticks=%d uses=%s casts=%d damage=%.2f actualHits=%d confirmed=%d movementModes=%s distance=%.2f playerTravel=%.2f maxWalkStep=%.3f minRange=%.2f maxRange=%.2f minGap=%d maxGap=%d combos=%d melee=%d reposition=%d impulses=%d waterTicks=%d blockIntersections=%d terrainChanges=%d waterProbeSamples=%d maxWaterProbeDisplacement=%.3f chainTicks=%d dashUses=%d%n",b.getKind(),ticks,Arrays.toString(naturalUses),casts,damageSum,attackerHits,b.confirmedHits(),modes,travel,playerTravel,maxWalkStep,minRange,maxRange,minGap,maxGap,number(b,"comboCount"),number(b,"meleeUses"),number(b,"tacticalRepositions"),impulses,waterTicks,collisionTicks,changes,waterProbeSamples,maxWaterProbe,chainTicks,number(b,"dashUses"));
  System.out.println("C9 OLYMPIAN CAST SEQUENCE "+b.getKind()+" "+castLog);
  // Isolated explicit wall collision check using a single real production attack.
  stage=3;ticks=0;b.setDebug(true);b.debugPhase(1);b.setPos(home());b.setDeltaMovement(Vec3.ZERO);tp(home().add(0,0,9));
  wall.clear();for(int x=-7;x<=7;x++)for(int y=0;y<=6;y++){BlockPos pos=at.offset(x,y,4);wall.put(pos,l.getBlockState(pos));l.setBlock(pos,Blocks.STONE.defaultBlockState(),3);}
  wallHits=0;ck(b.debugCast(p,index==0?1:0),"controlled wall attack");
 }
 void restoreWall(){for(var e:wall.entrySet())l.setBlock(e.getKey(),e.getValue(),3);wall.clear();}
 int inventory(Item i){int n=0;for(int j=0;j<p.getInventory().getContainerSize();j++){var a=p.getInventory().getItem(j);if(a.is(i))n+=a.getCount();}return n;}
 void collect(Item i){if(inventory(i)>0)return;var drops=l.getEntitiesOfClass(ItemEntity.class,new AABB(death,death).inflate(24),a->a.getItem().is(i));ck(!drops.isEmpty(),"missing physical "+i);var d=drops.getFirst();tp(d.position());d.playerTouch(p);ck(inventory(i)==1,"one collected trophy");}
 void tick(MinecraftServer s){
  ticks++;
  if(stage==1){
   if(b==null){var found=l.getEntitiesOfClass(OlympianMiniBossEntity.class,new AABB(home(),home()).inflate(90),e->e.isAlive()&&!e.debug()&&e.getKind().ordinal()==index);ck(found.size()<=1,"duplicate natural encounter");b=found.stream().findFirst().orElse(null);}
   if(b==null||b.introTicks()>0){ck(ticks<2500,"natural awakening timeout");return;}naturalStart();return;
  }
  if(stage==2){scriptMove();gather();if(ticks>=TRIAL)naturalEnd();return;}
  if(stage==3&&ticks>=OlympianMiniBossEntity.skill(b.getKind(),index==0?1:0).duration()+4){
   ck(wallHits==0,"damage through solid wall "+b.getKind()+" hits="+wallHits);restoreWall();stage=4;ticks=0;verticalHits=0;
   b.debugPhase(1);b.setPos(home());b.setDeltaMovement(Vec3.ZERO);tp(home().add(0,20,3));ck(b.debugCast(p,0),"controlled high target attack");return;
  }
  if(stage==4&&ticks>=70){ck(verticalHits==0,"outside vertical leash hit");stage=5;ticks=0;rangeHits=0;b.debugPhase(1);b.setPos(home());b.setDeltaMovement(Vec3.ZERO);tp(home().add(0,0,b.getKind().leash+7));ck(b.debugCast(p,0),"controlled range attack");return;}
  if(stage==5&&ticks>=70){ck(rangeHits==0,"outside range/leash hit");System.out.println("C9 OLYMPIAN CONTROLLED WALL/VERTICAL/RANGE PASS "+b.getKind()+" hits=0/0/0; fixture wall restored");
   b.setDebug(false);tp(b.position().add(0,0,2.5));p.setHealth(p.getMaxHealth());death=b.position();
   // Controlled final damage only after full natural endurance, to verify normal trophy pipeline.
   ck(b.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!b.isAlive(),"controlled defeat after natural audit");stage=6;ticks=0;return;}
  if(stage==6&&ticks>=16){
   collect(FourfoldRite.TROPHY[index]);ck(BossLedger.get(l).number("won_miniboss_"+index,ID)>0,"victory ledger not settled");
   System.out.println("C9 OLYMPIAN PHYSICAL TROPHY PASS "+sites.get(index).kind());if(++index<3)next();else{unload();stage=99;System.out.println("C9 HIGH REALM COMBAT PASS 3 REAL COURTS, 15/15 NATURAL SKILLS, MOVING TARGET, SAFETY, TROPHIES");s.halt(false);}
  }
 }
}
