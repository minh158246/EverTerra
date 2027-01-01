package next.lowspec.chunks;

import java.security.MessageDigest;
import java.util.HexFormat;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.Block;
import com.everterra.next.c9.*;

public final class RealmAudit implements DedicatedServerModInitializer {
    int tick,x,z,phase;
    boolean ready,reload;
    String firstHash;
    static void ck(boolean v,String label){if(!v)throw new AssertionError(label);}
    static void cmd(MinecraftServer s,String line){
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"lschunks "+line);
    }
    String sample(ServerLevelAccess w, LevelChunk c)throws Exception {
        var md=MessageDigest.getInstance("SHA-256");
        var states=new java.util.IdentityHashMap<net.minecraft.world.level.block.state.BlockState,byte[]>();
        var defaults=new java.util.TreeMap<String,String>();
        int lo=w.minY,hi=w.maxY,solid=0;
        String filename="realm-"+(reload?"reload":"create")+"-"+phase+".txt.gz";
        try(var stream=new java.util.zip.GZIPOutputStream(java.nio.file.Files.newOutputStream(java.nio.file.Path.of(filename)))){
            for(int y=lo;y<=hi;y++)for(int z=0;z<16;z++)for(int x=0;x<16;x++){
                var st=c.getSection(c.getSectionIndex(y)).getBlockState(x,y&15,z);
                if(!st.isAir())solid++;
                byte[] v=states.computeIfAbsent(st,state->{
                    var key=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
                    var values=state.getValues().sorted(java.util.Comparator.comparing(a->a.property().getName())).map(a->a.property().getName()+"="+a.valueName()).toList();
                    defaults.computeIfAbsent(key,k->String.join(",",state.getBlock().defaultBlockState().getValues().sorted(java.util.Comparator.comparing(q->q.property().getName())).map(q->q.property().getName()+"="+q.valueName()).toList()));
                    return (key+"|"+String.join(",",values)+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8);
                });
                md.update(v);stream.write(v);
            }
        }
        java.nio.file.Files.write(java.nio.file.Path.of("defaults-"+(reload?"reload":"create")+"-"+phase+".txt"),defaults.entrySet().stream().map(e->e.getKey()+"|"+e.getValue()).toList(),java.nio.charset.StandardCharsets.UTF_8);
        ck(solid>200,"no physical realm terrain");
        if(phase==0)System.out.println("LS REALM BAND x="+c.getPos().x()+" z="+c.getPos().z()+" min="+lo+" max="+hi+" solid="+solid);
        return HexFormat.of().formatHex(md.digest());
    }
    record ServerLevelAccess(int minY,int maxY){}
    void fail(MinecraftServer s,Throwable t){System.err.println("C9 FAIL "+t);t.printStackTrace();ready=false;s.halt(false);}
    public void onInitializeServer(){
        ck(Boolean.getBoolean("lowspecchunks.bridgeAudit"),"isolated worlds only");
        ServerLifecycleEvents.SERVER_STARTED.register(s->{
            try{
                var w=C9World.of(s.overworld());ck(w!=null,"C9 missing");
                reload=Boolean.getBoolean("c9.reload");
                // same actual outer sample as previous native P25 bench, outside central disk
                x=w.tree.x()-1216;z=w.tree.z()+896;
                cmd(s,"realm 5 "+x+" "+z+" 0");
                ck(LowSpecChunks.job!=null&&LowSpecChunks.job.realm==5&&LowSpecChunks.job.limit==1&&LowSpecChunks.job.total==1,"realm command failed");
                cmd(s,"pause");
                ready=true;
            }catch(Throwable t){fail(s,t);}
        });
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(!ready)return;
            try{
                tick++;if(tick==4){ck(LowSpecChunks.job.active.isEmpty()&&LowSpecChunks.job.completed==0,"advanced while paused");cmd(s,"resume");}
                ck(tick<2000,"realm prep timeout");
                var job=LowSpecChunks.job;
                if(!job.done())return;
                var l=s.overworld();var w=C9World.of(l);var c=l.getChunk(x>>4,z>>4);
                ck(job.completed==1&&job.failed==0&&job.peak<=1,"incomplete realm prep "+job.status());
                ck((Frontier.mask(c)&(1<<5))!=0,"frontier mask absent");
                ck((Frontier.mask(c)&~(1<<5))==0,"wrong realm modified");
                var layer=w.layout.layer(5);
                var hash=sample(new ServerLevelAccess(layer.lowerBoundaryY(),layer.upperBoundaryY()),c);
                if(phase==0){
                    ck(job.realmBuilt==(reload?0:1),"unexpected generation count "+job.status());
                    firstHash=hash;System.out.println("LS REALM NATIVE PASS reload="+reload+" hash="+hash+" "+job.status());
                    phase=1;cmd(s,"realm 5 "+x+" "+z+" 0");return;
                }
                ck(job.realmBuilt==0&&firstHash.equals(hash),"repeat changed terrain");
                System.out.println("LS REALM IDEMPOTENT PASS "+hash);
                System.out.println("C9 AUDIT PASS "+(reload?"reload":"create"));
                ready=false;s.halt(false);
            }catch(Throwable t){fail(s,t);}
        });
    }
}
