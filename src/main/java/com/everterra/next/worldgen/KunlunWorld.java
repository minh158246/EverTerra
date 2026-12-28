package com.everterra.next.worldgen;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Constrained closed lakes and local weather. Sources only occupy measured interior depressions. */
public final class KunlunWorld {
    private static final Map<ServerLevel,KunlunRegion> MODELS=new WeakHashMap<>();
    private record StormSchedule(int mode,long next){}
    private record RecentBurst(BlockPos center,long tick){}
    private record NearbyStorm(ServerLevel level,BlockPos observer,BlockPos anchor,long expires){}
    private static final Map<ServerPlayer,NearbyStorm> NEARBY_STORM=new WeakHashMap<>();
    private static final int STORM_VIEW_RADIUS=160;
    private static final Map<ServerPlayer,StormSchedule> NEXT_BOLT=new WeakHashMap<>();
    private static final Map<ServerLevel,List<RecentBurst>> RECENT=new WeakHashMap<>();
    private static final boolean TRACE=Boolean.getBoolean("everterra.kunlun.trace");
    public static final ResourceKey<Biome> THUNDER=key(KunlunRegion.Zone.THUNDER),THERMAL=key(KunlunRegion.Zone.THERMAL),SALT=key(KunlunRegion.Zone.SALT);
    private KunlunWorld(){}
    private static ResourceKey<Biome> key(KunlunRegion.Zone v){return ResourceKey.create(Registries.BIOME,Identifier.parse("everterra_next:"+v.id));}
    private static KunlunRegion model(ServerLevel l){synchronized(MODELS){return MODELS.computeIfAbsent(l,level->new KunlunRegion(level.getSeed()));}}
    public static KunlunRegion.Zone zoneAt(ServerLevel level,int x,int z){if(!PlanetTerrainDensity.usesKunlun(level.getChunkSource().getGenerator()))return null;var s=model(level).sample(x,z);if(s.weight()<.34)return null;var state=level.getChunkSource().randomState();float base=state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-63;if(!s.active(base))return null;return s.zone(state.sampleBlockValueUncached(PlanetTerrainDensity.KUNLUN_HEIGHT,x,0,z),base);}
    /** Blended highland constraint: zero away from Kunlun, one at its inland core. */
    public static double riverConstraint(ServerLevel level,int x,int z){
        if(!PlanetTerrainDensity.usesKunlun(level.getChunkSource().getGenerator()))return 0;
        var s=model(level).sample(x,z);if(s.weight()<.12)return 0;
        var state=level.getChunkSource().randomState();
        float base=state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-PlanetTerrainDensity.SEA_LEVEL;
        return s.blend(base);
    }
    public static boolean specialPoolChunk(ServerLevel level,net.minecraft.world.level.ChunkPos pos){
        if(!PlanetTerrainDensity.usesKunlun(level.getChunkSource().getGenerator()))return false;
        var m=model(level);
        for(int x:new int[]{pos.getMinBlockX(),pos.getMiddleBlockX(),pos.getMaxBlockX()})
        for(int z:new int[]{pos.getMinBlockZ(),pos.getMiddleBlockZ(),pos.getMaxBlockZ()}){
            var s=m.sample(x,z);if(s.salt()>.04||s.spring()>.04)return true;
        }
        return false;
    }
    public static boolean protectedPoolColumn(ServerLevel level,int x,int z){
        var s=model(level).sample(x,z);
        return s.weight()>.34&&(s.salt()>.08||s.spring()>.09);
    }
    public static boolean saline(ServerLevel level,BlockPos pos){return level.getBiome(pos).is(SALT)&&level.getFluidState(pos).is(FluidTags.WATER);}
    public static boolean thermal(ServerLevel level,BlockPos pos){return level.getBiome(pos).is(THERMAL)&&level.getFluidState(pos).is(FluidTags.WATER);}
    public static boolean fillPools(WorldGenRegion world){
        var level=world.getLevel();if(!PlanetTerrainDensity.usesKunlun(level.getChunkSource().getGenerator()))return false;
        var model=model(level);var pos=world.getCenter();
        var center=model.sample(pos.getMiddleBlockX(),pos.getMiddleBlockZ());
        if(center.weight()<.20)return false;
        var state=level.getChunkSource().randomState();
        boolean changed=false;var block=new BlockPos.MutableBlockPos();
        for(int z=pos.getMinBlockZ();z<=pos.getMaxBlockZ();z++)for(int x=pos.getMinBlockX();x<=pos.getMaxBlockX();x++){
            var s=model.sample(x,z);
            if(s.salt()<.69&&s.spring()<.88)continue;
            float base=state.sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-PlanetTerrainDensity.SEA_LEVEL;
            if(!s.active(base))continue;
            boolean spring=s.spring()>=.88;
            int target=spring?s.springWater():s.saltWater();
            int bed=world.getHeight(Heightmap.Types.OCEAN_FLOOR,x,z)-1;
            if(bed>=target||bed<target-10)continue;
            if(spring){
                // Do not seed water outside the engineered hollow, even if another
                // terrain/surface feature has made a low spot in an outer mask.
                double h=state.sampleBlockValueUncached(PlanetTerrainDensity.KUNLUN_HEIGHT,x,0,z);
                if(h>target+.5||h<target-9)continue;
                if(s.blend(base)<.87)continue;
            }
            // No upward terrain replacement: fill only air and existing water inside the rim.
            boolean columnChanged=false; for(int y=bed+1;y<=target;y++){
                block.set(x,y,z);
                if(!world.getBlockState(block).isAir()&&!world.getFluidState(block).is(FluidTags.WATER))continue;
                columnChanged|=world.setBlock(block,Blocks.WATER.defaultBlockState(),2,0);
            }
            changed|=columnChanged; if(columnChanged&&world.getBlockState(block.set(x,bed,z)).isSolidRender())world.setBlock(block,Blocks.CALCITE.defaultBlockState(),2,0);
        }
        return changed;
    }
    /** Coordinate-stable, fine surface mineral transitions. Never modifies pool water or
     * channel beds, and writes only to the chunk currently being built. */
    public static boolean detailSurface(WorldGenRegion world){
        var level=world.getLevel();
        if(!PlanetTerrainDensity.usesKunlun(level.getChunkSource().getGenerator()))return false;
        var chunk=world.getCenter();var model=model(level);
        if(model.sample(chunk.getMiddleBlockX(),chunk.getMiddleBlockZ()).weight()<.25)return false;
        long seed=world.getSeed();
        boolean changed=false;
        var candidates=new ArrayList<BlockPos>();
        var scores=new HashMap<BlockPos,Double>();
        for(int z=chunk.getMinBlockZ();z<=chunk.getMaxBlockZ();z++)for(int x=chunk.getMinBlockX();x<=chunk.getMaxBlockX();x++){
            var s=model.sample(x,z);if(s.weight()<.34)continue;
            int y=world.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)-1;
            var p=new BlockPos(x,y,z);var original=world.getBlockState(p);
            if(!world.getBlockState(p.above()).isAir()||!surfaceRock(original)||y<76)continue;
            var biome=world.getBiome(p.above());
            int slope=0;
            for(var d:net.minecraft.core.Direction.Plane.HORIZONTAL){
                int nx=x+d.getStepX(),nz=z+d.getStepZ();
                if(nx<chunk.getMinBlockX()||nx>chunk.getMaxBlockX()||nz<chunk.getMinBlockZ()||nz>chunk.getMaxBlockZ())continue;
                slope=Math.max(slope,Math.abs(y+1-world.getHeight(Heightmap.Types.WORLD_SURFACE,nx,nz)));
            }
            double mix=.63*noise2(seed,x,z,19,0x5ab34L)+.37*noise2(seed,x,z,7,0x63f5L);
            double grains=noise2(seed,x,z,4,0x98d3L);
            net.minecraft.world.level.block.state.BlockState replacement=null;
            if(biome.is(key(KunlunRegion.Zone.SCREE))){
                replacement=(slope>=4?Blocks.STONE:mix<-.18?Blocks.ANDESITE:mix<.35?Blocks.GRAVEL:mix<.47?Blocks.COBBLESTONE:Blocks.STONE).defaultBlockState();
                if(y>214&&mix>.57)replacement=Blocks.SNOW_BLOCK.defaultBlockState();
            }else if(biome.is(key(KunlunRegion.Zone.GLACIER))){
                replacement=(slope>=4&&mix<.40?Blocks.STONE:mix<-.37?Blocks.PACKED_ICE:mix<-.23&&grains<-.2?Blocks.BLUE_ICE:Blocks.SNOW_BLOCK).defaultBlockState();
            }else if(biome.is(key(KunlunRegion.Zone.JADE))){
                // Pale calcite/diorite flecks within a rocky gorge rather than entire white hills.
                double intensity=KunlunRegion.smooth(.30,.62,s.jade());
                replacement=(mix<-.27*intensity-.16?Blocks.CALCITE:mix<-.10?Blocks.DIORITE:mix>.50&&grains>.10?Blocks.GRANITE:Blocks.STONE).defaultBlockState();
            }else if(biome.is(THERMAL)){
                double rim=s.spring();
                if(y<=s.springWater()+3&&rim>.52)
                    replacement=(mix<-.38&&grains<.25?Minerals.YELLOW:mix<.32?Blocks.CALCITE:Minerals.WHITE).defaultBlockState();
                else replacement=(slope>=3?Blocks.STONE:rim>.55&&mix<-.36?Blocks.CALCITE:mix<-.33?Blocks.COARSE_DIRT:Blocks.GRASS_BLOCK).defaultBlockState();
            }else if(biome.is(SALT)){
                double rim=s.salt();
                replacement=(y<=s.saltWater()+3&&rim>.49&&mix<.50?Blocks.CALCITE:mix<.04?Minerals.WHITE:mix<.50?Minerals.LIGHT_GRAY:Blocks.GRAVEL).defaultBlockState();
            }else if(biome.is(THUNDER)){
                // Scattered dark rock outcrops fade into the adjacent grassland.
                double dark=KunlunRegion.smooth(.25,.66,s.thunder());
                replacement=(mix<-.30+.36*dark?Blocks.BLACKSTONE:mix<-.10+.32*dark?Blocks.BASALT:slope>=4||mix<.10+.15*dark?Blocks.STONE:mix<.32?Blocks.GRAVEL:Blocks.GRASS_BLOCK).defaultBlockState();
            }else if(biome.is(key(KunlunRegion.Zone.FOOTHILLS))||biome.is(key(KunlunRegion.Zone.MEADOW))){
                double fringe=KunlunRegion.smooth(.10,.25,s.thunder());
                replacement=(slope>=4?Blocks.STONE:fringe>.35&&mix<-.28-.15*(1-fringe)?Blocks.BLACKSTONE:mix<-.44?Blocks.GRAVEL:mix<-.25?Blocks.COARSE_DIRT:Blocks.GRASS_BLOCK).defaultBlockState();
            }
            if(replacement!=null&&!replacement.equals(original))changed|=world.setBlock(p,replacement,2,0);
            // Sparse talus blocks provide debris at the foot of cliffs. Not gravel
            // pillars: every boulder has solid support and a suitably gentle ledge.
            if(biome.is(key(KunlunRegion.Zone.SCREE))&&slope>=1&&slope<=3&&mix<.25&&hash01(seed,x,z,0x888aL)<.013&&world.getBlockState(p).isSolidRender())
                changed|=world.setBlock(p.above(),Blocks.COBBLESTONE.defaultBlockState(),2,0);
            if(!biome.is(THUNDER)||y<90||y>174||s.thunder()<.30||x==chunk.getMinBlockX()||x==chunk.getMaxBlockX()||z==chunk.getMinBlockZ()||z==chunk.getMaxBlockZ())continue;
            var rock=world.getBlockState(p);
            if(!outcropRock(rock))continue;
            // Prefer a visible rocky ledge where the deposit is reachable from the slope.
            double score=slope*1.8+Math.abs(mix)+hash01(seed,x,z,0x8b31L);
            candidates.add(p);scores.put(p,score);
        }
        // One sparse exposed cluster in approximately two of every five eligible chunks.
        // The buried placement count is reduced to keep total abundance near Emerald.
        if(com.everterra.next.ModuleRuntime.mythology()&&!candidates.isEmpty()&&hash01(seed,chunk.x(),chunk.z(),0x57a4L)<.42){
            candidates.sort(Comparator.comparingDouble((BlockPos p)->scores.get(p)).reversed());
            var lead=candidates.getFirst();
            var ore=com.everterra.next.mining.StormveinWorld.ORE.defaultBlockState().setValue(com.everterra.next.mining.StormveinWorld.NATURAL,true);
            int placed=0;
            for(var p:candidates){
                if(placed>=3)break;if(p.distSqr(lead)>6)continue;
                if(!world.getBlockState(p.above()).isAir()||!outcropRock(world.getBlockState(p)))continue;
                if(world.setBlock(p,ore,2,0)){changed=true;placed++;}
            }
            if(placed>0&&outcropRock(world.getBlockState(lead.below())))changed|=world.setBlock(lead.below(),ore,2,0);
        }
        return changed;
    }
    private static final class Minerals {
        private static net.minecraft.world.level.block.Block block(String id){return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:"+id));}
        static final net.minecraft.world.level.block.Block YELLOW=block("yellow_terracotta"),WHITE=block("white_terracotta"),LIGHT_GRAY=block("light_gray_terracotta");
    }
    private static boolean outcropRock(net.minecraft.world.level.block.state.BlockState s){
        return s.is(Blocks.STONE)||s.is(Blocks.ANDESITE)||s.is(Blocks.DIORITE)||s.is(Blocks.GRANITE)||s.is(Blocks.BASALT)||s.is(Blocks.BLACKSTONE);
    }
    private static boolean surfaceRock(net.minecraft.world.level.block.state.BlockState s){
        return outcropRock(s)||s.is(Blocks.GRAVEL)||s.is(Blocks.GRASS_BLOCK)||s.is(Blocks.DIRT)||s.is(Blocks.COARSE_DIRT)
               ||s.is(Blocks.CALCITE)||s.is(Minerals.WHITE)||s.is(Minerals.LIGHT_GRAY)||s.is(Minerals.YELLOW)
               ||s.is(Blocks.SNOW_BLOCK)||s.is(Blocks.PACKED_ICE)||s.is(Blocks.BLUE_ICE);
    }
    private static double hash01(long seed,int x,int z,long salt){
        long h=seed^net.minecraft.util.Mth.getSeed(x,0,z)^salt;
        h=(h^(h>>>30))*0xbf58476d1ce4e5b9L;h=(h^(h>>>27))*0x94d049bb133111ebL;h^=h>>>31;return (h>>>11)*0x1.0p-53;
    }
    private static double noise2(long seed,int x,int z,int cell,long salt){
        int ix=Math.floorDiv(x,cell),iz=Math.floorDiv(z,cell);
        double a=Math.floorMod(x,cell)/(double)cell,b=Math.floorMod(z,cell)/(double)cell;
        a=a*a*(3-2*a);b=b*b*(3-2*b);
        return 2*net.minecraft.util.Mth.lerp(b,net.minecraft.util.Mth.lerp(a,hash01(seed,ix,iz,salt),hash01(seed,ix+1,iz,salt)),
               net.minecraft.util.Mth.lerp(a,hash01(seed,ix,iz+1,salt),hash01(seed,ix+1,iz+1,salt)))-1;
    }
    public static void register(){ServerTickEvents.END_LEVEL_TICK.register(KunlunWorld::tick);}
    private static void tick(ServerLevel level){
        if(!PlanetTerrainDensity.usesKunlun(level.getChunkSource().getGenerator())||level.getGameTime()%5!=0)return;
        long now=level.getGameTime();
        for(ServerPlayer p:level.players()){
            if(!p.isAlive())continue;
            BlockPos pos=p.blockPosition();var biome=level.getBiome(pos);
            if(now%10==0&&biome.is(THERMAL)){
                for(int i=0;i<8;i++){
                    int x=pos.getX()+level.getRandom().nextInt(37)-18,z=pos.getZ()+level.getRandom().nextInt(37)-18;
                    if(!level.hasChunk(x>>4,z>>4))continue;
                    int y=level.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
                    if(level.getBiome(new BlockPos(x,y,z)).is(THERMAL)&&level.getFluidState(new BlockPos(x,y-1,z)).isSource()&&level.getFluidState(new BlockPos(x,y-1,z)).is(FluidTags.WATER))
                        {
                         level.sendParticles(ParticleTypes.CLOUD,x+.5,y+.2,z+.5,3,.42,.16,.42,.022);
                         level.sendParticles(ParticleTypes.CLOUD,x+.5,y+.25,z+.5,0,0,.095,0,1);
                     }
                }
            }
            if(!com.everterra.next.ModuleRuntime.ocean()) continue;
            BlockPos anchor=stormAnchor(level,p,pos,now);
            if(anchor==null){NEXT_BOLT.remove(p);continue;}
            int mode=weatherMode(level);
            var rng=level.getRandom();var schedule=NEXT_BOLT.get(p);
            // Entering the valley or changing weather gets an immediate, short warning delay.
            if(schedule==null||schedule.mode()!=mode){NEXT_BOLT.put(p,new StormSchedule(mode,now+15+rng.nextInt(16)));continue;}
            if(now<schedule.next())continue;
            NEXT_BOLT.put(p,new StormSchedule(mode,now+interval(mode,rng)));
            // One burst serves all observers within 100 blocks, avoiding duplicate storms on multiplayer.
            var recent=RECENT.computeIfAbsent(level,k->new ArrayList<>());
            recent.removeIf(r->now-r.tick()>80);
            if(recent.stream().anyMatch(r->now-r.tick()<32&&horizontalDistanceSquared(r.center(),anchor)<10000))continue;
            int spawned=spawnBurst(level,anchor,mode);
            if(spawned>0){recent.add(new RecentBurst(anchor.immutable(),now));if(TRACE)com.everterra.next.EverTerraNext.LOGGER.info("KUNLUN STORM mode={} tick={} count={} observerInside={} anchor={}",mode,now,spawned,biome.is(THUNDER),anchor);}
        }
    }
    private static int horizontalDistanceSquared(BlockPos a,BlockPos b){
        int dx=a.getX()-b.getX(),dz=a.getZ()-b.getZ();return dx*dx+dz*dz;
    }
    private static BlockPos surfaceThunder(ServerLevel level,int x,int z){
        if(!level.hasChunk(x>>4,z>>4))return null;
        var p=new BlockPos(x,level.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z),z);
        return level.getBiome(p).is(THUNDER)&&level.canSeeSky(p)?p:null;
    }
    /** The storm belongs to loaded valley terrain, not to the observer's own biome.
     * Scan nearby loaded columns only; do not generate or ticket distant chunks. */
    private static BlockPos stormAnchor(ServerLevel level,ServerPlayer player,BlockPos observer,long now){
        var direct=surfaceThunder(level,observer.getX(),observer.getZ());
        if(direct!=null){NEARBY_STORM.remove(player);return direct;}
        var cached=NEARBY_STORM.get(player);
        if(cached!=null&&cached.level()==level&&now<cached.expires()&&horizontalDistanceSquared(cached.observer(),observer)<256){
            var a=cached.anchor();
            if(a==null)return null;
            if(horizontalDistanceSquared(a,observer)<=STORM_VIEW_RADIUS*STORM_VIEW_RADIUS&&level.hasChunk(a.getX()>>4,a.getZ()>>4))return a;
        }
        BlockPos best=null;int bestDist=STORM_VIEW_RADIUS*STORM_VIEW_RADIUS+1;
        int cx=observer.getX()>>4,cz=observer.getZ()>>4;
        for(int dz=-10;dz<=10;dz++)for(int dx=-10;dx<=10;dx++){
            int x=((cx+dx)<<4)+8,z=((cz+dz)<<4)+8;
            int ax=x-observer.getX(),az=z-observer.getZ(),dist=ax*ax+az*az;
            if(dist>=bestDist)continue;
            var candidate=surfaceThunder(level,x,z);
            if(candidate!=null){best=candidate;bestDist=dist;}
        }
        NEARBY_STORM.put(player,new NearbyStorm(level,observer.immutable(),best,now+30));
        return best;
    }
    /** Weather modes: 0 dry, 1 rain, 2 thunderstorm. All regional bolts are natural, never arcane. */
    public static int weatherMode(ServerLevel level){return level.isThundering()||level.getThunderLevel(1)>.20f?2:level.isRaining()||level.getRainLevel(1)>.20f?1:0;}
    public static int interval(int mode,net.minecraft.util.RandomSource rng){return mode==2?42+rng.nextInt(43):mode==1?70+rng.nextInt(61):100+rng.nextInt(81);}
    public static int burstSize(int mode,net.minecraft.util.RandomSource rng){return mode==2?4+rng.nextInt(7):1+rng.nextInt(3);}
    public static int spawnBurst(ServerLevel level,BlockPos center,int mode){
        if(!PlanetTerrainDensity.usesKunlun(level.getChunkSource().getGenerator())||!level.getBiome(center).is(THUNDER))return 0;
        var rng=level.getRandom();int wanted=burstSize(mode,rng),spawned=0;
        List<BlockPos> struck=new ArrayList<>();
        for(int i=0;i<220&&spawned<wanted;i++){
            // Distributed around the observer; no forced targeting of a player and no chunk loads.
            int radius=i<160?55:78;
            int x=center.getX()+rng.nextInt(radius*2+1)-radius,z=center.getZ()+rng.nextInt(radius*2+1)-radius;
            int dx=x-center.getX(),dz=z-center.getZ(),dist=dx*dx+dz*dz;
            if(dist<64||dist>radius*radius||!level.hasChunk(x>>4,z>>4))continue;
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING,x,z);var target=new BlockPos(x,y,z);
            if(!level.canSeeSky(target)||!level.getBiome(target).is(THUNDER))continue;
            if(struck.stream().anyMatch(p->(p.getX()-x)*(p.getX()-x)+(p.getZ()-z)*(p.getZ()-z)<49))continue;
            var bolt=EntityTypes.LIGHTNING_BOLT.create(level,EntitySpawnReason.TRIGGERED);
            if(bolt==null)continue;
            if(bolt instanceof com.everterra.next.mining.LightningStyle style)style.everterra$setStormStrength(mode==2?2:1);
            bolt.snapTo(Vec3.atBottomCenterOf(target));
            // Preserve thunder effects, but avoid stacking ten identical extremely loud sounds at once.
            if(spawned>=2)bolt.setSilent(true);
            if(level.addFreshEntity(bolt)){struck.add(target);spawned++;}
        }
        if(spawned>0)WorldSounds.thunder(level,center,mode==2);
        return spawned;
    }}



