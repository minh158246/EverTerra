package com.everterra.next.c9;

import static net.minecraft.world.level.block.Blocks.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import com.everterra.next.c9.C9Shrines.Column;

/** Realm-specific architectural details, designed in the actual 15x15 build footprint.
 * Half-block eaves, supported ribs, inset courses, furnishings and usable entrances.
 * No arbitrary floating markers; no change to the site survey or progression. */
final class C9FieldPolish {
    private C9FieldPolish(){}
    static void slab(Column c,int h,Block b,boolean upper){
        c.out.set(c.x,c.y+h,c.z,b.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE,upper?SlabType.TOP:SlabType.BOTTOM));
    }
    static void roofStair(Column c,int h,Block b,int sign,int turn){
        Direction[] axis={Direction.EAST,Direction.SOUTH,Direction.WEST,Direction.NORTH};
        Direction face=axis[Math.floorMod(turn,4)];
        if(sign>0)face=face.getOpposite();
        c.out.set(c.x,c.y+h,c.z,b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,face));
    }
    static void draw(Column c,int id,int u,int v,int style,int turn){
        int a=Math.abs(u),b=Math.abs(v-1),m=Math.max(a,b),q=u*u+(v-1)*(v-1);
        Block carved=C9Materials.FRIEZE[id],stone=C9Materials.MASONRY[id],gem=C9Materials.SKY[id];
        Block lamp=C9Materials.LANTERN[id],vein=C9Materials.STRATA[id];
        switch(id){
            case 0 -> {
                // A furnace temple, not a solid rectangular boiler. Ribs tie the tall chimney into the kiln.
                if(a==5&&v>=-3&&v<=5&&(v+3)%4==0){
                    c.fill(1,5,vein);c.at(1,carved);slab(c,6,POLISHED_BLACKSTONE_SLAB,true);
                    if(v==-3)c.at(7,lamp);
                }
                if(a==4&&v>=-2&&v<=6&&v!=2)c.at(6,carved);
                if(Math.max(a,Math.abs(v-2))==3){slab(c,7,RED_NETHER_BRICK_SLAB,false);if(a==3&&v==2)c.at(8,carved);}
                if(Math.max(a,Math.abs(v-2))==2){c.at(10,carved);c.at(13,carved);}
                if(a==1&&v==2)c.at(16,carved);
                if(a==5&&v==4)c.at(1,BLAST_FURNACE);
            }
            case 1 -> {
                // Recessed necropolis opening, lantern niches and basalt buttresses.
                if(a==5&&v>=-3&&v<=5&&(v==-3||v==1||v==5)){
                    c.at(1,carved);c.fill(2,5,POLISHED_BASALT);c.at(6,carved);slab(c,7,DEEPSLATE_TILE_SLAB,true);
                }
                if(m==4&&v!=-3)c.at(6,carved);
                if(a>=2&&a<=4&&v==-3)c.at(5,carved);
                if(m==5)slab(c,7,DEEPSLATE_TILE_SLAB,true);
                if(m==3)c.at(8,carved);
                if(a==5&&v==-1)c.at(1,SOUL_LANTERN);
                if(a==2&&v==4){c.fill(1,3,vein);c.at(4,lamp);}
            }
            case 2 -> {
                // Covered market arcade, timber fascia and a continuous rear guild roof.
                if(a>=2&&a<=6&&v>=-4&&v<=5){
                    int l=a-2;int bay=v<=0?0:1;int off=Math.abs(v-(bay==0?-2:3));
                    if(off<=2){
                        int h=5+(l==1||l==3?1:l==2?2:0);
                        if(off==2){slab(c,h+1,SPRUCE_SLAB,false);if(l==0||l==4)c.at(h-1,carved);}
                        if(off==0&&l==1)c.at(2,bay==0?FLETCHING_TABLE:BARREL);
                        if(off==1&&l==3)c.at(2,bay==0?HAY_BLOCK:CAULDRON);
                    }
                }
                if(a==7&&v>=-3&&v<=4&&v%3==1){c.at(1,carved);c.fill(2,4,STRIPPED_DARK_OAK_LOG);c.at(5,lamp);}
                if(a<=3&&v>=4&&v<=7){
                    if(a==3&&(v==4||v==7)){c.at(1,stone);c.fill(2,6,DARK_OAK_LOG);c.at(7,carved);}
                    if(a==3&&v==6)c.fill(3,4,GLASS);
                    int h=7+(3-a);c.at(h,DEEPSLATE_TILES);
                    if(v==4||v==7)slab(c,h+1,DEEPSLATE_TILE_SLAB,false);
                    if(a==0&&v==7)c.at(11,carved);
                }
                if(a==0&&v==5){c.at(1,LECTERN);c.at(6,LANTERN);}
            }
            case 3 -> {
                // The doorway reads as a layered stone rift with a recessed translucent interior.
                for(int h=2;h<=13;h++){
                    int radius=u*u+(h-7)*(h-7);
                    if(b==2&&radius>=31&&radius<=42)c.at(h,radius>=38?OBSIDIAN:carved);
                    if(b==1&&radius>=36&&radius<=42)c.at(h,PURPUR_PILLAR);
                    if(b==1&&radius>=19&&radius<=24)c.at(h,carved);
                }
                if(a==5&&(v==-3||v==5)){c.at(1,stone);c.fill(2,4,vein);c.at(5,carved);c.at(6,lamp);}
                if(q>=37&&q<=46&&v>=-3)slab(c,1,PURPUR_SLAB,false);
            }
            case 4 -> {
                // Snow-watch tower, patterned pilasters and double roof with upward tips.
                if(m==5&&a==b){c.at(1,carved);c.fill(2,7,STRIPPED_DARK_OAK_LOG);c.at(8,carved);}
                if(m==4&&v!=-3)c.at(7,carved);
                if(m==5){slab(c,16,DEEPSLATE_TILE_SLAB,true);if(a==b){c.at(17,DEEPSLATE_TILES);slab(c,18,DEEPSLATE_TILE_SLAB,false);}}
                if(m==4&&Math.min(a,b)%2==0)c.at(15,carved);
                if(m==3&&b>0)c.at(18,carved);
                if(a==6&&v==-2){c.at(1,stone);c.fill(2,3,STRIPPED_DARK_OAK_LOG);c.at(4,lamp);}
            }
            case 5 -> {
                // Lighthouse masonry bands, radial buttresses and brass-toned cornices.
                if(q>=17&&q<=22)c.at(6,a==1?carved:DARK_PRISMARINE);
                if(q>=13&&q<=18)c.at(11,a==0||b==0?carved:SMOOTH_QUARTZ);
                if(q>=11&&q<=15)c.at(15,stone);
                if(q>=22&&q<=29){slab(c,16,DARK_PRISMARINE_SLAB,true);if((a==0||b==0)&&q>=25)c.at(17,carved);}
                if(q>=14&&q<=22)slab(c,22,DARK_PRISMARINE_SLAB,true);
                if(q>=7&&q<=14)c.at(23,a==0||b==0?carved:stone);
                if(q==4)c.at(24,carved);
                if(a==5&&v>=2&&v<=5){c.at(0,stone);c.at(1,carved);c.fill(2,4,STRIPPED_WARPED_STEM);slab(c,5,DARK_PRISMARINE_SLAB,true);}
                if(a==6&&v==3){c.at(1,BARREL);c.at(2,lamp);}
                // Supported entrance stairs and an internal winding stair up the tower.
                if(a<=1&&v==-5)c.at(1,PRISMARINE_BRICKS);
                if(a<=1&&v==-4)c.at(1,PRISMARINE_BRICKS);
                int[][] spiral={{-1,-1},{0,-1},{1,-1},{1,0},{1,1},{0,1},{-1,1},{-1,0}};
                for(int h=3;h<=15;h++){
                    int[] at=spiral[(h-3)%8];
                    if(u==at[0]&&v-1==at[1])c.at(h,PRISMARINE_BRICKS);
                }
                // Open two roof columns at the final stair and make the adjacent deck reachable.
                if(u==1&&(v==1||v==2)){c.fill(16,17,AIR);}
            }
            case 6 -> {
                // Greek entablature: base/capital rhythm, terracotta roof, pediment moulding.
                if(a<=6&&b<=5&&(a==6||b==5))c.at(10,carved);
                if(a==5&&b%2==0&&b<=4||b==4&&a%2==1&&a<=5){c.at(3,carved);c.at(9,carved);}
                if(a<=6&&b<=5){
                    int h=12+(6-a)/2;
                    if(a==0){c.at(h,RED_NETHER_BRICKS);slab(c,h+1,RED_NETHER_BRICK_SLAB,false);}
                    else if((a&1)==0)roofStair(c,h,BRICK_STAIRS,Integer.signum(u),turn);
                    else slab(c,h,BRICK_SLAB,true);
                    if(b==5)slab(c,h+1,SMOOTH_QUARTZ_SLAB,false);
                }
                if(a<=2&&v==-5)c.at(1,SMOOTH_QUARTZ);
                if(a==6&&v==3){c.at(1,carved);c.at(2,lamp);}
            }
            case 7 -> {
                // Weathered camp with bent awnings and articulated gate supports.
                if(a>=2&&a<=6&&Math.abs(v)<=4){
                    int x=a-4;
                    if(Math.abs(x)<=2&&Math.abs(v)==4){int h=5-Math.abs(x);slab(c,h+1,DARK_OAK_SLAB,false);}
                    if(Math.abs(x)==2&&v%3==0){c.at(1,carved);c.fill(2,3,STRIPPED_JUNGLE_LOG);}
                    if(x==0&&v==3)c.at(1,BARREL);
                }
                if(a==6&&v==-3){c.at(1,carved);c.fill(2,4,BONE_BLOCK);c.at(5,LANTERN);}
                if(a==6&&v==5)c.at(4,carved);
                if(a==2&&v>=2&&v<=4)c.at(1,MUD_BRICK_SLAB);
                // Supported beast-bone gateway links the two shelter lanes at the back.
                if(a==4&&v==5){c.at(1,carved);c.fill(2,5,BONE_BLOCK);c.at(6,carved);}
                if(a<=4&&v==5){c.at(6,BONE_BLOCK);if(a==0)c.at(7,gem);}
                if(a==0&&v==4){c.at(1,stone);c.at(2,CAMPFIRE);}
            }
            case 8 -> {
                // Rooted sacred grove: irregular low branches and a decorated open altar.
                if(q>=28&&q<=45&&v>=-3&&(a+b)%3==0)c.at(0,carved);
                if(a==4&&v==5){c.at(1,stone);c.at(2,carved);slab(c,3,DARK_PRISMARINE_SLAB,true);}
                if(a==5&&v==3)c.at(1,FLOWERING_AZALEA);
            }
            case 9 -> {
                // A supported astrolabe base, not separate random luminous objects.
                if(q<=4)c.at(1,carved);
                if(q>=38&&q<=49&&(a==0||b==0)){c.at(3,carved);slab(c,6,DARK_PRISMARINE_SLAB,true);}
                for(int h=2;h<=15;h++){
                    int r=q+(h-8)*(h-8);
                    if((a==0||b==0)&&r>=43&&r<=52){c.at(h,carved);if(h==5||h==10)c.at(h,gem);}
                }
            }
        }
        // Architectural extensions are built after the original native landmark:
        // existing material samples, altar anchors and positive-height probes stay intact.

        switch(id){
            case 0 -> {
                // Side foundries and a furnace-mouth hood. The two chimneys are
                // load-bearing buttresses rather than detached decorative stacks.
                if(a==6&&v>=0&&v<=5){
                    c.at(0,stone); c.at(1,carved);
                    if(v==0||v==5)c.fill(2,5,POLISHED_BASALT);
                    else if(v==2||v==3)c.fill(2,4,IRON_BARS);
                    else c.fill(2,4,RED_NETHER_BRICKS);
                    slab(c,6,POLISHED_BLACKSTONE_SLAB,true);
                }
                if(a==5&&v>=0&&v<=5)c.at(6,RED_NETHER_BRICKS);
                if(a==5&&v==2){c.fill(7,10,POLISHED_BASALT);c.at(11,carved);slab(c,12,POLISHED_BLACKSTONE_SLAB,true);}
                if(a>=2&&a<=4&&v==-3){
                    if(a==4)c.fill(2,6,POLISHED_BASALT);
                    c.at(6,carved);slab(c,7,RED_NETHER_BRICK_SLAB,true);
                }
                if(a<=1&&v==-3){c.at(5,RED_NETHER_BRICKS);c.at(6,carved);}
                if(a==4&&v==0){c.at(1,carved);c.at(2,BLAST_FURNACE);}
            }
            case 1 -> {
                // Deep mausoleum portico: repeated solid pilasters tied by a
                // cornice and carved entablature, plus two enclosed sarcophagi.
                if(a>=2&&a<=6&&v==-2){
                    if(a==2||a==5){c.at(1,carved);c.fill(2,6,POLISHED_BASALT);c.at(7,carved);}
                    c.at(8,DEEPSLATE_TILES);slab(c,9,DEEPSLATE_TILE_SLAB,false);
                }
                if(a==6&&v>=-1&&v<=5){
                    c.at(0,stone);
                    if(v==0||v==4){c.at(1,carved);c.fill(2,5,DEEPSLATE_TILE_WALL);c.at(6,carved);}
                    if(v>=0&&v<=4)c.at(7,DEEPSLATE_TILES);
                }
                if(a==2&&v>=0&&v<=2){c.at(1,carved);c.at(2,DEEPSLATE_TILES);slab(c,3,DEEPSLATE_TILE_SLAB,false);}
                if(a<=1&&v==5){c.at(1,CHISELED_DEEPSLATE);c.at(2,gem);}
                if(a<=2&&v==-1){c.at(8,DEEPSLATE_TILES);slab(c,9,DEEPSLATE_TILE_SLAB,false);}
            }
            case 3 -> {
                // Ruined observatory wings: lower crystal buttresses and an
                // asymmetrical broken spire rising from the actual courtyard.
                if(a>=5&&a<=7&&v>=2&&v<=6){
                    c.at(0,stone);
                    int d=Math.max(Math.abs(a-6),Math.abs(v-4));
                    if(d<=1)c.at(1,OBSIDIAN);
                    if(d==1&&(v==3||v==5)){c.fill(2,4,PURPUR_PILLAR);c.at(5,carved);}
                    if(d==0){c.fill(2,u<0?9:7,OBSIDIAN);c.at(u<0?10:8,AMETHYST_BLOCK);}
                    if(d==1&&v==4){c.fill(2,u<0?8:6,PURPUR_PILLAR);}
                }
                if(a>=2&&a<=5&&v>=4&&v<=5){c.at(1,stone);if(a==3||a==5)c.at(2,carved);}
            }
            case 4 -> {
                // Terrace side galleries and a snow-crowned secondary eave.
                if(a==6&&v>=0&&v<=5){
                    c.at(0,stone);
                    if(v==0||v==5){c.fill(1,5,STRIPPED_DARK_OAK_LOG);c.at(6,carved);}
                    c.at(7,DEEPSLATE_TILES);slab(c,8,QUARTZ_SLAB,false);
                }
                if(a==5&&v>=0&&v<=5)c.at(7,DEEPSLATE_TILES);
                if(a==3&&b==3)c.at(16,carved);
            }
            case 5 -> {
                // Keeper's covered arcade. Low quay platforms and cargo
                // support a recognizably maritime lighthouse silhouette.
                if((a==5||a==6)&&v>=0&&v<=5){
                    c.at(0,stone);c.at(1,SPRUCE_PLANKS);
                    if(v==0||v==5){c.fill(2,5,STRIPPED_WARPED_STEM);c.at(6,carved);}
                    c.at(7,DARK_PRISMARINE);slab(c,8,DARK_PRISMARINE_SLAB,false);
                }
                if(a==4&&v>=1&&v<=4)c.at(7,DARK_PRISMARINE);
                if(a==6&&v==2)c.at(2,BARREL);
                if(a==6&&v==4)c.at(2,SEA_LANTERN);
                if(a>=2&&a<=4&&v==5){c.at(1,PRISMARINE_BRICKS);if(a==4)c.at(2,carved);}
            }
            case 6 -> {
                // Marble subsidiary colonnades form an inhabited temple precinct.
                if(a==7&&v>=0&&v<=5){
                    c.at(0,stone);
                    if(v==0||v==5){c.at(1,carved);c.fill(2,4,QUARTZ_PILLAR);c.at(5,carved);}
                    c.at(6,SMOOTH_QUARTZ);slab(c,7,QUARTZ_SLAB,false);
                }
                if(a==6&&v>=0&&v<=5)c.at(6,SMOOTH_QUARTZ);
            }
            case 7 -> {
                // Frontier hunting stockade: raised timber-and-hide shelters,
                // gate lintel, palisades and a supported beast skeleton.
                if(a>=2&&a<=6&&Math.abs(v)<=4){
                    c.at(1,PACKED_MUD);
                    if((a==2||a==6)&&(v==-4||v==0||v==4)){
                        c.at(1,carved);c.fill(2,4,STRIPPED_ACACIA_LOG);
                    }
                    if(a==6&&v>=-3&&v<=3)c.fill(2,3,JUNGLE_PLANKS);
                    if(a==4&&v==0)c.at(5,STRIPPED_JUNGLE_LOG);
                    if(a==3&&v>=1&&v<=3)c.at(2,DARK_OAK_SLAB);
                    if(a==5&&v==2)c.at(2,BARREL);
                }
                if(a==7&&v>=-3&&v<=6){c.at(0,stone);if(v%3==0)c.fill(1,4,JUNGLE_LOG);else c.fill(1,3,JUNGLE_FENCE);}
                if(v==6&&a>=2&&a<=7){c.at(0,stone);c.fill(1,3,JUNGLE_FENCE);if(a==7)c.at(4,carved);}
                if(v==5&&a>=2&&a<=4){c.fill(4,5,BONE_BLOCK);c.at(6,BONE_BLOCK);}
                if(v==5&&a==1)c.at(5,BONE_BLOCK);
                if(v==5&&a==0)c.at(5,BONE_BLOCK);
                if(a==6&&v==5)c.at(6,gem);
            }
            case 8 -> {
                // Sacred tree garden with side verandas and a low pavilion.
                // Retain the ancient tree itself and its real persistent leaves.
                if(a>=4&&a<=6&&v>=-1&&v<=5){
                    c.at(0,MOSS_BLOCK);
                    if(a==5)c.at(1,CHERRY_PLANKS);
                    if(a==6&&(v==-1||v==5)){c.at(1,stone);c.fill(2,5,STRIPPED_CHERRY_LOG);c.at(6,carved);}
                    if(a==5){c.at(6,DARK_PRISMARINE);slab(c,7,DARK_PRISMARINE_SLAB,false);}
                    if(a==6)c.at(6,DARK_PRISMARINE);
                }
                if(a==4&&v>=1&&v<=3)c.at(1,CHERRY_SLAB);
                if(a==5&&v==3)c.at(2,FLOWERING_AZALEA);
            }
            case 9 -> {
                // Astronomical dais with low concentric instrument rails and
                // cardinal reading stations; unlike the horizontal End rift.
                if(q>=20&&q<=27&&v>=-2)c.at(0,carved);
                if(q>=29&&q<=42&&a>=3&&v>=-1){
                    c.at(0,stone);
                    if((a+b)%3==0)c.at(1,DARK_PRISMARINE_SLAB);
                }
                if(a==6&&v>=-1&&v<=5){
                    if(v==-1||v==5){c.at(1,carved);c.fill(2,4,POLISHED_BLACKSTONE);c.at(5,carved);}
                    if(v>=-1&&v<=5)c.at(6,carved);
                }
                if(a==5&&v==2){c.at(1,stone);c.at(2,LECTERN);}
                if(a==0&&v==1){c.at(16,gem);c.at(17,carved);}
            }
        }
    }
}
