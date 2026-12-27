package com.everterra.next.client;

import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import static com.everterra.next.client.ApeironGeometry.*;

/**
 * Original player-scale primordial manifestations. Styles 60..71 are cast
 * timelines; 72..83 are server-confirmed impacts; 84..95 are locked points.
 * The renderer never invents hitboxes or damage, and never edits world state.
 */
public final class ApeironSpellVisual {
    public static final Identifier MATERIAL=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/apeiron_cosmic_material.png");
    private static final long[][] FRAMES=new long[3][12];
    private static final int[][] COLORS={
        {COBALT,CYAN,WHITE},{VIOLET,MAGENTA,ICE},{BLACK,INDIGO,SILVER},{BLACK,CRIMSON,ASH},
        {COBALT,CYAN,WHITE},{GOLD,MINT,WHITE},{0x123f6a,0x2cd9cf,MAGENTA},{SILVER,GOLD,ICE},
        {BLACK,CRIMSON,WHITE},{MAGENTA,CYAN,SILVER},{BLACK,CRIMSON,GOLD},{OBSIDIAN,ICE,GOLD}
    };
    private ApeironSpellVisual(){}
    public static long frames(int skill,int stage){return FRAMES[Math.clamp(stage,0,2)][Math.clamp(skill,0,11)];}
    public static void draw(Matrix4fc mat,VertexConsumer out,OlympianSpellVisualPayload packet,double age,Vec3 c,float opacity){drawImpl(mat,null,out,packet,age,c,opacity);}
    public static void drawMaterial(PoseStack.Pose pose,VertexConsumer out,OlympianSpellVisualPayload packet,double age,Vec3 c,float opacity){drawImpl(pose.pose(),pose,out,packet,age,c,opacity);}
    private static void drawImpl(Matrix4fc mat,PoseStack.Pose pose,VertexConsumer out,OlympianSpellVisualPayload packet,double age,Vec3 c,float opacity){
        int style=packet.style();if(style<60||style>95||age<0||age>packet.duration()+1||opacity<.01)return;
        int stage=style>=84?2:style>=72?1:0,k=style-(60+12*stage);
        double f=sat(age/packet.duration()),radius=packet.radius(),end=1-ease((f-.88)/.12);
        // Fade large surfaces near first-person camera; no near-camera opaque rift walls.
        double cameraDistance=c.length(),near=ease((cameraDistance-1.5)/4);
        float vis=opacity*(float)(.32+.68*near);
        if(k==4)vis=opacity*(float)(.10+.90*ease((cameraDistance-2.5)/6));
        Mesh g=pose==null?new Mesh(mat,out,vis*(float)end):new Mesh(pose,out,vis*(float)end,age,packet.center().subtract(c),cameraDistance);FRAMES[stage][k]++;
        int seed=(int)(Math.round(packet.center().x*53)^Math.round(packet.center().z*31)^style*677);
        Vec3 dir=flat(packet.direction());
        if(stage==2){lock(g,k,c,radius,age,f,seed,dir);return;}
        if(stage==1){impact(g,k,c,radius,age,f,seed);return;}
        switch(k){
            case 0->astral(g,c,radius,age,f,seed,dir);
            case 1->disorder(g,c,radius,age,f,seed);
            case 2->horizon(g,c,radius,age,f,seed);
            case 3->unmaking(g,c,radius,age,f,seed);
            case 4->seam(g,c,radius,age,f,seed,dir);
            case 5->genesis(g,c,radius,age,f,seed);
            case 6->sea(g,c,radius,age,f,seed);
            case 7->laws(g,c,radius,age,f,seed);
            case 8->causality(g,c,radius,age,f,seed,dir);
            case 9->probability(g,c,radius,age,f,seed);
            case 10->convergence(g,c,radius,age,f,seed);
            case 11->before(g,c,radius,age,f,seed);
        }
    }
    private static Vec3 around(Vec3 c,double a,double r,double y){return c.add(Math.cos(a)*r,y,Math.sin(a)*r);}
    private static double grow(double f){return ease(f/.14);}
    private static float alpha(double x){return (float)sat(x);}
    private static void debris(Mesh g,Vec3 c,double r,double f,int count,int seed,int dark,int light){
        for(int i=0;i<count;i++){
            Vec3 d=dir(i*GOLDEN+seed*.001,1-2*(i+.5)/count);
            Vec3 p=c.add(d.scale(r*(.12+.85*f)*(.7+.3*hash(i,seed)))).add(0,-.32*r*f*f,0);
            g.crystal(p,d,(.20+.20*hash(seed,i))*(1-.65*f),(.38+.18*hash(i,seed))*(1-.65*f),i+f*3,i+seed,dark,light,alpha(1-f*.85));
        }
    }
    private static void lock(Mesh g,int k,Vec3 c,double r,double age,double f,int seed,Vec3 dir){
        int[] col=COLORS[k];float a=alpha(.52+.45*Math.sin(f*Math.PI));
        double opening=ease(f/.18),rr=r*(.90+.10*Math.sin(age*.25));
        // Landing markers appear only at server-confirmed coordinates. Broken
        // raised sections leave the inside visible and preserve read of the floor.
        for(int i=0;i<5;i++)g.orbit(c.add(0,.07,0),basis(Y),rr,.035+rr*.008,i*TAU/5+age*.025,.54,tiny(age),col[1],a,9);
        for(int i=0;i<4;i++){Vec3 p=around(c,i*TAU/4+age*.03,rr,.25+r*.12);g.crystal(p,Y,.10+r*.025,.25+r*.08,age*.08,i+seed,col[0],col[2],a);}
        if(k==0){
            // Each actual locked meteor has a matching 3D wound, projectile and tail.
            double h=6+r*.9,travel=ease((f-.16)/.84);Vec3 portal=c.add(0,h,0);
            g.rift(portal,tilt(seed*.001+.3,1.38),r*1.25,r*.44,opening*(1-ease((f-.7)/.3)),age,ICE,COBALT,.88f,seed);
            Vec3 at=c.add(0,h*(1-travel)+.7,0).add(dir.scale(.75*Math.sin(f*Math.PI)));
            double s=(.70+.35*opening);
            // Real lock center, same arrival fraction; angular star-stone has
            // a shaped turbulent surface, rotating raised facets and ablating wake.
            Vec3 wakeAxis=unit(Y.add(dir.scale(.16*Math.sin(f*Math.PI))));
            g.meteor(at,wakeAxis,s*1.02,age*.21,seed,COBALT,ICE,1);
            g.meteorWake(at,wakeAxis,s,2.4+1.5*opening,age*.17,COBALT,ICE,.90f);
        }else if(k==1){
            Vec3 at=c.add(0,1.30+opening*.8,0);double morph=.5+.5*Math.sin(age*.20+seed*.03);
            double s=(.62+.48*morph)*opening;
            g.stellarBody(at,s*(1-.65*morph),age*.12,seed,INDIGO,ICE,.94f);
            for(int j=0;j<5;j++){
                Vec3 d=ApeironGeometry.dir(j*TAU/5+age*.13,Math.sin(j*1.52+age*.08)*.78);
                Vec3 q=at.add(d.scale(s*(.32+.67*morph)));
                g.crystal(q,d,.38*s,.91*s,age*.12+j,seed+j,VIOLET,mix(MAGENTA,ICE,morph),.94f);
                g.beam(at,q,.09*s,MAGENTA,.68f,5);
            }
        }else if(k==4){
            Vec3 at=c.add(0,2.3,0);if(at.length()>4)g.rift(at,basis(dir),r*1.22,r*.35,opening,age,CYAN,COBALT,.84f,seed);
        }else if(k==11){
            Vec3 at=c.add(0,2.0,0);
            g.crystal(at,Y,.76*opening,1.6*opening,age*.14,seed,BLACK,GOLD,.9f);
            g.orbit(at,tilt(age*.03,.82),r*.32*opening,.09,age*.18,TAU*.85,age,ICE,.78f,26);
        }else if(k==8){g.crystal(c.add(0,1.1,0),Y,.34,.7,age*.13,seed,BLACK,CRIMSON,a);}
        else if(k==9){g.crystal(c.add(0,1.4,0),dir,.38,.82,age*.18,seed,MAGENTA,WHITE,a);}
        else if(k==5){g.crystal(c.add(0,.8+f*.8,0),Y,.40*opening,.86*opening,age*.17,seed,GOLD,MINT,a);}
    }
    private static double tiny(double t){return t*.06;}
    private static void impact(Mesh g,int k,Vec3 c,double r,double age,double f,int seed){
        int[] col=COLORS[k];double wave=Math.pow(f,.63)*r;
        float a=alpha(1-f);
        // Each authoritative hit has its own visual silhouette, movement and
        // density; the expanding shell remains where appropriate but isn't shared
        // as an identical generic disc.
        switch(k){
            case 0 -> {g.shock(c,wave,r*.23*(1-f),seed*.001,f,ICE,COBALT,a,44);
                for(int j=0;j<3;j++){Vec3 at=around(c,j*TAU/3+seed*.01,wave*.52,.45+1.35*(1-f));
                    g.rift(at,tilt(j*2.1,.82),r*.23,r*.08,(1-f)*.85,age,WHITE,COBALT,a*.88f,seed+j);}}
            case 1 -> {g.shock(c,wave,r*.16*(1-f),age*.02,f,MAGENTA,INDIGO,a,40);
                g.spiral(c.add(0,.35,0),tilt(seed*.01,.58),r*(.16+.61*f),r*.19*(1-f),age*.15,1.18,r*.018,MAGENTA,a*.74f,44,false);}
            case 2 -> {Vec3 at=c.add(0,r*.10*(1-f),0);
                g.accretion(at,tilt(seed*.008,.76),Math.max(.02,wave*.32),Math.max(.05,wave),age*.08,age,ICE,a*.85f);
                g.shock(c,wave,r*.20*(1-f),seed*.01,f,ICE,INDIGO,a,42);}
            case 3 -> {for(int j=0;j<3;j++)g.shock(c.add(0,.10+j*.13,0),wave*(1-j*.16),Math.max(.15,r*.22*(1-f)),j*.2,f,j==0?ORANGE:CRIMSON,0x2d1022,a*(1-j*.09f),42);}
            case 4 -> {g.shock(c,wave,r*.16*(1-f),seed*.01,f,CYAN,COBALT,a,36);
                for(int j=0;j<2;j++)g.rift(c.add(0,.8+f*.4,0),tilt(seed*.008+j*1.57,1.1),r*.7*(.35+.6*f),r*.12,1-f,age,ICE,INDIGO,a*.84f,seed+j);}
            case 5 -> {g.shock(c,wave,r*.25*(1-f),seed*.01,f,GOLD,MINT,a,40);
                for(int i=0;i<5;i++){Vec3 at=around(c,i*TAU/5,wave*.58,.3+r*.08*(1-f));g.crystal(at,Y,r*.065*(1-f),r*.27*(1-f),age*.1,i+seed,GOLD,MINT,a);}}
            case 6 -> {g.shock(c,wave,r*.28*(1-f),age*.02,f,MINT,0x113a5d,a,44);
                g.spiral(c.add(0,.25,0),basis(Y),r*(1-f),r*.30*(1-f),age*.14,1.2,r*.025,CYAN,a,44,true);}
            case 7 -> {g.shock(c,wave,r*.16*(1-f),seed*.01,f,SILVER,GOLD,a,36);
                for(int i=0;i<6;i++){Vec3 at=around(c,i*TAU/6,wave*.62,.9+r*.07*(1-f));g.rift(at,tilt(i*1.04,1.2),r*.20,r*.055,1-f,age,GOLD,INDIGO,a*.7f,i+seed);}}
            case 8 -> {g.shock(c,wave,r*.12*(1-f),seed*.001,f,CRIMSON,BLACK,a,38);
                for(int i=0;i<5;i++){Vec3 at=around(c,i*TAU/5,wave*.75,.7);g.crystal(at,Y,r*.04*(1-f),r*.12*(1-f),age*.13,i+seed,BLACK,CRIMSON,a);
                    g.orbit(at,tilt(i*1.2,1.1),r*.13*(1-f),r*.012,age*.11+i,TAU*.65,age,CRIMSON,a*.65f,20);}}
            case 9 -> {for(int j=0;j<3;j++)g.shock(c.add(0,.06+j*.19,0),wave*(1-j*.13),r*.14*(1-f),j*.35,f,j%2==0?MAGENTA:CYAN,INDIGO,a*.87f,40);}
            case 10 -> {g.shock(c,wave,r*.30*(1-f),seed*.008,f,GOLD,0x51222a,a,46);
                g.accretion(c.add(0,r*.12*(1-f),0),tilt(seed*.01,.53),Math.max(.02,wave*.2),Math.max(.05,wave*.75),age*.1,age,CRIMSON,a*.60f);}
            default -> {g.shock(c,wave,r*.30*(1-f),seed*.003,f,GOLD,OBSIDIAN,a,50);
                for(int i=0;i<2;i++)g.accretion(c.add(0,.4+r*.06*(1-f),0),tilt(i*1.85+seed*.01,.42+i*.43),Math.max(.02,wave*.30),Math.max(.05,wave*.88),age*(i==0?.10:-.075),age,i==0?ICE:CRIMSON,a*.53f);}
        }
        if(f<.33){
            double core=r*.09*Math.pow(1-f/.33,.77);
            Vec3 at=c.add(0,core*.84,0);
            // Impact flashes are narrow temporally sharp facets, not white opaque
            // spheres. Keep the real expansion wave and locked ground location.
            int hot=mix(col[1],col[2],.60);
            g.crystal(at,Y,core*.60,core*(k==0?3.1:k>=10?2.4:1.65),age*.20,seed,col[0],hot,a*.94f);
            for(int j=0;j<3;j++){
                Vec3 d=ApeironGeometry.dir(j*2.09+seed*.01,.24+.28*j);
                g.beam(at.add(d.scale(-core*.72)),at.add(d.scale(core*(1.35+.27*j))),Math.max(.009,core*.045),hot,a*.85f,5);
            }
        }
        debris(g,c.add(0,.45,0),r,f,k>=10?22:13,seed,col[0],col[2]);
    }
    private static void astral(Mesh g,Vec3 c,double r,double age,double f,int seed,Vec3 dir){
        double open=grow(f)*(1-ease((f-.83)/.17));
        // Broad sky fractures form a canopy above the actual target arena.
        for(int i=0;i<4;i++){
            double a=i*TAU/4+seed*.005;Vec3 p=around(c,a,r*.43,8.5+i%2*2.2);
            g.rift(p,tilt(a+.3,1.2),r*.29,r*.084,open,age,ICE,COBALT,.80f,seed+i);
            Vec3 at=p.add(0,-.65,0);g.crystal(at,dir,.48*open,1.15*open,age*.10,i+seed,COBALT,WHITE,.86f);
        }
        // No random impact location: separate lock packets create descending bodies.
    }
    private static void disorder(Mesh g,Vec3 c,double r,double age,double f,int seed){
        double o=grow(f),burst=ease((f-.72)/.28);
        for(int i=0;i<6;i++){
            double a=i*TAU/6+age*.018;Vec3 p=around(c,a,r*.48*(.9+.1*Math.sin(age*.05+i)),1.5+o*(.65+.48*Math.sin(age*.12+i)));
            double morph=.5+.5*Math.sin(age*.105+i*1.57),rr=(.65+.48*morph)*o*(1-.8*burst);
            g.stellarBody(p,rr*(1-morph*.66),age*.11+i,seed+i,INDIGO,mix(MAGENTA,ICE,morph),.96f);
            for(int j=0;j<5;j++){
                Vec3 d=dir(j*TAU/5+age*.068,Math.sin(j*1.8+age*.05)*.72);
                Vec3 q=p.add(d.scale(rr*(.35+.56*morph+burst*1.2)));
                g.crystal(q,d,rr*.32,rr*(.8+.48*morph),age*.12+i+j,seed+i*11+j,VIOLET,mix(MAGENTA,ICE,morph),.88f);
                g.beam(p.add(d.scale(rr*.18)),q,.065+rr*.035,mix(MAGENTA,WHITE,morph),.68f,5);
            }
        }
    }
    private static void horizon(Mesh g,Vec3 c,double r,double age,double f,int seed){
        double o=grow(f),collapse=1-.94*ease((f-.76)/.22);
        Vec3 at=c.add(0,3.25*o,0);double core=Math.min(3.1,r*.20)*o*collapse;
        g.sphere(at,core,BLACK,1,26,13,age*.06);
        // A dominant optically thick accretion sheet, secondary polar
        // stream, and thin photon rim anchored in one dark singularity.
        Plane disk=tilt(.35+age*.006,.72);
        g.accretion(at,disk,core*1.07,core*2.58,age*.08,age,0x71b8ff,.96f);
        g.orbit(at,disk,core*1.09,core*.040,age*.07,TAU*.98,age,0xdaecff,.98f,72);
        g.accretion(at,tilt(2.0+age*.004,1.31),core*1.21,core*1.90,-age*.05,age,0xa887ff,.43f);
        g.spiral(at,disk,core*3.0,core*.54,age*.10,1.38,core*.09,COBALT,.82f,65,true);
        for(int i=0;i<18;i++){
            double q=(f*1.28+i*.083)%1,rr=r*(1-q)*.80;Vec3 d=dir(i*GOLDEN+age*.13,Math.sin(i*2.2)*.54);
            Vec3 p=at.add(d.scale(rr*o));g.crystal(p,d,.23*(1-q)+.06,.42*(1-q)+.13,age*.11,i+seed,OBSIDIAN,SILVER,.90f);
            g.beam(p,p.add(d.scale(.45*(1-q))),.035,ICE,.54f,4);
        }
        if(f>.78)g.shock(c,r*ease((f-.78)/.22),r*.11*(1-f),age*.01,f,ICE,INDIGO,alpha(1-f),40);
    }
    private static void unmaking(Mesh g,Vec3 c,double r,double age,double f,int seed){
        double o=grow(f),collapse=ease((f-.70)/.25);
        for(int i=0;i<3;i++){
            double theta=i*TAU/3+age*.028;Vec3 core=around(c,theta,r*.25*(1-.74*collapse),2.1+1.3*Math.sin(theta));
            g.stellarBody(core,(.75+.12*Math.sin(age*.2+i))*o*(1-.82*collapse),age*.11,seed+i,CRIMSON,ORANGE,.96f);
            g.crystal(core,Y,.38*o,.84*o,age*.15,i+seed,CRIMSON,ORANGE,.9f);
            for(int j=0;j<3;j++){
                int n=32;Vec3[] path=new Vec3[n+1];double[] widths=new double[n+1];double a=theta+j*.55;
                for(int l=0;l<=n;l++){
                    double u=l/(double)n,rad=r*(.80-.66*u)*(1-.5*collapse);
                    path[l]=around(c,a+u*1.9+age*.018,rad*o,.45+Math.sin(Math.PI*u)*(4.2+j*.86)+j*.36).lerp(core,u*.70);
                    widths[l]=(.075+.59*envelope(u))*o;
                }
                if(o>.01)g.sweep(path,basis(Y),widths,j==0?CRIMSON:j==1?INDIGO:ORANGE,.91f);
            }
        }
        // Independently cracking matter fragments; dark-to-ash material transition.
        for(int i=0;i<19;i++){
            double t=(f+i*.035)%1;Vec3 d=dir(i*GOLDEN+age*.04,0.12+.45*hash(i,seed));
            Vec3 p=c.add(d.scale(r*.76*(1-t)*o)).add(0,.7+t*1.4,0);
            g.crystal(p,d,.24*(1-t)+.05,.46*(1-t)+.08,age*.12,i+seed,mix(BLACK,ASH,t),mix(CRIMSON,WHITE,t),alpha(1-t*.8));
        }
    }
    private static void seam(Mesh g,Vec3 c,double r,double age,double f,int seed,Vec3 dir){
        double o=grow(f)*(1-ease((f-.72)/.28));Plane p=basis(dir);
        // Keep all main structures displaced from the camera and open-sided.
        for(int i=0;i<3;i++){
            Vec3 at=c.add(p.u().scale((i-1)*r*.33)).add(dir.scale((i%2==0?1:-1)*r*.18)).add(0,2.4+i*.75,0);
            if(at.length()<4)continue;
            // Main torn aperture only; secondary slanted crack offset in 3D
            // leaves the core starfield visible instead of doubling opaque banks.
            Plane fracture=tilt(i*.8+seed*.01+age*.003,1.40);
            g.rift(at,fracture,r*.40,r*.18,o,age,i==1?0xc6adff:ICE,i==1?VIOLET:COBALT,.92f,seed+i*23);
            Vec3 satellite=at.add(fracture.u().scale(r*.22)).add(fracture.n().scale(r*.08)).add(0,r*.08,0);
            if(satellite.length()>4.8)g.rift(satellite,tilt(i*.8+seed*.01+.72,1.03),r*.21,r*.053,o*.86,age,CYAN,INDIGO,.76f,seed+i*23+29);
        }
        for(int i=0;i<15;i++){Vec3 at=around(c,i*GOLDEN+age*.03,r*.55*o,1.4+4*hash(i,seed));g.crystal(at,dir,.26,.65,age*.13,i+seed,COBALT,WHITE,alpha(o));}
    }
    private static void genesis(Mesh g,Vec3 c,double r,double age,double f,int seed){
        double o=grow(f),e=1-ease((f-.78)/.22);Vec3 at=c.add(0,5.2*o,0);double core=(1.15+.45*Math.sin(age*.09))*o*e;
        g.stellarBody(at,core,age*.12,seed,GOLD,0xffe5a7,.97f);
        g.accretion(at,tilt(age*.009,.62),core*1.02,core*1.90,age*.09,age,0xffc575,.80f);
        for(int j=0;j<4;j++){
            Plane p=tilt(j*1.25+age*.016,.45+j*.34);double rad=(1.6+j*.70)*o;
            g.orbit(at,p,rad,.055,age*.04+j,TAU*.77,age,MINT,.78f,30);
            Vec3 body=at.add(p.point(age*(.04+j*.012)+j*1.7,rad,0));
            g.stellarBody(body,(.30+j*.075)*o,age*.08,seed+j,MINT,iColor(j),.92f);g.crystal(body,Y,.21*o,.47*o,age*.10,seed+j,GOLD,WHITE,.75f);
        }
        for(int i=0;i<7;i++){
            Vec3 at2=around(c,i*TAU/7+age*.018,r*.5,.4+o*.5);
            double b=ease((f-i*.025)/.32)*e;g.crystal(at2,Y,.48*b,1.8*b,age*.11,i+seed,GOLD,WHITE,.9f);
            for(int j=0;j<3;j++)g.crystal(at2.add(dir(j*TAU/3+i,.1).scale(.55*b)),dir(j*TAU/3,.65),.25*b,.85*b,age*.09,i*7+j,MINT,ICE,.8f);
        }
    }
    private static int iColor(int j){return j%2==0?GOLD:MINT;}
    private static void sea(Mesh g,Vec3 c,double r,double age,double f,int seed){
        double o=grow(f),decay=1-ease((f-.82)/.18);
        // Moving three-dimensional stellar sea crests. A darker textured belly,
        // luminous overhanging foam, reflected lower wave and tiny raised shards
        // provide silhouettes from both ground and aerial views.
        for(int crest=0;crest<3;crest++){
            double front=r*(.25+.24*crest+.14*Math.sin(age*.055+crest))*o,phase=age*.025+crest*1.3;
            int n=60;Vec3[] ridge=new Vec3[n+1];double[] widths=new double[n+1];
            for(int i=0;i<=n;i++){
                double a=i*TAU/n+phase,h=(.88+.51*Math.sin(a*3+age*.13+crest)+.26*Math.sin(a*7-crest))*o*decay;
                double shift=1+.045*Math.sin(a*5+age*.07+crest);
                ridge[i]=around(c,a,front*.88*shift,h*2.4);
                widths[i]=(.065+.12*o*decay)*(.77+.23*Math.sin(a*5+age*.10)*Math.sin(a*5+age*.10));
                if(i==0)continue;
                double prev=(i-1)*TAU/n+phase;
                Vec3 A=around(c,prev,front*1.045,.04),B=around(c,a,front*1.045,.04),C=ridge[i],D=ridge[i-1];
                Vec3 E=around(c,a,front*.73,Math.max(.05,h*.52)),F=around(c,prev,front*.73,Math.max(.05,(D.y-c.y)*.27));
                g.grad(A,B,C,D,0x152850,0x63c8ff,.34f,.92f);
                g.grad(D,C,E,F,mix(CYAN,WHITE,.52),0x393c90,.88f,.14f);
                // Narrow bright foam along the curved crest.
                g.beam(D,C,Math.max(.012,.042*o*decay),mix(MINT,WHITE,.64),alpha(.94*decay),4);
                if(i%7==crest&&o>.2){
                    Vec3 spark=C.add(0,.16+hash(i,seed)*.32,0);
                    g.crystal(spark,ApeironGeometry.dir(a,.60),.06*o,.26*o,age*.16,seed+i+crest*71,0x3558b5,MINT,alpha(.83*decay));
                }
            }
            g.filament(ridge,basis(Y),widths,crest==1?ICE:MINT,alpha(.65*decay));
        }
        for(int i=0;i<3;i++){
            Vec3 at=around(c,i*TAU/3,r*.46,.35);g.spiral(at,basis(Y),r*.23*o,1.7*o,age*.15+i,1.8,.17, i==1?0x9e83ff:CYAN,.83f,44,true);
        }
    }
    private static void laws(Mesh g,Vec3 c,double r,double age,double f,int seed){
        double o=grow(f);
        for(int i=0;i<5;i++){
            double a=i*TAU/5+age*.014,breakage=ease((f-.42-i*.055)/.24);Vec3 at=around(c,a,r*.51,1.5+o*.7);
            Plane p=tilt(a*1.2,1.45);double size=1.1*o*(1-.38*breakage);
            for(int j=0;j<6;j++){
                double q=j*TAU/6+age*.045;
                Vec3 A=at.add(p.point(q,size*(1+breakage),breakage*Math.sin(j*2))),B=at.add(p.point(q+.68,size*(1+breakage),breakage*Math.cos(j)));
                g.beam(A,B,.095*o,j%2==0?SILVER:GOLD,.88f,5);
                g.crystal(A,p.n(),.18*o,.35*o,age*.13,seed+i*6+j,OBSIDIAN,ICE,.9f);
            }
            Vec3 up=at.add(0,.85*o,0),down=at.subtract(Y.scale(.85*o));
            g.crystal(at,p.n(),size*.30,size*1.30,age*.10,seed+i,OBSIDIAN,GOLD,.93f);
            g.filamentArc(at,p,size*(1.22+.64*breakage),size*.045,age*.085,TAU*(.80-.28*breakage),age,GOLD,.91f,30);
            g.filamentArc(at,tilt(a*1.2+1.57,.68),size*(1.15+.55*breakage),size*.042,-age*.066,TAU*.74,age,ICE,.80f,28);
            g.beam(up,down,.075*o,ICE,.76f,6);
            if(breakage>.1)debris(g,at,2.4,breakage,7,seed+i,SILVER,GOLD);
        }
    }
    private static void causality(Mesh g,Vec3 c,double r,double age,double f,int seed,Vec3 dir){
        double o=grow(f),breakage=ease((f-.48)/.34);
        for(int i=0;i<6;i++){
            double a=i*TAU/6+seed*.01;Vec3 at=around(c,a,r*.58,1.1+1.1*Math.sin(i*1.7));
            g.crystal(at,Y,.43*o,.82*o,age*.10,seed+i,BLACK,CRIMSON,.88f);
            Vec3 from=c.add(0,2.2,0),prev=from;Plane flux=basis(at.subtract(from));
            for(int j=1;j<=18;j++){
                double t=j/18.0,twist=j*.51+age*.075;
                Vec3 p=from.lerp(at,t).add(flux.point(twist,.33*envelope(t)*(1+.64*breakage),0));
                // Snapped luminous causal chains. Endpoints are still tied to
                // server-selected objects; no fictitious changing lock position.
                if(j%4!=2||breakage<.25){
                    g.beam(prev,p,.105*o,breakage>.4?CRIMSON:GOLD,.79f,6);
                    g.beam(prev,p,.027*o,mix(CRIMSON,WHITE,.72),.96f,4);
                }
                if(j%4==0)g.crystal(p,dir,.15,.32,age*.11,i*19+j,BLACK,WHITE,.9f);
                if(j%5==2&&breakage>.15){
                    Vec3 branch=p.add(flux.point(twist+.80,.54*breakage,.19));
                    g.beam(p,branch,.035*o,CRIMSON,.77f,4);
                }
                prev=p;
            }
        }
    }
    private static void probability(Mesh g,Vec3 c,double r,double age,double f,int seed){
        double o=grow(f),converge=ease((f-.52)/.33);
        for(int i=0;i<5;i++){
            Vec3 at=around(c,i*TAU/5+age*.05,r*.50*(1-.94*converge)*o,2.0+Math.sin(i+age*.08)*.6);
            double s=.75*o*(1-.58*converge);int col=i%2==0?MAGENTA:CYAN;
            if(i==0)g.stellarBody(at,s,age*.12,seed,col,ICE,.94f);
            else if(i==1)g.crystal(at,Y,s*.64,s*1.8,age*.1,seed+i,OBSIDIAN,SILVER,.86f);
            else if(i==2)g.orbit(at,tilt(age*.03,1.2),s*1.15,.12,age*.05,TAU,age,col,.86f,20);
            else if(i==3){g.crystal(at,X,s*.5,s*1.35,age*.12,seed+i,INDIGO,CYAN,.9f);g.crystal(at,Z,s*.5,s*1.35,age*.1,seed+i,INDIGO,CYAN,.9f);}
            else g.spiral(at,tilt(age*.05,.7),s*1.3,.45,age*.14,1.0,.14,MAGENTA,.86f,18,true);
            g.beam(at,c.add(0,2.0,0),.045+converge*.07,col,.42f,5);
        }
    }
    private static void convergence(Mesh g,Vec3 c,double r,double age,double f,int seed){
        double o=grow(f),converge=ease((f-.44)/.35),s=r*.15*o*(1-.82*ease((f-.79)/.20));
        for(int i=0;i<2;i++){
            Vec3 at=around(c,age*.033+i*Math.PI,r*.53*(1-.95*converge),3.4+1.1*Math.sin(age*.06+i*Math.PI));
            int a=i==0?GOLD:BLACK,b=i==0?WHITE:CRIMSON;
            if(i==0)g.stellarBody(at,s,age*.12,seed,GOLD,0xffe1a1,.98f);else g.sphere(at,s,BLACK,1,32,18,age*.025);
            g.accretion(at,tilt(i*1.8+age*.008,.77),s*1.05,s*1.78,age*(i==0?.08:-.07),age,i==0?GOLD:0xff4b7a,.95f);
            for(int j=0;j<12;j++){
                Vec3 d=dir(j*GOLDEN+age*.06,1-2*(j+.5)/12);
                g.crystal(at.add(d.scale(s*1.12)),d,s*.16,s*.30,age*.14,j+seed,a,b,.91f);
            }
            g.spiral(at,tilt(age*.012+i,.74),s*1.76,s*.33,age*.12,1.2,.13,b,.84f,32,true);
        }
    }
    private static void before(Mesh g,Vec3 c,double r,double age,double f,int seed){
        double o=grow(f),collapse=ease((f-.72)/.15);
        int[] colors={GOLD,CRIMSON,CYAN,VIOLET,MINT,SILVER};
        // Six independently animated manifestations surrounding an open domain.
        for(int i=0;i<6;i++){
            double a=i*TAU/6+age*.006,dist=r*.62*(1-.93*collapse);
            Vec3 at=around(c,a,dist*o,2.6+Math.sin(age*.055+i)*1.8);
            switch(i){
                case 0->{g.beam(at.add(0,-2.3*o,0),at.add(0,3.2*o,0),.20,GOLD,.90f,6);g.crystal(at.add(0,2.6*o,0),Y,.86*o,2.8*o,age*.08,i+seed,MINT,WHITE,.95f);}
                case 1->{g.crystal(at.add(0,1.0*o,0),Y,1.35*o,4.8*o,age*.04,i+seed,BLACK,CRIMSON,.93f);g.beam(at.add(0,-2.4*o,0),at.add(0,.42,0),.25,ORANGE,.85f,6);}
                case 2->{g.sphere(at,1.9*o,BLACK,1,32,18,age*.03);g.accretion(at,tilt(age*.012,.73),1.97*o,3.2*o,age*.12,age,ICE,.91f);}
                case 3->{for(int sign:new int[]{-1,1})g.crystal(at.add(sign*1.15*o,0,0),ApeironGeometry.dir(sign*.5,.75),.65*o,3.25*o,age*.06,seed+i*3+sign,COBALT,ICE,.92f);}
                case 4->{for(int j=0;j<6;j++){Vec3 part=at.add(ApeironGeometry.dir(age*.04+j*TAU/6,.3).scale(1.45*o));g.crystal(part,Y,.52*o,1.1*o,age*.08,j+seed,VIOLET,MAGENTA,.90f);g.beam(at,part,.10,MINT,.75f,5);}}
                default->{for(int j=0;j<9;j++){Vec3 d=ApeironGeometry.dir(j*GOLDEN+age*.07,1-2*(j+.5)/9);g.crystal(at.add(d.scale(2.4*o)),d,.48*o,1.30*o,age*.11,j+seed,OBSIDIAN,j%2==0?GOLD:SILVER,.85f);}}
            }
            g.spiral(at,tilt(a,1.1),r*.13*o,2.4*o,age*.045+i,1.2,.18,colors[i],.74f,30,true);
            if(i%2==0&&at.length()>5)g.rift(at,tilt(a,1.4),r*.14,r*.055,o*(1-collapse),age,colors[i],INDIGO,.76f,seed+i);
            for(int j=0;j<4;j++){
                Vec3 p=around(c,a+j*.17,r*.86*o*(1-.80*collapse),.4+j*.72);
                g.crystal(p,Y,.5*o,.95*o,age*.10,i*7+j,BLACK,colors[i],.80f);
            }
        }
        double core=r*.11*o*(1-.88*ease((f-.87)/.13));Vec3 at=c.add(0,3.1,0);
        g.sphere(at,core,BLACK,1,22,12,age*.02);g.accretion(at,tilt(age*.006,.55),core*1.06,core*2.52,age*.08,age,0xffbd72,.97f);g.accretion(at,tilt(2.2-age*.003,1.22),core*1.17,core*2.04,-age*.066,age,0x9895ff,.62f);
        for(int i=0;i<3;i++)g.spiral(at,tilt(i*2.1+age*.006,.53+i*.55),core*2.1,core*.40,age*.08+i,1.4,.16,colors[i],.74f,34,true);
    }
}



