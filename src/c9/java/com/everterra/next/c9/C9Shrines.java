package com.everterra.next.c9;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import static net.minecraft.world.level.block.Blocks.*;

/** The approach is always from the west. U runs across the path, V into the sanctuary. */
final class C9Shrines {
    static final class Column {
        final C9Terrain.Writer out;
        final int x,y,z;
        Column(C9Terrain.Writer out,int x,int y,int z){this.out=out;this.x=x;this.y=y;this.z=z;}
        void at(int h,Block b){out.set(x,y+h,z,b);}
        void fill(int lo,int hi,Block b){if(hi>=lo)out.span(x,y+lo,y+hi,z,b);}
        void leaf(int h,Block b){out.set(x,y+h,z,b.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true));}
        void pier(int height,Block b,Block cap,Block lamp){
            fill(1,height,b);at(1,cap);at(height,cap);at(height-1,lamp);
        }
    }
    static Block lamp(int id){return switch(id){
        case 0 -> SHROOMLIGHT; case 1,3,9 -> PEARLESCENT_FROGLIGHT;
        case 2,6 -> OCHRE_FROGLIGHT;case 4,5 -> SEA_LANTERN;
        default -> VERDANT_FROGLIGHT;
    };}
    static void draw(C9Terrain.Writer out,int id,int x,int y,int z){
        var c=new Column(out,x,y,z);
        C9Architecture.draw(c,id,z,x-48,9,1,id%3,4,true);
    }
}
