package everterra.alpha;

import com.everterra.next.boss.*;
import com.everterra.next.mining.*;
import eu.pb4.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Flat isolated survival test. Calls real Zeus skill simulation, not the Heavenstorm charge helper. */
public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean b,String msg){if(!b)throw new IllegalStateException(msg);}
 public void runTest(ClientGameTestContext client){
  var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
  client.runOnClient(mc->{mc.options.renderDistance().set(4);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);});
  try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("EverTerra Heavenstorm Zeus");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();client.waitFor(mc->mc.player!=null&&mc.level!=null,1200);client.waitTicks(25);
   server.runCommand("fill -24 109 -24 24 109 24 minecraft:stone");
   server.runCommand("tp @p 0.5 110 0.5 0 0");server.runCommand("weather clear 100000");server.runCommand("time set 6000");server.runCommand("gamemode survival @p");
   client.waitTicks(10);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var a=TrinketsApi.getAttachment(p);
     check(a.getSlotAccess("chest/necklace",0).set(new ItemStack(NephriteCraftingWorld.THUNDER_PENDANT)),"talisman equip");
     var talisman=HeavenstormWorld.equipped(p);check(!talisman.isEmpty(),"talisman lookup");
     p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,400,3));p.damageCooldownTime=0;
     check(p.hurtServer(l,l.damageSources().generic(),6),"generic hit");
     check(HeavenstormWorld.active(talisman,l.getGameTime()).length==0,"generic damage charged");
     var poseidon=OlympianMiniBosses.POSEIDON.create(l,EntitySpawnReason.TRIGGERED);check(poseidon!=null,"poseidon source");
     p.damageCooldownTime=0;check(p.hurtServer(l,l.damageSources().mobAttack(poseidon),6),"Poseidon damage source");
     check(HeavenstormWorld.active(talisman,l.getGameTime()).length==0,"Poseidon damage charged");
     var zeus=OlympianMiniBosses.ZEUS.create(l,EntitySpawnReason.TRIGGERED);check(zeus!=null,"Zeus actor");
     zeus.snapTo(8.5,110,0.5);zeus.configure(new BlockPos(0,110,0),true);check(l.addFreshEntity(zeus),"Zeus spawn");
     check(zeus.skill()==null,"Zeus not idle");
     p.damageCooldownTime=0;check(p.hurtServer(l,l.damageSources().mobAttack(zeus),6),"idle Zeus damage source");
     check(HeavenstormWorld.active(talisman,l.getGameTime()).length==0,"Zeus melee/idle damage charged");
     p.snapTo(.5,110,.5);p.setDeltaMovement(Vec3.ZERO);p.damageCooldownTime=0;p.setHealth(p.getMaxHealth());
     check(zeus.debugCast(p,0),"Sky Verdict cast");return true;
   });
   // Wait past the first authored Sky Verdict strike at windup+12, but before the next strike.
   client.waitTicks(38);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var talisman=HeavenstormWorld.equipped(p);
     OlympianMiniBossEntity zeus=null;for(var e:l.getAllEntities())if(e instanceof OlympianMiniBossEntity b&&b.getKind()==OlympianMiniBossEntity.Kind.ZEUS){zeus=b;break;}
     check(zeus!=null&&zeus.confirmedHits()>0,"Zeus failed to land a real strike");
     var kinds=HeavenstormWorld.chargeTypes(talisman,l.getGameTime());check(kinds[0]==0&&kinds[1]>=1,"real Zeus contact did not add arcane layer");
     check(p.getHealth()<p.getMaxHealth(),"boss damage incorrectly removed");zeus.discard();
     int prior=kinds[1];
     var bolt=EntityTypes.LIGHTNING_BOLT.create(l,EntitySpawnReason.TRIGGERED);check(bolt!=null,"bolt create");((LightningStyle)bolt).everterra$setArcane(false);
     p.thunderHit(l,bolt);p.thunderHit(l,bolt);
     kinds=HeavenstormWorld.chargeTypes(talisman,l.getGameTime());check(kinds[0]==1&&kinds[1]==prior,"normal bolt regression or duplicate flash");
     for(int i=0;i<20;i++){var b=EntityTypes.LIGHTNING_BOLT.create(l,EntitySpawnReason.TRIGGERED);check(b!=null,"bolt cap create");((LightningStyle)b).everterra$setArcane(i%2==0);p.thunderHit(l,b);}
     long now=l.getGameTime();var deadlines=HeavenstormWorld.active(talisman,now);
     check(deadlines.length==10&&deadlines[0]==now+600,"stack cap/30s timing");
     check(HeavenstormWorld.active(talisman,now+600).length==9&&HeavenstormWorld.active(talisman,now+1140).length==0,"decay regression");
     System.out.println("HEAVENSTORM ZEUS PASS real damaging Sky Verdict, no generic/idle/other god charge; natural bolt dedupe and decay");return true;
   });
   String[][] wear={{"chest/necklace","thunder_pendant"},{"hand/bracelet","jade_bracelet"},{"chest/cape","aegis_mantle"},{"hand/ring","sovereign_signet"},{"offhand/ring","harvest_ring"},{"hand/glove","forgeheart_gauntlet"},{"legs/belt","cestus_of_desire"},{"chest/charm","hearthbound_charm"}};
   server.computeOnServer(s->{var p=s.overworld().players().getFirst();var a=TrinketsApi.getAttachment(p);
       for(var w:wear){
          var slot=a.getSlotAccess(w[0],0);
          var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.parse("everterra_next:"+w[1]));
          if(!slot.get().is(item)){var stack=new ItemStack(item);check(slot.slotType().validatorCheck(stack,slot,p),"accessory validator "+w[1]);check(slot.set(stack),"equip "+w[1]);}
       }return true;
   });
   client.waitTicks(15);
   client.runOnClient(mc->{var a=TrinketsApi.getAttachment(mc.player);for(var w:wear)check(a.getSlotAccess(w[0],0).get().is(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.parse("everterra_next:"+w[1]))),"native wear sync "+w[1]);mc.options.fov().set(46);});
   for(var camera:new net.minecraft.client.CameraType[]{net.minecraft.client.CameraType.THIRD_PERSON_FRONT,net.minecraft.client.CameraType.THIRD_PERSON_BACK,net.minecraft.client.CameraType.FIRST_PERSON}){
       client.runOnClient(mc->mc.options.setCameraType(camera));client.waitTicks(12);
       var f=new java.util.concurrent.CompletableFuture<Void>();
       client.runOnClient(mc->net.minecraft.client.Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(java.nio.file.Path.of("wear-"+camera.name()+".png"));f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));
       client.waitFor(mc->f.isDone(),200);f.join();
   }
   System.out.println("PROGRESSION NATIVE WEAR PASS eight visible accessory slots synchronized");
   System.out.println("ALPHA PASS heavenstorm-zeus");
  }
 }
}
