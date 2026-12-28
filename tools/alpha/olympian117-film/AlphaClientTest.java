package everterra.alpha;
import com.everterra.next.boss.*;
import com.everterra.next.worldgen.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.minecraft.client.Screenshot;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;

/** Capture only Minecraft's actual framebuffer. No desktop capture or raw PNG folder.
 * A controlled replay triggers the shipping boss's real server attacks at its real temple. */
public final class AlphaClientTest implements FabricClientGameTest{
 static void require(boolean b,String m){if(!b)throw new IllegalStateException(m);}
 static TestSingleplayerContext open(ClientGameTestContext c){
  c.runOnClient(mc->mc.createWorldOpenFlows().openWorld("ArenaFilm",()->{}));
  c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null,3600);
  var context=new TestServerContext(){
   public void runCommand(String command){computeOnServer(s->{s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),command);return true;});}
   public <E extends Throwable> void runOnServer(org.apache.commons.lang3.function.FailableConsumer<net.minecraft.server.MinecraftServer,E> f)throws E{computeOnServer(s->{f.accept(s);return true;});}
   public <T,E extends Throwable>T computeOnServer(org.apache.commons.lang3.function.FailableFunction<net.minecraft.server.MinecraftServer,T,E> fun)throws E{
    var f=new CompletableFuture<T>();c.runOnClient(mc->{var s=mc.getSingleplayerServer();s.execute(()->{try{f.complete(fun.apply(s));}catch(Throwable t){f.completeExceptionally(t);}});});c.waitFor(mc->f.isDone(),2400);return f.join();}
   public int waitFor(java.util.function.Predicate<net.minecraft.server.MinecraftServer> pred){return waitFor(pred,2400);}
   public int waitFor(java.util.function.Predicate<net.minecraft.server.MinecraftServer> pred,int ticks){for(int n=0;n<ticks;n++){if(computeOnServer(s->pred.test(s)))return n;c.waitTicks(1);}throw new IllegalStateException("Replay wait expired");}
  };
  return new TestSingleplayerContext(){
   public net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave getWorldSave(){throw new UnsupportedOperationException("isolated copied world");}
   public TestServerConnection getConnection(){throw new UnsupportedOperationException("local replay");}
   public TestServerContext getServer(){return context;}
   public void close(){var closing=c.computeOnClient(mc->mc.getSingleplayerServer());c.runOnClient(mc->mc.disconnect(new net.minecraft.client.gui.screens.TitleScreen(),false));c.waitFor(mc->closing.isStopped()&&mc.getSingleplayerServer()==null,600);c.waitTicks(6);}
  };
 }
 static class Encoder implements AutoCloseable{
  final Path file;final int fps;Process process;WritableByteChannel pipe;int count,width,height;
  Encoder(Path file,int fps){this.file=file;this.fps=fps;try{Files.createDirectories(file.getParent());}catch(Exception e){throw new RuntimeException(e);}}
  synchronized void frame(com.mojang.blaze3d.platform.NativeImage im)throws Exception{
   if(process==null){width=im.getWidth();height=im.getHeight();
    process=new ProcessBuilder("C:\\ffmpeg\\bin\\ffmpeg.exe","-y","-v","error","-f","rawvideo","-pix_fmt","rgba","-s",width+"x"+height,"-r",""+fps,"-i","pipe:0","-an","-c:v","libx264","-preset","ultrafast","-crf","19","-threads","2","-pix_fmt","yuv420p","-movflags","+faststart",file.toString()).redirectError(file.resolveSibling(file.getFileName()+".log").toFile()).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
    pipe=Channels.newChannel(new BufferedOutputStream(process.getOutputStream(),1<<20));
   }
   require(im.getWidth()==width&&im.getHeight()==height,"capture resolution changed");
   var bytes=im.getPixelBytes();bytes.rewind();require(bytes.remaining()==width*height*4,"unexpected framebuffer RGBA size "+bytes.remaining());
   while(bytes.hasRemaining())pipe.write(bytes);count++;
  }
  void shot(ClientGameTestContext c){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){frame(img);f.complete(null);}catch(Throwable e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),200);f.join();}
  public void close(){try{if(process!=null){pipe.close();if(!process.waitFor(60,TimeUnit.SECONDS)){process.destroy();throw new IOException("ffmpeg timeout");}require(process.exitValue()==0&&Files.size(file)>10000,"encoding failed "+file);System.out.println("FILM CLIP "+file.getFileName()+" frames="+count+" fps="+fps);}}catch(Exception e){throw new RuntimeException(e);}}
 }
 static OlympianMiniBossEntity boss(net.minecraft.client.Minecraft mc,int id){if(mc.level==null)return null;return mc.level.getEntity(id) instanceof OlympianMiniBossEntity b?b:null;}
 static void tp(ServerLevel l,ServerPlayer p,Vec3 at,float yaw,float pitch){p.teleportTo(l,at.x,at.y,at.z,Set.of(),yaw,pitch,false);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);}
 static float yaw(Vec3 a,Vec3 b){return(float)Math.toDegrees(-Math.atan2(b.x-a.x,b.z-a.z));}
 static float pitch(Vec3 a,Vec3 b){return(float)-Math.toDegrees(Math.atan2(b.y-a.y,Math.hypot(b.x-a.x,b.z-a.z)));}
 static int camera(ClientGameTestContext c,TestServerContext server,Vec3 at,Vec3 look,int fov){
  var info=server.computeOnServer(s->{var l=s.overworld();var arm=EntityTypes.ARMOR_STAND.create(l,EntitySpawnReason.COMMAND);require(arm!=null,"camera entity");arm.setInvisible(true);arm.setNoGravity(true);arm.setPos(at);Vec3 eye=at.add(0,1.78,0);float a=yaw(eye,look),b=pitch(eye,look);arm.setYRot(a);arm.setYHeadRot(a);arm.setYBodyRot(a);arm.setXRot(b);require(l.addFreshEntity(arm),"camera spawn");return new double[]{arm.getId(),a,b};});
  int id=(int)info[0];
  c.waitFor(mc->mc.level.getEntity(id)!=null,160);
  c.runOnClient(mc->{var a=mc.level.getEntity(id);a.setYRot((float)info[1]);a.setXRot((float)info[2]);a.yRotO=(float)info[1];a.xRotO=(float)info[2];mc.setCameraEntity(a);mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set(fov);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});
  c.waitTicks(3);return id;
 }
 static void endCamera(ClientGameTestContext c,TestServerContext server,int id){c.runOnClient(mc->mc.setCameraEntity(mc.player));server.computeOnServer(s->{var e=s.overworld().getEntity(id);if(e!=null)e.discard();return true;});}
 static void freeze(TestServerContext s){s.runCommand("tick freeze");}
 static void unfreeze(TestServerContext s){s.runCommand("tick unfreeze");}
 static void step(ClientGameTestContext c,TestServerContext s,int n){long end=s.computeOnServer(x->x.overworld().getGameTime())+n;s.runCommand("tick step "+n);s.waitFor(x->x.overworld().getGameTime()>=end,100);c.waitTicks(1);}
 static void timeClip(ClientGameTestContext c,TestServerContext server,Path path,int ticks,int stride){
  try(var enc=new Encoder(path,20/stride)){for(int n=0;n<ticks;n+=stride){enc.shot(c);step(c,server,stride);}}}
 static void setCamera(ClientGameTestContext c,int id,int fov){c.runOnClient(mc->{var e=mc.level.getEntity(id);require(e!=null,"camera lost");mc.setCameraEntity(e);mc.options.fov().set(fov);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});}
 static void filmAttack(ClientGameTestContext c,TestServerContext s,Path path,int id,int skill,int kind,Vec3 home){
  unfreeze(s);
  var st=OlympianMiniBossEntity.skill(OlympianMiniBossEntity.Kind.values()[kind],skill);
  require(st.phase()==1,"single-phase ability still gated: "+st.name());
  s.computeOnServer(server->{var l=server.overworld();var b=(OlympianMiniBossEntity)l.getEntity(id);var p=l.players().getFirst();b.setDebug(true);b.debugPhase(1);b.setPos(home);b.setDeltaMovement(Vec3.ZERO);p.setHealth(p.getMaxHealth());tp(l,p,home.add(0,0,kind==1?11:13),180,0);return true;});
  // Close shot shows face, hands and pose in windup; elevated angle opens at impact.
  double wide=skill==4?31:skill>=2?20:15;double y=skill==4?17:skill>=2?9:5;int fov=skill==4?85:skill>=2?74:69;
  var look=home.add(0,skill==4?6:skill>=2?3:2,skill==0?8:5);
  if(kind==1&&skill==1){look=home.add(0,3,18);wide=25;y=12;fov=82;}
  int overview=camera(c,s,home.add(wide,y,skill==4?19:skill==0?16:12),look,fov);
  int close=camera(c,s,home.add(4.5,1.1,5.7),home.add(0,1.9,0),52);
  try{
   freeze(s);
   require(s.computeOnServer(server->{var l=server.overworld();var b=(OlympianMiniBossEntity)l.getEntity(id);b.setPos(home);b.setDeltaMovement(Vec3.ZERO);b.setYRot(0);b.setYHeadRot(0);b.setYBodyRot(0);return b.debugCast(l.players().getFirst(),skill);}),"actual cast "+skill);
   s.runCommand("tick step 1");c.waitFor(mc->{var b=boss(mc,id);return b!=null&&b.attackIndex()==skill;},240);c.waitTicks(1);
   int last=c.computeOnClient(mc->boss(mc,id).attackTick());boolean wideNow=false;
   try(var enc=new Encoder(path,20)){
     for(int goal=Math.max(1,last);goal<st.duration()-1;goal++){
       if(!wideNow&&goal>=Math.max(3,st.windup()-2)){setCamera(c,overview,fov);wideNow=true;c.waitTicks(1);}
       int now=s.computeOnServer(server->((OlympianMiniBossEntity)server.overworld().getEntity(id)).attackTick());
       if(goal>now)s.runCommand("tick step "+(goal-now));
       final int expected=goal;c.waitFor(mc->{var b=boss(mc,id);return b!=null&&b.attackIndex()==skill&&b.attackTick()>=expected&&b.phase()==1;},260);
       c.waitTicks(1);enc.shot(c);
     }
   }
   System.out.println("P118 FILM SKILL "+kind+"/"+skill+" "+st.name()+" SINGLE PHASE PASS");
  }finally{unfreeze(s);endCamera(c,s,close);endCamera(c,s,overview);}
 }
 static void auditTabs(ClientGameTestContext c,TestServerContext server,Path root){
  server.runCommand("gamemode creative @a");c.waitTicks(5);
  c.runOnClient(mc->{
    net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(mc.player.connection.enabledFeatures(),true,mc.player.connection.registryAccess());
    var expected=Map.of("weapons",7,"armor",4,"accessories",17,"materials",30,"blocks",20,"boss_rituals",24);
    var seen=new HashSet<String>();int tabs=0;
    for(var tab:net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB){
      var key=net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab);
      if(!key.getNamespace().equals("everterra_next"))continue;
      require(expected.containsKey(key.getPath()),"unexpected EverTerra tab "+key);
      require(tab.getDisplayItems().size()==expected.get(key.getPath()),"creative display group count "+key+" "+tab.getDisplayItems().size());
      for(var stack:tab.getDisplayItems()){
        String item=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        require(seen.add(item),"duplicate across creative tabs "+item);
      }tabs++;System.out.println("P118 CREATIVE TAB "+tab.getDisplayName().getString()+" items="+tab.getDisplayItems().size());
    }
    require(tabs==6&&seen.size()==102,"creative tab total "+tabs+"/"+seen.size());
    System.out.println("P118 CREATIVE NATIVE PASS 6 tabs, 102 distinct items");
  });
  // Capture the actual page contents of the six tabs for visual review.
  for(String name:List.of("weapons","armor","accessories","materials","blocks","boss_rituals")){
    var f=new CompletableFuture<Void>();
    c.runOnClient(mc->{try{
      var tab=net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB.getValue(net.minecraft.resources.Identifier.parse("everterra_next:"+name));
      var screen=new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(mc.player,mc.player.connection.enabledFeatures(),true);
      mc.gui.setScreen(screen);var api=(net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen)screen;api.setSelectedTab(tab);require(api.getSelectedTab()==tab,"actual Creative tab selection "+name);
    }catch(Exception e){throw new RuntimeException(e);}});
    c.waitTicks(3);c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){Files.createDirectories(root);img.writeToFile(root.resolve("creative-"+name+".png"));f.complete(null);}catch(Throwable e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),160);f.join();
    c.runOnClient(mc->mc.gui.setScreen(null));
  }
  server.runCommand("gamemode spectator @a");
 }
 public void runTest(ClientGameTestContext c){
   var root=c.computeOnClient(mc->mc.gameDirectory.toPath()).resolve("review");
   c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(35);mc.options.enableVsync().set(false);mc.options.fov().set(74);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
   try(var world=open(c)){
    var server=world.getServer();if(!Boolean.getBoolean("everterra.review.skipTabs"))auditTabs(c,server,root);if(Boolean.getBoolean("everterra.review.tabsOnly")){System.out.println("ALPHA PASS PREVIEW118 CREATIVE UI");return;}server.runCommand("gamemode spectator @a");server.runCommand("difficulty normal");server.runCommand("time set 6000");server.runCommand("weather clear 100000");
    var sites=server.computeOnServer(s->{var l=s.overworld();var list=OlympusTemples.catalog(l,BlockPos.ZERO,131072);return List.of(OlympianMiniBossSites.fromTemple(list.get(0)),OlympianMiniBossSites.fromTemple(list.get(2)),OlympianMiniBossSites.nearestHades(l,BlockPos.ZERO));});
    int start=Integer.getInteger("everterra.review.start",0),end=Integer.getInteger("everterra.review.end",3),startSkill=Integer.getInteger("everterra.review.skill",0);
    for(int i=start;i<end;i++){
     var site=sites.get(i);final int kind=i;String name=site.kind();BlockPos p0=site.spawn();Vec3 home=Vec3.atBottomCenterOf(p0);Path dir=root.resolve(name);
     server.runCommand("gamemode spectator @a");server.runCommand("tp @a "+p0.getX()+" "+(p0.getY()+10)+" "+p0.getZ());c.waitFor(mc->mc.level!=null&&mc.player!=null&&Math.abs(mc.player.getX()-p0.getX())<3&&Math.abs(mc.player.getZ()-p0.getZ())<3&&mc.level.hasChunk(p0.getX()>>4,p0.getZ()>>4),2400);c.waitTicks(90);
     int id=server.computeOnServer(s->{var l=s.overworld();var player=l.players().getFirst();require(site.generated(l),"actual court not generated");var k=OlympianMiniBossEntity.Kind.values()[kind];
       // The copy contains cooldowns from the dedicated trial: reserve one test actor in the existing lease.
       var near=l.getEntitiesOfClass(OlympianMiniBossEntity.class,new AABB(home,home).inflate(90),e->e.isAlive()&&e.getKind()==k);
       var b=near.isEmpty()?OlympianMiniBosses.typeOf(k).create(l,EntitySpawnReason.COMMAND):near.getFirst();require(b!=null,"review actor");
       if(near.isEmpty()){b.setPos(home);b.configure(p0,true);require(l.addFreshEntity(b),"actor spawn");}else{b.setDebug(true);b.setPos(home);}
       // Test-only lease registration avoids an accidental natural duplicate in the copied world.
       try{var cls=Class.forName("com.everterra.next.boss.BossLedger");var get=cls.getDeclaredMethod("get",ServerLevel.class);get.setAccessible(true);var d=get.invoke(null,l);var write=cls.getDeclaredMethod("write",String.class,UUID.class,int.class);write.setAccessible(true);String key="mini_site:"+l.dimension().identifier()+":"+k.name()+":"+p0.getX()+":"+p0.getY()+":"+p0.getZ();write.invoke(d,key,b.getUUID(),(int)Math.max(1,l.getGameTime()));}catch(Exception e){throw new RuntimeException(e);}
       player.setGameMode(GameType.SURVIVAL);player.setNoGravity(true);player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);player.setHealth(player.getMaxHealth());tp(l,player,home.add(0,0,12),180,0);return b.getId();});
     c.waitFor(mc->boss(mc,id)!=null,200);c.waitTicks(5);
     if(Boolean.getBoolean("everterra.review.portraitsOnly")){
       server.computeOnServer(s->{var l=s.overworld();var b=(OlympianMiniBossEntity)l.getEntity(id);b.debugPhase(1);b.setPos(home);b.setDeltaMovement(Vec3.ZERO);b.setYRot(0);b.setYHeadRot(0);b.setYBodyRot(0);l.players().getFirst().setGameMode(GameType.SPECTATOR);return true;});c.waitTicks(5);
       int cam=camera(c,server,home.add(3.7,1.2,5.5),home.add(0,1.9,0),54);
       try{freeze(server);var shot=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){Files.createDirectories(dir);img.writeToFile(dir.resolve("portrait.png"));shot.complete(null);}catch(Throwable t){shot.completeExceptionally(t);}}));c.waitFor(mc->shot.isDone(),160);shot.join();}finally{unfreeze(server);endCamera(c,server,cam);}
       server.computeOnServer(s->{var l=s.overworld();var b=l.getEntity(id);if(b!=null)b.discard();return true;});System.out.println("P118 NATIVE PORTRAIT PASS "+name);continue;
     }
     if(startSkill==0||i!=start){
       int cam=camera(c,server,home.add(4.6,1.4,6.3),home.add(0,2.0,0),52);
       try{freeze(server);timeClip(c,server,dir.resolve("00-awakening.mp4"),46,1);}finally{unfreeze(server);endCamera(c,server,cam);}
        server.computeOnServer(s->{var l=s.overworld();var b=(OlympianMiniBossEntity)l.getEntity(id);b.debugPhase(1);b.setPos(home);b.setDeltaMovement(Vec3.ZERO);l.players().getFirst().setGameMode(GameType.SPECTATOR);return true;});
        c.waitTicks(3);
        cam=camera(c,server,home.add(3.7,1.2,5.5),home.add(0,1.9,0),50);
        try{freeze(server);timeClip(c,server,dir.resolve("00-portrait.mp4"),36,1);}finally{unfreeze(server);endCamera(c,server,cam);}
        server.runCommand("gamemode survival @a");
       server.computeOnServer(s->{var l=s.overworld();var b=(OlympianMiniBossEntity)l.getEntity(id);b.debugPhase(1);b.setPos(home);var p=l.players().getFirst();tp(l,p,home.add(0,0,kind==0?51:kind==1?53:48),180,0);return true;});
       cam=camera(c,server,home.add(8,1.5,9),home.add(0,1.8,4),65);
       try{freeze(server);timeClip(c,server,dir.resolve("01-motion.mp4"),65,1);}finally{unfreeze(server);endCamera(c,server,cam);}
     }
     for(int skill=i==start?startSkill:0;skill<5;skill++)filmAttack(c,server,dir.resolve(String.format("%02d-skill%d.mp4",2+skill,skill)),id,skill,kind,home);
     server.computeOnServer(s->{var l=s.overworld();var b=l.getEntity(id);if(b!=null)b.discard();l.players().getFirst().setGameMode(GameType.SPECTATOR);return true;});
     System.out.println("P118 FILM BOSS COMPLETE "+name);
    }
    System.out.println("ALPHA PASS PREVIEW118 REVIEW FILM");
   }
 }
}
