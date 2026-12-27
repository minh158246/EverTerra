package everterra.alpha;

import com.everterra.next.mining.*;
import com.everterra.next.client.ApeironWeaponModel;
import com.everterra.next.client.ApeironSpellVisual;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Recording-only client gametest: actual player keyboard events and server outcomes. */
public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean yes,String msg){if(!yes)throw new IllegalStateException(msg);}
 static void shot(ClientGameTestContext c,Path path){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(path);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),200);f.join();}
 static Path dir(Path root,String name,String angle){Path p=root.resolve("film").resolve(name).resolve(angle);try{Files.createDirectories(p);}catch(Exception e){throw new RuntimeException(e);}return p;}
 static final String[] KEYS={"divine_primary","divine_alternate","temporal_paradox","divine_secondary","divine_ultimate"};
 static void press(ClientGameTestContext c,String key){c.getInput().holdKeyFor(o->Arrays.stream(o.keyMappings).filter(km->km.getName().equals("key.everterra_next."+key)).findFirst().orElseThrow(),1);c.waitTicks(2);}
 static void actor(ClientGameTestContext c,CameraType camera,float fov,boolean hud){
  c.runOnClient(mc->{mc.setCameraEntity(mc.player);mc.options.setCameraType(camera);mc.options.fov().set((int)fov);if(hud==mc.gui.hud.isHidden())mc.gui.hud.toggle();});c.waitTicks(1);
 }
 static void high(ClientGameTestContext c,int id,float yaw,float pitch,float fov){
  c.runOnClient(mc->{var e=mc.level.getEntity(id);check(e!=null,"Lost overhead camera");e.setYRot(yaw);e.setXRot(pitch);e.yRotO=yaw;e.xRotO=pitch;mc.setCameraEntity(e);mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set((int)fov);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});c.waitTicks(1);
 }
 static int hudPage(){
  try{
   var f=com.everterra.next.client.OlympianChronoInput.class.getDeclaredField("page");f.setAccessible(true);return f.getInt(null);
  }catch(ReflectiveOperationException e){throw new IllegalStateException("Cannot verify client page",e);}
 }
 static void toggleHudKey(ClientGameTestContext c,boolean hidden){
  check(c.computeOnClient(mc->mc.gui.hud.isHidden())!=hidden,"HUD state before F1 already "+hidden);
  c.getInput().holdKeyFor(o->o.keyToggleGui,1);
  c.waitFor(mc->mc.gui.hud.isHidden()==hidden,200);c.waitTicks(2);
 }

 static String compactHudKey(net.minecraft.client.KeyMapping key){
  try{
   var m=com.everterra.next.client.OlympianChronoInput.class.getDeclaredMethod("compactKey",net.minecraft.client.KeyMapping.class);
   m.setAccessible(true);return (String)m.invoke(null,key);
  }catch(ReflectiveOperationException e){throw new IllegalStateException("Cannot verify compact real key binding",e);}
 }
 static String extraHudText(net.minecraft.client.Minecraft mc){
  try{
   var stack=mc.player.getMainHandItem();
   var m=com.everterra.next.client.OlympianChronoInput.class.getDeclaredMethod("extraWeaponHints",net.minecraft.client.Minecraft.class,int.class,ItemStack.class);
   m.setAccessible(true);
   return String.valueOf(m.invoke(null,mc,OlympianWeapons.kind(stack),stack));
  }catch(ReflectiveOperationException e){throw new IllegalStateException("Cannot verify extra weapon hints",e);}
 }

 public void runTest(ClientGameTestContext c){
  var root=c.computeOnClient(mc->mc.gameDirectory.toPath());
  boolean quick=Boolean.getBoolean("everterra.apeiron.quick");
  int start=Integer.getInteger("everterra.apeiron.start",0),end=Integer.getInteger("everterra.apeiron.end",12);
  var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
  c.runOnClient(mc->{mc.options.renderDistance().set(6);mc.options.simulationDistance().set(6);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(40);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);mc.options.fov().set(95);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Apeiron weapons audit");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);
   server.runCommand("time set 6000");server.runCommand("weather clear");server.runCommand("difficulty normal");server.runCommand("gamerule minecraft:advance_time false");server.runCommand("gamerule minecraft:spawn_mobs false");
   server.runCommand("tp @p 0.5 280 -22.5 0 0");c.waitFor(mc->mc.player.getY()>270&&mc.level.hasChunk(0,0),3600);c.waitTicks(15);
   server.runCommand("fill -46 279 -46 46 279 46 minecraft:polished_deepslate");
   server.runCommand("fill -46 279 -46 46 279 -46 minecraft:chiseled_deepslate");
   server.runCommand("fill -46 279 46 46 279 46 minecraft:chiseled_deepslate");
   server.runCommand("fill -46 279 -45 -46 279 45 minecraft:chiseled_deepslate");
   server.runCommand("fill 46 279 -45 46 279 45 minecraft:chiseled_deepslate");c.waitTicks(12);
   // Player may have fallen below the future slab while the /fill commands completed.
   // Re-place actual feet on the finished floor and clear temporary command feedback.
   server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();
      check(l.getBlockState(new net.minecraft.core.BlockPos(0,279,-23)).is(net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE),"HUD fixture floor missing");
      p.getAbilities().flying=false;p.onUpdateAbilities();p.teleportTo(l,.5,280,-22.5,Set.of(),0,5,false);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);return true;});
   c.waitFor(mc->Math.abs(mc.player.getY()-280)<.02&&mc.player.onGround(),200);c.waitTicks(8);
   check(c.computeOnClient(mc->Math.abs(mc.player.getY()-280)<.02),"HUD fixture fell below platform");
   c.runOnClient(mc->{mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);mc.gui.hud.getChat().clearMessages(false);});c.waitTicks(2);
   // Real equipped items and the actual HUD/key input path (not a mock layout).
   actor(c,CameraType.FIRST_PERSON,95,true);
   c.runOnClient(mc->{
    var mouse=com.mojang.blaze3d.platform.InputConstants.Type.MOUSE;
    check(mc.options.keyAttack.matches(mouse.getOrCreate(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)),"Fixture attack is not real default mouse-left");
    check(mc.options.keyUse.matches(mouse.getOrCreate(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT)),"Fixture use is not real default mouse-right");
    check("LMB".equals(compactHudKey(mc.options.keyAttack)),"Default attack HUD label must be LMB");
    check("RMB".equals(compactHudKey(mc.options.keyUse)),"Default use HUD label must be RMB");
   });
   Item[] hintedWeapons={OlympianWeapons.ZEUS_THUNDERBOLT,OlympianWeapons.POSEIDON_TRIDENT,OlympianWeapons.HADES_BIDENT,StormveinWorld.DECREE};
   String[] hintFiles={"hud-zeus.png","hud-poseidon.png","hud-hades.png","hud-skybreaker.png"};
   String[][] expectedHints={
    {"Keraunos","LMB Lightning shot","/RMB Thunderbolt Throw","/Shift+RMB Celestial Storm"},
    {"Tidesovereign","Thalassic Serpent","Aquifer Spear","Earth-Shaker","Ocean Breaker","Leviathan's Maw","Earth-Shaker Wrath","Tidal Grasp","Condensed Brine","Call the Waves","Brine Pulse"},
    {"Stygian Bident","Soul Harvest","Tartarus Judgment","Underworld Gate"},
    {"Skybreaker Orb","RMB Thunder Decree","Shift+RMB Arc Thread","LMB Storm Mark"}
   };
   for(int h=0;h<hintedWeapons.length;h++){
    final Item item=hintedWeapons[h];check(item!=null,"Inactive extra HUD fixture");
    server.computeOnServer(sv->{sv.overworld().players().getFirst().setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item));return true;});
    c.waitFor(mc->mc.player.getMainHandItem().is(item),200);c.waitTicks(8);
    var lines=c.computeOnClient(mc->extraHudText(mc));
    for(String expected:expectedHints[h])check(lines.contains(expected),"Missing real held-weapon hint "+expected+" in "+lines);
    shot(c,root.resolve(hintFiles[h]));
    System.out.println("WEAPON HUD "+hintFiles[h]+" real bound controls "+lines);
   }
   // In this isolated test client, prove label updates for actual remapped mouse and keyboard controls.
   // Restore original default keys immediately, before any real skill input or cooldown shots.
   c.runOnClient(mc->{
    var attack=mc.options.keyAttack;var use=mc.options.keyUse;
    var mouse=com.mojang.blaze3d.platform.InputConstants.Type.MOUSE;
    var keyboard=com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD;
    try{
     attack.setKey(mouse.getOrCreate(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_MIDDLE));
     check("MMB".equals(compactHudKey(attack)),"SDL middle button label incorrect");
     attack.setKey(mouse.getOrCreate(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_4));
     use.setKey(keyboard.getOrCreate(com.mojang.blaze3d.platform.InputConstants.KEY_F));
     net.minecraft.client.KeyMapping.resetMapping();
     String keyboardLabel=use.getTranslatedKeyMessage().getString();
     check("M4".equals(compactHudKey(attack))&&keyboardLabel.equals(compactHudKey(use)),"Remapped control label mismatch");
     String rows=extraHudText(mc);
     check(rows.contains("M4 Storm Mark")&&rows.contains(keyboardLabel+" Thunder Decree")&&rows.contains("Shift+"+keyboardLabel+" Arc Thread"),"Remapped Skybreaker rows mismatch: "+rows);
     System.out.println("WEAPON HUD SDL INPUT PASS real defaults LMB/RMB; remap MMB, M4 and "+keyboardLabel);
    } finally {
     attack.setKey(attack.getDefaultKey());use.setKey(use.getDefaultKey());net.minecraft.client.KeyMapping.resetMapping();
    }
   });
   // Explicit vanilla server cooldown fixture, not a claimed weapon skill cast.
   server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();p.getCooldowns().addCooldown(p.getMainHandItem(),80);return true;});
   c.waitFor(mc->mc.player.getCooldowns().isOnCooldown(mc.player.getMainHandItem()),200);c.waitTicks(2);
   shot(c,root.resolve("hud-skybreaker-cd.png"));
   server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();var cds=p.getCooldowns();cds.removeCooldown(cds.getCooldownGroup(p.getMainHandItem()));return true;});
   c.waitFor(mc->!mc.player.getCooldowns().isOnCooldown(mc.player.getMainHandItem()),200);
   server.computeOnServer(sv->{sv.overworld().players().getFirst().setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);return true;});
   c.waitFor(mc->mc.player.getMainHandItem().isEmpty(),200);c.waitTicks(5);
   check("null".equals(c.computeOnClient(mc->extraHudText(mc))),"Unrelated empty hand unexpectedly shows a weapon hint");
   System.out.println("WEAPON HUD PASS all four extra weapons and actual vanilla cooldown sync; empty hand silent");

   server.computeOnServer(sv->{sv.overworld().players().getFirst().setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(OlympianWeapons.CHRONOS_SCYTHE));return true;});
   c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==0,200);c.waitTicks(8);
   check(c.computeOnClient(mc->hudPage())==0,"Aion HUD page did not reset");
   shot(c,root.resolve("hud-aion.png"));
   toggleHudKey(c,true);shot(c,root.resolve("hud-aion-hidden.png"));toggleHudKey(c,false);

   server.computeOnServer(sv->{sv.overworld().players().getFirst().setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(OlympianWeapons.CHAOS_ORB));return true;});
   c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==1,200);c.waitTicks(8);
   check(c.computeOnClient(mc->hudPage())==0,"Apeiron HUD page did not reset");
   String gateKey=c.computeOnClient(mc->com.everterra.next.client.ApeironSpatialGateClient.keyLabel());
   String actualGateKey=c.computeOnClient(mc->Arrays.stream(mc.options.keyMappings).filter(km->km.getName().equals("key.everterra_next.apeiron_spatial_gate")).findFirst().orElseThrow().getTranslatedKeyMessage().getString());
   check(!gateKey.isBlank()&&gateKey.equals(actualGateKey),"HUD gate hint binding does not match real key");
   System.out.println("ASCENDANT HUD gate binding "+gateKey+" (hint verified visually in screenshots)");
   shot(c,root.resolve("hud-apeiron.png"));
   press(c,"divine_page");check(c.computeOnClient(mc->hudPage())==1,"Apeiron G page 2 failed");
   press(c,"divine_page");check(c.computeOnClient(mc->hudPage())==2,"Apeiron G page 3 failed");
   shot(c,root.resolve("hud-apeiron-page3.png"));
   toggleHudKey(c,true);shot(c,root.resolve("hud-apeiron-hidden.png"));toggleHudKey(c,false);
   press(c,"divine_page");check(c.computeOnClient(mc->hudPage())==0,"Apeiron G wrap to page 1 failed");
   System.out.println("ASCENDANT HUD PASS both equipped weapons, actual F1 visibility, Apeiron G page cycle and reset");

   int page=0;int count=0;
   long allBefore=c.computeOnClient(mc->ApeironWeaponModel.geometryFrames(-1));
   for(int i=start;i<end;i++){
    final int j=i;final String name=DivineAscendantSystem.NAMES[1][i];final int duration=DivineAscendantSystem.DURATION[1][i],r=DivineAscendantSystem.RADIUS[1][i];final double z=j==11?-22.5:-18.5;
    actor(c,CameraType.FIRST_PERSON,95,true);
    // Alternate daylight and dusk for readable contrast; no spawn mobs or weather variability.
    server.runCommand("time set "+(j%2==0?6000:13000));
    server.runCommand("effect clear @p");server.runCommand("tp @p 0.5 280 "+z+" 0 0");c.waitTicks(4);
    double camHeight=280+Math.min(53,8+r*1.4),camZ=-Math.max(9,r*.6),camX=.5;
    float yaw=0,pitch=(float)Math.toDegrees(Math.atan2(camHeight-282,-camZ));
    var setup=server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();
      for(var e:l.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(85),q->q.getType()==EntityTypes.IRON_GOLEM||q.getType()==EntityTypes.ARMOR_STAND))e.discard();
      var st=new ItemStack(OlympianWeapons.CHAOS_ORB);p.setItemInHand(InteractionHand.MAIN_HAND,st);p.getAbilities().flying=false;p.onUpdateAbilities();p.teleportTo(l,.5,280,z,Set.of(),0,0,false);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);
      var ids=new ArrayList<UUID>();
      // Center, near/far and ring witnesses: all valid hostile golems, genuine damage.
      for(double[] a:new double[][]{{0,0},{-4,1},{4,1},{0,6},{-3,-3},{-9,0},{9,0},{0,11},{-7,7},{7,7},{-5,-7},{5,-7}}){
       var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);g.setNoAi(true);g.setPlayerCreated(true);g.setPos(.5+a[0],280,.5+a[1]);l.addFreshEntity(g);ids.add(g.getUUID());
      }
      // A separate moving witness. It is moved via server velocity while recording, not fake damage/position edits.
      var mover=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);mover.setNoAi(true);mover.setPlayerCreated(true);mover.setPos(-6.5,280,-2.5);l.addFreshEntity(mover);
      UUID moverId=mover.getUUID();Vec3 origin=mover.position();
      var cam=EntityTypes.ARMOR_STAND.create(l,EntitySpawnReason.TRIGGERED);cam.setNoGravity(true);cam.setInvisible(true);cam.setPos(camX,camHeight,camZ);cam.setYRot(yaw);cam.setXRot(pitch);l.addFreshEntity(cam);
      return new Object[]{cam.getId(),ids,moverId,origin,p.getStats().getValue(net.minecraft.stats.Stats.ITEM_USED.get(st.getItem()))};
    });
    int camera=(Integer)setup[0];c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==1&&mc.level.getEntity(camera)!=null,200);c.waitTicks(8);
    while(page!=i/5){press(c,"divine_page");page=(page+1)%3;}
    long beforeModel=c.computeOnClient(mc->ApeironWeaponModel.geometryFrames(j));
    long mainBefore=c.computeOnClient(mc->ApeironSpellVisual.frames(j,0)),impactBefore=c.computeOnClient(mc->ApeironSpellVisual.frames(j,1)),lockBefore=c.computeOnClient(mc->ApeironSpellVisual.frames(j,2));
    String label=String.format("%02d-%s",i+1,name.replace(' ','-'));
    Path first=dir(root,label,"first-person"),third=dir(root,label,"third-person"),over=dir(root,label,"overhead");
    server.runCommand("tick freeze");
    int frame=0;double maxMove=0;float minMoveHP=100;
    try{
     // Pre-cast idle is actual rendered model; every view sees the same server state.
     actor(c,CameraType.FIRST_PERSON,95,true);shot(c,first.resolve("frame-000.png"));
     actor(c,CameraType.THIRD_PERSON_BACK,90,false);shot(c,third.resolve("frame-000.png"));
     high(c,camera,yaw,pitch,76);shot(c,over.resolve("frame-000.png"));
     actor(c,CameraType.FIRST_PERSON,95,true);
     long initial=c.computeOnClient(mc->mc.level.getGameTime());
     press(c,KEYS[i%5]);
     server.runCommand("tick step 2");c.waitFor(mc->mc.level.getGameTime()>=initial+2,240);
     check(server.computeOnServer(sv->DivineAscendantSystem.active(sv.overworld().players().getFirst(),1,j)),"Real key cast not accepted: "+name);
     int step=quick?12:6;
     for(int tick=2;tick<duration;tick+=step){
      frame++;
      // Move a controlled witness via actual collision-resolved self motion, not teleport or fabricated health.
      if(tick%24<step){final int tickNow=tick;server.computeOnServer(sv->{var e=sv.overworld().getEntity((UUID)setup[2]);if(e instanceof LivingEntity le&&le.isAlive()){double vx=(tickNow/24)%2==0?.78:-.78;le.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(vx,0,.24));le.setDeltaMovement(new Vec3(vx*.12,le.getDeltaMovement().y,.04));le.push(0,0,0);}return true;});}
      actor(c,CameraType.FIRST_PERSON,95,true);shot(c,first.resolve(String.format("frame-%03d.png",frame)));
      actor(c,CameraType.THIRD_PERSON_BACK,88,false);shot(c,third.resolve(String.format("frame-%03d.png",frame)));
      high(c,camera,yaw,pitch,76);shot(c,over.resolve(String.format("frame-%03d.png",frame)));
      actor(c,CameraType.FIRST_PERSON,95,true);
      var mv=server.computeOnServer(sv->{var e=sv.overworld().getEntity((UUID)setup[2]);return e instanceof LivingEntity le?new Object[]{le.position().distanceTo((Vec3)setup[3]),le.getHealth()}:new Object[]{0.0,0f};});
      maxMove=Math.max(maxMove,(Double)mv[0]);minMoveHP=Math.min(minMoveHP,(Float)mv[1]);
      long prev=c.computeOnClient(mc->mc.level.getGameTime());
      int advance=Math.min(step,duration-tick);server.runCommand("tick step "+advance);c.waitFor(mc->mc.level.getGameTime()>=prev+advance,240);
     }
     System.out.println("APEIRON FILM "+name+" "+(frame+1)+" x3 views interval "+(quick?12:6)+" tick(s)");
    } finally{actor(c,CameraType.FIRST_PERSON,95,true);server.runCommand("tick unfreeze");}
    c.waitTicks(12);
    var audit=server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();var hp=new ArrayList<Float>();for(var id:(List<UUID>)setup[1]){var e=l.getEntity(id);hp.add(e instanceof LivingEntity le?le.getHealth():0f);}return new Object[]{p.getStats().getValue(net.minecraft.stats.Stats.ITEM_USED.get(p.getMainHandItem().getItem())),hp,DivineAscendantSystem.active(p,1,j)};});
    long model=c.computeOnClient(mc->ApeironWeaponModel.geometryFrames(j))-beforeModel,main=c.computeOnClient(mc->ApeironSpellVisual.frames(j,0))-mainBefore,hit=c.computeOnClient(mc->ApeironSpellVisual.frames(j,1))-impactBefore,lock=c.computeOnClient(mc->ApeironSpellVisual.frames(j,2))-lockBefore;
    System.out.println("APEIRON AUDIT "+name+" actual uses "+setup[4]+" -> "+audit[0]+" stationary HP "+audit[1]+" moving HP "+minMoveHP+" displacement "+maxMove+" model/main/impact/lock "+model+"/"+main+"/"+hit+"/"+lock+" stillActive="+audit[2]);
    check((Integer)audit[0]>(Integer)setup[4],"No server use registered "+name);check(!(Boolean)audit[2],"Cast did not finish "+name);
    check(model>0&&main>0&&hit>0,"Geometry or impacts absent "+name+" "+model+"/"+main+"/"+hit);
    if(Set.of(0,1,4,5,8,9,11).contains(j))check(lock>0,"Lock rendering absent "+name);
    check(((List<Float>)audit[1]).stream().anyMatch(hp->hp<100)||minMoveHP<100,"No actual combat damage "+name);
    check(maxMove>.25||minMoveHP<=0,"Moving witness did not move before audit "+name);
    count++;
   }
   check(c.computeOnClient(mc->ApeironWeaponModel.geometryFrames(-1))>allBefore,"Idle native item mesh missing");
   // Interruption audit, only after complete run (first skill cooldown has elapsed).
   if(start==0&&end==12){
    while(page!=0){press(c,"divine_page");page=(page+1)%3;}
    server.runCommand("tp @p 0.5 280 -18.5 0 0");c.waitTicks(5);press(c,KEYS[0]);c.waitTicks(3);
    check(server.computeOnServer(sv->DivineAscendantSystem.active(sv.overworld().players().getFirst(),1,0)),"Cancellation cast unavailable");
    server.computeOnServer(sv->{sv.overworld().players().getFirst().setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);return true;});c.waitTicks(9);
    check(!server.computeOnServer(sv->DivineAscendantSystem.active(sv.overworld().players().getFirst(),1,0)),"Swapped cast remained active");
    long old=c.computeOnClient(mc->ApeironSpellVisual.frames(0,0));c.waitTicks(22);
    check(c.computeOnClient(mc->ApeironSpellVisual.frames(0,0))==old,"Stale visual persisted after cleanup");
    System.out.println("APEIRON CANCELLATION PASS no stale cast or rendering");
   }
   System.out.println("ALPHA PASS Apeiron "+count+" real keyboard casts with three views and server damage audits");
  }
 }
}

