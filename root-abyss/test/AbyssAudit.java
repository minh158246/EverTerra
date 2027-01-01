package abyss;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import com.everterra.next.c9.*;
import static com.everterra.next.c9.NiflheimChamber.*;
import static abyss.RootAbyss.*;
import static abyss.Hazards.*;
import static abyss.Rig.Move.*;

public class AbyssAudit implements DedicatedServerModInitializer {
    int waiting;
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public void onInitializeServer(){
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(waiting==0)return;
            var l=s.overworld();var o=center(C9World.of(l));
            if(!l.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(o))&&++waiting<500)return;
            var d=find(l,o);
            if(d!=null&&d.move()==BLOOD&&d.nodes()==7&&d.getHealth()==812)
                System.out.println("C9 AUDIT PASS reload");
            else System.err.println("ABYSS saved fight missing "+d);
            waiting=0;l.getChunkSource().removeTicketWithRadius(net.minecraft.server.level.TicketType.PORTAL,
                new net.minecraft.world.level.ChunkPos(o.getX()>>4,o.getZ()>>4),2);
            s.halt(false);
        });
        ServerLifecycleEvents.SERVER_STARTED.register(s->{
            try{
                var l=s.overworld();var w=C9World.of(l);var o=center(w);
                boolean reload=Boolean.getBoolean("c9.reload");
                System.out.println("ABYSS location "+o+" seed="+w.seed);
                check(l.getBlockState(o).is(SCAR),"missing central root "+l.getBlockState(o));
                for(var v:WELLS)check(l.getBlockState(o.offset(v[0],1,v[1])).isAir(),"well blocked");
                for(var v:ROOTS)check(l.getBlockState(o.offset(v[0],2,v[1])).is(ANCHOR),"missing anchor");
                int checks=0;
                for(var m:Rig.Move.values())for(int j=0;j<m.duration();j+=3){
                    var r=new Rig(j,j,j*.02,3,m,new Vec3(0,0,20));
                    for(int i=1;i<Rig.COUNT;i++){
                        double d=r.hit(i).distanceTo(r.hit(i-1));
                        check(d>1.7&&d<3.41,"segment separation "+m+" "+i+" "+d);checks++;
                    }
                    if(j<m.wind)check(!hit(r,r.aim),"early hit "+m);
                    if(m==LAST)for(var v:WELLS)check(!hit(r,site(v)),"well unsafe");
                }
                System.out.println("ABYSS pose checks "+checks);
                int patterns=0;
                for(var m:new Rig.Move[]{BITE,BREATH,FLOOD,SPIRAL,EMERGE,MALICE,COLLAPSE,COIL,DESCENT,LAST,SWEEP,SLAM,BREAK}){
                    int atRisk=0,clear=0;
                    var aim=new Vec3(0,0,17);
                    int strike=m==COIL?55:1;
                    var action=new Rig(72,m.wind+strike,.34,3,m,aim);
                    var telegraph=new Rig(71,m.wind-1,.34,3,m,aim);
                    for(int x=-25;x<=25;x++)for(int z=-25;z<=25;z++){
                        if(x*x+z*z>625||x*x+z*z<25)continue;
                        var cell=new Vec3(x,0,z);
                        check(!hit(telegraph,cell),"early damage "+m);
                        if(hit(action,cell))atRisk++;else clear++;
                    }
                    check(atRisk>0&&clear>0,"no exposure or safe zone "+m);
                    patterns++;
                }
                System.out.println("ABYSS warnings and safe paths PASS "+patterns);
                if(!reload){
                    var d=DRAGON.create(l,EntitySpawnReason.TRIGGERED);
                    d.setPos(Vec3.atBottomCenterOf(o.above()));
                    check(l.addFreshEntity(d),"spawn");d.setHealth(812);
                    d.cast(BLOOD,new Vec3(0,0,22));
                }else{
                    l.getChunkSource().addTicketWithRadius(net.minecraft.server.level.TicketType.PORTAL,
                        new net.minecraft.world.level.ChunkPos(o.getX()>>4,o.getZ()>>4),2);
                    waiting=1;
                    return;
                }
                System.out.println("C9 AUDIT PASS "+(reload?"reload":"create"));
            }catch(Throwable ex){ex.printStackTrace();}finally{if(waiting==0)s.halt(false);}
        });
    }
}
