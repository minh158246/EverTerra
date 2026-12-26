package everterra.alpha;
import com.everterra.next.worldgen.*;
import com.everterra.next.mining.PenglaiRelicsWorld;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.phys.*;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean b,String msg){if(!b)throw new IllegalStateException(msg);}
 static void shot(ClientGameTestContext c,Path p){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(p);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),160);f.join();}
 static void waitLocation(ClientGameTestContext c,int x,int z,int ticks){c.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-x)<3&&Math.abs(mc.player.getZ()-z)<3&&mc.level.hasChunk(x>>4,z>>4),2400);c.waitTicks(ticks);}
 static int[] rotate(int x,int z,int f){return switch(f&3){case 1->new int[]{-z,x};case 2->new int[]{-x,-z};case 3->new int[]{z,-x};default->new int[]{x,z};};}
 static int inventory(net.minecraft.world.entity.player.Player p,Item item){
  int total=0;for(int i=0;i<p.getInventory().getContainerSize();i++){var stack=p.getInventory().getItem(i);if(stack.is(item))total+=stack.getCount();}return total;
 }
 static ItemStack stack(Item i){return i==null?ItemStack.EMPTY:new ItemStack(i);}
 static CraftingInput grid(int w,int h,Item... slots){return CraftingInput.of(w,h,Arrays.stream(slots).map(AlphaClientTest::stack).toList());}
 static ItemStack craft(MinecraftServer s,String name,CraftingInput input,Item expected){
  var k=ResourceKey.create(Registries.RECIPE,Identifier.parse("everterra_next:"+name));
  var r=(CraftingRecipe)s.getRecipeManager().byKey(k).orElseThrow(()->new IllegalStateException("recipe missing "+name)).value();
  check(r.matches(input,s.overworld()),"recipe does not match "+name);var a=r.assemble(input);check(a.is(expected),"wrong recipe result "+name);System.out.println("PENGLAI CRAFT PASS "+name);return a;
 }
 static int oreCount(ServerLevel l,int x,int z){
  int count=0,sky=0,chunks=0;
  for(int cz=(z>>4)-3;cz<=(z>>4)+3;cz++)for(int cx=(x>>4)-3;cx<=(x>>4)+3;cx++){
   var chunk=l.getChunkSource().getChunkNow(cx,cz);if(chunk==null)continue;chunks++;
   var sec=chunk.getSections();for(int i=0;i<sec.length;i++){
    if(!sec[i].maybeHas(st->st.is(PenglaiRelicsWorld.ORE)))continue;
    int sy=(l.getMinY()>>4)+i;
    for(int dy=0;dy<16;dy++)for(int dz=0;dz<16;dz++)for(int dx=0;dx<16;dx++)if(sec[i].getBlockState(dx,dy,dz).is(PenglaiRelicsWorld.ORE)){
     count++;var p=new BlockPos(cx*16+dx,sy*16+dy,cz*16+dz);boolean open=false;for(var d:Direction.values()){var edge=p.relative(d);if(l.hasChunkAt(edge)&&l.getBlockState(edge).isAir()&&l.canSeeSky(edge))open=true;}if(open)sky++;
    }
   }
  }
  System.out.println("PENGLAI ORE PASS chunks="+chunks+" cloudjade="+count+" exposed="+sky);check(chunks>=36&&count>0,"no natural cloudjade");return count;
 }
 public void runTest(ClientGameTestContext c){
  var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:everterra"));var root=c.computeOnClient(mc->mc.gameDirectory.toPath());
  c.runOnClient(mc->{mc.options.renderDistance().set(7);mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(45);mc.options.enableVsync().set(false);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Penglai sanctuaries and relics");settings.setSeed("42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,2000);
   server.runCommand("gamemode spectator @a");server.runCommand("weather clear 100000");server.runCommand("time set 6000");server.runCommand("difficulty peaceful");
   var sites=server.computeOnServer(s->{var l=s.overworld();check(PlanetTerrainDensity.usesMythic(l.getChunkSource().getGenerator()),"wrong preset");var foundSites=PenglaiWorld.model(l).sanctuaries(1,0);check(foundSites.size()==3,"missing temple sites");return foundSites;});
   int tested=0;
   for(var site:sites){
    int kind=site.kind(),x=site.x(),y=site.y(),z=site.z();server.runCommand("gamemode spectator @a");server.runCommand("tp @a "+x+" "+(y+42)+" "+z+" 0 35");waitLocation(c,x,z,140);
    int[] a=rotate(0,kind==0?4:kind==1?2:1,site.facing());var altar=new BlockPos(x+a[0],y+2,z+a[1]);
    server.computeOnServer(s->{var l=s.overworld();var st=l.getBlockState(altar);
     check(st.is(PenglaiRelicsWorld.ALTAR)&&st.getValue(PenglaiRelicsWorld.NATURAL)&&st.getValue(PenglaiRelicsWorld.ISLAND)==kind,"actual altar missing "+site+" got "+st);
     check(l.getBlockState(altar.below()).isSolidRender(),"floating altar");
     var nearest=PenglaiStructureWorld.nearest(l,new BlockPos(x,y,z),kind,2048);check(nearest!=null&&nearest.x()==x&&nearest.z()==z,"locator wrong");
     var sender=new net.minecraft.commands.CommandSource(){public void sendSystemMessage(net.minecraft.network.chat.Component m){System.out.println("PENGLAI LOCATE STRUCTURE "+m.getString());}public boolean acceptsSuccess(){return true;}public boolean acceptsFailure(){return true;}public boolean shouldInformAdmins(){return false;}};
     s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSource(sender).withPosition(new Vec3(x,y,z)),"everterra penglai locate "+(kind==0?"palace":kind==1?"skywatch":"moon_pavilion"));
     System.out.println("PENGLAI STRUCTURE PASS "+site+" altar="+altar);if(kind<2)oreCount(l,x,z);
     return true;
    });
    int camX=x+(kind==1?38:29),camZ=z+(kind==1?42:32);server.runCommand("tp @a "+camX+" "+(y+(kind==1?39:24))+" "+camZ+" 138 25");waitLocation(c,camX,camZ,80);shot(c,root.resolve("sanctuary-"+kind+".png"));
    server.runCommand("tp @a "+(altar.getX()+.5)+" "+(altar.getY()+1)+" "+(altar.getZ()+.5));server.runCommand("gamemode survival @a");c.waitTicks(6);
    server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var offered=new ItemStack(PenglaiRelicsWorld.SHARD,3);p.setItemInHand(InteractionHand.MAIN_HAND,offered);
     int before=inventory(p,PenglaiRelicsWorld.SEALS[kind]);
     var result=l.getBlockState(altar).useItemOn(offered,l,p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(altar),Direction.UP,altar,false));
     check(result==InteractionResult.SUCCESS_SERVER||result==InteractionResult.SUCCESS,"altar interaction failed "+result);
     check(offered.isEmpty()&&inventory(p,PenglaiRelicsWorld.SEALS[kind])==before+1,"altar offering did not exchange correctly");
     check(l.getBlockState(altar).getDestroyProgress(p,l,altar)==0,"natural altar is not protected");
     // Placing an inert replica cannot duplicate a seal.
     var fake=altar.offset(1,1,0);l.setBlockAndUpdate(fake,PenglaiRelicsWorld.ALTAR.defaultBlockState());var test=new ItemStack(PenglaiRelicsWorld.SHARD,3);
     int count=inventory(p,PenglaiRelicsWorld.SEALS[0]);l.getBlockState(fake).useItemOn(test,l,p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(fake),Direction.UP,fake,false));
     check(test.getCount()==3&&inventory(p,PenglaiRelicsWorld.SEALS[0])==count,"replica yielded a seal");l.removeBlock(fake,false);
     System.out.println("PENGLAI ALTAR EXCHANGE PASS kind="+kind);return true;
    });tested++;
   }
   check(tested==3,"not all sanctuaries tested");
   server.computeOnServer(s->{var p=s.overworld().players().getFirst();var j=PenglaiRelicsWorld.SHARD;var seal=PenglaiRelicsWorld.SEALS;
    var pearl=craft(s,"tideward_pearl",grid(3,3,j,seal[0],j,seal[1],Items.AMETHYST_SHARD,seal[2],j,Items.NAUTILUS_SHELL,j),PenglaiRelicsWorld.PEARL);
    var elixir=craft(s,"longevity_elixir",grid(3,3,null,j,null,j,Items.GOLDEN_APPLE,j,null,Items.GLASS_BOTTLE,null),PenglaiRelicsWorld.ELIXIR);
    p.setItemInHand(InteractionHand.MAIN_HAND,pearl);var result=PenglaiRelicsWorld.PEARL.use(s.overworld(),p,InteractionHand.MAIN_HAND);check(result==InteractionResult.SUCCESS_SERVER||result==InteractionResult.SUCCESS,"pearl use failed");
    check(PenglaiRelicsWorld.warded(p)&&p.hasEffect(MobEffects.WATER_BREATHING)&&pearl.getDamageValue()==1,"pearl failed actual ward");
    check(PenglaiRelicsWorld.PEARL.use(s.overworld(),p,InteractionHand.MAIN_HAND)==InteractionResult.FAIL,"pearl cooldown bypassed");
    p.setHealth(8);p.setItemInHand(InteractionHand.MAIN_HAND,elixir);PenglaiRelicsWorld.ELIXIR.use(s.overworld(),p,InteractionHand.MAIN_HAND);
    check(p.getHealth()>=12&&p.hasEffect(MobEffects.REGENERATION)&&p.hasEffect(MobEffects.ABSORPTION)&&elixir.isEmpty(),"elixir not effective");
    p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(PenglaiRelicsWorld.PEARL));p.getInventory().setItem(1,new ItemStack(PenglaiRelicsWorld.SHARD));p.getInventory().setItem(2,new ItemStack(seal[0]));p.getInventory().setItem(3,new ItemStack(seal[1]));p.getInventory().setItem(4,new ItemStack(seal[2]));p.getInventory().setItem(5,new ItemStack(PenglaiRelicsWorld.ELIXIR));
    System.out.println("PENGLAI RELICS PASS pearl ward and cooldown, elixir healing and effects");return true;
   });
   c.waitTicks(25);shot(c,root.resolve("penglai-relics-held.png"));
   server.runCommand("gamemode spectator @a");
   var routes=server.computeOnServer(s->PenglaiWorld.model(s.overworld()).cascades(1,0));check(routes.size()==2,"missing model routes");
   for(var route:routes){
    var columns=route.columns();var wet=new HashSet<Integer>();var first=columns.getFirst();var last=columns.getLast();int stride=50;
    for(int idx=0;idx<columns.size();idx+=stride){
     var p=columns.get(Math.min(idx+stride/2,columns.size()-1));server.runCommand("tp @a "+p.x()+" "+(p.y()+28)+" "+p.z()+" 0 35");waitLocation(c,p.x(),p.z(),130);
     var slice=server.computeOnServer(s->{var l=s.overworld();var found=new ArrayList<Integer>();for(int i=0;i<columns.size();i++){var q=columns.get(i);var b=new BlockPos(q.x(),q.y(),q.z());if(l.hasChunkAt(b)&&(l.getFluidState(b).is(FluidTags.WATER)||l.getFluidState(b.above()).is(FluidTags.WATER)||l.getFluidState(b.below()).is(FluidTags.WATER)))found.add(i);}return found;});wet.addAll(slice);
    }
    int maxgap=0,gap=0,minY=999,maxY=-999;for(int i=0;i<columns.size();i++){if(wet.contains(i)){gap=0;minY=Math.min(minY,columns.get(i).y());maxY=Math.max(maxY,columns.get(i).y());}else{gap++;maxgap=Math.max(maxgap,gap);}}
    System.out.println("PENGLAI CASCADE ACTUAL kind="+route.kind()+" water="+wet.size()+"/"+columns.size()+" maxGap="+maxgap+" vertical="+(maxY-minY)+" outlet="+last);
    check(wet.size()>=columns.size()*.87&&maxgap<=9&&maxY-minY>=45&&minY<=65,"cascade discontinuity or no sea outlet");
    var mid=columns.get(columns.size()/2);server.runCommand("tp @a "+(mid.x()+10)+" "+(mid.y()+8)+" "+(mid.z()+12)+" 140 24");waitLocation(c,mid.x()+10,mid.z()+12,70);shot(c,root.resolve("cascade-"+route.kind()+".png"));
   }
   System.out.println("ALPHA PASS penglai-content");
  }
 }
}

