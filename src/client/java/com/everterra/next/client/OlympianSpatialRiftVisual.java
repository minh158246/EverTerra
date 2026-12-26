package com.everterra.next.client;

import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** Original spatial tear: the world-facing aperture has a real irregular
 * 3D surface, a moving cosmic interior, folded glowing edges and branching arcs.
 * No captured scene, screen decal, billboard, or flat expanding magic circle. */
public final class OlympianSpatialRiftVisual {
    public static final Identifier COSMOS=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/rift_cosmos.png");
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final int N=112;
    private static long meshFrames,textureFrames;
    public static long meshFrames(){return meshFrames;}
    public static long textureFrames(){return textureFrames;}
    private record Shape(Vec3 c,Vec3 u,Vec3 v,Vec3 n,double length,double height,double open,double age,double f){}
    private OlympianSpatialRiftVisual(){}
    private static double smooth(double t){t=Math.clamp(t,0,1);return t*t*(3-2*t);}
    private static double hash(int a,int b){double x=Math.sin(a*73.124+b*127.273+17.391)*43758.5453;return x-Math.floor(x);}
    private static Vec3 flat(Vec3 d){Vec3 f=new Vec3(d.x,0,d.z);return f.lengthSqr()<.001?new Vec3(0,0,1):f.normalize();}
    private static Shape shape(OlympianSpellVisualPayload p,double age,Vec3 c){
        double f=age/p.duration(),r=p.radius();boolean exit=p.style()==22,sky=p.style()==33;
        if(sky){
            Vec3 n=p.direction().normalize();
            Vec3 tangent=new Vec3(n.x,0,n.z);if(tangent.lengthSqr()<.01)tangent=new Vec3(.8,0,.6);
            if(Math.abs(n.y)>.78)n=n.add(tangent.normalize().scale(.52)).normalize();
            Vec3 u=UP.cross(n).normalize();if(u.lengthSqr()<.01)u=new Vec3(1,0,0);
            Vec3 v=n.cross(u).normalize();
            double open=smooth(age/7)*(1-smooth((f-.70)/.30));
            return new Shape(c,u,v,n,r*1.38,r*.64,open,age,f);
        }
        Vec3 normal=flat(p.direction()),side=UP.cross(normal).normalize();
        double tilt=exit?.12:-.12;
        Vec3 axis=exit?UP.scale(Math.cos(tilt)).add(side.scale(Math.sin(tilt))):side.scale(Math.cos(tilt)).add(UP.scale(Math.sin(tilt)));
        Vec3 cross=exit?side.scale(Math.cos(tilt)).subtract(UP.scale(Math.sin(tilt))):UP.scale(Math.cos(tilt)).subtract(side.scale(Math.sin(tilt)));
        Vec3 n=axis.cross(cross).normalize();
        double open=smooth(age/(exit?5:10.0))*(1-smooth((f-(exit?.62:.72))/(exit?.38:.28)));
        return new Shape(c.add(0,exit?1.35:Math.max(1.65,r*.44),0),axis,cross,n,exit?2.35:r*1.45,exit?.86:r*.54,open,age,f);
    }
    private static double envelope(double t){return Math.pow(Math.max(0,Math.sin(Math.PI*t)),.57);}
    private static Vec3 point(Shape s,double t,double row,double outward,double depth){
        double q=t*2-1,env=envelope(t),time=s.age;
        // The boundary propagates irregularly; deterministic multi-scale breaks keep the edges coherent from frame to frame.
        double center=s.height*(.22*Math.sin(q*3.2+.45)+.13*Math.sin(q*9.7+.6)+.035*Math.sin(q*21.3+time*.12))*env;
        double serrated=.76+.17*Math.sin(q*12.5+row*1.9)+.075*Math.sin(q*34.9-row*.8)+.045*Math.sin(q*62.1+time*.22);
        double half=s.height*env*Math.max(.07,s.open)*serrated;
        double z=s.height*.12*Math.sin(q*7+row*2+time*.10)*env*s.open+depth;
        return s.c.add(s.u.scale(q*s.length*(.70+.30*s.open))).add(s.v.scale(center+half*row+outward*env)).add(s.n.scale(z));
    }
    private static float opacity(OlympianSpellVisualPayload p,double age){
        double f=age/p.duration();return (float)Math.clamp(Math.min(.5+age*.2,(1-f)*6),0,1);
    }
    public static void drawTextured(PoseStack.Pose pose,VertexConsumer out,OlympianSpellVisualPayload p,double age,Vec3 c){
        Shape s=shape(p,age,c); if(s.open<.01||age>=p.duration())return;
        textureFrames++;
        float alpha=opacity(p,age);int segments=p.style()==33?56:N;
        for(int sign:new int[]{1,-1}){
            for(int i=0;i<segments;i++){
                double a=i/(double)segments,b=(i+1)/(double)segments;
                for(int j=0;j<5;j++){
                    double y0=-1+2*j/5.0,y1=-1+2*(j+1)/5.0;
                    Vec3 A=point(s,a,y0,0,.045*sign),B=point(s,b,y0,0,.045*sign),C=point(s,b,y1,0,.045*sign),D=point(s,a,y1,0,.045*sign);
                    Vec3 normal=B.subtract(A).cross(D.subtract(A)).normalize();if(normal.lengthSqr()<.001)normal=s.n;normal=normal.scale(sign);
                    float ua=(float)(.06+.88*a+.025*Math.sin(s.age*.07+y0*2)),ub=(float)(.06+.88*b+.025*Math.sin(s.age*.07+y1*2));
                    float va=(float)(.10+.40*(y0+1)+.035*Math.sin(a*7+s.age*.075)),vb=(float)(.10+.40*(y1+1)+.035*Math.sin(b*7+s.age*.075));
                    int color=(Math.round(alpha*255)<<24)|0xf3f2ff;
                    if(sign==1){tex(pose,out,A,ua,va,normal,color);tex(pose,out,B,ub,va,normal,color);tex(pose,out,C,ub,vb,normal,color);tex(pose,out,D,ua,vb,normal,color);}
                    else{tex(pose,out,D,ua,vb,normal,color);tex(pose,out,C,ub,vb,normal,color);tex(pose,out,B,ub,va,normal,color);tex(pose,out,A,ua,va,normal,color);}
                }
            }
        }
    }
    public static void draw(Matrix4fc m,VertexConsumer out,OlympianSpellVisualPayload p,double age,Vec3 c,float alpha){
        Shape s=shape(p,age,c);if(s.open<.01||alpha<.01)return;meshFrames++;
        double w=Math.clamp(s.height*.15,.10,.49)*(.38+.62*s.open);int segments=p.style()==33?56:N;
        // A broad soft indigo sheath, bright uneven blue plasma, and narrow white-hot torn edge.
        for(int sign:new int[]{1,-1}){
            for(int i=0;i<segments;i++){
                double a=i/(double)segments,b=(i+1)/(double)segments;
                double wa=w*(.53+.67*hash(i/2,sign+2)+.17*Math.sin(age*.45+i*.29));
                double wb=w*(.53+.67*hash((i+1)/2,sign+2)+.17*Math.sin(age*.45+(i+1)*.29));
                float brightA=(float)(.72+.28*Math.sin(i*1.73+age*.46)*Math.sin(i*1.73+age*.46));
                float brightB=(float)(.72+.28*Math.sin((i+1)*1.73+age*.46)*Math.sin((i+1)*1.73+age*.46));
                for(int face:new int[]{-1,1}){
                    double d=.09*face;
                    Vec3 A=point(s,a,sign,0,d), B=point(s,b,sign,0,d);
                    Vec3 bloomA=point(s,a,sign,wa*4.8*sign,d*.65),bloomB=point(s,b,sign,wb*4.8*sign,d*.65);
                    Vec3 midA=point(s,a,sign,wa*1.9*sign,d),midB=point(s,b,sign,wb*1.9*sign,d);
                    gradient(m,out,midA,midB,bloomB,bloomA,0x4d74f6,0x6c8fff,alpha*.37f,0);
                    gradient(m,out,A,B,midB,midA,0xb1c5ff,0x516ef7,alpha*.8f,alpha*.22f);
                    Vec3 inA=point(s,a,sign,-wa*.55*sign,d),inB=point(s,b,sign,-wb*.55*sign,d);
                    Vec3 hotA=point(s,a,sign,wa*.58*sign,d),hotB=point(s,b,sign,wb*.58*sign,d);
                    vertex(m,out,inA,0xd1ddff,alpha*.32f);vertex(m,out,inB,0xd1ddff,alpha*.32f);
                    vertex(m,out,B,0xfff8ff,alpha*brightB);vertex(m,out,A,0xfff8ff,alpha*brightA);
                    vertex(m,out,A,0xffffff,alpha*brightA);vertex(m,out,B,0xffffff,alpha*brightB);
                    vertex(m,out,hotB,0x96baff,alpha*.54f);vertex(m,out,hotA,0x96baff,alpha*.54f);
                }
            }
        }
        // Forks originate on the torn boundary and follow a coherent kinked three-dimensional lightning path.
        int forks=p.style()==22||p.style()==33?7:13,phase=(int)Math.floor(age/3);
        for(int i=0;i<forks;i++){
            int sign=i%2==0?1:-1;
            double t=.075+.85*((i+.24*hash(i,4))/forks);
            if(hash(i,phase/2)<.16||s.open<.18)continue;
            Vec3 start=point(s,t,sign,w*.32*sign,.08);
            double length=(p.style()==22?.55:s.height)*(.78+.93*hash(i,phase+6))*s.open;
            Vec3 dir=s.v.scale(sign).add(s.u.scale((hash(i,phase+13)-.5)*1.2)).add(s.n.scale((hash(i,phase+31)-.5)*.8)).normalize();
            Vec3 prev=start;
            float light=alpha*(.65f+.35f*(float)hash(i,phase));
            for(int j=1;j<=7;j++){
                double q=j/7.0;
                Vec3 next=start.add(dir.scale(length*q)).add(s.u.scale((hash(i+j*3,phase)-.5)*length*.18*Math.sin(Math.PI*q))).add(s.n.scale((hash(i*7,j+phase)-.5)*length*.12));
                double width=Math.max(.012,w*.18*(1-q*.85));
                beam(m,out,prev,next,width*2.6,0x537fff,light*.46f);
                beam(m,out,prev,next,width,0xeaf4ff,light*(1-(float)q*.52f));
                if(j==3||j==5){
                    Vec3 branch=next.add(dir.scale(length*.19)).add(s.u.scale((hash(i,j)-.5)*length*.43));
                    beam(m,out,next,branch,width*.62,0xb0d6ff,light*.71f);
                }
                prev=next;
            }
        }
        // Only a few solid torn fragments peel away, carrying the same cold plasma on their edge.
        for(int j=0;j<(p.style()==22||p.style()==33?4:9);j++){
            double t=.10+.80*hash(j,22),side=j%2==0?-1:1;
            double q=Math.clamp((s.f-.12-hash(j,43)*.20)/.70,0,1);
            if(q<=0||q>=1)continue;
            double size=(.08+.13*hash(j,9))*s.height*(1-.3*q);
            Vec3 at=point(s,t,side,w*.8*side,.0).add(s.v.scale(side*s.height*q*.52)).add(s.n.scale((hash(j,51)-.5)*s.height*q*.50));
            Vec3 u=s.u.scale(size*Math.cos(q*3+j)).add(s.n.scale(size*Math.sin(q*3+j))),v=s.v.scale(size*.73);
            Vec3 A=at.add(u),B=at.add(v),C=at.subtract(u.scale(.78)),D=at.subtract(v.scale(.6));
            quad(m,out,A,B,C,D,0x10092f,alpha*(float)(1-q)*.9f);
            beam(m,out,A,B,.018,0xdce9ff,alpha*(float)(1-q));
            beam(m,out,B,C,.014,0x7a9aff,alpha*(float)(1-q));
        }
    }
    private static void gradient(Matrix4fc m,VertexConsumer v,Vec3 A,Vec3 B,Vec3 C,Vec3 D,int col0,int col1,float a0,float a1){
        vertex(m,v,A,col0,a0);vertex(m,v,B,col0,a0);vertex(m,v,C,col1,a1);vertex(m,v,D,col1,a1);
        vertex(m,v,D,col1,a1);vertex(m,v,C,col1,a1);vertex(m,v,B,col0,a0);vertex(m,v,A,col0,a0);
    }
    private static void quad(Matrix4fc m,VertexConsumer v,Vec3 A,Vec3 B,Vec3 C,Vec3 D,int col,float a){
        gradient(m,v,A,B,C,D,col,col,a,a);
    }
    private static void beam(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double width,int color,float alpha){
        Vec3 d=b.subtract(a);if(d.lengthSqr()<.000001||alpha<=0)return;
        Vec3 n=d.normalize(),u=n.cross(Math.abs(n.y)>.9?new Vec3(1,0,0):UP).normalize().scale(width),w=n.cross(u).normalize().scale(width);
        quad(m,v,a.add(u),a.subtract(u),b.subtract(u),b.add(u),color,alpha);
        quad(m,v,a.add(w),a.subtract(w),b.subtract(w),b.add(w),color,alpha);
    }
    private static void vertex(Matrix4fc m,VertexConsumer v,Vec3 p,int color,float a){
        v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(((color>>16)&255)/255f,((color>>8)&255)/255f,(color&255)/255f,Math.clamp(a,0,1));
    }
    private static void tex(PoseStack.Pose pose,VertexConsumer v,Vec3 p,float u,float w,Vec3 n,int color){
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(color).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }
}
