package com.everterra.next.worldgen.geography.water;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.Map;
import java.util.WeakHashMap;

/** Survey actual loaded coastal geometry; never place or delete world blocks.
 * A wet site has real open seawater. A run-up site is a low, natural,
 * connected shoreline reachable without passing through a wall or steep step. */
public final class MarineCoast {
    private MarineCoast(){}
    public static final int REACH=6;
    public record Site(boolean wet,double floor,int sourceX,int sourceZ,int distance){}
    private record Entry(long tick,Site site){}
    private record DepthEntry(long tick,int depth){}
    private static final Map<Level,Cache<Long,Entry>> CACHES=new WeakHashMap<>();
    private static final Map<Level,Cache<Long,DepthEntry>> DEPTHS=new WeakHashMap<>();
    @FunctionalInterface public interface Raw {double at(double x,double z,double tick);}
    public static Site site(Level level,int x,int z){
        long key=((long)x<<32)|(z&0xffffffffL);long tick=level.getGameTime();
        Cache<Long,Entry> cache;
        synchronized(CACHES){cache=CACHES.computeIfAbsent(level,l->CacheBuilder.newBuilder().maximumSize(22000).build());}
        var e=cache.getIfPresent(key);
        if(e!=null&&tick>=e.tick&&tick-e.tick<32)return e.site;
        var s=survey(level,x,z);cache.put(key,new Entry(tick,s));return s;
    }
    public static int columnDepth(Level level,BlockPos surface){
        long key=((long)surface.getX()<<32)|(surface.getZ()&0xffffffffL);
        long tick=level.getGameTime();Cache<Long,DepthEntry> cache;
        synchronized(DEPTHS){cache=DEPTHS.computeIfAbsent(level,l->CacheBuilder.newBuilder().maximumSize(4096).build());}
        var old=cache.getIfPresent(key);
        if(old!=null&&tick>=old.tick&&tick-old.tick<60)return old.depth;
        int depth=0;while(depth<145&&level.getFluidState(surface.below(depth)).is(FluidTags.WATER))depth++;
        cache.put(key,new DepthEntry(tick,depth));return depth;
    }

    public static boolean open(Level level,BlockPos p){
        return level.isLoaded(p)&&level.getFluidState(p).is(FluidTags.WATER)
                &&level.getFluidState(p).isSource()&&level.getBlockState(p.above()).isAir()&&OceanSwellWorld.marine(level,p);
    }
    private static Site survey(Level level,int x,int z){
        int y=level.getSeaLevel()-1;var p=new BlockPos(x,y,z);
        if(!level.isLoaded(p))return null;
        if(open(level,p)){
            int floor=y-5;
            for(int dy=0;dy<5;dy++){
                if(!level.getFluidState(p.below(dy)).is(FluidTags.WATER)){floor=y-dy+1;break;}
            }
            return new Site(true,floor,x,z,0);
        }
        int ground=ground(level,x,z,y);
        if(ground==Integer.MIN_VALUE)return null;
        int best=REACH+1,sx=0,sz=0;
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            int prior=ground;
            for(int i=1;i<=REACH&&i<best;i++){
                int xx=x+d[0]*i,zz=z+d[1]*i;var q=new BlockPos(xx,y,zz);
                if(open(level,q)){
                    if(prior<=y+2){best=i;sx=xx;sz=zz;}
                    break;
                }
                int next=ground(level,xx,zz,y);
                if(next==Integer.MIN_VALUE||Math.abs(next-prior)>1||next>ground+1)break;
                prior=next;
            }
        }
        return best<=REACH?new Site(false,ground,sx,sz,best):null;
    }
    private static int ground(Level level,int x,int z,int sea){
        var pos=new BlockPos(x,sea,z);if(!level.isLoaded(pos))return Integer.MIN_VALUE;
        int top=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        if(top<sea||top>sea+5)return Integer.MIN_VALUE;
        var ground=new BlockPos(x,top-1,z);var st=level.getBlockState(ground);
        if(!(st.is(Blocks.SAND)||st.is(Blocks.RED_SAND)||st.is(Blocks.GRAVEL)||st.is(Blocks.STONE)
                ||st.is(Blocks.MUD)||st.is(Blocks.CLAY)||st.is(Blocks.DIRT)||st.is(Blocks.GRASS_BLOCK)))return Integer.MIN_VALUE;
        if(!level.getBlockState(ground.above()).isAir()||!level.getBlockState(ground.above(2)).isAir())return Integer.MIN_VALUE;
        return top;
    }
    /** Returns signed free-surface offset from nominal sea. NaN means dry/nonmarine. */
    public static double surface(Level level,Site site,long salt,double x,double z,double tick,Raw raw){
        if(site==null)return Double.NaN;
        if(site.wet())return raw.at(x,z,tick);
        double tide=MarineDynamics.tide(salt,site.sourceX()+.5,site.sourceZ()+.5,tick).height();
        double past=tick-site.distance()*2.7;
        double source=raw.at(site.sourceX()+.5,site.sourceZ()+.5,past);
        double pastTide=MarineDynamics.tide(salt,site.sourceX()+.5,site.sourceZ()+.5,past).height();
        double offset=MarineDynamics.runup(tide,source-pastTide,site.distance());
        return level.getSeaLevel()-1.0/9+offset>site.floor()+.012?offset:Double.NaN;
    }
}
