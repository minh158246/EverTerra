package com.everterra.next.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** Small native 3-D tessellator used only by Aion. All shapes have real
 * thickness in world/hand coordinates; no camera-facing skill sprites. */
final class AionGeometry {
    static final int IVORY=0xeae6dc, SILVER=0xaebbc9, GOLD=0xd9b45f, CYAN=0x43d9f5,
        BLUE=0x3558ce, INDIGO=0x19152e, VIOLET=0x9c59e8, WHITE=0xf4fbff, DARK=0x121a35,
        PALE=0xa6f5ff, MID=0x3d81bc, ASH=0x98a4b4, AMBER=0xe0bc87;
    static final Vec3 X=new Vec3(1,0,0),Y=new Vec3(0,1,0),Z=new Vec3(0,0,1);
    static final double TAU=2*Math.PI;
    private AionGeometry(){}
    static Vec3 p(double x,double y,double z){return new Vec3(x,y,z);}
    static double clamp(double v){return Math.clamp(v,0,1);}
    static double smooth(double v){v=clamp(v);return v*v*(3-2*v);}
    static double window(double f,double rise,double fall){return smooth(f/rise)*smooth((1-f)/fall);}
    static int mix(int a,int b,double f){
        f=clamp(f);int r=(int)((a>>16&255)*(1-f)+(b>>16&255)*f),g=(int)((a>>8&255)*(1-f)+(b>>8&255)*f),q=(int)((a&255)*(1-f)+(b&255)*f);
        return r<<16|g<<8|q;
    }
    static int shade(int c,double f){return ((int)Math.min(255,(c>>16&255)*f)<<16)|((int)Math.min(255,(c>>8&255)*f)<<8)|(int)Math.min(255,(c&255)*f);}
    static Vec3 rot(Vec3 q,double ax,double ay,double az){
        double x=q.x,y=q.y,z=q.z,c=Math.cos(ax),s=Math.sin(ax);
        double yy=y*c-z*s,zz=y*s+z*c;y=yy;z=zz;c=Math.cos(ay);s=Math.sin(ay);
        double xx=x*c+z*s;zz=-x*s+z*c;x=xx;z=zz;c=Math.cos(az);s=Math.sin(az);
        return p(x*c-y*s,x*s+y*c,z);
    }
    static Vec3 point(Vec3 c,Vec3 u,Vec3 w,double a,double r){return c.add(u.scale(Math.cos(a)*r)).add(w.scale(Math.sin(a)*r));}
    static void vertex(Matrix4fc m,VertexConsumer v,Vec3 p,int c,float a){
        v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor((c>>16&255)/255f,(c>>8&255)/255f,(c&255)/255f,a);
    }
    static void quad(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float op){
        if(op<=.006f)return;if(AionMaterialPass.quad(v,a,b,c,d,color,op))return;
        vertex(m,v,a,color,op);vertex(m,v,b,color,op);vertex(m,v,c,color,op);vertex(m,v,d,color,op);
    }
    static void mapped(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float op,double from,double to){if(op<=.006f)return;if(AionMaterialPass.quad(v,a,b,c,d,color,op,from,to))return;quad(m,v,a,b,c,d,color,op);}
    static void tri(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,int color,float op){quad(m,v,a,b,c,c,color,op);}
    /** Rectangular-section beam with two material shades and end caps. */
    static void bar(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double width,int color,float op){
        Vec3 d=b.subtract(a);if(d.lengthSqr()<1e-9||width<.001||op<=.006f)return;
        Vec3 u=d.cross(Math.abs(d.normalize().y)>.88?X:Y).normalize().scale(width*.5),w=d.cross(u).normalize().scale(width*.5);
        Vec3[] q={u.add(w),u.subtract(w),u.scale(-1).subtract(w),w.subtract(u)};
        for(int i=0;i<4;i++){int j=(i+1)&3;quad(m,v,a.add(q[i]),a.add(q[j]),b.add(q[j]),b.add(q[i]),shade(color,i==0?1.03:i==1?.74:i==2?.59:.87),op);}
        quad(m,v,a.add(q[3]),a.add(q[2]),a.add(q[1]),a.add(q[0]),shade(color,.67),op);
        quad(m,v,b.add(q[0]),b.add(q[1]),b.add(q[2]),b.add(q[3]),shade(color,1.1),op);
    }
    /** Faceted octahedral crystal, including a bright and dark half. */
    static void crystal(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double h,Vec3 axis,int color,float op){
        if(r<=.002||h<=.002)return;
        axis=axis.lengthSqr()<.001?Y:axis.normalize();
        Vec3 u=axis.cross(Math.abs(axis.y)>.9?X:Y).normalize(),w=axis.cross(u).normalize();
        Vec3 top=c.add(axis.scale(h)),bot=c.subtract(axis.scale(h));int n=6;
        for(int i=0;i<n;i++){Vec3 a=point(c,u,w,i*TAU/n,r),b=point(c,u,w,(i+1)*TAU/n,r);int s=shade(color,.58+.38*Math.sin((i+1)*.73)+.20);
            tri(m,v,top,a,b,s,op);tri(m,v,bot,b,a,shade(color,i%2==0?.70:.85),op);}
    }
    static void box(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 u,Vec3 w,Vec3 n,double x,double y,double z,int color,float op){
        Vec3[] b=new Vec3[8];for(int i=0;i<8;i++)b[i]=c.add(u.scale((i&1)==0?-x:x)).add(w.scale((i&2)==0?-y:y)).add(n.scale((i&4)==0?-z:z));
        int[][] f={{0,2,3,1},{4,5,7,6},{0,4,6,2},{1,3,7,5},{2,6,7,3},{0,1,5,4}};
        double[] s={.68,1.,.77,.87,1.08,.62};
        for(int i=0;i<6;i++)quad(m,v,b[f[i][0]],b[f[i][1]],b[f[i][2]],b[f[i][3]],shade(color,s[i]),op);
    }
    /** Extruded radial arc: top and underside plus inner/outer curved walls. */
    static void arc(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 u,Vec3 w,double r,double width,double depth,double start,double span,int steps,int color,float op){
        if(r<=.001||width<=.001||op<=.006f)return;
        Vec3 n=u.cross(w).normalize().scale(depth*.5);
        double inside=Math.max(.002,r-width*.5),outside=r+width*.5;
        for(int i=0;i<steps;i++){
            double a=start+span*i/steps,b=start+span*(i+1)/steps;
            Vec3 ai=point(c,u,w,a,inside),bi=point(c,u,w,b,inside),ao=point(c,u,w,a,outside),bo=point(c,u,w,b,outside);
            mapped(m,v,ao.add(n),bo.add(n),bi.add(n),ai.add(n),color,op,(double)i/steps,(double)(i+1)/steps);
            mapped(m,v,ai.subtract(n),bi.subtract(n),bo.subtract(n),ao.subtract(n),shade(color,.72),op,(double)i/steps,(double)(i+1)/steps);
            mapped(m,v,ao.subtract(n),bo.subtract(n),bo.add(n),ao.add(n),shade(color,.90),op,(double)i/steps,(double)(i+1)/steps);
            mapped(m,v,ai.add(n),bi.add(n),bi.subtract(n),ai.subtract(n),shade(color,.74),op,(double)i/steps,(double)(i+1)/steps);
            if(i==0)quad(m,v,ai.subtract(n),ao.subtract(n),ao.add(n),ai.add(n),shade(color,1.05),op);
            if(i==steps-1)quad(m,v,bi.subtract(n),bi.add(n),bo.add(n),bo.subtract(n),shade(color,.85),op);
        }
    }
    /** Multiple raised clock tracks; structural gold only on the thin engraved rim. */
    static void dial(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 u,Vec3 w,double r,double spin,int col,float op,boolean hands){
        double width=Math.max(.018,r*.035),dep=Math.max(.012,r*.023);Vec3 normal=u.cross(w).normalize();
        for(int k=0;k<4;k++)arc(m,v,c,u,w,r,width*1.5,dep*1.4,spin+k*TAU/4,TAU/4-.08,14,IVORY,op*.86f);
        arc(m,v,c.add(normal.scale(dep)),u,w,r*.94,width*.52,dep*.55,0,TAU,48,col,op);
        arc(m,v,c.subtract(normal.scale(dep*.7)),u,w,r*1.04,width*.38,dep*.7,spin*.3,TAU,48,GOLD,op*.66f);
        for(int j=0;j<12;j++){
            double a=spin+j*TAU/12;Vec3 q=point(c,u,w,a,r*.87),p=point(c,u,w,a,j%3==0?r*.69:r*.80);
            bar(m,v,p,q,width*(j%3==0?1.35:.72),j%3==0?WHITE:SILVER,op);
        }
        if(hands){
            bar(m,v,c,point(c,u,w,spin*1.7,r*.76),width*.86,WHITE,op);
            bar(m,v,c,point(c,u,w,-spin*.83+.9,r*.44),width*1.3,col,op);
            crystal(m,v,c,r*.10,r*.13,normal,col,op);
        }
    }
    /** Open curved hemispherical shell with independent orbiting meridians. */
    static void shell(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double spin,int color,float op,int detail){
        if(r<.05)return;
        for(int i=0;i<detail;i++){
            double q=i*TAU/detail+spin;Vec3 u=p(Math.cos(q),0,Math.sin(q));
            arc(m,v,c,u,Y,r,r*.030,r*.016,.08,Math.PI-.16,18,color,op*.57f);
            if(i%2==0)arc(m,v,c,u,Y,r*.93,r*.013,r*.008,.10,Math.PI-.20,14,WHITE,op*.40f);
        }
        for(int j=0;j<3;j++){
            double angle=(j+.65)*Math.PI/7,rr=r*Math.cos(angle),y=r*Math.sin(angle);if(rr<.1)continue;
            for(int i=0;i<3;i++)arc(m,v,c.add(0,y,0),X,Z,rr,r*.025,r*.018,spin*(1-.4*j)+i*TAU/3,TAU/3-.14,16,color,op*.58f);
        }
        arc(m,v,c,X,Z,r,r*.055,r*.026,0,TAU,64,color,op*.82f);
    }
    static void shock(Matrix4fc m,VertexConsumer v,Vec3 base,double radius,double f,int col,float op){
        if(f<0||f>1)return;f=smooth(f);
        double r=radius*(.14+.86*f),h=Math.max(.12,radius*.14*(1-f));float a=op*(float)(1-f*.7);
        for(int i=0;i<4;i++)arc(m,v,base.add(0,h*(1+i*.33),0),X,Z,r*(1-i*.04),radius*.035,h*.34,i*TAU/4,TAU/4-.08,15,i==0?WHITE:col,a*(1-i*.16f));
        for(int k=0;k<8;k++){double q=k*TAU/8;Vec3 u=p(Math.cos(q),0,Math.sin(q));arc(m,v,base,u,Y,r,radius*.015,radius*.009,.04,1.38,12,col,a*.35f);}
    }
    static void trail(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 u,Vec3 w,double r,double start,double span,double width,int primary,float op){
        arc(m,v,c,u,w,r,width,width*.42,start,span,28,primary,op*.74f);
        arc(m,v,c,u,w,r+width*.42,width*.16,width*.20,start,span,28,WHITE,op);
        arc(m,v,c,u,w,r-width*.5,width*.30,width*.14,start+.12,span*.90,24,mix(primary,BLUE,.46),op*.57f);
    }
    /** Silhouette visible both from eye height and overhead; ghost is an illustration,
     * not an independently damaging entity. */
    static void ghost(Matrix4fc m,VertexConsumer v,Vec3 c,double angle,double scale,double stride,int color,float op,boolean weapon){
        Vec3 d=p(Math.cos(angle),0,Math.sin(angle)),side=p(-d.z,0,d.x);
        box(m,v,c.add(0,1.58*scale,0),side,Y,d,.22*scale,.22*scale,.22*scale,color,op*.67f);
        box(m,v,c.add(0,1.08*scale,0),side,Y,d,.28*scale,.30*scale,.15*scale,color,op*.49f);
        for(int i=-1;i<=1;i+=2){
            Vec3 shoulder=c.add(0,1.30*scale,0).add(side.scale(.40*scale*i));Vec3 hand=shoulder.add(0,-.50*scale,0).add(d.scale(stride*i*.38*scale));
            bar(m,v,shoulder,hand,.20*scale,color,op*.62f);
            Vec3 hip=c.add(0,.82*scale,0).add(side.scale(i*.15*scale)),foot=hip.add(d.scale(stride*i*.38*scale)).add(0,-.74*scale,0);
            bar(m,v,hip,foot,.22*scale,color,op*.58f);
            if(weapon&&i==1){Vec3 a=hand.add(d.scale(.2*scale)).add(0,.68*scale,0);
                bar(m,v,hand,a,.045*scale,WHITE,op);trail(m,v,a,side,Y,.52*scale,.20,2.08,.13*scale,CYAN,op);}
        }
        bar(m,v,c.add(0,1.4*scale,0).add(d.scale(.17*scale)),c.add(0,.83*scale,0).add(d.scale(.17*scale)),.04*scale,WHITE,op*.79f);
    }
    static void hourglass(Matrix4fc m,VertexConsumer v,Vec3 c,double radius,double height,double tilt,double phase,int color,float op){
        Vec3 u=rot(X,0,0,tilt),w=Z,n=u.cross(w).normalize().scale(-1);
        Vec3 top=c.add(n.scale(height*.5)),bottom=c.subtract(n.scale(height*.5));
        for(int k=0;k<8;k++){
            double a=k*TAU/8+phase,b=(k+1)*TAU/8+phase;
            Vec3 t0=point(top,u,w,a,radius),t1=point(top,u,w,b,radius),b0=point(bottom,u,w,a,radius),b1=point(bottom,u,w,b,radius),w0=point(c,u,w,a,radius*.12),w1=point(c,u,w,b,radius*.12);
            quad(m,v,t0,t1,w1,w0,color,op*.15f);quad(m,v,w0,w1,b1,b0,color,op*.15f);
            bar(m,v,t0,w0,radius*.045,PALE,op*.75f);bar(m,v,w0,b0,radius*.045,color,op*.86f);
            crystal(m,v,t0,radius*.095,radius*.22,n,IVORY,op*.86f);
            bar(m,v,point(top,u,w,a,radius*1.07),point(bottom,u,w,a,radius*1.07),radius*.033,SILVER,op*.64f);
        }
        for(Vec3 q:new Vec3[]{top,bottom})arc(m,v,q,u,w,radius,radius*.15,radius*.11,phase,TAU,28,IVORY,op*.92f);
        for(int i=0;i<18;i++){
            double f=(i*.618+phase*.20)%1;if(f<0)f+=1;
            Vec3 at=c.add(n.scale((.5-f)*height*.82)).add(u.scale(Math.sin(i*2.4+phase)*radius*.11)).add(w.scale(Math.cos(i*2.4+phase)*radius*.11));
            crystal(m,v,at,radius*.037,radius*.09,n,i%3==0?ASH:WHITE,op*.83f);
        }
    }
}
