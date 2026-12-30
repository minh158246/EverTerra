package com.everterra.next.c9;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.world.level.block.Blocks.*;

/** Rare deterministic, chunk-local fragments of the World Tree on ordinary terrain.
 * Never modifies existing chunks, oceans, or vanilla structure starts/references.
 */
public final class C9Discovery {
    static final int CELL=512;
    record Landmark(int chunkX,int chunkZ){}
    static Landmark candidate(long seed,int cellX,int cellZ){
        long h=C9Terrain.hash(seed^0x4e6f726e4563686fL,cellX,cellZ);
        if((h&3)==0)return null;
        int cx=cellX*(CELL/16)+4+(int)((h>>>8)%24);
        int cz=cellZ*(CELL/16)+4+(int)((h>>>32)%24);
        return new Landmark(cx,cz);
    }
    static boolean matches(C9World w,int cx,int cz){
        var site=candidate(w.seed,Math.floorDiv(cx,CELL/16),Math.floorDiv(cz,CELL/16));
        if(site==null||site.chunkX()!=cx||site.chunkZ()!=cz)return false;
        long r=w.tree.squared(cx*16+8,cz*16+8);
        return r>2400L*2400&&r<(long)(w.layout.settings.maxDistance()+2000)*(w.layout.settings.maxDistance()+2000);
    }
    static void grow(C9World w,ChunkAccess c){
        var cp=c.getPos();
        if(!matches(w,cp.x(),cp.z()))return;
        boolean qa=Boolean.getBoolean("c9.echoOnly");
        if(c.getAllStarts().values().stream().anyMatch(s->s.isValid())||
            c.getAllReferences().values().stream().anyMatch(ref->!ref.isEmpty())){
            if(qa)System.out.println("C9 ECHO SKIP structure "+cp);return;
        }
        // Select a dry solid center of a small cluster; the relic follows natural slopes.
        int wx=0,wz=0,y=0;
        boolean fit=false;
        for(int dx:new int[]{8,6,10})for(int dz:new int[]{8,6,10}){
            int by=c.getHeight(Heightmap.Types.WORLD_SURFACE,dx,dz);
            var p=new BlockPos(cp.getMinBlockX()+dx,by,cp.getMinBlockZ()+dz);
            var ground=c.getBlockState(p);
            if(by<65||by>190||!ground.isSolidRender()||!ground.getFluidState().isEmpty()||!c.getBlockState(p.above()).isAir())continue;
            if(!fit){wx=p.getX();wz=p.getZ();y=by;fit=true;}
        }
        if(!fit){
            if(qa)System.out.println("C9 ECHO SKIP dry center "+cp+" height="+c.getHeight(Heightmap.Types.WORLD_SURFACE,8,8));
            return;
        }
        var out=new C9Terrain.Writer(c,cp.getMinBlockX()-w.tree.x(),cp.getMinBlockZ()-w.tree.z());
        int placed=0;
        for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++){
            double r=Math.hypot(dx,dz);if(r>4.15)continue;
            int ax=wx+dx,az=wz+dz,x=ax-w.tree.x(),z=az-w.tree.z();
            int by=c.getHeight(Heightmap.Types.WORLD_SURFACE,ax&15,az&15);
            var base=new BlockPos(ax,by,az);
            if(dx==0&&dz==0){out.set(x,y+1,z,C9.ECHO);placed++;continue;}
            if(Math.abs(by-y)>8||!c.getBlockState(base).isSolidRender()||!c.getFluidState(base).isEmpty()||!c.getBlockState(base.above()).isAir())continue;
            if(r<=2.1)out.set(x,by+1,z,C9.SAPWOOD);
            else if(Math.abs(dx)==Math.abs(dz)||dx==0||dz==0){
                out.set(x,by+1,z,C9.BARK);
                if(r<3.2)out.set(x,by+2,z,MOSS_BLOCK);
            }else out.set(x,by,z,ROOTED_DIRT);
            placed++;
        }
        if(qa)System.out.println("C9 ECHO GENERATED "+wx+","+(y+1)+","+wz+" detailCells="+placed);
        Heightmap.primeHeightmaps(c,java.util.EnumSet.allOf(Heightmap.Types.class));
    }
    static void interact(ServerPlayer p,BlockPos pos){
        var l=p.level();var w=C9World.of(l);
        if(w==null||!l.getBlockState(pos).is(C9.ECHO)||p.distanceToSqr(Vec3.atCenterOf(pos))>36)return;
        String key="rootEcho:"+p.getUUID()+":"+pos.getX()+":"+pos.getZ();
        if(w.state.get(key,0)>0){p.sendOverlayMessage(Component.literal("This World Root Echo has been attuned."));return;}
        if(!p.getInventory().add(new ItemStack(C9.FRAGMENT))){p.sendOverlayMessage(Component.literal("Make room for the Root Fragment."));return;}
        w.state.put(key,1);w.state.put("clues:"+p.getUUID(),w.state.fragments(p.getUUID())+1);
        l.sendParticles(ParticleTypes.HAPPY_VILLAGER,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,12,.8,.8,.8,.02);
        l.playSound(null,pos,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.9f,.75f);
        p.sendSystemMessage(Component.literal("World Root Echo attuned. Your Norn Compass is more precise."));
    }
}