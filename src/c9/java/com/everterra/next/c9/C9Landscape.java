package com.everterra.next.c9;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import static net.minecraft.world.level.block.Blocks.*;

/** Ground cover and silhouettes. Reconstruct a single jittered origin on both sides of a chunk edge. */
final class C9Landscape {
    static Block surface(int id,int delta,double fine,double ridge,Block fallback){
        // Retain water beds, summit snow, fertile soils and steep mineral ridges.
        if(fine>.14&&fine<.49&&ridge<.55&&((id!=0&&id!=5)||delta>2)&&(id!=4||delta<53))
            return C9Materials.GROUND[id];
        return switch(id){
            case 0 -> fine>.45?BASALT:delta<2?BLACKSTONE:fallback;
            case 1 -> ridge>.78?SOUL_SAND:fine<-.43?DEEPSLATE:fallback;
            case 2 -> fine<-.6?COARSE_DIRT:fallback;
            case 3 -> ridge>.93?CALCITE:fallback;
            case 4 -> delta>62?SNOW_BLOCK:ridge>.55?PACKED_ICE:delta<22?STONE:fallback;
            case 5 -> delta<=1?SAND:fine<-.33?GRASS_BLOCK:fallback;
            case 6 -> fine>.35?QUARTZ_BRICKS:ridge>.55?CALCITE:GRASS_BLOCK;
            case 7 -> ridge>.6?TUFF:fine>.25?MOSS_BLOCK:fallback;
            case 8 -> fine<-.34?PODZOL:fallback;
            default -> ridge>.68?C9.SAPWOOD:fine>.25?MOSS_BLOCK:fallback;
        };
    }
    static void grow(C9Terrain.Writer out,C9World w,int id,int x,int top,int z){
        long seed=w.seed+id*1999L;
        int floor=w.floor(id);
        if(id==5&&Math.hypot(x+84,z-10)<40)return;
        if(id==8&&Math.abs(C9Land.noise(seed+800,x,z,67))<.075){
            // Shallow still pools on the valley floor, contained within the bank.
            if(top==floor){out.set(x,top-1,z,PRISMARINE);out.set(x,top,z,WATER);}
            else out.set(x,top,z,MOSSY_COBBLESTONE);
            return;
        }
        if(id==7&&Math.abs(C9Land.noise(seed+800,x,z,67))<.05){out.set(x,top,z,TERRACOTTA);return;}
        int cell=switch(id){case 8->13;case 7->16;case 2,5->18;case 6->31;case 9->28;default->21;};
        int gx=Math.floorDiv(x,cell),gz=Math.floorDiv(z,cell);
        long key=C9Land.hash(seed,gx,gz);
        int cx=gx*cell+4+(int)Math.floorMod(key,cell-8);
        int cz=gz*cell+4+(int)Math.floorMod(key>>>8,cell-8);
        int dx=x-cx,dz=z-cz,r2=dx*dx+dz*dz;
        if(r2>16||((key>>>14)&7)<(id==2?4:id==6?5:1))return;
        if(w.sites.at(id,cx,cz)!=null||w.fields.at(id,cx,cz)!=null||Math.hypot(cx,cz)<68||cx>0&&cx<304&&Math.abs(cz)<10)return;
        if(id==8&&Math.abs(C9Land.noise(seed+800,cx,cz,67))<.075||
           id==7&&Math.abs(C9Land.noise(seed+800,cx,cz,67))<.05)return;
        int base=C9Land.elevation(w.seed,w.layout.settings.realmRadius(),id,cx,cz);
        if(base==C9Land.VOID||(id==5||id==0)&&base<0)return;
        int h=5+(int)((key>>>19)&3);
        int y=floor+base;
        if(id==0||id==1||id==3||id==9){
            if(id==3){if(r2==0){out.span(x,y+1,y+h,z,CHORUS_PLANT);out.set(x,y+h+1,z,CHORUS_FLOWER);}return;}
            if(r2>4)return;
            int peak=y+h+(id==9?6:2)-2*r2;
            if(peak>top){
                out.span(x,top+1,peak,z,id==0?BASALT:id==1?BONE_BLOCK:AMETHYST_BLOCK);
                if(r2==0)out.set(x,peak,z,C9Shrines.lamp(id));
            }
            return;
        }
        if(id==4&&base>48){
            if(r2<=6)out.span(x,top+1,y+h+4-r2,z,PACKED_ICE);
            return;
        }
        Block log=switch(id){case 8->CHERRY_LOG;case 7->JUNGLE_LOG;case 4,6->SPRUCE_LOG;default->OAK_LOG;};
        Block leaf=switch(id){case 8->CHERRY_LEAVES;case 7->JUNGLE_LEAVES;case 4,6->SPRUCE_LEAVES;
            case 5->FLOWERING_AZALEA_LEAVES;default->OAK_LEAVES;};
        int crown=y+h+(id==8||id==7?5:id==6?5:0);
        int bend=((key>>>25)&1)==0?1:-1;
        if(r2==0)out.span(x,y+1,crown-1,z,log);
        if(id==7||id==8){
            if(dx==bend&&dz==0)out.span(x,crown-4,crown+1,z,log);
            if(dx==bend*2&&dz==0)out.span(x,crown-2,crown,z,log);
            if(dx==0&&dz==1)out.span(x,crown-4,crown,z,log);
            if(dx==-bend&&dz==-1)out.span(x,crown-3,crown-1,z,log);
            var leaves=leaf.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            for(int j=-4;j<=3;j++){
                double d1=(dx-bend)*(dx-bend)+dz*dz+j*j*1.45;
                double d2=dx*dx+(dz-1)*(dz-1)+(j+1)*(j+1)*1.5;
                double d3=(dx+bend)*(dx+bend)+(dz+1)*(dz+1)+(j+2)*(j+2)*1.7;
                if(Math.min(d1,Math.min(d2,d3))<12.6&&!(r2==0&&j<0)&&crown+j>top)
                    out.set(x,crown+j,z,leaves);
            }
            return;
        }
        var leaves=leaf.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
        boolean conifer=id==4||id==6;
        for(int j=conifer?-5:-2;j<=2;j++){
            int width=conifer?(id==6?2:Math.max(1,(3-j)/2)):4;
            if(r2+(conifer?0:2*j*j)>width*width||crown+j<=top||r2==0&&j<=0)continue;
            out.set(x,crown+j,z,leaves);
        }
    }
}
