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
final class C9PenglaiBlueprint {
 private record P(int x,int y,int z){}
 private record Design(int radiusX,int radiusZ,Map<P,BlockState> blocks){}
 private static final class Designs{static final Design[] ALL={palace(),pagoda(),moonPavilion()};}
 static BlockState at(int kind,int x,int y,int z){return Designs.ALL[kind].blocks.get(new P(x,y,z));}
     private static Rotation rotation(int n){return switch(n&3){case 1->Rotation.CLOCKWISE_90;case 2->Rotation.CLOCKWISE_180;case 3->Rotation.COUNTERCLOCKWISE_90;default->Rotation.NONE;};}
    private static int[] rotate(int x,int z,int n){return switch(n&3){case 1->new int[]{-z,x};case 2->new int[]{-x,-z};case 3->new int[]{z,-x};default->new int[]{x,z};};}
    private static int[] inverse(int x,int z,int n){return rotate(x,z,(4-n)&3);}
    private static BlockState block(String name){var b=BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:"+name));if(b==Blocks.AIR&&!name.equals("air"))throw new IllegalStateException("Missing building material "+name);return b.defaultBlockState();}
    private static void put(Map<P,BlockState> m,int x,int y,int z,String material){m.put(new P(x,y,z),block(material));}
    private static void rect(Map<P,BlockState> m,int x0,int x1,int y,int z0,int z1,String material){for(int z=z0;z<=z1;z++)for(int x=x0;x<=x1;x++)put(m,x,y,z,material);}
    private static void post(Map<P,BlockState> m,int x,int z,int y0,int y1,String material){for(int y=y0;y<=y1;y++)put(m,x,y,z,material);}
    private static void altar(Map<P,BlockState> m,int x,int z,int y,int kind){m.put(new P(x,y,z),PenglaiRelicsWorld.ALTAR.defaultBlockState().setValue(PenglaiRelicsWorld.ISLAND,kind).setValue(PenglaiRelicsWorld.NATURAL,true));}
    private static void courtyard(Map<P,BlockState> m,int rx,int rz){
        // A wandering narrow path in a natural courtyard, no paved perimeter.
        for(int z=-rz;z<=-1;z++)for(int x=-1;x<=1;x++){
            put(m,x,0,z,(x+z)%3==0?"gravel":"coarse_dirt");
        }
        for(int z=-rz-2;z<-rz;z++)for(int x=-2;x<=2;x++){
            m.put(new P(x,z==-rz-1?-1:-2,z),block("stone_brick_stairs").setValue(StairBlock.FACING,Direction.SOUTH));
        }
        for(int x:new int[]{-4,4})for(int z:new int[]{-rz+2}){
            post(m,x,z,1,2,"chiseled_stone_bricks");put(m,x,3,z,"lantern");
        }
    }
    /** Curved tiled eaves, projecting rafters and carved bracket sets.
     * Original voxel design informed by traditional temple builder references. */
    private static void stair(Map<P,BlockState> m,int x,int y,int z,String tile,Direction dir){
        m.put(new P(x,y,z),block((tile.equals("deepslate_tiles")?"deepslate_tile":tile)+"_stairs").setValue(StairBlock.FACING,dir));
    }
    private static void roof(Map<P,BlockState> m,int cx,int cz,int rx,int rz,int eave,String tile){
        int a=rx+3,b=rz+3;
        for(int z=-b;z<=b;z++)for(int x=-a;x<=a;x++){
            int ix=a-Math.abs(x),iz=b-Math.abs(z),inset=Math.min(ix,iz);
            if(inset==0&&ix+iz==0)continue;
            // A soft initial pitch rises increasingly steeply toward the ridge;
            // the diagonal ends of each tier sweep up separately.
            int lift=Math.min(5,Math.max(0,(inset*inset+3)/10));
            int curl=Math.max(0,3-ix-iz);
            int y=eave+lift+curl;
            put(m,cx+x,y,cz+z,tile);
            if(inset>0&&lift>0)put(m,cx+x,y-1,cz+z,tile);
            Direction dir=ix<=iz?(x<0?Direction.EAST:Direction.WEST):(z<0?Direction.SOUTH:Direction.NORTH);
            if(inset==0&&curl==0)stair(m,cx+x,y,cz+z,tile,dir);
            if(inset==0&&curl>0)put(m,cx+x,y,cz+z,(tile.equals("deepslate_tiles")?"deepslate_tile":tile)+"_slab");
            if(inset==1&&(x+z)%2==0)put(m,cx+x,y-1,cz+z,"dark_oak_slab");
        }
        int crest=eave+Math.min(5,(Math.min(a,b)*Math.min(a,b)+3)/10);
        int half=Math.max(1,rx-rz);
        for(int x=-half;x<=half;x++){
            put(m,cx+x,crest+1,cz,"prismarine_bricks");
            put(m,cx+x,crest+2,cz,"dark_prismarine_slab");
        }
        for(int sign:new int[]{-1,1}){
            put(m,cx+sign*half,crest+3,cz,"yellow_terracotta");
            put(m,cx+sign*(half+1),crest+2,cz,"prismarine_wall");
        }
    }
    private static void brackets(Map<P,BlockState> m,int x,int z,int y,Direction out){
        put(m,x,y,z,"cyan_terracotta");
        int dx=out.getStepX(),dz=out.getStepZ();
        put(m,x+dx,y,z+dz,"stripped_dark_oak_wood");
        put(m,x+dx,y+1,z+dz,"spruce_slab");
        put(m,x+2*dx,y+1,z+2*dz,"dark_oak_slab");
        put(m,x,y+1,z,"yellow_terracotta");
    }
    private static void hall(Map<P,BlockState> m,int cx,int cz,int y,int rx,int rz,int height,boolean open,String tile){
        rect(m,cx-rx,cx+rx,y,cz-rz,cz+rz,y==1?"spruce_planks":"smooth_stone");
        int roofY=y+height+1;
        for(int z=-rz;z<=rz;z++)for(int x=-rx;x<=rx;x++){
            boolean side=Math.abs(x)==rx||Math.abs(z)==rz;if(!side)continue;
            boolean pillar=(Math.abs(x)==rx&&(z==0||Math.abs(z)==rz||Math.abs(z)==rz/2))||(Math.abs(z)==rz&&(Math.abs(x)==rx||Math.abs(x)==rx/2));
            boolean door=z==-rz&&Math.abs(x)<=1;
            if(pillar&&!door){
                put(m,cx+x,y+1,cz+z,"chiseled_stone_bricks");
                post(m,cx+x,cz+z,y+2,y+height-1,"stripped_mangrove_log");
                Direction out=Math.abs(z)==rz?(z<0?Direction.NORTH:Direction.SOUTH):(x<0?Direction.WEST:Direction.EAST);
                brackets(m,cx+x,cz+z,y+height-1,out);
            }else if(!door&&!open){
                put(m,cx+x,y+1,cz+z,"red_terracotta");
                if((x+z)%2==0)post(m,cx+x,cz+z,y+2,y+height-2,"mangrove_fence");
                else if(z!=-rz)post(m,cx+x,cz+z,y+2,y+height-2,"smooth_sandstone");
            }
            put(m,cx+x,y+height,cz+z,"dark_oak_planks");
        }
        for(int x:new int[]{-rx+1,rx-1}){
            for(int z:new int[]{-rz+1,rz-1})put(m,cx+x,y+height-1,cz+z,"lantern");
        }
        roof(m,cx,cz,rx,rz,roofY,tile);
    }
    private static void balcony(Map<P,BlockState> m,int y,int radius){
        for(int d=-radius;d<=radius;d++)for(int sign:new int[]{-1,1}){
            put(m,d,y,sign*radius,"dark_oak_planks");put(m,sign*radius,y,d,"dark_oak_planks");
            if(Math.abs(d)!=radius){put(m,d,y+1,sign*radius,"mangrove_fence");put(m,sign*radius,y+1,d,"mangrove_fence");}
        }
    }
    private static void ladder(Map<P,BlockState> m,int x,int z,int a,int b){
        for(int y=a;y<=b;y++){
            put(m,x,y,z+1,"stripped_dark_oak_wood");
            m.put(new P(x,y,z),block("ladder").setValue(LadderBlock.FACING,Direction.NORTH));
            put(m,x,y,z-1,"air");
        }
    }    private static Design palace(){
        var m=new LinkedHashMap<P,BlockState>();int rx=16,rz=13;courtyard(m,rx,rz);
        // Main audience hall occupies the rear of the axial court; a lower gate
        // and side corridors frame the entry without obscuring the central shrine.
        for(int x:new int[]{-4,4}){post(m,x,-10,1,4,"stripped_mangrove_log");brackets(m,x,-10,4,Direction.NORTH);}
        for(int x=-5;x<=5;x++)put(m,x,5,-10,"red_terracotta");
        roof(m,0,-10,5,1,6,"deepslate_tiles");
        hall(m,0,4,1,8,5,6,false,"dark_prismarine");
        hall(m,0,4,13,5,3,4,true,"dark_prismarine");
        altar(m,0,4,2,0);put(m,-3,2,7,"chest");put(m,3,2,7,"chest");
        for(int x:new int[]{-12,12}){
            for(int z=-6;z<=9;z+=5){post(m,x,z,1,3,"stripped_mangrove_log");put(m,x,4,z,"lantern");}
            for(int z=-5;z<=8;z++)for(int dx=-1;dx<=1;dx++)put(m,x+dx,0,z,(z+dx)%3==0?"gravel":"coarse_dirt");
        }
        for(int z=-8;z<=-2;z++)for(int x=-1;x<=1;x++)put(m,x,0,z,(z+x)%3==0?"gravel":"coarse_dirt");
        return new Design(rx,rz,Map.copyOf(m));
    }
    private static Design pagoda(){
        var m=new LinkedHashMap<P,BlockState>();int rx=11,rz=11;courtyard(m,rx,rz);
        // A vertical five-tier wooden pavilion inspired by Yingxian timber pagodas.
        hall(m,0,0,1,5,5,5,false,"deepslate_tiles");
        hall(m,0,0,9,4,4,4,true,"deepslate_tiles");balcony(m,9,5);
        hall(m,0,0,17,4,4,4,true,"deepslate_tiles");balcony(m,17,5);
        hall(m,0,0,25,3,3,4,true,"deepslate_tiles");balcony(m,25,4);
        hall(m,0,0,32,2,2,4,true,"deepslate_tiles");
        post(m,0,0,40,42,"prismarine_bricks");put(m,0,43,0,"gold_block");
        ladder(m,0,0,2,36);
        altar(m,0,2,2,1);put(m,2,2,2,"chest");put(m,1,26,2,"chest");
        return new Design(rx,rz,Map.copyOf(m));
    }
    private static Design moonPavilion(){
        var m=new LinkedHashMap<P,BlockState>();int rx=13,rz=12;courtyard(m,rx,rz);
        // Airy garden court, double eaves, turquoise tiles, moonlit reflecting ponds.
        hall(m,0,1,1,5,5,5,true,"prismarine");
        hall(m,0,1,10,2,2,3,true,"prismarine");
        altar(m,0,1,2,2);put(m,-3,2,3,"chest");
        for(int x:new int[]{-9,9})for(int dz=-4;dz<=4;dz++)for(int dx=-2;dx<=2;dx++){
            put(m,x+dx,0,3+dz,"smooth_stone");
            put(m,x+dx,1,3+dz,Math.abs(dx)==2||Math.abs(dz)==4?"polished_diorite":"water");
            if(Math.abs(dx)==2&&Math.abs(dz)==4)put(m,x+dx,2,3+dz,"lantern");
        }
        for(int x=-1;x<=1;x++)for(int z=-10;z<=-5;z++)put(m,x,0,z,(z+x)%3==0?"gravel":"coarse_dirt");
        return new Design(rx,rz,Map.copyOf(m));
    }
}
