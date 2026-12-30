package everterra.alpha;

import com.everterra.next.boss.*;
import com.everterra.next.worldgen.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.Function;

/** Real unpaused native client combat at copied seed42 courts, with real player inputs and gear.
 * The independent encoder consumes asynchronous framebuffer snapshots at most once per 2 sim ticks.
 * No debug casts, fake camera, frozen ticks, raw PNG frame folder, or boosted Survival HP. */
public final class AlphaClientTest implements FabricClientGameTest{
 static void require(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
 static final int TRIAL=Integer.getInteger("everterra.qa.filmTicks",1560);
 public static volatile int activeBoss=-1;
 public static volatile Vec3 proofCamera,proofFocus;
 static final Set<UUID> COLLATERAL=ConcurrentHashMap.newKeySet(),NATURAL_MOBS=ConcurrentHashMap.newKeySet(),FORCE_PROBES=ConcurrentHashMap.newKeySet(),CAMERAS=ConcurrentHashMap.newKeySet();
 static final AtomicInteger MOB_HITS=new AtomicInteger();
 static final Map<String,Long> VANILLA_SOUNDS=new ConcurrentHashMap<>();
 static volatile Recorder recorder;
 static final Map<String,Long> TOTAL_SOUNDS=new ConcurrentHashMap<>();
 record AudioRow(long tick,String event,String sound,float volume,float pitch,double x,double y,double z,double distance,float range,String attenuation){}
 static boolean isBossSound(String name){return name.startsWith("boss.zeus.")||name.startsWith("boss.poseidon.")||name.startsWith("boss.hades.");}
 static SoundEventListener listener(){return (instance,event,range)->{
  Identifier id=instance.getIdentifier();String n=id.getPath();boolean boss=id.getNamespace().equals("everterra_next")&&isBossSound(n);
  boolean gameFx=id.getNamespace().equals("minecraft")&&(n.startsWith("entity.player.attack.")||n.startsWith("entity.player.hurt")||n.startsWith("entity.player.small_fall")||n.startsWith("entity.player.big_fall")||n.startsWith("item.shield.")||n.startsWith("entity.arrow.hit")||n.startsWith("entity.generic.explode")||n.startsWith("entity.husk.hurt")||n.startsWith("entity.husk.death")||n.startsWith("entity.iron_golem.hurt")||n.startsWith("entity.iron_golem.death")||n.startsWith("entity.generic.eat"));
  if(!boss&&!gameFx)return;
  if(boss)TOTAL_SOUNDS.merge(n,1L,Long::sum);else VANILLA_SOUNDS.merge(n,1L,Long::sum);
  Recorder r=recorder;Minecraft mc=Minecraft.getInstance();if(r==null||mc.level==null)return;
  var sound=instance.getSound();Vec3 listener=mc.getSoundManager().getListenerTransform().position(),at=new Vec3(instance.getX(),instance.getY(),instance.getZ());
  r.audio.add(new AudioRow(mc.level.getGameTime(),id.toString(),sound==null?"unresolved":sound.getPath().toString(),instance.getVolume(),instance.getPitch(),at.x,at.y,at.z,listener.distanceTo(at),range,instance.getAttenuation().toString()));
 };}
 static void verifySounds(ClientGameTestContext c){
  c.runOnClient(mc->{int found=0;var manager=mc.getSoundManager();for(var g:List.of("zeus","poseidon","hades")){
   List<String> cues=new ArrayList<>();for(int i=0;i<5;i++)for(String s:List.of("charge","release","impact","after"))cues.add(i+"."+s);
   cues.addAll(List.of("awaken","phase","death","move.depart","move.arrive","move.surge","move.land","move.chain"));if(g.equals("hades"))cues.addAll(List.of("1.tighten","4.implosion","4.final"));
   for(String cue:cues){Identifier key=Identifier.fromNamespaceAndPath("everterra_next","boss."+g+"."+cue);var event=manager.getSoundEvent(key);require(event!=null&&event.getWeight()>0,"missing client sound "+key);found++;}
  }require(found==87,"expected 87 boss sounds");System.out.println("P128 CLIENT ALL 87 OLYMPIAN SOUND KEYS RESOLVED");});
 }
 static final class Recorder implements AutoCloseable{
  final Path file;final int fps;final long simStart;
  record Frame(byte[] rgba,int w,int h,long tick,String camera,long wallMillis){}
  final ArrayBlockingQueue<Frame> queue=new ArrayBlockingQueue<>(4);
  final List<AudioRow> audio=Collections.synchronizedList(new ArrayList<>());
  final AtomicBoolean busy=new AtomicBoolean();volatile boolean open=true;volatile Throwable failure;
  long lastTick=Long.MIN_VALUE,firstTick=-1,endTick=-1;int count,dropped,width,height;Process process;Thread writer;Process directAudio;Path directWav;
  Recorder(Path file,int fps,long tick){
   this.file=file;this.fps=fps;simStart=tick;
   try{Files.createDirectories(file.getParent());}catch(IOException e){throw new RuntimeException(e);}
   String probe=System.getProperty("everterra.qa.audioProbe","");
   if(!probe.isBlank()){
    try{
     directWav=file.resolveSibling(file.getFileName()+".direct.wav");
     directAudio=new ProcessBuilder(probe,Long.toString(ProcessHandle.current().pid()),"480",directWav.toString()).redirectErrorStream(true).redirectOutput(file.resolveSibling(file.getFileName()+".direct.log").toFile()).start();
     Path marker=Path.of(directWav.toString()+".start");
     long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
     while(!Files.exists(marker)&&directAudio.isAlive()&&System.nanoTime()<deadline)Thread.sleep(25);
     require(Files.exists(marker),"direct process audio start failed");
    }catch(Exception e){throw new RuntimeException("process-only audio capture",e);}
   }
   writer=new Thread(this::write,"everterra-p128-frame-encoder");writer.setDaemon(true);writer.start();
  }
  void capture(Minecraft mc){
   if(!open||mc.level==null||mc.player==null)return;
   long tick=mc.level.getGameTime();
   if(lastTick!=Long.MIN_VALUE&&tick-lastTick<Math.max(1,20/fps))return;
   if(!busy.compareAndSet(false,true)){dropped++;return;}
   lastTick=tick;long wallMillis=System.currentTimeMillis();String camera=mc.getCameraEntity()!=mc.player?"SPECTATOR":mc.options.getCameraType()==CameraType.THIRD_PERSON_BACK&&activeBoss>=0?"THIRD_PERSON_SIDE":mc.options.getCameraType().name();
   try{Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){
    if(!open)return;var src=img.getPixelBytes();src.rewind();int w=img.getWidth(),h=img.getHeight();require(src.remaining()==w*h*4,"unexpected native RGBA");
    byte[] bytes=new byte[src.remaining()];src.get(bytes);if(!queue.offer(new Frame(bytes,w,h,tick,camera,wallMillis)))dropped++;
   }catch(Throwable e){failure=e;}finally{busy.set(false);}});}
   catch(Throwable e){failure=e;busy.set(false);}
  }
  void write(){
   try(var timeline=Files.newBufferedWriter(file.resolveSibling(file.getFileName()+".ticks.csv"))){
    OutputStream sink=null;
    timeline.write("frame,game_tick,camera,wall_ms\n");
    while(open||!queue.isEmpty()){
     Frame f=queue.poll(180,TimeUnit.MILLISECONDS);if(f==null)continue;
     if(process==null){
      width=f.w;height=f.h;
      process=new ProcessBuilder("C:\\ffmpeg\\bin\\ffmpeg.exe","-y","-v","error","-f","rawvideo","-pix_fmt","rgba","-s",width+"x"+height,"-r",""+fps,"-i","pipe:0","-an","-c:v","libx264","-preset","ultrafast","-crf","20","-threads","2","-pix_fmt","yuv420p","-movflags","+faststart",file.toString()).redirectError(file.resolveSibling(file.getFileName()+".log").toFile()).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
      sink=new BufferedOutputStream(process.getOutputStream(),1<<20);firstTick=f.tick;
     }
     require(f.w==width&&f.h==height,"framebuffer size changed");
     sink.write(f.rgba);endTick=f.tick;timeline.write(count+","+f.tick+","+f.camera+","+f.wallMillis+"\n");count++;
    }
    if(sink!=null)sink.close();
   }catch(Throwable e){failure=e;}
  }
  public void close(){
   open=false;
   try{if(directAudio!=null){Files.writeString(Path.of(directWav.toString()+".stop"),"stop");require(directAudio.waitFor(15,TimeUnit.SECONDS),"WASAPI capture did not stop");require(directAudio.exitValue()==0&&Files.size(directWav)>10000,"WASAPI direct recording missing");}
    writer.join(90000);require(!writer.isAlive(),"encoder writer timed out");if(process!=null){require(process.waitFor(60,TimeUnit.SECONDS),"ffmpeg wait timeout");require(process.exitValue()==0&&Files.size(file)>10000,"native video invalid");}
    if(failure!=null)throw new RuntimeException(failure);
    Map<String,Integer> cues=new TreeMap<>();try(var log=Files.newBufferedWriter(file.resolveSibling(file.getFileName()+".sound-events.csv"))){
     log.write("game_tick,event,ogg_path,volume,pitch,x,y,z,distance,listener_range,attenuation\n");
     synchronized(audio){for(var a:audio){cues.merge(a.event,1,Integer::sum);log.write(String.format(Locale.ROOT,"%d,%s,%s,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%s%n",a.tick,a.event,a.sound,a.volume,a.pitch,a.x,a.y,a.z,a.distance,a.range,a.attenuation));}}
    }
    System.out.println("P120 ACTUAL CLIENT SOUND DISPATCH "+file.getFileName()+" total="+audio.size()+" unique="+cues.size()+" cues="+cues);
    System.out.printf(Locale.ROOT,"P120 NATIVE CLIP %s frames=%d fps=%d first=%d last=%d spanTicks=%d dropped=%d videoSeconds=%.2f resolution=%dx%d%n",file.getFileName(),count,fps,firstTick,endTick,endTick-firstTick,dropped,count/(double)fps,width,height);
   }catch(Exception e){throw new RuntimeException(e);}
  }
 }
 static TestSingleplayerContext open(ClientGameTestContext c){
  c.runOnClient(mc->mc.createWorldOpenFlows().openWorld("ArenaFilm",()->{}));
  c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.getSingleplayerServer()!=null,3600);
  var context=new TestServerContext(){
   public void runCommand(String command){computeOnServer(s->{s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),command);return true;});}
   public <E extends Throwable> void runOnServer(org.apache.commons.lang3.function.FailableConsumer<net.minecraft.server.MinecraftServer,E> f)throws E{computeOnServer(s->{f.accept(s);return true;});}
   public <T,E extends Throwable>T computeOnServer(org.apache.commons.lang3.function.FailableFunction<net.minecraft.server.MinecraftServer,T,E> fn)throws E{
    var f=new CompletableFuture<T>();c.runOnClient(mc->{var s=mc.getSingleplayerServer();s.execute(()->{try{f.complete(fn.apply(s));}catch(Throwable t){f.completeExceptionally(t);}});});c.waitFor(mc->f.isDone(),2400);return f.join();}
   public int waitFor(java.util.function.Predicate<net.minecraft.server.MinecraftServer> pred){return waitFor(pred,2400);}
   public int waitFor(java.util.function.Predicate<net.minecraft.server.MinecraftServer> pred,int ticks){for(int n=0;n<ticks;n++){if(computeOnServer(s->pred.test(s)))return n;c.waitTicks(1);}throw new IllegalStateException("world wait expired");}
  };
  return new TestSingleplayerContext(){
   public net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave getWorldSave(){throw new UnsupportedOperationException("isolated copied world");}
   public TestServerConnection getConnection(){throw new UnsupportedOperationException("local replay");}
   public TestServerContext getServer(){return context;}
   public void close(){var closing=c.computeOnClient(mc->mc.getSingleplayerServer());c.runOnClient(mc->mc.disconnect(new net.minecraft.client.gui.screens.TitleScreen(),false));c.waitFor(mc->closing.isStopped()&&mc.getSingleplayerServer()==null,600);c.waitTicks(6);}
  };
 }
 static ItemStack enchant(ServerPlayer p,Item item,ResourceKey<Enchantment> key,int level){var stack=new ItemStack(item);stack.enchant(p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key),level);return stack;}
 static void kit(ServerPlayer p,int attempt){
  p.getInventory().clearContent();p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
  p.setItemSlot(EquipmentSlot.HEAD,enchant(p,Items.NETHERITE_HELMET,Enchantments.PROTECTION,4));p.setItemSlot(EquipmentSlot.CHEST,enchant(p,Items.NETHERITE_CHESTPLATE,Enchantments.PROTECTION,4));p.setItemSlot(EquipmentSlot.LEGS,enchant(p,Items.NETHERITE_LEGGINGS,Enchantments.PROTECTION,4));p.setItemSlot(EquipmentSlot.FEET,enchant(p,Items.NETHERITE_BOOTS,Enchantments.PROTECTION,4));
  p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));
  p.getInventory().setItem(0,enchant(p,Items.NETHERITE_SWORD,Enchantments.SHARPNESS,5));p.getInventory().setItem(1,enchant(p,Items.BOW,Enchantments.POWER,5));p.getInventory().setItem(2,new ItemStack(Items.ENCHANTED_GOLDEN_APPLE,attempt==1?8:12));p.getInventory().setItem(3,new ItemStack(Items.COOKED_BEEF,16));p.getInventory().setItem(9,new ItemStack(Items.ARROW,64));p.getInventory().setSelectedSlot(0);
  p.setNoGravity(false);p.setHealth(20);p.setAbsorptionAmount(0);p.removeAllEffects();p.getFoodData().setFoodLevel(20);p.getFoodData().setSaturation(20);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();require(p.getMaxHealth()==20,"normal player HP");
 }
 public static OlympianMiniBossEntity boss(Minecraft mc,int id){return mc.level!=null&&mc.level.getEntity(id) instanceof OlympianMiniBossEntity b?b:null;}
 static void tp(ServerLevel l,ServerPlayer p,Vec3 at,float yaw){p.teleportTo(l,at.x,at.y,at.z,Set.of(),yaw,0,false);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();}
 static void aimPoint(ClientGameTestContext c,Vec3 target){c.runOnClient(mc->{var p=mc.player;if(p==null)return;Vec3 v=target.subtract(p.getEyePosition());p.setYRot((float)-Math.toDegrees(Math.atan2(v.x,v.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(v.y,v.horizontalDistance())));});}
 static void aim(ClientGameTestContext c,int id,boolean bow){c.runOnClient(mc->{var p=mc.player;var b=boss(mc,id);if(p==null||b==null)return;Vec3 v=b.position().add(0,b.getBbHeight()*.55,0).subtract(p.getEyePosition());p.setYRot((float)-Math.toDegrees(Math.atan2(v.x,v.z)));float pitch=(float)-Math.toDegrees(Math.atan2(v.y,v.horizontalDistance()));if(bow)pitch-=Math.min(12f,(float)v.horizontalDistance()*.18f);p.setXRot(pitch);});}
 static void key(ClientGameTestContext c,Function<Options,KeyMapping> k,int n){c.getInput().holdKey(k);try{c.waitTicks(n);}finally{c.getInput().releaseKey(k);}}
 static void slot(ClientGameTestContext c,int i){if(c.computeOnClient(mc->mc.player.getInventory().getSelectedSlot())!=i){key(c,o->o.keyHotbarSlots[i],1);c.waitTicks(1);}}
 static void move(ClientGameTestContext c,int id,boolean up,boolean down,boolean right,boolean shield,int ticks){
  Function<Options,KeyMapping> side=right?o->o.keyRight:o->o.keyLeft;
  c.getInput().holdKey(side);if(up){c.getInput().holdKey(o->o.keyUp);c.getInput().holdKey(o->o.keySprint);}if(down)c.getInput().holdKey(o->o.keyDown);if(shield)c.getInput().holdKey(o->o.keyUse);
  try{for(int j=0;j<ticks;j+=4){aim(c,id,false);c.waitTicks(Math.min(4,ticks-j));}}
  finally{c.getInput().releaseKey(side);if(up){c.getInput().releaseKey(o->o.keyUp);c.getInput().releaseKey(o->o.keySprint);}if(down)c.getInput().releaseKey(o->o.keyDown);if(shield)c.getInput().releaseKey(o->o.keyUse);}
 }
 record View(boolean alive,boolean bossAlive,float hp,float absorption,float bossHp,double dist,double dy,double homeDistance,int attack,int castAge,int windup,int apples,int food){}
 static View view(ClientGameTestContext c,int id,Vec3 home){return c.computeOnClient(mc->{var p=mc.player;var b=boss(mc,id);if(p==null)return new View(false,false,0,0,0,0,0,0,-1,0,0,0,0);return new View(p.isAlive(),b!=null&&b.isAlive(),p.getHealth(),p.getAbsorptionAmount(),b==null?0:b.getHealth(),b==null?999:p.distanceTo(b),b==null?0:b.getY()-p.getY(),p.position().distanceTo(home),b==null?-1:b.attackIndex(),b==null?0:b.attackTick(),b==null?0:b.windupTicks(),p.getInventory().getItem(2).getCount(),p.getFoodData().getFoodLevel());});}
 static long cameraCounter(String field){try{return Class.forName("com.everterra.next.client.OlympianMiniBossCamera").getField(field).getLong(null);}catch(Exception e){throw new IllegalStateException("Missing P120 camera telemetry",e);}}
 static int quality(){try{return ((Number)Class.forName("com.everterra.next.client.OlympianMiniBossQuality").getMethod("level").invoke(null)).intValue();}catch(Exception e){throw new IllegalStateException("Missing P120 quality telemetry",e);}}
 static int victories(ServerLevel l,ServerPlayer p,int kind){try{var c=Class.forName("com.everterra.next.boss.BossLedger");var get=c.getDeclaredMethod("get",ServerLevel.class);get.setAccessible(true);var n=c.getDeclaredMethod("number",String.class,UUID.class);n.setAccessible(true);return ((Number)n.invoke(get.invoke(null,l),"won_miniboss_"+kind,p.getUUID())).intValue();}catch(Exception e){throw new IllegalStateException("Victory status",e);}}
 static void resetLease(ServerLevel l,OlympianMiniBossSites.Site site,OlympianMiniBossEntity.Kind kind){
  // Isolated copied world may retain a prior test lease/cooldown. Clear only that fixture
  // marker and stale test actor; normal production auto-awakening still spawns the new boss.
  try{var cls=Class.forName("com.everterra.next.boss.BossLedger");var get=cls.getDeclaredMethod("get",ServerLevel.class);get.setAccessible(true);var d=get.invoke(null,l);var write=cls.getDeclaredMethod("write",String.class,int.class);write.setAccessible(true);var writeOwner=cls.getDeclaredMethod("write",String.class,UUID.class,int.class);writeOwner.setAccessible(true);var owner=cls.getDeclaredMethod("ritualOwner",String.class);owner.setAccessible(true);BlockPos q=site.spawn();String k="mini_site:"+l.dimension().identifier()+":"+kind.name()+":"+q.getX()+":"+q.getY()+":"+q.getZ();var prior=(UUID)owner.invoke(d,k);if(prior!=null)writeOwner.invoke(d,k,prior,0);write.invoke(d,k+":cooldown",0);
   for(var b:l.getEntitiesOfClass(OlympianMiniBossEntity.class,new AABB(q).inflate(100),e->e.getKind()==kind)){b.discard();}
  }catch(Exception e){throw new IllegalStateException("isolated lease prep",e);}
 }
 static int spawnMobGroup(ServerLevel l,Vec3 focus,int group){
  int spawned=0;for(int j=0;j<4;j++){double angle=j*Math.PI/2+group*.72;Vec3 p=focus.add(Math.cos(angle)*4.6,0,Math.sin(angle)*4.6);
   var h=EntityTypes.HUSK.create(l,EntitySpawnReason.TRIGGERED);if(h==null)continue;h.setPos(p.x,p.y,p.z);NATURAL_MOBS.add(h.getUUID());h.setPersistenceRequired();if(l.noCollision(h,h.getBoundingBox())&&l.addFreshEntity(h))spawned++;
  }return spawned;
 }
 record Result(boolean alive,boolean won,long ticks,float minHp,float bossDamage,int melee,int bow,int blocks,int apples,Set<Integer> skills,int frames,int mobsHit,int mobHits,double travel,int movingTicks){}
 static Result fight(ClientGameTestContext c,TestServerContext server,OlympianMiniBossSites.Site site,int kind,int attempt,Path output){
  BlockPos q=site.spawn();Vec3 home=Vec3.atBottomCenterOf(q);
  server.runCommand("gamemode spectator @a");server.runCommand("tp @a "+q.getX()+" "+(q.getY()+8)+" "+q.getZ());c.waitFor(mc->mc.player!=null&&Math.abs(mc.player.getX()-q.getX())<3&&Math.abs(mc.player.getZ()-q.getZ())<3&&mc.level.hasChunk(q.getX()>>4,q.getZ()>>4),2400);c.waitTicks(50);
  server.computeOnServer(s->{var l=s.overworld();require(site.generated(l),"actual generated court");resetLease(l,site,OlympianMiniBossEntity.Kind.values()[kind]);for(var old:l.getEntitiesOfClass(Mob.class,new AABB(home,home).inflate(70),e->NATURAL_MOBS.contains(e.getUUID())))old.discard();var p=l.players().getFirst();kit(p,attempt);tp(l,p,home.add(0,0,14),180);p.setGameMode(GameType.SURVIVAL);return true;});
  c.runOnClient(mc->{mc.setCameraEntity(mc.player);mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);mc.options.fov().set(83);if(mc.gui.hud.isHidden())mc.gui.hud.toggle();});
  aimPoint(c,home.add(0,1.5,0));c.waitTicks(3);
  long begin=server.computeOnServer(s->s.overworld().getGameTime());int melee=0,bow=0,blocks=0,eats=0;float minHp=20,minBoss=OlympianMiniBossEntity.Kind.values()[kind].hp;Set<Integer> skills=new TreeSet<>();long latest=0;boolean won=false,alive=true;int frames=0;
  long impact0=cameraCounter("impactEvents"),shake0=cameraCounter("shakeFrames");int victory0=server.computeOnServer(s->victories(s.overworld(),s.overworld().players().getFirst(),kind));
  Recorder rec=new Recorder(output,20,begin);recorder=rec;
  int id=-1,step=0;double[] combatMotion={0,0,0};
  COLLATERAL.clear();MOB_HITS.set(0);boolean group2=false,group3=false;
  Set<Integer> motionModes=new TreeSet<>();Vec3 lastBoss=null;double travel=0;int movingSamples=0;
  var samplePath=output.resolveSibling(output.getFileName()+".combat.csv");
  List<String> samples=new ArrayList<>();samples.add("tick,boss_x,boss_y,boss_z,player_x,player_y,player_z,mode,attack,age,player_hp,boss_hp,mob_hits,mob_targets");
  try{
   c.waitFor(mc->mc.player!=null&&(!mc.player.isAlive()||!mc.level.getEntitiesOfClass(OlympianMiniBossEntity.class,mc.player.getBoundingBox().inflate(70),b->b.isAlive()&&b.getKind().ordinal()==kind).isEmpty()),500); require(c.computeOnClient(mc->mc.player.isAlive()),"player defeated before natural awakening");
   id=server.computeOnServer(s->{var l=s.overworld();var list=l.getEntitiesOfClass(OlympianMiniBossEntity.class,new AABB(home,home).inflate(90),b->b.isAlive()&&!b.debug()&&b.getKind().ordinal()==kind);require(list.size()==1,"one naturally awakened boss during fight");var b=list.getFirst();require(b.phase()==1,"one phase");return b.getId();});
   final int actor=id;activeBoss=id;c.waitFor(mc->boss(mc,actor)!=null&&boss(mc,actor).introTicks()==0,250);
   int initialMobs=server.computeOnServer(s->{var l=s.overworld();return spawnMobGroup(l,l.players().getFirst().position(),0);});require(initialMobs>=2,"could not spawn multiple ordinary mobs at court");
   // Count combat time after real awakening. Recording is already running.
   long fightStart=server.computeOnServer(s->s.overworld().getGameTime());
   while(latest<TRIAL){
    View v=view(c,id,home);alive=v.alive;if(!alive)break;if(!v.bossAlive){won=true;break;}
    minHp=Math.min(minHp,v.hp);minBoss=Math.min(minBoss,v.bossHp);if(v.attack>=0)skills.add(v.attack);
    boolean right=(step/5)%2==0;
    // Default battle view is real third-person. Brief first-person section is only for player controls/hit response.
    final boolean third=true;c.runOnClient(mc->{mc.options.setCameraType(third?CameraType.THIRD_PERSON_BACK:CameraType.FIRST_PERSON);});
    if(!group2&&latest>490){group2=true;server.computeOnServer(s->{var l=s.overworld();return spawnMobGroup(l,l.players().getFirst().position(),1);});}
    if(!group3&&latest>970){group3=true;server.computeOnServer(s->{var l=s.overworld();return spawnMobGroup(l,l.players().getFirst().position(),2);});}
    if(v.hp+v.absorption< (attempt==1?12:17)&&v.apples>0){slot(c,2);aim(c,id,false);key(c,o->o.keyUse,34);eats++;}
    else if(v.food<11){slot(c,3);key(c,o->o.keyUse,34);}
    else if(v.homeDistance>29){aimPoint(c,home.add(0,1,0));key(c,o->o.keyUp,14);}
    else if(v.dist>=7&&step%4==0){slot(c,1);aim(c,id,true);key(c,o->o.keyUse,22);c.waitTicks(3);bow++;}
    else if(!third&&v.hp+v.absorption<17&&v.attack>=0&&step%4==0){slot(c,0);move(c,id,false,v.dist<7,right,true,10);blocks++;}
    else if(v.dist>13||Math.abs(v.dy)>3){slot(c,0);move(c,id,true,false,right,false,12);}
    else if(v.dist<4.2&&step%2==0){slot(c,0);aim(c,id,false);key(c,o->o.keyAttack,1);melee++;move(c,id,false,true,right,false,12);}
    else if(v.dist<6){slot(c,0);move(c,id,false,true,right,false,13);}
    else{slot(c,0);move(c,id,step%5==0,false,right,false,14);}
    step++;latest=server.computeOnServer(s->s.overworld().getGameTime()-fightStart);
    final int who=id;var m=server.computeOnServer(s->{var l=s.overworld();var be=l.getEntity(who);var pl=l.players().getFirst();return be instanceof OlympianMiniBossEntity ob?new double[]{ob.getHealth(),pl.getHealth(),ob.confirmedHits(),ob.attackIndex(),ob.getX(),ob.getY(),ob.getZ(),pl.getX(),pl.getY(),pl.getZ(),ob.movementMode(),ob.attackTick()}:new double[]{Double.NaN,pl.getHealth(),0,-1,0,0,0,pl.getX(),pl.getY(),pl.getZ(),0,0};});
    if(Double.isFinite(m[0])){minBoss=Math.min(minBoss,(float)m[0]);Vec3 now=new Vec3(m[4],m[5],m[6]);if(lastBoss!=null){double dd=lastBoss.distanceTo(now);travel+=dd;if(dd>.12)movingSamples++;}lastBoss=now;motionModes.add((int)m[10]);}
    minHp=Math.min(minHp,(float)m[1]);if(m[3]>=0)skills.add((int)m[3]);samples.add(String.format(Locale.ROOT,"%d,%.3f,%.3f,%.3f,%.3f,%.3f,%.3f,%d,%d,%d,%.2f,%.2f,%d,%d",latest,m[4],m[5],m[6],m[7],m[8],m[9],(int)m[10],(int)m[3],(int)m[11],m[1],m[0],MOB_HITS.get(),COLLATERAL.size()));
    
    
   }
   View last=view(c,id,home);alive=last.alive;won=alive&&server.computeOnServer(s->victories(s.overworld(),s.overworld().players().getFirst(),kind)>victory0);minHp=Math.min(minHp,last.hp);if(last.bossAlive)minBoss=Math.min(minBoss,last.bossHp);
   // Full skill usage comes from the natural boss counters, not sampled HUD alone.
   final int endActor=id;var natural=server.computeOnServer(s->{var e=s.overworld().getEntity(endActor);int[] a=new int[5];if(e instanceof OlympianMiniBossEntity ob)for(int k=0;k<5;k++)a[k]=ob.skillUses(k);return a;});for(int k=0;k<5;k++)if(natural[k]>0)skills.add(k);
   c.waitTicks(3);
  }finally{activeBoss=-1;recorder=null;c.waitTicks(3);rec.close();frames=rec.count;try{Files.write(samplePath,samples);}catch(IOException ex){throw new RuntimeException(ex);}}
  float damage=won?OlympianMiniBossEntity.Kind.values()[kind].hp:OlympianMiniBossEntity.Kind.values()[kind].hp-minBoss;
  System.out.println("P120 CAMERA "+site.kind()+" quality="+quality()+" impacts="+(cameraCounter("impactEvents")-impact0)+" shakeFrames="+(cameraCounter("shakeFrames")-shake0)+" config=everterra-olympian-client.properties");
  System.out.printf(Locale.ROOT,"P120 ACTUAL SURVIVAL %s attempt=%d outcome=%s combatTicks=%d minPlayerHP=%.1f bossDamage=%.1f meleeInputs=%d bowShots=%d shieldBursts=%d applesAttempted=%d skillsObserved=%s nativeFrames=%d HP=20%n",site.kind(),attempt,won?"VICTORY":alive?"TIME_LIMIT":"DEFEAT",latest,minHp,damage,melee,bow,blocks,eats,skills,frames);
  System.out.printf(Locale.ROOT,"P127 MOVEMENT %s distance=%.2f movingSamples=%d modes=%s collateralMobs=%d collateralHits=%d%n",site.kind(),travel,movingSamples,motionModes,COLLATERAL.size(),MOB_HITS.get());
  return new Result(alive,won,latest,minHp,damage,melee,bow,blocks,eats,Set.copyOf(skills),frames,COLLATERAL.size(),MOB_HITS.get(),travel,movingSamples);
 }
 static final class ForceWitness{
  final UUID id;final Vec3 initial,direction,center;final String skill,label;boolean vortex;double maxForward,maxInward,maxTangential,minVertical,maxTravel,minRadius;int samples;long firstSample=-1,firstMotion=-1;
  ForceWitness(Entity e,String skill,String label,Vec3 direction,Vec3 center,boolean vortex){id=e.getUUID();initial=e.position();this.skill=skill;this.label=label;this.direction=direction;this.center=center;this.vortex=vortex;minRadius=initial.subtract(center).horizontalDistance();}
 }
 static final class ForceRecorder{
  final List<ForceWitness> probes=new ArrayList<>();final List<String> rows=new ArrayList<>();
  ForceRecorder(){rows.add("game_tick,skill,label,x,y,z,vx,vy,vz,radial_velocity,tangent_velocity,forward_velocity,displacement,radius");}
  void sample(ServerLevel l){for(ForceWitness w:probes){Entity e=l.getEntity(w.id);if(e==null||!e.isAlive())continue;Vec3 at=e.position(),v=e.getDeltaMovement(),in=flatProof(w.center.subtract(at)),tan=new Vec3(-in.z,0,in.x);double r=at.subtract(w.center).horizontalDistance(),q=v.dot(w.direction),vi=v.dot(in),vt=v.dot(tan),dd=at.distanceTo(w.initial);
   if(w.firstSample<0)w.firstSample=l.getGameTime();if(w.firstMotion<0&&dd>.01)w.firstMotion=l.getGameTime();w.samples++;w.maxForward=Math.max(w.maxForward,q);w.maxInward=Math.max(w.maxInward,vi);w.maxTangential=Math.max(w.maxTangential,vt);w.minVertical=Math.min(w.minVertical,v.y);w.maxTravel=Math.max(w.maxTravel,dd);w.minRadius=Math.min(w.minRadius,r);
   rows.add(String.format(Locale.ROOT,"%d,%s,%s,%.3f,%.3f,%.3f,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f,%.3f,%.3f",l.getGameTime(),w.skill,w.label,at.x,at.y,at.z,v.x,v.y,v.z,vi,vt,q,dd,r));
  }}
 }
 static volatile ForceRecorder forceRecorder;
 static Vec3 flatProof(Vec3 d){Vec3 f=new Vec3(d.x,0,d.z);return f.lengthSqr()<1e-7?new Vec3(0,0,1):f.normalize();}
 static void witness(ServerLevel l,ForceRecorder tr,Vec3 point,Vec3 center,Vec3 d,String skill,String label,boolean vortex,boolean golem){
  Entity e;if(golem){var g=EntityTypes.OAK_BOAT.create(l,EntitySpawnReason.TRIGGERED);require(g!=null,"force boat create");e=g;}
  else{var item=new ItemEntity(l,point.x,point.y,point.z,new ItemStack(label.startsWith("DIAMOND")||label.contains("CONTROL")?Items.DIAMOND_BLOCK:Items.GOLD_BLOCK,64));item.setNeverPickUp();e=item;}
  e.setPos(point.x,point.y,point.z);e.setNoGravity(true);e.setDeltaMovement(Vec3.ZERO);e.setCustomName(Component.literal(label));e.setCustomNameVisible(true);FORCE_PROBES.add(e.getUUID());require(l.addFreshEntity(e),"force witness failed to spawn");tr.probes.add(new ForceWitness(e,skill,label,d,center,vortex));
 }
 static void aimSpectator(ClientGameTestContext c,int camera,Vec3 look){c.waitFor(mc->mc.level!=null&&mc.level.getEntity(camera)!=null,250);c.runOnClient(mc->{Entity e=mc.level.getEntity(camera);var v=look.subtract(e.position().add(0,e.getEyeHeight(),0));float yaw=(float)-Math.toDegrees(Math.atan2(v.x,v.z)),pitch=(float)-Math.toDegrees(Math.atan2(v.y,v.horizontalDistance()));e.setYRot(yaw);e.setXRot(pitch);e.yRotO=yaw;e.xRotO=pitch;proofCamera=e.position();proofFocus=look;mc.setCameraEntity(e);mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set(83);if(!mc.gui.hud.isHidden())mc.gui.hud.toggle();});}
 static void controlledWaterProof(ClientGameTestContext c,TestServerContext server,OlympianMiniBossSites.Site site,Path output){
  Vec3 home=Vec3.atBottomCenterOf(site.spawn());long begin=server.computeOnServer(s->s.overworld().getGameTime());Recorder rec=new Recorder(output,10,begin);recorder=rec;ForceRecorder tracker=new ForceRecorder();forceRecorder=tracker;
  try{
   for(int i:Boolean.getBoolean("everterra.qa.whirlpoolOnly")?new int[]{1}:new int[]{1,0,3,4}){
    final int skill=i;var spec=server.computeOnServer(s->{var l=s.overworld();var player=l.players().getFirst();kit(player,2);
     for(var ent:l.getEntitiesOfClass(Entity.class,new AABB(home,home).inflate(95),a->FORCE_PROBES.contains(a.getUUID())||NATURAL_MOBS.contains(a.getUUID())||CAMERAS.contains(a.getUUID())))ent.discard();
     var found=l.getEntitiesOfClass(OlympianMiniBossEntity.class,new AABB(home,home).inflate(95),a->a.isAlive()&&a.getKind()==OlympianMiniBossEntity.Kind.POSEIDON);require(!found.isEmpty(),"Poseidon missing after actual fight");var b=found.getFirst();b.setDebug(true);b.debugPhase(1);b.setPos(home);b.setDeltaMovement(Vec3.ZERO);
     Vec3 target=home.add(0,0,12);
     boolean natural=Boolean.getBoolean("everterra.qa.whirlpoolOnly");
     if(natural){
      // A real shallow still-water basin only in the copied test arena; all boats retain vanilla gravity/buoyancy.
      BlockPos c0=BlockPos.containing(target);
      for(int x=-14;x<=14;x++)for(int z=-14;z<=14;z++){
       BlockPos p0=c0.offset(x,0,z);
       l.setBlock(p0.below(),net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES.defaultBlockState(),3);
       boolean rim=Math.abs(x)==14||Math.abs(z)==14;
       l.setBlock(p0,rim?net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState():net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(),3);
       if(rim)l.setBlock(p0.above(),net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(),3);
      }
     }
     tp(l,player,target,180);require(b.debugCast(player,skill),"real production water skill trigger");double f=b.waterScale(),r=14*f;Vec3 center=skill==1?b.attackTarget():skill==4?home:b.attackOrigin(),dir=b.attackDirection(),side=new Vec3(-dir.z,0,dir.x);
     if(skill==1&&natural){
       require(b.hasWaterSource(),"wet vortex test must have a real water source");
       var boat=EntityTypes.OAK_BOAT.create(l,EntitySpawnReason.TRIGGERED);require(boat!=null,"normal boat");
       Vec3 at=center.add(-r*.68,1.10,0);boat.setPos(at.x,at.y,at.z);boat.setDeltaMovement(Vec3.ZERO);boat.setNoGravity(false);boat.setCustomName(Component.literal("BOAT NORMAL GRAVITY"));boat.setCustomNameVisible(true);FORCE_PROBES.add(boat.getUUID());require(l.addFreshEntity(boat),"normal boat spawn");require(!boat.isNoGravity(),"normal boat gravity disabled");
       tracker.probes.add(new ForceWitness(boat,"Whirlpool","BOAT NORMAL GRAVITY",dir,center,true));
       witness(l,tracker,center.add(0,1.2,r+4),center,dir,"Whirlpool","DIAMOND OUTSIDE CONTROL",true,false);
       System.out.println("P128 REAL WET VORTEX with vanilla boat gravity and buoyancy, factor="+b.waterScale());
     }else if(skill==1){witness(l,tracker,center.add(r*.66,.65*f,0),center,dir,"Whirlpool","GOLD AIR PROBE",true,false);witness(l,tracker,center.add(-r*.63,.65*f,0),center,dir,"Whirlpool","BOAT IN VORTEX",true,true);witness(l,tracker,center.add(r+3,.65*f,0),center,dir,"Whirlpool","DIAMOND OUTSIDE CONTROL",true,false);}
     else if(skill==0||skill==3){double front=skill==0?6*f:9*f;String name=skill==0?"Tidal Spear":"Abyssal Wall";Vec3 test=center.add(dir.scale(front));witness(l,tracker,test.add(0,.14,0),center,dir,name,"GOLD IN FRONT",false,false);witness(l,tracker,test.add(side.scale(-1.7*f)).add(0,.14,0),center,dir,name,"BOAT IN FRONT",false,true);witness(l,tracker,test.add(side.scale(skill==3?3.8*f:10*f)).add(0,.14,0),center,dir,name,"DIAMOND SAFE CONTROL",false,false);if(skill==3)witness(l,tracker,test.add(side.scale(17.5*f)).add(0,.14,0),center,dir,name,"OUTSIDE CONTROL",false,false);}
     else{Vec3 test=center.add(side.scale(9*f));witness(l,tracker,test.add(0,.10,0),center,flatProof(test.subtract(center)),"World Flood","GOLD IN FLOOD",false,false);Vec3 boatPos=test.add(dir.scale(-2*f)).add(0,.15,0);witness(l,tracker,boatPos,center,flatProof(boatPos.subtract(center)),"World Flood","BOAT IN FLOOD",false,true);witness(l,tracker,center.add(dir.scale(9*f)).add(0,.10,0),center,dir,"World Flood","DIAMOND ROTATING WEDGE",false,false);witness(l,tracker,center.add(dir.scale(38*f+4)).add(0,.10,0),center,dir,"World Flood","DIAMOND OUTSIDE CONTROL",false,false);}
     // Keep normal Survival participant outside the targeted footprint; no stationary immunity or fake push.
     tp(l,player,home.add(-21,0,-15),0);Vec3 look=skill==1?center:skill==4?home:center.add(dir.scale(9*f));Vec3 cp=look.add(-14,10,-9);if(skill==1)cp=natural?look.add(-4,21,-11):look.add(-10,10,-15);if(skill==4)cp=look.add(-19,17,-17);
     var cam=EntityTypes.ARMOR_STAND.create(l,EntitySpawnReason.TRIGGERED);require(cam!=null,"camera create");cam.setInvisible(true);cam.setNoGravity(true);cam.setPos(cp.x,cp.y,cp.z);CAMERAS.add(cam.getUUID());l.addFreshEntity(cam);return new Object[]{cam.getId(),look,l.getGameTime(),b.attackDuration(),f};});
    int camera=(Integer)spec[0];Vec3 look=(Vec3)spec[1];long start=(Long)spec[2];int duration=(Integer)spec[3];aimSpectator(c,camera,look);c.waitFor(mc->mc.level!=null&&mc.level.getGameTime()>=start+duration+4,450);
    c.runOnClient(mc->{proofCamera=null;proofFocus=null;mc.setCameraEntity(mc.player);mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);if(mc.gui.hud.isHidden())mc.gui.hud.toggle();});
   }
  }finally{c.runOnClient(mc->{proofCamera=null;proofFocus=null;mc.setCameraEntity(mc.player);mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);if(mc.gui.hud.isHidden())mc.gui.hud.toggle();});recorder=null;forceRecorder=null;c.waitTicks(4);rec.close();try{Files.write(output.resolveSibling("poseidon-force-probes.csv"),tracker.rows);}catch(IOException ex){throw new RuntimeException(ex);}}
  for(ForceWitness w:tracker.probes){System.out.printf(Locale.ROOT,"P127 FORCE %s %s samples=%d travel=%.3f in=%.4f tang=%.4f down=%.4f forward=%.4f radialDrop=%.3f%n",w.skill,w.label,w.samples,w.maxTravel,w.maxInward,w.maxTangential,w.minVertical,w.maxForward,w.initial.subtract(w.center).horizontalDistance()-w.minRadius);
   require(w.samples>12,"no real force witness samples "+w.label);if(w.label.equals("DIAMOND ROTATING WEDGE")){long dt=w.firstMotion-w.firstSample;System.out.println("P128 ROTATING WEDGE FIRST CONTACT relativeTick="+dt+" (first two beats safe; third beat rotates into witness)");require(dt>=106&&dt<=132,"rotating safe wedge contacts before its visible third wave or never contacts: "+dt);}
   else if(w.label.contains("CONTROL")){require(w.maxTravel<.20,"outside or safe notch witness moved: "+w.skill+" "+w.maxTravel);}
   else if(w.label.equals("BOAT NORMAL GRAVITY")){require(w.maxInward>.025&&w.maxTangential>.025&&w.initial.subtract(w.center).horizontalDistance()-w.minRadius>.4&&w.maxTravel>.5,"normal gravity boat did not physically rotate/inward");}
   else if((w.label.startsWith("GOLD")||w.label.startsWith("BOAT"))&&w.vortex){require(w.maxInward>.025&&w.maxTangential>.025&&w.minVertical<-.01&&w.initial.subtract(w.center).horizontalDistance()-w.minRadius>.4,"missing one axis of real vortex force");}
   else if(w.label.startsWith("GOLD")||w.label.startsWith("BOAT")){require(w.maxForward>.045&&w.maxTravel>.22,"no real forward wave impulse "+w.skill);}}
  System.out.println("P127 FORCE PASS real radial + rotational + downward vortex; wave impulses; safe and outside controls");
 }
 static final String[] ART_IDS={"raw_nephrite","polished_nephrite","cloudjade_shard","stormshard","aether_crystal","copper_concentrate","adamant_ingot","divine_ichor","titan_alloy","clockwork_shard","origin_glass","collapsed_star","athena_emblem","ares_emblem","hephaestus_emblem","hermes_emblem","artemis_emblem","hera_emblem","aphrodite_emblem","demeter_emblem","hestia_emblem","apollo_emblem","dionysus_emblem","pandora_emblem","ananke_emblem","thunderheart","abyssal_pearl","stygian_soul","crown_of_eternity","titan_heart","chaos_core","zeus_seal","poseidon_seal","hades_seal","oath_seal","tide_seal","dawn_seal","titan_writ","titans_witness","void_germ","origin_sigil","jade_seal","jade_bowl","penglai_seal","fangzhang_seal","yingzhou_seal","aegis_mantle","sovereign_signet","forgeheart_gauntlet","cestus_of_desire","harvest_ring","hearthbound_charm","jade_pendant","jade_ring","jade_bracelet","thunder_pendant","frostcore_ring","lyre_of_the_sun","thyrsian_chalice","pandoras_pithos","fatebound_spindle","tideward_pearl","longevity_elixir"};
 static void shot(ClientGameTestContext c,Path root,String name){
  var done=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){Files.createDirectories(root);img.writeToFile(root.resolve(name+".png"));done.complete(null);}catch(Throwable e){done.completeExceptionally(e);}}));c.waitFor(mc->done.isDone(),160);done.join();
 }
 @Override public void runTest(ClientGameTestContext c){
  Path root=c.computeOnClient(mc->mc.gameDirectory.toPath()).resolve("item-review");
  c.runOnClient(mc->{mc.options.renderDistance().set(4);mc.options.simulationDistance().set(4);mc.options.framerateLimit().set(30);mc.options.enableVsync().set(false);mc.options.guiScale().set(3);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);});
  try(var world=open(c)){
   var server=world.getServer();server.runCommand("gamemode creative @a");server.runCommand("weather clear 100000");server.runCommand("time set 6000");c.waitTicks(12);
   c.runOnClient(mc->{
    net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(mc.player.connection.enabledFeatures(),true,mc.player.connection.registryAccess());
    var expected=Map.of("weapons",7,"armor",4,"accessories",17,"materials",30,"blocks",20,"boss_rituals",24);
    var seen=new HashSet<String>();int tabs=0;
    for(var tab:BuiltInRegistries.CREATIVE_MODE_TAB){var key=BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab);if(!key.getNamespace().equals("everterra_next"))continue;
     require(expected.containsKey(key.getPath())&&tab.getDisplayItems().size()==expected.get(key.getPath()),"group count "+key);
     for(var stack:tab.getDisplayItems())require(seen.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()),"duplicate tab item");
     tabs++;
    }
    require(tabs==6&&seen.size()==102,"creative registry count");
    int checks=0;
    for(String id:ART_IDS){
     var item=BuiltInRegistries.ITEM.getValue(Identifier.parse("everterra_next:"+id));require(item!=Items.AIR,"missing actual item "+id);var stack=new ItemStack(item);
     var dims=new StringBuilder();
     for(var context:List.of(ItemDisplayContext.GUI,ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)){
      var state=new net.minecraft.client.renderer.item.ItemStackRenderState();mc.getItemModelResolver().updateForLiving(state,stack,context,mc.player);require(!state.isEmpty(),"empty baked state "+id+" "+context);
      var b=state.getModelBoundingBox();require(Double.isFinite(b.getXsize()+b.getYsize()+b.getZsize()),"nonfinite model "+id);
      dims.append(context.getSerializedName()).append(":").append(String.format(Locale.ROOT,"%.2f/%.2f/%.2f",b.getXsize(),b.getYsize(),b.getZsize())).append(" ");
      checks++;
     }
     System.out.println("P132 BAKED "+id+" "+dims);
    }
    require(checks==189,"189 actual context states");System.out.println("P132 NATIVE PASS "+checks+" GUI and hand baked states; 6 tabs, 102 items");
   });
   for(String name:List.of("materials","accessories","boss_rituals","weapons","armor")){
    c.runOnClient(mc->{var tab=BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.parse("everterra_next:"+name));var screen=new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(mc.player,mc.player.connection.enabledFeatures(),true);
     mc.gui.setScreen(screen);var api=(net.fabricmc.fabric.api.client.creativetab.v1.FabricCreativeModeInventoryScreen)screen;api.setSelectedTab(tab);require(api.getSelectedTab()==tab,"actual tab selection "+name);});
    c.waitTicks(6);shot(c,root,"creative-"+name);c.runOnClient(mc->mc.gui.setScreen(null));
   }
   // Real held examples, ordinary material sprite and original accessory model.
   c.runOnClient(mc->{mc.options.setCameraType(CameraType.FIRST_PERSON);mc.options.fov().set(74);});server.runCommand("tp @p -54683.5 261 -5417.5 0 0");
   for(String id:List.of("adamant_ingot","stormshard","abyssal_pearl","jade_ring","pandoras_pithos")){
    server.computeOnServer(sv->{var player=sv.overworld().players().getFirst();player.getInventory().setSelectedSlot(0);player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse("everterra_next:"+id))));return true;});
    c.waitTicks(16);shot(c,root,"held-"+id);
   }
   System.out.println("ALPHA PASS P132 INVENTORY MODEL REVIEW");
  }
 }
}
