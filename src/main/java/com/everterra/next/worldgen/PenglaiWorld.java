package com.everterra.next.worldgen;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;
import java.util.*;

/** World-generation writes are confined to each owning chunk. Water sources are actual fluid,
 * and the healing effect is restricted to the natural spring, not arbitrary placed water. */
public final class PenglaiWorld {
    private static final Map<ServerLevel,PenglaiRegion> MODELS=new WeakHashMap<>();
    private static final Map<ServerPlayer,Integer> SOAK=new WeakHashMap<>();
    private static final boolean TRACE=Boolean.getBoolean("everterra.kunlun.trace");
    public static final ResourceKey<Biome> SPIRIT=key(PenglaiRegion.Zone.SPIRIT_SPRINGS),SEA=key(PenglaiRegion.Zone.VEILED_SEA);
    private static ResourceKey<Biome> key(PenglaiRegion.Zone z){return ResourceKey.create(Registries.BIOME,Identifier.parse("everterra_next:"+z.id));}
    public static PenglaiRegion model(ServerLevel l){synchronized(MODELS){return MODELS.computeIfAbsent(l,v->new PenglaiRegion(v.getSeed()));}}
    private static double base(ServerLevel l,int x,int z){return l.getChunkSource().randomState().sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-63;}
    public static boolean islandChunk(ServerLevel l,net.minecraft.world.level.ChunkPos c){
        if(!PlanetTerrainDensity.usesMythic(l.getChunkSource().getGenerator()))return false;
        var s=model(l).sample(c.getMiddleBlockX(),c.getMiddleBlockZ());return (s.uplift()>.05||s.ao().weight()>.1)&&s.oceanGate(base(l,c.getMiddleBlockX(),c.getMiddleBlockZ()))>.2;
    }
    public static boolean protectedColumn(ServerLevel l,int x,int z){
        var s=model(l).sample(x,z);return (s.uplift()>.08||s.ao().weight()>.12)&&s.oceanGate(base(l,x,z))>.2;
    }
    public static boolean isSpirit(ServerLevel l,BlockPos p){
        if(!PlanetTerrainDensity.usesMythic(l.getChunkSource().getGenerator())||!l.getBiome(p).is(SPIRIT)||!l.getFluidState(p).is(FluidTags.WATER))return false;
        var s=model(l).sample(p.getX(),p.getZ());return s.spring()>.87&&s.oceanGate(base(l,p.getX(),p.getZ()))>.9&&p.getY()>=s.springWater()-6&&p.getY()<=s.springWater();
    }
    public static boolean fill(WorldGenRegion world){
        var level=world.getLevel();if(!PlanetTerrainDensity.usesMythic(level.getChunkSource().getGenerator()))return false;
        var model=model(level);var c=world.getCenter();int mx=c.getMiddleBlockX(),mz=c.getMiddleBlockZ();
        if(model.sample(mx,mz).weight()<.30&&!model.ao(mx,mz).present())return false;
        boolean changed=PenglaiAoWorld.paint(world,model);int filled=0,archBlocks=0;
        for(int z=c.getMinBlockZ();z<=c.getMaxBlockZ();z++)for(int x=c.getMinBlockX();x<=c.getMaxBlockX();x++){
            var s=model.sample(x,z);if(s.spring()<.88||s.oceanGate(base(level,x,z))<.95)continue;
            int stage=s.springWater(),bed=world.getHeight(Heightmap.Types.OCEAN_FLOOR,x,z)-1;
            if(bed>=stage||bed<stage-9)continue;
            double h=level.getChunkSource().randomState().sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z);
            if(h>stage+.5||h<stage-9)continue;
            boolean column=false;
            for(int y=bed+1;y<=stage;y++){var p=new BlockPos(x,y,z);if(world.getBlockState(p).isAir()||world.getFluidState(p).is(FluidTags.WATER))column|=world.setBlock(p,Blocks.WATER.defaultBlockState(),2,0);}
            if(column){changed=true;filled++;if(world.getBlockState(new BlockPos(x,bed,z)).isSolidRender())world.setBlock(new BlockPos(x,bed,z),Blocks.CALCITE.defaultBlockState(),2,0);}
        }
        if(TRACE&&filled>0)com.everterra.next.EverTerraNext.LOGGER.info("PENGLAI SPRING seed={} chunk={} filledColumns={}",level.getSeed(),c,filled);
        // A marine erosion arch cut through only the dedicated narrow tower.
        for(int z=c.getMinBlockZ();z<=c.getMaxBlockZ();z++)for(int x=c.getMinBlockX();x<=c.getMaxBlockX();x++){
            var arch=model.arch(x,z);if(arch==null||base(level,x,z)>-20)continue;
            for(int y=60;y<=73;y++){
                double ellipse=Math.pow(arch.cross()/arch.halfWidth(),2)+Math.pow((y-66)/8.8,2);
                if(ellipse>=1)continue;
                var p=new BlockPos(x,y,z);var existing=world.getBlockState(p);
                if(!existing.isSolidRender())continue;
                if(world.setBlock(p,y<63?Blocks.WATER.defaultBlockState():Blocks.AIR.defaultBlockState(),2,0)){changed=true;archBlocks++;}
            }
        }
        if(TRACE&&archBlocks>0)com.everterra.next.EverTerraNext.LOGGER.info("PENGLAI ARCH seed={} chunk={} carved={}",level.getSeed(),c,archBlocks);
        for(var falls:model.nearbyFalls(mx,mz)){
            if((falls.x()>>4)!=c.x()||(falls.z()>>4)!=c.z()||base(level,falls.x(),falls.z())>-18)continue;
            BlockPos best=null;int drop=0;
            for(int dz=-3;dz<=3;dz++)for(int dx=-3;dx<=3;dx++){
                int x=falls.x()+dx,z=falls.z()+dz;
                if(x<=c.getMinBlockX()||x>=c.getMaxBlockX()||z<=c.getMinBlockZ()||z>=c.getMaxBlockZ())continue;
                int y=world.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
                if(y<88||y>180)continue;
                var s=model.sample(x,z);if(s.spring()>.10)continue;
                var p=new BlockPos(x,y,z);if(!world.getBlockState(p).isAir()||!world.getBlockState(p.below()).isSolidRender())continue;
                for(var d:Direction.Plane.HORIZONTAL){
                    int fall=y-world.getHeight(Heightmap.Types.WORLD_SURFACE,x+d.getStepX(),z+d.getStepZ());
                    if(fall>drop){drop=fall;best=p;}
                }
            }
            if(best!=null&&drop>=2){
                changed|=world.setBlock(best,Blocks.WATER.defaultBlockState(),2,0);
                world.scheduleTick(best,Fluids.WATER,Fluids.WATER.getTickDelay(world));
                if(TRACE)com.everterra.next.EverTerraNext.LOGGER.info("PENGLAI WATERFALL seed={} island={} source={} ledgeDrop={}",level.getSeed(),falls.island(),best,drop);
            }
        }
        // Long, narrow connected watercourses projected onto the natural descent.
        // Cut only the channel; preserve the adjacent untouched stone and grass.
        int stream=0;
        for(var column:model.streamColumns(c.x(),c.z())){
            int x=column.x(),z=column.z(),y=column.y();
            if(y<=62||base(level,x,z)>-18)continue;
            int top=world.getHeight(Heightmap.Types.OCEAN_FLOOR,x,z)-1;
            if(top-y>13||y-top>4)continue;
            var bed=new BlockPos(x,y-1,z);
            if(!world.getBlockState(bed).isSolidRender()){
                for(int yy=Math.max(top+1,y-3);yy<y;yy++)world.setBlock(new BlockPos(x,yy,z),Blocks.STONE.defaultBlockState(),2,0);
            }
            world.setBlock(bed,Blocks.GRAVEL.defaultBlockState(),2,0);
            for(int yy=y;yy<=Math.min(top,y+13);yy++)world.setBlock(new BlockPos(x,yy,z),Blocks.AIR.defaultBlockState(),2,0);
            var source=new BlockPos(x,y,z);world.setBlock(source,Blocks.WATER.defaultBlockState(),2,0);
            for(int yy=y+1;yy<=Math.min(y+10,column.fallingTop());yy++){
                var falling=new BlockPos(x,yy,z);
                if(world.getBlockState(falling).isAir())world.setBlock(falling,Blocks.WATER.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL,8),2,0);
            }
            world.scheduleTick(source,Fluids.WATER,Fluids.WATER.getTickDelay(world));stream++;changed=true;
        }
        if(TRACE&&stream>0)com.everterra.next.EverTerraNext.LOGGER.info("PENGLAI CASCADE seed={} chunk={} columns={}",level.getSeed(),c,stream);
        // A small natural crystalline outcrop, separate from the buried Cloudjade feature.
        var oreModel=com.everterra.next.ModuleRuntime.mythology()?com.everterra.next.mining.PenglaiRelicsWorld.ORE:null;
        if(oreModel!=null&&model.sample(mx,mz).uplift()>.3){
            var random=net.minecraft.util.RandomSource.create(level.getSeed()^net.minecraft.util.Mth.getSeed(c.x(),0x434c4f55,c.z()));
            if(random.nextDouble()<.33){
                BlockPos best=null;int bestSlope=0;
                for(int i=0;i<24;i++){
                    int x=c.getMinBlockX()+1+random.nextInt(14),z=c.getMinBlockZ()+1+random.nextInt(14),y=world.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)-1;
                    if(y<84||y>215||base(level,x,z)>-18)continue;
                    var p=new BlockPos(x,y,z);var biome=world.getBiome(p.above());
                    if(!biome.is(key(PenglaiRegion.Zone.CELESTIAL_PEAKS))&&!biome.is(key(PenglaiRegion.Zone.FANGZHANG_CLIFFS))&&!biome.is(key(PenglaiRegion.Zone.CLOUD_TERRACES)))continue;
                    var stone=world.getBlockState(p);if(!world.getBlockState(p.above()).isAir()||!(stone.is(Blocks.STONE)||stone.is(Blocks.ANDESITE)||stone.is(Blocks.DIORITE)||stone.is(Blocks.CALCITE)))continue;
                    int slope=1;for(var d:Direction.Plane.HORIZONTAL)slope=Math.max(slope,y+1-world.getHeight(Heightmap.Types.WORLD_SURFACE,x+d.getStepX(),z+d.getStepZ()));
                    if(slope>bestSlope){bestSlope=slope;best=p;}
                }
                if(best!=null){changed|=world.setBlock(best,oreModel.defaultBlockState(),2,0);if(world.getBlockState(best.below()).is(Blocks.STONE))changed|=world.setBlock(best.below(),oreModel.defaultBlockState(),2,0);}
            }
        }
        if(com.everterra.next.ModuleRuntime.mythology()){changed|=PenglaiStructureWorld.place(world);changed|=PenglaiDiscoveryWorld.place(world,model);}
        return changed;
    }
        public static PenglaiRegion.Wind drift(ServerLevel l,BlockPos pos){
        if(!PlanetTerrainDensity.usesMythic(l.getChunkSource().getGenerator())||!l.hasChunkAt(pos)||!l.getBiome(pos).is(SEA)||!l.getFluidState(pos).is(FluidTags.WATER))return new PenglaiRegion.Wind(0,0,0);
        return model(l).wind(pos.getX(),pos.getZ());
    }
    public static void register(){PenglaiAoWorld.register();if(com.everterra.next.ModuleRuntime.mythology())PenglaiDiscoveryWorld.register();ServerTickEvents.END_LEVEL_TICK.register(PenglaiWorld::tick);}
    private static void tick(ServerLevel l){
        if(!PlanetTerrainDensity.usesMythic(l.getChunkSource().getGenerator())||l.getGameTime()%20!=0)return;
        for(var p:l.players()){
            if(!p.isAlive()||p.isCreative()||p.isSpectator()){SOAK.remove(p);continue;}
            var pos=p.blockPosition();
            if(Math.abs(p.getY()-l.getSeaLevel())<12&&l.getBiome(pos).is(SEA)){
                var wind=model(l).wind(pos.getX(),pos.getZ());
                if(wind.shelter()>.75){
                    for(int i=0;i<3;i++){
                        int xx=pos.getX()+l.getRandom().nextInt(19)-9,zz=pos.getZ()+l.getRandom().nextInt(19)-9;
                        var q=new BlockPos(xx,l.getSeaLevel()-1,zz);
                        if(l.hasChunkAt(q)&&l.getBiome(q).is(SEA)&&l.getFluidState(q).is(FluidTags.WATER)&&l.getBlockState(q.above()).isAir())
                            l.sendParticles(net.minecraft.core.particles.ParticleTypes.BUBBLE_POP,xx+.5,l.getSeaLevel()-.02,zz+.5,2,.35,0,.35,.008);
                    }
                }
            }
            if(!isSpirit(l,pos)){SOAK.remove(p);continue;}
            int seconds=SOAK.merge(p,1,Integer::sum);
            if(seconds>=4){
                if(!p.hasEffect(MobEffects.REGENERATION))p.addEffect(new MobEffectInstance(MobEffects.REGENERATION,100,0,true,false));
                if(seconds>=8)SOAK.put(p,4);
            }
        }
    }
}





