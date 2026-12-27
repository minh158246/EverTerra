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
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.effect.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import java.util.*;
/** Real dedicated isolated Preview84 mechanics and extended pursuit; not a second simulation. */
public final class BossSkillServerAudit implements DedicatedServerModInitializer {
 static final UUID ID=UUID.fromString("7cedff05-5299-4609-ace9-d4f637c256c3");
 int state=0,wait,before; ServerPlayer p; ServerLevel l; OlympusBossEntity b; Vec3 old,point,from; AbstractArrow arrow; float hp;
 int lawIndex,lawBeat,lawMode;boolean lawStackSeen;Vec3 lawExpected,gearFirst,gearSecond,gearThird,gearFourth;
 int rotationTicks,previousCast; int[] rotationCounts=new int[10],lastStart=new int[10]; List<Integer> rotationSequence=new ArrayList<>();
 static void check(boolean ok,String m){if(!ok)throw new IllegalStateException(m);}
 static void pass(String m){System.out.println("BOSS84 PASS "+m);}
 @Override public void onInitializeServer(){
    ServerLifecycleEvents.SERVER_STARTED.register(s->{try{setup(s);}catch(Throwable t){failure(s,t);}});
    ServerTickEvents.END_SERVER_TICK.register(s->{try{if(state>0&&state!=99)tick(s);}catch(Throwable t){failure(s,t);}});
 }
 void failure(MinecraftServer s,Throwable t){state=99;System.err.println("BOSS84 FAILED "+t);t.printStackTrace();s.halt(false);}
 void pos(double x,double z){pos(new Vec3(x,110,z));}
 void pos(Vec3 q){p.teleportTo(l,q.x,110,q.z,Set.of(),0,0,false);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();}
 void fresh(boolean chaos){if(b!=null&&b.isAlive())b.discard();p.removeAllEffects();p.setHealth(100);p.setDeltaMovement(Vec3.ZERO);
   b=(chaos?OlympusBosses.CHAOS:OlympusBosses.CRONUS).create(l,EntitySpawnReason.COMMAND);
   check(b!=null,"boss construction");b.setPos(.5,110,.5);b.configure(new BlockPos(0,110,0),ID,true);check(l.addFreshEntity(b),"boss spawn");
   check(b.activeSkillIndices().length==(chaos?9:10),"expected 9 Chaos / 10 Chronos skills");
 }
 void cast(int i){p.setInvulnerableTime(0);check(b.debugCast(p,i),"debug cast "+i);before=b.confirmedHits();}
 void stage(int n,int t){state=n;wait=t;}
 void corridor(){
   for(int x=-1;x<=13;x++)for(int z=-1;z<=0;z++){l.setChunkForced(x,z,true);l.getChunk(x,z);}
   for(int x=-10;x<=214;x++)for(int z=-8;z<=8;z++)l.setBlock(new BlockPos(x,109,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState(),3);
 }
 void wall(int x,boolean present){
   for(int z=-6;z<=6;z++)for(int y=110;y<=118;y++)l.setBlock(new BlockPos(x,y,z),(present?Blocks.OBSIDIAN:Blocks.AIR).defaultBlockState(),3);
 }
 boolean rangedHit(float amount){
   var a=EntityTypes.ARROW.create(l,EntitySpawnReason.COMMAND);check(a!=null,"remote arrow source");a.setOwner(p);a.setPos(b.getX()+3,b.getY()+1,b.getZ());b.setInvulnerableTime(0);
   return b.hurtServer(l,l.damageSources().arrow(a,p),amount);
 }
 void expectAcquire(int range){
   check(b.acquiredTarget()!=null&&b.acquiredTarget().equals(ID),"target not acquired at "+range+" position="+b.position()+" player="+p.position());
 }
 void beginPursuit(boolean chaos,double x,double z){
   fresh(chaos);pos(x,z);b.debugPhase(1);from=b.position();
 }
 void remoteUnloadedFixture(){
   if(b!=null&&b.isAlive())b.discard();p.removeAllEffects();p.setHealth(100);
   // Away from the vanilla spawn's preloaded chunks and the earlier forced test corridor.
   l.setChunkForced(64,64,true);l.getChunk(64,64);
   b=OlympusBosses.CHAOS.create(l,EntitySpawnReason.COMMAND);check(b!=null,"isolated distant boss");
   b.setPos(1024.5,110,1024.5);b.configure(new BlockPos(1024,110,1024),ID,true);check(l.addFreshEntity(b),"isolated distant spawn");
   pos(1156.5,1156.5);b.debugPhase(1);from=b.position();
 }
 void startRotation(boolean chaos){
   fresh(chaos);pos(.5,-8.5);p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);p.setHealth(1000);
   b.debugPhase(3);rotationTicks=0;previousCast=-1;Arrays.fill(rotationCounts,0);Arrays.fill(lastStart,-10000);rotationSequence.clear();
 }
 boolean rotation(){
   rotationTicks++;p.setDeltaMovement(Vec3.ZERO);
   if(p.getHealth()<200)p.setHealth(p.getMaxHealth());
   int i=b.attackIndex();
   if(i>=0&&i!=previousCast){
      var plan=(b.isChaos()?BossSkill.CHAOS:BossSkill.CRONUS)[i];
      check(rotationSequence.isEmpty()||rotationSequence.getLast()!=i,"AI repeated identical consecutive cast "+i);
      if(rotationCounts[i]>0)check(rotationTicks-lastStart[i]>=plan.duration()+plan.cooldown()-2,"Cooldown skipped for "+i);
      lastStart[i]=rotationTicks;rotationCounts[i]++;rotationSequence.add(i);
      // Real player input during the conditional counter window, never forces a cast.
      if(!b.isChaos()&&i==5){b.setInvulnerableTime(0);b.hurtServer(l,l.damageSources().playerAttack(p),6);}
   }
   previousCast=i;
   if(Arrays.stream(rotationCounts,0,b.isChaos()?9:10).allMatch(n->n>0)&&rotationSequence.size()>=(b.isChaos()?10:11)){
      pass((b.isChaos()?"Chaos":"Cronus")+" natural varied repertoire "+rotationSequence+" histogram="+Arrays.toString(rotationCounts)+" ticks="+rotationTicks);return true;
   }
   check(rotationTicks<1900,"auto rotation timeout "+(b.isChaos()?"Chaos":"Cronus")+" casts="+rotationSequence+" range="+BossGeometry.distance(b.position(),p.position()));
   return false;
 }

 void setup(MinecraftServer s){
   l=s.overworld();
   for(int z=-2;z<=2;z++)for(int x=-2;x<=2;x++){l.setChunkForced(x,z,true);l.getChunk(x,z);}
   for(int z=-30;z<=30;z++)for(int x=-30;x<=30;x++)l.setBlock(new BlockPos(x,109,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState(),3);
   var profile=new GameProfile(ID,"SkillAudit");var cookie=CommonListenerCookie.createInitial(profile,false);p=new ServerPlayer(s,l,profile,cookie.clientInformation());
   var conn=new Connection(PacketFlow.SERVERBOUND);new EmbeddedChannel(conn);s.getPlayerList().placeNewPlayer(conn,p,cookie);
   p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);fresh(false);
   if(Boolean.getBoolean("everterra.bossAudit.chronosLawOnly")){lawIndex=1;lawMode=0;stage(101,80);return;}
   if(Boolean.getBoolean("everterra.bossAudit.chronosTailOnly")){pos(.5,-8.5);cast(TemporalCollapse.INDEX);point=b.attackTarget();stage(70,25);}else{pos(.37,-7.27);old=p.position();stage(1,75);}
 }
 void lawStart(){
   fresh(false);pos(.5,-8.5);b.debugPhase(3);cast(lawIndex);lawBeat=0;lawStackSeen=false;state=100;
   check(BossSkill.CRONUS[lawIndex].duration()==ChronosLaw.end(lawIndex),"cast duration contract "+lawIndex);
   // Check every scheduled shape has an actual safe point (including ultimate outside r36).
   for(int k=0;k<ChronosLaw.impacts(lawIndex).length;k++){
     var zones=ChronosLaw.zones(lawIndex,k,b.attackOrigin(),b.attackTarget(),b.attackDirection());
     for(var z:zones)check(z.inside(z.center().add(z.gap().scale(-Math.max(z.inner()+.5,2)))),"nonempty real damage area "+lawIndex);
     Vec3 safe=b.attackOrigin().add(43,0,0);check(Arrays.stream(zones).noneMatch(z->z.inside(safe)),"outside safe point "+lawIndex);
   }
   var z=ChronosLaw.zones(lawIndex,lawBeat,b.attackOrigin(),b.attackTarget(),b.attackDirection())[0];
   lawExpected=z.center().add(z.gap().scale(-Math.max(z.inner()+1,2)));if(lawMode==1)lawExpected=b.attackOrigin().add(43,0,0);
   if(lawIndex!=1||lawMode==0)pos(lawExpected);
 }
 void lawTick(MinecraftServer s){
   int age=b.attackTick(),impact=ChronosLaw.impacts(lawIndex)[lawBeat];
   if(lawIndex==1&&lawMode==0){
      if(age==9){gearFirst=b.gearTarget(0);check(gearFirst!=null&&BossGeometry.distance(gearFirst,p.position())<.75,"first gear must lock current player");}
      if(age==18)pos(gearFirst.add(8,0,0));
      if(age==25){gearSecond=b.gearTarget(1);check(gearSecond!=null&&gearSecond.distanceTo(p.position())<.75&&gearSecond.distanceTo(gearFirst)>7&&b.gearTarget(0).equals(gearFirst),"second gear must independently target moved player");pos(gearFirst);}
      if(age==35)p.setInvulnerableTime(0);
      if(age==38){check(b.confirmedHits()==before+1,"first gear damage missing");pos(gearFirst.add(0,0,8));}
      if(age==41){gearThird=b.gearTarget(2);check(gearThird!=null&&gearThird.distanceTo(p.position())<.75&&!gearThird.equals(gearFirst)&&!gearThird.equals(gearSecond),"third gear independently sampled player");pos(gearSecond);}
      if(age==51)p.setInvulnerableTime(0);
      if(age==54){check(b.confirmedHits()==before+2,"second targeted gear damage missing");pos(gearFirst.add(-8,0,0));}
      if(age==57){gearFourth=b.gearTarget(3);check(gearFourth!=null&&gearFourth.distanceTo(p.position())<.75&&!gearFourth.equals(gearThird),"fourth gear independently sampled player");pos(gearThird);}
      if(age==67)p.setInvulnerableTime(0);
      if(age==70){check(b.confirmedHits()==before+3,"third targeted gear damage missing");pos(gearFourth);}
      if(age==83)p.setInvulnerableTime(0);
      if(age==86){check(b.confirmedHits()==before+4,"fourth targeted gear damage missing");pass("Clockwork Judgment all four sampled moving player independently, frozen target centers and four real impacts");lawMode=1;lawStart();}
      return;
   }
   if(lawIndex==1&&lawMode==1&&age==9){check(b.gearTarget(0)!=null&&BossGeometry.distance(b.gearTarget(0),p.position())<.75,"dodge fixture locked initially");pos(lawExpected);}

   if(lawIndex==7&&p.hasEffect(OlympusBosses.AGE_ERASURE))lawStackSeen=true;
   if(lawIndex==6&&age>=40&&age<impact&&lawMode==0)check(p.hasEffect(MobEffects.SLOWNESS),"Absolute Time Zero stasis absent");
   if(age==impact-1)p.setInvulnerableTime(0);
   if(lawMode==0&&lawIndex==3&&age==40){pos(lawExpected.add(4,0,0));}
   if(age==impact-3&&lawMode==0&&lawIndex!=3&&lawIndex!=6)pos(lawExpected);
   if(age>=impact+2){
     if(lawMode==0){check(b.confirmedHits()>before&&p.getHealth()<100,"real hit absent skill="+lawIndex+" age="+age+" hp="+p.getHealth()+" hits="+b.confirmedHits()+" before="+before+" inv="+p.getInvulnerableTime()+" p="+p.position()+" expected="+lawExpected);if(lawIndex==3)check(p.position().distanceTo(lawExpected)<2.5,"real position rewind missing: "+p.position()+" expected="+lawExpected);if(lawIndex==7)check(lawStackSeen&&!p.hasEffect(OlympusBosses.AGE_ERASURE),"Age Erasure stacks not cleared");pass(BossSkill.CRONUS[lawIndex].name()+" actual hit, HP="+p.getHealth());lawMode=1;lawStart();return;}
     check(b.confirmedHits()==before&&p.getHealth()==100,"outside safe space damaged skill="+lawIndex+" HP="+p.getHealth());pass(BossSkill.CRONUS[lawIndex].name()+" real safe exterior");lawMode=0;lawIndex++;
     if(lawIndex<=9){lawStart();return;}
     fresh(false);pos(.5,-8.5);cast(TemporalCollapse.INDEX);point=b.attackTarget();stage(70,25);return;
   }
 }
 void tick(MinecraftServer s) throws Exception{
   if(state==100){lawTick(s);return;}
   if(wait-->0)return;
   switch(state){
     case 101->{lawStart();}
     case 1->{pos(7.55,-7.14);stage(2,3);}
     case 2->{from=b.position();cast(9);check(b.attackTarget().distanceTo(old)<.0001,"precise 10t historical target="+b.attackTarget()+" expected="+old);pos(old);stage(3,24);}
     case 3->{check(b.confirmedHits()>before&&p.getHealth()<100,"past-position AoE missed health="+p.getHealth()+" hits="+b.confirmedHits()+" before="+before+" p="+p.position()+" t="+b.attackTarget()+" age="+b.attackTick()+" inv="+p.getInvulnerableTime());check(b.effectCount()==1&&b.position().distanceTo(from)>2,"Time Skip did not perform actual safe relocation");pass("Time Skip locked past position, actual relocation and real circular damage");fresh(false);pos(.5,-9.5);cast(1);stage(4,28);}
     case 4->{check(b.confirmedHits()>before,"first Pendulum hit");pos(.5,9.5);stage(5,24);}
     case 5->{check(b.confirmedHits()>=before+2,"reflected second swing did not hit");pass("Clock of Repetition two actual reflected swings, HP="+p.getHealth());fresh(false);pos(.5,-8.5);cast(2);pos(5.5,-8.5);stage(6,25);}
     case 6->{check(p.hasEffect(MobEffects.SLOWNESS)&&p.hasEffect(MobEffects.MINING_FATIGUE),"Hourglass field status absent");pass("Hourglass Stasis bounded rhythm field");fresh(false);pos(.5,-9.5);cast(3);stage(7,18);}
     case 7->{arrow=EntityTypes.ARROW.create(l,EntitySpawnReason.COMMAND);check(arrow!=null,"arrow construction");arrow.setOwner(p);arrow.setPos(.5,112,-8.5);arrow.setDeltaMovement(0,0,.8);l.addFreshEntity(arrow);stage(8,4);}
     case 8->{check(b.effectCount()==1&&arrow.getDeltaMovement().z<0&&arrow.getOwner()==p,"real original arrow not redirected "+b.effectCount()+" v="+arrow.getDeltaMovement());pass("Reversal of the Arrow of Time actual original arrow redirected without spawning or ownership change");fresh(false);pos(.5,-8.5);cast(4);stage(9,15);}
     case 9->{point=b.attackTarget();hp=p.getHealth();pos(6.5,-8.5);stage(10,12);}
     case 10->{check(b.anchorTriggered()&&p.position().distanceTo(point)<.2&&p.getHealth()==hp,"Past Anchor position rewind or HP preservation failed");pass("Past Anchor movement trigger, position-only rollback");fresh(false);pos(.5,-8.5);p.setHealth(60);cast(4);stage(11,16);}
     case 11->{point=b.attackTarget();pos(3.5,-8.5);p.setHealth(65);stage(12,12);}
     case 12->{check(b.anchorTriggered()&&p.position().distanceTo(point)<.2&&p.getHealth()>=65,"Past Anchor heal trigger/HP preservation failed");pass("Past Anchor actual healing trigger, restored position only");fresh(false);pos(.5,-6.5);cast(5);check(b.hurtServer(l,l.damageSources().playerAttack(p),25)&&b.counterTriggered(),"Riposte did not arm from real hit");stage(13,27);}
     case 13->{check(b.confirmedHits()>before,"Riposte actual counter missed");pass("Temporal Counter actual incoming damage -> delayed output counter");fresh(false);pos(.5,-6.5);cast(5);check(b.hurtServer(l,l.damageSources().playerAttack(p),25)&&b.counterTriggered(),"Riposte arm second");pos(.5,6.5);stage(14,32);}
     case 14->{check(b.confirmedHits()==before&&p.getHealth()==100,"Riposte rear dodge failed");pass("Temporal Counter rear dodge");fresh(false);pos(.5,-8.5);cast(6);pos(b.attackOrigin().add(BossGeometry.rotate(b.attackDirection(),135).scale(14)));stage(15,64);}
     case 15->{check(b.confirmedHits()>=before+2&&p.hasEffect(MobEffects.SLOWNESS),"Zero Hour rhythm penalty absent");pass("Zero Hour multiple beats, bounded penalty");fresh(true);pos(.5,-9.5);cast(0);pos(b.attackOrigin().add(b.attackDirection().scale(9)));stage(16,29);}
     case 16->{check(b.confirmedHits()>before,"Indeterminate Rift real selected line missed");pass("Indeterminate Rift seeded selected line damage");fresh(true);pos(.5,-8.5);p.addEffect(new MobEffectInstance(MobEffects.STRENGTH,180,1));p.addEffect(new MobEffectInstance(MobEffects.SPEED,-1,0));cast(1);stage(17,21);}
     case 17->{check(!p.hasEffect(MobEffects.STRENGTH)&&p.hasEffect(MobEffects.SPEED)&&b.effectCount()==1,"Law Devour finite/persistent effect logic");pass("Law Devour removed finite Strength, permanent Speed untouched");fresh(true);pos(.5,-10.5);cast(2);from=b.position();point=b.swapDestination();stage(18,28);}
     case 18->{check(b.effectCount()==1&&b.position().distanceTo(point)<1.5&&b.position().distanceTo(from)>4&&b.confirmedHits()>before,"State Swap actual safe relocation/semicircle attack failed "+b.position()+" expected "+point+" hits="+b.confirmedHits());pass("State Swap actual boss relocation and post-swap semicircle damage");fresh(true);pos(.5,-8.5);cast(3);pos(b.attackTarget().subtract(b.attackDirection().scale(10)));stage(19,42);}
     case 19->{check(b.confirmedHits()>before,"Dissonant pulse actual hit");pass("Dissonant Pulse rotating-gap actual shockwave hit");fresh(true);pos(.5,-8.5);cast(4);stage(20,16);}
     case 20->{check(b.confirmedHits()>before,"first fissure contact missed");hp=p.getHealth();pos(b.attackTarget().add(b.attackDirection().scale(5)));stage(21,26);}
     case 21->{check(p.getHealth()>=hp,"Acausal delayed burst hit escaped target");pass("Acausal Fissure first contact + reachable 5-block forward wedge dodge inside outer disk");fresh(true);pos(.5,-8.5);cast(5);stage(22,28);}
     case 22->{check(p.hasEffect(MobEffects.WEAKNESS)&&p.hasEffect(MobEffects.SLOWNESS)&&b.confirmedHits()>before,"Limit corrosion debuffs absent");pass("Limit Corrosion actual bounded weakening");fresh(true);pos(.5,-8.5);cast(6);pos(b.attackTarget().add(b.attackDirection().scale(8)));stage(23,77);}
     case 23->{check(b.confirmedHits()==before&&p.getHealth()==100,"Void collapse safe sector hit");pass("Void Collapse stable safe sector through gravity and final collapse");fresh(true);pos(.5,-8.5);cast(6);pos(b.attackTarget().add(BossGeometry.perp(b.attackDirection()).scale(8)));stage(24,77);}
     case 24->{check(b.confirmedHits()>before,"Void Collapse actual damage missing");pass("Void Collapse actual danger sector hit");fresh(false);pos(.5,-8.5);cast(7);stage(50,b.windupTicks()+32);}
     case 50->{check(b.confirmedHits()>before,"March inner semicircle failed");pass("Chronal Acceleration actual curved inner crescent punishes stationary target");fresh(false);pos(.5,-8.5);cast(7);pos(b.attackOrigin().add(BossGeometry.rotate(b.attackDirection(),180).scale(5)));stage(51,b.windupTicks()+32);}
     case 51->{check(b.confirmedHits()==before&&p.getHealth()==100,"March rear gap hit");pass("March actual rear escape at inner radius across crescents");fresh(false);pos(.5,-8.5);cast(7);pos(b.attackOrigin().add(BossGeometry.rotate(b.attackDirection(),-110).scale(30)));stage(68,b.windupTicks()+32);}
     case 68->{check(b.confirmedHits()>before,"March outer crescent failed at radius 30");pass("March expanding outer curved crescent hit at radius 30");fresh(false);pos(.5,-8.5);cast(8);pos(b.attackOrigin().add(BossGeometry.rotate(b.attackDirection(),22.5).scale(12)));stage(52,b.windupTicks()+11);}
     case 52->{check(b.confirmedHits()>before,"Eternal Time Loop alternating radial wedge failed");hp=p.getHealth();pos(b.attackOrigin().add(BossGeometry.rotate(b.attackDirection(),15).scale(12)));stage(53,18);}
     case 53->{check(p.getHealth()>=hp,"Eternal Time Loop safe alternating wedge hit");pass("Eternal Time Loop actual alternating radial petals and escape");fresh(true);pos(.5,-8.5);cast(7);pos(b.attackTarget().add(BossGeometry.rotate(b.attackDirection(),-120).scale(8)));stage(54,b.windupTicks()+9);}
     case 54->{check(b.confirmedHits()>before,"Hollow Constellation first disk failed");hp=p.getHealth();pos(b.attackTarget().add(BossGeometry.perp(b.attackDirection()).scale(22)));stage(55,25);}
     case 55->{check(p.getHealth()>=hp,"Hollow constellation disk escape hit");pass("Hollow Constellation actual circular void wells and escape");fresh(true);pos(.5,-8.5);cast(8);pos(b.attackTarget().add(b.attackDirection().scale(8)));stage(56,b.windupTicks()+11);}
     case 56->{check(b.confirmedHits()>before,"World Inversion first semicircle failed");hp=p.getHealth();pos(b.attackTarget().add(b.attackDirection().scale(16)));stage(57,22);}
     case 57->{check(p.getHealth()>=hp,"World Inversion dodge hit");pass("World Inversion actual opposed semicircles and safe side");fresh(true);pos(.5,-8.5);cast(8);stage(58,b.windupTicks()+31);}
     case 58->{check(b.confirmedHits()>=before+2,"World Inversion stationary center not punished twice");pass("World Inversion stationary center dangerous on both semicircle pulses");fresh(false);pos(.5,-8.5);cast(6);pos(b.attackOrigin().add(BossGeometry.rotate(b.attackDirection(),45).scale(30)));stage(59,b.windupTicks()+10);}
     case 59->{check(b.confirmedHits()>before,"wide Epoch did not hit at 30");pass("Zero Hour hits in actual 30-block radial danger region");fresh(false);pos(.5,-8.5);cast(6);pos(b.attackOrigin().add(b.attackDirection().scale(15)));stage(65,b.windupTicks()+9);}
     case 65->{check(b.confirmedHits()==before&&p.getHealth()==100,"Epoch first escape wedge hit");pos(b.attackOrigin().add(BossGeometry.rotate(b.attackDirection(),35).scale(15)));stage(66,20);}
     case 66->{check(b.confirmedHits()==before&&p.getHealth()==100,"Epoch second escape wedge hit");pos(b.attackOrigin().add(BossGeometry.rotate(b.attackDirection(),70).scale(15)));stage(67,20);}
     case 67->{check(b.confirmedHits()==before&&p.getHealth()==100,"Epoch third escape wedge hit");pass("Zero Hour rotating dual clock wedges permit real dodges on all 3 pulses");fresh(true);pos(.5,-8.5);cast(6);pos(b.attackTarget().add(BossGeometry.perp(b.attackDirection()).scale(30)));stage(60,b.windupTicks()+44);}
     case 60->{check(b.confirmedHits()>before,"wide Void Collapse failed at 30");pass("Void Collapse actual damage at 30-block danger area");b.discard();corridor();beginPursuit(false,100.5,.5);stage(25,22);}
     case 25->{expectAcquire(100);check(b.position().distanceTo(from)>8,"Cronus failed to pursue at 100: "+b.position());check(b.detectionRange()==160,"Cronus range");pass("Cronus acquired 100-block real target, moved="+b.position().distanceTo(from));stage(26,245);}
     case 26->{double remaining=BossGeometry.distance(b.position(),p.position());check(remaining<=28&&(b.isCasting()||b.confirmedHits()>0),"Cronus failed to close to real skill range: "+remaining+" pos="+b.position()+" p="+p.position()+" casting="+b.isCasting());pass("Cronus closed original 100-block gap to "+remaining+" and entered real combat");beginPursuit(false,150.5,.5);stage(27,22);}
     case 27->{expectAcquire(150);check(b.position().distanceTo(from)>8,"Cronus failed at 150");hp=b.effectiveHealth();check(rangedHit(40)&&b.effectiveHealth()<hp&&hp-b.effectiveHealth()<16,"in-range distant projectile guard");pass("Cronus 150-block acquisition + reduced genuine projectile-source damage");beginPursuit(false,170.5,.5);stage(28,10);}
     case 28->{check(b.acquiredTarget()==null&&!rangedHit(250)&&b.effectiveHealth()==b.effectiveMaxHealth(),"Cronus accepted damage outside 160-block leash");pass("Cronus 170-block projectile rejected outside actual leash");beginPursuit(true,180.5,.5);stage(29,22);}
     case 29->{expectAcquire(180);check(b.position().distanceTo(from)>9,"Chaos failed to pursue at 180: "+b.position());check(b.detectionRange()==192,"Chaos range");pass("Chaos acquired 180-block real target, moved="+b.position().distanceTo(from));beginPursuit(true,200.5,.5);stage(30,10);}
     case 30->{check(b.acquiredTarget()==null&&!rangedHit(250)&&b.effectiveHealth()==b.effectiveMaxHealth(),"Chaos accepted damage outside 192-block leash");pass("Chaos 200-block projectile rejected outside actual leash");remoteUnloadedFixture();stage(31,8);}
     case 31->{expectAcquire(187);BlockPos mid=null;for(int i=35;i<=95;i+=4){var q=new BlockPos(1024+i,110,1024+i);if(!l.hasChunkAt(q)){mid=q;break;}}check(mid!=null,"isolated fixture expected at least one unloaded intervening chunk");hp=b.effectiveHealth();check(!rangedHit(200)&&b.effectiveHealth()==hp&&!l.hasChunkAt(mid),"unloaded ray path caused accepted damage or chunk load");pass("Chaos 187-block target detected across unloaded terrain without forcing chunks or taking free projectile damage");b.discard();l.setChunkForced(64,64,false);wall(30,true);beginPursuit(false,100.5,.5);stage(32,5);}
     case 32->{expectAcquire(100);hp=b.effectiveHealth();check(!rangedHit(250)&&!rangedHit(250)&&b.effectiveHealth()==hp,"remote projectiles through obstructed LOS accepted");pass("Cronus distant obstructed projectile attempt rejected twice while target retained");wall(30,false);wall(9,true);fresh(false);pos(18.5,.5);cast(9);stage(33,b.windupTicks()+11);}
     case 33->{check(b.confirmedHits()==before&&p.getHealth()==100,"Time Skip materialized damage through wall");pass("Cronus target-centered skill never materializes through wall");fresh(true);pos(18.5,.5);p.addEffect(new MobEffectInstance(MobEffects.STRENGTH,180,1));cast(1);stage(34,b.windupTicks()+23);}
     case 34->{check(p.hasEffect(MobEffects.STRENGTH)&&p.getHealth()==100&&b.effectCount()==0,"Chaos through-wall buff theft/damage");pass("Chaos targeted spell does not steal buffs or hit through wall");wall(9,false);beginPursuit(false,8.5,.5);stage(35,1);}
     case 35->{hp=b.effectiveHealth();b.setInvulnerableTime(0);check(b.hurtServer(l,l.damageSources().playerAttack(p),25)&&b.effectiveHealth()<hp,"ordinary attack unexpectedly protected");pass("Ordinary combat still takes real player damage");fresh(false);pos(8.5,.5);b.debugPhase(1);stage(61,1);}
     case 61->{check(b.effectiveMaxHealth()==1650&&b.effectiveHealth()==1650&&b.getMaxHealth()==1024&&b.reserveHealth()==626,"Cronus effective pool mismatch");
       check(b.getAttributeValue(Attributes.ARMOR)==26&&b.getAttributeValue(Attributes.ARMOR_TOUGHNESS)==14,"Cronus armor/toughness mismatch");
       b.setInvulnerableTime(0);check(b.hurtServer(l,l.damageSources().playerAttack(p),190)&&b.effectiveHealth()<1650&&b.getHealth()==1024&&b.reserveHealth()<626,"Cronus reserve not absorbing actual mitigated damage");
       b.setInvulnerableTime(0);check(b.hurtServer(l,l.damageSources().playerAttack(p),1300)&&b.isAlive()&&b.reserveHealth()==0&&b.effectiveHealth()<1024&&b.effectiveHealth()>0,"Cronus reserve crossover failed: "+b.effectiveHealth());pass("Cronus 1650 effective health, 26 armor/14 toughness; real vanilla damage spans reserve and body");
       b.setInvulnerableTime(0);check(b.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!b.isAlive(),"Cronus body lethal after reserve");fresh(true);pos(8.5,.5);b.debugPhase(1);stage(62,1);}
     case 62->{check(b.effectiveMaxHealth()==2500&&b.effectiveHealth()==2500&&b.getMaxHealth()==1024&&b.reserveHealth()==1476,"Chaos effective pool mismatch");
       check(b.getAttributeValue(Attributes.ARMOR)==30&&b.getAttributeValue(Attributes.ARMOR_TOUGHNESS)==18,"Chaos armor/toughness mismatch");
       b.setInvulnerableTime(0);check(b.hurtServer(l,l.damageSources().playerAttack(p),200)&&b.effectiveHealth()<2500&&b.getHealth()==1024&&b.reserveHealth()<1476,"Chaos reserve not absorbing post-armor damage");
       b.setInvulnerableTime(0);check(b.hurtServer(l,l.damageSources().playerAttack(p),3000)&&b.isAlive()&&b.reserveHealth()==0&&b.effectiveHealth()<1024&&b.effectiveHealth()>0,"Chaos reserve crossover failed: "+b.effectiveHealth());pass("Chaos 2500 effective health, 30 armor/18 toughness; actual damage spans reserve/body");
       b.setInvulnerableTime(0);check(b.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!b.isAlive(),"Chaos body lethal after reserve");fresh(false);pos(.5,-8.5);cast(TemporalCollapse.INDEX);point=b.attackTarget();stage(70,25);}
     case 70->{check(p.hasEffect(MobEffects.SLOWNESS),"Temporal Collapse early slow absent");pos(point.add(15.5,0,0));stage(71,90);}
     case 71->{check(b.confirmedHits()==before&&p.getHealth()==100,"Temporal Collapse escape outside 14 radius was hit");pass("Temporal Collapse warning/slow and actual outer-radius escape");fresh(false);pos(.5,-8.5);cast(TemporalCollapse.INDEX);point=b.attackTarget();stage(72,82);}
     case 72->{check(b.confirmedHits()==before+1&&p.getHealth()<100,"Temporal Collapse main hit missing");hp=p.getHealth();System.out.println("TEMPORAL FIRST: hp="+hp+" confirmed="+b.confirmedHits()+" age="+b.attackTick());p.setInvulnerableTime(0);pos(point);stage(73,17);}
     case 73->{System.out.println("TEMPORAL SECOND: hp="+p.getHealth()+" prior="+hp+" confirmed="+b.confirmedHits()+" before="+before+" age="+b.attackTick()+" player="+p.position()+" target="+b.attackTarget());check(b.confirmedHits()==before+2&&p.getHealth()<hp,"Temporal Collapse second implosion missing: actual mitigated damage "+(hp-p.getHealth())+" hits "+(b.confirmedHits()-before));hp=p.getHealth();stage(74,42);}
     case 74->{check(b.confirmedHits()==before+2&&p.getHealth()>=hp,"Temporal Collapse lingering field dealt additional damage");pass("Temporal Collapse two real hits 18+8, no lingering damage");if(Boolean.getBoolean("everterra.bossAudit.chronosLawOnly")){startRotation(false);stage(63,0);return;}fresh(false);pos(.5,-8.5);cast(2);pos(5.5,-8.5);stage(75,17);}
     case 75->{arrow=EntityTypes.ARROW.create(l,EntitySpawnReason.COMMAND);check(arrow!=null,"stasis arrow");arrow.setOwner(p);arrow.setPos(5.5,113,-4.5);arrow.setDeltaMovement(.6,0,0);l.addFreshEntity(arrow);stage(76,6);}
     case 76->{check(arrow.getDeltaMovement().horizontalDistanceSqr()<.03&&b.effectCount()>0,"Hourglass did not actually pause arrow "+arrow.getDeltaMovement());stage(77,17);}
     case 77->{check(arrow.isAlive()&&arrow.getDeltaMovement().horizontalDistanceSqr()>.08,"Hourglass did not restore original arrow velocity "+arrow.getDeltaMovement());pass("Hourglass Stasis pauses and restores original arrow without entity duplication");startRotation(false);stage(63,0);}
     case 63->{if(rotation()){startRotation(true);stage(64,0);}}
     case 64->{if(rotation()){b.discard();state=99;System.out.println(Boolean.getBoolean("everterra.bossAudit.chronosLawOnly")?"ALPHA PASS olympus-boss-mechanics exact ten Chronos skills, actual impact and safe exterior, rewind/stacks, natural rotation of 19 skills":"ALPHA PASS olympus-boss-mechanics Preview86 actual 19 skills (10 Chronos/9 Chaos), time mechanics, safe arcs, range/anti-cheese, vitality and natural rotations");s.halt(false);}}
   }
 }
}