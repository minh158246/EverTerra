package com.everterra.next.c9;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import com.everterra.next.mining.PenglaiRelicsWorld;
import java.util.*;
/** Original block geometry extracted from the native WorldGenRegion implementation; placement is C9-owned. */
final class C9PenglaiDiscoveryBlueprint {
 private record P(int x,int y,int z){}
 private record Design(int rx,int rz,Map<P,BlockState> blocks){}
 private static final class Designs{
    static final Design[][] ALL=new Design[3][5];
    static{for(int i=0;i<3;i++)for(int k=0;k<5;k++)ALL[i][k]=build(i,k);}
 }
 static BlockState at(int kind,int variant,int x,int y,int z){
   BlockState st=Designs.ALL[variant][kind].blocks.get(new P(x,y,z));
   if(st!=null&&kind==4&&st.hasProperty(BlockStateProperties.WATERLOGGED))st=st.setValue(BlockStateProperties.WATERLOGGED,true);
   return st;
 }
     private static Rotation rotation(int r){return switch(r&3){case 1->Rotation.CLOCKWISE_90;case 2->Rotation.CLOCKWISE_180;case 3->Rotation.COUNTERCLOCKWISE_90;default->Rotation.NONE;};}
    private static int[] rot(int x,int z,int r){return switch(r&3){case 1->new int[]{-z,x};case 2->new int[]{-x,-z};case 3->new int[]{z,-x};default->new int[]{x,z};};}
    private static BlockState b(String id){return BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:"+id)).defaultBlockState();}
    private static void p(Map<P,BlockState> m,int x,int y,int z,String id){m.put(new P(x,y,z),b(id));}
    private static void line(Map<P,BlockState> m,int x,int z,int min,int max,String id){for(int y=min;y<=max;y++)p(m,x,y,z,id);}
    private static void floor(Map<P,BlockState> m,int y,int r,String id){for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)p(m,x,y,z,id);}
    private static void roof(Map<P,BlockState> m,int rx,int rz,int base,String tile,boolean crown){
        String stair=tile.equals("deepslate_tiles")?"deepslate_tile_stairs":tile+"_stairs";
        String slab=tile.equals("deepslate_tiles")?"deepslate_tile_slab":tile+"_slab";
        for(int x=-rx;x<=rx;x++)for(int z=-rz;z<=rz;z++){
            int ix=rx-Math.abs(x),iz=rz-Math.abs(z);
            int shift=Math.min(3,Math.min(ix,iz)/2);
            boolean corner=ix==0&&iz==0;
            int y=base+shift+(corner?1:0);
            p(m,x,y,z,tile);
            if(shift>0||corner)p(m,x,y-1,z,tile);
            if((ix==0||iz==0)&&!corner){
                Direction in=ix<=iz?(x<0?Direction.EAST:Direction.WEST):(z<0?Direction.SOUTH:Direction.NORTH);
                m.put(new P(x,y,z),b(stair).setValue(StairBlock.FACING,in));
            }
            if(corner)p(m,x,y+1,z,slab);
        }
        if(crown){
            int crest=base+Math.min(3,Math.min(rx,rz)/2);
            p(m,0,crest+1,0,"yellow_terracotta");
        }
    }
    private static void chest(Map<P,BlockState> m,int x,int y,int z){m.put(new P(x,y,z),Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,Direction.NORTH));}
    private static Design build(int island,int kind){
        var m=new LinkedHashMap<P,BlockState>();String tile=switch(island){case 0->"dark_prismarine";case 1->"deepslate_tiles";default->"prismarine";};
        if(kind==0){
            for(int x:new int[]{-3,3}){
                line(m,x,0,1,5,"stripped_mangrove_log");p(m,x,1,0,"chiseled_stone_bricks");p(m,x,5,-1,"dark_oak_planks");p(m,x,5,1,"dark_oak_planks");
                m.put(new P(x,4,-1),Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));m.put(new P(x,4,1),Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
            }
            for(int x=-4;x<=4;x++)p(m,x,5,0,"red_terracotta");for(int z=-3;z<=3;z++)for(int x=-1;x<=1;x++)p(m,x,0,z,(x+z)%3==0?"gravel":"coarse_dirt");
            roof(m,4,2,6,tile,true);p(m,3,0,2,"polished_andesite");chest(m,3,1,2);
            return new Design(5,3,Map.copyOf(m));
        }else if(kind==1){
            floor(m,0,2,"spruce_planks");
            for(int x:new int[]{-2,2})for(int z:new int[]{-2,2})line(m,x,z,1,6,"stripped_mangrove_log");
            floor(m,6,3,"dark_oak_planks");roof(m,3,3,7,tile,false);floor(m,8,1,"dark_oak_planks");
            for(int x:new int[]{-1,1})for(int z:new int[]{-1,1})line(m,x,z,8,11,"stripped_mangrove_log");
            roof(m,2,2,12,tile,true);
            for(int y=1;y<=10;y++){p(m,0,y,1,"stripped_dark_oak_log");m.put(new P(0,y,0),Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING,Direction.NORTH));}
            p(m,1,5,-1,"lantern");chest(m,1,1,-1);
            return new Design(4,4,Map.copyOf(m));
        }else if(kind==2){
            floor(m,0,2,"spruce_planks");
            for(int x:new int[]{-2,2})for(int z:new int[]{-2,2}){line(m,x,z,1,4,"stripped_mangrove_log");p(m,x,4,z,"lantern");}
            roof(m,4,4,5,tile,true);p(m,0,1,0,"prismarine_bricks");p(m,0,2,0,"chiseled_stone_bricks");
            chest(m,-2,1,1);return new Design(5,5,Map.copyOf(m));
        }else if(kind==3){
            for(int zz=-3;zz<=3;zz++)for(int xx=-3;xx<=3;xx++)if(Math.floorMod(xx*7+zz*11,5)!=0||Math.abs(xx)==3)p(m,xx,0,zz,"mossy_stone_bricks");
            for(int z=-3;z<=3;z++)for(int x:new int[]{-3,3})line(m,x,z,1,(x+z)%3==0?2:3,"mossy_stone_bricks");
            for(int x=-3;x<=3;x++){line(m,x,3,1,3,"stone_bricks");if(Math.abs(x)>1)line(m,x,-3,1,2,"cracked_stone_bricks");}
            for(int x=-3;x<=0;x++)for(int z=1;z<=3;z++)p(m,x,4,z,"mossy_stone_bricks");
            p(m,-2,3,2,"lantern");p(m,2,1,2,"cobweb");chest(m,1,1,1);
            return new Design(5,5,Map.copyOf(m));
        }
        for(int zz=-3;zz<=3;zz++)for(int xx=-3;xx<=3;xx++)if(Math.abs(xx)+Math.abs(zz)<5)p(m,xx,0,zz,"mossy_stone_bricks");
        for(int x:new int[]{-2,2})for(int z:new int[]{-2,2})line(m,x,z,1,z==2?4:3,"mossy_stone_bricks");
        for(int x=-2;x<=2;x++)p(m,x,4,2,"prismarine_bricks");
        p(m,-3,1,-3,"sea_lantern");p(m,3,1,-3,"sea_lantern");
        p(m,0,1,1,"chiseled_stone_bricks");chest(m,0,2,1);
        return new Design(4,4,Map.copyOf(m));
    }
}

