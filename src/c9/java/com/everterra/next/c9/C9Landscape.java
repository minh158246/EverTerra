package com.everterra.next.c9;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import static net.minecraft.world.level.block.Blocks.*;

/** Ground cover and silhouettes. Reconstruct a single jittered origin on both sides of a chunk edge. */
final class C9Landscape {
    private static int elevation(C9World w,int id,int x,int z,boolean outer){
        return outer?C9OuterTerrain.elevation(w.seed,w.layout.settings.realmRadius(),id,x,z):C9Land.elevation(w.seed,w.layout.settings.realmRadius(),id,x,z);
    }
    static Block surface(int id,int delta,double fine,double ridge,Block fallback){
        // Retain water beds, summit snow, fertile soils and steep mineral ridges.
        if((id==0||id==5)&&delta<=2)return id==5?SAND:BLACKSTONE;
        if(id==4&&delta>62)return SNOW_BLOCK;
        Block turf=C9Materials.GROUND[id],rock=C9Materials.STRATA[id];
        return switch(id){
            case 0 -> ridge>.69?rock:fine>.48?BASALT:fine<-.35?fallback:turf;
            case 1 -> ridge>.78?SOUL_SAND:fine<-.33?rock:fine>.52?fallback:turf;
            case 2 -> fine<-.6?COARSE_DIRT:fine>.12&&ridge<.63?turf:fallback;
            case 3 -> ridge>.90?CALCITE:fine<-.34?fallback:ridge>.49?rock:turf;
            case 4 -> ridge>.66?PACKED_ICE:delta<15?rock:fine<.12?turf:fallback;
            case 5 -> fine<-.15?GRASS_BLOCK:ridge>.53?fallback:turf;
            case 6 -> fine>.47?QUARTZ_BRICKS:ridge>.57?rock:fine<-.30?GRASS_BLOCK:turf;
            case 7 -> ridge>.6?rock:fine>.32?MOSS_BLOCK:fine<-.5?fallback:turf;
            case 8 -> fine<-.41?PODZOL:ridge>.58?fallback:turf;
            default -> ridge>.76?C9.SAPWOOD:fine<-.35?fallback:ridge>.54?rock:turf;
        };
    }
    static void grow(C9Terrain.Writer out,C9World w,int id,int x,int top,int z){
        grow(out,w,id,x,top,z,false);
    }
    static void grow(C9ColumnSink out,C9World w,int id,int x,int top,int z,boolean outer){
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
        if(outer){
            var site=Frontier.siteAt(id,cx,cz);
            if(site!=null&&site.distance(cx,cz)<=site.radius()+5)return;
        }
        if(w.sites.at(id,cx,cz)!=null||w.fields.at(id,cx,cz)!=null||Math.hypot(cx,cz)<68||cx>0&&cx<304&&Math.abs(cz)<10)return;
        if(id==8&&Math.abs(C9Land.noise(seed+800,cx,cz,67))<.075||
           id==7&&Math.abs(C9Land.noise(seed+800,cx,cz,67))<.05)return;
        int base=elevation(w,id,cx,cz,outer);
        if(base==C9Land.VOID||(id==5||id==0)&&base<0)return;
        int h=5+(int)((key>>>19)&3);
        int y=floor+base;
        int u=(key&512)==0?dx:dz,v=(key&512)==0?dz:dx;
        int a=Math.abs(u),b=Math.abs(v);
        if(id==0||id==1||id==3||id==9){
            int tip;
            // Every facet grows from its own bed. The peak group rotates per cell.
            switch(id){
                case 0 -> { // A broken cluster of clinker chimneys
                    if(r2>8)return;
                    tip=y+h+3-(int)Math.sqrt(r2)*3+(int)(C9Land.hash(key,dx,dz)&3);
                }
                case 1 -> { // Paired ribs surrounding an open central aisle
                    if(a==0||a>3||b>1||b==1&&a!=3)return;
                    tip=y+h+3-a;
                    int foot=top+1;
                    if(a<3){
                        int step=(int)Math.signum(u);
                        int footX=cx+((key&512)==0?3*step:0),footZ=cz+((key&512)==0?0:3*step);
                        if(elevation(w,id,footX,footZ,outer)==C9Land.VOID
                            ||w.sites.at(id,footX,footZ)!=null||w.fields.at(id,footX,footZ)!=null)return;
                        foot=Math.max(foot,tip-2);
                    }
                    if(foot<=tip)out.span(x,foot,tip,z,a==3&&b==1?C9Materials.STRATA[id]:BONE_BLOCK);
                    if(a==1&&tip>top)out.set(x,tip,z,C9Materials.SKY[id]);
                    return;
                }
                case 3 -> { // Split geodes alternating with chorus groves
                    if((key&1024)==0){
                        if(r2==0){
                            out.set(x,top,z,END_STONE);
                            out.span(x,top+1,top+h,z,CHORUS_PLANT);out.set(x,top+h+1,z,CHORUS_FLOWER);
                        }
                        return;
                    }
                    if(a>2||b>1||a==0)return;
                    tip=y+h+5+u-3*b-2*(a-1);
                }
                default -> { // Blue spires with four offset satellites
                    if(r2>2&&(r2!=9||a*b!=0))return;
                    tip=y+h+(r2==0?10:r2<=2?6-r2:1+u);
                }
            }
            if(tip<=top)return;
            boolean cap=id==0?r2<=1:id==3?b==0&&a==1:r2==0||r2==9;
            out.span(x,top+1,tip-1,z,id==0&&a==2?BASALT:C9Materials.STRATA[id]);
            out.set(x,tip,z,cap?C9Materials.SKY[id]:id==9?AMETHYST_BLOCK:C9Materials.GROUND[id]);
            return;
        }
        if(id==4&&base>48){
            if(r2<=6)out.span(x,top+1,y+h+4-r2,z,PACKED_ICE);
            return;
        }
        Block log=switch(id){case 8->CHERRY_LOG;case 7->ACACIA_LOG;case 4,6->SPRUCE_LOG;case 5->JUNGLE_LOG;default->OAK_LOG;};
        Block leaf=switch(id){case 8->CHERRY_LEAVES;case 7->JUNGLE_LEAVES;case 4,6->SPRUCE_LEAVES;
            case 5->JUNGLE_LEAVES;default->OAK_LEAVES;};
        int crown=y+h+(id==8||id==7?5:id==6?5:0);
        int bend=((key>>>25)&1)==0?1:-1;
        if(r2==0)out.span(x,y+1,crown-1,z,log);
        if(id==5||id==6||id==7){
            var leaves=leaf.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            if(id==5){ // Eight sweeping fronds
                if(a!=0&&b!=0&&a!=b&&r2>5)return;
                int lip=crown+1-Math.max(0,Math.max(a,b)-1);
                if(lip>top)out.set(x,lip,z,leaves);
                if(lip-1>top)out.set(x,lip-1,z,leaves);
            }else if(id==6){ // Narrow, upright cypresses
                if(r2>2)return;
                for(int k=r2==0?0:-7+r2;k<=3-2*r2;k++)if(crown+k>top)out.set(x,crown+k,z,leaves);
            }else{ // Flat acacia crowns on the ochre bluffs
                if(b==0&&a<=2&&a>0)out.span(x,crown-4+a,crown-1,z,log);
                int lip=crown+(r2<=6?1:0);
                if(lip>top)out.set(x,lip,z,leaves);
                if(lip-1>top&&(r2<=6||b!=0||a>2))out.set(x,lip-1,z,leaves);
            }
            return;
        }
        if(id==8){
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
        boolean conifer=id==4;
        for(int j=conifer?-5:-2;j<=2;j++){
            int width=conifer?Math.max(1,(3-j)/2):4;
            if(r2+(conifer?0:2*j*j)>width*width||crown+j<=top||r2==0&&j<=0)continue;
            out.set(x,crown+j,z,leaves);
        }
    }
}
