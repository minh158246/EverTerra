package everterra.alpha;
import com.everterra.next.boss.*;
import com.everterra.next.worldgen.*;
import com.everterra.next.client.OlympianMiniBossRenderer;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
public final class AlphaClientTest implements FabricClientGameTest {
 static void ck(boolean a,String m){if(!a)throw new IllegalStateException(m);}
 static void shot(ClientGameTestContext c,Path p){var f=new CompletableFuture<Void>();c.runOnClient(mc->Screenshot.takeScreenshot(mc.gameRenderer.mainRenderTarget(),img->{try(img){img.writeToFile(p);f.complete(null);}catch(Exception e){f.completeExceptionally(e);}}));c.waitFor(mc->f.isDone(),160);f.join();}
 static void arrive(ClientGameTestContext c,int x,int z){c.waitFor(mc->mc.player!=null&&mc.level!=null&&Math.abs(mc.player.getX()-x)<3&&Math.abs(mc.player.getZ()-z)<3&&mc.level.hasChunk(x>>4,z>>4),3600);c.waitTicks(100);}
 static void tp(ServerLevel l,ServerPlayer p,BlockPos pos,int dx,int dz,float yaw,float pitch){
  p.teleportTo(l,pos.getX()+dx+.5,pos.getY(),pos.getZ()+dz+.5,Set.of(),yaw,pitch,false);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);
 }
 static void prep(ServerLevel l,ServerPlayer p,BlockPos pos,int dx,int dz){
  tp(l,p,pos,dx,dz,180,0);p.setGameMode(GameType.SURVIVAL);p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);p.setHealth(p.getMaxHealth());
 }
 static int inv(ServerPlayer p,Item it){int n=0;for(int j=0;j<p.getInventory().getContainerSize();j++){var s=p.getInventory().getItem(j);if(s.is(it))n+=s.getCount();}return n;}
 static void collect(ServerLevel l,ServerPlayer p,Item item,Vec3 center){
   var items=l.getEntitiesOfClass(ItemEntity.class,new AABB(center,center).inflate(20),e->e.getItem().is(item));ck(!items.isEmpty(),"missing physical trophy "+item);
   var e=items.getFirst();p.teleportTo(l,e.getX(),e.getY(),e.getZ(),Set.of(),0,0,false);e.playerTouch(p);
 }
 static InteractionResult use(ServerLevel l,ServerPlayer p,BlockPos b,ItemStack item){
  // Invoke the real block state without overwriting the selected trophy slot.
  var hit=new BlockHitResult(Vec3.atCenterOf(b),Direction.UP,b,false);
  return item.isEmpty()?l.getBlockState(b).useWithoutItem(l,p,hit):l.getBlockState(b).useItemOn(item,l,p,InteractionHand.MAIN_HAND,hit);
 }
 static boolean ok(InteractionResult r){return r==InteractionResult.SUCCESS||r==InteractionResult.SUCCESS_SERVER;}
 static OlympusBossEntity big(ServerLevel l,BlockPos center,boolean chaos){return l.getEntitiesOfClass(OlympusBossEntity.class,new AABB(Vec3.atCenterOf(center),Vec3.atCenterOf(center)).inflate(80),b->b.isAlive()&&b.isChaos()==chaos).stream().findFirst().orElse(null);}
 static OlympianMiniBossEntity mini(ServerLevel l,BlockPos center){return l.getEntitiesOfClass(OlympianMiniBossEntity.class,new AABB(Vec3.atCenterOf(center),Vec3.atCenterOf(center)).inflate(90),b->b.isAlive()).stream().findFirst().orElse(null);}
 public void runTest(ClientGameTestContext c){
  var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:everterra"));
  var root=c.computeOnClient(mc->mc.gameDirectory.toPath());
  c.runOnClient(mc->{mc.options.renderDistance().set(6);mc.options.simulationDistance().set(6);mc.options.framerateLimit().set(35);mc.options.enableVsync().set(false);mc.options.fov().set(78);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Preview117 isolated rites audit");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,3600);
   server.runCommand("gamemode spectator @a");server.runCommand("difficulty normal");server.runCommand("time set 6000");server.runCommand("weather clear 100000");
   var temples=server.computeOnServer(s->OlympusTemples.catalog(s.overworld(),BlockPos.ZERO,131072));
   ck(temples.size()==7,"catalog");
   var sites=server.computeOnServer(s->List.of(OlympianMiniBossSites.fromTemple(temples.get(0)),OlympianMiniBossSites.fromTemple(temples.get(2)),OlympianMiniBossSites.nearestHades(s.overworld(),BlockPos.ZERO)));
   Vec3[] vict=new Vec3[4];
   for(int i=0;i<3;i++){
    final int index=i;var site=sites.get(i);var at=site.spawn();String name=site.kind();
    server.runCommand("gamemode spectator @a");server.runCommand("tp @a "+at.getX()+" "+(at.getY()+17)+" "+at.getZ());arrive(c,at.getX(),at.getZ());
    server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();ck(site.generated(l),name+" generated arena marker "+at);ck(mini(l,at)==null,"spectator woke boss");prep(l,p,at,0,13);return true;});
    c.waitTicks(35);
    int id=server.computeOnServer(s->{var l=s.overworld();var b=mini(l,at);ck(b!=null&&!b.debug(),name+" auto awakening");ck(b.getKind().ordinal()==index,"wrong kind");return b.getId();});
    c.waitFor(mc->mc.level!=null&&mc.level.getEntity(id) instanceof OlympianMiniBossEntity,180);
    shot(c,root.resolve(name+"-awakening.png"));
    c.waitFor(mc->mc.level.getEntity(id) instanceof OlympianMiniBossEntity b&&b.introTicks()==0,200);
    c.waitFor(mc->mc.level.getEntity(id) instanceof OlympianMiniBossEntity b&&b.attackIndex()>=0&&b.attackTick()>=b.windupTicks()+2,220);
    shot(c,root.resolve(name+"-phase1.png"));
    server.computeOnServer(s->{var l=s.overworld();var b=(OlympianMiniBossEntity)l.getEntity(id);b.setHealth(b.getMaxHealth()*.23f);return true;});
    c.waitFor(mc->mc.level.getEntity(id) instanceof OlympianMiniBossEntity b&&b.phase()==3&&b.transitionTicks()==0,150);
    // Actual selector, no cast override. Sample each of the five.
    Set<Integer> seen=new HashSet<>();
    for(int t=0;t<950&&seen.size()<5;t+=8){
     c.waitTicks(8);
     int ix=c.computeOnClient(mc->{var e=mc.level.getEntity(id);return e instanceof OlympianMiniBossEntity b&&b.attackTick()>=b.windupTicks()+4&&b.attackTick()<b.windupTicks()+20?b.attackIndex():-1;});
     if(ix>=0&&seen.add(ix))shot(c,root.resolve(name+"-skill"+ix+".png"));
     if(t%80==0)server.computeOnServer(s->{var l=s.overworld();var b=(OlympianMiniBossEntity)l.getEntity(id);var p=l.players().getFirst();ck(b!=null&&b.isAlive(),name+" early despawn");p.setHealth(p.getMaxHealth());tp(l,p,at,0,13,180,0);return true;});
    }
    System.out.println("P117 NATURAL SKILLS "+name+" "+seen);
    ck(seen.size()==5,name+" five natural skills not observed "+seen);
    Vec3 where=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var b=(OlympianMiniBossEntity)l.getEntity(id);Vec3 v=b.position();p.teleportTo(l,v.x+3,v.y,v.z,Set.of(),90,0,false);ck(b.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!b.isAlive(),name+" victory");return v;});
    c.waitTicks(14);
    server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();if(inv(p,FourfoldRite.TROPHY[index])==0)collect(l,p,FourfoldRite.TROPHY[index],where);ck(inv(p,FourfoldRite.TROPHY[index])==1,name+" guaranteed trophy");p.setGameMode(GameType.SPECTATOR);return true;});
    System.out.println("P117 ACTUAL ARENA + MINI BOSS PASS "+name+" at "+at);vict[i]=where;
   }
   var chrono=temples.get(6);BlockPos cc=new BlockPos(chrono.x(),chrono.y()+1,chrono.z());int[] sol=ChronosRite.solution(42,chrono.x(),chrono.z());
   var answers=new HashSet<String>();for(int seed=0;seed<64;seed++)answers.add(Arrays.toString(ChronosRite.solution(seed,chrono.x(),chrono.z())));ck(answers.size()>14,"not randomized by seed "+answers.size());
   server.runCommand("tp @a "+cc.getX()+" "+(cc.getY()+15)+" "+cc.getZ());arrive(c,cc.getX(),cc.getZ());
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();ck(l.getBlockState(cc).is(OlympusBosses.CRONUS_ALTAR),"Chronos central focus");prep(l,p,cc,0,3);ck(ok(use(l,p,cc,ItemStack.EMPTY)),"Chronos focus");ck(big(l,cc,false)==null,"premature Chronos");return true;});
   int[][] dials={{-47,25},{47,25},{0,35}};
   for(int i=0;i<3;i++){final int index=i;var d=cc.offset(dials[i][0],0,dials[i][1]);
    server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();tp(l,p,d,0,2,180,0);var st=l.getBlockState(d);ck(BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString().contains("chronal_clock"),"actual dial "+index+" "+st);
      for(int j=0;j<(sol[index]==0?3:sol[index]);j++)ck(ok(use(l,p,d,ItemStack.EMPTY)),"dial interaction");
      ck(l.getBlockState(d).getProperties().stream().anyMatch(pr->pr.getName().equals("tuned")),"dial state");return true;});
    c.waitTicks(10);
   }
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();tp(l,p,cc,0,9,180,0);ck(ok(use(l,p,cc,ItemStack.EMPTY)),"activate time rite");return true;});
   c.waitTicks(55);shot(c,root.resolve("chronos-hourglass.png"));c.waitTicks(90);
   int cid=server.computeOnServer(s->{var l=s.overworld();var b=big(l,cc,false);ck(b!=null&&!b.debug(),"real Chronos summoned");return b.getId();});
   c.waitFor(mc->mc.level.getEntity(cid) instanceof OlympusBossEntity b&&b.introTicks()==0,220);
   Vec3 cw=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var b=(OlympusBossEntity)l.getEntity(cid);Vec3 v=b.position();p.teleportTo(l,v.x+4,v.y,v.z,Set.of(),0,0,false);ck(b.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!b.isAlive(),"Chronos victory");return v;});
   c.waitTicks(14);server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();if(inv(p,FourfoldRite.TROPHY[3])==0)collect(l,p,FourfoldRite.TROPHY[3],cw);ck(inv(p,FourfoldRite.TROPHY[3])==1,"Chronos trophy");p.setGameMode(GameType.SPECTATOR);return true;});
   System.out.println("P117 CHRONOS PUZZLE + trophy PASS solution="+Arrays.toString(sol)+" unique/64="+answers.size());
   var chaos=temples.get(5);BlockPos ch=new BlockPos(chaos.x(),chaos.y()+1,chaos.z());
   server.runCommand("time set 13000");server.runCommand("tp @a "+ch.getX()+" "+(ch.getY()+15)+" "+ch.getZ());arrive(c,ch.getX(),ch.getZ());
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();prep(l,p,ch,0,3);use(l,p,ch,new ItemStack(OlympusBosses.VOID_GERM));ck(big(l,ch,true)==null,"legacy Chaos bypass");return true;});
   int[][] pads={{-53,-12},{53,-12},{20,38},{-28,-37}};
   for(int i=0;i<4;i++){final int index=i;var pad=ch.offset(pads[i][0],0,pads[i][1]);
     server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();tp(l,p,pad,0,2,180,0);var st=l.getBlockState(pad);ck(BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString().contains("votive"),"actual votive "+index+" "+st);
       Item it=FourfoldRite.TROPHY[index];ItemStack held=ItemStack.EMPTY;for(int j=0;j<p.getInventory().getContainerSize();j++){var a=p.getInventory().getItem(j);if(a.is(it)){held=a.copy();a.shrink(1);break;}}
       ck(!held.isEmpty(),"missing trophy "+index);ck(ok(use(l,p,pad,held))&&held.isEmpty(),"offering consumption "+index);ck(big(l,ch,true)==null,"too early Chaos");return true;});
     c.waitTicks(10);
   }
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();tp(l,p,ch,0,12,180,-15);ck(ok(use(l,p,ch,ItemStack.EMPTY)),"central convergence");return true;});
   c.waitTicks(65);shot(c,root.resolve("chaos-fourfold-convergence.png"));c.waitTicks(95);
   server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var b=big(l,ch,true);ck(b!=null&&!b.debug(),"Chaos real awakening");ck(l.getEntitiesOfClass(OlympusBossEntity.class,new AABB(Vec3.atCenterOf(ch),Vec3.atCenterOf(ch)).inflate(80),e->e.isAlive()&&e.isChaos()).size()==1,"duplicate Chaos");return true;});
   shot(c,root.resolve("chaos-fourfold-awakening.png"));
   ck(OlympianMiniBossRenderer.modelFrames>0&&OlympianMiniBossRenderer.effectFrames>0,"no actual client render");
   System.out.println("ALPHA PASS PREVIEW117 all 3 real mini-bosses, 15 natural moves, physical victory trophies, randomized Chronos and fourfold Chaos ritual; render "+OlympianMiniBossRenderer.modelFrames+"/"+OlympianMiniBossRenderer.effectFrames);
  }
 }
}
