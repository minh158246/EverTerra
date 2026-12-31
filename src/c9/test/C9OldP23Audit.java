package com.everterra.next.c9;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import static com.everterra.next.c9.C9ExpeditionAudit.ck;

/** Use a cloned real P144.23 client fixture, not a synthetic fresh save. */
final class C9OldP23Audit {
    static void run(ServerLevel l,C9World w){
        ck(w!=null&&!w.realmBearer&&Frontier.enabled(w)&&w.expeditions.length==10,"P23 acquired new geometry or lost legacy state");
        boolean first=Boolean.parseBoolean(System.getenv("C9_OLD_P23_FIRST"));
        var node=w.node(2);l.getChunk(node.getX()>>4,node.getZ()>>4);
        ck(l.getBlockState(node).is(C9.HEART),"legacy heart missing");
        int hash=1,unchanged=0,newShellHits=0;
        for(int id:new int[]{4,7}){
            // New bearer boughs would occupy this deep gap. Generate a pair
            // of neighbouring chunks spanning an actual chunk edge in old geometry.
            var v=RealmBearer.LIMBS.get(7*id).at(.52);
            int x=16*(int)Math.round((w.tree.x()+v.x)/16.0),z=w.tree.z()+(int)Math.round(v.z);
            int y=w.layout.settings.c9_y_origin_offset()+(int)Math.round(v.y);
            for(int i=-2;i<=1;i++){
                var chunk=l.getChunk((x+i)>>4,z>>4);
                for(int k=-95;k<=95;k++){
                    var state=chunk.getBlockState(new BlockPos(x+i,y+k,z));
                    if(state.is(C9.BARK)||state.is(C9.ROOT_BARK)||state.is(C9.SAPWOOD)||state.is(C9.CROWN_BARK))newShellHits++;
                    hash=31*hash+net.minecraft.world.level.block.Block.getId(state);
                }
            }
            // Legacy frontier cells still follow the old height field, not the
            // P144.24 raised-core profile. Sample the core and an adjacent edge.
            var core=RealmBearer.CORES.get(id);int cx=w.tree.x()+core.x(),cz=w.tree.z()+core.z();
            int bx=(cx>>4)<<4;
            for(int a=-1;a<=0;a++){
                var chunk=l.getChunk((bx>>4)+a,cz>>4);
                boolean changed=Frontier.ensure(l,chunk,id);
                ck(changed==first,"legacy frontier activation/reload mismatch "+id+" "+a);
                for(int i=0;i<16;i++){
                    int xx=bx+a*16+i-w.tree.x(),zz=cz-w.tree.z();
                    int prior=C9OuterTerrain.elevation(w.seed,w.layout.settings.realmRadius(),id,xx,zz);
                    int h=Frontier.relativeHeight(w,id,xx,zz);
                    int raised=RealmBearer.height(w.seed,id,xx,zz,w.layout.settings.realmRadius(),prior);
                    if(h==prior&&raised!=prior)unchanged++;
                    var p=new BlockPos(w.tree.x()+xx,w.floor(id)-192,cz);
                    ck(l.getBlockState(p).is(C9.SEAL),"missing legacy seal "+p);
                    hash=31*hash+h;
                }
            }
        }
        ck(newShellHits==0&&unchanged>=16,"P23 geometry retrofitted: bark="+newShellHits+" prior="+unchanged);
        if(first)w.state.put("audit_old23_digest",hash);else ck(w.state.get("audit_old23_digest",0)==hash,"new border not persisted");
        System.out.printf(java.util.Locale.ROOT,"C9 OLD P23 BORDER PASS legacyColumns=%d newShellHits=%d digest=%d first=%s%n",unchanged,newShellHits,hash,first);
    }
}
