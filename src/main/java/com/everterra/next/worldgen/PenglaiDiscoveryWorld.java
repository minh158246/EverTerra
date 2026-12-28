package com.everterra.next.worldgen;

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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;

/** Smaller, accessible landmarks distributed across the three islands.
 * Chunk-owned placement, seeded vanilla loot, no runtime spawning or refilling. */
public final class PenglaiDiscoveryWorld {
    static final String[] IDS={"waygate","watchtower","way_shrine","hermitage","sunken_reliquary"};
    static final String[] NAMES={"Cloud Waygate","Island Watchtower","Wayfarer Shrine","Hermit's Ruin","Sunken Reliquary"};
    private static final boolean TRACE=Boolean.getBoolean("everterra.kunlun.trace");
    private record P(int x,int y,int z){}
    private record Design(int rx,int rz,Map<P,BlockState> blocks){}
    private record Cell(int x,int z,long distance){}
    private static final class Designs{
        static final Design[][] ALL=new Design[3][5];
        static{
            for(int i=0;i<3;i++)for(int k=0;k<5;k++)ALL[i][k]=build(i,k);
        }
    }
    private PenglaiDiscoveryWorld(){}
    public static void register(){
        CommandRegistrationCallback.EVENT.register((dispatcher,access,env)->{
            var out=Commands.literal("outpost").executes(c->report(c.getSource(),-1));
            for(int i=0;i<IDS.length;i++){int k=i;out.then(Commands.literal(IDS[k]).executes(c->report(c.getSource(),k)));}
            dispatcher.register(Commands.literal("everterra").then(Commands.literal("penglai").then(Commands.literal("locate").then(out))));
        });
    }
    private static int report(net.minecraft.commands.CommandSourceStack s,int k){
        var d=nearest(s.getLevel(),BlockPos.containing(s.getPosition()),k,65536);
        if(d==null){s.sendFailure(Component.literal("No accessible Penglai outpost in the search area."));return 0;}
        int y=floor(s.getLevel(),d);s.sendSuccess(()->Component.literal(NAMES[d.kind()]+" at ["+d.x()+", "+(y+1)+", "+d.z()+"]"),false);return 1;
    }
    public static PenglaiRegion.Discovery nearest(ServerLevel l,BlockPos origin,int kind,int radius){
        if(!PlanetTerrainDensity.usesMythic(l.getChunkSource().getGenerator()))return null;
        var m=PenglaiWorld.model(l);int span=PenglaiRegion.REGION_SPACING;
        long best=(long)radius*radius;var cells=new ArrayList<Cell>();
        for(int z=Math.floorDiv(origin.getZ()-radius,span);z<=Math.floorDiv(origin.getZ()+radius,span);z++)
            for(int x=Math.floorDiv(origin.getX()-radius,span);x<=Math.floorDiv(origin.getX()+radius,span);x++){
                long dx=Math.max(0,Math.abs((long)x*span+span/2-origin.getX())-PenglaiRegion.CELL_CULL),dz=Math.max(0,Math.abs((long)z*span+span/2-origin.getZ())-PenglaiRegion.CELL_CULL);
                long dd=dx*dx+dz*dz;if(dd<=best)cells.add(new Cell(x,z,dd));
            }
        cells.sort(Comparator.comparingLong(Cell::distance));PenglaiRegion.Discovery chosen=null;
        for(var c:cells){if(c.distance>=best)break;
            for(var d:m.discoveries(c.x,c.z)){
                if(kind>=0&&d.kind()!=kind)continue;
                long dx=(long)d.x()-origin.getX(),dz=(long)d.z()-origin.getZ(),dist=dx*dx+dz*dz;
                if(dist>=best||floor(l,d)==Integer.MIN_VALUE)continue;
                best=dist;chosen=d;
            }
        }
        return chosen;
    }
    /** Deterministic suitability/height from the same density as the terrain. */
    public static int floor(ServerLevel l,PenglaiRegion.Discovery d){
        var state=l.getChunkSource().randomState();boolean submerged=d.kind()==4;double lo=999,hi=-999;
        for(int x:new int[]{-d.radius(),0,d.radius()})for(int z:new int[]{-d.radius(),0,d.radius()}){
            int bx=d.x()+x,bz=d.z()+z;
            if(state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,bx,0,bz)>43)return Integer.MIN_VALUE;
            double h=state.sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,bx,0,bz);lo=Math.min(lo,h);hi=Math.max(hi,h);
        }
        if(submerged){int y=(int)Math.ceil(hi);return y<=53&&lo>15&&hi-lo<10?y:Integer.MIN_VALUE;}
        return lo>=72&&hi<=224&&hi-lo<=16?Math.max(d.y(),(int)Math.ceil((lo+hi)*.5)):Integer.MIN_VALUE;
    }
    static boolean place(WorldGenRegion world,PenglaiRegion model){
        var l=world.getLevel();var c=world.getCenter();var sites=model.nearbyDiscoveries(c.getMiddleBlockX(),c.getMiddleBlockZ());
        if(sites.isEmpty())return false;boolean changed=false;
        for(var site:sites){
            int floor=floor(l,site);if(floor==Integer.MIN_VALUE)continue;
            var d=Designs.ALL[site.island()][site.kind()];boolean wet=site.kind()==4;
            Rotation r=rotation(site.facing());int placed=0;
            for(int z=c.getMinBlockZ();z<=c.getMaxBlockZ();z++)for(int x=c.getMinBlockX();x<=c.getMaxBlockX();x++){
                int[] q=rot(x-site.x(),z-site.z(),(4-site.facing())&3);
                int apron=wet?3:6;
                if(Math.abs(q[0])>d.rx+apron||Math.abs(q[1])>d.rz+apron)continue;
                int distance=apron+1;
                for(int dz=-apron;dz<=apron;dz++)for(int dx=-apron;dx<=apron;dx++){
                    int dd=(int)Math.ceil(Math.hypot(dx,dz));if(dd>=distance||dd>apron)continue;
                    if(d.blocks.containsKey(new P(q[0]+dx,0,q[1]+dz))||d.blocks.containsKey(new P(q[0]+dx,1,q[1]+dz)))distance=dd;
                }
                changed|=PenglaiFoundation.blend(world,x,z,floor,distance,apron,wet);
            }
            for(var entry:d.blocks.entrySet()){
                var p=entry.getKey();int[] q=rot(p.x,p.z,site.facing());
                int x=site.x()+q[0],z=site.z()+q[1],y=floor+p.y;
                if(x<c.getMinBlockX()||x>c.getMaxBlockX()||z<c.getMinBlockZ()||z>c.getMaxBlockZ())continue;
                var target=new BlockPos(x,y,z);var st=entry.getValue().rotate(r);
                if(wet&&st.hasProperty(BlockStateProperties.WATERLOGGED))st=st.setValue(BlockStateProperties.WATERLOGGED,true);
                if(world.setBlock(target,st,2,0)){changed=true;placed++;}
                if(st.is(Blocks.CHEST)&&PenglaiLoot.assign(world,target,"penglai_"+IDS[site.kind()])&&TRACE)
                    com.everterra.next.EverTerraNext.LOGGER.info("PENGLAI OUTPOST LOOT type={} at {}",IDS[site.kind()],target);
            }
            if(TRACE&&placed>0)com.everterra.next.EverTerraNext.LOGGER.info("PENGLAI OUTPOST kind={} island={} center={},{} blocks={}",IDS[site.kind()],site.island(),site.x(),site.z(),placed);
        }
        return changed;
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

