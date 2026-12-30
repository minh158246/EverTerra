package com.everterra.next.c9;

import net.minecraft.world.level.block.Block;
import static net.minecraft.world.level.block.Blocks.*;
import static com.everterra.next.c9.C9FieldPolish.slab;
import com.everterra.next.c9.C9Shrines.Column;

/** Build the last four rows before each facade in local coordinates. Keep the sight line and aisle open. */
public final class C9Approach {
    public record Light(int u,int v,int height){}
    private static final Light[] LIGHTS={
        new Light(4,-6,2),new Light(3,-5,2),new Light(5,-6,2),new Light(3,-6,3),
        new Light(4,-5,3),new Light(5,-7,3),new Light(6,-6,3),new Light(3,-5,2),
        new Light(3,-6,2),new Light(5,-5,2)
    };
    public static Light light(int id){return LIGHTS[id];}
    static void draw(Column c,int id,int u,int v,int style){
        if(v< -7||v> -4||Math.abs(u)>7)return;
        int a=Math.abs(u);
        var lamp=C9Materials.LANTERN[id];var carved=C9Materials.FRIEZE[id];
        var bed=C9Materials.STRATA[id];
        switch(id){
            case 0 -> { // Open forge: coal bunker, iron flue, inset brazier and ash lip.
                if(u>=2&&u<=6&&v>=-6&&v<=-5){
                    c.at(1,v==-5?POLISHED_BLACKSTONE_BRICKS:u==4?MAGMA_BLOCK:bed);
                    if(v==-5){
                        if(u==2||u==6)c.fill(2,4,POLISHED_BASALT);
                        else c.fill(2,3,IRON_BARS);
                        c.at(4,POLISHED_BLACKSTONE_BRICKS);
                        slab(c,5,POLISHED_BLACKSTONE_SLAB,false);
                    }else if(u==3||u==5)slab(c,2,POLISHED_BLACKSTONE_SLAB,false);
                }
                if(u<=-3&&u>=-6&&v==-5){c.at(1,COAL_BLOCK);if(u==-5)c.at(2,COAL_BLOCK);}
                if(u==-3&&v==-6)c.at(1,ANVIL);
                if(u==4&&v==-7)slab(c,1,BLACKSTONE_SLAB,false);
            }
            case 1 -> { // A recessed funerary niche, broken headstones and a sunken stair.
                if(a>=2&&a<=4&&v==-5){
                    if(a!=3)c.fill(1,4,DEEPSLATE_BRICKS);
                    else {c.at(1,carved);c.at(4,DEEPSLATE_TILES);}
                    slab(c,5,DEEPSLATE_TILE_SLAB,false);
                }
                if(a>=2&&a<=4&&v==-4)c.fill(1,4,bed);
                if(u==-3&&v==-5)c.at(2,SKELETON_SKULL);
                if(a==6&&v==-6){c.at(1,STONE_BRICKS);if(u<0)c.at(2,CRACKED_STONE_BRICKS);}
                if(a<=1&&v==-6){c.at(-1,STONE_BRICKS);c.at(0,AIR);slab(c,0,STONE_BRICK_SLAB,false);}
            }
            case 3 -> { // Fractured geode fan. Crystals grow out of the outer ring.
                if(a>=2&&a<=6&&v>=-6&&a+v<=1){
                    int h=1+Math.floorMod(5*u+7*v+style,4);
                    if(u==3&&v==-6)h=2;
                    if(v==-6&&a>=5)h=1;
                    c.at(1,OBSIDIAN);
                    if(h>1)c.fill(2,h,bed);
                    if(h>=3)c.at(h+1,AMETHYST_BLOCK);
                    if(h==1&&v==-5)slab(c,2,PURPUR_SLAB,false);
                }
            }
            case 4 -> { // Snow-laden gate. The front canopy projects a block past the lintel.
                if(v==-5&&a<=5){
                    if(a==3){c.at(1,ANDESITE);c.fill(2,5,STRIPPED_DARK_OAK_LOG);}
                    if(a==4){c.at(1,STONE_BRICKS);c.at(2,carved);}
                    if(a<=4)c.at(5,DARK_OAK_PLANKS);
                    if(a==0)c.at(5,carved);
                }
                if(v>=-6&&a<=5){
                    int h=6+(a==5?1:0)+(v==-5?1:0);
                    if(a==5||v==-5)c.at(h-1,DARK_OAK_PLANKS);
                    c.at(h,DEEPSLATE_TILES);
                    if(a>=3||v==-5)slab(c,h+1,QUARTZ_SLAB,false);
                }
                if(v==-6&&a==3)c.at(1,STONE_BRICKS);
            }
            case 5 -> { // Tide-worn landing with a staggered mooring edge and cargo.
                if(a>=2&&v<=-5&&(v>-7||u>=3&&u<=6)){
                    c.at(0,(u+v)%3==0?SPRUCE_PLANKS:OAK_PLANKS);
                    if(v==-7&&(u==3||u==5)||a==7&&v==-5){
                        c.fill(0,u==5?2:1,STRIPPED_SPRUCE_LOG);
                    }else if(v==-6&&u>=5)c.at(1,u==7?SPRUCE_PLANKS:BARREL);
                    else if(v==-5&&u==6){c.at(1,BARREL);c.at(2,BARREL);}
                    else if(v==-6&&u< -2)slab(c,1,SPRUCE_SLAB,false);
                    if(v==-5&&u==-4)c.at(1,CRAFTING_TABLE);
                }
            }
            case 6 -> { // Split marble exedra, steps return into the column bases.
                if(v==-6&&a>=2&&a<=6){
                    if(a==6){c.at(1,SMOOTH_QUARTZ);c.at(2,carved);}
                    else slab(c,1,QUARTZ_SLAB,false);
                }
                if(v==-5&&a>=3&&a<=6){c.at(1,QUARTZ_BRICKS);slab(c,2,QUARTZ_SLAB,false);}
                if(v==-7&&a==6)slab(c,1,SMOOTH_QUARTZ_SLAB,false);
            }
            case 7 -> { // Weathered hide rack and the butcher's table.
                if(v==-5&&u>=2&&u<=5)c.at(1,u==5?SMOKER:STRIPPED_ACACIA_LOG);
                if(v==-6&&u<=-2&&u>=-6){
                    if(u==-2||u==-6)c.fill(1,4,JUNGLE_LOG);
                    else {c.at(4,ACACIA_PLANKS);c.at(3,LEATHER_RACK);if(u==-4)c.at(2,LEATHER_RACK);}
                }
                if(v==-6&&u==5)c.at(1,CAULDRON);
                if(v==-5&&u==4)c.at(2,BONE_BLOCK);
            }
            case 8 -> { // Asymmetric flowering bower and low stone seats.
                if(v==-6&&a==3)c.at(1,MOSSY_COBBLESTONE);
                if(a==4&&v==-5)c.fill(1,5,CHERRY_LOG);
                if(v==-5&&a<=5)c.at(5,CHERRY_PLANKS);
                if(a<=6&&v>=-6&&(v==-5||a>=2&&a<=5)){
                    c.leaf(6,CHERRY_LEAVES);
                    if((u+2*v)%3==0)c.leaf(7,CHERRY_LEAVES);
                    if(a>=3&&v==-6&&u%2==0)c.leaf(5,CHERRY_LEAVES);
                }
                if(a==5&&v==-6)c.at(1,FLOWERING_AZALEA);
                if(a==6&&v==-5)slab(c,1,MOSSY_STONE_BRICK_SLAB,false);
            }
            case 9 -> { // Crescent reading desk, glass sighting slit and brass lens.
                if(a>=3&&a<=6&&v==-6+(a-3)/2){
                    c.at(1,a==5?carved:POLISHED_BLACKSTONE);
                    if(a==3||a==6)slab(c,2,DARK_PRISMARINE_SLAB,false);
                }
                if(u==-5&&v==-5)c.at(2,LECTERN);
                if(u>=3&&u<=5&&v==-4){c.at(1,bed);c.at(2,TINTED_GLASS);}
            }
        }
        var light=light(id);
        if(u==light.u&&v==light.v)c.at(light.height,lamp);
    }
    private static Block named(String name){
        var b=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse("minecraft:"+name));
        if(b==null||b==AIR)throw new IllegalStateException(name);
        return b;
    }
    private static final Block LEATHER_RACK=named("brown_wool");
}
