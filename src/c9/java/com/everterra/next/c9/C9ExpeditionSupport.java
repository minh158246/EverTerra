package com.everterra.next.c9;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;

/** Binds native branch expedition generation to the fresh-world C9 writer.
 * This hook never runs on pre-existing worlds without an explicit creation stamp. */
final class C9ExpeditionSupport {
    static final String FORMAT="expeditionBranchFormatV1";
    static C9BranchExpedition.Site[] build(C9World w){
        if(w.state.get(FORMAT,0)!=1)return new C9BranchExpedition.Site[0];
        var result=new C9BranchExpedition.Site[10];for(int id=0;id<10;id++)result[id]=C9BranchExpedition.plan(w.seed,id,w.floor(id));return result;
    }
    static int protectedTop(C9World w,int id,int x,int z){
        for(var s:w.expeditions)if(s.realm()==id&&(s.footprint(x,z)||s.bridge(x,z)))return s.top();
        return Integer.MIN_VALUE;
    }
    static boolean conflicts(C9World w,C9FrontierSites.Site site){
        if(site==null)return false;
        for(var s:w.expeditions)if(s.realm()==site.id()){
            int gap=site.radius()+6+C9BranchExpedition.R;
            if(Math.abs(site.x()-s.x())<=gap&&Math.abs(site.z()-s.z())<=gap)return true;
        }
        return false;
    }
    static void column(C9World w,C9Terrain.Writer writer,int x,int z){
        columnForRealm(w,writer,-1,x,z);
    }
    /** Central branch generator is the only caller; its initial chunk write includes all layers. */
    static void columnForRealm(C9World w,C9Terrain.Writer writer,int realm,int x,int z){
        for(var s:w.expeditions){
            if(realm>=0&&s.realm()!=realm)continue;
            boolean footprint=s.footprint(x,z),bridge=s.bridge(x,z);
            double edge=Math.hypot(s.u(x),s.v(z));
            if(footprint||edge<C9BranchExpedition.R+10){
                int clearance=footprint?24:(int)Math.max(4,24-2.0*(edge-C9BranchExpedition.R));
                for(int y=s.top()+1;y<=s.top()+clearance;y++){
                    var old=writer.get(x,y,z);
                    if(old.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock
                        ||old.is(net.minecraft.world.level.block.Blocks.HANGING_ROOTS)
                        ||old.is(net.minecraft.world.level.block.Blocks.SHROOMLIGHT))
                        writer.set(x,y,z,net.minecraft.world.level.block.Blocks.AIR);
                }
            }
            if(!footprint&&!bridge)continue;
            // Optional unique expedition task, not another fragment-paying guardian.
            if(footprint)for(int y=s.top()+1;y<=s.top()+24;y++){
                var old=writer.get(x,y,z);
                if(old.is(C9.BARK)||old.is(C9.ROOT_BARK)||old.is(C9.CROWN_BARK)||old.is(C9.SAPWOOD)
                    ||old.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock
                    ||old.is(net.minecraft.world.level.block.Blocks.HANGING_ROOTS))
                    writer.set(x,y,z,net.minecraft.world.level.block.Blocks.AIR);
            }
            C9BranchExpedition.draw(writer::set,s,x,z,false);
            int u=s.u(x),v=s.v(z);var role=s.plan().role(u,C9DungeonPlan.FLOOR+2,v);
            if(role==C9DungeonPlan.Role.STATION_SIGN||role==C9DungeonPlan.Role.ALTAR_SIGN){
                var label=new BlockPos(w.tree.x()+x,s.top()+C9DungeonPlan.FLOOR+2,w.tree.z()+z);
                if(writer.c.getBlockEntity(label) instanceof SignBlockEntity sign)
                    C9ExpeditionInteraction.label(sign,C9ExpeditionChallenge.task(s.realm(),s.seed()),s.plan().stationAt(u,v));
            }
            if(s.plan().role(u,C9DungeonPlan.FLOOR+1,v)!=C9DungeonPlan.Role.CACHE)continue;
            var pos=new BlockPos(w.tree.x()+x,s.top()+C9DungeonPlan.FLOOR+1,w.tree.z()+z);
            if(writer.c.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest){
                chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE,C9.id("chests/c9/expedition/realm_"+s.realm())));
                chest.setLootTableSeed(C9Land.hash(s.seed(),pos.getX(),pos.getZ()));chest.setChanged();
            }
        }
    }
}
