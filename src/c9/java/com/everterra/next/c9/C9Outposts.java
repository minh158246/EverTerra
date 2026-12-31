package com.everterra.next.c9;

import static net.minecraft.world.level.block.Blocks.*;

/** Outer bough plots. Local v=-7 faces the road, v=+7 faces the rail. */
final class C9Outposts {
    enum Plot { HOUSE, LANDSCAPE, KILN, OSSUARY, MARKET, RIFT, WATCH, BEACON, FORUM, CAMP, GROVE, ORRERY }
    private static final Plot[] TRADE={Plot.KILN,Plot.OSSUARY,Plot.MARKET,Plot.RIFT,Plot.WATCH,
        Plot.BEACON,Plot.FORUM,Plot.CAMP,Plot.GROVE,Plot.ORRERY};
    // Total roofed / built lots out of four, including the realm's landmark.
    private static final int[] DENSITY={2,2,4,1,2,3,4,1,2,1};
    static Plot plot(long seed,int id,int arm,int u,int v){
        int slot=(u<0?1:0)+(v<0?2:0);
        if(slot==0)return DENSITY[id]==1?TRADE[id]:Plot.HOUSE;
        int shift=Math.floorMod(C9Land.hash(seed,id,arm),3);
        int order=Math.floorMod(slot-1+shift,3)+1;
        if(order>=DENSITY[id])return Plot.LANDSCAPE;
        if(order==1||id==2&&order==2)return TRADE[id];
        return Plot.HOUSE;
    }
    static String name(int id){return TRADE[id].name().toLowerCase(java.util.Locale.ROOT);}
    static Plot landmark(int id){return TRADE[id];}
    static void draw(C9Shrines.Column c,int id,Plot plot,int u,int v,boolean east,int turn){
        int a=Math.abs(u),b=Math.abs(v),q=u*u+v*v;
        if(Math.max(a,b)>7)return;
        if(plot!=Plot.LANDSCAPE&&plot!=Plot.HOUSE){
            C9FieldArchitecture.draw(c,id,u,v,east?1:0,false,turn);
            return;
        }
        if(plot==Plot.HOUSE)throw new IllegalArgumentException("Expected an outdoor plot");
        // The quiet plots are gardens, not unused flat rectangles. Preserve open frontage.
        if(a<=1||v<=-5||q>38)return;
        var stone=C9Materials.MASONRY[id];var gem=C9Materials.SKY[id];
        if(q>=29)c.at(0,stone);
        switch(id){
            case 0 -> {
                // Working forge yard, two slag heaps around a masonry firebox.
                c.at(0,q%5==0?MAGMA_BLOCK:BASALT);
                if(u>0&&b<=2&&a>=3&&a<=5){
                    c.at(1,POLISHED_BLACKSTONE_BRICKS);
                    if(a==5||b==2)c.fill(2,4,NETHER_BRICKS);
                    if(b==0&&a==3)c.at(2,BLAST_FURNACE);
                    c.at(5,POLISHED_BLACKSTONE);
                    if(a==5&&b==0){c.fill(6,8,POLISHED_BASALT);c.at(9,carved(id));}
                }
                if(u<0&&a>=2&&a<=4&&b<=2){c.at(1,q%2==0?COAL_BLOCK:BLACKSTONE);if(a==3&&v==0)c.at(2,COAL_BLOCK);}
            }
            case 1 -> {
                // Burial rows set into a soul-soil courtyard, not a second forge.
                c.at(0,SOUL_SOIL);
                if(a==3&&v>=-3&&v<=3){c.at(1,DEEPSLATE_BRICKS);if(v%3==0){c.at(2,CHISELED_DEEPSLATE);c.at(3,SOUL_LANTERN);}}
                if(a==5&&v>=-3&&v<=3){c.at(1,DEEPSLATE_TILE_WALL);if(v==0)c.fill(2,4,POLISHED_BASALT);}
                if(a>=2&&a<=5&&v==4)c.at(1,POLISHED_BLACKSTONE_SLAB);
            }
            case 3 -> {
                // A collapsed crystal observatory: cairns of varied height and a fractured gate.
                c.at(0,END_STONE_BRICKS);
                if(a>=3&&a<=5&&b<=2){int h=1+Math.floorMod(17*u+31*v,4);c.fill(1,h,AMETHYST_BLOCK);c.at(h+1,carved(id));}
                if(a==4&&v==3){c.at(1,OBSIDIAN);c.fill(2,5,PURPUR_PILLAR);c.at(6,gem);}
                if(a>=2&&a<=4&&v==4)c.at(1,PURPUR_SLAB);
            }
            case 4 -> {
                // Tiered mountain garden, snowy stone steps, small lantern pavilion.
                c.at(0,q%6==0?POLISHED_ANDESITE:SNOW_BLOCK);
                if(a==4&&v>=-2&&v<=3){c.at(1,STONE_BRICKS);if(v==-2||v==3){c.fill(2,4,STRIPPED_DARK_OAK_LOG);c.at(5,carved(id));}}
                if(a>=3&&a<=5&&v>=-2&&v<=3)c.at(6,DEEPSLATE_TILE_SLAB);
                if(a==2&&v==1)c.at(1,STONE_BRICK_SLAB);
            }
            case 5 -> {
                // Maritime courtyard with a contained shallow ornamental pool
                // and dry decking; no water spilling across floating branch.
                c.at(0,DARK_PRISMARINE);
                if(a>=3&&a<=5&&v>=-2&&v<=3){
                    c.at(1,a==3||a==5||v==-2||v==3?PRISMARINE_BRICKS:STAINED_GLASS.cyan());
                    if(a==5&&(v==-2||v==3)){c.fill(2,4,STRIPPED_WARPED_STEM);c.at(5,SEA_LANTERN);}
                }
                if(a==2&&v>=-2&&v<=3)c.at(1,SPRUCE_SLAB);
                if(a==4&&v==4)c.at(1,BARREL);
            }
            case 7 -> {
                // Beast frontier's fossil trench, ribs and a timber watch rail.
                c.at(0,q%4==0?PACKED_MUD:MOSSY_COBBLESTONE);
                if(a>=2&&a<=5&&v%3==0&&v>=-3&&v<=3){
                    if(a>=4)c.fill(1,4,BONE_BLOCK);
                    if(a==3)c.at(4,BONE_BLOCK);
                    if(a==2)c.at(4,BONE_BLOCK);
                }
                if(a==5&&v>=-3&&v<=3)c.at(1,JUNGLE_FENCE);
                if(a==2&&v==4)c.at(1,HAY_BLOCK);
            }
            case 9 -> {
                // An astronomical instrument pad, orthogonal to the main orrery.
                c.at(0,POLISHED_BLACKSTONE);
                if(q>=9&&q<=25&&((a+b)&1)==0)c.at(1,carved(id));
                if(a==4&&v==2){c.at(1,carved(id));c.fill(2,4,AMETHYST_BLOCK);c.at(5,gem);}
                if(a>=2&&a<=4&&v==3){c.at(1,stone);if(a==3)c.at(2,LECTERN);}
            }
            default -> {
                // Distinct orchard and grove rather than identical tree ornaments.
                c.at(0,q%7==0?MOSSY_COBBLESTONE:MOSS_BLOCK);
                int dx=a-4,dz=v-1,cluster=dx*dx+dz*dz;
                if(a==4&&v==1)c.fill(1,5,id==8?CHERRY_LOG:STRIPPED_DARK_OAK_LOG);
                if(cluster<=5)c.leaf(4+((dx+dz)&1),id==8?CHERRY_LEAVES:FLOWERING_AZALEA_LEAVES);
                if(cluster<=2)c.leaf(6,id==8?CHERRY_LEAVES:AZALEA_LEAVES);
                if(a==2&&b==3)c.at(1,FLOWERING_AZALEA);
                if(v==4&&a>=2&&a<=4)c.at(1,MOSSY_COBBLESTONE_SLAB);
            }
        }
    }
    private static net.minecraft.world.level.block.Block carved(int id){return C9Materials.FRIEZE[id];}
}
