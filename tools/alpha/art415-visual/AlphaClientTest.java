package everterra.alpha;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.InteractionHand;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public final class AlphaClientTest implements FabricClientGameTest {
 static void ck(boolean v,String m){if(!v)throw new IllegalStateException(m);}
 static void shot(ClientGameTestContext c,String name){
    var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),im->{try(im){im.writeToFile(Path.of(name));f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),200);f.join();
 }
 @Override public void runTest(ClientGameTestContext c){
   var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
   c.runOnClient(mc->{mc.options.renderDistance().set(3);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(35);mc.options.guiScale().set(3);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
   try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("EverTerra Art415 Visual QA");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
      var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,1600);c.waitTicks(12);
      c.runOnClient(mc->{
        try{
           int matched=0;
           for(String line:Files.readAllLines(Path.of("art415-hashes.tsv"))){
             var parts=line.split("\t");var id=Identifier.parse(parts[0]);var resource=mc.getResourceManager().getResource(id).orElseThrow(()->new IllegalStateException("missing "+id));
             try(var in=resource.open()){
                var hash=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(in.readAllBytes()));
                ck(hash.equals(parts[1]),"loaded asset mismatch "+id+" "+hash);
             }matched++;
           }
           ck(matched==129,"expected 129 assets, got "+matched);
           int states=0;
           for(String id:Files.readAllLines(Path.of("art415-ids.txt"))){
             var item=BuiltInRegistries.ITEM.getValue(Identifier.parse("everterra_next:"+id));ck(item!=null&&item!=net.minecraft.world.item.Items.AIR,"missing item "+id);
             for(var ctx:List.of(ItemDisplayContext.GUI,ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)){
               var state=new ItemStackRenderState();mc.getItemModelResolver().updateForLiving(state,new ItemStack(item),ctx,mc.player);
               ck(!state.isEmpty(),"empty model "+id+" "+ctx);var bb=state.getModelBoundingBox();ck(Double.isFinite(bb.getXsize()+bb.getYsize()+bb.getZsize()),"bad bounds "+id);states++;
             }
           }
           ck(states==195,"195 item-context states required, got "+states);
           System.out.println("ART415 NATIVE ASSETS PASS "+matched+" exact active asset hashes, "+states+" baked contexts");
        }catch(Exception e){throw new RuntimeException(e);}
      });
      for(String name:List.of("materials","accessories","boss_rituals")){
        c.runOnClient(mc->{var tab=BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.parse("everterra_next:"+name));var screen=new CreativeModeInventoryScreen(mc.player,mc.player.connection.enabledFeatures(),true);mc.gui.setScreen(screen);var api=(net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen)screen;api.setSelectedTab(tab);ck(api.getSelectedTab()==tab,"tab "+name);});
        c.waitTicks(12);shot(c,"art415-"+name+".png");c.runOnClient(mc->mc.gui.setScreen(null));
      }
      server.runCommand("fill -8 89 -8 8 89 8 minecraft:smooth_stone");server.runCommand("tp @p 0.5 90 0.5 0 0");c.waitTicks(20);
      for(String id:List.of("adamant_ingot","stormshard","abyssal_pearl","sovereign_signet","pandoras_pithos","norn_compass")){
         server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("everterra_next:"+id))));return true;});
         c.waitTicks(18);shot(c,"art415-held-"+id+".png");
      }
      System.out.println("ART415 NATIVE VISUAL PASS 3 real creative tabs and 6 held examples");
   }
 }
}
