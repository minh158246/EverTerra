package com.everterra.next.worldgen.geography.water;

import com.everterra.next.worldgen.geography.ocean.OceanCurrentWorld;
import com.everterra.next.worldgen.geography.ocean.WhirlpoolWater;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import java.util.Locale;

/** Shared salt/time across client and server, so remote storm cells are not
 * frame-local, and the tide/thermocline remain stable after reconnecting. */
public final class MarineWorld {
    private MarineWorld(){}
    private static Level clientLevel;
    private static long clientSalt;
    public static void synchronize(Level level,long salt){clientLevel=level;clientSalt=salt;}
    public static long salt(Level level){
        return level instanceof ServerLevel server
                ?(OceanCurrentWorld.enabled(server)?MarineDynamics.salt(server.getSeed()):0)
                :level==clientLevel?clientSalt:0;
    }
    public record Weather(double rain,double thunder,MarineDynamics.Storm storm){}
    public static Weather weather(Level level,double x,double z,double tick){
        long salt=salt(level);
        var storm=salt==0?MarineDynamics.Storm.CLEAR:MarineDynamics.storm(salt,x,z,tick);
        return new Weather(Math.max(level.getRainLevel(1),storm.rain()),Math.max(level.getThunderLevel(1),storm.thunder()),storm);
    }
    public static SurfaceWaves.Wind wind(ServerLevel level,int x,int z,long tick,boolean marine){
        if(!marine)return SurfaceWaves.wind(level.getSeed(),x,z,tick,level.getRainLevel(1),level.getThunderLevel(1));
        var w=weather(level,x,z,tick);var storm=w.storm();
        var base=SurfaceWaves.wind(level.getSeed(),x,z,tick,w.rain(),w.thunder());
        double factor=storm.strength()*.75;
        double dx=base.dx()*(1-factor)+storm.windX()*factor,dz=base.dz()*(1-factor)+storm.windZ()*factor;
        double len=Math.hypot(dx,dz);
        return len<.01?base:new SurfaceWaves.Wind(dx/len,dz/len,Math.clamp(base.strength()+storm.strength()*.25,.06,1));
    }
    /** Actual water-column vertical circulation, no push in solid blocks or shallow puddles. */
    public static void moveDeep(Entity entity){
        if(entity.isPassenger()||entity.isSpectator()||!entity.isLocalInstanceAuthoritative()
                ||entity instanceof Player p&&p.getAbilities().flying||entity instanceof Mob m&&m.isNoAi())return;
        var l=entity.level();double depth=l.getSeaLevel()-1.0/9-entity.getY();
        if(depth<5||depth>145||!l.tickRateManager().runsNormally())return;
        var p=entity.blockPosition();var surface=p.atY(l.getSeaLevel()-1);
        if(salt(l)==0||!MarineCoast.open(l,surface)||!l.getFluidState(p).is(FluidTags.WATER)
                ||WhirlpoolWater.inVortex(entity))return;
        // Only a column connected to the open sea; don't move cave pools.
        int column=MarineCoast.columnDepth(l,surface);
        if(depth>column+.5||column<10)return;
        double vy=MarineDynamics.vertical(salt(l),entity.getX(),entity.getZ(),depth,column);
        var v=entity.getDeltaMovement();
        double dx=0,dz=0;
        if(entity instanceof Mob&&l instanceof ServerLevel server){
            var flow=OceanCurrentWorld.sampleWater(server,p,false);
            if(flow!=null){dx=Math.clamp((flow.vx()-v.x)*.085,-.018,.018);dz=Math.clamp((flow.vz()-v.z)*.085,-.018,.018);}
        }
        if(Math.abs(vy)+Math.abs(dx)+Math.abs(dz)>0.0005)
            entity.setDeltaMovement(v.x+dx,v.y+Math.clamp(vy*.18,-.008,.008),v.z+dz);
    }
    public static void register(){
        CommandRegistrationCallback.EVENT.register((dispatcher,context,selection)->
            dispatcher.register(Commands.literal("everterra").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("marine").executes(c->{
                    var source=c.getSource();var level=source.getLevel();var p=source.getPosition();
                    if(!OceanCurrentWorld.enabled(level)){source.sendFailure(Component.literal("Requires EverTerra Overworld."));return 0;}
                    var w=weather(level,p.x,p.z,level.getGameTime());
                    var tide=MarineDynamics.tide(salt(level),p.x,p.z,level.getGameTime());
                    var site=MarineCoast.site(level,(int)Math.floor(p.x),(int)Math.floor(p.z));
                    var layer=OceanCurrentWorld.layer(level,BlockPos.containing(p),false);
                    source.sendSuccess(()->Component.literal(String.format(Locale.ROOT,
                            "Marine storm %.0f%%, rain %.0f%%, thunder %.0f%%, center %.0f %.0f, radius %.0f, age %.0f%%; tide %+.2f blocks (%s); coast %s",
                            w.storm().strength()*100,w.rain()*100,w.thunder()*100,w.storm().centerX(),w.storm().centerZ(),
                            w.storm().radius(),w.storm().age()*100,tide.height(),tide.rate()>=0?"flood":"ebb",
                            site==null?"dry/isolated":site.wet()?"open sea":"run-up "+site.distance()+" blocks")),false);
                    if(layer!=null)source.sendSuccess(()->Component.literal(String.format(Locale.ROOT,
                            "Layer velocity X%+.2f Y%+.2f Z%+.2f blocks/s; water temperature %.1f C",
                            layer.vx()*20,layer.vy()*20,layer.vz()*20,layer.temperature())),false);
                    return 1;
                }))));
    }
}
