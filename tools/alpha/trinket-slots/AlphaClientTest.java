package everterra.alpha;
import com.everterra.next.mining.NephriteCraftingWorld;
import eu.pb4.trinkets.api.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.item.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean b,String msg){if(!b)throw new IllegalStateException(msg);}
 public void runTest(ClientGameTestContext c){
  var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
  c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("EverTerra trinket slots");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
   c.waitFor(mc->mc.player!=null&&mc.level!=null,1200);c.waitTicks(25);
   var server=world.getServer();
   server.runCommand("gamemode survival @p");
   var expected=new LinkedHashMap<String,Item>();
   expected.put("chest/necklace",NephriteCraftingWorld.PENDANT);
   expected.put("hand/ring",NephriteCraftingWorld.RING);
   expected.put("offhand/ring",NephriteCraftingWorld.FROSTCORE_RING);
   expected.put("hand/bracelet",NephriteCraftingWorld.BRACELET);
   expected.put("chest/cape",Items.PAPER);
   expected.put("hand/glove",Items.LEATHER);
   expected.put("legs/belt",Items.LEAD);
   expected.put("chest/charm",Items.AMETHYST_SHARD);
   server.computeOnServer(s->{var p=s.overworld().players().getFirst();var a=TrinketsApi.getAttachment(p);
    for(var entry:expected.entrySet()){
     String key=entry.getKey();var i=a.getInventory(key);check(i!=null,key+" missing");check(i.getContainerSize()==1,key+" amount");var access=a.getSlotAccess(key,0);var stack=new ItemStack(entry.getValue());
     check(access.isValid(),key+" invalid access");check(access.slotType().validatorCheck(stack,access,p),key+" rejected tagged item");
     check(!access.slotType().validatorCheck(new ItemStack(Items.DIRT),access,p),key+" accepted unrelated dirt");
     check(access.set(stack),key+" equip failed");check(access.get().is(entry.getValue()),key+" wrongly equipped");System.out.println("SLOT PASS "+key+" validated + equipped");
    }
    return true;});
   c.waitTicks(30);
   c.runOnClient(mc->{var a=TrinketsApi.getAttachment(mc.player);for(var e:expected.entrySet()){var access=a.getSlotAccess(e.getKey(),0);check(access.isValid()&&access.get().is(e.getValue()),"client sync "+e.getKey());}mc.gui.setScreen(new InventoryScreen(mc.player));});
   c.waitTicks(20);
   var path=c.computeOnClient(mc->mc.gameDirectory.toPath().resolve("TRINKETS-EIGHT-SLOTS.png"));var f=new CompletableFuture<Void>();
   c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(path);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));
   c.waitFor(mc->f.isDone(),160);f.join();
   c.runOnClient(mc->mc.gui.setScreen(null));
   server.computeOnServer(s->{var p=s.overworld().players().getFirst();var a=TrinketsApi.getAttachment(p);for(String key:expected.keySet()){var access=a.getSlotAccess(key,0);check(access.set(ItemStack.EMPTY),key+" unequip");check(access.get().isEmpty(),key+" not empty");}return true;});
   System.out.println("ALPHA PASS trinket-slots: 8 independent slots, 8 correct accepts, 8 incorrect rejects, client sync, screenshot, unequip");
  }
 }
}