package everterra.alpha;
import com.everterra.next.worldgen.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.levelgen.Heightmap;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean b,String msg){if(!b)throw new IllegalStateException(msg);}
 static void shot(ClientGameTestContext c,Path p){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(p);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),160);f.join();}
 static int rim(net.minecraft.server.level.ServerLevel l,int x,int z,int stage){
  var m=PenglaiWorld.model(l);var q=new ArrayDeque<BlockPos>();var seen=new HashSet<BlockPos>();q.add(new BlockPos(x,stage,z));int n=0;
  while(!q.isEmpty()){
   var p=q.removeFirst();if(!seen.add(p))continue;
   check(Math.abs(p.getX()-x)<65&&Math.abs(p.getZ()-z)<65,"spirit pool escapes rim");
   check(l.hasChunkAt(p),"unloaded spirit rim");
   int bed=l.getHeight(Heightmap.Types.OCEAN_FLOOR,p.getX(),p.getZ())-1;if(bed>=stage)continue;
   check(m.sample(p.getX(),p.getZ()).spring()>.04,"water plane escaped spring");n++;
   for(var d:Direction.Plane.HORIZONTAL)q.add(p.relative(d));
  }
  check(n>20,"empty spirit pool");return n;
 }
 static void waitLocation(ClientGameTestContext c,int x,int z,int ticks){
  c.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-x)<3&&Math.abs(mc.player.getZ()-z)<3&&mc.level.hasChunk(x>>4,z>>4),2000);
  c.waitTicks(ticks);
 }
 public void runTest(ClientGameTestContext c){
  var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:everterra"));
  var root=c.computeOnClient(mc->mc.gameDirectory.toPath());c.runOnClient(mc->{mc.options.renderDistance().set(7);mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(45);mc.options.enableVsync().set(false);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Penglai three sacred islands");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,2000);
   server.runCommand("gamemode spectator @a");server.runCommand("time set 6000");server.runCommand("weather clear 100000");
   int[][] sites=server.computeOnServer(s->{var l=s.overworld();var gen=l.getChunkSource().getGenerator();check(PlanetTerrainDensity.usesMythic(gen),"not mythic preset");
    var state=l.getChunkSource().randomState();var resolver=gen.getBiomeSource().createCachingResolver(state);var model=PenglaiWorld.model(l);
    var zones=PenglaiRegion.Zone.values();int[][] result=new int[zones.length][3];double[] scores=new double[zones.length];Arrays.fill(scores,-Double.MAX_VALUE);
    int[][] guide=new int[zones.length][2];double[] guideScore=new double[zones.length];Arrays.fill(guideScore,-Double.MAX_VALUE);
    for(int[] p:model.candidates(1,0)){
      int x=p[0],z=p[1];var sm=model.sample(x,z);double base=state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
      double h=state.sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);var zone=sm.zone(h,base);if(zone==null||base>=-20)continue;
      double score=switch(zone){
        case SPIRIT_SPRINGS -> sm.spring()>.88&&h<sm.springWater()-1&&h>sm.springWater()-9?100+sm.spring():-10000;
        case VEILED_SEA -> h<55?100*sm.weight():0;
        case PEARL_COAST -> -Math.abs(h-70);
        case CELESTIAL_PEAKS -> h;
        case CLOUD_TERRACES -> -Math.abs(h-125);
        case FANGZHANG_CLIFFS -> h;
        case YINGZHOU_VALE -> -Math.abs(h-101);
      };
      if(score>guideScore[zone.ordinal()]){guideScore[zone.ordinal()]=score;guide[zone.ordinal()]=new int[]{x,z};}
    }
    for(int i=0;i<zones.length;i++)check(guideScore[i]>-1000,"no model site "+zones[i].id);
    for(var zone:zones){
     int i=zone.ordinal();var id=Identifier.parse("everterra_next:"+zone.id);
     // Robust interior close to the documented model sites.
     for(int dz=-48;dz<=48;dz+=4)for(int dx=-48;dx<=48;dx+=4){
      int x=(guide[i][0]+dx)&~3,z=(guide[i][1]+dz)&~3;
      var sm=model.sample(x,z);float base=state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
      double h=state.sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);
      if(sm.zone(h,base)!=zone)continue;
      if(zone==PenglaiRegion.Zone.SPIRIT_SPRINGS&&(sm.spring()<.90||h>=sm.springWater()-1||h<sm.springWater()-9))continue;
      int y=Math.max(64,(int)Math.ceil(h)+1);if(zone==PenglaiRegion.Zone.SPIRIT_SPRINGS)y=sm.springWater()+1;
      boolean inside=true;for(int a=-1;a<=1;a++)for(int b=-1;b<=1;b++)if(!resolver.getNoiseBiome((x>>2)+a,y>>2,(z>>2)+b).unwrapKey().orElseThrow().identifier().equals(id))inside=false;
      if(!inside)continue;double score=-(dx*dx+dz*dz);
      if(score>scores[i]){scores[i]=score;result[i]=new int[]{x+2,y,z+2};}
     }
     check(scores[i]>-Double.MAX_VALUE,"no model core "+zone.id);
     System.out.println("PENGLAI RESOLVER PASS "+zone.id+" "+Arrays.toString(result[i]));
     StringBuilder feedback=new StringBuilder();
     var sender=new net.minecraft.commands.CommandSource(){public void sendSystemMessage(net.minecraft.network.chat.Component msg){feedback.append(msg.getString());}public boolean acceptsSuccess(){return true;}public boolean acceptsFailure(){return true;}public boolean shouldInformAdmins(){return false;}};
     s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSource(sender).withPosition(new net.minecraft.world.phys.Vec3(guide[2][0],130,guide[2][1])),"locate biome everterra_next:"+zone.id);
     check(feedback.toString().contains("[")&&!feedback.toString().contains("Could not find"),"locate failed "+zone.id+" "+feedback);
     System.out.println("PENGLAI LOCATE PASS "+zone.id+" "+feedback);
    }
    return result;
   });
   for(var zone:PenglaiRegion.Zone.values()){
    int i=zone.ordinal(),x=sites[i][0],y=sites[i][1],z=sites[i][2];
    server.runCommand("tp @a "+x+" "+(y+(i==0?30:45))+" "+z+" 0 34");waitLocation(c,x,z,100);
    int actual=server.computeOnServer(s->{var l=s.overworld();int top=l.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
     var id=l.getBiome(new BlockPos(x,top,z)).unwrapKey().orElseThrow().identifier();check(id.equals(Identifier.parse("everterra_next:"+zone.id)),"actual biome "+zone.id+" -> "+id);
     if(zone==PenglaiRegion.Zone.VEILED_SEA){check(l.getFluidState(new BlockPos(x,62,z)).is(FluidTags.WATER),"sea not real water");var wind=PenglaiWorld.drift(l,new BlockPos(x,62,z));check(Math.hypot(wind.vx(),wind.vz())<.08&&Math.hypot(wind.vx(),wind.vz())>.0002,"sea drift absent or excessive "+wind);System.out.println("PENGLAI WIND PASS "+wind);}
     if(zone==PenglaiRegion.Zone.SPIRIT_SPRINGS){int stage=PenglaiWorld.model(l).sample(x,z).springWater();var p=new BlockPos(x,stage,z);check(PenglaiWorld.isSpirit(l,p),"actual spirit spring water absent");System.out.println("PENGLAI SPIRIT RIM PASS stage="+stage+" columns="+rim(l,x,z,stage));}
     System.out.println("PENGLAI TERRAIN PASS "+zone.id+" "+x+" "+top+" "+z);return top;
    });
    int camY=zone==PenglaiRegion.Zone.VEILED_SEA?74:actual+35;
    server.runCommand("tp @a "+x+" "+camY+" "+(z-25)+" 0 27");c.waitTicks(65);shot(c,root.resolve(zone.id+".png"));
   }
   // Verify the natural spring directly, in Survival, using a real player.
   int[] spring=sites[PenglaiRegion.Zone.SPIRIT_SPRINGS.ordinal()];
   int stage=server.computeOnServer(s->PenglaiWorld.model(s.overworld()).sample(spring[0],spring[2]).springWater());
   server.runCommand("tp @a "+(spring[0]+.5)+" "+(stage-.15)+" "+(spring[2]+.5));server.runCommand("gamemode survival @a");
   server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setHealth(10);p.getFoodData().setFoodLevel(6);return true;});
   c.waitTicks(165);
   server.computeOnServer(s->{var p=s.overworld().players().getFirst();check(p.hasEffect(MobEffects.REGENERATION),"spirit spring did not regenerate actual player");check(p.getHealth()>10,"no healing observed");System.out.println("PENGLAI HEAL PASS health="+p.getHealth());return true;});
   server.runCommand("gamemode spectator @a");
   var gate=server.computeOnServer(s->PenglaiWorld.model(s.overworld()).gate(1,0));check(gate!=null,"arch gate model missing");
   server.runCommand("tp @a "+gate.x()+" 67 "+gate.z());waitLocation(c,gate.x(),gate.z(),100);
   server.computeOnServer(s->{var l=s.overworld();int clear=0,total=0;
    for(double d=-gate.length()+2;d<=gate.length()-2;d+=1.5){int x=(int)Math.round(gate.x()+gate.axisX()*d),z=(int)Math.round(gate.z()+gate.axisZ()*d);total++;if(l.getFluidState(new BlockPos(x,62,z)).is(FluidTags.WATER)&&l.getBlockState(new BlockPos(x,64,z)).isAir())clear++;}
    check(clear>=total*.85,"sea arch passage blocked "+clear+"/"+total);
    check(l.getBlockState(new BlockPos(gate.x(),76,gate.z())).isSolidRender(),"missing rock arch roof");
    var smooth=PenglaiWorld.model(l).wind(gate.x(),gate.z());check(smooth.shelter()>.95&&Math.hypot(smooth.vx(),smooth.vz())<.025,"no calm route near arch");
    System.out.println("PENGLAI ARCH PASS passage="+clear+"/"+total+" gate="+gate);return true;});
   double yaw=Math.toDegrees(Math.atan2(-gate.axisX(),gate.axisZ()));
   int camX=(int)Math.round(gate.x()-gate.axisX()*(gate.length()+18)),camZ=(int)Math.round(gate.z()-gate.axisZ()*(gate.length()+18));
   server.runCommand("tp @a "+camX+" 68 "+camZ+" "+yaw+" 0");waitLocation(c,camX,camZ,70);shot(c,root.resolve("penglai-sea-arch.png"));
   var falls=server.computeOnServer(s->PenglaiWorld.model(s.overworld()).falls(1,0));int fallsFound=0;
   for(var f:falls){
     server.runCommand("tp @a "+f.x()+" "+(f.height()+20)+" "+f.z()+" 0 20");waitLocation(c,f.x(),f.z(),160);
     var hit=server.computeOnServer(s->{var l=s.overworld();BlockPos best=null;for(int dz=-5;dz<=5;dz++)for(int dx=-5;dx<=5;dx++){int x=f.x()+dx,z=f.z()+dz;int top=l.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)-1;for(int y=Math.max(88,top-7);y<=top+1;y++){var p=new BlockPos(x,y,z);if(l.getFluidState(p).is(FluidTags.WATER)&&l.getFluidState(p).isSource())best=p;}}return best;});
     if(hit!=null){fallsFound++;System.out.println("PENGLAI WATERFALL PASS source="+hit);}
   }
   check(fallsFound>0,"no actual waterfall sources generated");
   System.out.println("PENGLAI WATERFALL TOTAL "+fallsFound+"/"+falls.size());
   // Final visual regression: the three small roofs are supported and retain loot.
   var small=server.computeOnServer(s->PenglaiWorld.model(s.overworld()).discoveries(1,0));
   check(small.size()==15,"missing 15 discovery sites");
   int[][] offsets={{3,1,2},{1,1,-1},{-2,1,1}};
   int[] crest={8,14,8};String[] names={"waygate","watchtower","way_shrine"};
   for(int kind=0;kind<3;kind++){
       final int k=kind;var d=small.stream().filter(v->v.island()==0&&v.kind()==k).findFirst().orElseThrow();
       int x=d.x(),z=d.z(),y=server.computeOnServer(s->PenglaiDiscoveryWorld.floor(s.overworld(),d));
       server.runCommand("tp @a "+x+" "+(y+28)+" "+z+" 0 50");waitLocation(c,x,z,85);
       server.computeOnServer(s->{var l=s.overworld();var top=new BlockPos(x,y+crest[k],z);
         check(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(l.getBlockState(top).getBlock()).toString().equals("minecraft:yellow_terracotta"),"roof finial missing "+names[k]);
         check(l.getBlockState(top.below()).isSolidRender(),"floating roof finial "+top);
         var at=offsets[k];int dx=at[0],dz=at[2];int[] a=switch(d.facing()&3){case 1->new int[]{-dz,dx};case 2->new int[]{-dx,-dz};case 3->new int[]{dz,-dx};default->new int[]{dx,dz};};
         var pos=new BlockPos(x+a[0],y+at[1],z+a[1]);check(l.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity chest&&PenglaiLoot.key("penglai_"+names[k]).equals(chest.getLootTable()),"loot lost after roof fix "+pos);
         System.out.println("PENGLAI POLISH PASS "+names[k]+" connected finial and sealed loot at "+pos);return true;});
       int sx=x+13,sz=z+15;server.runCommand("tp @a "+sx+" "+(y+17)+" "+sz+" 141 30");waitLocation(c,sx,sz,45);shot(c,root.resolve("polished-"+names[k]+".png"));
   }
   System.out.println("ALPHA PASS penglai");
  }
 }
}



