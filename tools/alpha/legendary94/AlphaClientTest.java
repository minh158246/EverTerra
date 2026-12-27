package everterra.alpha;
import com.everterra.next.mining.*;
import com.everterra.next.client.OlympianSpellVisuals;
import com.everterra.next.client.OlympianPalCastBridge;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.stats.Stats;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;

/** Native game test of all ten new slots. Actual registered keyboard input,
 * isolated creative platform, real server movement/damage, actual GPU frames. */
public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean ok,String why){if(!ok)throw new IllegalStateException(why);}
 static final String[] KEYS={"divine_primary","divine_alternate","temporal_paradox","divine_secondary","divine_ultimate"};
 static void press(ClientGameTestContext c,int mode){c.getInput().holdKeyFor(o->Arrays.stream(o.keyMappings).filter(k->k.getName().equals("key.everterra_next."+KEYS[mode])).findFirst().orElseThrow(),1);c.waitTicks(2);}
 static void shot(ClientGameTestContext c,Path path){
   var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(path);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));
   c.waitFor(mc->f.isDone(),200);f.join();
 }
 static long[] draws(ClientGameTestContext c,int kind){return c.computeOnClient(mc->{long[] a=new long[20];for(int i=0;i<20;i++)a[i]=OlympianSpellVisuals.legendary94DrawCount(kind,40+i);return a;});}
 record Witness(UUID id,Vec3 pos){}
 record Trial(List<Witness> targets,int uses,Vec3 position){}
 static Trial setup(TestServerContext server,int kind,int mode){
   return server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();
       for(var e:l.getEntitiesOfClass(LivingEntity.class,new net.minecraft.world.phys.AABB(-50,260,-55,50,320,55),x->x.getType()==EntityTypes.IRON_GOLEM))e.discard();
       p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(OlympianWeapons.ALL[kind]));p.getAbilities().flying=false;p.onUpdateAbilities();
       p.teleportTo(l,.5,280,-12.5,Set.of(),0f,4f,false);p.setYRot(0);p.setXRot(4);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
       var ids=new ArrayList<Witness>();
       for(double[] a:new double[][]{{0,6},{-3,5},{3,5},{-5,8},{5,8},{-1.8,10},{1.8,10},{-4,13},{0,15},{4,13},{-6,17},{0,20},{6,17}}){
          if(kind==2&&mode==1&&Math.abs(a[0])<1.2)continue;
          var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);g.setNoAi(true);g.setPlayerCreated(true);
          g.setPos(.5+a[0],280,-12.5+a[1]);l.addFreshEntity(g);ids.add(new Witness(g.getUUID(),g.position()));
       }
       return new Trial(ids,p.getStats().getValue(Stats.ITEM_USED.get(p.getMainHandItem().getItem())),p.position());
   });
 }
 public void runTest(ClientGameTestContext c){
   var root=c.computeOnClient(mc->mc.gameDirectory.toPath());var dir=root.resolve("legendary94-film");
   try{Files.createDirectories(dir);}catch(Exception e){throw new RuntimeException(e);}
   var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
   c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(35);mc.options.fov().set(92);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
   try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Legendary94 isolated combat");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());}).create()){
      var server=world.getServer();
      c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);c.waitTicks(15);
      server.runCommand("gamemode creative @p");server.runCommand("time set 13000");server.runCommand("weather clear");server.runCommand("difficulty normal");server.runCommand("gamerule minecraft:spawn_mobs false");server.runCommand("gamerule minecraft:advance_time false");
      server.runCommand("tp @p 0.5 280 -12.5 0 4");c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getY()-280)<2&&mc.level.hasChunk(0,-1),1200);c.waitTicks(15);
      server.runCommand("fill -32 279 -40 32 279 40 minecraft:polished_deepslate");c.waitTicks(16);
      Queue<String> heard=new ConcurrentLinkedQueue<>();
      c.runOnClient(mc->mc.getSoundManager().addListener((sound,weighed,range)->{if(sound.getIdentifier().getNamespace().equals("everterra_next"))heard.add(sound.getIdentifier().getPath());}));
      boolean stormOnly=Boolean.getBoolean("everterra.legendary95.stormOnly");
      for(int kind:new int[]{2,4})for(int mode=0;mode<5;mode++){
         if(stormOnly&&(kind!=2||mode!=2))continue;
         final int k=kind,m=mode;
         Trial trial=setup(server,k,m);c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==k&&Math.abs(mc.player.getZ()+12.5)<1,240);
         c.waitTicks(7);
         if(m==0){
            server.runCommand("time set 6000");
            c.runOnClient(mc->{mc.options.setCameraType(CameraType.FIRST_PERSON);mc.player.setXRot(2);});c.waitTicks(8);shot(c,dir.resolve(k+"-first-person.png"));
            server.runCommand("time set 13000");c.waitTicks(5);
         }
         c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.player.setYRot(0);mc.player.setXRot(4);});
         var before=draws(c,k);heard.clear();
         Path film=dir.resolve(String.format("%d-%d",k,m));try{Files.createDirectories(film);}catch(Exception ex){throw new RuntimeException(ex);}
         shot(c,film.resolve("frame-000.png"));
         press(c,m);
         check(server.computeOnServer(s->LegendaryReforged94.active(s.overworld().players().getFirst(),k,m)),"Keyboard failed "+k+"/"+m);
         // Verify simultaneous skill spam rejected by authoritative controller.
         check(!server.computeOnServer(s->LegendaryReforged94.cast(s.overworld().players().getFirst(),(m+1)%5)),"Overlapping cast accepted");
         int duration=LegendaryReforged94.DURATION[k==2?0:1][m];
         int release=LegendaryReforged94.RELEASE[k==2?0:1][m];
         for(int tick=0,frame=1;tick<duration+6;tick+=3,frame++){
            if(tick==0)c.runOnClient(mc->mc.player.setXRot(m==2&&k==2?2:-9));
            if(tick>=release+9&&tick<release+12)c.runOnClient(mc->mc.player.setXRot(23));
            if(stormOnly&&tick>=release+39&&tick<release+42)c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);mc.player.setXRot(8);});
            if(stormOnly&&tick>=release+66&&tick<release+69)c.runOnClient(mc->{mc.options.setCameraType(CameraType.FIRST_PERSON);mc.player.setXRot(-6);});
            c.waitTicks(3);shot(c,film.resolve(String.format("frame-%03d.png",frame)));
         }
         var after=draws(c,k);int styles=0;long frames=0;
         for(int i=0;i<20;i++)if(after[i]>before[i]){styles++;frames+=after[i]-before[i];}
         var result=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();float damage=0;double movement=0;int hurt=0;
            for(var target:trial.targets){var e=l.getEntity(target.id);float hp=e instanceof LivingEntity mob?mob.getHealth():0;damage+=100-hp;if(hp<99.9)hurt++;if(e!=null)movement=Math.max(movement,e.position().distanceTo(target.pos));}
            int used=p.getStats().getValue(Stats.ITEM_USED.get(p.getMainHandItem().getItem()));
            return new Object[]{damage,hurt,movement,p.position().distanceTo(trial.position),used};
         });
         System.out.println("LEGENDARY94 LIVE "+k+"/"+m+" "+LegendaryReforged94.name(k,m)+" damage="+result[0]+" hurt="+result[1]+" targetMove="+result[2]+" casterMove="+result[3]+" uses="+result[4]+" styles="+styles+" draws="+frames+" sounds="+heard);
         check((Integer)result[4]>trial.uses,"No use registered");
         check(styles>=2&&frames>4,"No distinct live 3D render");
         check(heard.stream().anyMatch(x->x.contains("zeus")||x.contains("hades")),"No native weapon sound events: "+heard);
         if(k==2&&m==1)check((Double)result[3]>=7.5,"Thunderstep did not teleport");
         else check((Float)result[0]>0,"Skill did not damage any witness");
         check(!server.computeOnServer(s->LegendaryReforged94.cast(s.overworld().players().getFirst(),m)),"Same-slot cooldown bypassed");
         // Actual model/render check in first person on each item following last cast.
         if(k==2&&m==4){
            Trial ordinary=setup(server,k,0);
            c.waitTicks(8);c.runOnClient(mc->{mc.options.setCameraType(CameraType.FIRST_PERSON);mc.player.setXRot(4);mc.player.setYRot(0);});
            heard.clear();Path shotDir=dir.resolve("2-lmb");try{Files.createDirectories(shotDir);}catch(Exception e){throw new RuntimeException(e);}
            c.getInput().holdKeyFor(o->o.keyAttack,1);
            for(int i=0;i<12;i++){c.waitTicks(1);shot(c,shotDir.resolve(String.format("frame-%03d.png",i)));}
            float hp=server.computeOnServer(s->{var e=s.overworld().getEntity(ordinary.targets.getFirst().id);return e instanceof LivingEntity le?le.getHealth():0f;});
            check(hp<100,"Zeus ordinary shot did not damage its witness: "+hp);
            check(heard.contains("legendary.zeus.shot.impact"),"Zeus ordinary shot has no impact sound: "+heard);
            System.out.println("ALPHA PASS LEGENDARY95 GOLD LIGHTNING ORDINARY SHOT HP="+hp);
         }
      }
      if(stormOnly){System.out.println("ALPHA PASS LEGENDARY95 STORM CROWN EAGLES");return;}
      System.out.println("ALPHA PASS LEGENDARY95 ALL TEN NATIVE SKILLS PASS");
      // The original voluntary Realm Travel is NOT the combat R ability.
      // Exercise the real sneak-use gesture and draw the compatible infernal gate.
      var realm=setup(server,4,0);c.waitTicks(8);
      c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.player.setXRot(58);mc.player.setYRot(0);});
      c.waitTicks(5);long realmBefore=c.computeOnClient(mc->OlympianSpellVisuals.hadesRealm95DrawCount());
      c.getInput().holdKey(o->o.keyShift);
      try{c.waitTicks(3);c.getInput().holdKeyFor(o->o.keyUse,1);c.waitTicks(3);}
      finally{c.getInput().releaseKey(o->o.keyShift);}
      boolean open=server.computeOnServer(s->OlympianUnderworldGate.pendingEntrance(s.overworld().players().getFirst()).isPresent());
      check(open,"Original Hades realm gate did not open from sneak-use");
      c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.player.setXRot(2);});
      c.waitFor(mc->OlympianSpellVisuals.hadesRealm95DrawCount()>realmBefore,200);
      for(int i=0;i<8;i++){c.waitTicks(3);shot(c,dir.resolve(String.format("4-realm-%02d.png",i)));}
      System.out.println("ALPHA PASS LEGENDARY95 REALM GATE OPEN AND NATIVE MATERIAL DRAW");
   }
 }
}
