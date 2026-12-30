package com.everterra.next.c9;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import static net.minecraft.world.level.block.Blocks.*;

/**
 * Real walkable infrastructure carried by the living branches. Every column is generated
 * deterministically in its own chunk. Districts are sparse, never fill entire branches.
 */
public final class C9BranchDistricts {
    public static int arms(int id){return id==9?12:id==0?10:8;}
    public static boolean eastern(long seed,int id,int arm,int ratio){
        int count=arms(id),shift=Math.floorMod((int)(seed^(seed>>>32))+id*17,count);
        return Math.floorMod(arm+shift,count)<Math.round(count*ratio/100f);
    }
    // Two sites per arm: shrine/fortified trial on the inner bough, village/garden on the outer.
    public static int siteRadius(int id,int district){return (int)(TreeScale.length(id)*(district==0?.46:.74));}
    private static double smooth(double x){x=Math.clamp(x,0,1);return x*x*(3-2*x);}
    private static double grade(int id,double d){
        int len=TreeScale.length(id);double f=d/len;
        double nativeY=id==0?-56-f*65:55+f*90+11*Math.sin(d*.012+id);
        double s=smooth((d-28)/168);
        return nativeY*s;
    }
    public static int sectionY(int id,double d){return (int)Math.round(grade(id,d));}
    // A 28-block deck is flat and its two entrances are radial. Ease onto
    // that tangent before the fence, then return to the original limb.
    private static double approach(double distance){return 1-smooth((distance-31)/48);}
    static double roadBend(int id,double d){
        double bend=TreeScale.bend(id,d);
        for(int n=0;n<2;n++){
            int site=siteRadius(id,n);
            double w=approach(Math.abs(d-site));
            if(w>0)return bend+(TreeScale.bend(id,site)-bend)*w;
        }
        return bend;
    }
    public static int roadY(int id,double d){
        double offset=grade(id,d);
        for(int n=0;n<2;n++){
            int site=siteRadius(id,n);
            double weight=approach(Math.abs(d-site));
            if(weight>0)offset+=(sectionY(id,site)+4-offset)*weight;
        }
        return (int)Math.round(offset);
    }
    public static int siteX(int id,int arm,int district){
        double r=siteRadius(id,district),a=arm*Math.TAU/arms(id)+TreeScale.bend(id,r);
        return (int)Math.round(r*Math.cos(a));
    }
    public static int siteZ(int id,int arm,int district){
        double r=siteRadius(id,district),a=arm*Math.TAU/arms(id)+TreeScale.bend(id,r);
        return (int)Math.round(r*Math.sin(a));
    }
    static Block floor(int id){return switch(id){
        case 0,1->POLISHED_BLACKSTONE_BRICKS;case 3->PURPUR_BLOCK;case 4->POLISHED_ANDESITE;
        case 5->DARK_PRISMARINE;case 6->SMOOTH_QUARTZ;case 7->MOSSY_COBBLESTONE;
        case 8->CHERRY_PLANKS;case 9->WARPED_PLANKS;default->SPRUCE_PLANKS;};}
    static Block beam(int id){return switch(id){
        case 0,1->CRIMSON_HYPHAE;case 3->PURPUR_PILLAR;case 6->QUARTZ_PILLAR;case 8->STRIPPED_CHERRY_LOG;
        case 9->WARPED_HYPHAE;default->STRIPPED_DARK_OAK_LOG;};}
    static Block roof(int id){return switch(id){
        case 0,1->NETHER_BRICKS;case 3->PURPUR_BLOCK;case 5->PRISMARINE_BRICKS;case 6->TERRACOTTA;
        case 8->WARPED_PLANKS;case 9->DARK_PRISMARINE;default->DEEPSLATE_TILES;};}
    public static void grow(C9World w,C9Terrain.Writer out,int x,int z){
        double d=Math.hypot(x,z);
        if(d<23||d>TreeScale.CROWN+24)return;
        double theta=Math.atan2(z,x);
        for(int id=0;id<=9;id++){
            int len=TreeScale.length(id);
            if(d>len+24)continue;
            if(Math.abs(x-48)<=11&&Math.abs(z)<=11)continue;
            if(C9Terrain.courtKind(id)!=null&&Math.abs(x-TreeScale.COURT)<=56&&Math.abs(z)<=50)continue;
            double step=Math.TAU/arms(id),curve=roadBend(id,d);
            int arm=Math.floorMod((int)Math.round((theta-curve)/step),arms(id));
            double a=arm*step+curve;
            // Perpendicular distance to the actual curved primary branch.
            double offset=Math.sin(theta-a)*d;
            if(Math.abs(offset)<4.5&&d<=len-12){
                int y=w.floor(id)+roadY(id,d);
                // Wide walkable deck with a ribbed support beneath and a clear passage
                // through the bark. Adjacent cells change by at most one block.
                out.span(x,y-3,y-1,z,beam(id));
                out.set(x,y,z,Math.abs(offset)<1.2&&Math.floorMod((int)d,9)==0?(id==5?SEA_LANTERN:OCHRE_FROGLIGHT):Math.abs(offset)>3.2?beam(id):floor(id));
                out.span(x,y+1,y+4,z,AIR);
                if(Math.abs(offset)>3.2){
                    out.set(x,y+1,z,SPRUCE_FENCE);
                    if(Math.floorMod((int)d,24)==0)out.set(x,y+2,z,SHROOMLIGHT);
                }
            }
            for(int site=0;site<2;site++){
                int r=siteRadius(id,site);
                if(Math.abs(d-r)>34)continue;
                // Near the site choose the arm by the center angle at that altitude, not
                // the current column's bend. Both adjacent chunks reconstruct same district.
                double b=arm*step+TreeScale.bend(id,r);
                int sx=siteX(id,arm,site),sz=siteZ(id,arm,site);
                if(C9Terrain.courtKind(id)!=null&&Math.hypot(sx-TreeScale.COURT,sz)<88)continue;
                double dx=x-sx,dz=z-sz;
                int along=(int)Math.round(Math.cos(b)*dx+Math.sin(b)*dz);
                int side=(int)Math.round(-Math.sin(b)*dx+Math.cos(b)*dz);
                if(along*along+side*side>28*28)continue;
                int y=w.floor(id)+sectionY(id,r)+4;
                int sign=side<0?-1:1;
                boolean vault=x==sx+(int)Math.round(-Math.sin(b)*sign*14)&&z==sz+(int)Math.round(Math.cos(b)*sign*14);
                district(out,id,site,x,z,along,side,y,vault,eastern(w.seed,id,arm,w.layout.layer(id).rule().eastWestRatio()),arm,w.seed);
            }
        }
    }
    private static void district(C9Terrain.Writer out,int id,int site,int x,int z,int u,int v,int y,boolean vault,boolean eastern,int arm,long seed){
        double r=Math.hypot(u,v);
        var f=floor(id);var b=beam(id);var roof=roof(id);
        // Yggdrasil writes the hollow bough first. Its upper shell can be
        // 5–30 blocks above a walkable street. Open the courtyard vertically
        // before building, leaving the whole underside and unrelated materials.
        for(int dy=5;dy<=64&&y+dy<=NineHeavens.MAX;dy++){
            var state=out.get(x,y+dy,z);
            if(state.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock
                ||state.is(HANGING_ROOTS)||state.is(SHROOMLIGHT)||state.is(C9.BARK)
                ||state.is(C9.CROWN_BARK)||state.is(C9.ROOT_BARK)||state.is(C9.SAPWOOD)
                ||state.is(STRIPPED_SPRUCE_LOG)||id>=8&&(state.is(WARPED_HYPHAE)||state.is(CHERRY_WOOD)))
                out.set(x,y+dy,z,AIR);
        }
        // Floating deck with tapered wooden ribs, reinforced rim and rim lamps.
        int depth=2+(int)(6*Math.sqrt(Math.max(0,1-r*r/(28*28))));
        out.span(x,y-depth,y-1,z,b);
        out.set(x,y,z,r>25?b:f);
        out.span(x,y+1,y+4,z,AIR);
        if(r>25&&Math.abs(v)>5){out.set(x,y+1,z,SPRUCE_FENCE);if((u+v)%8==0)out.set(x,y+2,z,SHROOMLIGHT);}
        if(Math.abs(v)<=4){
            if(Math.abs(u)%8<=1&&Math.abs(v)<=1)out.set(x,y,z,id==5?SEA_LANTERN:OCHRE_FROGLIGHT);
            return;
        } // unobstructed main road through each district.
        if(site==0){
            // Two playable vaulted dungeon rooms. Entrance faces the road, never boxed in.
            int side=v<0?-1:1;int localV=v-side*14;
            int m=Math.max(Math.abs(u),Math.abs(localV));
            if(m<=9){
                boolean door=Math.abs(u)<=2&&localV==-side*9;
                if(m==9&&!door)out.span(x,y+1,y+7,z,Math.abs(u)==9&&Math.abs(localV)==9?b:f);
                if(m>=7&&!door)out.set(x,y+8,z,b);
                if(!door)out.set(x,y+9+Math.max(0,5-m)/2,z,roof);
                if(m==9&&!door&&Math.abs(u)%3==0)out.set(x,y+3,z,id==3?AMETHYST_BLOCK:id<=1?CHISELED_POLISHED_BLACKSTONE:CHISELED_TUFF);
                int top=eastern?y+10+(9-m)*(9-m)/19:y+10+(9-Math.abs(localV))/2;
                out.set(x,top,z,roof);
                if(m==9)out.set(x,top-1,z,b);
                if(u==0&&localV==0)out.set(x,top+1,z,id==3?AMETHYST_BLOCK:GOLD_BLOCK);
                if(Math.abs(u)==7&&Math.abs(localV)==7)out.set(x,y+6,z,SHROOMLIGHT);
                // Foundation course, exterior pilasters, inset upper windows, cornice and roof trim.
                if(m==9&&!door){
                    out.set(x,y+1,z,id<=1?CHISELED_POLISHED_BLACKSTONE:CHISELED_STONE_BRICKS);
                    if(Math.abs(u)==9&&Math.abs(localV)%3==0||Math.abs(localV)==9&&Math.abs(u)%3==0){
                        out.span(x,y+2,y+6,z,b);out.set(x,y+7,z,CHISELED_TUFF);
                    }else if(Math.abs(u)%2==1||Math.abs(localV)%2==1){
                        out.set(x,y+4,z,id<=1?STAINED_GLASS.cyan():STAINED_GLASS.lightBlue());
                        out.set(x,y+5,z,id<=1?STAINED_GLASS.cyan():STAINED_GLASS.lightBlue());
                    }
                    out.set(x,y+8,z,CHISELED_TUFF);
                }
                if(m==8&&Math.abs(u)%4==0&&Math.abs(localV)%4==0)out.set(x,y+6,z,LANTERN);
                if(m==7&&(Math.abs(u)==7||Math.abs(localV)==7)&&Math.abs(u)>2&&Math.abs(localV)>2)out.set(x,y,z,CHISELED_TUFF);
                if(vault)out.set(x,y+1,z,C9.VAULT);
                if((u==4||u==-4)&&localV==1)out.set(x,y+1,z,CHISELED_TUFF);
            }
        }else{
            // Four plots. The north-east anchor retains a residence/workstation
            // in inhabited districts. Other plots depend on the local community.
            int side=v<0?-1:1;int localV=v-side*14;int localU=u<0?u+12:u-12;
            int m=Math.max(Math.abs(localU),Math.abs(localV));
            if(m<=7){
                var plot=C9Outposts.plot(seed,id,arm,u,v);
                if(plot!=C9Outposts.Plot.HOUSE){
                    C9Outposts.draw(new C9Shrines.Column(out,x,y,z),id,plot,localU,side*localV,eastern);
                    return;
                }
                boolean door=Math.abs(localU)<=1&&localV==-side*6;
                if(m==6&&!door){
                    out.span(x,y+1,y+5,z,Math.abs(localU)==6&&Math.abs(localV)==6?b:f);
                    if(Math.abs(localU)==6&&Math.abs(localV)<=2||Math.abs(localV)==6&&Math.abs(localU)>=2&&Math.abs(localU)<=3){
                        out.set(x,y+2,z,GLASS);out.set(x,y+3,z,GLASS);out.set(x,y+4,z,b);
                    }
                }
                if(eastern){
                    int h=y+6+(7-m)*(7-m)/10;
                    if(m==7&&Math.abs(localU)==Math.abs(localV))h++;
                    out.set(x,h,z,roof);
                    if(m==7)out.set(x,h-1,z,b);
                    if(Math.abs(localU)==7&&Math.abs(localV)==7)out.set(x,h,z,id==5?SEA_LANTERN:VERDANT_FROGLIGHT);
                    if(m<=4){
                        int top=y+11+(4-m)*(4-m)/5;
                        out.set(x,top,z,roof);
                        if(m==4)out.set(x,top-1,z,b);
                        if(Math.abs(localU)==3&&Math.abs(localV)==3)out.span(x,y+7,top-1,z,b);
                        if(m==0){out.set(x,top+1,z,b);out.set(x,top+2,z,PEARLESCENT_FROGLIGHT);out.set(x,top+3,z,id==3?AMETHYST_BLOCK:GOLD_BLOCK);}
                    }
                }else{
                    int h=y+6+(7-Math.abs(localV))/2;
                    out.set(x,h,z,roof);
                    if(Math.abs(localU)==7)out.span(x,y+6,h-1,z,b);
                    if(localV==-side*7&&(Math.abs(localU)==3||Math.abs(localU)==6))
                        out.span(x,y+1,y+5,z,b);
                    if(m==7&&localV==-side*7)out.set(x,y+5,z,b);
                }
                if(m==6&&Math.abs(localU)==6&&Math.abs(localV)==6)out.set(x,y+5,z,SHROOMLIGHT);
                if(localU==0&&localV==0)out.set(x,y+5,z,id==5?SEA_LANTERN:SHROOMLIGHT);
                if(m==6&&Math.abs(localU)==3&&localV==-side*6)out.set(x,y+3,z,C9.SAPWOOD);
                if(localU==0&&localV==0)out.set(x,y+1,z,switch(id){case 2->COMPOSTER;case 4->SMITHING_TABLE;case 5->CARTOGRAPHY_TABLE;default->LODESTONE;});
                if(m==6&&Math.abs(localU)==4&&localV==-side*6)out.set(x,y+4,z,id==5?SEA_LANTERN:OCHRE_FROGLIGHT);
                if(m==6&&localV==side*6&&Math.abs(localU)<=1)out.set(x,y+3,z,id==3?AMETHYST_BLOCK:C9.SAPWOOD);
                // Recessed timber panels, masonry plinth, eave brackets and furnished rooms.
                if(m==6&&!door){
                    out.set(x,y+1,z,id==6?CHISELED_QUARTZ_BLOCK:id<=1?CHISELED_POLISHED_BLACKSTONE:CHISELED_STONE_BRICKS);
                    if(Math.abs(localU)==6&&(Math.abs(localV)%3==0)||Math.abs(localV)==6&&Math.abs(localU)%3==0){
                        out.span(x,y+2,y+4,z,b);out.set(x,y+5,z,roof);
                    }
                }
                boolean entry=localV==-side*7&&Math.abs(localU)<=1;
                if(!entry&&m==7&&(Math.abs(localU)==7&&localV%3==0||Math.abs(localV)==7&&localU%3==0)){
                    out.set(x,y+1,z,f);out.set(x,y+2,z,b);out.set(x,y+3,z,b);out.set(x,y+4,z,b);out.set(x,y+5,z,LANTERN);
                }
                if(m==5&&Math.abs(localU)==5&&Math.abs(localV)==3)out.set(x,y+1,z,BOOKSHELF);
                if(m==4&&Math.abs(localU)==4&&Math.abs(localV)==2)out.set(x,y+1,z,BARREL);
                if(m==3&&Math.abs(localU)==3&&Math.abs(localV)==3){out.set(x,y+1,z,b);out.set(x,y+2,z,LANTERN);}
                if(m<=4&&(Math.abs(localU)==1||Math.abs(localV)==1))out.set(x,y,z,id==8?CHERRY_PLANKS:id==6?QUARTZ_BRICKS:f);
            }else if(Math.abs(u)<=3&&Math.abs(v)>=10&&Math.abs(v)<=17){
                out.set(x,y,z,id==0?MAGMA_BLOCK:id==3?END_STONE:(v%3==0?C9.SAPWOOD:MOSS_BLOCK));
                if(v%3==0)out.set(x,y+1,z,id==0?CRIMSON_ROOTS:id==3?CHORUS_FLOWER:FLOWERING_AZALEA);
            }
        }
    }
}
