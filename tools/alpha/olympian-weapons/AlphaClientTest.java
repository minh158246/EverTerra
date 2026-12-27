package everterra.alpha;
import com.everterra.next.mining.*;
import com.everterra.next.client.RelicVisuals;
import com.everterra.next.worldgen.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.util.Brightness;
import com.mojang.math.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean yes,String msg){if(!yes)throw new IllegalStateException(msg);}
 static Item item(String id){return BuiltInRegistries.ITEM.getValue(Identifier.parse(id.contains(":")?id:"everterra_next:"+id));}
 static void shot(ClientGameTestContext c,Path path){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(path);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),200);f.join();}
 static void craft(net.minecraft.server.MinecraftServer s,String result,int count,String... in){
  var stacks=new ArrayList<ItemStack>();for(String id:in){if(id.isEmpty())stacks.add(ItemStack.EMPTY);else{Item i=item(id);check(i!=Items.AIR,"unknown ingredient "+id);stacks.add(new ItemStack(i));}}
  var input=CraftingInput.of(3,3,stacks);var l=s.overworld();
  var recipe=s.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,input,l).orElseThrow(()->new IllegalStateException("missing crafting match "+result));
  var output=recipe.value().assemble(input);check(output.is(item(result))&&output.getCount()==count,"incorrect crafted "+result+" "+output);
  System.out.println("CRAFT PASS "+result+" x"+count);
 }
 static Path filmStage(Path root,String id,String part){var p=root.resolve("film").resolve(id).resolve(part);try{Files.createDirectories(p);}catch(Exception e){throw new RuntimeException(e);}return p;}
 static void filmFrame(ClientGameTestContext c,Path dir,int index){c.waitTicks(1);shot(c,dir.resolve(String.format("frame-%03d.png",index)));}
 static void filmIdle(ClientGameTestContext c,Path dir,int count){for(int f=0;f<count;f++)filmFrame(c,dir,f);}
 static void filmAttack(ClientGameTestContext c,Path dir){
  // Slowed vanilla swing duration for footage only; the actual model animation uses normalized progress.
  c.runOnClient(mc->mc.player.swing(InteractionHand.MAIN_HAND,new net.minecraft.world.item.component.SwingAnimation(net.minecraft.world.item.SwingAnimationType.WHACK,44),false));
  for(int f=0;f<26;f++)filmFrame(c,dir,f);
  c.waitTicks(45);
 }
 // Exercise Better Combat's real input path and event callbacks, never force a vanilla swing.
 static final java.util.concurrent.atomic.AtomicInteger bcStarts=new java.util.concurrent.atomic.AtomicInteger(),bcHits=new java.util.concurrent.atomic.AtomicInteger();
 static final java.util.Set<String> bcAnimations=java.util.concurrent.ConcurrentHashMap.newKeySet();
 static void registerBC(){
  try{
   var events=Class.forName("net.bettercombat.api.client.BetterCombatClientEvents");
   for(String name:new String[]{"ATTACK_START","ATTACK_HIT"}){
    var publisher=events.getField(name).get(null);
    var type=Class.forName(events.getName()+(name.equals("ATTACK_START")?"$PlayerAttackStart":"$PlayerAttackHit"));
    Object listener=java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(),new Class[]{type},(proxy,method,args)->{
      if(args==null||args.length<2)return null;
      var hand=args[1];var attack=hand.getClass().getMethod("attack").invoke(hand);
      var animation=(String)attack.getClass().getMethod("animation").invoke(attack);
      if(name.equals("ATTACK_START")){bcStarts.incrementAndGet();bcAnimations.add(animation);System.out.println("BC START "+animation);}
      else if(args[2] instanceof java.util.List<?> list && !list.isEmpty()){bcHits.incrementAndGet();System.out.println("BC HIT "+animation+" targets="+list.size());}
      return null;
    });
    publisher.getClass().getMethod("register",Object.class).invoke(publisher,listener);
   }
  }catch(Exception ex){throw new RuntimeException("BC event registration",ex);}
 }
 static void bcAttack(ClientGameTestContext c,Path dir){
  c.getInput().holdKey(options->options.keyAttack);
  try{
   for(int f=0;f<36;f++)filmFrame(c,dir,f);
  }finally{c.getInput().releaseKey(options->options.keyAttack);}
  c.waitTicks(20);
 }
 static void waitLocation(ClientGameTestContext c,int x,int z,int ticks){c.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-x)<3&&Math.abs(mc.player.getZ()-z)<3&&mc.level.hasChunk(x>>4,z>>4),3600);c.waitTicks(ticks);}
 static <T>T replayServer(ClientGameTestContext c,java.util.function.Function<net.minecraft.server.MinecraftServer,T> fn){
  var f=new CompletableFuture<T>();c.runOnClient(mc->{var s=mc.getSingleplayerServer();s.execute(()->{try{f.complete(fn.apply(s));}catch(Throwable t){f.completeExceptionally(t);}});});c.waitFor(mc->f.isDone(),2400);return f.join();
 }
 static void oceanReplay(ClientGameTestContext c){
  var root=c.computeOnClient(mc->mc.gameDirectory.toPath());
  c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(30);mc.createWorldOpenFlows().openWorld("OceanAudit",()->{});});
  c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null,3600);
  if(Boolean.getBoolean("everterra.ocean.squareAudit")){
   int sea=replayServer(c,s->{var l=s.overworld();var p=l.players().getFirst();p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.getInventory().clearContent();p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
    for(var slot:java.util.List.of(net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.entity.EquipmentSlot.CHEST,net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.entity.EquipmentSlot.FEET))p.setItemSlot(slot,ItemStack.EMPTY);
    p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(l,184.5,l.getSeaLevel()+30,-4804.5,Set.of(),0f,65f,false);return l.getSeaLevel();});
   c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getZ()+4804.5)<2&&mc.level.hasChunk(184>>4,-4793>>4),2400);
   c.waitTicks(35);c.runOnClient(mc->{mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set(82);mc.player.setYRot(0);mc.player.setXRot(65);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});
   c.waitTicks(5);filmIdle(c,filmStage(root,"ocean_square","01-empty-hands-over-sea"),26);
   c.getInput().holdKey(o->o.keyUp);try{filmIdle(c,filmStage(root,"ocean_square","02-moving-over-sea"),34);}finally{c.getInput().releaseKey(o->o.keyUp);}
   replayServer(c,s->{var l=s.overworld();var p=l.players().getFirst();p.teleportTo(l,195.5,sea+14,-4793.5,Set.of(),45f,72f,false);return true;});
   c.waitTicks(20);c.runOnClient(mc->{mc.player.setYRot(45);mc.player.setXRot(72);});c.waitTicks(6);
   filmIdle(c,filmStage(root,"ocean_square","03-low-over-sea"),20);
   if(Boolean.getBoolean("everterra.ocean.skywalkAudit")){
    // Native above-water flight lease: no held weapon, only actual boots.
    replayServer(c,s->{var l=s.overworld();var p=l.players().getFirst();p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,new ItemStack(com.everterra.next.mining.OlympianArmor96.TALARIA));p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);p.teleportTo(l,195.5,sea+35,-4793.5,Set.of(),45f,0f,false);return true;});
    c.waitFor(mc->mc.player!=null&&mc.player.getAbilities().mayfly,160);
    c.getInput().holdKeyFor(o->o.keyJump,1);c.waitTicks(2);c.getInput().holdKeyFor(o->o.keyJump,1);
    c.waitFor(mc->mc.player!=null&&mc.player.getAbilities().flying,160);
    c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.options.fov().set(70);mc.player.setXRot(30);});c.waitTicks(6);
    c.getInput().holdKey(o->o.keyUp);c.getInput().holdKey(o->o.keySprint);
    try{filmIdle(c,filmStage(root,"ocean_square","04-skywalk-over-sea"),30);}finally{c.getInput().releaseKey(o->o.keyUp);c.getInput().releaseKey(o->o.keySprint);}
    check(replayServer(c,s->{var l=s.overworld();var p=l.players().getFirst();return p.getAbilities().flying&&l.getBlockState(BlockPos.containing(p.position().add(0,-.5,0))).isAir();}),"Skywalk false platform/flight failed");
    System.out.println("ALPHA PASS OCEAN SKYWALK: genuine fly-enabled sky-running over sea, no placed blocks");
   }
   System.out.println("ALPHA PASS OCEAN SQUARE AUDIT: deep ocean, empty hands/armor, moving view, no trident casts");
   var closing=c.computeOnClient(mc->mc.getSingleplayerServer());c.runOnClient(mc->mc.disconnect(new net.minecraft.client.gui.screens.TitleScreen(),false));c.waitFor(mc->closing.isStopped()&&mc.getSingleplayerServer()==null,600);c.waitTicks(6);return;
  }
  replayServer(c,s->{var l=s.overworld();var p=l.players().getFirst();int sea=l.getSeaLevel();
    p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
    p.teleportTo(l,184.5,sea+4,-4804.5,Set.of(),0f,28f,false);
    var stack=new ItemStack(OlympianWeapons.POSEIDON_TRIDENT);p.setItemInHand(InteractionHand.MAIN_HAND,stack);return sea;});
  c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getZ()+4804.5)<2&&mc.level.hasChunk(184>>4,-4793>>4),2400);
  c.waitTicks(30);
  c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.player.setYRot(0);mc.player.setXRot(28);});
  c.waitTicks(6);
  var source=replayServer(c,s->{var p=s.overworld().players().getFirst();p.setYRot(0);p.setXRot(28);var src=OlympianOceanDominion.liftSource(s.overworld(),p);check(src!=null&&src.waters()==OlympianOceanDominion.Waters.SEA,"No lift source "+src);return src;});
  System.out.println("TIDAL GRASP SOURCE "+source);
  c.getInput().holdKeyFor(options->java.util.Arrays.stream(options.keyMappings).filter(k->k.getName().equals("key.everterra_next.temporal_paradox")).findFirst().orElseThrow(),1);
  c.waitTicks(4);
  var itemId=replayServer(c,s->{var l=s.overworld();var p=l.players().getFirst();var lift=OlympianWaterLift.snapshot(p);check(lift!=null,"R did not activate Tidal Grasp");var pos=lift.source().add(0,.2,0);var it=new net.minecraft.world.entity.item.ItemEntity(l,pos.x,pos.y,pos.z,new ItemStack(Items.STICK));it.setPickUpDelay(300);l.addFreshEntity(it);return it.getUUID();});
  c.runOnClient(mc->{mc.player.setYRot(0);mc.player.setXRot(-5);});
  replayServer(c,s->{var p=s.overworld().players().getFirst();p.setYRot(0);p.setXRot(-5);return true;});
  filmIdle(c,filmStage(root,"poseidon_trident","05-water-lift"),30);
  var lifted=replayServer(c,s->{var l=s.overworld();var p=l.players().getFirst();var f=OlympianWaterLift.snapshot(p);check(f!=null&&f.center().y>f.source().y+2,"Water failed to rise: "+f);var it=l.getEntity(itemId);check(it!=null&&it.getY()>f.source().y+.5,"Item wasn't lifted: "+(it==null?null:it.position()));check(OlympianAbilities.charge(p.getMainHandItem())==0,"Incorrect Tidal Charge");return f;});
  check(c.computeOnClient(mc->com.everterra.next.client.OlympianWaterLiftClient.renderedQuads())>100,"No native water mesh");
  System.out.println("TIDAL GRASP LIFT PASS "+lifted);
  c.runOnClient(mc->{mc.player.setYRot(40);mc.player.setXRot(-18);});
  replayServer(c,s->{var p=s.overworld().players().getFirst();p.setYRot(40);p.setXRot(-18);return true;});
  filmIdle(c,filmStage(root,"poseidon_trident","06-water-steer"),20);
  var steered=replayServer(c,s->{var p=s.overworld().players().getFirst();var f=OlympianWaterLift.snapshot(p);check(f!=null&&f.center().distanceTo(lifted.center())>1.5,"Volume didn't follow aim");return f;});
  System.out.println("TIDAL GRASP STEER PASS "+steered);
  c.getInput().holdKeyFor(options->java.util.Arrays.stream(options.keyMappings).filter(k->k.getName().equals("key.everterra_next.temporal_paradox")).findFirst().orElseThrow(),1);
  c.waitTicks(4);
  var launch=replayServer(c,s->{var p=s.overworld().players().getFirst();var f=OlympianWaterLift.snapshot(p);check(f!=null&&f.phase()==1,"R did not release");return f;});
  filmIdle(c,filmStage(root,"poseidon_trident","07-water-launch"),20);
  replayServer(c,s->{var p=s.overworld().players().getFirst();var f=OlympianWaterLift.snapshot(p);check(f==null||f.center().distanceTo(launch.center())>3,"Water did not travel");return true;});
  c.waitTicks(40);
  replayServer(c,s->{var l=s.overworld();var p=l.players().getFirst();check(OlympianWaterLift.snapshot(p)==null,"Water volume didn't expire");check(l.getFluidState(BlockPos.containing(source.center().add(0,-.25,0))).is(net.minecraft.tags.FluidTags.WATER),"Original water source missing");return true;});
  // Call the Waves and a real, large moving wave crest on the actual seed ocean.
  replayServer(c,s->{var l=s.overworld();var p=l.players().getFirst();p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(l,184.5,l.getSeaLevel()+4,-4804.5,Set.of(),0f,28f,false);var st=new ItemStack(OlympianWeapons.POSEIDON_TRIDENT);p.setItemInHand(InteractionHand.MAIN_HAND,st);return true;});
  c.waitTicks(15);c.runOnClient(mc->{mc.player.setYRot(0);mc.player.setXRot(28);});
  c.getInput().holdKeyFor(options->java.util.Arrays.stream(options.keyMappings).filter(k->k.getName().equals("key.everterra_next.divine_secondary")).findFirst().orElseThrow(),1);c.waitTicks(6);
  var normal=replayServer(c,s->{var p=s.overworld().players().getFirst();var f=OlympianOceanDominion.profile(s.overworld(),p);check(f!=null&&f.waters()==OlympianOceanDominion.Waters.SEA&&!f.charged(),"Z failed to call waves");return f;});
  System.out.println("CALL THE WAVES PASS "+normal);
  c.runOnClient(mc->{mc.player.setXRot(12);});
  filmIdle(c,filmStage(root,"poseidon_trident","08-call-waves"),35);
  c.waitTicks(170);
  replayServer(c,s->{var l=s.overworld();var p=l.players().getFirst();p.teleportTo(l,184.5,l.getSeaLevel()+4,-4804.5,Set.of(),0f,28f,false);var st=new ItemStack(OlympianWeapons.POSEIDON_TRIDENT);p.setItemInHand(InteractionHand.MAIN_HAND,st);return true;});
  c.waitTicks(12);c.runOnClient(mc->{mc.player.setYRot(0);mc.player.setXRot(28);});
  var actors=replayServer(c,s->{var l=s.overworld();var p=l.players().getFirst();p.setXRot(28);p.setYRot(0);var source2=OlympianOceanDominion.liftSource(l,p);check(source2!=null&&source2.waters()==OlympianOceanDominion.Waters.SEA,"Tsunami source missing");
    Vec3 base=source2.center().add(0,0,10);var boat=EntityTypes.OAK_BOAT.create(l,EntitySpawnReason.TRIGGERED);boat.setPos(base);l.addFreshEntity(boat);var obj=new net.minecraft.world.entity.item.ItemEntity(l,base.x+2,base.y+.1,base.z,new ItemStack(Items.STICK));obj.setPickUpDelay(200);l.addFreshEntity(obj);
    p.setShiftKeyDown(true);var st=p.getMainHandItem();var cast=st.getItem().use(l,p,InteractionHand.MAIN_HAND);p.setShiftKeyDown(false);check(cast.consumesAction()&&OlympianAbilities.charge(st)==0,"Ocean breaker rejected");
    return new Object[]{source2.center(),boat.getUUID(),boat.position(),obj.getUUID(),obj.position()};});
  c.runOnClient(mc->{mc.player.setYRot(0);mc.player.setXRot(10);});
  double peak=0,clientPeak=0;Path waveFilm=filmStage(root,"poseidon_trident","09-tsunami");
  for(int i=0;i<42;i++){filmFrame(c,waveFilm,i);if(i%3==0){
    Vec3 src=(Vec3)actors[0];double p0=replayServer(c,s->{var l=s.overworld();double v=0;for(int dx=-8;dx<=8;dx+=2)for(int dz=-3;dz<=40;dz+=2)v=Math.max(v,OlympianPoseidonReborn.seaHeightOffset(l,src.x+dx,src.z+dz,l.getGameTime()));return v;});peak=Math.max(peak,p0);
    double p1=c.computeOnClient(mc->{double v=0;for(int dx=-8;dx<=8;dx+=2)for(int dz=-3;dz<=40;dz+=2)v=Math.max(v,com.everterra.next.client.OlympianPoseidonRebornVisual.heightOffset(mc.level,src.x+dx,src.z+dz,mc.level.getGameTime()));return v;});clientPeak=Math.max(clientPeak,p1);
  }}
  check(peak>4&&clientPeak>4,"Native tsunami height too small "+peak+"/"+clientPeak);
  var movements=replayServer(c,s->{var l=s.overworld();var b=l.getEntity((UUID)actors[1]);var e=l.getEntity((UUID)actors[3]);check(b!=null&&e!=null,"Missing wave test actors");return new double[]{b.position().distanceTo((Vec3)actors[2]),e.position().distanceTo((Vec3)actors[4])};});
  check(movements[0]>1&&movements[1]>1,"Tsunami did not move entities "+Arrays.toString(movements));
  System.out.println("OCEAN BREAKER PASS native peak server="+peak+" client="+clientPeak+" boat/item movement="+Arrays.toString(movements));
  System.out.println("ALPHA PASS Tidal Grasp, Call the Waves and ocean tsunami, real seed, native water surface and entity motion");
  var closing=c.computeOnClient(mc->mc.getSingleplayerServer());c.runOnClient(mc->mc.disconnect(new net.minecraft.client.gui.screens.TitleScreen(),false));c.waitFor(mc->closing.isStopped()&&mc.getSingleplayerServer()==null,600);c.waitTicks(6);
 }
 static void tsunamiReplay(ClientGameTestContext c){
  var root=c.computeOnClient(mc->mc.gameDirectory.toPath());
  c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(30);mc.createWorldOpenFlows().openWorld("OceanAudit",()->{});});
  c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null,3600);
  replayServer(c,s->{var l=s.overworld();var p=l.players().getFirst();p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(l,184.5,l.getSeaLevel()+4,-4804.5,Set.of(),0f,28f,false);var st=new ItemStack(OlympianWeapons.POSEIDON_TRIDENT);p.setItemInHand(InteractionHand.MAIN_HAND,st);return true;});
  c.waitFor(mc->Math.abs(mc.player.getZ()+4804.5)<2&&mc.level.hasChunk(184>>4,-4793>>4),2400);c.waitTicks(25);
  var actors=replayServer(c,s->{var l=s.overworld();var p=l.players().getFirst();p.setXRot(28);p.setYRot(0);var src=OlympianOceanDominion.liftSource(l,p);check(src!=null&&src.waters()==OlympianOceanDominion.Waters.SEA,"Missing sea source");Vec3 pos=src.center().add(0,0,10);
    var boat=EntityTypes.OAK_BOAT.create(l,EntitySpawnReason.TRIGGERED);boat.setPos(pos);l.addFreshEntity(boat);var item=new net.minecraft.world.entity.item.ItemEntity(l,pos.x+8,pos.y+.2,pos.z,new ItemStack(Items.STICK));item.setPickUpDelay(300);l.addFreshEntity(item);
    p.setShiftKeyDown(true);var st=p.getMainHandItem();var effect=st.getItem().use(l,p,InteractionHand.MAIN_HAND);p.setShiftKeyDown(false);check(effect.consumesAction(),"Ocean Breaker rejected");
    return new Object[]{src.center(),boat.getUUID(),boat.position(),item.getUUID(),item.position()};});
  c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.player.setYRot(0);mc.player.setXRot(9);});
  double peak=0,clientPeak=0;Path front=filmStage(root,"poseidon_trident","tsunami-front"),side=filmStage(root,"poseidon_trident","tsunami-side");
  for(int i=0;i<32;i++){
    if(i==14)c.runOnClient(mc->{mc.options.setCameraType(CameraType.FIRST_PERSON);mc.player.setYRot(0);mc.player.setXRot(9);});
    filmFrame(c,i<14?front:side,i<14?i:i-14);
    if(i%2==0){Vec3 src=(Vec3)actors[0];double p0=replayServer(c,s->{var l=s.overworld();double v=0;for(int dx=-16;dx<=16;dx+=4)for(int dz=-3;dz<=40;dz+=2)v=Math.max(v,OlympianPoseidonReborn.seaHeightOffset(l,src.x+dx,src.z+dz,l.getGameTime()));return v;});peak=Math.max(peak,p0);
      double p1=c.computeOnClient(mc->{double v=0;for(int dx=-16;dx<=16;dx+=4)for(int dz=-3;dz<=40;dz+=2)v=Math.max(v,com.everterra.next.client.OlympianPoseidonRebornVisual.heightOffset(mc.level,src.x+dx,src.z+dz,mc.level.getGameTime()));return v;});clientPeak=Math.max(clientPeak,p1);}
  }
  check(peak>4&&clientPeak>4,"Native tsunami missing "+peak+"/"+clientPeak);
  var move=replayServer(c,s->{var l=s.overworld();var b=l.getEntity((UUID)actors[1]);var e=l.getEntity((UUID)actors[3]);check(b!=null&&e!=null,"Missing actors");return new double[]{b.position().distanceTo((Vec3)actors[2]),e.position().distanceTo((Vec3)actors[4])};});
  check(move[0]>1&&move[1]>1,"Native tsunami did not move actors "+Arrays.toString(move));
  System.out.println("OCEAN BREAKER HD PASS broad crest server="+peak+" client="+clientPeak+" boat/item="+Arrays.toString(move));
  c.waitTicks(25);
  var planetTarget=replayServer(c,s->{var l=s.overworld();var p=l.players().getFirst();p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(l,184.5,l.getSeaLevel()+18,-4804.5,Set.of(),0f,0f,false);
    var st=new ItemStack(OlympianWeapons.CHAOS_ORB);p.setItemInHand(InteractionHand.MAIN_HAND,st);
    var e=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);e.setNoAi(true);e.setNoGravity(true);e.setPlayerCreated(true);e.setPos(184.5,l.getSeaLevel()+18,-4796.5);l.addFreshEntity(e);return e.getUUID();});
  c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==1,300);c.waitTicks(8);c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.player.setYRot(0);mc.player.setXRot(0);});
  long bones=c.computeOnClient(mc->com.everterra.next.client.OlympianPalCastBridge.appliedBoneCount());
  c.getInput().holdKeyFor(options->java.util.Arrays.stream(options.keyMappings).filter(k->k.getName().equals("key.everterra_next.divine_secondary")).findFirst().orElseThrow(),1);
  filmIdle(c,filmStage(root,"chaos_orb","planetary-cataclysm-polished"),60);c.waitTicks(50);
  check(c.computeOnClient(mc->com.everterra.next.client.OlympianPalCastBridge.appliedBoneCount())>bones,"PAL planet pose missing");
  var hp=replayServer(c,s->{var e=s.overworld().getEntity(planetTarget);return e instanceof LivingEntity le?le.getHealth():0f;});
  check(hp<100,"Planetary Cataclysm had no damage");System.out.println("ALPHA PASS HD ocean breaker and textured planets with actual cast animation targetHP="+hp);
  var closing=c.computeOnClient(mc->mc.getSingleplayerServer());c.runOnClient(mc->mc.disconnect(new net.minecraft.client.gui.screens.TitleScreen(),false));c.waitFor(mc->closing.isStopped()&&mc.getSingleplayerServer()==null,600);c.waitTicks(6);
 }
 public void runTest(ClientGameTestContext c){
  if(Boolean.getBoolean("everterra.olympian.tsunamiAudit")){tsunamiReplay(c);return;}
  if(Boolean.getBoolean("everterra.olympian.oceanReplay")){oceanReplay(c);return;}
  var root=c.computeOnClient(mc->mc.gameDirectory.toPath());boolean visualsOnly=Boolean.getBoolean("everterra.alpha.headOnly");boolean film=Boolean.getBoolean("everterra.olympian.film");boolean oceanAudit=Boolean.getBoolean("everterra.olympian.oceanAudit");var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse(visualsOnly&&!oceanAudit?"minecraft:flat":"everterra_next:everterra"));
  c.runOnClient(mc->{mc.options.renderDistance().set((Boolean.getBoolean("everterra.olympian.sourceAudit")||Boolean.getBoolean("everterra.olympian.ascensionAudit")||Boolean.getBoolean("everterra.olympian.quakeAudit")||Boolean.getBoolean("everterra.olympian.noChargeAudit")||Boolean.getBoolean("everterra.olympian.mythicReworkAudit")||Boolean.getBoolean("everterra.olympian.cosmicAudit")||Boolean.getBoolean("everterra.olympian.astralAudit"))?4:7);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(40);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings->{settings.setName("Olympian weapons and forging");settings.setSeed(oceanAudit?"6272189672672134351":"42");settings.setGameMode(SelectedGameMode.CREATIVE);settings.setAllowCommands(true);settings.setWorldType(settings.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);c.waitTicks(30);
   if(Boolean.getBoolean("everterra.olympian.astralAudit")){
    server.runCommand("gamemode creative @p");server.runCommand("time set 6000");server.runCommand("weather clear");server.runCommand("difficulty normal");server.runCommand("tp @p 0.5 280 -16.5 0 0");waitLocation(c,0,-16,22);
    server.runCommand("fill -34 279 -38 34 279 38 minecraft:polished_deepslate");c.waitTicks(12);
    for(int r=0;r<2;r++){
      final boolean air=r==1;double levelY=air?291:280;
      server.runCommand("tp @p 0.5 "+levelY+" -16.5 0 0");c.waitTicks(4);
      var state=server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();
        for(var old:l.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(60),e->e.getType()==EntityTypes.IRON_GOLEM))old.discard();
        var st=new ItemStack(OlympianWeapons.CHAOS_ORB);p.setItemInHand(InteractionHand.MAIN_HAND,st);p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(st));p.getAbilities().flying=air;p.onUpdateAbilities();p.teleportTo(l,.5,levelY,-16.5,Set.of(),0,0,false);p.setYRot(0);p.setXRot(0);p.setDeltaMovement(Vec3.ZERO);
        var ids=new ArrayList<UUID>();for(double[] offset:new double[][]{{0,0},{3.4,0},{-3.4,0},{0,3.6},{0,-3.6}}){
          var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);g.setNoAi(true);g.setPlayerCreated(true);g.setPos(.5+offset[0],levelY,.5+offset[1]);if(air)g.setNoGravity(true);l.addFreshEntity(g);ids.add(g.getUUID());}
        return ids;});
      c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==1&&Math.abs(mc.player.getY()-levelY)<2,200);c.waitTicks(4);
      c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.options.fov().set(82);if(mc.gui.hud.isHidden())mc.gui.hud.toggle();mc.player.setYRot(0);mc.player.setXRot(0);});
      long beforeLaunch=server.computeOnServer(sv->OlympianAstralRupture.launched()),beforeImpact=server.computeOnServer(sv->OlympianAstralRupture.impacts());
      long beforeLateral=server.computeOnServer(sv->OlympianAstralRupture.lateral()),beforeTop=server.computeOnServer(sv->OlympianAstralRupture.overhead()),beforeBottom=server.computeOnServer(sv->OlympianAstralRupture.below());
      long beforeRift=c.computeOnClient(mc->com.everterra.next.client.OlympianSpatialRiftVisual.textureFrames());
      long beforeStar=c.computeOnClient(mc->com.everterra.next.client.OlympianAstralRuptureVisual.starFrames()),beforeTex=c.computeOnClient(mc->com.everterra.next.client.OlympianAstralRuptureVisual.textureFrames()),beforeHit=c.computeOnClient(mc->com.everterra.next.client.OlympianAstralRuptureVisual.impactFrames());
      Path stage=filmStage(root,"chaos_orb",air?"02-astral-airborne":"01-astral-ground");shot(c,stage.resolve("frame-000.png"));
      c.getInput().holdKeyFor(options->Arrays.stream(options.keyMappings).filter(km->km.getName().equals("key.everterra_next.divine_primary")).findFirst().orElseThrow(),1);c.waitTicks(2);
      server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();check(p.getCooldowns().isOnCooldown(p.getMainHandItem()),"Astral Rupture cast rejected");check(!p.getMainHandItem().has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"Unexpected charge");return true;});
      for(int f=1;f<45;f++){
        if(f==3){
          var at=new Vec3(11.5,air?294:285,-18.5);
          server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(l,at.x,at.y,at.z,Set.of(),32f,air?0f:-2f,false);p.setDeltaMovement(Vec3.ZERO);return true;});
          c.waitFor(mc->mc.player.position().distanceTo(at)<2.5,200);
          c.runOnClient(mc->{mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set(82);mc.player.setYRot(32);mc.player.setXRot(air?0f:-2f);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});
        }
        filmFrame(c,stage,f);
      }
      c.waitTicks(45);
      long launched=server.computeOnServer(sv->OlympianAstralRupture.launched())-beforeLaunch,impacts=server.computeOnServer(sv->OlympianAstralRupture.impacts())-beforeImpact;
      long lateral=server.computeOnServer(sv->OlympianAstralRupture.lateral())-beforeLateral,top=server.computeOnServer(sv->OlympianAstralRupture.overhead())-beforeTop,bottom=server.computeOnServer(sv->OlympianAstralRupture.below())-beforeBottom;
      long rift=c.computeOnClient(mc->com.everterra.next.client.OlympianSpatialRiftVisual.textureFrames())-beforeRift,stars=c.computeOnClient(mc->com.everterra.next.client.OlympianAstralRuptureVisual.starFrames())-beforeStar,tex=c.computeOnClient(mc->com.everterra.next.client.OlympianAstralRuptureVisual.textureFrames())-beforeTex,hit=c.computeOnClient(mc->com.everterra.next.client.OlympianAstralRuptureVisual.impactFrames())-beforeHit;
      var hp=server.computeOnServer(sv->{var out=new ArrayList<Float>();for(UUID id:state){var e=sv.overworld().getEntity(id);out.add(e instanceof LivingEntity le?le.getHealth():0f);}return out;});
      check(launched==(air?6:5)&&impacts==launched,"Expected actual star count, got "+launched+"/"+impacts);check(lateral==4&&top==1&&bottom==(air?1:0),"Wrong portal directions "+lateral+"/"+top+"/"+bottom);
      check(rift>0&&stars>0&&tex>0&&hit>0,"Missing rendered rift/star/impact "+rift+"/"+stars+"/"+tex+"/"+hit);check(hp.stream().filter(v->v<100).count()>=3,"Starfield did not affect group: "+hp);
      System.out.println("ASTRAL PASS "+(air?"AIRBORNE":"GROUND")+" launched="+launched+" impacts="+impacts+" directions="+lateral+"/"+top+"/"+bottom+" HP="+hp+" geometry="+rift+"/"+stars+"/"+tex+"/"+hit);
    }
    System.out.println("ALPHA PASS Astral Rupture all-direction spatial cross and optional underside portal; actual gameplay footage");return;
   }
   if(Boolean.getBoolean("everterra.olympian.cosmicAudit")){
    server.runCommand("gamemode creative @p");server.runCommand("time set 6000");server.runCommand("weather clear");server.runCommand("difficulty normal");server.runCommand("tp @p 0.5 280 -12.5 0 0");waitLocation(c,0,-12,25);
    server.runCommand("fill -38 279 -43 38 279 43 minecraft:polished_deepslate");c.waitTicks(12);
    String[] names={"01-reality-fracture","02-stellar-event-horizon","03-cosmic-unmaking","04-world-seam"};
    String[] binds={"divine_primary","temporal_paradox","divine_secondary","divine_ultimate"};
    int[] mode={4,1,2,3},frames={34,64,97,32};
    for(int i=Boolean.getBoolean("everterra.olympian.cosmicCloseAudit")?1:0;i<(Boolean.getBoolean("everterra.olympian.cosmicCloseAudit")?3:4);i++){
      final int j=i;server.runCommand(j==1?"tp @p 0.5 286 -13.5 0 0":j==2?"tp @p 0.5 280 -16.5 0 0":"tp @p 0.5 280 -12.5 0 0");c.waitTicks(5);
      var state=server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();
        for(var e:l.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(70),q->q.getType()==EntityTypes.IRON_GOLEM))e.discard();
        var st=new ItemStack(OlympianWeapons.CHAOS_ORB);p.setItemInHand(InteractionHand.MAIN_HAND,st);p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(st));p.getAbilities().flying=j==1;p.onUpdateAbilities();p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();p.setYRot(0);p.setXRot(0);
        if(j==1)p.teleportTo(l,.5,286,-13.5,Set.of(),0,0,false);
        var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);g.setNoAi(true);g.setPlayerCreated(true);g.setPos(.5,j==1?286:280,j==3?6.5:.5);if(j==1)g.setNoGravity(true);l.addFreshEntity(g);
        var witnesses=new ArrayList<UUID>();witnesses.add(g.getUUID());UUID itemId=null;Vec3 itemAt=null;
        if(j==2){
          for(double[] offset:new double[][]{{-6,0},{6,0},{0,6}}){
            var other=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);other.setNoAi(true);other.setPlayerCreated(true);other.setPos(.5+offset[0],280,.5+offset[1]);l.addFreshEntity(other);witnesses.add(other.getUUID());
          }
          itemAt=new Vec3(3.5,280.35,1.5);
          var item=new net.minecraft.world.entity.item.ItemEntity(l,itemAt.x,itemAt.y,itemAt.z,new ItemStack(Items.STICK));item.setNoGravity(true);item.setPickUpDelay(400);l.addFreshEntity(item);itemId=item.getUUID();
        }
        return new Object[]{g.getUUID(),p.position(),witnesses,itemId,itemAt};});
      c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==1,200);c.waitTicks(4);
      c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.options.fov().set(75);if(mc.gui.hud.isHidden())mc.gui.hud.toggle();mc.player.setYRot(0);mc.player.setXRot(0);});
      long beforeRift=c.computeOnClient(mc->com.everterra.next.client.OlympianSpatialRiftVisual.meshFrames());
      long beforeTex=c.computeOnClient(mc->com.everterra.next.client.OlympianSpatialRiftVisual.textureFrames());
      long beforeJet=c.computeOnClient(mc->com.everterra.next.client.OlympianChaosRebornVisual.jetFrames());
      long beforeCosmos=c.computeOnClient(mc->com.everterra.next.client.OlympianCosmosLayerVisual.geometryFrames());
      long beforeCosmosTex=c.computeOnClient(mc->com.everterra.next.client.OlympianCosmosLayerVisual.textureFrames());
      long beforeShock=c.computeOnClient(mc->com.everterra.next.client.OlympianShockfrontVisual.textureFrames());
      Path stage=filmStage(root,"chaos_orb",names[j]);shot(c,stage.resolve("frame-000.png"));
      c.getInput().holdKeyFor(options->Arrays.stream(options.keyMappings).filter(km->km.getName().equals("key.everterra_next."+binds[j])).findFirst().orElseThrow(),1);
      c.waitTicks(3);
      var warp=server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();check(!p.getMainHandItem().has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"Unexpected charge");
        if(j==0)check(p.getCooldowns().isOnCooldown(p.getMainHandItem()),"V rejected");
        else check(!OlympianExtraTechniques.cast(p,mode[j]),"Extra did not set cooldown "+names[j]);
        p.sendOverlayMessage(net.minecraft.network.chat.Component.literal(""));
        if(j==3)check(p.position().distanceTo((Vec3)state[1])>3,"World Seam warp failed");
        return p.position();});
      double maxItemMotion=0;
      for(int f=1;f<frames[j];f++){
        if(j==0&&f==4)c.runOnClient(mc->{mc.options.setCameraType(CameraType.FIRST_PERSON);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});
        if(j>0&&f==5){
          // Cinematic observer reposition after cast. Server-side damage and initial warp already validated.
          final Vec3 at=j==1?new Vec3(-12.5,289,-6.5):j==2?new Vec3(10.5,291.5,-22.5):warp.add(6.5,2.8,-6.5);
          final float yaw=j==1?-63f:j==2?24f:45f,pitch=j==1?7f:j==2?11f:16f;
          server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(l,at.x,at.y,at.z,Set.of(),yaw,pitch,false);p.setDeltaMovement(Vec3.ZERO);return true;});
          c.waitFor(mc->mc.player.position().distanceTo(at)<2.5,200);
          c.runOnClient(mc->{mc.player.setYRot(yaw);mc.player.setXRot(pitch);mc.options.fov().set(j==2?70:70);mc.options.setCameraType(CameraType.FIRST_PERSON);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});
        }
        c.waitTicks(1);filmFrame(c,stage,f);
        if(j==2&&f%4==0){double moved=server.computeOnServer(sv->{var item=sv.overworld().getEntity((UUID)state[3]);return item==null?0:item.position().distanceTo((Vec3)state[4]);});maxItemMotion=Math.max(maxItemMotion,moved);}
      }
      c.waitTicks(45);
      long rift=c.computeOnClient(mc->com.everterra.next.client.OlympianSpatialRiftVisual.meshFrames())-beforeRift;
      long texture=c.computeOnClient(mc->com.everterra.next.client.OlympianSpatialRiftVisual.textureFrames())-beforeTex;
      long jets=c.computeOnClient(mc->com.everterra.next.client.OlympianChaosRebornVisual.jetFrames())-beforeJet;
      long cosmos=c.computeOnClient(mc->com.everterra.next.client.OlympianCosmosLayerVisual.geometryFrames())-beforeCosmos;
      long cosmicTex=c.computeOnClient(mc->com.everterra.next.client.OlympianCosmosLayerVisual.textureFrames())-beforeCosmosTex;
      long shock=c.computeOnClient(mc->com.everterra.next.client.OlympianShockfrontVisual.textureFrames())-beforeShock;
      var hp=server.computeOnServer(sv->{var e=sv.overworld().getEntity((UUID)state[0]);return e instanceof LivingEntity le?le.getHealth():0f;});
      if(j==0||j==3)check(rift>0&&texture>0,"Rift mesh/material not rendered "+names[j]);
      if(j==1)check(jets>0,"Polar jets not rendered");
      if(j==2){
        check(cosmos>0&&cosmicTex>0,"Cosmic Unmaking geometry/material not rendered");
        var hpArray=server.computeOnServer(sv->{var result=new ArrayList<Float>();for(var id:(List<UUID>)state[2]){var e=sv.overworld().getEntity(id);result.add(e instanceof LivingEntity le?le.getHealth():0f);}return result;});
        check(hpArray.stream().allMatch(v->v<100),"Cosmic Unmaking did not affect all four separated targets: "+hpArray);
        check(maxItemMotion>.5,"Cosmic area force failed to move item: "+maxItemMotion);
        System.out.println("COSMIC AOE PASS four targets HP="+hpArray+" item displacement="+maxItemMotion);
      }
      if(j!=3)check(hp<100&&shock>0,"No actual impact "+names[j]+" HP="+hp+" shock="+shock);
      System.out.println("COSMIC PASS "+names[j]+" HP="+hp+" rift="+rift+"/"+texture+" jets="+jets+" universe="+cosmos+"/"+cosmicTex+" shock="+shock);
    }
    System.out.println(Boolean.getBoolean("everterra.olympian.cosmicCloseAudit")?"ALPHA PASS final close-view stellar black hole and Cosmic Unmaking AoE; actual gameplay footage":"ALPHA PASS Chaos spatial rifts, bipolar stellar black hole, Cosmic Unmaking AoE and World Seam; actual gameplay footage");return;
   }
   if(Boolean.getBoolean("everterra.olympian.mythicReworkAudit")){
    server.runCommand("gamemode creative @p");server.runCommand("time set 6000");server.runCommand("weather clear");server.runCommand("difficulty normal");server.runCommand("tp @p 0.5 280 -16.5 0 0");waitLocation(c,0,-16,25);
    server.runCommand("fill -32 279 -38 32 279 38 minecraft:polished_deepslate");
    server.runCommand("fill -32 279 -38 -32 279 38 minecraft:chiseled_deepslate");
    server.runCommand("fill 32 279 -38 32 279 38 minecraft:chiseled_deepslate");
    c.waitTicks(12);
    int[] kinds={0,0,0,1,1,1};
    int[] modes={4,2,3,5,1,2};
    String[] names={"01-moment-of-decay","02-epoch-acceleration","03-end-of-ages","01-primordial-disorder","02-event-horizon-collapse","03-planetary-cataclysm"};
    String[] binds={"divine_primary","divine_secondary","divine_ultimate","divine_alternate","temporal_paradox","divine_secondary"};
    int[] frames={31,64,62,72,66,61};
    for(int i=0;i<kinds.length;i++){
      final int j=i,kind=kinds[i],mode=modes[i];server.runCommand(j==0?"tp @p 0.5 280 -8.5 0 0":"tp @p 0.5 280 -16.5 0 0");c.waitTicks(9);
      var state=server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();
        for(var old:l.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(55),e->e.getType()==EntityTypes.IRON_GOLEM))old.discard();
        var st=new ItemStack(OlympianWeapons.ALL[kind]);p.setItemInHand(InteractionHand.MAIN_HAND,st);p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(st));p.setYRot(0);p.setXRot(0);p.resetFallDistance();p.getAbilities().flying=false;p.onUpdateAbilities();p.setDeltaMovement(Vec3.ZERO);
        var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);g.setNoAi(true);g.setPlayerCreated(true);g.setPos(.5,280,j==1?-13.5:.5);l.addFreshEntity(g);
        // A second target visibly demonstrates the local cell swap without crowding the footage.
        if(j==3){var b=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);b.setNoAi(true);b.setPlayerCreated(true);b.setPos(3.5,280,1.5);l.addFreshEntity(b);}
        return new Object[]{g.getUUID(),g.position(),p.position()};});
      c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==kind,200);c.waitTicks(5);
      c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.options.fov().set(75);if(mc.gui.hud.isHidden())mc.gui.hud.toggle();mc.player.setYRot(0);mc.player.setXRot(0);});
      long beforeG=c.computeOnClient(mc->com.everterra.next.client.OlympianShockfrontVisual.geometryFrames());
      long beforeT=c.computeOnClient(mc->com.everterra.next.client.OlympianShockfrontVisual.textureFrames());
      long beforeSpace=c.computeOnClient(mc->com.everterra.next.client.OlympianRealityCollapseVisual.textureFrames());
      long beforeBones=c.computeOnClient(mc->com.everterra.next.client.OlympianPalCastBridge.appliedBoneCount());
      Path stage=filmStage(root,OlympianWeapons.IDS[kind],names[j]);
      shot(c,stage.resolve("frame-000.png"));
      c.getInput().holdKeyFor(options->Arrays.stream(options.keyMappings).filter(km->km.getName().equals("key.everterra_next."+binds[j])).findFirst().orElseThrow(),1);
      c.waitTicks(3);
      server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();check(!p.getMainHandItem().has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"Unexpected charge");if(mode==4||mode==5)check(p.getCooldowns().isOnCooldown(p.getMainHandItem()),"Primary/alternate rejected "+names[j]);else check(!OlympianExtraTechniques.cast(p,mode),"Extra did not set cooldown "+names[j]);p.sendOverlayMessage(net.minecraft.network.chat.Component.literal(""));if(j==1)check(p.hasEffect(net.minecraft.world.effect.MobEffects.SPEED)&&p.hasEffect(net.minecraft.world.effect.MobEffects.HASTE)&&p.hasEffect(net.minecraft.world.effect.MobEffects.RESISTANCE),"Epoch buffs missing");return true;});
      double displacement=0;
      try{
        for(int f=1;f<frames[j];f++){
          if(j==0&&f==4)c.runOnClient(mc->{mc.options.setCameraType(CameraType.FIRST_PERSON);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});
          if(j>=2&&f==6){
            // Camera cut to a safe high oblique view AFTER the server has started the spell.
            server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(l,12.5,290.5,-15.5,Set.of(),37f,27f,false);p.setDeltaMovement(Vec3.ZERO);return true;});
            c.waitFor(mc->mc.player.getY()>288,200);
            c.runOnClient(mc->{mc.player.setYRot(37);mc.player.setXRot(27);mc.options.fov().set(72);mc.options.setCameraType(CameraType.FIRST_PERSON);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});
          }
          if(j==1&&f==5)c.getInput().holdKey(options->options.keyUp);
          if(j==1&&f==16)c.getInput().releaseKey(options->options.keyUp);
          if(j==1&&f==18)c.getInput().holdKey(options->options.keyLeft);
          if(j==1&&f==27)c.getInput().releaseKey(options->options.keyLeft);
          c.waitTicks(1);filmFrame(c,stage,f);
          if(j==3&&f%4==0){double moved=server.computeOnServer(sv->{var e=sv.overworld().getEntity((UUID)state[0]);return e==null?0:e.position().distanceTo((Vec3)state[1]);});displacement=Math.max(displacement,moved);}
        }
      }finally{if(j==1){c.getInput().releaseKey(options->options.keyUp);c.getInput().releaseKey(options->options.keyLeft);}}
      c.waitTicks(45);
      long geom=c.computeOnClient(mc->com.everterra.next.client.OlympianShockfrontVisual.geometryFrames())-beforeG,tex=c.computeOnClient(mc->com.everterra.next.client.OlympianShockfrontVisual.textureFrames())-beforeT,bones=c.computeOnClient(mc->com.everterra.next.client.OlympianPalCastBridge.appliedBoneCount())-beforeBones;
      var hp=server.computeOnServer(sv->{var e=sv.overworld().getEntity((UUID)state[0]);return e instanceof LivingEntity le?le.getHealth():0f;});
      if(j!=1)check(hp<100,"No target damage from "+names[j]+" HP="+hp);
      if(j==3){check(displacement>1.8,"Chaos spatial relocation was not observed: "+displacement);check(c.computeOnClient(mc->com.everterra.next.client.OlympianRealityCollapseVisual.textureFrames())>beforeSpace,"Torn space texture not submitted");}
      if(j>=2)check(geom>0&&tex>0,"Shockfront geometry/texture missing "+names[j]+": "+geom+"/"+tex);
      check(bones>0,"PAL animation missing "+names[j]);
      System.out.println("MYTHIC REWORK PASS "+names[j]+" targetHP="+hp+" moved="+displacement+" shockfront="+geom+"/"+tex+" PAL="+bones);
    }
    System.out.println("ALPHA PASS Mythic time/reality skills, detailed 3D blast front and real gameplay recording");return;
   }
   if(Boolean.getBoolean("everterra.olympian.noChargeAudit")){
    server.runCommand("gamemode creative @p");server.runCommand("time set 6000");server.runCommand("weather clear");server.runCommand("tp @p 0.5 280 -8.5 0 0");waitLocation(c,0,-9,24);
    server.runCommand("fill -24 279 -30 24 279 24 minecraft:stone");
    server.runCommand("tp @p 0.5 280 -8.5 0 0");c.waitTicks(10);
    server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);return true;});server.runCommand("gamemode survival @p");c.waitTicks(6);
    String[] keys={"divine_primary","divine_alternate","temporal_paradox","divine_secondary","divine_ultimate"};
    for(String bind:keys)check(c.computeOnClient(mc->Arrays.stream(mc.options.keyMappings).anyMatch(k->k.getName().equals("key.everterra_next."+bind))),"Missing skill key "+bind);
    for(int k=0;k<5;k++)for(int m=0;m<2;m++){
      final int kind=k,mode=m;
      server.runCommand("tp @p 0.5 280 -8.5 0 0");
      var target=server.computeOnServer(sv->{var l=sv.overworld();var p=l.players().getFirst();var st=new ItemStack(OlympianWeapons.ALL[kind]);p.setItemInHand(InteractionHand.MAIN_HAND,st);p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(st));p.setHealth(p.getMaxHealth());p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);p.setYRot(0);p.setXRot(0);
        check(!st.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"Fresh relic has custom charge data");
        var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);g.setNoAi(true);g.setPlayerCreated(true);g.setPos(.5,280,-1.5);l.addFreshEntity(g);return g.getUUID();});
      c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==kind,200);c.waitTicks(4);
      c.getInput().holdKeyFor(options->Arrays.stream(options.keyMappings).filter(km->km.getName().equals("key.everterra_next."+keys[mode])).findFirst().orElseThrow(),1);
      c.waitTicks(6);
      server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();var st=p.getMainHandItem();check(st.getOrDefault(net.minecraft.core.component.DataComponents.DAMAGE,0)==1,"Skill key failed for "+kind+"/"+mode+" damage="+st.getOrDefault(net.minecraft.core.component.DataComponents.DAMAGE,0));check(p.getCooldowns().isOnCooldown(st),"Missing cooldown");check(!st.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"Skill created charge data");check(!OlympianExtraTechniques.cast(p,mode==0?4:5),"Repeat bypassed cooldown");return true;});
      System.out.println("NO-CHARGE HOTKEY PASS "+OlympianWeapons.IDS[kind]+" slot="+(mode+1));
      c.waitTicks(80);
      server.computeOnServer(sv->{var e=sv.overworld().getEntity(target);if(e!=null)e.discard();return true;});
    }
    // Extra techniques use separate cooldowns and a freshly obtained, zero-charge relic.
    for(int k=0;k<=1;k++)for(int m=1;m<=3;m++){
      final int kind=k,mode=m;if(kind==0&&mode==1)continue;
      server.runCommand("tp @p 0.5 280 -8.5 0 0");c.waitTicks(4);
      server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(OlympianWeapons.ALL[kind]));p.setYRot(0);p.setXRot(0);return true;});
      c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==kind,200);c.waitTicks(4);
      c.getInput().holdKeyFor(options->Arrays.stream(options.keyMappings).filter(km->km.getName().equals("key.everterra_next."+keys[mode+1])).findFirst().orElseThrow(),1);c.waitTicks(7);
      server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();var st=p.getMainHandItem();check(st.getOrDefault(net.minecraft.core.component.DataComponents.DAMAGE,0)==1,"Extra skill failed "+kind+"/"+mode);check(!st.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"Extra created charge");check(!OlympianExtraTechniques.cast(p,mode),"Extra cooldown bypass");return true;});
      System.out.println("NO-CHARGE EXTRA PASS "+OlympianWeapons.IDS[kind]+" slot="+(mode+2));c.waitTicks(88);
    }
    server.runCommand("tp @p 0.5 280 -8.5 0 0");
    server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(OlympianWeapons.POSEIDON_TRIDENT));return true;});
    c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==3,200);c.waitTicks(5);
    c.getInput().holdKeyFor(options->Arrays.stream(options.keyMappings).filter(km->km.getName().equals("key.everterra_next.temporal_paradox")).findFirst().orElseThrow(),1);c.waitTicks(6);
    server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();check(OlympianWaterLift.snapshot(p)!=null,"Zero-charge water lift failed");check(!p.getMainHandItem().has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"Water lift created charge");return true;});
    System.out.println("NO-CHARGE WATER LIFT PASS");
    c.getInput().holdKeyFor(options->Arrays.stream(options.keyMappings).filter(km->km.getName().equals("key.everterra_next.divine_secondary")).findFirst().orElseThrow(),1);c.waitTicks(6);
    server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();check(p.getMainHandItem().getOrDefault(net.minecraft.core.component.DataComponents.DAMAGE,0)==1,"Zero-charge pulse failed");return true;});
    System.out.println("NO-CHARGE WAVE/PULSE PASS");
    server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(OlympianWeapons.CRONUS_SCYTHE));p.setHealth(p.getMaxHealth());return true;});
    c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==0,200);c.waitTicks(85);
    c.getInput().holdKeyFor(options->Arrays.stream(options.keyMappings).filter(km->km.getName().equals("key.everterra_next.temporal_paradox")).findFirst().orElseThrow(),1);c.waitTicks(22);
    server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();check(OlympianChronoParadox.cooldownRemaining(p)>400,"Zero-charge rewind failed");return true;});
    System.out.println("NO-CHARGE TEMPORAL REWIND PASS");
    server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(OlympianWeapons.HADES_BIDENT));return true;});
    c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==4,200);c.waitTicks(8);
    c.getInput().holdKeyFor(options->Arrays.stream(options.keyMappings).filter(km->km.getName().equals("key.everterra_next.temporal_paradox")).findFirst().orElseThrow(),1);c.waitTicks(20);
    server.computeOnServer(sv->{var p=sv.overworld().players().getFirst();check(OlympianUnderworldGate.pendingDestination(p).isPresent(),"Zero-charge gate opening failed");check(!p.getMainHandItem().has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"Gate created charge");return true;});
    System.out.println("NO-CHARGE UNDERWORLD GATE PASS");
    System.out.println("ALPHA PASS all five keybindings and cooldown-only skills on fresh relics");return;
   }
   if(Boolean.getBoolean("everterra.olympian.quakeAudit")){
    server.runCommand("gamemode creative @p");server.runCommand("time set 6000");server.runCommand("weather clear");server.runCommand("difficulty normal");server.runCommand("tp @p 0.5 280 0.5 0 0");waitLocation(c,0,0,24);
    server.runCommand("fill -24 279 -24 24 279 24 minecraft:stone");
    c.waitTicks(15);c.runOnClient(mc->mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
    for(int j=0;j<2;j++){
      final boolean alt=j==1;server.runCommand("tp @p 0.5 280 0.5 0 0");c.waitTicks(8);
      var target=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var st=new ItemStack(OlympianWeapons.POSEIDON_TRIDENT);p.setItemInHand(InteractionHand.MAIN_HAND,st);p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(st));
       var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);g.setNoAi(true);g.setPlayerCreated(true);g.setPos(0.5,280,5.5);l.addFreshEntity(g);var obj=new net.minecraft.world.entity.item.ItemEntity(l,2.5,280.3,4.5,new ItemStack(Items.STICK));obj.setNoGravity(true);obj.setPickUpDelay(200);l.addFreshEntity(obj);return new Object[]{g.getUUID(),g.position(),obj.getUUID(),obj.position()};});
      c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==3,200);c.waitTicks(5);
      long shake=c.computeOnClient(mc->com.everterra.next.client.OlympianEarthquakeVisual.shakeFrames());
      server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();check(OlympianOceanDominion.liftSource(l,p)==null,"Expected dry ground");p.setShiftKeyDown(alt);var st=p.getMainHandItem();var outcome=st.getItem().use(l,p,InteractionHand.MAIN_HAND);p.setShiftKeyDown(false);check(outcome.consumesAction(),"Quake failed");if(alt)check(OlympianAbilities.charge(st)==0,"Wrong charge cost");return true;});
      int maximum=0;Path stage=filmStage(root,"poseidon_trident",alt?"earthshaker-wrath-hd":"earthshaker-hd");
      for(int f=0;f<32;f++){filmFrame(c,stage,f);maximum=Math.max(maximum,c.computeOnClient(mc->com.everterra.next.client.OlympianEarthquakeVisual.renderedSlabs()));}
      var moved=server.computeOnServer(s->{var l=s.overworld();var g=l.getEntity((UUID)target[0]);check(g!=null,"Target missing");var obj=l.getEntity((UUID)target[2]);check(obj!=null,"Quake item missing");double dist=obj.position().distanceTo((Vec3)target[3]);float hp=((LivingEntity)g).getHealth();g.discard();obj.discard();return new double[]{hp,dist};});
      long frames=c.computeOnClient(mc->com.everterra.next.client.OlympianEarthquakeVisual.shakeFrames())-shake;
      check(maximum>=12&&frames>0&&moved[0]<100&&moved[1]>1,"Earthquake physical/visual proof failed slabs="+maximum+" shake="+frames+" target="+Arrays.toString(moved));
      System.out.println("EARTHSHAKER HD PASS "+(alt?"WRATH":"NORMAL")+" slabs="+maximum+" cameraShakeFrames="+frames+" targetHP/displacement="+Arrays.toString(moved));c.waitTicks(60);
    }
    // Confirm the HD planet-material pass and PAL casting animation on the final JAR.
    server.runCommand("tp @p 0.5 280 -8.5 0 0");c.waitTicks(8);
    var target=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var st=new ItemStack(OlympianWeapons.CHAOS_ORB);p.setItemInHand(InteractionHand.MAIN_HAND,st);p.setYRot(0);p.setXRot(0);var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);g.setNoAi(true);g.setPlayerCreated(true);g.setPos(.5,280,-1.5);l.addFreshEntity(g);return g.getUUID();});
    c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==1,200);c.waitTicks(5);long bones=c.computeOnClient(mc->com.everterra.next.client.OlympianPalCastBridge.appliedBoneCount());
    c.getInput().holdKeyFor(options->java.util.Arrays.stream(options.keyMappings).filter(k->k.getName().equals("key.everterra_next.divine_secondary")).findFirst().orElseThrow(),1);
    filmIdle(c,filmStage(root,"chaos_orb","planetary-cataclysm-polished"),60);c.waitTicks(70);
    check(c.computeOnClient(mc->com.everterra.next.client.OlympianPalCastBridge.appliedBoneCount())>bones,"PAL casts absent");
    var hp=server.computeOnServer(s->{var e=s.overworld().getEntity(target);return e instanceof LivingEntity le?le.getHealth():0f;});check(hp<60,"Planetary damage missing "+hp);
    System.out.println("ALPHA PASS HD quakes, camera shake, planetary material and PAL casting targetHP="+hp);return;
   }   if(Boolean.getBoolean("everterra.olympian.ascensionAudit")){
    server.runCommand("gamemode creative @p");server.runCommand("time set 6000");server.runCommand("weather clear");server.runCommand("difficulty normal");server.runCommand("tp @p 0.5 280 -8.5 0 0");waitLocation(c,0,-9,25);
    server.runCommand("fill -26 279 -30 26 279 30 minecraft:polished_deepslate");
    server.runCommand("fill -26 280 29 26 290 29 minecraft:deepslate_tiles");
    c.waitTicks(15);
    int[] kinds={0,0,0,1,1,1};int[] modes={0,2,3,1,2,3};int[] costs={0,3,7,3,4,5};String[] names={"hourglass-rend","epoch-acceleration","end-of-ages","event-horizon","stellar-cataclysm","world-seam"};
    String[] keys={"","key.everterra_next.divine_secondary","key.everterra_next.divine_ultimate","key.everterra_next.temporal_paradox","key.everterra_next.divine_secondary","key.everterra_next.divine_ultimate"};
    for(int i=0;i<kinds.length;i++){
      final int j=i,kind=kinds[i],mode=modes[i];server.runCommand("tp @p 0.5 280 -8.5 0 0");c.waitTicks(9);
      var state=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();for(var old:l.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(45),e->e.getType()==EntityTypes.IRON_GOLEM))old.discard();
        var st=new ItemStack(OlympianWeapons.ALL[kind]);p.setItemInHand(InteractionHand.MAIN_HAND,st);p.setYRot(0);p.setXRot(0);
        var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);g.setNoAi(true);g.setPlayerCreated(true);g.setPos(.5,280, mode==3&&kind==1?3.5:-1.5);l.addFreshEntity(g);return new Object[]{g.getUUID(),p.position()};});
      c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==kind,200);c.waitTicks(6);c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.player.setYRot(0);mc.player.setXRot(0);});
      long bones=c.computeOnClient(mc->com.everterra.next.client.OlympianPalCastBridge.appliedBoneCount());
      if(mode==0)server.computeOnServer(s->{var p=s.overworld().players().getFirst();var old=p.getMainHandItem();p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(old));check(old.getItem().use(s.overworld(),p,InteractionHand.MAIN_HAND).consumesAction(),"Hourglass cast failed");return true;});
      else c.getInput().holdKeyFor(options->java.util.Arrays.stream(options.keyMappings).filter(k->k.getName().equals(keys[j])).findFirst().orElseThrow(),1);
      c.waitTicks(kind==0&&mode==2?12:5);
      var v=server.computeOnServer(s->{var p=s.overworld().players().getFirst();int charge=OlympianAbilities.charge(p.getMainHandItem());check(charge==0,"Wrong cost "+names[j]+" "+charge);if(mode>0){check(!OlympianExtraTechniques.cast(p,mode),"Cooldown accepted a repeat "+names[j]);}if(mode==2&&kind==0)check(p.hasEffect(net.minecraft.world.effect.MobEffects.SPEED),"Epoch did not grant acceleration");if(mode==3&&kind==1)check(p.position().distanceTo((Vec3)state[1])>3,"World Seam did not warp");return charge;});
      filmIdle(c,filmStage(root,OlympianWeapons.IDS[kind],names[j]),mode==3&&kind==1?30:60);
      check(c.computeOnClient(mc->com.everterra.next.client.OlympianPalCastBridge.isEnabled()),"PAL bridge not loaded");long applied=c.computeOnClient(mc->com.everterra.next.client.OlympianPalCastBridge.appliedBoneCount());check(applied>bones,"PAL did not apply cast bones "+names[j]);System.out.println("PAL CAST PASS "+names[j]+" boneUpdates="+(applied-bones));
      c.waitTicks(100);
      var hp=server.computeOnServer(s->{var e=s.overworld().getEntity((UUID)state[0]);return e instanceof LivingEntity le?le.getHealth():0f;});
      if(!(kind==0&&mode==2)&&!(kind==1&&mode==3))check(hp<100,"No target damage from "+names[j]);
      System.out.println("ASCENSION SKILL PASS "+names[j]+" targetHP="+hp+" charge="+v);
    }
    server.runCommand("fill 34 279 -12 58 279 12 minecraft:stone");
    server.runCommand("fill 34 280 -12 58 283 12 minecraft:stone");
    server.runCommand("fill 35 280 -11 57 282 11 minecraft:water");
    server.runCommand("fill 35 283 -11 57 283 11 minecraft:air");
    server.runCommand("tp @p 46.5 282.5 -5.5 0 0");c.waitTicks(20);
    for(int a=0;a<2;a++){
      final boolean alt=a==1;
      var item=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.getAbilities().flying=true;p.onUpdateAbilities();p.setYRot(0);p.setXRot(0);var st=new ItemStack(OlympianWeapons.POSEIDON_TRIDENT);p.setItemInHand(InteractionHand.MAIN_HAND,st);var source=OlympianOceanDominion.liftSource(l,p);check(source!=null&&source.waters()==OlympianOceanDominion.Waters.LAKE,"No lake source");
        var pos=source.center().add(0,.15,1);var e=new net.minecraft.world.entity.item.ItemEntity(l,pos.x,pos.y,pos.z,new ItemStack(Items.STICK));e.setNoGravity(true);e.setPickUpDelay(200);l.addFreshEntity(e);
        p.setShiftKeyDown(alt);var outcome=st.getItem().use(l,p,InteractionHand.MAIN_HAND);p.setShiftKeyDown(false);check(outcome.consumesAction(),"Poseidon water skill rejected");if(alt)check(OlympianAbilities.charge(st)==0,"Leviathan charge");return new Object[]{e.getUUID(),e.position()};});
      c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.player.setYRot(0);mc.player.setXRot(-2);});
      Path dir=filmStage(root,"poseidon_trident",alt?"leviathans-maw":"thalassic-serpent");int rendered=0;
      for(int f=0;f<32;f++){filmFrame(c,dir,f);rendered=Math.max(rendered,c.computeOnClient(mc->com.everterra.next.client.OlympianPoseidonRebornVisual.renderedQuads()));}
      check(rendered>300,"Missing dense native water geometry "+rendered);
      var distance=server.computeOnServer(s->{var e=s.overworld().getEntity((UUID)item[0]);return e==null?0:e.position().distanceTo((Vec3)item[1]);});
      check(distance>.25,"The serpent/Leviathan didn't move a real entity");
      System.out.println("POSEIDON REBORN PASS "+(alt?"Leviathan":"Serpent")+" mesh="+rendered+" itemMovement="+distance);
      c.waitTicks(70);
    }
    // Poseidon on a dry bank: can use the actual adjoining lake without swimming.
    server.runCommand("tp @p 33.5 283.2 0.5 -90 12");c.waitTicks(15);
    var bank=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var st=new ItemStack(OlympianWeapons.POSEIDON_TRIDENT);p.setItemInHand(InteractionHand.MAIN_HAND,st);check(l.getFluidState(p.blockPosition()).isEmpty(),"Caster is not on bank");var src=OlympianOceanDominion.liftSource(l,p);check(src!=null&&src.waters()==OlympianOceanDominion.Waters.LAKE,"Dry bank could not reach lake");check(OlympianWaterLift.cast(p),"Failed dry-bank water lift");var f=OlympianWaterLift.snapshot(p);check(f!=null&&!f.condensed(),"Bank wrongly treated as dry power");return src;});
    filmIdle(c,filmStage(root,"poseidon_trident","bank-grasp"),24);
    System.out.println("POSEIDON BANK PASS "+bank);
    server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setShiftKeyDown(true);OlympianWaterLift.cast(p);p.setShiftKeyDown(false);return true;});c.waitTicks(140);
    // Dry terrain beyond both range and ray access: all action slots remain usable.
    server.runCommand("tp @p 0.5 280 -8.5 0 0");c.waitTicks(18);
    server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var st=new ItemStack(OlympianWeapons.POSEIDON_TRIDENT);p.setItemInHand(InteractionHand.MAIN_HAND,st);p.setYRot(0);p.setXRot(0);check(OlympianOceanDominion.liftSource(l,p)==null,"Expected no nearby water");return true;});
    c.waitTicks(8);
    c.getInput().holdKeyFor(options->java.util.Arrays.stream(options.keyMappings).filter(k->k.getName().equals("key.everterra_next.temporal_paradox")).findFirst().orElseThrow(),1);
    c.waitTicks(8);var dryR=server.computeOnServer(s->{var p=s.overworld().players().getFirst();var f=OlympianWaterLift.snapshot(p);check(f!=null&&f.condensed()&&f.radius()<1,"No low-strength dry brine");return f;});
    filmIdle(c,filmStage(root,"poseidon_trident","dry-condensed-brine"),20);
    System.out.println("POSEIDON DRY R PASS "+dryR);
    server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setShiftKeyDown(true);OlympianWaterLift.cast(p);p.setShiftKeyDown(false);return true;});c.waitTicks(145);
    c.getInput().holdKeyFor(options->java.util.Arrays.stream(options.keyMappings).filter(k->k.getName().equals("key.everterra_next.divine_secondary")).findFirst().orElseThrow(),1);
    int nativeQuads=0;Path dryFilm=filmStage(root,"poseidon_trident","dry-brine-pulse");for(int f=0;f<22;f++){filmFrame(c,dryFilm,f);nativeQuads=Math.max(nativeQuads,c.computeOnClient(mc->com.everterra.next.client.OlympianPoseidonRebornVisual.renderedQuads()));}
    check(nativeQuads>300,"Dry Z pulse did not render");System.out.println("POSEIDON DRY Z PASS mesh="+nativeQuads);c.waitTicks(35);
    for(int i=0;i<2;i++){final boolean alt=i==1;
      var g=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var st=new ItemStack(OlympianWeapons.POSEIDON_TRIDENT);p.setItemInHand(InteractionHand.MAIN_HAND,st);p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(st));
       var e=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);e.setNoAi(true);e.setPlayerCreated(true);e.setPos(.5,280,-3.5);l.addFreshEntity(e);p.setShiftKeyDown(alt);var cast=st.getItem().use(l,p,InteractionHand.MAIN_HAND);p.setShiftKeyDown(false);check(cast.consumesAction(),"Dry earthquake rejected");if(alt)check(OlympianAbilities.charge(st)==0,"Dry charged cost wrong");return e.getUUID();});
      filmIdle(c,filmStage(root,"poseidon_trident",alt?"dry-earthshaker-wrath":"dry-earthshaker"),32);c.waitTicks(40);
      var hp=server.computeOnServer(s->{var e=s.overworld().getEntity(g);float value=e instanceof LivingEntity le?le.getHealth():0;if(e!=null)e.discard();return value;});check(hp<100,"Dry quake didn't hit target");System.out.println("POSEIDON DRY "+(alt?"ALTERNATE":"PRIMARY")+" PASS targetHP="+hp);
    }
    System.out.println("ALPHA PASS extra Mythic keys, PAL cast animation, Poseidon freshwater, bank and all dry variants");return;
   }   if(Boolean.getBoolean("everterra.olympian.sourceAudit")){
    server.runCommand("gamemode creative @p");server.runCommand("time set 6000");server.runCommand("weather clear");
    server.runCommand("tp @p 0.5 280 0.5 0 0");waitLocation(c,0,0,30);
    server.runCommand("fill -24 279 -18 28 279 18 minecraft:stone");
    server.runCommand("fill -16 280 -2 -14 280 0 minecraft:stone");
    server.runCommand("setblock -15 280 -1 minecraft:water");
    server.runCommand("fill -5 280 -14 -1 282 14 minecraft:stone");
    server.runCommand("fill -4 280 -13 -2 281 13 minecraft:water");
    server.runCommand("fill -4 282 -13 -2 282 13 minecraft:air");
    server.runCommand("fill 6 280 -9 24 283 9 minecraft:stone");
    server.runCommand("fill 7 280 -8 23 282 8 minecraft:water");
    server.runCommand("fill 7 283 -8 23 283 8 minecraft:air");
    c.waitTicks(15);
    String[] names={"pool","river","lake"};double[] xs={-14.5,-2.5,15.5},ys={280.7,281.7,282.7},zs={-.5,0.5,0.5};
    double last=0;
    for(int index=0;index<3;index++){
      final int j=index;server.runCommand("tp @p "+xs[j]+" "+ys[j]+" "+zs[j]+" 0 0");c.waitTicks(20);
      var src=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.getAbilities().flying=true;p.onUpdateAbilities();var st=new ItemStack(OlympianWeapons.POSEIDON_TRIDENT);p.setItemInHand(InteractionHand.MAIN_HAND,st);var source=OlympianOceanDominion.liftSource(l,p);check(source!=null,"No water source "+names[j]);return source;});
      check(src.radius()>last,"Source volume should increase");last=src.radius();
      if(j==0)check(src.connectedColumns()==1&&src.radius()<1,"Tiny source oversized "+src);
      if(j==1)check(src.waters()==OlympianOceanDominion.Waters.RIVER,"Channel classification "+src);
      if(j==2)check(src.waters()==OlympianOceanDominion.Waters.LAKE,"Lake classification "+src);
      System.out.println("WATER SOURCE PASS "+names[j]+" "+src);
      c.waitFor(mc->mc.player!=null&&OlympianWeapons.kind(mc.player.getMainHandItem())==3,200);c.waitTicks(8);
      c.runOnClient(mc->{mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.player.setXRot(-8);});
      c.getInput().holdKeyFor(options->java.util.Arrays.stream(options.keyMappings).filter(k->k.getName().equals("key.everterra_next.temporal_paradox")).findFirst().orElseThrow(),1);
      c.waitTicks(4);server.computeOnServer(s->{var p=s.overworld().players().getFirst();check(OlympianWaterLift.snapshot(p)!=null,"R key did not start "+names[j]+" charge="+OlympianAbilities.charge(p.getMainHandItem()));return true;});
      filmIdle(c,filmStage(root,"poseidon_trident","source-"+names[j]),25);
      var lifted=server.computeOnServer(s->{var p=s.overworld().players().getFirst();var f=OlympianWaterLift.snapshot(p);check(f!=null&&f.center().y>f.source().y+.45,"No raised volume "+f);check(f.shape()==(j==0?0:j==1?2:1),"Wrong water shape "+f);check(OlympianAbilities.charge(p.getMainHandItem())==0,"Water charge not spent");return f;});
      check(c.computeOnClient(mc->com.everterra.next.client.OlympianWaterLiftClient.renderedQuads())>100,"Missing native water surface");
      System.out.println("WATER LIFT PASS "+names[j]+" "+lifted);
      c.getInput().holdKey(options->options.keyShift);
      try{c.waitTicks(4);c.getInput().holdKeyFor(options->java.util.Arrays.stream(options.keyMappings).filter(k->k.getName().equals("key.everterra_next.temporal_paradox")).findFirst().orElseThrow(),1);c.waitTicks(3);server.computeOnServer(s->{var f=OlympianWaterLift.snapshot(s.overworld().players().getFirst());check(f==null||f.phase()==2,"Sneak R did not return water: "+f);return true;});}
      finally{c.getInput().releaseKey(options->options.keyShift);}
      c.waitTicks(145);
      server.computeOnServer(s->{check(OlympianWaterLift.snapshot(s.overworld().players().getFirst())==null,"Water didn't return");check(s.overworld().getFluidState(BlockPos.containing(src.center().add(0,-.25,0))).is(net.minecraft.tags.FluidTags.WATER),"Water source not preserved");return true;});
    }
    // Final revised Chaos domain, after the water tests. Verify no divine summons and real motion/HP.
    server.runCommand("difficulty normal");server.runCommand("tp @p 0.5 280 -3.5 0 0");c.waitTicks(12);
    var victim=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var st=new ItemStack(OlympianWeapons.CHAOS_ORB);p.setItemInHand(InteractionHand.MAIN_HAND,st);p.setYRot(0);p.setXRot(0);
       var e=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);e.setNoAi(true);e.setPlayerCreated(true);e.setPos(.5,280,1.0);l.addFreshEntity(e);
       p.setShiftKeyDown(true);var cast=st.getItem().use(l,p,InteractionHand.MAIN_HAND);p.setShiftKeyDown(false);check(cast.consumesAction(),"Primordial Disorder rejected");check(OlympianAbilities.charge(st)==0,"Primordial Disorder lost wrong charge");return e.getUUID();});
    c.runOnClient(mc->mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
    filmIdle(c,filmStage(root,"chaos_orb","03-skill-alternate"),60);
    c.waitTicks(100);
    var result=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();check(l.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(35),OlympianMythicSkills::isPrimordialAvatar).isEmpty(),"Unexpected gods summoned");var e=l.getEntity(victim);float health=e instanceof LivingEntity le?le.getHealth():0f;check(health<100,"Chaos domain did not affect target");return health;});
    System.out.println("PRIMORDIAL DISORDER PASS targetHP="+result+" no divine summons");
    // Re-check the second, delayed severance hit instead of counting visual-only contact.
    var scytheVictim=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var old=l.getEntity(victim);if(old!=null)old.discard();var st=new ItemStack(OlympianWeapons.CRONUS_SCYTHE);p.setItemInHand(InteractionHand.MAIN_HAND,st);p.setYRot(0);p.setXRot(0);
      var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);g.setNoAi(true);g.setPlayerCreated(true);g.setPos(.5,280,1);l.addFreshEntity(g);var cast=st.getItem().use(l,p,InteractionHand.MAIN_HAND);check(cast.consumesAction(),"Immortal Severance rejected");return g.getUUID();});
    filmIdle(c,filmStage(root,"cronus_scythe","02-skill-primary"),36);c.waitTicks(40);
    var sever=server.computeOnServer(s->{var e=s.overworld().getEntity(scytheVictim);float hp=e instanceof LivingEntity le?le.getHealth():0;check(hp<=45,"Second severance hit did not land "+hp);return hp;});
    System.out.println("IMMORTAL SEVERANCE PASS targetHP="+sever);
    System.out.println("ALPHA PASS single-block pool, narrow river, lake and final Chaos/Cronus");return;
   }
   if(oceanAudit){
    server.runCommand("gamemode creative @p");server.runCommand("time set 6000");server.runCommand("weather clear");
    server.runCommand("tp @p 184.5 63 -4792.5 0 8");waitLocation(c,184,-4793,120);
    final var probe=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();int sea=l.getSeaLevel();
      var stack=new ItemStack(OlympianWeapons.POSEIDON_TRIDENT);p.setItemInHand(InteractionHand.MAIN_HAND,stack);check(l.getFluidState(new BlockPos(184,sea-1,-4793)).is(net.minecraft.tags.FluidTags.WATER),"Known ocean point not wet");
      p.teleportTo(184.5,sea-.65,-4792.5);
      return sea;});
    c.waitTicks(30);
    c.runOnClient(mc->mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
    var ids=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var stack=p.getMainHandItem();p.setShiftKeyDown(true);var outcome=stack.getItem().use(l,p,InteractionHand.MAIN_HAND);p.setShiftKeyDown(false);
      check(outcome.consumesAction(),"Sea cast rejected");
      var profile=OlympianOceanDominion.profile(l,p);check(profile!=null&&profile.waters()==OlympianOceanDominion.Waters.SEA,"Native sea domain not classified: "+profile);check(profile.radius()>=39,"Sea domain too small "+profile);
      var item=new net.minecraft.world.entity.item.ItemEntity(l,189.5,probe-.4,-4792.5,new ItemStack(Items.STICK));item.setPickUpDelay(400);l.addFreshEntity(item);
      var boat=EntityTypes.OAK_BOAT.create(l,EntitySpawnReason.TRIGGERED);boat.setPos(181.5,probe-.35,-4790.5);l.addFreshEntity(boat);
      System.out.println("OCEAN PROFILE PASS "+profile);return new UUID[]{item.getUUID(),boat.getUUID()};});
    c.waitTicks(28);
    var h=server.computeOnServer(s->{var l=s.overworld();return OlympianOceanDominion.seaHeightOffset(l,189.5,-4792.5,l.getGameTime());});
    var ch=c.computeOnClient(mc->com.everterra.next.client.OlympianSeaControlClient.heightOffset(mc.level,189.5,-4792.5,mc.level.getGameTime()));
    check(Math.abs(h)>.05&&Math.abs(ch)>.05,"Native ocean height field not applied server="+h+" client="+ch);
    System.out.println("OCEAN NATIVE HEIGHT PASS server="+h+" client="+ch);
    filmIdle(c,filmStage(root,"poseidon_trident","ocean-domain-real"),70);
    var moved=server.computeOnServer(s->{var l=s.overworld();var item=l.getEntity(ids[0]);var boat=l.getEntity(ids[1]);check(item!=null&&boat!=null,"Samples unavailable");
      return new double[]{Math.hypot(item.getX()-189.5,item.getZ()+4792.5),Math.hypot(boat.getX()-181.5,boat.getZ()+4790.5)};});
    check(moved[0]>.15&&moved[1]>.15,"Ocean physics did not move entities "+Arrays.toString(moved));
    System.out.println("OCEAN MOTION PASS item="+moved[0]+" boat="+moved[1]);
    System.out.println("ALPHA PASS actual EverTerra ocean, 39-block charged domain, native synchronized height and entity forces");return;
   }

   server.computeOnServer(s->{
    for(int i=0;i<5;i++){Item w=item(OlympianWeapons.IDS[i]);check(w==OlympianWeapons.ALL[i]&&w!=Items.AIR,"missing weapon");var stack=new ItemStack(w);check(stack.getMaxDamage()>2000&&stack.getMaxStackSize()==1,"weapon stats "+i);check(OlympianWeapons.kind(stack)==i,"weapon kind");}
    craft(s,"adamant_ingot",2,"","aether_crystal","","minecraft:iron_ingot","minecraft:diamond","minecraft:iron_ingot","","minecraft:blaze_powder","");
    craft(s,"zeus_thunderbolt",1,"","adamant_ingot","zeus_seal","","aether_crystal","","adamant_ingot","divine_ichor","");
    craft(s,"poseidon_trident",1,"adamant_ingot","poseidon_seal","adamant_ingot","","minecraft:prismarine_crystals","","","divine_ichor","");
    craft(s,"hades_bident",1,"adamant_ingot","hades_seal","adamant_ingot","","minecraft:crying_obsidian","","","divine_ichor","");
    craft(s,"cronus_scythe",1,"adamant_ingot","titan_heart","adamant_ingot","adamant_ingot","minecraft:netherite_ingot","adamant_ingot","minecraft:echo_shard","minecraft:nether_star","divine_ichor");
    craft(s,"chaos_orb",1,"zeus_thunderbolt","chaos_core","poseidon_trident","adamant_ingot","minecraft:nether_star","adamant_ingot","minecraft:dragon_breath","hades_bident","minecraft:dragon_breath");
    return true;
   });
   server.runCommand("gamemode creative @a");server.runCommand("time set 6000");server.runCommand("weather clear 100000");server.runCommand("difficulty peaceful");
   server.runCommand("tp @p 0.5 280 -3.5 0 0");
   waitLocation(c,0,-4,50);
   server.runCommand("fill -32 279 -32 32 279 32 minecraft:polished_deepslate");
   server.runCommand("fill -32 280 26 32 290 26 minecraft:deepslate_tiles");
   server.runCommand("fill -32 280 -26 32 290 -26 minecraft:deepslate_tiles");
   server.runCommand("tp @p 0.5 280 -3.5 0 -4");server.runCommand("weather clear 100000");
   for(int i=0;i<5;i++){
    final int j=i;
    server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.getInventory().setItem(j,new ItemStack(OlympianWeapons.ALL[j]));return true;});
   }
   c.waitTicks(20);
   server.runCommand("gamemode survival @p");
   c.waitTicks(20);
   c.runOnClient(mc->mc.gui.setScreen(new InventoryScreen(mc.player)));
   c.waitTicks(12);shot(c,root.resolve("all-weapons-inventory.png"));c.runOnClient(mc->mc.gui.setScreen(null));
   server.runCommand("gamemode creative @p");
   if(net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("bettercombat")){
    c.runOnClient(mc->{
     registerBC();
     try{
      var cfg=Class.forName("net.bettercombat.client.BetterCombatClientMod").getField("config").get(null);
      cfg.getClass().getField("isShowingArmsInFirstPerson").setBoolean(cfg,true);
      var first=cfg.getClass().getField("firstPersonAnimations");
      Object yes=java.util.Arrays.stream(first.getType().getEnumConstants()).filter(v->v.toString().equals("YES")).findFirst().orElseThrow();
      first.set(cfg,yes);
     }catch(Exception e){throw new RuntimeException(e);}
    });
    server.runCommand("difficulty normal");
    server.runCommand("gamemode survival @p");c.waitTicks(20);
    for(int i=Integer.getInteger("everterra.olympian.start",0);i<5;i++){
     final int j=i;String id=OlympianWeapons.IDS[j];bcAnimations.clear();int starts=bcStarts.get(),hits=bcHits.get();
     server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(OlympianWeapons.ALL[j]));return true;});
     c.waitTicks(20);
     c.runOnClient(mc->{
      check(OlympianWeapons.kind(mc.player.getMainHandItem())==j,"BC held item "+id);
      var color=mc.player.getMainHandItem().getItem().getName(mc.player.getMainHandItem()).getStyle().getColor();
      check(color!=null&&color.getValue()==((j<2)?0xFF5555:0xFFAA00),"Incorrect divine rarity color "+id);
      check(RelicVisuals.mode(mc.player.getMainHandItem(),ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)==((j==1||j==2)?10+j:0),"unexpected held motion mode");
      try{
       var k=Class.forName("net.bettercombat.logic.WeaponRegistry");
       var a=k.getMethod("getAttributes",ItemStack.class).invoke(null,mc.player.getMainHandItem());
       if(j==1||j==2){check(a==null,"Magic relic still registered as BC melee "+id);System.out.println("RANGED ATTRIBUTES PASS "+id+" no BC melee");}
       else {check(a!=null,"BC attributes absent "+id);
       var category=a.getClass().getMethod("category").invoke(a);
       check(category.equals(new String[]{"scythe","","","spear","halberd"}[j]),"BC wrong category "+category);
       System.out.println("BC ATTRIBUTES PASS "+id+" category="+category);}
      }catch(Exception e){throw new RuntimeException(e);}
      mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
     });
     server.runCommand("tp @p 0.5 280 -3.5 0 0");
     var target=server.computeOnServer(s->{var l=s.overworld();var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);g.setNoAi(true);g.setPlayerCreated(true);g.setPos(.5,280,(j==1||j==2)?3.8:-1.65);l.addFreshEntity(g);return g.getUUID();});
     c.waitTicks(12);
     if(j==1||j==2){
      server.runCommand("setblock 0 281 0 minecraft:stone");c.waitTicks(5);
      c.getInput().holdKeyFor(options->options.keyAttack,3);c.waitTicks(22);
      var blocked=server.computeOnServer(s->{var e=s.overworld().getEntity(target);return e instanceof LivingEntity l?l.getHealth():0f;});
      check(blocked==100,"Projectile traveled through solid wall "+id);
      server.runCommand("setblock 0 281 0 minecraft:air");c.waitTicks(8);
      System.out.println("PROJECTILE WALL PASS "+id);
     }
     bcAttack(c,filmStage(root,id,"01-attack-first"));
     var health=server.computeOnServer(s->{var e=s.overworld().getEntity(target);return e instanceof LivingEntity l?l.getHealth():0f;});
     check(health<100,"No server health damage "+id);
     if(j==1||j==2){
      check(bcStarts.get()==starts,"Magic weapon still fired melee "+id);
      var charge=server.computeOnServer(s->OlympianAbilities.charge(s.overworld().players().getFirst().getMainHandItem()));
      check(charge==0,"Magic hit incorrectly gained charge "+id);
      System.out.println("RANGED WEAPON PASS "+id+" distant targetHP="+health+" charge="+charge+" no Better Combat melee");
     }else{
      check(bcStarts.get()>starts,"No Better Combat attack event "+id);check(bcHits.get()>hits,"No selected Better Combat hit "+id);
      System.out.println("BC WEAPON PASS "+id+" starts="+(bcStarts.get()-starts)+" hits="+(bcHits.get()-hits)+" targetHP="+health+" animations="+bcAnimations);
     }
     // Fresh target and charge for each active mode; exercise actual item.use, not a forced melee animation.
     for(int mode=0;mode<2;mode++){
      final boolean alt=mode==1;
      server.computeOnServer(s->{var l=s.overworld();var old=l.getEntity(target);if(old!=null)old.discard();return true;});
      server.runCommand("tp @p 0.5 280 -3.5 0 8");
      var skillTarget=server.computeOnServer(s->{var l=s.overworld();var g=EntityTypes.IRON_GOLEM.create(l,EntitySpawnReason.TRIGGERED);g.setNoAi(true);g.setPlayerCreated(true);g.setPos(.5,280,0);l.addFreshEntity(g);var p=l.players().getFirst();var stack=p.getMainHandItem();p.getCooldowns().removeCooldown(p.getCooldowns().getCooldownGroup(stack));return g.getUUID();});
      c.waitTicks(12);
      c.runOnClient(mc->mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
      var result=server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setShiftKeyDown(alt);var old=p.getMainHandItem();var outcome=old.getItem().use(s.overworld(),p,InteractionHand.MAIN_HAND);p.setShiftKeyDown(false);check(p.getCooldowns().isOnCooldown(old),"No skill cooldown "+id+" alt="+alt);return outcome.toString();});
      filmIdle(c,filmStage(root,id,alt?"03-skill-alternate":"02-skill-primary"),alt?60:36);
      c.waitTicks(105);
      var outcome=server.computeOnServer(s->{var l=s.overworld();var e=l.getEntity(skillTarget);var p=l.players().getFirst();float hp=e instanceof LivingEntity le?le.getHealth():0f;boolean glow=e instanceof LivingEntity le&&le.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING);if(e!=null)e.discard();return new float[]{hp,glow?1:0,OlympianAbilities.charge(p.getMainHandItem())};});
      check(outcome[0]<100||outcome[1]>0 ,"No skill effect "+id+" alt="+alt);
      check(outcome[2]==0,"Unexpected charge "+id);
      System.out.println("SKILL PASS "+id+" alt="+alt+" result="+result+" targetHP="+outcome[0]+" glow="+outcome[1]+" charge="+outcome[2]);
     }
     c.runOnClient(mc->mc.options.setCameraType(CameraType.FIRST_PERSON));
    }
    // Temporal Paradox via the user-facing R binding; record real movement, not teleport.
    server.runCommand("tp @p 0.5 280 -12.5 0 0");
    server.computeOnServer(s->{var p=s.overworld().players().getFirst();var st=new ItemStack(OlympianWeapons.CRONUS_SCYTHE);p.setItemInHand(InteractionHand.MAIN_HAND,st);p.setHealth(p.getMaxHealth());return true;});
    c.waitTicks(75);
    var oldPos=server.computeOnServer(s->s.overworld().players().getFirst().position());
    c.runOnClient(mc->mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
    c.getInput().holdKeyFor(options->options.keyUp,32);
    c.waitTicks(4);
    var pre=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();check(OlympianChronoParadox.rememberedSamples(p)>=30,"Chrono history incomplete");check(p.position().distanceTo(oldPos)>3,"No actual movement");p.setHealth(10f);return p.position();});
    c.getInput().holdKeyFor(options->java.util.Arrays.stream(options.keyMappings).filter(k->k.getName().equals("key.everterra_next.temporal_paradox")).findFirst().orElseThrow(),1);
    filmIdle(c,filmStage(root,"cronus_scythe","04-temporal-paradox"),45);
    var chrono=server.computeOnServer(s->{var p=s.overworld().players().getFirst();check(p.position().distanceTo(oldPos)<2.5,"Chrono did not return to historical anchor: "+p.position());check(p.position().distanceTo(pre)>2.5,"Chrono did not rewind");check(p.getHealth()>17,"Chrono health not restored "+p.getHealth());check(OlympianAbilities.charge(p.getMainHandItem())==0,"Chrono charge wrong");check(OlympianChronoParadox.cooldownRemaining(p)>350,"Chrono cooldown wrong");return "position="+p.position()+" health="+p.getHealth()+" charge="+OlympianAbilities.charge(p.getMainHandItem())+" cooldown="+OlympianChronoParadox.cooldownRemaining(p);});
    System.out.println("CHRONO PARADOX PASS "+chrono);
    // The revised wet primary should lift and push an actual nearby floating item.
    server.runCommand("gamemode creative @p");
    server.runCommand("fill 34 279 -10 56 279 10 minecraft:stone");
    server.runCommand("fill 34 280 -10 56 282 10 minecraft:water");
    server.runCommand("fill 34 280 -10 34 282 10 minecraft:stone");
    server.runCommand("fill 56 280 -10 56 282 10 minecraft:stone");
    server.runCommand("fill 34 280 -10 56 282 -10 minecraft:stone");
    server.runCommand("fill 34 280 10 56 282 10 minecraft:stone");
    server.runCommand("tp @p 44.5 282 0.5 0 0");c.waitTicks(18);
    var waterItem=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(OlympianWeapons.POSEIDON_TRIDENT));p.setYRot(0);p.setXRot(0);
      var source=OlympianOceanDominion.liftSource(l,p);check(source!=null&&source.waters()==OlympianOceanDominion.Waters.LAKE,"Lake source absent");
      var it=new net.minecraft.world.entity.item.ItemEntity(l,44.5,283,2.5,new ItemStack(Items.STICK));it.setPickUpDelay(200);l.addFreshEntity(it);
      var cast=p.getMainHandItem().getItem().use(l,p,InteractionHand.MAIN_HAND);check(cast.consumesAction(),"Hydraulic cast rejected");return it.getUUID();});
    c.runOnClient(mc->mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
    filmIdle(c,filmStage(root,"poseidon_trident","04-hydraulic-lance"),30);
    var water=server.computeOnServer(s->{var e=s.overworld().getEntity(waterItem);check(e!=null,"Water item missing");check(e.position().distanceToSqr(new net.minecraft.world.phys.Vec3(44.5,283,2.5))>.25,"No hydraulic movement");return e.position();});
    System.out.println("POSEIDON HYDRAULIC PASS "+water);
    // Gate must really transfer dimension with a persistent and free return.
    server.runCommand("tp @p 0.5 280 -3.5 0 65");c.waitTicks(15);
    var gateOrigin=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var stack=new ItemStack(OlympianWeapons.HADES_BIDENT);p.setItemInHand(InteractionHand.MAIN_HAND,stack);p.setShiftKeyDown(true);p.setXRot(65);
      var result=stack.getItem().use(l,p,InteractionHand.MAIN_HAND);
      p.setShiftKeyDown(false);check(result.consumesAction(),"Underworld gate rejected");check(OlympianAbilities.charge(stack)==0,"Gate wrong charge");
      return OlympianUnderworldGate.pendingEntrance(p).orElseThrow(()->new IllegalStateException("No real entrance")).pos();});
    c.waitTicks(10);filmIdle(c,filmStage(root,"hades_bident","04-real-gate"),20);
    server.runCommand("tp @p "+(gateOrigin.getX()+.5)+" "+gateOrigin.getY()+" "+(gateOrigin.getZ()+.5)+" 0 0");
    c.waitTicks(5);
    c.getInput().holdKey(options->options.keyShift);
    try{c.waitFor(mc->mc.level!=null&&mc.level.dimension().equals(net.minecraft.world.level.Level.NETHER),2400);}finally{c.getInput().releaseKey(options->options.keyShift);}
    c.waitTicks(20);
    check(server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();return OlympianUnderworldGate.hasReturnAnchor(p)&&OlympianAbilities.charge(p.getMainHandItem())==0;}),"Persistent free return anchor missing");
    filmIdle(c,filmStage(root,"hades_bident","05-nether-arrival"),20);
    c.getInput().holdKey(options->options.keyShift);
    try{c.waitFor(mc->mc.level!=null&&mc.level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD),2400);}finally{c.getInput().releaseKey(options->options.keyShift);}
    c.waitTicks(15);
    check(server.computeOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();return !OlympianUnderworldGate.hasReturnAnchor(p)&&OlympianAbilities.charge(p.getMainHandItem())==0;}),"Return not free or anchor not cleared");
    System.out.println("HADES GATE PASS real Nether travel and free return");
    System.out.println("ALPHA PASS 3 Better Combat melee + 2 magic projectiles, 10 skill casts, actual water forces and Nether gate round trip, 6 recipes");return;
   }
   var display=server.computeOnServer(s->{var l=s.overworld();var d=EntityTypes.ITEM_DISPLAY.create(l,EntitySpawnReason.TRIGGERED);d.setPos(.5,282.2,1.8);d.setItemTransform(ItemDisplayContext.FIXED);d.setTransformation(new Transformation(new Vector3f(),new Quaternionf(),new Vector3f(5.0f),new Quaternionf()));d.setBrightnessOverride(new Brightness(15,15));l.addFreshEntity(d);return d.getUUID();});
   for(int i=0;i<5;i++){
    final int j=i;String id=OlympianWeapons.IDS[j];
    server.computeOnServer(s->{var l=s.overworld();var d=(Display.ItemDisplay)l.getEntity(display);d.setItemStack(new ItemStack(OlympianWeapons.ALL[j]));d.setTransformation(new Transformation(new Vector3f(),new Quaternionf().rotateY(.32f),new Vector3f(5.0f),new Quaternionf()));l.players().getFirst().setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);return true;});
    c.waitTicks(15);shot(c,root.resolve(id+"-3d.png"));
    if(film){
      var dir=filmStage(root,id,"01-turntable");
      for(int f=0;f<36;f++){float angle=(float)(2*Math.PI*f/36);server.computeOnServer(s->{var d=(Display.ItemDisplay)s.overworld().getEntity(display);d.setTransformation(new Transformation(new Vector3f(),new Quaternionf().rotateY(angle),new Vector3f(5.0f),new Quaternionf()));return true;});filmFrame(c,dir,f);}
    }
    server.computeOnServer(s->{var d=(Display.ItemDisplay)s.overworld().getEntity(display);d.setTransformation(new Transformation(new Vector3f(),new Quaternionf().rotateY(1.15f),new Vector3f(5.0f),new Quaternionf()));return true;});c.waitTicks(10);shot(c,root.resolve(id+"-3d-side.png"));
    server.computeOnServer(s->{var l=s.overworld();var d=(Display.ItemDisplay)l.getEntity(display);d.setItemStack(ItemStack.EMPTY);l.players().getFirst().setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(OlympianWeapons.ALL[j]));return true;});
    c.waitTicks(20);
    c.runOnClient(mc->{check(OlympianWeapons.kind(mc.player.getMainHandItem())==j,"sync weapon "+id);check(RelicVisuals.mode(mc.player.getMainHandItem(),ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)==10+j,"first person anim mode "+id);mc.options.setCameraType(CameraType.FIRST_PERSON);});
    c.waitTicks(16);shot(c,root.resolve(id+"-first-person.png"));
    if(film){filmIdle(c,filmStage(root,id,"02-held"),18);filmAttack(c,filmStage(root,id,"03-attack-first"));}
    c.waitTicks(7);shot(c,root.resolve(id+"-first-person-motion.png"));
    c.runOnClient(mc->mc.player.swing(InteractionHand.MAIN_HAND,net.minecraft.world.item.component.SwingAnimation.DEFAULT,false));c.waitTicks(2);shot(c,root.resolve(id+"-attack-first.png"));c.waitTicks(10);
    server.runCommand("time set 18000");c.waitTicks(22);shot(c,root.resolve(id+"-glow-night.png"));if(film)filmIdle(c,filmStage(root,id,"04-night-glow"),18);server.runCommand("time set 6000");c.waitTicks(12);
    c.runOnClient(mc->mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));c.waitTicks(15);shot(c,root.resolve(id+"-aura.png"));
    if(film){filmIdle(c,filmStage(root,id,"05-aura"),18);filmAttack(c,filmStage(root,id,"06-attack-third"));}
    c.runOnClient(mc->mc.player.swing(InteractionHand.MAIN_HAND,net.minecraft.world.item.component.SwingAnimation.DEFAULT,false));c.waitTicks(2);shot(c,root.resolve(id+"-attack-third.png"));c.waitTicks(10);
    c.runOnClient(mc->mc.options.setCameraType(CameraType.FIRST_PERSON));
    System.out.println("WEAPON RENDER PASS "+id+" 3D, held motion, aura, attack first/third");
   }
   server.computeOnServer(s->{var l=s.overworld();l.getEntity(display).discard();l.players().getFirst().setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);return true;});
   if(visualsOnly){System.out.println("ALPHA PASS olympian-weapons visual refinement plus 6 recipes");return;}
   // Check the actual new natural loot, without spawning materials by commands or modifying the user's world.
   server.runCommand("gamemode spectator @a");
   var needed=server.computeOnServer(s->{var l=s.overworld();var main=OlympusTemples.nearest(l,new BlockPos(0,100,0),0,131072);check(main!=null,"missing Olympus");return OlympusRegion.model(l).sites(Math.floorDiv(main.x(),OlympusRegion.REGION_SPACING),Math.floorDiv(main.z(),OlympusRegion.REGION_SPACING));});
   var expected=new LinkedHashMap<Integer,String[]>();expected.put(0,new String[]{"zeus_seal","hades_seal"});expected.put(2,new String[]{"poseidon_seal"});expected.put(5,new String[]{"chaos_core"});expected.put(6,new String[]{"titan_heart"});
   boolean oreSeen=false,ichorSeen=false;
   for(var site:needed){
    if(!expected.containsKey(site.kind()))continue;
    int x=site.x(),y=site.y(),z=site.z();server.runCommand("tp @a "+x+" "+Math.min(318,y+40)+" "+z+" 0 45");waitLocation(c,x,z,130);
    var counts=server.computeOnServer(s->{var l=s.overworld();var seen=new HashMap<String,Integer>();for(var pos:OlympusTemples.chestPositions(site)){
      var entity=l.getBlockEntity(pos);check(entity instanceof RandomizableContainerBlockEntity,"missing natural chest "+pos);var chest=(RandomizableContainerBlockEntity)entity;
      for(int i=0;i<chest.getContainerSize();i++){var stack=chest.getItem(i);if(stack.isEmpty())continue;var id=BuiltInRegistries.ITEM.getKey(stack.getItem());if(id.getNamespace().equals("everterra_next"))seen.merge(id.getPath(),stack.getCount(),Integer::sum);}}
      for(String token:expected.get(site.kind()))check(seen.getOrDefault(token,0)>0,"missing progression material "+token);
      // Count ore across loaded 5x5 chunks; inspect existing generated blocks only.
      int ore=0;BlockPos.MutableBlockPos p=new BlockPos.MutableBlockPos();int cx=x>>4,cz=z>>4;
      for(int xx=(cx-2)*16;xx<(cx+3)*16;xx++)for(int zz=(cz-2)*16;zz<(cz+3)*16;zz++)for(int yy=78;yy<=210;yy++)if(l.getBlockState(p.set(xx,yy,zz)).is(OlympianMaterials.AETHER_ORE))ore++;
      System.out.println("NATURAL LOOT PASS kind="+site.kind()+" "+seen+" aether ore blocks "+ore);seen.put("_ore",ore);return seen;});
    oreSeen|=counts.getOrDefault("_ore",0)>0;ichorSeen|=counts.getOrDefault("divine_ichor",0)>0;
   }
   check(oreSeen,"no naturally generated Aether ore");check(ichorSeen,"no naturally generated divine ichor");
   System.out.println("ALPHA PASS olympian-weapons: five 3D items, 6 complete recipes, natural loot, ore and distinct visual modes");
  }
 }
}

