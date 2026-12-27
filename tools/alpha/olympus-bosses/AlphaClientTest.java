package everterra.alpha;

import com.everterra.next.boss.OlympusBossEntity;
import com.everterra.next.worldgen.OlympusTemples;
import net.minecraft.core.BlockPos;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.phys.AABB;
import java.nio.file.*;
import java.util.concurrent.CompletableFuture;

public final class AlphaClientTest implements FabricClientGameTest {
 static void require(boolean condition,String name) { if(!condition) throw new IllegalStateException(name); }
 static void shot(ClientGameTestContext c,Path name) {
  var f=new CompletableFuture<Void>();
  c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{
    try(img){ img.writeToFile(name); f.complete(null); }
    catch(Exception e){ f.completeExceptionally(e); }
  }));
  c.waitFor(mc->f.isDone(),200); f.join();
 }
 static OlympusBossEntity clientBoss(net.minecraft.client.Minecraft mc,int id) {
  if(mc.level==null) return null;
  return mc.level.getEntity(id) instanceof OlympusBossEntity b?b:null;
 }
 static void film(ClientGameTestContext c,Path root,String name,int count){var dir=root.resolve("film").resolve(name);try{Files.createDirectories(dir);}catch(Exception e){throw new RuntimeException(e);}for(int n=0;n<count;n++){c.waitTicks(1);shot(c,dir.resolve(String.format("frame-%03d.png",n)));}}
 /** Tracking is opt-in and test-only. Keep the genuine Survival player,
  * movement keys and server simulation; aim the local camera at the boss
  * rather than allowing strafing to lose the subject out of frame. */
 static void motionFilm(ClientGameTestContext c,net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,Path root,String name,int count,int id,boolean tracking){
  if(!tracking){film(c,root,name,count);return;}
  var folder=root.resolve("film").resolve(name);try{Files.createDirectories(folder);}catch(Exception e){throw new RuntimeException(e);}
  var csv=new java.util.ArrayList<String>();csv.add("frame,serverTick,bossX,bossY,bossZ,bossYaw,playerX,playerY,playerZ,attack,attackTick,shift,discontinuity,phase");
  double[] previous=null;
  for(int n=0;n<count;n++){
   c.waitTicks(1);
   var row=server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();require(b!=null,"tracked boss");return new double[]{l.getGameTime(),b.getX(),b.getY(),b.getZ(),b.getYRot(),p.getX(),p.getY(),p.getZ(),b.attackIndex(),b.attackTick(),b.chaosShift(),b.phase()};});
   boolean jump=false;if(previous!=null){double dt=Math.max(1,row[0]-previous[0]),dist=Math.sqrt(Math.pow(row[1]-previous[1],2)+Math.pow(row[2]-previous[2],2)+Math.pow(row[3]-previous[3],2));jump=dist>Math.max(2,1.1*dt)||row[10]>0||previous[10]>0;}
   csv.add(String.format(java.util.Locale.ROOT,"%d,%.0f,%.6f,%.6f,%.6f,%.4f,%.6f,%.6f,%.6f,%.0f,%.0f,%.0f,%d,%.0f",n,row[0],row[1],row[2],row[3],row[4],row[5],row[6],row[7],row[8],row[9],row[10],jump?1:0,row[11]));previous=row;
   c.runOnClient(mc->{var p=mc.player;var b=clientBoss(mc,id);if(p==null||b==null)return;
    var d=b.position().add(0,b.getBbHeight()*.50,0).subtract(p.getEyePosition());float yaw=(float)Math.toDegrees(-Math.atan2(d.x,d.z));float pitch=(float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance()));
    p.setYRot(yaw);p.setXRot(pitch);p.yRotO=yaw;p.xRotO=pitch;
    mc.options.fov().set(d.horizontalDistance()<10?90:74);
   });
   shot(c,folder.resolve(String.format("frame-%03d.png",n)));
  }
  try{Files.write(folder.resolve("motion.csv"),csv);}catch(Exception e){throw new RuntimeException(e);}
  System.out.println("TRACKED MOTION "+name+" frames="+count+" server samples="+(csv.size()-1));
 }
 /** Fixed front-quarter camera in the actual game. Sample the anticipation,
  * contact, and follow-through every two game ticks; no interpolated footage. */
 static void castClose(ClientGameTestContext c,net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,Path dir,int id,int skill,int duration,int[] impacts,boolean chaos){
   c.runOnClient(mc->{mc.options.fov().set(60);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});c.waitTicks(1); var folder=dir.resolve("cast-close").resolve((chaos?"chaos-":"chronos-")+String.format("%02d",skill+1));try{Files.createDirectories(folder);}catch(Exception e){throw new RuntimeException(e);}
   var beats=new java.util.TreeSet<Integer>();beats.add(impacts[0]);if(impacts.length>1)beats.add(impacts[Math.min(1,impacts.length-1)]);if(skill==23||skill==6)beats.add(impacts[impacts.length-1]);
   for(int beat:beats){
    server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();var at=b.position();var d=b.attackDirection();if(d==null||d.horizontalDistanceSqr()<.001)d=new net.minecraft.world.phys.Vec3(0,0,1);else d=new net.minecraft.world.phys.Vec3(d.x,0,d.z).normalize();double distance=chaos?14.8:11.7;double side=chaos?3.8:3.3;double xx=at.x+d.x*distance+d.z*side,zz=at.z+d.z*distance-d.x*side,yy=at.y+(chaos?4.5:3.6),look=chaos?6.3:4.6;float yaw=(float)Math.toDegrees(-Math.atan2(at.x-xx,at.z-zz)),pitch=(float)-Math.toDegrees(Math.atan2(at.y+look-(yy+1.62),Math.hypot(at.x-xx,at.z-zz)));p.teleportTo(l,xx,yy,zz,java.util.Set.of(),yaw,pitch,false);return true;});c.waitTicks(2);
    var clip=folder.resolve("impact-"+beat);try{Files.createDirectories(clip);}catch(Exception e){throw new RuntimeException(e);}
    final int from=Math.max(2,beat-(chaos?18:16)),to=Math.min(duration-2,beat+14);
    int frame=0;
    for(int goal=from;goal<=to;goal+=2){
      int now=server.computeOnServer(s->((OlympusBossEntity)s.overworld().getEntity(id)).attackTick());if(goal<now)continue;if(goal>now)server.runCommand("tick step "+(goal-now));
      final int mark=goal;c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.attackIndex()==skill&&b.attackTick()>=mark;},700);c.waitTicks(2);
      shot(c,clip.resolve(String.format("frame-%04d.png",frame++)));
    }
    require(frame>=5,"actual cast close frames "+skill+" "+beat);
    System.out.println("BOSS CAST CLOSE "+(chaos?"Chaos":"Chronos")+" skill="+skill+" impact="+beat+" frames="+frame);
   }
 }
 /** Target-side in-game film of a locked falling object, with an elevated
  * three-quarter camera fixed throughout the descent and impact. */
 static void fallingClose(ClientGameTestContext c,net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,Path dir,int id,int skill,int duration,int[] impacts,boolean chaos){
   int impact=impacts[0],lockTick=chaos?com.everterra.next.boss.ChaosOriginLaw.lockTick(skill,0):com.everterra.next.boss.ChronosLaw.gearLockTick(0);
   int now=server.computeOnServer(s->((OlympusBossEntity)s.overworld().getEntity(id)).attackTick());
   if(lockTick+1>now)server.runCommand("tick step "+(lockTick+1-now));
   c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&(chaos?b.chaosTargets()[0]!=null:b.gearTargets()[0]!=null);},700);
   var target=server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();var at=chaos?b.chaosTargets()[0]:b.gearTargets()[0];var axis=b.attackDirection();if(axis==null||axis.horizontalDistanceSqr()<.001)axis=new net.minecraft.world.phys.Vec3(0,0,1);else axis=new net.minecraft.world.phys.Vec3(axis.x,0,axis.z).normalize();
     var lateral=new net.minecraft.world.phys.Vec3(axis.z,0,-axis.x);var focus=at.add(0,8,0);net.minecraft.world.phys.Vec3 camera=null;int best=Integer.MAX_VALUE;for(var direction:new net.minecraft.world.phys.Vec3[]{axis.scale(-1).add(lateral.scale(.65)),axis.scale(-1).subtract(lateral.scale(.65)),lateral,lateral.scale(-1),axis.scale(-1)}){var candidate=at.add(direction.normalize().scale(18)).add(0,9,0);if(!l.getBlockState(net.minecraft.core.BlockPos.containing(candidate.add(0,1.62,0))).isAir())continue;int cuts=0;for(int j=1;j<20;j++){var sample=candidate.add(0,1.62,0).lerp(focus,j/20.);if(!l.getBlockState(net.minecraft.core.BlockPos.containing(sample)).isAir())cuts++;}if(cuts<best){best=cuts;camera=candidate;}}require(camera!=null&&best<3,"falling camera unobstructed");double xx=camera.x,zz=camera.z,yy=camera.y;float yaw=(float)Math.toDegrees(-Math.atan2(at.x-xx,at.z-zz)),pitch=(float)-Math.toDegrees(Math.atan2(at.y+8.0-(yy+1.62),Math.hypot(at.x-xx,at.z-zz)));p.teleportTo(l,xx,yy,zz,java.util.Set.of(),yaw,pitch,false);return at;});
   c.runOnClient(mc->{mc.options.fov().set(64);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});c.waitTicks(2);
   var folder=dir.resolve("falling-close").resolve((chaos?"chaos-":"chronos-")+String.format("%02d",skill+1));try{Files.createDirectories(folder);}catch(Exception e){throw new RuntimeException(e);}
   int frame=0;
   for(int goal=lockTick+2;goal<=Math.min(duration-2,impact+12);goal+=2){
       now=server.computeOnServer(s->((OlympusBossEntity)s.overworld().getEntity(id)).attackTick());if(goal<now)continue;if(goal>now)server.runCommand("tick step "+(goal-now));
       final int mark=goal;c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.attackTick()>=mark;},700);c.waitTicks(2);
       if(goal<=impact){var same=server.computeOnServer(s->{var b=(OlympusBossEntity)s.overworld().getEntity(id);return chaos?b.chaosTargets()[0]:b.gearTargets()[0];});require(same!=null&&same.distanceToSqr(target)<.0001,"falling target changed during film");}
       shot(c,folder.resolve(String.format("frame-%04d.png",frame++)));
   }
   require(frame>=12,"falling film frames");System.out.println("FALLING CLOSE PASS "+(chaos?"Chaos":"Chronos")+" skill="+skill+" lock="+lockTick+" hit="+impact+" frames="+frame+" immutableTarget="+target);
 }
 /** Normal game clock, no tick freeze/step. An independent invisible
  * camera entity films the whole arm choreography; player remains a target. */
 static void liveCastMotion(ClientGameTestContext c,net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server,Path dir,int id,int skill,boolean chaos){
   var folder=dir.resolve("live-cast").resolve((chaos?"chaos-":"chronos-")+String.format("%02d",skill+1));try{Files.createDirectories(folder);}catch(Exception e){throw new RuntimeException(e);}
   var info=server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();
      var at=b.position();var axis=p.position().subtract(at).multiply(1,0,1).normalize();if(axis.horizontalDistanceSqr()<.001)axis=new net.minecraft.world.phys.Vec3(0,0,1);
      var camera=l.getEntity(0);var arm=net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(l,net.minecraft.world.entity.EntitySpawnReason.COMMAND);require(arm!=null,"live camera marker");
      var side=new net.minecraft.world.phys.Vec3(axis.z,0,-axis.x);double dist=chaos?14.5:12.5;var cameraAt=at.add(axis.scale(dist)).add(side.scale(5.0)).add(0,chaos?5.0:3.8,0);
      float yaw=(float)Math.toDegrees(-Math.atan2(at.x-cameraAt.x,at.z-cameraAt.z)),pitch=(float)-Math.toDegrees(Math.atan2(at.y+(chaos?6.2:4.5)-(cameraAt.y+1.0),Math.hypot(at.x-cameraAt.x,at.z-cameraAt.z)));
      arm.setInvisible(true);arm.setNoGravity(true);arm.setPos(cameraAt.x,cameraAt.y,cameraAt.z);arm.setYRot(yaw);arm.setYHeadRot(yaw);arm.setYBodyRot(yaw);arm.setXRot(pitch);require(l.addFreshEntity(arm),"live camera spawn");return new double[]{arm.getId(),yaw,pitch};
   });
   int device=(int)info[0];c.waitFor(mc->mc.level.getEntity(device)!=null,160);c.runOnClient(mc->{var camera=mc.level.getEntity(device);camera.setYRot((float)info[1]);if(camera instanceof net.minecraft.world.entity.LivingEntity living){living.setYHeadRot((float)info[1]);living.setYBodyRot((float)info[1]);}camera.setXRot((float)info[2]);camera.yRotO=(float)info[1];camera.xRotO=(float)info[2];mc.setCameraEntity(camera);mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set(59);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});c.waitTicks(2);
   java.util.ArrayList<String> times=new java.util.ArrayList<>();
   try {
     // Start the real cast under the normal server clock, without a freeze.
     boolean cast=server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);return b.debugCast(l.players().getFirst(),skill);});require(cast,"live cast start "+skill);
     c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.isCasting()&&b.attackIndex()==skill;},300);
     int max=c.computeOnClient(mc->clientBoss(mc,id).attackDuration());
     int frame=0,last=-1,unique=0;long stamp=System.nanoTime();
     while(frame<max){
       int tick=c.computeOnClient(mc->{var b=clientBoss(mc,id);return b!=null&&b.isCasting()&&b.attackIndex()==skill?b.attackTick():-1;});if(tick<0)break;
       if(tick!=last){unique++;last=tick;}
       times.add(frame+","+tick+","+((System.nanoTime()-stamp)/1000000));
       shot(c,folder.resolve(String.format("frame-%04d.png",frame++)));c.waitTicks(1);
       if(tick>=max-1)break;
     }
     require(frame>=18&&unique>=15,"live movement must advance server ticks, frames="+frame+" unique="+unique);
     try{Files.write(folder.resolve("timeline.csv"),times);}catch(Exception e){throw new RuntimeException(e);}
     System.out.println("LIVE CAST PASS "+(chaos?"Chaos":"Chronos")+" skill="+skill+" frames="+frame+" uniqueServerTicks="+unique+" last="+last+" no tick freeze/step");
   }finally{
     c.runOnClient(mc->mc.setCameraEntity(mc.player));server.computeOnServer(s->{var camera=s.overworld().getEntity(device);if(camera!=null)camera.discard();return true;});
   }
   c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&!b.isCasting();},950);
 }
 static net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext openArenaReplay(ClientGameTestContext c,String name){
  c.runOnClient(mc->mc.createWorldOpenFlows().openWorld(name,()->{}));
  c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null,3600);
  var context=new net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext(){
   public void runCommand(String command){computeOnServer(s->{s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),command);return true;});}
   public <E extends Throwable> void runOnServer(org.apache.commons.lang3.function.FailableConsumer<net.minecraft.server.MinecraftServer,E> work)throws E{computeOnServer(s->{work.accept(s);return true;});}
   public <T,E extends Throwable>T computeOnServer(org.apache.commons.lang3.function.FailableFunction<net.minecraft.server.MinecraftServer,T,E> fun)throws E{
    var f=new java.util.concurrent.CompletableFuture<T>();c.runOnClient(mc->{var s=mc.getSingleplayerServer();s.execute(()->{try{f.complete(fun.apply(s));}catch(Throwable t){f.completeExceptionally(t);}});});c.waitFor(mc->f.isDone(),2400);return f.join();
   }
   public int waitFor(java.util.function.Predicate<net.minecraft.server.MinecraftServer> pred){return waitFor(pred,2400);}
   public int waitFor(java.util.function.Predicate<net.minecraft.server.MinecraftServer> pred,int ticks){for(int n=0;n<ticks;n++){if(computeOnServer(s->pred.test(s)))return n;c.waitTicks(1);}throw new IllegalStateException("replay wait expired");}
  };
  return new net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext(){
   public net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave getWorldSave(){throw new UnsupportedOperationException("isolated existing world copy");}
   public net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection getConnection(){throw new UnsupportedOperationException("local replay");}
   public net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext getServer(){return context;}
   public void close(){var closing=c.computeOnClient(mc->mc.getSingleplayerServer());c.runOnClient(mc->mc.disconnect(new net.minecraft.client.gui.screens.TitleScreen(),false));c.waitFor(mc->closing.isStopped()&&mc.getSingleplayerServer()==null,600);c.waitTicks(6);}
  };
 }
 public void runTest(ClientGameTestContext c) {
  boolean quick=Boolean.getBoolean("everterra.alpha.bossVisualQuick");boolean filming=Boolean.getBoolean("everterra.alpha.bossMotionFilm");boolean motionOnly=Boolean.getBoolean("everterra.alpha.bossMotionOnly");boolean tracking=motionOnly&&Boolean.getBoolean("everterra.alpha.bossTrackMotion");boolean castMotion=Boolean.getBoolean("everterra.alpha.bossCastMotion");boolean referenceDay=Boolean.getBoolean("everterra.alpha.bossReferenceDay");boolean fallingFilm=Boolean.getBoolean("everterra.alpha.bossFallingFilm");boolean liveCast=Boolean.getBoolean("everterra.alpha.bossLiveCast");
  var dir=c.computeOnClient(mc->mc.gameDirectory.toPath());
  boolean venue=Boolean.getBoolean("everterra.alpha.bossVenueFilm");boolean highlights=Boolean.getBoolean("everterra.alpha.bossMotionHighlights");boolean wideOnly=Boolean.getBoolean("everterra.alpha.bossFilmWideOnly");boolean qualityOnly=Boolean.getBoolean("everterra.alpha.bossFilmQualityPass");boolean clockworkFilm=Boolean.getBoolean("everterra.alpha.clockworkFilm");boolean prismaticReview=Boolean.getBoolean("everterra.alpha.prismaticReview");boolean chaosOriginReview=Boolean.getBoolean("everterra.alpha.chaosOriginReview");boolean chaosOriginFilm=Boolean.getBoolean("everterra.alpha.chaosOriginFilm");boolean bossSoundAudit=Boolean.getBoolean("everterra.alpha.bossSoundAudit");boolean showcaseOnly=wideOnly||qualityOnly||clockworkFilm||prismaticReview||chaosOriginReview||bossSoundAudit;
  var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse(venue?"everterra_next:everterra":"minecraft:flat"));
  c.runOnClient(mc->{
    mc.options.renderDistance().set(5); mc.options.simulationDistance().set(5);
    mc.options.framerateLimit().set(45); mc.options.enableVsync().set(false);
    mc.options.fov().set(referenceDay?60:74); if(referenceDay&&!mc.gui.hud.isHidden())mc.gui.hud.toggle(); mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
    mc.options.setCameraType(CameraType.FIRST_PERSON);
  });
  try(var world=Boolean.getBoolean("everterra.alpha.bossArenaReplay")?openArenaReplay(c,"ArenaFilm"):c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{
    s.setName("Olympus Boss Client Integration Audit"); s.setSeed("42"); s.setGameMode(SelectedGameMode.CREATIVE);
    s.setAllowCommands(true); s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());
  }).create()) {
   var server=world.getServer();
   c.waitFor(mc->mc.player!=null&&mc.level!=null,3600); c.waitTicks(40);
   server.runCommand("gamerule minecraft:spawn_mobs false");
   server.runCommand("weather clear 100000"); server.runCommand("time set 6000");
   if(!venue){server.runCommand("fill -40 109 -40 40 109 40 minecraft:polished_deepslate");
   server.runCommand("fill -32 109 -32 32 109 32 minecraft:chiseled_deepslate");
   server.runCommand("fill -28 109 -28 28 109 28 minecraft:polished_deepslate");
   for(int i=-24;i<=24;i+=12) {
    server.runCommand("fill "+i+" 109 -25 "+i+" 109 25 minecraft:cut_copper");
    server.runCommand("fill -25 109 "+i+" 25 109 "+i+" minecraft:cut_copper");
   }
   server.runCommand("tp @p 0.5 110 -10.5 0 0"); c.waitTicks(12);}
   String only=System.getProperty("everterra.alpha.bossFilmOnly","both");
   boolean chronosAudit=Boolean.getBoolean("everterra.alpha.chronosAudit");boolean timeAudit=Boolean.getBoolean("everterra.alpha.timeAudit");
   boolean[] bossesToTest=only.equals("chaos")?new boolean[]{true}:only.equals("cronus")||only.equals("chronos")?new boolean[]{false}:new boolean[]{false,true};
   for(boolean chaos:bossesToTest) {
    String key=chaos?"chaos":chronosAudit||timeAudit?"chronos":"cronus";
    long initialGeometry=c.computeOnClient(mc->com.everterra.next.client.OlympusBossRenderer.geometryFrames());
    server.runCommand("time set "+(referenceDay?6000:chaos?13000:6000));
    final int floorY;
    if(venue){
     var site=server.computeOnServer(s->{var site0=OlympusTemples.nearest(s.overworld(),new BlockPos(0,100,0),chaos?5:6,131072);require(site0!=null,"real generated boss temple site");return new BlockPos(site0.x(),site0.y(),site0.z());});
     floorY=site.getY()+1;
     server.runCommand("gamemode spectator @p");
     server.runCommand("tp @p "+(site.getX()+34.5)+" "+(floorY+29)+" "+(site.getZ()-36.5)+" 43 28");
     c.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-(site.getX()+34.5))<2&&mc.level.hasChunk(site.getX()>>4,site.getZ()>>4),3600);c.waitTicks(90);
     shot(c,dir.resolve(key+"-actual-temple-overview.png"));
     if(chronosAudit&&!chaos){
      // Test-only camera: view the new actual naturally generated statue, then
      // the exact Mythic item in both first and third person.
      server.runCommand("tp @p "+(site.getX()+.5)+" "+(site.getY()+9.0)+" "+(site.getZ()-20.5)+" 180 0");
      c.waitTicks(35);
      server.computeOnServer(s->{var l=s.overworld();var chestPos=new BlockPos(site.getX()-12,site.getY()+1,site.getZ()-35);
       var chest=l.getBlockEntity(chestPos);require(chest instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity,"Chronos temple chest block");
       var loot=(net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity)chest;
       require(com.everterra.next.worldgen.PenglaiLoot.key("olympus_chronos").equals(loot.getLootTable()),"Chronos chest loot table");
       int hearts=0;for(int i=0;i<loot.getContainerSize();i++){var item=loot.getItem(i);if(item.is(com.everterra.next.mining.OlympianMaterials.TITAN_HEART))hearts+=item.getCount();}
       require(hearts==1,"Chronal Heart missing from generated chest "+hearts);
       for(int dx=-5;dx<=5;dx++)for(int dy=5;dy<=14;dy++){
        var at=new BlockPos(site.getX()+dx,site.getY()+dy,site.getZ()-35);var state=l.getBlockState(at);
        require(state.isAir()||state.is(com.everterra.next.mining.OlympianStatues.block(com.everterra.next.mining.OlympianStatues.God.CHRONOS)),"Chronos statue blocked by shrine wall "+at);}
       System.out.println("CHRONOS SHRINE AND LOOT PASS: 110 unobstructed front cells, Chronal Heart in natural chest");
       return true;});
      shot(c,dir.resolve("chronos-actual-statue.png"));
      server.runCommand("gamemode creative @p");
      server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.getAbilities().flying=true;p.onUpdateAbilities();p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(com.everterra.next.mining.OlympianWeapons.CHRONOS_SCYTHE));return true;});
      c.waitTicks(12);shot(c,dir.resolve("chronos-scythe-first-person.png"));
      c.runOnClient(mc->mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));c.waitTicks(10);shot(c,dir.resolve("chronos-scythe-third-person.png"));
      c.runOnClient(mc->mc.options.setCameraType(CameraType.FIRST_PERSON));
      server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,net.minecraft.world.item.ItemStack.EMPTY);p.getAbilities().flying=false;p.onUpdateAbilities();return true;});
     }

     server.runCommand("gamemode creative @p");server.runCommand("tp @p "+(site.getX()+.5)+" "+floorY+" "+(site.getZ()-22.5)+" 0 0");
     c.waitTicks(8);System.out.println("BOSS FILM REAL ARENA "+key+" "+site);
    }else{floorY=110;server.runCommand("tp @p 0.5 110 -10.5 0 0");}
    c.waitTicks(5);
    server.runCommand("execute as @p at @s run everterra boss test "+key);
    int id=server.computeOnServer(s->{
     var l=s.overworld(); var p=l.players().getFirst();
     var bosses=l.getEntitiesOfClass(OlympusBossEntity.class,p.getBoundingBox().inflate(64),b->b.isAlive()&&b.isChaos()==chaos);
     require(bosses.size()==1,"one actual "+key+" entity, got "+bosses.size());
     var b=bosses.getFirst();require(b.effectiveMaxHealth()>= (chaos?2300:1500),"expected large boss health");
     System.out.println("BOSS ENTITY "+key+" id="+b.getId()+" health="+b.effectiveHealth()+" position="+b.position());
     return b.getId();
    });
    c.waitFor(mc->clientBoss(mc,id)!=null,200);
    server.computeOnServer(s->{
      var l=s.overworld(); var b=(OlympusBossEntity)l.getEntity(id); var p=l.players().getFirst();
      p.teleportTo(l,b.getX(),floorY,b.getZ()-16,java.util.Set.of(),0f,-5f,false);return true;
    });
    c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.introTicks()>0;},100);
    int intro=c.computeOnClient(mc->clientBoss(mc,id).introDuration());
    require(intro>50,"substantial ritual intro timeline"); 
    for(int stage=1;stage<=3;stage++){final int remaining=(4-stage)*intro/4;
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.introTicks()<=remaining;},intro+60);
      shot(c,dir.resolve(key+"-intro-stage-"+stage+".png"));
    }
    c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.introTicks()==0;},intro+60);
    System.out.println("BOSS INTRO PASS "+key+" duration="+intro);
    c.waitTicks(12);shot(c,dir.resolve(key+"-01-idle.png"));
    server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();p.teleportTo(l,b.getX(),floorY,b.getZ()-(chaos?11:8.5),java.util.Set.of(),0f,-10f,false);return true;});c.waitTicks(8);shot(c,dir.resolve(key+"-02-portrait.png"));
    server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();p.teleportTo(l,b.getX(),floorY,b.getZ()-16,java.util.Set.of(),0f,-5f,false);return true;});c.waitTicks(8);
    require(c.computeOnClient(mc->com.everterra.next.client.OlympusBossRenderer.geometryFrames())>initialGeometry,"real render callback "+key);
    if(!showcaseOnly){
    // Real autonomous movement, with a living survival target outside attack range.
    var initialPos=server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();
      p.teleportTo(l,b.getX(),floorY,b.getZ()+(venue?30:-30),java.util.Set.of(),venue?180f:0f,-3f,false);
      p.resetFallDistance();p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(40);p.setHealth(p.getMaxHealth());
      p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE,200,4,false,false));
      return b.position();
    });
    if(tracking)server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION,20000,0,false,false));return true;});
    c.waitTicks(20);c.getInput().holdKey(options->options.keyRight);try{if(filming)motionFilm(c,server,dir,key+"-01-chase",18,id,tracking);else c.waitTicks(18);}finally{c.getInput().releaseKey(options->options.keyRight);}shot(c,dir.resolve(key+"-chase.png"));if(filming)motionFilm(c,server,dir,key+"-02-follow",30,id,tracking);else c.waitTicks(35);
    server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();
      double moved=b.position().subtract(initialPos).horizontalDistance();
      require(moved>1.0,"actual autonomous boss pursuit "+key+" moved "+moved);
      require(venue?b.getZ()>initialPos.z+.4:b.getZ()<initialPos.z-.4,"boss moved toward player "+key);
      System.out.println("BOSS CHASE PASS "+key+" moved="+moved+" start="+initialPos+" end="+b.position());
      p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.removeEffect(net.minecraft.world.effect.MobEffects.RESISTANCE);
      var home=b.home();b.setPos(home.getX()+.5,home.getY(),home.getZ()+.5);b.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
      p.teleportTo(l,b.getX(),floorY,b.getZ()-16,java.util.Set.of(),0f,-5f,false);return true;
    });
    c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&!b.isCasting();},350);
    if(filming){
      server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();
        p.teleportTo(l,b.getX()+6,floorY,b.getZ()-10,java.util.Set.of(),30f,-8f,false);
        p.resetFallDistance();p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.setHealth(p.getMaxHealth());p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE,200,4,false,false));return true;});
      c.waitTicks(5);c.getInput().holdKey(options->options.keyRight);try{motionFilm(c,server,dir,key+"-03-close-combat-motion",35,id,tracking);}finally{c.getInput().releaseKey(options->options.keyRight);}
      server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.removeEffect(net.minecraft.world.effect.MobEffects.RESISTANCE);var home=b.home();b.setPos(home.getX()+.5,home.getY(),home.getZ()+.5);b.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.teleportTo(l,b.getX(),floorY,b.getZ()-16,java.util.Set.of(),0f,-5f,false);return true;});
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&!b.isCasting();},350);
    }
    if(motionOnly&&chaos){
      var start=server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();b.debugPhase(3);var at=b.position();p.teleportTo(l,at.x,floorY,at.z+27,java.util.Set.of(),180f,-5f,false);p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);p.setHealth(p.getMaxHealth());p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE,250,4,false,false));return at;});
      c.runOnClient(mc->mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));c.waitTicks(15);c.getInput().holdKey(options->options.keyLeft);try{motionFilm(c,server,dir,"chaos-phase3-natural-motion",48,id,tracking);}finally{c.getInput().releaseKey(options->options.keyLeft);}
      var end=server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.removeEffect(net.minecraft.world.effect.MobEffects.RESISTANCE);return b.position();});
      require(end.distanceTo(start)>.5,"Phase 3 motion actual movement "+start+" -> "+end);if(tracking)server.computeOnServer(s->{s.overworld().players().getFirst().removeEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION);return true;});
      System.out.println("ALPHA PASS olympus-bosses natural pursuit phase1 and phase3 native motion film");return;
    }
    int phases=4;
    for(int i=2;i<=phases;i++) {
      final int ph=i;
      server.computeOnServer(s->{var b=(OlympusBossEntity)s.overworld().getEntity(id);float[] ratios=chaos?new float[]{1,.74f,.49f,.24f}:new float[]{1,.74f,.44f,.17f};b.debugEffectiveHealth(b.effectiveMaxHealth()*ratios[ph-1]);return true;});
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.phase()>=ph&&b.transitionTicks()>0;},200);
      c.waitTicks(8); shot(c,dir.resolve(key+"-phase-"+i+".png"));
      c.waitTicks(70);
      System.out.println("BOSS PHASE PASS "+key+" "+i);
    }
    }else{server.computeOnServer(s->{var b=(OlympusBossEntity)s.overworld().getEntity(id);b.debugPhase(4);return true;});c.waitTicks(5);}
    if(chaosOriginReview){
     server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);b.debugPhase(1);var p=l.players().getFirst();var at=b.position();double angle=Math.toRadians(b.getYRot());double x=at.x-13*Math.sin(angle),y=at.y+3.7,z=at.z+13*Math.cos(angle);
      float yaw=(float)Math.toDegrees(-Math.atan2(at.x-x,at.z-z)),pitch=(float)-Math.toDegrees(Math.atan2(at.y+6-y,Math.hypot(at.x-x,at.z-z)));p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(l,x,y,z,java.util.Set.of(),yaw,pitch,false);return true;});
     c.waitTicks(10);shot(c,dir.resolve("chaos-origin-form-1.png"));
     for(int ph=2;ph<=4;ph++){final int phase=ph;server.computeOnServer(s->{var b=(OlympusBossEntity)s.overworld().getEntity(id);float[] ratio={1,.74f,.49f,.24f};b.debugEffectiveHealth(b.effectiveMaxHealth()*ratio[phase-1]);return true;});
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.phase()==phase&&b.transitionTicks()>0;},220);c.waitTicks(12);shot(c,dir.resolve("chaos-origin-transform-"+ph+".png"));c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.phase()==phase&&b.transitionTicks()==0;},160);shot(c,dir.resolve("chaos-origin-form-"+ph+".png"));
      System.out.println("CHAOS ORIGIN PHASE PASS "+phase);
     }
    }
    int[] enabled=c.computeOnClient(mc->clientBoss(mc,id).activeSkillIndices());require(enabled.length==(chaos?24:10),"expected 24 Chaos / 10 Chronos gameplay skills "+key);
    for(int a:(bossSoundAudit?(chaos?new int[]{0,7,17,23}:new int[]{1,3,6}):chaosOriginReview?(liveCast?new int[]{0,1,7,17,23}:castMotion?(fallingFilm?new int[]{0,1,7,12,23}:new int[]{0,7,12,23}):quick?new int[]{0,7,12,23}:chaosOriginFilm?java.util.Arrays.stream(enabled).filter(x->x>=Integer.getInteger("everterra.alpha.chaosFilmStart",0)&&x<Integer.getInteger("everterra.alpha.chaosFilmEnd",24)).toArray():enabled):prismaticReview?(liveCast?new int[]{1,3,6,9}:castMotion?new int[]{1,3,6,9}:new int[]{1,2,3,4,5,6,7,8,9}):clockworkFilm?new int[]{1}:qualityOnly?(chaos?enabled:new int[]{6,7,8}):wideOnly?new int[]{6,7,8}:quick?new int[]{0}:enabled)) {
     final int skill=a; boolean actor=(clockworkFilm&&!chaos&&skill==1)||(!timeAudit&&!chaos&&(skill==3||skill==4||skill==5))||(!chaosOriginReview&&chaos&&(skill==1||skill==4));
     long beforeCue=c.computeOnClient(mc->com.everterra.next.client.OlympusBossRenderer.cueFrames());
     // Position the camera anew so movement from an earlier skill cannot hide the next.
     server.computeOnServer(s->{
      var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);require(b!=null&&b.isAlive(),"boss survives audit");
      var p=l.players().getFirst();
      var home=b.home(); if(chaosOriginReview||bossSoundAudit&&chaos)b.debugPhase(com.everterra.next.boss.ChaosOriginLaw.get(skill).phase()); b.setPos(home.getX()+.5,home.getY(),home.getZ()+.5);b.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
      if(actor){p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);p.setHealth(100);p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE,200,3,false,false));if(chaos&&skill==1)p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.STRENGTH,180,1));}
      if(showcaseOnly&&venue&&skill>=6){b.setPos(home.getX()+6.5,floorY,home.getZ()+12.5);p.teleportTo(l,home.getX()-6.5,floorY,home.getZ()+12.5,java.util.Set.of(),-90f,-5f,false);}else p.teleportTo(l,b.getX(),floorY,b.getZ()-(actor?8:16),java.util.Set.of(),0f,-5f,false);p.resetFallDistance();p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);return true;
     });
     c.waitTicks(5);
     if(bossSoundAudit){
       var stages=new String[]{"cast","impact","after"};long[] before=new long[stages.length];
       for(int j=0;j<stages.length;j++)before[j]=com.everterra.next.boss.BossEncounterSounds.playCount(chaos,skill,stages[j]);
       boolean started=server.computeOnServer(s->{var l=s.overworld();return ((OlympusBossEntity)l.getEntity(id)).debugCast(l.players().getFirst(),skill);});require(started,"audio real skill start "+skill);
       c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.attackIndex()==skill&&b.isCasting();},240);
       int duration=c.computeOnClient(mc->clientBoss(mc,id).attackDuration());
       c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&(!b.isCasting()||b.attackIndex()!=skill);},duration+250);
       long[] d=new long[stages.length];for(int j=0;j<stages.length;j++)d[j]=com.everterra.next.boss.BossEncounterSounds.playCount(chaos,skill,stages[j])-before[j];
       require(d[0]==1&&d[1]>0&&d[2]==1,"actual audio cast/impact/after "+key+" #"+skill+" "+java.util.Arrays.toString(d));
       System.out.println("BOSS SOUND PASS "+key+" skill="+skill+" cast/impact/after="+java.util.Arrays.toString(d));continue;
     }
     if(liveCast){liveCastMotion(c,server,dir,id,skill,chaos);require(c.computeOnClient(mc->com.everterra.next.client.OlympusBossRenderer.cueFrames())>beforeCue,"live cast geometry");continue;}
     if(clockworkFilm||prismaticReview||chaosOriginReview)server.runCommand("tick freeze");
     if(!timeAudit&&!chaos&&skill==5){server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();require(b.debugCast(p,skill),"force guard skill");b.hurtServer(l,l.damageSources().playerAttack(p),25);return true;});}else server.runCommand("execute as @p at @s run everterra boss cast "+a);
     if(clockworkFilm||prismaticReview||chaosOriginReview)server.runCommand("tick step 1");
     c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.attackIndex()==skill&&b.isCasting();},120);
     int duration=c.computeOnClient(mc->clientBoss(mc,id).attackDuration());
     int windup=c.computeOnClient(mc->clientBoss(mc,id).windupTicks());
     int active=c.computeOnClient(mc->clientBoss(mc,id).activeTicks());
     require(duration>=windup+active&&windup>0&&active>0,"valid telegraph timeline "+key+" "+a+" ("+duration+","+windup+","+active+")");
     if(chaosOriginReview){
      var spec=com.everterra.next.boss.ChaosOriginLaw.get(skill);
      try{
       server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();var focus=b.attackOrigin().lerp(b.attackTarget(),.40);
        boolean wide=skill%6==5||skill==3||skill==12||skill==18||skill==22;
        double x=focus.x+(wide?26:20),z=focus.z+(wide?25:22),y=focus.y+(wide?19:10),look=wide?7:8;
        float yaw=(float)Math.toDegrees(-Math.atan2(focus.x-x,focus.z-z)),pitch=(float)-Math.toDegrees(Math.atan2(focus.y+look-y,Math.hypot(focus.x-x,focus.z-z)));
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(l,x,y,z,java.util.Set.of(),yaw,pitch,false);return true;});
       var times=spec.impacts();var checkpoints=new java.util.TreeSet<Integer>();checkpoints.add(Math.max(8,times[0]/2));checkpoints.add(times[0]-3);checkpoints.add(Math.min(duration-2,times[0]+4));checkpoints.add(Math.min(duration-2,times[times.length-1]+5));
       if(fallingFilm&&(chaos&&(skill==1||skill==23)||!chaos&&skill==1)){fallingClose(c,server,dir,id,skill,duration,times,chaos);checkpoints.clear();}else if(castMotion){castClose(c,server,dir,id,skill,duration,times,chaos);checkpoints.clear();}
       else if(chaosOriginFilm){
        var footage=dir.resolve("chaos-film").resolve(String.format("%02d",skill+1));try{Files.createDirectories(footage);}catch(Exception e){throw new RuntimeException(e);}
        int frame=0;int step=skill==23?8:6;
        for(int goal=2;goal<duration-1;goal+=step){
          int now=server.computeOnServer(s->((OlympusBossEntity)s.overworld().getEntity(id)).attackTick());if(goal>now)server.runCommand("tick step "+(goal-now));
          final int mark=goal;c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.attackIndex()==skill&&b.attackTick()>=mark;},700);
          for(int view=0;view<2;view++){final int v=view;server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();var at=b.attackOrigin().lerp(b.attackTarget(),.42);boolean wide=skill%6==5||skill==3||skill==12||skill==18||skill==22;double xx=at.x+(v==0?(wide?24:18):25),zz=at.z+(v==0?(wide?24:17):25),yy=at.y+(v==0?3.5:(wide?36:29)),look=v==0?7:3;float yaw=(float)Math.toDegrees(-Math.atan2(at.x-xx,at.z-zz)),pitch=(float)-Math.toDegrees(Math.atan2(at.y+look-(yy+1.62),Math.hypot(at.x-xx,at.z-zz)));p.teleportTo(l,xx,yy,zz,java.util.Set.of(),yaw,pitch,false);return true;});c.waitTicks(2);
            shot(c,footage.resolve(String.format("view%d-%04d.png",view,frame)));
          }
          frame++;
        }
        System.out.println("CHAOS ORIGIN FILM "+skill+" duration="+duration+" step="+step+" pairedFrames="+frame);
        // After filming all ticks, do not attempt earlier frozen checkpoints.
        checkpoints.clear();
       }
       for(int goal:checkpoints){int now=server.computeOnServer(s->((OlympusBossEntity)s.overworld().getEntity(id)).attackTick());if(goal>now)server.runCommand("tick step "+(goal-now));
        c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.attackIndex()==skill&&b.attackTick()>=goal;},700);c.waitTicks(1);shot(c,dir.resolve(String.format("chaos-origin-%02d-tick-%03d.png",skill+1,goal)));}
      }finally{server.runCommand("tick unfreeze");}
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&!b.isCasting();},650);
      require(c.computeOnClient(mc->com.everterra.next.client.OlympusBossRenderer.cueFrames())>beforeCue,"Chaos origin renderer "+skill);
      System.out.println("CHAOS ORIGIN VISUAL PASS skill="+skill+" phase="+spec.phase()+(castMotion?" actual two-tick close motion":chaosOriginFilm?" full dual-angle footage":" four frame captures"));continue;
     }
     if(prismaticReview){
      // Exact server pose snapshots, not unsynchronised screenshot spam. Test-only frozen clock.
      try {
       server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();var focus=b.attackOrigin().lerp(b.attackTarget(),.38);
        double dx=skill==6?29:skill==3?24:19,dz=skill==6?17:skill==5?24:19,dy=skill==6?23:skill==2||skill==5||skill==9?12:8;
        double x=focus.x+dx,z=focus.z+dz,y=focus.y+dy,look=skill==2||skill==5||skill==9?9:skill==6?8:5;
        float yaw=(float)Math.toDegrees(-Math.atan2(focus.x-x,focus.z-z)),pitch=(float)-Math.toDegrees(Math.atan2(focus.y+look-y,Math.hypot(focus.x-x,focus.z-z)));
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(l,x,y,z,java.util.Set.of(),yaw,pitch,false);return true;});
       var times=com.everterra.next.boss.ChronosLaw.impacts(skill);var checkpoints=new java.util.TreeSet<Integer>();
       checkpoints.add(Math.max(6,times[0]/2));checkpoints.add(times[0]-3);checkpoints.add(Math.min(duration-2,times[0]+4));checkpoints.add(Math.min(duration-2,times[times.length-1]+5));
       if(fallingFilm&&(chaos&&(skill==1||skill==23)||!chaos&&skill==1)){fallingClose(c,server,dir,id,skill,duration,times,chaos);checkpoints.clear();}else if(castMotion){castClose(c,server,dir,id,skill,duration,times,chaos);checkpoints.clear();}
       else if(chaosOriginFilm){
        var footage=dir.resolve("chaos-film").resolve(String.format("%02d",skill+1));try{Files.createDirectories(footage);}catch(Exception e){throw new RuntimeException(e);}
        int frame=0;int step=skill==23?8:6;
        for(int goal=2;goal<duration-1;goal+=step){
          int now=server.computeOnServer(s->((OlympusBossEntity)s.overworld().getEntity(id)).attackTick());if(goal>now)server.runCommand("tick step "+(goal-now));
          final int mark=goal;c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.attackIndex()==skill&&b.attackTick()>=mark;},700);
          for(int view=0;view<2;view++){final int v=view;server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();var at=b.attackOrigin().lerp(b.attackTarget(),.42);boolean wide=skill%6==5||skill==3||skill==12||skill==18||skill==22;double xx=at.x+(v==0?(wide?24:18):25),zz=at.z+(v==0?(wide?24:17):25),yy=at.y+(v==0?3.5:(wide?36:29)),look=v==0?7:3;float yaw=(float)Math.toDegrees(-Math.atan2(at.x-xx,at.z-zz)),pitch=(float)-Math.toDegrees(Math.atan2(at.y+look-(yy+1.62),Math.hypot(at.x-xx,at.z-zz)));p.teleportTo(l,xx,yy,zz,java.util.Set.of(),yaw,pitch,false);return true;});c.waitTicks(2);
            shot(c,footage.resolve(String.format("view%d-%04d.png",view,frame)));
          }
          frame++;
        }
        System.out.println("CHAOS ORIGIN FILM "+skill+" duration="+duration+" step="+step+" pairedFrames="+frame);
        // After filming all ticks, do not attempt earlier frozen checkpoints.
        checkpoints.clear();
       }
       for(int goal:checkpoints){int now=server.computeOnServer(s->((OlympusBossEntity)s.overworld().getEntity(id)).attackTick());if(goal>now)server.runCommand("tick step "+(goal-now));
        c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.attackIndex()==skill&&b.attackTick()>=goal;},240);c.waitTicks(1);
        shot(c,dir.resolve(String.format("prismatic-%02d-tick-%03d.png",skill+1,goal)));
       }
      }finally{server.runCommand("tick unfreeze");}
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&!b.isCasting();},300);
      require(c.computeOnClient(mc->com.everterra.next.client.OlympusBossRenderer.cueFrames())>beforeCue,"Prismatic renderer invoked "+skill);
      System.out.println("BOSS PRISMATIC VISUAL PASS skill="+skill+" exact four phase captures");continue;
     }
     if(clockworkFilm){
      Path filmDir=dir.resolve("film").resolve("chronos-clockwork-targeted");try{Files.createDirectories(filmDir);}catch(java.io.IOException e){throw new RuntimeException(e);}
      boolean[] moved=new boolean[4];int n=0;float initialHealth=server.computeOnServer(s->s.overworld().players().getFirst().getHealth());
      try {
       while(n<54){
        int now=server.computeOnServer(s->{var b=(OlympusBossEntity)s.overworld().getEntity(id);return b.attackTick();});
        if(now>=duration-3)break;
        for(int k=0;k<4;k++)if(!moved[k]){
         final int drop=k;var marked=server.computeOnServer(s->((OlympusBossEntity)s.overworld().getEntity(id)).gearTarget(drop));
         if(marked==null)continue;moved[k]=true;
         server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var b=(OlympusBossEntity)l.getEntity(id);var o=b.attackOrigin();
          double x=o.x+new double[]{10,10,-8,-8}[drop],z=o.z+new double[]{-8,7,7,-8}[drop],y=floorY;
          float yaw=(float)Math.toDegrees(-Math.atan2(marked.x-x,marked.z-z)),pitch=(float)-Math.toDegrees(Math.atan2(marked.y+6-y,Math.hypot(marked.x-x,marked.z-z)));
          p.teleportTo(l,x,y,z,java.util.Set.of(),yaw,pitch,false);p.resetFallDistance();p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);return true;});
         System.out.println("CLOCKWORK FILM DODGED DROP "+drop+" locked "+marked);
        }
        int goal=Math.min(duration-1,now+2);server.runCommand("tick step 2");
        c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&(!b.isCasting()||b.attackTick()>=goal);},160);
        shot(c,filmDir.resolve(String.format("frame-%03d.png",n++)));
       }
      } finally {server.runCommand("tick unfreeze");}
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&!b.isCasting();},240);
      require(java.util.Arrays.stream(new Boolean[]{moved[0],moved[1],moved[2],moved[3]}).allMatch(Boolean::booleanValue),"four separate lock packets");
      require(server.computeOnServer(s->s.overworld().players().getFirst().getHealth())>=initialHealth,"Clockwork four successful dodge film actual HP");
      System.out.println("BOSS CLOCKWORK TARGETED FILM PASS "+n+" exact two-tick sampled frames");continue;
     }
     if(timeAudit&&!chaos&&skill==com.everterra.next.boss.TemporalCollapse.INDEX&&filming){
      server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();var focus=b.attackTarget();
       double x=focus.x+15,z=focus.z+14,y=focus.y+20;
       float yaw=(float)Math.toDegrees(-Math.atan2(focus.x-x,focus.z-z));float pitch=(float)-Math.toDegrees(Math.atan2(focus.y+(clockworkFilm?6:2)-y,Math.hypot(focus.x-x,focus.z-z)));
       p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(l,x,y,z,java.util.Set.of(),yaw,pitch,false);return true;});
      film(c,dir,"chronos-temporal-collapse-full",duration);
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&(!b.isCasting()||b.attackIndex()!=skill);},duration+180);
      require(c.computeOnClient(mc->com.everterra.next.client.OlympusBossRenderer.cueFrames())>beforeCue,"Temporal Collapse rendered timeline");
      System.out.println("BOSS CLIENT TEMPORAL COLLAPSE FULL PASS "+duration+" ticks");continue;
     }

     c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.attackIndex()==skill&&b.attackTick()>=Math.max(2,windup/2);},140);
     shot(c,dir.resolve(String.format("%s-skill-%02d-windup.png",key,a+1)));
     if(!timeAudit&&!chaos&&skill==3){
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.attackIndex()==skill&&b.attackTick()>=windup+2;},140);
      server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();
       var a0=net.minecraft.world.entity.EntityTypes.ARROW.create(l,net.minecraft.world.entity.EntitySpawnReason.COMMAND);a0.setOwner(p);
       var d=b.attackDirection();a0.setPos(b.position().subtract(d.scale(8)).add(0,2,0));a0.setDeltaMovement(d.scale(.8));l.addFreshEntity(a0);return true;});
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.effectCount()>0;},60);
      shot(c,dir.resolve(key+"-actual-projectile-reversal.png"));System.out.println("BOSS CONDITIONAL PASS real projectile redirection");
     }
     if(!timeAudit&&!chaos&&skill==4){
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.attackIndex()==skill&&b.attackTick()>=windup+3;},140);
      server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();p.teleportTo(l,p.getX()+6.5,p.getY(),p.getZ(),java.util.Set.of(),p.getYRot(),p.getXRot(),false);return true;});
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.anchorTriggered();},70);
      shot(c,dir.resolve(key+"-actual-anchor-rewind.png"));System.out.println("BOSS CONDITIONAL PASS real anchor rewind");
     }
     if(!timeAudit&&!chaos&&skill==5){
      // Guard was armed in the same real server tick as the forced cast, before shortened windup expires.
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.counterTriggered();},70);
      System.out.println("BOSS CONDITIONAL PASS real hit armed counter");
     }
     if(chaos&&skill==1){
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.effectCount()>0;},120);
      shot(c,dir.resolve(key+"-actual-law-devour.png"));System.out.println("BOSS CONDITIONAL PASS real buff consumed");
     }
     if(actor&&!(chaos&&skill==4)){server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);return true;});}
     if(filming&&(skill>=6||timeAudit&&!chaos)){
      // Move the test-only camera only after locking cast origin and aim. Wide overhead framing.
      server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();var focus=chaos?b.attackTarget():b.attackOrigin().lerp(b.attackTarget(),.5);
       double x=focus.x+(clockworkFilm?18:venue?8:25),z=focus.z+(clockworkFilm?23:venue?10:-30),y=focus.y+(clockworkFilm?15:venue?46:33);float yaw=(float)Math.toDegrees(-Math.atan2(focus.x-x,focus.z-z));float pitch=(float)-Math.toDegrees(Math.atan2(focus.y+2-y,Math.hypot(focus.x-x,focus.z-z)));
       p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();p.teleportTo(l,x,y,z,java.util.Set.of(),yaw,pitch,false);return true;});
      c.waitTicks(2);
     }
     if(filming&&(!highlights||timeAudit&&!chaos||skill==0||skill==(chaos?3:2)||skill>=6)){int count=Math.min(timeAudit&&!chaos?125:65,Math.max(16,windup/2+active+Math.min(6,duration-windup-active)));film(c,dir,String.format("%s-skill-%02d-motion",key,skill+1),count);c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&(!b.isCasting()||b.attackIndex()!=skill);},duration+180);require(c.computeOnClient(mc->com.everterra.next.client.OlympusBossRenderer.cueFrames())>beforeCue,"rendered skill motion "+key+" "+a);if(actor){server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.removeEffect(net.minecraft.world.effect.MobEffects.RESISTANCE);p.removeEffect(net.minecraft.world.effect.MobEffects.STRENGTH);p.resetFallDistance();return true;});}System.out.println("BOSS CLIENT CAST PASS FILMED "+key+" index="+a+" total="+duration);continue;}
     c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.attackIndex()==skill&&b.attackTick()>=windup;},160);
     shot(c,dir.resolve(String.format("%s-skill-%02d-release.png",key,a+1)));
     if(active>=12) {
      c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&b.attackIndex()==skill&&b.attackTick()>=windup+active/2;},200);
      shot(c,dir.resolve(String.format("%s-skill-%02d-active.png",key,a+1)));
      if(chaos&&(skill==1||skill==3||skill==4||skill==6)){
       // Second actual viewpoint, outside the locked targeting position, to see 3D depth of spell.
       server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();
        var target=b.attackTarget();var focus=b.attackOrigin().lerp(target,.62);
        double x=target.x+10,z=target.z-11,y=target.y+6;
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.getAbilities().flying=true;p.onUpdateAbilities();
        float yaw=(float)Math.toDegrees(-Math.atan2(focus.x-x,focus.z-z));
        float pitch=(float)Math.toDegrees(-Math.atan2(focus.y+1.5-y,Math.hypot(focus.x-x,focus.z-z)));
        p.teleportTo(l,x,y,z,java.util.Set.of(),yaw,pitch,false);return true;});
       c.waitTicks(3);shot(c,dir.resolve(String.format("%s-skill-%02d-side.png",key,a+1)));
       server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.getAbilities().flying=false;p.resetFallDistance();p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.onUpdateAbilities();return true;});
      }
     }
     c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&(!b.isCasting()||b.attackIndex()!=skill);},duration+180);
     require(c.computeOnClient(mc->com.everterra.next.client.OlympusBossRenderer.cueFrames())>beforeCue,"native cue callback "+key+" "+a);
     if(actor){server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.removeEffect(net.minecraft.world.effect.MobEffects.RESISTANCE);p.removeEffect(net.minecraft.world.effect.MobEffects.STRENGTH);p.resetFallDistance();return true;});}System.out.println("BOSS CLIENT CAST PASS "+key+" index="+a+" windup="+windup+" active="+active+" total="+duration);
    }
    if(chaosOriginFilm&&motionOnly&&chaos){
      for(int form:new int[]{1,3}){
        final int formId=form;
        var start=server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();b.debugPhase(formId);var home=b.home();b.setPos(home.getX()+.5,home.getY(),home.getZ()+.5);b.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);var at=b.position();p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);p.teleportTo(l,at.x,floorY,at.z+34,java.util.Set.of(),180f,-4f,false);p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);p.setHealth(p.getMaxHealth());p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE,300,3,false,false));return at;});
        c.runOnClient(mc->mc.options.setCameraType(formId==3?CameraType.THIRD_PERSON_BACK:CameraType.FIRST_PERSON));c.waitTicks(12);
        c.getInput().holdKey(options->options.keyRight);try{motionFilm(c,server,dir,"chaos-phase"+formId+"-pursuit-motion",40,id,tracking);}finally{c.getInput().releaseKey(options->options.keyRight);}
        var end=server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);p.removeEffect(net.minecraft.world.effect.MobEffects.RESISTANCE);return b.position();});
        require(end.distanceTo(start)>.5,"Chaos phase"+formId+" actual pursuit "+start+" -> "+end);
        System.out.println("CHAOS NATURAL MOTION PASS phase="+formId+" movement="+end.distanceTo(start));
      }
      c.runOnClient(mc->mc.options.setCameraType(CameraType.FIRST_PERSON));
    }
    if(!showcaseOnly){
    // Survival strike receives actual HP damage when standing in close melee or a directed beam.
    server.computeOnServer(s->{
      var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();
      p.teleportTo(l,b.getX(),floorY,b.getZ()-(chaos?9:5),java.util.Set.of(),0f,0f,false);
      p.resetFallDistance();p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(40);p.setHealth(p.getMaxHealth());
      return true;
    });
    c.waitTicks(12);server.runCommand("execute as @p at @s run everterra boss cast 0");
    if(chaos)server.computeOnServer(s->{var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();var q=b.attackOrigin().add(b.attackDirection().scale(8));p.teleportTo(l,q.x,floorY,q.z,java.util.Set.of(),0f,0f,false);p.resetFallDistance();return true;});
    c.waitTicks(chaos?40:(timeAudit?110:40));
    server.computeOnServer(s->{
       var p=s.overworld().players().getFirst(); System.out.println("BOSS REAL COMBAT "+key+" playerHP="+p.getHealth());
       require(p.getHealth()<p.getMaxHealth(),"actual damage from boss "+key);
       p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);return true;
    });
    float originalHealth=server.computeOnServer(s->{
     var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();
     p.teleportTo(l,b.getX(),floorY,b.getZ()-3.2,java.util.Set.of(),0f,(float)-Math.toDegrees(Math.atan2(b.getY()+b.getBbHeight()*.45-(floorY+1.6),3.2)),false);
     p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
     p.setHealth(p.getMaxHealth());
     p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE,160,2,false,false));p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,new net.minecraft.world.item.ItemStack(chaos?com.everterra.next.mining.OlympianWeapons.CRONUS_SCYTHE:com.everterra.next.mining.OlympianWeapons.HADES_BIDENT));
     return b.effectiveHealth();
    });
    c.waitTicks(5);
    c.getInput().holdKey(options->options.keyAttack);
    try{
     for(int step=0;step<12;step++){
      c.runOnClient(mc->{var p=mc.player;var b=clientBoss(mc,id);if(p!=null&&b!=null){var d=b.position().add(0,b.getBbHeight()*.48,0).subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(-Math.atan2(d.x,d.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));}});
      boolean forward=c.computeOnClient(mc->{var b=clientBoss(mc,id);return b!=null&&mc.player.distanceTo(b)>4.2;});
      if(forward)c.getInput().holdKey(o->o.keyUp);
      c.getInput().holdKey(o->o.keyRight);
      try{c.waitTicks(6);}finally{if(forward)c.getInput().releaseKey(o->o.keyUp);c.getInput().releaseKey(o->o.keyRight);}
      if(c.computeOnClient(mc->{var b=clientBoss(mc,id);return b!=null&&b.effectiveHealth()<originalHealth;}))break;
     }
    }finally{c.getInput().releaseKey(options->options.keyAttack);}
    server.computeOnServer(s->{
     var l=s.overworld();var b=(OlympusBossEntity)l.getEntity(id);var p=l.players().getFirst();
     System.out.println("BOSS PLAYER MELEE "+key+" hp before="+originalHealth+" after="+b.effectiveHealth());
     require(b.effectiveHealth()<originalHealth,"player melee input can damage actual "+key+" boss");
     p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
     p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,net.minecraft.world.item.ItemStack.EMPTY);p.removeEffect(net.minecraft.world.effect.MobEffects.RESISTANCE);
     p.teleportTo(l,b.getX(),floorY,b.getZ()-16,java.util.Set.of(),0f,-5f,false);return true;
    });
    c.waitFor(mc->{var b=clientBoss(mc,id);return b!=null&&!b.isCasting();},300);

    }
    server.runCommand("execute as @p at @s run everterra boss reset");
    c.waitFor(mc->clientBoss(mc,id)==null,200);
    System.out.println("BOSS RESET PASS "+key);
   }
   System.out.println("ALPHA PASS olympus-bosses "+(qualityOnly?"focused Chaos and Cronus ultimate visual timelines":wideOnly?(bossesToTest.length*3)+" wide visual timelines":quick?(chaosOriginReview?"4 representative Chaos timelines and 4 form checks":bossesToTest.length+" targeted visual timelines and divine melee inputs"):(only.equals("both")?34:only.equals("chaos")?24:10)+" enabled skill timelines")+", ritual intros, real pursuit, visuals, phases, survival damage, and reset");
  }
 }
}
