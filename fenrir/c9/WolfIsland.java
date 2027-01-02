package com.everterra.next.c9;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.core.BlockPos;
public final class WolfIsland{
    public static final int EAST=1840;
    public static int frontierHeight(C9FrontierSites.Site site,int x,int z,int h,int layer){
        int dx=x-EAST;
        if(layer==2&&Math.abs(z)<=192&&Math.abs(dx)<=192&&dx*dx+z*z<=192*192)return C9Land.VOID;
        return C9FrontierSites.terrace(site,x,z,h);
    }
    public static BlockPos center(C9World w){return w.node(2).offset(EAST,0,0);}
    public static void place(C9World w,ChunkAccess c){
        var o=center(w);int x0=c.getPos().getMinBlockX()-o.getX(),z0=c.getPos().getMinBlockZ()-o.getZ();
        if(Math.abs(x0+8)>195||Math.abs(z0+8)>195)return;
        var f=new C9Terrain.Writer(c,x0,z0);
        wolf.Lyngvi.generate(w.seed,x0,z0,(x,y,z,b)->f.set(x,y+o.getY(),z,b));
    }
}
