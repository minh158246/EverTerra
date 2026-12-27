package com.everterra.next.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import static com.everterra.next.client.AionGeometry.*;

/** Original black/gold timecraft architecture. Generic ornamental watchmaking
 * references: Toei Zi-O and Ohma Zi-O Ridewatch; no rider emblems or face art.
 * Actual beveled connected volumes only, player weapon VFX, no combat logic. */
final class AionClockwork {
    private static final int OBSIDIAN=0x151d2f, GRAPHITE=0x2d374b, BRONZE=0xa37331,
        GOLDEN=0xe2b85c, HIGHLIGHT=0xffe3a2, STEEL=0xc4d3e5, ICE=0x4ee7ff, PURPLE=0xad70ee;
    private static final String[] ROMAN={"XII","I","II","III","IV","V","VI","VII","VIII","IX","X","XI"};
    private AionClockwork(){}
    /** Eight-facet chamfered rail cross section, continuous surface and UV.
     * Dark inset top, warm polished edges, real thickness even from below. */
    static void bevel(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 u,Vec3 w,double r,double width,double dep,double start,double span,int steps,int edge,float op){
        if(r<.04||width<.006||dep<.003||op<.018f)return;
        Vec3 n=u.cross(w).normalize();double[] dx={-.5,-.5,-.30,.30,.5,.5,.30,-.30},dy={-.24,.24,.5,.5,.24,-.24,-.5,-.5};
        int[] colors={GRAPHITE,edge,OBSIDIAN,edge,GRAPHITE,BRONZE,OBSIDIAN,BRONZE};
        for(int i=0;i<steps;i++){
            double a=start+span*i/steps,b=start+span*(i+1)/steps;
            Vec3 aa=u.scale(Math.cos(a)).add(w.scale(Math.sin(a))),bb=u.scale(Math.cos(b)).add(w.scale(Math.sin(b)));
            Vec3[] x=new Vec3[8],y=new Vec3[8];
            for(int k=0;k<8;k++){double rr=Math.max(.005,r+dx[k]*width),nn=dy[k]*dep;x[k]=c.add(aa.scale(rr)).add(n.scale(nn));y[k]=c.add(bb.scale(rr)).add(n.scale(nn));}
            for(int k=0;k<8;k++){int j=(k+1)&7;mapped(m,v,x[k],x[j],y[j],y[k],colors[k],op,(double)i/steps,(double)(i+1)/steps);}
            if(i==0&&span<TAU-.001)for(int k=1;k<7;k++)tri(m,v,x[0],x[k+1],x[k],BRONZE,op);
            if(i==steps-1&&span<TAU-.001)for(int k=1;k<7;k++)tri(m,v,y[0],y[k],y[k+1],BRONZE,op);
        }
    }
    private static void stroke(Matrix4fc m,VertexConsumer v,Vec3 at,Vec3 u,Vec3 w,double s,double x,double y,double X,double Y,int col,float opacity){
        bar(m,v,at.add(u.scale(x*s)).add(w.scale(y*s)),at.add(u.scale(X*s)).add(w.scale(Y*s)),s*.11,col,opacity);
    }
    private static void numeral(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 u,Vec3 w,double s,String roman,int col,float op){
        for(int i=0;i<roman.length();i++){
            Vec3 at=c.add(u.scale((i-(roman.length()-1)*.5)*s*.61));
            switch(roman.charAt(i)){
                case 'I'->stroke(m,v,at,u,w,s,0,-.40,0,.40,col,op);
                case 'V'->{stroke(m,v,at,u,w,s,-.25,.40,0,-.40,col,op);stroke(m,v,at,u,w,s,0,-.40,.25,.40,col,op);}
                case 'X'->{stroke(m,v,at,u,w,s,-.25,-.40,.25,.40,col,op);stroke(m,v,at,u,w,s,-.25,.40,.25,-.40,col,op);}
            }
        }
    }
    /** Tapered sword-like hand with true depth, polished outer metal and
     * fine inset energy seam. Distinct short, long, and sweeping hands. */
    private static void hand(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 u,Vec3 w,Vec3 n,double theta,double len,double width,double depth,int col,float op){
        Vec3 d=u.scale(Math.cos(theta)).add(w.scale(Math.sin(theta))),s=u.scale(-Math.sin(theta)).add(w.scale(Math.cos(theta)));
        double[] along={-.16,.10,.67,1,.67,.10},across={-.32,-.70,-.33,0,.33,.70};Vec3[] a=new Vec3[6],b=new Vec3[6];
        for(int i=0;i<6;i++){Vec3 q=c.add(d.scale(along[i]*len)).add(s.scale(across[i]*width));a[i]=q.add(n.scale(depth*.5));b[i]=q.subtract(n.scale(depth*.5));}
        for(int i=1;i<5;i++){tri(m,v,a[0],a[i],a[i+1],col,op);tri(m,v,b[0],b[i+1],b[i],shade(col,.67),op);}
        for(int i=0;i<6;i++){int j=(i+1)%6;quad(m,v,a[i],b[i],b[j],a[j],i%2==0?BRONZE:GRAPHITE,op);}
        bar(m,v,c.add(n.scale(depth*.64)),c.add(d.scale(len*.74)).add(n.scale(depth*.64)),width*.17,HIGHLIGHT,op*.92f);
    }
    /** Open precision chapter ring for large battlefield displays, recessed
     * face/solid hub for small chronometers; portal variant preserves aperture. */
    static void dial(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 u,Vec3 w,double r,double angle,int energy,float op,boolean hours,boolean portal){
        if(r<.12||op<.02f)return;Vec3 n=u.cross(w).normalize();
        // Horizontal and tilted dials present their raised hands upward rather than sinking them beneath the arena floor.
        if(n.y<-.20){w=w.scale(-1);n=n.scale(-1);}double z=Math.max(.018,r*.022);
        boolean compact=r<2.5;int seg=compact?28:Math.clamp((int)(r*3+28),44,64);
        bevel(m,v,c,u,w,r*.995,r*.135,z*2.15,0,TAU,seg,GOLDEN,op*.93f);
        arc(m,v,c.add(n.scale(z*1.10)),u,w,r*1.027,r*.019,z*.34,0,TAU,seg,HIGHLIGHT,op*.98f);
        // Segmented rotating inner bezel separated by a recessed rim.
        for(int k=0;k<6;k++){
            double t=angle*.41+k*TAU/6;
            bevel(m,v,c.subtract(n.scale(z*.60)),u,w,r*.892,r*.052,z*.82,t,TAU/6-.075,compact?5:8,GOLDEN,op*.90f);
            arc(m,v,c.add(n.scale(z*.58)),u,w,r*.858,r*.011,z*.30,t+.045,TAU/6-.16,compact?5:8,energy,op*.96f);
        }
        // An inset metallic chapter track emphasises the numerals while
        // leaving the inner arena open and readable from overhead.
        arc(m,v,c.subtract(n.scale(z*.56)),u,w,r*.785,r*.12,z*.88,0,TAU,seg,OBSIDIAN,op*(portal?.57f:.87f));
        int ticks=compact?24:48,per=ticks/12;
        for(int k=0;k<ticks;k++){
            double q=angle*.17+k*TAU/ticks;Vec3 radial=u.scale(Math.cos(q)).add(w.scale(Math.sin(q))),tangent=u.scale(-Math.sin(q)).add(w.scale(Math.cos(q)));boolean major=k%per==0;
            Vec3 at=c.add(radial.scale(major?r*.906:r*.943)).add(n.scale(z*.92));
            box(m,v,at,tangent,radial,n,r*(major?.013:.0055),r*(major?.060:.023),z*(major?.32:.18),major?GOLDEN:STEEL,op*.95f);
            if(hours&&major){Vec3 mark=c.add(radial.scale(r*.772)).add(n.scale(z*.42));numeral(m,v,mark,tangent,radial,r*.081,ROMAN[k/per],k%(per*3)==0?HIGHLIGHT:GOLDEN,op*.98f);}
        }
        for(int k=0;k<4;k++){
            double q=k*TAU/4;Vec3 radial=u.scale(Math.cos(q)).add(w.scale(Math.sin(q))),tangent=u.scale(-Math.sin(q)).add(w.scale(Math.cos(q)));Vec3 at=c.add(radial.scale(r*1.015));
            box(m,v,at,tangent,radial,n,r*.073,r*.059,z*.97,GRAPHITE,op*.96f);
            box(m,v,at.add(n.scale(z*.93)),tangent,radial,n,r*.050,r*.046,z*.25,GOLDEN,op*.99f);
            crystal(m,v,at.add(n.scale(z*1.31)),r*.016,z*.36,n,energy,op);
        }
        if(!portal){
            // Recessed dark hub with raised machined pivot, no large opaque disc.
            bevel(m,v,c.add(n.scale(z*.22)),u,w,r*.137,r*.22,z*1.30,0,TAU,compact?16:24,GOLDEN,op*.92f);
            arc(m,v,c.add(n.scale(z*.91)),u,w,r*.082,r*.09,z*.55,angle,TAU,compact?16:24,GRAPHITE,op*.96f);
            hand(m,v,c.add(n.scale(z*1.18)),u,w,n,-angle*.87+.9,r*.50,r*.075,z*.52,GOLDEN,op*.97f);
            hand(m,v,c.add(n.scale(z*1.73)),u,w,n,angle*1.62-.55,r*.68,r*.044,z*.40,STEEL,op*.97f);
            hand(m,v,c.add(n.scale(z*2.18)),u,w,n,-angle*3.10+2.4,r*.72,r*.019,z*.30,energy,op*.96f);
            crystal(m,v,c.add(n.scale(z*2.30)),r*.043,z*.66,n,energy,op);
        }
    }
    /** Mechanical cage replacing the transparent skeletal hemisphere. Outer
     * eight/ten structural meridians, actual locking bars and independently
     * phased hoops. Zero has a second, smaller crowned layer rather than
     * the same dome recolored. Open bays preserve visibility and dodge paths. */
    static void cage(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double angle,int energy,float op,boolean zero){
        AionMaterialPass.withCageVisibility(()->cageScoped(m,v,c,r,angle,energy,op,zero));
    }
    private static void cageScoped(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double angle,int energy,float op,boolean zero){
        if(r<.10||op<.025f)return;
        int ribs=zero?8:6;double width=Math.max(.045,Math.min(.85,r*.061)),dep=width*.66;
        int steps=zero?18:12;
        for(int i=0;i<ribs;i++){
            double q=i*Math.PI/ribs+angle*.44;Vec3 u=p(Math.cos(q),0,Math.sin(q));
            // Three separate arch pieces are joined by raised hinges; the
            // silhouette is mechanical, not a transparent continuous tube.
            for(int k=0;k<3;k++){
                double start=.065+k*(Math.PI-.13)/3,span=(Math.PI-.13)/3-.055;
                bevel(m,v,c,u,Y,r,width,dep,start,span,steps/3,GOLDEN,op*.91f);
                arc(m,v,c,u,Y,r-width*.31,width*.125,dep*.32,start+.035,span-.07,steps/3,energy,op*.91f);
            }
            for(int k=1;k<=2;k++){
                double alpha=k*Math.PI/3;Vec3 at=point(c,u,Y,alpha,r),n=u.cross(Y).normalize(),rad=u.scale(Math.cos(alpha)).add(Y.scale(Math.sin(alpha))),tang=u.scale(-Math.sin(alpha)).add(Y.scale(Math.cos(alpha)));
                box(m,v,at,tang,rad,n,width*.74,width*.40,dep*.71,GRAPHITE,op*.96f);
                box(m,v,at.add(n.scale(dep*.75)),tang,rad,n,width*.48,width*.24,dep*.18,GOLDEN,op);
            }
        }
        // Low wide castellated base and independently rotating middle hoops.
        bevel(m,v,c.add(0,.11,0),X,Z,r,width*1.72,dep*1.30,0,TAU,48,GOLDEN,op*.96f);
        arc(m,v,c.add(0,.18+dep*.43,0),X,Z,r-width*.51,width*.26,dep*.23,0,TAU,48,energy,op*.96f);
        int hoops=zero?3:2;
        for(int j=0;j<hoops;j++){
            double h=r*(.23+.23*j),rr=Math.sqrt(Math.max(.04,r*r-h*h)),spin=angle*(j%2==0?1.25:-.83);
            for(int k=0;k<6;k++){
                double q=spin+k*TAU/6;
                bevel(m,v,c.add(0,h,0),X,Z,rr,width*(j==0?1.09:.83),dep*.80,q,TAU/6-.10,8,j==1?GOLDEN:HIGHLIGHT,op*.87f);
                arc(m,v,c.add(0,h+dep*.43,0),X,Z,rr-width*.34,width*.15,dep*.21,q+.045,TAU/6-.19,8,energy,op*.84f);
            }
        }
        // Genuine locking struts between the floor and the lower hoop. A
        // bright inset is narrower than its massive metal jacket.
        for(int i=0;i<ribs;i++){
            double q=i*TAU/ribs+angle*.44;Vec3 rad=p(Math.cos(q),0,Math.sin(q)),t=p(-Math.sin(q),0,Math.cos(q));
            Vec3 a=c.add(rad.scale(r-width*.37)).add(0,.18,0),b=c.add(rad.scale(r*.966)).add(0,r*.23,0);
            bar(m,v,a,b,width*.94,OBSIDIAN,op*.93f);bar(m,v,a.subtract(rad.scale(width*.52)),b.subtract(rad.scale(width*.52)),width*.24,energy,op*.96f);
            for(int k=0;k<2;k++)box(m,v,a.lerp(b,.18+.64*k),t,Y,rad,width*.76,width*.32,width*.61,GOLDEN,op*.96f);
        }
        if(zero){
            // Inner floating chronometric crown, staggered instead of a full
            // duplicate shell, making the endgame dome visually layered.
            double inner=r*.72,innerWidth=width*.65;
            for(int k=0;k<4;k++){
                double q=k*Math.PI/4-angle*.72;Vec3 u=p(Math.cos(q),0,Math.sin(q));
                bevel(m,v,c.add(0,r*.085,0),u,Y,inner,innerWidth,dep*.60,.14,Math.PI-.28,14,GOLDEN,op*.72f);
                arc(m,v,c.add(0,r*.085,0),u,Y,inner-innerWidth*.38,innerWidth*.20,dep*.22,.20,Math.PI-.40,14,ICE,op*.77f);
            }
            bevel(m,v,c.add(0,r*.25,0),X,Z,inner,innerWidth*1.35,dep*.74,-angle*.75,TAU,44,HIGHLIGHT,op*.78f);
            for(int j=0;j<5;j++){double q=j*TAU/5-angle*.72;Vec3 at=point(c.add(0,r*.27,0),X,Z,q,inner);AionConstructs.shard(m,v,at,width*.55,width*.83,Y,q,energy,op*.91f);}
        }
    }
}
