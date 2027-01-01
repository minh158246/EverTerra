package next.lowspec.chunks;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import com.everterra.next.c9.LowSpecFrontierBridge;

/** Only the server thread manages tickets. Vanilla owns generation, lighting and saving. */
final class Preparation {
    final ServerLevel level;
    final int total, limit, realm;
    final ChunkPos center;
    final ArrayDeque<ChunkPos> waiting=new ArrayDeque<>();
    final LinkedHashMap<ChunkPos,Integer> active=new LinkedHashMap<>();
    int completed, failed, peak, ticks, cooldown, realmBuilt;
    boolean paused, cancelled;

    Preparation(ServerLevel level,int blockX,int blockZ,int radius) {
        this(level,blockX,blockZ,radius,-1);
    }
    Preparation(ServerLevel level,int blockX,int blockZ,int radius,int realm) {
        this.level=level;this.realm=realm;
        if(realm>0){
            if(radius>4||!LowSpecFrontierBridge.supported())throw new IllegalArgumentException("Realm preparation requires C9 P144.25; maximum radius 4 chunks");
            LowSpecFrontierBridge.check(level,realm);
        }
        center=new ChunkPos(blockX>>4,blockZ>>4);
        limit=level.getHeight()>4096 ? 1 : Math.clamp(Runtime.getRuntime().availableProcessors()/2,1,3);
        // Visit square rings from the center, each corner belongs to just one edge.
        enqueue(0,0);
        for(int r=1;r<=radius;r++) for(int edge=0;edge<4;edge++)
            for(int i=-r;i<r;i++) switch(edge) {
                case 0 -> enqueue(i,-r);
                case 1 -> enqueue(r,i);
                case 2 -> enqueue(-i,r);
                case 3 -> enqueue(-r,-i);
            }
        total=waiting.size();
    }
    private void enqueue(int x,int z) {
        ChunkPos pos=new ChunkPos(center.x()+x,center.z()+z);
        int minX=pos.getMinBlockX(), minZ=pos.getMinBlockZ();
        if (!level.getWorldBorder().isWithinBounds(new BlockPos(minX,0,minZ))
                || !level.getWorldBorder().isWithinBounds(new BlockPos(minX+15,0,minZ+15)))
            throw new IllegalArgumentException("Selection crosses the world border");
        waiting.add(pos);
    }
    private void release(ChunkPos p) {
        level.getChunkSource().removeTicketWithRadius(LowSpecChunks.WARM,p,0);
    }
    void tick(long workNanos) {
        if(done())return;
        ticks++;
        var cache=level.getChunkSource();
        for(var it=active.entrySet().iterator();it.hasNext();) {
            var item=it.next();
            var p=item.getKey();
            LevelChunk chunk=cache.getChunkNow(p.x(),p.z());
            boolean ready=chunk!=null;
            if(realm>0&&paused){
                // Release our bounded ticket; resume the same column later.
                release(p);it.remove();waiting.addFirst(p);continue;
            }
            if(!ready&&ticks-item.getValue()<1100)continue;
            if(ready&&realm>0){
                if(workNanos>=22_000_000L&&ticks-item.getValue()<1100)continue;
                if(workNanos>=22_000_000L){failed++;release(p);it.remove();continue;}
                long start=System.nanoTime();
                try{realmBuilt+=LowSpecFrontierBridge.prepare(level,chunk,realm);completed++;}
                catch(RuntimeException ex){failed++;System.err.println("LS FRONTIER failure "+p+" "+ex);}
                release(p);it.remove();
                cooldown=Math.clamp((int)((System.nanoTime()-start)/10_000_000L)+4,4,30);
                return; // At most one existing Frontier write per tick.
            }
            if(ready)completed++;
            else failed++;
            release(p);
            it.remove();
        }
        // Pausing stops submissions. Work already submitted can finish.
        if(paused||waiting.isEmpty()||active.size()>=limit)return;
        if(cooldown>0){cooldown--;return;}
        if(workNanos>=48_000_000L){cooldown=5;return;}
        var rt=Runtime.getRuntime();
        if(rt.totalMemory()-rt.freeMemory()>rt.maxMemory()*.90){cooldown=20;return;}
        var pos=waiting.removeFirst();
        if(cache.getChunkNow(pos.x(),pos.z())!=null&&realm<=0){completed++;return;}
        // C9 realm work runs even if the column already happens to be loaded.
        if(realm>0&&workNanos>=22_000_000L){waiting.addFirst(pos);cooldown=5;return;}
        cache.addTicketWithRadius(LowSpecChunks.WARM,pos,0);
        active.put(pos,ticks);
        peak=Math.max(peak,active.size());
        cooldown=limit==1?4:workNanos>30_000_000L?3:0;
    }
    void cancel() {
        active.keySet().forEach(this::release);
        active.clear();
        waiting.clear();
        cancelled=true;
        paused=false;
    }
    boolean done(){return active.isEmpty()&&waiting.isEmpty();}
    String status(){
        String state=cancelled?"cancelled":done()?(failed>0?"incomplete":"complete"):paused?"paused":"running";
        return state+" "+completed+"/"+total+" chunks, failed="+failed+" active="+active.size()+
                " peak="+peak+"/"+limit+" center="+center.x()+","+center.z()+" "+level.dimension().identifier()+
                (realm>0?" realm="+realm+" frontierGenerated="+realmBuilt:"");
    }
}
