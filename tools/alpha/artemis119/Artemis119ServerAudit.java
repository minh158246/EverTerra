package com.everterra.next.mining;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import java.util.*;

/** Dedicated real server damage audit in isolated flat fixture; no client or live save. */
public final class Artemis119ServerAudit implements DedicatedServerModInitializer{
 static final UUID ID=UUID.fromString("44ea77a5-450a-4b91-b59d-c516275e052a");
 ServerLevel l;ServerPlayer p;Mob a,b;int stage,t,shots,previousUse=-1;float health;long locks,turns,hits;
 final Vec3 origin=new Vec3(.5,80,-12.5);
 static void ck(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 public void onInitializeServer(){
  ServerLifecycleEvents.SERVER_STARTED.register(s->{try{start(s);}catch(Throwable e){fail(s,e);}});
  ServerTickEvents.END_SERVER_TICK.register(s->{try{if(stage>0&&stage<99)tick(s);}catch(Throwable e){fail(s,e);}});
 }
 void fail(MinecraftServer s,Throwable e){System.err.println("ARTEMIS119 FAIL stage="+stage+" t="+t+" "+e);stage=99;e.printStackTrace();s.halt(false);}
 void start(MinecraftServer server){
  l=server.overworld();for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){l.setChunkForced(x,z,true);l.getChunk(x,z);}
  var profile=new GameProfile(ID,"Artemis119Audit");var cookie=CommonListenerCookie.createInitial(profile,false);
  p=new ServerPlayer(server,l,profile,cookie.clientInformation());var conn=new Connection(PacketFlow.SERVERBOUND);new EmbeddedChannel(conn);server.getPlayerList().placeNewPlayer(conn,p,cookie);
  p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);p.setHealth(p.getMaxHealth());
  p.getInventory().clearContent();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Moonhunter96.BOW));
  reset();server.tickRateManager().setTickRate(65f);
  a=mob(EntityTypes.COW,3.4,9.5,250);locks=Artemis100ArrowHoming.eventCount(1);turns=Artemis100ArrowHoming.eventCount(2);begin();go(1);
 }
 void reset(){p.teleportTo(l,origin.x,origin.y,origin.z,Set.of(),0,1.4f,false);p.setYRot(0);p.setXRot(1.4f);p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();}
 void go(int n){stage=n;t=0;}
 <T extends Mob> T mob(EntityType<T> type,double x,double z,float hp){
  T e=type.create(l,EntitySpawnReason.TRIGGERED);e.setNoAi(true);e.setNoGravity(true);e.setPos(x,80,z);
  if(hp>0){e.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);e.setHealth(hp);}l.addFreshEntity(e);return e;
 }
 void clean(){if(a!=null)a.discard();if(b!=null)b.discard();a=b=null;for(var arrow:arrows())arrow.discard();reset();}
 List<AbstractArrow> arrows(){return l.getEntitiesOfClass(AbstractArrow.class,new AABB(origin,origin).inflate(150),Moonhunter96::isMoonhunter);}
 void begin(){previousUse=-1;var r=p.getMainHandItem().getItem().use(l,p,InteractionHand.MAIN_HAND);ck(r.consumesAction()&&p.isUsingItem(),"survival bow draw failed");}
 int ammo(){int c=0;for(int i=0;i<p.getInventory().getContainerSize();i++){ItemStack s=p.getInventory().getItem(i);if(s.is(Items.ARROW)||s.is(Items.SPECTRAL_ARROW)||s.is(Items.TIPPED_ARROW))c+=s.getCount();}return c;}
 void shot(){System.out.println("P119 RELEASE drawTicks="+p.getTicksUsingItem()+" threshold="+threshold()+" using="+p.isUsingItem());int before=ammo();long n=Moonhunter96.eventCount(0);p.releaseUsingItem();ck(Moonhunter96.eventCount(0)==n+1,"native release did not fire");ck(ammo()==before,"inventory arrows changed");ck(arrows().stream().anyMatch(v->v.pickup==AbstractArrow.Pickup.DISALLOWED),"conjured native arrow pickup must be disallowed");}
 int threshold(){return (int)Math.ceil(20/Artemis98Passive.drawFactor(p));}
 float hp(Mob m){return m==null?0:m.getHealth();}
 void tick(MinecraftServer s){
  t++;p.setHealth(p.getMaxHealth());if(p.isUsingItem()){if(p.getTicksUsingItem()==previousUse)p.doTick();previousUse=p.getTicksUsingItem();}
  if(stage==1){
   if(p.isUsingItem()&&p.getTicksUsingItem()>=threshold())shot();
   if(t>=threshold()+1&&t<35)a.setPos(a.getX()+.09,a.getY(),a.getZ());
   if(t==55){ck(hp(a)<250,"normal moving passive was not hit");ck(Artemis100ArrowHoming.eventCount(1)>locks&&Artemis100ArrowHoming.eventCount(2)>turns,"normal homing missing");ck(ammo()==0,"normal arrow inventory");
    System.out.printf(Locale.ROOT,"P119 NORMAL EMPTY AMMO MOVING PASSIVE damage=%.2f locks=%d steers=%d pickup=DISALLOWED ammo=0%n",250-hp(a),Artemis100ArrowHoming.eventCount(1)-locks,Artemis100ArrowHoming.eventCount(2)-turns);
    clean();a=mob(EntityTypes.COW,0.5,9.5,250);p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.ARROW,16));begin();go(2);}
  }else if(stage==2){
   if(p.isUsingItem()&&p.getTicksUsingItem()>=threshold())shot();
   if(t==55){ck(ammo()==16&&hp(a)<250,"normal shot consumed existing arrows or missed");System.out.printf(Locale.ROOT,"P119 NORMAL EXISTING AMMO damage=%.2f ammo=%d%n",250-hp(a),ammo());clean();p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
    a=mob(EntityTypes.COW,.5,10.5,250);for(int x=-6;x<=6;x++)for(int y=78;y<=87;y++)l.setBlock(new BlockPos(x,y,0),Blocks.STONE.defaultBlockState(),3);
    locks=Artemis100ArrowHoming.eventCount(1);begin();go(3);}
  }else if(stage==3){
   if(p.isUsingItem()&&p.getTicksUsingItem()>=threshold())shot();
   if(t==55){ck(hp(a)==250&&Artemis100ArrowHoming.eventCount(1)==locks,"wall lock or damage");System.out.println("P119 NORMAL COVER PASS damage=0 locks=0");
    for(int x=-6;x<=6;x++)for(int y=78;y<=87;y++)l.setBlock(new BlockPos(x,y,0),Blocks.AIR.defaultBlockState(),3);
    clean();a=mob(EntityTypes.CHICKEN,.5,1.5,0);b=mob(EntityTypes.HUSK,5.5,17.5,500);hits=Artemis98PhantomHunt.count(3);ck(Artemis98Skills.cast(p,1),"X cast rejected");go(4);}
  }else if(stage==4){
   if(t>25&&t<160)b.setPos(b.getX()+.04,b.getY(),b.getZ());
   if(t==202){ck(!a.isAlive(),"X failed native chicken kill");ck(hp(b)<500,"X missed moving hostile");ck(ammo()==0,"X ammo");System.out.printf(Locale.ROOT,"P119 X PASS chickenDead=true hostileDamage=%.2f hits=%d ammo=0%n",500-hp(b),Artemis98PhantomHunt.count(3)-hits);
    clean();a=mob(EntityTypes.COW,.5,12.5,400);b=mob(EntityTypes.HUSK,5.5,14.5,400);hits=Artemis98Moonfall.count("hit");turns=Artemis98Moonfall.count("homing.steer");p.setXRot(2.4f);ck(Artemis98Skills.cast(p,2),"R cast rejected");go(5);}
  }else if(stage==5){
   if(t>35&&t<125)a.setPos(a.getX()+(t<78?.13:-.13),a.getY(),a.getZ());
   if(t==165){ck(hp(a)<400&&hp(b)<400,"R missed moving passive or hostile");ck(Artemis98Moonfall.count("homing.steer")>turns&&Artemis98Moonfall.count("hit")>hits,"R live guidance/arrow impact missing");ck(ammo()==0,"R ammo");
    System.out.printf(Locale.ROOT,"P119 R PASS passiveDamage=%.2f hostileDamage=%.2f steers=%d directHits=%d ammo=0%n",400-hp(a),400-hp(b),Artemis98Moonfall.count("homing.steer")-turns,Artemis98Moonfall.count("hit")-hits);
    clean();a=mob(EntityTypes.COW,2.5,11.5,300);ck(Artemis98Skills.cast(p,0),"Z cast rejected");go(6);}
  }else if(stage==6){
   if(t==100){ck(hp(a)<300&&ammo()==0,"Z damage/empty ammo");System.out.printf(Locale.ROOT,"P119 Z PASS damage=%.2f ammo=0%n",300-hp(a));
    clean();a=mob(EntityTypes.COW,.5,10.5,800);ck(Artemis110LunarSkill.press(p)&&Artemis110LunarSkill.release(p),"V tap");go(7);}
  }else if(stage==7){
   if(t==120){ck(hp(a)<800&&ammo()==0,"V tap damage/empty ammo");System.out.printf(Locale.ROOT,"P119 V QUICK PASS damage=%.2f ammo=0%n",800-hp(a));clean();a=mob(EntityTypes.COW,.5,10.5,500);go(8);}
  }else if(stage==8){
   if(Artemis110LunarSkill.cooldown(p)==0){ck(Artemis110LunarSkill.press(p),"V hold press");go(9);}
  }else if(stage==9){
   if(t==56)ck(Artemis110LunarSkill.release(p),"V hold release");
   if(t==110){ck(hp(a)<500&&ammo()==0,"V hold damage/empty ammo");System.out.printf(Locale.ROOT,"P119 V CHARGED PASS damage=%.2f ammo=0%n",500-hp(a));clean();a=mob(EntityTypes.COW,.5,12.5,1024);shots=0;begin();go(10);}
  }else if(stage==10){
   if(p.isUsingItem()&&p.getTicksUsingItem()>=threshold())shot();
   if(t%40==0){
    if(Artemis98Passive.full(p)){
     clean();a=mob(EntityTypes.COW,.5,18.5,900);p.setXRot(7);ck(Artemis112Syzygy.cast(p),"B cast rejected after real normal focus");go(11);
    }else{ck(++shots<8,"normal focus did not build on passive hits");if(!p.isUsingItem())begin();}
   }
  }else if(stage==11){
   if(t==310){ck(hp(a)<900&&ammo()==0,"B damage/empty ammo");System.out.printf(Locale.ROOT,"P119 B PASS damage=%.2f ammo=0%n",900-hp(a));clean();System.out.println("ALPHA PASS ARTEMIS119 AMMO-FREE NORMAL + Z/X/R/V/B, PASSIVE HOMING, WALL COVER");stage=99;s.halt(false);}
  }
 }
}
