package com.everterra.next.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import static com.everterra.next.client.OlympusBossRenderer.Frame.*;

/** Deterministic solid warning geometry and phase-matched active effects. All
 * world geometry is transformed from the server's locked feet positions and
 * direction. Warnings are thin readable outlines, never hidden by decoration. */
final class OlympusBossCues {
    private static final Vec3 UP=new Vec3(0,1,0);
    private static final double PI=Math.PI,TAU=2*PI;
    private static final int GOLD=0xffbd4c,ORANGE=0xff6b21,CREAM=0xfff0ac,TEAL=0x76ede5,PURPLE=0xba6dff,BLUE=0x6da5ff,WHITE=0xf7eaff,DARK=0x0f081f,RED=0xf76ba8;
    private static Vec3 p(double x,double y,double z){return new Vec3(x,y,z);}
    private static Vec3 turn(Vec3 d,double angle){return p(d.x*Math.cos(angle)-d.z*Math.sin(angle),0,d.x*Math.sin(angle)+d.z*Math.cos(angle));}
    private static Vec3 side(Vec3 d){return p(-d.z,0,d.x);}
    private static Vec3 radial(Vec3 o,double a,double r){return o.add(Math.cos(a)*r,0,Math.sin(a)*r);}
    private static double jitter(int j,int k){double x=Math.sin(j*267.33+k*17.85)*45345.21;return x-Math.floor(x);}
    private static float a(double alpha){return (float)clamp(alpha);}
    private static int color(int rgb,double alpha){return (Math.round(a(alpha)*255)<<24)|(rgb&0xffffff);}
    static void draw(Matrix4fc m,VertexConsumer v,OlympusBossRenderer.Frame f,Vec3 eye){
        if(f.intro()>0){awakening(m,v,f,eye);return;}
        if(!f.casting()){if(f.transition()>0){transition(m,v,f);}return;}
        Vec3 o=f.origin().subtract(f.pos()).add(0,.12,0),t=f.target().subtract(f.pos()).add(0,.12,0),d=f.direction(),n=side(d);
        boolean active=f.striking();double w=f.warm(),s=f.hit(),r=f.recovery();double fade=1-ease(r);
        if(fade<.025)return;
        C c=new C(m,v,fade,f.age(),eye);
        int i=f.attack();
        if(!f.chaos()){
            switch(i){
                case 0,6 -> {c.sector(o,d,2,7.5,Math.toRadians(72.5),GOLD,.85);if(i==6)c.afterking(o,d,s,w,active);if(active)c.crescent(o,d,7.5,-1.265+2.53*s,ORANGE,CREAM,1);}
                case 1 -> {c.strip(o,d,11,1.3,GOLD,.85);if(active)c.fracture(o,d,11,1.3,ORANGE,s,false);}
                case 2 -> {c.strip(o,d,9,1.35,GOLD,.9);c.chevrons(o,d,9,1.35,GOLD,w);if(active)c.dashImpact(o,d,Math.min(9,1.8+f.tick()-f.windup()),1.35,s);}
                case 3 -> {for(int k:new int[]{-1,1}){Vec3 q=o.add(n.scale(k*3));c.strip(q,d,14,1.25,k<0?GOLD:TEAL,.92);c.chevrons(q,d,14,1.25,k<0?GOLD:TEAL,w);
                             if(active)c.pendulum(q,d,14,1.25,k<0?GOLD:TEAL,s,k);}}
                case 4 -> {c.clock(t,2.8,GOLD,w,active);if(active)c.stillpoint(t,2.8,s);}
                case 5 -> {c.tether(o.add(0,3.3,0),t.add(0,1,0),TEAL,w,active);c.clock(t,1,TEAL,w,active);c.hourglass(t.add(0,1.2,0),.70,TEAL,w);c.echo(t,w,active);}
                case 7 -> {for(int k=-1;k<=1;k++){Vec3 x=turn(d,k*PI/4);c.strip(o,x,13,.75,GOLD,.87);if(active)c.fracture(o,x,13,.75,GOLD,s,true);}
                             c.clock(o,2.1,GOLD,w,active);}
                case 8 -> {c.tether(o.add(0,3.7,0),t.add(0,1.2,0),RED,w,active);if(active)c.soul(t.add(0,1.0,0),o.add(0,3.7,0),s);}
                case 9 -> {c.sector(o,d,2,8,Math.toRadians(78),GOLD,.8);c.sector(o,d.scale(-1),2,9,Math.toRadians(85),RED,.74);
                             if(active){double hitTick=f.tick()-f.windup();if(hitTick<5)c.crescent(o,d,8,-1.361+2.722*clamp(hitTick/5),ORANGE,CREAM,1);
                                 else if(hitTick>=20&&hitTick<25)c.crescent(o,d.scale(-1),9,1.484-2.968*clamp((hitTick-20)/5),RED,WHITE,1);}}
                default -> {}
            }
        }else switch(i){
            case 0 -> {c.strip(o,d,24,.95,PURPLE,.94);c.sight(o.add(0,1.25,0),d,24,BLUE,w,active,1.05);}
            case 1 -> {c.circle(t,8,PURPLE,.8);c.circle(t,1.7,WHITE,.95);c.well(t.add(0,1.10,0),1.45,w,active,s,0);}
            case 2 -> {for(int k=-1;k<=1;k++){Vec3 q=turn(d,k*Math.toRadians(22));c.strip(o,q,22,.85,BLUE,.8);if(active)c.starRay(o,q,22,clamp((1+(f.tick()-f.windup())*.73)/22.),0x9fdfff);}}
            case 3 -> {for(int k:new int[]{-1,1}){Vec3 q=t.add(n.scale(k*6));c.circle(q,8,k<0?BLUE:PURPLE,.85);c.well(q.add(0,1.35,0),1.65,w,active,s,k);}
                        c.strip(t.add(d.scale(-10)),d,20,1.5,WHITE,1);c.safeMarks(t,d,10,1.5);}
            case 4 -> {double elapsed=f.tick()-f.windup();
                       for(int k=0;k<3;k++){Vec3 q=k==0?t:t.add(n.scale(k==1?5:-5)).add(d.scale(3));c.circle(q,2.6,PURPLE,.8);
                           c.meteor(q,2.6,w,active?clamp((elapsed-(k*16)+7)/8):0,k);
                           if(active&&elapsed>=k*16&&elapsed<=k*16+12)c.crater(q,2.6,clamp((elapsed-k*16)/12),k==1?BLUE:PURPLE);}}
            case 5 -> {c.strip(o,d,14,4,BLUE,.85);c.chevrons(o,d,14,4,BLUE,w);if(active)c.skyTilt(o,d,14,4,s);}
            case 6 -> {for(int k:new int[]{-1,1}){Vec3 q=o.add(n.scale(k*4));c.strip(q,d,16,1.5,k<0?BLUE:PURPLE,.9);
                          c.rift(q.add(d.scale(7)).add(0,1.8,0),d,4.0,2.6,w,active,k);
                          if(active){double at=f.tick()-f.windup();if(k>0?at<14:at>=22&&at<36)c.sight(q.add(0,.9,0),d,16,k<0?BLUE:PURPLE,w,true,1.5);}}}
            case 7 -> {for(int k:new int[]{-1,1}){Vec3 q=turn(d,k*PI/4),start=t.add(q.scale(-9));c.strip(start,q,18,.9,k<0?BLUE:PURPLE,.9);
                          c.rift(t.add(q.scale(2.4)).add(0,1.5,0),q,7,1.8,w,active,k);
                          if(active){double at=f.tick()-f.windup();if(k<0?at<14:at>=18)c.sight(start.add(0,.65,0),q,18,k<0?BLUE:PURPLE,w,true,.9);}}}
            case 8 -> {for(int k=-1;k<=1;k++){Vec3 q=t.add(n.scale(k*4));c.circle(q,2.2,PURPLE,.85);
                          if(active)c.rift(q.add(0,.16,0),d,2.2,.25,w,true,k);else c.clock(q,2.2,BLUE,w,false);}}
            case 9 -> {for(int k:new int[]{-1,1}){Vec3 q=t.add(n.scale(k*6)),axis=t.subtract(q).normalize();c.strip(q,axis,12,.7,PURPLE,.8);
                          c.prism(q.add(0,1.6,0),.65,PURPLE,k);if(active){double at=f.tick()-f.windup();if(k<0?at>=24&&at<32:at>=48&&at<56)c.sight(q.add(0,1.2,0),axis,12,PURPLE,w,true,.7);}}}
            case 10 -> {c.circle(t,2,WHITE,.9);c.circle(t,7,PURPLE,.9);c.rift(o.add(0,2.1,0),d,3,3.2,w,active,-1);
                         c.rift(t.add(0,2.1,0),d,3,3.2,w,active,1);
                         if(active&&f.tick()-f.windup()>=12)c.crater(t,7,clamp((f.tick()-f.windup()-12)/10),PURPLE);}
            case 11 -> {c.strip(t.add(d.scale(-17)),d,34,2,WHITE,1);c.safeMarks(t,d,17,2);c.circle(t,14,PURPLE,.88);c.circle(t,17,BLUE,.88);c.cosmogenesis(t,d,w,active,s);}
            default -> {}
        }
    }
    static void guard(Matrix4fc m,VertexConsumer v,OlympusBossRenderer.Frame f,Vec3 eye){
        C c=new C(m,v,1,f.age(),eye);
        Vec3 forward=p(-Math.sin(Math.toRadians(f.yaw())),0,Math.cos(Math.toRadians(f.yaw()))),n=side(forward);
        double pulse=.55+.45*Math.sin(f.age()*.19);
        if(!f.chaos()){
            // Frontal-only protective arc covers the same ±55° sector as the
            // server guard. Rear stays unmarked and fully readable.
            Vec3 o=p(0,0,0);int N=12;
            for(int j=0;j<N;j++){double a=-Math.toRadians(55)+Math.toRadians(110)*j/N,b=-Math.toRadians(55)+Math.toRadians(110)*(j+1.)/N;
                Vec3 A=o.add(turn(forward,a).scale(2.5)).add(0,1.3,0),B=o.add(turn(forward,b).scale(2.5)).add(0,1.3,0),
                    C=A.add(0,3.4+.31*Math.sin(a*3),0),D=B.add(0,3.4+.31*Math.sin(b*3),0);
                c.tube(A,B,.10,GOLD,.85);c.tube(C,D,.12,CREAM,.9);
                if(j%3==0){c.tube(A,C,.095,GOLD,.8);c.diamond(A.lerp(C,.68),.16,.28,TEAL,.85);}
                c.q(A,B,D,C,GOLD,.045+.025*pulse);
            }
            c.gear(p(0,.14,0),2.55,.10,GOLD,-f.age()*.075,true);
        }else{
            // Shell plates are open, segmented, and never opaque camera occlusion.
            Vec3 o=p(0,2.45,0);double radius=1.85+.10*pulse;
            for(int j=0;j<10;j++){double a=f.age()*.025+j*TAU/10,b=f.age()*.025+(j+.74)*TAU/10;
                Vec3 A=radial(o,a,radius).add(0,-.95,0),B=radial(o,b,radius).add(0,-.95,0),
                    C=radial(o,b,radius*.86).add(0,1.02,0),D=radial(o,a,radius*.86).add(0,1.02,0);
                c.q(A,B,C,D,j%2==0?BLUE:PURPLE,.08+.025*pulse);
                c.tube(A,B,.075,BLUE,.65);c.tube(C,D,.075,PURPLE,.76);
                if(j%2==0)c.tube(A,D,.055,WHITE,.82);
            }
        }
    }
    static void atmosphere(Matrix4fc m,VertexConsumer v,OlympusBossRenderer.Frame f){
        // Native 3-D translucent ribbons torn through the star mantle. A fixed
        // seed gives continuous folds, not random flickering speckles.
        C c=new C(m,v,1,f.age(),null);
        double yaw=Math.toRadians(-f.yaw()),e=f.effort(),time=f.age()*.043;
        Vec3 front=p(Math.sin(yaw),0,Math.cos(yaw)),right=side(front);
        for(int sideSign:new int[]{-1,1})for(int band=0;band<2;band++){
            Vec3 prev=null,prev2=null;int n=24;
            for(int i=0;i<=n;i++){
                double t=i/(double)n,curve=Math.sin(t*PI),phase=2.3*t+time+band*.9+sideSign;
                double reach=(4.9+.25*f.phase()+e*1.4)*(t+.07);
                double height=2.7+curve*(1.6+band*.55)+.24*Math.sin(phase*2.7);
                double width=.24*curve+.055;
                Vec3 at=p(0,height,0).add(right.scale(sideSign*reach)).add(front.scale(-.63-.37*curve+.35*Math.sin(phase)));
                Vec3 inner=at.add(0,-width,0).add(front.scale(.22*curve));
                if(prev!=null&&i!=17-band*4){
                    c.q(prev,at,inner,prev2,band==0?BLUE:PURPLE,.13+curve*.31);
                    c.tube(prev,at,.045*(.38+curve),band==0?BLUE:PURPLE,.48*curve);
                    if(i%5==0)c.tube(prev2,inner,.025,WHITE,.40*curve);
                }
                prev=at;prev2=inner;
            }
        }
    }
    private static void awakening(Matrix4fc m,VertexConsumer v,OlympusBossRenderer.Frame f,Vec3 eye){
        double phase=f.introProgress(),rise=ease(phase*1.35),fade=1-ease((phase-.88)/.12);
        C c=new C(m,v,fade,f.age(),eye);Vec3 o=p(0,.12,0),anchor=f.ritualAnchor().subtract(f.pos()).add(0,.12,0);
        if(!f.chaos()){
            // Monumental stone seals, gear teeth, real chain links under tension:
            // the Titan ascends from the carved floor, then snaps every restraint.
            c.gear(o,5.0*rise,.21,GOLD,f.age()*.065,true);
            c.gear(o.add(0,.06,0),3.65*rise,.17,TEAL,-f.age()*.077,true);
            c.clock(o.add(0,.11,0),2.3*rise,GOLD,phase,false);
            for(int j=0;j<8;j++){double a=j*TAU/8;Vec3 start=radial(o,a,4.2),end=radial(o.add(0,4.1*rise,0),a,.86);
                c.pillar(start,.48,.45+rise*.78,GOLD,j);
                if(phase<.69)c.chain(start.add(0,.48,0),end,.17,GOLD,1);
                else {double shatter=clamp((phase-.69)/.31);for(int i=0;i<4;i++){
                       Vec3 at=start.lerp(end,(i+.5)/4.).add(Math.cos(a)*shatter*(i+1)*.42,Math.sin(shatter*PI)*(1.0+i*.22),Math.sin(a)*shatter*(i+1)*.42);
                       c.diamond(at,.15,.23,EMBER_COLOR,.9*(1-shatter));}}
            }
            c.tether(anchor.add(0,.2,0),o.add(0,1.7+rise*3,0),GOLD,phase,true);
            if(phase>.52){double s=clamp((phase-.52)/.48);for(int j=0;j<8;j++){Vec3 d=turn(p(0,0,1),j*TAU/8);c.fracture(o,d,4.9,.32,GOLD,s,true);}}
        }else{
            // Reality tears open behind the altar. Two angular gates collapse
            // around the forming singularity, then its shattered mantle unfolds.
            c.rift(o.add(0,4.1*rise,0),p(0,0,1),7.2*rise,8.4*rise,rise,true,0);
            c.rift(o.add(0,3.8*rise,0),p(1,0,0),6.6*rise,7.4*rise,rise,true,1);
            c.well(o.add(0,2.4,0),1.50*rise,rise,true,phase,1);
            for(int j=0;j<4;j++){double a=j*PI/2+f.age()*.035;Vec3 d=p(Math.cos(a),0,Math.sin(a)),n=side(d);
                Vec3 prev=null;
                for(int i=0;i<=24;i++){double q=i/24.,rad=(4.4-3.0*q)*rise,ang=a+2.5*q,yy=(.3+q*4.6)*rise;
                    Vec3 at=o.add(Math.cos(ang)*rad,yy,Math.sin(ang)*rad);
                    if(prev!=null){c.tube(prev,at,.10+.09*q,j%2==0?PURPLE:BLUE,.85);c.q(prev,at,at.add(n.scale(.35*rise)),prev.add(n.scale(.35*rise)),DARK,.35);}
                    prev=at;}
            }
            c.tether(anchor.add(0,.3,0),o.add(0,2.5,0),PURPLE,phase,true);
            c.circle(o,5.0*rise,PURPLE,.85);
        }
    }
    private static final int EMBER_COLOR=0xff8b27;
    private static void transition(Matrix4fc m,VertexConsumer v,OlympusBossRenderer.Frame f){
        double tp=f.transitionProgress(),pulse=f.transitionPulse();
        C c=new C(m,v,.45+.55*pulse,f.age(),null);Vec3 center=p(0,.10,0);
        if(f.chaos()){
            // Distinct rotating split shell arcs, tearing outward during phase change.
            for(int k=0;k<3;k++){double rad=1.9+k*.65+pulse*(1.1+k*.5);Vec3 last=null;
                for(int j=0;j<=36;j++){double angle=j*TAU/36+tp*TAU*(k%2==0?1:-1)+k;
                    Vec3 at=p(Math.cos(angle)*rad,2.8+Math.sin(angle)*rad*.6,Math.sin(angle)*rad*.8);
                    if(last!=null&&j%10<7){c.tube(last,at,.11,k==1?BLUE:PURPLE,.87);c.tube(last.add(0,.06,0),at.add(0,.06,0),.04,WHITE,.98);}
                    last=at;}}
            c.circle(center,2.0+tp*4.2,PURPLE,.70);c.circle(center,2.2+tp*4.2,BLUE,.48);
        } else {
            // Sundial breaks into staggered wedges, armor shards represented in body mesh.
            double radius=2.7+tp*2.8;
            for(int k=0;k<12;k++){double ang=k*TAU/12,rr=radius+pulse*.55;Vec3 a=radial(center,ang,rr),b=radial(center,ang+.20,rr);
                c.line(a,b,.15,GOLD,.85);Vec3 x=radial(center,ang,rr*.72);c.tube(x,x.add(0,pulse*(1.1+k%3*.22),0),.075,ORANGE,.89);}
            c.clock(center,radius,GOLD,tp,false);
        }
    }
    private record C(Matrix4fc m,VertexConsumer v,double fade,double age,Vec3 eye){
        void q(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int rgb,double alpha){
            int col=color(rgb,alpha*fade);
            vertex(a,col);vertex(b,col);vertex(c,col);vertex(d,col);
            vertex(d,col);vertex(c,col);vertex(b,col);vertex(a,col);
        }
        void vertex(Vec3 p,int col){v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(col);}
        void tube(Vec3 a,Vec3 b,double diameter,int rgb,double alpha){
            Vec3 axis=b.subtract(a);if(axis.lengthSqr()<.00001)return;
            Vec3 u=axis.cross(Math.abs(axis.normalize().y)>.93?p(1,0,0):UP).normalize().scale(diameter*.5),w=axis.normalize().cross(u);
            q(a.add(u),b.add(u),b.add(w),a.add(w),rgb,alpha);
            q(a.add(w),b.add(w),b.subtract(u),a.subtract(u),rgb,alpha);
            q(a.subtract(u),b.subtract(u),b.subtract(w),a.subtract(w),rgb,alpha);
            q(a.subtract(w),b.subtract(w),b.add(u),a.add(u),rgb,alpha);
        }
        void line(Vec3 a,Vec3 b,double width,int rgb,double alpha){Vec3 n=side(b.subtract(a)).normalize().scale(width*.5);if(n.lengthSqr()<.000001)return;
            q(a.add(n),b.add(n),b.subtract(n),a.subtract(n),rgb,alpha);}
        void strip(Vec3 o,Vec3 d,double length,double radius,int rgb,double alpha){
            Vec3 n=side(d).scale(radius),b=o.add(d.scale(length));
            q(o.add(n),b.add(n),b.subtract(n),o.subtract(n),rgb,.095);
            line(o.add(n),b.add(n),.108,rgb,alpha);line(o.subtract(n),b.subtract(n),.108,rgb,alpha);
            line(o.add(n),o.subtract(n),.09,rgb,alpha);line(b.add(n),b.subtract(n),.09,rgb,alpha);
            for(double t=.6;t<length;t+=1.6){Vec3 x=o.add(d.scale(t));line(x.add(n.scale(.9)),x.add(n.scale(.70)),.055,rgb,alpha*.85);line(x.subtract(n.scale(.9)),x.subtract(n.scale(.70)),.055,rgb,alpha*.85);}
        }
        void chevrons(Vec3 o,Vec3 d,double length,double r,int rgb,double w){
            Vec3 n=side(d);for(double x=.7;x<length;x+=2.2){Vec3 p=o.add(d.scale(x));double width=Math.min(.85,r*.64);
                line(p.add(n.scale(width)).subtract(d.scale(.48)),p,.08,rgb,.45+.45*w);
                line(p,p.subtract(n.scale(width)).subtract(d.scale(.48)),.08,rgb,.45+.45*w);}
        }
        void circle(Vec3 o,double r,int rgb,double alpha){int n=48;for(int i=0;i<n;i++){double x=i*TAU/n,y=(i+1)*TAU/n;line(radial(o,x,r),radial(o,y,r),.10,rgb,alpha);
                if(i%4==0)line(radial(o,x,r-.19),radial(o,x,r+.06),.07,rgb,alpha*.8);}}
        void clock(Vec3 o,double r,int rgb,double warm,boolean active){circle(o,r,rgb,.9);circle(o,r*.86,rgb,.45);
            for(int i=0;i<12;i++){double ang=i*TAU/12;line(radial(o,ang,r*.72),radial(o,ang,r*.85),i%3==0?.14:.065,rgb,.9);}
            double angle=active?-age*.16:warm*TAU;line(o,radial(o,angle,r*.70),.10,CREAM,.85);
            line(o,radial(o,-angle*.17,r*.48),.12,rgb,.9);}
        void sector(Vec3 o,Vec3 d,double inner,double outer,double half,int rgb,double alpha){
            int len=34;for(int i=0;i<len;i++){double x=-half+2*half*i/len,y=-half+2*half*(i+1)/len;
                Vec3 a=turn(d,x),b=turn(d,y);
                Vec3 A=o.add(a.scale(inner)),B=o.add(b.scale(inner)),D=o.add(a.scale(outer)),E=o.add(b.scale(outer));
                q(A,D,E,B,rgb,.085);line(D,E,.115,rgb,alpha);line(A,B,.085,rgb,alpha*.82);
                if(i%6==0)line(D,o.add(a.scale(outer-.45)),.075,rgb,alpha*.9);}
            for(double a:new double[]{-half,half})line(o.add(turn(d,a).scale(inner)),o.add(turn(d,a).scale(outer)),.10,rgb,alpha);
        }
        void crescent(Vec3 o,Vec3 dir,double r,double angle,int edge,int core,double opacity){
            for(int k=0;k<3;k++){double a=angle-k*.13;
                for(int i=0;i<18;i++){double f=i/18.,g=(i+1)/18.,x=a-.76+1.52*f,y=a-.76+1.52*g;
                    double shape=Math.sin(f*PI),nextShape=Math.sin(g*PI);
                    Vec3 u=turn(dir,x),z=turn(dir,y);
                    Vec3 A=o.add(u.scale(r*(.65+.31*shape))).add(0,.34+2.16*shape+k*.14,0),
                        B=o.add(z.scale(r*(.65+.31*nextShape))).add(0,.34+2.16*nextShape+k*.14,0);
                    double thick=.30+.63*shape,thick2=.30+.63*nextShape;
                    Vec3 C=B.subtract(z.scale(thick2)).add(0,-.16*nextShape,0),D=A.subtract(u.scale(thick)).add(0,-.16*shape,0);
                    tube(A,B,.30*shape+.09,k==0?core:edge,opacity*(1-k*.25));
                    q(A,B,C,D,edge,.43*(1-k*.20));
                    q(A,B,B.add(0,.24*nextShape,0),A.add(0,.24*shape,0),core,.62*(1-k*.24));
                    q(D,C,C.add(0,-.21*nextShape,0),D.add(0,-.21*shape,0),edge,.32*(1-k*.18));
                    if(k==0&&i%3==0){Vec3 at=A.subtract(u.scale(.32)).add(0,.16+.16*shape,0);diamond(at,.12,.17,edge,.90);tube(at,at.subtract(u.scale(.52)).add(0,.26,0),.06,core,.80);}
                }
            }
        }
        void fracture(Vec3 o,Vec3 d,double length,double r,int rgb,double s,boolean grows){
            Vec3 n=side(d);double extent=grows?Math.min(length,3+s*26*.65):length;Vec3 prev=o;
            for(int i=1;i<=20;i++){double x=i*extent/20.;Vec3 p=o.add(d.scale(x)).add(n.scale((jitter(i,2)-.5)*r*1.25));
                tube(prev,p,.24,rgb,.94);tube(prev.add(0,.075,0),p.add(0,.075,0),.10,CREAM,.95);
                Vec3 lip1=prev.add(n.scale(.42)),lip2=p.add(n.scale(-.42));q(prev,p,lip2,lip1,rgb,.44);
                if(i%2==0){double h=.80+1.35*Math.sin(clamp(s)*PI)+.24*jitter(i,4);Vec3 b=p.add(n.scale((i%2==0?1:-1)*r*.75)),tip=b.add(0,h,0).subtract(d.scale(.30));
                    Vec3 b2=b.add(d.scale(.28));q(p,b,b2,p.add(d.scale(.22)),0x332632,.93);q(p,b,tip,p.add(0,.22,0),0x6d4532,.88);q(b2,tip,b,p,0x95623d,.70);tube(b,tip,.11,rgb,.85);tube(tip,b2,.055,CREAM,.64);}
                prev=p;}
        }
        void lanes(Vec3 o,Vec3 d,double len,double r,int rgb,double s){Vec3 n=side(d);for(int j=-1;j<=1;j++){Vec3 a=o.add(n.scale(j*r*.6)).add(d.scale(len*s*.8));tube(a,a.add(d.scale(Math.min(2,len*(1-s)+.2))),.085,rgb,.95);}}
        void dashImpact(Vec3 o,Vec3 d,double len,double r,double s){
            Vec3 n=side(d);Vec3 front=o.add(d.scale(len));
            for(int k=-2;k<=2;k++){Vec3 a=front.add(n.scale(k*r*.35)),tail=a.subtract(d.scale(Math.min(4,len)));
                tube(a.add(0,.35,0),tail.add(0,.12,0),.12,ORANGE,.92);
                q(a.add(0,.72,0),a.add(0,.05,0),tail.add(0,.05,0),tail.add(0,.32,0),GOLD,.35);
                if(k%2==0)diamond(a.add(0,.45,0),.16,.28,CREAM,.85);}
            for(int j=0;j<9;j++){double a=-PI/2+j*PI/8,b=-PI/2+(j+1)*PI/8;Vec3 x=front.add(turn(d,a).scale(r)),y=front.add(turn(d,b).scale(r));tube(x.add(0,.15,0),y.add(0,.15,0),.18,GOLD,.9);}
        }
        void gear(Vec3 o,double r,double thick,int rgb,double rot,boolean horizontal){
            if(r<.11)return;int N=24;
            Vec3 u=p(1,0,0),w=horizontal?p(0,0,1):UP,normal=u.cross(w).normalize();
            for(int j=0;j<N;j++){double a=rot+j*TAU/N,b=rot+(j+.84)*TAU/N,t=(j%2==0?1.07:.96);
                Vec3 A=o.add(u.scale(Math.cos(a)*r*.82)).add(w.scale(Math.sin(a)*r*.82)),B=o.add(u.scale(Math.cos(b)*r*.82)).add(w.scale(Math.sin(b)*r*.82)),
                    C=o.add(u.scale(Math.cos(b)*r*t)).add(w.scale(Math.sin(b)*r*t)),D=o.add(u.scale(Math.cos(a)*r*t)).add(w.scale(Math.sin(a)*r*t));
                Vec3 z=normal.scale(thick);q(A,B,C,D,rgb,.64);q(A.add(z),B.add(z),C.add(z),D.add(z),rgb,.80);
                q(A,D,D.add(z),A.add(z),0x6e4825,.84);q(B,C,C.add(z),B.add(z),0x6e4825,.84);
                tube(D,C,.065,CREAM,.92);
            }
        }
        void pillar(Vec3 o,double r,double h,int rgb,int k){
            for(int j=0;j<6;j++){double a=j*TAU/6,b=(j+1)*TAU/6;Vec3 A=radial(o,a,r),B=radial(o,b,r),C=radial(o.add(0,h,0),b,r*.70),D=radial(o.add(0,h,0),a,r*.70);
                q(A,B,C,D,0x403127,.88);tube(C,D,.062,rgb,.92);}
            diamond(o.add(0,h+.18,0),r*.44,.27,rgb,.9);
        }
        void chain(Vec3 start,Vec3 end,double r,int rgb,double alpha){
            Vec3 axis=end.subtract(start),d=axis.normalize(),u=d.cross(Math.abs(d.y)>.93?p(1,0,0):UP).normalize(),w=d.cross(u);
            int n=Math.max(2,Math.min(18,(int)(axis.length()/.44)));
            for(int k=0;k<n;k++){Vec3 c=start.add(axis.scale((k+.5)/n)),side=k%2==0?u:w;
                Vec3 prev=null;for(int j=0;j<=8;j++){double a=j*TAU/8;Vec3 q=c.add(d.scale(Math.cos(a)*.27)).add(side.scale(Math.sin(a)*r));
                    if(prev!=null){tube(prev,q,.072,rgb,alpha*.92);tube(prev.add(0,.03,0),q.add(0,.03,0),.026,CREAM,alpha*.72);}prev=q;}
            }
        }
        void echo(Vec3 c,double w,boolean active){
            // Distinct translucent human-shaped echo marks the locked old location.
            Vec3 head=c.add(0,1.63,0),hip=c.add(0,.83,0);diamond(head,.23,.28,TEAL,.58);
            tube(hip,head.subtract(p(0,.30,0)),.46,TEAL,.29);
            for(int k:new int[]{-1,1}){tube(hip.add(k*.14,0,0),c.add(k*.24,.10,.03),.18,TEAL,.62);
                tube(head.add(k*.31,-.39,0),c.add(k*.47,.83,.10),.17,TEAL,.48);}
        }
        void afterking(Vec3 o,Vec3 d,double s,double w,boolean active){
            // Large actual spectral Titan echo, not a copy of a generic rune.
            Vec3 n=side(d),head=o.add(0,5.2,0),chest=o.add(0,3.65,0),hip=o.add(0,2.18,0);
            double alpha=active?.72:.29+.35*w;
            diamond(head,.58,.68,TEAL,alpha);tube(chest,hip,1.35,TEAL,alpha*.48);
            for(int k:new int[]{-1,1}){Vec3 shoulder=chest.add(n.scale(k*1.2)),hand=chest.add(n.scale(k*1.50)).add(0,-1.05,.1);
                diamond(shoulder,.62,.56,GOLD,alpha*.75);tube(shoulder,hand,.35,TEAL,alpha);
                tube(hip.add(n.scale(k*.43)),o.add(n.scale(k*.64)).add(0,.28,0),.41,TEAL,alpha*.74);}
            Vec3 grip=chest.subtract(n.scale(1.50)).add(0,-.96,.1);
            tube(grip.add(0,-2.0,0),grip.add(0,2.3,0),.16,GOLD,alpha);
            Vec3 prev=grip.add(0,2.3,0);for(int j=1;j<=12;j++){double q=j/12.;Vec3 at=grip.add(n.scale(q*3.6)).add(0,2.3+Math.sin(q*PI)*.8-q*q,0);
                tube(prev,at,.30*(1-q)+.05,TEAL,alpha);prev=at;}
        }
        void pendulum(Vec3 o,Vec3 d,double len,double r,int rgb,double s,int k){Vec3 n=side(d);for(double x=1;x<len;x+=2.7){
            Vec3 c=o.add(d.scale(x));double angle=Math.sin(age*.16+x*.35)*.65;
            Vec3 pivot=c.add(0,3.0,0),weight=pivot.add(n.scale(Math.sin(angle)*r*1.2)).add(0,-2.1*Math.cos(angle),0);
            tube(pivot,weight,.12,rgb,.85);gear(pivot,.75,.10,rgb,age*.07*k,false);diamond(weight,.39,.62,rgb,.9);diamond(weight.add(0,.10,0),.18,.27,CREAM,.94);}}
        void diamond(Vec3 center,double r,double h,int rgb,double alpha){for(int j=0;j<4;j++){double a=j*PI/2+PI/4,b=(j+1)*PI/2+PI/4;
                Vec3 A=radial(center,a,r),B=radial(center,b,r);q(center.add(0,h,0),A,B,center.add(0,h,0),rgb,alpha);q(center.add(0,-h,0),B,A,center.add(0,-h,0),rgb,alpha*.8);}}
        void hourglass(Vec3 c,double r,int rgb,double w){for(int i=0;i<12;i++){double a=i*TAU/12,b=(i+1)*TAU/12;
            Vec3 a1=radial(c.add(0,r,0),a,r),b1=radial(c.add(0,r,0),b,r),a0=radial(c.add(0,-r,0),a,r),b0=radial(c.add(0,-r,0),b,r);
            tube(a1,b1,.042,rgb,.93);tube(a0,b0,.042,rgb,.93);q(a1,b1,c,c,rgb,.25);q(a0,b0,c,c,rgb,.25);}}
        void stillpoint(Vec3 t,double r,double s){for(int k=0;k<12;k++){double a=k*TAU/12;Vec3 p=radial(t,a,r*.78);double h=.52+1.52*jitter(k,77);diamond(p.add(0,h,0),.29,.84,TEAL,.68);diamond(p.add(0,h+.08,0),.12,.52,CREAM,.84);tube(p,p.add(0,2.1*Math.sin(s*PI)+.4,0),.065,CREAM,.75);}gear(t.add(0,.08,0),r*.88,.10,TEAL,-age*.09,true);}
        void tether(Vec3 o,Vec3 t,int rgb,double w,boolean active){Vec3 d=t.subtract(o);int n=26;
            for(int k=0;k<n;k++){double q=k/(double)n,r=(k+.7)/n;if(k%3==1&&!active)continue;
                Vec3 a=o.add(d.scale(q)).add(0,Math.sin(q*PI)*.74,0),b=o.add(d.scale(r)).add(0,Math.sin(r*PI)*.74,0);tube(a,b,active?.13:.07,rgb,.85);if(k%5==0)diamond(a,.09,.14,CREAM,.92);}}
        void soul(Vec3 from,Vec3 to,double s){Vec3 d=to.subtract(from);for(int i=0;i<6;i++){double q=(s*2+i/6.)%1,sp=i*.9;Vec3 p=from.add(d.scale(q)).add(Math.cos(sp)*.18*Math.sin(q*PI),Math.sin(sp)*.42*Math.sin(q*PI),Math.sin(sp)*.3*Math.sin(q*PI));diamond(p,.095,.20,TEAL,.84);}}
        void sight(Vec3 o,Vec3 d,double len,int rgb,double w,boolean active,double radius){
            Vec3 end=o.add(d.scale(len)),n=side(d);
            if(!active){tube(o.add(n.scale(radius)),end.add(n.scale(radius)),.055,rgb,.82);tube(o.subtract(n.scale(radius)),end.subtract(n.scale(radius)),.055,rgb,.82);return;}
            // The target can be inside this beam. Keep the complete server-warning
            // strip, but fade only active segments in the camera's immediate vicinity.
            int pieces=Math.max(1,(int)Math.ceil(len/.85));
            for(int j=0;j<pieces;j++){Vec3 a=o.add(d.scale(len*j/pieces)),b=o.add(d.scale(len*(j+1.)/pieces));
                double visibility=nearEye(a,b,radius*.95);
                if(visibility<.012)continue;
                tube(a,b,radius*1.4,rgb,.32*visibility);tube(a,b,radius*.72,rgb,.67*visibility);tube(a,b,radius*.30,WHITE,.98*visibility);
            }
            for(int i=0;i<4;i++){Vec3 a=o.add(d.scale((i*len/4+age*.48)%len));double visibility=nearEye(a,a,radius*.90);if(visibility>.015)diamond(a,radius*.42,radius*.48,WHITE,.54*visibility);}
        }
        double nearEye(Vec3 a,Vec3 b,double radius){if(eye==null)return 1;Vec3 ab=b.subtract(a);double f=ab.lengthSqr()<.00001?0:clamp(eye.subtract(a).dot(ab)/ab.lengthSqr());double distance=eye.distanceTo(a.add(ab.scale(f)));return ease((distance-radius-.42)/1.35);}
        void sphere(Vec3 c,double r,int rgb,double alpha){int lat=12,lon=24;for(int i=0;i<lat;i++)for(int j=0;j<lon;j++){
                double a=-PI/2+i*PI/lat,b=-PI/2+(i+1)*PI/lat,x=j*TAU/lon,y=(j+1)*TAU/lon;
                q(sph(c,r,a,x),sph(c,r,b,x),sph(c,r,b,y),sph(c,r,a,y),rgb,alpha);}}
        Vec3 sph(Vec3 c,double r,double a,double b){return c.add(Math.cos(a)*r*Math.cos(b),Math.sin(a)*r,Math.cos(a)*r*Math.sin(b));}
        void well(Vec3 center,double r,double w,boolean active,double s,int sign){
            double size=r*(.5+.5*ease(w));if(active)size*=1+.13*Math.sin(s*PI);
            // A target can be standing in the well. Fading the occluding core is a
            // client-only visibility safeguard; accretion rim and hit footprint stay unchanged.
            double cameraFade=eye==null?1:ease((eye.distanceTo(center)-size-.20)/.72);
            if(cameraFade>.015)sphere(center,size,DARK,.99*cameraFade);
            for(int j=0;j<3;j++){double tilt=(j==0?.68:j==1?-.43:1.23)+sign*.16;Vec3 last=null;
                for(int i=0;i<=44;i++){
                    double angle=i*TAU/44+age*(j%2==0?.07:-.06),rr=size*(1.13+j*.17+.06*Math.sin(3*angle));
                    Vec3 x=center.add(Math.cos(angle)*rr,Math.sin(angle)*rr*Math.sin(tilt),Math.sin(angle)*rr*Math.cos(tilt));
                    if(last!=null){tube(last,x,(j==0?.095:.045),j==0?WHITE:j==1?PURPLE:BLUE,.80);
                        if(j==0)q(last,x,center.lerp(x,.88),center.lerp(last,.88),PURPLE,.46);}
                    last=x;
                }
            }
            if(active){for(int i=0;i<8;i++){double a=i*TAU/8+age*.056,rad=size*2.7;Vec3 x=radial(center,a,rad).add(0,.5*Math.sin(a*2),0);
                Vec3 y=radial(center,a+.56,rad*.54);tube(x,y,.065,BLUE,.78);}
                // Relativistic opposing jets with nonuniform glowing sheath, no full screen surface.
                Vec3 axis=p(Math.sin(age*.013)*.36,.94,.28).normalize();for(int jetSide:new int[]{-1,1}){Vec3 start=center.add(axis.scale(jetSide*size*.56)),end=center.add(axis.scale(jetSide*size*3.7));tube(start,end,.13,PURPLE,.74);tube(start,end,.045,WHITE,.96);}
                for(int arm=0;arm<3;arm++){Vec3 prev=null;for(int j=0;j<=33;j++){double f=j/33.,a=arm*TAU/3+age*.07+f*4.6,rad=size*(3.5-2.65*f);Vec3 at=center.add(Math.cos(a)*rad,size*(.42*Math.sin(a*.8)+.54*(1-f)),Math.sin(a)*rad);if(prev!=null){tube(prev,at,.06+.07*f,arm==1?BLUE:PURPLE,.65);q(prev,at,at.add(0,.12+.17*f,0),prev.add(0,.12+.17*f,0),PURPLE,.24);}if(j%7==0){diamond(at,.14+.12*f,.20+.12*f,WHITE,.80);tube(at,at.add(Math.cos(a+.7)*.38,.16,Math.sin(a+.7)*.38),.048,BLUE,.70);}prev=at;}}}
        }
        void starRay(Vec3 o,Vec3 d,double len,double s,int rgb){double progress=s;Vec3 c=o.add(d.scale(len*progress)).add(0,1.1,0);diamond(c,.35,.46,WHITE,.98);tube(c.subtract(d.scale(3.2)),c,.18,rgb,.85);tube(c.subtract(d.scale(1.8)).add(0,.11,0),c,.08,WHITE,.94);}
        void safeMarks(Vec3 t,Vec3 d,double len,double w){Vec3 n=side(d);for(double x=-len+1;x<len;x+=2){Vec3 a=t.add(d.scale(x)),b=a.add(n.scale(w*.8)),c=a.subtract(n.scale(w*.8));line(b,c,.06,WHITE,.90);}}
        void meteor(Vec3 q,double radius,double w,double hit,int k){double y=4+5.5*(1-hit);Vec3 c=q.add(.9*(k-1)*(1-hit),y,0);
            double rr=.31+.24*ease(w);diamond(c,rr,rr*1.5,WHITE,.95);
            tube(c,c.add(.45*(k-1),1.8,0),.12,k==1?BLUE:PURPLE,.9);
            if(hit>.75)tube(c,q.add(0,1.5,0),.10,BLUE,.68);}
        void crater(Vec3 q,double r,double s,int rgb){double open=.9*ease(s)+.1;double radius=r*open,height=.95*Math.sin(PI*s)+.1;
            for(int i=0;i<32;i++){double a=i*TAU/32,b=(i+1)*TAU/32;
                Vec3 A=radial(q,a,radius),B=radial(q,b,radius),C=radial(q,b,radius*.91).add(0,height,0),D=radial(q,a,radius*.91).add(0,height,0);
                q(A,B,C,D,rgb,.37*(1-s));tube(C,D,.065,WHITE,.80*(1-s));}}
        void skyTilt(Vec3 o,Vec3 d,double l,double rad,double s){Vec3 n=side(d);
            for(int i=0;i<8;i++){Vec3 a=o.add(d.scale((l*(i/8.+s))%l));Vec3 b=a.add(n.scale(rad)).add(0,2.4,0),c=a.subtract(n.scale(rad)).add(0,.3,0);q(a,b,b.add(d.scale(.48)),a.add(d.scale(.48)),BLUE,.23);tube(b,c,.075,WHITE,.67);}}
        void rift(Vec3 c,Vec3 dir,double width,double height,double w,boolean active,int key){
            Vec3 n=side(dir);double scale=.48+.52*ease(w);Vec3 prev=null,prev2=null;
            int N=20;for(int j=0;j<=N;j++){double f=j/(double)N,shape=Math.pow(Math.sin(f*PI),.69),x=(f-.5)*width*scale,
                    jig=(jitter(j,key)-.5)*.28;
                Vec3 a=c.add(n.scale(x)).add(0,(height*.48*shape+jig)*scale,0),
                    b=c.add(n.scale(x)).add(0,(-height*.48*shape-jig)*scale,0);
                if(prev!=null){
                    double cameraFade=eye==null?1:ease(Math.max(Math.abs(eye.subtract(c).dot(dir))-.20,eye.distanceTo(c)-Math.max(width,height)*.46)/.85);
                    if(cameraFade>.015)q(prev,a,b,prev2,DARK,(active?.98:.74)*cameraFade);
                    tube(prev,a,.1,PURPLE,.95);tube(prev2,b,.1,PURPLE,.95);
                    tube(prev.add(0,.055,0),a.add(0,.055,0),.035,WHITE,.96);
                    if(active&&j%3==0){Vec3 at=a.lerp(b,.33+.18*jitter(j,43));diamond(at,.057,.07,BLUE,.8);}}
                prev=a;prev2=b;}
        }
        void prism(Vec3 c,double r,int rgb,int k){diamond(c,r,r*1.9,DARK,.95);diamond(c.add(0,.1,r*.56),r*.25,r*.47,rgb,.95);
            for(int i=0;i<4;i++){double a=i*PI/2+age*.06*k;Vec3 p=radial(c,a,r);tube(c.add(0,r*1.9,0),p,.06,rgb,.95);tube(p,c.add(0,-r*1.9,0),.055,WHITE,.65);}}
        void cosmogenesis(Vec3 c,Vec3 d,double w,boolean active,double s){
            Vec3 n=side(d);double span=14*(.65+.35*ease(w));for(int k:new int[]{-1,1})for(int layer=0;layer<3;layer++){
                double radius=span*(1-layer*.16);
                for(int j=0;j<30;j++){double a=-PI/2+j*PI/30,b=-PI/2+(j+1)*PI/30;
                    Vec3 A=c.add(d.scale(Math.sin(a)*radius)).add(n.scale(k*(2+Math.cos(a)*(radius-2)))).add(0,2.4+4*layer+2*Math.cos(a),0),
                        B=c.add(d.scale(Math.sin(b)*radius)).add(n.scale(k*(2+Math.cos(b)*(radius-2)))).add(0,2.4+4*layer+2*Math.cos(b),0);
                    tube(A,B,.10+layer*.035,layer==1?BLUE:PURPLE,.82);
                    q(A,B,B.add(0,-.7,0),A.add(0,-.7,0),DARK,.58);
                    if(j%5==0)diamond(A,.11,.16,WHITE,.92);
                }}
            if(active){double f=s<.57?1-ease(s/.57):ease((s-.57)/.43);for(int k:new int[]{-1,1}){
                Vec3 a=c.add(n.scale(k*(2+f*12))).add(d.scale(-14)),b=a.add(d.scale(28));tube(a,b,.24,PURPLE,.91);tube(a.add(0,1.25,0),b.add(0,1.25,0),.12,WHITE,.83);}}
        }
    }
}

