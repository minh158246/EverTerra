package com.everterra.next.c9;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.Blocks.*;

/** Seed-local small habitat clusters: native plants, not client-only particles.
 * No chunk access, no cross-column writes, no extra block registration. */
final class C9GroundCover {
    static int patchDensity(long seed,int x,int z){
        long p=C9Land.hash(seed^0x71A6L,Math.floorDiv(x,24),Math.floorDiv(z,24));
        return switch((int)(p&7)){case 0,1->18;case 2,3,4->9;default->4;};
    }
    static boolean selected(C9World w,int id,int x,int z,boolean water){
        long seed=w.seed+id*(water?51383L:77311L);
        return (C9Land.hash(seed,x,z)&63)<patchDensity(seed,x,z);
    }
    static void dry(C9ColumnSink out,C9World w,int id,int x,int y,int z,Block floor){
        long seed=w.seed+id*77311L,key=C9Land.hash(seed,x,z);
        if(floor==C9.BARK||floor==C9.CROWN_BARK||floor==C9.ROOT_BARK||floor==C9.SAPWOOD||floor==com.everterra.next.mining.StormveinWorld.ORE||(key&63)>=patchDensity(seed,x,z))return;
        int h=y-w.floor(id),variant=(int)((key>>>8)&7);
        Block base=null,plant=null;
        switch(id){
            case 0 -> {
                if(h<2)return;
                if(variant==0){base=MAGMA_BLOCK;}
                else if(variant<=4){base=CRIMSON_NYLIUM;plant=variant==4?CRIMSON_FUNGUS:CRIMSON_ROOTS;}
                else{base=WARPED_NYLIUM;plant=variant==7?WARPED_FUNGUS:WARPED_ROOTS;}
            }
            case 1 -> {
                if(variant==0&&(key&256)==0){base=SOUL_SOIL;plant=SOUL_FIRE;}
                else if(variant<=3){base=SOUL_SAND;plant=NETHER_WART;}
                else if(variant==5){plant=BONE_BLOCK;}
                else{base=SOUL_SOIL;plant=CRIMSON_ROOTS;}
            }
            case 2 -> {
                base=GRASS_BLOCK;plant=switch(variant){case 0->OXEYE_DAISY;case 1->CORNFLOWER;case 2->POPPY;case 3->ALLIUM;case 4->DANDELION;case 5->FERN;default->SHORT_GRASS;};
            }
            case 3 -> {
                if(variant<=2){base=END_STONE;plant=CHORUS_FLOWER;}
                else if(variant<=5){base=CALCITE;plant=SMALL_AMETHYST_BUD;}
                else{base=END_STONE_BRICKS;plant=PURPUR_SLAB;}
            }
            case 4 -> {
                if(h>38){base=SNOW_BLOCK;plant=SNOW;}
                else{base=PODZOL;plant=variant<=1?SWEET_BERRY_BUSH:variant<=4?FERN:SHORT_GRASS;}
            }
            case 5 -> {
                if(h<4)return;
                base=GRASS_BLOCK;plant=variant<=1?BLUE_ORCHID:variant<=4?FERN:SHORT_GRASS;
            }
            case 6 -> {
                base=GRASS_BLOCK;plant=switch(variant){case 0->LILY_OF_THE_VALLEY;case 1->AZURE_BLUET;case 2->OXEYE_DAISY;case 3->DANDELION;case 4->FERN;case 5->MOSS_CARPET;default->SHORT_GRASS;};
            }
            case 7 -> {
                if(variant==0){base=RED_SAND;plant=DEAD_BUSH;}
                else if(variant==1){base=ROOTED_DIRT;plant=BONE_BLOCK;}
                else{base=variant<=4?PODZOL:GRASS_BLOCK;plant=variant==6?MOSS_CARPET:FERN;}
            }
            case 8 -> {
                base=variant<=4?GRASS_BLOCK:MOSS_BLOCK;
                plant=switch(variant){case 0,1->PINK_PETALS;case 2->TORCHFLOWER;case 3->ALLIUM;case 4->AZURE_BLUET;case 5->FLOWERING_AZALEA;default->MOSS_CARPET;};
            }
            default -> {
                base=variant<=2?CALCITE:AMETHYST_BLOCK;
                plant=variant<=2?SMALL_AMETHYST_BUD:variant<=5?MEDIUM_AMETHYST_BUD:AMETHYST_CLUSTER;
            }
        }
        if(base!=null)out.set(x,y,z,base);
        if(plant!=null){
            BlockState state=plant.defaultBlockState();
            if(plant==SNOW)state=state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LAYERS,1+variant%3);
            if(plant==SMALL_AMETHYST_BUD||plant==MEDIUM_AMETHYST_BUD||plant==AMETHYST_CLUSTER)
                state=state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,net.minecraft.core.Direction.UP);
            out.set(x,y+1,z,state);
        }
    }
    static void water(C9ColumnSink out,C9World w,int id,int x,int top,int z){
        int depth=w.floor(id)-top;if(depth<2||depth>24)return;
        if(id==5&&Math.hypot(x+84,z-10)<42)return; // protect actual currents/whirlpool
        long seed=w.seed+id*51383L,key=C9Land.hash(seed,x,z);
        if((key&63)>=patchDensity(seed,x,z))return;
        if(id==0){if((key&256)==0)out.set(x,top,z,MAGMA_BLOCK);return;}
        if(id!=5)return;
        if(depth>=5&&(key&128)==0){
            int height=Math.min(depth-1,2+(int)((key>>>9)&3));
            for(int k=1;k<height;k++)out.set(x,top+k,z,KELP_PLANT);
            out.set(x,top+height,z,KELP);
        }else out.set(x,top+1,z,SEAGRASS);
    }
}
