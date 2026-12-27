package everterra.alpha;
import com.everterra.next.mining.Artemis98Moonfall;
import com.everterra.next.mining.Moonhunter96;
import com.everterra.next.client.Artemis98MoonfallVisual;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Independently runnable native moonfall acceptance fixture.
 * Direct cast API is intentional: root tests shared keybind/cooldown separately. */
public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean ok,String msg){if(!ok)throw new IllegalStateException(msg);}
 static void frame(ClientGameTestContext c,Path path){
   var f=new CompletableFuture<Void>();
   c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(path);f.complete(null);}catch(Exception ex){f.completeExceptionally(ex);}}));
   c.waitFor(mc->f.isDone(),240);f.join();
 }
 record Victims(List<UUID> hostile,UUID cow){}
 static Victims targets(TestServerContext s){return s.computeOnServer(sv->{var l=sv.overworld();var ids=new ArrayList<UUID>();
    for(double[] pos:new double[][]{{.5,280,5.5},{-2.5,280,6.5},{3.5,280,6.5}}){
      var z=EntityTypes.ZOMBIE.create(l,EntitySpawnReason.TRIGGERED);z.setNoAi(true);z.setPos(pos[0],pos[1],pos[2]);z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300);z.setHealth(300);l.addFreshEntity(z);ids.add(z.getUUID());
    }
    var cow=EntityTypes.COW.create(l,EntitySpawnReason.TRIGGERED);cow.setNoAi(true);cow.setPos(.5,280,7.5);l.addFreshEntity(cow);return new Victims(List.copyOf(ids),cow.getUUID());
 });}
 static void cleanup(TestServerContext s,Victims v){s.computeOnServer(sv->{var l=sv.overworld();for(UUID id:v.hostile){var e=l.getEntity(id);if(e!=null)e.discard();}var e=l.getEntity(v.cow);if(e!=null)e.discard();return true;});}
 static void cast(ClientGameTestContext c,TestServerContext s,Path root,boolean full){
    var victims=targets(s);c.waitTicks(6);
    String key=full?"full":"normal";
    long v0=Artemis98Moonfall.count("volley"),a0=Artemis98Moonfall.count("arrow"),h0=Artemis98Moonfall.count("final.hit"),i0=Artemis98Moonfall.count("final.impact"),w0=Artemis98Moonfall.count("warning"),e0=Artemis98Moonfall.count("cleanup");
    long born=s.computeOnServer(sv->{var p=sv.overworld().players().getFirst();p.setYRot(0);p.setXRot(0);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Moonhunter96.BOW));check(Artemis98Moonfall.cast(p,full),"R cast rejected "+key);return p.level().getGameTime();});
    Path dir=root.resolve(key);try{Files.createDirectories(dir);}catch(Exception ex){throw new RuntimeException(ex);}
    int idx=0;
    for(int step=0;step<=160;step+=4){
      for(int waiting=0;waiting<80;waiting++){
        if(s.computeOnServer(sv->sv.overworld().getGameTime())>=born+step)break;
        c.waitTicks(1);
      }
      if(Boolean.getBoolean("everterra.artemis98.moonfall.film"))frame(c,dir.resolve(String.format("frame-%04d.png",idx++)));
      else if(step%16==0)frame(c,dir.resolve(String.format("stage-%03d.png",step)));
      c.waitTicks(1);
    }
    c.waitTicks(15);
    check(Artemis98Moonfall.count("volley")-v0==(full?4:3),"Wrong volley count "+key);
    check(Artemis98Moonfall.count("arrow")-a0==(full?24:21),"Wrong arrow count "+key);
    check(Artemis98Moonfall.count("warning")-w0==1&&Artemis98Moonfall.count("final.impact")-i0==1,"Warning/final missing "+key);
    check(Artemis98Moonfall.count("final.hit")>h0,"No final hostile damage "+key);
    check(Artemis98Moonfall.count("cleanup")>e0,"Cast not cleaned "+key);
    check(s.computeOnServer(sv->{var e=sv.overworld().getEntity(victims.cow);return e instanceof LivingEntity le&&le.getHealth()==le.getMaxHealth();}),"Passive cow was harmed");
    check(s.computeOnServer(sv->{var l=sv.overworld();for(UUID id:victims.hostile){var e=l.getEntity(id);if(e instanceof LivingEntity h&&h.getHealth()<300)return true;}return false;}),"No actual hostile damage");
    System.out.println("ARTEMIS98 MOONFALL "+key+" PASS: "+(Artemis98Moonfall.count("volley")-v0)+" volleys, "+(Artemis98Moonfall.count("arrow")-a0)+" arrows, hostile final damage and nonhostile safety");
    cleanup(s,victims);
 }
 public void runTest(ClientGameTestContext c){
    var root=c.computeOnClient(mc->mc.gameDirectory.toPath()).resolve("artemis98-moonfall-film");
    try{Files.createDirectories(root);}catch(Exception ex){throw new RuntimeException(ex);}
    var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
    c.runOnClient(mc->{mc.options.renderDistance().set(6);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(35);mc.options.fov().set(75);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
    try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Artemis98 Moonfall");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
      var s=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);c.waitTicks(15);
      s.runCommand("time set 13000");s.runCommand("weather clear");s.runCommand("gamerule minecraft:spawn_mobs false");s.runCommand("gamerule minecraft:advance_time false");
      s.runCommand("tp @p 0.5 280 -12.5 0 0");c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getY()-280)<2&&mc.level.hasChunk(0,-1),1200);c.waitTicks(15);
      s.runCommand("fill -32 279 -40 32 279 40 minecraft:polished_deepslate");c.waitTicks(16);
      s.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();p.teleportTo(l,.5,280,-12.5,Set.of(),0f,0f,false);p.setDeltaMovement(Vec3.ZERO);p.getAbilities().flying=false;p.onUpdateAbilities();return true;});c.waitTicks(20);
      c.runOnClient(mc->{mc.options.setCameraType(CameraType.FIRST_PERSON);mc.player.setXRot(-20);mc.player.setYRot(0);});c.waitTicks(8);
      cast(c,s,root,false);
      cast(c,s,root,true);
      check(Artemis98MoonfallVisual.frames(0)>0&&Artemis98MoonfallVisual.frames(1)>0&&Artemis98MoonfallVisual.frames(2)>0&&Artemis98MoonfallVisual.frames(4)>0&&Artemis98MoonfallVisual.frames(6)>0,"Missing actual Moonfall render phase");
      System.out.println("ALPHA PASS ARTEMIS98 MOONFALL normal and full native");
    }
 }
}