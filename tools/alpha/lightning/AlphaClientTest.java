package everterra.alpha;
import com.everterra.next.mining.*;
import eu.pb4.trinkets.api.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;

public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean b,String reason){if(!b)throw new IllegalStateException(reason);}
 static void shot(ClientGameTestContext c,Path p){c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(p);}catch(Exception e){throw new RuntimeException(e);}}));}
 static boolean[] styles(net.minecraft.client.Minecraft mc){
  boolean[] found=new boolean[2];for(Entity e:mc.level.entitiesForRendering())if(e instanceof LightningBolt l)found[((LightningStyle)l).everterra$isArcane()?1:0]=true;return found;
 }
 public void runTest(ClientGameTestContext client){
  Path root=client.computeOnClient(mc->mc.gameDirectory.toPath());try{Files.createDirectories(root.resolve("frames"));}catch(Exception e){throw new RuntimeException(e);}
  var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
  client.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(50);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Lightning visual test");settings.setSeed("2840588629480085028");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();client.waitFor(mc->mc.player!=null&&mc.level!=null,1200);client.waitTicks(30);
   server.runCommand("fill -24 109 -5 24 109 53 minecraft:deepslate_tiles");
   server.runCommand("tp @p 0.5 110 0.5 0 -22");
   server.runCommand("weather clear 100000");server.runCommand("time set 18000");
   client.waitTicks(24);
   boolean natural=false,arcane=false;
   int frame=0;
   for(int rep=0;rep<3;rep++){
    server.computeOnServer(s->{var l=s.overworld();var b=EntityTypes.LIGHTNING_BOLT.create(l,EntitySpawnReason.TRIGGERED);check(!((LightningStyle)b).everterra$isArcane(),"vanilla defaults arcane");b.snapTo(new Vec3(9.5,110,35.5));l.addFreshEntity(b);check(StormveinWorld.summon(l,null,new Vec3(-9.5,110,35.5)),"arcane summon");return true;});
    for(int i=0;i<12;i++){
      client.waitTicks(1);boolean[] found=client.computeOnClient(AlphaClientTest::styles);natural|=found[0];arcane|=found[1];
      shot(client,root.resolve("frames").resolve(String.format("frame-%04d.png",frame++)));
    }
    client.waitTicks(18);
   }
   check(natural&&arcane,"both lightning sources not received by client");System.out.println("LIGHTNING PASS vanilla vs arcane synced to actual client");
   server.runCommand("time set 6000");server.runCommand("tp @p 0.5 110 0.5 0 0");client.runOnClient(mc->mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));client.waitTicks(12);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var slot=TrinketsApi.getAttachment(p).getSlotAccess("chest/necklace",0);check(slot.set(new ItemStack(NephriteCraftingWorld.THUNDER_PENDANT)),"equip talisman");var b=EntityTypes.LIGHTNING_BOLT.create(l,EntitySpawnReason.TRIGGERED);b.snapTo(p.position());l.addFreshEntity(b);return true;});
   client.waitTicks(24);
   long first=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var item=HeavenstormWorld.equipped(p);var counts=HeavenstormWorld.chargeTypes(item,l.getGameTime());check(counts[0]==1&&counts[1]==0,"natural charge");return HeavenstormWorld.active(item,l.getGameTime())[0];});
   server.runCommand("fill -3 110 -3 3 113 3 minecraft:air replace minecraft:fire");server.computeOnServer(s->{s.overworld().players().getFirst().clearFire();return true;});client.waitTicks(12); check(client.computeOnClient(mc->((LightningAuraCarrier)mc.player).everterra$auraCounts())==1,"natural aura client sync");for(int i=0;i<6;i++){client.waitTicks(2);shot(client,root.resolve("natural-aura-"+i+".png"));}
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();check(StormveinWorld.summon(l,p,p.position()),"arcane player strike");return true;});
   client.waitTicks(28);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var item=HeavenstormWorld.equipped(p);var counts=HeavenstormWorld.chargeTypes(item,l.getGameTime());check(counts[0]==1&&counts[1]==1,"mixed charge "+java.util.Arrays.toString(counts));long decay=HeavenstormWorld.active(item,l.getGameTime())[0];var later=HeavenstormWorld.chargeTypes(item,decay);check(later[0]==0&&later[1]==1,"independent expiry");check(HeavenstormWorld.active(item,l.getGameTime()+HeavenstormWorld.MAX_DECAY_TICKS+5).length==0,"both expire");System.out.println("LIGHTNING PASS actual natural+arcane absorption and independent expiry");return true;});
   server.runCommand("fill -3 110 -3 3 113 3 minecraft:air replace minecraft:fire");server.computeOnServer(s->{s.overworld().players().getFirst().clearFire();return true;});client.waitTicks(12); check(client.computeOnClient(mc->((LightningAuraCarrier)mc.player).everterra$auraCounts())==17,"mixed aura client sync");for(int i=0;i<12;i++){client.waitTicks(2);shot(client,root.resolve("mixed-aura-"+i+".png"));}
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var item=HeavenstormWorld.equipped(p);for(int i=0;i<9;i++){var b=EntityTypes.LIGHTNING_BOLT.create(l,EntitySpawnReason.TRIGGERED);((LightningStyle)b).everterra$setArcane(true);p.thunderHit(l,b);}var counts=HeavenstormWorld.chargeTypes(item,l.getGameTime());check(counts[0]==0&&counts[1]==10,"cap replaces oldest source "+java.util.Arrays.toString(counts));System.out.println("LIGHTNING PASS charge cap preserves type alignment");return true;});
   System.out.println("ALPHA PASS lightning");
  }
 }
}