package wolf;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.server.level.*;
import net.minecraft.core.*;
import net.minecraft.resources.*;
import net.minecraft.core.registries.Registries;
import java.util.*;
import static wolf.WolfMod.*;

public final class Audit implements DedicatedServerModInitializer{
    int waiting;
    ServerLevel l;
    BlockPos o;
    static void check(boolean valid,String label){if(!valid)throw new AssertionError(label);}
    public void onInitializeServer(){
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(waiting==0)return;
            if(!l.areEntitiesLoaded(ChunkPos.pack(o))&&++waiting<420)return;
            try{
                var d=l.getEntitiesOfClass(Fenrir.class,new AABB(o).inflate(20));
                check(d.size()==1,"exactly one Fenrir");
                var w=d.getFirst();
                check(Trial.of(l).bound.equals(w.getStringUUID())&&w.phase()==2&&w.move()==Move.RIVER_OF_VAN&&w.hp()==1812&&w.age()==43,"saved boss");
                System.out.println("C9 AUDIT PASS reload");
            }catch(Throwable e){e.printStackTrace();}
            l.getChunkSource().removeTicketWithRadius(TicketType.PORTAL,new ChunkPos(o.getX()>>4,o.getZ()>>4),2);
            waiting=0;s.halt(false);
        });
        ServerLifecycleEvents.SERVER_STARTED.register(s->{
            try{
                l=s.overworld();if(Midgard.center(l)==null)l=s.getLevel(ResourceKey.create(Registries.DIMENSION,id("midgard")));
                o=Midgard.center(l);long t=System.nanoTime();
                System.out.println("FENRIR centre "+o+" seed="+l.getSeed());
                l.getChunkAt(o);check(l.getBlockState(o).is(SEAL),"seal");
                for(var p:Lyngvi.STONES){
                    var pos=o.offset(p[0],1,p[1]);l.getChunkAt(pos);check(l.getBlockState(pos).is(RUNE),"rune "+pos);
                }
                System.out.println("FENRIR seven sites ms "+(System.nanoTime()-t)*1e-6);
                if(Boolean.getBoolean("c9.reload")){
                    l.getChunkSource().addTicketWithRadius(TicketType.PORTAL,new ChunkPos(o.getX()>>4,o.getZ()>>4),2);
                    waiting=1;return;
                }
                int frames=0;double max=0;long at=System.nanoTime();
                for(int phase=1;phase<=3;phase++)for(var m:Move.ALL)for(int tick=0;tick<m.end;tick++){
                    var pose=new Motion(m,tick,phase,.2,tick*.081,.648,tick);
                    for(int j=0;j<4;j++){
                        var paw=pose.paw(j);
                        check(paw.y>=.45&&Double.isFinite(paw.x),"paw");
                        var leg=pose.leg(j,paw);
                        check(Math.abs(leg.hip().distanceTo(leg.knee())-Motion.LEG_SEGMENT)<1e-6,"upper leg stretch");
                        check(Math.abs(leg.knee().distanceTo(leg.hock())-Motion.LEG_SEGMENT)<1e-6,"lower leg stretch");
                        var stale=pose.leg(j,paw.add(12,-4,-17));
                        check(Math.abs(stale.hip().distanceTo(stale.knee())-Motion.LEG_SEGMENT)<1e-6,"stale contact upper reach");
                        check(Math.abs(stale.knee().distanceTo(stale.hock())-Motion.LEG_SEGMENT)<1e-6,"stale contact lower reach");
                    }
                    check(Double.isFinite(pose.jaw.y),"jaw");frames++;
                }
                check(Fenrir.sweep(new AABB(0,0,0,1,2,1),new Vec3(-7,1,0),new Vec3(7,1,0),.6),"swept bite");
                check(!Fenrir.sweep(new AABB(0,0,9,1,2,10),new Vec3(-7,1,0),new Vec3(7,1,0),.6),"escape");
                for(int z=8;z<=55;z++){
                    check(!Fenrir.inStream(25,z),"safe lane");
                    for(int i=-1;i<=1;i++)check(Fenrir.inStream(Motion.stream(z,i).x,z),"stream contact");
                }
                System.out.println("FENRIR "+frames+" pose checks ms "+(System.nanoTime()-at)*1e-6);
                for(int i=0;i<6;i++){Trial.of(l).light(i);Trial.of(l).light(i);}
                check(Trial.of(l).bits()==63&&!Trial.of(l).occupied(),"six distinct runes");
                var trial=Trial.of(l);trial.set("runes:21");trial.light(1);
                check(trial.bits()==23,"partial progress");
                var w=WOLF.create(l,EntitySpawnReason.TRIGGERED);w.begin(o,l);w.reserve=788;
                check(l.addFreshEntity(w),"add");Trial.of(l).set(w.getStringUUID());
                w.getEntityData().set(Fenrir.STAGE,2);w.start(Move.RIVER_OF_VAN,null);w.getEntityData().set(Fenrir.AGE,43);
                System.out.println("C9 AUDIT PASS create");
            }catch(Throwable e){e.printStackTrace();}finally{if(waiting==0)s.halt(false);}
        });
    }
}
