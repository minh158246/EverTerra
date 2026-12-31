package com.everterra.next.c9;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.Level;
import com.everterra.next.worldgen.OlympianMiniBossSites;
import java.util.UUID;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import com.mojang.authlib.GameProfile;
public final class C9Audit implements DedicatedServerModInitializer {
  static void ck(boolean v,String m){if(!v)throw new AssertionError(m);}
  static void guard(net.minecraft.server.MinecraftServer s) throws Exception{
    var marker=s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("everterra-height14400.world");
    ck(java.nio.file.Files.readString(marker).contains("24/16/24"),"real world marker");
    var root=net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("fixture-saves");
    var existing=root.resolve("unmarked-old");
    java.nio.file.Files.createDirectories(existing);
    var data=existing.resolve("level.dat");
    if(!java.nio.file.Files.exists(data))java.nio.file.Files.writeString(data,"unmodified guard sentinel");
    var storage=net.minecraft.world.level.storage.LevelStorageSource.createDefault(root);
    boolean blocked=false;
    try(var access=storage.createAccess("unmarked-old")){throw new AssertionError("unmarked existing world accepted");}
    catch(java.io.IOException|IllegalStateException e){blocked=e.getMessage().contains("Refusing existing unmarked");}
    ck(blocked,"old world rejection");
    ck(java.nio.file.Files.readString(data).equals("unmodified guard sentinel")&&!java.nio.file.Files.exists(existing.resolve("everterra-height14400.world")),"old world unchanged");
    System.out.println("HEIGHT133 GUARD PASS old save blocked, data untouched");
  }

  static void fetch(ServerLevel l,BlockPos p){
    var w=C9World.of(l);var a=w.terrain;
    long time=System.nanoTime(),n=a.chunks.sum(),cost=a.nanos.sum(),writes=a.writes.sum();
    var c=l.getChunk(p.getX()>>4,p.getZ()>>4);
    System.out.printf("C9 PROFILE x=%d ms=%.1f heap=%.1fMiB generated=%d workMs=%.1f writes=%d entities=%d%n",
    p.getX()-w.tree.x(),(System.nanoTime()-time)/1e6,(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1048576.,
    a.chunks.sum()-n,(a.nanos.sum()-cost)/1e6,a.writes.sum()-writes,c.getBlockEntities().size());
  }
  static final class ProbePearl extends net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl {
    ProbePearl(ServerLevel l,ServerPlayer p){super(l,p,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ENDER_PEARL));}
    void impact(BlockPos pos){
        onHit(new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),net.minecraft.core.Direction.UP,pos,false));
    }
  }
  static void branch(ServerLevel l,C9World w,int id,int distance){
    double a=TreeScale.bend(id,distance);
    int x=(int)Math.round(Math.cos(a)*distance),z=(int)Math.round(Math.sin(a)*distance);
    double d=Math.hypot(x,z),f=d/TreeScale.length(id);
    int dy=id==0?-56-(int)(f*65):55+(int)(f*90+11*Math.sin(d*.012+id));
    var pos=w.node(id).offset(x,dy,z);
    fetch(l,pos);ck(!l.getBlockState(pos).isAir(),"missing limb "+id+" "+pos);
    if(id==9){
        int leaves=0;
        for(int k=pos.getY()+1;k<=w.floor(id)+191;k++){
            if(l.getBlockState(new BlockPos(pos.getX(),k,pos.getZ())).is(Blocks.OAK_LEAVES))leaves++;
        }
        ck(leaves>0,"crown leaves");
        System.out.println("C9 CROWN PASS "+leaves+" leaf blocks in far limb column");
    }
    System.out.println("C9 LIMB id="+id+" r="+distance+" block="+l.getBlockState(pos));
  }
  static ServerPlayer player(ServerLevel l,BlockPos node,int n){
    var profile=new GameProfile(new UUID(45,n),"C9Audit"+n);
    var p=new ServerPlayer(l.getServer(),l,profile,ClientInformation.createDefault());
    var connection=new Connection(PacketFlow.SERVERBOUND);
    new ServerGamePacketListenerImpl(l.getServer(),connection,p,CommonListenerCookie.createInitial(profile,false));
    p.snapTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(node.above().east(n)));
    l.addNewPlayer(p);return p;
  }
  // Only the isolated audit JAR has access to this fixture. Simulate a foreign
  // world editor closing a landing after departure, restore every cell before save.
  static void travelSafety(ServerLevel l,C9World w,boolean load){
    var node=w.node(2);
    fetch(l,node);
    System.out.println("C9 SAFETY TREE "+w.tree+" seed="+l.getSeed());
    fetch(l,node.east(48));
    for(int id=0;id<=9;id++)shrineRoute(l,w.node(id),id);
    System.out.println("C9 PATH PASS all 10 alternate seed Heart to Sigil corridors");
    var player=player(l,w.node(-1),6);
    var key=player.getUUID();
    var original=player.position();
    try{
        ck(w.state.last(key)==-1&&!C9Travel.rides.containsKey(key),"stale transfer after restart");
        ck(C9Travel.begin(player,2),"walk-off start");
        player.snapTo(original.add(0,0,10));C9Travel.tick(l);
        ck(!C9Travel.rides.containsKey(key)&&w.state.last(key)==-1,"walk-off cancel");
        player.snapTo(original);
        ck(C9Travel.begin(player,2),"disconnect start");
        C9Travel.disconnect(key);
        ck(!C9Travel.rides.containsKey(key)&&w.state.last(key)==-1,"disconnect cleanup");
        ck(C9Travel.begin(player,2),"death start");
        player.setHealth(0);C9Travel.tick(l);
        ck(!C9Travel.rides.containsKey(key)&&w.state.last(key)==-1,"dead actor transfer");
        player.setHealth(player.getMaxHealth());
        ck(C9Travel.begin(player,2),"blocked trip start");
        var chunk=l.getChunk(node.getX()>>4,node.getZ()>>4);
        var section=chunk.getSection(chunk.getSectionIndex(node.getY()+1));
        int sy=(node.getY()+1)&15;
        var saved=new java.util.LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        try{
            for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++){
                var p=node.above().offset(dx,0,dz);
                ck((p.getX()>>4)==(node.getX()>>4)&&(p.getZ()>>4)==(node.getZ()>>4),"landing chunk");
                saved.put(p,section.setBlockState(p.getX()&15,sy,p.getZ()&15,Blocks.STONE.defaultBlockState(),false));
            }
            ck(C9Travel.landing(w,l,2)==null,"fully blocked destination accepted");
            C9Travel.rides.put(key,new C9Travel.Ride(-1,2,l.getGameTime()-44));
            C9Travel.tick(l);
            ck(!C9Travel.rides.containsKey(key)&&player.position().distanceToSqr(original)<.001&&w.state.last(key)==-1,
               "obstructed arrival moved player");
            ck(!C9Travel.begin(player,2),"departure to blocked station");
            var spare=node.above().offset(4,0,4);
            section.setBlockState(spare.getX()&15,sy,spare.getZ()&15,saved.get(spare),false);
            ck(spare.equals(C9Travel.landing(w,l,2)),"last free tile not found");
        }finally{
            saved.forEach((p,b)->section.setBlockState(p.getX()&15,sy,p.getZ()&15,b,false));
        }
        ck(C9Travel.land(w,player,2)&&C9Travel.land(w,player,-1),"could not resume after obstruction");
        System.out.println("C9 SAFETY PASS walk-off, disconnect cleanup, zero health, 81 obstructed tiles, last free tile, retry, reload="+load);
    }finally{
        C9Travel.disconnect(key);
        l.removePlayerImmediately(player,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
    }
  }
  static void concurrent(ServerLevel l,C9World w){
    var p=player(l,w.node(-1),1);var q=player(l,w.node(-1),2);
    try{
        w.state.put("last:"+p.getUUID(),-1);w.state.put("last:"+q.getUUID(),-1);
        ck(!C9Travel.begin(p,9),"locked crown");
        ck(C9Travel.begin(p,2)&&C9Travel.begin(q,2),"dual activation");
        ck(!C9Travel.begin(q,2),"duplicate activation");
        long time=l.getGameTime();
        for(var a:new ServerPlayer[]{p,q})
            C9Travel.rides.put(a.getUUID(),new C9Travel.Ride(-1,2,time-44));
        C9Travel.tick(l);
        ck(w.nodeAt(p.blockPosition())==2&&w.nodeAt(q.blockPosition())==2&&!p.blockPosition().equals(q.blockPosition()),"dual landing");
        ck(!p.teleportTo(l,p.getX(),w.floor(3),p.getZ(),java.util.Set.of(),0,0,false),"unapproved teleport");
        var pearl=new ProbePearl(l,p);
        pearl.impact(w.node(3));ck(pearl.isRemoved()&&w.nodeAt(p.blockPosition())==2,"pearl");
        p.startFallFlying();
        p.snapTo(net.minecraft.world.phys.Vec3.atCenterOf(w.node(2).above(196)));
        C9Travel.tick(l);ck(w.nodeAt(p.blockPosition())==2,"flight recovery");p.stopFallFlying();
        ck(C9Travel.rescue(q,w)&&C9Travel.land(w,p,-1)&&C9Travel.land(w,q,-1),"rescue");
        System.out.println("C9 MULTI PASS two server actors, distinct arrivals, lock, rescue, return");
    }finally{
        for(var a:new ServerPlayer[]{p,q}){
            C9Travel.disconnect(a.getUUID());
            l.removePlayerImmediately(a,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }
    }
  }
  static void ecoAudit(ServerLevel l,C9World w,boolean load){
    int cy=w.floor(5),cx=w.tree.x()-84,cz=w.tree.z()+10;
    var inside=new BlockPos(cx+6,cy,cz);var outside=new BlockPos(cx+25,cy,cz);
    l.getChunk(inside.getX()>>4,inside.getZ()>>4);l.getChunk(outside.getX()>>4,outside.getZ()>>4);
    ck(l.getFluidState(inside.below()).is(net.minecraft.tags.FluidTags.WATER),"real high ocean fluid");
    if(!load){
        var type=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.parse("minecraft:oak_boat"));
        ck(type!=null,"boat registry");
        var e=type.create(l,net.minecraft.world.entity.EntitySpawnReason.NATURAL);
        var ctrl=type.create(l,net.minecraft.world.entity.EntitySpawnReason.NATURAL);
        ck(e!=null&&ctrl!=null,"boat instances");
        e.snapTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(inside).add(0,.1,0));
        ctrl.snapTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(outside).add(0,.1,0));
        l.addFreshEntity(e);l.addFreshEntity(ctrl);
        var start=e.position();var controlStart=ctrl.position();
        var first=C9OceanBridge.force(l,w,e,l.getGameTime());
        ck(first.x<0&&Math.abs(first.z)>.0001,"inward and tangential boat force "+first);
        ck(C9OceanBridge.force(l,w,ctrl,l.getGameTime()).lengthSqr()==0,"outside control force");
        for(int k=0;k<30;k++){C9OceanBridge.force(l,w,e,l.getGameTime()+k);e.tick();ctrl.tick();}
        double moved=e.position().subtract(start).horizontalDistance(),control=ctrl.position().subtract(controlStart).horizontalDistance();
        ck(moved>.05,"vanilla boat actual motion");
        var probe=new net.minecraft.world.entity.item.ItemEntity(l,cx+5.5,cy-3,cz+.5,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COBBLESTONE));
        l.addFreshEntity(probe);var down=C9OceanBridge.force(l,w,probe,l.getGameTime());
        ck(down.y<0,"submerged downward force "+down);
        System.out.printf("C9 HIGH WATER PASS actual boat displacement %.3f control %.3f first=%s submerged=%s%n",moved,control,first,down);
        e.discard();ctrl.discard();probe.discard();
    }
    int id=2,arm=2,d=C9BranchDistricts.siteRadius(id,1);
    var site=w.node(id).offset(C9BranchDistricts.siteX(id,arm,1),C9BranchDistricts.roadY(id,d)+1,C9BranchDistricts.siteZ(id,arm,1));
    l.getChunk(site.getX()>>4,site.getZ()>>4);
    var actor=player(l,w.node(id),5);
    try{
        w.state.unlock(actor.getUUID(),id);w.state.put("last:"+actor.getUUID(),id);
        actor.snapTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(site));
        long tick=180-Math.floorMod(actor.getId(),180);
        String key="districtNPC:"+id+":"+arm;
        if(!load){
            var mob=C9DistrictPopulation.tick(l,w,actor,id,tick);
            ck(w.state.get(key,0)==1&&mob instanceof net.minecraft.world.entity.npc.villager.Villager,"district resident spawn");
            var v=(net.minecraft.world.entity.npc.villager.Villager)mob;
            ck(v.getVillagerData().profession().is(net.minecraft.world.entity.npc.villager.VillagerProfession.FARMER),"real farmer profession");
            ck(!v.getOffers().isEmpty(),"real villager offers");
            System.out.println("C9 DISTRICT RESIDENT PASS actual accepted spawn and profession, offers="+v.getOffers().size());
        } else ck(w.state.get(key,0)==1,"resident spawn claim persists");
        ck(C9DistrictPopulation.tick(l,w,actor,id,tick)==null,"duplicate resident");
        System.out.println("C9 DISTRICT RESIDENT CLAIM PASS reload="+load);
    }finally{l.removePlayerImmediately(actor,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);}
  }
  static void echoAudit(ServerLevel l,C9World w,boolean load){
    BlockPos found=null;
    if(load&&w.state.get("qa_echoY",0)>0){
        found=new BlockPos(w.state.get("qa_echoX",0),w.state.get("qa_echoY",0),w.state.get("qa_echoZ",0));
        l.getChunk(found.getX()>>4,found.getZ()>>4);
    }else{
        var candidates=new java.util.ArrayList<C9Discovery.Landmark>();
        int cx=Math.floorDiv(w.tree.x(),512),cz=Math.floorDiv(w.tree.z(),512);
        for(int dx=-8;dx<=8;dx++)for(int dz=-8;dz<=8;dz++){
            var a=C9Discovery.candidate(w.seed,cx+dx,cz+dz);
            if(a==null||!C9Discovery.matches(w,a.chunkX(),a.chunkZ()))continue;
            double terrainY=l.getChunkSource().randomState().sampleBlockValueUncached(
               com.everterra.next.worldgen.PlanetTerrainDensity.surfaceField(l.getChunkSource().getGenerator()),a.chunkX()*16+8,0,a.chunkZ()*16+8);
            if(terrainY>=72&&terrainY<=165)candidates.add(a);
        }
        candidates.sort(java.util.Comparator.comparingLong(a->w.tree.squared(a.chunkX()*16+8,a.chunkZ()*16+8)));
        for(var a:candidates.stream().limit(10).toList()){
            System.out.println("C9 ECHO CANDIDATE "+a);l.getChunk(a.chunkX(),a.chunkZ());
            for(int dx=6;dx<=10;dx++)for(int dz=6;dz<=10;dz++)for(int y=65;y<=192;y++){
                var p=new BlockPos(a.chunkX()*16+dx,y,a.chunkZ()*16+dz);
                if(l.getBlockState(p).is(C9.ECHO)){found=p;break;}
            }
            if(found!=null)break;
        }
        ck(found!=null,"no real surface root echo");
        w.state.put("qa_echoX",found.getX());w.state.put("qa_echoY",found.getY());w.state.put("qa_echoZ",found.getZ());
    }
    ck(l.getBlockState(found).is(C9.ECHO),"echo did not persist");
    var actor=player(l,w.node(-1),4);
    try{
        actor.snapTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(found.east(1)));
        int before=w.state.fragments(actor.getUUID());
        C9Discovery.interact(actor,found);
        int after=w.state.fragments(actor.getUUID());
        ck(after==before+(load?0:1),"echo claim or persistence");
        C9Discovery.interact(actor,found);
        ck(w.state.fragments(actor.getUUID())==after,"duplicate echo");
        System.out.println("C9 DISCOVERY PASS real root echo "+found+" reload="+load);
    }finally{l.removePlayerImmediately(actor,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);}
  }
  static void progression(ServerLevel l,C9World w,boolean reload){
    var items=net.minecraft.core.registries.BuiltInRegistries.ITEM;
    var banned=java.util.Set.of("titan_heart","chaos_core","thunderheart","abyssal_pearl","stygian_soul","crown_of_eternity","titan_alloy","clockwork_shard","origin_glass","collapsed_star");
    String[][] gifts={
        {"hephaestus_emblem"},{"hades_seal"},{"demeter_emblem","hestia_emblem"},{"pandora_emblem"},{"hermes_emblem"},
        {"poseidon_seal","tide_seal","aphrodite_emblem"},
        {"zeus_seal","oath_seal","dawn_seal","athena_emblem","hera_emblem","apollo_emblem"},
        {"ares_emblem"},{"artemis_emblem","dionysus_emblem"},{"ananke_emblem"}};
    for(int id=0;id<=9;id++){
      final int realm=id;
      var seen=new java.util.HashSet<String>();
      for(var site:w.sites.all()){
        if(site.id()!=id)continue;
        var gift=C9Progression.gift(w,site);if(gift==null)continue;
        var at=C9Progression.toWorld(w,site,1,site.radius()+3,1);fetch(l,at);
        ck(l.getBlockState(at).is(Blocks.CHEST),"cache missing "+id+" "+at);
        ck(l.getBlockState(at.above()).isAir(),"cache blocked "+id);
        var chest=(net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity)l.getBlockEntity(at);
        ck(chest!=null,"cache BE "+id);
        if(!reload){ck(C9Progression.table(w,site).equals(chest.getLootTable()),"assigned loot table "+id+" "+chest.getLootTable());chest.unpackLootTable(null);}
        else ck(chest.getLootTable()==null,"loot regenerated "+id);
        var contents=new java.util.TreeMap<String,Integer>();
        for(int slot=0;slot<chest.getContainerSize();slot++){
           var it=chest.getItem(slot);if(it.isEmpty())continue;
           String name=items.getKey(it.getItem()).toString();
           ck(!banned.contains(name.substring(name.indexOf(':')+1)),"boss-only loot leak "+name);
           contents.merge(name,it.getCount(),Integer::sum);
        }
        for(int n=gift[0];n<gift[1];n++){
            String name="everterra_next:"+gifts[id][n];ck(contents.getOrDefault(name,0)==1&&seen.add(name),"missing/duplicate affinity "+name);
        }
        for(int n=0;n<gifts[id].length;n++)if(n<gift[0]||n>=gift[1])ck(!contents.containsKey("everterra_next:"+gifts[id][n]),"unexpected/duplicate affinity");
        int hash=contents.hashCode();String key="progression-cache:"+id+":"+gift[0];
        if(!reload)w.state.put(key,hash);
        ck(w.state.get(key,0)==hash,"loot changed across reload "+id);
        System.out.println("C9 LOOT PASS realm="+id+" location="+gift[0]+" "+contents+" reload="+reload);
      }
      ck(seen.size()==gifts[id].length,"affinity distribution incomplete realm="+id);
    }
    for(var site:w.sites.all()){
      int i=C9Progression.altarIndex(w,site);if(i<0)continue;
      var pos=C9Progression.toWorld(w,site,-1,site.radius()+3,1);fetch(l,pos);
      var a=l.getBlockState(pos);
      ck(a.is(com.everterra.next.mining.PenglaiRelicsWorld.ALTAR)&&a.getValue(com.everterra.next.mining.PenglaiRelicsWorld.NATURAL)&&a.getValue(com.everterra.next.mining.PenglaiRelicsWorld.ISLAND)==i,"Penglai altar "+i);
      if(!reload){
        var actor=player(l,pos,11+i);
        try{
          var shards=new net.minecraft.world.item.ItemStack(com.everterra.next.mining.PenglaiRelicsWorld.SHARD,3);
          actor.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,shards);
          var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),net.minecraft.core.Direction.UP,pos,false);
          a.useItemOn(shards,l,actor,net.minecraft.world.InteractionHand.MAIN_HAND,hit);
          ck(shards.isEmpty()&&actor.getInventory().countItem(com.everterra.next.mining.PenglaiRelicsWorld.SEALS[i])==1,"actual sanctuary exchange "+i);
        }finally{l.removePlayerImmediately(actor,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);}
      }
      System.out.println("C9 SANCTUARY PASS "+i+" "+pos);
    }
    String[][] crafts={{"titan_alloy","clockwork_shard","titan_heart"},{"origin_glass","collapsed_star","chaos_core"}};
    for(var names:crafts){
       var in=net.minecraft.world.item.crafting.CraftingInput.of(3,1,java.util.List.of(
          new net.minecraft.world.item.ItemStack(items.getValue(C9.id(names[0]))),new net.minecraft.world.item.ItemStack(items.getValue(C9.id(names[1]))),new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHER_STAR)));
       var r=l.getServer().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,in,l).orElseThrow();
       ck(r.value().assemble(in).is(items.getValue(C9.id(names[2]))),"required boss material recipe "+names[2]);
       System.out.println("C9 BOSS MATERIAL RECIPE PASS "+names[2]);
    }
    String[] target={"nether_quartz_ore","gold_ore","iron_ore","lapis_ore","et:nephrite_ore","et:cloudjade_ore","et:aether_crystal_ore","diamond_ore","emerald_ore","et:aether_crystal_ore"};
    for(int sample=0;sample<=10;sample++){
      int id=sample==10?4:sample;String wanted=sample==10?"et:stormvein_ore":target[id];
      BlockPos found=null;
      int minX=((w.tree.x()+256)&~15)-w.tree.x(),minZ=((w.tree.z()+96)&~15)-w.tree.z();
      search:for(int x=minX;x<544;x+=16)for(int z=minZ;z<352;z+=16)
        for(var q:C9Progression.plan(w.seed,id,x,z)){
          if(!q.id().equals(wanted))continue;
          int dy=C9Land.elevation(w.seed,w.layout.settings.realmRadius(),id,q.x(),q.z());
          if(dy==C9Land.VOID||w.sites.at(id,q.x(),q.z())!=null)continue;
          int top=w.floor(id)+dy;
          // Choose only an underground location away from primary transport.
          if(TreeScale.branch(id,q.x(),q.z(),Math.hypot(q.x(),q.z()))<25)continue;
          var pos=w.node(id).offset(q.x(),dy-q.depth(),q.z());
          fetch(l,pos);
          if(l.getBlockState(pos).is(C9Progression.block(q.id()))&&
             !l.getBlockState(pos.above()).isAir()){found=pos;break search;}
        }
      ck(found!=null,"no placed ore "+id+" "+wanted);
      var drops=net.minecraft.world.level.block.Block.getDrops(l.getBlockState(found),l,found,null,null,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE));
      ck(!drops.isEmpty(),"empty ore drops "+id);
      System.out.println("C9 MINE PASS realm="+id+" "+wanted+" "+found+" drop="+drops);
    }
  }
  static void checkSites(ServerLevel l,C9World w,boolean reload){
      int n=0;
      for(var size:C9Sites.Scale.values()){
          int realm=new int[]{7,5,4,2}[size.ordinal()];
          var site=w.sites.all().stream().filter(p->p.id()==realm&&p.scale()==size).findFirst().orElseThrow();
          var at=w.node(realm).offset(site.x(),site.y(),site.z());
          fetch(l,at);
          ck(l.getBlockState(at).is(C9Shrines.lamp(realm))&&l.getBlockState(at.above()).isAir()&&l.getBlockState(at.above(2)).isAir(),"site landing "+size+" "+at);
          System.out.println("C9 SITE PASS "+size+" realm="+realm+" "+at+" reload="+reload);
          n++;
      }
      ck(n==4,"all sizes");
  }
  static void codecAudit(ServerLevel l,BlockPos p){
    var c=l.getChunk(p.getX()>>4,p.getZ()>>4);
      var types=java.util.EnumSet.allOf(net.minecraft.world.level.levelgen.Heightmap.Types.class);
      net.minecraft.world.level.levelgen.Heightmap.primeHeightmaps(c,types);
      var vanilla=new java.util.ArrayList<long[]>();
      for(var type:types)vanilla.add(c.getOrCreateHeightmapUnprimed(type).getRawData().clone());
      C9Terrain.prime(c);
      int index=0;
      for(var type:types)ck(java.util.Arrays.equals(vanilla.get(index++),c.getOrCreateHeightmapUnprimed(type).getRawData()),
          "sparse heightmap "+type+" at "+p);
      System.out.println("C9 HEIGHT PASS "+types.size()+" vanilla heightmaps match "+p);
    var data=net.minecraft.world.level.chunk.storage.SerializableChunkData.copyOf(l,c);
    String prop="everterra.c9.disableFastSave";
    System.setProperty(prop,"true");var expected=data.write();System.clearProperty(prop);var actual=data.write();
    ck(expected.equals(actual),"fast save changes NBT");
    long base=0,fast=0;
    for(int i=0;i<3;i++){
        System.setProperty(prop,"true");long t=System.nanoTime();var x=data.write();base+=System.nanoTime()-t;
        System.clearProperty(prop);t=System.nanoTime();var y=data.write();fast+=System.nanoTime()-t;
        ck(x.equals(y),"fast save repeat mismatch");
    }
    System.out.printf("C9 CODEC EQUAL pos=%s vanilla=%.2fms fast=%.2fms (mean 3 writes)%n",p,base/3e6,fast/3e6);
  }
  // Reach a face of the real shrine using adjacent foot positions. A direct
  // teleport for the client interaction alone cannot prove the route is open.
  static void shrineRoute(ServerLevel level,BlockPos node,int id){
    var shrine=node.east(48).above();
    ck(level.getBlockState(shrine).is(C9.SHRINE),"shrine "+id);
    var todo=new java.util.ArrayDeque<BlockPos>();
    var visited=new java.util.HashSet<BlockPos>();
    todo.add(node.above());visited.add(node.above());
    int far=0;
    while(!todo.isEmpty()){
        var feet=todo.removeFirst();
        far=Math.max(far,feet.getX()-node.getX());
        if(feet.distManhattan(shrine)==1)return;
        for(var face:net.minecraft.core.Direction.Plane.HORIZONTAL){
            var step=feet.relative(face);
            if(step.getX()<node.getX()||step.getX()>shrine.getX()||Math.abs(step.getZ()-node.getZ())>4)continue;
            for(int dy=-1;dy<=1;dy++){
                var next=step.offset(0,dy,0);
                if(visited.contains(next)||Math.abs(next.getY()-shrine.getY())>3)continue;
                if(!level.getBlockState(next.below()).isSolidRender())continue;
                boolean clear=true;
                for(int y=0;y<2+Math.max(0,-dy);y++){
                    var p=next.above(y);
                    if(!level.getBlockState(p).getCollisionShape(level,p).isEmpty()||!level.getFluidState(p).isEmpty()){
                        clear=false;break;
                    }
                }
                if(dy>0&&!level.getBlockState(feet.above(2)).getCollisionShape(level,feet.above(2)).isEmpty())clear=false;
                if(clear){visited.add(next);todo.addLast(next);}
            }
        }
    }
    throw new AssertionError("Sigil route blocked at layer "+id+" after x+"+far);
  }
  static void test(ServerLevel l,boolean load){
    var w=C9World.of(l);ck(w!=null,"no C9 world");
    if(Boolean.getBoolean("c9.oldP21")){
        if(w.realmBearer)throw new AssertionError("legacy world acquired new tree geometry");
        ck(load&&w.state.get(C9ExpeditionSupport.FORMAT,0)==0&&w.expeditions.length==0,"legacy stamp incorrectly upgraded");
        ck(Frontier.enabled(w),"old outer generation flag changed");
        System.out.println("C9 OLD P21 STAMP PASS no expedition retrofit, frontier preserved");
    }
    System.out.println("C9 TREE "+w.tree+" spawn "+w.originX+" "+w.originZ+" seed="+l.getSeed());
    for(var layer:w.layout.layers){
        int id=layer.layerId();
        var sample=C9RealmCycle.sample(layer,w.tree.x(),w.tree.z(),1234567L);
        String key="audit:weather:"+id;
        if(!load)w.state.put(key,sample.hashCode());
        ck(w.state.get(key,0)==sample.hashCode(),"unstable saved realm "+id);
    }
    System.out.println("C9 CYCLE PASS 10 local profiles same reference tick reload="+load);
    var uid=new UUID(134,42);int h=w.tree.hashCode();
    if(!load){w.state.put("hash",h);w.state.unlock(uid,9);w.state.put("last:"+uid,9);}
    ck(w.state.get("hash",0)==h&&w.state.last(uid)==9&&w.state.unlocked(uid)==516,"persisted state");
    fetch(l,w.node(-1)); if(!load)codecAudit(l,w.node(-1));
    for(int id=-1;id<=9;id++){
        var p=w.node(id);
        System.out.println("C9 NODE "+id+" "+p+" "+l.getBlockState(p)+" "+l.getBiome(p).unwrapKey().orElseThrow().identifier());
        ck(l.getBlockState(p).is(C9.HEART)&&l.getBlockState(p.east(3)).is(C9.APERTURE),"node "+id);
        ck(C9Travel.landing(w,l,id)!=null,"landing "+id);
        if(id<0)continue;
        ck(l.getBiome(p).unwrapKey().orElseThrow().identifier().toString().equals(w.layout.layer(id).rule().biomeSet()),"biome "+id);
        var seal=p.offset(-8,-192,0);
        ck(l.getBlockState(seal).is(C9.SEAL)&&l.getBlockState(seal).getPistonPushReaction()==PushReaction.IMMOVEABLE,"seal "+id);
        var plate=p.offset(32,-192,0);
        l.getChunk(plate.getX()>>4,plate.getZ()>>4);
        ck(l.getBlockState(plate).is(C9.SEAL)&&!l.destroyBlock(plate,true),"physical realm floor "+id);
        ck(l.getBlockState(plate.below()).isAir(),"seal must be one sparse layer "+id);
        var east=net.minecraft.core.Direction.EAST;
        ck(!net.minecraft.world.level.block.piston.PistonBaseBlock.isPushable(l.getBlockState(seal),l,seal,east,true,east),"piston "+id);
        ck(!l.destroyBlock(seal,true)&&!l.setBlock(seal,Blocks.WATER.defaultBlockState(),3),"mining/water "+id);
        ck(!CelestialSeal.allowed(w.layout,id,p.getY()+192)&&!CelestialSeal.allowed(w.layout,id,p.getY()-193),"flight "+id);
        ck(!l.setBlock(p.offset(5,191,4),Blocks.STONE.defaultBlockState(),3),"boundary "+id);
    }
    var p=w.node(2).offset(-8,-192,0);
    if(!load)l.explode(null,p.getX()+.5,p.getY()+.5,p.getZ()+.5,4,Level.ExplosionInteraction.TNT);
    ck(l.getBlockState(p).is(C9.SEAL),"TNT");
    fetch(l,w.node(2).east(48));
    for(int id=0;id<=9;id++)shrineRoute(l,w.node(id),id);
    System.out.println("C9 PATH PASS all 10 Heart to Sigil corridors, dry clearance and walkable steps");
    for(int tier=1;tier<9;tier++)for(int y=w.floor(tier)+192;y<w.floor(tier+1)-192;y++){
        ck(l.getBlockState(new BlockPos(w.tree.x()+48,y,w.tree.z())).isAir(),"nonempty gap "+y);
        ck(!l.getBlockState(new BlockPos(w.tree.x()-8,y,w.tree.z())).isAir(),"duct gap "+y);
    }
    System.out.println("C9 PASS 9216 air and duct pairs, physical floor all 10 realms, piston, mining, water, TNT");
    int r=(int)TreeScale.radius(2304,0);
    fetch(l,w.node(1).east(r-2));ck(l.getBlockState(w.node(1).offset(r-2,768,0)).is(C9.BARK)||l.getBlockState(w.node(1).offset(r-2,768,0)).is(C9.SAPWOOD),"bark");
    fetch(l,w.node(1).east(TreeScale.COURT));
    for(int id:new int[]{1,5,6}){
        var site=C9Terrain.arena(w,id);
        ck(site.generated(l)&&site.equals(OlympianMiniBossSites.at(l,site.spawn())),"court "+id);
    }
    concurrent(l,w);
    int realm=2,arm=2,rSite=C9BranchDistricts.siteRadius(realm,0);
    double aSite=arm*Math.TAU/C9BranchDistricts.arms(realm)+TreeScale.bend(realm,rSite);
    int sx=C9BranchDistricts.siteX(realm,arm,0),sz=C9BranchDistricts.siteZ(realm,arm,0);
    var vault=w.node(realm).offset(sx+(int)Math.round(-Math.sin(aSite)*14),C9BranchDistricts.sectionY(realm,rSite)+5,sz+(int)Math.round(Math.cos(aSite)*14));
    fetch(l,vault); if(!load)codecAudit(l,vault);
    ck(l.getBlockState(vault).is(C9.VAULT),"root vault generated");
    var road=w.node(realm).offset(sx,C9BranchDistricts.roadY(realm,rSite),sz);
    ck(l.getBlockState(road).isSolidRender()&&l.getBlockState(road.above()).isAir(),"walkable branch deck");
    System.out.println("C9 BRANCH DISTRICT PASS actual root vault and road "+vault);
    var actor=player(l,w.node(realm),3);
    try{
        w.state.unlock(actor.getUUID(),realm);w.state.put("last:"+actor.getUUID(),realm);
        actor.snapTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(vault.east(1)));
        String claim=C9Vaults.key(actor.getUUID(),vault);
        if(!load){
            C9Vaults.interact(actor,vault);
            var trial=C9Vaults.fights.values().stream().filter(t->t.owner().equals(actor.getUUID())).findFirst().orElseThrow();
            ck(trial.guardian().isAlive()&&trial.guardian().getMaxHealth()>=40,"guardian spawn");
            C9Vaults.interact(actor,vault);ck(C9Vaults.fights.size()==1,"duplicate guardian");
            trial.guardian().hurtServer(l,l.damageSources().playerAttack(actor),trial.guardian().getMaxHealth()+80);
            ck(w.state.get(claim,0)==1,"real guardian defeat");
            int before=w.state.fragments(actor.getUUID());
            C9Vaults.interact(actor,vault);ck(w.state.get(claim,0)==2&&w.state.fragments(actor.getUUID())==before+1,"claim");
            ck(actor.getInventory().countItem(C9Progression.vaultReward(realm).getItem())>=C9Progression.vaultReward(realm).getCount(),"realm material reward");
            C9Vaults.interact(actor,vault);ck(w.state.fragments(actor.getUUID())==before+1,"no duplicate reward");
        }else ck(w.state.get(claim,0)==2,"vault claim persists across restart");
        System.out.println("C9 VAULT PASS actual mob, unique reward and restart "+load);
    }finally{C9Vaults.cancel(actor.getUUID()); l.removePlayerImmediately(actor,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);}
    branch(l,w,0,1024);branch(l,w,4,611);branch(l,w,9,2048); if(!load)codecAudit(l,w.node(9).east(2045));
      checkSites(l,w,load);
      OutpostAudit.run(l,w,load);
      OutpostAudit.fields(l,w,load);
    System.out.println("C9 AUDIT PASS "+(load?"reload":"create"));
  }
  public void onInitializeServer(){ServerLifecycleEvents.SERVER_STARTED.register(s->{try{guard(s);boolean load=Boolean.getBoolean("c9.reload");if(Boolean.parseBoolean(System.getenv("C9_OLD_P23"))){C9OldP23Audit.run(s.overworld(),C9World.of(s.overworld()));System.out.println("C9 AUDIT PASS "+(load?"reload":"create"));}else if(Boolean.getBoolean("c9.nativeEcoOnly")){C9NativeEcosystemAudit.run(s.overworld(),C9World.of(s.overworld()),load);System.out.println("C9 AUDIT PASS "+(load?"reload":"create"));}else if(Boolean.getBoolean("c9.expeditionOnly")){C9ExpeditionAudit.run(s.overworld(),C9World.of(s.overworld()),load);System.out.println("C9 AUDIT PASS "+(load?"reload":"create"));}else if(Boolean.getBoolean("c9.safetyOnly")){travelSafety(s.overworld(),C9World.of(s.overworld()),load);System.out.println("C9 AUDIT PASS "+(load?"reload":"create"));}else if(Boolean.getBoolean("c9.ecoOnly")){ecoAudit(s.overworld(),C9World.of(s.overworld()),load);System.out.println("C9 AUDIT PASS "+(load?"reload":"create"));}else if(Boolean.getBoolean("c9.progressOnly")){progression(s.overworld(),C9World.of(s.overworld()),load);System.out.println("C9 AUDIT PASS "+(load?"reload":"create"));}else if(Boolean.getBoolean("c9.echoOnly")){echoAudit(s.overworld(),C9World.of(s.overworld()),load);System.out.println("C9 AUDIT PASS "+(load?"reload":"create"));}else test(s.overworld(),load);}catch(Throwable e){System.err.println("C9 FAIL "+e);e.printStackTrace();}finally{s.halt(false);}});}
}
