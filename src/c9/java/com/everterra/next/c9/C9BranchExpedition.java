package com.everterra.next.c9;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.Blocks.*;

/** One optional expedition annex per realm, attached to a pre-existing outer branch district.
 * Generates only in the caller's current column after the branch/settlement writer. No world loading.
 * Site is outside the old district deck; a short axial bridge crosses the existing side plaza.
 * The room shell follows the actual dungeon volume, not a solid 39x39 pillar. */
final class C9BranchExpedition {
    static final int R=19, OFFSET=57;
    record Site(int realm,int anchorX,int anchorZ,int x,int z,int top,int side,long seed,C9DungeonPlan plan){
        int u(int x1){return (x1-x)*side;}
        int v(int z1){return (z1-z)*side;}
        boolean footprint(int x1,int z1){return Math.abs(u(x1))<=R&&Math.abs(v(z1))<=R;}
        boolean bridge(int x1,int z1){int along=(z1-anchorZ)*side;return Math.abs(x1-anchorX)<=3&&along>=6&&along<=OFFSET-R;}
        int worldX(int u){return x+u*side;}int worldZ(int v){return z+v*side;}
    }
    static Site plan(long seed,int id,int floor){
        int arms=C9BranchDistricts.arms(id),arm=(int)(C9Land.hash(seed,id,0xA71)&1)==0?0:arms/2;
        int sx=C9BranchDistricts.siteX(id,arm,1),sz=C9BranchDistricts.siteZ(id,arm,1),side=arm==0?1:-1;
        int top=floor+C9BranchDistricts.sectionY(id,C9BranchDistricts.siteRadius(id,1))+4;
        long h=C9Land.hash(seed^id*3923L,sx,sz);
        return new Site(id,sx,sz,sx,sz+side*OFFSET,top,side,h,C9DungeonPlan.create(id,R,h));
    }
    private static Block foundation(int id){return switch(id){case 0->BLACKSTONE;case 1->POLISHED_BLACKSTONE_BRICKS;case 2->STRIPPED_SPRUCE_LOG;case 3->END_STONE_BRICKS;case 4->DEEPSLATE_BRICKS;case 5->PRISMARINE_BRICKS;case 6->QUARTZ_BRICKS;case 7->TUFF_BRICKS;case 8->MOSSY_STONE_BRICKS;default->POLISHED_BLACKSTONE;};}
    private static Block deck(int id){return C9BranchDistricts.floor(id);}
    private static Block lamp(int id){return C9Materials.LANTERN[id];}
    private static Block pillar(int id){return switch(id){case 0->POLISHED_BASALT;case 1->BONE_BLOCK;case 2->STRIPPED_DARK_OAK_LOG;case 3->PURPUR_PILLAR;case 4->STRIPPED_SPRUCE_LOG;case 5->DARK_PRISMARINE;case 6->QUARTZ_PILLAR;case 7->BONE_BLOCK;case 8->STRIPPED_CHERRY_LOG;default->AMETHYST_BLOCK;};}
    private static Block cap(int id){return C9BranchDistricts.roof(id);}
    private static void put(C9DungeonBlocks.Sink sink,int x,int y,int z,Block block){sink.set(x,y,z,block.defaultBlockState());}
    private static void span(C9DungeonBlocks.Sink sink,int x,int lo,int hi,int z,Block block){for(int y=lo;y<=hi;y++)put(sink,x,y,z,block);}
    private static void market(C9DungeonBlocks.Sink sink,Site s,int x,int z,int u,int v){
        int a=Math.abs(u),b=Math.abs(v),top=s.top;
        // Bunting across the wagon lane, attached to both gables. Seven clear
        // blocks between the counters and at least three below every valance.
        if(a<6&&b==9){
            put(sink,x,top+6,z,STRIPPED_SPRUCE_LOG);
            if(a%2==1)put(sink,x,top+5,z,C9Market.CANVAS[(u+5)/2+(v<0?2:0)]);
            if(a==0)sink.set(x,top+5,z,LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING,true));
        }
        if(a>=4&&a<6&&b<=9){
            int bay=(v+10)/5,t=Math.floorMod(v+10,5);
            var fabric=C9Market.CANVAS[bay+(u>0?4:0)];
            put(sink,x,top+4,z,t%2==0?C9Market.LINEN:fabric);
            if(a==4&&t%2==1)put(sink,x,top+3,z,fabric);
            if(a==4&&t==0)span(sink,x,top+1,top+3,z,SPRUCE_FENCE);
            if(a==5&&t==2)put(sink,x,top+1,z,u<0?(bay%2==0?MELON:PUMPKIN):CRAFTING_TABLE);
        }
        if(b==13&&a>=8&&a<=13){
            put(sink,x,top+1,z,a<=10?STRIPPED_SPRUCE_LOG:SPRUCE_SLAB);
            if(a==8||a==10)put(sink,x,top+2,z,u<0?HAY_BLOCK:BOOKSHELF);
            if(a==9)put(sink,x,top+2,z,LANTERN);
        }
        if(a<6||a>15||b>12)return;
        // Two timber market halls, with real post-and-beam frames, gabled roofs
        // and open sides instead of one unsupported diagonal roof sheet.
        boolean end=b==10,post=(a==7||a==14)&&(v==-10||v==-5||v==0||v==5||v==10);
        if(post){put(sink,x,top+1,z,MOSSY_STONE_BRICKS);span(sink,x,top+2,top+5,z,STRIPPED_SPRUCE_LOG);}
        if((a==7||a==14)&&b<=10)put(sink,x,top+5,z,STRIPPED_SPRUCE_LOG);
        if(end&&a>=7&&a<=14)put(sink,x,top+5,z,STRIPPED_SPRUCE_LOG);
        int ridge=Math.min(a-6,15-a);int roof=5+ridge/2;
        // Every stepped flank touches the next inward structural course.
        span(sink,x,top+roof,top+roof+1,z,SPRUCE_PLANKS);
        boolean towardCenter=a<11;
        Direction high= (u*s.side>0)==towardCenter?Direction.EAST:Direction.WEST;
        sink.set(x,top+roof+2,z,SPRUCE_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,high));
        if(b==12)put(sink,x,top+roof+1,z,STRIPPED_DARK_OAK_LOG);
        if(a>=8&&a<=13&&b==10)span(sink,x,top+6,top+roof,z,SPRUCE_PLANKS);
        // Four bays on either side of a wagon lane. The dry goods hall faces the workshops.
        if(b<=9){
            int bay=(v+10)/5,t=Math.floorMod(v+10,5);
            if(a>=7&&a<=13)put(sink,x,top,z,u<0?SPRUCE_PLANKS:OAK_PLANKS);
            if(t==0&&a==8)put(sink,x,top+1,z,LANTERN);
            if(a>=6&&a<=8){
                var cloth=C9Market.CANVAS[bay+(u>0?4:0)];
                put(sink,x,top+4,z,t%2==0?C9Market.LINEN:cloth);
                if(a==6&&t==0)sink.set(x,top+3,z,LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING,true));
            }
            if(t>=1&&t<=3&&a==8){
                put(sink,x,top+1,z,t==2?STRIPPED_SPRUCE_LOG:SPRUCE_PLANKS);
                if(t==2)put(sink,x,top+2,z,u<0?switch(bay){case 0->MELON;case 1->HAY_BLOCK;case 2->PUMPKIN;default->DRIED_KELP_BLOCK;}
                    :switch(bay){case 0->CAULDRON;case 1->BOOKSHELF;case 2->STONECUTTER;default->LOOM;});
            }
            if(a==13&&t>=1&&t<=3)span(sink,x,top+1,top+(t==2?3:2),z,u<0?HAY_BLOCK:bay%2==0?BRICKS:BOOKSHELF);
            if(a==12&&t==2)put(sink,x,top+1,z,u<0?COMPOSTER:CRAFTING_TABLE);
        }
    }
    private static void monastery(C9DungeonBlocks.Sink sink,Site s,int x,int z,int u,int v){
        int a=Math.abs(u),b=Math.abs(v),top=s.top;
        // A three-tiered ice reliquary between the galleries, with a walk-through
        // opening looking onto the snow line.
        int r=Math.max(a,Math.abs(v-10));
        if(r<=5){
            int dz=Math.abs(v-10);
            if(r==3&&(a==3||a>=2&&dz==3))span(sink,x,top+1,top+6,z,dz==3?STRIPPED_DARK_OAK_LOG:PACKED_ICE);
            for(int i=0;i<3;i++){
                int width=5-i,base=6+4*i;
                if(r<=width){
                    int h=base+(width-r)/2;
                    span(sink,x,top+h-1,top+h,z,r==width?SNOW_BLOCK:DEEPSLATE_TILES);
                    if(r==width&&a==dz)put(sink,x,top+h+1,z,LANTERN);
                    if(i<2&&r==2-i)span(sink,x,top+h+1,top+base+4,z,a==dz?POLISHED_ANDESITE:BLUE_ICE);
                }
            }
            if(r==0){
                span(sink,x,top+16,top+18,z,PACKED_ICE);
                put(sink,x,top+19,z,C9Materials.SKY[4]);
            }
        }
        if(a<6||a>15||b>11)return;
        // East Asian curved-eave covered gallery: stone plinth, red-brown
        // beams, dark multistage stepped tiles and raised ridge end caps.
        boolean support=(a==7||a==14)&&(v==-9||v==-3||v==3||v==9);
        if(a>=7&&a<=14&&b<=9){put(sink,x,top,z,POLISHED_ANDESITE);if(support){put(sink,x,top+1,z,CHISELED_TUFF);span(sink,x,top+2,top+6,z,STRIPPED_SPRUCE_LOG);}}
        if((a==7||a==14)&&b<=9)put(sink,x,top+6,z,STRIPPED_SPRUCE_LOG);
        if(b==9&&a>=7&&a<=14)put(sink,x,top+6,z,STRIPPED_DARK_OAK_LOG);
        int d=Math.min(a-6,15-a);
        int h=6+(d<=1?0:d==2?1:d==3?3:4);
        int prev=6+(d<=2?0:d==3?1:3);
        span(sink,x,top+prev,top+h,z,DEEPSLATE_TILES);
        boolean towardCenter=a<11;
        Direction high=(u*s.side>0)==towardCenter?Direction.EAST:Direction.WEST;
        sink.set(x,top+h+1,z,DEEPSLATE_TILE_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,high));
        if((a==6||a==15)&&b==11)put(sink,x,top+h+2,z,DEEPSLATE_TILE_WALL);
        if(d==4&&b==11){put(sink,x,top+h+2,z,CHISELED_DEEPSLATE);put(sink,x,top+h+3,z,LANTERN);}
        if(a==8&&b<=9&&v%6==3)put(sink,x,top+1,z,CHISELED_TUFF);
        if(a==12&&b<=6&&v%6==0)put(sink,x,top+1,z,POLISHED_ANDESITE_SLAB);
    }
    static void draw(C9DungeonBlocks.Sink sink,Site s,int x,int z,boolean trial){
        int id=s.realm,top=s.top;
        C9AnnexArchitecture.root(sink,s,x,z);
        if(s.bridge(x,z)){
            int a=Math.abs(x-s.anchorX()),b=(z-s.anchorZ())*s.side;
            // Clear only the narrow access lane, preserving buildings to either side.
            span(sink,x,top-2,top-1,z,foundation(id));put(sink,x,top,z,deck(id));
            span(sink,x,top+1,top+3,z,AIR);
            if(a==3){put(sink,x,top+1,z,pillar(id));if(b%7==0)put(sink,x,top+2,z,lamp(id));}
            if(a<=1)span(sink,x,top-4,top-3,z,pillar(id)); // continuous beam anchored to the old district
            if(b%8==0&&a==3)span(sink,x,top-7,top-3,z,foundation(id));
        }
        if(!s.footprint(x,z))return;
        int u=s.u(x),v=s.v(z),a=Math.abs(u),b=Math.abs(v),m=Math.max(a,b);
        boolean corner=!C9AnnexArchitecture.deck(id,u,v); // native realm-specific outline.
        if(!corner){put(sink,x,top,z,C9AnnexArchitecture.ground(id,u,v));put(sink,x,top-1,z,foundation(id));
            if(C9AnnexArchitecture.rim(id,u,v)){if(!(v<=-R+1&&a<=3)){put(sink,x,top+1,z,C9Materials.FRIEZE[id]);if((u+v)%6==0)put(sink,x,top+2,z,lamp(id));}}
        }
        // Physical shell and underfloor ribs follow occupied chambers and passage cells.
        var plan=s.plan();boolean chamber=false;
        for(int dy=-12;dy<=0;dy++)if(plan.role(u,dy,v)!=C9DungeonPlan.Role.NATURAL){chamber=true;break;}
        if(chamber){
            put(sink,x,top-13,z,foundation(id));
            if(Math.floorMod(u,6)==0||Math.floorMod(v,6)==0)put(sink,x,top-14,z,pillar(id));
        }
        // Dedicated realm identity. Keep compact market/monastery roof work and
        // replace generic rows of posts with native structures, pools and arched forms.
        if(!corner&&!plan.entrance(u,v)){
            if(id==2)market(sink,s,x,z,u,v);
            else if(id==4)monastery(sink,s,x,z,u,v);
            else C9AnnexArchitecture.draw(sink,s,x,z);
        }
        // Entrance arch with open 3-wide stair channel, anchored side columns and a lintel.
        if(v==-R+1&&a>=2&&a<=3){span(sink,x,top+1,top+5,z,pillar(id));put(sink,x,top+6,z,lamp(id));}
        if(v==-R+1&&a<=3)put(sink,x,top+7,z,cap(id));
        C9DungeonBlocks.draw(sink,s.plan,id,x,top,z,u,v,s.side==1?0:2,trial);
    }
}
