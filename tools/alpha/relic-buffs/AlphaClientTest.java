package everterra.alpha;
import com.everterra.next.mining.*;
import eu.pb4.trinkets.api.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.effect.*;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import java.util.*;

public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean b,String msg){if(!b)throw new IllegalStateException(msg);}
 static void near(double v,double expected,String msg){check(Math.abs(v-expected)<.015,msg+" expected "+expected+" got "+v);}
 static void equip(TrinketAttachment a,String slot,Item item){var s=a.getSlotAccess(slot,0);check(s.set(item==null?ItemStack.EMPTY:new ItemStack(item)),"equip "+slot);}
 static void decay(long[] times,long now,String label){
  check(times.length==10,label+" should have 10 layers");check(times[0]-now==600,label+" first "+(times[0]-now));
  for(int i=1;i<times.length;i++)check(times[i]-times[i-1]==60,label+" spacing");
 }
 public void runTest(ClientGameTestContext client){
  var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
  client.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);});
  try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("EverTerra relic buffs");settings.setSeed("2840588629480085028");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();client.waitFor(mc->mc.player!=null&&mc.level!=null,1200);client.waitTicks(25);
   server.runCommand("fill -9 109 -9 9 109 9 minecraft:stone");
   server.runCommand("tp @p 0.5 110 0.5 0 0");server.runCommand("weather clear 100000");server.runCommand("time set 6000");
   server.runCommand("gamemode survival @p");
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var a=TrinketsApi.getAttachment(p);
      equip(a,"chest/necklace",NephriteCraftingWorld.PENDANT);
      equip(a,"hand/ring",NephriteCraftingWorld.RING);
      equip(a,"offhand/ring",NephriteCraftingWorld.RING);
      equip(a,"hand/bracelet",NephriteCraftingWorld.BRACELET);
      return true;
   });
   client.waitTicks(12);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var a=TrinketsApi.getAttachment(p);
      near(p.getMaxHealth(),22,"pendant health");near(p.getAttributeValue(Attributes.MOVEMENT_SPEED),.105,"bangle movement");near(p.getAttributeValue(Attributes.ATTACK_SPEED),4.32,"bangle attack speed");
      p.setHealth(10);p.heal(5);near(p.getHealth(),15.5,"real healing");
      var cow=EntityTypes.COW.create(l,EntitySpawnReason.TRIGGERED);cow.snapTo(4,110,0);l.addFreshEntity(cow);
      var arrow=EntityTypes.ARROW.create(l,EntitySpawnReason.TRIGGERED);arrow.setOwner(p);float before=cow.getHealth();check(cow.hurtServer(l,l.damageSources().arrow(arrow,p),5),"arrow damage");
      near(before-cow.getHealth(),5.5,"projectile with duplicate rings");cow.discard();
      System.out.println("JADE PASS HP, healing, speed, actual projectile damage; duplicates do not stack");
      var bow=new ItemStack(Items.BOW);p.setItemInHand(InteractionHand.MAIN_HAND,bow);p.getInventory().add(new ItemStack(Items.ARROW,16));
      p.startUsingItem(InteractionHand.MAIN_HAND);
      check(bow.getItem().releaseUsing(bow,l,p,bow.getUseDuration(p)-19),"release with archer");
      boolean crit=false;
      for(Entity e:l.getAllEntities())if(e instanceof AbstractArrow ar&&ar.getOwner()==p){crit|=ar.isCritArrow();ar.discard();}
      check(crit,"actual bow failed full draw at 19 ticks");
      p.stopUsingItem();equip(a,"hand/ring",null);equip(a,"offhand/ring",null);
      p.startUsingItem(InteractionHand.MAIN_HAND);check(bow.getItem().releaseUsing(bow,l,p,bow.getUseDuration(p)-19),"release without ring");
      for(Entity e:l.getAllEntities())if(e instanceof AbstractArrow ar&&ar.getOwner()==p){check(!ar.isCritArrow(),"unbuffed bow reached 20 tick power");ar.discard();}
      p.stopUsingItem();p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);System.out.println("JADE PASS actual 19-tick bow draw vs vanilla");
      equip(a,"hand/ring",NephriteCraftingWorld.RING);equip(a,"offhand/ring",NephriteCraftingWorld.FROSTCORE_RING);return true;
   });
   client.waitTicks(12);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var a=TrinketsApi.getAttachment(p);var frost=JadeAccessoryWorld.equipped(p,NephriteCraftingWorld.FROSTCORE_RING);
      near(p.getMaxHealth(),26,"frost extra health");near(p.getAttributeValue(Attributes.ARMOR),2,"frost armor");
      p.setHealth(p.getMaxHealth());p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION,200,1));p.damageCooldownTime=0;float hp=p.getHealth();
      check(p.hurtServer(l,l.damageSources().generic(),2),"absorb hit");near(p.getHealth(),hp,"absorption");check(FrostRelicWorld.active(frost,l.getGameTime()).length==0,"absorption gave frost");
      p.removeEffect(MobEffects.ABSORPTION);
      for(int i=0;i<12&&FrostRelicWorld.active(frost,l.getGameTime()).length<10;i++){p.setHealth(p.getMaxHealth());p.damageCooldownTime=0;check(p.hurtServer(l,l.damageSources().generic(),6),"frost hit");}
      long now=l.getGameTime();long[] layers=FrostRelicWorld.active(frost,now);decay(layers,now,"frost");
      check(FrostRelicWorld.active(frost,now+599).length==10,"early frost decay");
      check(FrostRelicWorld.active(frost,now+600).length==9&&FrostRelicWorld.active(frost,now+660).length==8&&FrostRelicWorld.active(frost,now+1140).length==0,"frost gradual decay");
      p.setHealth(p.getMaxHealth());p.damageCooldownTime=0;hp=p.getHealth();check(p.hurtServer(l,l.damageSources().generic(),12),"frost ward hit");float lost=hp-p.getHealth();check(lost>0&&lost<5.5,"ward damage lost "+lost);
      check(FrostRelicWorld.active(frost,now).length==7,"ward consumes 3 layers");System.out.println("FROST PASS actual damage, absorption ignored, cap, 30s hold, staggered decay, ward health loss="+lost);
      equip(a,"chest/necklace",NephriteCraftingWorld.THUNDER_PENDANT);var thunder=HeavenstormWorld.equipped(p);
      for(int i=0;i<10;i++){var b=EntityTypes.LIGHTNING_BOLT.create(l,EntitySpawnReason.TRIGGERED);((LightningStyle)b).everterra$setArcane(i%2==1);p.thunderHit(l,b);}
      long thNow=l.getGameTime();decay(HeavenstormWorld.active(thunder,thNow),thNow,"thunder");check(HeavenstormWorld.active(thunder,thNow+599).length==10,"early thunder decay");
      int[] kinds=HeavenstormWorld.chargeTypes(thunder,thNow+600);check(kinds[0]==4&&kinds[1]==5,"oldest natural charge decay");
      check(HeavenstormWorld.active(thunder,thNow+660).length==8&&HeavenstormWorld.active(thunder,thNow+1140).length==0,"thunder gradual decay");
      System.out.println("THUNDER PASS both types and staggered 30s hold");
      equip(a,"chest/necklace",null);equip(a,"hand/ring",null);equip(a,"offhand/ring",null);equip(a,"hand/bracelet",null);return true;
   });
   client.waitTicks(15);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();near(p.getMaxHealth(),20,"unequip health");near(p.getAttributeValue(Attributes.ARMOR),0,"unequip armor");near(p.getAttributeValue(Attributes.MOVEMENT_SPEED),.1,"unequip movement");near(p.getAttributeValue(Attributes.ATTACK_SPEED),4,"unequip attack speed");System.out.println("JADE PASS buffs removed on unequip");return true;});
   System.out.println("ALPHA PASS relic-buffs");
  }
 }
}