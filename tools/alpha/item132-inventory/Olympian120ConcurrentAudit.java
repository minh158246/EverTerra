package com.everterra.next.boss;
import com.everterra.next.worldgen.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import java.util.*;
import java.lang.management.ManagementFactory;

/** Optional independent, same-server natural three-court stress. No rendering claim:
 * concurrent server damage, impact state isolation, time cost, and forced-chunk stability. */
public final class Olympian120ConcurrentAudit implements DedicatedServerModInitializer{
 ServerLevel l;List<OlympianMiniBossSites.Site> sites;final List<ServerPlayer> players=new ArrayList<>();final List<OlympianMiniBossEntity> bosses=new ArrayList<>();
 final Set<ChunkPos> fixtureChunks=new HashSet<>();final List<Double> costs=new ArrayList<>();int stage,ticks,wrongTarget,totalHits,forcedAtStart;long startNs,wallStart;double loadTotal,loadMax;int cpuSamples;final int[] hits=new int[3],castCount=new int[3],lastSkill={-1,-1,-1},lastAge={-1,-1,-1};
 static void ck(boolean ok,String m){if(!ok)throw new IllegalStateException(m);}
 static String key(ServerLevel l,OlympianMiniBossEntity.Kind k,BlockPos p){return "mini_site:"+l.dimension().identifier()+":"+k.name()+":"+p.getX()+":"+p.getY()+":"+p.getZ();}
 public void onInitializeServer(){
  ServerLifecycleEvents.SERVER_STARTED.register(s->{try{start(s);}catch(Throwable e){fail(s,e);}});
  ServerTickEvents.START_SERVER_TICK.register(s->{startNs=System.nanoTime();});
  ServerTickEvents.END_SERVER_TICK.register(s->{try{if(stage>0&&stage<99)tick(s);}catch(Throwable e){fail(s,e);}});
  ServerLivingEntityEvents.AFTER_DAMAGE.register((victim,source,base,actual,blocked)->{
   if(stage!=2||blocked||actual<=0||!(source.getEntity() instanceof OlympianMiniBossEntity b))return;
   int i=players.indexOf(victim);if(i<0)return;if(b.getKind().ordinal()!=i){wrongTarget++;return;}hits[i]++;totalHits++;
  });
 }
 void fail(MinecraftServer s,Throwable e){System.err.println("P120 CONCURRENCY FAIL tick="+ticks+" "+e);stage=99;e.printStackTrace();s.halt(false);}
 Vec3 home(int i){return Vec3.atBottomCenterOf(sites.get(i).spawn());}
 void start(MinecraftServer s){
  l=s.overworld();var t=OlympusTemples.catalog(l,BlockPos.ZERO,131072);sites=List.of(OlympianMiniBossSites.fromTemple(t.get(0)),OlympianMiniBossSites.fromTemple(t.get(2)),OlympianMiniBossSites.nearestHades(l,BlockPos.ZERO));
  var d=BossLedger.get(l);
  for(int i=0;i<3;i++){
   var site=sites.get(i);BlockPos p=site.spawn();
   for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){ChunkPos c=new ChunkPos((p.getX()>>4)+x,(p.getZ()>>4)+z);if(fixtureChunks.add(c)){l.setChunkForced(c.x(),c.z(),true);l.getChunk(c.x(),c.z());}}
   ck(site.generated(l),"missing actual court "+i);var k=OlympianMiniBossEntity.Kind.values()[i];String key=key(l,k,p);UUID old=d.ritualOwner(key);if(old!=null)d.write(key,old,0);d.write(key+":cooldown",0);
   for(var b:l.getEntitiesOfClass(OlympianMiniBossEntity.class,new AABB(p).inflate(90),e->e.getKind()==k))b.discard();
   var profile=new GameProfile(UUID.nameUUIDFromBytes(("olympian120-concurrency-"+i).getBytes(java.nio.charset.StandardCharsets.UTF_8)),"OlympianQA"+i);
   var cookie=CommonListenerCookie.createInitial(profile,false);var test=new ServerPlayer(s,l,profile,cookie.clientInformation());var connection=new Connection(PacketFlow.SERVERBOUND);new EmbeddedChannel(connection);s.getPlayerList().placeNewPlayer(connection,test,cookie);test.setGameMode(GameType.SURVIVAL);test.setNoGravity(true);test.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);test.setHealth(1000);Vec3 at=home(i).add(0,0,13);test.teleportTo(l,at.x,at.y,at.z,Set.of(),180,0,false);players.add(test);
  }
  for(int i=0;i<3;i++)bosses.add(null);
  forcedAtStart=l.getForceLoadedChunks().size();s.tickRateManager().setTickRate(30f);stage=1;ticks=0;
 }
 void move(int i){
  var p=players.get(i);Vec3 home=home(i),a=p.position(),center=home.add(Math.cos(ticks*.023+i)*12,0,Math.sin(ticks*.023+i)*12);Vec3 d=center.subtract(a);d=new Vec3(d.x,0,d.z);
  Vec3 impulse=p.getDeltaMovement(),step=(d.lengthSqr()<.05?Vec3.ZERO:d.normalize().scale(Math.min(.22,d.length()))).add(impulse.scale(.3));if(step.horizontalDistance()>.6)step=new Vec3(step.x,0,step.z).normalize().scale(.6);step=new Vec3(step.x,Math.clamp(home.y-a.y,-.2,.2),step.z);if(a.add(step).distanceTo(home)<25&&l.hasChunkAt(BlockPos.containing(a.add(step))))p.move(MoverType.SELF,step);p.setDeltaMovement(Vec3.ZERO);if(p.getHealth()<200)p.setHealth(1000);
 }
 void tick(MinecraftServer s){
  ticks++;if(stage==1){boolean ready=true;for(int i=0;i<3;i++){final int k=i;var b=bosses.get(i);if(b==null){var found=l.getEntitiesOfClass(OlympianMiniBossEntity.class,new AABB(home(i),home(i)).inflate(90),e->e.isAlive()&&!e.debug()&&e.getKind().ordinal()==k);ck(found.size()<=1,"duplicate "+i);b=found.stream().findFirst().orElse(null);bosses.set(i,b);}if(b==null||b.introTicks()>0)ready=false;}
   if(!ready){ck(ticks<1600,"simultaneous natural awakening timeout");return;}
   ticks=0;stage=2;wallStart=System.nanoTime();System.out.println("P120 CONCURRENCY START three real courts, three real Survival participants, 1000 HP endurance fixture");return;
  }
  for(int i=0;i<3;i++){var b=bosses.get(i);ck(b.isAlive()&&!b.debug()&&b.phase()==1&&b.home().equals(sites.get(i).spawn()),"concurrent boss invalid "+i);move(i);int skill=b.attackIndex(),age=b.attackTick();if(skill>=0&&(skill!=lastSkill[i]||age<lastAge[i]))castCount[i]++;lastSkill[i]=skill;lastAge[i]=age;}
  double ms=(System.nanoTime()-startNs)/1e6;costs.add(ms);if(ticks%30==0&&ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean mx){double v=mx.getProcessCpuLoad();if(v>=0){loadTotal+=v;loadMax=Math.max(loadMax,v);cpuSamples++;}}
  if(ticks>=600){ck(wrongTarget==0,"cross-court damage isolation failed");ck(l.getForceLoadedChunks().size()==forcedAtStart,"unexpected force chunk additions");ck(Arrays.stream(castCount).allMatch(x->x>0)&&Arrays.stream(hits).allMatch(x->x>0),"one boss inactive "+Arrays.toString(hits)+" "+Arrays.toString(castCount));
   costs.sort(Double::compare);double avg=costs.stream().mapToDouble(Double::doubleValue).average().orElse(0),p95=costs.get((int)(costs.size()*.95)-1),max=costs.getLast();
   System.out.printf(Locale.ROOT,"P120 THREE-BOSS CONCURRENT PASS ticks=%d casts=%s hits=%s total=%d crossCourtHits=%d forcedChunks=%d stable=true meanTickWorkMs=%.3f p95=%.3f max=%.3f wallSeconds=%.2f cpuMeanProcessPct=%.2f cpuPeakProcessPct=%.2f%n",ticks,Arrays.toString(castCount),Arrays.toString(hits),totalHits,wrongTarget,forcedAtStart,avg,p95,max,(System.nanoTime()-wallStart)/1e9,cpuSamples==0?Double.NaN:100*loadTotal/cpuSamples,100*loadMax);
   for(var c:fixtureChunks)l.setChunkForced(c.x(),c.z(),false);stage=99;System.out.println("ALPHA PASS P120 CONCURRENCY SERVER ONLY");s.halt(false);
  }
 }
}
