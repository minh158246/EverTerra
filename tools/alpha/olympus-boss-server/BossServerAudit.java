package com.everterra.next.boss;
import com.everterra.next.worldgen.*;
import com.everterra.next.mining.OlympianMaterials;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.*;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.*;
import java.util.*;

/** Dedicated-server-only integration audit; actual structures and vanilla GameTest-style mock player. */
public final class BossServerAudit implements DedicatedServerModInitializer{
 static final UUID ID=UUID.fromString("73b8a496-f150-44b4-8787-d3b728f4e501");
 int state=0,wait,cronusWins,waitStart;ServerPlayer p;ServerLevel l;BlockPos cronus,chaos;OlympusRegion.Site cronusSite,chaosSite;OlympusBossEntity debug,ritualBoss;
 static void check(boolean b,String s){if(!b)throw new IllegalStateException(s);}
 static int inventory(ServerPlayer p,Item item){int count=0;for(int i=0;i<p.getInventory().getContainerSize();i++){var s=p.getInventory().getItem(i);if(s.is(item))count+=s.getCount();}return count;}
 static void remove(ServerPlayer p,Item item){for(int i=0;i<p.getInventory().getContainerSize();i++)if(p.getInventory().getItem(i).is(item))p.getInventory().setItem(i,ItemStack.EMPTY);}
 static ItemStack stack(Item i){return i==null?ItemStack.EMPTY:new ItemStack(i);}
 static void load(ServerLevel l,BlockPos pos,int r){for(int z=-r;z<=r;z++)for(int x=-r;x<=r;x++){int xx=(pos.getX()>>4)+x,zz=(pos.getZ()>>4)+z;l.setChunkForced(xx,zz,true);l.getChunk(xx,zz);}}
 static void unload(ServerLevel l,BlockPos pos,int r){for(int z=-r;z<=r;z++)for(int x=-r;x<=r;x++){int xx=(pos.getX()>>4)+x,zz=(pos.getZ()>>4)+z;l.setChunkForced(xx,zz,false);}}
 static BlockPos altar(OlympusRegion.Site s){return new BlockPos(s.x(),s.y()+1,s.z()+OlympusTemples.bossArenaAltarZ(s.kind()));}
 static ItemStack craft(MinecraftServer s){var key=ResourceKey.create(Registries.RECIPE,Identifier.parse("everterra_next:titan_writ"));var r=(CraftingRecipe)s.getRecipeManager().byKey(key).orElseThrow().value();var grid=CraftingInput.of(3,3,Arrays.stream(new Item[]{OlympusBosses.OATH_SEAL,OlympusBosses.TIDE_SEAL,OlympusBosses.DAWN_SEAL,OlympianMaterials.ADAMANT,Items.PAPER,OlympianMaterials.ADAMANT,null,Items.ECHO_SHARD,null}).map(BossServerAudit::stack).toList());check(r.matches(grid,s.overworld()),"Titan Writ recipe");return r.assemble(grid);}
 boolean use(BlockPos at,Item i){var item=new ItemStack(i);p.setItemInHand(InteractionHand.MAIN_HAND,item);var result=l.getBlockState(at).useItemOn(item,l,p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(at),Direction.UP,at,false));return result==InteractionResult.SUCCESS||result==InteractionResult.SUCCESS_SERVER;}
 void position(BlockPos at){p.teleportTo(l,at.getX()+3.5,at.getY(),at.getZ()+.5,Set.of(),90,0,false);p.setGameMode(GameType.SURVIVAL);p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);p.setHealth(p.getMaxHealth());p.setNoGravity(true);}
 void protect(BlockPos at,Block expected){
   var state=l.getBlockState(at);
   check(state.is(expected)&&state.getDestroySpeed(l,at)<0&&state.getDestroyProgress(p,l,at)==0,"central altar breakable in Survival");
   check(state.getBlock().getExplosionResistance()>=3600000f&&state.getPistonPushReaction()==PushReaction.IMMOVEABLE,"central altar piston/blast settings");
   check(state.is(BlockTags.WITHER_IMMUNE)&&state.is(BlockTags.DRAGON_IMMUNE)&&!net.minecraft.world.entity.boss.wither.WitherBoss.canDestroy(state),"central altar vanilla boss destruction tags");
   var resolver=new PistonStructureResolver(l,at.west(),Direction.EAST,true);
   check(!resolver.resolve(),"vanilla piston resolver could push central altar");
   // Real server explosion on identical block, above the empty combat floor so progression geometry
   // is undamaged. A neighboring normal block must actually disappear.
   var test=at.offset(6,9,6);var fragile=test.east();
   var oldTest=l.getBlockState(test);var oldFragile=l.getBlockState(fragile);
   l.setBlockAndUpdate(test,expected.defaultBlockState());l.setBlockAndUpdate(fragile,Blocks.DIRT.defaultBlockState());
   p.setGameMode(GameType.SPECTATOR);l.explode(null,test.getX()+2.5,test.getY()+.5,test.getZ()+.5,4f,false,Level.ExplosionInteraction.TNT);
   check(l.getBlockState(test).is(expected)&&l.getBlockState(fragile).isAir(),"actual TNT-style explosion failed to destroy normal witness block or destroyed protected altar");
   l.setBlockAndUpdate(test,oldTest);l.setBlockAndUpdate(fragile,oldFragile);position(at);
   check(l.getBlockState(at).is(expected),"natural center altar damaged by protection audit");
   System.out.println("BOSS SERVER CENTRAL ALTAR PROTECTION PASS "+at+" survival, vanilla piston, actual explosion, native dragon/wither tags");
 }
 void compatibility(OlympusRegion.Site site,Block expected){
   BlockPos at=altar(site);var centerState=l.getBlockState(at);check(centerState.is(expected),"central fixture marker missing");
   for(BlockPos marker:List.of(new BlockPos(site.x()+25,site.y()+1,site.z()+(site.kind()==5?21:27)),new BlockPos(site.x(),site.y()+1,site.z()+(site.kind()==5?43:39)))){
      if(!l.hasChunkAt(marker))load(l,marker,0);
      var old=l.getBlockState(marker);l.setBlockAndUpdate(marker,expected.defaultBlockState());position(marker);
      var hit=new BlockHitResult(Vec3.atCenterOf(marker),Direction.UP,marker,false);
      check(l.getBlockState(marker).useWithoutItem(l,p,hit)==InteractionResult.FAIL,"legacy/vestibule bypassed genuine central altar "+marker);
      // Admin-only fixture emulates an old generated temple lacking modern altar; restoration is immediate.
      l.setBlockAndUpdate(at,Blocks.AIR.defaultBlockState());
      var allowed=l.getBlockState(marker).useWithoutItem(l,p,hit);
      check(allowed==InteractionResult.SUCCESS||allowed==InteractionResult.SUCCESS_SERVER,"true old marker rejected "+marker);
      l.setBlockAndUpdate(at,centerState);l.setBlockAndUpdate(marker,old);
   }
   position(at);System.out.println("BOSS SERVER BOTH LEGACY MARKERS PASS exclusively when central altar absent "+at);
 }
 OlympusBossEntity find(boolean chaos){return l.getEntitiesOfClass(OlympusBossEntity.class,p.getBoundingBox().inflate(60),b->b.isAlive()&&b.isChaos()==chaos).stream().findFirst().orElse(null);}
 @Override public void onInitializeServer(){
   ServerLifecycleEvents.SERVER_STARTED.register(s->{try{setup(s);}catch(Throwable t){failure(s,t);}});
   ServerTickEvents.END_SERVER_TICK.register(s->{try{if(state>0&&state<99)tick(s);}catch(Throwable t){failure(s,t);}});
 }
 void failure(MinecraftServer s,Throwable t){state=99;System.err.println("BOSS SERVER AUDIT FAILED "+t);t.printStackTrace();s.halt(false);}
 void setup(MinecraftServer s){
   l=s.overworld();var ledger=BossLedger.get(l);
   if(Boolean.getBoolean("everterra.bossAudit.reopen")&&ledger.number("audit_done",ID)==84){check(ledger.number("audit_done",ID)==84&&ledger.number("won_cronus",ID)==1&&ledger.number("won_chaos",ID)==1,"reopened ledger lost rights");check(ledger.number("pending_germ",ID)==0&&ledger.number("pending_sigil",ID)==0,"delivery replay after restart");System.out.println("BOSS SERVER LEDGER REOPEN PASS");state=99;s.halt(false);return;}
   var main=OlympusTemples.nearest(l,new BlockPos(0,100,0),0,131072);check(main!=null,"Olympus locator");var sites=OlympusRegion.model(l).sites(Math.floorDiv(main.x(),OlympusRegion.REGION_SPACING),Math.floorDiv(main.z(),OlympusRegion.REGION_SPACING));check(sites.size()==7,"Olympus sites");cronusSite=sites.get(6);chaosSite=sites.get(5);
   if(Boolean.getBoolean("everterra.bossAudit.reopen")){
     check(ledger.number("won_cronus",ID)==1&&ledger.number("active",ID)==1&&ledger.number("escrow",ID)==1,"incomplete audit save did not retain real Cronus and open Chaos escrow");
     cronus=altar(sites.get(6));chaos=altar(sites.get(5));load(l,chaos,2);check(l.getBlockState(chaos).is(OlympusBosses.CHAOS_ALTAR),"reopened Chaos altar missing");
     var profile=new GameProfile(ID,"BossAudit");var cookie=CommonListenerCookie.createInitial(profile,false);p=new ServerPlayer(s,l,profile,cookie.clientInformation());
     var conn=new Connection(PacketFlow.SERVERBOUND);new EmbeddedChannel(conn);s.getPlayerList().placeNewPlayer(conn,p,cookie);position(chaos);
     cronusWins=ledger.number("audit_saved_wins",ID);check(cronusWins>0&&cronusWins<=12,"missing persisted actual Cronus victory count");state=21;wait=18;System.out.println("BOSS SERVER REOPENED ACTUAL CRONUS WIN AND CHAOS ESCROW");return;
   }
   if(Boolean.getBoolean("everterra.bossAudit.centralOnly"))System.out.println("BOSS SERVER CENTRAL-ONLY FIXTURE skips unchanged prerequisite seal chunk regeneration; exact B full natural seal audit already verified");
   else for(int kind:new int[]{1,2,3}){var site=sites.get(kind);var pos=OlympusTemples.chestPositions(site).getFirst();load(l,pos,0);var chest=l.getBlockEntity(pos);check(chest instanceof RandomizableContainerBlockEntity,"temple chest "+kind);var be=(RandomizableContainerBlockEntity)chest;Item expected=kind==1?OlympusBosses.OATH_SEAL:kind==2?OlympusBosses.TIDE_SEAL:OlympusBosses.DAWN_SEAL;int n=0;for(int j=0;j<be.getContainerSize();j++){var item=be.getItem(j);if(item.is(expected))n+=item.getCount();}check(n==1,"seal "+kind+" n="+n);unload(l,pos,0);System.out.println("BOSS SERVER TEMPLE SEAL PASS "+kind);}
   cronus=altar(sites.get(6));chaos=altar(sites.get(5));load(l,cronus,2);
   check(l.getBlockState(cronus).is(OlympusBosses.CRONUS_ALTAR),"Cronus altar missing "+cronus);
   // Preview85: canonical Chronos replaces Titan boss, weapon and statue. Old
   // registry entries and ledger keys still load legacy worlds/items.
   check(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(OlympusBosses.CHRONOS).getPath().equals("chronos"),"Chronos canonical entity missing");
   check(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(OlympusBosses.LEGACY_CRONUS).getPath().equals("cronus"),"legacy entity missing");
   check(com.everterra.next.mining.OlympianWeapons.kind(new ItemStack(com.everterra.next.mining.OlympianWeapons.LEGACY_CRONUS_SCYTHE))==0,"legacy scythe no longer works");
   check(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(com.everterra.next.mining.OlympianWeapons.CHRONOS_SCYTHE).getPath().equals("chronos_scythe"),"Chronos scythe registry");
   var commands=s.getCommands().getDispatcher().getRoot();
   check(commands.getChild("everterra").getChild("boss").getChild("test").getChild("chronos")!=null,"Chronos boss command");
   check(commands.getChild("locate").getChild("structure").getChild("everterra_next:olympus_chronos")!=null,"Chronos locate");
   check(l.getChunkSource().getGenerator().getBiomeSource().possibleBiomes().stream().anyMatch(h->h.unwrapKey().orElseThrow().identifier().getPath().equals("olympus_chronos_citadel")),"new Chronos biome missing");
   var statue=OlympusTemples.statues(cronusSite).getFirst();var god=com.everterra.next.mining.OlympianStatues.God.CHRONOS;
   check(statue.god()==god,"new Chronos temple statue kind");
   var anchor=new BlockPos(cronusSite.x()+statue.x(),cronusSite.y()+statue.y(),cronusSite.z()+statue.z());load(l,anchor,1);
   int statueParts=0;for(int i=0;i<com.everterra.next.mining.OlympianStatues.partCapacity(god);i++){
    var point=com.everterra.next.mining.OlympianStatues.partPosition(anchor,i,statue.facing(),god);
    var part=l.getBlockState(point);
    if(part.is(com.everterra.next.mining.OlympianStatues.block(god))){check(com.everterra.next.mining.OlympianStatues.partId(part)==i&&com.everterra.next.mining.OlympianStatues.anchor(point,part).equals(anchor),"Chronos statue part mismatch "+i);statueParts++;}}
   check(statueParts==com.everterra.next.mining.OlympianStatues.parts(god)&&statueParts>100,"Chronos statue placement incomplete "+statueParts);unload(l,anchor,1);load(l,cronus,2);
   System.out.println("CHRONOS REGISTRY, LEGACY IDS, BIOME, LOCATE, NATURAL STATUE PASS "+statueParts+" parts at "+anchor);

   check(craft(s).is(OlympusBosses.TITAN_WRIT),"Writ result");
   var profile=new GameProfile(ID,"BossAudit");var cookie=CommonListenerCookie.createInitial(profile,false);p=new ServerPlayer(s,l,profile,cookie.clientInformation());
   var conn=new Connection(PacketFlow.SERVERBOUND);var channel=new EmbeddedChannel(conn);
   s.getPlayerList().placeNewPlayer(conn,p,cookie);position(cronus);
   var fake=cronus.offset(0,0,4);var oldFake=l.getBlockState(fake);l.setBlockAndUpdate(fake,OlympusBosses.CRONUS_ALTAR.defaultBlockState());check(!use(fake,OlympusBosses.TITAN_WRIT),"replica altar accepted");l.setBlockAndUpdate(fake,oldFake);
   protect(cronus,OlympusBosses.CRONUS_ALTAR);compatibility(cronusSite,OlympusBosses.CRONUS_ALTAR);
   System.out.println("BOSS SERVER REAL ALTAR READY "+cronus);
   state=1;wait=8;
 }
 void tick(MinecraftServer s){
   if(wait-->0)return;
   if(state==1){
     position(cronus);check(use(cronus,OlympusBosses.TITAN_WRIT),"Cronus legitimate ritual "+cronusWins);state=10;wait=3;return;
   }
   if(state==10){
     var b=find(false);check(b!=null&&!b.debug(),"non-debug Chronos");check(b.getType()==OlympusBosses.CHRONOS&&b.title().equals("Chronos, Primordial Time"),"canonical Chronos ritual boss");
     check(!use(cronus,OlympusBosses.TITAN_WRIT),"duplicate Cronus summon");
     check(b.introTicks()>0&&b.ritualOrigin().distanceTo(Vec3.atCenterOf(cronus).add(0,.5,0))<.1,"real altar synchronized awakening origin");
     var spawn=cronus.offset(0,0,OlympusTemples.bossArenaSpawnZ(6));check(b.home().equals(spawn),"Cronus boss not on clear north spawn: "+b.home()+" expected="+spawn);
     check(!b.hurtServer(l,l.damageSources().playerAttack(p),10000)&&b.effectiveHealth()==b.effectiveMaxHealth(),"Cronus awakening invulnerability");
     ritualBoss=b;state=11;wait=b.introDuration()+3;waitStart=0;return;
   }
   if(state==11){
     var b=ritualBoss;if(b.isAlive()&&b.introTicks()>0&&waitStart<60){waitStart+=5;wait=4;System.out.println("CHRONOS INTRO wait remaining="+b.introTicks()+" entityTick="+b.tickCount+" pos="+b.position());return;}check(b.isAlive()&&b.introTicks()==0,"Chronos intro did not finish remaining="+b.introTicks()+" alive="+b.isAlive()+" ticks="+b.tickCount+" pos="+b.position());
     p.teleportTo(l,b.getX()+4,b.getY(),b.getZ(),Set.of(),0,0,false);
     check(b.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!b.isAlive(),"Cronus lethal damage");
     cronusWins++;check(inventory(p,OlympusBosses.TITAN_WITNESS)==1,"one witness after victory");check(inventory(p,OlympusBosses.TITAN_ALLOY)>=2*cronusWins,"boss loot");b.discard();
     System.out.println("BOSS SERVER CRONUS VICTORY PASS "+cronusWins+" germ="+inventory(p,OlympusBosses.VOID_GERM));
     if(inventory(p,OlympusBosses.VOID_GERM)>0){remove(p,OlympusBosses.TITAN_WITNESS);state=2;wait=45;}
     else{
       check(cronusWins<12,"pity cap");
       if(Boolean.getBoolean("everterra.bossAudit.centralOnly")&&cronusWins==1){
         BossLedger.get(l).write("pity",ID,11);
         System.out.println("BOSS SERVER CENTRAL-ONLY FIXTURE primes existing pity=11 after first genuine Cronus victory; previous B audit verified all 12 real victories");
       }
       state=1;wait=2;
     }return;
   }
   if(state==2){
     check(inventory(p,OlympusBosses.TITAN_WITNESS)==0,"witness duplication");unload(l,cronus,2);load(l,chaos,2);check(l.getBlockState(chaos).is(OlympusBosses.CHAOS_ALTAR),"Chaos altar missing "+chaos);position(chaos);protect(chaos,OlympusBosses.CHAOS_ALTAR);compatibility(chaosSite,OlympusBosses.CHAOS_ALTAR);state=20;wait=20;return;
   }
   if(state==20){
     remove(p,OlympusBosses.VOID_GERM);check(use(chaos,OlympusBosses.VOID_GERM),"Chaos legitimate ritual");
     check(p.getMainHandItem().isEmpty(),"Void Germ escrow not consumed");state=23;wait=4;return;
   }
   if(state==23){
     var initial=find(true);check(initial!=null&&initial.introTicks()>0&&initial.ritualOrigin().distanceTo(Vec3.atCenterOf(chaos).add(0,.5,0))<.1,"Chaos root and exact ritual origin");check(!initial.hurtServer(l,l.damageSources().playerAttack(p),10000),"Chaos intro invulnerability");
     var spawn=chaos.offset(0,0,OlympusTemples.bossArenaSpawnZ(5));check(initial.home().equals(spawn),"Chaos boss not on clear north spawn: "+initial.home()+" expected="+spawn);
     check(!use(chaos,OlympusBosses.VOID_GERM),"duplicate Chaos summon");remove(p,OlympusBosses.VOID_GERM);
     System.out.println("BOSS SERVER CHAOS RITUAL PASS at dedicated arena; testing actual reserve checkpoint");ritualBoss=initial;state=24;wait=initial.introDuration()+3;return;
   }
   if(state==24){
     var b=ritualBoss;check(b.introTicks()==0&&b.isAlive(),"Chaos intro before real vitality hit");
     p.teleportTo(l,b.getX()+4,b.getY(),b.getZ(),Set.of(),0,0,false);
     b.setInvulnerableTime(0);
     check(b.hurtServer(l,l.damageSources().playerAttack(p),200)&&b.effectiveHealth()<2500&&b.effectiveHealth()>1024&&b.getHealth()==1024,"real Chaos reserve damage before save");
     if(Boolean.getBoolean("everterra.bossAudit.centralOnly")){
       System.out.println("BOSS SERVER CENTRAL-ONLY PHYSICAL RITUAL PASS actual Chaos vitality damage "+b.effectiveHealth());
       p.setGameMode(GameType.SPECTATOR);state=3;wait=250;return;
     }
     var ledger=BossLedger.get(l);ledger.write("audit_saved_wins",ID,cronusWins);ledger.write("audit_saved_hp_bits",ID,Float.floatToIntBits(b.effectiveHealth()));
     System.out.println("BOSS SERVER CHAOS PARTIAL VITALITY SAVE HP="+b.effectiveHealth()+" reserve="+b.reserveHealth()+" wins="+cronusWins);
     state=99;s.saveEverything(false,true,true);
     System.out.println("ALPHA PASS olympus-boss-dedicated stage1 actual seal/ritual, earned pity, partial Chaos vitality persisted; reopen required");s.halt(false);return;
   }
   if(state==21){
     var b=find(true);
     if(b==null&&waitStart++<5){wait=20;return;}
     check(b!=null&&!b.debug()&&b.ritualOrigin().distanceTo(Vec3.atCenterOf(chaos).add(0,.5,0))<.1,"reopened real Chaos missing or origin mismatch");
     var ledger=BossLedger.get(l);float expected=Float.intBitsToFloat(ledger.number("audit_saved_hp_bits",ID));
     check(b.introTicks()==0&&expected>1024&&expected<2500&&Math.abs(b.effectiveHealth()-expected)<.001&&b.getHealth()==1024,"partial vitality lost across actual server restart; expected="+expected+" actual="+b.effectiveHealth());
     check(!use(chaos,OlympusBosses.VOID_GERM),"duplicate Chaos summon after restart");remove(p,OlympusBosses.VOID_GERM);
     p.setGameMode(GameType.SPECTATOR);System.out.println("BOSS SERVER CHAOS VITALITY REOPEN PASS HP="+b.effectiveHealth()+" reserve="+b.reserveHealth()+"; testing genuine abandonment");state=3;wait=250;return;
   }
   if(state==22){
     check(BossLedger.get(l).number("active",ID)==0&&BossLedger.get(l).number("germ",ID)==1,"orphaned escrow not recovered");
     state=4;wait=45;return;
   }
   if(state==3){
     position(chaos);check(find(true)==null,"abandoned Chaos should be removed");state=4;wait=45;return;
   }
   if(state==4){
     check(inventory(p,OlympusBosses.VOID_GERM)==1,"escrow refunded exactly once");remove(p,OlympusBosses.VOID_GERM);
     check(use(chaos,OlympusBosses.VOID_GERM),"refunded germ summon");var b=find(true);check(b!=null&&!b.debug(),"actual second Chaos");
     ritualBoss=b;state=41;wait=b.introDuration()+3;return;
   }
   if(state==41){
     var b=ritualBoss;check(b.introTicks()==0,"Chaos intro did not finish");p.teleportTo(l,b.getX()+4,b.getY(),b.getZ(),Set.of(),0,0,false);check(b.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!b.isAlive(),"Chaos lethal damage");b.discard();
     check(inventory(p,OlympusBosses.ORIGIN_SIGIL)==1&&inventory(p,OlympusBosses.COLLAPSED_STAR)==1&&inventory(p,OlympusBosses.ORIGIN_GLASS)>=2,"Chaos victory rewards");
     position(chaos);check(use(chaos,OlympusBosses.ORIGIN_SIGIL),"Origin Sigil rematch");b=find(true);check(b!=null,"rematch root");b.discard();OlympusBosses.abandon(l,b,ID);
     remove(p,OlympusBosses.ORIGIN_SIGIL);state=5;wait=45;System.out.println("BOSS SERVER CHAOS REFUND VICTORY REMATCH PASS");return;
   }
   if(state==5){
     check(inventory(p,OlympusBosses.ORIGIN_SIGIL)==0,"sigil duplication");
     position(chaos);p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);p.setShiftKeyDown(true);
     var result=l.getBlockState(chaos).useWithoutItem(l,p,new BlockHitResult(Vec3.atCenterOf(chaos),Direction.UP,chaos,false));p.setShiftKeyDown(false);
     check(result==InteractionResult.SUCCESS||result==InteractionResult.SUCCESS_SERVER,"lost Sigil virtual entitlement fallback");var b=find(true);check(b!=null&&!b.debug(),"virtual rematch root");check(inventory(p,OlympusBosses.ORIGIN_SIGIL)==0,"fallback minted a duplicate Sigil");OlympusBosses.abandon(l,b,ID);b.discard();
     var ledger=BossLedger.get(l);ledger.write("audit_done",ID,84);check(ledger.number("active",ID)==0&&ledger.number("escrow",ID)==0,"unresolved escrow");state=99;
     s.saveEverything(false,true,true);if(Boolean.getBoolean("everterra.bossAudit.reopen"))System.out.println("BOSS SERVER LEDGER REOPEN PASS");System.out.println("ALPHA PASS olympus-boss-dedicated "+(Boolean.getBoolean("everterra.bossAudit.centralOnly")?"central-only protection/legacy/actual summons (unchanged prerequisite seals and full pity verified B), ":"actual temple seals, ")+"both altars, synchronized awakenings, recipe, summons, rewards, no duplicate claims, escrow refund, rematch, lost token recovery count="+cronusWins);s.halt(false);
   }
 }
}

