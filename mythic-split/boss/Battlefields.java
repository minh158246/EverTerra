package com.everterra.next.worldgen;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import myth.travel.Passage;
import com.everterra.next.c9.NiflheimChamber;

/** World-local lookup for the original ritual checks. Never accepts an altar in another dimension. */
public final class Battlefields {
    public record Site(int kind,int x,int y,int z,int rx,int rz,int facing){}
    // Keep full temples only where the temple IS the arena. The two detached courts use C9's offsets.
    public static final List<Site> TEMPLES=List.of(new Site(6,8,64,520,65,42,0),new Site(5,520,64,520,75,50,0));
    public static final List<OlympianMiniBossSites.Site> COURTS=List.of(
        new OlympianMiniBossSites.Site("zeus",new BlockPos(8,64,8),43,34),
        new OlympianMiniBossSites.Site("poseidon",new BlockPos(520,64,8),47,35),
        new OlympianMiniBossSites.Site("hades",new BlockPos(1032,64,8),47,41));
    public static boolean here(ServerLevel level){return level.dimension()==Passage.LAND;}
    public static void register(){
        var points=new LinkedHashMap<String,BlockPos>();
        for(var court:COURTS)points.put(court.kind(),court.floor().offset(0,1,16));
        for(var temple:TEMPLES)points.put(temple.kind()==5?"chaos":"chronos",new BlockPos(temple.x(),65,temple.z()+8));
        points.put("nidhogg",NiflheimChamber.ORIGIN.offset(0,1,22));
        Passage.register("bosses",points);
    }
    public static void place(WorldGenRegion world){
        if(!here(world.getLevel()))return;
        var chunk=world.getCenter();int mx=chunk.getMiddleBlockX(),mz=chunk.getMiddleBlockZ();
        for(var s:COURTS){
            var center=s.floor();
            if(Math.abs(mx-center.getX())>65||Math.abs(mz-center.getZ())>66)continue;
            if(s.kind().equals("hades")){OlympianMiniBossSites.placeHades(world);continue;}
            boolean storm=s.kind().equals("zeus");
            for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++)
                for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++){
                    int dx=x-center.getX(),dz=z-center.getZ()+(storm?72:65);
                    if(!OlympianMiniBossSites.courtFootprint(storm?0:2,dx,dz))continue;
                    for(int y=0;y<=32;y++){
                        var state=OlympianMiniBossSites.courtBlock(storm?0:2,dx,y,dz);
                        if(state!=null)world.setBlock(new BlockPos(x,center.getY()+y,z),state,2,0);
                    }
                }
        }
        OlympusTemples.place(world);
        NiflheimChamber.generate(world);
        supply(world);
    }
    /** Original gear/temple loot remains obtainable without the exploration add-on.
     * The one-time caches and natural sanctuary altars are outside the combat footprints. */
    private static void supply(WorldGenRegion world){
        var c=world.getCenter();
        int[] xs={-4,0,4,-2,2,520-4,520,520+4,520+8};
        int[] zs={88,88,88,92,92,88,88,88,88};
        String[] tables={"olympus_pantheon","olympus_athena","olympus_apollo","olympus_hera","olympus_materials",
            "olympus_poseidon","penglai_palace","fangzhang_skywatch","yingzhou_moon_pavilion"};
        for(int i=0;i<xs.length;i++){
            int x=xs[i]+8,z=zs[i]+8;
            if(x<c.getMinBlockX()||x>c.getMaxBlockX()||z<c.getMinBlockZ()||z>c.getMaxBlockZ())continue;
            var pos=new BlockPos(x,64,z);
            world.setBlock(pos.below(),Blocks.SMOOTH_QUARTZ.defaultBlockState(),2,0);
            world.setBlock(pos,Blocks.CHEST.defaultBlockState(),2,0);
            PenglaiLoot.assign(world,pos,tables[i]);
        }
        for(int i=0;i<3;i++){
            int x=516+i*4,z=102;
            if(x<c.getMinBlockX()||x>c.getMaxBlockX()||z<c.getMinBlockZ()||z>c.getMaxBlockZ())continue;
            var pos=new BlockPos(x,64,z);
            world.setBlock(pos.below(),Blocks.PRISMARINE.defaultBlockState(),2,0);
            var altar=com.everterra.next.mining.PenglaiRelicsWorld.ALTAR.defaultBlockState()
                .setValue(com.everterra.next.mining.PenglaiRelicsWorld.ISLAND,i)
                .setValue(com.everterra.next.mining.PenglaiRelicsWorld.NATURAL,true);
            world.setBlock(pos,altar,2,0);
        }

    }
}
