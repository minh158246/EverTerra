package everterra.alpha;
import com.everterra.next.mining.*;
import eu.pb4.trinkets.api.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import java.nio.file.*;
import java.util.concurrent.CompletableFuture;

public final class AlphaClientTest implements FabricClientGameTest {
 static void require(boolean x,String label){if(!x)throw new IllegalStateException(label);}
 static void shot(ClientGameTestContext c,Path path){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(path);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),200);f.join();}
 static void frames(ClientGameTestContext c,Path root,String name,int count){Path p=root.resolve("film").resolve(name);try{Files.createDirectories(p);}catch(Exception ex){throw new RuntimeException(ex);}for(int i=0;i<count;i++){c.waitTicks(1);shot(c,p.resolve(String.format("frame-%03d.png",i)));}}
 static void equip(net.minecraft.server.level.ServerPlayer p,String name,Item item){var slot=TrinketsApi.getAttachment(p).getSlotAccess(name,0);var stack=item==null?ItemStack.EMPTY:new ItemStack(item);require(slot.set(stack),"trinket equip " + name);}
 public void runTest(ClientGameTestContext c){
  var root=c.computeOnClient(mc->mc.gameDirectory.toPath());var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
  c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(45);mc.options.enableVsync().set(false);mc.options.fov().set(78);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Regional relics visual and functionality audit");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,1500);c.waitTicks(40);
   server.runCommand("time set 13000");server.runCommand("weather clear 100000");server.runCommand("fill -16 109 -16 16 109 16 minecraft:polished_deepslate");
   server.runCommand("tp @p 0.5 110 -8.5 0 8");c.waitTicks(20);
   server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.getInventory().setItem(0,new ItemStack(StormveinWorld.DECREE));p.getInventory().setItem(1,new ItemStack(PenglaiRelicsWorld.PEARL));p.getInventory().setItem(2,new ItemStack(PenglaiRelicsWorld.ELIXIR));p.getInventory().setItem(3,new ItemStack(NephriteCraftingWorld.PENDANT));p.getInventory().setItem(4,new ItemStack(NephriteCraftingWorld.RING));p.getInventory().setItem(5,new ItemStack(NephriteCraftingWorld.BRACELET));p.getInventory().setItem(6,new ItemStack(NephriteCraftingWorld.THUNDER_PENDANT));p.getInventory().setItem(7,new ItemStack(NephriteCraftingWorld.FROSTCORE_RING));p.getInventory().setItem(8,new ItemStack(PenglaiRelicsWorld.SEALS[0]));return true;});
   c.waitTicks(15);shot(c,root.resolve("3d-hotbar.png"));frames(c,root,"00-model-idle",18); require(c.computeOnClient(mc->com.everterra.next.client.SkybreakerPlasmaVisual.geometryFrames())>0,"dynamic held lightning rendered");
   server.runCommand("tp @p 0.5 110 -8.5 0 12");c.waitTicks(4);
   var target=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.setXRot(12);p.setYRot(0);var b=p.pick(24,1,false);require(b instanceof net.minecraft.world.phys.BlockHitResult&&b.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK,"valid decree target");var hit=((net.minecraft.world.phys.BlockHitResult)b).getBlockPos().above();var e=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);e.setNoAi(true);e.setPos(hit.getX()+.5,hit.getY(),hit.getZ()+.5);l.addFreshEntity(e);return e.getUUID();});
   c.runOnClient(mc->{mc.options.setCameraType(CameraType.FIRST_PERSON);mc.player.setXRot(12);});c.waitTicks(2);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.setXRot(12);p.setYRot(0);p.setShiftKeyDown(true);var h=p.getMainHandItem();require(h.getItem().use(l,p,InteractionHand.MAIN_HAND)==InteractionResult.SUCCESS_SERVER,"Arc Thread valid target");p.setShiftKeyDown(false);var g=(net.minecraft.world.entity.LivingEntity)l.getEntity(target);require(g.getHealth()<=96,"Arc Thread actual magic damage");return true;});
   frames(c,root,"00-arc-thread",10);require(c.computeOnClient(mc->com.everterra.next.client.KunlunRelicVisuals.received(8)>0&&com.everterra.next.client.KunlunRelicVisuals.received(2)>0),"Arc Thread geometry and mark");
   c.waitFor(mc->!mc.player.getCooldowns().isOnCooldown(mc.player.getMainHandItem()),100);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.setXRot(12);p.setYRot(0);p.setShiftKeyDown(false);var held=p.getMainHandItem();require(held.is(StormveinWorld.DECREE),"decree held");require(held.getItem().use(l,p,InteractionHand.MAIN_HAND)==InteractionResult.SUCCESS_SERVER,"decree cast");require(p.getCooldowns().isOnCooldown(held),"decree cooldown");return true;});
   frames(c,root,"01-skybreaker",45);
   require(c.computeOnClient(mc->com.everterra.next.client.KunlunRelicVisuals.received(0)>0&&com.everterra.next.client.KunlunRelicVisuals.received(1)>0),"Skybreaker aim/impact packets");
   server.computeOnServer(s->{var g=(net.minecraft.world.entity.LivingEntity)s.overworld().getEntity(target);require(g==null||g.getHealth()<=91,"real lightning did not hit target after arc");System.out.println("REGION PASS Arc Thread and real Skybreaker lightning");if(g!=null)g.discard();return true;});
   server.runCommand("gamemode survival @p");server.runCommand("tp @p -9.5 110 6.5 0 0");c.waitTicks(10);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();equip(p,"chest/necklace",NephriteCraftingWorld.THUNDER_PENDANT);equip(p,"offhand/ring",NephriteCraftingWorld.FROSTCORE_RING);return true;});c.waitTicks(14);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();for(int i=0;i<10;i++){var b=EntityTypes.LIGHTNING_BOLT.create(l,EntitySpawnReason.TRIGGERED);((LightningStyle)b).everterra$setArcane(i%2==1);p.thunderHit(l,b);}var t=HeavenstormWorld.equipped(p);int[] a=HeavenstormWorld.chargeTypes(t,l.getGameTime());require(a[0]==5&&a[1]==5,"lightning types");p.setRemainingFireTicks(0);long next=l.getGameTime();require(HeavenstormWorld.active(t,next+599).length==10&&HeavenstormWorld.active(t,next+600).length==9,"lightning hold+decay");return true;});
   c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);mc.player.setXRot(0);});frames(c,root,"02-heavenstorm",18);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();equip(p,"chest/necklace",null);var frost=JadeAccessoryWorld.equipped(p,NephriteCraftingWorld.FROSTCORE_RING);for(int i=0;i<12&&FrostRelicWorld.active(frost,l.getGameTime()).length<10;i++){p.setHealth(p.getMaxHealth());p.damageCooldownTime=0;p.hurtServer(l,l.damageSources().generic(),6);}long now=l.getGameTime();require(FrostRelicWorld.active(frost,now).length==10&&FrostRelicWorld.active(frost,now+599).length==10&&FrostRelicWorld.active(frost,now+600).length==9,"frost hold+decay");return true;});
   frames(c,root,"03-frost-aura",15);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.setHealth(p.getMaxHealth());p.damageCooldownTime=0;float hp=p.getHealth();p.hurtServer(l,l.damageSources().generic(),12);require(FrostRelicWorld.active(JadeAccessoryWorld.equipped(p,NephriteCraftingWorld.FROSTCORE_RING),l.getGameTime()).length==7,"ward consumes 3");require(hp-p.getHealth()<5.5,"frost shield");System.out.println("REGION PASS both typed aura; frost damage ward; 30s hold and gradual falloff");return true;});
   frames(c,root,"04-frost-ward",20);
   require(c.computeOnClient(mc->com.everterra.next.client.KunlunRelicVisuals.received(3)>0&&com.everterra.next.client.KunlunRelicVisuals.received(5)>0&&com.everterra.next.client.KunlunRelicVisuals.received(6)>0&&com.everterra.next.client.KunlunRelicVisuals.received(7)>0),"Kunlun aura/ward visual packets");
   server.runCommand("gamemode creative @p");server.runCommand("fill -2 110 -4 2 111 0 minecraft:water");server.runCommand("tp @p 0.5 110 -2.5 0 0");c.waitTicks(10);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();equip(p,"offhand/ring",null);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(PenglaiRelicsWorld.PEARL));require(p.isInWater(),"water setup");require(p.getMainHandItem().getItem().use(l,p,InteractionHand.MAIN_HAND)==InteractionResult.SUCCESS_SERVER,"pearl cast");require(PenglaiRelicsWorld.warded(p)&&p.hasEffect(MobEffects.WATER_BREATHING)&&p.hasEffect(MobEffects.RESISTANCE),"real pearl ward");return true;});
   c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);mc.player.setXRot(-5);});frames(c,root,"05-tideward-water",12);
   server.runCommand("tp @p 0.5 110 7.5 180 0");c.waitTicks(4);frames(c,root,"05-tideward",24);c.waitTicks(220);
   server.runCommand("tp @p 0.5 110 8.5 180 0");c.waitTicks(5);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(PenglaiRelicsWorld.ELIXIR));p.setHealth(9);require(p.getMainHandItem().getItem().use(l,p,InteractionHand.MAIN_HAND)==InteractionResult.SUCCESS_SERVER,"elixir");require(p.getHealth()>=13&&p.hasEffect(MobEffects.REGENERATION)&&p.hasEffect(MobEffects.ABSORPTION),"actual elixir effects");System.out.println("REGION PASS real Tideward and Longevity");return true;});
   frames(c,root,"06-elixir",25);
   server.runCommand("setblock 0 110 10 everterra_next:sanctuary_altar[natural=true,island=0]");server.runCommand("tp @p 0.5 110 6.5 0 7");c.waitTicks(8);c.runOnClient(mc->mc.options.setCameraType(CameraType.FIRST_PERSON));
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var pos=new BlockPos(0,110,10);var hand=new ItemStack(PenglaiRelicsWorld.SHARD,3);p.setItemInHand(InteractionHand.MAIN_HAND,hand);var state=l.getBlockState(pos);var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),net.minecraft.core.Direction.UP,pos,false);require(state.useItemOn(hand,l,p,InteractionHand.MAIN_HAND,hit)==InteractionResult.SUCCESS_SERVER,"altar ritual offer");return true;});
   c.waitFor(mc->com.everterra.next.client.PenglaiAuraVisuals.activeSpiritCount()>0,60);
   long beforeGeometry=c.computeOnClient(mc->com.everterra.next.client.PenglaiAuraVisuals.geometryFrames());
   frames(c,root,"07-sanctuary",30);
   require(c.computeOnClient(mc->com.everterra.next.client.PenglaiAuraVisuals.geometryFrames())>beforeGeometry,"rendered spirit geometry");
   System.out.println("ALPHA PASS regional-relics real spell and accessory interactions with screenshots");
  }
 }
}
