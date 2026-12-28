package everterra.alpha;

import com.everterra.next.mining.*;
import com.everterra.next.client.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import java.util.*;
import java.nio.file.*;
import java.util.concurrent.CompletableFuture;

/** Actual first-person right-click use/release and the production R key, not debug casts. */
public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 static void equipment(TestServerContext s,boolean artemis,int ammo){
  s.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();
   p.teleportTo(l,.5,280,-12.5,Set.of(),0,1.4f,false);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
   p.getInventory().clearContent();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(artemis?Moonhunter96.BOW:Items.BOW));
   p.setItemInHand(InteractionHand.OFF_HAND,ammo==0?ItemStack.EMPTY:new ItemStack(Items.ARROW,ammo));return true;});
 }
 static UUID cow(TestServerContext s,double x,double z,float hp){
  return s.computeOnServer(sv->{var l=sv.overworld();var e=EntityTypes.COW.create(l,EntitySpawnReason.TRIGGERED);e.setNoAi(true);e.setPos(x,280,z);
   e.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);e.setHealth(hp);l.addFreshEntity(e);return e.getUUID();});
 }
 static void discard(TestServerContext s,UUID id){s.computeOnServer(sv->{var e=sv.overworld().getEntity(id);if(e!=null)e.discard();return true;});}
 static float hp(TestServerContext s,UUID id){return s.computeOnServer(sv->{var e=sv.overworld().getEntity(id);return e instanceof LivingEntity a?a.getHealth():0f;});}
 static int ammo(TestServerContext s){return s.computeOnServer(sv->{var p=sv.overworld().players().getFirst();int n=0;for(int i=0;i<p.getInventory().getContainerSize();i++){var a=p.getInventory().getItem(i);if(a.is(Items.ARROW)||a.is(Items.SPECTRAL_ARROW)||a.is(Items.TIPPED_ARROW))n+=a.getCount();}return n;});}
 static boolean drawing(TestServerContext s){return s.computeOnServer(sv->sv.overworld().players().getFirst().isUsingItem());}
 static boolean pickupDisallowed(TestServerContext s){return s.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();return l.getEntitiesOfClass(AbstractArrow.class,p.getBoundingBox().inflate(96),a->Moonhunter96.isMoonhunter(a)&&a.pickup==AbstractArrow.Pickup.DISALLOWED).size()>0;});}
 static void aim(ClientGameTestContext c,float pitch){c.runOnClient(mc->{mc.options.setCameraType(CameraType.FIRST_PERSON);mc.player.setYRot(0);mc.player.setXRot(pitch);});c.waitTicks(3);}
 static void frame(ClientGameTestContext c,Path path){
  try{Files.createDirectories(path.getParent());}catch(Exception e){throw new RuntimeException(e);}
  var done=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(path);done.complete(null);}catch(Exception e){done.completeExceptionally(e);}}));c.waitFor(mc->done.isDone(),240);done.join();
 }
 static KeyMapping key(String n){try{var f=OlympianChronoInput.class.getDeclaredField(n);f.setAccessible(true);return (KeyMapping)f.get(null);}catch(Exception e){throw new IllegalStateException(e);}}
 public void runTest(ClientGameTestContext c){
  Path output=c.computeOnClient(mc->mc.gameDirectory.toPath()).resolve("artemis119-smoke");
  var flat=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
  c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(35);mc.options.fov().set(72);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(w->{w.setName("Artemis119 smoke");w.setSeed("42");w.setGameMode(SelectedGameMode.CREATIVE);w.setAllowCommands(true);w.setWorldType(w.getNormalPresetList().stream().filter(e->e.preset().is(flat)).findFirst().orElseThrow());}).create()){
   var s=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);
   s.runCommand("gamerule minecraft:spawn_mobs false");s.runCommand("time set 1000");s.runCommand("gamerule minecraft:advance_time false");s.runCommand("weather clear");
   s.runCommand("tp @p 0.5 280 -12.5 0 0");c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getY()-280)<2&&mc.level.hasChunk(0,-1),1200);
   c.waitTicks(15);s.runCommand("fill -25 279 -30 25 279 48 minecraft:polished_deepslate");c.waitTicks(15);s.runCommand("gamemode survival @p");
   equipment(s,true,0);aim(c,1.4f);UUID passive=cow(s,4.5,12.5,300);c.waitTicks(5);
   long release=Artemis100ArrowHoming.eventCount(0),locks=Artemis100ArrowHoming.eventCount(1),steers=Artemis100ArrowHoming.eventCount(2);
   c.getInput().holdKey(o->o.keyUse);try{c.waitTicks(22);check(drawing(s),"First person empty ammo use did not draw");check(ammo(s)==0,"Empty ammo fixture changed");frame(c,output.resolve("01-empty-ammo-drawn.png"));}
   finally{c.getInput().releaseKey(o->o.keyUse);}
   // Capture real client flight immediately after release; native dedicated already audited damage.
   c.waitTicks(2);frame(c,output.resolve("02-lunar-arrow-release.png"));
   for(int i=0;i<14;i++){s.computeOnServer(sv->{var e=sv.overworld().getEntity(passive);if(e!=null)e.setDeltaMovement(new Vec3(.10,0,0));return true;});c.waitTicks(1);}
   c.waitTicks(15);check(Artemis100ArrowHoming.eventCount(0)==release+1,"Native mouse release did not fire");check(Artemis100ArrowHoming.eventCount(1)>locks&&Artemis100ArrowHoming.eventCount(2)>steers,"No passive auto-lock/turn");check(hp(s,passive)<300,"Passive did not take actual damage");
   check(ammo(s)==0,"Conjured player shot added or used ammo");
   System.out.printf(Locale.ROOT,"P119 CLIENT EMPTY PASS damage=%.2f locks=%d steers=%d ammo=0%n",300-hp(s,passive),Artemis100ArrowHoming.eventCount(1)-locks,Artemis100ArrowHoming.eventCount(2)-steers);discard(s,passive);
   // Existing inventory arrows must remain untouched. A second genuine right-click shot.
   equipment(s,true,16);aim(c,1.4f);UUID second=cow(s,4.5,12.5,300);c.waitTicks(5);
   c.getInput().holdKeyFor(o->o.keyUse,22);c.waitTicks(28);check(ammo(s)==16&&hp(s,second)<300,"Existing arrows consumed or missed");System.out.printf(Locale.ROOT,"P119 CLIENT STOCK PASS damage=%.2f ammo=16%n",300-hp(s,second));discard(s,second);
   // Plain vanilla bow still cannot draw when empty and spends an ordinary arrow when equipped.
   equipment(s,false,0);aim(c,0);c.getInput().holdKey(o->o.keyUse);try{c.waitTicks(8);check(!drawing(s),"Vanilla bow drew without ammunition");}finally{c.getInput().releaseKey(o->o.keyUse);}c.waitTicks(3);
   equipment(s,false,16);aim(c,0);long count=Artemis100ArrowHoming.eventCount(0);c.getInput().holdKeyFor(o->o.keyUse,22);c.waitTicks(12);check(ammo(s)==15&&Artemis100ArrowHoming.eventCount(0)==count,"Vanilla ammo/homing changed");System.out.println("P119 CLIENT VANILLA PASS emptyDraw=false consumed=1");
   // Trigger actual registered R key. Moving passive target must receive rain damage, and native client must draw invocation, flight and final phases.
   equipment(s,true,0);s.runCommand("time set 13000");aim(c,2.2f);UUID rain=cow(s,.5,12.5,400);c.waitTicks(5);
   long oldCast=Artemis98Moonfall.count("cast.normal")+Artemis98Moonfall.count("cast.full"),oldSteer=Artemis98Moonfall.count("homing.steer"),before=Artemis98Moonfall.count("hit");long frame1=Artemis98MoonfallVisual.frames(1);
   KeyMapping r=key("paradoxKey");c.getInput().holdKeyFor(o->r,1);c.waitTicks(8);check(Artemis98Moonfall.count("cast.normal")+Artemis98Moonfall.count("cast.full")==oldCast+1,"Registered R key did not start actual Moonfall");
   for(int elapsed=8;elapsed<165;elapsed++){
    if(elapsed>=35&&elapsed<=115){double dx=elapsed<78?.12:-.12;s.computeOnServer(sv->{var e=sv.overworld().getEntity(rain);if(e!=null)e.setPos(e.getX()+dx,e.getY(),e.getZ());return true;});}
    c.waitTicks(1);if(elapsed==63)frame(c,output.resolve("03-R-moonfall-live-rain.png"));
   }
   check(hp(s,rain)<400&&Artemis98Moonfall.count("hit")>before&&Artemis98Moonfall.count("homing.steer")>oldSteer,"R moving passive live homing/damage failed");
   check(Artemis98MoonfallVisual.frames(0)>0&&Artemis98MoonfallVisual.frames(1)>frame1&&Artemis98MoonfallVisual.frames(2)>0,"Native client Moonfall stages did not render");
   check(ammo(s)==0,"R consumed ammo");
   System.out.printf(Locale.ROOT,"P119 CLIENT R KEY PASS passiveDamage=%.2f liveSteers=%d directHits=%d renderFrames=%d ammo=0%n",400-hp(s,rain),Artemis98Moonfall.count("homing.steer")-oldSteer,Artemis98Moonfall.count("hit")-before,Artemis98MoonfallVisual.frames(1)-frame1);
   discard(s,rain);System.out.println("ALPHA PASS ARTEMIS119 CLIENT REAL INPUT EMPTY/FULL STOCK, PASSIVE HOMING, VANILLA AMMO, R KEY AND RENDER");
  }
 }
}
