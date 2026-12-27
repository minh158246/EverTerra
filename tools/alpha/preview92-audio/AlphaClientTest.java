package everterra.alpha;
import com.everterra.next.mining.ApeironSpatialGate;
import com.everterra.next.mining.OlympianWeapons;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Native pack resolution and genuine keyboard-triggered H/Apeiron events. */
public final class AlphaClientTest implements FabricClientGameTest{
 static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
 static void press(ClientGameTestContext c,String key){c.getInput().holdKeyFor(o->Arrays.stream(o.keyMappings).filter(k->k.getName().equals("key.everterra_next."+key)).findFirst().orElseThrow(),1);c.waitTicks(2);}
 static boolean pending(TestServerContext s){return s.computeOnServer(sv->ApeironSpatialGate.pendingEntrance(sv.getPlayerList().getPlayers().getFirst()).isPresent());}
 static void expect(Queue<String> log,String id){check(log.contains(id),"No native listener event "+id+"; heard "+log);}
 static Map<String,List<String>> expected(){
     var out=new LinkedHashMap<String,List<String>>();
     try(var stream=AlphaClientTest.class.getResourceAsStream("/preview92_expected_sounds.tsv")){
       if(stream==null)throw new IllegalStateException("Expected manifest not packaged");
       try(var br=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
        for(String line;(line=br.readLine())!=null;){var p=line.split("\t");if(p.length==2)out.computeIfAbsent(p[0],k->new ArrayList<>()).add(p[1]);}
       }
     }catch(IOException ex){throw new UncheckedIOException(ex);}
     check(out.keySet().equals(Set.of("boss","mythic","legendary","gate","world")),"Manifest groups incomplete: "+out.keySet());
     return out;
 }
 record SoundTrace(String key,double x,double y,double z){}
 static List<String> weaponAudit(ClientGameTestContext c,TestServerContext server,Queue<String> heard,Queue<SoundTrace> traces){
   record Sample(String title,String item,boolean rmb,int waitTicks,List<String> phases){}
   var cases=List.of(
      new Sample("Aion","chronos_scythe",false,135,List.of("aion.decay.cast","aion.decay.release","aion.decay.impact","aion.decay.after")),
      new Sample("Zeus","zeus_thunderbolt",false,65,List.of("legendary.zeus.thunderbolt.cast","legendary.zeus.thunderbolt.release","legendary.zeus.thunderbolt.impact")),
      new Sample("Poseidon dry","poseidon_trident",false,60,List.of("legendary.poseidon.earth_shaker.cast","legendary.poseidon.earth_shaker.impact")),
      new Sample("Hades","hades_bident",false,65,List.of("legendary.hades.soul_harvest.cast","legendary.hades.soul_harvest.impact")),
      new Sample("Skybreaker","thunder_decree",true,85,List.of("legendary.skybreaker.thunder_decree.cast","legendary.skybreaker.thunder_decree.impact")),
      new Sample("Zeus open range","zeus_thunderbolt",false,65,List.of("legendary.zeus.thunderbolt.cast","legendary.zeus.thunderbolt.release","legendary.zeus.thunderbolt.impact")));
   var log=new ArrayList<String>();
   for(Sample test:cases){
      // Isolated flat test arena, dry and open to sky. Fresh aimed living witness
      // for every actual input; no direct API cast or audio playback.
      server.runCommand("tp @p 0.5 280 -18.5 0 0");c.waitTicks(5);
      var itemId=Identifier.fromNamespaceAndPath("everterra_next",test.item);
      UUID witness=server.computeOnServer(sv->{
         var l=sv.overworld();var p=l.players().getFirst();
         for(var e:l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                p.getBoundingBox().inflate(60),x->x.getType()==EntityTypes.IRON_GOLEM))e.discard();
         // Zeus is piercing: its actual terminal impact is emitted at the first
         // block collision, not every pierced living entity. Use a wall 10.5
         // blocks away (behind the damage witness), within client sound range.
         for(int x=-1;x<=1;x++)for(int y=280;y<=283;y++)
             l.setBlockAndUpdate(new net.minecraft.core.BlockPos(x,y,-8),
                (test.title.equals("Zeus")?net.minecraft.world.level.block.Blocks.STONE:net.minecraft.world.level.block.Blocks.AIR).defaultBlockState());
         var item=BuiltInRegistries.ITEM.getValue(itemId);
         p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item));p.getAbilities().flying=false;p.onUpdateAbilities();
         p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);
         var mob=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);mob.setNoAi(true);mob.setPlayerCreated(true);
         mob.setPos(.5,280,-12.5);l.addFreshEntity(mob);
         check(l.canSeeSky(mob.blockPosition()),"Skybreaker fixture blocked");
         return mob.getUUID();
      });
      c.waitFor(mc->BuiltInRegistries.ITEM.getKey(mc.player.getMainHandItem().getItem()).equals(itemId),200);
      c.waitTicks(12);heard.clear();traces.clear();
      int before=server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();return p.getStats().getValue(net.minecraft.stats.Stats.ITEM_USED.get(p.getMainHandItem().getItem()));});
      if(test.rmb)c.getInput().holdKeyFor(o->o.keyUse,1);
      else press(c,"divine_primary");
      c.waitTicks(test.waitTicks);
      var result=server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();var e=sv.overworld().getEntity(witness);float hp=e instanceof net.minecraft.world.entity.LivingEntity mob?mob.getHealth():0f;
         return new Object[]{p.getStats().getValue(net.minecraft.stats.Stats.ITEM_USED.get(p.getMainHandItem().getItem())),hp,p.position(),e==null?"removed":e.position()};});
      int used=(Integer)result[0];float hp=(Float)result[1];
      System.out.println("PREVIEW92 WEAPON DIAGNOSTIC "+test.title+" player="+result[2]+" witness="+result[3]+" HP="+hp+" uses="+before+"->"+used+" events="+heard);
      check(used>before,"No actual item use for "+test.title+" (before="+before+", after="+used+")");
      if(!test.rmb)check(hp<100,"No actual damage to witness from "+test.title);
      for(String phase:test.phases)expect(heard,phase);
      if(test.title.equals("Zeus open range")){
          var points=traces.stream().filter(s->s.key.equals("legendary.zeus.thunderbolt.impact")).toList();
          check(points.stream().anyMatch(s->s.z>-17&&s.z<-7),"No near pierce impact source "+points);
          check(points.stream().anyMatch(s->s.z>7&&s.z<15),"No audible full-range terminal impact source "+points);
          System.out.println("ZEUS OPEN RANGE DUAL IMPACT PASS actual listener positions "+points);
      }
      String line="PREVIEW92 ACTUAL "+test.title+" SOUND PASS controls="+(test.rmb?"RMB":"V")+" item uses="+before+"->"+used+" HP="+hp+" native events="+heard;
      System.out.println(line);log.add(line);
   }
   return log;
 }
 @Override public void runTest(ClientGameTestContext c){
   var expected=expected();Path output=c.computeOnClient(mc->mc.gameDirectory.toPath());
   var ids=expected.values().stream().flatMap(List::stream).toList();check(ids.size()==Set.copyOf(ids).size(),"Duplicate expected IDs");
   c.runOnClient(mc->{
      var sm=mc.getSoundManager();var rm=mc.getResourceManager();var rng=RandomSource.create(92);
      for(var name:ids){
          Identifier id=Identifier.fromNamespaceAndPath("everterra_next",name);
          check(BuiltInRegistries.SOUND_EVENT.containsKey(id),"Missing SOUND_EVENT registry "+id);
          var weighted=sm.getSoundEvent(id);check(weighted!=null&&weighted.getWeight()>0,"Missing native sound definition "+id);
          var chosen=weighted.getSound(rng);check(chosen!=null,"Sound could not resolve "+id);
          var path=chosen.getPath();var resource=rm.getResource(path).orElseThrow(()->new IllegalStateException("Native OGG missing: "+path+" for "+id));
          try(var in=resource.open()){
              byte[] header=in.readNBytes(4);check(Arrays.equals(header,new byte[]{79,103,103,83}),"Invalid OggS header "+path);
          }catch(IOException ex){throw new UncheckedIOException(ex);}
      }
      System.out.println("PREVIEW92 NATIVE RESOURCE PASS "+ids.size()+" registered/resolved OggS events "+expected.entrySet().stream().map(e->e.getKey()+"="+e.getValue().size()).toList());
   });
   var heard=new ConcurrentLinkedQueue<String>();
   var traces=new ConcurrentLinkedQueue<SoundTrace>();
   SoundEventListener listener=(instance,definition,range)->{
      var id=instance.getIdentifier();
      if(id.getNamespace().equals("everterra_next")){heard.add(id.getPath());traces.add(new SoundTrace(id.getPath(),instance.getX(),instance.getY(),instance.getZ()));}
   };
   var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
   c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(40);});
   try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Preview92 Audio Audit");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
     var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);c.waitTicks(12);
     server.runCommand("gamerule minecraft:spawn_mobs false");server.runCommand("gamerule minecraft:advance_time false");
     server.runCommand("tp @p 0.5 280 -25.5 0 0");c.waitFor(mc->mc.player.getY()>270&&mc.level.hasChunk(0,0),3600);c.waitTicks(8);
     server.runCommand("fill -64 279 -64 64 279 64 minecraft:polished_deepslate");server.runCommand("tp @p 0.5 280 -25.5 0 0");
     server.computeOnServer(sv->{var p=sv.getPlayerList().getPlayers().getFirst();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(OlympianWeapons.CHAOS_ORB));p.getAbilities().flying=false;p.onUpdateAbilities();p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);return true;});
     c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==1,200);c.waitTicks(6);
     check(server.computeOnServer(sv->{var p=sv.getPlayerList().getPlayers().getFirst();return ApeironSpatialGate.safe(p.level(),p,p.blockPosition());}),"No safe fixture");
     c.runOnClient(mc->mc.getSoundManager().addListener(listener));
     try{
       if(Boolean.getBoolean("everterra.preview92.weaponAudioAudit")){
          var audit=weaponAudit(c,server,heard,traces);
          try{Files.write(output.resolve("preview92-native-weapon-audio-audit.txt"),audit);}catch(IOException ex){throw new UncheckedIOException(ex);}
          System.out.println("ALPHA PASS Preview92 actual controls Aion, Zeus, dry Poseidon, Hades and Skybreaker audio");
          return;
       }
       press(c,"apeiron_spatial_gate");for(int i=0;i<12&&!pending(server);i++)c.waitTicks(2);check(pending(server),"Real H gate input failed");
       var gate=server.computeOnServer(sv->ApeironSpatialGate.pendingDestination(sv.getPlayerList().getPlayers().getFirst()).orElseThrow());
       c.waitTicks(14);Vec3 arrival=Vec3.atBottomCenterOf(gate.pos());
       c.getInput().holdKey(o->o.keyUp);
       try{c.waitFor(mc->mc.player.position().distanceToSqr(arrival)<9,240);}
       finally{c.getInput().releaseKey(o->o.keyUp);}
       c.waitTicks(38);check(!pending(server),"Gate failed to consume");
       for(String cue:List.of("near_open","near_warp","near_arrival","close"))expect(heard,"apeiron.gate."+cue);
       System.out.println("PREVIEW92 ACTUAL H GATE SOUND PASS "+heard);
       var gateEvents=List.copyOf(heard);heard.clear();
       server.runCommand("tp @p 0.5 280 -18.5 0 0");c.waitTicks(8);
       UUID witness=server.computeOnServer(sv->{var l=sv.overworld();var mob=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);mob.setNoAi(true);mob.setPlayerCreated(true);mob.setPos(.5,280,-6.5);l.addFreshEntity(mob);return mob.getUUID();});
       press(c,"divine_primary");c.waitTicks(150);
       float hp=server.computeOnServer(sv->{var e=sv.overworld().getEntity(witness);return e instanceof net.minecraft.world.entity.LivingEntity mob?mob.getHealth():0f;});
       check(hp<100,"Real Apeiron skill caused no damage");
       for(String phase:List.of("cast","release","lock","impact","after"))expect(heard,"apeiron.astral_rupture."+phase);
       System.out.println("PREVIEW92 ACTUAL APEIRON SOUND PASS witness HP="+hp+" native events="+heard);
       var gameplay=List.copyOf(heard);var samples=new ArrayList<String>();
       for(var group:expected.entrySet()){
          String key=group.getValue().getFirst();heard.clear();
          String result=c.computeOnClient(mc->{var id=Identifier.fromNamespaceAndPath("everterra_next",key);var event=BuiltInRegistries.SOUND_EVENT.getValue(id);
             return mc.getSoundManager().play(SimpleSoundInstance.forUI(event,1.0f,.12f)).name();});
          c.waitTicks(50);check(!result.equals("NOT_STARTED"),"Direct resource sample did not start "+key);
          expect(heard,key);samples.add(group.getKey()+":"+key+"="+result);
       }
       System.out.println("PREVIEW92 RESOURCE-ONLY DIRECT SAMPLE PASS "+samples);
       try{Files.write(output.resolve("preview92-native-audio-audit.txt"),List.of("Registry and resource events: "+ids.size(),"Actual gate events: "+gateEvents,"Actual Apeiron gameplay events: "+gameplay,"Direct resource samples (not gameplay): "+samples,"Listener indicates native engine event dispatch, not measured audio at speakers."));}catch(IOException ex){throw new UncheckedIOException(ex);}
     }finally{c.runOnClient(mc->mc.getSoundManager().removeListener(listener));}
     System.out.println("ALPHA PASS Preview92 native resource resolution, H gate and Apeiron gameplay audio");
   }
 }
}
