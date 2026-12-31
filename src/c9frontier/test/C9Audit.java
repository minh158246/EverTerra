package com.everterra.next.c9;

import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.Blocks;
import java.util.*;
import net.minecraft.world.entity.*;

public final class C9Audit implements DedicatedServerModInitializer {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    public void onInitializeServer(){
        ServerLifecycleEvents.SERVER_STARTED.register(s->{
            try{
                var l=s.overworld();
                boolean load=Boolean.getBoolean("c9.reload");
                run(l,load);
                System.out.println("C9 AUDIT PASS "+(load?"reload":"create"));
            }catch(Throwable e){System.err.println("C9 FAIL "+e);e.printStackTrace();}
            finally{s.halt(false);}
        });
    }
    static long millisStart(){return System.nanoTime();}
    static double elapsed(long then){return (System.nanoTime()-then)/1e6;}
    static void run(ServerLevel l,boolean load){
        var w=C9World.of(l);
        check(w.state.get("outerRealmsV1",0)==1,"inactive");
        // Same 5 x 5 real LevelChunks for both budgets. All nine includes the first layer.
        int rx=8192,rz=-4096;
        while(Frontier.relativeHeight(w,2,rx,rz)==C9Land.VOID||Frontier.siteAt(2,rx,rz)!=null&&Frontier.siteAt(2,rx,rz).distance(rx,rz)<=Frontier.siteAt(2,rx,rz).radius()+6)rx+=64;
        var p=w.node(2).offset(rx,Frontier.relativeHeight(w,2,rx,rz),rz);
        var list=new ArrayList<LevelChunk>();
        long start=millisStart();
        int cx=p.getX()>>4,cz=p.getZ()>>4;
        for(int a=-2;a<=2;a++)for(int b=-2;b<=2;b++)list.add(l.getChunk(cx+a,cz+b));
        System.out.printf(Locale.ROOT,"FRONTIER native load=%.1f ms n=%d reload=%b%n",elapsed(start),list.size(),load);
        var first=list.get(12);
        if(load){
            for(var c:list)check(Frontier.mask(c)==1022,"lost generated mask "+Frontier.mask(c));
            check(l.getBlockState(p).isAir()&&l.getBlockState(p.below()).is(Blocks.DIAMOND_BLOCK),"edits missing");
            for(var c:list)for(int id=1;id<=9;id++)check(!Frontier.ensure(l,c,id),"replaced terrain");
            check(Frontier.built==0&&Frontier.writes==0,"reload wrote terrain");
            System.out.println("FRONTIER reload 225 stamps, excavation, diamond and zero rewrites PASS");
            sites(l,w,true);
            return;
        }
        check(Frontier.mask(first)==0,"unexpected eager generation");
        check(l.getBlockState(p).isAir(),"preexisting ground");
        check(!Frontier.ensure(l,first,0),"root expanded");
        long w0=Frontier.writes;
        double[] sample=new double[list.size()];
        for(int k=0;k<list.size();k++){
            var c=list.get(k);
            long t=millisStart();
            check(Frontier.ensure(l,c,2),"generate");
            sample[k]=elapsed(t);
            check(Frontier.mask(c)==4,"other layer activation");
        }
        check(!l.getBlockState(p).isAir(),"absent surface");
        check(l.getBlockState(p.below()).is(C9Materials.STRATA[2]),"wrong matrix");
        check(Frontier.naturalGround(w,l,2,p.above()),"outer environment disabled");
        check(!Frontier.naturalGround(w,l,2,p.above(180)),"hazard in void");
        int ores=0;
        for(var c:list){
            int x0=c.getPos().getMinBlockX()-w.tree.x(),z0=c.getPos().getMinBlockZ()-w.tree.z();
            for(var vein:C9Progression.plan(w.seed,2,x0,z0)){
                int h=Frontier.relativeHeight(w,2,vein.x(),vein.z());
                if(h==C9Land.VOID)continue;
                var at=w.node(2).offset(vein.x(),h-vein.depth(),vein.z());
                if(l.getBlockState(at).is(C9Progression.block(vein.id())))ores++;
            }
        }
        check(ores>0,"no physical outer ore veins");
        System.out.println("FRONTIER ORE AND ECOSYSTEM PASS nativeVeins="+ores);
        check(l.getBlockState(p.above(1536)).isAir(),"unexpected upper terrain");
        long w1=Frontier.writes;
        double one=Arrays.stream(sample).sum();
        double[] sorted=sample.clone();Arrays.sort(sorted);
        System.out.printf(Locale.ROOT,"FRONTIER one tier ms=%.3f writes=%d median=%.3f p95=%.3f max=%.3f%n",
            one,w1-w0,sorted[12],sorted[23],sorted[24]);
        l.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());
        l.setBlockAndUpdate(p.below(),Blocks.DIAMOND_BLOCK.defaultBlockState());
        long t=millisStart();
        for(int k=0;k<400;k++)for(var c:list)check(!Frontier.ensure(l,c,2),"repeat");
        System.out.printf(Locale.ROOT,"FRONTIER 10000 hits ms=%.3f%n",elapsed(t));
        check(Frontier.writes==w1,"cache writes");
        double nine=one;
        for(int id:new int[]{1,3,4,5,6,7,8,9})for(var c:list){
            t=millisStart();check(Frontier.ensure(l,c,id),"absent tier");
            nine+=elapsed(t);
        }
        check(Frontier.built==225,"bad count");
        check(l.getBlockState(p).isAir()&&l.getBlockState(p.below()).is(Blocks.DIAMOND_BLOCK),"overwrote edits");
        System.out.printf(Locale.ROOT,"FRONTIER nine tiers ms=%.3f writes=%d columns=%d%n",nine,Frontier.writes-w0,list.size());
        var cow=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
            .getValue(net.minecraft.resources.Identifier.parse("minecraft:cow")).create(l,EntitySpawnReason.COMMAND);
        cow.snapTo(p.getX()+.5,p.getY()+2,p.getZ()+.5,0,0);
        int before=cow.tickCount;
        l.tickNonPassenger(cow);
        check(cow.tickCount==before&&Frontier.asleep(l,p.getY())&&!Frontier.asleep(l,75),"dormant mob");
        System.out.println("FRONTIER dormant mob, ordinary ground and nine-layer isolation PASS");
        sites(l,w,false);
    }
    static void sites(ServerLevel l,C9World w,boolean reload){
        for(int id=1;id<=9;id++){
            var site=Frontier.findSite(w,id,8192,-4096);
            check(site!=null,"no outer site "+id);
            var center=w.node(id).offset(site.x(),site.y(),site.z());
            var c=l.getChunk(center.getX()>>4,center.getZ()>>4);
            if(!reload)Frontier.ensure(l,c,id);
            check((Frontier.mask(c)&(1<<id))!=0,"missing site mask "+id);
            check(l.getBlockState(center).is(C9Shrines.lamp(id))&&l.getBlockState(center.above()).isAir(),"site landing "+id+" "+center);
            var probe=center.offset(site.radius()-2,0,0);
            var d=l.getChunk(probe.getX()>>4,probe.getZ()>>4);
            if(!reload)Frontier.ensure(l,d,id);
            check(!l.getBlockState(probe).isAir(),"outer terrace "+id);
            check(!Frontier.naturalGround(w,l,id,center.above()),"compound hazard "+id);
            System.out.println("FRONTIER SITE PASS "+id+" "+site.kind()+" radius="+site.radius()+" center="+center+" reload="+reload);
        }
    }
}
