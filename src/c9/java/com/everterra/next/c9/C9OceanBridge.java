package com.everterra.next.c9;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.*;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import com.everterra.next.worldgen.geography.ocean.OceanWhirlpools;
import com.everterra.next.worldgen.geography.water.SurfaceWaves;
import java.util.*;

/** High-altitude Penglai vortex. Reuses the existing physical wind/wave/vortex math, not visuals. */
public final class C9OceanBridge {
    private static final Map<C9World,Long> LAST=Collections.synchronizedMap(new WeakHashMap<>());
    static void tick(ServerLevel l,C9World w,ServerPlayer p,long tick){
        int cx=w.tree.x()-84,cz=w.tree.z()+10,cy=w.floor(5);
        if(Math.hypot(p.getX()-cx,p.getZ()-cz)>100||Math.abs(p.getY()-cy)>45)return;
        if(Objects.equals(LAST.put(w,tick),tick))return;
        if(!l.hasChunkAt(new BlockPos(cx,cy,cz)))return;
        for(Entity e:l.getEntitiesOfClass(Entity.class,new AABB(cx-23,cy-27,cz-23,cx+23,cy+5,cz+23),q->q.isAlive()&&!q.isSpectator()))
            force(l,w,e,tick);
    }
    /** Single application used by both production and real boat regression. */
    public static Vec3 force(ServerLevel l,C9World w,Entity e,long tick){
        int cx=w.tree.x()-84,cz=w.tree.z()+10,cy=w.floor(5);
        double dx=e.getX()-cx,dz=e.getZ()-cz;
        if(dx*dx+dz*dz>23*23||Math.abs(e.getY()-cy)>27)return Vec3.ZERO;
        var below=BlockPos.containing(e.getX(),e.getY()-.45,e.getZ());
        if(!e.isInWater()&&!l.getFluidState(below).is(FluidTags.WATER))return Vec3.ZERO;
        if(e instanceof ServerPlayer p&&(p.isCreative()||p.isSpectator()))return Vec3.ZERO;
        var wind=SurfaceWaves.wind(w.seed,e.getBlockX()-w.tree.x(),e.getBlockZ()-w.tree.z(),tick,l.getRainLevel(1),l.getThunderLevel(1));
        var wave=SurfaceWaves.sample(wind,52,12);
        double phase=SurfaceWaves.phase(e.getBlockX()-w.tree.x(),e.getBlockZ()-w.tree.z(),tick,wind.dx(),wind.dz(),wave.wavelength(),wave.speed());
        var vortex=new OceanWhirlpools.Whirlpool(cx,cz,16,1,.64,22,6);
        var v=vortex.velocity(e.getX(),e.getZ(),Math.max(0,cy+1-e.getY()),l.getRainLevel(1));
        double lift=e.getY()>cy-1?Math.cos(phase)*wave.amplitude()*.26:0;
        Vec3 motion=new Vec3(v.x()*.25,lift+v.y()*.23,v.z()*.25);
        if(motion.lengthSqr()>1e-8){e.push(motion.x,motion.y,motion.z);e.syncVelocity=true;}
        return motion;
    }
}