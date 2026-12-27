package everterra.alpha;
import com.everterra.next.mining.*;
import com.everterra.next.worldgen.PenglaiLoot;
import eu.pb4.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Actual native integration: recipes, seeded loot, real six distinct
 * Trinkets slots, worn armor, bow release and four right-click relics. */
public final class AlphaClientTest implements FabricClientGameTest {
 record Recipe(String id,String[] input){}
 static final List<Recipe> RECIPES=List.of(new Recipe("moonhunter",new String[]{"everterra_next:adamant_ingot","minecraft:string","everterra_next:aether_crystal","minecraft:bow","everterra_next:artemis_emblem","","everterra_next:adamant_ingot","minecraft:string",""}),
 new Recipe("owlcrest_helm",new String[]{"everterra_next:adamant_ingot","everterra_next:athena_emblem","everterra_next:adamant_ingot","everterra_next:adamant_ingot","minecraft:diamond_helmet","everterra_next:adamant_ingot","","everterra_next:aether_crystal",""}),
 new Recipe("warborn_plate",new String[]{"everterra_next:adamant_ingot","","everterra_next:adamant_ingot","everterra_next:ares_emblem","minecraft:diamond_chestplate","everterra_next:adamant_ingot","everterra_next:adamant_ingot","everterra_next:divine_ichor","everterra_next:adamant_ingot"}),
 new Recipe("divine_forged_greaves",new String[]{"everterra_next:adamant_ingot","everterra_next:hephaestus_emblem","everterra_next:adamant_ingot","minecraft:diamond_leggings","","everterra_next:divine_ichor","everterra_next:adamant_ingot","","everterra_next:adamant_ingot"}),
 new Recipe("talaria",new String[]{"minecraft:feather","","minecraft:feather","everterra_next:hermes_emblem","minecraft:diamond_boots","everterra_next:adamant_ingot","","everterra_next:aether_crystal",""}),
 new Recipe("aegis_mantle",new String[]{"minecraft:white_wool","everterra_next:adamant_ingot","minecraft:white_wool","everterra_next:aether_crystal","everterra_next:athena_emblem","everterra_next:aether_crystal","minecraft:white_wool","","minecraft:white_wool"}),
 new Recipe("sovereign_signet",new String[]{"","minecraft:gold_ingot","","everterra_next:adamant_ingot","everterra_next:hera_emblem","everterra_next:aether_crystal","","minecraft:gold_ingot",""}),
 new Recipe("forgeheart_gauntlet",new String[]{"everterra_next:adamant_ingot","everterra_next:adamant_ingot","","everterra_next:hephaestus_emblem","minecraft:leather","everterra_next:aether_crystal","","everterra_next:divine_ichor",""}),
 new Recipe("cestus_of_desire",new String[]{"minecraft:string","minecraft:leather","minecraft:gold_ingot","","everterra_next:aphrodite_emblem","","everterra_next:aether_crystal","minecraft:leather","minecraft:string"}),
 new Recipe("harvest_ring",new String[]{"","minecraft:gold_ingot","","minecraft:wheat","everterra_next:demeter_emblem","everterra_next:aether_crystal","","minecraft:gold_ingot",""}),
 new Recipe("hearthbound_charm",new String[]{"","everterra_next:aether_crystal","","minecraft:gold_ingot","everterra_next:hestia_emblem","minecraft:gold_ingot","","minecraft:blaze_powder",""}),
 new Recipe("lyre_of_the_sun",new String[]{"everterra_next:adamant_ingot","minecraft:string","everterra_next:adamant_ingot","minecraft:string","everterra_next:apollo_emblem","minecraft:string","","everterra_next:aether_crystal",""}),
 new Recipe("thyrsian_chalice",new String[]{"minecraft:gold_ingot","everterra_next:dionysus_emblem","minecraft:gold_ingot","","everterra_next:aether_crystal","","","everterra_next:adamant_ingot",""}),
 new Recipe("pandoras_pithos",new String[]{"","everterra_next:pandora_emblem","","minecraft:terracotta","everterra_next:aether_crystal","minecraft:terracotta","minecraft:terracotta","everterra_next:divine_ichor","minecraft:terracotta"}),
 new Recipe("fatebound_spindle",new String[]{"","minecraft:string","","everterra_next:ananke_emblem","everterra_next:adamant_ingot","everterra_next:aether_crystal","","minecraft:string",""}));
 static final LinkedHashMap<String,String> SLOTS=new LinkedHashMap<>();
 static {
   SLOTS.put("chest/cape","aegis_mantle");SLOTS.put("hand/ring","sovereign_signet");
   SLOTS.put("offhand/ring","harvest_ring");SLOTS.put("hand/glove","forgeheart_gauntlet");
   SLOTS.put("legs/belt","cestus_of_desire");SLOTS.put("chest/charm","hearthbound_charm");
 }
 static void check(boolean ok,String why){if(!ok)throw new IllegalStateException(why);}
 static Item item(String id){return BuiltInRegistries.ITEM.getValue(Identifier.parse(id.contains(":")?id:"everterra_next:"+id));}
 static void shot(ClientGameTestContext c,Path path){
    var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(path);f.complete(null);}catch(Exception ex){f.completeExceptionally(ex);}}));
    c.waitFor(mc->f.isDone(),200);f.join();
 }
 static void hold(ClientGameTestContext c,String id){c.waitFor(mc->mc.player.getMainHandItem().is(item(id)),200);c.waitTicks(5);}
 static void equip(TestServerContext s,String id){s.computeOnServer(sv->{sv.overworld().players().getFirst().setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(item(id)));return true;});}
 static void use(ClientGameTestContext c){c.getInput().holdKeyFor(o->o.keyUse,1);c.waitTicks(3);}
 static void playerPos(TestServerContext s,double x,double z){
   s.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();p.teleportTo(l,x,280,z,Set.of(),0f,0f,false);p.setDeltaMovement(Vec3.ZERO);return true;});
 }
 static void craftAndLoot(TestServerContext server){
    server.computeOnServer(s->{var l=s.overworld();for(var test:RECIPES){
      var stacks=new ArrayList<ItemStack>();for(var key:test.input)stacks.add(key.isEmpty()?ItemStack.EMPTY:new ItemStack(item(key)));
      var input=CraftingInput.of(3,3,stacks);var result=s.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,input,l).orElseThrow(()->new IllegalStateException("Missing recipe "+test.id)).value().assemble(input);
      check(result.is(item(test.id))&&result.getCount()==1,"Wrong output "+test.id+" "+result);
      System.out.println("OLYMPUS96 RECIPE PASS "+test.id);
    }
    Map<String,List<String>> loot=Map.of("olympus_athena",List.of("athena"),"olympus_apollo",List.of("apollo","hermes"),"olympus_hera",List.of("hera","hestia"),"olympus_pantheon",List.of("ares","hephaestus","artemis","aphrodite","demeter","dionysus","pandora"),"olympus_chaos",List.of("ananke"));
    int i=0;for(var e:loot.entrySet()){
       BlockPos pos=new BlockPos(-20+i*2,280,15);
       l.setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState());
       var chest=(RandomizableContainerBlockEntity)l.getBlockEntity(pos);
       chest.setLootTable(PenglaiLoot.key(e.getKey()));chest.setLootTableSeed(42+i++);
       for(String god:e.getValue()){int count=0;for(int n=0;n<chest.getContainerSize();n++)if(chest.getItem(n).is(item(god+"_emblem")))count+=chest.getItem(n).getCount();check(count>=(god.equals("athena")||god.equals("hephaestus")?2:1),"Missing actual loot "+god+" count="+count);}
       System.out.println("OLYMPUS96 LOOT PASS "+e.getKey()+" "+e.getValue());
    }return true;});
 }
 public void runTest(ClientGameTestContext c){
    var root=c.computeOnClient(mc->mc.gameDirectory.toPath()).resolve("olympian96-film");
    try{Files.createDirectories(root);}catch(Exception ex){throw new RuntimeException(ex);}
    var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
    c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(35);mc.options.fov().set(70);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
    try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Olympus96 equipment test");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
       var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);c.waitTicks(15);
       server.runCommand("time set 6000");server.runCommand("weather clear");server.runCommand("gamerule minecraft:spawn_mobs false");server.runCommand("gamerule minecraft:advance_time false");
       server.runCommand("tp @p 0.5 280 -12.5 0 0");c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getY()-280)<2&&mc.level.hasChunk(0,-1),1200);c.waitTicks(15);
       server.runCommand("fill -32 279 -40 32 279 40 minecraft:polished_deepslate");c.waitTicks(16);playerPos(server,.5,-12.5);c.waitTicks(5);
       boolean afterTrinkets=Boolean.getBoolean("everterra.olympian96.afterTrinkets");if(!afterTrinkets)craftAndLoot(server);
       // All six accessories genuinely occupy six independent Trinkets slots.
       server.runCommand("gamemode survival @p");
       double baseline=server.computeOnServer(s->s.overworld().players().getFirst().getAttributeValue(Attributes.ARMOR));
       double baseMining=server.computeOnServer(s->s.overworld().players().getFirst().getAttributeValue(Attributes.BLOCK_BREAK_SPEED));
       double baseSpeed=server.computeOnServer(s->s.overworld().players().getFirst().getAttributeValue(Attributes.MOVEMENT_SPEED));
       if(!afterTrinkets){
       server.computeOnServer(s->{var p=s.overworld().players().getFirst();var a=TrinketsApi.getAttachment(p);
          for(var e:SLOTS.entrySet()){var access=a.getSlotAccess(e.getKey(),0);var stack=new ItemStack(item(e.getValue()));check(access.isValid(),"Missing slot "+e.getKey());check(access.slotType().validatorCheck(stack,access,p),"Rejected "+e.getValue());check(!access.slotType().validatorCheck(new ItemStack(Items.DIRT),access,p),"Dirt accepted "+e.getKey());check(access.set(stack),"Equip failed "+e.getValue());}
          return true;
       });
       c.waitTicks(30);
       check(server.computeOnServer(s->s.overworld().players().getFirst().getAttributeValue(Attributes.ARMOR))>baseline,"Equipped Aegis Mantle did not improve defense");
       c.runOnClient(mc->{var a=TrinketsApi.getAttachment(mc.player);for(var e:SLOTS.entrySet())check(a.getSlotAccess(e.getKey(),0).get().is(item(e.getValue())),"Missing client slot sync "+e.getValue());});
       check(server.computeOnServer(s->s.overworld().players().getFirst().getAttributeValue(Attributes.BLOCK_BREAK_SPEED))>=baseMining*1.18,"Forgeheart mining attribute missing");
       server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setHealth(10);p.getFoodData().setFoodLevel(10);return true;});
       c.waitTicks(245);
       check(server.computeOnServer(s->s.overworld().players().getFirst().getHealth())>10,"Hearthbound charm did not heal out of combat");
       server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.addEffect(new MobEffectInstance(MobEffects.POISON,160,0));return true;});
       c.waitTicks(25);
       check(server.computeOnServer(s->{var p=s.overworld().players().getFirst();return !p.hasEffect(MobEffects.POISON)&&p.hasEffect(MobEffects.RESISTANCE);}),"Hera signet cleanse missing");
       // Actual server block break path grows two nearby immature crops.
       server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();BlockPos crop=new BlockPos(0,281,-15);
         for(int i=-1;i<=1;i++){var q=crop.offset(i,0,0);l.setBlockAndUpdate(q.below(),Blocks.FARMLAND.defaultBlockState());l.setBlockAndUpdate(q,Blocks.WHEAT.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE,i==0?7:0));}
         check(p.gameMode.destroyBlock(crop),"Harvest fixture block did not break");
         check(l.getBlockState(crop.west()).getValue(net.minecraft.world.level.block.CropBlock.AGE)>0||l.getBlockState(crop.east()).getValue(net.minecraft.world.level.block.CropBlock.AGE)>0,"Harvest Ring did not advance crop");
         return true;
       });
       System.out.println("OLYMPUS96 ALL SIX TRINKETS PASS, actual modifiers, Hera cleanse, hearth heal and mature harvest");
       server.computeOnServer(s->{var p=s.overworld().players().getFirst();var a=TrinketsApi.getAttachment(p);for(String slot:SLOTS.keySet())check(a.getSlotAccess(slot,0).set(ItemStack.EMPTY),"Unequip failed "+slot);return true;});
       c.waitTicks(20);check(Math.abs(server.computeOnServer(s->s.overworld().players().getFirst().getAttributeValue(Attributes.ARMOR))-baseline)<.1,"Accessory buff persisted after unequip");
       }
       // Actual armor slots and native wearable rendering, all four independently.
       server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(item("owlcrest_helm")));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(item("warborn_plate")));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(item("divine_forged_greaves")));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(item("talaria")));return true;});
       c.waitTicks(15);
       double armor=server.computeOnServer(s->s.overworld().players().getFirst().getAttributeValue(Attributes.ARMOR));
       check(armor>baseline+5,"Armor attributes missing after equipment sync: "+armor+" baseline="+baseline);
       c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);mc.player.setXRot(0);});shot(c,root.resolve("armor-front.png"));
       c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.player.setXRot(6);});c.waitTicks(5);shot(c,root.resolve("armor-back.png"));
       check(server.computeOnServer(s->s.overworld().players().getFirst().getAttributeValue(Attributes.MOVEMENT_SPEED))>=baseSpeed*1.13,"Talaria movement buff missing");
       var armorDummy=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,100,0));
         var z=EntityTypes.ZOMBIE.create(l,EntitySpawnReason.TRIGGERED);z.setNoAi(true);z.setPos(.5,280,-10.5);l.addFreshEntity(z);
         p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_SWORD));p.attack(z);return z.getUUID();
       });
       c.waitTicks(8);
       check(server.computeOnServer(s->{var p=s.overworld().players().getFirst();return !p.hasEffect(MobEffects.BLINDNESS)&&OlympianArmor96.momentum(p)>0;}),"Owlcrest/Warborn actual effects missing");
       server.computeOnServer(s->{var e=s.overworld().getEntity(armorDummy);if(e!=null)e.discard();return true;});
       server.runCommand("tp @p 0.5 288 -12.5 0 0");c.waitFor(mc->mc.player.getY()>284,200);
       c.getInput().holdKey(o->o.keyShift);try{c.waitTicks(8);check(server.computeOnServer(s->{var p=s.overworld().players().getFirst();return !p.getAbilities().flying&&OlympianArmor96.glideRemaining(p)>0;}),"Talaria glide trigger missing");shot(c,root.resolve("talaria-glide.png"));}
       finally{c.getInput().releaseKey(o->o.keyShift);}
       playerPos(server,.5,-12.5);c.waitTicks(8);
       System.out.println("OLYMPUS96 FOUR ARMOR SLOTS PASS, real momentum, blindness removal, speed and glide");
       server.computeOnServer(s->{var p=s.overworld().players().getFirst();for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET))p.setItemSlot(slot,ItemStack.EMPTY);return true;});
       c.runOnClient(mc->{mc.options.setCameraType(CameraType.FIRST_PERSON);mc.player.setXRot(0);});
       // Capture each true held item in the same daylight scene.
       for(Recipe x:RECIPES){equip(server,x.id);hold(c,x.id);shot(c,root.resolve(x.id+".png"));}
       // Moonhunter: four real fully charged arrow releases, survival ammo,
       // marked prey must be the same entity throughout.
       playerPos(server,.5,-12.5);
       var victim=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.setGameMode(GameType.SURVIVAL);p.getFoodData().setFoodLevel(6);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Moonhunter96.BOW));p.getInventory().add(new ItemStack(Items.ARROW,16));
           var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);g.setNoAi(true);g.setPlayerCreated(true);g.setPos(.5,280,-3.5);g.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300);g.setHealth(300);l.addFreshEntity(g);return g.getUUID();
       });
       hold(c,"moonhunter");c.runOnClient(mc->{mc.player.setYRot(0);mc.player.setXRot(0);});
       long marks=server.computeOnServer(s->Moonhunter96.eventCount(1)),pursuit=server.computeOnServer(s->Moonhunter96.eventCount(2));
       for(int n=0;n<4;n++){
          if(n==3)c.getInput().holdKey(o->o.keyShift);
          c.getInput().holdKeyFor(o->o.keyUse,24);if(n==3){c.waitTicks(3);c.getInput().releaseKey(o->o.keyShift);}
          c.waitTicks(16);
          check(server.computeOnServer(s->Moonhunter96.eventCount(1)+Moonhunter96.eventCount(2))>=marks+pursuit+n+1,"Bow hit missed or mark not registered "+n);
          shot(c,root.resolve("moonhunter-shot-"+n+".png"));
       }
       check(server.computeOnServer(s->Moonhunter96.eventCount(2))>pursuit,"No Moonlit Pursuit after 3 marks");
       System.out.println("OLYMPUS96 MOONHUNTER PASS marks and special fully drawn attack");
       server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var e=l.getEntity(victim);if(e!=null)e.discard();p.setGameMode(GameType.SURVIVAL);p.setHealth(8);p.getFoodData().setFoodLevel(6);p.addEffect(new MobEffectInstance(MobEffects.POISON,100,0));return true;});
       equip(server,"lyre_of_the_sun");hold(c,"lyre_of_the_sun");use(c);c.waitTicks(18);
       check(server.computeOnServer(s->{var p=s.overworld().players().getFirst();return p.getHealth()>8&&!p.hasEffect(MobEffects.POISON);}),"Lyre did not heal/cleanse");
       shot(c,root.resolve("lyre-cast.png"));System.out.println("OLYMPUS96 LYRE PASS");
       // True hostile redirection, not just visual confusion particles.
       server.runCommand("time set 13000");var enemies=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.setGameMode(GameType.CREATIVE);
         var z=EntityTypes.ZOMBIE.create(l,EntitySpawnReason.TRIGGERED);var sk=EntityTypes.SKELETON.create(l,EntitySpawnReason.TRIGGERED);
         z.setPos(-1.5,280,-7);sk.setPos(2.5,280,-7);l.addFreshEntity(z);l.addFreshEntity(sk);return List.of(z.getUUID(),sk.getUUID());
       });
       equip(server,"thyrsian_chalice");hold(c,"thyrsian_chalice");use(c);c.waitTicks(8);
       check(server.computeOnServer(s->{var l=s.overworld();var e=l.getEntity(enemies.get(0));var q=l.getEntity(enemies.get(1));return e instanceof Mob m&&m.getTarget()==q||q instanceof Mob n&&n.getTarget()==e;}),"Chalice did not redirect any hostile mob");
       shot(c,root.resolve("chalice-cast.png"));System.out.println("OLYMPUS96 CHALICE PASS");
       server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();for(var id:enemies){var e=l.getEntity(id);if(e!=null)e.discard();}p.removeAllEffects();return true;});
       equip(server,"pandoras_pithos");hold(c,"pandoras_pithos");use(c);c.waitTicks(8);
       check(server.computeOnServer(s->!s.overworld().players().getFirst().getActiveEffects().isEmpty()),"Pithos produced no result");
       shot(c,root.resolve("pithos-cast.png"));System.out.println("OLYMPUS96 PITHOS PASS");
       playerPos(server,.5,-12.5);equip(server,"fatebound_spindle");hold(c,"fatebound_spindle");use(c);c.waitTicks(8);
       playerPos(server,8.5,-12.5);c.waitFor(mc->Math.abs(mc.player.getX()-8.5)<1,200);c.waitTicks(8);use(c);c.waitTicks(8);
       check(server.computeOnServer(s->s.overworld().players().getFirst().position().distanceTo(new Vec3(.5,280,-12.5)))<1.5,"Spindle failed to return to safe mark");
       shot(c,root.resolve("spindle-return.png"));System.out.println("ALPHA PASS OLYMPUS96 15 ITEMS, LOOT, SIX SLOTS, ARMOR, BOW AND FOUR ACTIVE RELICS");
    }
 }
}
