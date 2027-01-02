package com.everterra.next.c9;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.block.Block;
import static net.minecraft.world.level.block.Blocks.*;
import static java.lang.Math.*;

public final class BellMountain {
    public static final int SOUTH=1824;
    public static BlockPos center(C9World w){return w.node(3).offset(0,0,SOUTH);}
    public static boolean reserved(int layer,int x,int z){
        return layer==3 && abs(x)<141 && abs(z-SOUTH)<141 && x*x+(z-SOUTH)*(z-SOUTH)<=140*140;
    }
    public static void place(C9World w,ChunkAccess chunk){
        var pos=center(w);
        int sx=chunk.getPos().getMinBlockX()-pos.getX(),sz=chunk.getPos().getMinBlockZ()-pos.getZ(),base=pos.getY();
        if(abs(sx+8)>150||abs(sz+8)>150)return;
        var out=new C9Terrain.Writer(chunk,sx,sz);
        for(int x=sx;x<sx+16;x++)for(int z=sz;z<sz+16;z++){
            double r=hypot(x,z),a=atan2(x,z),n=sin(7*a)+.56*sin(13*a)+.19*sin(31*a);
            if(r>126+7*n)continue;
            int terrace=max(0,min(9,(int)((r-39)/4)));
            double peak=max(0,1-hypot(x*.86,z+89)/41);
            int h=r<75?-terrace:(int)(-10+(14+8*cos(8*a)+5*sin(23*a))*max(0,1-abs(99-r+n*6)/26)
                    +65*pow(peak,1.36)+2*sin(x*.31+z*.51));
            if(r>=75&&r<82)h=-10;
            int bottom=(int)(-20-45*max(0,1-r/126)+5*n+3*cos(.32*x));
            boolean vein=abs(sin(x*.42+sin(z*.25)*3)+cos(z*.27))<.075;
            for(int y=bottom;y<h;y++)out.set(x,base+y,z,vein&&y>=h-4&&r>74?REDSTONE_BLOCK:y<h-4?BLACKSTONE:DEEPSLATE);
            Block tile=r>74?(vein?REDSTONE_BLOCK:sin(x*.31+z*.49)>0?POLISHED_BASALT:BLACKSTONE):
                (x+z)%9==0?CRACKED_DEEPSLATE_TILES:DEEPSLATE_TILES;
            if(r>41&&r<75)tile=(int)(r+1)%4==0?GILDED_BLACKSTONE:POLISHED_BLACKSTONE_BRICKS;
            if(r<40){
                double rune=r*abs(sin(6*a));
                if(r<10||rune<1.5)tile=POLISHED_BLACKSTONE;
                if(abs(r-8)<.49||abs(r-15)<.46||abs(r-37)<.48||rune<.65&&r>16&&r<35)tile=GILDED_BLACKSTONE;
                if(abs(r-33)<1.25&&cos(a*24)>.25)tile=RED_NETHER_BRICKS;
                if(abs(r-14)<.5&&sin(a*12)>.34)tile=OCHRE_FROGLIGHT;
                if(abs(r-26)<1.4&&cos(8*a)<-.74)tile=WATER;
            }
            if(x==0&&z==0)tile=CHISELED_POLISHED_BLACKSTONE;
            out.set(x,h+base,z,tile);
            if(x==0&&z==0)out.set(x,base+1,z,BELL);
            // Eight roofed gnomons. Their actual stone columns stop gusts.
            if(r>=26&&r<=40){
                double b=(round((a-PI/8)/(PI/4.))+.5)*PI/4;
                int dx=abs(x-(int)round(32*sin(b))),dz=abs(z-(int)round(32*cos(b))),q=max(dx,dz);
                if(q<=2){
                    if(q<2)for(int y=1;y<11;y++)out.set(x,base+y,z,y==1||y==9?GILDED_BLACKSTONE:y==8?OCHRE_FROGLIGHT:RED_NETHER_BRICKS);
                    out.set(x,base+10+(dx==2&&dz==2?1:0),z,DEEPSLATE_BRICKS);
                    if(q<=1)out.set(x,base+11,z,BLACKSTONE);
                    if(q==0)out.set(x,base+12,z,GOLD_BLOCK);
                }
            }
            if(r>79&&r<122){
                double angle=round(a*17/TAU)*TAU/17;
                double d=hypot(x-102*sin(angle),z-102*cos(angle));
                if(d<5){
                    int y=base+39+(int)(13*sin(angle*7));
                    for(int k=0;k<10-d*2;k++)if(y-k>base+h)out.set(x,y-k,z,k==0&&d<2?REDSTONE_BLOCK:BLACKSTONE);
                }
            }
        }
    }
}
