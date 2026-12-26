package com.everterra.next.client;

import com.everterra.next.mining.OlympianAstralRupture;
import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** Falling miniature stars are real geometric volumes: rotating photospheres,
 * tapered turbulent plasma wakes, and a brief 3D impact flash. */
public final class OlympianAstralRuptureVisual {
    public static final Identifier STAR_TEXTURE=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/cosmic_photosphere.png");
    private static final double TAU=Math.PI*2;
    private static final Vec3 UP=new Vec3(0,1,0);
    private static long starFrames,textureFrames,impactFrames;
    public static long starFrames(){return starFrames;}
    public static long textureFrames(){return textureFrames;}
    public static long impactFrames(){return impactFrames;}
    private record Plane(Vec3 u,Vec3 v,Vec3 n){
        Vec3 radial(double a,double r){return u.scale(Math.cos(a)*r).add(v.scale(Math.sin(a)*r));}
    }
    private OlympianAstralRuptureVisual(){}
    private static Plane facing(Vec3 d){
        Vec3 n=d.normalize();if(n.lengthSqr()<.001)n=UP;
        Vec3 u=n.cross(Math.abs(n.y)>.90?new Vec3(1,0,0):UP).normalize();
        return new Plane(u,n.cross(u).normalize(),n);
    }
    private static double size(OlympianSpellVisualPayload p,double f){return Math.clamp(.87+p.radius()*.020,.91,1.22)*(.82+.18*Math.min(1,f*8));}
    private static double hash(int n){double v=Math.sin(n*78.229+13.12)*43758.5453;return v-Math.floor(v);}
    private static Vec3 head(OlympianSpellVisualPayload p,double f,Vec3 c){
        return c.add(p.direction().scale(p.radius()*OlympianAstralRupture.progress(f)));
    }
    public static void drawTextured(PoseStack.Pose pose,VertexConsumer out,OlympianSpellVisualPayload p,double age,Vec3 c){
        if(p.style()!=OlympianAstralRupture.STAR||age>p.duration())return;
        textureFrames++;
        double f=Math.clamp(age/p.duration(),0,1),r=size(p,f);
        Vec3 center=head(p,f,c),axis=p.direction().normalize();Plane q=facing(axis);
        double spin=age*.19;
        int slices=28,bands=15;
        for(int i=0;i<bands;i++){
            double a=-Math.PI/2+i*Math.PI/bands,b=-Math.PI/2+(i+1)*Math.PI/bands;
            for(int j=0;j<slices;j++){
                double u=j*TAU/slices,v=(j+1)*TAU/slices;
                Vec3 A=spherePoint(center,q,r,a,u+spin),B=spherePoint(center,q,r,a,v+spin),C=spherePoint(center,q,r,b,v+spin),D=spherePoint(center,q,r,b,u+spin);
                tex(pose,out,A,j/(float)slices,i/(float)bands,A.subtract(center).normalize(),0xfffff9ed);
                tex(pose,out,B,(j+1)/(float)slices,i/(float)bands,B.subtract(center).normalize(),0xfffff9ed);
                tex(pose,out,C,(j+1)/(float)slices,(i+1)/(float)bands,C.subtract(center).normalize(),0xfffff9ed);
                tex(pose,out,D,j/(float)slices,(i+1)/(float)bands,D.subtract(center).normalize(),0xfffff9ed);
            }
        }
    }
    public static void draw(Matrix4fc m,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c,float alpha){
        if(p.style()==OlympianAstralRupture.IMPACT){impactFrames++;impact(m,v,c,p.direction(),p.radius(),age/p.duration(),alpha);return;}
        if(p.style()!=OlympianAstralRupture.STAR||age>p.duration())return;
        starFrames++;
        double f=Math.clamp(age/p.duration(),0,1),r=size(p,f);
        Vec3 head=head(p,f,c);Plane q=facing(p.direction());
        // Three-dimensional photosphere fallback inside the textured shell, not a flat diamond icon.
        sphere(m,v,head,q,r*.92,0xfff1bf,Math.min(1,alpha*1.1f),24,12);
        // Soft, irregular corona folds around the hot star and trails back toward the actual sky tear.
        for(int i=0;i<20;i++){
            double a=i*TAU/20,b=(i+1)*TAU/20;
            double a1=r*(1.08+.12*Math.sin(i*2.4+age*.42)), b1=r*(1.08+.12*Math.sin((i+1)*2.4+age*.42));
            Vec3 A=head.add(q.radial(a,r*.99)),B=head.add(q.radial(b,r*.99));
            Vec3 C=head.add(q.radial(b,b1*1.33)).subtract(q.n.scale(r*.45)),D=head.add(q.radial(a,a1*1.33)).subtract(q.n.scale(r*.45));
            gradient(m,v,A,B,C,D,0xfffff3dc,0xb08dff,alpha*.91f,0);
        }
        // Terminal wake grows naturally as the accelerating star descends.
        double start=Math.max(0,f-.47);
        Vec3 previous=head(p,start,c);double previousWidth=.008;
        for(int i=1;i<=28;i++){
            double t=i/28.0,time=start+(f-start)*t;
            Vec3 node=head(p,time,c);double near=Math.sin(t*Math.PI*.5);
            double width=r*(.09+.95*near)*(.72+.28*Math.sin(age*.46+t*17)*Math.sin(age*.46+t*17))*near;
            for(int k=0;k<12;k++){
                double a=k*TAU/12+age*.10+t*3,b=(k+1)*TAU/12+age*.10+t*3;
                Vec3 A=previous.add(q.radial(a,previousWidth)),B=previous.add(q.radial(b,previousWidth));
                Vec3 C=node.add(q.radial(b+.09,width)),D=node.add(q.radial(a+.09,width));
                float a0=alpha*(float)Math.pow((i-1)/28.0,1.5)*.33f,a1=alpha*(float)Math.pow(t,1.5)*.56f;
                gradient(m,v,A,B,C,D,k%3==0?0x739fff:0x8159df,k%3==0?0xe0ecff:0xf0bdff,a0,a1);
            }
            if(i>=2){
                beam(m,v,previous,node,Math.max(.01,width*.34),0x9bb8ff,alpha*(float)near*.85f);
                beam(m,v,previous,node,Math.max(.008,width*.16),0xfff3df,alpha*(float)near);
                for(int j=0;j<2;j++){
                    double a=t*TAU*1.05+j*Math.PI+age*.23;
                    Vec3 A=previous.add(q.radial(a-.45,previousWidth*.83)),B=node.add(q.radial(a,width*.88));
                    beam(m,v,A,B,.022,j==0?0xe9afff:0xbfd8ff,alpha*(float)near*.85f);
                }
            }
            previous=node;previousWidth=width;
        }
    }
    private static void impact(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 direction,double radius,double f,float a){
        f=Math.clamp(f,0,1);
        double s=Math.max(.02,radius*.24*(1-Math.min(1,f/.37)));
        Plane p=facing(direction);
        if(f<.37){sphere(m,v,c,p,s,0xffedd1,a*.96f,28,12);sphere(m,v,c,p,s*1.34,0xc17bff,a*.31f,24,10);}
        // Luminous 3D stellar fragments flare from actual hit location and curve away.
        for(int j=0;j<16;j++){
            double y=.10+.84*hash(j*17+2),theta=j*2.39996323,hor=Math.sqrt(Math.max(0,1-y*y));
            Vec3 directionOut=new Vec3(Math.cos(theta)*hor,y,Math.sin(theta)*hor);
            double d=radius*(.08+.88*Math.pow(f,.72))*(.67+.46*hash(j+29));
            Vec3 center=c.add(directionOut.scale(d)).add(0,-radius*.11*f*f,0);
            double q=radius*(.07+.07*hash(j+71))*(1-.7*f);
            Plane face=facing(directionOut);
            Vec3 tip=center.add(directionOut.scale(q*1.3)),back=center.subtract(directionOut.scale(q*.7));
            Vec3 L=center.add(face.u.scale(q)),R=center.subtract(face.u.scale(q)),T=center.add(face.v.scale(q*.72));
            quad(m,v,tip,L,T,tip,0xffffd1,a*(float)(1-f*.65));
            quad(m,v,tip,T,R,tip,0xad7bff,a*(float)(1-f*.60));
            quad(m,v,back,R,L,back,0x403277,a*.84f);
            beam(m,v,tip,back.subtract(directionOut.scale(q)),.032,0xbbcfff,a*(float)(1-f));
        }
    }
    private static Vec3 spherePoint(Vec3 c,Plane q,double r,double latitude,double azimuth){
        return c.add(q.radial(azimuth,r*Math.cos(latitude))).add(q.n.scale(r*Math.sin(latitude)));
    }
    private static void sphere(Matrix4fc m,VertexConsumer v,Vec3 c,Plane q,double r,int col,float alpha,int slices,int bands){
        for(int i=0;i<bands;i++){
            double a=-Math.PI/2+i*Math.PI/bands,b=-Math.PI/2+(i+1)*Math.PI/bands;
            for(int j=0;j<slices;j++){double t=j*TAU/slices,u=(j+1)*TAU/slices;quad(m,v,spherePoint(c,q,r,a,t),spherePoint(c,q,r,a,u),spherePoint(c,q,r,b,u),spherePoint(c,q,r,b,t),col,alpha);}
        }
    }
    private static void beam(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double width,int col,float alpha){
        Vec3 d=b.subtract(a);if(d.lengthSqr()<.000001||alpha<=0)return;
        Plane q=facing(d);Vec3 u=q.u.scale(width),w=q.v.scale(width);quad(m,v,a.add(u),a.subtract(u),b.subtract(u),b.add(u),col,alpha);quad(m,v,a.add(w),a.subtract(w),b.subtract(w),b.add(w),col,alpha);
    }
    private static void quad(Matrix4fc m,VertexConsumer v,Vec3 A,Vec3 B,Vec3 C,Vec3 D,int col,float a){gradient(m,v,A,B,C,D,col,col,a,a);}
    private static void gradient(Matrix4fc m,VertexConsumer v,Vec3 A,Vec3 B,Vec3 C,Vec3 D,int c0,int c1,float a0,float a1){
        vertex(m,v,A,c0,a0);vertex(m,v,B,c0,a0);vertex(m,v,C,c1,a1);vertex(m,v,D,c1,a1);
        vertex(m,v,D,c1,a1);vertex(m,v,C,c1,a1);vertex(m,v,B,c0,a0);vertex(m,v,A,c0,a0);
    }
    private static void vertex(Matrix4fc m,VertexConsumer v,Vec3 p,int color,float a){v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(((color>>16)&255)/255f,((color>>8)&255)/255f,(color&255)/255f,Math.clamp(a,0,1));}
    private static void tex(PoseStack.Pose pose,VertexConsumer v,Vec3 p,float u,float w,Vec3 n,int color){v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(color).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);}
}
