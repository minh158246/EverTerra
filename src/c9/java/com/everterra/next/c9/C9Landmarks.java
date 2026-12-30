package com.everterra.next.c9;
import static net.minecraft.world.level.block.Blocks.*;
import net.minecraft.world.level.block.Block;
import com.everterra.next.c9.C9Shrines.Column;

/** Deterministic, terrain-fitted native landmark construction. */
final class C9Landmarks {
    static int terrace(C9Sites.Site site,int x,int z,int natural){
        int distance=Math.max(Math.abs(x-site.x()),Math.abs(z-site.z()))-site.radius();
        if(distance<=0)return site.y();
        if(natural==C9Land.VOID||site.id()==5||site.id()==0)return natural;
        return (int)Math.round(site.y()+(natural-site.y())*C9Land.smooth(distance/5.));
    }
    static void build(C9Terrain.Writer out,C9Sites.Site s,int x,int z,int worldY,int natural){
        int id=s.id(),r=s.radius(),t=s.scale().ordinal();
        int dx=x-s.x(),dz=z-s.z(),u=s.u(dx,dz),v=s.v(dx,dz);
        var c=new Column(out,x,worldY,z);
        // Preserve native water and lava beneath spaced pier supports.
        if(id==0||id==5){
            int a=Math.abs(u),b=Math.abs(v),m=Math.max(a,b),bed=Math.min(-2,natural-s.y());
            Block pier=id==0?POLISHED_BASALT:PRISMARINE_BRICKS;
            if(a%5==0&&b%5==0||m==r&&Math.min(a,b)%6==0)c.fill(bed,-1,pier);
            else c.fill(-1,-1,C9BranchDistricts.floor(id));
        }
        C9Architecture.draw(c,id,u,v,r,t,s.style(),s.turn(),false);
    }
}
