package com.everterra.next.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/**
 * Shared mesh language for Apeiron's original model and spell entities.
 * All primitives contain volume: faceted solids, swept tubes, layered tilted orbits
 * and naturally jagged curved rift lips. No flat billboard or screen texture.
 */
final class ApeironGeometry {
    static final double TAU=2*Math.PI, GOLDEN=2.399963229728653;
    static final Vec3 Y=new Vec3(0,1,0), X=new Vec3(1,0,0), Z=new Vec3(0,0,1);
    static final int BLACK=0x0b0912, OBSIDIAN=0x211c30, WHITE=0xfcfaff, GOLD=0xffd18a, MINT=0x79f3dc,
            ICE=0xa5efff, COBALT=0x244bbb, CYAN=0x23cde9, SILVER=0xc5d6eb, INDIGO=0x313075,
            CRIMSON=0xe43151, ORANGE=0xff873f, MAGENTA=0xed5dcb, VIOLET=0x8157ec, ASH=0x859391;
    private ApeironGeometry(){}
    static double sat(double f){return Math.clamp(f,0,1);}
    static double ease(double f){f=sat(f);return f*f*(3-2*f);}
    static double envelope(double f){return Math.sin(Math.PI*sat(f));}
    static double hash(int a,int b){double h=Math.sin(a*12.9898+b*78.233+17.13)*43758.5453;return h-Math.floor(h);}
    static int mix(int a,int b,double t){
        t=sat(t);return ((int)(((a>>16)&255)*(1-t)+((b>>16)&255)*t)<<16)|((int)(((a>>8)&255)*(1-t)+((b>>8)&255)*t)<<8)|(int)((a&255)*(1-t)+(b&255)*t);
    }
    static Vec3 dir(double ang,double y){double r=Math.sqrt(Math.max(0,1-y*y));return new Vec3(Math.cos(ang)*r,y,Math.sin(ang)*r);}
    static Vec3 unit(Vec3 d){return d.lengthSqr()<1e-9?Y:d.normalize();}
    static Vec3 flat(Vec3 d){return new Vec3(d.x,0,d.z).lengthSqr()<1e-9?Z:new Vec3(d.x,0,d.z).normalize();}
    record Plane(Vec3 u,Vec3 v,Vec3 n){
        Vec3 point(double a,double r,double h){return u.scale(Math.cos(a)*r).add(v.scale(Math.sin(a)*r)).add(n.scale(h));}
    }
    static Plane basis(Vec3 axis){
        Vec3 n=unit(axis),u=n.cross(Math.abs(n.y)>.93?X:Y).normalize();return new Plane(u,n.cross(u).normalize(),n);
    }
    static Plane tilt(double a,double b){return basis(new Vec3(Math.cos(a)*Math.sin(b),Math.cos(b),Math.sin(a)*Math.sin(b)));}

    static final class Mesh {
        final Matrix4fc m;final VertexConsumer v;final float opacity;final PoseStack.Pose materialPose;final boolean worldMaterial;final Vec3 uvOffset;final double uvTime,detail;
        Mesh(Matrix4fc m,VertexConsumer v,float opacity){this.m=m;this.v=v;this.opacity=opacity;materialPose=null;worldMaterial=false;uvOffset=Vec3.ZERO;uvTime=0;detail=1;}
        /** Full-bright vanilla material pipeline for articulated item geometry.
         * World VFX retains the original untextured color geometry pipeline. */
        Mesh(PoseStack.Pose pose,VertexConsumer v,float opacity){m=pose.pose();this.v=v;this.opacity=opacity;materialPose=pose;worldMaterial=false;uvOffset=Vec3.ZERO;uvTime=0;detail=1;}
        Mesh(PoseStack.Pose pose,VertexConsumer v,float opacity,double age,Vec3 offset,double distance){m=pose.pose();this.v=v;this.opacity=opacity;materialPose=pose;worldMaterial=true;uvOffset=offset;uvTime=age;detail=distance>75?.55:distance>52?.78:1;}
        private void vertex(Vec3 p,int c,float a){v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(c>>16&255,c>>8&255,c&255,Math.round(255*Math.clamp(a*opacity,0,1)));}
        private int material(int col){
            int r=col>>16&255,g=col>>8&255,b=col&255,max=Math.max(r,Math.max(g,b));
            if(max<=26)return worldMaterial?15:0; if(max<=90){if(r>g*1.25&&r>b*1.12)return 12;if(b>r*1.15)return 1;return max<38?0:3;}
            if(max<155&&b>g*1.18&&r>g*1.13)return 14;
            if(max<160&&g>r*1.13&&b>r*1.18)return 2;
            return 10; // white-hot original texture tile retains exact luminous tint
        }
        private static int materialTint(int col,int tile){
            return tile==10?col:mix(col,WHITE,tile==0||tile==1||tile==3||tile==12?.76:.60);
        }
        private void materialVertex(Vec3 p,int c,float a,int tile,int corner,Vec3 n){
            int tx=tile%4,ty=tile/4;
            float u=(tx+(corner==0||corner==3?.035f:.965f))/4f;
            float w=(ty+(corner==0||corner==1?.035f:.965f))/4f;
            if(worldMaterial){Vec3 q=p.add(uvOffset); double ax=Math.abs(n.x),ay=Math.abs(n.y),az=Math.abs(n.z),s=ay>ax&&ay>az?q.x:ax>az?q.z:q.x,t=ay>ax&&ay>az?q.z:q.y; double su=s*.072+uvTime*.004,tv=t*.072-uvTime*.003;u=(float)((tx+.05+.90*(su-Math.floor(su)))/4);w=(float)((ty+.05+.90*(tv-Math.floor(tv)))/4);}
            int tint=materialTint(c,tile),argb=(Math.round(255*Math.clamp(a*opacity,0,1))<<24)|tint;
            v.addVertex(materialPose,(float)p.x,(float)p.y,(float)p.z).setColor(argb)
                .setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(materialPose,(float)n.x,(float)n.y,(float)n.z);
        }
        private void materialQuad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int col,int col2,float opacity,float opacity2){
            int tile=material(col);Vec3 normal=unit(b.subtract(a).cross(d.subtract(a)));
            materialVertex(a,col,opacity,tile,0,normal);materialVertex(b,col,opacity,tile,1,normal);
            materialVertex(c,col2,opacity2,tile,2,normal);materialVertex(d,col2,opacity2,tile,3,normal);
            Vec3 back=normal.scale(-1);
            materialVertex(d,col2,opacity2,tile,3,back);materialVertex(c,col2,opacity2,tile,2,back);
            materialVertex(b,col,opacity,tile,1,back);materialVertex(a,col,opacity,tile,0,back);
        }
        void q(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int col,float alpha){
            if(alpha*opacity<.012)return;
            if(materialPose!=null){materialQuad(a,b,c,d,col,col,alpha,alpha);return;}
            vertex(a,col,alpha);vertex(b,col,alpha);vertex(c,col,alpha);vertex(d,col,alpha);
            vertex(d,col,alpha);vertex(c,col,alpha);vertex(b,col,alpha);vertex(a,col,alpha);
        }
        void grad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int col,int col2,float alpha,float alpha2){
            if(Math.max(alpha,alpha2)*opacity<.012)return;
            if(materialPose!=null){materialQuad(a,b,c,d,col,col2,alpha,alpha2);return;}
            vertex(a,col,alpha);vertex(b,col,alpha);vertex(c,col2,alpha2);vertex(d,col2,alpha2);
            vertex(d,col2,alpha2);vertex(c,col2,alpha2);vertex(b,col,alpha);vertex(a,col,alpha);
        }
        void sphere(Vec3 c,double r,int color,float a,int slices,int stacks,double spin){
            if(r<.004)return;slices=Math.max(8,(int)(slices*detail));stacks=Math.max(5,(int)(stacks*detail));
            for(int j=0;j<stacks;j++){
                double y0=-1+2.0*j/stacks,y1=-1+2.0*(j+1)/stacks;
                for(int i=0;i<slices;i++){
                    double t0=i*TAU/slices+spin,t1=(i+1)*TAU/slices+spin;
                    int shade=mix(color,WHITE,.09+.16*Math.max(0,Math.sin(t0+.4))+.08*Math.max(0,y0));
                    if(color==BLACK)shade=mix(BLACK,OBSIDIAN,.15+.25*Math.max(0,y0));
                    q(c.add(dir(t0,y0).scale(r)),c.add(dir(t1,y0).scale(r)),c.add(dir(t1,y1).scale(r)),c.add(dir(t0,y1).scale(r)),shade,a);
                }
            }
        }
        /** An asymmetric irregular double-pyramid with six independent rim points. */
        void crystal(Vec3 c,Vec3 axis,double w,double h,double spin,int seed,int dark,int bright,float a){
            if(w<.003||h<.005)return;
            Plane p=basis(axis);Vec3 top=c.add(p.n.scale(h*(.56+.2*hash(seed,1)))),bottom=c.subtract(p.n.scale(h*(.30+.16*hash(seed,3))));
            Vec3[] edge=new Vec3[6];
            for(int k=0;k<6;k++)edge[k]=c.add(p.point(spin+k*TAU/6,w*(.70+.40*hash(seed,k)),(.18*hash(k,seed)-.09)*h));
            for(int k=0;k<6;k++){
                Vec3 e=edge[k],next=edge[(k+1)%6];int shade=mix(dark,bright,.17+.32*hash(seed,k+8));
                q(top,e,next,next,shade,a);q(bottom,next,e,e,mix(dark,shade,.56),a);
                if(k%2==0){Vec3 A=top.lerp(e,.27),B=e.lerp(next,.20);beam(A,B,w*.042,bright,a*.88f,4);}
            }
        }
        void beam(Vec3 a,Vec3 b,double radius,int col,float alpha,int n){
            if(radius<.001||a.distanceToSqr(b)<1e-9)return;Plane p=basis(b.subtract(a));
            for(int i=0;i<n;i++){Vec3 e=p.point(i*TAU/n,radius,0),f=p.point((i+1)*TAU/n,radius,0);q(a.add(e),a.add(f),b.add(f),b.add(e),mix(col,WHITE,.14*(i%2)),alpha);}
        }
        /** Thick, tilted and optionally incomplete annular tube, with a nonuniform radius. */
        void orbit(Vec3 c,Plane p,double rad,double width,double start,double span,double age,int col,float alpha,int steps){
            if(rad<.002||width<.001)return;steps=Math.max(8,(int)(steps*detail));
            Vec3 prev=c.add(p.point(start,rad,0));
            for(int i=1;i<=steps;i++){
                double t=i/(double)steps,ang=start+span*t;
                Vec3 next=c.add(p.point(ang,rad*(1+.055*Math.sin(ang*4+age*.13)),width*.7*Math.sin(ang*3+age*.09)));
                beam(prev,next,width*(.66+.34*Math.sin(Math.PI*t)),col,alpha,5);prev=next;
            }
        }
        void spiral(Vec3 c,Plane p,double radius,double h,double phase,double turns,double width,int col,float a,int steps,boolean inward){
            if(radius<.001)return;steps=Math.max(8,(int)(steps*detail));Vec3 prev=null;
            for(int i=0;i<=steps;i++){
                double t=i/(double)steps,ang=phase+t*TAU*turns;
                double r=radius*(inward?1-.86*t:.14+.86*t);
                Vec3 n=c.add(p.point(ang,r,h*Math.sin(t*Math.PI)));
                if(prev!=null)beam(prev,n,Math.max(.002,width*(.32+.68*envelope(t))),col,a*(float)(.32+.68*envelope(t)),5);
                prev=n;
            }
        }
        /** Actual three-dimensional blast shell made of curved broken wave sectors. */
        void shock(Vec3 c,double radius,double height,double phase,double f,int rim,int fill,float alpha,int slices){
            if(radius<.02)return;slices=Math.max(16,(int)(slices*detail));
            for(int ring=0;ring<3;ring++){
                double r=radius*(1-ring*.10),h=height*(.28+ring*.26);
                for(int i=0;i<slices;i++){
                    double a=i*TAU/slices+phase,b=(i+1)*TAU/slices+phase;
                    if((i+ring*3)%17==0)continue;
                    Vec3 A=c.add(Math.cos(a)*r,0,Math.sin(a)*r),B=c.add(Math.cos(b)*r,0,Math.sin(b)*r);
                    double swell=1+.13*Math.sin(a*7+f*6);
                    Vec3 C=c.add(Math.cos(b)*r*.93,h*swell,Math.sin(b)*r*.93),D=c.add(Math.cos(a)*r*.93,h*swell,Math.sin(a)*r*.93);
                    grad(A,B,C,D,rim,fill,alpha*(1-ring*.14f),alpha*.10f);
                    if(ring==0)beam(A,B,Math.max(.012,r*.012),rim,alpha*.8f,4);
                }
            }
        }
        /** Organic curved fissure with doubled thickness, jittered facets and interior star seeds. */
        void rift(Vec3 c,Plane p,double length,double width,double open,double t,int edge,int inner,float a,int seed){
            if(open<.01||length<.02)return;
            final int n=Math.max(14,(int)(32*detail));
            Vec3 previousL=null,previousR=null;
            for(int i=0;i<=n;i++){
                double f=i/(double)n,u=f*2-1,e=Math.pow(Math.max(0,Math.sin(f*Math.PI)),.55);
                double w=width*open*e*(.72+.26*Math.sin(u*13+seed)+.13*Math.sin(u*31+t*.13));
                Vec3 mid=c.add(p.u.scale(u*length)).add(p.v.scale(width*e*(.21*Math.sin(u*5+seed)+.16*Math.sin(u*13+t*.04)))).add(p.n.scale(width*.17*Math.sin(u*12+t*.07)));
                Vec3 l=mid.subtract(p.v.scale(w)),r=mid.add(p.v.scale(w));
                if(previousL!=null){
                    Vec3 depth=p.n.scale(Math.max(.025,w*.22));
                    q(previousL,l,r,previousR,mix(BLACK,inner,.12+.12*hash(i,seed)),a*.72f);
                    q(previousL.add(depth),l.add(depth),r.add(depth),previousR.add(depth),mix(BLACK,inner,.23),a*.30f);
                    q(previousL,l,l.add(depth),previousL.add(depth),edge,a*.65f);q(previousR,r,r.add(depth),previousR.add(depth),edge,a*.65f);
                    beam(previousL,l,Math.max(.008,width*.033),edge,a*.96f,4);beam(previousR,r,Math.max(.008,width*.033),mix(edge,WHITE,.45),a*.96f,4);
                    if(i%4==1){Vec3 star=mid.add(p.v.scale(w*(hash(i,seed)-.5))).add(depth.scale(.48));crystal(star,p.n,Math.max(.014,width*.032),Math.max(.02,width*.08),t*.08,i+seed,edge,WHITE,a*.8f);}
                }
                previousL=l;previousR=r;
            }
        }
    }
}



