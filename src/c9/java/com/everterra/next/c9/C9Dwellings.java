package com.everterra.next.c9;

import com.everterra.next.c9.C9Shrines.Column;
import net.minecraft.world.level.block.Block;
import static net.minecraft.world.level.block.Blocks.*;
import static com.everterra.next.c9.C9FieldPolish.slab;

/** Coordinates are relative to the plot. The public street faces v=-7.
 * Keep a three-wide passage at its entrance even on a rotated bough. */
final class C9Dwellings {
    private C9Dwellings(){}
    static boolean residential(C9Outposts.Plot plot,int id,int u,int v){
        return plot==C9Outposts.Plot.HOUSE || (plot==C9Outposts.Plot.LANDSCAPE
            && (id==3||id==7||id==9) && u<0 && v>0);
    }
    static void build(Column c,int id,int u,int v,boolean west,int side){
        // Mirrored workshops, front and rear courts retain their own orientation.
        if(west)u=-u;
        int a=Math.abs(u),b=Math.abs(v),m=Math.max(a,b);
        var trim=C9Materials.FRIEZE[id];
        var lamp=C9Materials.LANTERN[id];
        boolean entry=a<=1&&v<0;
        if(a<=1&&v<0)c.at(0,C9Materials.MASONRY[id]);
        switch(id){
            case 0 -> { // Sawtooth ironworks, offset double flue, open casting floor
                if(a<=6&&b<=5){
                    int h=6+(u+6)%5/2;
                    if((a==5&&v%4==0)||(v==4&&a<=5))c.fill(1,6,POLISHED_BLACKSTONE_BRICKS);
                    if(a==5&&b<4&&v!=0)c.fill(1,3,NETHER_BRICKS);
                    if(v==-4&&a<=5)c.at(5,trim);
                    c.fill(6,h,NETHER_BRICKS);
                    if((u+6)%5==4)c.at(h,STAINED_GLASS.orange());
                    if(u>=2&&u<=4&&v>=1&&v<=3){
                        int top=u==4?12:10;
                        c.fill(1,top,RED_NETHER_BRICKS);c.at(top-1,trim);
                        c.at(top,u!=3?POLISHED_BASALT:SHROOMLIGHT);
                    }
                }
                if(u==3&&v==0)c.at(1,BLAST_FURNACE);
                if(u==-3&&b<=2)c.at(1,v==0?SMITHING_TABLE:v<0?ANVIL:COAL_BLOCK);
                if(v==-5&&a==5)c.pier(6,POLISHED_BASALT,trim,lamp);
            }
            case 1 -> { // Keeper's lodge, battered stone sides and recessed burial niches
                int ring=Math.max(a,b);
                if(ring<=6){
                    if(ring==5&&!entry){
                        c.fill(1,4,DEEPSLATE_BRICKS);
                        if((a+b)%3==0){c.at(2,CHISELED_DEEPSLATE);c.at(3,STAINED_GLASS.cyan());}
                    }
                    if(ring==6&&!entry&&(a==3||b==3||a==b))c.pier(5,POLISHED_BASALT,trim,SOUL_LANTERN);
                    c.fill(5,5+(6-ring)/2,ring%2==0?DEEPSLATE_TILES:POLISHED_BLACKSTONE);
                    if(ring<=1){c.at(8,SOUL_LANTERN);c.at(9,DEEPSLATE_TILE_SLAB);}
                }
                if(b<4&&a==4)c.at(1,v%2==0?CHISELED_DEEPSLATE:BOOKSHELF);
                if(v==3&&u==0)c.at(1,LECTERN);
            }
            case 2 -> { // Two merchant houses: broad bakery and narrow half-timbered dye loft
                int width=west?4:5;
                int eave=side<0?6:8;
                if(a<=width+1&&b<=6){
                    int h=eave+width+1-a;
                    if((a==width&&b<=5||b==5&&a<=width)&&!entry){
                        boolean frame=a==width&&v%3==0||b==5&&a%3==0||a==width&&b==5;
                        c.fill(1,eave,frame?STRIPPED_DARK_OAK_LOG:SMOOTH_SANDSTONE);
                        if(!frame){c.fill(2,3,GLASS);if(eave>6)c.at(6,STAINED_GLASS.yellow());}
                    }
                    if(b==5&&a<=width){c.fill(eave,h-1,SPRUCE_PLANKS);if(a==0)c.at(eave+1,lamp);}
                    if(v==-5&&a<=1)c.fill(5,eave-1,a==0?GLASS:STRIPPED_DARK_OAK_LOG);
                    if(a<=width&&b<=5)c.at(4,DARK_OAK_PLANKS);
                    c.fill(h-1,h,west?BRICKS:DEEPSLATE_TILES);
                    if(v==-6&&a<=width){
                        c.at(4,a%2==0?C9Market.LINEN:C9Market.CANVAS[side<0?0:3]);
                        if(a==width)c.pier(4,SPRUCE_FENCE,SPRUCE_PLANKS,lamp);
                    }
                    if(u==width-1&&v==2)c.fill(1,eave+4,BRICKS);
                }
                if(v==-4&&a>=2&&a<width)c.at(1,u<0?BARREL:CRAFTING_TABLE);
                if(v==3&&a<=2)c.at(1,side<0?SMOKER:LOOM);
                if(v==4&&a==3)c.fill(1,3,BOOKSHELF);
            }
            case 3 -> { // Broken ring of a sky scribe's library around an open eye
                int q=a*a+b*b;
                if(q<=43){
                    if(q>=22&&!entry){
                        int h=u>1?9:v>1?7:5;
                        c.fill(1,h,OBSIDIAN);
                        if(q<32)c.fill(2,4,BOOKSHELF);
                        if(a==3||b==2)c.fill(1,h,PURPUR_PILLAR);
                        c.at(h+1,AMETHYST_BLOCK);
                    }
                    if(q>=9&&q<=27){c.at(5,PURPUR_BLOCK);c.at(6,END_STONE_BRICKS);}
                    if(q<=6)c.at(0,STAINED_GLASS.purple());
                    if(u==0&&v==2){c.at(1,LECTERN);c.at(0,lamp);}
                }
            }
            case 4 -> { // Snow lodge, swept eaves and a tall offset bell tower
                if(a<=6&&b<=6){
                    if(m==5&&!entry){
                        c.fill(1,5,a==5&&b==5?STRIPPED_SPRUCE_LOG:STONE_BRICKS);
                        if((a+b)%2==1)c.fill(3,4,STAINED_GLASS.lightBlue());
                    }
                    if(m<=5)c.at(5,DARK_OAK_PLANKS);
                    int h=6+(6-m)/2;
                    c.fill(h-1,h,DEEPSLATE_TILES);
                    if(m==6&&a+b>=11)c.at(7,SNOW_BLOCK);
                    if(a==4&&v==-6)c.pier(5,DARK_OAK_LOG,trim,lamp);
                    int t=Math.max(Math.abs(u-2),Math.abs(v-2));
                    if(t<=2){
                        if(t<=1)c.fill(6,10,STRIPPED_SPRUCE_LOG);
                        if(t==1&&u!=2&&v!=2)c.fill(10,13,DARK_OAK_LOG);
                        if(t==0)c.fill(12,13,lamp);
                        c.fill(13,15-t,DEEPSLATE_BRICKS);
                        if(t==0)c.at(16,trim);
                    }
                }
                if(v==3&&a==2)c.at(1,u<0?SMITHING_TABLE:BARREL);
            }
            case 5 -> { // Boat repair yard, loft on piles, pitched salt-green roof
                if(a<=5&&b<=6){
                    if(a==4&&(b==5||v==0))c.pier(8,STRIPPED_WARPED_STEM,trim,SEA_LANTERN);
                    if(a<=4&&b<=5){
                        c.at(4,SPRUCE_PLANKS);
                        if(a==4||v==5){c.at(5,PRISMARINE_BRICKS);c.fill(6,7,STAINED_GLASS.cyan());}
                        if(v==-5&&a>1)c.at(5,WARPED_FENCE);
                        if(b==5)c.fill(8,9+(5-a)/2,SPRUCE_PLANKS);
                    }
                    int h=9+(5-a)/2;
                    c.fill(h-1,h,DARK_PRISMARINE);
                    if(a==0)slab(c,h+1,PRISMARINE_BRICK_SLAB,false);
                }
                if(a==3&&b<=3)c.at(1,u<0?BARREL:v==0?CARTOGRAPHY_TABLE:SPRUCE_SLAB);
                if(a==2&&v>=1&&v<=4)c.fill(1,v,OAK_PLANKS);
                if(a==2&&v==4)c.fill(5,7,AIR);
                if(a==1&&v==4)c.at(4,AIR);
            }
            case 6 -> { // Courtyard villa, open impluvium and a colonnaded portico
                int width=side<0?5:6;
                if(a<=width&&b<=6){
                    if((v==-5||v==5)&&(a==2||a==width-1)||a==width-1&&b<=3&&b%3==0)
                        c.pier(6,QUARTZ_PILLAR,CHISELED_QUARTZ_BLOCK,QUARTZ_PILLAR);
                    if(v==4&&a<=width-1||a==width-1&&v>0&&v<4)c.fill(1,5,QUARTZ_BRICKS);
                    if(m>=3){
                        int h=7+(6-m)/2;
                        c.at(6,SMOOTH_QUARTZ);c.fill(7,h,west?BRICKS:DYED_TERRACOTTA.red());
                        if(v==-6&&a<=4)c.fill(7,9-a/2,a==0?trim:QUARTZ_BRICKS);
                    }
                    if(m==2&&a==b)c.pier(6,QUARTZ_PILLAR,trim,lamp);
                    if(m<2)c.at(0,PRISMARINE_BRICKS);
                    if(v==3&&a==2)c.at(1,u<0?LECTERN:LOOM);
                }
            }
            case 7 -> { // Hide longhouse: low sloping tent over exposed bone ribs
                if(a<=6&&b<=5){
                    int h=8-a;
                    boolean rib=b==5||b==2;
                    c.fill(h-1,h,rib?BONE_BLOCK:(a==3?DYED_TERRACOTTA.red():PACKED_MUD));
                    if(a==6||b==5&&!entry)c.fill(1,h-1,rib?STRIPPED_JUNGLE_LOG:PACKED_MUD);
                    if(a==0)c.at(9,DARK_OAK_LOG);
                    if(a==4&&b<4)c.at(1,v%2==0?HAY_BLOCK:BARREL);
                    if(v==3&&a==1)c.at(1,u<0?SMOKER:CRAFTING_TABLE);
                    if(b==5&&a==2)c.at(4,lamp);
                }
            }
            case 8 -> { // Living arbor, two rooted trunks tied by a rose trellis
                int dx=a-4,dz=v-(u<0?1:-1),q=dx*dx+dz*dz,top=u<0?10:8;
                if(q<=2)c.fill(1,top,CHERRY_LOG);
                if(q<=12){
                    for(int h=top-2;h<=top+2;h++)if(q+(h-top)*(h-top)*2<=12&&(q>2||h>top))
                        c.leaf(h,CHERRY_LEAVES);
                }
                if(a<=5&&b<=4){
                    if(b==4&&a==5)c.pier(6,CHERRY_LOG,trim,lamp);
                    if(a==5||b==4||v%2==0)c.at(6,CHERRY_PLANKS);
                    if(a<=2&&v%2==0)c.leaf(7,FLOWERING_AZALEA_LEAVES);
                    if(v==4&&a<=3)c.fill(1,3,BOOKSHELF);
                    if(a==2&&v==2)c.at(1,u<0?LOOM:COMPOSTER);
                }
            }
            case 9 -> { // Star reader's rotunda with a faceted glass dome and oculus
                int ring=Math.max(m,(a+b+1)*2/3);
                if(ring<=6){
                    if(ring==5&&!entry){
                        c.fill(1,6,a<=1||b<=1?AMETHYST_BLOCK:STAINED_GLASS.blue());
                        c.at(1,trim);
                    }
                    if(ring==6&&a==b)c.pier(7,POLISHED_BLACKSTONE,trim,lamp);
                    if(ring>0){
                        int h=7+(6-ring)*2/3;
                        c.fill(h-1,h,ring>=5||a==0||b==0?PURPUR_BLOCK:STAINED_GLASS.lightBlue());
                    }
                    if(ring==0)c.at(0,lamp);
                    if(v==3&&a<=2)c.at(1,a==0?LECTERN:BOOKSHELF);
                }
            }
        }
    }

    // A fish and produce arcade opposite a cloth and tool market. A three-block
    // aisle and a gap at the back give traders a route out from behind the counter.
    static void stalls(Column c,int u,int v,boolean west){
        int a=Math.abs(u);
        if(a<=1){c.at(0,C9Materials.MASONRY[2]);return;}
        int bay=v<0?0:1;
        int dz=v-(bay==0?-4:3);
        if(Math.abs(dz)>3||a>7)return;
        int i=(west?4:0)+(u>0?2:0)+bay;
        Block fabric=C9Market.CANVAS[i];
        c.at(0,west?SPRUCE_PLANKS:OAK_PLANKS);
        if((a==2||a==6)&&Math.abs(dz)==3)c.pier(5,STRIPPED_SPRUCE_LOG,C9Materials.FRIEZE[2],C9Materials.LANTERN[2]);
        int h=5+Math.min(a-2,7-a);
        c.fill(h-1,h,dz%2==0?C9Market.LINEN:fabric);
        if(a==2&&dz==2)c.at(3,fabric);
        if(a==3&&Math.abs(dz)<=2){
            c.at(1,Math.abs(dz)==2?BARREL:SPRUCE_PLANKS);
            if(dz==-1)c.at(2,switch(i){
                case 0->PUMPKIN;case 1->LOOM;case 2->MELON;case 3->BOOKSHELF;
                case 4->HAY_BLOCK;case 5->DRIED_KELP_BLOCK;case 6->CRAFTING_TABLE;default->FLOWER_POT;
            });
            if(dz==2)c.at(2,LANTERN);
        }
        if(a==6&&Math.abs(dz)<=1){
            c.at(1,dz!=0?BARREL:switch(i%4){case 0->COMPOSTER;case 1->LOOM;case 2->FLETCHING_TABLE;default->BARREL;});
            if(dz!=0)c.at(2,i%2==0?HAY_BLOCK:BOOKSHELF);
        }
    }
}
