package next.lowspec.chunks;

import java.util.*;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.Heightmap;

public final class NativeAudit implements DedicatedServerModInitializer {
    private static final int X=-3025,Z=1911;
    private int tick;
    private boolean ready;
    private long start;
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static void cmd(MinecraftServer s,String args) {
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"lschunks "+args);
    }
    private static void heights(MinecraftServer s) {
        var level=s.overworld();
        var factory=PalettedContainerFactory.create(level.registryAccess());
        var choices=List.of(Blocks.STONE,Blocks.WATER,Blocks.OAK_LEAVES,Blocks.CAVE_AIR,Blocks.AIR,
                Blocks.LAVA,Blocks.SNOW_BLOCK,Blocks.GLASS,Blocks.KELP,Blocks.SHORT_GRASS);
        var types=EnumSet.allOf(Heightmap.Types.class);
        int checked=0;
        long[] samples=new long[35];
        for(int seed=0;seed<5;seed++){
            var random=new Random(seed);
            var c=new ProtoChunk(new ChunkPos(-4,12),UpgradeData.EMPTY,level,factory,null);
            int h=level.getHeight();
            for(int i=0;i<seed*340;i++){
                int y=random.nextInt(h);
                c.getSection(y>>4).setBlockState(random.nextInt(16),y&15,random.nextInt(16),
                    choices.get(random.nextInt(choices.size())).defaultBlockState(),false);
            }
            Heightmap.primeHeightmaps(c,types);
            for(int repetition=0;repetition<7;repetition++){
                long mark=System.nanoTime();
                Heightmap.primeHeightmaps(c,types);
                samples[seed*7+repetition]=System.nanoTime()-mark;
            }
            var pos=new BlockPos.MutableBlockPos();
            for(int x=0;x<16;x++)for(int z=0;z<16;z++){
                var missing=types.clone();
                for(int y=level.getMaxY();y>=level.getMinY()&&!missing.isEmpty();y--){
                    var state=c.getBlockState(pos.set(x,y,z));
                    if(state.is(Blocks.AIR))continue;
                    for(var it=missing.iterator();it.hasNext();){
                        var t=it.next();
                        if(t.isOpaque().test(state)){
                            check(c.getOrCreateHeightmapUnprimed(t).getFirstAvailable(x,z)==y+1,"column "+x+","+z+" "+t);
                            it.remove();
                        }
                    }
                }
                for(var t:missing)check(c.getOrCreateHeightmapUnprimed(t).getFirstAvailable(x,z)==level.getMinY(),"empty column "+t);
                checked+=types.size();
            }
        }
        check(!SparseHeights.ENABLED||SparseHeights.calls.sum()>=5,"heightmap optimization inactive");
        Arrays.sort(samples);
        System.out.println("LS HEIGHT PASS comparisons="+checked+" height="+level.getHeight()+
                " medianPrimeUs="+samples[17]/1000+" p95PrimeUs="+samples[33]/1000);
    }
    private static void fail(MinecraftServer s,Throwable t){
        System.err.println("LS FAIL "+t);t.printStackTrace();s.halt(false);
    }
    @Override public void onInitializeServer(){
        if(!Boolean.getBoolean("lowspecchunks.isolatedTest"))throw new IllegalStateException("Isolated worlds only");
        ServerLifecycleEvents.SERVER_STARTED.register(s->{
            try{
                cmd(s,"realm 5 -3025 1911 0");
                check(LowSpecChunks.job==null,"C9 realm command opened in standalone game");
                System.out.println("LS ABSENT C9 GATE PASS");
                heights(s);
                var largest=new Preparation(s.overworld(),-1,-17,16);
                check(largest.total==1089&&new HashSet<>(largest.waiting).size()==1089,"duplicate selection");
                check(largest.center.equals(new ChunkPos(-1,-2)),"negative center");
                cmd(s,"start 1");
                var first=LowSpecChunks.job;
                check(first!=null&&first.total==9,"start");
                cmd(s,"pause");
                check(first.paused,"pause");
                cmd(s,"start 2");check(LowSpecChunks.job==first,"concurrent replacement");
                cmd(s,"resume");check(!first.paused,"resume");
                cmd(s,"cancel");check(first.cancelled&&first.done(),"cancel");
                cmd(s,"at "+X+" "+Z+" 1");
                check(LowSpecChunks.job!=first&&LowSpecChunks.job.total==9,"at");
                cmd(s,"pause");ready=true;start=System.nanoTime();
            }catch(Throwable t){fail(s,t);}
        });
        ServerTickEvents.END_SERVER_TICK.register(s->{
            if(!ready)return;
            try {
                tick++;
                var job=LowSpecChunks.job;
                if(tick==4){
                    check(job.completed==0&&job.active.isEmpty(),"advanced while paused");
                    cmd(s,"resume");
                }
                if(tick>1800)throw new AssertionError("timeout "+job.status());
                if(!job.done())return;
                cmd(s,"status");
                check(job.completed==9&&job.failed==0&&job.peak>0&&job.peak<=job.limit,job.status());
                long elapsed=System.nanoTime()-start;
                long recheck=System.nanoTime();
                var generated=new ArrayList<LevelChunk>();
                for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
                    generated.add(s.overworld().getChunk((X>>4)+x,(Z>>4)+z));
                long visit=System.nanoTime()-recheck;
                long[] totals=new long[2];
                for(var stored:generated)HeightComparison.compareStored(s.overworld(),stored,totals);
                System.out.println("LS SAME INPUT PASS chunks="+generated.size()+" comparisons="+generated.size()*256*Heightmap.Types.values().length+
                    " pairs=72 nativeSumMs="+totals[0]/1e6+" addonSumMs="+totals[1]/1e6);
                System.out.println("LS COMMAND PASS "+job.status()+" ticks="+tick+" ms="+elapsed/1e6+
                        " revisitMs="+visit/1e6);
                ready=false;s.halt(false);
            }catch(Throwable t){ready=false;fail(s,t);}
        });
    }
}
