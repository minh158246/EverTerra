package everterra.alpha;

import com.everterra.next.boss.OlympusBossEntity;
import com.everterra.next.boss.OlympusBosses;
import com.everterra.next.worldgen.OlympusTemples;
import net.minecraft.core.BlockPos;
import com.everterra.next.mining.OlympianWeapons;
import com.everterra.next.mining.OlympianMaterials;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.minecraft.client.Options;
import net.minecraft.client.KeyMapping;

/** Survival-only real input playtest. Equipment/spawn are prepared in an isolated flat world;
 * after the introduction no commands alter health, position, effects, boss state or damage. */
public final class AlphaClientTest implements FabricClientGameTest {
 record View(double distance,double vertical,float hp,float absorption,float bossHP,boolean alive,boolean bossAlive,int apples,int food) {}
 record Measure(double distance,float hp,float bossHP,int phase,int skill,int age,int hits,boolean playerAlive,boolean bossAlive) {}
 static void check(boolean ok,String s){if(!ok)throw new IllegalStateException(s);}
 static OlympusBossEntity boss(net.minecraft.client.Minecraft mc,int id){return mc.level!=null&&mc.level.getEntity(id) instanceof OlympusBossEntity b?b:null;}
 static void shot(ClientGameTestContext c,Path name){
  var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(name);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));
  c.waitFor(mc->f.isDone(),200);f.join();
 }
 static void key(ClientGameTestContext c,Function<Options,KeyMapping> k,int ticks){
  c.getInput().holdKey(k);try{c.waitTicks(ticks);}finally{c.getInput().releaseKey(k);}
 }
 static void slot(ClientGameTestContext c,int i){key(c,o->o.keyHotbarSlots[i],1);c.waitTicks(1);}
 static void aim(ClientGameTestContext c,int id,boolean bow){
  c.runOnClient(mc->{var b=boss(mc,id);var p=mc.player;if(b==null||p==null)return;var delta=b.position().add(0,b.getBbHeight()*.52,0).subtract(p.getEyePosition());
   float yaw=(float)Math.toDegrees(-Math.atan2(delta.x,delta.z)),pitch=(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance()));
   if(bow)pitch-=Math.min(13f,(float)delta.horizontalDistance()*.20f);
   p.setYRot(yaw);p.setXRot(pitch);});
 }
 static View view(ClientGameTestContext c,int id){
  return c.computeOnClient(mc->{var p=mc.player;var b=boss(mc,id);
   if(p==null)return new View(0,0,0,0,0,false,false,0,0);
   return new View(b==null?999:p.distanceTo(b),b==null?0:b.getY()-p.getY(),p.getHealth(),p.getAbsorptionAmount(),b==null?0:b.effectiveHealth(),p.isAlive(),b!=null&&b.isAlive(),p.getInventory().getItem(3).getCount(),p.getFoodData().getFoodLevel());});
 }
 static ItemStack enchanted(ServerPlayer p,Item item,ResourceKey<Enchantment> key,int level){
  var stack=new ItemStack(item);stack.enchant(p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key),level);return stack;
 }
 static void kit(ServerPlayer p,boolean chaos){
  p.getInventory().clearContent();
  p.setItemSlot(EquipmentSlot.HEAD,enchanted(p,Items.NETHERITE_HELMET,Enchantments.PROTECTION,4));
  p.setItemSlot(EquipmentSlot.CHEST,enchanted(p,Items.NETHERITE_CHESTPLATE,Enchantments.PROTECTION,4));
  p.setItemSlot(EquipmentSlot.LEGS,enchanted(p,Items.NETHERITE_LEGGINGS,Enchantments.PROTECTION,4));
  p.setItemSlot(EquipmentSlot.FEET,enchanted(p,Items.NETHERITE_BOOTS,Enchantments.PROTECTION,4));
  p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.TOTEM_OF_UNDYING));
  p.getInventory().setItem(0,enchanted(p,chaos?OlympianWeapons.CRONUS_SCYTHE:OlympianWeapons.HADES_BIDENT,Enchantments.SHARPNESS,5));
  p.getInventory().setItem(1,new ItemStack(OlympianWeapons.ZEUS_THUNDERBOLT));
  p.getInventory().setItem(2,enchanted(p,Items.BOW,Enchantments.POWER,5));
  p.getInventory().setItem(3,new ItemStack(Items.GOLDEN_APPLE,8));
  p.getInventory().setItem(4,new ItemStack(Items.COOKED_BEEF,16));
  p.getInventory().setItem(9,new ItemStack(Items.ARROW,64));
  p.getInventory().setSelectedSlot(0);
  p.setHealth(p.getMaxHealth());p.getFoodData().setFoodLevel(20);p.getFoodData().setSaturation(20);
  p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();
 }
 static ItemStack offering(MinecraftServer s,ServerPlayer p,boolean chaos){
  if(chaos){
   // ONLY initial isolated test-world eligibility. The actual item use, altar consumption, boss intro,
   // damage, movement and defeat thereafter use the production server paths. Dedicated audit checks earned Germ.
   try{var cls=Class.forName("com.everterra.next.boss.BossLedger");var get=cls.getDeclaredMethod("get",ServerLevel.class);get.setAccessible(true);var ledger=get.invoke(null,s.overworld());var write=cls.getDeclaredMethod("write",String.class,UUID.class,int.class);write.setAccessible(true);write.invoke(ledger,"won_cronus",p.getUUID(),1);write.invoke(ledger,"germ",p.getUUID(),1);}
   catch(Exception e){throw new IllegalStateException("isolated prior-victory fixture",e);}
   System.out.println("PLAYTEST FIXTURE ONLY: Chaos prior Cronus victory and earned Germ right prepared before combat; dedicated legitimate progression tested separately.");
   return new ItemStack(OlympusBosses.VOID_GERM);
  }
  var key=ResourceKey.create(Registries.RECIPE,Identifier.parse("everterra_next:titan_writ"));
  var recipe=(CraftingRecipe)s.getRecipeManager().byKey(key).orElseThrow().value();
  var grid=CraftingInput.of(3,3,Arrays.stream(new Item[]{OlympusBosses.OATH_SEAL,OlympusBosses.TIDE_SEAL,OlympusBosses.DAWN_SEAL,OlympianMaterials.ADAMANT,Items.PAPER,OlympianMaterials.ADAMANT,null,Items.ECHO_SHARD,null}).map(i->i==null?ItemStack.EMPTY:new ItemStack(i)).toList());
  check(recipe.matches(grid,s.overworld()),"actual Titan Writ recipe");var crafted=recipe.assemble(grid);check(crafted.is(OlympusBosses.TITAN_WRIT),"actual writ crafted");return crafted;
 }
 static void aimBlock(ClientGameTestContext c,BlockPos pos){c.runOnClient(mc->{var p=mc.player;var d=Vec3.atCenterOf(pos).subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(-Math.atan2(d.x,d.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));});}
 static void burst(ClientGameTestContext c,int id,boolean approach,boolean retreat,boolean right,boolean shoot,int ticks){
  Function<Options,KeyMapping> strafe=right?o->o.keyRight:o->o.keyLeft;
  c.getInput().holdKey(strafe);
  if(approach)c.getInput().holdKey(o->o.keyUp);
  if(retreat)c.getInput().holdKey(o->o.keyDown);
  if(approach)c.getInput().holdKey(o->o.keySprint);
  if(shoot)c.getInput().holdKey(o->o.keyAttack);
  try{for(int j=0;j<ticks;j+=4){aim(c,id,false);c.waitTicks(Math.min(4,ticks-j));}}
  finally{if(shoot)c.getInput().releaseKey(o->o.keyAttack);if(approach){c.getInput().releaseKey(o->o.keyUp);c.getInput().releaseKey(o->o.keySprint);}if(retreat)c.getInput().releaseKey(o->o.keyDown);c.getInput().releaseKey(strafe);}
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
 public void runTest(ClientGameTestContext c){
  var dir=c.computeOnClient(mc->mc.gameDirectory.toPath());
  boolean temple=Boolean.getBoolean("everterra.alpha.bossTemplePlaytest");
  var preset=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse(temple?"everterra_next:everterra":"minecraft:flat"));
  c.runOnClient(mc->{mc.options.renderDistance().set(5);mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(35);mc.options.enableVsync().set(false);mc.options.fov().set(80);mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);mc.options.setCameraType(CameraType.FIRST_PERSON);});
  for(boolean chaos:new boolean[]{false,true}){
   String name=chaos?"chaos":"cronus"; final int maxTicks=Integer.getInteger("everterra.alpha.bossTrialTicks",3000);
   try(var world=Boolean.getBoolean("everterra.alpha.bossArenaReplay")?openArenaReplay(c,chaos?"ArenaChaos":"ArenaCronus"):c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Survival playtest "+name);s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(preset)).findFirst().orElseThrow());}).create()){
    var server=world.getServer();
    c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);c.waitTicks(30);
    server.runCommand("gamerule minecraft:spawn_mobs false");
    server.runCommand("weather clear 100000");
    server.runCommand("time set "+(chaos?13000:6000));
    int floorY,side;BlockPos marker;
    if(temple){
     var site=server.computeOnServer(s->{var l=s.overworld();var site0=OlympusTemples.nearest(l,new BlockPos(0,100,0),chaos?5:6,131072);check(site0!=null,"natural boss temple found");return new BlockPos(site0.x(),site0.y(),site0.z());});
     var altar=site.offset(0,1,0);marker=altar;
     floorY=site.getY()+1;side=1;
     server.runCommand("gamemode spectator @p");
     server.runCommand("tp @p "+(altar.getX()+.5)+" "+(altar.getY()+5)+" "+(altar.getZ()+.5)+" 180 5");
     c.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-altar.getX())<2&&Math.abs(mc.player.getZ()-altar.getZ())<2&&mc.level.hasChunk(altar.getX()>>4,altar.getZ()>>4),3600);c.waitTicks(90);
     server.computeOnServer(s->{var l=s.overworld();check(l.getBlockState(altar).is(chaos?OlympusBosses.CHAOS_ALTAR:OlympusBosses.CRONUS_ALTAR),"new altar at expected generated marker");return true;});
     shot(c,dir.resolve(name+"-new-temple-altar.png"));
     server.runCommand("gamemode creative @p");
     server.runCommand("tp @p "+(altar.getX()+3.5)+" "+floorY+" "+(altar.getZ()+.5)+" 90 20");c.waitTicks(10);
     System.out.println("PLAYTEST ACTUAL ARENA "+name+" center="+site+" altar="+altar);
    }else{
     floorY=110;side=-1;marker=BlockPos.ZERO;
    server.runCommand("fill -68 109 -68 68 109 68 minecraft:polished_deepslate");
    server.runCommand("fill -50 109 -50 50 109 50 minecraft:chiseled_deepslate");
    for(int n=-44;n<=44;n+=22){server.runCommand("fill "+n+" 109 -50 "+n+" 109 50 minecraft:cut_copper");server.runCommand("fill -50 109 "+n+" 50 109 "+n+" minecraft:cut_copper");}
    server.runCommand("tp @p 0.5 110 -10.5 0 0");c.waitTicks(10);
    }
    final int id;
    if(temple){
     server.computeOnServer(s->{var p=s.overworld().players().getFirst();kit(p,chaos);p.getInventory().setItem(5,offering(s,p,chaos));p.setGameMode(GameType.SURVIVAL);return true;});
     c.waitTicks(5);slot(c,5);aimBlock(c,marker);c.waitTicks(3);
     check(c.computeOnClient(mc->mc.player.getMainHandItem().is(chaos?OlympusBosses.VOID_GERM:OlympusBosses.TITAN_WRIT)),"held actual summon offering");
     shot(c,dir.resolve(name+"-altar-before-offering.png"));
     key(c,o->o.keyUse,2);c.waitTicks(2);
     c.waitFor(mc->mc.level!=null&&mc.player!=null&&!mc.level.getEntitiesOfClass(OlympusBossEntity.class,mc.player.getBoundingBox().inflate(90),b->b.isAlive()&&b.isChaos()==chaos).isEmpty(),500);
     id=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var list=l.getEntitiesOfClass(OlympusBossEntity.class,p.getBoundingBox().inflate(90),b->b.isAlive()&&b.isChaos()==chaos);check(list.size()==1,"one real naturally summoned boss");var b=list.getFirst();
      check(!b.debug(),"legitimate altar not command-spawn");check(b.ritualOrigin().distanceTo(Vec3.atBottomCenterOf(marker))<=1.2,"ritual origin at generated altar");check(chaos?p.getInventory().getItem(5).isEmpty():p.getInventory().getItem(5).is(OlympusBosses.TITAN_WRIT),"correct offering retention or consumption");return b.getId();});
     System.out.println("PLAYTEST REAL ALTAR USE PASS "+name+" correct offering behavior (reusable Writ / consumed Germ) and actual survival boss at "+marker);
     aim(c,id,false);shot(c,dir.resolve(name+"-ritual-activated.png"));
     slot(c,0);
     // Approach over the actual generated temple floor using normal input, not teleportation.
     c.getInput().holdKey(o->o.keyUp);c.getInput().holdKey(o->o.keySprint);
     try{for(int n=0;n<45&&view(c,id).distance()>10;n+=5){aim(c,id,false);c.waitTicks(5);}}
     finally{c.getInput().releaseKey(o->o.keyUp);c.getInput().releaseKey(o->o.keySprint);}
     aim(c,id,false);shot(c,dir.resolve(name+"-ritual-awakening.png"));
    }else{
     server.runCommand("execute as @p at @s run everterra boss test "+name);
     id=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var list=l.getEntitiesOfClass(OlympusBossEntity.class,p.getBoundingBox().inflate(30),b->b.isAlive()&&b.isChaos()==chaos);
      check(list.size()==1,"real test boss");var b=list.getFirst();kit(p,chaos);p.teleportTo(l,b.getX(),floorY,b.getZ()+side*16,Set.of(),side>0?180f:0f,0f,false);p.resetFallDistance();return b.getId();});
     c.waitFor(mc->boss(mc,id)!=null,200);
    }
    c.waitFor(mc->boss(mc,id)!=null&&boss(mc,id).introTicks()==0,250);
    final float start=server.computeOnServer(s->((OlympusBossEntity)s.overworld().getEntity(id)).effectiveHealth());
    long t0=server.computeOnServer(s->s.overworld().getGameTime());
    if(!temple)server.computeOnServer(s->{var p=s.overworld().players().getFirst();p.setGameMode(GameType.SURVIVAL);return true;});c.waitTicks(3);aim(c,id,false);
    shot(c,dir.resolve(name+"-survival-start.png"));
    var seenSkills=new java.util.TreeSet<Integer>();var capturedSkills=new java.util.HashSet<Integer>(); int step=0,melee=0,magic=0,bow=0,eats=0,skillUses=0,castCount=0,minGap=999,lastCast=-1,lastAge=-1,lastEnd=-1,maxPhase=1,maxHits=0;
    float lowest=20,minBoss=start;long elapsed=0;boolean died=false,won=false;
    while(elapsed<maxTicks){
     View v=view(c,id);if(!v.alive()){died=true;break;}if(!v.bossAlive()){break;}
     boolean right=(step/5)%2==0;
     if(v.hp()+v.absorption()<=10&&v.apples()>0){slot(c,3);key(c,o->o.keyUse,34);eats++;}
     else if(v.food()<13){slot(c,4);key(c,o->o.keyUse,34);}
     else if(v.distance()>20&&step%3==0){slot(c,2);aim(c,id,true);key(c,o->o.keyUse,23);c.waitTicks(3);bow++;}
     else if(v.distance()>7.5||v.vertical()>3.5){
      slot(c,1);aim(c,id,false);
      if(step%5==0){key(c,o->o.keyUse,1);skillUses++;}
      burst(c,id,v.distance()>11,v.distance()<6,right,true,10);magic++;
     }else{
      slot(c,0);aim(c,id,false);
      if(step%6==0){key(c,o->o.keyUse,1);skillUses++;}
      burst(c,id,v.distance()>4.5,v.distance()<2.6,right,true,10);melee++;
     }
     final long tickBase=t0;
     Measure m=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var ent=l.getEntity(id);var b=ent instanceof OlympusBossEntity o?o:null;return new Measure(b==null?0:p.distanceTo(b),p.getHealth(),b==null?Float.NaN:b.effectiveHealth(),b==null?0:b.phase(),b==null?-1:b.attackIndex(),b==null?0:b.attackTick(),b==null?0:b.confirmedHits(),p.isAlive(),b!=null&&b.isAlive());});
     elapsed=server.computeOnServer(s->s.overworld().getGameTime()-tickBase);
     lowest=Math.min(lowest,m.hp());if(Float.isFinite(m.bossHP()))minBoss=Math.min(minBoss,m.bossHP());maxPhase=Math.max(maxPhase,m.phase());maxHits=Math.max(maxHits,m.hits());
     if(m.skill()>=0)seenSkills.add(m.skill());if(m.skill()>=0&&(lastCast!=m.skill()||m.age()<lastAge)){castCount++;if(lastEnd>=0)minGap=Math.min(minGap,(int)elapsed-lastEnd);lastEnd=-1;}
     if(m.skill()<0&&lastCast>=0)lastEnd=(int)elapsed;
     lastCast=m.skill();lastAge=m.age();
     if(step%10==0)System.out.printf(Locale.ROOT,"PLAYTEST SAMPLE %s tick=%d bossHP=%.1f playerHP=%.1f dist=%.1f phase=%d skill=%d hits=%d%n",name,elapsed,m.bossHP(),m.hp(),m.distance(),m.phase(),m.skill(),m.hits());
     int visible=c.computeOnClient(mc->{var b=boss(mc,id);return b!=null&&b.isCasting()&&b.attackTick()>=b.windupTicks()+1&&b.attackTick()<b.windupTicks()+b.activeTicks()?b.attackIndex():-1;});
     if(visible>=0&&capturedSkills.add(visible))shot(c,dir.resolve(String.format("%s-natural-skill-%02d.png",name,visible+1)));
     if(step%30==15)shot(c,dir.resolve(name+"-survival-"+step+".png"));
     if(!m.playerAlive()){died=true;break;}if(!m.bossAlive()){won=m.bossHP()<=0;break;}
     if(++step>420)break;
    }
    Measure end=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var ent=l.getEntity(id);var b=ent instanceof OlympusBossEntity o?o:null;return new Measure(b==null?0:p.distanceTo(b),p.getHealth(),b==null?Float.NaN:b.effectiveHealth(),b==null?0:b.phase(),b==null?-1:b.attackIndex(),b==null?0:b.attackTick(),b==null?0:b.confirmedHits(),p.isAlive(),b!=null&&b.isAlive());});
    died|=!end.playerAlive();won|=!end.bossAlive()&&end.bossHP()<=0&&!died;
    lowest=Math.min(lowest,end.hp());if(Float.isFinite(end.bossHP()))minBoss=Math.min(minBoss,end.bossHP());maxHits=Math.max(maxHits,end.hits());
    shot(c,dir.resolve(name+"-survival-end.png"));
    System.out.printf(Locale.ROOT,"PLAYTEST RESULT %s outcome=%s ticks=%d bossStart=%.1f bossEnd=%.1f bossMin=%.1f playerEnd=%.1f minPlayerHP=%.1f maxPhase=%d confirmedBossHits=%d observedCasts=%d meleeBursts=%d magicBursts=%d bowShots=%d appleAttempts=%d manualSkillAttempts=%d%n",name,died?"DEFEAT":won?"VICTORY":!end.bossAlive()?"TARGET_LOST":"TIME_LIMIT",elapsed,start,end.bossHP(),minBoss,end.hp(),lowest,maxPhase,maxHits,castCount,melee,magic,bow,eats,skillUses);
    System.out.println("PLAYTEST NATURAL SKILLS "+name+" seen="+seenSkills+" capturedActive="+new java.util.TreeSet<>(capturedSkills));
    check(melee+magic+bow>0&&minBoss<start,"player real combat input did actual damage "+name);
    check(maxHits>0||lowest<20||won,"boss actually threatened player "+name);
   }
  }
  System.out.println("ALPHA PASS equipped Survival input playtest: both bosses, real combat and normal inventory consumption; outcome logged separately");
 }
}










