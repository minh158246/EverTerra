package com.everterra.next.boss;
import com.everterra.next.*;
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

/** Real one-phase natural combat at all three generated venues. No debug casts or phase/health overrides on boss. */
public final class Olympian118ServerAudit implements DedicatedServerModInitializer{
 static final UUID ID=UUID.fromString("35b5832d-a380-4d70-aede-78dfc2c9e8b0");
 ServerLevel l;ServerPlayer p;List<OlympianMiniBossSites.Site> sites;int stage,index,ticks;
 BlockPos at;OlympianMiniBossEntity b;Vec3 prev,initial,death;double maxStep,distance;int motionTicks;Set<Integer> seen=new TreeSet<>();
 final Set<net.minecraft.world.level.ChunkPos> loaded=new HashSet<>();
 static void ck(boolean b,String m){if(!b)throw new IllegalStateException(m);}
 public void onInitializeServer(){ServerLifecycleEvents.SERVER_STARTED.register(s->{try{start(s);}catch(Throwable t){fail(s,t);}});ServerTickEvents.END_SERVER_TICK.register(s->{try{if(stage>0&&stage<99)tick(s);}catch(Throwable t){fail(s,t);}});}
 void fail(MinecraftServer s,Throwable t){stage=99;System.err.println("P118 SERVER FAIL "+t);t.printStackTrace();s.halt(false);}
 void load(BlockPos at,int r){for(int z=-r;z<=r;z++)for(int x=-r;x<=r;x++){var c=new net.minecraft.world.level.ChunkPos((at.getX()>>4)+x,(at.getZ()>>4)+z);if(loaded.add(c)){l.setChunkForced(c.x(),c.z(),true);l.getChunk(c.x(),c.z());}}}
 void unload(){for(var c:loaded)l.setChunkForced(c.x(),c.z(),false);loaded.clear();}
 void tp(int dx,int dz){p.teleportTo(l,at.getX()+dx+.5,at.getY(),at.getZ()+dz+.5,Set.of(),180,0,false);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);}
 void hp(){p.setHealth(p.getMaxHealth());}
 int inv(Item item){int n=0;for(int j=0;j<p.getInventory().getContainerSize();j++){var a=p.getInventory().getItem(j);if(a.is(item))n+=a.getCount();}return n;}
 void collect(Item item){if(inv(item)>0)return;var items=l.getEntitiesOfClass(ItemEntity.class,new AABB(death,death).inflate(22),e->e.getItem().is(item));ck(!items.isEmpty(),"no physical "+item);var e=items.getFirst();p.teleportTo(l,e.getX(),e.getY(),e.getZ(),Set.of(),0,0,false);e.playerTouch(p);ck(inv(item)==1,"pickup");}
 OlympianMiniBossEntity find(){return l.getEntitiesOfClass(OlympianMiniBossEntity.class,new AABB(Vec3.atCenterOf(at),Vec3.atCenterOf(at)).inflate(90),e->e.isAlive()&&!e.debug()).stream().findFirst().orElse(null);}
 void start(MinecraftServer s){
  var groups=EverTerraCreativeTabs.groups();var all=new HashSet<Item>();int[] counts={7,4,17,30,20,24};int i=0;
  for(var c:EverTerraCreativeTabs.Category.values()){var g=groups.get(c);ck(g!=null&&g.size()==counts[i++],"tab group "+c);for(var item:g)ck(all.add(item),"duplicate "+item);System.out.println("P118 SERVER CREATIVE "+c+" "+g.size());}ck(all.size()==102,"102 grouped");System.out.println("P118 SERVER CREATIVE REGISTRY PASS");
  l=s.overworld();var temples=OlympusTemples.catalog(l,BlockPos.ZERO,131072);sites=List.of(OlympianMiniBossSites.fromTemple(temples.get(0)),OlympianMiniBossSites.fromTemple(temples.get(2)),OlympianMiniBossSites.nearestHades(l,BlockPos.ZERO));
  var profile=new GameProfile(ID,"Olympian118Audit");var cookie=CommonListenerCookie.createInitial(profile,false);p=new ServerPlayer(s,l,profile,cookie.clientInformation());var conn=new Connection(PacketFlow.SERVERBOUND);new EmbeddedChannel(conn);s.getPlayerList().placeNewPlayer(conn,p,cookie);p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);hp();s.tickRateManager().setTickRate(70f);index=0;next();
 }
 void next(){unload();at=sites.get(index).spawn();load(at,2);ck(sites.get(index).generated(l),"actual generated venue");tp(0,13);hp();b=null;seen.clear();ticks=0;stage=1;}
 void tick(MinecraftServer s){
  ticks++;if(ticks%20==0)hp();
  if(stage==1){if(b==null)b=find();if(b==null){ck(ticks<1900,"auto wake timeout "+index);return;}ck(b.getKind().ordinal()==index&&b.phase()==1&&b.transitionTicks()==0,"one phase actor");if(b.introTicks()>0)return;
   tp(0,index==0?47:index==1?44:42);initial=b.position();prev=initial;maxStep=distance=0;motionTicks=0;ticks=0;stage=2;return;}
  if(stage==2){ck(b.isAlive()&&b.phase()==1,"chase single phase");Vec3 pos=b.position();double step=pos.distanceTo(prev);if(b.attackIndex()<0){maxStep=Math.max(maxStep,step);distance+=step;motionTicks++;}prev=pos;
   if(ticks>100||b.attackIndex()>=0){ck(distance>1.6,"insufficient physical chase "+index+" d="+distance);ck(maxStep<1.8,"chase teleport/jump "+index+" step="+maxStep);System.out.printf(java.util.Locale.ROOT,"P118 MOTION PASS %s distance=%.3f maxStep=%.3f ticks=%d%n",b.getKind(),distance,maxStep,motionTicks);tp(0,13);hp();ticks=0;stage=3;}return;}
  if(stage==3){ck(b.isAlive()&&b.phase()==1&&b.transitionTicks()==0&&b.getHealth()==b.getMaxHealth()||b.isAlive()&&b.phase()==1&&b.transitionTicks()==0,"unexpected phase/death");
   if(ticks%70==0)tp(0,13);
   for(int i=0;i<5;i++)if(b.skillUses(i)>0)seen.add(i);
   if(seen.size()==5&&b.attackIndex()<0){System.out.println("P118 FULL HP NATURAL 5/5 "+b.getKind()+" "+seen+" hitCount="+b.confirmedHits());ck(b.getHealth()==b.getMaxHealth(),"boss HP was changed during selection");death=b.position();p.teleportTo(l,death.x+3,death.y,death.z,Set.of(),90,0,false);p.setInvulnerableTime(0);ck(b.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!b.isAlive(),"real defeat");ticks=0;stage=4;}
   else ck(ticks<2600,"natural repertoire timeout "+index+" seen="+seen);return;}
  if(stage==4&&ticks>=16){collect(FourfoldRite.TROPHY[index]);ck(BossLedger.get(l).number("won_miniboss_"+index,ID)>0,"victory ledger");System.out.println("P118 TROPHY PASS "+sites.get(index).kind());if(++index<3)next();else{System.out.println("ALPHA PASS PREVIEW118 ONE PHASE 15/15 NATURAL SKILLS AT FULL HP, MOVEMENT, TROPHIES, SIX CREATIVE TABS");stage=99;unload();s.halt(false);}}
 }
}
