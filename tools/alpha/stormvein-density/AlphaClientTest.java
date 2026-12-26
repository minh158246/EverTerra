package everterra.alpha;
import com.everterra.next.mining.StormveinWorld;
import com.everterra.next.worldgen.KunlunRegion;
import com.everterra.next.worldgen.KunlunWorld;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean b,String msg){if(!b)throw new IllegalStateException(msg);}
 static int[] scan(ServerLevel l,int x,int z){
  int chunks=0,storm=0,emerald=0,exposed=0,sky=0,stormChunks=0,emeraldChunks=0,nonNatural=0,emeraldThunder=0,stormThunder=0;
  BlockPos nearestSky=null;double bestSky=Double.POSITIVE_INFINITY;
  for(int cz=(z>>4)-4;cz<=(z>>4)+4;cz++)for(int cx=(x>>4)-4;cx<=(x>>4)+4;cx++){
   var chunk=l.getChunkSource().getChunkNow(cx,cz);if(chunk==null)continue;chunks++;
   boolean sc=false,ec=false;var sections=chunk.getSections();
   for(int i=0;i<sections.length;i++){
    var sec=sections[i];if(!sec.maybeHas(st->st.is(StormveinWorld.ORE)||st.is(Blocks.EMERALD_ORE)||st.is(Blocks.DEEPSLATE_EMERALD_ORE)))continue;
    int sy=(l.getMinY()>>4)+i;
    for(int yy=0;yy<16;yy++)for(int zz=0;zz<16;zz++)for(int xx=0;xx<16;xx++){
     var st=sec.getBlockState(xx,yy,zz);boolean sv=st.is(StormveinWorld.ORE),em=st.is(Blocks.EMERALD_ORE)||st.is(Blocks.DEEPSLATE_EMERALD_ORE);if(!sv&&!em)continue;
     var pos=new BlockPos((cx<<4)+xx,(sy<<4)+yy,(cz<<4)+zz);
     boolean thunder=l.getBiome(pos).is(KunlunWorld.THUNDER);
     if(em){emerald++;ec=true;if(thunder)emeraldThunder++;continue;}
     storm++;sc=true;if(thunder)stormThunder++;if(!st.getValue(StormveinWorld.NATURAL))nonNatural++;
     boolean air=false,openSky=false;for(var d:Direction.values()){var p=pos.relative(d);if(l.hasChunkAt(p)&&l.getBlockState(p).isAir()){air=true;if(l.canSeeSky(p))openSky=true;}}
     if(air)exposed++;if(openSky){sky++;
      double distance=(pos.getX()-x)*(double)(pos.getX()-x)+(pos.getZ()-z)*(double)(pos.getZ()-z);
      if(l.getBlockState(pos.above()).isAir()&&l.canSeeSky(pos.above())&&distance<bestSky){bestSky=distance;nearestSky=pos.immutable();}
     }
    }
   }
   if(sc)stormChunks++;if(ec)emeraldChunks++;
  }
  System.out.println("DENSITY seed="+l.getSeed()+" chunks="+chunks+" storm="+storm+" emerald="+emerald+" stormChunks="+stormChunks+" emeraldChunks="+emeraldChunks+" exposed="+exposed+" skyExposed="+sky+" stormActualBiome="+stormThunder+" emeraldActualBiome="+emeraldThunder+" nonNatural="+nonNatural);
  check(chunks==81,"sample chunks not fully loaded");check(nonNatural==0,"natural state missing");check(storm>0&&emerald>0,"ore absent");check(nearestSky!=null,"no reachable sky-exposed ore");
  check(StormveinWorld.findExposedNatural(l,nearestSky.above())!=null,"surface ore did not activate hazard detection");
  System.out.println("DENSITY EXPOSED SITE "+nearestSky+" hazardDetection=PASS");
  return new int[]{storm,emerald,sky,nearestSky.getX(),nearestSky.getY(),nearestSky.getZ()};
 }
 public void runTest(ClientGameTestContext client){
  var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:everterra"));
  client.runOnClient(mc->{mc.options.renderDistance().set(7);mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(45);mc.options.enableVsync().set(false);});
  long[] seeds={42L,-4248324556238751128L};int[][] sites={{-2304,9600},{-3000,-14472}};int storm=0,emerald=0,sky=0;
  for(int i=0;i<seeds.length;i++){long seed=seeds[i];int x=sites[i][0],z=sites[i][1];
   try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Stormvein density "+seed);settings.setSeed(Long.toString(seed));settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
    var server=world.getServer();client.waitFor(mc->mc.player!=null&&mc.level!=null,2000);server.runCommand("gamemode spectator @a");server.runCommand("tp @a "+x+" 250 "+z);
    client.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-x)<2&&Math.abs(mc.player.getZ()-z)<2&&mc.level.hasChunk(x>>4,z>>4),2000);client.waitTicks(160);
    int[] r=server.computeOnServer(s->{var l=s.overworld();var y=l.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);check(l.getBiome(new BlockPos(x,y,z)).is(KunlunWorld.THUNDER),"wrong site");return scan(l,x,z);});
    storm+=r[0];emerald+=r[1];sky+=r[2];
    server.runCommand("tp @a "+(r[3]+4.5)+" "+(r[4]+4)+" "+(r[5]+4.5)+" 135 42");
    client.waitTicks(80);
    var file=client.computeOnClient(mc->mc.gameDirectory.toPath()).resolve("stormvein-outcrop-"+seed+".png");
    var f=new java.util.concurrent.CompletableFuture<Void>();
    client.runOnClient(mc->net.minecraft.client.Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(file);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));
    client.waitFor(mc->f.isDone(),120);f.join();
   }
  }
  double ratio=storm/(double)emerald;
  System.out.println("DENSITY TOTAL storm="+storm+" emerald="+emerald+" ratio="+ratio+" skyExposed="+sky);
  check(ratio>=.65&&ratio<=1.50,"not comparable to emerald: "+ratio);check(sky>=12,"not enough actual sky-exposed ore: "+sky);
  System.out.println("ALPHA PASS stormvein-density");
 }
}

