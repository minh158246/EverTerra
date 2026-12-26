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
 static final String[] IDS={"raw_nephrite","polished_nephrite","jade_pendant","jade_ring","jade_bracelet","jade_seal","jade_bowl","thunder_pendant","frostcore_ring","stormshard","thunder_decree"};
 public void runTest(ClientGameTestContext client){
  var root=client.computeOnClient(mc->mc.gameDirectory.toPath());
  var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
  client.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{
   settings.setName("EverTerra 3D relic gallery");settings.setSeed("2840588629480085028");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);
   settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());
  }).create()){
   var server=world.getServer();client.waitFor(mc->mc.player!=null&&mc.level!=null,1200);client.waitTicks(40);
   server.runCommand("fill -8 109 -8 8 109 8 minecraft:polished_deepslate");
   server.runCommand("fill -6 110 5 6 117 5 minecraft:deepslate_tiles");
   server.runCommand("fill -2 110 1 2 110 3 minecraft:smooth_stone");
   server.runCommand("weather clear 100000");server.runCommand("time set 6000");
   server.runCommand("tp @p 0.5 110 -2.5 0 -4");
   var handle=server.computeOnServer(s->{
    var l=s.overworld();var d=EntityTypes.ITEM_DISPLAY.create(l,EntitySpawnReason.TRIGGERED);d.setPos(.5,112.1,1.8);d.setItemTransform(ItemDisplayContext.FIXED);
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
   server.runCommand("item replace entity @p hotbar.0 with everterra_next:thunder_decree");
   server.runCommand("item replace entity @p hotbar.1 with everterra_next:jade_ring");
   client.waitTicks(20);shot(client,root,"skybreaker-in-hand");
   System.out.println("ALPHA PASS relic-models");
  }
 }
 static void shot(ClientGameTestContext client,Path root,String name){client.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(root.resolve(name+".png"));}catch(Exception e){throw new RuntimeException(e);}}));}
}
