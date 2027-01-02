package bell;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.*;
import net.minecraft.core.*;
import static bell.ZhuMod.*;
import static java.lang.Math.*;

public final class Audit implements DedicatedServerModInitializer {
    int waiting;ServerLevel l;BlockPos o;
    static void check(boolean valid,String label){if(!valid)throw new AssertionError(label);}
    static void articulation(){
        check(abs(Orbit.width(0)*2-4.65)<.2,"skull and nape alignment");
        check(abs(Orbit.LINKS*Orbit.LINK-85.86*1.5)<1e-8,"spine length");
        check(Orbit.width(Orbit.SHOULDERS)>Orbit.width(17)&&Orbit.width(17)>Orbit.width(Orbit.HIPS)&&Orbit.width(Orbit.HIPS)>Orbit.width(72),"taper");
        int frames=0,casts=0;double jump=0,paw=0;long ns=0;
        double closest=Double.POSITIVE_INFINITY,maxRadius=0;
        var aim=new Vec3(0,0,11);
        for(int phase=1;phase<=3;phase++)for(var art:Art.ALL){
            if(art.phase>phase)continue;
            Orbit last=null;boolean hits=false,dodges=false;
            for(int tick=0;tick<art.end;tick++){
                long at=System.nanoTime();
                Orbit f=new Orbit(art,tick,49+tick+phase*314,phase,1,aim);
                ns+=System.nanoTime()-at;
                for(int i=1;i<=Orbit.LINKS;i++){
                    check(abs(f.spine[i].distanceTo(f.spine[i-1])-Orbit.LINK)<1e-6,"spine "+i);
                    maxRadius=max(maxRadius,f.spine[i].horizontalDistance());
                    if(i>54)closest=min(closest,f.spine[i].distanceTo(f.spine[0])-Orbit.width(i)-Orbit.width(0));
                    if(last!=null)jump=max(jump,f.spine[i].distanceTo(last.spine[i]));
                }
                for(int i=0;i<4;i++){
                    var leg=f.legs[i];
                    int joint=i<2?Orbit.SHOULDERS:Orbit.HIPS;
                    check(leg.root().distanceTo(f.spine[joint])<Orbit.width(joint),"detached shoulder");
                    if(i%2==0){
                        var midpoint=leg.root().lerp(f.legs[i+1].root(),.5);
                        check(midpoint.subtract(f.spine[joint]).horizontalDistance()<1e-6,"asymmetric shoulders");
                    }
                    check(abs(leg.root().distanceTo(leg.elbow())-2.28*leg.size())<1e-6,"elbow");
                    check(abs(leg.wrist().distanceTo(leg.elbow())-2.33*leg.size())<1e-6,"wrist");
                    check(leg.palm().y>.65,"paw below ground");
                    if(last!=null)paw=max(paw,leg.palm().distanceTo(last.legs[i].palm()));
                }
                if(tick==art.hit&&art.skill()){
                    Orbit fallen=new Orbit(Art.DeathCollapse,0,f.time,phase,art.eyes,aim,f);
                    for(int i=0;i<=Orbit.LINKS;i++)check(f.spine[i].distanceTo(fallen.spine[i])<1e-6,"snap on death");
                }
                last=f;frames++;
                if(!art.skill()||hits&&dodges)continue;
                boolean unsafe=false,safe=false;
                for(int r=1;r<=38;r+=2)for(int i=0;i<32;i++){
                    Vec3 point=Orbit.at(i*TAU/32,r,0);
                    if(f.hit(point,false)>0)unsafe=true;
                    if(f.hit(point,false)==0||art==Art.HeavenSplittingWind&&f.hit(point,true)==0)safe=true;
                }
                hits|=unsafe;dodges|=unsafe&&safe;
            }
            if(art.skill()){check(hits&&dodges,"danger/escape "+art);casts++;}
        }
        System.out.println("ZHU limbs and spine frames="+frames+" casts="+casts+" maxStep="+jump+" maxPaw="+paw+" us/pose="+ns/1000./frames);
        System.out.println("ZHU tail clearance to head="+closest+" maximum radius="+maxRadius);
        check(closest>0,"extended tail clips head");
    }
    public void onInitializeServer(){
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(waiting==0||!l.areEntitiesLoaded(ChunkPos.pack(o))&&++waiting<440)return;
            try{
                var all=l.getEntitiesOfClass(Dragon.class,new AABB(o).inflate(10));
                check(all.size()==1,"one dragon");
                var z=all.getFirst();
                check(Trial.of(l).state.equals(z.getStringUUID())&&z.hp()==1200&&z.phase()==2&&z.art()==Art.WinterBreath&&z.age()==41,"saved boss");
                System.out.println("C9 AUDIT PASS reload");
            }catch(Throwable e){e.printStackTrace();}
            l.getChunkSource().removeTicketWithRadius(TicketType.PORTAL,new ChunkPos(o.getX()>>4,o.getZ()>>4),2);
            waiting=0;s.halt(false);
        });
        ServerLifecycleEvents.SERVER_STARTED.register(s->{
            try{
                l=s.overworld();o=center(l);long t=System.nanoTime();
                l.getChunkAt(o);
                check(l.getBlockState(o.above()).is(Blocks.BELL),"bell");
                BlockPos landing=o.offset(0,1,35);l.getChunkAt(landing);
                check(l.getBlockState(landing.below()).isSolid()&&l.getBlockState(landing).isAir(),"landing");
                System.out.println("ZHU Taixu "+o+" seed="+l.getSeed()+" ms="+(System.nanoTime()-t)*1e-6);
                if(Boolean.getBoolean("c9.reload")){
                    l.getChunkSource().addTicketWithRadius(TicketType.PORTAL,new ChunkPos(o.getX()>>4,o.getZ()>>4),2);
                    waiting=1;return;
                }
                articulation();
                var z=BOSS.create(l,EntitySpawnReason.TRIGGERED);z.setPos(Vec3.atBottomCenterOf(o.above()));z.init();
                check(l.addFreshEntity(z),"add");Trial.of(l).set(z.getStringUUID());
                BlockPos pool=o.offset(10,0,24);l.getChunkAt(pool);
                check(l.getBlockState(pool).is(Blocks.WATER),"pool missing");
                z.frost(l,true);check(l.getBlockState(pool).is(Blocks.FROSTED_ICE),"winter");
                z.frost(l,false);check(l.getBlockState(pool).is(Blocks.WATER),"thaw");
                System.out.println("ZHU pool freeze/thaw PASS, length="+Orbit.LINK*Orbit.LINKS);
                z.getEntityData().set(Dragon.PHASE,2);z.start(Art.WinterBreath,null);z.getEntityData().set(Dragon.AGE,41);
                System.out.println("C9 AUDIT PASS create");
            }catch(Throwable e){e.printStackTrace();}finally{if(waiting==0)s.halt(false);}
        });
    }
}
