package com.everterra.next.worldgen;

import com.everterra.next.mining.OlympianStatues;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Seed-owned sites for the three distinct Olympian encounters. Only loaded,
 * positively identified court floors may awaken a boss; original shrine
 * locations and old save chunks cannot accidentally become encounter sites.
 */
public final class OlympianMiniBossSites {
    private OlympianMiniBossSites() {}
    public record Site(String kind, BlockPos floor, int halfWidth, int halfDepth) {
        public BlockPos spawn(){return floor.above();}
        public boolean contains(BlockPos at,int margin){
            return Math.abs((long)at.getX()-floor.getX())<=halfWidth+margin
                && Math.abs((long)at.getZ()-floor.getZ())<=halfDepth+margin
                && at.getY()>=floor.getY()-4 && at.getY()<=floor.getY()+48+margin;
        }
        public boolean generated(ServerLevel level){
            // An asymmetric two-block paving signature, not a separate block
            // entity or spawner. The marker remains flush with the arena.
            if(!level.hasChunkAt(floor)||!level.hasChunkAt(floor.east()))return false;
            return switch(kind){
                case "zeus" -> level.getBlockState(floor).is(Blocks.GOLD_BLOCK)&&level.getBlockState(floor.east()).is(Blocks.CHISELED_QUARTZ_BLOCK);
                case "poseidon" -> level.getBlockState(floor).is(Blocks.DARK_PRISMARINE)&&level.getBlockState(floor.east()).is(Blocks.SEA_LANTERN);
                case "hades" -> level.getBlockState(floor).is(Blocks.CHISELED_POLISHED_BLACKSTONE)&&level.getBlockState(floor.east()).is(Blocks.CRYING_OBSIDIAN);
                default -> false;
            };
        }
    }
    private static final int ZEUS_Z=72, POSEIDON_Z=65;
    public static Site fromTemple(OlympusRegion.Site s){
        return switch(s.kind()){
            case 0 -> new Site("zeus",new BlockPos(s.x(),s.y(),s.z()+ZEUS_Z),43,34);
            case 2 -> new Site("poseidon",new BlockPos(s.x(),s.y(),s.z()+POSEIDON_Z),47,35);
            default -> null;
        };
    }
    public static boolean courtFootprint(int kind,int x,int z){
        int ax=Math.abs(x);
        if(kind==0)return ax<=47&&z>=35&&z<=111&&ax+Math.abs(z-ZEUS_Z)<83
            ||ax<=10&&z>=28&&z<36;
        if(kind==2)return ax<=51&&z>=24&&z<=103&&ax+Math.abs(z-POSEIDON_Z)<87
            ||ax<=9&&z>=17&&z<25;
        return false;
    }
    private static BlockState block(net.minecraft.world.level.block.Block b){return b.defaultBlockState();}
    private static final net.minecraft.world.level.block.Block BRONZE=vanilla("waxed_copper_block"),VERDIGRIS=vanilla("waxed_oxidized_cut_copper"),CONDUCTOR=vanilla("lightning_rod");
    private static net.minecraft.world.level.block.Block vanilla(String id){
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse("minecraft:"+id));
    }
    public static BlockState courtBlock(int kind,int x,int y,int z){
        if(!courtFootprint(kind,x,z)||y<0)return null;
        return kind==0?stormCourt(x,y,z-ZEUS_Z):seaCourt(x,y,z-POSEIDON_Z);
    }
    private static BlockState stormCourt(int x,int y,int z){
        int ax=Math.abs(x),az=Math.abs(z);
        if(y==0){
            if(x==0&&z==0)return block(Blocks.GOLD_BLOCK);
            if(x==1&&z==0)return block(Blocks.CHISELED_QUARTZ_BLOCK);
            if(Math.abs(ax-34)<=1&&az<=28||Math.abs(az-28)<=1&&ax<=34)return block(BRONZE);
            // Diagonal bronze inlays on white marble. No painted attack warning.
            if(ax==az&&az<26||ax+az==27)return block(Blocks.CHISELED_QUARTZ_BLOCK);
            if(ax<=3&&z< -32)return block(Blocks.SMOOTH_QUARTZ);
            if(Math.floorMod(x,9)==0||Math.floorMod(z,9)==0)return block(Blocks.POLISHED_DIORITE);
            return block(Blocks.SMOOTH_QUARTZ);
        }
        // Four isolated tall bronze lightning conductors with deep pedestals.
        double post=Math.hypot(ax-38,az-25);
        if(y<=3&&post<=4.5)return block(y==3?BRONZE:Blocks.CHISELED_QUARTZ_BLOCK);
        if(y>=4&&y<=22&&post<= (y<=5||y>=20?2.5:1.4))
            return block(y%5==0?BRONZE:Blocks.QUARTZ_PILLAR);
        if(y>=23&&y<=25&&post<=2)return block(y==24?Blocks.GOLD_BLOCK:BRONZE);
        if(y==26&&post<.8)return block(CONDUCTOR);
        // Partial, low balustrade and isolated colonnade at outside edges.
        if((ax==45&&az<=28)||(z==36&&ax>=12&&ax<=42)){
            if(y<=2)return block(y==2?Blocks.CHISELED_QUARTZ_BLOCK:Blocks.SMOOTH_QUARTZ);
            if(Math.floorMod(x+z,10)<=1&&y<=7)return block(y==7?BRONZE:Blocks.QUARTZ_PILLAR);
        }
        if(y<=2&&ax>=41&&ax<=44&&az<=21&&Math.floorMod(z+3,12)<8)return block(y==2?Blocks.SMOOTH_QUARTZ:Blocks.POLISHED_DIORITE);
        return null;
    }
    private static boolean reservoir(int x,int z){
        int ax=Math.abs(x);
        // One connected U-shaped reservoir, including the rear crossover.
        // Source surface is contained by a full solid, continuous rim.
        return ax>=35&&ax<=49&&z>=-28&&z<=34||z>=25&&z<=34&&ax<=49;
    }
    private static boolean waterInterior(int x,int z){
        return reservoir(x,z)&&reservoir(x+1,z)&&reservoir(x-1,z)&&reservoir(x,z+1)&&reservoir(x,z-1);
    }
    private static BlockState seaCourt(int x,int y,int z){
        int ax=Math.abs(x),az=Math.abs(z);
        // Preserve source water at y+1, away from the dry central fight floor.
        if(reservoir(x,z)){
            if(y==0)return block(Blocks.DARK_PRISMARINE);
            if(y==1)return block(waterInterior(x,z)?Blocks.WATER:Blocks.PRISMARINE_BRICKS);
            if(y==2&&!waterInterior(x,z)&&((ax==49&&z%7==0)||z==34&&x%7==0))return block(Blocks.SEA_LANTERN);
            return null;
        }
        if(y==0){
            if(x==0&&z==0)return block(Blocks.DARK_PRISMARINE);
            if(x==1&&z==0)return block(Blocks.SEA_LANTERN);
            if(ax==az&&ax<21||ax+az==19)return block(Blocks.DARK_PRISMARINE);
            if(Math.floorMod(x+z,8)==0)return block(Blocks.PRISMARINE_BRICKS);
            return block(Blocks.SMOOTH_QUARTZ);
        }
        // Distinct waterfront lookout pylons frame the arena edge and source basins.
        double p=Math.hypot(ax-31,Math.abs(z-3)-17);
        if(y<=2&&p<=3)return block(Blocks.PRISMARINE_BRICKS);
        if(y>=3&&y<=11&&p<=1.45)return block(y%4==0?VERDIGRIS:Blocks.QUARTZ_PILLAR);
        if(y>=12&&y<=15&&p<=2.1)return block(y==14?Blocks.SEA_LANTERN:VERDIGRIS);
        return null;
    }

    private record Cell(int x,int z){}
    private static final class HadesModel {
        final MythicFrontier frontier;final KunlunRegion kunlun;final PenglaiRegion penglai;
        final Map<Cell,Optional<Site>> cells=new ConcurrentHashMap<>();
        HadesModel(long seed){frontier=new MythicFrontier(seed);kunlun=new KunlunRegion(seed);penglai=new PenglaiRegion(seed);}
    }
    private static final Map<ServerLevel,HadesModel> HADES_MODELS=new WeakHashMap<>();
    private static HadesModel hadesModel(ServerLevel level){
        synchronized(HADES_MODELS){return HADES_MODELS.computeIfAbsent(level,l->new HadesModel(l.getSeed()));}
    }
    private static boolean validFrontier(ServerLevel level){
        return level.dimension().equals(Level.OVERWORLD)
            &&PlanetTerrainDensity.usesMythic(level.getChunkSource().getGenerator());
    }
    public static Site hadesInCell(ServerLevel level,int cx,int cz){
        if(!validFrontier(level))return null;
        var m=hadesModel(level);
        if(m.frontier.realm(cx,cz)!=MythicFrontier.Realm.TARTARUS)return null;
        return m.cells.computeIfAbsent(new Cell(cx,cz),c->Optional.ofNullable(chooseHades(level,m,c.x,c.z))).orElse(null);
    }
    private static double frontierWeight(ServerLevel level,HadesModel m,int x,int z){
        var f=m.frontier.sample(x,z);
        if(f.realm()!=MythicFrontier.Realm.TARTARUS||f.zone()==MythicFrontier.Zone.ABYSS||f.pool()>.025)return 0;
        double base=level.getChunkSource().randomState().sampleBlockValueUncached(PlanetTerrainDensity.HEIGHT,x,0,z)-63;
        return f.blend(base,base>12?m.kunlun.sample(x,z).weight():0,base<-8?m.penglai.sample(x,z).weight():0);
    }
    private static Site chooseHades(ServerLevel level,HadesModel m,int cx,int cz){
        var prior=MythicFrontierWorld.sites(level,cx,cz);
        var state=level.getChunkSource().randomState();
        double best=Double.POSITIVE_INFINITY;Site result=null;
        for(var candidate:m.frontier.candidates(cx,cz)){
            int x=candidate[0],z=candidate[1];
            if(frontierWeight(level,m,x,z)<.94)continue;
            boolean excluded=false;
            for(var s:prior)if(Math.hypot(s.x()-x,s.z()-z)<MythicFrontierWorld.LANDMARK_MIN_SPACING+88){excluded=true;break;}
            if(excluded)continue;
            double h=state.sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,x,0,z),lo=h,hi=h;
            if(h<86||h>230)continue;
            boolean valid=true;
            for(int dx:new int[]{-56,0,56})for(int dz:new int[]{-50,0,50}){
                if(frontierWeight(level,m,x+dx,z+dz)<.92){valid=false;break;}
                double q=state.sampleBlockValueUncached(PlanetTerrainDensity.MYTHIC_HEIGHT,x+dx,0,z+dz);
                lo=Math.min(lo,q);hi=Math.max(hi,q);
            }
            if(!valid||hi-lo>24)continue;
            // Prefer an intact ledge in the ashen spurs rather than the
            // actual Titan prison or nearby lava fissure.
            double score=hi-lo+(m.frontier.sample(x,z).zone()==MythicFrontier.Zone.ASHEN_SPURS?0:5)
                +Math.floorMod(31L*x+z,100)*.001;
            if(score<best){best=score;result=new Site("hades",new BlockPos(x,(int)Math.round((lo+hi)/2),z),43,35);}
        }
        return result;
    }
    public static Site nearestHades(ServerLevel level,BlockPos origin){
        if(!validFrontier(level))return null;
        int span=MythicFrontier.SPAN,cx=Math.floorDiv(origin.getX(),span),cz=Math.floorDiv(origin.getZ(),span);
        Site best=null;long dist=Long.MAX_VALUE;
        for(int r=0;r<=8;r++){
            for(int z=cz-r;z<=cz+r;z++)for(int x=cx-r;x<=cx+r;x++){
                if(Math.max(Math.abs(x-cx),Math.abs(z-cz))!=r)continue;
                var s=hadesInCell(level,x,z);if(s==null)continue;
                long dx=(long)s.floor.getX()-origin.getX(),dz=(long)s.floor.getZ()-origin.getZ(),d=dx*dx+dz*dz;
                if(d<dist&&level.getWorldBorder().isWithinBounds(s.floor)){best=s;dist=d;}
            }
            if(best!=null&&r>=2&&dist<(long)(r-1)*span*(r-1)*span)break;
        }
        return best;
    }
    /** Resolve only the seed-owned local site. Does not request chunk tickets. */
    public static Site at(ServerLevel level,BlockPos at){
        if(!level.dimension().equals(Level.OVERWORLD))return null;
        if(PlanetTerrainDensity.usesOlympus(level.getChunkSource().getGenerator())){
            for(var temple:OlympusRegion.model(level).nearbySites(at.getX(),at.getZ(),16)){
                var s=fromTemple(temple);if(s!=null&&s.contains(at,8)&&s.generated(level))return s;
            }
        }
        if(!validFrontier(level))return null;
        var m=hadesModel(level);
        if(m.frontier.sample(at.getX(),at.getZ()).realm()!=MythicFrontier.Realm.TARTARUS)return null;
        var s=hadesInCell(level,Math.floorDiv(at.getX(),MythicFrontier.SPAN),Math.floorDiv(at.getZ(),MythicFrontier.SPAN));
        return s!=null&&s.contains(at,8)&&s.generated(level)?s:null;
    }
    private static boolean hadesFootprint(int x,int z){return Math.abs(x)<=48&&z>=-45&&z<=41&&Math.abs(x)+Math.abs(z)<=85;}
    static BlockState hadesBlock(int x,int y,int z){
        if(!hadesFootprint(x,z))return null;
        int ax=Math.abs(x),az=Math.abs(z);
        if(y==0){
            if(x==0&&z==0)return block(Blocks.CHISELED_POLISHED_BLACKSTONE);
            if(x==1&&z==0)return block(Blocks.CRYING_OBSIDIAN);
            if(ax+az==27||ax==az&&az<=17)return block(Blocks.CHISELED_POLISHED_BLACKSTONE);
            if(ax>=39||az>=34)return block(Blocks.POLISHED_BLACKSTONE_BRICKS);
            if(Math.floorMod(x,7)==0||Math.floorMod(z,7)==0)return block(Blocks.DEEPSLATE_TILES);
            return block(Blocks.POLISHED_BLACKSTONE);
        }
        // Two side Styx channels with continuous solid edge, no lava or water damage.
        if(ax>=40&&ax<=46&&z>=-30&&z<=30){
            if(y==1)return block(ax==40||ax==46||az==30?Blocks.POLISHED_BLACKSTONE_BRICKS:Blocks.WATER);
            if(y==2&&(ax==40||ax==46)&&Math.floorMod(z,8)==0)return block(Blocks.SEA_LANTERN);
        }
        // Black ribs frame a high vaulted sanctuary entrance from the rear.
        if(z>=-43&&z<=-37){
            double arch=Math.hypot(x,(y-5)*1.08);
            if(y<=5&&ax<=16)return block(y==5?Blocks.DEEPSLATE_TILES:Blocks.POLISHED_BLACKSTONE_BRICKS);
            if(y>=6&&y<=31&&(ax>=18&&ax<=22||Math.abs(arch-22)<2.5)){
                return block(y%7==0||Math.abs(arch-22)<.85?Blocks.CRYING_OBSIDIAN:Blocks.POLISHED_BLACKSTONE_BRICKS);
            }
            if(y>=32&&y<=35&&ax<=18)return block(y==33?Blocks.CRYING_OBSIDIAN:Blocks.DEEPSLATE_TILES);
        }
        // Frontal gateway to the court, independent of the actual Tartarus prison.
        if(z>=37&&z<=40){
            if(ax>=12&&ax<=15&&y<=18)return block(y%5==0?Blocks.CHISELED_POLISHED_BLACKSTONE:Blocks.POLISHED_BASALT);
            if(y>=16&&y<=21&&ax<=14)return block(y==19?Blocks.CRYING_OBSIDIAN:Blocks.POLISHED_BLACKSTONE_BRICKS);
        }
        // Rear vaulted hall wings with stepped basalt buttresses.
        if(ax>=34&&ax<=39&&z<=-27&&y>=1&&y<=22){
            if(y<=2||y>=19||Math.floorMod(z+43,5)<=1)return block(y%6==0?Blocks.CHISELED_POLISHED_BLACKSTONE:Blocks.POLISHED_BASALT);
        }
        if(ax>=46&&az<=32&&y<=5)return block(y==5?Blocks.CHISELED_POLISHED_BLACKSTONE:Blocks.POLISHED_BLACKSTONE_BRICKS);
        return null;
    }
    /** Called only from mythic chunk decoration. Own columns only, bounded
     * foundation and clearing; actual Hades statue is sectional worldgen. */
    public static boolean placeHades(WorldGenRegion world){
        var level=world.getLevel();if(!validFrontier(level))return false;
        var c=world.getCenter();int mx=c.getMiddleBlockX(),mz=c.getMiddleBlockZ();
        var m=hadesModel(level);
        if(m.frontier.sample(mx,mz).realm()!=MythicFrontier.Realm.TARTARUS)return false;
        var s=hadesInCell(level,Math.floorDiv(mx,MythicFrontier.SPAN),Math.floorDiv(mz,MythicFrontier.SPAN));
        if(s==null)return false;
        var center=s.floor;
        if(Math.abs(mx-center.getX())>67||Math.abs(mz-center.getZ())>64)return false;
        boolean changed=false;
        for(int z=c.getMinBlockZ();z<=c.getMaxBlockZ();z++)for(int x=c.getMinBlockX();x<=c.getMaxBlockX();x++){
            int lx=x-center.getX(),lz=z-center.getZ();
            boolean footprint=hadesFootprint(lx,lz);
            int distance=footprint?0:Math.max(1,Math.max(Math.abs(lx)-48,Math.max(-lz-45,lz-41)));
            if(distance<=7)changed|=PenglaiFoundation.blend(world,x,z,center.getY(),distance,7,false);
            if(!footprint)continue;
            for(int dy=1;dy<=40;dy++){
                var pos=new BlockPos(x,center.getY()+dy,z);
                var old=world.getBlockState(pos);
                if(!old.isAir()&&!old.is(Blocks.BEDROCK))changed|=world.setBlock(pos,block(Blocks.AIR),2,0);
            }
            for(int dy=0;dy<=35;dy++){
                var state=hadesBlock(lx,dy,lz);
                if(state!=null)changed|=world.setBlock(new BlockPos(x,center.getY()+dy,z),state,2,0);
            }
        }
        // Statue at the recessed shrine, entirely behind the open duel floor.
        var statue=center.offset(0,6,-40);
        if(Math.abs(mx-statue.getX())<=17&&Math.abs(mz-statue.getZ())<=16)
            changed|=OlympianStatues.place(world,statue,OlympianStatues.God.HADES,Direction.SOUTH);
        return changed;
    }
}
