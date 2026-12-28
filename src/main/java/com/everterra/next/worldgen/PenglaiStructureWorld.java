package com.everterra.next.worldgen;

import com.everterra.next.mining.PenglaiRelicsWorld;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;

/** Three inhabitable, seed-anchored Daoist-inspired sanctuaries.
 * Chunk ownership avoids cross-chunk writes and duplicate structures. */
public final class PenglaiStructureWorld {
    private static final boolean TRACE=Boolean.getBoolean("everterra.kunlun.trace");
    private record P(int x,int y,int z){}
    private record Cell(int x,int z,long distance){}
    private record Design(int radiusX,int radiusZ,Map<P,BlockState> blocks){}
    private static final class Designs {
        static final Design[] ALL={palace(),pagoda(),moonPavilion()};
    }
    public static String displayName(int kind){return switch(kind){case 0->"Penglai Cloud Palace";case 1->"Fangzhang Skywatch";default->"Yingzhou Moon Pavilion";};}
    public static void register(){
        CommandRegistrationCallback.EVENT.register((dispatcher,access,env)->dispatcher.register(
            Commands.literal("everterra").then(Commands.literal("penglai").then(Commands.literal("locate")
                .then(Commands.literal("palace").executes(c->report(c.getSource(),0)))
                .then(Commands.literal("skywatch").executes(c->report(c.getSource(),1)))
                .then(Commands.literal("moon_pavilion").executes(c->report(c.getSource(),2)))))));
    }
    private static int report(net.minecraft.commands.CommandSourceStack source,int kind){
        var site=nearest(source.getLevel(),BlockPos.containing(source.getPosition()),kind,65536);
        if(site==null){source.sendFailure(Component.literal("No accessible "+displayName(kind)+" in the search area."));return 0;}
        source.sendSuccess(()->Component.literal(displayName(kind)+" is at ["+site.x()+", "+(site.y()+1)+", "+site.z()+"]"),false);return 1;
    }
    public static PenglaiRegion.Sanctuary nearest(ServerLevel l,BlockPos origin,int kind,int radius){
        if(!PlanetTerrainDensity.usesMythic(l.getChunkSource().getGenerator()))return null;
        var m=PenglaiWorld.model(l);var state=l.getChunkSource().randomState();int span=PenglaiRegion.REGION_SPACING;
        int cx0=Math.floorDiv(origin.getX()-radius,span),cx1=Math.floorDiv(origin.getX()+radius,span),cz0=Math.floorDiv(origin.getZ()-radius,span),cz1=Math.floorDiv(origin.getZ()+radius,span);
        long min=(long)radius*radius;var cells=new ArrayList<Cell>();
        for(int z=cz0;z<=cz1;z++)for(int x=cx0;x<=cx1;x++){
            long dx=Math.max(0,Math.abs((long)x*span+span/2-origin.getX())-PenglaiRegion.CELL_CULL),dz=Math.max(0,Math.abs((long)z*span+span/2-origin.getZ())-PenglaiRegion.CELL_CULL);
            long d=dx*dx+dz*dz;if(d<=min)cells.add(new Cell(x,z,d));
        }
        cells.sort(Comparator.comparingLong(Cell::distance));
        PenglaiRegion.Sanctuary best=null;
        for(var c:cells){if(c.distance>=min)break;
            for(var site:m.sanctuaries(c.x,c.z)){
                if(kind>=0&&site.kind()!=kind)continue;
                long dx=(long)site.x()-origin.getX(),dz=(long)site.z()-origin.getZ(),d=dx*dx+dz*dz;if(d>=min)continue;
                if(!valid(l,site))continue;min=d;best=site;
            }
        }
        return best;
    }
    private static boolean valid(ServerLevel level,PenglaiRegion.Sanctuary site){
        var state=level.getChunkSource().randomState();
        if(!level.getWorldBorder().isWithinBounds(new BlockPos(site.x(),site.y(),site.z())))return false;
        for(int dx:new int[]{-site.radius(),0,site.radius()})for(int dz:new int[]{-site.radius(),0,site.radius()}){
            int x=site.x()+dx,z=site.z()+dz;
            if(state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)>43)return false;
            double h=state.sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);
            if(Math.abs(h-site.y())>18)return false;
        }
        return true;
    }
    public static boolean place(WorldGenRegion world){
        var level=world.getLevel();if(!PlanetTerrainDensity.usesMythic(level.getChunkSource().getGenerator()))return false;
        var chunk=world.getCenter();var model=PenglaiWorld.model(level);
        var sites=model.nearbySanctuaries(chunk.getMiddleBlockX(),chunk.getMiddleBlockZ());if(sites.isEmpty())return false;
        boolean changed=false;
        for(var site:sites){
            if(!valid(level,site))continue;
            var design=Designs.ALL[site.kind()];int placed=0;
            Rotation rotation=rotation(site.facing());
            // Only a structural floor, post or path forces the ground to terrace height.
            // The irregular natural apron blends the terrace back into the hillside.
            for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++)for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++){
                int[] local=inverse(x-site.x(),z-site.z(),site.facing());int lx=local[0],lz=local[1];
                if(Math.abs(lx)>design.radiusX+7||Math.abs(lz)>design.radiusZ+7)continue;
                int distance=8;
                for(int dz=-7;dz<=7;dz++)for(int dx=-7;dx<=7;dx++){
                    int dd=(int)Math.ceil(Math.hypot(dx,dz));if(dd>=distance||dd>7)continue;
                    if(design.blocks.containsKey(new P(lx+dx,0,lz+dz))||design.blocks.containsKey(new P(lx+dx,1,lz+dz)))distance=dd;
                }
                changed|=PenglaiFoundation.blend(world,x,z,site.y(),distance,7,false);
            }
            int approach=12;
            var state=level.getChunkSource().randomState();
            for(int step=2;step<=12;step++){
                int[] ax=rotate(0,-design.radiusZ-step,site.facing());
                double terrain=state.sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,site.x()+ax[0],0,site.z()+ax[1]);
                if(terrain>=site.y()-step-1){approach=step;break;}
            }
            for(int step=1;step<=approach;step++)for(int sx=-2;sx<=2;sx++){
                int[] ax=rotate(sx,-design.radiusZ-step,site.facing());
                int x=site.x()+ax[0],z=site.z()+ax[1],y=site.y()-step;
                if(x<chunk.getMinBlockX()||x>chunk.getMaxBlockX()||z<chunk.getMinBlockZ()||z>chunk.getMaxBlockZ())continue;
                int ground=world.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)-1;
                for(int yy=Math.max(y-12,ground+1);yy<y;yy++)changed|=world.setBlock(new BlockPos(x,yy,z),block("andesite"),2,0);
                for(int yy=y+1;yy<=Math.min(y+3,ground);yy++)changed|=world.setBlock(new BlockPos(x,yy,z),Blocks.AIR.defaultBlockState(),2,0);
                changed|=world.setBlock(new BlockPos(x,y,z),block("stone_brick_stairs").setValue(StairBlock.FACING,Direction.SOUTH).rotate(rotation),2,0);
            }
            for(var entry:design.blocks.entrySet()){
                var p=entry.getKey();int[] a=rotate(p.x,p.z,site.facing());int x=site.x()+a[0],z=site.z()+a[1],y=site.y()+p.y;
                if(x<chunk.getMinBlockX()||x>chunk.getMaxBlockX()||z<chunk.getMinBlockZ()||z>chunk.getMaxBlockZ())continue;
                var target=new BlockPos(x,y,z);
                if(world.setBlock(target,entry.getValue().rotate(rotation),2,0)){changed=true;placed++;} if(entry.getValue().is(Blocks.CHEST)){String loot=switch(site.kind()){case 0->"penglai_palace";case 1->"fangzhang_skywatch";default->"yingzhou_moon_pavilion";};if(PenglaiLoot.assign(world,target,loot)&&TRACE)com.everterra.next.EverTerraNext.LOGGER.info("PENGLAI LOOT kind={} at {}",site.kind(),target);}
            }
            if(TRACE&&placed>0)com.everterra.next.EverTerraNext.LOGGER.info("PENGLAI SANCTUARY seed={} kind={} center={},{} y={} chunk={} blocks={}",level.getSeed(),site.kind(),site.x(),site.z(),site.y(),chunk,placed);
        }
        return changed;
    }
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
