package com.everterra.next.c9;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A column-local sink allows native structures to be staged before live placement. */
interface C9ColumnSink {
    void set(int x,int y,int z,BlockState s);
    default void set(int x,int y,int z,Block b){set(x,y,z,b.defaultBlockState());}
    default void span(int x,int y1,int y2,int z,Block b){
        var s=b.defaultBlockState();
        for(int y=y1;y<=y2;y++)set(x,y,z,s);
    }
}
