package everterra.alpha;
import com.everterra.next.worldgen.*;
import com.everterra.next.mining.PenglaiRelicsWorld;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.FluidTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean b,String m){if(!b)throw new IllegalStateException(m);}
 static void waitAt(ClientGameTestContext c,int x,int z,int ticks){c.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-x)<3&&Math.abs(mc.player.getZ()-z)<3&&mc.level.hasChunk(x>>4,z>>4),2400);c.waitTicks(ticks);}
 static void shot(ClientGameTestContext c,Path p){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(p);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),160);f.join();}
 static int[] rot(int x,int z,int n){return switch(n&3){case 1->new int[]{-z,x};case 2->new int[]{-x,-z};case 3->new int[]{z,-x};default->new int[]{x,z};};}
 static BlockPos chestPos(int x,int y,int z,int dx,int dy,int dz,int facing){int[] a=rot(dx,dz,facing);return new BlockPos(x+a[0],y+dy,z+a[1]);}
 static void verifyChest(ServerLevel l,BlockPos p,String table,boolean wet){
   var st=l.getBlockState(p);check(st.is(Blocks.CHEST),"chest block missing "+p+" "+st);
   if(wet)check(st.getValue(BlockStateProperties.WATERLOGGED),"sunken chest not waterlogged "+p);
   check(l.getBlockEntity(p) instanceof RandomizableContainerBlockEntity,"missing chest entity "+p);
   var chest=(RandomizableContainerBlockEntity)l.getBlockEntity(p);check(PenglaiLoot.key(table).equals(chest.getLootTable()),"incorrect or absent seed loot table "+p+" expected "+table+" got "+chest.getLootTable());
   int occupied=0,total=0;var contents=new ArrayList<String>();
   for(int i=0;i<chest.getContainerSize();i++){var stack=chest.getItem(i);if(!stack.isEmpty()){occupied++;total+=stack.getCount();contents.add(stack.getItem().toString()+"x"+stack.getCount());for(var seal:PenglaiRelicsWorld.SEALS)check(!stack.is(seal),"altar seal appears in loot");}}
   check(occupied>0&&chest.getLootTable()==null,"vanilla loot did not generate "+p);
   for(int i=0;i<chest.getContainerSize();i++)chest.setItem(i,ItemStack.EMPTY);
   check(chest.isEmpty()&&chest.getLootTable()==null,"chest refilled "+p);
   System.out.println("PENGLAI CHEST PASS "+table+" "+p+" stacks="+occupied+" items="+total+" "+contents);
 }
 public void runTest(ClientGameTestContext c){
   var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:everterra"));var root=c.computeOnClient(mc->mc.gameDirectory.toPath());
   c.runOnClient(mc->{mc.options.renderDistance().set(7);mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(45);mc.options.enableVsync().set(false);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
   try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Great Ao and Penglai landmarks");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
     var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,2000);server.runCommand("gamemode spectator @a");server.runCommand("weather clear 100000");server.runCommand("time set 6000");server.runCommand("difficulty peaceful");server.runCommand("effect give @a minecraft:night_vision 600 0 true");
     var sites=server.computeOnServer(s->PenglaiWorld.model(s.overworld()).aoSites(1,0));check(sites.size()==3,"missing Great Ao sites");
     for(var a:sites){
       int x=a.blockX(1.44,0),z=a.blockZ(1.44,0);server.runCommand("tp @a "+x+" 113 "+z+" 0 80");waitAt(c,x,z,100);
       server.computeOnServer(s->{var l=s.overworld();int bed=l.getHeight(Heightmap.Types.OCEAN_FLOOR,x,z)-1;check(bed>66&&bed<85&&l.getFluidState(new BlockPos(x,bed+1,z)).isEmpty(),"head not real emergent terrain "+a.kind()+" y="+bed);
         var nearest=PenglaiAoWorld.nearest(l,new BlockPos(x,bed,z),a.kind(),2500);check(nearest!=null&&nearest.blockX(1.44,0)==x&&nearest.blockZ(1.44,0)==z,"ao locate incorrect");
         System.out.println("GREAT AO HEAD PASS kind="+a.kind()+" bed="+bed+" center="+x+","+z);return true;});
       // An eye is a real dark mineral inlay on the skull.
       int ex=a.blockX(1.43,.162),ez=a.blockZ(1.43,.162);server.runCommand("tp @a "+ex+" 82 "+ez+" 0 60");waitAt(c,ex,ez,75);
       server.computeOnServer(s->{var l=s.overworld();int y=l.getHeight(Heightmap.Types.OCEAN_FLOOR,ex,ez)-1;var st=l.getBlockState(new BlockPos(ex,y,ez));check((st.is(Blocks.OBSIDIAN)||st.is(Blocks.POLISHED_BLACKSTONE))&&y>=65,"Ao exposed eye material missing "+a.kind()+" y="+y+" got "+st);System.out.println("GREAT AO EYE PASS "+a.kind()+" "+ex+" "+y+" "+ez+" "+st);return true;});
       shot(c,root.resolve("ao-eye-"+a.kind()+".png"));
       int hx=a.blockX(1.61,.23),hz=a.blockZ(1.61,.23);float yaw=(float)Math.toDegrees(Math.atan2(hx-x,z-hz));server.runCommand("tp @a "+hx+" 95 "+hz+" "+yaw+" 25");waitAt(c,hx,hz,50);shot(c,root.resolve("ao-head-"+a.kind()+".png"));
       int ex2=a.blockX(1.43,-.162),ez2=a.blockZ(1.43,-.162);
       server.runCommand("tp @a "+ex2+" 87 "+ez2+" 0 90");waitAt(c,ex2,ez2,60);
       server.computeOnServer(s->{var l=s.overworld();int y=l.getHeight(Heightmap.Types.OCEAN_FLOOR,ex2,ez2)-1;var st=l.getBlockState(new BlockPos(ex2,y,ez2));check((st.is(Blocks.OBSIDIAN)||st.is(Blocks.POLISHED_BLACKSTONE))&&y>=65,"Ao opposite eye missing "+a.kind()+" y="+y+" "+st);System.out.println("GREAT AO OPPOSITE EYE PASS "+a.kind()+" y="+y);return true;});
       int mx=a.blockX(1.6012,0),mz=a.blockZ(1.6012,0);server.runCommand("tp @a "+mx+" 95 "+mz+" 0 90");waitAt(c,mx,mz,75);
       server.computeOnServer(s->{var l=s.overworld();for(double[] uv:new double[][]{{1.6012,0},{1.555,.064},{1.555,-.064}}){
         int xx=a.blockX(uv[0],uv[1]),zz=a.blockZ(uv[0],uv[1]),y=l.getHeight(Heightmap.Types.OCEAN_FLOOR,xx,zz)-1;var st=l.getBlockState(new BlockPos(xx,y,zz));
         check(y>=64&&st.is(Blocks.POLISHED_BLACKSTONE),"Ao facial feature missing kind="+a.kind()+" uv="+java.util.Arrays.toString(uv)+" y="+y+" "+st+" model="+PenglaiWorld.model(l).ao(xx,zz));
       }System.out.println("GREAT AO FACE PASS "+a.kind()+" exposed mouth and both nostrils");return true;});
       if(a.kind()==0){
         int fx=a.blockX(1.68,0),fz=a.blockZ(1.68,0);float fyaw=(float)Math.toDegrees(Math.atan2(fx-x,z-fz));
         server.runCommand("tp @a "+fx+" 93 "+fz+" "+fyaw+" 12");waitAt(c,fx,fz,90);shot(c,root.resolve("ao-front-0.png"));
         int sx=a.blockX(1.43,.37),sz=a.blockZ(1.43,.37);float syaw=(float)Math.toDegrees(Math.atan2(sx-x,z-sz));
         server.runCommand("tp @a "+sx+" 105 "+sz+" "+syaw+" 20");waitAt(c,sx,sz,90);shot(c,root.resolve("ao-side-0.png"));
         server.runCommand("tp @a "+x+" 166 "+z+" 0 90");waitAt(c,x,z,70);shot(c,root.resolve("ao-top-0.png"));
       }
     }
     if(Boolean.getBoolean("everterra.alpha.headOnly")){System.out.println("ALPHA PASS penglai-ao-emergent-heads 3 heads, 3 above-water eyes");return;}
     var shrines=server.computeOnServer(s->PenglaiWorld.model(s.overworld()).sanctuaries(1,0));check(shrines.size()==3,"missing primary sanctuaries");
     for(var d:shrines){
       int x=d.x(),z=d.z();server.runCommand("tp @a "+x+" "+(d.y()+28)+" "+z+" 0 55");waitAt(c,x,z,95);
       server.computeOnServer(s->{var l=s.overworld();switch(d.kind()){
         case 0->{verifyChest(l,chestPos(x,d.y(),z,-3,2,7,d.facing()),"penglai_palace",false);verifyChest(l,chestPos(x,d.y(),z,3,2,7,d.facing()),"penglai_palace",false);}
         case 1->{verifyChest(l,chestPos(x,d.y(),z,2,2,2,d.facing()),"fangzhang_skywatch",false);verifyChest(l,chestPos(x,d.y(),z,1,26,2,d.facing()),"fangzhang_skywatch",false);}
         default->verifyChest(l,chestPos(x,d.y(),z,-3,2,3,d.facing()),"yingzhou_moon_pavilion",false);}
         return true;});
       int cx=x+24,cz=z+30;server.runCommand("tp @a "+cx+" "+(d.y()+27)+" "+cz+" 141 30");waitAt(c,cx,cz,55);shot(c,root.resolve("foundation-sanctuary-"+d.kind()+".png"));
     }
     var outposts=server.computeOnServer(s->PenglaiWorld.model(s.overworld()).discoveries(1,0));check(outposts.size()==15,"expected 15 outposts, found "+outposts.size());
     String[] ids={"waygate","watchtower","way_shrine","hermitage","sunken_reliquary"};
     int[][] ch={{3,1,2},{1,1,-1},{-2,1,1},{1,1,1},{0,2,1}};
     var photographed=new HashSet<Integer>();
     for(var d:outposts){int x=d.x(),z=d.z(),k=d.kind();
       int y=server.computeOnServer(s->PenglaiDiscoveryWorld.floor(s.overworld(),d));check(y!=Integer.MIN_VALUE,"invalid actual site "+d);
       server.runCommand("tp @a "+x+" "+(y+(k==4?10:20))+" "+z+" 0 55");waitAt(c,x,z,85);
       server.computeOnServer(s->{var l=s.overworld();int[] at=ch[k];verifyChest(l,chestPos(x,y,z,at[0],at[1],at[2],d.facing()),"penglai_"+ids[k],k==4);return true;});
       if(photographed.add(k)){
         int cx=x+12,cz=z+15;server.runCommand("tp @a "+cx+" "+(y+(k==4?10:14))+" "+cz+" 141 30");waitAt(c,cx,cz,55);shot(c,root.resolve("outpost-"+ids[k]+".png"));
       }
       System.out.println("PENGLAI OUTPOST PASS "+ids[k]+" island="+d.island()+" "+x+" "+y+" "+z);
     }
     System.out.println("ALPHA PASS penglai-ao-journey 3 heads 3 eyes and 20 loot chests in 18 structures");
   }
 }
}
