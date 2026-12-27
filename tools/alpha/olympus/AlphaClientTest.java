package everterra.alpha;
import com.everterra.next.worldgen.*;
import com.everterra.next.mining.OlympianStatues;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import java.nio.file.Path;import java.util.*;import java.util.concurrent.CompletableFuture;

public final class AlphaClientTest implements FabricClientGameTest{
 static void check(boolean b,String m){if(!b)throw new IllegalStateException(m);}
 static void shot(ClientGameTestContext c,Path p){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(p);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),160);f.join();}
 static void waitLocation(ClientGameTestContext c,int x,int z,int ticks){c.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-x)<3&&Math.abs(mc.player.getZ()-z)<3&&mc.level.hasChunk(x>>4,z>>4),3600);c.waitTicks(ticks);}
 static String command(net.minecraft.server.MinecraftServer s,BlockPos pos,String cmd){var feedback=new StringBuilder();var sender=new net.minecraft.commands.CommandSource(){public void sendSystemMessage(net.minecraft.network.chat.Component msg){feedback.append(msg.getString());}public boolean acceptsSuccess(){return true;}public boolean acceptsFailure(){return true;}public boolean shouldInformAdmins(){return false;}};
  s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSource(sender).withPosition(Vec3.atCenterOf(pos)),cmd);return feedback.toString();}
 static boolean statue(net.minecraft.world.level.block.state.BlockState s){return BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().contains("statue");}
 public void runTest(ClientGameTestContext c){
  var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:everterra"));
  var root=c.computeOnClient(mc->mc.gameDirectory.toPath());c.runOnClient(mc->{mc.options.renderDistance().set(11);mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(40);mc.options.enableVsync().set(false);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Olympian temples and relics alpha");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);server.runCommand("gamemode spectator @a");server.runCommand("time set 6000");server.runCommand("weather clear 100000");server.runCommand("difficulty peaceful");
   var sites=server.computeOnServer(s->{var l=s.overworld();check(PlanetTerrainDensity.usesOlympus(l.getChunkSource().getGenerator()),"not Olympus preset");var main=OlympusTemples.nearest(l,new BlockPos(0,100,0),0,131072);check(main!=null,"no pantheon found");
    var m=OlympusRegion.model(l);var found=m.sites(Math.floorDiv(main.x(),OlympusRegion.REGION_SPACING),Math.floorDiv(main.z(),OlympusRegion.REGION_SPACING));
    check(found.size()==7,"expected seven temples in one province "+found);System.out.println("OLYMPUS PROVINCE PASS "+found);
    for(var b:l.getChunkSource().getGenerator().getBiomeSource().possibleBiomes()){
      var id=b.unwrapKey().orElseThrow().identifier().toString();if(!id.startsWith("everterra_next:olympus_"))continue;
      String result=command(s,new BlockPos(main.x(),main.y()+2,main.z()),"locate biome "+id);check(result.contains("[")&&!result.contains("Could not find"),"biome locate failed "+id+" "+result);System.out.println("OLYMPUS BIOME LOCATE PASS "+id+" "+result);}
    for(var site:found){
      String result=command(s,new BlockPos(site.x(),site.y()+2,site.z()),"everterra olympus locate "+OlympusTemples.IDS[site.kind()]);
      check(result.contains("["),"structure locate failed "+site+" "+result);System.out.println("OLYMPUS TEMPLE LOCATE PASS "+result);      String id="everterra_next:olympus_"+OlympusTemples.IDS[site.kind()];String result2=command(s,new BlockPos(site.x(),site.y()+2,site.z()),"locate structure "+id);
      check(result2.contains(id)&&result2.contains("["),"native locate structure failed "+id+" "+result2);System.out.println("NATIVE STRUCTURE LOCATE PASS "+result2);
        }
    var locate=s.getCommands().getDispatcher().getRoot().getChild("locate").getChild("structure");
    check(MythicStructureLocate.ids().size()==30,"structure catalog count "+MythicStructureLocate.ids().size());
    check(locate.getChildren().stream().anyMatch(n->n instanceof com.mojang.brigadier.tree.ArgumentCommandNode),"vanilla structure argument missing");
    int[][] frontier={{-10806,103,17205},{10970,124,17276},{10646,94,17396},{-3239,182,4073},{-4439,69,4313},{-2631,147,3263},{-2614,74,-8618},{10116,116,-4196},{-2561,124,-9254},{-10249,128,10934},{-11515,111,11084},{-10511,112,10164}};
    int k=0;var frontierOrigin=new HashMap<String,BlockPos>();for(var zone:MythicFrontier.Zone.values()){var q=frontier[k++];frontierOrigin.put("everterra_next:"+MythicFrontierWorld.structureId(zone),new BlockPos(q[0],q[1],q[2]));}
    for(String id:MythicStructureLocate.ids()){
      check(locate.getChild(id)!=null,"missing native literal "+id);if(id.startsWith("everterra_next:olympus_"))continue;
      var origin=frontierOrigin.getOrDefault(id,new BlockPos(13093,100,4026));String result=command(s,origin,"locate structure "+id);
      check(result.contains(id)&&result.contains("["),"native locate structure failed "+id+" "+result);System.out.println("NATIVE STRUCTURE LOCATE PASS "+result);
    }
    System.out.println("NATIVE STRUCTURE CATALOG PASS "+MythicStructureLocate.ids().size());return found;});
   boolean headOnly=Boolean.getBoolean("everterra.alpha.headOnly");int chestTotal=0;var seen=EnumSet.noneOf(OlympianStatues.God.class);
   for(var site:sites){
    if(headOnly&&site.kind()!=0&&site.kind()!=1&&site.kind()!=2&&site.kind()!=5)continue;
    int x=site.x(),y=site.y(),z=site.z(),kind=site.kind();server.runCommand("tp @a "+x+" "+(y+60)+" "+z+" 0 45");waitLocation(c,x,z,145);
    chestTotal+=server.computeOnServer(s->{var l=s.overworld();var chests=OlympusTemples.chestPositions(site);var loots=OlympusTemples.chestLoot(site);int count=0;
     for(int i=0;i<chests.size();i++){var pos=chests.get(i);var b=l.getBlockEntity(pos);
      check(b instanceof RandomizableContainerBlockEntity,"missing loot chest "+kind+" "+pos+" got "+b);
      var chest=(RandomizableContainerBlockEntity)b;check(PenglaiLoot.key(loots.get(i)).equals(chest.getLootTable()),"wrong chest loot "+pos+" "+chest.getLootTable());
      check(l.getBlockState(pos.below()).isSolidRender(),"floating chest "+pos);count++;
     }
     // The grand halls must have high temple ceilings and tall statues, not merely waypoint ruins.
     int blockCount=0;
     for(var st:OlympusTemples.statues(site)){
      var anchor=new BlockPos(x+st.x(),y+st.y(),z+st.z());int parts=0;
      for(int i=0;i<OlympianStatues.partCapacity(st.god());i++){var pos=OlympianStatues.partPosition(anchor,i,st.facing(),st.god());var block=l.getBlockState(pos);
       if(block.is(OlympianStatues.block(st.god()))&&OlympianStatues.partId(block)==i&&block.getValue(OlympianStatues.FACING)==st.facing())parts++;}
      check(parts==OlympianStatues.parts(st.god()),"incomplete statue "+site+" "+st+" expected="+OlympianStatues.parts(st.god())+" got="+parts);
      blockCount+=parts;System.out.println("OLYMPUS STATUE PASS "+st.god()+" "+parts+" parts");
     }
     int roof=kind==0?41:kind==5?40:kind==6?44:kind==2||kind==3?33:39;
     int height=kind==5?l.getHeight(Heightmap.Types.WORLD_SURFACE,x+61,z):kind==2?l.getHeight(Heightmap.Types.WORLD_SURFACE,x,z-18):kind==3?l.getHeight(Heightmap.Types.WORLD_SURFACE,x,z-17):kind==4?l.getHeight(Heightmap.Types.WORLD_SURFACE,x+5,z):l.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
     check(height>=y+roof-4,"roof/ring not monumental "+site+" actual="+height);
     if(kind==1){int center=l.getHeight(Heightmap.Types.WORLD_SURFACE,x,z+4),stoa=l.getHeight(Heightmap.Types.WORLD_SURFACE,x+32,z+4);check(center>=y+40&&stoa>=y+24&&center-stoa>=12,"Athena central gable and low stoa missing");check(l.getBlockState(new BlockPos(x,y+12,z+7)).isAir(),"Athena grand portal blocked");check(l.getBlockState(new BlockPos(x+2,y+36,z+16)).is(Blocks.SEA_LANTERN),"Athena owl relief eye missing");check(l.getBlockState(new BlockPos(x+15,y+15,z+13)).is(Blocks.QUARTZ_PILLAR),"Athena Doric shaft missing");}
     if(kind==2){var wet=new BlockPos(x+25,y+1,z);check(l.getFluidState(wet).is(net.minecraft.tags.FluidTags.WATER)&&l.getFluidState(wet).isSource(),"Poseidon reflecting pool dry");check(l.getFluidState(new BlockPos(x+17,y+1,z)).isEmpty(),"Poseidon pool leaked");}
     if(kind==3){int bench=l.getHeight(Heightmap.Types.WORLD_SURFACE,x+22,z+16),aisle=l.getHeight(Heightmap.Types.WORLD_SURFACE,x,z+16);check(bench>aisle+4,"Apollo theatre seats missing or aisle blocked");}
     if(kind==4){check(l.getBlockState(new BlockPos(x,y+6,z)).is(Blocks.CAMPFIRE),"Hestia sacred hearth missing");}
     System.out.println("OLYMPUS DISTINCT ARCHITECTURE PASS "+kind);
     System.out.println("OLYMPUS STRUCTURE PASS "+site+" chests="+count+" statueParts="+blockCount+" roof="+height);
     var big=(RandomizableContainerBlockEntity)l.getBlockEntity(chests.getFirst());int items=0;
     for(int i=0;i<big.getContainerSize();i++){var stack=big.getItem(i);if(stack.isEmpty())continue;var name=BuiltInRegistries.ITEM.getKey(stack.getItem());check(name.getNamespace().equals("minecraft")||Set.of("aether_crystal","adamant_ingot","divine_ichor","zeus_seal","poseidon_seal","hades_seal","titan_heart","chaos_core").contains(name.getPath()),"unapproved custom relic in chest "+name);items+=stack.getCount();}
     check(items>=3,"major loot missing "+site+" "+items);System.out.println("OLYMPUS LOOT PASS "+site.kind()+" "+items+" approved loot items");return count;});
    int camX=x+site.rx()+12,camZ=z+site.rz()+33;server.runCommand("tp @a "+camX+" "+(y+(kind>=5?65:kind==0?52:45))+" "+camZ+" 138 27");waitLocation(c,camX,camZ,90);shot(c,root.resolve("temple-"+OlympusTemples.IDS[kind]+".png"));
    server.runCommand("tp @a "+x+" "+(y+(kind==6?13:8))+" "+(z+(kind==0?10:8))+" 180 "+(kind==6?-6:3));waitLocation(c,x,z+(kind==0?10:8),55);shot(c,root.resolve("inside-"+OlympusTemples.IDS[kind]+".png"));
    if(kind==0){server.runCommand("tp @a "+x+" "+(y+80)+" "+(z+1)+" 0 90");waitLocation(c,x,z+1,50);shot(c,root.resolve("pantheon-top.png"));}    if(kind==0&&!headOnly){
      c.runOnClient(mc->mc.options.renderDistance().set(18));
      int oz=z+115;server.runCommand("tp @a "+x+" "+(y+175)+" "+oz+" 180 58");waitLocation(c,x,oz,190);shot(c,root.resolve("olympus-summit-wide.png"));
      c.runOnClient(mc->mc.options.renderDistance().set(11));
    }
    if(kind==1||kind==2){
     var st=OlympusTemples.statues(site).getFirst();
     int sx=x+st.x(),sy=y+st.y(),sz=z+st.z();
     int fx=sx,fz=sz+11;
     server.runCommand("tp @a "+fx+" "+(sy+4)+" "+fz+" 180 0");waitLocation(c,fx,fz,30);
     shot(c,root.resolve("showcase-"+st.god().name().toLowerCase(Locale.ROOT)+"-front.png"));
     int qx=sx-6,qz=sz+10;
     server.runCommand("tp @a "+qx+" "+(sy+4)+" "+qz+" 211 0");waitLocation(c,qx,qz,30);
     shot(c,root.resolve("showcase-"+st.god().name().toLowerCase(Locale.ROOT)+"-quarter.png"));
    }
    for(var st:OlympusTemples.statues(site))if(seen.add(st.god())){
     if(headOnly&&st.god()!=OlympianStatues.God.ATHENA&&st.god()!=OlympianStatues.God.POSEIDON&&st.god()!=OlympianStatues.God.ANANKE&&st.god()!=OlympianStatues.God.HADES)continue;
     int sx=x+st.x(),sy=y+st.y(),sz=z+st.z();int vx=st.facing().getStepX(),vz=st.facing().getStepZ();
     double yaw=st.facing()==Direction.SOUTH?180:st.facing()==Direction.NORTH?0:st.facing()==Direction.EAST?90:-90;
     boolean smallHades=st.god()==OlympianStatues.God.HADES; int far=smallHades?12:10,side=smallHades?5:5,camY=sy+(smallHades?4:5); int cx=sx+vx*far-vz*side,cz=sz+vz*far+vx*side; yaw+=smallHades?22.6:26.6;
     server.runCommand("tp @a "+cx+" "+camY+" "+cz+" "+yaw+" 0");waitLocation(c,cx,cz,25);shot(c,root.resolve("statue-"+st.god().name().toLowerCase(Locale.ROOT)+".png"));
     if(st.god()==OlympianStatues.God.CHAOS||st.god()==OlympianStatues.God.CHRONOS||st.god()==OlympianStatues.God.ANANKE||st.god()==OlympianStatues.God.HADES){
      int front=smallHades?13:12; int fx=sx+vx*front,fz=sz+vz*front;
      server.runCommand("tp @a "+fx+" "+camY+" "+fz+" "+(yaw-(smallHades?22.6:26.6))+" 0");
      waitLocation(c,fx,fz,28);shot(c,root.resolve("front-"+st.god().name().toLowerCase(Locale.ROOT)+".png"));
     }
    }
   }
   check(seen.size()==(headOnly?16:17),"missing deity statue screenshots "+seen);
   check(chestTotal==(headOnly?15:25),"unexpected seeded chest count "+chestTotal);
   var main=sites.stream().filter(s->s.kind()==0).findFirst().orElseThrow();
   int px=main.x()-4,py=main.y()+5,pz=main.z()-14;
   server.runCommand("tp @a "+px+" "+(py+1)+" "+(pz+4)+" 180 0");waitLocation(c,px,pz+4,65);server.runCommand("gamemode survival @a");c.waitTicks(5);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var at=new BlockPos(px,py,pz);var st=l.getBlockState(at);
    check(st.is(OlympianStatues.block(OlympianStatues.God.ZEUS)),"Zeus anchor missing");
    var stack=new ItemStack(Items.GOLD_INGOT,2);p.setItemInHand(InteractionHand.MAIN_HAND,stack);
    var hit=new BlockHitResult(Vec3.atCenterOf(at),Direction.SOUTH,at,false);
    var result=st.useItemOn(stack,l,p,InteractionHand.MAIN_HAND,hit);
    check(result==InteractionResult.SUCCESS_SERVER||result==InteractionResult.SUCCESS,"prayer failed "+result);
    check(stack.getCount()==1&&p.hasEffect(MobEffects.STRENGTH)&&p.hasEffect(MobEffects.HASTE),"Zeus did not consume offering or grant buffs");
    check(OlympianStatues.remainingPrayerTicks(p,OlympianStatues.God.ZEUS)>3500,"deity cooldown missing");
    var at2=new BlockPos(main.x()+4,py,pz);var st2=l.getBlockState(at2);check(st2.is(OlympianStatues.block(OlympianStatues.God.HERA)),"Hera anchor missing");
    var second=st2.useItemOn(stack,l,p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(at2),Direction.SOUTH,at2,false));
    check(second==InteractionResult.FAIL&&stack.getCount()==1&&OlympianStatues.remainingPrayerTicks(p,OlympianStatues.God.HERA)>1400,"prayer global cooldown bypassed");
    System.out.println("OLYMPUS PRAYER PASS offering, buffs, god + global cooldown");return true;});
   server.runCommand("gamemode creative @a");
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var anchor=new BlockPos(main.x()+39,main.y()+48,main.z()+25);
    for(int dx=-6;dx<=6;dx++)for(int dz=-6;dz<=6;dz++)l.setBlockAndUpdate(anchor.offset(dx,-1,dz),Blocks.STONE.defaultBlockState());
    int tested=0;
    for(var god:OlympianStatues.God.values()){if(god==OlympianStatues.God.CRONUS)continue;
     p.setYRot((tested%4)*90f);
     var statue=OlympianStatues.item(god);var stack=new ItemStack(statue);p.setItemInHand(InteractionHand.MAIN_HAND,stack);
     var place=((BlockItem)statue).place(new BlockPlaceContext(p,InteractionHand.MAIN_HAND,stack,new BlockHitResult(Vec3.atCenterOf(anchor.below()).add(0,.5,0),Direction.UP,anchor.below(),false)));
     check(place==InteractionResult.SUCCESS_SERVER||place==InteractionResult.SUCCESS,"manual statue item placement "+god+" "+place);
     var state=l.getBlockState(anchor);check(state.is(OlympianStatues.block(god)),"manual anchor missing "+god);
     var face=state.getValue(OlympianStatues.FACING);
     int count=0;
     for(int i=0;i<OlympianStatues.partCapacity(god);i++){
      var pos=OlympianStatues.partPosition(anchor,i,face,god);var part=l.getBlockState(pos);
      if(part.is(OlympianStatues.block(god))){
       check(OlympianStatues.partId(part)==i&&part.getValue(OlympianStatues.FACING)==face,"wrong placed statue part "+god+" "+i);
       check(OlympianStatues.anchor(pos,part).equals(anchor),"statue anchor rotation mismatch "+god+" "+i);
       count++;
      }
     }
     check(count==OlympianStatues.parts(god),"manual statue missing parts "+god);
     l.removeBlock(anchor,false);
     for(int i=0;i<OlympianStatues.partCapacity(god);i++)check(!l.getBlockState(OlympianStatues.partPosition(anchor,i,face,god)).is(OlympianStatues.block(god)),"orphaned statue section "+god);
     tested++;
     System.out.println("OLYMPUS MANUAL STATUE PASS "+god+" "+count+" parts facing "+face+" and removal");
    }
        check(tested==17,"not all statue items tested");
    for(int turn=0;turn<4;turn++){
     var god=OlympianStatues.God.HADES;p.setYRot(turn*90f);var it=OlympianStatues.item(god);var stack=new ItemStack(it);p.setItemInHand(InteractionHand.MAIN_HAND,stack);
     var place=((BlockItem)it).place(new BlockPlaceContext(p,InteractionHand.MAIN_HAND,stack,new BlockHitResult(Vec3.atCenterOf(anchor.below()).add(0,.5,0),Direction.UP,anchor.below(),false)));
     check(place==InteractionResult.SUCCESS_SERVER||place==InteractionResult.SUCCESS,"enlarged Hades rotation failed "+turn);var face=l.getBlockState(anchor).getValue(OlympianStatues.FACING);int count=0;
     for(int i=0;i<OlympianStatues.partCapacity(god);i++){var pos=OlympianStatues.partPosition(anchor,i,face,god);var part=l.getBlockState(pos);if(part.is(OlympianStatues.block(god))){check(OlympianStatues.partId(part)==i&&OlympianStatues.anchor(pos,part).equals(anchor),"Hades extension misaligned "+i);count++;}}
     check(count==OlympianStatues.parts(god),"Hades rotated parts incomplete " + count);l.removeBlock(anchor,false);
     for(int i=0;i<OlympianStatues.partCapacity(god);i++)check(!l.getBlockState(OlympianStatues.partPosition(anchor,i,face,god)).is(OlympianStatues.block(god)),"Hades orphan part "+i);
     System.out.println("HADES MONUMENT ROTATION PASS "+face+" "+count);
    }
    System.out.println("OLYMPUS ALL MANUAL STATUES PASS "+tested);
    return true;});
   // Fixed compass-aligned showcase: no quarter-view camera or nearby temple columns can be mistaken for a rotated model.
   int gx=main.x()+39,gy=main.y()+48,gz=main.z()+25;
   var galleryAnchor=new BlockPos(gx,gy,gz);
   server.runCommand("gamemode spectator @a");server.runCommand("time set 6000");
   server.runCommand("tp @a "+gx+" "+(gy+3)+" "+(gz+12)+" 180 0");waitLocation(c,gx,gz+12,50);
   server.computeOnServer(s->{var l=s.overworld();for(int dx=-7;dx<=7;dx++)for(int dz=-7;dz<=7;dz++)l.setBlockAndUpdate(galleryAnchor.offset(dx,-1,dz),Blocks.SMOOTH_QUARTZ.defaultBlockState());return true;});
   for(var god:OlympianStatues.God.values()){if(god==OlympianStatues.God.CRONUS)continue;
     for(var face:new Direction[]{Direction.NORTH,Direction.EAST,Direction.WEST,Direction.SOUTH}){
      server.computeOnServer(s->{var l=s.overworld();check(OlympianStatues.place(l,galleryAnchor,god,face,null),"gallery place failed "+god+" "+face);int count=0;
       for(int i=0;i<OlympianStatues.partCapacity(god);i++){var pos=OlympianStatues.partPosition(galleryAnchor,i,face,god);var part=l.getBlockState(pos);if(part.is(OlympianStatues.block(god))){check(OlympianStatues.partId(part)==i&&part.getValue(OlympianStatues.FACING)==face&&OlympianStatues.anchor(pos,part).equals(galleryAnchor),"gallery anchor/face mismatch "+god+" "+face+" "+i);count++;}}
       check(count==OlympianStatues.parts(god),"gallery rotation incomplete "+god+" "+face+" "+count);System.out.println("GALLERY ROTATION PASS "+god+" "+face+" "+count);return true;});
      if(face==Direction.SOUTH){c.waitTicks(35);shot(c,root.resolve("gallery-front-"+god.name().toLowerCase(Locale.ROOT)+".png"));}
      server.computeOnServer(s->{var l=s.overworld();l.removeBlock(galleryAnchor,false);for(int i=0;i<OlympianStatues.partCapacity(god);i++)check(!l.getBlockState(OlympianStatues.partPosition(galleryAnchor,i,face,god)).is(OlympianStatues.block(god)),"gallery orphan "+god+" "+face+" "+i);return true;});
     }
   }
   System.out.println("GALLERY FRONT PASS 17 statues, 68 rotations");
   System.out.println("ALPHA PASS olympus "+(headOnly?4:7)+" temples "+chestTotal+" chests, prayer and statue placement");
  }
 }
}

