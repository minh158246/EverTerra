
package everterra.alpha;
import com.everterra.next.boss.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.effect.*;
import java.nio.file.*;
import java.util.*;
public class AlphaClientTest implements FabricClientGameTest {
 static volatile boolean sample; static long last,tickStart;static final List<Long> frames=new ArrayList<>(), ticks=Collections.synchronizedList(new ArrayList<>());
 static void require(boolean b,String t){if(!b)throw new IllegalStateException(t);}
 static void start(ClientGameTestContext c){c.runOnClient(mc->{sample=false;frames.clear();ticks.clear();last=0;tickStart=0;sample=true;});}
 static void end(ClientGameTestContext c,String name){
  c.runOnClient(mc->{
   sample=false;var fs=frames.stream().mapToLong(x->x).sorted().toArray();long[] ts;synchronized(ticks){ts=ticks.stream().mapToLong(x->x).sorted().toArray();}
   require(fs.length>10&&ts.length>5,"invalid sample "+name);
   double avg=Arrays.stream(fs).average().orElse(0),p95=fs[(int)Math.ceil(fs.length*.95)-1]/1e6,p99=fs[(int)Math.ceil(fs.length*.99)-1]/1e6;
   long spikes=Arrays.stream(fs).filter(x->x>50000000).count();var rt=Runtime.getRuntime();long heap=(rt.totalMemory()-rt.freeMemory())/(1024*1024);
   String row=String.format(Locale.ROOT,"MYTHBENCH %s frames=%d FPS=%.2f p95=%.2fms p99=%.2fms spikes50=%d ticks=%d tickP95=%.2fms heapMiB=%d",name,fs.length,1e9/avg,p95,p99,spikes,ts.length,ts[(int)Math.ceil(ts.length*.95)-1]/1e6,heap);
   System.out.println(row);try{Files.writeString(Path.of("mythbench.txt"),row+"\n",StandardOpenOption.CREATE,StandardOpenOption.APPEND);}catch(Exception ex){throw new RuntimeException(ex);}
  });
 }
 static void waitPhase(ClientGameTestContext c,String name,int n){start(c);c.waitTicks(n);end(c,name);}
 static int boss(TestServerContext s,boolean chaos){
  return s.computeOnServer(server->{var l=server.overworld();var p=l.players().getFirst();
   var b=(chaos?OlympusBosses.CHAOS:OlympusBosses.CHRONOS).create(l,EntitySpawnReason.COMMAND);require(b!=null,"boss create");
   b.setPos(.5,90,.5);b.configure(new BlockPos(0,90,0),p.getUUID(),true);require(l.addFreshEntity(b),"boss spawn");b.debugPhase(4);return b.getId();});
 }
 static void aim(TestServerContext s){s.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();p.setGameMode(GameType.SURVIVAL);p.teleportTo(l,.5,90,24.5,Set.of(),180f,-5f,false);p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,2400,4,false,false));p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,2400,4,false,false));return true;});}
 static void cast(ClientGameTestContext c,TestServerContext s,int id,int idx,int duration,String name){
  aim(s);c.waitTicks(24);start(c);
  var ok=s.computeOnServer(sv->{var l=sv.overworld();var b=(OlympusBossEntity)l.getEntity(id);b.debugPhase(4);b.setPos(.5,90,.5);b.setDeltaMovement(Vec3.ZERO);return b.debugCast(l.players().getFirst(),idx);});require(ok,"cast start "+name);
  c.waitFor(mc->{var b=mc.level.getEntity(id);return b instanceof OlympusBossEntity ob&&ob.attackIndex()==idx&&ob.isCasting();},200);
  c.waitFor(mc->{var b=mc.level.getEntity(id);return b instanceof OlympusBossEntity ob&&ob.attackIndex()==idx&&ob.attackTick()>=Math.max(6,duration/2);},duration+250);
  c.waitFor(mc->{var b=mc.level.getEntity(id);return b instanceof OlympusBossEntity ob&&!ob.isCasting();},duration+250);
  end(c,name);
  var hits=s.computeOnServer(sv->{var b=(OlympusBossEntity)sv.overworld().getEntity(id);return b.confirmedHits();});System.out.println("MYTHBENCH CAST RECEIPT "+name+" hits="+hits);
 }

 static void activeAssets(ClientGameTestContext c){
  c.runOnClient(mc->{try{
   int arts=0,models=0,sounds=0,events=0,removed=0;
   for(String line:Files.readAllLines(Path.of("art415-hashes.tsv"))){
    var q=line.split("\\t");var id=Identifier.parse(q[0]);var r=mc.getResourceManager().getResource(id).orElseThrow(()->new IllegalStateException("Missing Art418 "+id));
    try(var in=r.open()){require(HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(in.readAllBytes())).equals(q[1]),"Art418 mismatch "+id);}arts++;
   }
   for(String name:Files.readAllLines(Path.of("art415-ids.txt"))){
    var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.parse("everterra_next:"+name));require(item!=null&&item!=net.minecraft.world.item.Items.AIR,"deleted registry "+name);
    for(var ctx:List.of(net.minecraft.world.item.ItemDisplayContext.GUI,net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,net.minecraft.world.item.ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)){var state=new net.minecraft.client.renderer.item.ItemStackRenderState();mc.getItemModelResolver().updateForLiving(state,new net.minecraft.world.item.ItemStack(item),ctx,mc.player);require(!state.isEmpty(),"empty model "+name);models++;}
   }
   for(String name:Files.readAllLines(Path.of("sound-events.txt"))){var id=Identifier.parse(name);var e=mc.getSoundManager().getSoundEvent(id);require(e!=null&&e.getWeight()>0,"missing event "+id);events++;}
   for(String name:Files.readAllLines(Path.of("sound-resources.txt"))){require(mc.getResourceManager().getResource(Identifier.parse(name)).isPresent(),"missing sound file "+name);sounds++;}
   for(String name:Files.readAllLines(Path.of("removed-assets.txt"))){require(mc.getResourceManager().getResource(Identifier.parse(name)).isEmpty(),"retired asset still loaded "+name);removed++;}
   require(arts==129&&models==195&&removed==252&&events>500&&sounds==577,"asset receipt counts");
   System.out.println("PERF419 NATIVE ASSETS PASS art="+arts+" contexts="+models+" sounds="+sounds+" events="+events+" removed="+removed);
  }catch(Exception ex){throw new RuntimeException(ex);}});
 }

 @Override public void runTest(ClientGameTestContext c){
  LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{if(sample){long t=System.nanoTime();if(last!=0&&t>last)frames.add(t-last);last=t;}});
  ServerTickEvents.START_SERVER_TICK.register(s->{if(sample)tickStart=System.nanoTime();});
  ServerTickEvents.END_SERVER_TICK.register(s->{if(sample&&tickStart>0){ticks.add(System.nanoTime()-tickStart);tickStart=0;}});
  c.runOnClient(mc->{mc.options.renderDistance().set(3);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(144);mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);mc.options.fov().set(80);});
  var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
  try(var w=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Perf419 isolated benchmark");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
   var sv=w.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,1800);activeAssets(c);
   sv.runCommand("gamerule minecraft:spawn_mobs false");sv.runCommand("gamerule minecraft:advance_time false");sv.runCommand("time set 6000");sv.runCommand("weather clear");
   sv.runCommand("tp @p 0.5 90 24.5 180 -5");c.waitTicks(40);
   sv.runCommand("fill -24 89 -24 24 89 34 minecraft:smooth_stone");aim(sv);c.waitTicks(90);
   waitPhase(c,"idle-empty-1",140);
   int id=boss(sv,true);c.waitFor(mc->mc.level.getEntity(id)!=null,200);c.waitTicks(55);
   waitPhase(c,"Chaos-idle",140); sv.runCommand("tp @p 0.5 90 24.5 0 0");c.waitTicks(35);waitPhase(c,"Chaos-look-away",100);aim(sv);c.waitTicks(25);waitPhase(c,"Chaos-idle-repeat",100);
   cast(c,sv,id,1,185,"Chaos-Celestial-Ruin");
   c.waitTicks(40);cast(c,sv,id,23,440,"Chaos-Before-Existence");
   c.waitTicks(60);sv.computeOnServer(s->{s.overworld().getEntity(id).discard();return true;});aim(sv);c.waitTicks(80);waitPhase(c,"idle-empty-2",140);
   int chrono=boss(sv,false);c.waitFor(mc->mc.level.getEntity(chrono)!=null,200);c.waitTicks(60);waitPhase(c,"Chronos-idle",100);
   // Clockwork Judgment / first actual registered time skill.
   cast(c,sv,chrono,0,100,"Chronos-skill-0");
   System.out.println("MYTHBENCH PASS");
  }
 }
}



