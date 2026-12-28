package com.everterra.next.boss;
import com.everterra.next.worldgen.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.*;
import java.util.*;

public final class Olympian117ServerAudit implements DedicatedServerModInitializer {
 static final UUID ID=UUID.fromString("5cf81050-4e24-44a9-ae36-f84bd3d10517");
 ServerLevel l;ServerPlayer p;List<OlympusRegion.Site> temples;List<OlympianMiniBossSites.Site> sites;
 int stage,index,ticks,trial;BlockPos loadedCenter,at;Set<net.minecraft.world.level.ChunkPos> loaded=new HashSet<>();
 OlympianMiniBossEntity b;OlympusBossEntity major;Vec3 death;Set<Integer> moves=new TreeSet<>();
 static void ck(boolean a,String m){if(!a)throw new IllegalStateException(m);}
 void fail(MinecraftServer s,Throwable t){stage=99;System.err.println("P117 SERVER FAIL "+t);t.printStackTrace();s.halt(false);}
 public void onInitializeServer(){ServerLifecycleEvents.SERVER_STARTED.register(s->{try{start(s);}catch(Throwable t){fail(s,t);}});ServerTickEvents.END_SERVER_TICK.register(s->{try{if(stage>0&&stage<99)tick(s);}catch(Throwable t){fail(s,t);}});}
 void load(BlockPos pos,int r){for(int dz=-r;dz<=r;dz++)for(int dx=-r;dx<=r;dx++){int x=(pos.getX()>>4)+dx,z=(pos.getZ()>>4)+dz;var ch=new net.minecraft.world.level.ChunkPos(x,z);if(loaded.add(ch)){l.setChunkForced(x,z,true);l.getChunk(x,z);}}}
 void unload(){for(var c:loaded)l.setChunkForced(c.x(),c.z(),false);loaded.clear();}
 void tp(BlockPos pos,int dx,int dz){p.teleportTo(l,pos.getX()+dx+.5,pos.getY(),pos.getZ()+dz+.5,Set.of(),180,0,false);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);}
 void hp(){p.setHealth(p.getMaxHealth());}
 int inv(Item item){int n=0;for(int j=0;j<p.getInventory().getContainerSize();j++){var x=p.getInventory().getItem(j);if(x.is(item))n+=x.getCount();}return n;}
 ItemStack take(Item item){for(int j=0;j<p.getInventory().getContainerSize();j++){var x=p.getInventory().getItem(j);if(x.is(item)){var result=new ItemStack(item);x.shrink(1);return result;}}throw new IllegalStateException("missing inventory "+item);}
 InteractionResult use(BlockPos pos,ItemStack x){var hit=new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false);var s=l.getBlockState(pos);return x.isEmpty()?s.useWithoutItem(l,p,hit):s.useItemOn(x,l,p,InteractionHand.MAIN_HAND,hit);}
 boolean ok(InteractionResult r){return r==InteractionResult.SUCCESS||r==InteractionResult.SUCCESS_SERVER;}
 void collect(Item item){if(inv(item)>0)return;var list=l.getEntitiesOfClass(ItemEntity.class,new AABB(death,death).inflate(22),e->e.getItem().is(item));ck(!list.isEmpty(),"missing dropped trophy "+item);var e=list.getFirst();p.teleportTo(l,e.getX(),e.getY(),e.getZ(),Set.of(),0,0,false);e.playerTouch(p);ck(inv(item)==1,"pickup trophy "+item);}
 OlympianMiniBossEntity mini(){return l.getEntitiesOfClass(OlympianMiniBossEntity.class,new AABB(Vec3.atCenterOf(at),Vec3.atCenterOf(at)).inflate(90),e->e.isAlive()&&!e.debug()).stream().findFirst().orElse(null);}
 OlympusBossEntity big(boolean chaos){return l.getEntitiesOfClass(OlympusBossEntity.class,new AABB(Vec3.atCenterOf(at),Vec3.atCenterOf(at)).inflate(100),e->e.isAlive()&&e.isChaos()==chaos).stream().findFirst().orElse(null);}
 void start(MinecraftServer s){
   l=s.overworld();temples=OlympusTemples.catalog(l,BlockPos.ZERO,131072);ck(temples.size()==7,"temple catalog");
   sites=List.of(OlympianMiniBossSites.fromTemple(temples.get(0)),OlympianMiniBossSites.fromTemple(temples.get(2)),OlympianMiniBossSites.nearestHades(l,BlockPos.ZERO));
   var gp=new GameProfile(ID,"Olympian117Audit");var cookie=CommonListenerCookie.createInitial(gp,false);p=new ServerPlayer(s,l,gp,cookie.clientInformation());var conn=new Connection(PacketFlow.SERVERBOUND);new EmbeddedChannel(conn);s.getPlayerList().placeNewPlayer(conn,p,cookie);
   p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);hp();s.tickRateManager().setTickRate(80f);
   index=0;nextMini();
 }
 void nextMini(){
   unload();var site=sites.get(index);at=site.spawn();load(at,2);ck(site.generated(l),"real "+site.kind()+" arena marker "+at);tp(at,0,13);hp();b=null;moves.clear();ticks=0;stage=1;
 }
 void killMini(){death=b.position();p.teleportTo(l,death.x+3,death.y,death.z,Set.of(),90,0,false);p.setInvulnerableTime(0);ck(b.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!b.isAlive(),"victory "+b.title());ticks=0;stage=3;}
 void chronos(){
   unload();var s=temples.get(6);at=new BlockPos(s.x(),s.y()+1,s.z());load(at,1);int[][] off={{-47,25},{47,25},{0,35}};
   for(var o:off)load(at.offset(o[0],0,o[1]),0);tp(at,0,3);hp();ck(l.getBlockState(at).is(OlympusBosses.CRONUS_ALTAR),"Chronos altar");ck(ok(use(at,ItemStack.EMPTY)),"clue focus");
   ck(big(false)==null,"premature Chronos");int[] sol=ChronosRite.solution(l.getSeed(),s.x(),s.z());Set<String> varied=new HashSet<>();for(int i=0;i<100;i++)varied.add(Arrays.toString(ChronosRite.solution(i,s.x(),s.z())));ck(varied.size()>=24,"random seed puzzle "+varied.size());
   for(int i=0;i<3;i++){var pos=at.offset(off[i][0],0,off[i][1]);tp(pos,0,2);ck(BuiltInRegistries.BLOCK.getKey(l.getBlockState(pos).getBlock()).getPath().startsWith("chronal_clock"),"dial absent "+i);
     for(int n=0;n<(sol[i]==0?3:sol[i]);n++)ck(ok(use(pos,ItemStack.EMPTY)),"dial cycle "+i);ck(big(false)==null,"too early Chronos");}
   tp(at,0,9);ck(ok(use(at,ItemStack.EMPTY)),"center focus");ticks=0;stage=4;
   System.out.println("P117 HEADLESS DIALS PASS seed variants "+varied.size()+" / 27");
 }
 void chaos(){
   unload();var s=temples.get(5);at=new BlockPos(s.x(),s.y()+1,s.z());load(at,1);int[][] off={{-53,-12},{53,-12},{20,38},{-28,-37}};
   for(var o:off)load(at.offset(o[0],0,o[1]),0);
   var statue=OlympusTemples.statues(s).stream().filter(x->x.god()==com.everterra.next.mining.OlympianStatues.God.CHRONOS).findFirst().orElseThrow();ck(OlympusTemples.statues(s).stream().noneMatch(x->x.god()==com.everterra.next.mining.OlympianStatues.God.ANANKE),"Ananke still present");
   var anchor=new BlockPos(s.x()+statue.x(),s.y()+statue.y(),s.z()+statue.z());load(anchor,1);ck(l.getBlockState(anchor).is(com.everterra.next.mining.OlympianStatues.block(statue.god())),"Chronos statue anchor missing");
   tp(at,0,3);ck(l.getBlockState(at).is(OlympusBosses.CHAOS_ALTAR),"Chaos focus");use(at,new ItemStack(OlympusBosses.VOID_GERM));ck(big(true)==null,"old token bypass");
   for(int i=0;i<4;i++){var pos=at.offset(off[i][0],0,off[i][1]);tp(pos,0,2);ck(BuiltInRegistries.BLOCK.getKey(l.getBlockState(pos).getBlock()).getPath().endsWith("_votive"),"votive absent "+i+" "+l.getBlockState(pos));
       if(i==0){var fake=new ItemStack(FourfoldRite.TROPHY[1]);ck(!ok(use(pos,fake))&&fake.getCount()==1,"wrong trophy accepted");}
       var token=take(FourfoldRite.TROPHY[i]);ck(ok(use(pos,token))&&token.isEmpty(),"correct trophy "+i);ck(big(true)==null,"premature Chaos");}
   tp(at,0,9);ck(ok(use(at,ItemStack.EMPTY)),"convergence focus");ticks=0;stage=6;System.out.println("P117 HEADLESS FOUR PHYSICAL OFFERINGS + STATUE PASS");
 }
 void tick(MinecraftServer s){
   ticks++;if(ticks%20==0)hp();
   if(stage==1){if(b==null)b=mini();if(b==null){ck(ticks<1700,"auto spawn timeout "+sites.get(index));return;}
       ck(b.getKind().ordinal()==index,"incorrect boss");if(b.introTicks()>0)return;
       if(index==2){b.setHealth(b.getMaxHealth()*.23f);stage=2;ticks=0;}else killMini();return;}
   if(stage==2){if(ticks%80==0)tp(at,0,13);if(b.attackIndex()>=0)moves.add(b.attackIndex());if(moves.size()==5){System.out.println("P117 HEADLESS HADES 5/5 NATURAL "+moves);killMini();}else ck(ticks<1300,"Hades repertoire "+moves);return;}
   if(stage==3&&ticks>=16){collect(FourfoldRite.TROPHY[index]);ck(BossLedger.get(l).number("won_miniboss_"+index,ID)>0,"victory ledger");System.out.println("P117 HEADLESS ACTUAL VICTORY AND PICKUP "+sites.get(index).kind());if(++index<3)nextMini();else chronos();return;}
   if(stage==4){major=big(false);if(major==null){ck(ticks<250,"Chronos rite did not summon");return;}if(major.introTicks()>0)return;death=major.position();p.teleportTo(l,death.x+4,death.y,death.z,Set.of(),0,0,false);ck(major.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!major.isAlive(),"Chronos real win");ticks=0;stage=5;return;}
   if(stage==5&&ticks>=16){collect(FourfoldRite.TROPHY[3]);ck(BossLedger.get(l).number("won_cronus",ID)>0,"Chronos actual victory ledger");System.out.println("P117 HEADLESS CHRONOS PUZZLE + TROPHY PASS");chaos();return;}
   if(stage==6){major=big(true);if(major==null){ck(ticks<300,"Chaos rite did not summon");return;}ck(!major.debug()&&BossLedger.get(l).number("fourfold_escrow",ID)==15,"Chaos lease or escrow missing");ck(l.getEntitiesOfClass(OlympusBossEntity.class,new AABB(Vec3.atCenterOf(at),Vec3.atCenterOf(at)).inflate(90),e->e.isAlive()&&e.isChaos()).size()==1,"Chaos duplicate");
       ck(inv(FourfoldRite.TROPHY[0])==0&&inv(FourfoldRite.TROPHY[1])==0&&inv(FourfoldRite.TROPHY[2])==0&&inv(FourfoldRite.TROPHY[3])==0,"offerings not consumed");
       System.out.println("P117 HEADLESS CHAOS AWAKENING PASS");OlympusBosses.abandon(l,major,ID);major.discard();for(int i=0;i<4;i++)ck(inv(FourfoldRite.TROPHY[i])==1,"abandon refund "+i);ck(BossLedger.get(l).number("fourfold_escrow",ID)==0,"escrow not cleared");
       System.out.println("ALPHA PASS PREVIEW117 DEDICATED 4 ACTUAL VICTORIES, HADES 5 NATURAL SKILLS, SEED CLOCK PUZZLE, 4 OFFERINGS, CHAOS AWAKEN AND REFUND");stage=99;unload();s.halt(false);}
 }
}
