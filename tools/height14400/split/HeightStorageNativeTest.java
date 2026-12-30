package everterra.alpha;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelStorageSource;
import java.io.IOException;
import java.nio.file.*;
import java.util.Optional;

public final class HeightStorageNativeTest implements FabricClientGameTest {
 static void ck(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void blocked(LevelStorageSource s,String id,String message,boolean validate)throws Exception{
   boolean blocked=false;
   try(var access=validate?s.validateAndCreateAccess(id):s.createAccess(id)){throw new AssertionError("Unsafe save accepted "+id);}
   catch(IOException e){blocked=e.getMessage().contains(message);}
   ck(blocked,"Failed guard "+id);
 }
 @Override public void runTest(ClientGameTestContext c){
   try {
     var root=FabricLoader.getInstance().getGameDir().toRealPath();
     boolean c9=FabricLoader.getInstance().isModLoaded("everterra_c9");
     Path external=root.resolveSibling(root.getFileName()+"-external-saves").toRealPath();
     ck(!external.startsWith(root),"External fixture must be outside gameDir");
     var storage=LevelStorageSource.createDefault(external);
     Path old=external.resolve("old");Files.createDirectories(old);Files.writeString(old.resolve("level.dat"),"unchanged");
     blocked(storage,"old","Refusing existing unmarked",false);
     blocked(storage,"old","Refusing existing unmarked",true);
     ck(Files.readString(old.resolve("level.dat")).equals("unchanged")&&!Files.exists(old.resolve("everterra-height14400.world")),"old save modified");
     Path opposite=external.resolve("opposite");Files.createDirectories(opposite);
     String other=c9?"EverTerra-HeightEngine-v1:24/16/24;section-int;X/Z=8000000":"EverTerra-C9-P144:24/16/24;section-int;X/Z=8000000";
     Files.writeString(opposite.resolve("everterra-height14400.world"),other);
     blocked(storage,"opposite","Wrong Height Engine save format",true);
     ck(Files.readString(opposite.resolve("everterra-height14400.world")).equals(other),"mixed save marker modified");
     blocked(storage,"../escaped","Invalid world location",false);
     blocked(storage,"redirect/../escaped","Invalid world location",false);
     ck(!Files.exists(external.getParent().resolve("escaped")),"escape written");
     blocked(storage,"redirect","World folder cannot be a redirect",false);
     ck(!Files.exists(external.resolveSibling(root.getFileName()+"-outside-target").resolve("everterra-height14400.world")),"junction target marked");
     try(var a=storage.createAccess("external-fresh")){}
     ck(Files.exists(external.resolve("external-fresh/everterra-height14400.world")),"external marker absent");
     try(var a=storage.validateAndCreateAccess("external-fresh")){}
     System.out.println("HEIGHT STORAGE PASS direct external create/reopen; old/mixed/traversal/junction blocked");

     // Simulate a launcher whose LevelStorageSource is outside its game directory.
     c.runOnClient(mc->{
       var field=Minecraft.class.getDeclaredField("levelSource");field.setAccessible(true);field.set(mc,storage);
       ck(mc.getLevelSource()==storage,"test failed to install alternate storage");
       var create=CreateWorldScreen.class.getDeclaredMethod("createNewWorldDirectory",Minecraft.class,String.class,Path.class);
       create.setAccessible(true);
       ck(((Optional<?>)create.invoke(null,mc,"old",null)).isEmpty(),"vanilla UI must handle rejection without throwing");
       ck(((Optional<?>)create.invoke(null,mc,"opposite",null)).isEmpty(),"vanilla UI must handle wrong format");
       try(var handle=(LevelStorageSource.LevelStorageAccess)((Optional<?>)create.invoke(null,mc,"ui-fresh",null)).orElseThrow()){}
       ck(Files.exists(external.resolve("ui-fresh/everterra-height14400.world")),"UI create outside root failed");
     });
     System.out.println("HEIGHT STORAGE PASS vanilla createNewWorldDirectory external + rejected saves");
     c.runOnClient(mc->{mc.options.renderDistance().set(2);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(30);});
     var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse(c9?"everterra_next:nine_heavens":"minecraft:normal"));
     TestWorldSave saved;
     BlockPos probe=new BlockPos(7,9999,7);
     try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Storage Fix External");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());}).create()){
       c.waitFor(mc->mc.player!=null&&mc.level!=null,4800);
       saved=world.getWorldSave();
       ck(saved.getSaveDirectory().toRealPath().startsWith(external),"Actual world not created in external storage: "+saved.getSaveDirectory());
       ck(c.computeOnClient(mc->mc.level.getMinY()==-2032&&mc.level.getMaxY()==14399),"client height");
       ck(world.getServer().computeOnServer(s->{var l=s.overworld();return l.getMinY()==-2032&&l.getMaxY()==14399&&l.setBlock(probe,Blocks.SEA_LANTERN.defaultBlockState(),3);}),"height block placement");
       System.out.println("HEIGHT STORAGE PASS actual world creation outside game directory");
     }
     try(var reopened=saved.open()){
       c.waitFor(mc->mc.player!=null&&mc.level!=null,4800);
       ck(reopened.getServer().computeOnServer(s->s.overworld().getBlockState(probe).is(Blocks.SEA_LANTERN)),"high Y block not persisted");
       ck(c.computeOnClient(mc->mc.level.getHeight()==16432),"reload bounds");
       System.out.println("HEIGHT STORAGE NATIVE PASS "+(c9?"C9":"standalone")+" actual create/reload and Y=9999 block preserved");
     }
   }catch(Exception e){throw new RuntimeException(e);}
 }
}
