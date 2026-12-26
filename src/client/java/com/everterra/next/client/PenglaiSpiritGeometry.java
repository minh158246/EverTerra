package com.everterra.next.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** Original sculpted jade, nacre and silk-light motifs. Geometry has depth,
 * variable opacity and motion, and preserves the user's line of sight. */
public final class PenglaiSpiritGeometry {
    private static final double TAU=2*Math.PI;
    private static final int BLUE=0x85e6f8,JADE=0x64dab6,IVORY=0xe7ffdd,GOLD=0xffd99c;
    private static final int[] ISLAND={0x8de8ba,0x8bd5f4,0xeed8a3};
    private PenglaiSpiritGeometry(){}
    private static double sat(double x){return Math.clamp(x,0,1);}
    private static double ease(double x){x=sat(x);return x*x*(3-2*x);}
    private static Vec3 point(Vec3 c,double a,double r,double y){return c.add(Math.cos(a)*r,y,Math.sin(a)*r);}
    public static void draw(Matrix4fc m,VertexConsumer v,int kind,int island,Vec3 c,Vec3 bearing,double t,int duration){
        double fade=kind<=2?Math.min(ease(t/8),ease((duration-t)/12)):1;
        if(fade<=0)return;
        if(kind==0){ward(m,v,c,bearing,t,fade);return;}
        if(kind==1){elixir(m,v,c,t,fade);return;}
        if(kind==2||kind==3){altar(m,v,c,Math.clamp(island,0,2),t,kind==2,fade);return;}
        // A refined hovering jade seal below the bearer, without obscuring combat.
        int col=island==3?BLUE:island==4?IVORY:ISLAND[Math.clamp(island,0,2)];
        for(int k=0;k<3;k++){
            double a=k*TAU/3+t*.023;
            Vec3 at=point(c,a,.69,.09);
            petal(m,v,at,a,.36,.16,.045,col,GOLD,.42);
        }
    }
    private static Vec3 dome(Vec3 c,double a,double lat,double r,double t){
        double ripple=1+.025*Math.sin(a*7+lat*6-t*.20)+.013*Math.cos(a*11-lat*5+t*.15);
        return point(c,a,r*Math.cos(lat)*ripple,.20+r*Math.sin(lat)*ripple);
    }
    private static void ward(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 bearing,double t,double fade){
        double r=1.72*(.84+.16*ease(t/13));double sweep=.5+.5*Math.sin(t*.085);
        // Translucent nacre shell built from actual curved quads; extremely
        // transparent between visible ridges so first-person remains playable.
        for(int j=0;j<12;j++)for(int i=0;i<44;i++){
            double a=i*TAU/44,b=(i+1)*TAU/44,l=j*Math.PI/24,L=(j+1)*Math.PI/24;
            double pattern=.5+.5*Math.sin(a*9+l*9-t*.11);
            double op=fade*(.022+.075*Math.pow(pattern,5)+.025*Math.sin(l));
            int col=(i+j)%9==0?IVORY:BLUE;
            quad(m,v,dome(c,a,l,r,t),dome(c,b,l,r,t),dome(c,b,L,r,t),dome(c,a,L,r,t),col,op,op*.55);
        }
        // Seven silky surface currents spiral upward, edged in white foam.
        for(int k=0;k<7;k++){
            Vec3 last=null,last2=null;
            for(int j=0;j<=35;j++){
                double f=j/35.,l=.03+f*1.52,a=k*TAU/7+f*2.25-t*.035;
                Vec3 x=dome(c,a,l,r+.014,t),y=dome(c,a+.085+.085*Math.sin(f*Math.PI),l,r+.021,t);
                if(last!=null){
                    double op=fade*(.22+.34*Math.sin(f*Math.PI))*(.58+.42*sweep);
                    quad(m,v,last,x,y,last2,BLUE,op,op*.35);
                    line(m,v,last,x,.019,IVORY,op*.95);
                }
                last=x;last2=y;
            }
        }
        // Horizontal directional arrow follows actual sanctuary bearing,
        // rather than decorative arrows that point randomly.
        if(bearing.lengthSqr()>.01){
            double a=Math.atan2(bearing.z,bearing.x);Vec3 at=point(c,a,1.65,.10);
            for(int k=0;k<3;k++){
                double d=.16+k*.33,opacity=fade*(.52+.44*Math.sin(t*.12-k*.8));
                Vec3 tip=point(at,a,d+.31,0),left=point(point(at,a,d,0),a+Math.PI/2,.19,0),right=point(point(at,a,d,0),a-Math.PI/2,.19,0);
                line(m,v,left,tip,.037,GOLD,opacity);line(m,v,right,tip,.037,IVORY,opacity);
            }
        }
        // An open shell scallop at the base, not generic concentric circles.
        for(int k=0;k<12;k++){
            double a=k*TAU/12+t*.012;Vec3 at=point(c,a,1.38,.06);
            petal(m,v,at,a,.28,.15,.11,JADE,IVORY,fade*.7);
        }
    }
    private static void elixir(Matrix4fc m,VertexConsumer v,Vec3 c,double t,double fade){
        double bloom=ease(t/20),unfold=.72+.28*Math.sin(t*.065);
        // A lotus of carved translucent petals rises around the player.
        for(int layer=0;layer<2;layer++){
            int count=layer==0?9:6;
            for(int k=0;k<count;k++){
                double a=k*TAU/count+layer*.34+(layer==0?1:-1)*t*.012;
                Vec3 at=point(c,a,.33+layer*.09,.12+layer*.22);
                petal(m,v,at,a,(layer==0?1.12:.84)*bloom,.29,.44*unfold,layer==0?JADE:IVORY,GOLD,fade*(.62-layer*.09));
            }
        }
        // Two hand-shaped silk-light ribbons climb the lotus, crossing and
        // fading in a soft double helix instead of health particles.
        for(int j=0;j<3;j++){
            Vec3 last=null,last2=null;
            for(int k=0;k<=40;k++){
                double f=k/40.,a=j*TAU/3+f*TAU*1.17-t*.053;
                double r=(.72+.38*Math.sin(f*Math.PI))*bloom,y=.12+2.2*f;
                Vec3 A=point(c,a,r,y),B=point(c,a+.20,r+.06,y+.08);
                if(last!=null){
                    double op=fade*.60*Math.sin(f*Math.PI);quad(m,v,last,A,B,last2,j==0?GOLD:JADE,op,op*.28);
                    line(m,v,last,A,.02,IVORY,op);
                }
                last=A;last2=B;
            }
        }
        // Tiny three-dimensional seed crystal at apex; not floating particle.
        crystal(m,v,c.add(0,2.35+.15*Math.sin(t*.1),0),.15*bloom,t*.038,GOLD,IVORY,fade*.8);
    }
    private static void altar(Matrix4fc m,VertexConsumer v,Vec3 c,int island,double t,boolean active,double fade){
        int col=ISLAND[island];double glow=active?fade: .46;
        double spread=active?.66+.48*ease(t/22):.55;
        // Three talisman tablets are solid jade crystals, suspended in an
        // upright rotating triangular formation above the stone sanctuary.
        for(int k=0;k<3;k++){
            double a=k*TAU/3+t*.026,alt=.44+.1*Math.sin(t*.07+k);
            Vec3 at=point(c,a,spread,alt);
            tablet(m,v,at,a+t*.014,.17,.35,col,GOLD,glow);
            if(active){
                Vec3 prev=null,prev2=null;
                for(int j=0;j<=25;j++){
                    double f=j/25.,y=2.55*f,w=.11+.08*Math.sin(f*Math.PI);
                    double h=a+f*1.65;
                    Vec3 A=point(c,h,spread*(1-.82*f),y+.12),B=point(c,h+w,spread*(1-.82*f)+.08,y+.18);
                    if(prev!=null){
                        double op=glow*(.22+.58*Math.sin(f*Math.PI));
                        quad(m,v,prev,A,B,prev2,col,op,op*.13);line(m,v,prev,A,.025,IVORY,op);
                    }
                    prev=A;prev2=B;
                }
            }
        }
        for(int k=0;k<8;k++){
            double a=k*TAU/8-t*.009;Vec3 at=point(c,a,.22,.02);
            petal(m,v,at,a,active?.85:.53,.16,active?.30:.10,col,IVORY,glow*.85);
        }
        if(active)crystal(m,v,c.add(0,1.25+1.35*ease(t/34),0),.22+.12*Math.sin(Math.PI*sat(t/55)),t*.051,col,GOLD,glow);
    }
    private static void tablet(Matrix4fc m,VertexConsumer v,Vec3 c,double a,double w,double h,int col,int rim,double op){
        Vec3 u=new Vec3(Math.cos(a),0,Math.sin(a)).scale(w),n=new Vec3(-Math.sin(a),0,Math.cos(a)).scale(.025);
        Vec3 A=c.subtract(u).add(0,-h,0),B=c.add(u).add(0,-h,0),C=c.add(u.scale(.86)).add(0,h,0),D=c.subtract(u.scale(.86)).add(0,h,0);
        quad(m,v,A.add(n),B.add(n),C.add(n),D.add(n),col,op*.78,op*.44);
        quad(m,v,A.subtract(n),D.subtract(n),C.subtract(n),B.subtract(n),col,op*.78,op*.44);
        for(int k=0;k<4;k++){
            Vec3 x=new Vec3[]{A,B,C,D}[k],y=new Vec3[]{B,C,D,A}[k];line(m,v,x,y,.014,rim,op);
        }
        // Engraved stylized three-line cloud seal, not textual pseudo-Chinese.
        for(int j=0;j<3;j++){
            double y=-h*.5+j*h*.45;
            Vec3 x=c.subtract(u.scale(.53)).add(n.scale(1.3)).add(0,y,0),z=c.add(u.scale(.53)).add(n.scale(1.3)).add(0,y,0);
            line(m,v,x,z,.012,IVORY,op);
        }
        line(m,v,c.add(n.scale(1.3)).add(0,-h*.62,0),c.add(n.scale(1.3)).add(0,h*.60,0),.011,rim,op);
    }
    private static void crystal(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double spin,int col,int rim,double op){
        if(r<.015)return;
        for(int k=0;k<6;k++){
            Vec3 A=point(c,spin+k*TAU/6,r,0),B=point(c,spin+(k+1)*TAU/6,r,0),tip=c.add(0,r*1.65,0),bot=c.add(0,-r*1.3,0);
            quad(m,v,A,B,tip,tip,col,op*.65,op);quad(m,v,B,A,bot,bot,col,op*.52,op*.3);
            line(m,v,A,tip,.012,rim,op*.8);line(m,v,A,B,.014,rim,op);
        }
    }
    /** Petal cross-section swells and arches, with a bright ridge and tapered edges. */
    private static void petal(Matrix4fc m,VertexConsumer v,Vec3 center,double a,double length,double width,double rise,int col,int ridge,double opacity){
        Vec3 outward=new Vec3(Math.cos(a),0,Math.sin(a)),side=new Vec3(-Math.sin(a),0,Math.cos(a));
        Vec3 last=null,L=null,R=null;
        for(int j=0;j<=10;j++){
            double t=j/10.,w=width*Math.pow(Math.sin(Math.PI*t),.72);
            double y=rise*(Math.pow(t,1.6)+.32*Math.sin(t*Math.PI));
            Vec3 mid=center.add(outward.scale(length*t)).add(0,y+.065*Math.sin(t*Math.PI),0);
            Vec3 left=mid.add(side.scale(w)).add(0,-.12*w,0),right=mid.subtract(side.scale(w)).add(0,-.12*w,0);
            if(last!=null){
                quad(m,v,L,left,mid,last,col,opacity*.49,opacity*.92);
                quad(m,v,last,mid,right,R,col,opacity*.92,opacity*.34);
                line(m,v,last,mid,.012,ridge,opacity*.72);
                line(m,v,L,left,.009,ridge,opacity*.42);line(m,v,R,right,.009,ridge,opacity*.42);
            }
            last=mid;L=left;R=right;
        }
    }
    private static void line(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double w,int col,double op){
        Vec3 dir=b.subtract(a);if(dir.lengthSqr()<1e-10||op<.005)return;dir=dir.normalize();
        Vec3 up=Math.abs(dir.y)>.95?new Vec3(1,0,0):new Vec3(0,1,0),u=dir.cross(up).normalize().scale(w),n=dir.cross(u).normalize().scale(w);
        quad(m,v,a.add(u),a.subtract(u),b.subtract(u),b.add(u),col,op,op);
        quad(m,v,a.add(n),a.subtract(n),b.subtract(n),b.add(n),col,op,op);
    }
    private static void quad(Matrix4fc m,VertexConsumer v,Vec3 A,Vec3 B,Vec3 C,Vec3 D,int col,double a,double b){
        vertex(m,v,A,col,a);vertex(m,v,B,col,a);vertex(m,v,C,col,b);vertex(m,v,D,col,b);
        vertex(m,v,D,col,b);vertex(m,v,C,col,b);vertex(m,v,B,col,a);vertex(m,v,A,col,a);
    }
    private static void vertex(Matrix4fc m,VertexConsumer v,Vec3 p,int col,double a){
        v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(((col>>16)&255)/255f,((col>>8)&255)/255f,(col&255)/255f,(float)sat(a));
    }
}
