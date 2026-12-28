package com.everterra.next.worldgen;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;

/** Surface mineralization of the giant partly emerged turtle-shaped landforms.
 * Only ordinary existing seabed in the owned chunk is replaced: no entities,
 * chunk relocation, water displacement outside the density profile, or world writes at runtime. */
public final class PenglaiAoWorld {
    private static final boolean TRACE=Boolean.getBoolean("everterra.kunlun.trace");
    private PenglaiAoWorld(){}
    public static String name(int k){return switch(k){case 0->"Penglai Great Ao";case 1->"Fangzhang Great Ao";default->"Yingzhou Great Ao";};}
    static void register(){
        CommandRegistrationCallback.EVENT.register((dispatcher,access,env)->dispatcher.register(
            Commands.literal("everterra").then(Commands.literal("penglai").then(Commands.literal("locate")
              .then(Commands.literal("ao").executes(c->report(c.getSource(),-1))
                 .then(Commands.literal("penglai").executes(c->report(c.getSource(),0)))
                 .then(Commands.literal("fangzhang").executes(c->report(c.getSource(),1)))
                 .then(Commands.literal("yingzhou").executes(c->report(c.getSource(),2))))))));
    }
    private record Cell(int x,int z,long distance){}
    public static PenglaiAo.Site nearest(ServerLevel l,BlockPos origin,int kind,int radius){
        if(!PlanetTerrainDensity.usesMythic(l.getChunkSource().getGenerator()))return null;
        var m=PenglaiWorld.model(l);var state=l.getChunkSource().randomState();int span=PenglaiRegion.REGION_SPACING;
        long bestDist=(long)radius*radius;var cells=new ArrayList<Cell>();
        for(int z=Math.floorDiv(origin.getZ()-radius,span);z<=Math.floorDiv(origin.getZ()+radius,span);z++)
          for(int x=Math.floorDiv(origin.getX()-radius,span);x<=Math.floorDiv(origin.getX()+radius,span);x++){
            long dx=Math.max(0,Math.abs((long)x*span+span/2-origin.getX())-PenglaiRegion.CELL_CULL),dz=Math.max(0,Math.abs((long)z*span+span/2-origin.getZ())-PenglaiRegion.CELL_CULL);
            long d=dx*dx+dz*dz;if(d<=bestDist)cells.add(new Cell(x,z,d));
          }
        cells.sort(Comparator.comparingLong(Cell::distance));PenglaiAo.Site best=null;
        for(var c:cells){if(c.distance>=bestDist)break;
            for(var site:m.aoSites(c.x,c.z)){
                if(kind>=0&&site.kind()!=kind)continue;
                int x=site.blockX(1.44,0),z=site.blockZ(1.44,0);
                long dx=(long)x-origin.getX(),dz=(long)z-origin.getZ(),d=dx*dx+dz*dz;
                if(d>=bestDist||state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)>52||!l.getWorldBorder().isWithinBounds(new BlockPos(x,58,z)))continue;
                bestDist=d;best=site;
            }
        }
        return best;
    }
    private static int report(net.minecraft.commands.CommandSourceStack source,int kind){
        var a=nearest(source.getLevel(),BlockPos.containing(source.getPosition()),kind,65536);
        if(a==null){source.sendFailure(Component.literal("No accessible Great Ao head in the search area."));return 0;}
        int x=a.blockX(1.44,0),z=a.blockZ(1.44,0);
        int y=(int)Math.ceil(source.getLevel().getChunkSource().randomState().sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z))+2;
        source.sendSuccess(()->Component.literal(name(a.kind())+" head at ["+x+", "+y+", "+z+"]"),false);return 1;
    }
    static boolean paint(WorldGenRegion world,PenglaiRegion model){
        var l=world.getLevel();var c=world.getCenter();var state=l.getChunkSource().randomState();int painted=0;
        // Validate the center/corners first; most chunks never need a column check.
        boolean nearby=false;
        for(int dz:new int[]{-8,0,8})for(int dx:new int[]{-8,0,8})if(model.ao(c.getMiddleBlockX()+dx,c.getMiddleBlockZ()+dz).present())nearby=true;
        if(!nearby)return false;
        for(int z=c.getMinBlockZ();z<=c.getMaxBlockZ();z++)for(int x=c.getMinBlockX();x<=c.getMaxBlockX();x++){
            var a=model.ao(x,z);if(a.weight()<.16||model.arch(x,z)!=null)continue;
            int bed=world.getHeight(Heightmap.Types.OCEAN_FLOOR,x,z)-1;
            boolean exposed=(a.part()==PenglaiAo.Part.HEAD||a.part()==PenglaiAo.Part.NECK)&&bed>=62&&bed<=85&&Math.abs(bed-a.top())<8;
            if(bed<l.getMinY()+2||(!exposed&&(bed>61||!world.getFluidState(new BlockPos(x,bed+1,z)).is(FluidTags.WATER))))continue;
            // The density gate is shared with the main islands: continents and coasts are untouched.
            if(state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)>52)continue;
            var skin=material(a,x,z);int depth=a.eye()||a.mouth()?2:3;
            // A mineralized skin, not a new farmable custom ore.
            for(int y=bed;y>bed-depth;y--){
                var p=new BlockPos(x,y,z);var old=world.getBlockState(p);
                if(!ordinary(old))continue;
                if(world.setBlock(p,y==bed?skin:Blocks.TUFF.defaultBlockState(),2,0))painted++;
            }
        }
        if(TRACE&&painted>0)com.everterra.next.EverTerraNext.LOGGER.info("PENGLAI AO seed={} chunk={} skinBlocks={}",l.getSeed(),c,painted);
        return painted>0;
    }
    private static boolean ordinary(BlockState s){
        return s.is(Blocks.STONE)||s.is(Blocks.TUFF)||s.is(Blocks.ANDESITE)||s.is(Blocks.DIORITE)||s.is(Blocks.GRANITE)||
            s.is(Blocks.DEEPSLATE)||s.is(Blocks.GRAVEL)||s.is(Blocks.SAND)||s.is(Blocks.SANDSTONE)||s.is(Blocks.CLAY)||
            s.is(Blocks.DIRT)||s.is(Blocks.MUD)||s.is(Blocks.CALCITE)||s.is(Blocks.GRASS_BLOCK)||s.is(Blocks.COARSE_DIRT);
    }
    private static double fract(double x){return x-Math.floor(x);}
    private static BlockState material(PenglaiAo.Surface a,int x,int z){
        if(a.pupil())return Blocks.OBSIDIAN.defaultBlockState();
        if(a.eye())return Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        if(a.mouth())return Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        int hash=net.minecraft.util.Mth.getSeed(x,0x414f,z)%100<0?1:0;
        if(a.part()==PenglaiAo.Part.SHELL){
            // Cracked shell scutes: staggered, broad plates rather than uniform tiled prismarine.
            double row=a.v()*12,fx=fract(a.u()*15+(Math.floor(row)%2)*.5),fy=fract(row);
            double seam=Math.min(Math.min(fx,1-fx),Math.min(fy,1-fy));
            if(seam<.045)return Blocks.DEEPSLATE.defaultBlockState();
            if(a.weight()<.30)return Blocks.ANDESITE.defaultBlockState();
            return (hash==0?Blocks.TUFF:Blocks.POLISHED_TUFF).defaultBlockState();
        }
        if(a.part()==PenglaiAo.Part.HEAD||a.part()==PenglaiAo.Part.NECK){
            // Broad, uneven weathered scale patches, not alternating white pixels.
            double uu=a.u()+.016*Math.sin(a.v()*23),vv=a.v()+.013*Math.sin(a.u()*34);
            double row=vv*12,fx=fract(uu*17+(Math.floor(row)%2)*.5),fy=fract(row);
            double seam=Math.min(Math.min(fx,1-fx),Math.min(fy,1-fy));
            long patch=net.minecraft.util.Mth.getSeed((int)Math.floor(uu*17+(Math.floor(row)%2)*.5),0x414f,(int)Math.floor(row));
            int tint=Math.floorMod(patch,11);
            if(seam<.027)return Blocks.TUFF.defaultBlockState();
            if(tint<2)return Blocks.DIORITE.defaultBlockState();
            if(tint<5)return Blocks.TUFF.defaultBlockState();
            return Blocks.ANDESITE.defaultBlockState();
        }
        if(a.limb()||a.part()==PenglaiAo.Part.TAIL){
            double ridge=Math.abs(Math.sin(a.u()*23+a.v()*11));
            if(ridge<.09&&a.weight()>.45)return Blocks.DEEPSLATE.defaultBlockState();
        }
        return (hash==0?Blocks.TUFF:Blocks.ANDESITE).defaultBlockState();
    }
}

