package everterra.alpha;
import com.everterra.next.worldgen.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean ok,String m){if(!ok)throw new IllegalStateException(m);}
 static String command(net.minecraft.server.MinecraftServer s,BlockPos pos,String cmd){
  var b=new StringBuilder();
  var sender=new net.minecraft.commands.CommandSource(){public void sendSystemMessage(net.minecraft.network.chat.Component m){b.append(m.getString());}public boolean acceptsSuccess(){return true;}public boolean acceptsFailure(){return true;}public boolean shouldInformAdmins(){return false;}};
  s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSource(sender).withPosition(Vec3.atCenterOf(pos)),cmd);return b.toString();
 }
 static void arrive(ClientGameTestContext c,int x,int z){c.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-x)<3&&Math.abs(mc.player.getZ()-z)<3&&mc.level.hasChunk(x>>4,z>>4),3600);c.waitTicks(75);}
 static void chest(net.minecraft.server.level.ServerLevel l,BlockPos p,String loot){
  l.getChunk(p.getX()>>4,p.getZ()>>4);
  var b=l.getBlockEntity(p);check(b instanceof RandomizableContainerBlockEntity,"missing chest "+loot+" "+p+" "+b);
  check(PenglaiLoot.key(loot).equals(((RandomizableContainerBlockEntity)b).getLootTable()),"wrong chest loot "+p+" "+loot);
 }
 static int[] rotate(int x,int z,int facing){return switch(facing&3){case 1->new int[]{-z,x};case 2->new int[]{-x,-z};case 3->new int[]{z,-x};default->new int[]{x,z};};}
 public void runTest(ClientGameTestContext c){
  var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:everterra"));
  c.runOnClient(mc->{mc.options.renderDistance().set(6);mc.options.simulationDistance().set(4);mc.options.framerateLimit().set(40);mc.options.enableVsync().set(false);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Regional scale native audit");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);server.runCommand("gamemode spectator @a");server.runCommand("time set 6000");server.runCommand("weather clear 100000");server.runCommand("difficulty peaceful");
   if(Boolean.getBoolean("everterra.region116.olympusOnly")){
    var sites=server.computeOnServer(s->{var l=s.overworld();var a=OlympusTemples.catalog(l,BlockPos.ZERO,131072);check(a.size()==7,"seven separate temple types");return a;});
    var cells=new HashSet<String>();double min=Double.POSITIVE_INFINITY;
    for(int i=0;i<sites.size();i++){
     var a=sites.get(i);String cell=Math.floorDiv(a.x(),OlympusRegion.REGION_SPACING)+","+Math.floorDiv(a.z(),OlympusRegion.REGION_SPACING);
     check(cells.add(cell),"two temples in one massif "+cell);
     for(int j=0;j<i;j++){var b=sites.get(j);min=Math.min(min,Math.hypot(a.x()-b.x(),a.z()-b.z()));}
    }
    check(min>=OlympusRegion.TEMPLE_MIN_SPACING,"temples too close "+min);
    var main=sites.getFirst();check(main.y()==OlympusRegion.SUMMIT_FLOOR&&main.kind()==0,"summit Pantheon");
    server.computeOnServer(s->{var l=s.overworld();var nearby=OlympusRegion.model(l).nearbySites(main.x(),main.z(),4000);check(nearby.size()==1&&nearby.getFirst().kind()==0,"other temple near summit");return true;});
    System.out.println("OLYMPUS116 SPACING PASS seven distinct massifs min="+min+" summit="+main);
    for(var z:OlympusRegion.Zone.values())server.computeOnServer(s->{String id="everterra_next:"+z.id;String feedback=command(s,BlockPos.ZERO,"locate biome "+id);check(feedback.contains("[")&&!feedback.contains("Could not find"),"locate failed "+id+" "+feedback);System.out.println("OLYMPUS116 BIOME "+feedback);return true;});
    for(var site:sites){
     server.computeOnServer(s->{String id="everterra_next:olympus_"+OlympusTemples.IDS[site.kind()];String feedback=command(s,BlockPos.ZERO,"locate structure "+id);check(feedback.contains("[")&&feedback.contains(id),"structure locate failed "+id+" "+feedback);System.out.println("OLYMPUS116 LOCATE "+feedback);return true;});
     int x=site.x(),z=site.z(),y=site.y();server.runCommand("tp @a "+x+" "+(y+50)+" "+z+" 0 45");arrive(c,x,z);
     server.computeOnServer(s->{var l=s.overworld();var positions=OlympusTemples.chestPositions(site);var loots=OlympusTemples.chestLoot(site);for(int i=0;i<positions.size();i++)chest(l,positions.get(i),loots.get(i));
      if(site.kind()>=5){var pos=new BlockPos(x,y+1,z+OlympusTemples.bossArenaAltarZ(site.kind()));check(l.getBlockState(pos).is(site.kind()==5?com.everterra.next.boss.OlympusBosses.CHAOS_ALTAR:com.everterra.next.boss.OlympusBosses.CRONUS_ALTAR),"missing relocated altar "+pos);System.out.println("OLYMPUS116 ALTAR PASS "+site.kind()+" "+pos);}
      if(site.kind()==0){var biome=l.getBiome(new BlockPos(x,y+2,z)).unwrapKey().orElseThrow().identifier();check(biome.getPath().equals("olympus_stefani_throne"),"summit biome "+biome);check(l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,x,z)>y+35,"summit roof absent");}
      System.out.println("OLYMPUS116 ACTUAL TEMPLE "+site+" chests="+positions.size());return true;});
    }
    System.out.println("ALPHA PASS Olympus116 one summit Pantheon and six scattered temples, 6 biomes, 7 actual structures, both altars");return;
   }
   if(Boolean.getBoolean("everterra.region115.penglaiOnly")){
    var discoveries=server.computeOnServer(s->{var l=s.overworld();var r=new ArrayList<PenglaiRegion.Discovery>();for(int i=0;i<5;i++){var near=PenglaiDiscoveryWorld.nearest(l,new BlockPos(0,100,0),i,65536);check(near!=null,"missing Penglai discovery "+i);r.add(near);}return r;});
    String[] names={"waygate","watchtower","way_shrine","hermitage","sunken_reliquary"};
    int[][] offsets={{3,1,2},{1,1,-1},{-2,1,1},{1,1,1},{0,2,1}};
    for(var site:discoveries){int x=site.x(),z=site.z();
     int y=server.computeOnServer(s->PenglaiDiscoveryWorld.floor(s.overworld(),site));
     check(y!=Integer.MIN_VALUE,"poor discovery foundation");
     server.runCommand("tp @a "+x+" "+(y+25)+" "+z+" 0 45");arrive(c,x,z);
     server.computeOnServer(s->{int[] o=offsets[site.kind()];int[] r=rotate(o[0],o[2],site.facing());
      var pos=new BlockPos(x+r[0],y+o[1],z+r[1]);chest(s.overworld(),pos,"penglai_"+names[site.kind()]);
      if(site.kind()==4)check(s.overworld().getBlockState(pos).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED),"sunken chest dry");
      System.out.println("REGION115 ACTUAL DISCOVERY "+site+" "+pos);return true;});}
    var aos=server.computeOnServer(s->{var r=new ArrayList<PenglaiAo.Site>();for(int i=0;i<3;i++){var a=PenglaiAoWorld.nearest(s.overworld(),new BlockPos(0,100,0),i,65536);check(a!=null,"missing Great Ao "+i);r.add(a);}return r;});
    for(var a:aos){
     int x=a.blockX(1.44,0),z=a.blockZ(1.44,0);server.runCommand("tp @a "+x+" 113 "+z+" 0 80");arrive(c,x,z);
     server.computeOnServer(s->{var l=s.overworld();int bed=l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR,x,z)-1;check(bed>66&&bed<85&&l.getFluidState(new BlockPos(x,bed+1,z)).isEmpty(),"head not emergent "+a.kind()+" y="+bed);System.out.println("REGION115 GREAT AO HEAD "+a.kind()+" "+x+","+bed+","+z);return true;});
     int ex=a.blockX(1.43,.162),ez=a.blockZ(1.43,.162);server.runCommand("tp @a "+ex+" 87 "+ez+" 0 80");arrive(c,ex,ez);
     server.computeOnServer(s->{var l=s.overworld();int y=l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR,ex,ez)-1;var b=l.getBlockState(new BlockPos(ex,y,ez));check(b.is(net.minecraft.world.level.block.Blocks.OBSIDIAN)||b.is(net.minecraft.world.level.block.Blocks.POLISHED_BLACKSTONE),"eye not present "+a.kind()+" "+b);System.out.println("REGION115 GREAT AO EYE "+a.kind()+" "+b);return true;});
    }
    System.out.println("ALPHA PASS region115 Penglai 5 discoverable buildings + 3 Great Ao heads and eyes");return;
   }
   var temples=server.computeOnServer(s->{var l=s.overworld();var main=OlympusTemples.nearest(l,BlockPos.ZERO,0,131072);check(main!=null,"missing Olympus");return OlympusTemples.catalog(l,new BlockPos(0,100,0),131072);});
   check(temples.size()==7,"Olympus site count");
   for(int i=0;i<temples.size();i++)for(int j=0;j<i;j++){var a=temples.get(i);var b=temples.get(j);check(Math.hypot(a.x()-b.x(),a.z()-b.z())>=OlympusRegion.TEMPLE_MIN_SPACING,"temple gap");}
   var ids=new LinkedHashSet<String>();for(var z:KunlunRegion.Zone.values())ids.add(z.id);for(var z:PenglaiRegion.Zone.values())ids.add(z.id);for(var z:MythicFrontier.Zone.values())ids.add(z.id);for(var z:OlympusRegion.Zone.values())ids.add(z.id);
   for(var id:ids)server.computeOnServer(s->{String result=command(s,new BlockPos(0,100,0),"locate biome everterra_next:"+id);check(result.contains("[")&&!result.contains("Could not find"),"biome locate failed "+id+" "+result);System.out.println("REGION115 BIOME LOCATE "+id+" "+result);return true;});
   check(ids.size()==33,"biome catalog");
   for(String id:MythicStructureLocate.ids())server.computeOnServer(s->{String result=command(s,new BlockPos(0,100,0),"locate structure "+id);check(result.contains("[")&&result.contains(id),"structure locate failed "+id+" "+result);System.out.println("REGION115 STRUCTURE LOCATE "+result);return true;});
   for(var site:temples){
    int x=site.x(),z=site.z(),y=site.y();server.runCommand("tp @a "+x+" "+(y+55)+" "+z+" 0 45");arrive(c,x,z);
    server.computeOnServer(s->{var l=s.overworld();var positions=OlympusTemples.chestPositions(site);var loots=OlympusTemples.chestLoot(site);for(int i=0;i<positions.size();i++)chest(l,positions.get(i),loots.get(i));System.out.println("REGION115 ACTUAL TEMPLE "+site+" chests="+positions.size());return true;});
   }
   var shrines=server.computeOnServer(s->{var l=s.overworld();var r=new ArrayList<PenglaiRegion.Sanctuary>();for(int k=0;k<3;k++){var p=PenglaiStructureWorld.nearest(l,new BlockPos(0,100,0),k,65536);check(p!=null,"missing sanctuary "+k);r.add(p);}return r;});
   for(var site:shrines){int x=site.x(),y=site.y(),z=site.z();server.runCommand("tp @a "+x+" "+(y+32)+" "+z+" 0 45");arrive(c,x,z);
    server.computeOnServer(s->{var l=s.overworld();int[] offset=switch(site.kind()){case 0->rotate(-3,7,site.facing());case 1->rotate(2,2,site.facing());default->rotate(-3,3,site.facing());};String loot=switch(site.kind()){case 0->"penglai_palace";case 1->"fangzhang_skywatch";default->"yingzhou_moon_pavilion";};chest(l,new BlockPos(x+offset[0],y+2,z+offset[1]),loot);System.out.println("REGION115 ACTUAL SANCTUARY "+site);return true;});}
   var landmarks=server.computeOnServer(s->{var l=s.overworld();var r=new ArrayList<MythicFrontierWorld.Site>();for(var zone:MythicFrontier.Zone.values()){var p=MythicFrontierWorld.nearest(l,new BlockPos(0,100,0),zone);check(p!=null,"missing frontier site "+zone);r.add(p);}return r;});
   for(var site:landmarks){int x=site.x(),y=site.y(),z=site.z();server.runCommand("tp @a "+x+" "+(y+25)+" "+z+" 0 45");arrive(c,x,z);
    server.computeOnServer(s->{var l=s.overworld();int count=0;for(int dx=-site.radius();dx<=site.radius();dx++)for(int dz=-site.radius();dz<=site.radius();dz++)for(int dy=1;dy<=2;dy++){var pos=new BlockPos(x+dx,y+dy,z+dz);if(l.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest){check(PenglaiLoot.key(MythicFrontierWorld.structureId(site.zone())).equals(chest.getLootTable()),"wrong frontier loot");count++;}}
    check(count>0,"missing actual monument chest "+site);System.out.println("REGION115 ACTUAL LANDMARK "+site+" chests="+count);return true;});}
   System.out.println("ALPHA PASS region115 33 biome locate, 30 structure locate, 7 temples 3 sanctuaries 12 monuments actual chests");
  }
 }
}
