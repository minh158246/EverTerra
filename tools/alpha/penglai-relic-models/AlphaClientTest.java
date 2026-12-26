package everterra.alpha;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.util.Brightness;
import com.mojang.math.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.nio.file.Path;

public final class AlphaClientTest implements FabricClientGameTest {
 static final String[] IDS={"penglai_seal","fangzhang_seal","yingzhou_seal","longevity_elixir","sanctuary_altar","tideward_pearl"};
 public void runTest(ClientGameTestContext client){
  var root=client.computeOnClient(mc->mc.gameDirectory.toPath());
  var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
  client.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{
   settings.setName("Penglai redesign gallery");settings.setSeed("2840588629480085028");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);
   settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());
  }).create()){
   var server=world.getServer();client.waitFor(mc->mc.player!=null&&mc.level!=null,1200);client.waitTicks(40);
   server.runCommand("fill -8 109 -8 8 109 8 minecraft:polished_deepslate");
   server.runCommand("fill -6 110 5 6 117 5 minecraft:deepslate_tiles");
   server.runCommand("fill -2 110 1 2 110 3 minecraft:smooth_stone");
   server.runCommand("weather clear 100000");server.runCommand("time set 6000");
   server.runCommand("tp @p 0.5 110 -2.5 0 -10");
   var handle=server.computeOnServer(s->{
    var l=s.overworld();var d=EntityTypes.ITEM_DISPLAY.create(l,EntitySpawnReason.TRIGGERED);d.setPos(.5,112.65,1.8);d.setItemTransform(ItemDisplayContext.FIXED);
    d.setTransformation(new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(3.5f),new Quaternionf()));
    d.setBrightnessOverride(new Brightness(15,15));l.addFreshEntity(d);return d.getUUID();
   });
   client.waitTicks(20);
   for(String id:IDS){
    server.computeOnServer(s->{
     var d=(Display.ItemDisplay)s.overworld().getEntity(handle);
     var item=BuiltInRegistries.ITEM.getValue(Identifier.parse("everterra_next:"+id));d.setItemStack(new ItemStack(item));
     d.setTransformation(new Transformation(new Vector3f(),new Quaternionf().rotateY((float)Math.toRadians(-12)),new Vector3f(3.5f),new Quaternionf()));
     return true;
    });
    client.waitTicks(12);shot(client,root,id+"-front");
    server.computeOnServer(s->{var d=(Display.ItemDisplay)s.overworld().getEntity(handle);d.setTransformation(new Transformation(new Vector3f(),new Quaternionf().rotateY((float)Math.toRadians(65)),new Vector3f(3.5f),new Quaternionf()));return true;});
    client.waitTicks(12);shot(client,root,id+"-side");
    System.out.println("MODEL PREVIEW "+id);
   }
   server.computeOnServer(s->{s.overworld().getEntity(handle).discard();return true;});
   server.runCommand("item replace entity @p hotbar.0 with everterra_next:longevity_elixir");
   server.runCommand("item replace entity @p hotbar.1 with everterra_next:penglai_seal");
   client.waitTicks(20);shot(client,root,"elixir-in-hand");
   server.runCommand("setblock -2 111 2 everterra_next:sanctuary_altar[island=0,natural=true]");
   server.runCommand("setblock 0 111 2 everterra_next:sanctuary_altar[island=1,natural=true]");
   server.runCommand("setblock 2 111 2 everterra_next:sanctuary_altar[island=2,natural=true]");
   server.runCommand("setblock 0 111 4 everterra_next:sanctuary_altar[island=0,natural=false]");
   server.runCommand("tp @p 0.5 112 -3.7 0 11");
   client.waitTicks(70);
   if(!client.computeOnClient(mc->com.everterra.next.client.PenglaiAuraVisuals.activeAltarCount()==3&&com.everterra.next.client.PenglaiAuraVisuals.activeHeldRing()))throw new IllegalStateException("Penglai aura missing natural altar or held ring");
   shot(client,root,"altar-in-world");
   server.runCommand("setblock 0 113 -4 minecraft:smooth_stone");
   server.runCommand("tp @p 0.5 114 -3.7 0 30");
   client.waitTicks(30);shot(client,root,"altar-ritual-rings");
   server.runCommand("time set 14000");
   client.waitTicks(35);shot(client,root,"altar-ritual-night");
   var original=client.computeOnClient(mc->mc.options.particles().get());
   client.runOnClient(mc->mc.options.particles().set(net.minecraft.server.level.ParticleStatus.MINIMAL));
   client.waitTicks(10);
   if(!client.computeOnClient(mc->com.everterra.next.client.PenglaiAuraVisuals.activeAltarCount()==0&&!com.everterra.next.client.PenglaiAuraVisuals.activeHeldRing()))throw new IllegalStateException("Minimal particles failed to disable Penglai aura");
   client.runOnClient(mc->mc.options.particles().set(original));
   System.out.println("PENGLAI AURA PASS 3 natural altars + held ring + minimal disabled + inert altar excluded");
   System.out.println("ALPHA PASS penglai-relic-models");
  }
 }
 static void shot(ClientGameTestContext client,Path root,String name){client.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(root.resolve(name+".png"));}catch(Exception e){throw new RuntimeException(e);}}));}
}




