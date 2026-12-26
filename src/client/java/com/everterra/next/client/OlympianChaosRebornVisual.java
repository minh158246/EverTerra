package com.everterra.next.client;

import com.everterra.next.mining.OlympianChaosReborn;
import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** Original Chaos-only spatial meshes. No borrowed gods, particle clouds or camera overlays. */
public final class OlympianChaosRebornVisual {
    private static long jetFrames;
    public static long jetFrames(){return jetFrames;}
    private static final double TAU=Math.PI*2;
    private static final int VOID=0x0c0619, AMETHYST=0x7322c6, RIM=0xc469f7, ICE=0x5fd9ff, STAR=0xffdba6;
    private record Plane(Vec3 u,Vec3 v,Vec3 n){
        Vec3 point(double a,double r,double h){return u.scale(Math.cos(a)*r).add(v.scale(Math.sin(a)*r)).add(n.scale(h));}
    }
    private static final Plane GROUND=new Plane(new Vec3(1,0,0),new Vec3(0,0,1),new Vec3(0,1,0));
    private OlympianChaosRebornVisual(){}

    public static void draw(Matrix4fc m,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c,float alpha){
        double f=Math.clamp(age/p.duration(),0,1);
        if(alpha<=.001)return;
        switch(p.style()){
            case 17 -> horizon(m,v,c,age,alpha);
            case 18 -> collapse(m,v,c,p.radius(),f,alpha);
            case 19 -> galaxy(m,v,c,p.radius(),age,alpha);
            case 20 -> supernova(m,v,c,p.radius(),f,alpha);
            case 21 -> seam(m,v,c,p.direction(),p.radius(),f,alpha);
            case 22 -> aperture(m,v,c.add(0,1.1,0),p.direction(),2.0,f,alpha);
        }
    }

    /** Stellar-style black hole: true dark core, luminous rotating accretion
     * material, an inclined thick gas disk and two opposed polar plasma jets. */
    private static void horizon(Matrix4fc m,VertexConsumer v,Vec3 c,double age,float alpha){
        if(age>=96)return;
        double build=.28+.72*Math.min(1,age/9.0);
        double collapse=age<=76?1:Math.max(.10,1-.90*Math.pow((age-76)/20,1.5));
        double radius=1.9*build*collapse;
        float vis=(float)Math.clamp((c.length()-radius+.30)/.8,.22,1);
        sphere(m,v,c,radius,0x030208,Math.min(1,alpha*vis*1.12f),42,20);
        Plane lens=facing(c.scale(-1));
        // Narrow photon ring; a stronger far-side lens arc reveals true depth.
        arc(m,v,c,lens,radius*1.017,0,TAU,0,.052*build,0x9550e3,alpha*vis,64);
        arc(m,v,c,lens,radius*1.053,-1.10,2.35,0,.038*build,0xf7e9ff,alpha*vis,34);
        Plane disk=tilted(.6+age*.007,.67);
        // Three folded streams of glowing orbiting gas, over the textured disk.
        for(int arm=0;arm<3;arm++){
            Vec3 prev=null,inner=null;
            for(int i=0;i<=45;i++){
                double t=i/45.0,theta=age*.09+arm*TAU/3+t*TAU*1.15;
                double radial=radius*(2.64-1.48*t)*(.96+.045*Math.sin(theta*5+age*.13));
                double h=radius*.18*Math.sin(t*Math.PI)*Math.sin(theta*2+arm);
                Vec3 A=c.add(disk.point(theta,radial,h)),B=c.add(disk.point(theta,radial-radius*(.16+.19*Math.sin(Math.PI*t)),h-.09));
                float gas=alpha*(float)(.48+.34*Math.sin(Math.PI*t));
                if(prev!=null){quad(m,v,prev,A,B,inner,arm==1?0x2d438a:0x553478,gas*.61f);beam(m,v,prev,A,Math.max(.018,radius*.036*Math.sin(Math.PI*t)),arm==1?0x99c9ff:0xe5a5ff,gas*.95f);}
                prev=A;inner=B;
            }
        }
        Vec3 axis=disk.n.scale(-1);
        if(age>4&&collapse>.11){
            jetFrames++;
            for(int sign:new int[]{-1,1})polarJet(m,v,c,axis.scale(sign),radius,age,alpha*vis,sign);
        }
    }
    /** Axial jets have crossed ribbons, a turbulent tapering volume and a white-blue spine.
     * The accretion disk normal fixes their orientation; they stay out of the event horizon. */
    private static void polarJet(Matrix4fc m,VertexConsumer v,Vec3 center,Vec3 axis,double radius,double age,float alpha,int sign){
        Plane basis=facing(axis);
        double growth=Math.min(1,(age-4)/13.0),length=radius*4.8*growth;
        if(length<.08)return;
        Vec3 start=center.add(axis.scale(radius*1.02));
        Vec3 prev=start;double prevWidth=radius*.34;
        for(int i=1;i<=30;i++){
            double t=i/30.0,q=(i-1)/30.0;
            Vec3 next=start.add(axis.scale(length*t)).add(basis.u.scale(radius*.10*Math.sin(t*8-age*.20)*t)).add(basis.v.scale(radius*.08*Math.cos(t*11+age*.17)*t));
            double width=radius*(.18+.30*Math.sin(Math.PI*t))*(1-.83*t)*(.82+.16*Math.sin(age*.38+i*.51));
            float aa=alpha*(float)(.75*Math.pow(1-q,.68)),bb=alpha*(float)(.75*Math.pow(1-t,.68));
            for(int k=0;k<10;k++){
                double a=k*TAU/10+q*4.2+age*.13,b=(k+1)*TAU/10+q*4.2+age*.13;
                Vec3 A=prev.add(basis.point(a,prevWidth,0)),B=prev.add(basis.point(b,prevWidth,0));
                Vec3 C=next.add(basis.point(b+.14,width,0)),D=next.add(basis.point(a+.14,width,0));
                // Patchy turbulent purple/indigo outer sheath; bright core below.
                int col=(k+i)%3==0?0xb56cff:0x676be9;
                quad(m,v,A,B,C,D,col,(aa+bb)*.37f);
            }
            beam(m,v,prev,next,Math.max(.018,width*.67),0x9dafff,aa*.98f);
            beam(m,v,prev,next,Math.max(.015,width*.32),0xffffff,aa);
            if(i%2==0){
                double theta=age*.18+i*.85+sign;
                Vec3 A=prev.add(basis.point(theta-.6,prevWidth*.92,0)),B=next.add(basis.point(theta,width*.92,0));
                beam(m,v,A,B,.032,0xf1bdff,aa*.92f);
            }
            prev=next;prevWidth=width;
        }
    }

    private static void collapse(Matrix4fc m,VertexConsumer v,Vec3 c,double radius,double f,float alpha){
        // Black-hole rebound: the front itself is textured and irregular in the shared blast pass.
        // Remaining accretion matter breaks into unequal dark, incandescent fragments.
        double crush=1-Math.min(1,f/.35);
        if(crush>.01){
            double s=.95*crush;
            sphere(m,v,c,s,VOID,alpha,24,12);
            flare(m,v,c,s*1.6,0xd3a1ff,alpha*.87f);
        }
        for(int i=0;i<14;i++){
            double y=1-2*(i+.5)/14,theta=i*2.3999632297,h=Math.sqrt(Math.max(0,1-y*y));
            Vec3 d=new Vec3(Math.cos(theta)*h,y,Math.sin(theta)*h);
            double escape=radius*(.04+.40*Math.pow(f,.8))*(.78+.26*Math.sin(i*4.14));
            Vec3 at=c.add(d.scale(escape)).add(0,-.30*f*f,0);
            fragment(m,v,at,d,(.30+.23*(i%3))*(1-.70*f),theta+f*3,i,alpha*(1-(float)f*.64f));
        }
    }

    /** Three compact physically textured planets on the same orbits and death ticks as combat. */
    private static void galaxy(Matrix4fc m,VertexConsumer v,Vec3 c,double radius,double age,float alpha){
        if(age>=78)return;
        double rise=.35+.65*Math.min(1,age/10.0);
        Vec3 center=c.add(0,1.35,0);
        // The textured nebula layer is submitted separately; here, two understated three-dimensional arms
        // add edge structure and depth without covering the sharply textured planets.
        Plane q=tilted(.36+age*.007,.78);
        for(int arm=0;arm<2;arm++){
            Vec3 p=null,inner=null;
            for(int i=0;i<=28;i++){
                double t=i/28.0,ang=-age*.035+arm*Math.PI+t*TAU*.95;
                double rad=rise*(.22+radius*.57*t);
                Vec3 a=center.add(q.point(ang,rad,.34*Math.sin(t*Math.PI)));
                Vec3 b=center.add(q.point(ang,rad+.30+.18*t,.34*Math.sin(t*Math.PI)-.08));
                if(p!=null){
                    quad(m,v,p,a,b,inner,arm==0?0x392165:0x224078,alpha*.36f);
                    beam(m,v,p,a,.026,arm==0?0xb064dc:0x69a9ef,alpha*.51f);
                }
                p=a;inner=b;
            }
        }
        sphere(m,v,center,.40*rise,0x251449,alpha*.94f,18,10);
        // One gentle orbit path (not several generic conjuration seals).
        for(int j=0;j<4;j++)arc(m,v,center,GROUND,radius,.21+j*TAU/4,TAU*.16,0,.020,0x7b569e,alpha*.37f,18);
        int[] dies={20,42,64};
        for(int index=0;index<3;index++){
            if(age>=dies[index])continue;
            Vec3 planet=OlympianChaosReborn.starPoint(c,radius,index,age);
            double r=OlympianPlanetTextureVisual.size(index,age);
            // Texture is supplied by OlympianPlanetTextureVisual; slightly smaller matte fallback.
            int dark=new int[]{0x713b2b,0x8b644c,0x1d5486}[index];
            sphere(m,v,planet,r*.55,dark,alpha*.92f,20,10);
            // Thin atmospheric half-rim, never a full-screen glow.
            Plane lens=facing(planet.scale(-1));
            int atmosphere=new int[]{0xd68b58,0xffd69c,0x72d9ff}[index];
            arc(m,v,planet,lens,r*1.025,.15,Math.PI*1.25,0,.025,atmosphere,alpha*.72f,28);
            if(index==1)planetRings(m,v,planet,r,age,alpha);
        }
        if(age>=64){
            // All planets have ruptured; central nebula contracts into a brief dark-purple radiant point,
            // before the server's separate final planetary collapse.
            double t=(age-64)/14.0,s=.22+.68*Math.sin(t*Math.PI);
            sphere(m,v,center,s,0x291441,alpha*.92f,32,16);
            Plane p=facing(center.scale(-1));
            arc(m,v,center,p,s*1.03,0,TAU,0,.039,0xd38cff,alpha*.82f,36);
        }
    }
    /** Saturn-style ring with three original narrow material bands on the planet's own equatorial tilt. */
    private static void planetRings(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double age,float alpha){
        double tilt=.50;
        Plane q=new Plane(new Vec3(Math.cos(tilt),Math.sin(tilt),0),new Vec3(0,0,1),new Vec3(-Math.sin(tilt),Math.cos(tilt),0));
        double[] inner={1.20,1.45,1.77},outer={1.41,1.70,1.93};
        int[] colors={0xb08b6c,0xe8cda0,0x8b7188};
        for(int band=0;band<3;band++){
            for(int i=0;i<52;i++){
                double a=i*TAU/52,b=(i+1)*TAU/52;
                Vec3 A=c.add(q.point(a,r*inner[band],.015*band)),B=c.add(q.point(b,r*inner[band],.015*band));
                Vec3 C=c.add(q.point(b,r*outer[band],.015*band)),D=c.add(q.point(a,r*outer[band],.015*band));
                quad(m,v,A,B,C,D,colors[band],alpha*(band==1?.77f:.55f));
                if(band==1)beam(m,v,C,D,.026,0xf7d9ad,alpha*.64f);
            }
        }
    }

    /** Planetary destruction: a fractured mantle separating into actual tumbling chunks,
     * a hot inner corona and a brief outward shock curtain. No star-shaped decorative flares. */
    private static void supernova(Matrix4fc m,VertexConsumer v,Vec3 c,double radius,double f,float alpha){
        boolean finalBurst=radius>6.0;
        double r=Math.max(.2,radius*(.10+.90*(1-Math.pow(1-f,2))));
        double base=finalBurst?1.60:1.15;
        if(f<.45){
            double core=base*Math.max(.14,1-f/.45);
            sphere(m,v,c,core,0x5c235d,alpha*.96f,32,16);
            Plane lens=facing(c.scale(-1));
            arc(m,v,c,lens,core*1.14,0,TAU,0,.055,0xe7b1ff,alpha*.84f,40);
        }
        // Twelve to eighteen coherent solid fragments peel away along a deterministic spherical
        // distribution. Dark rock faces contrast with luminous exposed molten surfaces.
        int count=finalBurst?18:13;
        double escape=radius*(.18+.82*Math.pow(f,.69));
        for(int j=0;j<count;j++){
            double y=1-2*(j+.5)/count,theta=j*2.3999632297,hor=Math.sqrt(Math.max(0,1-y*y));
            Vec3 d=new Vec3(Math.cos(theta)*hor,y,Math.sin(theta)*hor);
            Vec3 at=c.add(d.scale(base*.61+escape*f));
            double size=base*(.44+j%3*.11)*(1-.72*f);
            fragment(m,v,at,d,size,theta+f*(2.1+j*.09),j,alpha*(1-(float)f*.55f));
        }
        // Individual turbulent, folded plasma plumes, not planar uniform arcs.
        // The actual blast front (two surface layers + emissive material) is rendered separately.
        for(int i=0;i<9;i++){
            double az=i*2.39996323+.4,yy=.18+.52*Math.sin(i*2.12);
            Vec3 direction=new Vec3(Math.cos(az),yy,Math.sin(az)).normalize();Plane q=facing(direction);
            double reach=radius*(.12+.66*Math.pow(f,.72))*(.68+.24*Math.sin(i*3.5));
            Vec3 prev=null,last=null;
            float plume=alpha*(float)(1-Math.pow(f,1.35))*.77f;
            for(int j=0;j<=11;j++){
                double t=j/11.0;
                Vec3 axis=c.add(direction.scale(reach*t)).add(q.u.scale(Math.sin(t*5+i*.6)*radius*.065*t)).add(q.v.scale(Math.cos(t*7+i)*radius*.045*t));
                double w=radius*.087*Math.sin(Math.PI*t)*(1-f*.55);
                Vec3 A=axis.add(q.u.scale(w)),B=axis.subtract(q.u.scale(w*.74)).add(q.v.scale(w*.36));
                if(prev!=null){quad(m,v,prev,A,B,last,i%3==0?0x477ac1:0x9e4cc9,plume*.60f);beam(m,v,prev,A,.025,i%3==0?0xa5dfff:0xf2beff,plume*.86f);}
                prev=A;last=B;
            }
        }
    }
    private static void fragment(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,double s,double angle,int idx,float alpha){
        Plane p=facing(d);
        Vec3 u=p.point(angle,s,0),w=p.point(angle+Math.PI/2,s*.78,0);
        Vec3 apex=c.add(d.scale(s*.95)),back=c.subtract(d.scale(s*.57));
        Vec3[] edge={c.add(u),c.add(w),c.subtract(u.scale(.83)),c.subtract(w.scale(.92))};
        int rock=new int[]{0x4d2b48,0x48394f,0x2d3f69,0x8b5274}[idx%4];
        int hot=new int[]{0xd67b9c,0xa891f2,0x8cc7f9,0xe7b6ea}[idx%4];
        for(int j=0;j<4;j++){
            Vec3 A=edge[j],B=edge[(j+1)%4];
            quad(m,v,apex,A,B,apex,j%2==0?rock:hot,alpha*.89f);
            quad(m,v,back,B,A,back,rock,alpha*.93f);
            if(j%2==0)beam(m,v,apex,A,.027,hot,alpha*.82f);
        }
    }

    /** X world seam: two actual positioned spatial apertures and a narrow cut running between them. */
    private static void seam(Matrix4fc m,VertexConsumer v,Vec3 origin,Vec3 direction,double length,double f,float alpha){
        Vec3 d=direction.normalize();Plane plane=facing(d);
        Vec3 end=origin.add(d.scale(length));
        double width=(.32+.85*Math.sin(f*Math.PI))*(1-f*.65);
        aperture(m,v,origin,d,1.48,f,alpha*.92f);
        // Serrated 3D fracture along the actual teleport trajectory. Bounded 24 segments.
        Vec3 prev=origin,lower=origin;
        for(int i=1;i<=24;i++){
            double t=i/24.0,wave=Math.sin(t*Math.PI);
            Vec3 top=origin.add(d.scale(length*t)).add(plane.u.scale(Math.sin(i*2.4)*width*.38*wave))
                    .add(plane.v.scale(width*.67*wave));
            Vec3 bot=origin.add(d.scale(length*t)).add(plane.u.scale(Math.cos(i*2.3)*width*.43*wave))
                    .add(plane.v.scale(-width*.72*wave));
            quad(m,v,prev,top,bot,lower,VOID,alpha*.78f);
            beam(m,v,prev,top,.065,RIM,alpha);beam(m,v,lower,bot,.040,ICE,alpha*.85f);
            prev=top;lower=bot;
        }
    }

    private static void aperture(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 direction,double size,double f,float alpha){
        Plane q=facing(direction);
        double width=size*(.25+.75*Math.sin(Math.PI*Math.min(.9,f+.14)))*(1-f*.44);
        double height=size;
        Vec3 top=c.add(q.v.scale(height)),bot=c.subtract(q.v.scale(height));
        Vec3 prevL=top,prevR=top;
        for(int j=1;j<=12;j++){
            double t=j/12.0,span=Math.sin(t*Math.PI)*width;
            Vec3 axis=top.lerp(bot,t);
            Vec3 left=axis.add(q.u.scale(-span*(.82+.18*Math.sin(j*4.2))));
            Vec3 right=axis.add(q.u.scale(span*(.80+.20*Math.cos(j*3.6))));
            quad(m,v,prevL,prevR,right,left,VOID,alpha*.88f);
            beam(m,v,prevL,left,.065,RIM,alpha);beam(m,v,prevR,right,.052,ICE,alpha*.90f);
            prevL=left;prevR=right;
        }
    }

    private static void flare(Matrix4fc m,VertexConsumer v,Vec3 c,double s,int color,float a){
        for(Vec3 d:new Vec3[]{new Vec3(1,0,0),new Vec3(0,1,0),new Vec3(0,0,1)}){
            Vec3 tip=c.add(d.scale(s)),back=c.subtract(d.scale(s));
            beam(m,v,c,tip,Math.max(.012,s*.016),color,a);
            beam(m,v,c,back,Math.max(.012,s*.016),color,a);
        }
    }
    private static void sphere(Matrix4fc m,VertexConsumer v,Vec3 c,double r,int color,float alpha,int slices,int bands){
        if(r<.02)return;
        for(int j=0;j<bands;j++){
            double a=-Math.PI/2+j*Math.PI/bands,b=-Math.PI/2+(j+1)*Math.PI/bands;
            for(int i=0;i<slices;i++){
                double t=i*TAU/slices,u=(i+1)*TAU/slices;
                quad(m,v,spherical(c,r,a,t),spherical(c,r,a,u),spherical(c,r,b,u),spherical(c,r,b,t),color,alpha);
            }
        }
    }
    private static Vec3 spherical(Vec3 c,double r,double latitude,double azimuth){
        double h=r*Math.cos(latitude);return c.add(h*Math.cos(azimuth),r*Math.sin(latitude),h*Math.sin(azimuth));
    }
    private static void diamond(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double h,int col,float a){
        Vec3 top=c.add(0,h,0),bottom=c.add(0,-h,0);
        for(int j=0;j<6;j++){
            Vec3 x=c.add(GROUND.point(j*TAU/6,r,0)),y=c.add(GROUND.point((j+1)*TAU/6,r,0));
            quad(m,v,top,x,y,top,col,a);quad(m,v,bottom,y,x,bottom,col,a*.75f);
        }
    }
    private static Plane facing(Vec3 d){
        Vec3 n=d.normalize();if(n.lengthSqr()<.01)n=new Vec3(0,0,1);
        Vec3 u=n.cross(Math.abs(n.y)>.93?new Vec3(0,0,1):new Vec3(0,1,0)).normalize();
        return new Plane(u,n.cross(u).normalize(),n);
    }
    private static Plane tilted(double a,double tilt){
        Vec3 u=new Vec3(Math.cos(a),0,Math.sin(a));
        Vec3 v=new Vec3(-Math.sin(a)*Math.cos(tilt),Math.sin(tilt),Math.cos(a)*Math.cos(tilt));
        return new Plane(u,v,u.cross(v).normalize());
    }
    private static void arc(Matrix4fc m,VertexConsumer v,Vec3 c,Plane p,double radius,double start,double span,double y,double w,int col,float a,int count){
        Vec3 prev=c.add(p.point(start,radius,y));
        for(int i=1;i<=count;i++){Vec3 next=c.add(p.point(start+span*i/count,radius,y));beam(m,v,prev,next,w,col,a);prev=next;}
    }
    private static void beam(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double w,int col,float alpha){
        Vec3 dir=b.subtract(a);if(dir.lengthSqr()<1e-8)return;
        Plane p=facing(dir);Vec3 u=p.u.scale(w),q=p.v.scale(w);
        quad(m,v,a.add(u),a.subtract(u),b.subtract(u),b.add(u),col,alpha);
        quad(m,v,a.add(q),a.subtract(q),b.subtract(q),b.add(q),col,alpha);
    }
    private static void quad(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int col,float alpha){
        float r=((col>>16)&255)/255f,g=((col>>8)&255)/255f,blue=(col&255)/255f;
        vertex(m,v,a,r,g,blue,alpha);vertex(m,v,b,r,g,blue,alpha);vertex(m,v,c,r,g,blue,alpha);vertex(m,v,d,r,g,blue,alpha);
    }
    private static void vertex(Matrix4fc m,VertexConsumer v,Vec3 p,float r,float g,float b,float alpha){v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(r,g,b,alpha);}
}
