package com.everterra.next.c9;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import java.util.Locale;
import static com.everterra.next.c9.C9ExpeditionAudit.ck;

/** Dedicated test addon only. Sample actual chunk boundaries in the large
 * curved supports, then a genuine lazy frontier column at each remote core. */
final class C9BearerAudit {
    static void run(ServerLevel level,C9World w,boolean reload){
        ck(w.realmBearer&&Frontier.enabled(w),"fresh bearer world");
        int offset=w.layout.settings.c9_y_origin_offset();
        long chunks=w.terrain.chunks.sum(),cost=w.terrain.nanos.sum(),start=System.nanoTime();
        int hash=1,centers=0,shifted=0;
        for(int id=0;id<10;id++){
            var path=RealmBearer.LIMBS.get(7*id);
            ck(path.realm()==id,"main bough "+id);
            var point=path.at(.52);
            int x=16*(int)Math.round((point.x+w.tree.x())/16.0),z=(int)Math.round(point.z)+w.tree.z();
            int y=(int)Math.round(point.y)+offset,previous=Integer.MIN_VALUE;
            for(int i=-2;i<=1;i++){
                var c=level.getChunk((x+i)>>4,z>>4);
                int hits=0,outer=0;
                for(int k=-230;k<=230;k++){
                    var p=new BlockPos(x+i,y+k,z);
                    var b=c.getBlockState(p);
                    if(b.is(C9.ROOT_BARK)||b.is(C9.BARK)||b.is(C9.SAPWOOD)||b.is(C9.CROWN_BARK)){
                        hits++;outer=k;
                        hash=31*hash+k;
                    }
                }
                ck(hits>=4&&hits<225,"missing shell or solid plug "+id+" hits="+hits+" at "+(x+i)+","+y+","+z);
                if(previous!=Integer.MIN_VALUE)ck(Math.abs(outer-previous)<30,"support break "+id+" y="+outer+" prev="+previous);
                previous=outer;
            }
            System.out.println("C9 BEARER SEAM PASS id="+id+" point="+point+" top="+previous);
            if(id==0)continue;
            var core=RealmBearer.CORES.get(id);
            var center=w.node(id).offset(core.x(),0,core.z());
            var chunk=level.getChunk(center.getX()>>4,center.getZ()>>4);
            boolean changed=Frontier.ensure(level,chunk,id);
            ck(changed!=reload,"frontier mask "+id+" changed="+changed);
            int h=Frontier.relativeHeight(w,id,core.x(),core.z());
            ck(h!=C9Land.VOID&&h>=-85&&h<=122,"missing core "+id);
            for(int dx=-16;dx<=16;dx++)for(int dz=-16;dz<=16;dz++){
                int px=core.x()+dx,pz=core.z()+dz;
                int height=Frontier.relativeHeight(w,id,px,pz);
                ck(C9Landscape.elevation(w,id,px,pz,true)==height,"stale landscape anchor "+id+" "+px+" "+pz);
                if(height!=C9OuterTerrain.elevation(w.seed,w.layout.settings.realmRadius(),id,px,pz))shifted++;
            }
            ck(!level.getBlockState(center.above(h)).isAir(),"no physical core surface "+id);
            ck(level.getBlockState(center.below(192)).is(C9.SEAL),"seal at "+center);
            ck(!Frontier.ensure(level,chunk,id),"duplicate activation "+id);
            hash=31*hash+h;centers++;
        }
        ck(shifted>0,"no shifted anchors covered");
        System.out.println("C9 LANDSCAPE ANCHOR PASS sampled="+(centers*33*33)+" shifted="+shifted);
        if(reload)ck(w.state.get("audit_bearer_digest",0)==hash,"changed geometry after reload");
        else w.state.put("audit_bearer_digest",hash);
        System.out.printf(Locale.ROOT,"C9 BEARER NATIVE PASS seed=%d seams=10 cores=%d digest=%d terrainChunks=%d terrainWorkMs=%.1f wallMs=%.1f reload=%s%n",
            w.seed,centers,hash,w.terrain.chunks.sum()-chunks,(w.terrain.nanos.sum()-cost)/1e6,(System.nanoTime()-start)/1e6,reload);
    }
}
