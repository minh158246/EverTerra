package everterra.alpha;

import com.everterra.next.mining.ApeironSpatialGate;
import com.everterra.next.mining.OlympianWeapons;
import com.everterra.next.client.ApeironSpatialGateClient;
import com.everterra.next.client.OlympianCastPoseClient;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/** Native opening sequence plus voluntary, server-authoritative portal traversal.
 * Test world only; no production terrain or item mechanics changed. */
public final class AlphaClientTest implements FabricClientGameTest {
 static void check(boolean yes,String msg){if(!yes)throw new IllegalStateException(msg);}
 static void shot(ClientGameTestContext c,Path file){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(file);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),200);f.join();}
 static void key(ClientGameTestContext c){c.getInput().holdKeyFor(o->Arrays.stream(o.keyMappings).filter(k->k.getName().equals("key.everterra_next.apeiron_spatial_gate")).findFirst().orElseThrow(),1);c.waitTicks(2);}
 static GlobalPos destination(TestServerContext s){return s.computeOnServer(sv->ApeironSpatialGate.pendingDestination(sv.getPlayerList().getPlayers().getFirst()).orElseThrow(()->new IllegalStateException("Gate opening rejected")));}
 static boolean pending(TestServerContext s){return s.computeOnServer(sv->ApeironSpatialGate.pendingEntrance(sv.getPlayerList().getPlayers().getFirst()).isPresent());}
 static int age(TestServerContext s){return s.computeOnServer(sv->ApeironSpatialGate.openAge(sv.getPlayerList().getPlayers().getFirst()));}
 static Vec3 pos(TestServerContext s){return s.computeOnServer(sv->sv.getPlayerList().getPlayers().getFirst().position());}
 static void aim(ClientGameTestContext c,TestServerContext s,float yaw){s.computeOnServer(sv->{var p=sv.getPlayerList().getPlayers().getFirst();p.teleportTo(p.level(),p.getX(),p.getY(),p.getZ(),Set.of(),yaw,0,false);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);return true;});c.waitTicks(2);}
 static void stableRealm(ClientGameTestContext c,TestServerContext s){
  ResourceKey<Level> dimension=s.computeOnServer(sv->sv.getPlayerList().getPlayers().getFirst().level().dimension());
  // A dimension-change packet updates player/level before the loading screen
  // closes. The normal H handler deliberately ignores input in any screen.
  c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.level.dimension().equals(dimension)&&mc.gui.screen()==null
   &&OlympianWeapons.kind(mc.player.getMainHandItem())==1&&mc.level.hasChunkAt(mc.player.blockPosition())
   &&ClientPlayNetworking.canSend(ApeironSpatialGate.Input.TYPE),2400);
  for(int i=0;i<80&&s.computeOnServer(sv->sv.getPlayerList().getPlayers().getFirst().isChangingDimension());i++)c.waitTicks(3);
  check(!s.computeOnServer(sv->sv.getPlayerList().getPlayers().getFirst().isChangingDimension()),"Dimension acknowledgement never completed");
  c.waitTicks(8);
 }
 static void stage(ClientGameTestContext c,TestServerContext s){
  // A small test-only exit staging floor; first natural arrival is validated BEFORE this.
  s.computeOnServer(sv->{var p=sv.getPlayerList().getPlayers().getFirst();var l=p.level();var b=p.blockPosition();for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
   l.setBlockAndUpdate(b.offset(x,-1,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState());
   for(int y=0;y<=3;y++)l.setBlockAndUpdate(b.offset(x,y,z),Blocks.AIR.defaultBlockState());
  }return true;});aim(c,s,0);
 }
 static void walk(ClientGameTestContext c,TestServerContext s,GlobalPos gate,boolean realm){
  c.waitTicks(Math.max(1,ApeironSpatialGate.OPEN_TICKS+1-age(s)));
  Vec3 landing=Vec3.atBottomCenterOf(gate.pos());
  c.getInput().holdKey(o->o.keyUp);
  try{c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.level.dimension().equals(gate.dimension())&&mc.player.position().distanceToSqr(landing)<9,realm?2400:200);}
  finally{c.getInput().releaseKey(o->o.keyUp);}
  c.waitTicks(4);if(realm)stableRealm(c,s);check(!pending(s),"Gate remained active after traversing");
  check(s.computeOnServer(sv->{var p=sv.getPlayerList().getPlayers().getFirst();return p.level().dimension().equals(gate.dimension())&&p.position().distanceToSqr(landing)<16&&p.isAlive();}),"Arrival invalid");
 }
 /** Live, un-frozen video samples. Each PNG is a real rendered frame and its
  * server/client tick ranges are recorded; no generated in-between images. */
 static final class Film {
  final Path folder;final ArrayList<String> rows=new ArrayList<>();int index;
  final Vec3 originMarker,destinationMarker;
  Vec3 previousServer;double maxServerStep;int jumpFrame=-1;
  Film(Path root,String name){this(root,name,null,null);}
  Film(Path root,String name,Vec3 a,Vec3 b){originMarker=a;destinationMarker=b;folder=root.resolve("gate-film").resolve(name);try{Files.createDirectories(folder);}catch(Exception e){throw new RuntimeException(e);}
   rows.add("frame,server_tick_before,server_tick_after,client_tick,dimension,x,y,z,camera,screen,gate_age,server_x,server_y,server_z,server_step,origin_marker_distance,dest_marker_distance");}
  void frame(ClientGameTestContext c,TestServerContext s){
   var snapshot=s.computeOnServer(sv->{var p=sv.getPlayerList().getPlayers().getFirst();return new double[]{sv.overworld().getGameTime(),ApeironSpatialGate.openAge(p),p.getX(),p.getY(),p.getZ()};});
   long before=(long)snapshot[0];int a=(int)snapshot[1];Vec3 actual=new Vec3(snapshot[2],snapshot[3],snapshot[4]);
   double step=previousServer==null?0:previousServer.distanceTo(actual);previousServer=actual;if(step>maxServerStep){maxServerStep=step;jumpFrame=index;}
   String state=c.computeOnClient(mc->{var p=mc.player;String world=mc.level==null?"loading":mc.level.dimension().identifier().toString();
    Vec3 v=p==null?Vec3.ZERO:p.position();return (mc.level==null?-1:mc.level.getGameTime())+","+world+","+v.x+","+v.y+","+v.z+","+(mc.getCameraEntity()!=mc.player?"SIDE_FRONT_MARKER":mc.options.getCameraType())+","+(mc.gui.screen()==null?"none":mc.gui.screen().getClass().getSimpleName());});
   String name=String.format("frame-%04d.png",index++);
   shot(c,folder.resolve(name));long after=s.computeOnServer(sv->sv.overworld().getGameTime());
   rows.add(name+","+before+","+after+","+state+","+a+","+actual.x+","+actual.y+","+actual.z+","+step+","+(originMarker==null?Double.NaN:actual.distanceTo(originMarker))+","+(destinationMarker==null?Double.NaN:actual.distanceTo(destinationMarker)));
  }
  void finish(){try{Files.write(folder.resolve("frames.csv"),rows);}catch(Exception e){throw new RuntimeException(e);}}
 }
 static void camera(ClientGameTestContext c,CameraType type){c.runOnClient(mc->mc.options.setCameraType(type));c.waitTicks(1);}
 static void realGateKey(ClientGameTestContext c){c.getInput().holdKeyFor(o->Arrays.stream(o.keyMappings).filter(k->k.getName().equals("key.everterra_next.apeiron_spatial_gate")).findFirst().orElseThrow(),1);}
 /** Two real stations in this isolated film world: cyan/white colonnade
  * versus a red/gold gateway. The centerline remains collision-free. */
 static void station(net.minecraft.server.level.ServerLevel l,BlockPos foot,boolean blue){
  var floor=blue?net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:blue_concrete")):Blocks.RED_NETHER_BRICKS;
  var edge=blue?net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:cyan_concrete")):net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:orange_concrete"));
  var trim=blue?Blocks.QUARTZ_BLOCK:Blocks.GOLD_BLOCK;
  var light=blue?Blocks.SEA_LANTERN:Blocks.GLOWSTONE;
  for(int x=-6;x<=6;x++)for(int z=-8;z<=8;z++){
   boolean border=Math.abs(x)>=5||Math.abs(z)>=7,mark=Math.abs(x)<=1&&Math.abs(z)<=5;
   l.setBlockAndUpdate(foot.offset(x,-1,z),(border?edge:mark?trim:floor).defaultBlockState());
  }
  for(int side:new int[]{-1,1})for(int axial:new int[]{-1,1}){
   int x=side*5,z=axial*5;
   for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)l.setBlockAndUpdate(foot.offset(x+dx,0,z+dz),trim.defaultBlockState());
   int height=blue?5:6;
   for(int y=1;y<=height;y++)l.setBlockAndUpdate(foot.offset(x,y,z),(y==height||y==2?light:y==1?trim:edge).defaultBlockState());
   for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)l.setBlockAndUpdate(foot.offset(x+dx,height+1,z+dz),(blue?trim:edge).defaultBlockState());
   if(!blue)l.setBlockAndUpdate(foot.offset(x,height+2,z),light.defaultBlockState());
  }
 }
 static Vec3[] buildNearLandmarks(TestServerContext s){
  return s.computeOnServer(sv->{var p=sv.getPlayerList().getPlayers().getFirst();var origin=p.blockPosition();var target=origin.offset(0,0,42);
   station(p.level(),origin,true);station(p.level(),target,false);return new Vec3[]{Vec3.atBottomCenterOf(origin),Vec3.atBottomCenterOf(target)};});
 }
 static void stationLabel(TestServerContext s,String label,Vec3 origin){
  s.computeOnServer(sv->{var p=sv.getPlayerList().getPlayers().getFirst();Vec3 at=p.position();
   p.sendOverlayMessage(net.minecraft.network.chat.Component.literal(origin==null?String.format(Locale.ROOT,"%s | Z %.1f",label,at.z):String.format(Locale.ROOT,"%s | %.1f blocks from departure",label,origin.distanceTo(at))));return true;});
 }
 /** Independent stationary side-front camera shows the two hands without
  * looking through the gate. Return to the player before actual movement. */
 static int sideFrontCamera(ClientGameTestContext c,TestServerContext s,float yaw){
  var info=s.computeOnServer(sv->{var p=sv.getPlayerList().getPlayers().getFirst();var l=p.level();Vec3 at=p.position();double t=Math.toRadians(yaw);
   Vec3 forward=new Vec3(-Math.sin(t),0,Math.cos(t));Vec3 side=new Vec3(Math.cos(t),0,Math.sin(t));
   var location=at.add(forward.scale(1.7)).add(side.scale(3.25)).add(0,.15,0);
   var arm=net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(l,net.minecraft.world.entity.EntitySpawnReason.COMMAND);check(arm!=null,"side-front camera marker");
   arm.setInvisible(true);arm.setNoGravity(true);arm.setPos(location.x,location.y,location.z);
   Vec3 d=at.add(0,1.12,0).subtract(arm.getEyePosition());float a=(float)Math.toDegrees(-Math.atan2(d.x,d.z)),b=(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance()));
   arm.setYRot(a);arm.setXRot(b);arm.setYBodyRot(a);arm.setYHeadRot(a);check(l.addFreshEntity(arm),"side-front camera spawn");return new double[]{arm.getId(),a,b};
  });
  int id=(int)info[0];c.waitFor(mc->mc.level!=null&&mc.level.getEntity(id)!=null,180);
  c.runOnClient(mc->{var e=mc.level.getEntity(id);e.setYRot((float)info[1]);e.setXRot((float)info[2]);e.yRotO=(float)info[1];e.xRotO=(float)info[2];
   if(e instanceof net.minecraft.world.entity.LivingEntity living){living.setYBodyRot((float)info[1]);living.setYHeadRot((float)info[1]);}
   mc.setCameraEntity(e);mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set(66);
  });c.waitTicks(2);return id;
 }
 static void restorePlayerCamera(ClientGameTestContext c,TestServerContext s,int id,CameraType type){
  c.runOnClient(mc->{mc.setCameraEntity(mc.player);mc.options.setCameraType(type);mc.options.fov().set(85);});
  if(id>=0)s.computeOnServer(sv->{var e=sv.overworld().getEntity(id);if(e!=null)e.discard();return true;});
  c.waitTicks(1);
 }
 static void filmNear(ClientGameTestContext c,TestServerContext s,Path root,String name,CameraType openingCamera,float yaw,Vec3 fromMarker,Vec3 toMarker){
  aim(c,s,yaw);Vec3 before=pos(s);check(before.distanceTo(fromMarker)<4,"Not at expected departure station "+name);
  boolean third=openingCamera==CameraType.THIRD_PERSON_FRONT;int cameraId=-1;
  Film movie=new Film(root,name,fromMarker,toMarker);
  long cradleBefore=c.computeOnClient(mc->OlympianCastPoseClient.gateCradleFrames());
  try{
   if(third){camera(c,CameraType.THIRD_PERSON_FRONT);c.runOnClient(mc->mc.options.fov().set(66));c.waitTicks(1);}else camera(c,CameraType.FIRST_PERSON);
   stationLabel(s,third?"DEPARTURE B - AMBER":"DEPARTURE A - BLUE",null);
   for(int i=0;i<4;i++)movie.frame(c,s);
   realGateKey(c);
   for(int i=0;i<24&&!pending(s);i++)movie.frame(c,s);
   check(pending(s),"Live H gate opening rejected "+name);GlobalPos gate=destination(s);
   Vec3 landing=Vec3.atBottomCenterOf(gate.pos());
   check(landing.distanceTo(toMarker)<4,"Gate missed visible destination station: "+landing+" expected "+toMarker);
   while(age(s)>=0&&age(s)<ApeironSpatialGate.OPEN_TICKS+6&&movie.index<36)movie.frame(c,s);
   if(third){
    check(c.computeOnClient(mc->OlympianCastPoseClient.gateCradleFrames())>cradleBefore,"Actual third-person front did not render orb between palms");
    restorePlayerCamera(c,s,cameraId,CameraType.THIRD_PERSON_BACK);cameraId=-1;movie.frame(c,s);
   }
   c.getInput().holdKey(o->o.keyUp);
   try{for(int i=0;i<40;i++){
    movie.frame(c,s);
    if(!pending(s)&&c.computeOnClient(mc->mc.player!=null&&mc.player.position().distanceToSqr(landing)<9))break;
   }}finally{c.getInput().releaseKey(o->o.keyUp);}
   Vec3 arrival=pos(s);check(!pending(s)&&arrival.distanceToSqr(landing)<16,"Live gate traversal failed "+name);
   double traveled=before.distanceTo(landing);check(traveled>=38&&traveled<=46,"Landmark gate range invalid "+name);
   check(arrival.distanceTo(toMarker)<4,"Arrival not on contrasting station "+name);
   movie.frame(c,s); // Preserve native production distance overlay immediately after crossing.
   camera(c,CameraType.THIRD_PERSON_FRONT);for(int i=0;i<7;i++)movie.frame(c,s);
   camera(c,third?CameraType.THIRD_PERSON_BACK:CameraType.FIRST_PERSON);
   stationLabel(s,third?"ARRIVAL A - BLUE":"ARRIVAL B - AMBER",before);
   for(int i=0;i<5;i++)movie.frame(c,s);
   check(movie.maxServerStep>=30,"No authoritative teleport jump in film: "+movie.maxServerStep);
   try{Files.write(movie.folder.resolve("transfer-proof.txt"),List.of(
    "Server-confirmed departure: "+before+" marker "+fromMarker,
    "Server-selected gate destination: "+landing+" marker "+toMarker,
    "Server-confirmed arrival: "+arrival,
    String.format(Locale.ROOT,"Selected distance %.3f blocks; actual origin-to-arrival %.3f blocks; largest sampled server step %.3f blocks at frame %d",traveled,before.distanceTo(arrival),movie.maxServerStep,movie.jumpFrame),
    String.format(Locale.ROOT,"Departure marker error %.3f; arrival marker error %.3f",before.distanceTo(fromMarker),arrival.distanceTo(toMarker)),
    "All footage is native live Minecraft; H and movement keys, no tick freeze or synthetic frames."
   ));}catch(Exception e){throw new RuntimeException(e);}
   System.out.printf(Locale.ROOT,"GATE LIVE FILM PASS %s frames=%d traveled=%.3f actual=%.3f jump=%.3f jumpFrame=%d departureMarkerDistance=%.3f arrivalMarkerDistance=%.3f%n",name,movie.index,traveled,before.distanceTo(arrival),movie.maxServerStep,movie.jumpFrame,before.distanceTo(fromMarker),arrival.distanceTo(toMarker));
  }finally{if(cameraId>=0)restorePlayerCamera(c,s,cameraId,CameraType.FIRST_PERSON);movie.finish();}
 }
 static void filmRealmWalk(ClientGameTestContext c,TestServerContext s,Path root,GlobalPos gate,String suffix,Film movie){
  Vec3 landing=Vec3.atBottomCenterOf(gate.pos());
  for(int k=0;k<30&&age(s)>=0&&age(s)<ApeironSpatialGate.OPEN_TICKS+4;k++)movie.frame(c,s);
  c.getInput().holdKey(o->o.keyUp);
  try{for(int i=0;i<48;i++){
   movie.frame(c,s);
   if(c.computeOnClient(mc->mc.player!=null&&mc.level!=null&&mc.level.dimension().equals(gate.dimension())&&mc.player.position().distanceToSqr(landing)<9))break;
  }}finally{c.getInput().releaseKey(o->o.keyUp);}
  stableRealm(c,s);check(!pending(s)&&pos(s).distanceToSqr(landing)<16,"Filmed realm traversal failed "+suffix);
  for(int i=0;i<10;i++)movie.frame(c,s);
  System.out.println("REALM LIVE FILM PASS "+suffix+" frames="+movie.index+" destination="+gate);
 } static GlobalPos realm(ClientGameTestContext c,TestServerContext s,Path root,String label,ResourceKey<Level> target,String suffix){
  stableRealm(c,s);
  System.out.println("REALM INPUT "+suffix+" "+c.computeOnClient(mc->"pos="+mc.player.position()+" dim="+mc.level.dimension()+" held="+OlympianWeapons.kind(mc.player.getMainHandItem())+" screen="+mc.gui.screen()+" canSend="+ClientPlayNetworking.canSend(ApeironSpatialGate.Input.TYPE)+" shift="+mc.options.keyShift.isDown()));
  for(int retry=0;retry<3&&!c.computeOnClient(mc->mc.gui.screen() instanceof ApeironSpatialGateClient.RealmScreen);retry++){
   if(retry>0)stableRealm(c,s);
   c.getInput().holdKey(o->o.keyShift);
   try{c.waitTicks(3);key(c);for(int j=0;j<10&&!c.computeOnClient(mc->mc.gui.screen() instanceof ApeironSpatialGateClient.RealmScreen);j++)c.waitTicks(2);}
   finally{c.getInput().releaseKey(o->o.keyShift);}
   c.waitTicks(2);
  }
  check(c.computeOnClient(mc->mc.gui.screen() instanceof ApeironSpatialGateClient.RealmScreen),
   "Shift+H selector failed in "+suffix+" client="+c.computeOnClient(mc->"screen="+mc.gui.screen()+" held="+OlympianWeapons.kind(mc.player.getMainHandItem())+" shift="+mc.options.keyShift.isDown()+" dimension="+mc.level.dimension()));
  shot(c,root.resolve("realm-menu-"+suffix+".png"));
  boolean filmed=Boolean.getBoolean("everterra.spatialGateFilm");Film movie=filmed?new Film(root,"realm-"+suffix):null;
  if(movie!=null)for(int i=0;i<3;i++)movie.frame(c,s);
  c.runOnClient(mc->{var screen=mc.gui.screen();Button b=screen.children().stream().filter(x->x instanceof Button)
   .map(x->(Button)x).filter(x->x.getMessage().getString().equals(label)).findFirst().orElseThrow();b.onPress(new MouseButtonInfo(0,0));});
  // Chunk-generation during canonical realm landing may take longer than a client tick.
  for(int i=0;i<40&&!pending(s);i++){if(movie!=null)movie.frame(c,s);else c.waitTicks(3);}
  GlobalPos gate=destination(s);check(gate.dimension().equals(target),"Wrong realm target");
  if(movie!=null){
   try{filmRealmWalk(c,s,root,gate,suffix,movie);}finally{movie.finish();}
  }else {
   c.waitTicks(13);shot(c,root.resolve("realm-gate-"+suffix+".png"));
   walk(c,s,gate,true);
  }
  shot(c,root.resolve("realm-arrival-"+suffix+".png"));
  String landing=s.computeOnServer(sv->{var p=sv.getPlayerList().getPlayers().getFirst();var l=p.level();BlockPos q=gate.pos();return "safe="+ApeironSpatialGate.safe(l,p,q)+" feet="+l.getBlockState(q)+" head="+l.getBlockState(q.above())+" floor="+l.getBlockState(q.below())+" player="+p.position();});
  System.out.println("REALM LANDING "+suffix+" destination="+gate+" "+landing);
  check(landing.startsWith("safe=true"),"Unsafe realm landing: "+gate+" "+landing);
  if(target.equals(Level.END)){double x=gate.pos().getX()+.5,z=gate.pos().getZ()+.5;check(x*x+z*z>14*14,"End gate chose reserved exit fountain area");
   String biome=s.computeOnServer(sv->sv.getPlayerList().getPlayers().getFirst().level().getBiome(gate.pos()).unwrapKey().orElseThrow().identifier().toString());
   check(Set.of("minecraft:the_end","minecraft:end_highlands","minecraft:end_midlands","minecraft:end_barrens","minecraft:small_end_islands").contains(biome),"End arrival was not a registered End biome: "+biome);
   System.out.println("RANDOM END BIOME PASS "+biome+" at "+gate.pos());}
  if(target.equals(Level.NETHER)){
   String biome=s.computeOnServer(sv->sv.getPlayerList().getPlayers().getFirst().level().getBiome(gate.pos()).unwrapKey().orElseThrow().identifier().toString());
   check(Set.of("minecraft:nether_wastes","minecraft:crimson_forest","minecraft:warped_forest","minecraft:soul_sand_valley","minecraft:basalt_deltas").contains(biome),"Nether arrival was not a registered Nether biome: "+biome);
   check(gate.pos().getY()>=8&&gate.pos().getY()<=118,"Nether roof or unsafe altitude");
   System.out.println("RANDOM NETHER BIOME PASS "+biome+" at "+gate.pos());
  }
  System.out.println("APEIRON REALM PASS "+suffix+" destination="+gate);return gate;
 }
 @Override public void runTest(ClientGameTestContext c){
  Path root=c.computeOnClient(mc->mc.gameDirectory.toPath());
  var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("minecraft:flat"));
  c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.enableVsync().set(false);mc.options.framerateLimit().set(40);mc.options.fov().set(85);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Spatial Gate Audit");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);c.waitTicks(12);
   server.runCommand("gamerule minecraft:spawn_mobs false");server.runCommand("gamerule minecraft:advance_time false");server.runCommand("time set 6000");
   server.runCommand("tp @p 0.5 280 -25.5 0 0");c.waitFor(mc->mc.player.getY()>270&&mc.level.hasChunk(0,0),3600);c.waitTicks(8);
   server.runCommand("fill -64 279 -64 64 279 64 minecraft:polished_deepslate");
   // The first teleport requests the chunk; gravity can already drop the player
   // under the not-yet-built platform. Place them ON the completed test floor.
   server.runCommand("tp @p 0.5 280 -25.5 0 0");
   server.computeOnServer(sv->{var p=sv.getPlayerList().getPlayers().getFirst();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(OlympianWeapons.CHAOS_ORB));p.getAbilities().flying=false;p.onUpdateAbilities();p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);return true;});
   c.waitFor(mc->OlympianWeapons.kind(mc.player.getMainHandItem())==1,200);c.waitTicks(6);
   check(server.computeOnServer(sv->{var p=sv.getPlayerList().getPlayers().getFirst();var l=p.level();return ApeironSpatialGate.safe(l,p,p.blockPosition())&&ApeironSpatialGate.safe(l,p,BlockPos.containing(p.position().add(0,0,2.8)));}),"Test fixture lacks safe floor/portal entrance: "+pos(server));
   System.out.println("GATE INPUT PREFLIGHT client="+c.computeOnClient(mc->"pos="+mc.player.position()+" kind="+OlympianWeapons.kind(mc.player.getMainHandItem())+" screen="+mc.gui.screen()+" canSend="+ClientPlayNetworking.canSend(ApeironSpatialGate.Input.TYPE))+" server="+server.computeOnServer(sv->{var p=sv.getPlayerList().getPlayers().getFirst();return "pos="+p.position()+" kind="+OlympianWeapons.kind(p.getMainHandItem())+" changing="+p.isChangingDimension()+" yaw="+p.getYRot();}));
   if(Boolean.getBoolean("everterra.spatialGateFilm")){
    Vec3[] markers=buildNearLandmarks(server);c.waitTicks(10);filmNear(c,server,root,"near-first",CameraType.FIRST_PERSON,0,markers[0],markers[1]);
    filmNear(c,server,root,"near-third",CameraType.THIRD_PERSON_FRONT,180,markers[1],markers[0]);
    camera(c,CameraType.FIRST_PERSON);stage(c,server);
    Vec3 home=pos(server);realm(c,server,root,"Nether",Level.NETHER,"nether-film");stage(c,server);
    realm(c,server,root,"Overworld",Level.OVERWORLD,"return-film");
    check(pos(server).distanceTo(home)<5,"Filmed realm missed the Overworld return");
    System.out.println("ALPHA PASS Apeiron Spatial Gate normal-tick film first/third/realm");
    return;
   }
   Vec3 first=pos(server);long before=c.computeOnClient(mc->ApeironSpatialGateClient.renderedFrames());
   long fpBefore=c.computeOnClient(mc->OlympianCastPoseClient.gateFirstPersonFrames()),tpBefore=c.computeOnClient(mc->OlympianCastPoseClient.gateThirdPersonFrames());
   server.runCommand("tick freeze");
   try{
     key(c);
     for(int i=0;i<8&&!pending(server);i++){server.runCommand("tick step 1");c.waitTicks(2);}
     if(!pending(server)){
       // A keyboard packet may not be delivered while tick-frozen; retry once
       // with the normal live clock. Do not replace the real input with a debug cast.
       server.runCommand("tick unfreeze");key(c);for(int i=0;i<12&&!pending(server);i++)c.waitTicks(2);
       server.runCommand("tick freeze");
     }
     check(pending(server),"H near opening failed after live-clock retry; server pos="+pos(server));
     int tick=age(server);
     for(int goal:new int[]{2,4,6,8,10,12,14,18}){
      if(goal>tick){server.runCommand("tick step "+(goal-tick));c.waitTicks(2);tick=age(server);}
      c.runOnClient(mc->mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));c.waitTicks(1);shot(c,root.resolve(String.format("gate-open-third-%03d.png",goal)));
      if(goal==8||goal==12){c.runOnClient(mc->mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));c.waitTicks(1);shot(c,root.resolve(String.format("gate-open-front-%03d.png",goal)));}
      c.runOnClient(mc->mc.options.setCameraType(CameraType.FIRST_PERSON));c.waitTicks(1);shot(c,root.resolve(String.format("gate-open-first-%03d.png",goal)));
     }
   }finally{server.runCommand("tick unfreeze");}
   check(c.computeOnClient(mc->ApeironSpatialGateClient.renderedFrames())>before,"No actual portal VFX rendered");
   long fpFrames=c.computeOnClient(mc->OlympianCastPoseClient.gateFirstPersonFrames())-fpBefore,tpFrames=c.computeOnClient(mc->OlympianCastPoseClient.gateThirdPersonFrames())-tpBefore;
   check(fpFrames>0&&tpFrames>0,"Two-hand cast was not rendered in both views: "+fpFrames+"/"+tpFrames);
   System.out.println("APEIRON GATE GESTURE PASS first-person="+fpFrames+" third-person="+tpFrames);
   // A replacement cast while the old opening is active must reset its age.
   check(age(server)>=12,"Opening did not mature");key(c);check(pending(server)&&age(server)<8,"Immediate replacement rejected (cooldown)");
   GlobalPos one=destination(server);walk(c,server,one,false);
   double moved=Vec3.atBottomCenterOf(one.pos()).distanceTo(first);check(moved>=10&&moved<=48,"Near range outside 10-48: "+moved);
   aim(c,server,180);Vec3 second=pos(server);key(c);GlobalPos two=destination(server);walk(c,server,two,false);
   double moved2=Vec3.atBottomCenterOf(two.pos()).distanceTo(second);check(moved2>=10&&moved2<=48,"Second near range invalid");
   System.out.println("APEIRON NEAR PASS consecutive distances "+moved+" / "+moved2);
   // Range guard: obstruction 5 blocks ahead is not a short blink.
   aim(c,server,0);server.computeOnServer(sv->{var p=sv.getPlayerList().getPlayers().getFirst();var b=p.blockPosition().offset(0,0,5);for(int dx=-1;dx<=1;dx++)for(int y=0;y<4;y++)p.level().setBlockAndUpdate(b.offset(dx,y,0),Blocks.STONE.defaultBlockState());return true;});
   key(c);check(!pending(server),"Accepted illegal short blink");
   stage(c,server);
   c.runOnClient(mc->ClientPlayNetworking.send(new ApeironSpatialGate.Input("fake:realm")));c.waitTicks(3);check(!pending(server),"Accepted unregistered realm");
   // One full round trip through both vanilla outer realms, via the actual selector.
   Vec3 return1=pos(server);GlobalPos nether1=realm(c,server,root,"Nether",Level.NETHER,"nether");stage(c,server);
   realm(c,server,root,"Overworld",Level.OVERWORLD,"nether-return");check(pos(server).distanceTo(return1)<5,"Nether return did not restore former origin");
   stage(c,server);Vec3 return2=pos(server);GlobalPos end1=realm(c,server,root,"The End",Level.END,"end");stage(c,server);
   realm(c,server,root,"Overworld",Level.OVERWORLD,"end-return");check(pos(server).distanceTo(return2)<5,"End return did not restore former origin");
   // Every entry is random even after an anchor exists, while home returns
   // still land at the exact prior Overworld staging position.
   stage(c,server);Vec3 home3=pos(server);GlobalPos nether2=realm(c,server,root,"Nether",Level.NETHER,"nether-random-repeat");check(!nether1.pos().equals(nether2.pos()),"Nether repeated exact previous destination");stage(c,server);
   realm(c,server,root,"Overworld",Level.OVERWORLD,"nether-repeat-return");check(pos(server).distanceTo(home3)<5,"Repeated Nether return missed original home");
   stage(c,server);Vec3 home4=pos(server);GlobalPos end2=realm(c,server,root,"The End",Level.END,"end-random-repeat");check(!end1.pos().equals(end2.pos()),"End repeated exact previous destination");stage(c,server);
   realm(c,server,root,"Overworld",Level.OVERWORLD,"end-repeat-return");check(pos(server).distanceTo(home4)<5,"Repeated End return missed original home");
   System.out.println("RANDOM REALM REPEAT PASS nether "+nether1.pos()+" -> "+nether2.pos()+" End "+end1.pos()+" -> "+end2.pos());
   // Spoof packet without holding Apeiron.
   server.computeOnServer(sv->{sv.getPlayerList().getPlayers().getFirst().setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);return true;});c.waitTicks(3);
   c.runOnClient(mc->ClientPlayNetworking.send(new ApeironSpatialGate.Input("")));c.waitTicks(3);check(!pending(server),"Accepted spoofed empty hand");
   System.out.println("ALPHA PASS Apeiron Spatial Gate native animation + repeated near + both realm round trips + server guards");
  }
 }
}
