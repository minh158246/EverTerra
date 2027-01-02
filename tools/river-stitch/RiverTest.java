package riverqa;
import com.everterra.next.worldgen.geography.hydrology.*;
import com.everterra.next.worldgen.geography.hydrology.HydrologyMap.Cell;
import com.everterra.next.worldgen.PlanetTerrainDensity;
import com.everterra.next.worldgen.KunlunWorld;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.GameType;
import java.nio.file.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
public class RiverTest implements FabricClientGameTest {
 record Key(int x,int z){}
 record Node(Cell c,Cell to,Cell beyond,boolean active,int tx,int tz){}
 static final int TILE=512,STEP=32;
 static void check(boolean b,String msg){if(!b)throw new IllegalStateException(msg);}
 static Key key(Cell c){return new Key(c.blockX(),c.blockZ());}
 static Cell next(HydrologyMap m,Cell c){return c.downstream()<0?null:m.cell(c.downstream());}
 static boolean land(Cell c){return !c.ecosystem().habitat().name().equals("OCEAN");}
 static int[] audit(ServerLevel l,int bx,int bz) {
  try {
   var g=l.getChunkSource().getGenerator();
   var mapOf=FreshwaterWorldFeature.class.getDeclaredMethod("mapFor",ServerLevel.class,ChunkGenerator.class,int.class,int.class,int.class,int.class);
   var reaches=FreshwaterWorldFeature.class.getDeclaredMethod("reachesMainChannel",HydrologyMap.class,Cell.class,int.class);
   mapOf.setAccessible(true);reaches.setAccessible(true);
   System.out.println("RIVER FLAGS survey="+PlanetTerrainDensity.usesTerrainSurvey(g)+" broad="+PlanetTerrainDensity.usesScatteredRanges(g)+" curved="+PlanetTerrainDensity.usesCurvedTributaries(g)+" alpine="+PlanetTerrainDensity.usesAlpineRivers(g)+" valley="+PlanetTerrainDensity.usesLinkedRanges(g)); check(PlanetTerrainDensity.usesTerrainSurvey(g)||PlanetTerrainDensity.usesScatteredRanges(g),"coarse network settings");
   System.out.println("RIVER CONFIG seed="+l.getSeed()+" origin="+bx+","+bz+" sea="+g.getSeaLevel()+" feature="+(FreshwaterWorldFeature.enabledFeature(l)!=null));
   int cx=Math.floorDiv(bx,TILE),cz=Math.floorDiv(bz,TILE);
   var nodes=new LinkedHashMap<Key,Node>();
   for(int tz=cz-2;tz<=cz+2;tz++)for(int tx=cx-2;tx<=cx+2;tx++){
    var map=(HydrologyMap)mapOf.invoke(null,l,g,tx,tz,STEP,TILE);
    var reg=map.region();
    for(int z=tz*TILE+STEP/2;z<(tz+1)*TILE;z+=STEP)for(int x=tx*TILE+STEP/2;x<(tx+1)*TILE;x+=STEP){
     var from=map.cell((x-reg.originX())/STEP,(z-reg.originZ())/STEP);var to=next(map,from);
     check(from.blockX()==x&&from.blockZ()==z,"owner cell mapping");
     double mountain=KunlunWorld.riverConstraint(l,x,z);
     int min=5;
     if(mountain>.12){int high=(int)Math.round(4+mountain*12);if(to!=null&&from.filledMeters()-to.filledMeters()>10)high+=5;min=Math.max(min,high);}
     boolean active=to!=null&&land(from)&&from.contributingLandCells()>=min&&(boolean)reaches.invoke(null,map,from,24);
     nodes.put(key(from),new Node(from,to,to==null?null:next(map,to),active,tx,tz));
    }
   }
   int area=0,active=0,cross=0,disagree=0,back=0,drop=0,rise=0,dead=0,cycles=0,sea=0;
   Key example=null,control=null;double distance=Double.MAX_VALUE,controlDistance=Double.MAX_VALUE;
   var rows=new ArrayList<String>();rows.add("x,z,elev,filled,land,catchment,active,toX,toZ,tileX,tileZ,problem");
   for(var e:nodes.entrySet()){
    var k=e.getKey();var a=e.getValue();var b=a.to==null?null:nodes.get(key(a.to));
    boolean inner=Math.abs(a.tx-cx)<=1&&Math.abs(a.tz-cz)<=1;
    String problem="";
    if(inner&&land(a.c)){area++;if(a.active){
     active++;
     if(!land(a.to))sea++;
     double d=Math.hypot(k.x-bx,k.z-bz);
     if(b!=null&&a.active&&b.active&&a.c.contributingLandCells()>=24&&d<controlDistance){control=k;controlDistance=d;}
     if(b!=null&&(a.tx!=b.tx||a.tz!=b.tz)){
      cross++;
      if(a.beyond==null?b.to!=null:b.to==null||!key(a.beyond).equals(key(b.to))){disagree++;problem+="owner_disagreement;";}
      if(b.to!=null&&key(b.to).equals(k)&&b.active){back++;problem+="reciprocal;";}
      if(b.active&&b.c.contributingLandCells()<a.c.contributingLandCells()){drop++;problem+="catchment_drop;";}
      if(b.active&&b.c.filledMeters()>a.c.filledMeters()+0.25){rise++;problem+="uphill_seam;";}
      if(land(b.c)&&!b.active&&b.c.ecosystem().habitat()!=FreshwaterEcology.Habitat.LAKE){dead++;problem+="inactive_land_receiver;";}
      if(!problem.isEmpty()&&d<distance){example=k;distance=d;System.out.println("RIVER EXAMPLE "+k+" -> "+key(a.to)+" "+problem+" area="+a.c.contributingLandCells()+" -> "+b.c.contributingLandCells()+" filled="+a.c.filledMeters()+" -> "+b.c.filledMeters());}
     }
     var seen=new HashSet<Key>();var v=a;
     while(v!=null&&v.active&&v.to!=null){
      if(!seen.add(key(v.c))){cycles++;break;}
      v=nodes.get(key(v.to));
     }
    }}
    rows.add(k.x+","+k.z+","+a.c.elevationMeters()+","+a.c.filledMeters()+","+land(a.c)+","+a.c.contributingLandCells()+","+a.active+","+(a.to==null?"":a.to.blockX())+","+(a.to==null?"":a.to.blockZ())+","+a.tx+","+a.tz+","+problem);
   }
   Files.write(Path.of("routing-"+bx+"_"+bz+".csv"),rows);
   System.out.println("RIVER METRICS land="+area+" active="+active+" oceanMouths="+sea+" seamLinks="+cross+" receiverDisagree="+disagree+" reciprocal="+back+" catchmentDrops="+drop+" uphill="+rise+" missingLandContinuation="+dead+" activeStartsReachingCycle="+cycles);
   check(disagree==0&&back==0&&drop==0&&rise==0&&cycles==0,"canonical route invariant"); var target=example!=null?example:control;
   if(target==null)return new int[]{bx,bz,0,bx,bz,0};
   var n=nodes.get(target);var q=control==null?target:control;var cn=nodes.get(q);
   return new int[]{target.x,target.z,(int)Math.round(n.c.elevationMeters()),q.x,q.z,(int)Math.round(cn.c.elevationMeters())};
  }catch(Exception e){throw new RuntimeException(e);}
 }
 static void snapshot(ClientGameTestContext c,String name){
  var f=new CompletableFuture<Void>();
  c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),im->{try(im){im.writeToFile(Path.of(name+".png"));f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));
  c.waitFor(mc->f.isDone(),240);f.join();
 }
 public void runTest(ClientGameTestContext c){
  var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:nine_heavens"));
  c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(4);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(40);});
  try(var w=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{
   s.setName("River Dev4 Audit");s.setSeed(System.getProperty("river.qa.seed","42"));s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);
   s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());
  }).create()){
   var server=w.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,4800);
   server.runCommand("gamerule minecraft:spawn_mobs false");
   var sample=server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();long seed=p.level().getSeed();var first=seed==42?audit(p.level(),-4119,-11):audit(p.level(),p.getBlockX(),p.getBlockZ());
     if(seed==42){audit(p.level(),-2320,-5232);var forks=FreshwaterWorldFeature.coastalForks(p.level(),new BlockPos(-2320,63,-5232),1);
      System.out.println("RIVER COAST FORK PROBES "+forks.size());
      int wet=0,total=0;var seen=new HashSet<String>();
      for(var fork:forks){
       String id=fork.mainSea().toShortString()+" "+fork.armSea().toShortString();
       if(!seen.add(id))continue;
       for(var pos:List.of(fork.main(),fork.arm(),fork.mainSea(),fork.armSea())){
        p.level().getChunkAt(pos);boolean found=false;
        for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++)for(int dy=-4;dy<=12;dy++){
          var q=pos.offset(dx,dy,dz);if(p.level().hasChunkAt(q)&&p.level().getFluidState(q).is(net.minecraft.tags.FluidTags.WATER))found=true;
        }
        total++;if(found)wet++;
        System.out.println("RIVER COAST PHYSICAL "+pos.toShortString()+" water="+found);
       }
      }
      System.out.println("RIVER COAST PHYSICAL TOTAL "+wet+"/"+total);
      check(total>0&&wet==total,"actual coastal water probes");}
     return first;});
   for(int i=0;i<2;i++){
    int x=i==0&&System.getProperty("river.qa.seed","42").equals("42")?-4080:sample[i*3],z=i==0&&System.getProperty("river.qa.seed","42").equals("42")?-16:sample[i*3+1],y=i==0&&System.getProperty("river.qa.seed","42").equals("42")?107:sample[i*3+2];if(y<=0)continue;
    server.runCommand("gamemode spectator @a");
    server.runCommand("tp @a "+x+" "+(y+65)+" "+(z+55)+" 180 52");
    c.waitFor(mc->Math.abs(mc.player.getX()-x)<4&&Math.abs(mc.player.getZ()-(z+55))<4,3400);
    c.waitTicks(110);
    if(i==0)c.runOnClient(mc->{net.minecraft.client.KeyMapping.click(mc.options.keyToggleGui.getDefaultKey());}); c.waitTicks(3); snapshot(c,i==0?"stitched-reach":"control-reach");
    server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var l=p.level();int hits=0;
     for(int dx=-16;dx<=16;dx++)for(int dz=-16;dz<=16;dz++){
      if(!l.hasChunkAt(new BlockPos(x+dx,y,z+dz)))continue;
      for(int h=Math.max(l.getMinY(),y-30);h<=y+12;h++){
       if(l.getFluidState(new BlockPos(x+dx,h,z+dz)).is(net.minecraft.tags.FluidTags.WATER)){hits++;break;}
      }
     }
     System.out.println("RIVER NATIVE WATER SAMPLE x="+x+" z="+z+" columns="+hits+"/1089");return 0;});
   }
   System.out.println("RIVER AUDIT PASS");
  }
 }
}


