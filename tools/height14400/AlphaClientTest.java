package everterra.alpha;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean ok,String msg){if(!ok)throw new IllegalStateException(msg);}
 static void shot(ClientGameTestContext c,String name){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(Path.of(name));f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),200);f.join();}
 @Override public void runTest(ClientGameTestContext c){
  var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:nine_heavens"));
  c.runOnClient(mc->{mc.options.renderDistance().set(4);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(40);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Nine Heavens 14400 Experimental");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,4800);
   check(c.computeOnClient(mc->mc.level.getMinY()==-2032&&mc.level.getMaxY()==14399&&mc.level.getHeight()==16432),"client dimension sync");
   server.runCommand("time set 6000");server.runCommand("weather clear");server.runCommand("gamerule minecraft:spawn_mobs false");
   for(int y:new int[]{9999,13823,14014,14397}){
    final int fy=y;
    server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();l.getChunk(0,0);
     for(int z=1;z<=13;z++)for(int x=1;x<=13;x++)l.setBlock(new BlockPos(x,fy,z),(x==1||x==13||z==1||z==13?Blocks.SEA_LANTERN:Blocks.QUARTZ_BLOCK).defaultBlockState(),3);
     l.setBlock(new BlockPos(7,fy+1,11),Blocks.AMETHYST_BLOCK.defaultBlockState(),3);
     l.setBlock(new BlockPos(7,fy+2,11),Blocks.SEA_LANTERN.defaultBlockState(),3);
     p.getAbilities().flying=false;p.onUpdateAbilities();p.teleportTo(l,7.5,fy+1,6.5,Set.of(),0,8,false);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);return true;});
    c.waitFor(mc->mc.level.hasChunk(0,0)&&Math.abs(mc.player.getY()-(fy+1))<.05&&mc.player.onGround()&&mc.level.getBlockState(new BlockPos(7,fy+2,11)).is(Blocks.SEA_LANTERN),2400);
    c.waitTicks(120);
    check(c.computeOnClient(mc->mc.player.onGround()&&mc.level.getBlockState(new BlockPos(7,fy,7)).is(Blocks.QUARTZ_BLOCK)),"height platform collision and client chunk sync "+fy);
    server.runCommand("say Verified platform Y="+(fy+1));c.waitTicks(20);shot(c,"height-native-"+(fy+1)+".png");
    System.out.println("HEIGHT14400 CLIENT PASS actual position, collision, block section sync and screenshot y="+(fy+1));
   }
   System.out.println("ALPHA PASS P133 HEIGHT native client tall sections");
  }
 }
}




