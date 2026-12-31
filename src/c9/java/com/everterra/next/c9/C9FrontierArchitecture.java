package com.everterra.next.c9;

import net.minecraft.world.level.block.Block;
import static net.minecraft.world.level.block.Blocks.*;
import com.everterra.next.c9.C9Shrines.Column;

/** Original realm-specific precincts around proven medium/large native structures.
 * Ground-supported details, open axes, and regional purposes, not a recolored platform. */
final class C9FrontierArchitecture {
    static void draw(C9ColumnSink out,C9FrontierSites.Site site,int x,int y,int z,Block natural){
        int id=site.id(),u=site.u(x-site.x(),z-site.z()),v=site.v(x-site.x(),z-site.z());
        int a=Math.abs(u),b=Math.abs(v),m=Math.max(a,b),r=site.radius(),inner=r-4;
        var c=new Column(out,x,y,z);
        var stone=C9Materials.MASONRY[id];var carved=C9Materials.FRIEZE[id];var lamp=C9Materials.LANTERN[id];
        var ground=C9Materials.GROUND[id];var rock=C9Materials.STRATA[id];
        boolean aisle=a<=1||b<=1;
        if(m<=inner){
            C9Architecture.draw(c,id,u,v,inner,inner>=11?2:1,site.variant(),site.turn(),false);
            return;
        }
        // The field approach extends to a walkable native terrace. Edge is not a wall.
        c.at(0,aisle?stone:m==r&&((u+v)&1)==0?rock:natural);
        if(aisle)return;
        int local=m-inner;
        // Only the outer wings, so no overlap with the main structure or entrances.
        switch(id){
            case 1 -> { // low sarcophagi, interrupted tomb walls, soul-fire markers
                if(a>=inner+2&&a<=inner+3&&b%5<=1){
                    c.at(0,stone);c.at(1,b%5==0?carved:DEEPSLATE_BRICKS);
                    if(b%5==0&&a==inner+3){c.at(2,BONE_BLOCK);c.at(3,lamp);}
                }
                if(b==r-1&&a%5==2){c.at(1,carved);c.fill(2,4,POLISHED_BASALT);c.at(5,carved);}
            }
            case 2 -> { // orchard plots, storage, welcoming roadposts
                if(a>inner&&b<inner-1){
                    c.at(0,(b%3==0)?COARSE_DIRT:ground);
                    if(b%5==0&&local==2){c.fill(1,2,SPRUCE_PLANKS);c.at(3,HAY_BLOCK);}
                    if(b%5==2&&local==3)c.at(1,BARREL);
                    if(b%7==3&&local==1)c.at(1,SPRUCE_FENCE);
                }
                if(b==r-2&&a%6==3){c.at(1,carved);c.at(2,STRIPPED_SPRUCE_LOG);c.at(3,lamp);}
            }
            case 3 -> { // jagged crystalline gate remnants, different heights & layers
                if(local==2&&((a+b)%7==0||(a+b)%7==1)){
                    int h=3+Math.floorMod(u*5+v*3,7);
                    c.at(0,OBSIDIAN);c.fill(1,h-2,rock);c.at(h-1,PURPUR_BLOCK);c.at(h,C9Materials.SKY[id]);
                }
                if(b==r-1&&a>=2&&a<=5){int h=7-a;c.fill(1,h-1,END_STONE_BRICKS);c.at(h,carved);}
            }
            case 4 -> { // snow monastery's carved red timber gates and granite garden
                if(b==r-2&&a>=2&&a<=5){
                    if(a==2||a==5){c.at(0,POLISHED_ANDESITE);c.fill(1,5,STRIPPED_SPRUCE_LOG);c.at(6,carved);}
                    if(a<=5)c.at(6,DEEPSLATE_TILES);
                    if(a==2||a==5)c.at(7,DEEPSLATE_TILES);
                }
                if(a==r-2&&b%6==3){c.at(1,stone);c.fill(2,3,carved);c.at(4,lamp);}
            }
            case 5 -> { // sea-facing equipment platform, capstans and navigation lights
                if(v<0&&b>inner&&a>=2&&a<=r-2){
                    c.at(0,SPRUCE_PLANKS);
                    if(a==r-2&&b%3==0){c.fill(1,2,STRIPPED_SPRUCE_LOG);c.at(3,lamp);}
                    if(a>=3&&a<=5&&b==inner+2)c.at(1,BARREL);
                }
                if(v>0&&b==r-2&&a%6==3){c.at(1,stone);c.fill(2,3,PRISMARINE_BRICKS);c.at(4,lamp);}
            }
            case 6 -> { // stepped marble arcade and public benches, not another stone tower
                if(a==r-2&&b>=2&&b<inner){
                    if(b%4==2){c.at(0,SMOOTH_QUARTZ);c.at(1,carved);c.fill(2,6,QUARTZ_PILLAR);c.at(7,carved);}
                    if(b%4!=0)c.at(8,SMOOTH_QUARTZ);
                }
                if(b==r-2&&a%4>=2)c.at(1,QUARTZ_SLAB);
            }
            case 7 -> { // anchored megafauna ribs on side strips, hunter storage & hide racks
                if(a>=inner+1&&a<=r-1&&b%5==2){
                    int dx=a-inner;
                    int h=dx==1?5:dx==2?7:dx==3?6:3;
                    if(dx==1||dx==3)c.fill(1,h-1,BONE_BLOCK);
                    else c.fill(h-2,h-1,BONE_BLOCK);
                    c.at(h,C9Materials.STRATA[id]);
                }
                if(b==r-1&&a%3==1){c.at(1,STRIPPED_ACACIA_LOG);c.at(2,JUNGLE_FENCE);}
            }
            case 8 -> { // flowered tea garden: raised stones, cherry trellis, shallow lined water
                if(a>=inner+1&&a<=r-1&&b>=3&&b<=7){
                    boolean edge=a==inner+1||a==r-1||b==3||b==7;
                    c.at(-1,MOSSY_STONE_BRICKS);c.at(0,edge?MOSSY_STONE_BRICKS:WATER);
                    if(edge&&b==3&&(a==inner+1||a==r-1))c.at(1,lamp);
                }
                if(b==r-2&&a>=2&&a<=6){if(a==2||a==6)c.fill(1,4,CHERRY_LOG);c.at(4,CHERRY_PLANKS);c.leaf(5,CHERRY_LEAVES);}
            }
            default -> { // stellar radial azimuth markers, golden observatory instruments
                int q=u*u+v*v;
                if(Math.abs(q-(r-2)*(r-2))<=r)c.at(0,(a+b)%3==0?GOLD_BLOCK:carved);
                if((a==r-2&&b%5==2||b==r-2&&a%5==2)){
                    c.at(1,carved);c.fill(2,3,POLISHED_BLACKSTONE);c.at(4,C9Materials.SKY[id]);c.at(5,lamp);
                }
            }
        }
    }
}
