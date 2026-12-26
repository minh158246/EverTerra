package everterra.alpha;
import com.everterra.next.worldgen.*;
import com.everterra.next.mining.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean b,String msg){if(!b)throw new IllegalStateException(msg);}
 static void shot(ClientGameTestContext c,Path p){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(p);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),120);f.join();}
 static int verifyThermalRim(net.minecraft.server.level.ServerLevel l,int x,int z,int stage){
   var model=new KunlunRegion(l.getSeed());var q=new java.util.ArrayDeque<BlockPos>();var seen=new java.util.HashSet<BlockPos>();
   q.add(new BlockPos(x,stage,z));int n=0;
   while(!q.isEmpty()){
     var p=q.removeFirst();if(!seen.add(p))continue;
     check(Math.abs(p.getX()-x)<65&&Math.abs(p.getZ()-z)<65,"thermal water plane escapes local basin");
     check(l.hasChunk(p.getX()>>4,p.getZ()>>4),"unloaded thermal rim");
     int bed=l.getHeight(Heightmap.Types.OCEAN_FLOOR,p.getX(),p.getZ())-1;
     if(bed>=stage)continue;
     check(model.sample(p.getX(),p.getZ()).spring()>.04,"thermal water plane escapes mineral rim "+p);
     n++;for(var d:java.util.List.of(Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST))q.add(p.relative(d));
   }
   check(n>=16,"thermal pool too small: "+n);return n;
 }
 public void runTest(ClientGameTestContext client){
  var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:everterra"));
  var root=client.computeOnClient(mc->mc.gameDirectory.toPath());
  client.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(45);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  String[] names={"kunlun_foothills","kunlun_alpine_meadow","kunlun_scree","kunlun_glacier","kunlun_thunder_valley","kunlun_jade_gorge","kunlun_salt_basin","kunlun_thermal_springs"};
  int[][] coords={{7738,120,2747},{7866,157,2619},{7802,164,2619},{7866,254,3067},{7738,107,2811},{7738,175,2363},{9482,107,2667},{7690,95,2843}};
  try(var world=client.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("EverTerra Kunlun region");settings.setSeed("-6340309361014843595");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();client.waitFor(mc->mc.player!=null&&mc.level!=null,2000);
   server.runCommand("gamemode spectator @a");server.runCommand("weather clear 100000");server.runCommand("time set 6000");
   server.computeOnServer(s->{var l=s.overworld();var gen=l.getChunkSource().getGenerator();check(PlanetTerrainDensity.usesKunlun(gen),"preset uses wrong terrain");check(gen.getBiomeSource() instanceof KunlunBiomeSource,"wrong biome source");
    var resolver=gen.getBiomeSource().createCachingResolver(l.getChunkSource().randomState());
    var state=l.getChunkSource().randomState();
    for(int i=0;i<names.length;i++){
       int[] prior=coords[i];var expected=Identifier.parse("everterra_next:"+names[i]);
       // Preserve the test neighborhood while picking a true biome interior: small
       // ridge changes can move a quart-cell border by several blocks.
       if(i<6){
         int[] best=null;int distance=Integer.MAX_VALUE;
         for(int dz=-128;dz<=128;dz+=4)for(int dx=-128;dx<=128;dx+=4){
           int d=dx*dx+dz*dz;if(d>=distance)continue;
           int x=(prior[0]+dx)&~3,z=(prior[2]+dz)&~3;
           int y=(int)Math.ceil(state.sampleBlockValueUncached(PlanetTerrainDensity.KUNLUN_HEIGHT,x,0,z));
           boolean interior=true;
           for(int qz=-1;qz<=1;qz++)for(int qx=-1;qx<=1;qx++)if(!resolver.getNoiseBiome((x>>2)+qx,y>>2,(z>>2)+qz).unwrapKey().orElseThrow().identifier().equals(expected))interior=false;
           if(interior){distance=d;best=new int[]{x+2,y,z+2};}
         }
         check(best!=null,"no actual interior near prior site for "+names[i]);coords[i]=best;
         System.out.println("KUNLUN TEST SITE "+names[i]+" shift="+Math.sqrt(distance));
       }
       int[] p=coords[i];var actual=resolver.getNoiseBiome(p[0]>>2,p[1]>>2,p[2]>>2).unwrapKey().orElseThrow().identifier();
       check(actual.equals(expected),"sampler "+names[i]+" got "+actual);
       System.out.println("KUNLUN RESOLVER PASS "+names[i]+" "+p[0]+" "+p[1]+" "+p[2]);
    }
    var thunder=l.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(ResourceKey.create(Registries.BIOME,Identifier.parse("everterra_next:kunlun_thunder_valley")));
    var jade=l.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(ResourceKey.create(Registries.BIOME,Identifier.parse("everterra_next:kunlun_jade_gorge")));
    var stormFeature=ResourceKey.create(Registries.PLACED_FEATURE,Identifier.parse("everterra_next:ore_stormvein_mountain"));
    var nephriteFeature=ResourceKey.create(Registries.PLACED_FEATURE,Identifier.parse("everterra_next:ore_nephrite_mountain"));
    check(thunder.value().getGenerationSettings().features().stream().flatMap(h->h.stream()).anyMatch(h->h.is(stormFeature)),"Stormvein placement absent");
    check(jade.value().getGenerationSettings().features().stream().flatMap(h->h.stream()).anyMatch(h->h.is(nephriteFeature)),"Nephrite placement absent");
    System.out.println("KUNLUN ORE PASS assigned to correct biome");
    for(String name:names){
      StringBuilder feedback=new StringBuilder();
      net.minecraft.commands.CommandSource sender=new net.minecraft.commands.CommandSource(){
        public void sendSystemMessage(net.minecraft.network.chat.Component msg){feedback.append(msg.getString());}
        public boolean acceptsSuccess(){return true;}
        public boolean acceptsFailure(){return true;}
        public boolean shouldInformAdmins(){return false;}
      };
      s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSource(sender).withPosition(new net.minecraft.world.phys.Vec3(7738,130,2811)),"locate biome everterra_next:"+name);
      check(feedback.toString().contains("[")&&!feedback.toString().contains("Could not find"),"locate "+name+" failed "+feedback);
      System.out.println("KUNLUN LOCATE PASS "+name+" "+feedback);
    }
    return true;});
   for(int index:new int[]{3,7,5,4,6,1,2,0}){
      int[] p=coords[index];int x=p[0],z=p[2],y=p[1];String name=names[index];
      server.runCommand("tp @a "+x+" "+(y+65)+" "+z+" 0 23");
      client.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-x)<2&&Math.abs(mc.player.getZ()-z)<2&&mc.level.hasChunk(x>>4,z>>4),2000);
      client.waitTicks(70);
      int surface=server.computeOnServer(s->{var l=s.overworld();int actualY=l.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);var id=l.getBiome(new BlockPos(x,actualY,z)).unwrapKey().orElseThrow().identifier();
       check(id.equals(Identifier.parse("everterra_next:"+name)),"actual "+name+" got "+id+" at "+actualY);
       check(Math.abs(actualY-y)<22,"terrain not matching model "+name+" expected "+y+" got "+actualY);
       if(index==6||index==7){int water=index==6?108:new KunlunRegion(l.getSeed()).sample(x,z).springWater();var site=new BlockPos(x,water,z);check(l.getFluidState(site).is(FluidTags.WATER),"pool has no water "+name+" y="+actualY);check(!com.everterra.next.ecology.coastal.CoastalWorld.allowsFreshwater(l,site,true),"pool admits freshwater recruitment");if(index==7){var lake=com.everterra.next.worldgen.geography.water.LakeWaterWorld.sample(l,site,true);check(lake!=null&&lake.column().surfaceTemperature()>35,"thermal water not warm");check(water<120,"regression: fixed-height perched pool");int connected=verifyThermalRim(l,x,z,water);System.out.println("KUNLUN THERMAL RIM PASS stage="+water+" connected columns="+connected);}System.out.println("KUNLUN POOL PASS "+name);}
       int wet=0,columns=0,maxRun=0,ice=0;
       for(int dz=-24;dz<=24;dz++){int run=0;for(int dx=-24;dx<=24;dx++){int xx=x+dx,zz=z+dz;if(!l.hasChunk(xx>>4,zz>>4))continue;int yy=l.getHeight(Heightmap.Types.WORLD_SURFACE,xx,zz)-1;columns++;
           var top=l.getBlockState(new BlockPos(xx,yy,zz));if(top.is(net.minecraft.world.level.block.Blocks.BLUE_ICE)||top.is(net.minecraft.world.level.block.Blocks.PACKED_ICE)||top.is(net.minecraft.world.level.block.Blocks.ICE))ice++;
           if(l.getFluidState(new BlockPos(xx,yy,zz)).is(FluidTags.WATER)){wet++;run++;maxRun=Math.max(maxRun,run);}else run=0;
       }}
       System.out.println("KUNLUN WATER COVER "+name+" wet="+wet+"/"+columns+" longest wet cross-section="+maxRun);
       if(index==3){System.out.println("KUNLUN GLACIER ICE COVER "+ice+"/"+columns);check(ice<columns*.42,"ice sheet still dominates glacier");}
       if(index==4){int n=KunlunWorld.spawnBurst(l,new BlockPos(x,actualY,z),2);check(n>=4&&n<=10,"Thunderfall burst regression "+n);}
       System.out.println("KUNLUN TERRAIN PASS "+name+" "+x+" "+actualY+" "+z+" surface="+l.getBlockState(new BlockPos(x,actualY-1,z)));
       return actualY;
      });
      server.runCommand("tp @a "+x+" "+(surface+(index==7?53:30))+" "+(z-(index==7?36:24))+" 0 "+(index==7?57:24));client.waitTicks(24);shot(client,root.resolve(name+".png"));
      if(index==4){server.runCommand("tp @a 7738 150 2811 0 40");client.waitTicks(30);shot(client,root.resolve("old-perched-spring-site.png"));}
   }
   System.out.println("ALPHA PASS kunlun");
  }
 }
}



