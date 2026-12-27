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
        final Matrix4fc m;final VertexConsumer v;final float opacity;final PoseStack.Pose materialPose;final boolean worldMaterial;final Vec3 uvOffset;final double uvTime,detail;final Vec3 lightDir;
        Mesh(Matrix4fc m,VertexConsumer v,float opacity){this.m=m;this.v=v;this.opacity=opacity;materialPose=null;worldMaterial=false;uvOffset=Vec3.ZERO;uvTime=0;detail=1;lightDir=Y;}
        /** Full-bright vanilla material pipeline for articulated item geometry.
         * World VFX retains the original untextured color geometry pipeline. */
        Mesh(PoseStack.Pose pose,VertexConsumer v,float opacity){m=pose.pose();this.v=v;this.opacity=opacity;materialPose=pose;worldMaterial=false;uvOffset=Vec3.ZERO;uvTime=0;detail=1;lightDir=Y;}
        Mesh(PoseStack.Pose pose,VertexConsumer v,float opacity,double age,Vec3 offset,double distance){m=pose.pose();this.v=v;this.opacity=opacity;materialPose=pose;worldMaterial=true;uvOffset=offset;uvTime=age;detail=distance>75?.55:distance>52?.78:1;lightDir=unit(new Vec3(.56*Math.cos(age*.019),.78,.56*Math.sin(age*.019)));}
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
            int tint=worldMaterial?glossTint(worldTint(c,tile),tile,sheen(p,n)):materialTint(c,tile),argb=(Math.round(255*Math.clamp(a*opacity,0,1))<<24)|tint;
            v.addVertex(materialPose,(float)p.x,(float)p.y,(float)p.z).setColor(argb)
                .setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(materialPose,(float)n.x,(float)n.y,(float)n.z);
        }
        private void materialQuad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int col,int col2,float opacity,float opacity2){
            int peak=Math.max(col>>16&255,Math.max(col>>8&255,col&255)); int tile=worldMaterial?(peak>=185?10:spellTile(col)):material(col);Vec3 normal=unit(b.subtract(a).cross(d.subtract(a)));
            materialVertex(a,col,opacity,tile,0,normal);materialVertex(b,col,opacity,tile,1,normal);
            materialVertex(c,col2,opacity2,tile,2,normal);materialVertex(d,col2,opacity2,tile,3,normal);
            Vec3 back=normal.scale(-1);
            materialVertex(d,col2,opacity2,tile,3,back);materialVertex(c,col2,opacity2,tile,2,back);
            materialVertex(b,col,opacity,tile,1,back);materialVertex(a,col,opacity,tile,0,back);
        }
        /** Camera-relative Fresnel-like grazing and moving analytic highlight.
         * Not a shader or reflection map: a bounded directional sheen on existing
         * geometry. Abs(dot) handles the two-sided emissive world surfaces.
         * Dark event horizons are deliberately excluded from the gloss pass. */
        private double sheen(Vec3 pos,Vec3 normal){
            double inv=1/Math.sqrt(Math.max(.00001,pos.lengthSqr()));
            double facing=Math.abs(normal.dot(pos)*inv);
            double graze=Math.max(0,1-facing);graze*=graze;graze*=graze;
            double hx=lightDir.x-pos.x*inv,hy=lightDir.y-pos.y*inv,hz=lightDir.z-pos.z*inv;
            double halfInv=1/Math.sqrt(Math.max(.00001,hx*hx+hy*hy+hz*hz));
            double spec=Math.abs((normal.x*hx+normal.y*hy+normal.z*hz)*halfInv);
            spec*=spec;spec*=spec;spec*=spec;
            double motion=.55+.45*Math.sin(uvTime*.13+(pos.x+uvOffset.x)*.14-(pos.z+uvOffset.z)*.17);
            return sat(.66*graze+.60*spec)*(.62+.38*motion);
        }
        private int worldTint(int c,int tile){
            if(tile==15)return WHITE; // true near-black texture
            if(tile==10)return c;
            return mix(c,WHITE,.54);
        }
        private int glossTint(int tint,int tile,double shine){
            if(tile==15)return tint;
            // Preserve saturated dark matter away from glints and avoid
            // whitening starfield interiors. Blue plasma gets an icy edge,
            // gold amber, red a warm rose-white grazing highlight.
            int hot=tile==10?mix(tint,WHITE,.77):tile==4||tile==13?0xffdaad:tile==7||tile==14?0xfde2ff:0xdff8ff;
            double strength=(tile==0||tile==1||tile==3||tile==8||tile==11||tile==12?.17:.36);
            return mix(tint,hot,shine*strength);
        }
        // Explicit UVs preserve continuous features on curved surfaces; atlas tiles
        // are sampled with 2% padding to prevent cross-tile bleeding.
        private void uvVertex(Vec3 p,int tint,float a,int tile,double u,double w,Vec3 n){
            int argb=(Math.round(255*Math.clamp(a*opacity,0,1))<<24)|tint;
            v.addVertex(materialPose,(float)p.x,(float)p.y,(float)p.z).setColor(argb)
              .setUv((float)((tile%4+.02+.96*sat(u))/4),(float)((tile/4+.02+.96*sat(w))/4))
              .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
              .setNormal(materialPose,(float)n.x,(float)n.y,(float)n.z);
        }
        private int spellTile(int col){
            int rr=col>>16&255,gg=col>>8&255,bb=col&255;
            if(Math.max(rr,Math.max(gg,bb))<28)return 15;
            if(col==GOLD||(rr>bb*1.55&&gg>bb*1.25&&rr<gg*1.66))return 4;
            if(col==ORANGE)return 13;
            if(rr>gg*1.4&&rr>bb*1.2)return 13;
            if(rr>gg*1.18&&bb>gg*1.1)return rr>bb?7:14;
            if(bb>rr*1.23&&gg>rr*1.18)return 6;
            if(bb>rr*1.25&&bb>gg*1.3)return 8;
            if(gg>rr*1.13&&gg>bb*.91)return 5;
            if(bb>rr*1.10&&gg>rr*1.06)return 9;
            return 10;
        }
        private void uvQuad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int tile,int tint,int tint2,float op,float op2,
                            double u0,double u1,double v0,double v1){
            if(Math.max(op,op2)*opacity<.012)return;
            Vec3 n=unit(b.subtract(a).cross(d.subtract(a)));
            int ta=glossTint(tint,tile,sheen(a,n)),tb=glossTint(tint,tile,sheen(b,n)),
                tc=glossTint(tint2,tile,sheen(c,n)),td=glossTint(tint2,tile,sheen(d,n));
            uvVertex(a,ta,op,tile,u0,v0,n);uvVertex(b,tb,op,tile,u1,v0,n);
            uvVertex(c,tc,op2,tile,u1,v1,n);uvVertex(d,td,op2,tile,u0,v1,n);
            Vec3 back=n.scale(-1);
            uvVertex(d,td,op2,tile,u0,v1,back);uvVertex(c,tc,op2,tile,u1,v1,back);
            uvVertex(b,tb,op,tile,u1,v0,back);uvVertex(a,ta,op,tile,u0,v0,back);
        }
        /** Broad smooth swept ribbon: adjoining curved cross sections, thick bevels and
         * a narrow luminous seam, not disconnected beam cubes. */
        void sweep(Vec3[] path,Plane p,double[] widths,int col,float alpha){
            int n=path.length-1; if(!worldMaterial){for(int i=0;i<n;i++)beam(path[i],path[i+1],widths[i],col,alpha,5);return;}
            int tile=spellTile(col),dark=mix(0x171125,col,.42),lit=mix(col,WHITE,.44);
            Vec3[][] ring=new Vec3[path.length][8];
            for(int i=0;i<=n;i++){
                Vec3 tangent=unit(path[Math.min(n,i+1)].subtract(path[Math.max(0,i-1)]));
                Vec3 side=unit(tangent.cross(p.n()));
                Vec3 normal=unit(side.cross(tangent));double w=widths[i];
                for(int j=0;j<8;j++){
                    double a=j*TAU/8;
                    ring[i][j]=path[i].add(side.scale(Math.cos(a)*w)).add(normal.scale(Math.sin(a)*w*.30));
                }
            }
            for(int i=0;i<n;i++){double u0=i/(double)n,u1=(i+1)/(double)n;
                float a=alpha*(float)(.40+.60*envelope((i+.5)/n));
                for(int j=0;j<8;j++){
                    int k=(j+1)%8;
                    int t=j==1||j==2?mix(col,WHITE,.27):j==5||j==6?dark:mix(col,WHITE,.10);
                    int faceTile=j==1||j==2?10:tile;
                    uvQuad(ring[i][j],ring[i+1][j],ring[i+1][k],ring[i][k],faceTile,t,t,a,a,u0,u1,j/8.,(j+1)/8.);
                }
                // Single narrow hot seam with irregular tapered visibility.
                {
                    Vec3 a0=ring[i][1],a1=ring[i+1][1];
                    double pulse=Math.pow(.5+.5*Math.sin(u0*TAU*2-uvTime*.12),4);
                    beam(a0,a1,Math.max(.004,Math.min(widths[i],widths[i+1])*(.035+.038*pulse)),mix(col,lit,.30+.70*pulse),a*(float)(.44+.48*pulse),4);
                }
            }
        }
        private void cosmicSphere(Vec3 c,double r,int color,float a,int slices,int stacks,double spin){
            int n=Math.max(10,(int)(Math.max(slices,r>1.6?44:r>.7?28:16)*detail)),m=Math.max(6,(int)(Math.max(stacks,r>1.6?24:r>.7?14:8)*detail));
            int tile=color==BLACK?15:spellTile(color);
            for(int j=0;j<m;j++){
                double f0=j/(double)m,f1=(j+1)/(double)m,y0=Math.sin((f0-.5)*Math.PI),y1=Math.sin((f1-.5)*Math.PI);
                for(int i=0;i<n;i++){
                    double u0=i/(double)n,u1=(i+1)/(double)n,t0=u0*TAU+spin,t1=u1*TAU+spin;
                    double shading=.09+.30*Math.max(0,Math.sin(t0+.5))+.12*Math.max(0,y0);
                    int tint=color==BLACK?WHITE:mix(color,WHITE,shading);
                    uvQuad(c.add(dir(t0,y0).scale(r)),c.add(dir(t1,y0).scale(r)),c.add(dir(t1,y1).scale(r)),c.add(dir(t0,y1).scale(r)),tile,tint,tint,a,a,u0,u1,f0,f1);
                }
            }
        }
        /** Opaque event horizon and a thick spiraling accretion sheet with layered
         * optically bright filaments. Non-lensing geometry, real depth. */
        private Vec3 diskPoint(Vec3 c,Plane p,double inner,double outer,double a,double v,double age){
            double ripple=.045*Math.sin(a*7+age*.08)+.025*Math.sin(a*19-age*.04);
            double r=(inner+(outer-inner)*v)*(1+ripple);
            double h=(outer-inner)*.12*Math.sin(v*Math.PI)*(1+.5*Math.sin(a*3+age*.08));
            return c.add(p.point(a,r,h));
        }
        void accretion(Vec3 c,Plane p,double inner,double outer,double phase,double age,int col,float a){
            if(inner<.02||outer<=inner||!worldMaterial)return;
            int n=Math.max(32,(int)(72*detail)),tile=spellTile(col);
            // Thin hot inner photon band, then wider progressively darkening dust.
            double[] edges={0,.085,.22,.45,.72,1};
            if(tile==6||tile==8||tile==9)tile=9;
            for(int i=0;i<n;i++){
                double t0=i/(double)n,t1=(i+1)/(double)n,a0=t0*TAU+phase,a1=t1*TAU+phase;
                for(int j=0;j<edges.length-1;j++){
                    double v0=edges[j],v1=edges[j+1];
                    Vec3 A=diskPoint(c,p,inner,outer,a0,v0,age),B=diskPoint(c,p,inner,outer,a1,v0,age);
                    Vec3 C=diskPoint(c,p,inner,outer,a1,v1,age),D=diskPoint(c,p,inner,outer,a0,v1,age);
                    float av0=a*(float)(.42+.53*Math.sin(Math.PI*(v0+.09))),av1=a*(float)(.14+.79*Math.max(0,Math.sin(Math.PI*(v1+.05))));
                    if(j==0){
                        int hot=mix(col,WHITE,.61),cool=mix(col,WHITE,.13);
                        uvQuad(A,B,C,D,10,hot,cool,a*.94f,a*.58f,t0,t1,.12,.82);
                    }else{
                        int tone=mix(col,WHITE,.22+.30*Math.sin(Math.PI*(v0+.08)));
                        uvQuad(A,B,C,D,tile,tone,mix(tone,0x151028,.22),av0,av1,t0,t1,v0,v1);
                    }
                }
            }
            for(int i=0;i<3;i++)spiral(c,p,outer*(1-i*.08),(outer-inner)*.14,phase+i*2.09+age*.005,1.17,(outer-inner)*(.025+i*.011),i==0?mix(col,WHITE,.48):col,a*.83f,54,true);
        }
        /** Stable nonuniform stone-plasma body, eight longitudinal layers and
         * faceted raised shoulders. Wavelengths are periodic for a sealed seam.
         * Separate luminous fissure veins; no generic cube or billboard. */
        void meteor(Vec3 center,Vec3 axis,double size,double spin,int seed,int hue,int hot,float alpha){
            if(size<.01)return;
            if(!worldMaterial){crystal(center,axis,size,size*1.8,spin,seed,hue,hot,alpha);return;}
            Plane p=basis(axis);int n=Math.max(12,(int)(24*detail)),m=Math.max(7,(int)(11*detail));
            int tile=spellTile(hue);if(tile==6||tile==8)tile=9;
            Vec3[][] edge=new Vec3[m+1][n+1];
            for(int j=0;j<=m;j++){
                double q=j/(double)m,lat=(q-.5)*Math.PI,y=Math.sin(lat),level=Math.cos(lat);
                for(int i=0;i<=n;i++){
                    double u=i/(double)n,az=u*TAU,angle=az+spin;
                    double rough=1+.12*Math.sin(az*5+seed*.27)*level+.09*Math.cos(az*9+q*12+seed*.03)*level+.06*Math.sin(q*21+seed);
                    edge[j][i]=center.add(p.point(angle,size*.81*level*rough,size*(1.18*y+.11*level*Math.sin(az*3+seed))));
                }
            }
            for(int j=0;j<m;j++)for(int i=0;i<n;i++){
                Vec3 A=edge[j][i],B=edge[j][i+1],C=edge[j+1][i+1],D=edge[j+1][i];
                double u0=i/(double)n,u1=(i+1)/(double)n,q0=j/(double)m,q1=(j+1)/(double)m;
                double fac=.17+.36*hash(i+seed,j);
                int tint=mix(hue,WHITE,fac),shade=mix(tint,0x1d1832,.18);
                uvQuad(A,B,C,D,tile,tint,shade,alpha,alpha,u0,u1,q0,q1);
                // A few coherent diagonal hot plasma fissures welded to the body.
                if((i+2*j+seed)%9==0&&j>0&&j<m-1){
                    Vec3 a=A.lerp(C,.13),b=A.lerp(C,.78);
                    beam(a,b,size*.026,mix(hot,WHITE,.43),alpha*.92f,4);
                }
            }
            // Raised faceted chunks wrapped in a narrow blue-white ablation glow.
            for(int i=0;i<5;i++){
                double q=(i+1)/6.,a=spin+i*GOLDEN;Vec3 at=center.add(p.point(a,size*.78*Math.sin(q*Math.PI),size*(q*2-1)*.91));
                crystal(at,p.n(),size*.19,size*.43,spin+i,seed+i,hue,hot,alpha*.86f);
            }
        }
        /** Curved tapered atmospheric wake follows the same server locked body.
         * Its two narrow seams are swept tubes, not unrelated floor rings. */
        void meteorWake(Vec3 at,Vec3 axis,double size,double length,double spin,int hue,int hot,float alpha){
            if(length<.01||size<.01)return;
            Plane p=basis(axis);int n=Math.max(9,(int)(22*detail));
            for(int arm=0;arm<2;arm++){
                Vec3[] points=new Vec3[n+1];double[] widths=new double[n+1];
                for(int i=0;i<=n;i++){
                    double q=i/(double)n;
                    points[i]=at.add(p.n().scale(length*q)).add(p.point(spin+arm*Math.PI+q*4.2,size*(.28+.20*q)*(1-q),0));
                    widths[i]=size*(.22-.19*q)*(.87+.13*Math.sin(q*8+spin));
                }
                sweep(points,basis(p.u()),widths,arm==0?hue:hot,alpha*(arm==0?.93f:.69f));
            }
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
            if(r<.004)return;if(worldMaterial){cosmicSphere(c,r,color,a,slices,stacks,spin);return;}slices=Math.max(8,(int)(slices*detail));stacks=Math.max(5,(int)(stacks*detail));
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
            if(rad<.002||width<.001)return;
            if(worldMaterial){
                int n=Math.max(16,(int)(steps*1.65*detail));Vec3[] path=new Vec3[n+1];double[] w=new double[n+1];
                for(int i=0;i<=n;i++){double f=i/(double)n,t=start+span*f;
                    path[i]=c.add(p.point(t,rad*(1+.045*Math.sin(t*4+age*.13)+.016*Math.sin(t*13-age*.04)),width*.8*Math.sin(t*3+age*.09)));
                    w[i]=width*(.28+.88*envelope(f))*(.9+.10*Math.sin(t*7+age*.06));
                }
                sweep(path,p,w,col,alpha);return;
            }steps=Math.max(8,(int)(steps*detail));
            Vec3 prev=c.add(p.point(start,rad,0));
            for(int i=1;i<=steps;i++){
                double t=i/(double)steps,ang=start+span*t;
                Vec3 next=c.add(p.point(ang,rad*(1+.055*Math.sin(ang*4+age*.13)),width*.7*Math.sin(ang*3+age*.09)));
                beam(prev,next,width*(.66+.34*Math.sin(Math.PI*t)),col,alpha,5);prev=next;
            }
        }
        void spiral(Vec3 c,Plane p,double radius,double h,double phase,double turns,double width,int col,float a,int steps,boolean inward){
            if(radius<.001)return;
            if(worldMaterial){
                int n=Math.max(18,(int)(steps*1.55*detail));Vec3[] path=new Vec3[n+1];double[] w=new double[n+1];
                for(int i=0;i<=n;i++){double f=i/(double)n,t=phase+f*TAU*turns,r=radius*(inward?1-.86*f:.14+.86*f);
                    path[i]=c.add(p.point(t,r*(1+.045*Math.sin(t*5)),h*Math.sin(f*Math.PI)*(1+.15*Math.sin(t*3))));
                    w[i]=Math.max(.003,width*(.20+1.15*envelope(f)));
                }
                sweep(path,p,w,col,a);return;
            }steps=Math.max(8,(int)(steps*detail));Vec3 prev=null;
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
            if(radius<.02)return;
            if(worldMaterial){
                int n=Math.max(32,(int)(slices*1.65*detail)),tile=spellTile(fill);
                double h=Math.max(.05,height);
                for(int j=0;j<3;j++)for(int i=0;i<n;i++){
                    double u0=i/(double)n,u1=(i+1)/(double)n,a0=phase+TAU*u0,a1=phase+TAU*u1;
                    double rr=radius*(1-j*.095);
                    double q0=1+.035*Math.sin(a0*8+f*8)+.025*Math.sin(a0*21),q1=1+.035*Math.sin(a1*8+f*8)+.025*Math.sin(a1*21);
                    double h0=h*(.62+.38*Math.sin(a0*5+f*4+j))* (1-j*.2),h1=h*(.62+.38*Math.sin(a1*5+f*4+j))*(1-j*.2);
                    Vec3 A=c.add(Math.cos(a0)*rr*q0,0,Math.sin(a0)*rr*q0),B=c.add(Math.cos(a1)*rr*q1,0,Math.sin(a1)*rr*q1);
                    Vec3 C=c.add(Math.cos(a1)*(rr-h*.28)*q1,h1,Math.sin(a1)*(rr-h*.28)*q1),D=c.add(Math.cos(a0)*(rr-h*.28)*q0,h0,Math.sin(a0)*(rr-h*.28)*q0);
                    Vec3 E=c.add(Math.cos(a1)*(rr-h*.65)*q1,h1*.20,Math.sin(a1)*(rr-h*.65)*q1),F=c.add(Math.cos(a0)*(rr-h*.65)*q0,h0*.20,Math.sin(a0)*(rr-h*.65)*q0);
                    uvQuad(A,B,C,D,tile,mix(fill,0x191123,.28),mix(rim,WHITE,.4),alpha*.30f,alpha*.78f,u0,u1,0,.48);
                    uvQuad(D,C,E,F,tile,mix(rim,WHITE,.36),fill,alpha*.76f,alpha*.07f,u0,u1,.48,1);
                    if(j==0&&i%11!=10)beam(D,C,Math.max(.008,h*.027),mix(rim,WHITE,.5),alpha*.80f,4);
                }
                return;
            }slices=Math.max(16,(int)(slices*detail));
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
            if(worldMaterial){
                int n=Math.max(24,(int)(58*detail));int tile=spellTile(inner);if(tile==6||tile==8)tile=9;
                Vec3[] l=new Vec3[n+1],rr=new Vec3[n+1],outerL=new Vec3[n+1],outerR=new Vec3[n+1],mid=new Vec3[n+1];
                double[] widths=new double[n+1];double breadth=width*Math.sqrt(open);
                for(int i=0;i<=n;i++){
                    double f=i/(double)n,u=f*2-1,e=Math.pow(Math.max(0,Math.sin(f*Math.PI)),.46);
                    double micro=hash(seed,i)*2-1;
                    double w=breadth*e*(.76+.22*Math.sin(u*13+seed)+.13*Math.sin(u*31+t*.07)+.11*micro);
                    mid[i]=c.add(p.u().scale(u*length)).add(p.v().scale(breadth*e*(.23*Math.sin(u*5+seed)+.19*Math.sin(u*13+t*.04))))
                        .add(p.n().scale(breadth*.23*Math.sin(u*12+t*.055)));
                    l[i]=mid[i].subtract(p.v().scale(w*(.86+.15*micro)));rr[i]=mid[i].add(p.v().scale(w*(1.03-.10*micro)));
                    outerL[i]=l[i].subtract(p.v().scale(w*(.20+.22*hash(i,seed+9)))).add(p.n().scale(w*(.31+.14*micro)));
                    outerR[i]=rr[i].add(p.v().scale(w*(.25+.18*hash(i,seed+13)))).add(p.n().scale(w*(.30-.12*micro)));
                    widths[i]=w;
                }
                for(int i=0;i<n;i++){
                    double f0=i/(double)n,f1=(i+1)/(double)n,w=widths[i];
                    Vec3 depth=p.n().scale(Math.max(.02,w*.28)),back=p.n().scale(-Math.max(.03,w*.38));
                    // Recessed star field, luminous fractured banks, deep shadow lips.
                    uvQuad(l[i].add(back),l[i+1].add(back),rr[i+1].add(back),rr[i].add(back),tile,0xf4edff,0xc4c9ff,a*.98f,a*.98f,f0,f1,0,1);
                    uvQuad(l[i],l[i+1],mid[i+1].add(back),mid[i].add(back),tile,0xd5e6ff,0x6259a1,a*.85f,a*.23f,f0,f1,0,.5);
                    uvQuad(mid[i].add(back),mid[i+1].add(back),rr[i+1],rr[i],tile,0x7864c2,0xe9e1ff,a*.22f,a*.89f,f0,f1,.5,1);
                    uvQuad(outerL[i],outerL[i+1],l[i+1].add(back),l[i].add(back),3,0x3d3d64,mix(edge,WHITE,.55),a*.84f,a*.96f,f0,f1,0,1);
                    uvQuad(rr[i].add(back),rr[i+1].add(back),outerR[i+1],outerR[i],3,mix(edge,WHITE,.55),0x38334f,a*.96f,a*.84f,f0,f1,0,1);
                    uvQuad(l[i],l[i+1],outerL[i+1],outerL[i],10,mix(edge,WHITE,.46),0x2e2147,a*.98f,a*.13f,f0,f1,0,.75);
                    uvQuad(outerR[i],outerR[i+1],rr[i+1],rr[i],10,0x2e2147,mix(edge,WHITE,.46),a*.13f,a*.98f,f0,f1,.25,1);
                    double glint=Math.pow(.5+.5*Math.sin(f0*TAU*3-t*.15+seed*.1),5);
                    // Both sides get the same bright fracture seam. Recessed back
                    // edge follows actual rear plane; small collar strips, not slabs.
                    Vec3 l0=l[i].add(back),l1=l[i+1].add(p.n().scale(-Math.max(.03,widths[i+1]*.38)));
                    Vec3 r0=rr[i].add(back),r1=rr[i+1].add(p.n().scale(-Math.max(.03,widths[i+1]*.38)));
                    int neon=mix(edge,WHITE,.46);
                    uvQuad(l0,l1,l1.lerp(rr[i+1],.045),l0.lerp(rr[i],.045),10,neon,edge,a*.98f,a*.65f,f0,f1,.12,.65);
                    uvQuad(r0.lerp(l[i],.045),r1.lerp(l[i+1],.045),r1,r0,10,edge,neon,a*.65f,a*.98f,f0,f1,.12,.65);

                    // Saturated beveled lip plus a much narrower migrating bright seam.
                    beam(l[i].add(depth.scale(.35)),l[i+1].add(depth.scale(.35)),Math.max(.007,w*.066),mix(edge,WHITE,.30+glint*.50),a*.95f,5);
                    beam(rr[i].add(depth.scale(.26)),rr[i+1].add(depth.scale(.26)),Math.max(.007,w*.059),mix(edge,WHITE,.29+glint*.45),a*.95f,5);
                    if(i%7==2&&w>.05){
                        Vec3 root=outerR[i],tip=root.add(p.v().scale(w*(.45+hash(i,seed)*.7))).add(p.u().scale(length*.065)).add(p.n().scale(w*.42));
                        Vec3 fork=root.lerp(tip,.55).add(p.u().scale(length*.027));
                        beam(root,fork,w*.018,edge,a*.7f,4);beam(fork,tip,w*.010,mix(edge,WHITE,.58),a*.65f,4);
                        crystal(tip,p.n(),w*.08,w*.19,t*.055,seed+i,OBSIDIAN,edge,a*.78f);
                    }
                }
                return;
            }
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



