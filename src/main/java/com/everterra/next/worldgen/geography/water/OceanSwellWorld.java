package com.everterra.next.worldgen.geography.water;

import com.everterra.next.worldgen.geography.ocean.OceanCurrentWorld;
import com.everterra.next.worldgen.geography.ocean.WhirlpoolWater;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import java.util.WeakHashMap;
import java.util.Map;

/** Same analytic wave surface drives the server-side buoyancy and client mesh. */
public final class OceanSwellWorld {
    private OceanSwellWorld() {}
    private record Entry(long tick,SwellField.Node node) {}
    private static final Map<ServerLevel,Cache<BlockPos,Entry>> NODES=new WeakHashMap<>();
    @FunctionalInterface public interface ClientField { double height(Level level,double x,double z,long tick); }
    private static ClientField client=(l,x,z,t)->0;
    public static void setClient(ClientField field){client=field;}
    public static boolean marine(Level level, BlockPos pos){
        var biome=level.getBiome(pos);
        return biome.is(BiomeTags.IS_OCEAN)||biome.is(BiomeTags.IS_BEACH);
    }

    public static double serverHeight(ServerLevel level,double x,double z,long tick){
        double h=waterOffset(level,x,z,tick);
        return Double.isFinite(h)?h:0;
    }

    public static double serverRawHeight(ServerLevel level,double x,double z,double tick){
        if(!OceanCurrentWorld.enabled(level))return 0;
        var w=MarineWorld.weather(level,x,z,tick);
        long salt=MarineWorld.salt(level);
        return MarineDynamics.tide(salt,x,z,tick).height()
                +SwellField.height((a,b)->node(level,a,b,(long)tick),x,z,tick,w.rain(),w.thunder())
                +(com.everterra.next.ModuleRuntime.mythology() ? com.everterra.next.mining.OlympianOceanDominion.seaHeightOffset(level,x,z,tick)
                +com.everterra.next.mining.OlympianWaterLift.drawdown(level,x,z,tick)
                +com.everterra.next.mining.OlympianPoseidonReborn.seaHeightOffset(level,x,z,tick) : 0);

    }

    private static SwellField.Node node(ServerLevel level,int x,int z,long tick){
        var pos=new BlockPos(x,level.getSeaLevel()-1,z);
        var cache=NODES.computeIfAbsent(level,l->CacheBuilder.newBuilder().maximumSize(4096).build());
        var e=cache.getIfPresent(pos);
        if(e!=null&&tick>=e.tick()&&tick-e.tick()<60)return e.node();
        var n=open(level,pos)?SwellField.from(WindWaveWorld.surface(level,pos,true)):null;
        cache.put(pos,new Entry(tick,n));
        return n;
    }

    private static boolean open(Level level,BlockPos p){
        return level.isLoaded(p)&&level.getFluidState(p).is(FluidTags.WATER)
                &&level.getFluidState(p).isSource()&&level.getBlockState(p.above()).isAir()&&marine(level,p);
    }

    /** NaN means vanilla physics (land, air outside the water column, or a vortex). */
    public static double heightForBoat(AbstractBoat boat,boolean recovering){
        if (boat.isRemoved() || WhirlpoolWater.inVortex(boat)) return Double.NaN;
        var level=boat.level();
        double sea=level.getSeaLevel()-1.0/9;
        if(boat.getY()<sea-(recovering?3.0:0.95)||(!recovering&&Math.abs(boat.getDeltaMovement().y)>0.60))return Double.NaN;
        var p=BlockPos.containing(boat.getX(),level.getSeaLevel()-1,boat.getZ());
        if(!open(level,p))return Double.NaN;
        double h=height(level,boat.getX(),boat.getZ(),level.getGameTime());
        return boat.getY()>sea+h+(recovering?5.0:0.8)?Double.NaN:h;
    }

    public static double height(Level level,double x,double z,long tick){
        double h=waterOffset(level,x,z,tick);
        return Double.isFinite(h)?h:0;
    }

    /** Shared collision-aware shoreline surface; dry terrestrial sites return NaN. */
    public static double waterOffset(Level level,double x,double z,long tick){
        long salt=MarineWorld.salt(level);
        if(salt==0)return Double.NaN;
        var site=MarineCoast.site(level,(int)Math.floor(x),(int)Math.floor(z));
        return MarineCoast.surface(level,site,salt,x,z,tick,(a,b,t)->level instanceof ServerLevel server
                ?serverRawHeight(server,a,b,t):client.height(level,a,b,(long)t));
    }

    /** Vanilla contact below a receding virtual free surface only. */
    public static float recedingHeight(Entity entity,BlockPos pos,net.minecraft.world.level.material.FluidState fluid,float original){
        var level=entity.level();int sea=level.getSeaLevel()-1;
        if(pos.getY()>sea||pos.getY()<sea-2||!fluid.is(FluidTags.WATER)||WhirlpoolWater.inVortex(entity))return original;
        var site=MarineCoast.site(level,pos.getX(),pos.getZ());
        if(site==null||!site.wet())return original;
        double h=waterOffset(level,entity.getX(),entity.getZ(),level.getGameTime());
        if(!Double.isFinite(h)||h>=0)return original;
        return (float)Math.min(original,sea+8.0/9+h-pos.getY());

    }

    public record HullMotion(double lift,double dx,double dz,double next) {}
    public static HullMotion motion(AbstractBoat boat,double h){
        var level=boat.level();long tick=level.getGameTime();
        double x=boat.getX(),z=boat.getZ();
        return motion(level,x,z,tick,h);
    }
    /** Additional water above the real sea block: same surface as the rendering
     * and velocity field. Never replace real fluid in a cave, on land or a vortex. */
    public static double virtualDepth(Entity entity){
        if(entity instanceof AbstractBoat||entity.isPassenger()||entity.isSpectator()||
                entity instanceof Player p&&p.getAbilities().flying)return 0;
        var level=entity.level();
        double sea=level.getSeaLevel()-1.0/9,y=entity.getY(),x=entity.getX(),z=entity.getZ();
        if(y<sea-1.8||y>sea+16||!Level.OVERWORLD.equals(level.dimension()))return 0;
        var water=BlockPos.containing(x,level.getSeaLevel()-1,z);
        if(WhirlpoolWater.inVortex(entity))return 0;
        var site=MarineCoast.site(level,water.getX(),water.getZ());
        if(site==null||y<site.floor()-.05)return 0;
        double h=waterOffset(level,x,z,level.getGameTime());
        if(!Double.isFinite(h)||h<0.035)return 0;
        return Math.max(0,sea+h-y);
    }

    /** Apply one impulse per entity water update, on the movement-authoritative side. */
    public static void entrain(Entity entity){
        if(entity instanceof AbstractBoat || entity instanceof net.minecraft.world.entity.Mob mob&&mob.isNoAi() || entity.isRemoved() || entity.isPassenger() || entity.isSpectator()
                || !entity.isLocalInstanceAuthoritative() || entity instanceof Player player && player.getAbilities().flying
                || !entity.level().tickRateManager().runsNormally())return;
        var level=entity.level();
        double sea=level.getSeaLevel()-1.0/9;
        double x=entity.getX(),y=entity.getY(),z=entity.getZ();
        if(y<sea-7 || y>sea+16 || !Level.OVERWORLD.equals(level.dimension()))return;
        var water=BlockPos.containing(x,level.getSeaLevel()-1,z);
        if(WhirlpoolWater.inVortex(entity))return;
        var site=MarineCoast.site(level,water.getX(),water.getZ());
        if(site==null||y<site.floor()-.05&&!site.wet())return;
        if(site.wet()&&y<sea-0.15&&!level.getFluidState(BlockPos.containing(x,y+0.12,z)).is(FluidTags.WATER))return;
        long tick=level.getGameTime();
        double h=waterOffset(level,x,z,tick);
        if(!Double.isFinite(h))return;
        double surface=sea+h;
        boolean floating=entity instanceof ItemEntity || entity instanceof net.minecraft.world.entity.ExperienceOrb;
        if(y>surface+(floating?0.64:0.24))return;
        if(h<0.012 && y>=sea && !floating)return;
        var m=motion(level,x,z,tick,h);
        double depth=Math.max(0,sea-y);
        double attenuation=Math.exp(-depth/3.0);
        var old=entity.getDeltaMovement();
        double coupling=(floating?0.085:0.047)*attenuation;
        double dx=Math.clamp(-m.dx()*coupling,-0.075,0.075);
        double dz=Math.clamp(-m.dz()*coupling,-0.075,0.075);
        // Smooth velocity response, not limitless acceleration in strong wave trains.
        if(Math.hypot(old.x,old.z)>0.48){dx*=0.22;dz*=0.22;}
        double waveVel=m.next()-m.lift();
        if(!site.wet()){
            double ax=x-(site.sourceX()+.5),az=z-(site.sourceZ()+.5);
            double len=Math.max(.5,Math.hypot(ax,az));
            double surge=Math.clamp(waveVel*.15,-.06,.06);
            dx+=ax/len*surge;dz+=az/len*surge;
        }
        double dy;
        if(floating && y>sea-0.85){
            double desired=Math.clamp((surface-0.08-y)*0.34+waveVel,-0.52,0.52);
            dy=(desired-old.y)*0.78+0.018;
        } else if(entity instanceof LivingEntity && y>sea-1.8 && !entity.isShiftKeyDown()){
            double target=surface-0.55;
            dy=Math.clamp((target-y)*0.105+waveVel*0.72,-0.055,0.19)*attenuation;
            if(old.y>0.32&&dy>0)dy*=0.12;
        } else {
            dy=Math.clamp(waveVel*0.32*attenuation,-0.09,0.09);
        }
        if(Math.abs(dx)+Math.abs(dz)+Math.abs(dy)<0.001)return;
        entity.setDeltaMovement(old.x+dx,old.y+dy,old.z+dz);
    }

    private static HullMotion motion(Level level,double x,double z,long tick,double h){
        double dx=(height(level,x+0.65,z,tick)-height(level,x-0.65,z,tick))/1.3;
        double dz=(height(level,x,z+0.65,tick)-height(level,x,z-0.65,tick))/1.3;
        double next=height(level,x,z,tick+1);
        return new HullMotion(h,dx,dz,next);
    }

    /**
     * Correct the locally authoritative velocity BEFORE vanilla moves the hull.
     * Both occupied client-controlled and unoccupied server-controlled boats
     * use the same face-height field; the normal vehicle movement packet
     * carries the changed motion/position to the other side.
     */
    public static void ride(AbstractBoat boat,double h,boolean recovering){
        if(!boat.isLocalInstanceAuthoritative()||!Double.isFinite(h))return;
        var level=boat.level();
        double sea=level.getSeaLevel()-1.0/9;
        if(!recovering&&Math.abs(h)<0.02&&boat.getY()<sea+0.025)return;
        var m=motion(boat,h);
        var old=boat.getDeltaMovement();
        double target=sea-0.34+h;
        double error=target-boat.getY();
        double desired=Math.clamp(m.next()-m.lift()+error*0.43,-0.48,0.48);
        // Use the game's collision-aware move, not repeated teleports.
        double dy=old.y+(desired-old.y)*0.90;
        // Never let the retreating virtual crest drive a surface boat below the real sea.
        double floor=sea+Math.min(0,h)-0.47;
        if(boat.getY()+dy<floor)dy=Math.min(0.48,Math.max(0,floor-boat.getY()));
        // A sloping advancing crest carries the hull and lets it surf down the face.
        double px=Math.clamp(-m.dx()*0.035,-0.045,0.045);
        double pz=Math.clamp(-m.dz()*0.035,-0.045,0.045);
        if(Math.hypot(old.x,old.z)>0.75){px*=0.20;pz*=0.20;}
        boat.setDeltaMovement(old.x+px,dy,old.z+pz);
    }
}
