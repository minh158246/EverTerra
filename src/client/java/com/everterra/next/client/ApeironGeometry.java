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
            int tint=worldMaterial?glossTint(worldTint(c,tile),tile,sheen(p,n)):materialTint(c,tile);
            float local=worldMaterial?(float)(.14+.86*ease((p.length()-1.05)/2.65)):1;
            int argb=(Math.round(255*Math.clamp(a*opacity*local,0,1))<<24)|tint;
            v.addVertex(materialPose,(float)p.x,(float)p.y,(float)p.z).setColor(argb)
                .setUv(u,w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(materialPose,(float)n.x,(float)n.y,(float)n.z);
        }
        private void materialQuad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int col,int col2,float opacity,float opacity2){
            int peak=Math.max(col>>16&255,Math.max(col>>8&255,col&255)); int tile=worldMaterial?(peak>=195?10:spellTile(col)):material(col);Vec3 normal=unit(b.subtract(a).cross(d.subtract(a)));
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
            if(tile==15||tile==11)return tint;
            // Preserve saturated dark matter away from glints and avoid
            // whitening starfield interiors. Blue plasma gets an icy edge,
            // gold amber, red a warm rose-white grazing highlight.
            int hot=tile==10?mix(tint,WHITE,.77):tile==4||tile==13?0xffdaad:tile==7||tile==14?0xfde2ff:0xdff8ff;
            double strength=(tile==0||tile==1||tile==3||tile==8||tile==11||tile==12?.22:.44);
            return mix(tint,hot,shine*strength);
        }
        // Explicit UVs preserve continuous features on curved surfaces; atlas tiles
        // are sampled with 2% padding to prevent cross-tile bleeding.
        private void uvVertex(Vec3 p,int tint,float a,int tile,double u,double w,Vec3 n){
            float local=(float)(.14+.86*ease((p.length()-1.05)/2.65));
            int argb=(Math.round(255*Math.clamp(a*opacity*local,0,1))<<24)|tint;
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
            int tile=spellTile(col),dark=mix(0x100b20,col,.28),lit=mix(col,WHITE,.63);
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
                    int t=j==1||j==2?mix(col,WHITE,.48):j==5||j==6?dark:mix(col,WHITE,.22);
                    int faceTile=j==1||j==2?10:tile;
                    uvQuad(ring[i][j],ring[i+1][j],ring[i+1][k],ring[i][k],faceTile,t,t,a,a,u0,u1,j/8.,(j+1)/8.);
                }
                // Single narrow hot seam with irregular tapered visibility.
                {
                    Vec3 a0=ring[i][1],a1=ring[i+1][1];
                    double pulse=Math.pow(.5+.5*Math.sin(u0*TAU*2-uvTime*.12),4);
                    beam(a0,a1,Math.max(.007,Math.min(widths[i],widths[i+1])*(.050+.044*pulse)),mix(col,lit,.48+.52*pulse),a*(float)(.55+.44*pulse),4);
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
            double ripple=(.010+.038*v)*Math.sin(a*7+age*.08)+.018*v*Math.sin(a*19-age*.04);
            double r=(inner+(outer-inner)*v)*(1+ripple);
            double h=(outer-inner)*(.17*Math.sin(v*Math.PI)*(1+.43*Math.sin(a*3+age*.08))+.08*v*Math.sin(a*2-age*.03));
            return c.add(p.point(a,r,h));
        }
        /** Connected four-sided luminous tube for smaller or distant details.
         * Uses continuously welded cross-sections, no doubled ribbon/beam seam.
         * Preserves depth with about 1/3 the vertices of the wide swept ribbons. */
        void filament(Vec3[] path,Plane p,double[] width,int col,float a){
            int n=path.length-1;if(!worldMaterial){for(int i=0;i<n;i++)beam(path[i],path[i+1],width[i],col,a,4);return;}
            Vec3[][] ring=new Vec3[n+1][4];
            for(int i=0;i<=n;i++){
                Vec3 tangent=unit(path[Math.min(n,i+1)].subtract(path[Math.max(0,i-1)]));
                Vec3 side=unit(tangent.cross(p.n())),normal=unit(side.cross(tangent));
                for(int j=0;j<4;j++){
                    double q=(j+.5)*TAU/4;ring[i][j]=path[i].add(side.scale(width[i]*Math.cos(q))).add(normal.scale(width[i]*.67*Math.sin(q)));
                }
            }
            for(int i=0;i<n;i++){
                double u=i/(double)n,U=(i+1)/(double)n;
                for(int j=0;j<4;j++){
                    int k=(j+1)%4,tint=mix(col,WHITE,j==0?.67:j==2?.10:.34);
                    uvQuad(ring[i][j],ring[i+1][j],ring[i+1][k],ring[i][k],10,tint,tint,a,a,u,U,j/4.,(j+1)/4.);
                }
            }
        }
        void filamentArc(Vec3 c,Plane p,double radius,double width,double phase,double span,double age,int col,float alpha,int steps){
            if(radius<.01||width<.001)return;
            int n=Math.max(12,(int)(steps*detail));
            Vec3[] path=new Vec3[n+1];double[] w=new double[n+1];
            for(int i=0;i<=n;i++){
                double f=i/(double)n,t=phase+span*f;
                path[i]=c.add(p.point(t,radius*(1+.035*Math.sin(t*5+age*.06)),width*1.5*Math.sin(t*3-age*.03)));
                w[i]=width*(.32+.70*envelope(f));
            }
            filament(path,p,w,col,alpha);
        }
        /** Thin hot photon band, uneven spiral streams and diffuse low-alpha corona.
         * The solid opaque black core is drawn independently; no fake lensing claim. */
        void accretion(Vec3 c,Plane p,double inner,double outer,double phase,double age,int col,float a){
            if(inner<.02||outer<=inner||!worldMaterial)return;
            int n=Math.max(34,(int)(72*detail)),tile=spellTile(col);
            double[] edges={0,.044,.115,.24,.42,.58,.77,1};
            if(tile==6||tile==8||tile==9)tile=9;
            for(int i=0;i<n;i++){
                double t0=i/(double)n,t1=(i+1)/(double)n,a0=t0*TAU+phase,a1=t1*TAU+phase;
                for(int j=0;j<edges.length-1;j++){
                    double v0=edges[j],v1=edges[j+1];
                    Vec3 A=diskPoint(c,p,inner,outer,a0,v0,age),B=diskPoint(c,p,inner,outer,a1,v0,age);
                    Vec3 C=diskPoint(c,p,inner,outer,a1,v1,age),D=diskPoint(c,p,inner,outer,a0,v1,age);
                    double swirl=.5+.5*Math.sin(a0*3-v0*15+age*.08),streak=.5+.5*Math.sin(a0*9+v0*24-age*.11);
                    float av0=a*(float)((.38+.54*Math.sin(Math.PI*(v0+.08)))*(.74+.26*swirl));
                    float av1=a*(float)((.11+.77*Math.max(0,Math.sin(Math.PI*(v1+.05))))*(.74+.26*swirl));
                    if(j==0||j==1){
                        int hot=mix(col,WHITE,j==0?.94:.66),cool=mix(col,WHITE,j==0?.68:.21);
                        uvQuad(A,B,C,D,10,hot,cool,a*(j==0?.99f:.91f),a*(j==0?.95f:.61f),t0,t1,.12,.82);
                    }else if((j==3||j==5)&&swirl>.30){
                        int hot=mix(col,WHITE,.36+.32*streak);
                        int ion=mix(col,0x784cff,.40+.16*Math.sin(a0*2));
                        uvQuad(A,B,C,D,10,ion,hot,av0*.63f,av1*.93f,t0,t1,.1,.9);
                    }else{
                        int tone=mix(col,WHITE,.29+.38*swirl);
                        uvQuad(A,B,C,D,tile,tone,mix(tone,0x151028,.19),av0,av1,t0,t1,v0,v1);
                    }
                }
                // Double-sided feather from disk rim into optically thin gas. Not an
                // opaque textured plate; overlapping bands stay close to the event horizon.
                Vec3 A=diskPoint(c,p,inner,outer,a0,.84,age),B=diskPoint(c,p,inner,outer,a1,.84,age);
                Vec3 C=diskPoint(c,p,inner,outer,a1,1.22,age),D=diskPoint(c,p,inner,outer,a0,1.22,age);
                grad(A,B,C,D,mix(col,WHITE,.18),col,a*.32f,0);
            }
            for(int i=0;i<3;i++)spiral(c,p,outer*(1-i*.08),(outer-inner)*.18,phase+i*2.09+age*.005,1.22,(outer-inner)*(.019+i*.010),i==0?mix(col,WHITE,.58):col,a*.82f,48,true);
            for(int band=0;band<3;band++){
                int steps=Math.max(30,(int)(54*detail));Vec3[] curve=new Vec3[steps+1];double[] widths=new double[steps+1];
                double vf=band==0?.021:band==1?.19:.44,span=band==0?TAU:band==1?TAU*.85:TAU*.76;
                for(int i=0;i<=steps;i++){
                    double f=i/(double)steps,theta=phase+band*2.04+span*f;
                    double v=vf+(band==0?.004:.032)*Math.sin(theta*3+age*.055);
                    curve[i]=diskPoint(c,p,inner,outer,theta,v,age).add(p.n().scale((outer-inner)*.023));
                    widths[i]=(outer-inner)*(band==0?.031:.018)*(.72+.28*envelope(f));
                }
                int color=band==0?mix(col,WHITE,.84):band==1?mix(col,WHITE,.32):mix(col,0xb48aff,.63);
                filament(curve,p,widths,color,a*(band==0?.99f:.91f));
            }
            // Gravitational arc seen above the main disk; not a perfectly circular
            // white outline. Different inclination exposes a real 3D silhouette.
            for(int arm=0;arm<2;arm++){
                double start=phase+Math.PI*arm+.36,span=Math.PI*.86;
                Vec3[] path=new Vec3[33];double[] widths=new double[33];
                for(int i=0;i<path.length;i++){double f=i/32.,theta=start+span*f;
                    path[i]=c.add(p.point(theta,inner*(1.04+.08*envelope(f)),(outer-inner)*.28*envelope(f)*(arm==0?1:-1)));
                    widths[i]=Math.max(.009,inner*(.010+.042*envelope(f)));
                }
                filament(path,p,widths,mix(col,WHITE,.72),a*.89f);
            }
        }
        /** Luminous stellar corona around a dark, textured body. A pair of
         * inclined, tapered magnetic arcs and localized starlight rather than
         * a solid saturated ball. */
        void stellarBody(Vec3 c,double radius,double spin,int seed,int matter,int light,float a){
            if(radius<.012)return;
            int tone=mix(0x20102e,matter,.44);
            int bodySlices=radius<.55?14:radius<1.1?19:30,bodyStacks=radius<.55?7:radius<1.1?9:15;
            sphere(c,radius,tone,a,bodySlices,bodyStacks,spin*.34);
            if(!worldMaterial)return;
            Plane p=tilt(seed*.021+spin*.10,.70+.17*Math.sin(spin*.2));
            int arcCount=radius<.75?1:2;
            for(int arm=0;arm<arcCount;arm++){
                double phase=spin*(arm==0?1:-.74)+arm*Math.PI;
                Plane q=arm==0?p:tilt(seed*.021+2.1-spin*.09,1.32);
                double size=radius*(1.12+arm*.13);
                int points=radius<.75?20:radius<1.5?28:38;
                Vec3[] route=new Vec3[points];double[] widths=new double[points];
                for(int j=0;j<route.length;j++){
                    double f=j/(double)(route.length-1),angle=phase+TAU*.76*f;
                    route[j]=c.add(q.point(angle,size*(1+.045*Math.sin(angle*4)),radius*.17*Math.sin(f*Math.PI*2)));
                    widths[j]=radius*(.024+.059*envelope(f));
                }
                filament(route,q,widths,mix(light,matter,.14+arm*.33),a*.96f);
            }
            // Distant stars are small but raised above the actual surface.
            int starCount=radius<.75?3:radius<1.5?5:9;
            for(int j=0;j<starCount;j++){
                double y=1-2*(j+.5)/starCount,angle=j*GOLDEN+spin*.34+seed*.031;
                Vec3 d=dir(angle,y),at=c.add(d.scale(radius*1.045));
                float v=a*(float)(.40+.57*Math.pow(.5+.5*Math.sin(j*2.4+spin*.38),2));
                double r=radius*(.014+.016*hash(seed,j));
                beam(at.subtract(p.u().scale(r)),at.add(p.u().scale(r)),r*.27,mix(light,WHITE,.61),v,4);
                beam(at.subtract(p.v().scale(r)),at.add(p.v().scale(r)),r*.27,mix(light,WHITE,.61),v,4);
            }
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
                double fac=.25+.42*hash(i+seed,j);
                int tint=mix(hue,WHITE,fac),shade=mix(tint,0x1d1832,.20);
                uvQuad(A,B,C,D,tile,tint,shade,alpha,alpha,u0,u1,q0,q1);
                // A few coherent diagonal hot plasma fissures welded to the body.
                if((i+2*j+seed)%9==0&&j>0&&j<m-1){
                    Vec3 a=A.lerp(C,.13),b=A.lerp(C,.78);
                    beam(a,b,size*.035,mix(hot,WHITE,.67),alpha*.97f,4);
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
                if(worldMaterial){
                    Vec3 a0=top.lerp(e,.40),b0=top.lerp(next,.40),a1=bottom.lerp(e,.48),b1=bottom.lerp(next,.48);
                    grad(top,top,b0,a0,mix(dark,shade,.62),mix(shade,bright,.48),a,a);
                    q(a0,b0,next,e,mix(shade,bright,.12+.16*hash(seed,k+19)),a);
                    grad(e,next,b1,a1,mix(shade,bright,.10),mix(dark,shade,.48),a,a);
                    q(a1,b1,bottom,bottom,mix(dark,shade,.35),a);
                    if(k%2==0){beam(top.lerp(e,.14),e.lerp(next,.17),w*.033,mix(bright,WHITE,.28),a*.95f,4);}
                }else{
                    q(top,e,next,next,shade,a);q(bottom,next,e,e,mix(dark,shade,.56),a);
                    if(k%2==0){Vec3 A=top.lerp(e,.27),B=e.lerp(next,.20);beam(A,B,w*.042,bright,a*.88f,4);}
                }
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
                    double h0=h*(.69+.24*Math.sin(a0*5+f*4+j)+.07*Math.sin(a0*17+j))* (1-j*.2),h1=h*(.69+.24*Math.sin(a1*5+f*4+j)+.07*Math.sin(a1*17+j))*(1-j*.2);
                    Vec3 A=c.add(Math.cos(a0)*rr*q0,0,Math.sin(a0)*rr*q0),B=c.add(Math.cos(a1)*rr*q1,0,Math.sin(a1)*rr*q1);
                    Vec3 C=c.add(Math.cos(a1)*(rr-h*.28)*q1,h1,Math.sin(a1)*(rr-h*.28)*q1),D=c.add(Math.cos(a0)*(rr-h*.28)*q0,h0,Math.sin(a0)*(rr-h*.28)*q0);
                    Vec3 E=c.add(Math.cos(a1)*(rr-h*.65)*q1,h1*.20,Math.sin(a1)*(rr-h*.65)*q1),F=c.add(Math.cos(a0)*(rr-h*.65)*q0,h0*.20,Math.sin(a0)*(rr-h*.65)*q0);
                    double pulse=.5+.5*Math.sin(a0*9-f*13+j);
                    int bright=mix(rim,WHITE,.51+.26*pulse);
                    uvQuad(A,B,C,D,tile,mix(fill,0x100a27,.29),bright,alpha*.29f,alpha*.77f,u0,u1,0,.48);
                    uvQuad(D,C,E,F,tile,bright,fill,alpha*.78f,alpha*.04f,u0,u1,.48,1);
                    if(j==0){
                        Vec3 Q=D.add(Math.cos(a0)*h*.24,h*.13,Math.sin(a0)*h*.24),R=C.add(Math.cos(a1)*h*.24,h*.13,Math.sin(a1)*h*.24);
                        uvQuad(D,C,R,Q,10,bright,rim,alpha*.91f,0,u0,u1,.10,.85);
                        if(i%11!=10)beam(D,C,Math.max(.008,h*.035),bright,alpha*.92f,4);
                    }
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
                int n=Math.max(28,(int)(62*detail));int tile=11; // dedicated black star aperture
                Vec3[] l=new Vec3[n+1],rr=new Vec3[n+1],mid=new Vec3[n+1];
                double[] widths=new double[n+1],rimWidths=new double[n+1];
                double breadth=width*Math.sqrt(open),reach=length*(.35+.65*Math.sqrt(open));
                int neon=mix(edge,0x855bff,.38),ice=mix(0xded4ff,edge,.19),hot=mix(ice,WHITE,.66);
                for(int i=0;i<=n;i++){
                    double f=i/(double)n,u=f*2-1,e=Math.pow(Math.max(0,Math.sin(f*Math.PI)),.49);
                    // A torn slit with connected banks, not folded glossy cloth.
                    // Keep the black aperture broad and its depth shallow enough
                    // that the opposite bank cannot occlude the starfield.
                    double coscorr=.66*Math.sin(u*29+seed*.39)+.22*Math.sin(u*59-t*.08+seed*.13);
                    double w=breadth*e*(.95+.16*Math.sin(u*8+seed)+.095*Math.sin(u*19+t*.07)+.040*coscorr);
                    mid[i]=c.add(p.u().scale(u*reach)).add(p.v().scale(breadth*e*(.20*Math.sin(u*4+seed)+.074*Math.sin(u*12+t*.04))))
                        .add(p.n().scale(breadth*.057*e*Math.sin(u*7+t*.055)));
                    l[i]=mid[i].subtract(p.v().scale(w*(.91+.056*coscorr)));rr[i]=mid[i].add(p.v().scale(w*(1.04-.052*coscorr)));
                    widths[i]=w;rimWidths[i]=Math.max(.005,w*.043);
                }
                for(int i=0;i<n;i++){
                    double f0=i/(double)n,f1=(i+1)/(double)n,w=widths[i],w1=widths[i+1];
                    Vec3 L=l[i],L1=l[i+1],R=rr[i],R1=rr[i+1];
                    // Contiguous 512px black galaxy; near-black remains dark
                    // at midday. Do not tint or gloss the stars.
                    uvQuad(L,L1,R1,R,tile,WHITE,WHITE,a*.99f,a*.99f,f0,f1,0,1);
                    // Narrow dark-violet thickness physically set in front and
                    // behind the aperture. Distinct rim depth without a giant
                    // opaque lip which used to read as metal cloth.
                    for(int sign:new int[]{-1,1}){
                        Vec3 z0=p.n().scale(sign*w*.067),z1=p.n().scale(sign*w1*.067);
                        Vec3 lipL=L.add(z0),lipL1=L1.add(z1),lipR=R.add(z0),lipR1=R1.add(z1);
                        uvQuad(L,L1,lipL1,lipL,tile,0xb6b2eb,neon,a*.86f,a*.85f,f0,f1,.1,.36);
                        uvQuad(lipR,lipR1,R1,R,tile,neon,0xb6b2eb,a*.85f,a*.86f,f0,f1,.64,.9);
                        Vec3 il=lipL.lerp(lipR,.038),il1=lipL1.lerp(lipR1,.038),ir=lipR.lerp(lipL,.038),ir1=lipR1.lerp(lipL1,.038);
                        uvQuad(lipL,lipL1,il1,il,10,hot,neon,a*.99f,a*.08f,f0,f1,.09,.91);
                        uvQuad(ir,ir1,lipR1,lipR,10,neon,hot,a*.08f,a*.99f,f0,f1,.09,.91);
                    }
                    // Saturated outer corona, feathered with vertex alpha so it
                    // resembles a light emission rather than a luminous slab.
                    Vec3 lo=L.subtract(p.v().scale(w*.28)),lo1=L1.subtract(p.v().scale(w1*.28));
                    Vec3 ro=R.add(p.v().scale(w*.28)),ro1=R1.add(p.v().scale(w1*.28));
                    uvQuad(lo,lo1,L1,L,10,neon,ice,0,a*.71f,f0,f1,.1,.8);
                    uvQuad(R,R1,ro1,ro,10,ice,neon,a*.71f,0,f0,f1,.1,.8);
                    // Irregular, hot lightning twigs leave the rim and end in
                    // space. Four independent gleams per fissure side.
                    if(i%7==3&&w>.06){
                        for(int sign:new int[]{-1,1}){
                            Vec3 root=sign<0?L:R;
                            double reachOut=w*(.58+.95*hash(i+sign,seed));
                            Vec3 tip=root.add(p.v().scale(sign*reachOut)).add(p.u().scale(reach*.072*(hash(i,seed)-.38))).add(p.n().scale(w*.21));
                            Vec3 fork=root.lerp(tip,.45).add(p.u().scale(reach*.030));
                            Vec3 next=fork.lerp(tip,.47).add(p.u().scale(-reach*.015));
                            beam(root,fork,Math.max(.006,w*.030),neon,a*.88f,4);
                            beam(root,fork,Math.max(.003,w*.011),hot,a*.97f,4);
                            beam(fork,next,Math.max(.004,w*.017),ice,a*.95f,4);
                            beam(next,tip,Math.max(.004,w*.009),ice,a*.84f,4);
                        }
                    }
                    if(i%5==2&&w>.06){
                        // Real minute parallax sparks above both faces; stars
                        // remain visible regardless of the camera side.
                        Vec3 at=L.lerp(R,.15+.70*hash(i,seed+11));
                        double q=Math.max(.017,breadth*(.022+.025*hash(seed,i)));
                        for(int sign:new int[]{-1,1}){
                            Vec3 star=at.add(p.n().scale(sign*w*.092));
                            beam(star.subtract(p.u().scale(q)),star.add(p.u().scale(q)),q*.17,WHITE,a*.97f,4);
                            beam(star.subtract(p.v().scale(q*.64)),star.add(p.v().scale(q*.64)),q*.17,hot,a*.93f,4);
                        }
                    }
                }
                // A welded 3-D luminous tube on each bank is the brightest
                // coherent contour when viewed edge-on as well as head-on.
                filament(l,p,rimWidths,ice,a*.99f);
                filament(rr,p,rimWidths,ice,a*.99f);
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



