package com.everterra.next.c9;
import static net.minecraft.world.level.block.Blocks.*;
import net.minecraft.world.level.block.Block;
import com.everterra.next.c9.C9Shrines.Column;

/** Deterministic, terrain-fitted native landmark construction. */
final class C9Landmarks {
    // Natural, dry 17x17 foundation. Leave the corners unpaved and face the
    // tree. The entrance at v=-7 is shared with the seed-relative viewpoint.
    static void field(C9Terrain.Writer out,C9Sites.Site s,int x,int y,int z,Block soil){
        int id=s.id(),dx=x-s.x(),dz=z-s.z(),u=s.u(dx,dz),v=s.v(dx,dz);
        int a=Math.abs(u),b=Math.abs(v),q=u*u+v*v;
        var c=new Column(out,x,y,z);
        var stone=C9Materials.MASONRY[id];
        var crystal=C9Materials.SKY[id];
        boolean path=a<=1&&v<0, paving=q<=31&&id!=7&&id!=8;
        c.at(0,path||paving?stone:q<54||a==5&&v==-5?C9Materials.GROUND[id]:soil);
        C9FieldArchitecture.draw(c,s,u,v);
        // Built-in trim and low waylights. The footprint stays open at the entrance.
        if(a==4&&v==-6){
            c.fill(1,2,stone);c.at(3,crystal);
        }
        if(b==5&&a>=3&&a<=5&&v>0&&id!=0&&id!=7)c.at(1,stone);
        // A distant sky marker over the rear flank of the first site in a group.
        // A few connected solid crystals, never a full floating layer.
        if(s.style()==0){
            int h=32+Math.floorMod(id*7,15);
            int r=Math.abs(u-4)+Math.abs(v-4);
            if(r<=2){
                c.fill(h-2+r,h+2-r,r==2?stone:crystal);
                if(r==0)c.at(h+3,crystal);
            }
        }
    }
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
