package com.everterra.next.c9;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.chunk.*;
import static net.minecraft.world.level.block.Blocks.*;
import java.util.*;

/** Lazy outer realm generation, integrated into C9. Main server thread only. No forced chunk tickets. */
public final class Frontier {
    private static final AttachmentType<Integer> MASK=AttachmentRegistry.createPersistent(
        Identifier.parse("everterra_c9_frontier:generated_v1"),Codec.INT);
    private static final String KEY="outerRealmsV1";
    private static final int RANGE=3;
    private static boolean fresh;
    private static ServerLevel active;
    private static C9World world;
    private static int occupied;
    private static final List<Holder<Biome>> biomes=new ArrayList<>();
    public static int built;
    public static long writes,work;
    static void register(){
        ServerTickEvents.START_LEVEL_TICK.register(Frontier::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(s->reset());
    }
    static void reset(){
        active=null;world=null;occupied=0;fresh=false;biomes.clear();built=0;writes=work=0;
    }
    static void open(ServerLevel l,C9World w,boolean newWorld){
        reset();
        fresh=newWorld;
        if(fresh)w.state.put(KEY,1);
        if(w.state.get(KEY,0)!=1){
            System.out.println("C9 FRONTIER inactive for pre-existing world");
            return;
        }
        active=l;world=w;
        for(int i=0;i<=9;i++){
            var key=ResourceKey.create(Registries.BIOME,Identifier.parse(w.layout.layer(i).rule().biomeSet()));
            biomes.add(l.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key));
        }
        System.out.println("C9 FRONTIER active fresh="+fresh);
    }
    public static boolean enabled(C9World w){return w!=null&&world==w&&active!=null;}
    public static boolean asleep(ServerLevel l,int y){
        if(l!=active||y<world.layout.layer(1).lowerBoundaryY())return false;
        int id=world.layout.realm(y);
        return id>0&&(occupied&(1<<id))==0;
    }
    public static int mask(LevelChunk chunk){return chunk.getAttachedOrElse(MASK,0);}
    static void tick(ServerLevel l){
        if(l!=active)return;
        occupied=0;
        var people=l.players();
        for(var p:people)if(p.isAlive()&&!p.isRemoved()){
            int id=world.layout.realm(p.getBlockY());
            if(id>0)occupied|=1<<id;
        }
        if(occupied==0)return;
        long t=l.getGameTime();
        boolean spent=false;
        for(int n=0;n<people.size();n++){
            var p=people.get(Math.floorMod(t+n,people.size()));
            if(!p.isAlive()||p.isRemoved())continue;
            int id=world.layout.realm(p.getBlockY());
            if(id<=0)continue;
            long dist=world.tree.squared(p.getBlockX(),p.getBlockZ());
            if(dist>4608L*4608&&t%20==0)C9View.send(world,p,0);
            int inner=(int)(world.layout.settings.realmRadius()*.85)-(RANGE+2)*16;
            if(!spent&&dist>(long)inner*inner)spent=near(l,id,p.getBlockX()>>4,p.getBlockZ()>>4);
            if(!p.isSpectator()&&!C9RealmCycle.active(world.layout.settings.realmRadius(),id,dist))
                C9Environment.apply(l,world,p,id,t);
        }
    }
    // Visit only loaded columns. A shared one-column budget bounds work across players.
    static boolean near(ServerLevel l,int id,int cx,int cz){
        int limit=Math.min(RANGE,l.getServer().getPlayerList().getViewDistance());
        for(int r=0;r<=limit;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
            var chunk=l.getChunkSource().getChunkNow(cx+x,cz+z);
            if(chunk!=null&&ensure(l,chunk,id))return true;
        }
        return false;
    }
    static boolean ensure(ServerLevel l,LevelChunk c,int id){
        if(l!=active||id<1||id>9||c.getLevel()!=l||!l.getServer().isSameThread())return false;
        int mask=mask(c);
        if((mask&(1<<id))!=0)return false;
        int ax=c.getPos().getMinBlockX(),az=c.getPos().getMinBlockZ();
        int x0=ax-world.tree.x(),z0=az-world.tree.z(),radius=world.layout.settings.realmRadius();
        if(Math.hypot(x0+8,z0+8)<radius*.85-12)return false;
        long start=System.nanoTime();
        long seed=world.seed+id*1999L;
        int y=world.floor(id);
        var biome=biomes.get(id);
        var band=world.layout.layer(id);
        var out=new Painter(l,c);
        for(int i=0;i<16;i++)for(int j=0;j<16;j++){
            int x=x0+i,z=z0+j;
            if(Math.hypot(x,z)<=radius*(.92+.07*C9Land.noise(seed,x,z,120)))continue;
            int h=C9Land.elevation(world.seed,32_000_000,id,x,z);
            if(h==C9Land.VOID)continue;
            int top=y+h;
            double fine=C9Land.noise(seed+1,x,z,28);
            double g=1-Math.abs(C9Land.noise(seed+76,x+fine*17,z,82)),ridge=g*g*g;
            int thick=7+(int)(5*ridge+2*fine);
            out.x=ax+i;out.z=az+j;
            // Shallow suspended shelves. Never overwrite player builds, existing boughs or fluids.
            out.put(band.lowerBoundaryY(),C9.SEAL);
            out.put(top,C9Landscape.surface(id,h,fine,ridge,C9Materials.GROUND[id]));
            for(int dy=1;dy<=thick;dy++)out.put(top-dy,C9Materials.STRATA[id]);
            if(id==5&&h<0){
                for(int dy=top+1;dy<=y;dy++)out.put(dy,WATER);
            }else decorate(out,id,seed,x,z,top);
        }
        int first=c.getSectionIndex(band.lowerBoundaryY());
        var section=c.getSection(first);
        section.fillBiomesFromNoise((x,k,z)->biome,ax>>2,band.lowerBoundaryY()>>2,az>>2);
        for(int i=first+1;i<=c.getSectionIndex(band.upperBoundaryY());i++)
            ((com.everterra.next.c9.mixin.C9BiomeSection)(Object)c.getSection(i)).c9$setBiomes(section.getBiomes().copy());
        c.setAttached(MASK,mask|(1<<id));
        c.markUnsaved();
        if(!l.getChunkSource().chunkMap.getPlayers(c.getPos(),false).isEmpty())
            l.getChunkSource().chunkMap.resendBiomesForChunks(List.of(c));
        work+=System.nanoTime()-start;built++;
        return true;
    }
    private static void decorate(Painter out,int id,long seed,int x,int z,int top){
        int gx=Math.floorDiv(x,16),gz=Math.floorDiv(z,16);
        long key=C9Land.hash(seed,gx,gz);
        int u=x-gx*16-3-(int)((key>>>8)%10),v=z-gz*16-3-(int)((key>>>15)%10);
        int q=u*u+v*v;
        if(q>9||((key>>>6)&3)==0)return;
        int h=4+(int)((key>>>22)&3);
        if(id==1||id==3||id==4||id==9){
            if(q>2)return;
            int tip=top+h+(id==4?4:1)-q*2;
            for(int k=top+1;k<tip;k++)out.put(k,id==1?BONE_BLOCK:id==4?PACKED_ICE:C9Materials.STRATA[id]);
            out.put(tip,q==0?C9Materials.SKY[id]:C9Materials.GROUND[id]);
        }else{
            int cy=C9Land.elevation(world.seed,32_000_000,id,x-u,z-v);
            if(cy==C9Land.VOID||id==5&&cy<1)return;
            int cap=world.floor(id)+cy+h+(id==6?4:0);
            if(q==0)for(int k=top+1;k<cap;k++)
                out.put(k,switch(id){case 5->JUNGLE_LOG;case 6->SPRUCE_LOG;case 7->ACACIA_LOG;case 8->CHERRY_LOG;default->OAK_LOG;});
            var leaves=switch(id){case 5->JUNGLE_LEAVES;case 6->SPRUCE_LEAVES;case 7->ACACIA_LEAVES;case 8->CHERRY_LEAVES;default->OAK_LEAVES;};
            for(int k=id==6?-4:-1;k<=2;k++){
                if(cap+k<=top||q==0&&k<0)continue;
                if(id==6?q>2-(k>0?1:0):id==7?k>0:q+k*k*2>9)continue;
                out.put(cap+k,leaves);
            }
        }
    }
    private static final class Painter {
        final ServerLevel level;final LevelChunk chunk;
        int x,z;
        Painter(ServerLevel level,LevelChunk chunk){this.level=level;this.chunk=chunk;}
        void put(int y,Block block){
            var pos=new BlockPos(x,y,z);
            if(!chunk.getBlockState(pos).isAir())return;
            var state=block.defaultBlockState();
            if(block instanceof LeavesBlock)state=state.setValue(LeavesBlock.PERSISTENT,true);
            chunk.setBlockState(pos,state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS);
            level.getChunkSource().blockChanged(pos);
            writes++;
        }
    }
}
