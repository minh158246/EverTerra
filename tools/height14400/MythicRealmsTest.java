package everterra.alpha;
import com.everterra.next.c9.*;
import com.everterra.next.worldgen.*;
import com.everterra.next.boss.*;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.*;
import net.minecraft.core.Direction;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.fabricmc.loader.api.FabricLoader;
public class MythicRealmsTest implements FabricClientGameTest {
 static void ck(boolean x,String m){if(!x)throw new IllegalStateException(m);}
 static final int[][] CHESTS={{-3,2,7},{2,2,2},{-3,2,3},{0,2,0},{0,1,2},{1,1,2},{0,1,2},{0,1,2},{0,1,-3},{0,1,0},{0,1,5},{0,1,2},{0,2,0},{0,1,4},{0,1,5},{3,1,2},{1,1,-1},{-2,1,1},{1,1,1},{0,2,1}};
 static boolean ok(InteractionResult r){return r==InteractionResult.SUCCESS||r==InteractionResult.SUCCESS_SERVER;}
 static InteractionResult use(ServerLevel l,ServerPlayer p,BlockPos b,ItemStack item){var hit=new BlockHitResult(Vec3.atCenterOf(b),Direction.UP,b,false);return item.isEmpty()?l.getBlockState(b).useWithoutItem(l,p,hit):l.getBlockState(b).useItemOn(item,l,p,InteractionHand.MAIN_HAND,hit);}
 static void tp(ServerLevel l,ServerPlayer p,BlockPos b,int dz){l.getChunkAt(b);ck(p.teleportTo(l,b.getX()+.5,b.getY(),b.getZ()+dz+.5,Set.of(),180,0,false),"test teleport");p.setDeltaMovement(Vec3.ZERO);p.resetFallDistance();}
 static void prep(ServerLevel l,ServerPlayer p,BlockPos b,int realm,int dz){p.setGameMode(GameType.CREATIVE);tp(l,p,b,dz);var w=C9World.of(l);w.state.unlock(p.getUUID(),realm);w.state.put("last:"+p.getUUID(),realm);p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);p.setHealth(p.getMaxHealth());p.setGameMode(GameType.SURVIVAL);}
 static OlympusBossEntity big(ServerLevel l,BlockPos b,boolean chaos){return l.getEntitiesOfClass(OlympusBossEntity.class,new AABB(b).inflate(90),q->q.isAlive()&&q.isChaos()==chaos).stream().findFirst().orElse(null);}
 static OlympianMiniBossEntity mini(ServerLevel l,BlockPos b){return l.getEntitiesOfClass(OlympianMiniBossEntity.class,new AABB(b).inflate(90),q->q.isAlive()).stream().findFirst().orElse(null);}
 static int inv(ServerPlayer p,Item it){int n=0;for(int j=0;j<p.getInventory().getContainerSize();j++){var a=p.getInventory().getItem(j);if(a.is(it))n+=a.getCount();}return n;}
 static void collect(ServerLevel l,ServerPlayer p,Item item,Vec3 center){var es=l.getEntitiesOfClass(ItemEntity.class,new AABB(center,center).inflate(20),e->e.getItem().is(item));ck(!es.isEmpty(),"missing trophy "+item);var e=es.getFirst();p.teleportTo(l,e.getX(),e.getY(),e.getZ(),Set.of(),0,0,false);e.playerTouch(p);}
 public void runTest(ClientGameTestContext c){
  var key=ResourceKey.create(Registries.WORLD_PRESET,Identifier.parse("everterra_next:nine_heavens"));
  c.runOnClient(mc->{mc.options.renderDistance().set(3);mc.options.simulationDistance().set(5);mc.options.framerateLimit().set(30);mc.options.enableVsync().set(false);});
  try(var world=c.worldBuilder().setUseConsistentSettings(false).adjustSettings(s->{s.setName("Mythic realm relocation QA");s.setSeed("42");s.setGameMode(SelectedGameMode.CREATIVE);s.setAllowCommands(true);s.setWorldType(s.getNormalPresetList().stream().filter(e->e.preset().is(key)).findFirst().orElseThrow());}).create()){
   var server=world.getServer();c.waitFor(mc->mc.player!=null&&mc.level!=null,4800);
   server.runCommand("gamerule minecraft:spawn_mobs false");
   System.out.println("MYTHIC REALMS WORLD READY");
   var names=server.computeOnServer(s->{var w=C9World.of(s.overworld());ck(w!=null&&w.mythic.enabled,"fresh world");return w.mythic.sites.stream().map(C9MythicLayout.Site::name).toList();});
   if(!Boolean.getBoolean("c9.mythic.travel")&&!Boolean.getBoolean("c9.mythic.rites"))for(String id:List.of("hades","zeus","poseidon","chronos","chaos")){
    System.out.println((String)server.computeOnServer(s->{var l=s.overworld();var w=C9World.of(l);var p=w.mythic.bossPos(id);l.getChunkAt(p);
     if(id.equals("chaos")||id.equals("chronos")){
      ck(l.getBlockState(p).is(id.equals("chaos")?OlympusBosses.CHAOS_ALTAR:OlympusBosses.CRONUS_ALTAR),"missing original altar "+id+" "+l.getBlockState(p));
      if(id.equals("chronos"))for(int[] a:new int[][]{{-47,25},{47,25},{0,35}}){var q=p.offset(a[0],0,a[1]);l.getChunkAt(q);ck(!l.getBlockState(q).isAir(),"missing dial "+q);}
     }else{var site=OlympianMiniBossSites.at(l,p);ck(site!=null&&site.generated(l),"mini court "+id+" "+l.getBlockState(p));}
     return "MYTHIC BOSS "+id+" "+p.toShortString();
    }));
   }
   if(!Boolean.getBoolean("c9.mythic.rites")&&!Boolean.getBoolean("c9.mythic.travel"))for(String id:names){
    if(List.of("poseidon","chronos","chaos").contains(id))continue;
    System.out.println((String)server.computeOnServer(s->{var l=s.overworld();var w=C9World.of(l);var site=w.mythic.named(id);var pos=w.mythic.worldPos(site);BlockPos chest;
     if(site.family()==0){chest=OlympusTemples.chestPositions(w.mythic.temple(id)).getFirst();}
     else{int index=site.family()==1?site.kind():site.family()==5?site.kind()+15:site.kind()+3;var a=CHESTS[index];chest=pos.offset(a[0],a[1],a[2]);}
     l.getChunkAt(chest);
     ck(l.getBlockState(chest).is(Blocks.CHEST),"missing "+id+" chest "+chest+" "+l.getBlockState(chest));
     var be=l.getBlockEntity(chest);ck(be instanceof RandomizableContainerBlockEntity,"missing block entity "+id);
     var b=(RandomizableContainerBlockEntity)be;ck(b.getLootTable()!=null,"missing loot "+id);String table=b.getLootTable().identifier().toString();b.unpackLootTable(null);
     int count=0;for(int i=0;i<b.getContainerSize();i++)count+=b.getItem(i).getCount();ck(count>0,"empty "+id+" "+table);
     return "MYTHIC STRUCTURE "+id+" L"+site.realm()+" "+chest.toShortString()+" "+table+" "+count;
    }));
   }
   if(Boolean.getBoolean("c9.mythic.rites")){
    int index=0;
    for(String id:List.of("zeus","poseidon","hades")){
     final int k=index++;var b=server.computeOnServer(s->C9World.of(s.overworld()).mythic.bossPos(id));
     server.computeOnServer(s->{var l=s.overworld();prep(l,l.players().getFirst(),b,k==2?1:6,13);return true;});
     c.waitFor(mc->mc.player!=null&&mc.level!=null&&mc.level.getEntitiesOfClass(OlympianMiniBossEntity.class,new AABB(b).inflate(90),q->q.isAlive()&&q.introTicks()==0).size()>0,4800);
     c.waitTicks(10);
     var at=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var boss=mini(l,b);ck(boss!=null&&!boss.debug()&&boss.getKind().ordinal()==k,"real awakening "+id);var v=boss.position();ck(p.teleportTo(l,v.x+3,v.y,v.z,Set.of(),0,0,false),"move to boss");ck(boss.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!boss.isAlive(),"defeat "+id);return v;});
     c.waitTicks(14);
     server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var item=FourfoldRite.TROPHY[k];if(inv(p,item)==0)collect(l,p,item,at);ck(inv(p,item)==1,"trophy "+id);p.setGameMode(GameType.CREATIVE);return true;});
     System.out.println("MYTHIC REAL AWAKENING/TROPHY "+id);
    }
    var chr=server.computeOnServer(s->C9World.of(s.overworld()).mythic.bossPos("chronos"));
    var solution=server.computeOnServer(s->ChronosRite.solution(s.overworld().getSeed(),chr.getX(),chr.getZ()));
    server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();prep(l,p,chr,6,4);ck(ok(use(l,p,chr,ItemStack.EMPTY)),"Chronos focus");return true;});
    int[][] dials={{-47,25},{47,25},{0,35}};
    for(int i=0;i<3;i++){final int k=i;var d=chr.offset(dials[k][0],0,dials[k][1]);server.computeOnServer(s->{var l=s.overworld();var pl=l.players().getFirst();tp(l,pl,d,2);int clicks=solution[k]==0?3:solution[k];for(int j=0;j<clicks;j++)ck(ok(use(l,pl,d,ItemStack.EMPTY)),"dial "+k);return true;});}
    server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();tp(l,p,chr,6);ck(ok(use(l,p,chr,ItemStack.EMPTY)),"Chronos convergence");return true;});
    c.waitFor(mc->mc.level!=null&&mc.level.getEntitiesOfClass(OlympusBossEntity.class,new AABB(chr).inflate(90),q->q.isAlive()&&!q.isChaos()&&q.attackIndex()>=0).size()>0,4800);
    var at=server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var b=big(l,chr,false);ck(b!=null&&!b.debug(),"real Chronos");var v=b.position();p.teleportTo(l,v.x+3,v.y,v.z,Set.of(),0,0,false);ck(b.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!b.isAlive(),"Chronos defeated");return v;});
    c.waitTicks(14);
    server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var item=FourfoldRite.TROPHY[3];if(inv(p,item)==0)collect(l,p,item,at);ck(inv(p,item)==1,"Chronos trophy");p.setGameMode(GameType.CREATIVE);return true;});
    System.out.println("MYTHIC CHRONOS REAL PUZZLE/TROPHY PASS");
   }
   server.computeOnServer(s->{var l=s.overworld();var w=C9World.of(l);var p=l.players().getFirst();var crown=w.node(9);l.getChunkAt(crown);
     p.teleportTo(l,crown.getX()+.5,crown.getY()+1,crown.getZ()+.5,Set.of(),0,0,false);w.state.unlock(p.getUUID(),9);w.state.put("last:"+p.getUUID(),9);
     p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);p.setShiftKeyDown(true);C9Travel.interact(p,crown,false);p.setShiftKeyDown(false);return true;
   });
   c.waitTicks(8);
   server.computeOnServer(s->{var l=s.overworld();var w=C9World.of(l);C9Travel.interact(l.players().getFirst(),w.node(9),false);return true;});
   var dest=server.computeOnServer(s->{var w=C9World.of(s.overworld());return w.mythic.bossPos("chaos");});
   c.waitFor(mc->mc.player.getBlockY()==dest.getY()&&Math.abs(mc.player.getBlockX()-dest.getX())<3,4800);
   c.waitTicks(30);
   if(Boolean.getBoolean("c9.mythic.rites")){
     int[][] pads={{-53,-12},{53,-12},{20,38},{-28,-37}};
     for(int i=0;i<4;i++){final int k=i;var pad=dest.offset(pads[k][0],0,pads[k][1]);server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();tp(l,p,pad,2);var item=FourfoldRite.TROPHY[k];ItemStack held=ItemStack.EMPTY;for(int j=0;j<p.getInventory().getContainerSize();j++){var a=p.getInventory().getItem(j);if(a.is(item)){held=a.copy();a.shrink(1);break;}}ck(!held.isEmpty()&&ok(use(l,p,pad,held))&&held.isEmpty(),"Chaos offering "+k);return true;});c.waitTicks(10);}
     server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();tp(l,p,dest,9);ck(ok(use(l,p,dest,ItemStack.EMPTY)),"Chaos convergence");return true;});
     c.waitFor(mc->mc.level!=null&&mc.level.getEntitiesOfClass(OlympusBossEntity.class,new AABB(dest).inflate(90),q->q.isAlive()&&q.isChaos()&&q.attackIndex()>=0).size()>0,4800);
     server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();var b=big(l,dest,true);ck(b!=null&&!b.debug(),"real Chaos");var v=b.position();p.teleportTo(l,v.x+3,v.y,v.z,Set.of(),0,0,false);ck(b.hurtServer(l,l.damageSources().playerAttack(p),10000)&&!b.isAlive(),"Chaos defeat");return true;});
     c.waitTicks(14);
     server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();tp(l,p,dest,72);return true;});
     System.out.println("MYTHIC CHAOS FOURFOLD AWAKENING/VICTORY PASS");
   }
   ck(server.computeOnServer(s->{var l=s.overworld();var p=l.players().getFirst();return C9ChaosTravel.allowed(C9World.of(l),p.getUUID(),p.getX(),p.getY(),p.getZ());}),"Chaos travel access");
   server.computeOnServer(s->{var l=s.overworld();var w=C9World.of(l);var p=l.players().getFirst();var heart=w.mythic.worldPos(w.mythic.named("chaos")).offset(0,0,72);
     ck(l.getBlockState(heart).is(C9.HEART),"missing return heart");C9Travel.interact(p,heart,false);return true;});
   c.waitFor(mc->mc.player.getBlockY()<dest.getY()-100,4800);
   System.out.println("MYTHIC REALMS CLIENT PASS");
  }
 }
}




