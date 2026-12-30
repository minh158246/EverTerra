package com.everterra.next.c9;

import com.everterra.next.mining.PenglaiRelicsWorld;
import com.everterra.next.mining.StormveinWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static net.minecraft.world.level.block.Blocks.*;

/** Tier-specific renewable mining sources and finite, seeded landmark treasure.
 * No changes to boss entities, combat, portal, weapon code or the heights. */
public final class C9Progression {
    record Ore(String id,int per100,int radius,int minDepth,int maxDepth){}
    record Vein(String id,int x,int z,int radius,int depth){}
    // One probabilistic anchor per rule and chunk. Depth is relative to the
    // local island surface, never absolute Overworld Y. Rare late ores are
    // deliberately small; no Nether Star, boss trophy or direct mythic relic.
    static final Ore[][] ORES={
        {o("nether_quartz_ore",85,2,5,19),o("nether_gold_ore",55,1,8,23)},
        {o("gold_ore",40,1,7,18),o("redstone_ore",45,1,8,22)},
        {o("coal_ore",90,2,4,13),o("copper_ore",75,2,6,18),o("iron_ore",55,1,7,20)},
        {o("lapis_ore",48,1,5,15),o("gold_ore",28,1,8,20)},
        {o("et:nephrite_ore",42,2,5,19),o("et:stormvein_ore",24,1,7,24),o("iron_ore",40,1,6,15)},
        {o("et:cloudjade_ore",42,2,5,22),o("copper_ore",36,1,7,20)},
        {o("et:aether_crystal_ore",20,2,7,24),o("gold_ore",36,1,6,20),o("diamond_ore",9,1,10,24)},
        {o("iron_ore",45,1,6,18),o("diamond_ore",14,1,10,24)},
        {o("emerald_ore",26,1,7,20),o("lapis_ore",50,1,5,18)},
        {o("et:aether_crystal_ore",25,1,7,19),o("diamond_ore",14,1,12,25),o("emerald_ore",18,1,8,22)}
    };
    private static Ore o(String id,int chance,int r,int min,int max){return new Ore(id,chance,r,min,max);}
    static List<Vein> plan(long seed,int id,int x0,int z0){
        var r=new SplittableRandom(C9Land.hash(seed^0x41c9ad75L^(id*7817L),x0>>4,z0>>4));
        var found=new ArrayList<Vein>(3);
        for(Ore q:ORES[id])if(r.nextInt(100)<q.per100()){
            int x=x0+r.nextInt(3,13),z=z0+r.nextInt(3,13),d=r.nextInt(q.minDepth(),q.maxDepth()+1);
            found.add(new Vein(q.id(),x,z,q.radius(),d));
        }
        return found;
    }
    static Block block(String n){return BuiltInRegistries.BLOCK.getValue(Identifier.parse(n.startsWith("et:")?"everterra_next:"+n.substring(3):"minecraft:"+n));}
    static void minerals(C9Terrain.Writer out,List<Vein> veins,int x,int z,int base,int top,Block host){
        for(Vein q:veins){
            int dx=x-q.x(),dz=z-q.z(),r=q.radius();
            if(dx*dx+dz*dz>r*r)continue;
            // Small deterministic irregular vein. At least 4 blocks of cover, never puncture island underside.
            int at=top-q.depth()+(Math.abs(dx)+Math.abs(dz)==0?0:(dx+dz>0?1:-1));
            if(at<base+2||at>top-4)continue;
            Block b=block(q.id());if(b==null||b==AIR)continue;
            BlockState s=b.defaultBlockState();
            if(b==StormveinWorld.ORE)s=s.setValue(StormveinWorld.NATURAL,true);
            if(out.get(x,at,z).is(host))out.set(x,at,z,s);
            if(r>=2&&dx*dx+dz*dz<=1&&at-1>=base+2&&out.get(x,at-1,z).is(host))out.set(x,at-1,z,s);
        }
    }
    static boolean hasCache(long seed,C9Sites.Site s){
        return s.id()==5||s.scale()!=C9Sites.Scale.SMALL||(C9Land.hash(seed^s.id(),s.x(),s.z())&3)==0;
    }
    static boolean pad(long seed,C9Sites.Site s,int x,int z){
        if(s==null||!hasCache(seed,s))return false;
        int u=s.u(x-s.x(),z-s.z()),v=s.v(x-s.x(),z-s.z());
        return Math.abs(u)<=2&&v>s.radius()&&v<=s.radius()+4;
    }
    static BlockPos toWorld(C9World w,C9Sites.Site s,int u,int v,int h){
        int dx=switch(s.turn()){case 0->u;case 1->-v;case 2->-u;default->v;};
        int dz=switch(s.turn()){case 0->v;case 1->u;case 2->-v;default->-u;};
        return w.node(s.id()).offset(s.x()+dx,s.y()+h,s.z()+dz);
    }
    static final int[] AFFINITY_COUNTS={1,1,2,1,1,3,6,1,2,1};
    static int[] gift(C9World w,C9Sites.Site s){
        if(s.scale()==C9Sites.Scale.SMALL)return null;
        int rank=0,count=0;boolean found=false;
        for(var q:w.sites.all())if(q.id()==s.id()&&q.scale()!=C9Sites.Scale.SMALL){
            if(q.equals(s))found=true;
            if(!found)rank++;
            count++;
        }
        int limit=AFFINITY_COUNTS[s.id()];
        return !found||rank>=limit?null:new int[]{rank,rank==count-1?limit:rank+1};
    }
    static ResourceKey<net.minecraft.world.level.storage.loot.LootTable> table(C9World w,C9Sites.Site s){
        String name="chests/c9/realm_"+s.id()+"_"+s.scale().name().toLowerCase(java.util.Locale.ROOT);
        int[] g=gift(w,s);
        if(g!=null)name+="_gift_"+g[0]+"_"+g[1];
        return ResourceKey.create(Registries.LOOT_TABLE,C9.id(name));
    }
    // The first three Penglai sites (largest first) are guaranteed natural altars of
    // distinct islands. Other caches are ordinary loot, no repeatable seals.
    static int altarIndex(C9World w,C9Sites.Site s){
        if(s.id()!=5)return -1;
        int i=0;
        for(var q:w.sites.all())if(q.id()==5){
            if(q.equals(s))return i<3?i:-1;
            if(++i>=3)break;
        }
        return -1;
    }
    static void drawPad(C9World w,C9Terrain.Writer out,C9Sites.Site s,int x,int z){
        int id=s.id(),u=s.u(x-s.x(),z-s.z()),v=s.v(x-s.x(),z-s.z())-s.radius(),y=w.floor(id)+s.y();
        Block floor=C9BranchDistricts.floor(id);
        // A supported, compact side cache off the open central entrance.
        out.span(x,y-3,y-1,z,C9BranchDistricts.beam(id));
        out.set(x,y,z,Math.abs(u)==2?CHISELED_TUFF:floor);
        out.span(x,y+1,y+3,z,AIR);
        if(u==-2&&v==2){out.set(x,y+1,z,C9BranchDistricts.beam(id));out.set(x,y+2,z,LANTERN);}
        if(u==2&&v==2){out.set(x,y+1,z,C9BranchDistricts.beam(id));out.set(x,y+2,z,LANTERN);}
        if(u==1&&v==3){
            var face=switch(s.turn()){case 0->Direction.SOUTH;case 1->Direction.WEST;case 2->Direction.NORTH;default->Direction.EAST;};
            out.set(x,y+1,z,CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,face));
            var at=toWorld(w,s,u,s.radius()+v,1);
            if(out.c.getBlockEntity(at) instanceof RandomizableContainerBlockEntity chest){
                chest.setLootTable(table(w,s));
                chest.setLootTableSeed(C9Land.hash(w.seed^id,at.getX(),at.getZ()));
                chest.setChanged();
            }
        }
        if(u==-1&&v==3&&PenglaiRelicsWorld.ALTAR!=null){
            int n=altarIndex(w,s);
            if(n>=0)out.set(x,y+1,z,PenglaiRelicsWorld.ALTAR.defaultBlockState().setValue(PenglaiRelicsWorld.NATURAL,true).setValue(PenglaiRelicsWorld.ISLAND,n));
        }
    }
    static final String[] GUIDE={
        "Nether Root: buried quartz and Nether gold; blaze powder, Hephaestus Emblem in major caches.",
        "Root Underworld: buried gold and redstone; Stygian Seal, rare Divine Ichor. Soul remains a boss trophy.",
        "Mortal Midgard: coal, copper and iron beneath the island; food, Demeter and Hestia Emblems.",
        "End Taixu: lapis and gold beneath the islands; echo shards, chorus, Pandora Emblem.",
        "Kunlun Jotun: Nephrite and Stormvein at 5-24 blocks below local terrain, exposed Stormvein high on peaks; Hermes Emblem.",
        "Penglai Alfheim: Cloudjade beneath islands/seabed; three natural sanctuary altars exchange 3 shards per island seal; Poseidon, Tide and Aphrodite relics.",
        "Olympus Court: Aether Crystal 7-24 blocks below ground; gold, rare diamond; Zeus/Oath/Dawn seals, Athena/Hera/Apollo Emblems, Ichor.",
        "Shanhai: buried iron and rare diamond, leather and Ares Emblem; tougher guardians.",
        "Immortal Spirit Forest: emerald and lapis, rare Aether; Artemis and Dionysus Emblems.",
        "Yggdrasil Crown: Aether, rare diamond/emerald, Adamant and Ananke Emblem. Chronos/Chaos materials require victories, never a chest."
    };
    private static final String[] VAULT_MATERIAL={"minecraft:blaze_powder","everterra_next:divine_ichor","minecraft:iron_ingot","minecraft:echo_shard","everterra_next:stormshard","everterra_next:cloudjade_shard","everterra_next:aether_crystal","minecraft:diamond","minecraft:emerald","everterra_next:adamant_ingot"};
    // Root Vault is an optional extra path, one reward per player/vault and
    // persisted by the existing victory ledger. Do not mint boss-only items.
    static ItemStack vaultReward(int id){
        var it=BuiltInRegistries.ITEM.getValue(Identifier.parse(VAULT_MATERIAL[id]));
        return new ItemStack(it,id<=5?2:1);
    }
    static void reward(ServerPlayer p,int id){
        ItemStack r=vaultReward(id);if(r.isEmpty())return;
        p.getInventory().add(r);
        if(!r.isEmpty())p.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(p.level(),p.getX(),p.getY()+0.25,p.getZ(),r));
    }
}
