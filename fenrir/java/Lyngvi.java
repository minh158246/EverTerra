package wolf;

import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import static net.minecraft.world.level.block.Blocks.*;
import static java.lang.Math.*;

/** All columns are deterministic and owned by the chunk being generated. */
public final class Lyngvi {
    public interface Sink{void put(int x,int y,int z,Block b);}
    public static final int[][] STONES={{0,66},{57,33},{57,-33},{0,-66},{-57,-33},{-57,33}};
    public static int near(int x,int z){for(int i=0;i<6;i++)if(abs(x-STONES[i][0])<=4&&abs(z-STONES[i][1])<=4)return i;return -1;}
    static long hash(long s,int x,int z){long h=s+x*0x632BE59BD9B4E019L+z*0x9e3779b97f4a7c15L;h=(h^(h>>>30))*0xbf58476d1ce4e5b9L;h=(h^(h>>>27))*0x94d049bb133111ebL;return h^(h>>>31);}
    public static void generate(long seed,int x0,int z0,Sink out){
        if(abs(x0+8)>195||abs(z0+8)>195)return;
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            double r=hypot(x,z),a=atan2(z,x),edge=sin(7*a)+sin(3*a+.4)+.5*sin(19*a);
            if(r>181+edge*3)continue;
            int n=(int)hash(seed,x,z)&127;
            boolean lake=r>=103+edge*3&&r<132+edge*4&&abs(x)>3;
            boolean river=z< -96&&abs(x-19-6*sin(z*.16))<3;
            double peak=max(0,1-abs(r-157-edge*5)/26);
            int h=r<116?0:(int)(peak*(27+13*sin(a*11)+9*sin(a*23)+4*sin(.3*x+.2*z)));
            int floor=lake||river?-6-(int)(2*sin(x*.16)*cos(z*.22)):h;
            for(int y=-10-(int)(max(0,182-r)*.075);y<floor;y++)
                out.put(x,y,z,y==floor-1?DEEPSLATE_TILES:BLACKSTONE);
            if(lake||river){
                for(int y=floor;y<0;y++)out.put(x,y,z,y==-1&&river?BLUE_ICE:WATER);
                continue;
            }
            Block top=r>126?SNOW_BLOCK:r>98?GRAVEL:n<6?ANDESITE:n<28?TUFF:STONE;
            if(r>8&&r<98){
                double spoke=abs(sin(3*a+PI/2+.045*sin(r*.24)))*r;
                double fault=abs(5*sin(7*a+.08*r)+sin(.27*x)+2*cos(.21*z));
                if(r>54+4*edge&&n<85)top=n%5==0?COBBLED_DEEPSLATE:TUFF;
                if(fault<.28&&r>16)top=n%7==1?NETHER_BRICKS:POLISHED_BLACKSTONE;
                if(spoke<4.8&&r<66)top=n<28?CRACKED_DEEPSLATE_BRICKS:DEEPSLATE_BRICKS;
                if(spoke<.96&&r<60&&(int)r%8<5)top=GILDED_BLACKSTONE;
                if(r>78+5*edge&&n%8<5)top=n%3==0?CALCITE:SNOW_BLOCK;
            }
            int mark=near(x,z);
            if(mark>=0)top=POLISHED_DEEPSLATE;
            if(abs(x)<3&&abs(z)<3)top=CHISELED_DEEPSLATE;
            if(r>11&&r<12)top=POLISHED_BLACKSTONE_BRICKS;
            if(x==0&&z==0)top=WolfMod.SEAL;
            out.put(x,h,z,top);
            if(mark>=0){
                int dx=x-STONES[mark][0],dz=z-STONES[mark][1];
                if(dx==0&&dz==0)out.put(x,1,z,WolfMod.RUNE);
                if(abs(dx)==3&&dz==0)for(int y=1;y<=5;y++)out.put(x,y,z,y==4?OCHRE_FROGLIGHT:CHISELED_DEEPSLATE);
            }
            if(r>127&&h>=2&&h<19&&abs(x)>8){
                int tx=floorDiv(x,8)*8+4,tz=floorDiv(z,8)*8+4;
                int shape=(int)hash(seed,tx,tz)&31;
                if(shape<18&&hypot(tx,tz)>147){
                    int dx=abs(x-tx),dz=abs(z-tz);
                    int ht=8+shape%7;
                    double ar=atan2(tz,tx),ee=sin(7*ar)+sin(3*ar+.4)+.5*sin(19*ar);
                    int base=(int)(max(0,1-abs(hypot(tx,tz)-157-ee*5)/26)*(27+13*sin(ar*11)+9*sin(ar*23)+4*sin(.3*tx+.2*tz)));
                    for(int j=1;j<=ht;j++)if(base+j>h){
                        int size=(int)((ht-j)*.18)+(j%3==0?1:0);
                        if(dx+dz==0)out.put(x,base+j,z,j==ht?SNOW_BLOCK:SPRUCE_LOG);
                        else if(j>=3&&dx+dz<=size)out.put(x,base+j,z,j%3==0?SNOW_BLOCK:SPRUCE_LEAVES);
                    }
                }
            }
            int d=abs(abs(x)-85);
            if(d<6&&abs(z)<6){
                int tower=24-d-abs(z);
                for(int k=1;k<=tower;k++)out.put(x,k,z,k%6==0?GILDED_BLACKSTONE:POLISHED_BASALT);
            }
            if(abs(z)<2&&abs(x)>66&&abs(x)<81){
                int u=abs(x)-66,j=3+(u*u)/19;
                if(z==0||u%4<2)out.put(x,j,z,IRON_BLOCK);
                if(z==0&&u%4>=2)out.put(x,j+1,z,CHAIN_BLOCK());
            }
            if(r>=92&&r<96&&cos(a*14)>.978)for(int y=1;y<8+4*sin(7*a+.8)+sin(x*2);y++)
                out.put(x,y,z,y==4?CHISELED_DEEPSLATE:POLISHED_BLACKSTONE_BRICKS);
            if(r>=140&&r<167&&abs(x+42)<3&&z<0)for(int y=h+1;y<=31;y++)out.put(x,y,z,n<42?BLUE_ICE:PACKED_ICE);
        }
    }
    static Block CHAIN_BLOCK(){return POLISHED_BLACKSTONE;}
}
