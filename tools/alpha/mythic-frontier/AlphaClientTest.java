
package everterra.alpha;
import com.everterra.next.worldgen.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.levelgen.Heightmap;
import java.nio.file.Path;import java.util.*;import java.util.concurrent.CompletableFuture;
public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean b,String msg){if(!b)throw new IllegalStateException(msg);}
 static void shot(ClientGameTestContext c,Path p){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(p);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),160);f.join();}
 public void runTest(ClientGameTestContext c){
  var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:everterra"));
  var root=c.computeOnClient(mc->mc.gameDirectory.toPath());c.runOnClient(mc->{mc.options.renderDistance().set(7);mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(45);mc.options.enableVsync().set(false);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Mythic frontier");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,2000);server.runCommand("gamemode spectator @a");server.runCommand("time set 6000");server.runCommand("weather clear 100000");
   int[][] locations=server.computeOnServer(s->{var l=s.overworld();int[][] result=new int[MythicFrontier.Zone.values().length][3];
    for(var z:MythicFrontier.Zone.values()){
     var id=Identifier.parse("everterra_next:"+z.id);
     var pos=MythicFrontierSearch.find(l,b->b.unwrapKey().orElseThrow().identifier().equals(id),new BlockPos(0,90,0),65536);
     check(pos!=null,"no biome "+z.id);
     var p=pos.getFirst();StringBuilder feedback=new StringBuilder();
     var sender=new net.minecraft.commands.CommandSource(){public void sendSystemMessage(net.minecraft.network.chat.Component msg){feedback.append(msg.getString());}public boolean acceptsSuccess(){return true;}public boolean acceptsFailure(){return true;}public boolean shouldInformAdmins(){return false;}};
     s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSource(sender).withPosition(new net.minecraft.world.phys.Vec3(p.getX(),p.getY(),p.getZ())),"locate biome everterra_next:"+z.id);
     check(feedback.toString().contains("[")&&!feedback.toString().contains("Could not find"),"locate failed "+z.id+" "+feedback);
     System.out.println("FRONTIER LOCATE PASS "+z.id+" "+p+" "+feedback);
     result[z.ordinal()]=new int[]{p.getX(),p.getY(),p.getZ()};
    }return result;});
   if(Boolean.getBoolean("everterra.alpha.headOnly")){
    var pools=server.computeOnServer(s->{var l=s.overworld();var m=new MythicFrontier(l.getSeed());var k=new KunlunRegion(l.getSeed());var pg=new PenglaiRegion(l.getSeed());var state=l.getChunkSource().randomState();var results=new ArrayList<int[]>();
     for(var zone:new MythicFrontier.Zone[]{MythicFrontier.Zone.REMEMBRANCE_VALE,MythicFrontier.Zone.ABYSS,MythicFrontier.Zone.URD_MEADOW,MythicFrontier.Zone.MIMIR_HOLLOW,MythicFrontier.Zone.HVERGELMIR_RIDGE}){
      int[] guide=locations[zone.ordinal()];int cx=Math.floorDiv(guide[0],MythicFrontier.SPAN),cz=Math.floorDiv(guide[2],MythicFrontier.SPAN);int[] found=null;
      for(var a:m.candidates(cx,cz))for(int dx=-75;dx<=75;dx+=12)for(int dz=-75;dz<=75;dz+=12){
       int x=a[0]+dx,z=a[1]+dz;var f=m.sample(x,z);if(f.zone()!=zone||f.pool()<.97)continue;
       double base=state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-63;double blend=f.blend(base,base>12?k.sample(x,z).weight():0,base<-8?pg.sample(x,z).weight():0);
       if(blend<.99)continue;double h=state.sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);if(h>f.stage()-2||h<f.stage()-8)continue;
       found=new int[]{x,f.stage(),z,zone.ordinal()};break;
      }
      check(found!=null,"no model pool "+zone);results.add(found);System.out.println("FRONTIER POOL MODEL "+zone+" "+Arrays.toString(found));
     }return results;});
    for(var pool:pools){int x=pool[0],y=pool[1],z=pool[2];var zone=MythicFrontier.Zone.values()[pool[3]];server.runCommand("tp @a "+x+" "+(y+30)+" "+z+" 0 42");c.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-x)<3&&Math.abs(mc.player.getZ()-z)<3&&mc.level.hasChunk(x>>4,z>>4),2000);c.waitTicks(85);
     server.computeOnServer(s->{var l=s.overworld();var pos=new BlockPos(x,y,z);var fluid=l.getFluidState(pos);check(fluid.is(zone==MythicFrontier.Zone.ABYSS?net.minecraft.tags.FluidTags.LAVA:net.minecraft.tags.FluidTags.WATER),"pool fluid missing "+zone+" "+fluid);
      check(fluid.isSource(),"pool source missing "+zone);
      System.out.println("FRONTIER POOL PASS "+zone+" "+pos+" "+fluid);return true;});
     shot(c,root.resolve("pool-"+zone.id+".png"));
    }
    System.out.println("ALPHA PASS mythic-frontier pools");return;
   }
   for(var z:MythicFrontier.Zone.values()){
    var p=locations[z.ordinal()];int x=p[0],y=p[1],zz=p[2];server.runCommand("tp @a "+x+" "+(y+48)+" "+zz+" 0 40");c.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-x)<3&&Math.abs(mc.player.getZ()-zz)<3&&mc.level.hasChunk(x>>4,zz>>4),2000);c.waitTicks(75);
    int top=server.computeOnServer(s->{var l=s.overworld();int h=l.getHeight(Heightmap.Types.WORLD_SURFACE,x,zz);var id=l.getBiome(new BlockPos(x,h,zz)).unwrapKey().orElseThrow().identifier();
     check(id.equals(Identifier.parse("everterra_next:"+z.id)),"actual biome "+z.id+" -> "+id);check(h>=64,"submerged zone "+z.id);check(l.getFluidState(new BlockPos(x,h-1,zz)).isEmpty(),"surface flooded "+z.id);
     System.out.println("FRONTIER TERRAIN PASS "+z.id+" "+x+" "+h+" "+zz+" block="+l.getBlockState(new BlockPos(x,h-1,zz)));return h;});
    server.runCommand("tp @a "+x+" "+(top+27)+" "+(zz-15)+" 0 25");c.waitTicks(45);shot(c,root.resolve(z.id+".png"));
   }
   var monuments=server.computeOnServer(s->{var l=s.overworld();var sites=new ArrayList<MythicFrontierWorld.Site>();
    for(var zone:MythicFrontier.Zone.values()){
     var near=MythicFrontierWorld.nearest(l,new BlockPos(0,90,0),zone);check(near!=null,"no monument "+zone);
     sites.add(near);
     var feedback=new StringBuilder();var sender=new net.minecraft.commands.CommandSource(){public void sendSystemMessage(net.minecraft.network.chat.Component msg){feedback.append(msg.getString());}public boolean acceptsSuccess(){return true;}public boolean acceptsFailure(){return true;}public boolean shouldInformAdmins(){return false;}};
     s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSource(sender).withPosition(new net.minecraft.world.phys.Vec3(near.x(),near.y(),near.z())),"everterra myths locate "+MythicFrontierWorld.structureId(zone));
     check(feedback.toString().contains("["),"structure command failed "+zone+" "+feedback);System.out.println("FRONTIER STRUCTURE LOCATE PASS "+near);
    }return sites;});
   for(var site:monuments){
    int x=site.x(),y=site.y(),z=site.z();server.runCommand("tp @a "+x+" "+(y+30)+" "+z+" 0 40");c.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-x)<3&&Math.abs(mc.player.getZ()-z)<3&&mc.level.hasChunk(x>>4,z>>4),2000);c.waitTicks(65);
    server.computeOnServer(s->{var l=s.overworld();int count=0;
     for(int dz=-site.radius();dz<=site.radius();dz++)for(int dx=-site.radius();dx<=site.radius();dx++)for(int yy=1;yy<=2;yy++){
      var pos=new BlockPos(x+dx,y+yy,z+dz);
      if(l.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity chest){
       check(PenglaiLoot.key(MythicFrontierWorld.structureId(site.zone())).equals(chest.getLootTable()),"wrong loot "+site);
       check(l.getBlockState(pos.below()).isSolidRender(),"unsupported chest "+site);count++;System.out.println("FRONTIER CHEST PASS "+site.zone()+" "+pos);}
     }check(count==1,"expected one chest "+site+" got "+count);return true;});
    server.runCommand("tp @a "+(x+20)+" "+(y+15)+" "+(z+22)+" 138 25");c.waitTicks(45);shot(c,root.resolve(MythicFrontierWorld.structureId(site.zone())+".png"));
   }
   System.out.println("ALPHA PASS mythic-frontier");
  }
 }
}
