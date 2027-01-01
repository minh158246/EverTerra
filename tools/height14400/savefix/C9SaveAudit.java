package com.everterra.next.c9;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.ChunkPos;
import it.unimi.dsi.fastutil.longs.LongSet;
public final class C9SaveAudit implements DedicatedServerModInitializer {
  private final List<BlockPos> pos=new ArrayList<>();
  private final List<LevelChunk> chunks=new ArrayList<>();
  private Method save,holder;
  private LongSet eager;
  private AtomicInteger active;
  private int ticks,phase,after,maxActive,initialReady;
  private long start,slowTick,last;
  private static Field field(Class<?> c,String s)throws Exception{var f=c.getDeclaredField(s);f.setAccessible(true);return f;}
  private int dirty(){int n=0;for(var c:chunks)if(c.isUnsaved())++n;return n;}
  private int queued(){int n=0;for(var c:chunks)if(eager.contains(c.getPos().pack()))++n;return n;}
  // Read the original native storage record while no write is pending. Do not
  // force save or rely on volatile unsaved flags, which normal ticks re-mark.
  private int persisted(ChunkMap map){int total=0;for(int i=0;i<chunks.size();i++){
    var c=chunks.get(i);var p=pos.get(i);var opt=map.read(c.getPos()).join();if(opt.isEmpty())continue;
    for(var raw:opt.get().getListOrEmpty("sections")){
      if(!(raw instanceof net.minecraft.nbt.CompoundTag sec)||sec.getIntOr("Y",Integer.MIN_VALUE)!=(p.getY()>>4))continue;
      var states=sec.getCompoundOrEmpty("block_states");var palette=states.getListOrEmpty("palette");
      if(palette.isEmpty())continue;int index=0;
      if(palette.size()>1){int bits=Math.max(4,32-Integer.numberOfLeadingZeros(palette.size()-1));int per=64/bits;int coord=((p.getY()&15)<<8)|((p.getZ()&15)<<4)|(p.getX()&15);var data=states.getLongArray("data").orElseThrow();index=(int)((data[coord/per]>>>((coord%per)*bits))&((1L<<bits)-1));}
      var entry=palette.get(index); String name=entry instanceof net.minecraft.nbt.StringTag key?key.value():entry instanceof net.minecraft.nbt.CompoundTag block?block.getStringOr("Name",""):""; if(name.equals("minecraft:gold_block"))++total;
    }
  }return total;}
  public void onInitializeServer(){ServerTickEvents.END_SERVER_TICK.register(s->{try{
    var level=s.overworld();var map=level.getChunkSource().chunkMap;
    boolean reload=Boolean.getBoolean("c9.reload");
    if(phase==3)return;
    if(++ticks==10){
      var w=C9World.of(level); if(w==null)throw new AssertionError("C9 not loaded");
      int cx=w.tree.x()>>4,cz=w.tree.z()>>4;
      for(int z=-2;z<=2;z++)for(int x=-2;x<=2;x++){
        int xx=cx+x,zz=cz+z;var p=new BlockPos(xx*16+8,14000,zz*16+8);pos.add(p);
        if(!reload)level.setChunkForced(xx,zz,true);
        var c=level.getChunk(xx,zz);chunks.add(c);
        if(reload&&!level.getBlockState(p).is(Blocks.GOLD_BLOCK))throw new AssertionError("missing saved marker "+p);
      }
      if(reload){System.out.println("C9 SAVE RELOAD 25 markers PASS");System.out.println("C9 AUDIT PASS reload");phase=3;s.halt(false);return;}
      save=ChunkMap.class.getDeclaredMethod("saveAllChunks",boolean.class);save.setAccessible(true);
      holder=ChunkMap.class.getDeclaredMethod("getVisibleChunkIfPresent",long.class);holder.setAccessible(true);
      eager=(LongSet)field(ChunkMap.class,"chunksToEagerlySave").get(map);active=(AtomicInteger)field(ChunkMap.class,"activeChunkWrites").get(map);
      phase=1;
    }
    if(phase==1&&ticks>=40){
      int ready=0;for(var c:chunks){var h=(ChunkHolder)holder.invoke(map,c.getPos().pack());if(h!=null&&h.isReadyForSaving()&&h.wasAccessibleSinceLastSave())ready++;}
      if(ready<25&&ticks<180)return;
      if(ready<25)throw new AssertionError("ready "+ready);
      for(var p:pos)if(!level.setBlock(p,Blocks.GOLD_BLOCK.defaultBlockState(),3))throw new AssertionError("marker placement "+p);
      initialReady=ready;int before=dirty();if(before!=25)throw new AssertionError("dirty before "+before);
      long t=System.nanoTime();save.invoke(map,false);long ns=System.nanoTime()-t;
      after=dirty();System.out.printf(Locale.ROOT,"C9 SAVE AUTOSAVE ready=%d dirtyBefore=%d dirtyAfter=%d queued=%d active=%d elapsedMs=%.3f%n",ready,before,after,queued(),active.get(),ns/1e6);
      start=System.nanoTime();last=start;phase=2;return;
    }
    if(phase==2){long n=System.nanoTime();slowTick=Math.max(slowTick,n-last);last=n;maxActive=Math.max(maxActive,active.get());
      if(ticks%20==0)System.out.printf("C9 SAVE DRAIN tick=%d dirty=%d queued=%d active=%d%n",ticks,dirty(),queued(),active.get());
      if(ticks%40==0 && active.get()==0 && persisted(map)==25){
        System.out.printf(Locale.ROOT,"C9 SAVE DRAIN PASS persisted=25 deferredInitially=%d elapsedMs=%.3f maxTickMs=%.3f maxActive=%d%n",after,(n-start)/1e6,slowTick/1e6,maxActive);
        // Prove final flush can still persist all data, and clear every ticket.
        for(var c:chunks)level.setChunkForced(c.getPos().x(),c.getPos().z(),false);
        System.out.println("C9 AUDIT PASS create");phase=3;s.halt(false);return;
      }
      if((n-start)>100_000_000_000L)throw new AssertionError("drain timeout dirty="+dirty()+" queued="+queued()+" active="+active.get());
    }
  }catch(Throwable t){t.printStackTrace();System.err.println("C9 SAVE AUDIT FAIL "+t);phase=3;s.halt(false);}});}
}


