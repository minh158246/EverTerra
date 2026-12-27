package everterra.alpha;

import eu.pb4.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Native wear-render smoke test. Captures baseline and each piece; never uses
 * an inventory fake or direct renderer invocation. All trinkets synchronized
 * by the installed Trinkets runtime. */
public final class AlphaClientTest implements FabricClientGameTest {
    record Wear(String slot,String id){}
    static final List<Wear> WORN=List.of(
      new Wear("chest/necklace","jade_pendant"),new Wear("chest/necklace","thunder_pendant"),
      new Wear("hand/ring","jade_ring"),new Wear("offhand/ring","frostcore_ring"),
      new Wear("hand/bracelet","jade_bracelet"),new Wear("chest/cape","aegis_mantle"),
      new Wear("hand/ring","sovereign_signet"),new Wear("offhand/ring","harvest_ring"),
      new Wear("hand/glove","forgeheart_gauntlet"),new Wear("legs/belt","cestus_of_desire"),
      new Wear("chest/charm","hearthbound_charm"));
    static List<String> slots=WORN.stream().map(Wear::slot).distinct().toList();
    static Item item(String id){return BuiltInRegistries.ITEM.getValue(Identifier.parse("everterra_next:"+id));}
    static void check(boolean condition,String reason){if(!condition)throw new IllegalStateException(reason);}
    static void shot(ClientGameTestContext c,Path path){
      var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(path);f.complete(null);}catch(Exception ex){f.completeExceptionally(ex);}}));
      c.waitFor(mc->f.isDone(),200);f.join();
    }
    static void view(ClientGameTestContext c,CameraType camera){c.runOnClient(mc->{mc.options.setCameraType(camera);mc.player.setXRot(0);});c.waitTicks(7);}
    static void replace(TestServerContext server,Collection<Wear> set){
      server.computeOnServer(s->{var p=s.overworld().players().getFirst();var a=TrinketsApi.getAttachment(p);
        for(var slot:slots){var access=a.getSlotAccess(slot,0);check(access.isValid(),"Missing slot "+slot);check(access.set(ItemStack.EMPTY),"Clear "+slot);}
        for(var w:set){var access=a.getSlotAccess(w.slot,0);var stack=new ItemStack(item(w.id));check(access.slotType().validatorCheck(stack,access,p),"Rejected "+w.id);check(access.set(stack),"Equip failed "+w.id);}
        return true;});
    }
    static void sync(ClientGameTestContext c,Collection<Wear> set){c.waitTicks(12);c.runOnClient(mc->{var a=TrinketsApi.getAttachment(mc.player);for(String slot:slots){var target=set.stream().filter(w->w.slot.equals(slot)).findFirst();var stack=a.getSlotAccess(slot,0).get();check(target.isPresent()?stack.is(item(target.get().id)):stack.isEmpty(),"Client wear sync: "+slot);}});}
    public void runTest(ClientGameTestContext c){
      var dir=c.computeOnClient(mc->mc.gameDirectory.toPath()).resolve("wear97-film");
      try{Files.createDirectories(dir);}catch(Exception e){throw new RuntimeException(e);}
      var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
      c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(35);mc.options.fov().set(35);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
      try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Wear97 actual native test");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
        var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);c.waitTicks(15);
        server.runCommand("time set 6000");server.runCommand("weather clear");server.runCommand("gamerule minecraft:spawn_mobs false");server.runCommand("gamerule minecraft:advance_time false");
        server.runCommand("tp @p 0.5 280 -12.5 0 0");c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getY()-280)<2&&mc.level.hasChunk(0,-1),1200);c.waitTicks(15);
        server.runCommand("fill -32 279 -40 32 279 40 minecraft:polished_deepslate");c.waitTicks(15);
        server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();p.teleportTo(l,.5,280,-12.5,Set.of(),0f,0f,false);p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.getAbilities().flying=false;p.onUpdateAbilities();return true;});c.waitTicks(20);
        replace(server,List.of());sync(c,List.of());view(c,CameraType.THIRD_PERSON_FRONT);shot(c,dir.resolve("bare-front.png"));view(c,CameraType.THIRD_PERSON_BACK);shot(c,dir.resolve("bare-back.png"));
        for(var w:WORN){
          replace(server,List.of(w));sync(c,List.of(w));view(c,w.id.equals("aegis_mantle")?CameraType.THIRD_PERSON_BACK:CameraType.THIRD_PERSON_FRONT);shot(c,dir.resolve(w.id+".png"));
          System.out.println("WEAR97 NATIVE SYNC AND CAPTURE "+w.id+" "+w.slot);
        }
        // The native hand aliases must work with both ring slots.
        var alternate=List.of(new Wear("offhand/ring","jade_ring"),new Wear("hand/ring","frostcore_ring"));
        replace(server,alternate);sync(c,alternate);view(c,CameraType.THIRD_PERSON_FRONT);shot(c,dir.resolve("alternate-rings.png"));
        var all=List.of(new Wear("chest/necklace","thunder_pendant"),new Wear("hand/bracelet","jade_bracelet"),
           new Wear("chest/cape","aegis_mantle"),new Wear("hand/ring","sovereign_signet"),new Wear("offhand/ring","harvest_ring"),
           new Wear("hand/glove","forgeheart_gauntlet"),new Wear("legs/belt","cestus_of_desire"),new Wear("chest/charm","hearthbound_charm"));
        replace(server,all);sync(c,all);c.runOnClient(mc->mc.options.fov().set(46));view(c,CameraType.THIRD_PERSON_FRONT);shot(c,dir.resolve("all-front.png"));
        view(c,CameraType.THIRD_PERSON_BACK);shot(c,dir.resolve("all-back.png"));
        view(c,CameraType.FIRST_PERSON);shot(c,dir.resolve("all-first-person.png"));
        server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(item("owlcrest_helm")));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(item("warborn_plate")));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(item("divine_forged_greaves")));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(item("talaria")));return true;});
        c.waitTicks(24);view(c,CameraType.THIRD_PERSON_FRONT);shot(c,dir.resolve("all-armor-front.png"));view(c,CameraType.THIRD_PERSON_BACK);shot(c,dir.resolve("all-armor-back.png"));
        replace(server,List.of());sync(c,List.of());view(c,CameraType.THIRD_PERSON_FRONT);shot(c,dir.resolve("armor-only-front.png"));view(c,CameraType.THIRD_PERSON_BACK);shot(c,dir.resolve("armor-only-back.png"));
        // Native inventory capture in Survival, after the stable platform is loaded.
        server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();check(p.getY()>277&&p.getY()<282,"Player not grounded in test arena");p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.resetFallDistance();return true;});
        server.runCommand("effect give @p minecraft:resistance 90 4 true");server.runCommand("gamemode survival @p");c.waitTicks(10);
        // Native inventory capture for all 49 remastered materials/accessories.
        String[] regional={"jade_pendant","thunder_pendant","jade_ring","frostcore_ring","jade_bracelet","jade_bowl","jade_seal","raw_nephrite","polished_nephrite","stormshard","cloudjade_shard","tideward_pearl","longevity_elixir","penglai_seal","fangzhang_seal","yingzhou_seal","copper_concentrate"};
        String[] materials={"adamant_ingot","aether_crystal","ananke_emblem","aphrodite_emblem","apollo_emblem","ares_emblem","artemis_emblem","athena_emblem","chaos_core","clockwork_shard","collapsed_star","dawn_seal","demeter_emblem","dionysus_emblem","divine_ichor","hades_seal","hephaestus_emblem","hera_emblem","hermes_emblem","hestia_emblem","oath_seal","origin_glass","origin_sigil","pandora_emblem","poseidon_seal","tide_seal","titan_alloy","titan_heart","titan_writ","titans_witness","void_germ","zeus_seal"};
        for(var group:List.of(regional,materials)){
          server.computeOnServer(s->{var p=s.overworld().players().getFirst();for(int i=0;i<36;i++)p.getInventory().setItem(i,i<group.length?new ItemStack(item(group[i])):ItemStack.EMPTY);return true;});
          c.waitTicks(12);
          c.runOnClient(mc->{for(int i=0;i<group.length;i++)check(mc.player.getInventory().getItem(i).is(item(group[i])),"Inventory not synchronized "+group[i]);mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));});
          c.waitTicks(10);shot(c,dir.resolve(group.length==17?"regional-inventory.png":"olympus-inventory.png"));c.runOnClient(mc->mc.gui.setScreen(null));c.waitTicks(5);
          System.out.println("WEAR97 INVENTORY CAPTURE "+group.length+" remastered items");
        }
        view(c,CameraType.FIRST_PERSON);
        for(String id:List.of("jade_pendant","jade_bowl","tideward_pearl","longevity_elixir","athena_emblem","chaos_core","titan_writ","origin_sigil")){
          server.computeOnServer(s->{s.overworld().players().getFirst().setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item(id)));return true;});
          c.waitFor(mc->mc.player.getMainHandItem().is(item(id)),200);c.waitTicks(18);shot(c,dir.resolve("held-"+id+".png"));
        }
        System.out.println("ALPHA PASS WEAR97 all 11 pieces, alternate ring hands, 8 simultaneous slots, armor overlay and unequip");
      }
    }
}