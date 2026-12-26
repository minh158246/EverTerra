package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import static com.everterra.next.client.OlympusBossRenderer.Frame.*;

/** Original 512px spectral atlas, real curved world-space surfaces and actual
 * encounter time. No framebuffer shaders, no camera-sized overlay. */
final class OlympusBossSpectralVisual {
    static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("everterra_next","textures/effect/olympus_boss_spectral_atlas.png");
    private static final double PI=Math.PI,TAU=2*PI;
    private static final Vec3 UP=new Vec3(0,1,0);
    private static Vec3 p(double x,double y,double z){return new Vec3(x,y,z);}
    private static Vec3 side(Vec3 d){return p(-d.z,0,d.x);}
    private static Vec3 turn(Vec3 d,double angle){return p(d.x*Math.cos(angle)-d.z*Math.sin(angle),0,d.x*Math.sin(angle)+d.z*Math.cos(angle));}
    private static double hash(int k,int i){double t=Math.sin(k*78.32+i*137.61)*13656.42;return t-Math.floor(t);}
    private static final int GOLD=0xffcf77,COPPER=0xf7a143,TEAL=0x68e9dc,PURPLE=0xca92ff,BLUE=0x7cb7ff,WHITE=0xfff5e9,RED=0xff7287;
    static void draw(PoseStack.Pose pose,VertexConsumer v,OlympusBossRenderer.Frame f,Vec3 eye){
        Tex t=new Tex(pose,v,eye);
        if(f.intro()>0){intro(t,f);return;}
        if(!f.casting())return;
        double w=f.warm(),s=f.hit(),r=f.recovery(),fade=1-ease(r);
        Vec3 o=f.origin().subtract(f.pos()).add(0,.17,0),q=f.target().subtract(f.pos()).add(0,.17,0),d=f.direction(),n=side(d);
        boolean active=f.striking();double age=f.age();
        if(!f.chaos()){
            switch(f.attack()){
                case 0,6 -> {if(active){t.scythe(o,d,7.5,-1.265+2.53*s,age,fade,GOLD);if(f.attack()==6)t.clock(o,2.6,-age*.05,.7,TEAL);}}
                case 1 -> {if(active)t.floorScar(o,d,11,1.18,.85*fade,age,GOLD);}
                case 2 -> {if(active){double dist=Math.min(9,1.8+f.tick()-f.windup());t.stream(o.add(d.scale(Math.max(0,dist-4))).add(0,.8,0),o.add(d.scale(dist)).add(0,1.2,0),1.1,age,1,3,GOLD);}}
                case 3 -> {for(int k:new int[]{-1,1})for(int j=0;j<3;j++){Vec3 c=o.add(n.scale(k*3)).add(d.scale(2.2+j*4.4)).add(0,.06,0);
                        t.clock(c,1.20,k*age*.08,.60*fade,k<0?TEAL:GOLD);if(active)t.disk(c.add(0,2.7,0),n,UP,.87,0,age*.1*k,2,k<0?TEAL:GOLD,.68);}}
                case 4 -> {t.clock(q,2.72,active?-age*.14:w*TAU,.66*fade,GOLD);if(active){for(int j=0;j<4;j++){Vec3 axis=turn(d,j*PI/2+age*.02);t.rift(q.add(axis.scale(1.7)).add(0,1.15,0),axis,.76,2.10,s,age+j*3,TEAL,.61);}}}
                case 5 -> {t.clock(q,.96,-age*.10,.80*fade,TEAL);t.stream(o.add(0,3.8,0),q.add(0,1.05,0),.34,age,fade*.68,3,TEAL);}
                case 7 -> {t.clock(o,4.3,-age*.06,.70*fade,GOLD);if(active)for(int k=-1;k<=1;k++)t.floorScar(o,turn(d,k*PI/4),Math.min(13,3+s*26*.65),.69,fade*.78,age+k*9,GOLD);}
                case 8 -> {t.stream(q.add(0,1.0,0),o.add(0,3.6,0),.64,age,fade*.80,3,TEAL);if(active)t.stream(q.add(0,1.6,0),o.add(0,4.15,0),.25,-age,fade*.65,0,PURPLE);}
                case 9 -> {double a=f.tick()-f.windup();if(active&&a<5)t.scythe(o,d,8,-1.36+2.72*clamp(a/5),age,fade,GOLD);
                           else if(active&&a>=20&&a<25)t.scythe(o,d.scale(-1),9,1.48-2.96*clamp((a-20)/5),age,fade,RED);
                           t.clock(o,3.7,age*.05,.60*fade,a>=20?RED:GOLD);}
            }
            return;
        }
        switch(f.attack()){
            case 0 -> {if(active)t.stream(o.add(0,1.05,0),o.add(d.scale(24)).add(0,1.05,0),1.22,age,fade*.97,3,BLUE);}
            case 1 -> t.blackhole(q.add(0,1.10,0),d,2.75,age,w,active,fade,PURPLE);
            case 2 -> {if(active)for(int k=-1;k<=1;k++){Vec3 axis=turn(d,k*Math.toRadians(22));double dist=Math.min(22,1+(f.tick()-f.windup())*.73);Vec3 c=o.add(axis.scale(dist)).add(0,1.05,0);
                         t.star(c,.68,age,fade,BLUE);t.stream(c.subtract(axis.scale(4)),c,.48,age,fade*.90,3,PURPLE);}}
            case 3 -> {for(int k:new int[]{-1,1}){Vec3 c=q.add(n.scale(k*6)).add(0,1.35,0);t.blackhole(c,d,3.35,age*k,w,active,fade,k<0?BLUE:PURPLE);}}
            case 4 -> {double elapsed=f.tick()-f.windup();for(int k=0;k<3;k++){Vec3 c=k==0?q:q.add(n.scale(k==1?5:-5)).add(d.scale(3));double impact=k*16,progress=active?clamp((elapsed-impact+7)/8):0;
                        if(!active||elapsed<impact+7){Vec3 meteor=c.add(0,Math.max(1.4,10.2-9*progress),0);
                            t.star(meteor,1.15,age+k*7,fade,k==1?BLUE:PURPLE);
                            t.stream(meteor.add(0,5.4,0),meteor,1.0,age,fade*.9,3,k==1?BLUE:PURPLE);}
                        if(active&&elapsed>=impact&&elapsed<impact+14){double blow=clamp((elapsed-impact)/14);t.disk(c.add(0,.40+blow*.7,0),d,n,2.60*(.3+.7*blow),.1,age*.1,1,PURPLE,(1-blow)*.89);}}}
            case 5 -> {if(active)for(int k=0;k<3;k++){Vec3 c=o.add(d.scale(3.7+k*4.5)).add(0,2.0,0);
                         t.rift(c,d,7.8,2.5,.8,age+k*8,BLUE,.41*fade);}}
            case 7 -> {for(int k:new int[]{-1,1}){Vec3 x=turn(d,k*PI/4);Vec3 c=q.add(x.scale(2.4)).add(0,1.55,0);
                         t.rift(c,x,7.5,2.3,w,age*k,k<0?BLUE:PURPLE,fade*.85);double a=f.tick()-f.windup();
                         if(active&&(k<0?a<14:a>=18))t.stream(q.subtract(x.scale(9)).add(0,1.05,0),q.add(x.scale(9)).add(0,1.05,0),.82,age,fade*.87,3,k<0?BLUE:PURPLE);}}
            case 8 -> {for(int k=-1;k<=1;k++){Vec3 c=q.add(n.scale(k*4));t.disk(c.add(0,.06,0),d,n,2.2,0,age*.03,0,PURPLE,fade*(active?.78:.35));if(active)t.rift(c.add(0,.85,0),d,2.2,1.7,.85,age+k*12,BLUE,.65*fade);}}
            case 10 -> {t.rift(o.add(0,2.45,0),d,3.2,4.1,w,age,BLUE,.92*fade);t.rift(q.add(0,2.45,0),d,3.2,4.1,w,-age,PURPLE,.92*fade);
                         if(active&&f.tick()-f.windup()>=12)t.disk(q.add(0,.38,0),d,n,Math.min(7,2+(f.tick()-f.windup()-11)*1.2),.04,age*.04,1,BLUE,.70*fade);}
            case 11 -> {double open=.46+.54*ease(w);for(int k=0;k<3;k++){
                            Vec3 center=q.add(n.scale((k-1)*6)).add(0,6.7+k*3.5,0);Vec3 axis=turn(d,k*.84+age*.014);
                            Vec3 slope=side(axis).scale(Math.cos(.50+k*.29)).add(0,Math.sin(.50+k*.29),0);
                            t.disk(center,axis,slope,5.4*open,1.1,age*(k%2==0?.022:-.026),k==1?0:1,k==1?BLUE:PURPLE,.66*fade);
                        }
                        for(int k:new int[]{-1,1}){Vec3 c=q.add(n.scale(k*(8.5-2*ease(s)))).add(0,3.8,0);
                            t.rift(c,n,14,7.2,open,age*k,k<0?BLUE:PURPLE,fade*.36);}}
        }
    }
    private static void intro(Tex t,OlympusBossRenderer.Frame f){
        double p=f.introProgress(),age=f.age(),open=ease(p*1.35),close=1-ease((p-.87)/.13);
        Vec3 o=f.ritualAnchor().subtract(f.pos()),c=p(0,.15,0),d=p(0,0,1),n=p(1,0,0);
        if(!f.chaos()){
            t.clock(c,5.2*open,.14*age,close*.85,GOLD);
            t.clock(c.add(0,.12,0),3.7*open,-.16*age,close*.88,TEAL);
            for(int j=0;j<3;j++){Vec3 axis=turn(d,j*TAU/3+age*.03);Vec3 at=c.add(axis.scale(3.3)).add(0,1.3+1.4*open,0);
                t.disk(at,side(axis),UP,1.45*open,0,age*.11*(j==1?-1:1),2,j==1?TEAL:GOLD,.82*close);}
            t.stream(o.add(0,.6,0),c.add(0,1+3*p,0),.65*open,age,close*.9,3,GOLD);
        }else{
            t.rift(c.add(0,4.6*open,0),d,7.7*open,9*open,open,age,PURPLE,.86*close);
            t.blackhole(c.add(0,2.7,0),d,3.8*open,age,p,true,close,BLUE);
            for(int k=0;k<3;k++){Vec3 axis=turn(d,k*2.4+age*.02);t.disk(c.add(0,3.1+k*.33,0),axis,side(axis).scale(.53).add(0,.84,0),4.1*open,1.2,age*.03,1,k==1?BLUE:PURPLE,.68*close);}
            t.stream(o.add(0,.5,0),c.add(0,2.9,0),.8*open,age,close*.9,0,BLUE);
        }
    }
    private record Tex(PoseStack.Pose pose,VertexConsumer v,Vec3 eye){
        void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,double u,double w,double U,double W,int material,int tint,double alpha){
            if(alpha<=.005)return;Vec3 n=b.subtract(a).cross(d.subtract(a)).normalize();if(n.lengthSqr()<1e-6)return;
            put(a,u,w,material,tint,alpha,n);put(b,U,w,material,tint,alpha,n);put(c,U,W,material,tint,alpha,n);put(d,u,W,material,tint,alpha,n);
            n=n.scale(-1);put(d,u,W,material,tint,alpha,n);put(c,U,W,material,tint,alpha,n);put(b,U,w,material,tint,alpha,n);put(a,u,w,material,tint,alpha,n);
        }
        void put(Vec3 q,double u,double w,int mat,int tint,double alpha,Vec3 n){
            float U=(float)((mat%2*256+2+252*clamp(u))/512.),W=(float)((mat/2*256+2+252*clamp(w))/512.);
            v.addVertex(pose,(float)q.x,(float)q.y,(float)q.z).setColor((Math.round((float)clamp(alpha)*255)<<24)|(tint&0xffffff)).setUv(U,W).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
        }
        void clock(Vec3 c,double r,double spin,double a,int tint){
            if(r<.08)return;Vec3 u=p(Math.cos(spin),0,Math.sin(spin)).scale(r),w=side(u);
            quad(c.subtract(u).subtract(w),c.add(u).subtract(w),c.add(u).add(w),c.subtract(u).add(w),0,0,1,1,2,tint,a);
        }
        Vec3 plane(Vec3 c,Vec3 u,Vec3 w,double r,double angle,double size,double warp){return c.add(u.scale(Math.cos(angle)*r*size)).add(w.scale(Math.sin(angle)*r*size)).add(u.cross(w).scale(warp*r*r*Math.sin(angle*3)));}
        void disk(Vec3 c,Vec3 u,Vec3 w,double radius,double warp,double spin,int mat,int tint,double alpha){
            if(radius<.04||alpha<.01)return;
            int n=40,bands=4;
            for(int j=0;j<bands;j++)for(int i=0;i<n;i++){
                double a=i*TAU/n,b=(i+1)*TAU/n,r=j/(double)bands,R=(j+1)/(double)bands;
                Vec3 A=plane(c,u,w,r,a,radius,warp),B=plane(c,u,w,R,a,radius,warp),C=plane(c,u,w,R,b,radius,warp),D=plane(c,u,w,r,b,radius,warp);
                Vec3 normal=B.subtract(A).cross(D.subtract(A)).normalize();if(normal.lengthSqr()<1e-4)normal=u.cross(w).normalize();
                radial(A,r,a+spin,mat,tint,alpha,normal);radial(B,R,a+spin,mat,tint,alpha,normal);radial(C,R,b+spin,mat,tint,alpha,normal);radial(D,r,b+spin,mat,tint,alpha,normal);
                normal=normal.scale(-1);radial(D,r,b+spin,mat,tint,alpha,normal);radial(C,R,b+spin,mat,tint,alpha,normal);radial(B,R,a+spin,mat,tint,alpha,normal);radial(A,r,a+spin,mat,tint,alpha,normal);
            }
        }
        void radial(Vec3 p,double r,double a,int mat,int tint,double alpha,Vec3 n){put(p,.5+.5*r*Math.cos(a),.5+.5*r*Math.sin(a),mat,tint,alpha,n);}
        void blackhole(Vec3 c,Vec3 d,double r,double age,double warm,boolean active,double fade,int tint){
            double size=r*(.30+.70*ease(warm)),vis=eye==null?1:ease((eye.distanceTo(c)-.30)/1.4);
            Vec3 u=turn(d,.4+age*.012),w=side(u).scale(.73).add(0,.68,0);
            disk(c,u,w,size,.48*size,age*.09,1,tint,.82*fade*vis);
            disk(c,turn(d,-.7-age*.012),UP,size*.82,.18*size,-age*.12,1,BLUE,.48*fade*vis);
            if(active){for(int k=0;k<3;k++){Vec3 a=c.add(u.cross(w).scale((k-1)*size*.55));disk(a,u,w,size*(1.05+.16*k),.43*size,age*(k%2==0?.03:-.04),0,k==1?PURPLE:BLUE,.24*fade*vis);}
                torus(c,u,w,size*.77,size*.12,age*.06,PURPLE,.80*fade*vis);
                torus(c,turn(d,-.6),UP,size*.63,size*.10,-age*.07,BLUE,.65*fade*vis);
            }
        }
        Vec3 torusPoint(Vec3 c,Vec3 u,Vec3 w,double rad,double thick,double a,double b){
            Vec3 n=u.cross(w).normalize(),axis=u.scale(Math.cos(a)).add(w.scale(Math.sin(a)));
            double twist=.44*Math.sin(a*3),r=rad*(1+.085*Math.sin(a*4));
            return c.add(axis.scale(r+thick*Math.cos(b))).add(n.scale(thick*Math.sin(b)+twist));
        }
        void torus(Vec3 c,Vec3 u,Vec3 w,double rad,double thick,double age,int tint,double alpha){
            int N=44,M=7;for(int i=0;i<N;i++)for(int j=0;j<M;j++){
                double a=i*TAU/N,b=(i+1)*TAU/N,s=j*TAU/M,T=(j+1)*TAU/M;
                Vec3 A=torusPoint(c,u,w,rad,thick,a,s),B=torusPoint(c,u,w,rad,thick,b,s),C=torusPoint(c,u,w,rad,thick,b,T),D=torusPoint(c,u,w,rad,thick,a,T);
                double x=((i/(double)N+age)%1+1)%1,X=Math.min(1,x+1./N);
                quad(A,B,C,D,x,j/(double)M,X,(j+1)/(double)M,0,tint,alpha*(.65+.35*Math.sin(a*3+age*3)));
            }
        }
        void stream(Vec3 from,Vec3 to,double width,double age,double alpha,int mat,int tint){
            Vec3 axis=to.subtract(from);if(axis.lengthSqr()<.01)return;Vec3 n=axis.normalize(),u=n.cross(Math.abs(n.y)>.9?p(1,0,0):UP).normalize(),w=n.cross(u);
            int N=24;
            for(int ribbon=0;ribbon<3;ribbon++)for(int j=0;j<N;j++){
                double a=j/(double)N,b=(j+1)/(double)N,fa=Math.sin(a*PI),fb=Math.sin(b*PI);
                double x=a*TAU*1.5+age*.08+ribbon*TAU/3,y=b*TAU*1.5+age*.08+ribbon*TAU/3;
                Vec3 A=from.add(axis.scale(a)).add(u.scale(Math.cos(x)*width*.23*fa)).add(w.scale(Math.sin(x)*width*.23*fa)),
                    B=from.add(axis.scale(b)).add(u.scale(Math.cos(y)*width*.23*fb)).add(w.scale(Math.sin(y)*width*.23*fb));
                Vec3 wa=u.scale(Math.sin(x)*width*(.18+.30*fa)).add(w.scale(Math.cos(x)*width*(.18+.30*fa))),
                    wb=u.scale(Math.sin(y)*width*(.18+.30*fb)).add(w.scale(Math.cos(y)*width*(.18+.30*fb)));
                // Segmented camera-near fade avoids a full-screen triangular plane when
                // the player is the locked beam/tether target. Far surfaces remain vivid.
                Vec3 ab=B.subtract(A);double near=eye==null?1:ease((eye.distanceTo(A.add(ab.scale(ab.lengthSqr()<.00001?0:clamp(eye.subtract(A).dot(ab)/ab.lengthSqr()))))-width*.68-.50)/1.45);
                if(near>.012)quad(A.subtract(wa),B.subtract(wb),B.add(wb),A.add(wa),a,.16,b,.84,mat,tint,alpha*(.72-.12*ribbon)*near);
            }
        }
        void floorScar(Vec3 o,Vec3 d,double length,double width,double alpha,double age,int tint){
            Vec3 n=side(d);int N=22;
            for(int j=0;j<N;j++){double a=j/(double)N,b=(j+1)/(double)N;
                Vec3 A=o.add(d.scale(a*length)).add(n.scale((hash(j,7)-.5)*width*.38)),B=o.add(d.scale(b*length)).add(n.scale((hash(j+1,7)-.5)*width*.38));
                double s=(.54+.4*Math.sin(a*PI))*width,S=(.54+.4*Math.sin(b*PI))*width;
                quad(A.add(n.scale(s)),B.add(n.scale(S)),B.subtract(n.scale(S)),A.subtract(n.scale(s)),a,.15,b,.85,3,tint,alpha*.70);
            }
        }
        void scythe(Vec3 o,Vec3 d,double radius,double angle,double age,double fade,int tint){
            for(int layer=0;layer<2;layer++)for(int i=0;i<20;i++){
                double u=i/20.,v=(i+1)/20.,a=angle-.77+1.54*u-layer*.18,b=angle-.77+1.54*v-layer*.18;
                double q=Math.sin(u*PI),r=Math.sin(v*PI);Vec3 x=turn(d,a),y=turn(d,b);
                Vec3 A=o.add(x.scale(radius*(.65+.31*q))).add(0,.31+2.12*q+layer*.15,0),B=o.add(y.scale(radius*(.65+.31*r))).add(0,.31+2.12*r+layer*.15,0);
                quad(A,B,B.subtract(y.scale(.35+.72*r)),A.subtract(x.scale(.35+.72*q)),u,.1,v,.9,3,tint,fade*(.72-layer*.20));
            }
        }
        Vec3 riftPoint(Vec3 c,Vec3 h,double width,double height,double u,double w,double age){
            double shape=Math.pow(Math.max(0,Math.sin(u*PI)),.70),fracture=(hash((int)Math.round(u*32),3)-.5)*height*.14;
            return c.add(h.scale((u-.5)*width)).add(0,(w-.5)*(height*shape+fracture),0).add(side(h).scale(.28*Math.sin(u*13+age*.035)*shape*(.45+Math.abs(w-.5))));
        }
        void rift(Vec3 c,Vec3 d,double width,double height,double open,double age,int tint,double alpha){
            if(width<.06||height<.06)return;Vec3 h=side(d);
            double visibility=eye==null?1:ease(Math.max(Math.abs(eye.subtract(c).dot(d))-.22,eye.distanceTo(c)-Math.max(width,height)*.48)/.82);
            if(visibility<.01)return;double k=.55+.45*ease(open);
            int N=30,M=7;
            for(int i=0;i<N;i++)for(int j=0;j<M;j++){
                double u=i/(double)N,U=(i+1)/(double)N,v=j/(double)M,V=(j+1)/(double)M;
                quad(riftPoint(c,h,width*k,height*k,u,v,age),riftPoint(c,h,width*k,height*k,U,v,age),
                    riftPoint(c,h,width*k,height*k,U,V,age),riftPoint(c,h,width*k,height*k,u,V,age),u,v,U,V,0,tint,alpha*visibility);
            }
        }
        void star(Vec3 c,double radius,double age,double alpha,int tint){
            if(eye!=null&&eye.distanceTo(c)<radius+.22)return;
            for(int j=0;j<12;j++)for(int i=0;i<20;i++){
                double a=-PI/2+j*PI/12,b=-PI/2+(j+1)*PI/12,u=i*TAU/20+age*.08,w=(i+1)*TAU/20+age*.08;
                quad(starPoint(c,radius,a,u),starPoint(c,radius,b,u),starPoint(c,radius,b,w),starPoint(c,radius,a,w),
                    i/20.,j/12.,(i+1)/20.,(j+1)/12.,3,tint,alpha);
            }
        }
        Vec3 starPoint(Vec3 c,double rad,double a,double b){double r=rad*(.95+.09*Math.sin(a*7+b*5));return c.add(Math.cos(a)*r*Math.cos(b),Math.sin(a)*r,Math.cos(a)*r*Math.sin(b));}
    }
}

