package com.everterra.next.c9;

import net.minecraft.world.level.block.Block;
import static net.minecraft.world.level.block.Blocks.*;

/** Ten original native-block architectural concepts built on the living bough.
 * Renders a column only. Doors and passages remain physical, not particles. */
final class C9AnnexArchitecture {
    private static void put(C9DungeonBlocks.Sink s,int x,int y,int z,Block b){s.set(x,y,z,b.defaultBlockState());}
    private static void span(C9DungeonBlocks.Sink s,int x,int z,int lo,int hi,Block b){for(int y=lo;y<=hi;y++)put(s,x,y,z,b);}
    static boolean deck(int id,int u,int v){
        int a=Math.abs(u),b=Math.abs(v);
        if(a>19||b>19)return false;
        if(a<=3)return true; // central route to bridge
        return switch(id){
            case 0,6 -> a+b<=30; // shaped stone octagon
            case 1,5 -> a*a+b*b<=380; // crypt and island-like beacon
            case 2,4 -> a+b<=34; // eaves / timber plots
            case 3,9 -> a+b<=31&&!(a==19&&b>9);
            case 7 -> a*a+Math.round(b*b*.83)<=378; // oval fossil enclosure
            default -> a*a+b*b<=390; // garden court
        };
    }
    static boolean rim(int id,int u,int v){return deck(id,u,v)&&(!deck(id,u+1,v)||!deck(id,u-1,v)||!deck(id,u,v+1)||!deck(id,u,v-1));}
    static Block ground(int id,int u,int v){
        int a=Math.abs(u),b=Math.abs(v),q=u*u+v*v;
        if(a<=3){return switch(id){case 0->POLISHED_BLACKSTONE;case 1->CHISELED_DEEPSLATE;case 2->SPRUCE_PLANKS;case 3->PURPUR_BLOCK;case 4->POLISHED_ANDESITE;case 5->PRISMARINE_BRICKS;case 6->SMOOTH_QUARTZ;case 7->POLISHED_TUFF;case 8->MOSSY_STONE_BRICKS;default->POLISHED_BLACKSTONE_BRICKS;};}
        return switch(id){
            case 0->(a+b)%5==0?POLISHED_BASALT:BLACKSTONE;
            case 1->a%5==0||b%5==0?CHISELED_DEEPSLATE:DEEPSLATE_TILES;
            case 2->a%5==0?STRIPPED_SPRUCE_LOG:SPRUCE_PLANKS;
            case 3->Math.abs(q-113)<=16||Math.abs(q-250)<=18?PURPUR_BLOCK:END_STONE_BRICKS;
            case 4->a%4==0?CHISELED_TUFF:POLISHED_ANDESITE;
            case 5->Math.abs(q-116)<=15?SEA_LANTERN:Math.abs(q-260)<=15?PRISMARINE_BRICKS:DARK_PRISMARINE;
            case 6->a%5==0||b%5==0?CHISELED_QUARTZ_BLOCK:SMOOTH_QUARTZ;
            case 7->Math.floorMod(u*11+v*13,7)<2?COARSE_DIRT:Math.abs(q-170)<22?MOSSY_COBBLESTONE:TUFF_BRICKS;
            case 8->{
                int bend=(int)Math.round(2*Math.sin(v*.31));
                yield Math.abs(a-6-bend)<2?MOSSY_COBBLESTONE:Math.floorMod(u*7+v*11,17)<3?PODZOL:MOSS_BLOCK;
            }
            default->Math.abs(q-130)<13||Math.abs(q-300)<17?CHISELED_POLISHED_BLACKSTONE:POLISHED_BLACKSTONE_BRICKS;
        };
    }
    /** Root trusses below the platform, open web instead of solid rectangular mass. */
    static void root(C9DungeonBlocks.Sink out,C9BranchExpedition.Site e,int x,int z){
        int u=e.u(x),v=e.v(z),a=Math.abs(u),b=Math.abs(v),y=e.top();
        Block bark=e.realm()==0?C9.ROOT_BARK:e.realm()==9?C9.CROWN_BARK:C9.BARK;
        if(e.bridge(x,z)){
            int d=(z-e.anchorZ())*e.side(),q=Math.abs(x-e.anchorX());
            if(q<=2){
                int lower=y-5-Math.min(10,d/4);
                span(out,x,z,lower,y-3,bark);
                if(q==0&&d%5==0)put(out,x,lower-1,z,C9.SAPWOOD);
            }return;
        }
        if(!e.footprint(x,z)||!deck(e.realm(),u,v))return;
        // Central tapered rib and arching transverse supports: carve the dungeon
        // later through the shared shell, preserving all marked air volumes.
        if(a<=3&&b<=18){
            int low=y-15-(18-b)/5,high=y-9+(18-b)/8;
            span(out,x,z,low,high,bark);
            if(a==0&&v%5==0)put(out,x,low-1,z,C9.SAPWOOD);
        }
        if(Math.abs(Math.floorMod(v+3,9)-3)<=1&&a<=16){
            int low=y-15+a/2,high=low+4+Math.max(0,(a-8)/2);
            span(out,x,z,low,high,bark);
            if(a>=13)span(out,x,z,high+1,y-1,bark);
        }
        if(rim(e.realm(),u,v)&&(u+v)%5==0)span(out,x,z,y-5,y-1,bark);
    }
    private static void pool(C9DungeonBlocks.Sink out,int x,int z,int y,int du,int dv,int r,Block rim,Block fluid){
        int m=Math.max(Math.abs(du),Math.abs(dv));if(m>r)return;
        put(out,x,y,z,rim);
        if(m==r){put(out,x,y+1,z,rim);if((du+dv)%3==0)put(out,x,y+2,z,rim);}
        else put(out,x,y+1,z,fluid);
    }
    static void draw(C9DungeonBlocks.Sink out,C9BranchExpedition.Site e,int x,int z){
        int id=e.realm(),y=e.top(),u=e.u(x),v=e.v(z),a=Math.abs(u),b=Math.abs(v);
        if(!deck(id,u,v)||e.plan().entrance(u,v))return;
        if(v<-8&&a<=4)return; // three-wide descent and arch
        switch(id){
            case 0->{ // basalt foundry, twin chimney drums and contained magma cistern
                int m=Math.max(Math.abs(a-10),Math.abs(v-1));
                if(m<=4){
                    put(out,x,y,z,POLISHED_BLACKSTONE_BRICKS);
                    if(m==4){span(out,x,z,y+1,y+5,POLISHED_BASALT);put(out,x,y+6,z,CHISELED_POLISHED_BLACKSTONE);}
                    if(m==3)span(out,x,z,y+5,y+6,POLISHED_BLACKSTONE_BRICKS);
                    if(m<=2){if(m==2)span(out,x,z,y+6,y+10,BLACKSTONE);put(out,x,y+10,z,POLISHED_BLACKSTONE_BRICKS);}
                    if(m==2&&v==1){span(out,x,z,y+1,y+2,POLISHED_BASALT);put(out,x,y+3,z,SHROOMLIGHT);span(out,x,z,y+4,y+5,POLISHED_BASALT);}
                    if(m==1&&v==1)put(out,x,y+1,z,BLAST_FURNACE);
                }
                if(v>=7)pool(out,x,z,y,u,v-11,4,POLISHED_BLACKSTONE_BRICKS,LAVA);
            }
            case 1->{ // corbelled burial chapel; side grave terraces
                if(a<=9&&v>=4&&v<=15){
                    boolean wall=a==9||v==15||v==4;
                    boolean door=v==4&&a<=2;
                    if(wall&&!door){span(out,x,z,y+1,y+5,DEEPSLATE_BRICKS);
                        if(a==9&&v%4==0||v==15&&a%4==0)span(out,x,z,y+1,y+6,BONE_BLOCK);
                        if(a==9&&v%4==2)put(out,x,y+3,z,STAINED_GLASS.cyan());}
                    int h=6+(9-a)/3;
                    span(out,x,z,y+h-1,y+h,DEEPSLATE_TILES);
                    if(a==0&&v==10)put(out,x,y+h+1,z,SOUL_LANTERN);
                    if(v==4&&a<=3)put(out,x,y+5,z,CHISELED_DEEPSLATE);
                    if(a==0&&v==12){put(out,x,y+1,z,CHISELED_POLISHED_BLACKSTONE);put(out,x,y+2,z,C9Materials.SKY[id]);}
                }
                // Deep entrance portico, ribbed stone jambs and cyan lintel.
                if(v==2&&(a==3||a==7)){
                    put(out,x,y+1,z,CHISELED_POLISHED_BLACKSTONE);
                    span(out,x,z,y+2,y+6,BONE_BLOCK);put(out,x,y+7,z,DEEPSLATE_BRICKS);
                }
                if(v>=2&&v<=4&&a<=7){
                    put(out,x,y+7,z,DEEPSLATE_TILES);
                    if(a<=4)put(out,x,y+8,z,POLISHED_BLACKSTONE_BRICKS);
                    if(v==2&&a<=2)put(out,x,y+9,z,C9Materials.FRIEZE[id]);
                }
                // Sunken soul lights trace the procession to the crypt.
                if(a==2&&v>=-10&&v<=4)put(out,x,y,z,v%3==0?SEA_LANTERN:WARPED_HYPHAE);
                if(a==4&&(v==-8||v==-2||v==9)){
                    put(out,x,y+1,z,CHISELED_DEEPSLATE);put(out,x,y+2,z,SOUL_LANTERN);
                }
                if(a==6&&v>=-10&&v<=-1){
                    put(out,x,y+1,z,DEEPSLATE_TILE_SLAB);
                    if(v%4==0)span(out,x,z,y+1,y+2,CHISELED_POLISHED_BLACKSTONE);
                }
                if(a>=10&&a<=14&&b<=10){
                    int row=Math.floorMod(v+(u>0?1:0),5);
                    if(row==0||row==1){
                        put(out,x,y+1,z,row==1?DEEPSLATE_BRICK_SLAB:DEEPSLATE_BRICKS);
                        if(a==14&&row==0){span(out,x,z,y+2,y+3,BONE_BLOCK);put(out,x,y+4,z,SOUL_LANTERN);}
                    }
                }
                if(v==3&&a==3)put(out,x,y+6,z,SEA_LANTERN);
                if(v>=6&&v<=13&&a==6){
                    put(out,x,y+1,z,DEEPSLATE_BRICK_SLAB);
                    if(v%4==1){put(out,x,y+1,z,CHISELED_DEEPSLATE);put(out,x,y+2,z,SOUL_LANTERN);}
                }
                // An off-centre ossuary rising through the chapel roof. The open belfry
                // is visible from the bridge, between the bone mullions.
                int tx=Math.abs(u+6),tz=Math.abs(v-11),ring=Math.max(tx,tz);
                if(ring<=2){
                    if(ring==2){
                        span(out,x,z,y+6,y+10,tx==tz?BONE_BLOCK:DEEPSLATE_BRICKS);
                        if(tx==tz)span(out,x,z,y+11,y+14,POLISHED_BLACKSTONE);
                        else if(tx+tz==2)put(out,x,y+9,z,STAINED_GLASS.cyan());
                    }
                    if(ring==0){
                        span(out,x,z,y+10,y+13,SEA_LANTERN);
                        span(out,x,z,y+14,y+16,CHISELED_DEEPSLATE);
                    }
                    int roof=15+2*(2-ring);
                    span(out,x,z,y+roof-2,y+roof,ring==0?WARPED_HYPHAE:DEEPSLATE_TILES);
                    if(ring==0)put(out,x,y+20,z,SOUL_LANTERN);
                }
                if(a==8&&v==-6){
                    put(out,x,y+1,z,CHISELED_POLISHED_BLACKSTONE);
                    put(out,x,y+2,z,SOUL_CAMPFIRE);
                }

            }
            case 3->{ // solid framed echo portal observation monument
                // Unequal geodes shed crystal shards in the two resonance gardens.
                int shard=Math.abs(a-10)+Math.abs(v+(u<0?6:9));
                if(shard<=4){
                    put(out,x,y,z,shard==4?CALCITE:OBSIDIAN);
                    int spire=Math.floorMod(31*u+13*v,7);
                    if(shard<=1||shard<=3&&spire<=2){
                        int height=shard==0?(u<0?10:7):1+spire%4;
                        span(out,x,z,y+1,y+height,shard==0?CRYING_OBSIDIAN:AMETHYST_BLOCK);
                        put(out,x,y+height+1,z,shard==0?C9Materials.SKY[id]:AMETHYST_CLUSTER);
                    }
                }
                if(a<=9&&Math.abs(v-9)<=1){
                    for(int j=1;j<=19;j++){
                        int d=(int)Math.round(Math.hypot(u,j-10));
                        if(d>=7&&d<=9)put(out,x,y+j,z,d==7?AMETHYST_BLOCK:d==9?OBSIDIAN:PURPUR_BLOCK);
                    }
                    if(a>=7&&a<=9)span(out,x,z,y+1,y+9,PURPUR_PILLAR);
                }
                if(a>=8&&a<=12&&v%5==1&&v<5){span(out,x,z,y+1,y+3,PURPUR_PILLAR);put(out,x,y+4,z,C9Materials.SKY[id]);}
            }
            case 5->{ // Tapered navigable prismarine beacon, not a rectangular tower
                int dx=u,dz=v-9,q=dx*dx+dz*dz;
                // Circular wall, alternating native brick/metal courses and glazed openings.
                for(int j=1;j<=11;j++){
                    int r=j<7?4:3,inner=r-1;
                    // Connect the window strips at the four cardinal points.
                    boolean shell=q<=r*r+1&&q>inner*inner;
                    boolean door=j<=3&&dx==0&&dz==-r;
                    if(shell&&!door){
                        Block course=j==1||j==6||j==9?DARK_PRISMARINE:PRISMARINE_BRICKS;
                        if((j==4||j==5||j==8)&&((dx==0&&Math.abs(dz)==r)||(dz==0&&Math.abs(dx)==r)))course=STAINED_GLASS.lightBlue();
                        put(out,x,y+j,z,course);
                    }
                    if(dx==0&&dz==3)put(out,x,y+j,z,DARK_PRISMARINE);
                    if(dx==0&&dz==2){
                        var direction=e.side()==1?net.minecraft.core.Direction.NORTH:net.minecraft.core.Direction.SOUTH;
                        out.set(x,y+j,z,LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,direction));
                    }
                }
                // Cantilevered balcony with solid brackets and an actual open ladder.
                if(q<=25&&q>9&&(dx==0||dz==0||Math.abs(dx)==Math.abs(dz))){put(out,x,y+10,z,DARK_PRISMARINE);}
                if(q<=25&&!(dx==0&&dz==2))put(out,x,y+11,z,PRISMARINE_BRICKS);
                if(q<=25&&q>=17)put(out,x,y+12,z,PRISMARINE_WALL);
                // Glass lantern room and internal light source.
                // The ladder exits towards +v onto the gallery.
                if(q<=10&&q>=5&&!(dx==0&&Math.abs(dz)==3)){
                    for(int j=12;j<=15;j++)put(out,x,y+j,z,(dx==0||dz==0)?CUT_COPPER.waxed().weathered():STAINED_GLASS.cyan());
                }
                if(q<=1)span(out,x,z,y+12,y+15,SEA_LANTERN);
                if(q<=16)put(out,x,y+16,z,DARK_PRISMARINE);
                if(q<=9)put(out,x,y+17,z,CUT_COPPER.waxed().weathered());
                if(q<=2)put(out,x,y+18,z,PRISMARINE_BRICKS);
                if(q==0)put(out,x,y+19,z,C9Materials.SKY[id]);
                if(a>=8&&a<=14&&b<=5)pool(out,x,z,y,a-11,v,3,PRISMARINE_BRICKS,WATER);
                // Two wharves of different lengths. A timber derrick and a fish drying rack.
                if(a>=7&&a<=13&&v>=-10&&v<=-4){
                    put(out,x,y,z,SPRUCE_PLANKS);
                    if((a==8||a==12)&&(v==-9||v==-4)){
                        span(out,x,z,y,y+2,STRIPPED_SPRUCE_LOG);
                        if(v==-4)put(out,x,y+3,z,LANTERN);
                    }
                    if(u>0){
                        if(u==10&&v==-8)span(out,x,z,y+1,y+8,DARK_OAK_LOG);
                        if(u==10)put(out,x,y+7,z,STRIPPED_DARK_OAK_LOG);
                        if(u==10&&v==-4){span(out,x,z,y+4,y+6,DARK_OAK_FENCE);put(out,x,y+3,z,DRIED_KELP_BLOCK);}
                        if(u==9&&v==-8)put(out,x,y+1,z,CRAFTING_TABLE);
                    }else{
                        if((a==8||a==12)&&v==-7)span(out,x,z,y+1,y+4,SPRUCE_FENCE);
                        if(a>=8&&a<=12&&v>=-8&&v<=-6)put(out,x,y+5,z,a%2==0?WARPED_PLANKS:STRIPPED_BIRCH_LOG);
                        if(a>=9&&a<=11&&v==-7)put(out,x,y+1,z,a==10?SMOKER:DRIED_KELP_BLOCK);
                    }
                }
            }
            case 6->{ // angular classical stoa, deep pediment and continuous entablature
                // Bronze tripod braziers guard the mosaic. Stepped rows face the speaker.
                int altar=Math.max(Math.abs(a-8),Math.abs(v+7));
                if(altar<=2){
                    put(out,x,y+1,z,altar==2?QUARTZ_SLAB:CHISELED_QUARTZ_BLOCK);
                    if(altar==1)put(out,x,y+2,z,CUT_COPPER.waxed().weathered());
                    if(altar==0){put(out,x,y+2,z,CHISELED_QUARTZ_BLOCK);put(out,x,y+3,z,CAMPFIRE);}
                }
                if(a>=4&&a<=13&&v>=-3&&v<=-1){
                    int tier=-v;
                    span(out,x,z,y+1,y+tier,tier==3?QUARTZ_BRICKS:SMOOTH_QUARTZ);
                    if(tier==3&&a%4==0)put(out,x,y+tier+1,z,C9Materials.LANTERN[id]);
                }
                if(a<=3&&v>=-12&&v<=10&&(a==3||Math.abs(v+6)+a==3))
                    put(out,x,y,z,a==3?C9Materials.FRIEZE[id]:CUT_COPPER.waxed().weathered());
                if(a<=12&&v>=2&&v<=15){
                    if((a==11&&v%4==2)||(v==14&&a%5==0)||(v==2&&(a==4||a==8))){
                        put(out,x,y+1,z,CHISELED_QUARTZ_BLOCK);
                        span(out,x,z,y+2,y+7,QUARTZ_PILLAR);put(out,x,y+8,z,CHISELED_QUARTZ_BLOCK);
                    }
                    if(a==11||v==14)put(out,x,y+8,z,QUARTZ_BRICKS);
                    int h=9+(12-a)/3;
                    span(out,x,z,y+h-1,y+h,SMOOTH_QUARTZ);
                    if(v==2||v==15)span(out,x,z,y+9,y+h,QUARTZ_BRICKS);
                    if(v==2&&a<=8)put(out,x,y+9,z,C9Materials.FRIEZE[id]);
                    if(v==2&&a+Math.abs(h-12)<=1)put(out,x,y+11,z,C9Materials.SKY[id]);
                    if(a==0&&v==12){put(out,x,y+1,z,CHISELED_QUARTZ_BLOCK);put(out,x,y+2,z,GOLD_BLOCK);}
                }
            }
            case 7->{ // high fossil cage and connected vertebral spine, small hunter camps
                if(a<=13&&(Math.abs(v+1)<=1||Math.abs(v-5)<=1||Math.abs(v-11)<=1)){
                    int h=3+(int)Math.round(10*(1-a*a/169.0));
                    int next=3+(int)Math.round(10*(1-(a+1)*(a+1)/169.0));
                    span(out,x,z,y+Math.max(1,Math.min(h,next)-1),y+h,BONE_BLOCK);
                    if(a>=12)span(out,x,z,y+1,y+h,BONE_BLOCK);
                    if(a>=10&&v%2==0)put(out,x,y+1,z,POLISHED_TUFF);
                }
                if(a<=1&&v>=-2&&v<=12){span(out,x,z,y+12,y+14,v%3==0?CALCITE:BONE_BLOCK);}
                // The skull faces incoming hunters. Eye sockets, hooked tusks, a
                // narrowing snout and swept brow horns break up the three rib arches.
                if(v>=-8&&v<=-2&&a<=5){
                    int width=v>=-5?4:v==-6?3:2;
                    int jaw=v>=-5?10:9,cap=v>=-5?14:12;
                    if(a<=width){
                        span(out,x,z,y+jaw,y+cap,CALCITE);
                        if((a==2||a==3)&&v<=-4&&v>=-6)
                            span(out,x,z,y+11,y+12,v==-4?POLISHED_BLACKSTONE:AIR);
                        if(a==1&&v==-8)put(out,x,y+11,z,CHISELED_TUFF);
                        if(a==2&&v==-7)span(out,x,z,y+6,y+9,BONE_BLOCK);
                        if(a==2&&v==-8)span(out,x,z,y+5,y+6,BONE_BLOCK);
                    }
                    if(v==-3&&a>=3)span(out,x,z,y+11+a,y+13+a,BONE_BLOCK);
                    if(a==5&&v==-2)span(out,x,z,y+18,y+19,BONE_BLOCK);
                }
                if(a<=1&&v>=13&&v<=16){
                    int h=14-(v-12);
                    if(a==0||v<15)span(out,x,z,y+h-1,y+h+1,BONE_BLOCK);
                }
                // A hide camp among the ribs. Stagger the shelters and keep the axis open.
                int across=Math.abs(a-8),along=v+(u>0?7:6);
                if(across<=3&&Math.abs(along)<=2){
                    int h=5-across;
                    span(out,x,z,y+h-1,y+h,along==2?STRIPPED_ACACIA_LOG:DYED_TERRACOTTA.red());
                    if(across==3)put(out,x,y+1,z,ACACIA_LOG);
                    if(across==0&&along==2)span(out,x,z,y+1,y+5,STRIPPED_ACACIA_LOG);
                    if(across==1&&along==1)put(out,x,y+1,z,u>0?HAY_BLOCK:CRAFTING_TABLE);
                }
                if(a==5&&v>=2&&v<=4)put(out,x,y+1,z,v==3?SMOKER:ACACIA_SLAB);
                if(a==4&&v==3){put(out,x,y+1,z,POLISHED_TUFF);put(out,x,y+2,z,LANTERN);}
                if(a==3&&v==7){put(out,x,y+1,z,HAY_BLOCK);put(out,x,y+2,z,LANTERN);}
            }
            case 8->{ // actual moss garden, shallow ponds, cherry-supported shrine
                if(a>=8&&a<=14&&b<=5)pool(out,x,z,y,a-11,v,3,MOSSY_STONE_BRICKS,WATER);
                int m=Math.max(a,Math.abs(v-11));
                if(m<=6){
                    put(out,x,y,z,MOSSY_STONE_BRICKS);
                    if(a==5&&Math.abs(v-11)==5)span(out,x,z,y+1,y+5,STRIPPED_CHERRY_LOG);
                    if(a==5||Math.abs(v-11)==5)put(out,x,y+5,z,CHERRY_PLANKS);
                    int h=6+(6-m)/2;span(out,x,z,y+h-1,y+h,WARPED_PLANKS);
                    if(m==0){put(out,x,y+h+1,z,CHERRY_LOG);put(out,x,y+h+2,z,C9Materials.SKY[id]);}
                    if(a==0&&v==11)put(out,x,y+1,z,FLOWERING_AZALEA);
                }
                int dx=a-(u<0?11:12),dz=v-(u<0?9:7),q=dx*dx+dz*dz;
                if(q<=11){
                    int h=u<0?7:5;
                    if(q==0)span(out,x,z,y+1,y+h,CHERRY_LOG);
                    var leaves=CHERRY_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT,true);
                    for(int j=h-1;j<=h+2;j++)if(q>0||j>h){
                        int r=j==h-1?5:j==h?11:j==h+1?8:3;
                        if(q<=r)out.set(x,y+j,z,leaves);
                    }
                }
                if(a>=5&&a<=13&&v>=-12&&v<=-5&&a*a+v*v<285){
                    int patch=Math.floorMod(u*31+v*17,11);
                    if(patch<5){put(out,x,y,z,MOSS_BLOCK);put(out,x,y+1,z,patch==0?FLOWERING_AZALEA:patch==1?ALLIUM:MOSS_CARPET);}
                }
                if(a==4&&v>=-9&&v<=6&&v%5==0){put(out,x,y+1,z,MOSSY_STONE_BRICKS);put(out,x,y+2,z,C9Materials.LANTERN[id]);}
            }
            case 9->{ // 3D celestial observatory ring, anchored at eight plinths
                int q=u*u+(v-5)*(v-5);
                if(q>=104&&q<=168){
                    put(out,x,y+7,z,POLISHED_BLACKSTONE_BRICKS);put(out,x,y+8,z,CHISELED_POLISHED_BLACKSTONE);
                    if(Math.abs(u)%8<=1||Math.abs(v-5)%8<=1)span(out,x,z,y+1,y+6,AMETHYST_BLOCK);
                    if((u+v)%4==0)put(out,x,y+9,z,C9Materials.SKY[id]);
                }
                if(a<=9&&Math.abs(v-5)<=1){
                    for(int j=1;j<=19;j++){
                        int d=(int)Math.round(Math.hypot(u,j-10));
                        if(d>=7&&d<=9)put(out,x,y+j,z,d==7?AMETHYST_BLOCK:d==9?CHISELED_POLISHED_BLACKSTONE:POLISHED_BLACKSTONE_BRICKS);
                    }
                    if(a>=7&&a<=9)span(out,x,z,y+1,y+9,AMETHYST_BLOCK);
                }
                if(a<=2&&Math.abs(v-5)<=2){put(out,x,y+1,z,POLISHED_BLACKSTONE);if(a==0&&v==5)put(out,x,y+2,z,C9Materials.SKY[id]);}
            }
            default->{}
        }
    }
}
