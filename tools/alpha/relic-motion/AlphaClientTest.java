package everterra.alpha;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.util.Brightness;
import com.mojang.math.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.nio.file.Path;
import java.nio.file.Files;
public final class AlphaClientTest implements FabricClientGameTest {
 public void runTest(ClientGameTestContext client){
 var root=client.computeOnClient(mc->mc.gameDirectory.toPath());try{Files.createDirectories(root.resolve("motion"));}catch(Exception e){throw new RuntimeException(e);}
 var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
 client.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
 try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("3D motion inspection");settings.setSeed("2840588629480085028");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
 var server=world.getServer();client.waitFor(mc->mc.player!=null&&mc.level!=null,1200);client.waitTicks(35);
 server.runCommand("fill -8 109 -8 8 109 8 minecraft:polished_deepslate");server.runCommand("fill -6 110 5 6 117 5 minecraft:deepslate_tiles");server.runCommand("fill -2 110 1 2 110 3 minecraft:smooth_stone");server.runCommand("weather clear 100000");server.runCommand("time set 6000");server.runCommand("tp @p 0.5 110 -2.5 0 -4");
 var handle=server.computeOnServer(s->{var l=s.overworld();var d=EntityTypes.ITEM_DISPLAY.create(l,EntitySpawnReason.TRIGGERED);d.setPos(.5,112.1,1.8);d.setItemTransform(ItemDisplayContext.FIXED);d.setTransformation(new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(3.5f),new Quaternionf()));d.setBrightnessOverride(new Brightness(15,15));l.addFreshEntity(d);return d.getUUID();});
 String[] ids={"jade_bracelet","jade_bowl","thunder_decree"};int frame=0;
 for(String id:ids){
 server.computeOnServer(s->{var d=(Display.ItemDisplay)s.overworld().getEntity(handle);d.setItemStack(new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("everterra_next:"+id))));return true;});client.waitTicks(10);
 int count=id.equals("thunder_decree")?32:16;
 for(int i=0;i<count;i++){final float angle=(float)(2*Math.PI*i/count);server.computeOnServer(s->{var d=(Display.ItemDisplay)s.overworld().getEntity(handle);d.setTransformation(new Transformation(new Vector3f(),new Quaternionf().rotateY(angle),new Vector3f(3.5f),new Quaternionf()));return true;});client.waitTicks(2);Path path=root.resolve("motion").resolve(String.format("frame-%04d.png",frame++));client.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(path);}catch(Exception e){throw new RuntimeException(e);}}));}
 }
 System.out.println("ALPHA PASS relic-motion frames="+frame);
 }
 }
}
