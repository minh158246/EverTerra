package bell;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static bell.Orbit.*;
import static bell.Art.*;

/** Client-only skin, mane and telegraphs. No effect entities. */
final class Silk {
    final PoseStack.Pose pose;final VertexConsumer v;final Orbit f;
    final double t,d,c;final Art m;final int level,scaleColor;
    static final Vec3 UP=new Vec3(0,1,0),ZERO=Vec3.ZERO;
    Silk(PoseStack.Pose pose,VertexConsumer v,Orbit f){
        this.pose=pose;this.v=v;this.f=f;t=f.tick;d=f.d;c=f.time;m=f.art;level=ZhuMod.quality;scaleColor=Heavens.scaleColor(f);
    }
    void corner(Vec3 p,Vec3 normal,int col,float x,float y,boolean glow){
        v.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(col).setUv(x,y).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(glow?0xf000f0:0xd000d0).setNormal(pose,(float)normal.x,(float)normal.y,(float)normal.z);
    }
    void quad(Vec3 a,Vec3 b,Vec3 q,Vec3 r,int k,double alpha){
        if(alpha<.005)return;
        Vec3 n=b.subtract(a).cross(r.subtract(a)).normalize();if(n.lengthSqr()<.01)return;
        boolean phaseAccent=k==16;
        if(phaseAccent)k=11;
        boolean light=k>=7&&k!=12&&k!=15;
        int tint=light?255:(int)clamp(210+35*n.y+10*n.z,0,255);
        int rgb=tint*65793;
        if(k<=6||k==15){
            rgb=(((scaleColor>>16)&255)*tint/255<<16)|(((scaleColor>>8)&255)*tint/255<<8)|(scaleColor&255)*tint/255;
        }
        if(phaseAccent){
            // Continuous solar gold -> crimson-violet energy on the SAME geometry.
            // This tint is confined to the dragon's mane, whiskers and scale veins.
            double s=f.day,blend=Orbit.smooth(s);
            double red=185+70*blend,green=78+135*blend,blue=220-93*blend;
            if(m==WinterBreath){double ice=gate(t,0,m.end,20);red+=(165-red)*ice;green+=(221-green)*ice;blue+=(255-blue)*ice;}
            rgb=((int)red<<16)|((int)green<<8)|(int)blue;
        }
        int col=((int)(min(1,alpha)*255)<<24)|rgb;
        float x=(k%4)*.25f+.003f,y=(k/4)*.25f+.003f;
        corner(a,n,col,x,y,light);corner(b,n,col,x+.244f,y,light);
        corner(q,n,col,x+.244f,y+.244f,light);corner(r,n,col,x,y+.244f,light);
    }
    void cloth(Vec3 a,Vec3 b,Vec3 q,Vec3 r,int k,double opacity){
        quad(a,b,q,r,k,opacity);quad(r,q,b,a,k,opacity);
    }
    void stream(Vec3 a,Vec3 b,double w,int k,double alpha){
        Vec3 off=b.subtract(a).cross(UP).normalize().scale(w);
        cloth(a.subtract(off),b.subtract(off),b.add(off),a.add(off),k,alpha);
        cloth(a,b,b.add(0,w*1.65,0),a.add(0,w*1.65,0),k,alpha);
    }
    void spike(Vec3 base,Vec3 top,double w,int k,double alpha){
        var axis=top.subtract(base).normalize();
        Vec3 right=axis.cross(abs(axis.y)>.92?new Vec3(1,0,0):UP).normalize().scale(w);
        Vec3 up=axis.cross(right);Vec3[] cross={right,up,right.scale(-1),up.scale(-1)};
        for(int i=0;i<4;i++){
            Vec3 a=cross[i],b=cross[(i+1)%4];
            quad(base.add(a),base.add(b),top.add(b.scale(.045)),top.add(a.scale(.045)),k,alpha);
        }
    }
    // Overlap the end caps at each joint. A joint moves both adjacent pieces.
    void bone(Vec3 origin,Vec3 tip,double w,double end,int k){
        Vec3 axis=tip.subtract(origin).normalize();
        Vec3 side=axis.cross(abs(axis.y)>.96?new Vec3(1,0,0):UP).normalize();
        Vec3 up=side.cross(axis);
        Vec3 base=origin.subtract(axis.scale(w*.28)),top=tip.add(axis.scale(end*.27));
        int facets=level==0?5:8;
        Vec3 a=side;
        for(int i=1;i<=facets;i++){
            double angle=i*TAU/facets;
            Vec3 b=side.scale(cos(angle)).add(up.scale(sin(angle)));
            Vec3 v0=base.add(a.scale(w)),v1=base.add(b.scale(w)),v2=top.add(b.scale(end)),v3=top.add(a.scale(end));
            quad(v0,v3,v2,v1,k,1);
            quad(base,v0,v1,base.lerp(v1,.02),k,1);
            quad(top,v2,v3,top.lerp(v3,.02),k,1);
            a=b;
        }
    }
    void legs(){
        for(var leg:f.legs){
            double scale=leg.size();
            Vec3 a=leg.root(),b=leg.elbow(),w=leg.wrist(),p=leg.palm();
            Vec3 dir=leg.forward(),out=leg.outward(),across=new Vec3(dir.z,0,-dir.x);
            bone(a,b,.96*scale,.71*scale,2);
            bone(a.subtract(out.scale(.38*scale)),a.lerp(b,.43),1.04*scale,.78*scale,1);
            for(int q=0;q<3;q++){
                Vec3 k=a.lerp(b,.12+.19*q).add(UP.scale(.43*scale)).add(out.scale(.38*scale));
                spike(k,k.add(out.scale(.67*scale)).subtract(dir.scale(.68*scale)).add(0,.21*scale,0),(.37-.06*q)*scale,q==0?3:2,1);
            }
            bone(a.lerp(b,.39),a.lerp(b,.54),.89*scale,.86*scale,3);
            bone(b,w,.68*scale,.43*scale,3);
            bone(b,b.lerp(w,.17),.74*scale,.72*scale,1);
            bone(b.lerp(w,.73),b.lerp(w,.83),.56*scale,.54*scale,6);
            bone(b.lerp(w,.88),w,.51*scale,.48*scale,6);
            bone(w,p,.54*scale,.71*scale,3);
            bone(p.subtract(UP.scale(.19*scale)),p.add(UP.scale(.23*scale)),.74*scale,.62*scale,2);
            for(int i=-1;i<=2;i++){
                boolean spur=i==2;
                Vec3 tip=spur?dir.scale(-.64).add(out.scale(.69)).normalize():
                    dir.add(across.scale(i*(.56+.29*leg.grasp()))).normalize();
                Vec3 base=p.add(tip.scale(.42*scale));
                Vec3 knuckle=base.add(tip.scale((spur?.59:.94)*scale)).add(0,.14*scale,0);
                Vec3 hook=knuckle.add(tip.scale(.46*scale)).add(0,-.26*scale,0);
                Vec3 talon=hook.add(tip.scale(.21*scale)).add(0,-(.57+.18*leg.grasp())*scale,0);
                bone(base,knuckle,.28*scale,.24*scale,6);
                bone(knuckle,hook,.235*scale,.151*scale,8);
                spike(hook,talon,.173*scale,11,1);
            }
            for(int j=0;j<3;j++){
                Vec3 o=b.lerp(w,.12*j);
                Vec3 r=o.add(out.scale(.91)).subtract(dir.scale(1.41-.13*j)).add(0,1.03+.17*sin(.15*c+j),0);
                spike(o,r,.43*scale,j==0?4:6,1);
            }
        }
    }
    void skin(){
        Vec3[] old=null;Vec3 side=at(f.angle+PI/2,1,0);
        int sides=level==0?10:16;
        int mane=16;
        for(int i=0;i<=LINKS;i++){
            var p=f.spine[i];double w=width(i);
            Vec3 axis=f.spine[min(LINKS,i+1)].subtract(f.spine[max(0,i-1)]).normalize();
            Vec3 normal=axis.cross(side).normalize();side=normal.cross(axis).normalize();
            if(i==0&&normal.y<0){normal=normal.scale(-1);side=side.scale(-1);}
            Vec3[] ring=new Vec3[sides];
            for(int j=0;j<sides;j++){
                double a=TAU*j/sides;
                ring[j]=p.add(side.scale(cos(a)*w)).add(normal.scale(sin(a)*w*.96));
            }
            if(old!=null){
                for(int j=0;j<sides;j++){
                    int n=(j+1)%sides;
                    var a=old[j];var b=old[n];var h=ring[j];var k=ring[n];
                    int mirror=j<sides/2?min(j,sides/2-1-j):min(j-sides/2,sides-1-j);
                    int tile=j>=sides/2+1&&j<sides-1?(i%4==0?5:1):((i+mirror)%7==0?1:(i+mirror)%5==0?3:2);
                    quad(a,b,k,h,tile,1);
                    Vec3 ridge=h.lerp(k,.5).subtract(p).normalize();
                    if(level>0&&i<LINKS-6){
                        var tip=h.lerp(k,.5).add(axis.scale(.5)).add(ridge.scale(.23));
                        Vec3 l=a.lerp(h,.38).add(ridge.scale(.06)),r=b.lerp(k,.38).add(ridge.scale(.06));
                        quad(l,r,tip.lerp(r,.24),tip.lerp(l,.24),tile,1);
                        var edge=axis.scale(.09);
                        quad(tip.lerp(l,.24),tip.lerp(r,.24),tip.lerp(r,.24).add(edge),tip.lerp(l,.24).add(edge),i%9==0?6:5,1);
                        if(i<10&&j<sides/2&&j%2==0){
                            var foot=h.lerp(k,.5);
                            var pennant=foot.add(axis.scale(1.48)).add(ridge.scale(.32+.38*(1-i/13.)));
                            spike(foot.subtract(ridge.scale(.15)),pennant,.29,i%3==0?6:3,1);
                        }
                    }
                    if(j==0||j==sides/2){
                        Vec3 center=h.add(h.subtract(p).scale(.022));
                        Vec3 end=a.add(a.subtract(p).scale(.022));
                        stream(center,end,.053+sin(i*.74-c*.12)*.018,mane,.82);
                        if(i%11==3&&level>0)for(int q=0;q<12;q++){
                            double theta=q*PI/6;
                            var vec=center.add(normal.scale(.48*cos(theta))).add(axis.scale(.48*sin(theta)));
                            var vec2=center.add(normal.scale(.48*cos(theta+PI/6))).add(axis.scale(.48*sin(theta+PI/6)));
                            stream(vec,vec2,.073,7,1);
                        }
                    }
                }
            }
            var ridge=p.add(normal.scale(w*.84));
            spike(ridge,ridge.add(normal.scale(w*.55)).add(axis.scale(1.26)),w*.3,i%3==0?6:1,1);
            if(i<21&&i%(level==0?4:3)==0)for(int s:new int[]{-1,1}){
                var start=p.add(normal.scale(w*.57)).add(side.scale(s*w*.63));
                Vec3 last=start;
                for(int j=1;j<=8;j++){
                    double u=j/8.,len=.94-i*.036;
                    Vec3 next=start.add(axis.scale(u*8*len)).add(normal.scale(len*(3.8*u+u*sin(.16*c-j*.71+i)))).add(side.scale(s*u*(1.35+.65*cos(j*.59-.17*c))));
                    cloth(last,next,next.add(normal.scale(len*1.42*(1-u))),last.add(normal.scale(len*1.42*(1-u+.125))),j<4?3:mane,.85-u*.3);
                    stream(last,next,.12*(1-u),mane,.88);
                    last=next;
                }
            }
            old=ring;
        }
        // Fur breaks up the silhouette of the taper, with a restrained forked tip.
        for(int s=-1;s<=1;s++){
            Vec3 tip=f.spine[LINKS],tail=tip.subtract(f.spine[LINKS-1]).normalize();
            Vec3 last=f.spine[LINKS-2];
            for(int j=1;j<=12;j++){
                double u=j/12.;
                var point=tip.add(tail.scale(u*6-2.9)).add(side.scale(s*1.34*sin(u*2.58))).add(0,u*(1.3+.63*sin(c*.13-u*5)),0);
                stream(last,point,.49*(1.06-u),j<6?3:mane,.95);last=point;
            }
        }
        var head=f.spine[0];
        for(int s:new int[]{-1,1}){
            Vec3 last=head.add(new Vec3(s*1.62,-.11,5.48).yRot((float)f.yaw));
            for(int j=1;j<=32;j++){
                double u=j/32.;
                var w=head.add(new Vec3(s*(1.62+8.6*u+1.06*sin(8*u)), -.12+.9*sin(u*9)-u*1.2+u*1.35*sin(.1*c-u*8+s),5.46+2.7*sin(4.8*u)-7.2*u*u).yRot((float)f.yaw));
                stream(last,w,.112*(1.17-u),j<15?6:mane,1);last=w;
            }
            for(int k=0;k<4;k++){
                var start=head.add(new Vec3(s*1.56,1.76-.8*k,.16).yRot((float)f.yaw));
                last=start;
                for(int j=1;j<=14;j++){
                    double u=j/14.,flame=.52*sin(.14*c+2*k-u*9)*u;
                    Vec3 w=start.add(new Vec3(s*(3.45*sin(u*2.26)+flame),(2.3-k)*u*1.63+flame,-u*(7.8-k*.8)).yRot((float)f.yaw));
                    stream(last,w,.61*(1.09-u),j<6?2:j<10?4:mane,.94);last=w;
                }
            }
        }
    }
    void arc(Vec3 o,double rad,double width,double height,double begin,double end,int k,double alpha){
        if(rad<.1||rad>100||alpha<.005)return;
        int n=(int)max(6,min(56,rad*2+6)*(end-begin)/TAU);
        for(int i=0;i<n;i++){
            double a=begin+(end-begin)*i/n,b=begin+(end-begin)*(i+1)/n;
            var x=o.add(at(a,rad,.13));var y=o.add(at(b,rad,.13));
            cloth(x,y,o.add(at(b,rad+width,.14)),o.add(at(a,rad+width,.14)),k,alpha);
            if(height>.01)cloth(x,y,y.add(0,height,0),x.add(0,height,0),k,alpha*.53);
        }
    }
    void ring(Vec3 o,double r,double w,double h,int k,double a){arc(o,r,w,h,0,TAU,k,a);}
    void abyss(Vec3 ball,double radius,int rim,double opacity){
        for(int j=0;j<18;j++){
            double a=j*TAU/18+c*.038,b=a+TAU/18;
            for(int l=0;l<5;l++){
                double phi=PI*l/5,q=phi+PI/5;
                var v0=ball.add(at(a,radius*sin(phi),radius*cos(phi)));var v1=ball.add(at(b,radius*sin(phi),radius*cos(phi)));
                var v2=ball.add(at(b,radius*sin(q),radius*cos(q)));var v3=ball.add(at(a,radius*sin(q),radius*cos(q)));
                quad(v0,v3,v2,v1,12,opacity);
            }
        }
        ring(ball,radius,1,.44,rim,opacity);
        ring(ball,radius*1.42,.15,.52,10,opacity*.75);
    }
    void aura(){
        // Keep the aurora close to the moving spine instead of enclosing the sky.
        double flare=max(1-f.day,m==PhaseTransition?gate(t,0,m.end,22):0);
        if(flare>.03){
            int end=level==0?26:LINKS-5;
            for(int sign:new int[]{-1,1}){
                Vec3 last=null,edge=null;
                for(int i=3;i<=end;i++){
                    Vec3 axis=f.spine[i+1].subtract(f.spine[i-1]);
                    Vec3 side=new Vec3(axis.z,0,-axis.x).normalize();
                    double phase=.32*i-c*.113+sign*.61;
                    double opacity=flare*gate(i,3,end,6);
                    Vec3 strand=f.spine[i].add(side.scale(sign*(width(i)*.69+.44*sin(phase))))
                        .add(0,width(i)+.71+.47*cos(phase),0);
                    Vec3 top=strand.add(side.scale(.26*sign)).add(0,(.54+.32*sin(phase))*opacity,0);
                    if(last!=null){
                        cloth(last,strand,top,edge,sign<0?10:13,.51*opacity);
                        stream(last,strand,.065,sign<0?10:14,.85*opacity);
                    }
                    last=strand;edge=top;
                }
            }
        }
        // Foreshortened golden sun rays behind the upper neck. Fade as lids close.
        if(f.day>.52&&m!=PrimordialDaybreak){
            Vec3 root=f.spine[0].add(at(f.yaw,-5.4,3.4)),h=at(f.yaw+PI/2,1,0);
            for(int i=0;i<48;i++){
                double a=i*TAU/48+c*.012,b=a+TAU/48;
                var x=h.scale(cos(a)).add(0,sin(a),0);var y=h.scale(cos(b)).add(0,sin(b),0);
                double op=smooth((f.day-.52)*2.1),r=7.8+.24*sin(a*6+c*.083);
                cloth(root.add(x.scale(7.2)),root.add(x.scale(7.43)),root.add(y.scale(7.43)),root.add(y.scale(7.2)),7,op*.96);
                Vec3 depth=at(f.yaw,-.37,0);
                cloth(root.add(x.scale(7.43)),root.add(y.scale(7.43)),root.add(y.scale(7.58)).add(depth),root.add(x.scale(7.58)).add(depth),6,op*.64);
                if(i%4!=2)cloth(root.add(x.scale(6.62)).add(depth),root.add(x.scale(6.76)).add(depth),root.add(y.scale(6.76)).add(depth),root.add(y.scale(6.62)).add(depth),9,op*.66);
                spike(root.add(x.scale(r)),root.add(x.scale(r+(i%4==0?3:1.2))),.18,i%4==0?8:9,op*.85);
            }
        }
        if(abs(f.left-f.right)>.1||m==PrimordialDaybreak){
            Vec3 root=f.spine[0].add(at(f.yaw,-6,3));
            if(m==PrimordialDaybreak)root=new Vec3(0,48,0);
            for(int i=0;i<60;i++){
                double a=i*TAU/60+c*.023,b=a+TAU/60;
                var h=at(f.yaw+PI/2,1,0);
                var x=h.scale(cos(a)).add(0,sin(a),0);var y=h.scale(cos(b)).add(0,sin(b),0);
                cloth(root.add(x.scale(.01)),root.add(x.scale(9)),root.add(y.scale(9)),root.add(y.scale(.01)),12,.96);
                cloth(root.add(x.scale(9)),root.add(x.scale(9.59)),root.add(y.scale(9.59)),root.add(y.scale(9)),8,1);
                cloth(root.add(x.scale(9.6)),root.add(x.scale(i%3==0?12.3:10.3)),root.add(y.scale(10.5)),root.add(y.scale(9.6)),9,.72);
            }
        }
    }
    void spells(){
        switch(m){
            case DaybreakGaze,RedRainNorthernWilderness,SummerBreath->{
                boolean rain=m==RedRainNorthernWilderness,summer=m==SummerBreath;
                if(rain)for(int i=0;i<114+level*52;i++){
                    double y=38-((c*.87+i*18.74)%38);
                    var p=at(i*2.4,4+36*abs(sin(i*1.88)),y);
                    stream(p,p.add(.31,1.91,.12),.09,10,.85);
                }
                int k=rain?10:summer?9:8;
                for(int i=0;i<(rain?13:summer?6:7);i++){
                    var p=f.mark(i);double dd=d-(rain?i*4:0);double r=rain?4.7:summer?7:4;
                    if(dd< -52||dd>(summer?41:13))continue;
                    ring(p,r-.33,.36,.36,k,1);
                    ring(p,r-.4,.36-r+.4,0,k,.14);
                    if(dd<0)ring(p,max(.1,r*(-dd/52)),.14,1.1,k,.76);
                    else {
                        double h=summer?1.7+sin(dd*.44):33*pulse(dd-4,10);
                        ring(p,r-.25,.22,.18,k,.38);
                        for(int j=0;j<6;j++){
                            Vec3 root=p.add(at(j*TAU/6,r*.78,.08));
                            spike(root,root.add(0,h*(.84+.16*sin(j*4)),0),.29,k,.46);
                        }
                    }
                }
                if(summer&&d>32)ring(ZERO,(d-32)*1.5,1.41,3,9,.89);
                if(rain&&d>=35)ring(ZERO,13,.46,d>=59?10:.67,10,.96);
            }
            case WinterBreath,NightfallNineDarknesses->{
                boolean ice=m==WinterBreath;
                for(int i=0;i<(ice?3:9);i++){
                    double r=f.wave(i);
                    if(r<0||r>42)continue;
                    if(!ice){
                        ring(ZERO,r,.86,1.3,12,.96);ring(ZERO,r+.82,.22,.51,10,.98);
                    }else for(int j=0;j<8;j++){
                        double a=(j*TAU-i*3)/8;
                        arc(ZERO,r-1.1,2.19,.47,a,a+PI/8,14,.87);
                        for(int k=0;k<4;k++){
                            var p=at(a+(k+.5)*PI/40,r,0);
                            spike(p,p.add(at(a,.61,2.8+.98*sin(c*.33+j+k))),.94,k%2==0?14:11,.79);
                        }
                    }
                }
                if(!ice&&d>33)ring(ZERO,8,.36,d>=58?6:.42,10,.9);
                if(d<0)ring(ZERO,4+12*smooth(t/m.hit),.4,1,ice?14:10,.88);
            }
            case ScarletSerpentSweep->{
                ring(ZERO,12,.3,.6,7,.74);
                if(d>38)ring(ZERO,13+(d-38)*1.1,.61,.9,9,.84);
                for(int i=0;i<LINKS;i++){
                    var x=f.spine[i].multiply(1,0,1).add(0,.2,0);
                    var y=f.spine[i+1].multiply(1,0,1).add(0,.2,0);
                    stream(x,y,width(i),d<0?6:10,.25);
                }
            }
            case TorchBreath->{
                var h=f.spine[0].add(at(f.yaw,5,-1.43));
                for(int i=-1;i<=1;i+=2)stream(h.multiply(1,0,1).add(0,.23,0),h.add(at(f.yaw+i*.37,44,0)).multiply(1,0,1).add(0,.23,0),.28,7,.94);
                if(d<0||d>=47)break;
                for(int i=0;i<21;i++){
                    double a=i*TAU/21;
                    Vec3 last=h;
                    for(int j=1;j<=14;j++){
                        double z=min(45,2*d+1)*j/14.;
                        Vec3 p=h.add(at(f.yaw,z,-min(z*.28,h.y-1))).add(at(f.yaw+PI/2,z*.37*cos(a),z*.14*(1+sin(a))+.37*cos(.46*c+j)));
                        stream(last,p,.12+z*.013,i%4==0?10:i%3==0?9:11,.38);last=p;
                    }
                }
            }
            case HeavenSplittingWind->{
                for(int j=0;j<9;j++){
                    Vec3 prev=null;
                    for(int i=0;i<=30;i++){
                        double u=i/30.,a=j*TAU/9+c*.092+u*2.97;
                        Vec3 p=at(a,5+u*34,1.15+u*6+.87*sin(a*4));
                        if(prev!=null)stream(prev,p,.58*sin(PI*u),14,.75);
                        if(i%6==0)spike(p,p.add(.42,.73,.48),.43,5,1);prev=p;
                    }
                }
            }
            case EclipseJudgment->{
                for(int i=0;i<2;i++){
                    double a=f.gap()+i*PI;
                    arc(ZERO,.2,39,0,a,a+PI,i==0?8:12,.24);
                    if(f.wave(i)>0&&f.wave(i)<42)arc(ZERO,f.wave(i)-1,2,3,a,a+PI,i==0?7:10,.94);
                }
                if(d>51)ring(ZERO,10,.4,d>=73?7:.81,9,.92);
            }
            case TorchOfNineDarknesses->{
                for(int i=0;i<9;i++){
                    var p=f.mark(i);double delta=d-13*i;
                    if(delta>12)continue;
                    double h=delta<0?min(33-i*2.6,-delta*.77):1;
                    abyss(p.add(0,h+1,0),2.52*(1-smooth(delta/12)),7,.96);
                    ring(p,5.5,.36,delta<0?.3:6,delta<0?9:8,.83);
                }
                if(d>104)ring(ZERO,f.wave(0),1,2.5,7,.91);
            }
            case PrimordialDaybreak->{
                double half=acos(.42)/4;
                for(int j=0;j<4;j++){
                    double a=f.gap()+j*PI/2;
                    arc(ZERO,4,35,.4,a-half,a+half,12,.73);
                    for(int i=0;i<4;i++)arc(ZERO,1+(41+i*5)*(1-smooth(t/61)),1.5,2,a+half,a+PI/2-half,7,.83);
                }
                if(d>=0)ring(ZERO,1.72*d,3,7,11,.72);
            }
            case EternalNightCollapse->{
                ring(ZERO,f.safeRing()-4,8,1,8,.56);
                for(int i=0;i<9;i++){
                    double r=(12+i*4)*(1-smooth((t-31)/84));
                    ring(ZERO,r,.34,2,13,.72);
                }
                if(d>=0)ring(ZERO,d*1.68,2,7,d<11?8:10,.9);
            }
            default->{}
        }
    }
    // Spatial accents are built from tapered geometry, not stacked flat
    // decals. Every envelope follows the exact Orbit hit windows.
    void fluxCrest(Vec3 o,double radius,double thick,double height,double start,double end,int base,int edge,double alpha){
        if(radius<.20||radius>43||alpha<.01)return;
        int n=level==0?20:46;
        n=max(5,(int)(n*(end-start)/TAU));
        for(int i=0;i<n;i++){
            double a=start+(end-start)*i/n,b=start+(end-start)*(i+1)/n;
            double ha=height*(.67+.33*sin(a*5+c*.21)),hb=height*(.67+.33*sin(b*5+c*.21));
            Vec3 a0=o.add(at(a,radius-thick*.35,.10)),b0=o.add(at(b,radius-thick*.35,.10));
            Vec3 a1=o.add(at(a,radius+thick*.30,ha)),b1=o.add(at(b,radius+thick*.30,hb));
            Vec3 a2=o.add(at(a,radius+thick,.13)),b2=o.add(at(b,radius+thick,.13));
            cloth(a0,b0,b1,a1,base,alpha*.64);
            cloth(a1,b1,b2,a2,base,alpha*.42);
            stream(a1,b1,.105,edge,alpha);
        }
    }
    void shards(Vec3 o,double rad,double height,double age,int color,int count,double alpha){
        if(alpha<.01||age<0)return;
        count=level==0?max(5,count/2):count;
        for(int j=0;j<count;j++){
            double a=j*2.399963,variation=.5+.5*sin(j*7.321);
            double rr=rad*(.35+.65*variation),y=.18+height*(.38+.62*variation)*max(0,sin(PI*clamp(age/15,0,1)));
            Vec3 p=o.add(at(a,rr,y)),q=p.add(at(a+.21,.22+.4*variation,.35+.55*variation));
            spike(p,q,.12+.15*variation,color,alpha);
        }
    }
    void column(Vec3 o,double radius,double height,int base,int rim,double alpha){
        if(height<.05||alpha<.01)return;
        int facets=level==0?10:18;
        for(int i=0;i<facets;i++){
            double a=i*TAU/facets,b=(i+1)*TAU/facets;
            Vec3 p=o.add(at(a,radius*.72,.12)),q=o.add(at(b,radius*.72,.12));
            Vec3 p1=o.add(at(a,radius*.38,height*.52)),q1=o.add(at(b,radius*.38,height*.52));
            Vec3 p2=o.add(at(a,radius*.12,height)),q2=o.add(at(b,radius*.12,height));
            cloth(p,q,q1,p1,base,alpha*.30);cloth(p1,q1,q2,p2,base,alpha*.42);
            if(i%3==0){stream(p,p1,.11,rim,alpha*.88);stream(p1,p2,.07,rim,alpha*.76);}
        }
        ring(o,radius*.81,.12,.15,rim,alpha);
        ring(o.add(0,height*.25,0),radius*.61,.12,.08,rim,alpha*.86);
        ring(o.add(0,height*.58,0),radius*.37,.10,.08,rim,alpha*.65);
    }
    void vortex(Vec3 o,double radius,double height,double rotation,int base,int edge,double alpha,int arms){
        if(alpha<.01)return;
        int segments=level==0?14:27;arms=level==0?min(4,arms):arms;
        for(int j=0;j<arms;j++){
            Vec3 last=null;
            for(int i=0;i<=segments;i++){
                double u=i/(double)segments,a=rotation+j*TAU/arms+u*TAU*.76;
                Vec3 p=o.add(at(a,radius*(.30+.70*u),height*(.14+.86*u)));
                if(last!=null){
                    var offset=at(a,.35+.40*sin(PI*u),.20);
                    cloth(last,p,p.add(offset),last.add(offset),base,alpha*.32);
                    stream(last,p,.06+.13*sin(PI*u),edge,alpha*.79);
                }
                last=p;
            }
        }
    }
    void orbitBand(Vec3 o,double rad,double tilt,double rotation,int k,double alpha){
        if(rad<.1||alpha<.01)return;
        int seg=level==0?24:42;
        for(int i=0;i<seg;i++){
            double a=i*TAU/seg+rotation,b=(i+1)*TAU/seg+rotation;
            Vec3 x=new Vec3(cos(a)*rad,sin(a)*rad*sin(tilt),sin(a)*rad*cos(tilt));
            Vec3 y=new Vec3(cos(b)*rad,sin(b)*rad*sin(tilt),sin(b)*rad*cos(tilt));
            double thick=.06+.13*abs(sin(a*3+c*.13));
            cloth(o.add(x),o.add(y),o.add(y.scale(1.06)),o.add(x.scale(1.06)),k,alpha*.70);
            stream(o.add(x.scale(1.02)),o.add(y.scale(1.02)),thick,k,alpha);
        }
    }
    void comet(Vec3 o,double radius,double progress,int base,int edge,double alpha){
        if(alpha<.01)return;
        double z=radius*progress;
        for(int j=0;j<(level==0?7:14);j++){
            double a=j*TAU/(level==0?7:14)+c*.13;
            Vec3 head=o.add(at(a,z,.4+z*.11)),tail=o.add(at(a-.29,max(0,z-3),.13+z*.05));
            stream(tail,head,.23*(1-progress*.6),base,alpha*.62);
            spike(head,head.add(at(a,.44,.28)),.23,edge,alpha);
        }
    }
    // Twelve independent signatures, using their own geometry and timing.
    void signatures(){
        double hit=max(0,pulse(d-3,12)),warn=d<0?smooth((t-6)/max(1,m.hit-8)):0;
        switch(m){
            case DaybreakGaze->{
                for(int i=0;i<7;i++){
                    Vec3 p=f.mark(i);double pre=warn,impact=pulse(d-4,11);
                    if(pre>.01){orbitBand(p.add(0,.85,0),3.8,PI/16,c*.04+i,7,pre*.58);
                        for(int j=0;j<5;j++){double a=j*TAU/5+c*.026;Vec3 q=p.add(at(a,3.5,.12));spike(q,q.add(0,.68+1.22*pre,0),.17,8,pre*.70);}}
                    if(impact>.01){column(p,3.7,27*impact+1,9,11,impact);fluxCrest(p,1+3.2*smooth(d/8),.55,1.5,0,TAU,7,11,impact);shards(p,4.3,4,d,8,14,impact);}
                }
                if(warn>.1){var h=f.spine[0].add(at(f.yaw,5.0,1.0));orbitBand(h,3.3,.9,c*.10,8,warn*.66);}
            }
            case NightfallNineDarknesses->{
                for(int i=0;i<9;i++){
                    double r=f.wave(i);if(r<.2||r>41)continue;
                    fluxCrest(ZERO,r,.95,1.44+(i%3)*.24,0,TAU,12,10,.88);
                    if(level>0)for(int j=0;j<11;j++){
                        double a=j*TAU/11+c*.047+i*.28;
                        var p=at(a,r,.18);var q=at(a+.09,r+.35,1.4+.7*sin(j+c*.13));
                        stream(p,q,.17,13,.83);
                    }
                }
                if(d>42&&d<70){
                    double q=smooth((d-42)/16),fade=1-smooth((d-61)/9);
                    vortex(ZERO,8*(1-q)+1,.6+7*q,-c*.082,12,13,fade,6);
                    if(d>56){abyss(new Vec3(0,4,0),max(.3,3.8*fade),10,fade*.76);fluxCrest(ZERO,8,.62,2.4,0,TAU,12,10,fade);}
                }
            }
            case ScarletSerpentSweep->{
                if(d>=0&&d<56){
                    int stride=level==0?7:4;
                    for(int i=2;i<LINKS;i+=stride){
                        var a=f.spine[i].multiply(1,0,1).add(0,.18,0);var b=f.spine[min(LINKS,i+stride)].multiply(1,0,1).add(0,.18,0);
                        Vec3 side=b.subtract(a).cross(UP).normalize();
                        cloth(a.add(side.scale(-width(i))),b.add(side.scale(-width(i))),b.add(0,.8,0),a.add(0,.8,0),5,.45);
                        stream(a.add(side.scale(width(i))),b.add(side.scale(width(i))),.22,9,.86);
                        if(i%8==2)shards(a,width(i)*1.3,2.3,(d+i)%15,6,5,.60);
                    }
                    if(d>38)fluxCrest(ZERO,13+(d-38)*1.1,1.25,1.1,0,TAU,9,8,.79);
                }
            }
            case TorchBreath->{
                var mouth=f.spine[0].add(at(f.yaw,5,-1.43));
                if(d<0&&warn>.05){
                    vortex(mouth,2.1,.95,-c*.10,9,8,warn*.74,5);
                    orbitBand(mouth,2.05,PI/2,c*.1,9,warn*.8);
                }
                if(d>=0&&d<47){
                    double len=min(45,2*d+1),fade=1-smooth((d-38)/9);
                    int angular=level==0?9:16,sections=level==0?7:12;
                    Vec3 forward=at(f.yaw,1,0),side=at(f.yaw+PI/2,1,0);
                    for(int i=0;i<sections;i++){
                        double z0=len*i/sections,z1=len*(i+1)/sections;
                        Vec3 center0=mouth.add(forward.scale(z0)).add(0,-min(z0*.28,mouth.y-1)+z0*.13,0);
                        Vec3 center1=mouth.add(forward.scale(z1)).add(0,-min(z1*.28,mouth.y-1)+z1*.13,0);
                        for(int j=0;j<angular;j++){
                            double a=j*TAU/angular+c*.07,b=(j+1)*TAU/angular+c*.07;
                            Vec3 p=center0.add(side.scale(z0*.37*cos(a))).add(0,z0*.12*sin(a),0);
                            Vec3 q=center0.add(side.scale(z0*.37*cos(b))).add(0,z0*.12*sin(b),0);
                            Vec3 p1=center1.add(side.scale(z1*.37*cos(a+.32))).add(0,z1*.12*sin(a+.32),0);
                            Vec3 q1=center1.add(side.scale(z1*.37*cos(b+.32))).add(0,z1*.12*sin(b+.32),0);
                            cloth(p,q,q1,p1,j%4==0?10:9,fade*.20);
                            if(j%4==0)stream(p,p1,.15+z0*.009,8,fade*.77);
                        }
                        if(i%3==0)stream(center0,center1,.38+z1*.018,11,fade*.86);
                    }
                }
            }
            case WinterBreath->{
                for(int i=0;i<3;i++){
                    double r=f.wave(i);if(r<.2||r>41)continue;
                    for(int j=0;j<8;j++){
                        double a=(j*TAU-i*3)/8;
                        fluxCrest(ZERO,r,1.33,1.3,a+.045,a+PI/8-.025,14,11,.88);
                        for(int k=0;k<3;k++){
                            double q=a+(k+.5)*PI/25;Vec3 p=at(q,r-.6,.06);double h=2.4+1.3*sin(k*2+i);
                            bone(p,p.add(at(q,.22,h*.70)),.40,.22,14);
                            spike(p.add(at(q,.22,h*.70)),p.add(at(q,.4,h)),.25,11,.96);
                        }
                    }
                    if(level>0)shards(ZERO,r,2.9,(d-i*21)%15,14,12,.66);
                }
            }
            case SummerBreath->{
                for(int i=0;i<6;i++){
                    Vec3 p=f.mark(i);double live=gate(d,0,41,7);
                    if(warn>.02)orbitBand(p.add(0,.3,0),6.8,0,c*.05+i,9,warn*.60);
                    if(live>.02){
                        vortex(p,6.8,3.7,c*.10+i,10,9,live*.73,5);
                        for(int j=0;j<7;j++){
                            double a=j*TAU/7+c*.013;Vec3 x=p.add(at(a,1,.14)),y=p.add(at(a+.16,6.1,.13));
                            stream(x,y,.16,10,live*.83);
                        }
                        shards(p,6.5,2.6,d%15,9,11,live*.64);
                    }
                }
                if(d>32)fluxCrest(ZERO,(d-32)*1.5,1.4,2.6,0,TAU,10,9,.91);
            }
            case HeavenSplittingWind->{
                double active=gate(t,0,m.end,14),spin=c*.085;
                vortex(ZERO,34,8,spin,5,14,active*.84,6);
                vortex(ZERO,22,13,-spin*.72,12,11,active*.57,4);
                if(d>50&&d<70){double p=pulse(d-60,12);fluxCrest(ZERO,11+max(0,d-58)*1.8,1.5,5,0,TAU,14,11,p);shards(ZERO,23,6,d-50,6,24,p);}
            }
            case RedRainNorthernWilderness->{
                for(int i=0;i<13;i++){
                    var p=f.mark(i);double dd=d-i*4;
                    if(dd<0&&dd>-18)ring(p,max(.2,4.5*(-dd/18)),.15,.17,10,.64);
                    double impact=pulse(dd-3,9);
                    if(impact>.02){
                        column(p,3.3,7.6*impact,12,10,impact*.84);
                        fluxCrest(p,1+3.6*smooth(dd/7),.42,.64,0,TAU,10,8,impact);
                        shards(p,4,3,dd,10,12,impact);
                    }
                }
                if(d>53&&d<69)fluxCrest(ZERO,13,.85,4*pulse(d-60,10)+.3,0,TAU,12,10,.86);
            }
            case EclipseJudgment->{
                for(int i=0;i<2;i++){
                    double r=f.wave(i),a=f.gap()+i*PI;
                    if(r>.5&&r<42){fluxCrest(ZERO,r,1.8,2.7,a,a+PI,i==0?7:12,i==0?11:10,.95);}
                }
                if(d>58&&d<87){
                    double x=pulse(d-74,15);
                    var o=new Vec3(0,3,0);
                    orbitBand(o,5+3*x,PI/2,c*.07,7,x);
                    orbitBand(o,5+3*x,-PI/3,-c*.06,13,x);
                    vortex(ZERO,9,6*x,c*.10,12,8,x,6);
                    if(d>=73)fluxCrest(ZERO,min(10,2+(d-73)*1.6),1,4*x,0,TAU,9,11,x);
                }
            }
            case TorchOfNineDarknesses->{
                for(int i=0;i<9;i++){
                    Vec3 p=f.mark(i);double dd=d-i*13;if(dd>12||dd<-48)continue;
                    double h=dd<0?min(33-i*2.6,-dd*.77):1,r=2.52*(1-smooth(dd/12)),alpha=1-smooth((dd-6)/6);
                    var o=p.add(0,h+1,0);
                    orbitBand(o,r*1.28,.42,c*.09+i,8,alpha);
                    orbitBand(o,r*1.45,-.67,-c*.08+i,13,alpha*.80);
                    if(dd<0)vortex(o.add(0,-h*.32,0),max(.3,r*1.6),min(5,h),c*.065,12,9,alpha*.68,4);
                    else{column(p,4.9,11*pulse(dd-4,7),10,8,alpha);shards(p,5,3,dd,8,9,alpha);}
                }
                if(d>104)fluxCrest(ZERO,f.wave(0),1.4,3.3,0,TAU,12,8,.87);
            }
            case PrimordialDaybreak->{
                double half=acos(.42)/4;
                for(int j=0;j<4;j++){
                    double a=f.gap()+j*PI/2;
                    for(int i=0;i<3;i++){
                        double r=1+(41+i*4)*(1-smooth(t/61));
                        fluxCrest(ZERO,r,1.32,2.6,a+half,a+PI/2-half,7,11,warn*.86);
                    }
                    if(d>=0){double r=1.72*d;fluxCrest(ZERO,r,2.3,6*pulse(d-4,10)+.5,a+half,a+PI/2-half,9,11,.91);}
                }
                if(d<0)orbitBand(new Vec3(0,46,0),12,PI/2,c*.043,8,warn*.88);
            }
            case EternalNightCollapse->{
                for(int i=0;i<9;i++){
                    double r=(12+i*4)*(1-smooth((t-31)/84));
                    if(r>.2&&r<43)fluxCrest(ZERO,r,.55,2.5,0,TAU,12,13,.62);
                }
                double safe=f.safeRing();ring(ZERO,safe-4,.2,.22,8,.92);ring(ZERO,safe+4,.2,.22,8,.92);
                if(d<0&&t>40)vortex(ZERO,35*(1-smooth((t-40)/73))+2,9,c*-.061,12,13,.76,6);
                if(d>=0){
                    double x=pulse(d-4,16);var o=new Vec3(0,4,0);
                    orbitBand(o,4+7*x,PI/2,c*.13,8,x);orbitBand(o,5+8*x,-.8,-c*.11,10,x);
                    fluxCrest(ZERO,d*1.68,2.0,6*x+.5,0,TAU,12,8,x);
                    shards(ZERO,d*1.45,7,d,10,28,x);
                }
            }
            case PhaseTransition->{
                double a=gate(t,0,m.end,17);vortex(ZERO,19,34,c*.05,10,8,a*.72,7);
                for(int i=0;i<4;i++)orbitBand(new Vec3(0,10+i*7,0),12+i*2,.4+i*.34,c*.042+i, i%2==0?8:13,a*.80);
            }
            case WakeUpFromMountZhong->{double a=gate(t,0,m.end,18);fluxCrest(ZERO,5+t*.34,.55,1.1,0,TAU,12,9,a*.6);}
            case DeathCollapse->{double a=pulse(d-1,22);fluxCrest(ZERO,5+max(0,d)*1.02,1.2,4*a,0,TAU,10,8,a);shards(ZERO,17,5,d,9,24,a);}
            default->{}
        }
    }
    void draw(){skin();legs();aura();spells();signatures();}
}
