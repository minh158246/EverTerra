package com.everterra.next.worldgen;
import java.util.*;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

public final class HeightLabServerAudit implements DedicatedServerModInitializer {
    static void check(boolean ok,String detail){if(!ok)throw new AssertionError(detail);}
    static final int X=128,Z=128;
    static final int[] Y={-2032,-1600,-512,-65,320,512,1024,1536,2000,2031};
    static final Block[] BLOCKS={Blocks.DIAMOND_BLOCK,Blocks.GOLD_BLOCK,Blocks.REDSTONE_BLOCK,Blocks.LAPIS_BLOCK,Blocks.IRON_BLOCK,Blocks.QUARTZ_BLOCK,Blocks.EMERALD_BLOCK,Blocks.AMETHYST_BLOCK,Blocks.OBSIDIAN,Blocks.SEA_LANTERN};
    static void inspect(ServerLevel l,boolean reload){
        System.out.printf("HEIGHT LAB engine bounds %d..%d size=%d actual=%d..%d sections=%d%n",DimensionType.MIN_Y,DimensionType.MAX_Y,DimensionType.Y_SIZE,l.getMinY(),l.getMaxY(),l.getSectionsCount());
        check(l.getMinY()==-2032 && l.getMaxY()==2031 && l.getHeight()==4064,"actual dimension height");
        check(l.dimensionType().logicalHeight()==4064,"logical height");
        check(l.getSeaLevel()==63,"sea level preserved");
        check(PlanetTerrainDensity.usesOlympus(l.getChunkSource().getGenerator()),"existing Olympus generator preserved");
        long start=System.nanoTime();
        var chunk=l.getChunk(X>>4,Z>>4);
        check(chunk.getSections().length==254,"chunk section count");
        System.out.printf("HEIGHT LAB actual cold chunk %.1f ms, heap %.1f MiB%n",(System.nanoTime()-start)/1e6,(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1048576.0);
        int surface=l.getHeight(Heightmap.Types.WORLD_SURFACE,X+7,Z+7);
        check(surface>-64 && surface<=320,"original terrain at ordinary height: "+surface);
        System.out.println("HEIGHT LAB existing terrain sample="+surface+" block="+l.getBlockState(new BlockPos(X+7,surface-1,Z+7)));
        for(int i=0;i<Y.length;i++){
            var p=new BlockPos(X,Y[i],Z);
            check(l.isInsideBuildHeight(p),"in bounds "+p);
            check(p.equals(BlockPos.of(p.asLong())),"coordinate packing "+p);
            if(!reload){check(l.getBlockState(p).isAir(),"reserved vertical space should be empty "+p);check(l.setBlock(p,BLOCKS[i].defaultBlockState(),3),"place "+p);}
            check(l.getBlockState(p).is(BLOCKS[i]),"block readback "+p);
            check(!l.noCollision(null,new AABB(X+.1,Y[i]+.1,Z+.1,X+.9,Y[i]+.9,Z+.9)),"collision "+p);
        }
        var bottom=new BlockPos(X,-2033,Z);var top=new BlockPos(X,2032,Z);
        check(!l.isInsideBuildHeight(bottom)&&!l.isInsideBuildHeight(top),"true boundary");
        check(!l.setBlock(bottom,Blocks.STONE.defaultBlockState(),3)&&!l.setBlock(top,Blocks.STONE.defaultBlockState(),3),"reject out of bounds");
        var chest=new BlockPos(X+1,1800,Z);
        if(!reload)check(l.setBlock(chest,Blocks.CHEST.defaultBlockState(),3),"place high chest");
        check(l.getBlockEntity(chest) instanceof ChestBlockEntity,"high block entity");
        check(l.getHeight(Heightmap.Types.WORLD_SURFACE,X,Z)==2032,"heightmap can represent top");
        check(l.getBlockState(new BlockPos(X,2030,Z)).isAir(),"no position alias");
        System.out.println("HEIGHT LAB PASS "+(reload?"saved restart blocks/heightmap/collision/chest":"new world blocks/heightmap/collision/chest")+" endpoints, intermediate Y, original terrain, true bounds");
    }
    @Override public void onInitializeServer(){
        ServerLifecycleEvents.SERVER_STARTED.register(s->{
           try{inspect(s.overworld(),Boolean.getBoolean("everterra.height.audit.reload"));}
           catch(Throwable t){System.err.println("HEIGHT LAB FAIL "+t);t.printStackTrace();}
           finally{s.halt(false);}
        });
    }
}

