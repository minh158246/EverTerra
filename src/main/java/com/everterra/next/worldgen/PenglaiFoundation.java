package com.everterra.next.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Shape the hillside only around supported building columns, blending outward
 * into the original surface. Never create a masonry retaining box. */
final class PenglaiFoundation {
    private PenglaiFoundation(){}
    static boolean blend(WorldGenRegion world,int x,int z,int floor,int distance,int apron,boolean wet){
        if(distance>apron)return false;
        int ground=world.getHeight(wet?Heightmap.Types.OCEAN_FLOOR:Heightmap.Types.WORLD_SURFACE,x,z)-1;
        double edgeJitter=.32*Math.sin(x*.37+z*.23)+.24*Math.cos(z*.43-x*.19);
        double t=1-Math.min(1,Math.max(0,distance+edgeJitter)/(double)(apron+1));
        t=t*t*(3-2*t);
        int target=distance==0?floor:(int)Math.round(ground+(floor-ground)*t);
        if(distance>0&&target==ground)return false;
        BlockState original=world.getBlockState(new BlockPos(x,ground,z));
        var surface=original;
        boolean soil=!wet&&(original.is(Blocks.GRASS_BLOCK)||original.is(Blocks.DIRT)||original.is(Blocks.COARSE_DIRT)||original.is(Blocks.PODZOL)||original.is(Blocks.MOSS_BLOCK));
        if(soil)surface=Blocks.GRASS_BLOCK.defaultBlockState();
        else if(original.isAir()||!original.getFluidState().isEmpty()||!original.isSolidRender())surface=Blocks.ANDESITE.defaultBlockState();
        long mixed=31L*x+71L*z+((long)x*z);
        if(!soil&&original.is(Blocks.CALCITE)&&Math.floorMod(mixed,7)<5)surface=Blocks.ANDESITE.defaultBlockState();
        var rock=(Math.floorMod(mixed,7)==0?Blocks.TUFF:Math.floorMod(mixed,5)==0?Blocks.ANDESITE:Blocks.STONE).defaultBlockState();
        boolean changed=false;
        for(int y=Math.max(ground+1,target-24);y<target;y++){
            var p=new BlockPos(x,y,z);
            if(world.getBlockState(p).isAir()||!world.getFluidState(p).isEmpty())
                changed|=world.setBlock(p,soil&&y>=target-3?Blocks.DIRT.defaultBlockState():rock,2,0);
        }
        for(int y=target+1;y<=Math.min(ground,target+24);y++)
            changed|=world.setBlock(new BlockPos(x,y,z),(wet?Blocks.WATER:Blocks.AIR).defaultBlockState(),2,0);
        if(target!=ground)changed|=world.setBlock(new BlockPos(x,target,z),surface,2,0);
        return changed;
    }
}
