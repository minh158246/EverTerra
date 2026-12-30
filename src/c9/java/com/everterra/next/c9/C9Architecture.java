package com.everterra.next.c9;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import static net.minecraft.world.level.block.Blocks.*;

/**
 * Native block architecture for C9. Each query paints one column, in local
 * coordinates; no structure entity, neighbor writes, particles or external schematics.
 * The silhouette, framing, surfaces, occupied rooms and courtyards vary by realm.
 */
final class C9Architecture {
    private record P(Block base,Block trim,Block pier,Block beam,Block panel,Block roof,Block stair,Block slab,Block rail,Block glass,Block lamp,Block accent){}
    private static final P[][] THEMES=new P[10][3];
    static {for(int id=0;id<10;id++)for(int variant=0;variant<3;variant++)THEMES[id][variant]=makePalette(id,variant);}
    private static P palette(int id,int v){return THEMES[id][Math.floorMod(v,3)];}
    private static P makePalette(int id,int v){
        return switch(id){
            case 0->new P(POLISHED_BLACKSTONE_BRICKS,CHISELED_POLISHED_BLACKSTONE,POLISHED_BASALT,DARK_OAK_LOG,RED_NETHER_BRICKS,NETHER_BRICKS,NETHER_BRICK_STAIRS,NETHER_BRICK_SLAB,NETHER_BRICK_FENCE,STAINED_GLASS.orange(),SHROOMLIGHT,GILDED_BLACKSTONE);
            case 1->new P(DEEPSLATE_BRICKS,CHISELED_DEEPSLATE,POLISHED_BASALT,DARK_OAK_LOG,DEEPSLATE_TILES,BLACKSTONE,POLISHED_BLACKSTONE_STAIRS,POLISHED_BLACKSTONE_SLAB,IRON_BARS,STAINED_GLASS.cyan(),SOUL_LANTERN,CRYING_OBSIDIAN);
            case 2->new P(STONE_BRICKS,CHISELED_STONE_BRICKS,STRIPPED_SPRUCE_LOG,DARK_OAK_LOG,v==1?PALE_OAK_PLANKS:SPRUCE_PLANKS,v==2?DARK_OAK_PLANKS:DEEPSLATE_TILES,v==2?DARK_OAK_STAIRS:DEEPSLATE_TILE_STAIRS,v==2?DARK_OAK_SLAB:DEEPSLATE_TILE_SLAB,SPRUCE_FENCE,GLASS,LANTERN,DYED_TERRACOTTA.red());
            case 3->new P(END_STONE_BRICKS,PURPUR_BLOCK,PURPUR_PILLAR,OBSIDIAN,CRYING_OBSIDIAN,PURPUR_BLOCK,PURPUR_STAIRS,PURPUR_SLAB,IRON_BARS,STAINED_GLASS.purple(),PEARLESCENT_FROGLIGHT,AMETHYST_BLOCK);
            case 4->new P(POLISHED_ANDESITE,CHISELED_STONE_BRICKS,CONCRETE.red(),DARK_OAK_LOG,STRIPPED_SPRUCE_LOG,v==1?DARK_PRISMARINE:DEEPSLATE_TILES,v==1?DARK_PRISMARINE_STAIRS:DEEPSLATE_TILE_STAIRS,v==1?DARK_PRISMARINE_SLAB:DEEPSLATE_TILE_SLAB,DARK_OAK_FENCE,STAINED_GLASS.cyan(),LANTERN,GOLD_BLOCK);
            case 5->new P(PRISMARINE_BRICKS,CHISELED_QUARTZ_BLOCK,STRIPPED_WARPED_STEM,STRIPPED_SPRUCE_LOG,QUARTZ_BRICKS,DARK_PRISMARINE,DARK_PRISMARINE_STAIRS,DARK_PRISMARINE_SLAB,WARPED_FENCE,STAINED_GLASS.cyan(),SEA_LANTERN,PRISMARINE_BRICKS);
            case 6->new P(SMOOTH_QUARTZ,CHISELED_QUARTZ_BLOCK,QUARTZ_PILLAR,QUARTZ_BRICKS,CALCITE,DYED_TERRACOTTA.red(),SMOOTH_QUARTZ_STAIRS,SMOOTH_QUARTZ_SLAB,QUARTZ_BLOCK,STAINED_GLASS.yellow(),OCHRE_FROGLIGHT,GOLD_BLOCK);
            case 7->new P(MOSSY_STONE_BRICKS,CHISELED_STONE_BRICKS,STRIPPED_JUNGLE_LOG,DARK_OAK_LOG,COARSE_DIRT,v==1?MUD_BRICKS:DARK_OAK_PLANKS,v==1?MUD_BRICK_STAIRS:DARK_OAK_STAIRS,v==1?MUD_BRICK_SLAB:DARK_OAK_SLAB,JUNGLE_FENCE,STAINED_GLASS.orange(),LANTERN,BONE_BLOCK);
            case 8->new P(MOSSY_STONE_BRICKS,CHISELED_STONE_BRICKS,STRIPPED_CHERRY_LOG,DARK_OAK_LOG,CHERRY_PLANKS,DARK_PRISMARINE,DARK_PRISMARINE_STAIRS,DARK_PRISMARINE_SLAB,CHERRY_FENCE,STAINED_GLASS.pink(),LANTERN,VERDANT_FROGLIGHT);
            default->new P(DARK_PRISMARINE,CHISELED_QUARTZ_BLOCK,C9.CROWN_BARK,POLISHED_BLACKSTONE,AMETHYST_BLOCK,PRISMARINE_BRICKS,DARK_PRISMARINE_STAIRS,DARK_PRISMARINE_SLAB,IRON_BARS,STAINED_GLASS.purple(),PEARLESCENT_FROGLIGHT,GOLD_BLOCK);
        };
    }
    private record C(C9Shrines.Column c,int u,int v,int turn,P p){
        int a(){return Math.abs(u);} int b(){return Math.abs(v);} int m(){return Math.max(a(),b());}
        C at(int du,int dv){return new C(c,u-du,v-dv,turn,p);}
        void put(int h,Block b){c.at(h,b);}
        void fill(int lo,int hi,Block b){c.fill(lo,hi,b);}
        void leaf(int h,Block b){c.leaf(h,b);}
        void state(int h,BlockState b){c.out.set(c.x,c.y+h,c.z,b);}
        Direction direction(int du,int dv){
            if(turn==4)return du>0?Direction.SOUTH:du<0?Direction.NORTH:dv>0?Direction.EAST:Direction.WEST;
            int dx=switch(turn){case 0->du;case 1->-dv;case 2->-du;default->dv;};
            int dz=switch(turn){case 0->dv;case 1->du;case 2->-dv;default->-du;};
            return dx>0?Direction.EAST:dx<0?Direction.WEST:dz>0?Direction.SOUTH:Direction.NORTH;
        }
        void stair(int h,Block b,int du,int dv){
            var s=b.defaultBlockState();
            if(s.hasProperty(BlockStateProperties.HORIZONTAL_FACING))s=s.setValue(BlockStateProperties.HORIZONTAL_FACING,direction(du,dv));
            state(h,s);
        }
        void slab(int h,Block b,boolean top){var s=b.defaultBlockState();if(s.hasProperty(BlockStateProperties.SLAB_TYPE))s=s.setValue(BlockStateProperties.SLAB_TYPE,top?SlabType.TOP:SlabType.BOTTOM);state(h,s);}
        void lamp(int h){put(h,p.lamp);}
        void railLine(int h,boolean alongU,boolean alongV){
            var s=p.rail.defaultBlockState();
            for(int sign:new int[]{-1,1}){
                if(alongU)s=connected(s,direction(sign,0));
                if(alongV)s=connected(s,direction(0,sign));
            }
            state(h,s);
        }
        private static BlockState connected(BlockState s,Direction d){
            var k=switch(d){case NORTH->BlockStateProperties.NORTH;case SOUTH->BlockStateProperties.SOUTH;case WEST->BlockStateProperties.WEST;default->BlockStateProperties.EAST;};
            return s.hasProperty(k)?s.setValue(k,true):s;
        }
        void pillar(int y,int h){
            put(y,p.trim);if(h>2)fill(y+1,y+h-2,p.pier);put(y+h-1,p.beam);put(y+h,p.trim);
        }
        void bracket(int y){put(y,p.beam);slab(y+1,p.slab,true);}
    }
    static void draw(C9Shrines.Column col,int id,int u,int v,int r,int tier,int style,int turn,boolean shrine){
        P p=palette(id,style);C c=new C(col,u,v,turn,p);
        int a=c.a(),b=c.b(),m=c.m();
        if(m>r)return;
        boolean path=a<=1||b<=1;
        // Bordered courts and laid paving, rather than flat monochrome platforms.
        if(m==r)c.put(0,p.trim);
        else if(m==r-1)c.put(0,p.base);
        else if(path)c.put(0,(a+b)%5==0?p.trim:id==2||id==7?SPRUCE_PLANKS:id==8?CHERRY_PLANKS:p.base);
        else c.put(0,((u+v)&3)==0?p.trim:floor(id));
        if(m==r&&a>1&&b>1){
            if((a+b)%(r>=15?8:6)==0||a==r&&b==r){c.put(1,p.trim);c.put(2,p.pier);c.lamp(3);}
            else if(r>=8)c.railLine(1,b==r,a==r);
        }
        if(tier==3&&!shrine&&r>=C9Blueprints.R&&C9Blueprints.has(id)){
            boolean placed=C9Blueprints.paint(col,id,u,v,turn);
            // No duplicate generated roof or vegetation over the imported architecture.
            if(!placed){
                // Terrain-fitted courts: axial approach, planted side lawns, stone trim,
                // sheltered seating. No empty 85x85 carpet of repeated chiseled tiles.
                if(a<=2||b<=2||m>=r-2)c.put(0,p.base);
                else if(id==2){c.put(0,(a+b)%7==0?MOSSY_COBBLESTONE:GRASS_BLOCK);if(a%9==2&&b%8==3)c.put(1,FERN);}
                else if(id==4){c.put(0,(a+b)%5==0?POLISHED_ANDESITE:SNOW_BLOCK);if(a%11==3&&b%9==4)c.put(1,AZALEA);}
                else {c.put(0,(a+b)%6==0?POLISHED_DIORITE:GRASS_BLOCK);if(a%10==3&&b%9==4)c.put(1,AZALEA);}
                if(m==r-4&&(a+b)%8==0&&a>2&&b>2){c.put(1,p.trim);c.lamp(2);}
                if(m==r-5&&a%11==0&&b%4==2)c.slab(1,p.slab,true);
            }
        }else if(tier==0&&!shrine){waystation(c,id,r,style);}
        else {
            int core=shrine?7:tier==1?6:tier==2?10:15;
            int height=tier+1;
            switch(id){
                case 0 -> forge(c,core,height);
                case 1 -> crypt(c,core,height);
                case 2 -> longhouse(c,core,Math.min(r-1,core+2),height);
                case 3 -> taixu(c,core,height);
                case 4 -> pagoda(c,core,tier>=3?3:2,style);
                case 5 -> harbor(c,core,height,style);
                case 6 -> olympus(c,core,Math.min(r-1,core+2),height);
                case 7 -> beast(c,core,height,style);
                case 8 -> grove(c,core,height,style);
                case 9 -> orrery(c,core,height);
            }
            if(!shrine&&tier>=2)compound(c,id,r,core,tier,style);
            // The path lights and approach are visible, not an obstacle to the entrance.
            if(a==1&&b>=core+1&&b<r&&b%4==0)c.put(0,C9Shrines.lamp(id));
        }
        // Both travel shrine and site audit rely on a safe central landing.
        if(a==0&&b==0){c.put(0,C9Shrines.lamp(id));c.fill(1,3,AIR);if(shrine)c.put(1,C9.SHRINE);}
    }
    private static Block floor(int id){return switch(id){
        case 0->POLISHED_BLACKSTONE;case 1->POLISHED_DEEPSLATE;case 2->SPRUCE_PLANKS;
        case 3->END_STONE_BRICKS;case 4->SMOOTH_STONE;case 5->PRISMARINE;
        case 6->QUARTZ_BRICKS;case 7->PACKED_MUD;case 8->MOSS_BLOCK;default->POLISHED_BLACKSTONE;
    };}
    private static void waystation(C c,int id,int r,int style){
        int a=c.a(),b=c.b();P p=c.p;
        switch(id){
            case 0->{if(a==3&&b<=2){c.pillar(1,5);if(b==2)c.put(1,BLAST_FURNACE);}if(a<=3&&b<=2)gableRoof(c,3,2,5,false);if(a==2&&c.v==2)c.put(1,ANVIL);}
            case 1->{if(a==3&&b==1)c.pillar(1,5);if(b==1&&a<=3){int h=7-a;c.fill(h,h+1,p.roof);if(a==0)c.lamp(h-1);}if(a==2&&b==3)c.put(1,SOUL_LANTERN);}
            case 2->{if(a==3&&b==2)c.pillar(1,4);if(a==3&&b<2)c.put(1,SPRUCE_STAIRS);gableRoof(c,3,3,4,true);if(a==2&&c.v==2)c.put(1,BARREL);}
            case 3->{if(a==3&&b<=1)spire(c,5+(3-b),1);if(b==3&&a<2)c.put(1,AMETHYST_BLOCK);if(a==1&&b==2)c.put(0,PURPUR_BLOCK);}
            case 4->{if(a==2&&b==2)c.pillar(1,4);hip(c,4,4,5,true);if(a==3&&c.v==1)c.put(1,SMITHING_TABLE);}
            case 5->{if(a==3&&b==2)c.pillar(1,4);hip(c,4,4,5,true);if(a==2&&b==3)c.put(1,BARREL);}
            case 6->{if(a==2&&b==2)c.pillar(1,5);if(a<=3&&b<=3){c.fill(6,7,p.trim);gableRoof(c,4,3,7,false);}if(a==2&&c.v==2)c.put(1,GILDED_BLACKSTONE);}
            case 7->{if(a==3&&b==2)c.pillar(1,4);gableRoof(c,4,3,5,true);if(a==2&&b==2)c.put(1,HAY_BLOCK);}
            case 8->{tree(c.at(3,2),5,2,style);if(a==2&&b==2)c.pillar(1,3);hip(c,3,3,4,true);if(a==3&&c.v==1)c.put(1,FLOWERING_AZALEA);}
            case 9->{if(a==3&&b<=1)spire(c,6+b,1);if(Math.abs(Math.hypot(c.u,c.v)-3)<.55)c.put(0,p.accent);if(b==3&&a==0)c.put(1,LODESTONE);}
        }
    }
    /** Curved hipped eaves: a shallow sweep at the edges, steep ridge, lifted corners. */
    private static void hip(C c,int ru,int rv,int base,boolean curved){
        int a=c.a(),b=c.b();if(a>ru||b>rv)return;P p=c.p;
        double k=Math.max(a/(double)ru,b/(double)rv);
        int rise=(int)Math.floor((curved?Math.pow(1-k,1.65):1-k)*(ru*.58+2));
        boolean outer=a==ru||b==rv,corner=a>=ru-1&&b>=rv-1;
        int y=base+rise+(curved&&corner?1:0);
        if(outer){c.put(y-1,p.beam);if(corner){c.put(y,p.roof);c.put(y+1,p.accent);}else c.slab(y,p.slab,true);}
        else {
            c.put(y,p.roof);
            if(a==0||b==0)c.slab(y+1,p.slab,false);
            if(a==ru-1||b==rv-1)c.stair(y,p.stair,a/ (double)ru>b/(double)rv?-Integer.signum(c.u):0,a/(double)ru<=b/(double)rv?-Integer.signum(c.v):0);
        }
        if((a==ru-1&&b%3==0)||(b==rv-1&&a%3==0)){c.bracket(y-2);if((a+b)%6==0)c.lamp(y-3);}
        if(a==0&&b==0){c.put(y+1,p.trim);c.put(y+2,p.accent);}
    }
    /** Stepped real stair roof with a slab ridge and exposed timber end trim. */
    private static void gableRoof(C c,int w,int l,int base,boolean steep){
        int a=c.a(),b=c.b();if(a>w||b>l)return;P p=c.p;
        int rise=steep?w-a:(w-a+1)/2;
        int h=base+rise;
        if(a==0){c.put(h,p.beam);c.slab(h+1,p.slab,false);}
        else if(b==l){c.put(h-1,p.beam);c.stair(h,p.stair,-Integer.signum(c.u),0);}
        else if(steep||(w-a)%2==0)c.stair(h,p.stair,-Integer.signum(c.u),0);
        else c.slab(h,p.slab,false);
        if(a>=w-1&&b%3==0){c.bracket(h-2);if(b%6==0)c.lamp(h-3);}
    }
    private static void longhouse(C c,int w,int l,int t){
        P p=c.p;int a=c.a(),b=c.b();if(a>w||b>l)return;int wall=4+t*2;
        int ww=w-2,ll=l-2;
        if(a<=ww&&b<=ll){
            if(a==ww||b==ll){
                c.put(1,p.base);
                boolean post=(a==ww&&b==ll)||(a==ww&&b%4==0)||(b==ll&&a%4==0&&a>1);
                boolean door=b==ll&&a<=1;
                if(post)c.pillar(1,wall-1);
                else if(!door){
                    c.fill(2,wall-2,p.panel);
                    if((a==ww&&b%4==2)||(b==ll&&a>=3&&a%4==2)){c.put(2,p.trim);c.fill(3,4,p.glass);c.slab(5,p.slab,true);}
                    c.put(wall-1,p.beam);
                    if(wall>=9){c.put(5,p.beam);if(!post&&((a==ww&&b%4==2)||(b==ll&&a%4==2))){c.fill(6,7,p.glass);c.put(8,p.trim);}}
                }else c.put(wall-1,p.beam);
                if(b==ll){
                    int roof=wall+w-a;
                    c.fill(wall,roof-2,p.panel);
                    c.put(wall,p.beam);
                    for(int y=wall+4;y<roof-1;y+=4)c.put(y,p.beam);
                    if(a==0){c.fill(wall+1,roof-2,p.accent);c.lamp(wall+1);}
                    else if(a==1||a%4==0)c.fill(wall+1,roof-3,p.beam);
                    else if(a%4==2&&roof>wall+6){c.put(wall+2,p.trim);c.fill(wall+3,wall+5,p.glass);c.put(wall+6,p.beam);}
                    if(a==2&&roof>wall+8)c.fill(wall+6,wall+8,p.glass);
                }
            }
            if(a==ww-1&&b%4==2){c.put(1,c.v<0?BARREL:BOOKSHELF);c.put(2,OAK_TRAPDOOR);}
            if(b==ll-1&&a==2){c.put(1,CRAFTING_TABLE);c.lamp(2);}
            if(a==ww-2&&b==ll-2){c.put(1,p.pier);c.lamp(2);}
        }
        if(a==w-1&&b%4==0)c.pillar(1,wall-1);
        if(b==l-1&&a>1&&a%4==0){c.slab(2,p.slab,true);c.put(1,p.trim);c.bracket(wall-2);}
        if(a==0&&b==l){c.put(wall+w+1,p.beam);c.stair(wall+w+2,p.stair,0,-Integer.signum(c.v));}
        if(a==3&&b<=ll-2&&b%5==0){c.put(1,p.panel);c.slab(2,p.slab,true);}
        if(a==4&&b<=ll-2&&b%5==0)c.stair(1,p.stair,-Integer.signum(c.u),0);
        gableRoof(c,w,l,wall,true);
    }
    private static void pagoda(C c,int r,int levels,int style){
        P p=c.p;int a=c.a(),b=c.b();if(a>r||b>r)return;
        int step=r>=12?3:2,storey=r>=12?7:5;
        for(int j=0;j<levels;j++){
            int span=Math.max(4,r-step*j),edge=span-2,base=j*storey;
            if(c.m()>span)continue;
            if(j>0&&c.m()<=edge&&c.m()>=2)c.put(base,p.panel);
            if(c.m()==edge){
                boolean post=(a==edge&&b==edge)||(a==edge&&b%3==0)||(b==edge&&a%3==0&&a>1);
                if(post)c.pillar(base+1,storey-1);
                else if(a>1&&b>1){
                    c.fill(base+1,base+2,p.panel);c.fill(base+3,base+storey-2,p.glass);
                    c.put(base+storey-1,p.beam);
                }else c.put(base+storey-1,p.beam);
                if(j>0&&a>1&&b>1)c.put(base+1,p.rail);
            }
            if(c.m()==edge+1&&a>1&&b>1){c.slab(base,p.slab,true);if(j>0)c.put(base+1,p.rail);}
            hip(c,span,span,base+storey,true);
            if((a==edge&&b%3==1)||(b==edge&&a%3==1)){c.put(base+storey-1,p.accent);c.lamp(base+storey-2);}
        }
        if(a==0&&b==0){int h=(levels-1)*storey+(int)Math.floor(Math.max(4,r-step*(levels-1))*.58+2)+storey;c.fill(h+2,h+5,p.accent);c.put(h+6,p.trim);}
        if(a==r-2&&b==r-2){c.put(1,p.trim);c.lamp(2);}
    }
    /** Columned marble hall with fluted pilasters, layered entablature and recessed pediment. */
    private static void olympus(C c,int w,int l,int t){
        P p=c.p;int a=c.a(),b=c.b();if(a>w||b>l)return;
        int h=6+t*2,ww=w-2,ll=l-2,spacing=w>=13?4:3;
        boolean side=a==ww&&Math.floorMod(c.v+ll,spacing)==0;
        boolean end=b==ll&&a>1&&Math.floorMod(c.u+ww,spacing)==0;
        if(side||end){c.fill(1,2,p.trim);c.fill(3,h-2,p.pier);c.put(h-1,p.trim);c.put(h,p.accent);}
        if((a==ww+1&&Math.floorMod(c.v+ll,spacing)==0)||(b==ll+1&&a>1&&Math.floorMod(c.u+ww,spacing)==0)){
            c.slab(1,SMOOTH_QUARTZ_SLAB,false);c.slab(h,SMOOTH_QUARTZ_SLAB,true);
        }
        if(a<=ww+1&&b<=ll+1){c.put(h+1,p.beam);if(a==ww+1||b==ll+1){c.put(h+2,(a+b)%3==0?p.accent:p.trim);c.slab(h+3,SMOOTH_QUARTZ_SLAB,true);}}
        int top=h+4+(w-a)/2;
        if(b>=ll&&b<=l){
            if(a<=w-1)c.fill(h+3,top-1,p.panel);
            if(b==l){
                if(a==0||a==2||a==4){int relief=top-2-(a%3);if(relief>h+3)c.put(relief,p.accent);}
                if(a==1)c.put(h+4,p.trim);
            }
        }
        c.put(top,p.roof);
        if(a==w||b==l)c.stair(top,SMOOTH_QUARTZ_STAIRS,a==w?-Integer.signum(c.u):0,a==w?0:-Integer.signum(c.v));
        else if((w-a)%2==0&&a>0)c.stair(top,BRICK_STAIRS,-Integer.signum(c.u),0);
        else c.slab(top,BRICK_SLAB,true);
        if(a==0){c.put(top,p.trim);c.slab(top+1,SMOOTH_QUARTZ_SLAB,false);}
        if(b==l&&a>1&&a<w-1){c.put(h+3,p.trim);if(a%2==0)c.put(h+4,DYED_TERRACOTTA.blue());}
        if((a==ww+1&&Math.floorMod(c.v+ll,spacing)==0)||(b==ll+1&&a>1&&Math.floorMod(c.u+ww,spacing)==0)){
            c.put(1,p.trim);c.slab(2,SMOOTH_QUARTZ_SLAB,false);c.stair(h-1,SMOOTH_QUARTZ_STAIRS,a>=b?-Integer.signum(c.u):0,a>=b?0:-Integer.signum(c.v));c.put(h,p.trim);
        }
        if(a==ww-1&&b%spacing==0&&b<ll){c.put(1,p.trim);c.slab(2,SMOOTH_QUARTZ_SLAB,false);c.put(h,p.trim);}
        if(b==ll-2&&a<=2&&a>0){c.put(1,p.base);c.put(2,p.trim);c.put(3,p.pier);c.put(4,p.accent);}
        if(c.v==ll-3&&a<=ww-3&&a>=4){c.put(1,p.base);c.slab(2,SMOOTH_QUARTZ_SLAB,true);}
        if(a==ww-2&&b==ll-2){c.put(1,p.trim);c.put(2,p.pier);c.lamp(3);}
        if(a<ww-2&&b==ll-1&&a>2&&a%3==0)c.put(1,p.trim);
        if(a==ww-3&&c.v==ll-3)c.put(1,LECTERN);
    }
    private static void forge(C c,int r,int t){
        if(c.m()>r)return;P p=c.p;int a=c.a(),b=c.b();
        longhouse(c,r,Math.max(4,r-1),t);
        // Twin tapered smelter chimneys, with copper bands, stepped crowns and hot cores.
        C left=c.at(-r+3,r-3),right=c.at(r-3,r-3);
        chimney(left,12+3*t);chimney(right,9+3*t);
        if(a==r-3&&b<r-4&&b%3==0)c.put(1,BLAST_FURNACE);
        if(a==2&&c.v==r-4)c.put(1,ANVIL);
        if(a==r-2&&b==r-2){c.put(2,IRON_BARS);c.put(3,p.accent);}
        if(a==1&&b<=r-4&&b%3==0)c.put(0,MAGMA_BLOCK);
    }
    private static void chimney(C c,int h){
        if(c.m()>2)return;P p=c.p;
        if(c.m()==2){c.fill(1,h-4,p.base);for(int y=4;y<h-4;y+=4)c.put(y,p.accent);}
        if(c.m()==1){c.fill(h-5,h-1,p.pier);c.put(h,p.trim);}
        if(c.m()==0){c.fill(1,h-1,AIR);c.put(h,SHROOMLIGHT);}
        if(c.m()==2)c.slab(h-3,p.slab,true);
    }
    private static void crypt(C c,int r,int t){
        if(c.m()>r)return;P p=c.p;int a=c.a(),b=c.b(),h=7+t*2,wall=r-2;
        if(a==wall||b==wall){
            boolean gate=b==wall&&a<=2;
            if(!gate){c.fill(1,h,p.panel);c.fill(1,2,p.base);if((a==wall&&b%4==2)||(b==wall&&a%4==2)){c.fill(3,h-2,p.glass);c.put(h-1,p.trim);}}
            else {int arch=h+a/2;c.fill(arch,h+1,p.trim);}
            if((a==wall&&b%4==0)||(b==wall&&a%4==0&&a>1))c.pillar(1,h+1);
        }
        if(a==wall+1&&b%4==0&&b<wall){c.fill(1,h-3,p.pier);c.stair(h-2,p.stair,-Integer.signum(c.u),0);c.put(h-1,p.trim);}
        if(b%4==0&&b<wall&&a<=wall){int arch=h+3-a*a/Math.max(2,wall);if(arch>2){c.fill(arch-1,arch,p.trim);if(a==0)c.lamp(arch-2);}}
        gableRoof(c,r,r,h+3,true);
        for(int du:new int[]{-wall,wall})for(int dv:new int[]{-wall,wall}){C sub=c.at(du,dv);if(sub.m()<=1)spire(sub,h+8,1);}
        if(a==wall-2&&b%4==2){c.put(1,p.base);c.put(2,SOUL_LANTERN);}
        if(c.v==wall-2&&a==2){c.put(1,p.accent);c.put(2,BONE_BLOCK);}
    }
    private static void spire(C c,int h,int radius){
        int a=c.a(),b=c.b();if(c.m()>radius+1)return;P p=c.p;
        if(c.m()<=radius){c.fill(1,h-3,p.pier);if(c.m()==radius){for(int y=3;y<h-3;y+=5)c.put(y,p.trim);}else c.fill(h-4,h-2,p.accent);}
        if(c.m()==radius+1){c.put(1,p.base);c.stair(2,p.stair,a>=b?-Integer.signum(c.u):0,a>=b?0:-Integer.signum(c.v));}
        if(c.m()<=radius)c.put(h-2,p.trim);
        if(c.m()<=Math.max(0,radius-1))c.fill(h-1,h+1,p.roof);
        if(a==0&&b==0){c.put(h+2,p.accent);c.lamp(h+3);}
    }
    private static void taixu(C c,int r,int t){
        if(c.m()>r)return;P p=c.p;int a=c.a(),b=c.b(),h=8+3*t;
        double d=Math.hypot(c.u,c.v);
        if(Math.abs(d-r+2)<.75)c.put(0,p.accent);
        if(a<=r-2&&b==1){
            double rr=r-2;int mid=h;
            for(int y=Math.max(1,mid-(int)rr);y<=mid+rr+1;y++){
                double ring=Math.hypot(c.u,y-mid);
                if(ring>=rr-1.7&&ring<=rr+.25)c.put(y,(a+y)%4==0?p.accent:p.trim);
                if(ring>=rr-.7&&ring<=rr+.25)c.put(y,p.beam);
            }
        }
        int q=r-3;
        for(int du:new int[]{-q,q})for(int dv:new int[]{-q,q}){C sub=c.at(du,dv);if(sub.m()<=2)spire(sub,h+6+(du==dv?3:0),1);}
        if(a==r-3&&b==0)c.pillar(1,h-1);
        if(b==r-3&&a<=r-3&&a>=2){c.fill(2,3,p.trim);if(a%3==0)c.lamp(4);}
        if(a==2&&b==r-4){c.put(1,END_ROD);c.put(2,p.accent);}
    }
    private static void harbor(C c,int r,int t,int style){
        if(c.m()>r)return;P p=c.p;int a=c.a(),b=c.b();
        if(a<=1||b<=1)c.put(0,SPRUCE_PLANKS);
        else if(a>=r-2||b>=r-2)c.put(0,STRIPPED_SPRUCE_LOG);
        // Off-axis beacon and multi-tier ocean pavilion joined by the central pier.
        int shift=Math.max(2,r/2);
        C tower=c.at(shift,shift-1);
        lighthouse(tower,Math.max(2,r/4),8+t*3);
        C hall=c.at(-shift,0);
        int size=Math.max(3,r/2);
        if(hall.m()<=size){int q=size-1;if(hall.a()==q&&hall.b()==q)hall.pillar(1,5+t);if(hall.a()==q&&hall.b()%3==0)hall.pillar(1,5+t);hip(hall,size,size,5+t,true);}
        if(a==r-1&&b%3==0){c.put(1,p.beam);c.put(2,p.rail);c.lamp(3);}
        if(a==2&&c.v==r-2)c.put(1,BARREL);
        if(a==3&&c.v==r-2)c.put(1,CARTOGRAPHY_TABLE);
        if(a==r-3&&c.v==-r+2)c.put(1,COMPOSTER);
    }
    private static void lighthouse(C c,int rad,int h){
        int a=c.a(),b=c.b(),q=a*a+b*b;P p=c.p;
        if(c.m()>rad+1||q>(rad+1)*(rad+1)+1)return;
        int outer=rad*rad;
        if(q<=outer+rad)c.put(1,p.trim);
        for(int y=2;y<=h-2;y++){
            int radius=y>=h/2?Math.max(2,rad-1):rad;
            int max=radius*radius+radius,inner=Math.max(0,radius-2)*Math.max(0,radius-2);
            if(q>max||q<=inner)continue;
            boolean entry=c.v<0&&a==0&&y<=4;
            if(entry)continue;
            boolean slit=(a==0||b==0)&&y%6>=3&&y%6<=4;
            c.put(y,slit?p.glass:y%6==0?p.trim:p.base);
        }
        if(q<=outer+rad)c.put(h-1,p.trim);
        if(q<=outer+rad)c.put(h,p.beam);
        if(q>=outer-1&&q<=outer+rad&&(a+b)%2==0)c.put(h+1,p.rail);
        int lantern=Math.max(2,rad-1),sq=lantern*lantern;
        if(q<=sq+lantern&&q>=Math.max(1,(lantern-1)*(lantern-1))){
            c.fill(h+1,h+4,(a==0||b==0)?p.pier:p.glass);
        }
        if(q<=1)c.fill(h+2,h+3,SEA_LANTERN);
        if(q<=outer+rad)c.put(h+5,p.trim);
        if(q<=outer)c.put(h+6,p.roof);
        if(q<=sq)c.put(h+7,p.roof);
        if(q<=Math.max(1,(lantern-1)*(lantern-1)))c.put(h+8,p.trim);
        if(q==0){c.put(h+9,p.accent);c.lamp(h+10);}
    }
    private static void beast(C c,int r,int t,int style){
        if(c.m()>r)return;P p=c.p;int a=c.a(),b=c.b();
        if(a==r-1&&b>1){c.fill(1,2,p.base);if(b%3==0)c.pillar(2,4);else c.put(3,p.rail);}
        if(b==r-1&&a>1){c.fill(1,2,p.base);if(a%3==0)c.pillar(2,4);else c.put(3,p.rail);}
        C cabin=c.at(-r/2,1);int w=Math.max(3,r/2-1);longhouse(cabin,w,Math.max(3,r-3),Math.max(1,t-1));
        C trophy=c.at(r/2,r/3);if(trophy.m()<3){if(trophy.a()==2&&trophy.b()==2){trophy.pillar(1,5);trophy.put(7,p.accent);}hip(trophy,3,3,7,false);}
        if(b==r-2&&a<=2){int h=7+(2-a)*2;if(a==2)c.fill(1,h,BONE_BLOCK);else c.put(h,BONE_BLOCK);}
        if(a==2&&b==r-3)c.put(1,HAY_BLOCK);
    }
    private static void grove(C c,int r,int t,int style){
        if(c.m()>r)return;P p=c.p;int a=c.a(),b=c.b(),q=Math.max(3,r-3);
        // Central curved roof over the meditation court and organically lobed cherry trees.
        int roof=Math.max(3,r/2);
        if(a==roof-1&&b==roof-1)c.pillar(1,5+t);
        if(c.m()<=roof+1)hip(c,roof+1,roof+1,5+t,true);
        for(int du:new int[]{-q,q})for(int dv:new int[]{-q,q}){C sub=c.at(du,dv);tree(sub,5+2*t+(du==dv?2:0),Math.min(4,Math.max(2,r/3)),style+(du==dv?1:0));}
        if(a>=2&&b>=2&&a<r-1&&b<r-1&&c.m()>roof&&((a+b)%3==0))c.put(0,MOSS_BLOCK);
        if(a==2&&b>=roof+1)c.put(1,FLOWERING_AZALEA);
        if(a==r-2&&b==1){c.put(1,p.trim);c.lamp(2);}
    }
    private static void tree(C c,int h,int rad,int style){
        if(c.m()>rad+1)return;
        int x=c.u,z=c.v;int bend=(style&1)==0?1:-1;
        if(x==0&&z==0)c.fill(1,h-2,CHERRY_LOG);
        if(x==bend&&z==0)c.fill(h-5,h+1,CHERRY_LOG);
        if(x==bend*2&&z==0)c.fill(h-2,h,CHERRY_LOG);
        if(z==1&&x==0)c.fill(h-4,h,CHERRY_LOG);
        if(z==2&&x==0)c.fill(h-1,h+1,CHERRY_LOG);
        if(x==-bend&&z==-1)c.fill(h-3,h-1,CHERRY_LOG);
        for(int j=-rad;j<=rad;j++){
            double d1=(x-bend)*(x-bend)+z*z+j*j*1.30;
            double d2=x*x+(z-1)*(z-1)+(j+1)*(j+1)*1.45;
            double d3=(x+bend)*(x+bend)+(z+1)*(z+1)+(j-1)*(j-1)*1.6;
            double lobed=Math.min(d1,Math.min(d2,d3));
            if(lobed<=rad*rad-((x+z+j+style)&1)*1.2&&!(x==0&&z==0&&j<0))c.leaf(h+j,(x+z+j+style)%7==0?FLOWERING_AZALEA_LEAVES:CHERRY_LEAVES);
        }
        if(x==bend&&z==0)c.put(h-2,VERDANT_FROGLIGHT);
    }
    private static void orrery(C c,int r,int t){
        if(c.m()>r)return;P p=c.p;int a=c.a(),b=c.b(),rr=r-2,h=8+2*t;
        double ground=Math.hypot(c.u,c.v);
        if(Math.abs(ground-rr)<.85||a==b)c.put(0,p.accent);
        if(a==rr&&b==rr)c.pillar(1,h+3);
        if(a<=rr&&b<=rr){
            // Two intersecting armillary rings and a faceted, hollow celestial core.
            for(int y=4;y<=h+rr+2;y++){
                double dy=y-h;
                double r1=Math.hypot(c.u,dy-.45*c.v),r2=Math.hypot(c.v,dy+.35*c.u);
                if(Math.abs(r1-rr)<.9&&Math.abs(c.v)<=1||Math.abs(r2-rr)<.85&&Math.abs(c.u)<=1)c.put(y,(a+b+y)%4==0?p.trim:p.accent);
                double d=Math.sqrt(a*a+b*b+dy*dy);
                if(d>=2.3&&d<=3.65)c.put(y,(a+b+y)%4==0?AMETHYST_BLOCK:p.glass);
                if(d<1.1)c.lamp(y);
            }
        }
        if(a==rr-1&&b>=rr-1){c.put(1,p.trim);c.lamp(2);}
        if(a==2&&c.v==rr-2)c.put(1,LODESTONE);
    }
    private static void compound(C c,int id,int r,int core,int tier,int style){
        int a=c.a(),b=c.b();
        if(c.m()<=core+1||a<=2||b<=2)return;
        P p=c.p;
        // Large and great sites have a court, smaller asymmetrical service wings,
        // perimeter colonnades and gardens. Never duplicate the main sanctuary.
        int q=core+(r-core)/2+1,small=Math.max(2,(r-core-2)/2);
        if(c.m()==r-2&&(a+b)%4==0){c.put(1,p.trim);c.put(2,p.pier);c.lamp(3);}
        for(int du:new int[]{-q,q})for(int dv:new int[]{-q,q}){
            C sub=c.at(du,dv);
            if(sub.m()>small)continue;
            boolean back=dv>0,variant=(du>0)==((style&1)==0);
            if(id==1||id==3||id==9){if(sub.m()<=2)spire(sub,7+tier*3+(back?3:0),1);else if(sub.m()==small)sub.put(0,p.accent);}
            else if(id==8||(id==7&&back)){tree(sub,6+tier,Math.max(2,small),style);if(sub.m()==small)sub.put(0,MOSS_BLOCK);}
            else if(id==4||id==5){if(sub.a()==small-1&&sub.b()==small-1)sub.pillar(1,4+tier);hip(sub,small,small,4+tier,true);}
            else if(id==6){if(sub.a()==small-1&&sub.b()==small-1)sub.pillar(1,5+tier);if(!variant)hip(sub,small,small,6+tier,false);else if(sub.m()<=1){sub.put(1,p.trim);sub.lamp(2);}}
            else if(variant&&back){if(sub.m()==small-1)sub.put(0,p.base);if(sub.a()==0&&sub.b()==0)sub.put(1,COMPOSTER);else if(sub.m()<small-1)sub.put(0,id==0?MAGMA_BLOCK:MOSS_BLOCK);}
            else if(small>=3)longhouse(sub,small,small,1);
            else {if(sub.m()==1)sub.pillar(1,3);hip(sub,small,small,4,false);}
        }
    }
}

