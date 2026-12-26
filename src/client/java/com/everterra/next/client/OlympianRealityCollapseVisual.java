package com.everterra.next.client;

import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/**
 * Primordial Disorder: torn spatial cells, individually shearing thick fractures,
 * positional shutters and fractured matter. The ground frame never expands.
 */
public final class OlympianRealityCollapseVisual {
    public static final Identifier TORN_SPACE=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/torn_space.png");
    private static long textureFrames;
    public static long textureFrames(){return textureFrames;}
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final int VOID=0x100b29, MIDNIGHT=0x301557, INDIGO=0x392a72,
            MAGENTA=0xc64dff, PINK=0xffa6ee, CYAN=0x77d9ff, WHITE=0xfbe8ff;
    // Horizontal position along forward/side, height, face width, height, and yaw.
    // Uneven sizes, rotated planes and gaps keep the volume open from every angle.
    private static final double[][] PLATES={
            {-.66,-.30,1.92,2.50,3.85,-.82},
            { .54,-.48,2.27,2.65,3.15, .62},
            {-.18, .72,2.20,2.48,3.72,1.38},
            { .32, .11,4.55,2.98,2.55,-.28},
            { .57, .55,1.18,2.25,3.38,-1.23},
            {-.57, .38,3.20,1.93,2.74, .29},
            { .03,-.13,7.25,2.42,2.11,1.01}
    };
    private static final double[][] OUTLINE={
            {-.83, .96},{ .38,1.13},{ .74,.69},{ .91,-.08},
            { .49,-1.04},{-.59,-.83},{-.98,-.16},{-1.02,.51}
    };
    private record Frame(Vec3 c,Vec3 u,Vec3 v,Vec3 n,double w,double h) {
        Vec3 p(double x,double y,double z){return c.add(u.scale(x*w)).add(v.scale(y*h)).add(n.scale(z));}
    }
    private OlympianRealityCollapseVisual(){}

    public static void draw(Matrix4fc m,VertexConsumer v,OlympianSpellVisualPayload payload,double age,Vec3 center,float alpha){
        if(alpha<=.001f)return;
        Vec3 dir=flat(payload.direction()),side=UP.cross(dir).normalize();
        double r=payload.radius();
        switch(payload.style()){
            case 28 -> domain(m,v,center,dir,side,r,age,alpha);
            case 29 -> transposition(m,v,center,payload.direction(),r,age,payload.duration(),alpha);
            case 30 -> shatter(m,v,center,dir,side,r,age,payload.duration(),alpha);
            default -> {}
        }
    }
    private static Vec3 flat(Vec3 d){Vec3 f=new Vec3(d.x,0,d.z);return f.lengthSqr()<.0001?new Vec3(0,0,1):f.normalize();}
    private static double fit(double t){return Math.clamp(t,0,1);}
    private static double smooth(double t){t=fit(t);return t*t*(3-2*t);}
    private static double pulse(double age,double at,double width){return Math.max(0,1-Math.abs(age-at)/width);}
    private static double hash(int a,int b){double x=Math.sin(a*73.124+b*127.273+17.391)*43758.5453;return x-Math.floor(x);}
    private static int bright(int index){return index%3==1?CYAN:index%3==2?PINK:MAGENTA;}

    private static Frame frame(Vec3 c,Vec3 d,Vec3 s,double radius,double age,int i){
        double[] q=PLATES[i];double scale=radius/10.5;
        double k1=smooth((age-31)/9),k2=smooth((age-67)/9);
        // A cell is torn away from its own fixed location, never from a common point.
        double sign=i%2==0?1:-1,drift=(k1-k2)*sign,
                kick=pulse(age,36,6)-pulse(age,72,6);
        Vec3 point=c.add(d.scale(q[0]*radius+drift*.95*scale))
                .add(s.scale(q[1]*radius+sign*k2*.8*scale))
                .add(0,(q[2]+.17*Math.sin(age*.15+i*1.7)+kick*sign*.42)*scale,0);
        double opening=smooth((age-1-i*.8)/13);
        // Open on a hinged axis, then discontinuously shear at the matching server events.
        double yaw=q[5]+sign*(1-opening)*1.22 + drift*.45 + kick*.76;
        Vec3 u=s.scale(Math.cos(yaw)).add(d.scale(Math.sin(yaw))).normalize();
        Vec3 normal=u.cross(UP).normalize();
        double tilt=sign*.15+.15*Math.sin(age*.07+i)+kick*.34;
        Vec3 vv=UP.scale(Math.cos(tilt)).add(normal.scale(Math.sin(tilt))).normalize();
        Vec3 n=u.cross(vv).normalize();
        return new Frame(point,u,vv,n,q[3]*scale*(.28+.72*opening)*.74,q[4]*scale*.66);
    }

    private static void domain(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 s,double r,double age,float a){
        double flare=Math.max(pulse(age,36,8),pulse(age,72,8));
        float activation=(float)(.35+.65*smooth(age/13));
        float strain=(float)(.4+.6*smooth((age-83)/18));
        // A few diagonal tears at fixed world-space locations. They split along
        // their own jagged lines instead of drawing a circular perimeter.
        for(int k=0;k<5;k++){
            double from=-.78+k*.29, to=.62-k*.19;
            Vec3 a0=c.add(d.scale(from*r)).add(s.scale((k%2==0?-.76:.65)*r)).add(0,-.62,0);
            Vec3 a1=c.add(d.scale(to*r)).add(s.scale((k%2==0?.67:-.75)*r)).add(0,-.48,0);
            Vec3 previous=a0;
            for(int j=1;j<=9;j++){
                double t=j/9d;
                Vec3 next=a0.lerp(a1,t).add(d.scale((hash(k,j)-.5)*.94)).add(0,(hash(j,k)-.5)*.17,0);
                float light=a*activation*(.40f+(float)flare*.5f);
                beam(m,v,previous,next,.085,VOID,light*.86f);
                beam(m,v,previous.add(0,.025,0),next.add(0,.025,0),.027,bright(k),light);
                if(j%3==0&&j<8){
                    Vec3 spur=next.add(s.scale((j%2==0?1:-1)*(.6+hash(j,k)))).add(d.scale(.8)).add(0,.14,0);
                    beam(m,v,next,spur,.018,PINK,light*.65f);
                }
                previous=next;
            }
        }
        for(int i=0;i<PLATES.length;i++){
            Frame p=frame(c,d,s,r,age,i);
            float localAlpha=a*activation;
            plate(m,v,p,i,age,localAlpha,(float)flare,strain);
        }
        // Crooked bridge segments connect neighboring cells as they slip out of register.
        int[][] pairs={{0,5},{1,3},{2,4},{3,6}};
        for(int i=0;i<pairs.length;i++){
            Frame x=frame(c,d,s,r,age,pairs[i][0]),y=frame(c,d,s,r,age,pairs[i][1]);
            Vec3 from=x.p(.46,-.21,.05),to=y.p(-.42,.36,-.03),prev=from;
            for(int j=1;j<=5;j++){
                double t=j/5d,zig=(j%2==0?-1:1)*.44*Math.sin(Math.PI*t);
                Vec3 next=from.lerp(to,t).add(s.scale(zig)).add(0,.32*Math.sin(t*Math.PI),0);
                float light=a*(float)(.18+.7*flare)*activation;
                beam(m,v,prev,next,.043,INDIGO,light*.90f);
                beam(m,v,prev,next,.014,bright(i),light);
                prev=next;
            }
        }
    }

    /** Irregular polygons reveal a textured deep-space interior on both faces.
     * The exact server-timed plate transforms and outline are reused, not a floating decal. */
    public static void drawTextured(PoseStack.Pose pose,VertexConsumer v,OlympianSpellVisualPayload payload,double age,Vec3 c){
        if(payload.style()!=28||age>=payload.duration())return;
        textureFrames++;
        Vec3 d=flat(payload.direction()),side=UP.cross(d).normalize();
        float a=(float)(Math.clamp(age/7.0,0,1)*Math.clamp((payload.duration()-age)/8.0,0,1));
        for(int i=0;i<PLATES.length;i++){
            Frame f=frame(c,d,side,payload.radius(),age,i);
            for(int face=0;face<2;face++){
                double depth=face==0?.085:-.145;
                Vec3 normal=face==0?f.n:f.n.scale(-1);
                Vec3 core=f.p(-.12,.06,depth);
                float cu=.5f-.12f*.39f,cv=.5f-.06f*.39f;
                for(int j=0;j<OUTLINE.length;j++){
                    int k=(j+1)%OUTLINE.length;
                    double x0=OUTLINE[j][0]+(hash(i,j)-.5)*.18,y0=OUTLINE[j][1]+(hash(j,i+1)-.5)*.18;
                    double x1=OUTLINE[k][0]+(hash(i,k)-.5)*.18,y1=OUTLINE[k][1]+(hash(k,i+1)-.5)*.18;
                    Vec3 u=f.p(x0*.9,y0*.9,depth),w=f.p(x1*.9,y1*.9,depth);
                    // Slightly inset surfaces leave the bright irregular fractured edge unobscured.
                    float u0=(float)(.5+x0*.35),v0=(float)(.5-y0*.35),u1=(float)(.5+x1*.35),v1=(float)(.5-y1*.35);
                    int tint=i%3==0?0xf4d9ff:i%3==1?0xd7eeff:0xffdfff;
                    int color=(Math.round(a*.98f*255)<<24)|tint;
                    tex(pose,v,core,cu,cv,normal,color);tex(pose,v,u,u0,v0,normal,color);tex(pose,v,w,u1,v1,normal,color);tex(pose,v,w,u1,v1,normal,color);
                    tex(pose,v,w,u1,v1,normal.scale(-1),color);tex(pose,v,u,u0,v0,normal.scale(-1),color);tex(pose,v,core,cu,cv,normal.scale(-1),color);tex(pose,v,core,cu,cv,normal.scale(-1),color);
                }
            }
        }
    }
    private static void tex(PoseStack.Pose pose,VertexConsumer v,Vec3 p,float u,float w,Vec3 n,int color){
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(color).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }

    private static void plate(Matrix4fc m,VertexConsumer v,Frame f,int index,double age,float a,float flare,float strain){
        Vec3[] edge=new Vec3[OUTLINE.length],back=new Vec3[OUTLINE.length];
        for(int i=0;i<edge.length;i++){
            double x=OUTLINE[i][0]+(hash(index,i)-.5)*.18;
            double y=OUTLINE[i][1]+(hash(i,index+1)-.5)*.18;
            edge[i]=f.p(x,y,.034);back[i]=f.p(x,y,-.11);
        }
        // Irregular angled fragments have a dark starfield face, colored inner
        // facets, and thickness visible against the sky. No flat billboard.
        Vec3 core=f.p(-.12,.06,.041),coreBack=f.p(-.12,.06,-.112);
        for(int j=0;j<edge.length;j++){
            int n=(j+1)%edge.length;
            int col=j%3==0?MIDNIGHT:j%3==1?VOID:INDIGO;
            triangle(m,v,core,edge[j],edge[n],col,a*.86f);
            triangle(m,v,coreBack,back[n],back[j],col,a*.77f);
            quad(m,v,edge[j],back[j],back[n],edge[n],j%2==0?MIDNIGHT:MAGENTA,a*.86f);
            Vec3 borderA=core.lerp(edge[j],.83),borderB=core.lerp(edge[n],.83);
            // Thin glassy fragments immediately inside the exposed edge.
            quad(m,v,borderA,edge[j],edge[n],borderB,bright(index+j),a*(.30f+flare*.34f));
            if(j%2==0||flare>.4f){
                beam(m,v,edge[j],edge[n],.075,MIDNIGHT,a*.96f);
                beam(m,v,edge[j],edge[n],.034,bright(index+j),a*(.79f+flare*.18f));
                beam(m,v,edge[j],edge[n],.011,WHITE,a*.86f);
            }
        }
        // Fault lines inside each piece and offset replicas of the same crack.
        Vec3[] crack={f.p(-.81,-.54,.067),f.p(-.38,-.23,.067),f.p(-.48,.12,.067),
                f.p(.12,.29,.067),f.p(.31,.66,.067),f.p(.75,.82,.067)};
        for(int j=1;j<crack.length;j++){
            Vec3 a0=crack[j-1],b0=crack[j];
            beam(m,v,a0,b0,.056,VOID,a*.90f);
            beam(m,v,a0,b0,.022,index%2==0?MAGENTA:CYAN,a*(.50f+.46f*flare));
            Vec3 twin=a0.add(f.u.scale(.06)).add(f.v.scale(-.035));
            beam(m,v,twin,b0.add(f.u.scale(.06)),.012,PINK,a*.41f);
            if(j%2==0){
                Vec3 fork=b0.add(f.u.scale(.35)).add(f.v.scale(-.40));
                beam(m,v,b0,fork,.015,bright(index+j),a*.65f*strain);
            }
        }
        // Sparse constellations on the interior surface, not a separate orbit/circle.
        for(int j=0;j<31;j++){
            int k=j%edge.length;
            double u=.15+.53*hash(index+7,j+3),w=.06+.27*hash(j+19,index+11);
            Vec3 point=core.scale(1-u-w).add(edge[k].scale(u)).add(edge[(k+1)%edge.length].scale(w)).add(f.n.scale(.012));
            double size=.012+hash(j,index)*.025;
            float light=a*(float)(.34+.32*Math.pow(Math.sin(age*.12+j),2));
            quad(m,v,point.subtract(f.u.scale(size)),point.add(f.v.scale(size)),
                    point.add(f.u.scale(size)),point.subtract(f.v.scale(size)),j%7==0?CYAN:WHITE,light);
        }
    }

    private static void transposition(Matrix4fc m,VertexConsumer v,Vec3 origin,Vec3 direction,double length,double age,double duration,float a){
        // Coordinate rewrite: rectangular spatial shutters snap open, but neither
        // a teleport tunnel nor a radial ring grows from the origin.
        Vec3 axis=direction.normalize();
        if(axis.lengthSqr()<.001)axis=new Vec3(0,0,1);
        Vec3 side=UP.cross(axis).normalize();if(side.lengthSqr()<.001)side=new Vec3(1,0,0);
        double f=fit(age/duration), snap=Math.max(.06,1-.76*smooth((age-5)/11));
        for(int i=0;i<5;i++){
            double t=i/4d;
            Vec3 c=origin.add(axis.scale(length*t)).add(0,(i%2==0?.17:-.17),0);
            double width=(.44+.19*hash(i,1))*snap,height=1.35+.12*hash(i,2);
            Vec3 u=side.scale(width),h=UP.scale(height);
            Vec3 p0=c.subtract(u).subtract(h),p1=c.add(u).subtract(h.scale(.88)),
                    p2=c.add(u.scale(.62)).add(h),p3=c.subtract(u.scale(.88)).add(h.scale(.77));
            float light=a*(i==0||i==4?1f:.65f)*(float)(.85-.20*f);
            quad(m,v,p0,p1,p2,p3,VOID,light*.72f);
            beam(m,v,p0,p3,.049,MAGENTA,light);beam(m,v,p1,p2,.044,CYAN,light);
            beam(m,v,p3,p2,.020,WHITE,light);
            Vec3 kink=c.add(side.scale(.17*hash(i,8))).add(0,.15,0);
            beam(m,v,p0,kink,.020,PINK,light*.7f);beam(m,v,kink,p2,.020,PINK,light*.7f);
        }
    }

    private static void shatter(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 s,double r,double age,double lifetime,float a){
        double f=fit(age/lifetime);
        for(int i=0;i<PLATES.length;i++){
            Frame source=frame(c,d,s,r,103,i);
            // Each plate breaks into fragments at its existing location. Individual
            // chunks spin and drop vertically as ordinary space reasserts itself.
            for(int j=0;j<6;j++){
                double u=(hash(i,j)-.5)*1.65, y=(hash(j,i+4)-.5)*1.52;
                double life=.59+hash(i+19,j)*.41;
                if(f>=life)continue;
                double t=f/life,fall=3.2*t*t;
                Vec3 pos=source.p(u,y,0).add(s.scale((hash(i+2,j)-.5)*1.7*t))
                        .add(d.scale((hash(j,i+5)-.5)*1.5*t)).add(0,.46*Math.sin(t*Math.PI)-fall,0);
                double angle=hash(j,i)*Math.PI + t*(2.8+hash(i,j)*3.2);
                Vec3 right=source.u.scale(Math.cos(angle)).add(source.n.scale(Math.sin(angle))).normalize();
                Vec3 up=source.v.scale(Math.cos(t*2.7)).add(source.n.scale(Math.sin(t*2.7))).normalize();
                double size=(.24+.34*hash(i,j+12))*(1-.35*t);
                chunk(m,v,pos,right,up,size,bright(i+j),a*(float)Math.min(1,(1-t)*4));
            }
        }
    }
    private static void chunk(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 u,Vec3 w,double s,int color,float a){
        Vec3 n=u.cross(w).normalize();if(n.lengthSqr()<.001)n=UP;
        Vec3 a0=c.add(u.scale(s*.92)).subtract(w.scale(s*.47));
        Vec3 b0=c.add(w.scale(s*.95));
        Vec3 c0=c.subtract(u.scale(s*.67)).subtract(w.scale(s*.75));
        Vec3 a1=a0.subtract(n.scale(s*.29)),b1=b0.subtract(n.scale(s*.29)),c1=c0.subtract(n.scale(s*.29));
        triangle(m,v,a0,b0,c0,MIDNIGHT,a);triangle(m,v,a1,c1,b1,VOID,a);
        quad(m,v,a0,a1,b1,b0,color,a*.84f);quad(m,v,b0,b1,c1,c0,INDIGO,a*.90f);quad(m,v,c0,c1,a1,a0,MAGENTA,a*.77f);
        beam(m,v,a0,b0,.019,PINK,a);beam(m,v,b0,c0,.015,color,a*.8f);
    }

    private static void beam(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double w,int color,float alpha){
        Vec3 dir=b.subtract(a);
        if(dir.lengthSqr()<1e-8||alpha<=0)return;
        Vec3 n=dir.normalize();
        Vec3 q=n.cross(Math.abs(n.y)>.92?new Vec3(1,0,0):UP).normalize().scale(w);
        Vec3 t=n.cross(q).normalize().scale(w);
        quad(m,v,a.add(q),a.subtract(q),b.subtract(q),b.add(q),color,alpha);
        quad(m,v,a.add(t),a.subtract(t),b.subtract(t),b.add(t),color,alpha);
    }
    private static void triangle(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,int color,float alpha){
        quad(m,v,a,b,c,c,color,alpha);
    }
    private static void quad(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float alpha){
        float r=((color>>16)&255)/255f,g=((color>>8)&255)/255f,blue=(color&255)/255f,op=Math.clamp(alpha,0f,1f);
        vertex(m,v,a,r,g,blue,op);vertex(m,v,b,r,g,blue,op);vertex(m,v,c,r,g,blue,op);vertex(m,v,d,r,g,blue,op);
    }
    private static void vertex(Matrix4fc m,VertexConsumer v,Vec3 p,float r,float g,float b,float alpha){
        v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(r,g,b,alpha);
    }
}

