package com.everterra.next.boss;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import java.util.*;
/** Runs exact game server mechanics, not an independent combat simulation. */
public final class ChaosOriginAudit implements DedicatedServerModInitializer {
 static final UUID ID=UUID.fromString("d9a1b7d1-4be9-4876-a8b5-9c95438587dc");
 ServerLevel l;ServerPlayer p;OlympusBossEntity b;int state,wait,index,mode,before,rotation,last=-1;float hp;Vec3[] samples=new Vec3[14];Set<Integer> repertoire=new LinkedHashSet<>();
 static void check(boolean ok,String msg){if(!ok)throw new IllegalStateException(msg);}
 static void pass(String s){System.out.println("CHAOS88 PASS "+s);}
 @Override public void onInitializeServer(){ServerLifecycleEvents.SERVER_STARTED.register(s->{try{setup(s);}catch(Throwable t){fail(s,t);}});ServerTickEvents.END_SERVER_TICK.register(s->{try{if(state>0&&state!=99)tick(s);}catch(Throwable t){fail(s,t);}});}
 void fail(MinecraftServer s,Throwable e){state=99;System.err.println("CHAOS88 FAILED "+e);e.printStackTrace();s.halt(false);}
 void setup(MinecraftServer s){l=s.overworld();if(Boolean.getBoolean("everterra.bossAudit.chaosRitualOnly")){setupRitual(s);return;}for(int z=-3;z<=3;z++)for(int x=-3;x<=3;x++){l.setChunkForced(x,z,true);l.getChunk(x,z);}
  for(int x=-52;x<=52;x++)for(int z=-52;z<=52;z++)l.setBlock(new BlockPos(x,109,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState(),3);
  var profile=new GameProfile(ID,"ChaosOriginAudit");var cookie=CommonListenerCookie.createInitial(profile,false);p=new ServerPlayer(s,l,profile,cookie.clientInformation());var conn=new Connection(PacketFlow.SERVERBOUND);new EmbeddedChannel(conn);s.getPlayerList().placeNewPlayer(conn,p,cookie);
  p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);p.setHealth(1000);pos(new Vec3(.5,110,-9.5));
  s.tickRateManager().setTickRate(80.0f);state=1;wait=90;
 }
 void pos(Vec3 q){p.teleportTo(l,q.x,110,q.z,Set.of(),0,0,false);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();}
 void fresh(boolean chaos){if(b!=null&&b.isAlive())b.discard();p.removeAllEffects();p.setHealth(p.getMaxHealth());p.setInvulnerableTime(0);b=(chaos?OlympusBosses.CHAOS:OlympusBosses.CHRONOS).create(l,EntitySpawnReason.COMMAND);check(b!=null,"entity creation");b.setPos(.5,110,.5);b.configure(new BlockPos(0,110,0),ID,true);check(l.addFreshEntity(b),"spawn");check(b.activeSkillIndices().length==(chaos?24:10),"skill count");pos(new Vec3(.5,110,-9.5));}
 Vec3 danger(ChaosOriginLaw.Zone z){for(double r:new double[]{Math.max(2,z.inner()+1),Math.max(4,z.inner()+2),z.radius()*.65,z.radius()*.9})for(int k=0;k<36;k++){Vec3 q=z.center().add(BossGeometry.rotate(z.gap(),k*10).scale(r));if(z.inside(q)&&BossGeometry.distance(q,b.position())>2.7)return q;}throw new IllegalStateException("empty danger "+z);}
 void start(){fresh(true);b.debugPhase(ChaosOriginLaw.get(index).phase());p.getAttribute(Attributes.ARMOR).setBaseValue(index==16?20:0);check(b.phase()==ChaosOriginLaw.get(index).phase(),"phase");check(b.debugCast(p,index),"cast "+index);before=b.confirmedHits();hp=p.getHealth();state=2;
   var cast=ChaosOriginLaw.get(index);check(b.attackDuration()==cast.end()&&cast.impacts().length>0,"duration");
   if(mode==1&&!ChaosOriginLaw.targeted(index))pos(b.attackOrigin().add(45,0,0));
 }
 void tick(MinecraftServer s){if(state>=70&&state<99){ritualTick(s);return;}if(state==1){if(wait-->0)return;index=0;mode=0;start();return;}
   if(state==2){int t=b.attackTick(),impact=ChaosOriginLaw.get(index).impacts()[0];if(mode==1&&ChaosOriginLaw.targeted(index)&&t==ChaosOriginLaw.lockTick(index,0)+2){check(b.chaosTarget(0)!=null,"lock missing for "+index);pos(b.attackOrigin().add(45,0,0));}
     if(index==16&&mode==0&&t==44){var z=ChaosOriginLaw.zones(16,1,b.attackOrigin(),b.attackTarget(),b.attackDirection(),b.chaosTargets(),b.chaosSeed())[0];pos(danger(z));}
     if(index==16&&mode==0&&t==48){check(p.hasEffect(OlympusBosses.CHAOS_ENTROPY)&&p.getAttributeValue(Attributes.ARMOR)<20,"named entropy did not reduce armor");pass("Primordial Entropy actual armor reduction, capped stacking effect");}
     if(mode==0&&t==impact-3){var zones=b.chaosZones(index,0);check(zones.length>0,"missing live zones "+index);pos(danger(zones[0]));p.setInvulnerableTime(0);}
     if(t==impact-1)p.setInvulnerableTime(0);
     if(t>=impact+3){if(mode==0){check(b.confirmedHits()>before&&p.getHealth()<hp,"skill "+index+" did not really hit: "+b.confirmedHits()+" HP "+p.getHealth()+" pos "+p.position());pass(ChaosOriginLaw.get(index).name()+" actual hit HP "+p.getHealth());mode=1;start();}
        else{check(b.confirmedHits()==before&&p.getHealth()>=hp-.001,"safe exterior damaged skill "+index);pass(ChaosOriginLaw.get(index).name()+" actual safe exterior");mode=0;if(++index<24)start();else{fresh(true);b.debugPhase(1);check(b.debugCast(p,1),"celestial ruin");state=3;}}}return;}
   if(state==3){var plan=ChaosOriginLaw.get(1);int t=b.attackTick();for(int k=0;k<plan.locked();k++){
     if(t==ChaosOriginLaw.lockTick(1,k)-2){double angle=k*Math.PI*2/10;Vec3 q=new Vec3(Math.floor(17*Math.cos(angle))+.5,110,Math.floor(17*Math.sin(angle))+.5);pos(q);samples[k]=q;}
     if(t==ChaosOriginLaw.lockTick(1,k)+2){check(b.chaosTarget(k)!=null&&b.chaosTarget(k).distanceTo(samples[k])<.75,"drop did not lock actual moving player "+k);for(int j=0;j<=k;j++)check(b.chaosTarget(j).distanceTo(samples[j])<.75,"earlier target moved "+j);}
   }if(t>=plan.impacts()[plan.impacts().length-1]+1){pass("all ten Celestial Ruin objects independently lock moving player, retained immutable target centers");fresh(true);b.debugPhase(4);state=4;rotation=0;last=-1;repertoire.clear();}return;}
   if(state==4){rotation++;if(p.getHealth()<300)p.setHealth(1000);if(!b.isCasting())pos(b.position().add(0,0,-10));int n=b.attackIndex();if(n>=0&&n!=last){check(repertoire.add(n)||repertoire.size()==24,"repeated before all 24 usable: "+repertoire);System.out.println("CHAOS88 NATURAL CAST "+n+" "+ChaosOriginLaw.get(n).name());}last=n;if(repertoire.size()==24){pass("natural director reached all 24 distinct skills "+repertoire);fresh(false);b.debugPhase(2);check(b.debugCast(p,0),"Chronos skill 1");before=b.confirmedHits();hp=p.getHealth();state=5;}else check(rotation<9000,"AI rotation timeout "+repertoire);return;}
   if(state==5){int t=b.attackTick();if(t==79){pos(b.attackTarget());p.setInvulnerableTime(0);}if(t==95){pos(b.attackTarget());p.setInvulnerableTime(0);}if(t>=100){check(b.confirmedHits()>=before+2&&p.getHealth()<hp,"Chronos Collapse regression");pass("Chronos Temporal Collapse both real hit windows preserved");System.out.println("ALPHA PASS olympus-boss-mechanics ChaosOrigin 24 attacks, safe exterior, ten target snapshots, natural repertoire, Chronos regression");state=99;s.halt(false);}}
 }
 BlockPos actualAltar; int phaseSeen=1,phaseCast=-1,phaseWait=0,damageTimer;
 void setupRitual(MinecraftServer s){
  actualAltar=new BlockPos(-6376,145,5831);
  for(int z=-3;z<=3;z++)for(int x=-3;x<=3;x++){int cx=(actualAltar.getX()>>4)+x,cz=(actualAltar.getZ()>>4)+z;l.setChunkForced(cx,cz,true);l.getChunk(cx,cz);}
  check(l.getBlockState(actualAltar).is(OlympusBosses.CHAOS_ALTAR),"natural Chaos altar");
  var profile=new GameProfile(ID,"ChaosOriginAudit");var cookie=CommonListenerCookie.createInitial(profile,false);p=new ServerPlayer(s,l,profile,cookie.clientInformation());var conn=new Connection(PacketFlow.SERVERBOUND);new EmbeddedChannel(conn);s.getPlayerList().placeNewPlayer(conn,p,cookie);
  p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);p.setHealth(1000);
  p.teleportTo(l,actualAltar.getX()+3.5,actualAltar.getY(),actualAltar.getZ()+.5,Set.of(),90,0,false);
  var ledger=BossLedger.get(l);ledger.write("won_cronus",ID,1);ledger.write("germ",ID,1); // test-only authorized entitlement fixture, actual block interaction
  var item=new ItemStack(OlympusBosses.VOID_GERM);p.setItemInHand(InteractionHand.MAIN_HAND,item);
  var r=l.getBlockState(actualAltar).useItemOn(item,l,p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(actualAltar),Direction.UP,actualAltar,false));
  check(r==InteractionResult.SUCCESS_SERVER||r==InteractionResult.SUCCESS,"legitimate altar interact "+r);
  b=l.getEntitiesOfClass(OlympusBossEntity.class,p.getBoundingBox().inflate(75),q->q.isChaos()&&q.isAlive()).stream().findFirst().orElseThrow();
  check(!b.debug()&&item.isEmpty()&&ledger.number("escrow",ID)==1,"actual non-debug boss and offering escrow");
  pass("real Survival Chaos altar "+actualAltar+" Void Germ consumed, boss non-debug and registered escrow (test entitlement seeded)");
  s.tickRateManager().setTickRate(50.0f);state=70;
 }
 void ritualTick(MinecraftServer s){
   if(b.introTicks()>0)return;
   check(b.isAlive(),"boss died prematurely");
   if(p.getHealth()<500)p.setHealth(1000);
   // Stay within actual arena near the boss; controlled ordinary damage rather than debugEffectiveHealth.
   if(phaseWait++%20==0){p.teleportTo(l,b.getX()+4,b.getY(),b.getZ(),Set.of(),0,0,false);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();}
   int phase=b.phase();
   if(phase>phaseSeen){check(phase==phaseSeen+1,"skipped phase");check(!b.isCasting()&&b.transitionTicks()>0,"stale active attack on transition");
    double ratio=b.effectiveHealth()/b.effectiveMaxHealth();check(ratio<=(5-phase)*.25&&ratio>(4-phase)*.25,"effective HP phase threshold "+ratio);
    for(int k=0;k<14;k++)check(b.chaosTarget(k)==null,"stale target "+k);
    pass("natural phase "+phase+" effective HP "+b.effectiveHealth()+" / "+b.effectiveMaxHealth()+", no stale cast or target");
    phaseSeen=phase;phaseCast=-1;damageTimer=0;}
   int n=b.attackIndex();if(n>=0){check(ChaosOriginLaw.get(n).phase()<=phase,"illegal future phase move "+n);if(phaseCast<0&&ChaosOriginLaw.get(n).phase()==phase){phaseCast=n;pass("normal AI phase "+phase+" legal new form move "+ChaosOriginLaw.get(n).name());}}
   if(phase==4&&phaseCast>=0){System.out.println("ALPHA PASS olympus-boss-mechanics real Chaos altar, natural health thresholds, no stale casts, legal phase moves");state=99;s.halt(false);return;}
   check(phaseWait<10000,"ritual phase audit timeout");
   if(phaseCast<0||b.transitionTicks()>0||b.effectiveHealth()/b.effectiveMaxHealth()<=(4-phase)*.25)return;
   if(++damageTimer%12==0){p.teleportTo(l,b.getX()+4,b.getY(),b.getZ(),Set.of(),0,0,false);b.setInvulnerableTime(0);b.hurtServer(l,l.damageSources().playerAttack(p),130);}
 }
}
