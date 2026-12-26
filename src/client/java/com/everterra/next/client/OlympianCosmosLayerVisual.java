package com.everterra.next.client;

import com.everterra.next.mining.OlympianChaosReborn;
import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/**
 * Cosmic Unmaking: three interpenetrating galaxies and warped cosmic fabric.
 * No planets or independent celestial explosions.
 * The entire shifting domain collapses together.
 * Original procedural assets,
 * no flat full-screen overlays or generic expanding rings here.
 */
public final class OlympianCosmosLayerVisual {
    private static final double TAU=2*Math.PI;
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final int[] GALAXY_DEATH={104,118,132};
    private static final int[] GALAXY_TINT={0xffcfb5,0xabe8ff,0xdfbbff};
    private static final Identifier[] TEX={
            Identifier.fromNamespaceAndPath("everterra_next","textures/effect/cosmic_photosphere.png"),
            Identifier.fromNamespaceAndPath("everterra_next","textures/effect/cosmic_stellar_nebula.png"),
            Identifier.fromNamespaceAndPath("everterra_next","textures/effect/cosmic_grand_galaxy.png")
    };
    private static long geometryFrames,textureFrames;
    private record Plane(Vec3 u,Vec3 v,Vec3 n) {
        Vec3 node(Vec3 c,double x,double z,double h){return c.add(u.scale(x)).add(v.scale(z)).add(n.scale(h));}
    }
    private OlympianCosmosLayerVisual(){}
    public static long geometryFrames(){return geometryFrames;}
    public static long textureFrames(){return textureFrames;}
    public static Identifier texture(int material){return TEX[Math.clamp(material,0,2)];}
    private static double sat(double v){return Math.clamp(v,0,1);}
    private static double ease(double v){v=sat(v);return v*v*(3-2*v);}
    private static double hash(int i,int j){double n=Math.sin(i*79.31+j*31.47+.17)*19451.137;return n-Math.floor(n);}
    private static double starSize(double age){return 2.15*ease((age-10)/14)*(1-.20*ease((age-73)/11))*(1+.035*Math.sin(age*.27));}
    private static double galaxySize(int i,double age){
        return new double[]{3.55,3.05,3.8}[i]*ease((age-42-i*5)/15)*(1-.18*ease((age-(GALAXY_DEATH[i]-10))/10));
    }
    private static Plane facing(Vec3 d){
        Vec3 n=d.normalize(); if(n.lengthSqr()<.01)n=UP;
        Vec3 u=n.cross(Math.abs(n.y)>.95?new Vec3(0,0,1):UP).normalize();
        return new Plane(u,n.cross(u).normalize(),n);
    }
    private static Plane inclined(double heading,double tilt,double spin){
        Vec3 axis=new Vec3(Math.cos(heading),0,Math.sin(heading));
        Vec3 rise=new Vec3(-Math.sin(heading)*Math.cos(tilt),Math.sin(tilt),Math.cos(heading)*Math.cos(tilt));
        return new Plane(axis.scale(Math.cos(spin)).add(rise.scale(Math.sin(spin))),rise.scale(Math.cos(spin)).subtract(axis.scale(Math.sin(spin))),axis.cross(rise).normalize());
    }
    private static Plane galaxyPlane(int i,double age){
        double[] tilt={.62,1.10,.91},heading={.47,2.4,4.28};
        return inclined(heading[i]+age*.006,tilt[i]+.065*Math.sin(age*.035+i),age*(i==1?-.017:.014)+i*.74);
    }

    private static double domainOpen(double age){
        return ease(age/28)*(1-.92*ease((age-128)/16));
    }
    private static Vec3 domainGalaxy(Vec3 c,double r,int i,double age){
        double a=i*TAU/3+age*.009;
        double orbit=r*(.17+i*.055)*domainOpen(age);
        return c.add(Math.cos(a)*orbit,4.0+i*3.45+Math.sin(age*.061+i)*.54,Math.sin(a)*orbit);
    }
    private static double domainGalaxySize(double radius,int i,double age){
        return radius*(.67-i*.115)*domainOpen(age)*ease((age-i*8)/20);
    }
    private static Vec3 foldedPoint(Vec3 c,double radius,int sheet,double age,double u,double w){
        // The fabric of space is twisted through six directional sectors. An
        // open helical fan folds inward and outward, not a billboard or sphere.
        double a=sheet*TAU/3+u*2.3-1.15+age*(sheet==1?-.010:.013);
        double width=radius*(.34+.55*w)*domainOpen(age);
        double wave=Math.sin(u*12+w*5+age*.083+sheet*2)*.95;
        double y=1.2+sheet*1.9+radius*(.12+.48*w)+wave+2.0*Math.sin(u*5+w*2+sheet);
        return c.add(Math.cos(a)*width,y,Math.sin(a)*width);
    }
    /** Debug-quads / luminous actual 3D geometry pass. */
    public static void draw(Matrix4fc m,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c,float alpha) {
        if(p.kind()!=1||(p.style()!=31&&p.style()!=32)||age<0||age>p.duration())return;
        geometryFrames++;
        if(p.style()==32){rupture(m,v,c,p.radius(),age/p.duration(),alpha);return;}
        if(age>=144)return;
        double r=p.radius(),open=domainOpen(age);
        if(open<.012)return;
        // Threaded galaxies overlap at distinct tilts and elevations. Fine, sparse
        // structure makes the depth legible; dense starfield remains textured.
        for(int i=0;i<3;i++){
            Vec3 at=domainGalaxy(c,r,i,age);double size=domainGalaxySize(r,i,age);
            if(size<.05)continue;Plane q=galaxyPlane(i,age);
            int color=GALAXY_TINT[i];
            float vis=alpha*(float)(open*(.68+.18*Math.sin(age*.14+i)));
            for(int arm=0;arm<2;arm++){
                Vec3 prev=null;
                for(int j=0;j<=40;j++){
                    double t=j/40.0,a=arm*Math.PI+TAU*(.16+.83*t),rad=size*(.12+.80*t);
                    Vec3 node=q.node(at,Math.cos(a)*rad,Math.sin(a)*rad*.9,size*.13*Math.sin(a*3+age*.024)*t*t);
                    if(prev!=null)beam(m,v,prev,node,.012+.028*(1-t),color,vis*(float)(.45+.42*Math.sin(Math.PI*t)));
                    prev=node;
                }
            }
            for(int j=0;j<16;j++){
                double t=(j+.8)/17.,a=j*2.399963+i*.9,rad=size*(.19+.69*t);
                Vec3 star=q.node(at,Math.cos(a)*rad,Math.sin(a)*rad*.9,size*.25*(hash(j,i)-.5));
                point(m,v,star,q,.020+.045*hash(j,11),color,vis*(float)(.73+.24*Math.sin(age*.2+j)));
            }
        }
        // Edges of each warped starfield are broken into luminous knots and
        // veils. Their distortion increases as the domain loses cohesion.
        for(int s=0;s<3;s++){
            int color=s==0?0xaddfff:s==1?0xe2b4ff:0xfbb8ec;
            for(int edge=0;edge<2;edge++){
                Vec3 last=null;
                for(int j=0;j<=44;j++){
                    double u=j/44.,w=edge==0?.06:.96;
                    Vec3 node=foldedPoint(c,r,s,age,u,w);
                    if(last!=null){
                        double pulse=.42+.58*Math.pow(Math.abs(Math.sin(j*.62+age*.12+s)),2);
                        beam(m,v,last,node,.022+.038*pulse,color,alpha*(float)(open*pulse*.78));
                    }
                    last=node;
                }
            }
        }
        // Opposing luminous shears travel through the volume. Six individual
        // broken streams track the changing directional field, never slashes.
        int phase=(int)(age/24);double phaseF=(age%24)/24.;
        for(int k=0;k<6;k++){
            double a=k*TAU/6+phase*2.399963,sign=k%2==0?1:-1;
            int color=k%2==0?0x88d8ff:0xe49bff;
            Vec3 prev=null;double stroke=4.7+.72*Math.sin(phaseF*Math.PI);
            for(int j=0;j<=22;j++){
                double t=j/22.,x=(t-.5)*stroke*2*open;
                Vec3 node=c.add(Math.cos(a)*r*.50*open+Math.cos(a+1.57)*x,2.1+(k%3)*1.03+1.3*Math.sin(t*6.5+age*.092*sign),Math.sin(a)*r*.50*open+Math.sin(a+1.57)*x);
                if(prev!=null)beam(m,v,prev,node,.022+Math.sin(t*Math.PI)*.052,color,alpha*(float)(open*(.12+.64*Math.sin(phaseF*Math.PI))*Math.sin(t*Math.PI)));
                prev=node;
            }
        }
    }
    /** Real curved textured meshes; no photosphere/planet pass. */
    public static void drawTextured(PoseStack.Pose pose,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c,int material){
        if(p.kind()!=1||p.style()!=31||age<0||age>=144||material==0)return;
        double open=domainOpen(age);if(open<.012)return;
        textureFrames++;
        if(material==1){
            // Three overlapping 3-D folded star-dust sheets, each sampled on a
            // UV grid with curved surfaces and alpha detail; both sides visible.
            for(int s=0;s<3;s++){
                int tint=s==0?0x98bbff:s==1?0xe3a8ff:0xb0d5ff;
                float a=(float)(open*(.70+.12*Math.sin(age*.09+s)));
                int U=24,V=9;
                for(int x=0;x<U;x++)for(int y=0;y<V;y++){
                    double u=x/(double)U,q=(x+1)/(double)U,w=y/(double)V,z=(y+1)/(double)V;
                    Vec3 A=foldedPoint(c,p.radius(),s,age,u,w),B=foldedPoint(c,p.radius(),s,age,q,w),
                        C=foldedPoint(c,p.radius(),s,age,q,z),D=foldedPoint(c,p.radius(),s,age,u,z);
                    Vec3 n=B.subtract(A).cross(D.subtract(A)).normalize();
                    tex(pose,v,A,n,(float)u,(float)w,tint,a);tex(pose,v,B,n,(float)q,(float)w,tint,a);
                    tex(pose,v,C,n,(float)q,(float)z,tint,a);tex(pose,v,D,n,(float)u,(float)z,tint,a);
                    n=n.scale(-1);
                    tex(pose,v,D,n,(float)u,(float)z,tint,a);tex(pose,v,C,n,(float)q,(float)z,tint,a);
                    tex(pose,v,B,n,(float)q,(float)w,tint,a);tex(pose,v,A,n,(float)u,(float)w,tint,a);
                }
            }
        }else if(material==2){
            for(int i=0;i<3;i++){
                double r=domainGalaxySize(p.radius(),i,age);if(r<.06)continue;
                Vec3 at=domainGalaxy(c,p.radius(),i,age);
                float a=(float)(.90*open*ease((age-i*8)/20));
                disk(pose,v,at,galaxyPlane(i,age),r,i==1?.76:1,.20+.06*i,age,GALAXY_TINT[i],a,i);
            }
        }
    }
    private static Vec3 normal(double lat,double a){double r=Math.cos(lat);return new Vec3(Math.cos(a)*r,Math.sin(lat),Math.sin(a)*r);}
    private static Vec3 discPoint(Vec3 c,Plane q,double radius,double ellipse,double warp,double age,int seed,double t,double a){
        double h=radius*warp*Math.sin(a*3+seed*.7+age*.024)*t*t;
        return q.node(c,Math.cos(a)*radius*t,Math.sin(a)*radius*t*ellipse,h);
    }
    /** Radial grid with warped height, tilted and two-sided; alpha from source texture. */
    private static void disk(PoseStack.Pose pose,VertexConsumer v,Vec3 c,Plane q,double radius,double ellipse,double warp,double age,int tint,float a,int seed){
        int angular=44,radial=7;
        for(int j=0;j<radial;j++)for(int i=0;i<angular;i++){
            double t=j/(double)radial,T=(j+1)/(double)radial,A=i*TAU/angular,B=(i+1)*TAU/angular;
            Vec3 p0=discPoint(c,q,radius,ellipse,warp,age,seed,t,A),p1=discPoint(c,q,radius,ellipse,warp,age,seed,T,A),
                    p2=discPoint(c,q,radius,ellipse,warp,age,seed,T,B),p3=discPoint(c,q,radius,ellipse,warp,age,seed,t,B);
            float u0=(float)(.5+.5*t*Math.cos(A)),v0=(float)(.5+.5*t*Math.sin(A));
            float u1=(float)(.5+.5*T*Math.cos(A)),v1=(float)(.5+.5*T*Math.sin(A));
            float u2=(float)(.5+.5*T*Math.cos(B)),v2=(float)(.5+.5*T*Math.sin(B));
            float u3=(float)(.5+.5*t*Math.cos(B)),v3=(float)(.5+.5*t*Math.sin(B));
            tex(pose,v,p0,q.n,u0,v0,tint,a);tex(pose,v,p1,q.n,u1,v1,tint,a);tex(pose,v,p2,q.n,u2,v2,tint,a);tex(pose,v,p3,q.n,u3,v3,tint,a);
            Vec3 n=q.n.scale(-1);
            tex(pose,v,p3,n,u3,v3,tint,a);tex(pose,v,p2,n,u2,v2,tint,a);tex(pose,v,p1,n,u1,v1,tint,a);tex(pose,v,p0,n,u0,v0,tint,a);
        }
    }
    private static void tex(PoseStack.Pose pose,VertexConsumer v,Vec3 p,Vec3 normal,float u,float w,int rgb,float a){
        int color=(Math.round(Math.clamp(a,0f,1f)*255)<<24)|(rgb&0xffffff);
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(color).setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)normal.x,(float)normal.y,(float)normal.z);
    }
    private static void flares(Matrix4fc m,VertexConsumer v,Vec3 c,double radius,double age,float alpha){
        // Four looped magnetic prominences: curved arches, hot white plasma
        // core and orange sheath. The photosphere is a real textured sphere.
        for(int k=0;k<4;k++){
            double a=k*TAU/4+age*.022,h=.45+.24*Math.sin(age*.12+k);
            Vec3 d=new Vec3(Math.cos(a),.34*Math.sin(k*2.4),Math.sin(a)).normalize();
            Plane q=facing(d);Vec3 last=null,lastInner=null;
            for(int j=0;j<=20;j++){
                double t=j/20.0,span=(t-.5)*1.55,arch=Math.sin(Math.PI*t);
                Vec3 node=c.add(d.scale(radius*(.84+arch*h))).add(q.u.scale(radius*span)).add(q.v.scale(radius*.14*Math.sin(t*6+age*.10)*arch));
                Vec3 inner=node.subtract(d.scale(radius*.11*arch));
                if(last!=null){
                    float a0=alpha*(float)(.82*(.65+.35*arch));
                    quad(m,v,last,node,inner,lastInner,0xff6a24,a0*.45f);
                    beam(m,v,last,node,.025+.019*arch,0xffac48,a0);
                    beam(m,v,lastInner,inner,.018,0xfff3bd,a0*.88f);
                }
                last=node;lastInner=inner;
            }
        }
        // Sparse hot corona filaments bend away before the stellar explosion.
        double heat=.22+.48*ease((age-62)/22);
        for(int k=0;k<18;k++){
            double y=1-2*(k+.5)/18,a=k*2.399963+age*.013,r=Math.sqrt(1-y*y);
            Vec3 d=new Vec3(Math.cos(a)*r,y,Math.sin(a)*r);
            Vec3 tail=c.add(d.scale(radius*.97)),tip=c.add(d.scale(radius*(1.16+heat*hash(k,5))));
            beam(m,v,tail,tip,.025,0xffb956,alpha*(float)(.48+.34*heat));
        }
    }
    private static void rupture(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double f,float alpha){
        f=sat(f);
        // Vertical cosmic wound. The shared textured 3D shockfront handles the
        // expanding ring; here we show a fractured volume and ejecta, not a
        // second planar blast wave.
        double bloom=Math.sin(Math.PI*Math.min(1,f*.96));
        Vec3 center=c.add(0,2.1+bloom*1.25,0);
        if(f<.30){
            double radius=(.45+2.7*ease(f/.10))*(1-ease((f-.12)/.18));
            sphere(m,v,center,radius,0xffebff,alpha*.86f,22,12);
            sphere(m,v,center,radius*1.15,0xc969ff,alpha*.38f,22,12);
        }
        for(int i=0;i<11;i++){
            double a=i*2.399963+.22,y=-.25+.95*hash(i,5),h=Math.sqrt(Math.max(0,1-y*y));
            Vec3 d=new Vec3(Math.cos(a)*h,y,Math.sin(a)*h).normalize();
            Plane q=facing(d);double reach=r*(.06+.72*Math.pow(f,.79))*(.62+.34*hash(i,7));
            Vec3 last=null,lastInner=null;
            float opacity=alpha*(float)(.84*(1-f*.60));
            for(int j=0;j<=15;j++){
                double t=j/15.,w=(.26+.50*Math.sin(Math.PI*t))*r*.075*(1-f*.48);
                Vec3 node=center.add(d.scale(reach*t)).add(q.u.scale(Math.sin(t*9+i)*r*.075*t)).add(q.v.scale(Math.sin(t*5+i*.7)*r*.042*t));
                Vec3 A=node.add(q.u.scale(w)),B=node.subtract(q.u.scale(w*.76)).add(q.v.scale(w*.45));
                if(last!=null){quad(m,v,last,A,B,lastInner,i%3==0?0x385d99:0x451270,opacity*.69f);
                    beam(m,v,last,A,.046,i%3==0?0x9bdcff:0xf1b7ff,opacity);beam(m,v,lastInner,B,.034,0xe8ccff,opacity*.74f);}
                last=A;lastInner=B;
            }
        }
        // Thirty solid cosmic shards peel outward through differing heights.
        // Uniform, deterministic distribution and bounded vertex count.
        for(int i=0;i<30;i++){
            double yy=1-2*(i+.5)/30,a=i*2.399963,z=Math.sqrt(Math.max(0,1-yy*yy));
            Vec3 d=new Vec3(Math.cos(a)*z,yy,Math.sin(a)*z);Plane q=facing(d);
            Vec3 at=center.add(d.scale(r*(.12+.65*Math.pow(f,.72))*(.74+.26*hash(i,3)))).add(0,-f*f*1.6,0);
            double size=(.25+.44*hash(i,13))*(1-f*.68);
            Vec3 u=q.u.scale(size*Math.cos(a+f*3)).add(q.v.scale(size*Math.sin(a+f*3))),w=d.scale(size*.88);
            Vec3 A=at.add(u),B=at.add(w),C=at.subtract(u.scale(.81)),D=at.subtract(w.scale(.73));
            Vec3 tip=at.add(q.n.scale(size*.59));
            int col=i%3==0?0x223c73:i%3==1?0x442260:0x633275;
            float op=alpha*(float)(1-f*.69);
            quad(m,v,A,B,tip,tip,col,op);quad(m,v,B,C,tip,tip,col,op);quad(m,v,C,D,tip,tip,col,op*.82f);quad(m,v,D,A,tip,tip,col,op*.86f);
            beam(m,v,A,B,.021,i%3==0?0x96e2ff:0xe7bbff,op);beam(m,v,B,tip,.019,0xf9e5ff,op*.86f);
        }
    }
    private static void sphere(Matrix4fc m,VertexConsumer v,Vec3 c,double r,int col,float a,int lon,int lat){
        if(r<.02)return;
        for(int y=0;y<lat;y++){
            double A=-Math.PI/2+y*Math.PI/lat,B=-Math.PI/2+(y+1)*Math.PI/lat;
            for(int x=0;x<lon;x++){
                double P=x*TAU/lon,Q=(x+1)*TAU/lon;
                quad(m,v,c.add(normal(A,P).scale(r)),c.add(normal(B,P).scale(r)),c.add(normal(B,Q).scale(r)),c.add(normal(A,Q).scale(r)),col,a);
            }
        }
    }
    private static void point(Matrix4fc m,VertexConsumer v,Vec3 p,Plane q,double s,int col,float a){
        quad(m,v,p.add(q.u.scale(s)),p.add(q.v.scale(s*1.4)),p.subtract(q.u.scale(s)),p.subtract(q.v.scale(s*1.4)),col,a);
        quad(m,v,p.add(q.n.scale(s)),p.add(q.v.scale(s*1.4)),p.subtract(q.n.scale(s)),p.subtract(q.v.scale(s*1.4)),col,a);
    }
    private static void beam(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double width,int col,float alpha){
        if(b.distanceToSqr(a)<1e-8||alpha<=.001)return;
        Plane p=facing(b.subtract(a));Vec3 u=p.u.scale(width),w=p.v.scale(width);
        quad(m,v,a.add(u),a.subtract(u),b.subtract(u),b.add(u),col,alpha);
        quad(m,v,a.add(w),a.subtract(w),b.subtract(w),b.add(w),col,alpha);
    }
    private static void quad(Matrix4fc m,VertexConsumer v,Vec3 A,Vec3 B,Vec3 C,Vec3 D,int col,float a){
        vertex(m,v,A,col,a);vertex(m,v,B,col,a);vertex(m,v,C,col,a);vertex(m,v,D,col,a);
        vertex(m,v,D,col,a);vertex(m,v,C,col,a);vertex(m,v,B,col,a);vertex(m,v,A,col,a);
    }
    private static void vertex(Matrix4fc m,VertexConsumer v,Vec3 p,int col,float a){
        v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(((col>>16)&255)/255f,((col>>8)&255)/255f,(col&255)/255f,Math.clamp(a,0f,1f));
    }
}
