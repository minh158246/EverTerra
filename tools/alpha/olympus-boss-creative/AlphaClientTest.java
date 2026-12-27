package everterra.alpha;

import com.everterra.next.boss.*;
import com.everterra.next.worldgen.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.*;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Native right-click creative practice test, and Survival ritual/ledger regression. */
public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static void shot(ClientGameTestContext c,Path p){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(p);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),160);f.join();}
 static int ledger(ServerLevel l,ServerPlayer p,String key){try{var cls=Class.forName("com.everterra.next.boss.BossLedger");var get=cls.getDeclaredMethod("get",ServerLevel.class);get.setAccessible(true);var d=get.invoke(null,l);var number=cls.getDeclaredMethod("number",String.class,UUID.class);number.setAccessible(true);return (int)number.invoke(d,key,p.getUUID());}catch(Exception e){throw new IllegalStateException(e);}}
 static List<Integer> credits(ServerLevel l,ServerPlayer p){return Arrays.stream(new String[]{"active","won_cronus","won_chaos","germ","pending_germ","pity","escrow","virtual_escrow","pending_witness","pending_sigil","titan_alloy","clockwork_shard","origin_glass","collapsed_star"}).map(k->ledger(l,p,k)).toList();}
 static List<OlympusBossEntity> nearby(ServerLevel l,BlockPos a){return l.getEntitiesOfClass(OlympusBossEntity.class,new AABB(Vec3.atCenterOf(a),Vec3.atCenterOf(a)).inflate(75),b->b.isAlive());}
 static OlympusBossEntity boss(net.minecraft.client.Minecraft mc,int id){return mc.level!=null&&mc.level.getEntity(id) instanceof OlympusBossEntity b?b:null;}
 static void aimBlock(ClientGameTestContext c,BlockPos pos){c.runOnClient(mc->{var p=mc.player;var d=Vec3.atCenterOf(pos).subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(-Math.atan2(d.x,d.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));});c.waitTicks(3);}
 static void use(ClientGameTestContext c,BlockPos a){aimBlock(c,a);c.getInput().holdKey(o->o.keyUse);try{c.waitTicks(2);}finally{c.getInput().releaseKey(o->o.keyUse);}c.waitTicks(5);}
 static void stage(TestServerContext s,BlockPos a,GameType mode,Item item){s.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();p.setGameMode(mode);p.teleportTo(l,a.getX()+3.5,a.getY(),a.getZ()+.5,Set.of(),90,20,false);p.getAbilities().flying=false;p.onUpdateAbilities();p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();p.setHealth(p.getMaxHealth());p.setItemInHand(InteractionHand.MAIN_HAND,item==null?ItemStack.EMPTY:new ItemStack(item));p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);return true;});}
 static int activate(ClientGameTestContext c,TestServerContext s,BlockPos a,boolean chaos,Item item,boolean practice){
   c.waitFor(mc->mc.player.getMainHandItem().is(item),180);use(c,a);
   c.waitFor(mc->!mc.level.getEntitiesOfClass(OlympusBossEntity.class,mc.player.getBoundingBox().inflate(75),b->b.isAlive()&&b.isChaos()==chaos).isEmpty(),400);
   return s.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();var all=nearby(l,a);check(all.size()==1,"exactly one altar summoned boss");var b=all.getFirst();check(b.isChaos()==chaos&&b.creativePreview()==practice&&b.debug()==practice,"correct rewardless or legitimate ritual");check(b.ritualOrigin().distanceTo(Vec3.atBottomCenterOf(a))<1.2,"real altar origin");check(b.introTicks()>0,"ritual intro active");check(p.getMainHandItem().is(item)&&p.getMainHandItem().getCount()==1,"practice or reusable Writ retained");return b.getId();});
 }
 static void duplicate(ClientGameTestContext c,TestServerContext s,BlockPos a,int id,Item item){use(c,a);s.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();var all=nearby(l,a);check(all.size()==1&&all.getFirst().getId()==id,"duplicate refused");check(p.getMainHandItem().is(item)&&p.getMainHandItem().getCount()==1,"duplicate retains item");return true;});}
 static void killAfterIntro(ClientGameTestContext c,TestServerContext s,int id){var dur=c.computeOnClient(mc->boss(mc,id).introDuration());c.waitFor(mc->boss(mc,id)!=null&&boss(mc,id).introTicks()==0,dur+120);s.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();var b=(OlympusBossEntity)l.getEntity(id);p.setGameMode(GameType.SURVIVAL);p.teleportTo(l,b.getX()+4,b.getY(),b.getZ(),Set.of(),90,0,false);check(b.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!b.isAlive(),"can defeat after switching Survival");return true;});c.waitTicks(25);}
 static net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext openArenaReplay(ClientGameTestContext c,String name){
  c.runOnClient(mc->mc.createWorldOpenFlows().openWorld(name,()->{}));
  c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null,3600);
  var context=new net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext(){
   public void runCommand(String command){computeOnServer(s->{s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),command);return true;});}
   public <E extends Throwable> void runOnServer(org.apache.commons.lang3.function.FailableConsumer<net.minecraft.server.MinecraftServer,E> work)throws E{computeOnServer(s->{work.accept(s);return true;});}
   public <T,E extends Throwable>T computeOnServer(org.apache.commons.lang3.function.FailableFunction<net.minecraft.server.MinecraftServer,T,E> fun)throws E{
    var f=new java.util.concurrent.CompletableFuture<T>();c.runOnClient(mc->{var s=mc.getSingleplayerServer();s.execute(()->{try{f.complete(fun.apply(s));}catch(Throwable t){f.completeExceptionally(t);}});});c.waitFor(mc->f.isDone(),2400);return f.join();
   }
   public int waitFor(java.util.function.Predicate<net.minecraft.server.MinecraftServer> pred){return waitFor(pred,2400);}
   public int waitFor(java.util.function.Predicate<net.minecraft.server.MinecraftServer> pred,int ticks){for(int n=0;n<ticks;n++){if(computeOnServer(s->pred.test(s)))return n;c.waitTicks(1);}throw new IllegalStateException("replay wait expired");}
  };
  return new net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext(){
   public net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave getWorldSave(){throw new UnsupportedOperationException("isolated existing world copy");}
   public net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection getConnection(){throw new UnsupportedOperationException("local replay");}
   public net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext getServer(){return context;}
   public void close(){var closing=c.computeOnClient(mc->mc.getSingleplayerServer());c.runOnClient(mc->mc.disconnect(new net.minecraft.client.gui.screens.TitleScreen(),false));c.waitFor(mc->closing.isStopped()&&mc.getSingleplayerServer()==null,600);c.waitTicks(6);}
  };
 }
 @Override public void runTest(ClientGameTestContext c){
  var root=c.computeOnClient(mc->mc.gameDirectory.toPath());var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:everterra"));
  c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(35);mc.options.enableVsync().set(false);mc.options.fov().set(78);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  try(var world=Boolean.getBoolean("everterra.alpha.bossArenaReplay")?openArenaReplay(c,"ArenaFilm"):c.worldBuilder().setUseConsistentSettings(false).adjustSettings(w->{w.setName("Olympus Creative Ritual Audit");w.setSeed("42");w.setGameMode(SelectedGameMode.CREATIVE);w.setAllowCommands(true);w.setWorldType(w.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
   var s=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);s.runCommand("weather clear 100000");s.runCommand("gamerule minecraft:spawn_mobs false");s.runCommand("time set 6000");
   var baseline=s.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();check(ledger(l,p,"active")==0&&ledger(l,p,"won_cronus")==0&&ledger(l,p,"won_chaos")==0,"fresh audit ledger");return credits(l,p);});
   for(boolean chaos:new boolean[]{true,false}){
    String name=chaos?"chaos":"chronos";var at=s.computeOnServer(sv->{var q=OlympusTemples.nearest(sv.overworld(),new BlockPos(0,100,0),chaos?5:6,131072);check(q!=null,"real temple exists");return new BlockPos(q.x(),q.y()+1,q.z()+OlympusTemples.bossArenaAltarZ(q.kind()));});
    // Fixture teleport to natural generated marker. No boss commands are used.
    s.runCommand("gamemode spectator @p");s.runCommand("tp @p "+(at.getX()+3.5)+" "+(at.getY()+5)+" "+(at.getZ()+.5));c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getX()-at.getX())<5&&Math.abs(mc.player.getZ()-at.getZ())<2&&mc.level.hasChunk(at.getX()>>4,at.getZ()>>4),3600);c.waitTicks(65);
    s.computeOnServer(sv->{check(sv.overworld().getBlockState(at).is(chaos?OlympusBosses.CHAOS_ALTAR:OlympusBosses.CRONUS_ALTAR),"actual generated altar "+name);return true;});
    Item key=chaos?OlympusBosses.VOID_GERM:OlympusBosses.TITAN_WRIT;
    if(chaos){stage(s,at,GameType.SURVIVAL,key);c.waitTicks(8);use(c,at);s.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();check(nearby(l,at).isEmpty()&&p.getMainHandItem().is(key)&&credits(l,p).equals(baseline),"unbound Survival Germ correctly rejected and retained");return true;});}
    stage(s,at,GameType.CREATIVE,key);c.waitTicks(8);int id=activate(c,s,at,chaos,key,true);duplicate(c,s,at,id,key);shot(c,root.resolve(name+"-creative-ritual.png"));
    if(chaos){
      // Also test the normal no-command cleanup path, then practice summoning with the alternate token.
      stage(s,at,GameType.CREATIVE,null);c.waitTicks(5);c.getInput().holdKey(o->o.keyShift);try{c.waitTicks(3);use(c,at);}finally{c.getInput().releaseKey(o->o.keyShift);}c.waitTicks(5);
      s.computeOnServer(sv->{check(nearby(sv.overworld(),at).isEmpty(),"sneak empty-hand practice dismissal");return true;});
      stage(s,at,GameType.CREATIVE,OlympusBosses.ORIGIN_SIGIL);c.waitTicks(8);id=activate(c,s,at,true,OlympusBosses.ORIGIN_SIGIL,true);
    }
    killAfterIntro(c,s,id);s.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();check(credits(l,p).equals(baseline),"Creative practice victory has no ledger, unlock, or loot credit "+name);return true;});
    System.out.println("CREATIVE RITUAL PASS "+name+" actual altar right-click, intact offering, duplicate guard, full intro, Survival practice defeat with ledger unchanged");
    if(!chaos){stage(s,at,GameType.SURVIVAL,OlympusBosses.TITAN_WRIT);c.waitTicks(8);int real=activate(c,s,at,false,OlympusBosses.TITAN_WRIT,false);s.computeOnServer(sv->{var l=sv.overworld();check(ledger(l,l.players().getFirst(),"active")>0,"legitimate Survival ledger opens");return true;});killAfterIntro(c,s,real);s.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();check(ledger(l,p,"active")==0&&ledger(l,p,"won_cronus")>0,"legitimate Survival victory settles and earns progression");return true;});System.out.println("SURVIVAL RITUAL PASS unbound Chaos refused, actual Chronos progression retained");}
   }
   System.out.println("ALPHA PASS Creative ritual both generated temples and unchanged Survival progression");
  }
 }
}
