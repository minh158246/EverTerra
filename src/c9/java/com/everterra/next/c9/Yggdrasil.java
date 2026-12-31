package com.everterra.next.c9;

import static net.minecraft.world.level.block.Blocks.*;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Block;

/** A continuous hollow bole and independent, narrow transport duct. All geometry is
 * evaluated in tree coordinates, including the parts outside the realm islands. */
final class Yggdrasil {
    static void grow(C9World w,C9Terrain.Writer out,int x,int z){
        double d=Math.hypot(x,z);
        if(d>TreeScale.CROWN)return;
        double angle=Math.atan2(z,x);
        int ground=w.tree.ground(),bottom=w.layout.layer(0).lowerBoundaryY(),top=w.floor(9)+102;
        upperCrown(w,out,x,z,d,angle);
        canopyGroves(w,out,x,z);
        if(d>=53&&d<=590){
            int origin=w.layout.settings.c9_y_origin_offset();
            short[] bounds=TrunkBounds.limits(angle);
            double lo=0;
            int previous=-1;
            for(int a=bottom,i=0;a<=top;a+=64,i+=2){
                if(a>origin+1536&&d>192)break;
                if(d<bounds[i]||d>bounds[i+1])continue;
                if(previous!=i)lo=TreeScale.radius(a-origin,angle);
                double hi=TreeScale.radius(a+64-origin,angle);
                if(d>=Math.min(lo,hi)-12&&d<=Math.max(lo,hi)){
                    for(int y=a;y<=Math.min(a+63,top);y++){
                        double depth=lo+(hi-lo)*(y-a)/64-d;
                        if(depth<0||depth>=11)continue;
                        int id=w.layout.realm(y),dy=y-w.floor(id);
                        if(dy>=1&&dy<=13&&(Math.abs(z)<=6||Math.abs(x)<=6))continue;
                        // Narrow, staggered windows. Keep an unbroken structural ring at the feet.
                        double seam=angle*19+y*.0018;
                        if(dy>14&&dy<76&&Math.cos(seam)>.78)continue;
                        if(depth>=4&&depth<8&&Math.sin(seam)<.78)continue;
                        Block b=depth>=8?C9.SAPWOOD:y<ground-100?C9.ROOT_BARK:id>=8?C9.CROWN_BARK:C9.BARK;
                        // Localized patches of living sapwood follow the grain at the visible realm,
                        // with occasional luminous resin nodules instead of uniform stripes.
                        if(depth<2.5&&dy>8&&dy<180&&Math.sin(angle*11-y*.018)>.88&&Math.cos(seam*1.31)>.46)b=C9.SAPWOOD;
                        if(Math.cos(seam)<-.986)b=y%9==0?SHROOMLIGHT:C9.SAPWOOD;
                        out.set(x,y,z,b);
                    }
                }
                lo=hi;
                previous=i+2;
            }
        }
        if(d<=14){
            // Only the duct lining crosses the gaps. Clear in-place terrain at each station.
            if(d>=7&&d<=11)for(int y=bottom;y<=top;y++){
                int id=w.layout.realm(y),dy=y-w.floor(id);
                if(dy>=0&&dy<=8&&Math.min(Math.abs(x),Math.abs(z))<=3)continue;
                boolean seam=id>=0&&y<=w.layout.layer(id).lowerBoundaryY()+2;
                if(!seam&&d>8.6&&dy>12&&Math.abs(x*z)%13!=0)continue;
                if(!seam&&d>8.6&&dy< -12&&Math.abs(x*z)%13!=0)continue;
                Block bark=d<8.4?C9.BARK:y<ground-96?C9.ROOT_BARK:id>=8?C9.CROWN_BARK:C9.BARK;
                if(seam)bark=C9.SEAL;
                else if((x+z)%7==0&&d<8.4)bark=y%32==0?SHROOMLIGHT:C9.SAPWOOD;
                if(dy>=1&&dy<=10&&d<8.4){
                    if((int)Math.round(angle*6)%3==0)bark=dy==8?OCHRE_FROGLIGHT:WARPED_STEM;
                                        else if(dy==1||dy==9)bark=switch(id){case 0,1->POLISHED_BLACKSTONE_BRICKS;case 3->PURPUR_PILLAR;case 4->POLISHED_ANDESITE;case 5->PRISMARINE_BRICKS;case 6->QUARTZ_PILLAR;case 8->CHERRY_PLANKS;case 9->GOLD_BLOCK;default->CHISELED_TUFF_BRICKS;};
                                        else if(dy==4)bark=switch(id){case 0,1->SOUL_LANTERN;case 3->AMETHYST_BLOCK;case 5->SEA_LANTERN;case 6->OCHRE_FROGLIGHT;case 8->VERDANT_FROGLIGHT;case 9->PEARLESCENT_FROGLIGHT;default->SHROOMLIGHT;};
                }
                out.set(x,y,z,bark);
            }
            for(int id=-1;id<=9;id++){
                int y=w.floor(id);
                if(d<7)out.span(x,y-120,y+127,z,AIR);
                if(d<=7||Math.min(Math.abs(x),Math.abs(z))<=3){
                    out.set(x,y,z,d<.1?C9.HEART:d<=6?C9.APERTURE:WARPED_PLANKS);
                    out.span(x,y+1,y+8,z,AIR);
                }
            }
            return;
        }
        if(d<395&&Math.min(Math.abs(x),Math.abs(z))<=4){
            // Walk-in galleries through the buttresses, with a gradual descent to the surface.
            int y=ground+(int)(Math.max(0,d-260)*.25);
            out.span(x,y-4,y,z,STRIPPED_SPRUCE_LOG);
            out.span(x,y+1,y+7,z,AIR);
            if(d>295&&d<318)out.span(x,y+8,y+70,z,AIR);
            if(Math.min(Math.abs(x),Math.abs(z))==4&&((int)d%13)==0)out.set(x,y+1,z,SHROOMLIGHT);
        }
        if(d<=590&&d>18&&TreeScale.branch(0,x,z,d)<32*(1-d/680)){
            int y=ground+16-(int)(d*.21);
            if(Math.min(Math.abs(x),Math.abs(z))>5)out.span(x,y-12,y+7,z,DARK_OAK_WOOD);
        }
        // Massive, hollow, organic buttress roots at the mortal-world base.
        // Lower arches taper into terrain and follow the same deterministic fork field.
        // Keep the four cardinal transport galleries open.
        if(d>=110&&d<=590){
            double f=d/590.,width=46*(1-f)+7;
            double off=TreeScale.branch(0,x,z,d);
            if(off<width&&Math.min(Math.abs(x),Math.abs(z))>6){
                int rootY=ground+(int)Math.round(108*(1-f)*(1-f)-26*f);
                int h=(int)Math.sqrt(width*width-off*off);
                if(h>5){
                    out.span(x,rootY-h,rootY-h+2,z,C9.ROOT_BARK);
                    out.span(x,rootY+h-3,rootY+h,z,C9.ROOT_BARK);
                    if(off>width-3)out.span(x,rootY-h,rootY+h,z,C9.ROOT_BARK);
                    if((C9Terrain.hash(w.seed+143,x,z)&15)==0&&rootY+h>ground+14)
                        out.set(x,rootY+h+1,z,MOSS_BLOCK);
                }else out.span(x,rootY-h,rootY+h,z,C9.ROOT_BARK);
            }
        }
        for(int id=0;id<=9;id++){
            int len=TreeScale.length(id);
            if(d>len)continue;
            int floor=w.floor(id);
            if(d<=65)chamber(out,x,z,d,floor,id);
            if(d<56)continue;
            double off=TreeScale.branch(id,x,z,d);
            double f=d/len, r=(id==0?54:id>=8?34:23)*(1-f)+5;
            double fringe=r+17;
            if(id>=8&&f>.22){
                double lobe=1+Math.sin(d*.033+id+Math.cos(angle*13));
                fringe+=22+lobe*24+18*C9Terrain.noise(w.seed-id,x,z,60);
            }
            if(off>fringe)continue;
            int y=floor+(id==0?-56-(int)(f*65):55+(int)(f*90+11*Math.sin(d*.012+id)));
            if(off<=r){
                int thick=(int)Math.sqrt(r*r-off*off);
                Block wood=id==0?C9.ROOT_BARK:id>=8?C9.CROWN_BARK:C9.BARK;
                if(thick>8){
                    // Coherent longitudinal grain instead of one flat bark surface. The
                    // existing hollow shell and all transport/settlement cells stay intact.
                    Block grain=wood;
                    if(w.expeditions.length!=0){
                        double groove=Math.cos(off*.80+Math.sin(d*.034+id)*1.8);
                        double knot=Math.sin(d*.043+off*.19+id)*Math.cos(d*.011-id);
                        if(groove<-.72)grain=id==0?POLISHED_BASALT:id>=8?C9.BARK:DARK_OAK_WOOD;
                        else if(groove>.86&&knot>.30)grain=id==0?C9.BARK:id>=8?C9.SAPWOOD:STRIPPED_DARK_OAK_WOOD;
                    }
                    out.span(x,y-thick,y-thick+3,z,wood);
                    out.set(x,y-thick,z,grain);
                    out.span(x,y+thick-3,y+thick,z,wood);
                    // Districts clear bark above decks before adding their own
                    // masonry. A basalt or dark-oak cap used to survive that
                    // pass as a floating strip. Leave the upper face as bark
                    // through both deck bands and the expedition approach.
                    if(grain!=wood
                        &&Math.abs(d-C9BranchDistricts.siteRadius(id,0))>34
                        &&Math.abs(d-C9BranchDistricts.siteRadius(id,1))>34
                        &&C9ExpeditionSupport.protectedTop(w,id,x,z)==Integer.MIN_VALUE)
                        out.set(x,y+thick,z,grain);
                    out.set(x,y,z,off<3?STRIPPED_SPRUCE_LOG:wood);
                    if(off<4)out.span(x,y+1,y+4,z,AIR);
                }else out.span(x,y-thick,y+thick,z,wood);
                if(off<2&&((int)d%18)==0)out.set(x,y,z,SHROOMLIGHT);
                if((C9Terrain.hash(w.seed+id,x,z)&511)==0)out.set(x,y-thick-1,z,HANGING_ROOTS);
            }
            if(id>0&&f<.68&&off<r*.74){
                double t=C9Terrain.smooth((f-.06)/.62);
                int archY=floor+(int)Math.round(-118*(1-t)+(y-floor)*t);
                double width=(19+11*(1-t))*Math.sin(Math.PI*Math.clamp((f-.025)/.70,0,1));
                if(width>2&&off<width){
                    int thickness=(int)Math.sqrt(Math.max(0,width*width-off*off));
                    Block bark=id>=8?C9.CROWN_BARK:C9.BARK;
                    out.span(x,archY-thickness,archY-thickness+2,z,bark);
                    out.span(x,archY+thickness-2,archY+thickness,z,bark);
                    if(off>width-3)out.span(x,archY-thickness,archY+thickness,z,bark);
                }
            }
            // Keep decorative tree foliage outside settled landmark footprints.
            // Core branches, roots and transport roads remain intact.
            var occupied=w.sites.at(id,x,z);
            boolean clearCourt=occupied!=null&&Math.max(Math.abs(x-occupied.x()),Math.abs(z-occupied.z()))<=occupied.radius()||C9Progression.pad(w.seed,occupied,x,z);
            if(clearCourt)continue;
            // Sparse tapering wooden buttress ridges beneath the original shell.
            // Limit to natural mid/outer boughs, outside all expedition and branch
            // district radial bands. The ribs are attached, never free voxels.
            if(w.expeditions.length!=0&&id>0&&f>.30&&f<.86&&off<r*.75){
                int thick=(int)Math.sqrt(r*r-off*off);
                double crest=Math.cos(off*.66+1.2*Math.sin(d*.027+id));
                double knot=Math.sin(d*.038+id)*Math.cos(d*.009+off*.13);
                if(thick>9&&crest>.55&&knot>.18&&Math.abs(d-C9BranchDistricts.siteRadius(id,0))>62&&Math.abs(d-C9BranchDistricts.siteRadius(id,1))>62){
                    boolean clear=true;
                    for(var e:w.expeditions)if(e.realm()==id&&Math.hypot(x-e.x(),z-e.z())<70){clear=false;break;}
                    if(clear){
                        int rib=Math.max(1,(int)Math.round(4*(crest-.55)*knot));
                        Block bark=id>=8?C9.CROWN_BARK:C9.BARK;
                        out.span(x,y-thick-rib,y-thick,z,bark);
                        if(rib>=2)out.set(x,y-thick-rib,z,id>=8?C9.BARK:DARK_OAK_WOOD);
                    }
                }
            }
            // Fresh P144.22 worlds get coherent supported clusters, not sheets
            // of leaf pixels left hanging when an expedition cuts a vista.
            if((id==2||id==4||id==5||id==7)&&f>.31){
                if(w.expeditions.length==0){
                    if(off<r+12&&C9Terrain.noise(w.seed+id*93,x,z,45)>.16){
                        var leaves=(id==4?SPRUCE_LEAVES:id==5?FLOWERING_AZALEA_LEAVES:id==7?JUNGLE_LEAVES:OAK_LEAVES)
                            .defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
                        int foliageTop=Math.min(floor+186,y+15+(int)(14*C9Terrain.noise(w.seed+id,x,z,20)));
                        for(int k=0;k<4;k++)out.set(x,foliageTop-k,z,leaves);
                    }
                }else{
                    int segment=(int)d/34,center=segment*34+17,arms=C9BranchDistricts.arms(id);
                    double step=Math.TAU/arms;
                    int arm=Math.floorMod((int)Math.round((angle-TreeScale.bend(id,d))/step),arms);
                    double a=arm*step+TreeScale.bend(id,center);
                    int cx=(int)Math.round(center*Math.cos(a)),cz=(int)Math.round(center*Math.sin(a));
                    long key=C9Terrain.hash(w.seed+id*93,segment,arm);
                    boolean settled=Math.abs(center-C9BranchDistricts.siteRadius(id,0))<45||Math.abs(center-C9BranchDistricts.siteRadius(id,1))<45;
                    for(var site:w.expeditions)if(site.realm()==id&&Math.hypot(cx-site.x(),cz-site.z())<48)settled=true;
                    double width=Math.min(24,Math.max(11,r+7)),along=d-center;
                    double rho=along*along/196+off*off/(width*width);
                    if(!settled&&(key&7)>=2&&rho<1){
                        var leaves=(id==4?SPRUCE_LEAVES:id==5?FLOWERING_AZALEA_LEAVES:id==7?JUNGLE_LEAVES:OAK_LEAVES)
                            .defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
                        int canopy=Math.min(floor+186,y+Math.max(8,(int)(r*.75))+3+(int)Math.round(8*Math.sqrt(1-rho)));
                        for(int k=0;k<4;k++)out.set(x,canopy-k,z,leaves);
                        if(Math.abs(along)<1.6&&off<width*.82){
                            int rib=canopy-5;
                            out.span(x,rib-1,canopy-3,z,C9.BARK);
                            if(off<2.5&&off<r){
                                int branchTop=y+(int)Math.sqrt(r*r-off*off);
                                out.span(x,Math.min(branchTop,rib),rib,z,C9.BARK);
                            }
                        }
                    }
                }
            }
            if(id>=8&&f>.22&&off<fringe){
                var leaves=(id==9?OAK_LEAVES:AZALEA_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
                double scatter=C9Terrain.noise(w.seed+id,x,z,23);
                double tapered=Math.sqrt(1-(off/fringe)*(off/fringe));
                int rise=(int)(tapered*(31+15*Math.cos(d*.027+angle*4)+13*scatter));
                if(rise<3)continue;
                int center=y+(int)Math.sqrt(Math.max(0,r*r-off*off));
                int apex=Math.min(floor+189,Math.max(center+2,y+rise+12));
                // Layered canopy above a hollow bough. Radial woody ribs carry the leaf shell.
                boolean rib=Math.floorMod((int)(d+4*scatter),23)<3;
                                int shell=4+(int)(2.2*(scatter+1));
                for(int k=0;k<shell;k++)out.set(x,apex-k,z,leaves);
                // Offset lobes make the canopy read as a living, rounded crown from below.
                double lobe=C9Terrain.noise(w.seed+id+88,x,z,18);
                if(lobe>.17&&rise>9){
                    int skirt=Math.max(center+2,apex-11-(int)(5*lobe));
                    for(int k=0;k<4;k++)out.set(x,skirt-k,z,leaves);
                }
                if(rib)out.span(x,apex-5,apex-3,z,id==9?WARPED_HYPHAE:CHERRY_WOOD);
                if(off<r&&rib)out.span(x,center+1,apex-3,z,WARPED_HYPHAE);
                // Hanging leafy cascades break up the underside without a solid block mass.
                // Always keep the branch access/road and protected layer bounds untouched.
                if(off>r+7&&off<fringe*.94&&lobe>.30&&rise>16){
                    int skirt=Math.max(center-7,apex-20-(int)(lobe*8));
                    int count=2+(int)(4*lobe);
                    for(int k=0;k<count;k++)out.set(x,skirt-k,z,leaves);
                    if((C9Terrain.hash(w.seed+143,x,z)&127)==0)out.set(x,skirt-count,z,HANGING_ROOTS);
                }
                if((C9Terrain.hash(w.seed,x,z)&255)==1)out.set(x,apex-3,z,SHROOMLIGHT);
            }
        }
    }
    private static void upperCrown(C9World w,C9Terrain.Writer out,int x,int z,double d,double angle){
        int floor=w.floor(9),limit=Math.min(NineHeavens.MAX-10,floor+490);
        // Actual tapered continuation above the upper landing; sparse, hollow exterior.
        if(d>=13&&d<128){
            for(int y=floor+103;y<=Math.min(limit,floor+430);y++){
                double logical=y-w.layout.settings.c9_y_origin_offset();
                double r=TreeScale.radius((int)logical,angle),depth=r-d;
                if(depth>=0&&depth<8)
                    out.set(x,y,z,depth>5?C9.SAPWOOD:C9.CROWN_BARK);
            }
        }
        if(d<45)return;
        for(int tier=0;tier<TreeScale.UPPER_CROWN_TIERS;tier++){
            if(d>TreeScale.crownLength(tier))continue;
            double f=d/TreeScale.crownLength(tier);
            int centerY=floor+TreeScale.crownHeight(tier,d);
            if(centerY>limit-6)continue;
            double width=TreeScale.crownRadius(tier,d),off=TreeScale.crownOffset(tier,x,z,d);
            if(off<=width){
                int h=(int)Math.sqrt(Math.max(0,width*width-off*off));
                int lo=centerY-h,hi=Math.min(limit,centerY+h);
                if(h>6){
                    out.span(x,lo,Math.min(hi,lo+2),z,C9.CROWN_BARK);
                    out.span(x,Math.max(lo,hi-2),hi,z,C9.CROWN_BARK);
                    if(off>width-3)out.span(x,lo,hi,z,C9.CROWN_BARK);
                }else out.span(x,lo,hi,z,C9.CROWN_BARK);
            }
            if(f>.16){
                double noise=C9Terrain.noise(w.seed+143+tier*77,x,z,41);
                double fringe=width+36+17*Math.sin(d*.022+tier)+14*noise;
                if(off<fringe&&fringe>3&&noise>-.55){
                    var leaf=(tier==2?FLOWERING_AZALEA_LEAVES:tier==1?AZALEA_LEAVES:OAK_LEAVES)
                        .defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
                    double curv=Math.sqrt(Math.max(0,1-(off/fringe)*(off/fringe)));
                    int h=(int)(curv*(23+16*Math.sin(d*.019+angle*7+tier)+15*noise));
                    int apex=Math.min(limit,centerY+Math.max(7,h+18));
                    int shell=3+(int)(2*(noise+1));
                    for(int k=0;k<shell;k++)out.set(x,apex-k,z,leaf);
                    if(noise>.24&&off>width&&f>.32){
                        int skirt=Math.max(centerY-12,apex-16);
                        for(int k=0;k<4;k++)out.set(x,skirt-k,z,leaf);
                        if((C9Terrain.hash(w.seed+tier,x,z)&255)==0)out.set(x,skirt-5,z,HANGING_ROOTS);
                    }
                }
            }
        }
    }
    // The secondary groves are hollow, irregular leaf vaults with physical stems.
    // Only spatially intersecting groves are examined; no mass fills or ticking entities.
    private static void canopyGroves(C9World w,C9Terrain.Writer out,int x,int z){
        int floor=w.floor(9),offset=w.layout.settings.c9_y_origin_offset();
        for(var g:C9CrownGroves.near(x,z)){
            int dx=x-g.x(),dz=z-g.z();double r2=dx*(double)dx+dz*(double)dz;
            if(r2>g.radius()*(double)g.radius())continue;
            int height=g.fittedHeight(offset);if(height<12)continue;
            double noise=C9Terrain.noise(w.seed+147+g.tier()*13,x,z,21);
            if(noise<-.66&&r2>g.radius()*g.radius()*.18)continue;
            double coverage=Math.sqrt(Math.max(0,1-r2/(g.radius()*(double)g.radius())));
            int center=floor+g.bottom()+height;
            int half=(int)Math.round(height*coverage*(.9+.08*noise));
            int lo=center-half,hi=center+half;
            int shell=2+(int)Math.round((noise+1)*.7);
            Block leaf=g.tier()==2?FLOWERING_AZALEA_LEAVES:g.tier()==1?AZALEA_LEAVES:OAK_LEAVES;
            var state=leaf.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            for(int k=lo;k<=Math.min(lo+shell,hi);k++)out.set(x,k,z,state);
            for(int k=Math.max(lo,hi-shell);k<=hi;k++)out.set(x,k,z,state);
            if(r2<81)out.span(x,floor+g.branchY()-2,Math.min(lo+4,hi),z,C9.CROWN_BARK);
            for(int i=0;i<3;i++){
                double a=g.forkAngle(i),along=dx*Math.cos(a)+dz*Math.sin(a),side=-dx*Math.sin(a)+dz*Math.cos(a);
                double f=along/g.forkLength();if(f<0||f>1)continue;
                double width=10*(1-f)+3;if(Math.abs(side)>width)continue;
                int yc=floor+g.branchY()+4+(int)Math.round((g.bottom()+height*.5-g.branchY()-4)*f);
                int thick=(int)Math.sqrt(Math.max(0,width*width-side*side));
                out.span(x,yc-thick,yc+thick,z,C9.CROWN_BARK);
            }
            if(noise>.5&&(C9Terrain.hash(w.seed+g.tier(),x,z)&127)==0&&lo>floor+155)
                out.set(x,lo-1,z,HANGING_ROOTS);
        }
    }
    // Lantern-lit ambulatory, alternating side rooms and rib vaults around the central well.
    private static void chamber(C9Terrain.Writer out,int x,int z,double d,int y,int id){
        if(x>=35&&Math.abs(z)<=11)return;
        int ax=Math.abs(x),az=Math.abs(z);
        boolean gate=Math.min(ax,az)<=4||Math.abs(ax-az)<=3;
        boolean wall=!gate&&((d>=29&&d<31)||(d>=54&&d<56)||(d>=31&&d<54&&Math.abs(ax-2*az)<=1));
        if(d>=56&&!gate)return;
        if(gate&&Math.abs(ax-az)<=3&&d>32&&d<53&&id!=0&&id!=5&&id!=3){
            // Cross the sunken galleries on ribbed timber bridges.
            out.span(x,y-5,y-1,z,AIR);
            out.set(x,y-6,z,MOSSY_COBBLESTONE);
        }
        Block frame=switch(id){
            case 0->POLISHED_BASALT;case 1->DEEPSLATE_BRICKS;case 3->PURPUR_BLOCK;case 4->DYED_TERRACOTTA.red();
            case 5->PRISMARINE_BRICKS;case 6->QUARTZ_PILLAR;case 7->JUNGLE_LOG;case 8->CHERRY_LOG;
            case 9->C9.CROWN_BARK;default->STRIPPED_SPRUCE_LOG;};
        out.set(x,y,z,gate?C9BranchDistricts.floor(id):POLISHED_TUFF);
        out.span(x,y+1,y+11,z,wall?frame:AIR);
        if(wall||d>=30&&d<55){
            out.set(x,y+12,z,frame);
            if(((ax+az)%11==0)&&gate)out.set(x,y+11,z,C9Shrines.lamp(id));
        }
        if(gate&&(int)d%9==0)out.set(x,y,z,id==5?SEA_LANTERN:id==9?PEARLESCENT_FROGLIGHT:OCHRE_FROGLIGHT);
        // A high, illuminated ring vault above the inner promenade, leaving core bore and passages clear.
        if(d>=17&&d<=27){
            double a=Math.atan2(z,x);
            int arch=y+17+(int)(5*Math.cos(a*8));
            if(Math.abs(Math.sin(a*8))<.12){out.span(x,y+12,arch,z,C9.SAPWOOD);out.set(x,arch-1,z,SHROOMLIGHT);}
            if(d>=24&&d<=26){out.set(x,arch,z,frame);if((ax+az)%7==0)out.set(x,arch-1,z,C9Shrines.lamp(id));}
        }
    }
}
