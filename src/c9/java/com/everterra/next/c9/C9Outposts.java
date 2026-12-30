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
    static void draw(C9Shrines.Column c,int id,Plot plot,int u,int v,boolean east){
        int a=Math.abs(u),b=Math.abs(v),q=u*u+v*v;
        if(Math.max(a,b)>7)return;
        if(plot!=Plot.LANDSCAPE&&plot!=Plot.HOUSE){
            C9FieldArchitecture.draw(c,id,u,v,east?1:0,false);
            return;
        }
        if(plot==Plot.HOUSE)throw new IllegalArgumentException("Expected an outdoor plot");
        // The quiet plots are gardens, not unused flat rectangles. Preserve open frontage.
        if(a<=1||v<=-5||q>38)return;
        var stone=C9Materials.MASONRY[id];var gem=C9Materials.SKY[id];
        if(q>=29)c.at(0,stone);
        if(id<=1){
            c.at(0,id==0?BASALT:SOUL_SOIL);
            if(a==4&&b<=2){c.at(1,stone);c.at(2,POLISHED_BASALT);if(b==2)c.at(3,gem);}
            if(a==2&&v==3){c.fill(1,2,CHISELED_POLISHED_BLACKSTONE);c.at(3,id==0?SHROOMLIGHT:SOUL_LANTERN);}
        }else if(id==3||id==9){
            c.at(0,id==3?END_STONE_BRICKS:POLISHED_BLACKSTONE);
            int h=5-a/2;
            if(q>=10&&q<=21&&b<=2){c.at(1,stone);c.fill(2,h,AMETHYST_BLOCK);c.at(h+1,gem);}
            if(a==4&&b==3){c.fill(1,3,stone);c.at(4,gem);}
        }else{
            c.at(0,q%7==0?MOSSY_COBBLESTONE:MOSS_BLOCK);
            if(a==4&&v==1){c.fill(1,4,id==8?CHERRY_LOG:STRIPPED_DARK_OAK_LOG);c.at(5,gem);}
            int x=a-4,z=v-1,cluster=x*x+z*z;
            if(cluster<=5){c.leaf(4+((x+z)&1),id==8?CHERRY_LEAVES:FLOWERING_AZALEA_LEAVES);if(cluster<=2)c.leaf(6,id==8?CHERRY_LEAVES:AZALEA_LEAVES);}
            if(a==2&&b==3)c.at(1,id==7?AZALEA:FLOWERING_AZALEA);
            if(v==4&&a>=2&&a<=4)c.at(1,MOSSY_COBBLESTONE_SLAB);
        }
    }
}
