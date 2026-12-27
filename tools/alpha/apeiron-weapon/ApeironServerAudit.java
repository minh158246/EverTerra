package everterra.alpha;

import com.everterra.next.mining.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import java.util.*;

/** Dedicated exact-game integration audit. Visual requests are observed
 * at their actual server send call (no client/packet reception is claimed). */
public final class ApeironServerAudit implements DedicatedServerModInitializer {
 private static ApeironServerAudit RUN;
 private static final UUID ID=UUID.fromString("a9e1f67b-dbd1-485a-b48f-d2fa6c1888f1");
 private record Event(long time,int style,Vec3 center,float radius,int duration){}
 private final List<Event> events=new ArrayList<>();
 private final List<LivingEntity> targets=new ArrayList<>();
 private ServerLevel level;private ServerPlayer p;private LivingEntity mover,ally,outer;private ItemEntity item;
 private Vec3 moverStart,itemStart,allyStart;private ItemStack held;
 private int state,mode,wait,elapsed,usesBefore,damageBefore,locksValidated,interruptImpacts;private double maxMove,maxItemMove,initialItemDistance,minItemDistance; private final boolean horizonOnly=Boolean.getBoolean("everterra.apeiron.horizonOnly");private float minMoverHP,convergenceCenterDamage;
 private long start;
 private static final Vec3 CENTER=new Vec3(.5,110.08,.5),CASTER=new Vec3(.5,110,-19.5);
 private static final float MAX_HP=400;
 static void check(boolean yes,String msg){if(!yes)throw new IllegalStateException(msg);}
 static void pass(String msg){System.out.println("APEIRON SERVER PASS "+msg);}
 @Override public void onInitializeServer(){
  RUN=this;
  ServerLifecycleEvents.SERVER_STARTED.register(s->{try{setup(s);}catch(Throwable t){fail(s,t);}});
  ServerTickEvents.END_SERVER_TICK.register(s->{try{if(state>0&&state!=99)tick(s);}catch(Throwable t){fail(s,t);}});
 }
 private void fail(MinecraftServer s,Throwable t){state=99;System.err.println("APEIRON SERVER FAILED "+t);t.printStackTrace();s.halt(false);}
 public static void observe(ServerLevel l,ServerPlayer caster,int kind,int style,Vec3 at,float radius,int duration){
  ApeironServerAudit a=RUN;if(a==null||a.p!=caster||a.level!=l||kind!=1||style<60||style>96)return;
  check(radius>=.25&&radius<=80&&duration>=1&&duration<=260,"Invalid visual request range "+style);
  if(style>=84&&style<96&&(a.mode==0||a.mode==1||a.mode==5||a.mode==8)){
   boolean actual=a.targets.stream().anyMatch(e->e.isAlive()&&e.position().add(0,.10,0).distanceToSqr(at)<.025);
   check(actual,"Lock didn't sample an actual eligible enemy position: mode="+a.mode+" at="+at);
   a.locksValidated++;
  }
  a.events.add(new Event(l.getGameTime(),style,at,radius,duration));
 }
 private void setup(MinecraftServer s){
  level=s.overworld();
  for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){level.setChunkForced(x,z,true);level.getChunk(x,z);}
  for(int x=-48;x<=48;x++)for(int z=-48;z<=48;z++)level.setBlock(new BlockPos(x,109,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState(),3);
  var profile=new GameProfile(ID,"ApeironAudit");var cookie=CommonListenerCookie.createInitial(profile,false);
  p=new ServerPlayer(s,level,profile,cookie.clientInformation());var connection=new Connection(PacketFlow.SERVERBOUND);new EmbeddedChannel(connection);s.getPlayerList().placeNewPlayer(connection,p,cookie);
  p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);p.setHealth(1000);
  var scoreboard=s.getScoreboard();var team=scoreboard.addPlayerTeam("apeiron_audit_protected");scoreboard.addPlayerToTeam(p.getScoreboardName(),team);
  s.tickRateManager().setTickRate(60f);state=1;wait=12;
 }
 private LivingEntity golem(Vec3 at){
  var e=EntityTypes.IRON_GOLEM.create(level,EntitySpawnReason.TRIGGERED);e.setNoAi(true);e.setPlayerCreated(true);
  e.setPos(at.x,at.y,at.z);e.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MAX_HP);e.setHealth(MAX_HP);level.addFreshEntity(e);return e;
 }
 private void fixtures(MinecraftServer s){
  for(LivingEntity e:targets)if(e.isAlive())e.discard();targets.clear();
  if(ally!=null&&ally.isAlive())ally.discard();if(outer!=null&&outer.isAlive())outer.discard();if(item!=null&&!item.isRemoved())item.discard();
  p.removeAllEffects();p.setHealth(1000);p.teleportTo(level,CASTER.x,CASTER.y,CASTER.z,Set.of(),0,0,false);p.setYRot(0);p.setXRot(0);p.setDeltaMovement(Vec3.ZERO);
  held=new ItemStack(OlympianWeapons.CHAOS_ORB);p.setItemInHand(InteractionHand.MAIN_HAND,held);
  for(double[] off:new double[][]{{0,0},{-4,1},{4,1},{0,6},{-3,-3},{-9,0},{9,0},{0,11},{-7,7},{7,7},{-5,-7},{5,-7}})targets.add(golem(new Vec3(.5+off[0],110,.5+off[1])));
  mover=golem(new Vec3(-6.5,110,-2.5));targets.add(mover);moverStart=mover.position();maxMove=0;minMoverHP=MAX_HP;
  ally=golem(new Vec3(2.5,110,2.5));allyStart=ally.position();s.getScoreboard().addPlayerToTeam(ally.getScoreboardName(),s.getScoreboard().getPlayerTeam("apeiron_audit_protected"));
  outer=golem(new Vec3(43.5,110,.5));
  itemStart=new Vec3(7.5,110.3,.5);item=new ItemEntity(level,itemStart.x,itemStart.y,itemStart.z,new ItemStack(Items.STICK,3));item.setNoGravity(true);item.setPickUpDelay(600);item.setDeltaMovement(Vec3.ZERO);level.addFreshEntity(item);maxItemMove=0;initialItemDistance=0;minItemDistance=Double.POSITIVE_INFINITY;
 }
 private void begin(MinecraftServer s,int m){
  mode=m;fixtures(s);beginPrepared(m);
 }
 private void beginPrepared(int m){
  mode=m;events.clear();locksValidated=0;elapsed=0;
  usesBefore=p.getStats().getValue(net.minecraft.stats.Stats.ITEM_USED.get(held.getItem()));damageBefore=held.getDamageValue();
  start=level.getGameTime();
  check(DivineAscendantSystem.cast(p,m),"Real server cast rejected "+m);
  check(DivineAscendantSystem.active(p,1,m),"Cast missing active state "+m);
  check(!DivineAscendantSystem.cast(p,m),"Active cast spam bypass "+m);
  check(held.getDamageValue()==damageBefore+1,"Survival durability cost missing");
  state=2;
 }
 private void tick(MinecraftServer s){
  if(state==1){if(wait-->0)return;if(horizonOnly){fixtures(s);mode=2;state=10;start=level.getGameTime();return;}begin(s,0);return;}
  if(state==10){if(level.getGameTime()-start<30)return;double drift=item.position().distanceTo(itemStart);check(drift<.15,"Zero-velocity control drifted "+drift);pass("Horizon zero-velocity baseline 30 ticks, drift="+drift+" blocks");beginPrepared(2);return;}
  if(state==2){
   elapsed=(int)(level.getGameTime()-start);
   if(mover.isAlive()&&elapsed%5==0){
    double vx=(elapsed/27)%2==0?.35:-.35;
    mover.move(MoverType.SELF,new Vec3(vx,0,.08));mover.setDeltaMovement(mover.getDeltaMovement().scale(.80));
    maxMove=Math.max(maxMove,mover.position().distanceTo(moverStart));minMoverHP=Math.min(minMoverHP,mover.getHealth());
   }
   if(!mover.isAlive())minMoverHP=0;
   if(!item.isRemoved()){maxItemMove=Math.max(maxItemMove,item.position().distanceTo(itemStart));if(mode==2){Vec3 center=events.stream().filter(e->e.style==62).findFirst().map(e->e.center.add(0,1.3,0)).orElse(CENTER.add(0,1.3,0));if(initialItemDistance==0)initialItemDistance=itemStart.distanceTo(center);minItemDistance=Math.min(minItemDistance,item.position().distanceTo(center));}}
   if(elapsed<DivineAscendantSystem.DURATION[1][mode]+8)return;
   audit();
   if(horizonOnly){System.out.println("ALPHA PASS apeiron-dedicated controlled Horizon attraction");state=99;s.halt(false);return;}
   if(++mode<12){begin(s,mode);return;}
   // Real cancellation before any meteor can hit. Earlier V cooldown expired during the complete sequence.
   mode=0;fixtures(s);events.clear();locksValidated=0;
   check(DivineAscendantSystem.cast(p,0),"Cancellation cast unavailable");start=level.getGameTime();state=3;return;
  }
  if(state==3){
   elapsed=(int)(level.getGameTime()-start);
   if(elapsed==9){p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);interruptImpacts=(int)events.stream().filter(e->e.style>=72&&e.style<84).count();}
   if(elapsed>=65){
    check(!DivineAscendantSystem.active(p,1,0),"Cast remained active after switch");
    check(events.stream().filter(e->e.style>=72&&e.style<84).count()==interruptImpacts,"Late stale impact after item switch");
    check(events.stream().filter(e->e.style==96).count()==1,"Cleanup packet request missing or duplicated");
    pass("weapon swap cancellation, exactly one caster cleanup request, no stale damage events");
    System.out.println("ALPHA PASS apeiron-dedicated all twelve real casts, lock centers/timing, stationary+moving targets, allies/safe exterior, item pull, cooldown, durability, cleanup");
    state=99;s.halt(false);
   }
  }
 }
 private void audit(){
  String name=DivineAscendantSystem.NAMES[1][mode];
  check(!DivineAscendantSystem.active(p,1,mode),"Cast failed to end "+name);
  check(!DivineAscendantSystem.cast(p,mode),"Cooldown bypass "+name);
  int used=p.getStats().getValue(net.minecraft.stats.Stats.ITEM_USED.get(held.getItem()));
  check(used==usesBefore+1,"Duplicate or missing accepted item stat "+name);
  float damageTotal=0;ArrayList<Float> hp=new ArrayList<>();
  for(LivingEntity e:targets){float h=e.isAlive()?e.getHealth():0;hp.add(h);damageTotal+=MAX_HP-h;}
  check(damageTotal>0,"No actual attack damage "+name);
  if(mode==10)convergenceCenterDamage=MAX_HP-hp.getFirst();
  if(mode==11){float ultimate=MAX_HP-hp.getFirst();check(ultimate>convergenceCenterDamage+1,"Ultimate central damage "+ultimate+" not above Convergence "+convergenceCenterDamage);pass("Ultimate central damage comparison "+ultimate+" > "+convergenceCenterDamage+" Convergence");}
  check(ally.getHealth()==MAX_HP&&ally.position().distanceTo(allyStart)<.20,"Protected ally affected "+name);
  check(outer.getHealth()==MAX_HP,"Safe exterior hit "+name);
  check(maxMove>.25||minMoverHP<=0,"Moving witness never moved "+name);
  check(level.getBlockState(new BlockPos(0,109,0)).is(Blocks.POLISHED_DEEPSLATE),"Terrain changed "+name);
  long main=events.stream().filter(e->e.style==60+mode).count(),impact=events.stream().filter(e->e.style==72+mode).count(),lock=events.stream().filter(e->e.style==84+mode).count(),cleanup=events.stream().filter(e->e.style==96).count();
  check(main==1&&impact>0&&cleanup==1,"Invalid stage sequence "+name+" "+main+"/"+impact+"/"+lock+"/"+cleanup);
  if(Set.of(0,1,4,5,8,9,11).contains(mode))check(lock>0,"No server lock requested "+name);
  if(Set.of(0,4,5,8,9,11).contains(mode)){
   var locks=events.stream().filter(e->e.style==84+mode).toList();var impacts=events.stream().filter(e->e.style==72+mode).toList();
   for(Event event:locks)check(impacts.stream().anyMatch(hit->hit.center.distanceToSqr(event.center)<1e-6&&hit.time-event.time==event.duration),"Locked location or exact timeline changed "+name+" "+event);
  }
  if(mode==0)check(locksValidated==10,"Expected ten independently sampled meteor locks but got "+locksValidated);
  if(mode==2){check(!item.isRemoved()&&item.getItem().getCount()==3&&maxItemMove>.20,"Horizon did not move/preserve item "+maxItemMove);check(initialItemDistance-minItemDistance>2.0,"Horizon did not pull item toward center: "+initialItemDistance+" -> "+minItemDistance);pass("Horizon measured radial attraction "+initialItemDistance+" -> "+minItemDistance+" blocks, three items preserved");}
  pass(name+" HP="+hp+" totalDamage="+damageTotal+" movingHp="+minMoverHP+" maxDisplacement="+maxMove+" stage MAIN/IMPACT/LOCK/CLEANUP="+main+"/"+impact+"/"+lock+"/"+cleanup+" actualLocks="+locksValidated+" itemDisplacement="+maxItemMove);
 }
}




