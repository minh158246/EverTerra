package everterra.alpha;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.LevelStorageSource;
import java.nio.file.*;
import java.util.Set;
public final class HeightNativeTest implements FabricClientGameTest {
 static void ck(boolean ok,String m){if(!ok)throw new AssertionError(m);}
 @Override public void runTest(ClientGameTestContext c){
  boolean c9=net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("everterra_c9");
  var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse(c9?"everterra_next:nine_heavens":"minecraft:normal"));
  ck(!Boolean.getBoolean("everterra.height14400"),"must work without JVM flag");
  try{
   var root=net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir();
   var fixture=root.resolve("fixture-saves");var old=fixture.resolve("old");
   Files.createDirectories(old); Files.writeString(old.resolve("level.dat"),"do-not-modify");
   var storage=LevelStorageSource.createDefault(fixture);
   boolean blocked=false;
   try(var access=storage.createAccess("old")){throw new AssertionError("old world accepted");}
   catch(IllegalStateException e){blocked=e.getMessage().contains("Refusing existing unmarked");}
   ck(blocked && Files.readString(old.resolve("level.dat")).equals("do-not-modify") && !Files.exists(old.resolve("everterra-height14400.world")),"old save not untouched");
   var opposite=fixture.resolve("opposite"); Files.createDirectories(opposite);
   Files.writeString(opposite.resolve("everterra-height14400.world"),c9?"EverTerra-HeightEngine-v1:24/16/24;section-int;X/Z=8000000":"EverTerra-C9-P144:24/16/24;section-int;X/Z=8000000");
   blocked=false;try(var access=storage.createAccess("opposite")){throw new AssertionError("wrong mode accepted");}catch(IllegalStateException e){blocked=e.getMessage().contains("Wrong Height Engine save format");}
   ck(blocked,"mixed mode save not blocked");
   System.out.println("HEIGHT ENGINE GUARD PASS old and opposite mode");
  }catch(Exception e){throw new RuntimeException(e);}
  c.runOnClient(mc->{mc.options.renderDistance().set(2);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(30);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Height Engine native");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,4800);
   ck(c.computeOnClient(mc->mc.level.getMinY()==-2032&&mc.level.getMaxY()==14399&&mc.level.getHeight()==16432),"client bounds");
   ck(server.computeOnServer(s->s.overworld().getMinY()==-2032&&s.overworld().getMaxY()==14399),"server bounds");
   if(c9){
    ck(server.computeOnServer(s->s.overworld().getBlockState(new BlockPos(-15192,100,8712))!=null),"C9 server running");
    server.runCommand("execute as @a at @s run c9 layer 9");
    c.waitFor(mc->Math.abs(mc.player.getY()-13825)<8,2400);
    System.out.println("HEIGHT ENGINE C9 LAYER9 PASS "+c.computeOnClient(mc->mc.player.getY()));
   }
   for(int y:new int[]{-2032,9999,14397}){
    final int fy=y;
    ck(server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();l.getChunk(0,0);
     for(int z=5;z<=9;z++)for(int x=5;x<=9;x++)l.setBlock(new BlockPos(x,fy,z),Blocks.QUARTZ_BLOCK.defaultBlockState(),3);
     l.setBlock(new BlockPos(7,fy+1,10),Blocks.SEA_LANTERN.defaultBlockState(),3);
     p.getAbilities().flying=false;p.onUpdateAbilities();p.teleportTo(l,7.5,fy+1,7.5,Set.of(),0,8,false);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);return true;}),"server placement");
    c.waitFor(mc->mc.level.hasChunk(0,0)&&Math.abs(mc.player.getY()-(fy+1))<.2&&mc.player.onGround()&&mc.level.getBlockState(new BlockPos(7,fy+1,10)).is(Blocks.SEA_LANTERN),2400);
    ck(c.computeOnClient(mc->mc.player.onGround()&&mc.level.getBlockState(new BlockPos(7,fy,7)).is(Blocks.QUARTZ_BLOCK)),"collisions");
    System.out.println("HEIGHT ENGINE CLIENT PASS Y="+(fy+1));
   }
   System.out.println("HEIGHT ENGINE NATIVE PASS "+(c9?"C9":"standalone"));
  }
 }
}
