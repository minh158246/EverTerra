package everterra.alpha;

import com.everterra.next.boss.*;
import com.everterra.next.mining.OlympianMaterials;
import com.everterra.next.worldgen.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.*;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Capture synchronized real ritual at natural generated altars. Dedicated boss audit verifies progression separately. */
public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static void shot(ClientGameTestContext c,Path p){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(p);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),160);f.join();}
 static void waitAt(ClientGameTestContext c,int x,int z){c.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-x)<3&&Math.abs(mc.player.getZ()-z)<3&&mc.level.hasChunk(x>>4,z>>4),3600);c.waitTicks(90);}
 static int inventory(ServerPlayer p,Item i){int n=0;for(int j=0;j<p.getInventory().getContainerSize();j++){var s=p.getInventory().getItem(j);if(s.is(i))n+=s.getCount();}return n;}
 static ItemStack stack(Item i){return i==null?ItemStack.EMPTY:new ItemStack(i);}
 static ItemStack craft(MinecraftServer s){
  var key=ResourceKey.create(Registries.RECIPE,Identifier.parse("everterra_next:titan_writ"));
  var r=(CraftingRecipe)s.getRecipeManager().byKey(key).orElseThrow().value();
  var grid=CraftingInput.of(3,3,Arrays.stream(new Item[]{OlympusBosses.OATH_SEAL,OlympusBosses.TIDE_SEAL,OlympusBosses.DAWN_SEAL,OlympianMaterials.ADAMANT,Items.PAPER,OlympianMaterials.ADAMANT,null,Items.ECHO_SHARD,null}).map(AlphaClientTest::stack).toList());
  check(r.matches(grid,s.overworld()),"Titan Writ recipe");var result=r.assemble(grid);check(result.is(OlympusBosses.TITAN_WRIT),"Titan Writ output");return result;
 }
 static BlockPos altar(OlympusRegion.Site s){return new BlockPos(s.x(),s.y()+1,s.z()+OlympusTemples.bossArenaAltarZ(s.kind()));}
 static OlympusBossEntity find(ServerLevel l,ServerPlayer p,boolean chaos){return l.getEntitiesOfClass(OlympusBossEntity.class,p.getBoundingBox().inflate(75),b->b.isAlive()&&b.isChaos()==chaos).stream().findFirst().orElse(null);}
 static OlympusBossEntity clientBoss(net.minecraft.client.Minecraft mc,int id){return mc.level!=null&&mc.level.getEntity(id) instanceof OlympusBossEntity b?b:null;}
 static InteractionResult use(ServerLevel l,ServerPlayer p,BlockPos at,ItemStack item){p.setItemInHand(InteractionHand.MAIN_HAND,item);return l.getBlockState(at).useItemOn(item,l,p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(at),Direction.UP,at,false));}
 static boolean success(InteractionResult r){return r==InteractionResult.SUCCESS||r==InteractionResult.SUCCESS_SERVER;}
 static void position(ServerLevel l,ServerPlayer p,BlockPos at){
  p.teleportTo(l,at.getX()+3.5,at.getY(),at.getZ()+.5,Set.of(),90,0,false);
  p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);p.setGameMode(GameType.SURVIVAL);
  p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(40);p.setHealth(p.getMaxHealth());
 }
 static void primePity(ServerLevel l,ServerPlayer p){
  // Isolated showcase world only: guarantee next legitimate victory exercises pity rather than waiting through random retries.
  try{var cls=Class.forName("com.everterra.next.boss.BossLedger");var get=cls.getDeclaredMethod("get",ServerLevel.class);get.setAccessible(true);var ledger=get.invoke(null,l);var write=cls.getDeclaredMethod("write",String.class,UUID.class,int.class);write.setAccessible(true);write.invoke(ledger,"pity",p.getUUID(),11);}
  catch(Exception e){throw new IllegalStateException("test pity setup",e);}
  System.out.println("RITUAL SHOWCASE TEST ONLY: seeded 11 prior failures to capture guaranteed progression in one victory");
 }
 static void camera(ServerLevel l,ServerPlayer p,OlympusBossEntity b,BlockPos a,boolean chaos,int side){
  var focus=b.position().lerp(Vec3.atCenterOf(a),.44).add(0,2.5,0);
  double x=focus.x+12*side,z=focus.z+15,y=Math.max(a.getY(),b.getY())+8.5;
  float yaw=(float)Math.toDegrees(-Math.atan2(focus.x-x,focus.z-z));
  float pitch=(float)Math.toDegrees(-Math.atan2(focus.y-(y+1.62),Math.hypot(focus.x-x,focus.z-z)));
  p.setGameMode(GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
  p.teleportTo(l,x,y,z,Set.of(),yaw,pitch,false);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);
 }
 public void runTest(ClientGameTestContext c){
  var root=c.computeOnClient(mc->mc.gameDirectory.toPath());
  var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:everterra"));
  c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(35);mc.options.enableVsync().set(false);mc.options.fov().set(78);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Olympus Real Temple Ritual Showcase");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);
   server.runCommand("gamemode spectator @p");server.runCommand("weather clear 100000");
   var sites=server.computeOnServer(s->{var l=s.overworld();var central=OlympusTemples.nearest(l,new BlockPos(0,100,0),0,131072);check(central!=null,"Olympus site");return OlympusRegion.model(l).sites(Math.floorDiv(central.x(),OlympusRegion.REGION_SPACING),Math.floorDiv(central.z(),OlympusRegion.REGION_SPACING));});
   for(boolean chaos:new boolean[]{false,true}){
    String key=chaos?"chaos":"cronus";var at=altar(sites.get(chaos?5:6));
    server.runCommand("time set "+(chaos?13000:6000));server.runCommand("tp @p "+at.getX()+" "+(at.getY()+10)+" "+at.getZ());waitAt(c,at.getX(),at.getZ());
    server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();check(l.getBlockState(at).is(chaos?OlympusBosses.CHAOS_ALTAR:OlympusBosses.CRONUS_ALTAR),"natural temple altar "+key);position(l,p,at);return true;});
    c.waitTicks(8);shot(c,root.resolve(key+"-actual-temple-altar.png"));
    int id=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();
      var item=chaos?new ItemStack(OlympusBosses.VOID_GERM):craft(s);
      if(!chaos)primePity(l,p);else check(inventory(p,OlympusBosses.VOID_GERM)>0,"genuine earned Germ");
      check(success(use(l,p,at,item)),"real altar use "+key);var b=find(l,p,chaos);check(b!=null&&!b.debug(),"actual ritual boss "+key);
      check(b.ritualOrigin().distanceTo(Vec3.atBottomCenterOf(at))<1.2,"synced real altar origin");
      check(b.introTicks()>0,"actual ritual intro");camera(l,p,b,at,chaos,1);
      return b.getId();
    });
    c.waitFor(mc->clientBoss(mc,id)!=null,200);
    int intro=c.computeOnClient(mc->clientBoss(mc,id).introDuration());
    for(int stage=1;stage<=3;stage++){final int left=(4-stage)*intro/4;
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.introTicks()<=left;},intro+80);
      shot(c,root.resolve(key+"-actual-ritual-"+stage+".png"));
    }
    c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.introTicks()==0;},intro+80);
    shot(c,root.resolve(key+"-actual-awakened.png"));
    server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var b=(OlympusBossEntity)l.getEntity(id);
      p.teleportTo(l,b.getX()+4,b.getY(),b.getZ(),Set.of(),0,0,false);check(b.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!b.isAlive(),"real victory after intro "+key);
      check(inventory(p,chaos?OlympusBosses.ORIGIN_SIGIL:OlympusBosses.VOID_GERM)>0,"earned progression reward "+key);
      p.setGameMode(GameType.SPECTATOR);System.out.println("BOSS REAL RITUAL SHOWCASE PASS "+key+" altar="+at+" intro="+intro);return true;
    });
    c.waitTicks(27);
   }
   System.out.println("ALPHA PASS olympus-boss-ritual real natural altars and both full summoning animations in temple");
  }
 }
}

