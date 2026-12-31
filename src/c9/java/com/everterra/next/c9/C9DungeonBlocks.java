package com.everterra.next.c9;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import static net.minecraft.world.level.block.Blocks.*;

/** Material adapter for the pure dungeon plan. Caller owns chunk safety, native block entity loot,
 * and candidate-site caching. Runs only at accepted dry, supported footprints. */
final class C9DungeonBlocks {
    @FunctionalInterface interface Sink { void set(int x,int y,int z,BlockState state); }
    private record Material(Block floor,Block trim,Block wall,Block rib,Block ceiling,Block pillar,Block furniture,Block stair){}
    private static Material palette(int id){return switch(id){
        case 0->new Material(POLISHED_BLACKSTONE_BRICKS,CHISELED_POLISHED_BLACKSTONE,POLISHED_BASALT,BLACKSTONE,SMOOTH_BASALT,POLISHED_BASALT,CRYING_OBSIDIAN,POLISHED_BLACKSTONE_BRICK_STAIRS);
        case 1->new Material(DEEPSLATE_BRICKS,CHISELED_DEEPSLATE,DEEPSLATE_TILES,BONE_BLOCK,DEEPSLATE_BRICKS,CHISELED_DEEPSLATE,POLISHED_BLACKSTONE_SLAB,DEEPSLATE_BRICK_STAIRS);
        case 2->new Material(SPRUCE_PLANKS,MOSSY_STONE_BRICKS,STONE_BRICKS,STRIPPED_SPRUCE_LOG,SPRUCE_PLANKS,STRIPPED_SPRUCE_LOG,SPRUCE_SLAB,SPRUCE_STAIRS);
        case 3->new Material(END_STONE_BRICKS,PURPUR_BLOCK,END_STONE_BRICKS,OBSIDIAN,PURPUR_BLOCK,PURPUR_PILLAR,AMETHYST_BLOCK,PURPUR_STAIRS);
        case 4->new Material(POLISHED_ANDESITE,BLUE_ICE,STONE_BRICKS,STRIPPED_SPRUCE_LOG,DEEPSLATE_TILES,POLISHED_GRANITE,CHISELED_TUFF,POLISHED_ANDESITE_STAIRS);
        case 5->new Material(PRISMARINE_BRICKS,DARK_PRISMARINE,PRISMARINE_BRICKS,CUT_COPPER.waxed().weathered(),DARK_PRISMARINE,CUT_COPPER.waxed().weathered(),SEA_LANTERN,PRISMARINE_BRICK_STAIRS);
        case 6->new Material(SMOOTH_QUARTZ,CHISELED_QUARTZ_BLOCK,QUARTZ_BRICKS,QUARTZ_PILLAR,SMOOTH_QUARTZ,QUARTZ_PILLAR,CUT_COPPER_SLAB.waxed().unaffected(),QUARTZ_STAIRS);
        case 7->new Material(TUFF_BRICKS,POLISHED_TUFF,TUFF_BRICKS,BONE_BLOCK,POLISHED_TUFF,STRIPPED_ACACIA_LOG,PACKED_MUD,TUFF_BRICK_STAIRS);
        case 8->new Material(MOSSY_STONE_BRICKS,CHERRY_PLANKS,MOSSY_COBBLESTONE,STRIPPED_CHERRY_LOG,CALCITE,STRIPPED_CHERRY_LOG,CHERRY_SLAB,MOSSY_STONE_BRICK_STAIRS);
        default->new Material(POLISHED_BLACKSTONE_BRICKS,CHISELED_POLISHED_BLACKSTONE,DEEPSLATE_TILES,C9Materials.FRIEZE[id],POLISHED_BLACKSTONE,AMETHYST_BLOCK,AMETHYST_BLOCK,POLISHED_BLACKSTONE_BRICK_STAIRS);
    };}
    private static Block furnishing(int id,int u,int v,Material m){
        if(Math.floorMod(u*3+v,4)!=0)return m.furniture;
        return switch(id){case 0->BLAST_FURNACE;case 1->CHISELED_DEEPSLATE;case 2->CHISELED_BOOKSHELF;case 3->LECTERN;case 4->STONECUTTER;case 5->CAULDRON;case 6->CHISELED_QUARTZ_BLOCK;case 7->DECORATED_POT;case 8->FLOWER_POT;default->AMETHYST_BLOCK;};
    }
    /** Set material into existing full-solid wall/floor cells: no new obstruction,
     * void, stair, puzzle, or loot updates. Distinct room-local motifs instead
     * of the same empty color-swapped chamber for all ten realms. */
    private static Block inlay(C9DungeonPlan p,int id,int u,int v,int dy,C9DungeonPlan.Role role,Block original){
        if(role!=C9DungeonPlan.Role.WALL&&role!=C9DungeonPlan.Role.FLOOR_TRIM&&role!=C9DungeonPlan.Role.CEILING)return original;
        int a=0,b=0;C9DungeonPlan.Room room=null;
        for(var q:p.rooms()){
            int du=u-p.worldU(q.x()),dv=v-q.z();
            if(Math.abs(du)<=q.rx()+1&&Math.abs(dv)<=q.rz()+1){room=q;a=du;b=dv;break;}
        }
        if(room==null)return original;
        int h=dy-C9DungeonPlan.FLOOR,absU=Math.abs(a),absV=Math.abs(b);
        int edge=Math.max(absU,absV),q=a*a+b*b;
        if(role==C9DungeonPlan.Role.FLOOR_TRIM){
            return switch(id){
                case 0->q%5==0?POLISHED_BASALT:original;
                case 1->absU==0||absV==0?CHISELED_DEEPSLATE:original;
                case 2->absU==absV?STRIPPED_SPRUCE_LOG:original;
                case 3->absU==0||absV==0?AMETHYST_BLOCK:original;
                case 4->absU==0||absV==0?POLISHED_GRANITE:original;
                case 5->q%3==0?CUT_COPPER.waxed().weathered():original;
                case 6->absU==absV?CHISELED_QUARTZ_BLOCK:original;
                case 7->absV==0?BONE_BLOCK:original;
                case 8->absU==absV?CHERRY_PLANKS:original;
                default->absU==0||absV==0?C9Materials.SKY[id]:AMETHYST_BLOCK;
            };
        }
        if(role==C9DungeonPlan.Role.WALL){
            // Align the decorative upper band on the physical room walls.
            boolean jamb=absU==0||absV==0,corner=absU>=room.rx()-1&&absV>=room.rz()-1;
            int along=absU>absV?b:a;
            int band=Math.floorMod(along,7),sym=Math.abs(along);
            return switch(id){
                // Furnace walls: dark iron-like stones alternating with oxidized copper vents.
                case 0->h==2&&band<=1?CUT_COPPER.waxed().weathered():h==3&&band<=1?CHISELED_POLISHED_BLACKSTONE:h==4?POLISHED_BASALT:original;
                // Ossuary: bone mullions around recessed-looking slate panels.
                case 1->(jamb||band==2||band==5)&&h>=2&&h<=4?BONE_BLOCK:h==4?POLISHED_BLACKSTONE_BRICKS:h==3&&sym%3==0?CHISELED_DEEPSLATE:original;
                // Root inn: alternating timber diagonal braces and a high lintel.
                case 2->(jamb||Math.floorMod(along+h,5)==0)&&h>=2&&h<=4?STRIPPED_SPRUCE_LOG:h==4?SPRUCE_PLANKS:h==2&&sym%3==0?MOSSY_STONE_BRICKS:original;
                // Echo archive: violet crystal windows framed by deeply dark obsidian.
                case 3->h>=2&&h<=4&&sym%5==1?OBSIDIAN:h>=2&&h<=3&&sym%5==2?AMETHYST_BLOCK:h==4?PURPUR_PILLAR:original;
                // Monastery crypt: heavy stone base, an ice-and-granite upper border.
                case 4->h==2?POLISHED_GRANITE:h==3&&sym%4==1?BLUE_ICE:h==4?CHISELED_TUFF:original;
                // Tide treasury: wave-like alternating high and low copper bands.
                case 5->h==2+(int)Math.round(Math.sin(along*.95))?CUT_COPPER.waxed().weathered():h==4?DARK_PRISMARINE:original;
                // Oracle: white pilasters and a continuous carved classical frieze.
                case 6->h==4?CHISELED_QUARTZ_BLOCK:(jamb||sym%4==1)&&h>=2&&h<=3?QUARTZ_PILLAR:h==2?QUARTZ_BRICKS:original;
                // Fossil den: asymmetric bone scar and banded earthen bedrock.
                case 7->h==2?PACKED_MUD:h==3&&Math.floorMod(along,5)<2||h==4&&Math.floorMod(along,5)==2?BONE_BLOCK:h==4?POLISHED_TUFF:original;
                // Shrine: moss base, timber fretwork and pale blossom trim.
                case 8->h==2?MOSSY_STONE_BRICKS:(jamb||sym%4==1)&&h>=3?STRIPPED_CHERRY_LOG:h==4?CHERRY_PLANKS:original;
                // Observatory: alternating amethyst bands and dark sky framing.
                default->h==4?POLISHED_BLACKSTONE:h==2+sym%3?AMETHYST_BLOCK:h==3?C9Materials.FRIEZE[id]:original;
            };
        }
        // Ceiling designs stay sealed, using only existing full-solid cells. Different
        // patterns read from the doorway without extra particle effects or fixtures.
        if(h>=room.ceiling()-2){
            if(absU==0&&absV==0)return C9Materials.SKY[id];
            return switch(id){
                case 0->absU==absV?POLISHED_BASALT:original;
                case 1->absU==0||absV==0?BONE_BLOCK:original;
                case 2->absV%2==0?STRIPPED_SPRUCE_LOG:original;
                case 3->Math.abs(q-9)<=2?AMETHYST_BLOCK:original;
                case 4->absU%2==0&&absV==0?BLUE_ICE:original;
                case 5->Math.abs(q-9)<=2?CUT_COPPER.waxed().weathered():original;
                case 6->absU==absV||absU==0||absV==0?CHISELED_QUARTZ_BLOCK:original;
                case 7->absU==1?BONE_BLOCK:original;
                case 8->absU==absV?CHERRY_PLANKS:original;
                default->Math.abs(q-6)<=2?AMETHYST_BLOCK:original;
            };
        }
        return original;
    }
    static void draw(Sink out,C9DungeonPlan p,int id,int x,int top,int z,int u,int v,int turn,boolean trial){
        Material m=palette(id);
        // Stair descends in local +v. Its high side faces local -v.
        Direction up=switch(turn){case 0->Direction.NORTH;case 1->Direction.EAST;case 2->Direction.SOUTH;default->Direction.WEST;};
        for(int dy=-14;dy<=3;dy++){
            var role=p.role(u,dy,v);if(role==C9DungeonPlan.Role.NATURAL)continue;
            Block b=switch(role){
                case AIR->AIR;case FLOOR->m.floor;case FLOOR_TRIM->m.trim;
                case WALL->m.wall;case CEILING->m.ceiling;case RIB->m.rib;
                case LIGHT->C9Materials.LANTERN[id];case PILLAR->m.pillar;case FURNISHING->furnishing(id,u,v,m);case WALL_TRIM->C9Materials.FRIEZE[id];
                case ALTAR->trial?C9.VAULT:C9Materials.SKY[id];case CACHE->BARREL;
                case STATION->C9Materials.SKY[id];case STATION_SIGN,ALTAR_SIGN->switch(id){
                    case 0,1->CRIMSON_SIGN;case 2,4->SPRUCE_SIGN;case 3,9->WARPED_SIGN;case 5,6->BIRCH_SIGN;case 7->ACACIA_SIGN;default->CHERRY_SIGN;
                };
                default->throw new IllegalStateException("Unmapped "+role);
            };
            if(!trial)b=inlay(p,id,u,v,dy,role,b);
            BlockState state=b.defaultBlockState();
            if(role==C9DungeonPlan.Role.FLOOR&&Math.abs(u)<=1&&dy==p.walkFloor(u,v)&&dy<0&&dy>C9DungeonPlan.FLOOR)
                state=m.stair.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,up);
            if(role==C9DungeonPlan.Role.STATION_SIGN||role==C9DungeonPlan.Role.ALTAR_SIGN){
                int rotation=8;
                if(role==C9DungeonPlan.Role.STATION_SIGN){
                    int index=p.stationAt(u,v);rotation=u>p.worldU(p.rooms().get(index).x())?4:12;
                }
                state=state.setValue(net.minecraft.world.level.block.StandingSignBlock.ROTATION,Math.floorMod(rotation+turn*4,16));
            }
            out.set(x,top+dy,z,state);
        }
    }
}
