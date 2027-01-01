package com.everterra.next.c9;

import abyss.RootAbyss;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import static net.minecraft.world.level.block.Blocks.*;
import static java.lang.Math.*;

/** Nether Root's underside. No world reads, neighbor writes, surface edits or new dimensions. */
public final class NiflheimChamber {
    private NiflheimChamber(){}
    public static BlockPos center(C9World w){ return w.node(0).offset(112,-153,80); }
    public static final int[][] ROOTS={{-16,12},{16,-12},{-16,-12},{16,12}};
    public static final int[][] WELLS={{0,22},{-22,0},{0,-22},{22,0}};
    public static void generate(C9World w, ChunkAccess c){
        var o=center(w);
        int x0=c.getPos().getMinBlockX()-o.getX(),z0=c.getPos().getMinBlockZ()-o.getZ(),y=o.getY();
        if(x0>37||x0< -52||z0>37||z0< -52)return;
        var out=new C9Terrain.Writer(c,x0,z0);
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            double d=hypot(x,z),a=atan2(z,x);
            if(d>37)continue;
            double vein=sin(7*a+.18*d+sin(3*a))+.42*sin(x*.9+z*.41);
            int hash=(int)C9Terrain.hash(w.seed,x,z)&127;
            int roof=y+40+(int)(vein*2-d*d*.009)-hash%4;
            int rim=30+(int)(1.6*cos(5*a)+sin(a*11));
            boolean cliff=d>=rim;
            if(cliff){
                // Ribbed basalt cavern. Root buttresses twist into the Nether ceiling.
                if(d<rim+5) for(int j=y-5;j<=roof+4;j++){
                    double rib=sin(13*a+j*.065+sin(5*a));
                    out.set(x,j,z,rib>.61?C9.ROOT_BARK:rib<-.64?POLISHED_BASALT:DEEPSLATE);
                }
                continue;
            }
            for(int j=y-5;j<=roof;j++)if(!out.get(x,j,z).isAir())out.set(x,j,z,AIR);
            out.span(x,y-7,y-6,z,BLACKSTONE);
            out.set(x,y-5,z,hash%9==0?SOUL_LANTERN:CRYING_OBSIDIAN);
            boolean well=false;
            for(int[] v:WELLS)if(hypot(x-v[0],z-v[1])<=3.1)well=true;
            double seam=abs(sin(6*a+.11*d+.48*sin(d*.48)))*d;
            var paving=well?(hash%3==0?SEA_LANTERN:PEARLESCENT_FROGLIGHT):
                seam<.72?C9.ROOT_BARK:seam<1.45?POLISHED_BLACKSTONE_BRICKS:
                hash<8?SCULK:hash<40?COBBLED_DEEPSLATE:hash<88?DEEPSLATE_TILES:TUFF_BRICKS;
            if(d>25.8)paving=hash%3==0?SHROOMLIGHT:NETHER_BRICKS;
            if(d<2.8)paving=RootAbyss.SCAR;
            if(d>=4&&d<=8.5&&seam<1.45&&hash<27)paving=WARPED_HYPHAE;
            if(abs(x)<=19&&abs(z)<=19&&d>4&&d<19&&abs(d-12)<2.6)paving=RootAbyss.CRUST;
            out.set(x,y,z,paving);
            for(int[] v:ROOTS)if(hypot(x-v[0],z-v[1])<=2.45){
                out.set(x,y,z,RootAbyss.CRUST);
                double gap=hypot(x-v[0],z-v[1]);
                out.span(x,y+1,y+(gap<1.6?5:1+hash%3),z,RootAbyss.ANCHOR);
            }
            if(d>26&&d<rim-1){
                int height=(int)(1.2+(d-26)*1.35+max(0,vein*2));
                out.span(x,y+1,y+height,z,hash%3==0?BASALT:POLISHED_BLACKSTONE);
                if(hash%7==1)out.set(x,y+height+1,z,SOUL_LANTERN);
            }
            out.span(x,roof+1,roof+5,z,vein>.2?C9.ROOT_BARK:BLACKSTONE);
            if(hash%15==0)out.set(x,roof,z,SHROOMLIGHT);
            if(d>24&&hash%4==1){
                out.span(x,roof-hash%11,roof,z,C9.ROOT_BARK);
                out.set(x,roof-hash%11-1,z,HANGING_ROOTS);
            }
            // The crooked load-bearing root reaches the existing Nether Root underside.
            for(int h=1;h<=96;h++){
                double r=hypot(x-1.6*sin(.16*h),z-1.35*sin(.26*h));
                double radius=2.5+.44*sin(a*5+h*.21)+max(0,6-h)*.39+max(0,min(6,h-24))*.55;
                if(r<radius)out.set(x,y+h,z,r<1.25?C9.SAPWOOD:
                    sin(a*4+h*.25)>.84&&cos(h*.72+a*7)>.42?SHROOMLIGHT:
                    sin(a*9-h*.27)>.4?STRIPPED_DARK_OAK_WOOD:C9.ROOT_BARK);
                else if(r<radius+.82&&cos(a*6+h*.38)>.5)out.set(x,y+h,z,CRIMSON_HYPHAE);
                if(h>=6&&h<=36)for(int[] v:ROOTS){
                    double f=(h-6)/30.;
                    double dx=x-v[0]*(1-.72*f)-sin(h*.21)*f*3,dz=z-v[1]*(1-.72*f)+cos(h*.18)*f*3;
                    if(dx*dx+dz*dz<4+5*f)out.set(x,y+h,z,C9.ROOT_BARK);
                }
            }
        }
    }
}
