package abyss;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static abyss.Hazards.*;
import static abyss.Rig.Move.*;
import static com.everterra.next.c9.NiflheimChamber.WELLS;

/** Separate, emissive Niflheim material pass. All ground patterns follow Hazards. */
final class AbyssFx {
    final PoseStack.Pose pose; final VertexConsumer v; final Rig r;
    final double t,u,env;
    static final Vec3 UP=new Vec3(0,1,0), X=new Vec3(1,0,0);
    AbyssFx(PoseStack.Pose pose,VertexConsumer v,Rig r){this.pose=pose;this.v=v;this.r=r;t=r.t;u=r.age-r.move.wind;env=Rig.window(r.age,r.move.duration(),7,13);}
    static Vec3 p(double x,double y,double z){return new Vec3(x,y,z);}
    static double fract(double x){return x-floor(x);}
    static double hash(int i){return fract(sin(i*47.519+9.13)*43758.5453);}
    Vec3 polar(double a,double rad,double y){return ring(a,rad).add(0,y,0);}
    Vec3 floorOf(Vec3 a){return p(a.x,.13,a.z);}
    void face(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int tile,double alpha){
        if(alpha<=.015)return;
        Vec3 n=b.subtract(a).cross(d.subtract(a)).normalize();
        if(n.lengthSqr()<.01)return;
        double l=.96+.04*abs(n.y);
        int col=((int)(clamp(alpha,0.,1.)*255)<<24)|((int)(255*l)*0x10101);
        float tx=(tile%4)*.25f+.007f,ty=(tile/4)*.25f+.007f;
        Vec3[] f={a,b,c,d};
        for(int i=0;i<4;i++){
            Vec3 q=f[i];v.addVertex(pose,(float)q.x,(float)q.y,(float)q.z).setColor(col)
            .setUv(tx+(i==1||i==2?.236f:0),ty+(i>=2?.236f:0)).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(0xf000f0).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
        }
    }
    // Angular bevels, tapered prismatic fibres, and ribbon walls rather than floating cubes.
    void tube(Vec3 a,Vec3 b,double w0,double w1,int tile,double alpha,int sides){
        Vec3 d=b.subtract(a);
        if(d.lengthSqr()<.00001||a.horizontalDistance()>31&&b.horizontalDistance()>31)return;
        Vec3 dir=d.normalize(),s=dir.cross(abs(dir.y)>.92?X:UP).normalize(),z=dir.cross(s).normalize();
        for(int j=0;j<sides;j++){
            double q=j*TAU/sides,p=(j+1)*TAU/sides;
            Vec3 h=s.scale(cos(q)).add(z.scale(sin(q))),k=s.scale(cos(p)).add(z.scale(sin(p)));
            face(a.add(h.scale(w0)),a.add(k.scale(w0)),b.add(k.scale(w1)),b.add(h.scale(w1)),tile,alpha);
        }
    }
    void strand(Vec3 a,Vec3 b,double w0,double w1,int tile,double alpha){tube(a,b,w0,w1,tile,alpha,4);}
    void shard(Vec3 c,double height,double width,double a,int tile,double alpha){
        Vec3 tip=c.add(cos(a)*height*.38,height,sin(a)*height*.38);
        tube(c,c.add(0,height*.36,0),width,width*1.17,tile,alpha,4);
        tube(c.add(0,height*.36,0),tip,width*1.17,.015,tile,alpha,4);
    }
    void arc(Vec3 origin,double radius,double from,double to,double low,double high,int k,double alpha,int steps){
        if(radius<.15||high<=0)return;
        for(int i=0;i<steps;i++){
            double a=from+(to-from)*i/steps,b=from+(to-from)*(i+1)/steps;
            Vec3 aa=origin.add(polar(a,radius,low)),bb=origin.add(polar(b,radius,low));
            Vec3 cc=origin.add(polar(b,radius-.18,low+high)),dd=origin.add(polar(a,radius-.18,low+high));
            face(aa,bb,cc,dd,k,alpha);
        }
    }
    void fractured(Vec3 center,double radius,int branches,int color,double power,double alpha){
        if(radius<=.2||alpha<=.02)return;
        Vec3 c=floorOf(center);
        for(int i=0;i<branches;i++){
            double a=i*TAU/branches+hash(i+5)*.28;
            Vec3 prev=c.add(polar(a,.3,.07));
            for(int j=1;j<=5;j++){
                double f=j/5.;
                Vec3 q=c.add(polar(a+(hash(i*19+j)-.5)*.34,radius*f,.075+.11*sin(f*PI)*power));
                strand(prev,q,.10*(1-f)+.032,.035,color,alpha);
                if(j==2||j==4){
                    Vec3 branch=q.add(polar(a+(i%2==0?-.9:.9),radius*.19,.07));
                    strand(q,branch,.06,.012,color,alpha*.65);
                }
                prev=q;
            }
        }
    }
    void ember(Vec3 origin,int n,double height,double radius,int tile,double alpha){
        for(int i=0;i<n;i++){
            double f=fract(hash(i+10)+t*.018),a=i*2.399;
            Vec3 q=origin.add(polar(a,radius*(.2+.8*f),.15+height*f));
            strand(q,q.add(polar(a,.09+.15*f,.16+f*.43)),.052+hash(i)*.052,.012,tile,alpha*(1-f));
        }
    }
    void warning(Vec3 pos,double rad,int tile){
        if(u>=0)return;
        double a=.35+.42*Rig.ease(r.age/r.move.wind);
        for(int i=0;i<6;i++){
            double phi=i*TAU/6+t*.005;
            arc(floorOf(pos),rad,phi,phi+.65,0,.16,tile,a,8);
            Vec3 q=floorOf(pos).add(polar(phi,rad,.04));
            strand(q,q.add(polar(phi+PI,.7,.14)),.09,.03,tile,a);
        }
    }
    void groundBurst(Vec3 pos,double radius,int count,int tile){
        if(u<0)return;
        double f=Rig.ease(u/14),fade=1-Rig.ease((u-9)/19);
        fractured(pos,radius*f,count,tile,f,fade*.97);
        // Underlying ruptured root veins: irregular depth, bright channel
        // with darker bark flanking it. Do not use a filled warning disk.
        for(int i=0;i<count;i++){
            double a=i*TAU/count+.10*hash(i);
            Vec3 q=floorOf(pos).add(polar(a,radius*f*.28,0));
            Vec3 tip=floorOf(pos).add(polar(a+.19*hash(i+4),radius*f,.10));
            strand(q,tip,.23*fade,.035,1,fade*.76);
            strand(q.add(0,.08,0),tip.add(0,.07,0),.095*fade,.02,tile,fade*.98);
        }
        for(int i=0;i<count;i++){
            double a=i*TAU/count+.12*hash(i),d=radius*f*(.4+.6*hash(i*4+1));
            Vec3 q=floorOf(pos).add(polar(a,d,0));
            double h=(.5+2*hash(i+30))*sin(PI*clamp((u-2)/25,0.,1.));
            shard(q,h*1.38,.42+hash(i)*.27,a,i%3==0?tile:1,fade*.93);
            if(h>.10){Vec3 tip=q.add(polar(a+.6,.48,h*.74));strand(q,tip,.17,.025,tile,fade*.95);}
        }
        if(u<22)for(int i=0;i<5;i++){
            double a=i*TAU/5;
            arc(floorOf(pos),radius*f,a,a+.7,.08,1.14*fade,tile,fade*.85,10);
            arc(floorOf(pos),max(.1,radius*f-.42),a+.04,a+.65,.12,.45*fade,4,.8*fade,8);
        }
        if(u<30)ember(floorOf(pos),24,2.8,radius*f,tile,fade*.90);
    }
    void tether(Vec3 from,Vec3 to,int tile,double alpha,int key){
        Vec3 diff=to.subtract(from);Vec3 prev=from;
        Vec3 s=diff.cross(UP).normalize();if(s.lengthSqr()<.1)s=X;
        for(int j=1;j<=18;j++){
            double f=j/18.,e=sin(f*PI);
            Vec3 q=from.lerp(to,f).add(s.scale(e*.55*sin(f*TAU*2-t*.12+key))).add(0,e*(.8+.3*sin(t*.09+f*9)),0);
            strand(prev,q,.17+.08*sin(f*18-t*.3),.13,tile,alpha);
            if(j%3==0)strand(prev.add(0,.09,0),q.add(0,.09,0),.061,.043,8,alpha*.84);
            if(j%4==0)strand(q,q.add(0,.2+hash(j)*.35,0),.07,.006,8,alpha*.82);
            prev=q;
        }
    }
    void nodes(int mask){
        if(u>=0)return;
        for(int i=0;i<3;i++)if((mask&(1<<i))!=0){
            Vec3 q=node(i);double pulse=.85+.15*sin(t*.2+i);
            // Three faceted corpse-lantern reliquaries, actual vulnerable nodes.
            tube(q.add(0,-.74,0),q,.08,.68*pulse,2,.96,6);
            tube(q,q.add(0,.90,0),.68*pulse,.04,4,.90,6);
            for(int j=0;j<4;j++){
                double a=j*PI/2+t*.035;
                Vec3 foot=q.add(polar(a,1.40,-.72));
                Vec3 tip=q.add(polar(a+.4,.62,1.28));
                strand(foot,q.add(polar(a,1.13,.57)),.30,.22,1,.96);
                strand(q.add(polar(a,1.13,.57)),tip,.22,.015,6,.94);
            }
            tether(q,r.hit(17),7,.76,i);
            ember(q.add(0,-.7,0),8,2.3,1.3,8,.85);
        }
    }
    void breath(){
        Vec3 origin=r.hit(16),dir=cone(r),side=dir.cross(UP).normalize(),up=side.cross(dir).normalize();
        if(side.lengthSqr()<.1)side=X;
        double length=u<0?28:min(28,4+u*2.1),alpha=u<0?.32:.9*(1-Rig.ease((u-r.move.active+10)/10));
        // Exact cone edge from Hazards; mouth-centred corkscrew of poisonous vapor.
        for(int k=0;k<6;k++){
            Vec3 prev=origin;
            for(int j=1;j<=18;j++){
                double z=length*j/18.,rad=(1.1+z*.40)*(u<0?.98:.75+.20*sin(j*.52+t*.17+k));
                double a=k*TAU/6+z*.19-t*.11;
                Vec3 q=origin.add(dir.scale(z)).add(side.scale(rad*cos(a))).add(up.scale(rad*sin(a)));
                strand(prev,q,u<0?.065:.085+z*.006,u<0?.045:.09,k==0?8:k%3==0?4:7,alpha*.7);
                prev=q;
            }
        }
        if(u>=0){
            for(int j=0;j<12;j++){
                double f=j/12.,z=length*f,next=length*(j+1)/12.;
                double a=(1.1+.40*z)*(.53+.15*sin(t*.15+j*.85));
                double b=(1.1+.40*next)*(.53+.15*sin(t*.15+(j+1)*.85));
                Vec3 from=origin.add(dir.scale(z)),to=origin.add(dir.scale(next));
                Vec3 drift=side.scale(.14*z*sin(t*.10+j*.24));
                tube(from.add(drift),to.add(drift),a,b,6,.17*alpha,8);
                if(j<7)tube(from,to,a*.46,b*.39,7,.29*alpha,6);
            }
            for(int i=0;i<32;i++){
                double f=fract(hash(i+413)+t*.044),z=.8+f*length,a=i*2.399+t*.12;
                double rad=(1.1+z*.40)*.71*sqrt(hash(i+212));
                Vec3 q=origin.add(dir.scale(z)).add(side.scale(rad*cos(a))).add(up.scale(rad*sin(a)));
                double w=.22+z*.047;
                tube(q.subtract(dir.scale(.46)),q,w*.28,w,i%4==0?8:5,.35*alpha*(1-f*.6),5);
                tube(q,q.add(dir.scale(.9+w)),w,.025,6,.34*alpha*(1-f*.6),5);
            }
        }
        if(u>=0)for(int i=0;i<52;i++){
            double f=fract(hash(i+34)+t*.046),z=2+f*(length-2),a=i*2.4+t*.16,rad=(1.1+z*.40)*sqrt(hash(i+15));
            Vec3 q=origin.add(dir.scale(z)).add(side.scale(rad*cos(a))).add(up.scale(rad*sin(a)));
            strand(q,q.add(dir.scale(.65+z*.07)),.08+.20*f,.015,i%6==0?4:6,alpha*(1-f*.8));
        }
        if(u<0){double f=Rig.ease(r.age/r.move.wind);tube(origin.add(dir.scale(-.24)),origin.add(dir.scale(.45)),.28*f,.6*f,8,.85,6);}
    }
    void flood(){
        for(int i=0;i<3;i++){
            Vec3 center=pool(r,i);warning(center,5,8);
            if(u<0){fractured(center,5*Rig.ease(r.age/r.move.wind),5,7,1,.42);continue;}
            double rad=min(5,1+u*.24),fade=1-Rig.ease((u-78)/12);
            for(int k=0;k<8;k++){
                double a=k*TAU/8-t*.095;
                Vec3 prev=floorOf(center).add(polar(a,rad,.16));
                for(int j=1;j<=7;j++){
                    double f=j/7.;Vec3 q=floorOf(center).add(polar(a+f*1.05,rad*(1-.47*f),.15+sin(PI*f)*2.5+.7*f));
                    strand(prev,q,.25*(1-f)+.06,.08,k%3==0?8:6,fade*.97);
                    prev=q;
                }
                double wave=.58+.35*sin(a+t*.16);
                arc(floorOf(center),rad,a,a+.68,.04,wave,7,fade*.88,10);
                arc(floorOf(center),rad*.72,a+.25,a+.72,.08,wave*.71,6,fade*.70,8);
                Vec3 a0=floorOf(center).add(polar(a,rad*.30,.12));
                Vec3 a1=floorOf(center).add(polar(a+.18,rad,.18+wave*.42));
                Vec3 a2=floorOf(center).add(polar(a+.55,rad,.16));
                Vec3 a3=floorOf(center).add(polar(a+.35,rad*.30,.10));
                face(a0,a1,a2,a3,5,.48*fade);
                for(int j=0;j<3;j++){double ph=a+j*.13;Vec3 crest=floorOf(center).add(polar(ph,rad,.25+wave*.35));strand(crest,crest.add(polar(ph+.4,.45,.5+j*.13)),.12,.02,8,fade*.95);}
            }
            ember(floorOf(center),15,3.1,rad,8,.84*fade);
        }
    }
    void spiral(){
        double angle=max(0,u)*.035,alpha=u<0?.35:.88;
        for(int i=0;i<4;i++){
            double a=i*PI/2+angle;
            for(int k=-1;k<=1;k++){
                Vec3 prev=polar(a+k*.28,6,.25);
                for(int j=1;j<=15;j++){
                    double rad=6+18*j/15.,phi=a+k*.28;
                    double h=u<0?.22:.45+2.8*pow(.5+.5*sin(rad*.38-t*.15+k),2);
                    Vec3 q=polar(phi,rad,h);
                    strand(prev,q,u<0?.09:.22,.11,k==0?8:3,alpha);
                    if(u>=0&&j%3==0)strand(q,q.add(0,1.1+.6*sin(t*.22+j),0),.12,.018,4,.80);
                    prev=q;
                }
            }
            if(u>=0)for(int j=0;j<6;j++){
                double rad=7+j*3.0;
                arc(Vec3.ZERO,rad,a-.34,a+.34,.05,1.25+j*.20,7,.70,8);
                arc(Vec3.ZERO,rad-.35,a-.30,a+.30,.30,.4+j*.13,4,.70,7);
                Vec3 v0=polar(a-.25,rad,.12),v1=polar(a+.25,rad,.12);
                Vec3 v2=polar(a+.21,rad+2.4,1.05+.45*sin(t*.18+j)),v3=polar(a-.21,rad+2.4,1.05+.45*sin(t*.18+j));
                face(v0,v1,v2,v3,6,.35);
            }
        }
    }
    void malice(){
        for(int i=0;i<3;i++){
            Vec3 prev=track(r,i,0).add(0,.25,0);
            for(int j=1;j<=32;j++){
                double f=j/32.;Vec3 q=track(r,i,f).add(0,u<0?.22:.26+.62*abs(sin(f*TAU*2-t*.10)),0);
                strand(prev,q,u<0?.10:.42,u<0?.07:.27,u<0?3:1,.89);
                if(u>=0)strand(prev.add(0,.16,0),q.add(0,.16,0),.14,.09,3,.95);
                if(u>=0&&u<18&&j%3==0){
                    shard(floorOf(q),1.0+2.2*hash(j+i*32),.40,i*TAU/3,3,.88);
                    Vec3 side=q.add(polar(i*TAU/3+PI/2,1.38,.32));
                    strand(q,side,.19,.02,2,.87);
                }
                prev=q;
            }
            if(u>=0){double f=fract(t*.025+i*.333);Vec3 q=track(r,i,f).add(0,1.03,0);
                tube(q.add(0,-.5,0),q,.03,.42,4,.84,6);tube(q,q.add(0,.65,0),.42,.04,3,.88,6);}
        }
    }
    void coiling(){
        double rad=max(7,24-max(0,u)*.19);
        for(int i=0;i<18;i++){
            double a=i*TAU/18;
            Vec3 foot=polar(a,rad,.12);
            boolean safe=false;for(var well:WELLS)if(dist(foot,site(well))<3.25)safe=true;
            if(safe)continue;
            arc(Vec3.ZERO,rad,a-.13,a+.13,.06,u<0?.18:.62,u<0?8:6,.80,5);
            if(u>=0){
                Vec3 mid=polar(a+.035,rad+.75,1.3+1.5*hash(i));
                Vec3 tip=polar(a+.088,rad-.56,3.0+1.35*hash(i));
                strand(foot,mid,.53,.35,1,.97);strand(mid,tip,.35,.017,2,.90);
                strand(mid,mid.add(polar(a-.55,.67,1.0)),.24,.02,3,.9);
                strand(foot.add(0,.1,0),tip,.065,.018,7,.85);
            }
        }
        if(u>=0)for(var w:WELLS)arc(site(w),3.15,0,TAU,.1,.55,8,.65,24);
    }
    void phasePulse(){
        double f=Rig.ease(r.age/r.move.duration()),fade=1-Rig.ease((f-.74)/.26);
        for(int i=0;i<7;i++){
            double a=i*TAU/7+t*.011,rad=4+14*f;
            Vec3 prev=polar(a,rad,.1);
            for(int j=1;j<=8;j++){
                double z=j/8.;Vec3 q=polar(a+.55*z,rad+z*4,1+z*12*fade);
                strand(prev,q,.36*(1-z)+.075,.15,r.phase==3?11:2,fade*.92);
                if(j%2==0)strand(q,q.add(polar(a+.6,1.1,.45)),.15,.025,r.phase==3?12:3,fade*.82);
                prev=q;
            }
        }
        fractured(Vec3.ZERO,22*f,8,r.phase==3?12:3,1,fade*.78);
    }
    void last(){
        if(u<0){
            double growth=Rig.ease(r.age/135);
            Vec3 q=r.hit(16).add(cone(r).scale(.65));
            double radius=.48+2.3*growth;
            double pulse=.90+.10*sin(t*.27);
            // Gnarled heart with eight interlocking ribs. A glowing inner mass
            // is enclosed by a dark rootshell, not a single generic crystal.
            for(int y=-3;y<3;y++){
                double lo=y/3.,hi=(y+1)/3.;
                double rl=radius*.68*sqrt(max(.04,1-lo*lo))*pulse;
                double rh=radius*.68*sqrt(max(.04,1-hi*hi))*pulse;
                tube(q.add(radius*.06*sin(y),lo*radius*.72,0),q.add(radius*.06*sin(y+1),hi*radius*.72,0),rl,rh,y%2==0?11:12,.96,8);
            }
            for(int k=0;k<8;k++){
                double a=k*TAU/8+t*.03;
                Vec3 prev=q.add(polar(a,radius*.23,-radius*.98));
                for(int j=1;j<=8;j++){
                    double f=j/8.,rad=radius*(.22+.82*sin(f*PI));
                    Vec3 v=q.add(polar(a+.45*f,rad,radius*(2*f-1)));
                    strand(prev,v,radius*.17*(1-f)+.075,radius*.13*(1-f)+.05,1,.97);
                    strand(prev.add(0,.065,0),v.add(0,.065,0),.068*radius,.034*radius,3,.85);
                    if(j==4)shard(v,.58*radius,.15*radius,a,12,.94);
                    prev=v;
                }
            }
            ember(q.add(0,-radius*.45,0),22,radius*1.8,radius,13,.9);
            for(int i=0;i<9;i++){
                double a=i*TAU/9+t*.018;
                Vec3 from=polar(a,5+12*growth,.4+8*growth);
                tether(from,q,i%3==0?12:3,.66,i);
            }
            fractured(Vec3.ZERO,25*growth,9,3,growth,.73);
        }else{
            double f=Rig.ease(u/15),fade=1-Rig.ease((u-12)/24);
            fractured(Vec3.ZERO,27*f,12,12,1,fade);
            for(int i=0;i<8;i++){
                double a=i*TAU/8;arc(Vec3.ZERO,27*f,a,a+.65,.1,3.0*fade,12,.90*fade,8);
                arc(Vec3.ZERO,max(.1,27*f-.8),a+.05,a+.60,.13,1.5*fade,13,.77*fade,8);
                Vec3 p=polar(a,23*f,.15);shard(p,9*sin(PI*clamp(u/35,0.,1.)),.85,a,3,.85*fade);
            }
        }
        for(var w:WELLS){arc(site(w),3.15,0,TAU,.09,.52,8,.92,24);}
    }
    void draw(int mask){
        // Quiet aura at scales, not a permanent particle cloud.
        if(r.move!=INTRO&&r.move!=DEATH){
            for(int i=2;i<14;i+=2){
                Vec3 q=r.body[i].point(i%4==0?1.1:-1.1,.58,0);
                double f=fract(t*.012+hash(i));
                strand(q.add(0,f*.75,0),q.add(0,f*.75+.23,0),.05,.008,r.phase==3?12:7,.6*(1-f));
            }
        }
        nodes(mask);
        switch(r.move){
            case INTRO -> {if(r.age<145)fractured(Vec3.ZERO,10*Rig.ease(r.age/90),6,7,1,.82);else phasePulse();}
            case CHANGE -> phasePulse();
            case BREAK,BITE,SLAM,EMERGE -> {
                double rad=r.move==EMERGE?7:5.6;
                warning(r.aim,rad,r.move==BREAK?12:3);
                if(u>=0){
                    groundBurst(r.aim,rad,r.move==EMERGE?10:7,r.move==BREAK?12:3);
                    // A slash follows the mouth, not an arbitrary world position.
                    if(r.move==BITE&&u<11)for(int k=-1;k<=1;k++){
                        var head=r.body[0];Vec3 a=head.point(k*.68,-.18,2.15),b=head.point(k*.89,-.47,4.2);
                        strand(a,b,.16,.04,14,.90*(1-u/12));
                    }
                }
            }
            case SWEEP -> {
                for(int i=9;i<15;i++){
                    var a=r.hit(i);var b=r.hit(i+1);
                    if(u<0){strand(floorOf(a),floorOf(b),.11,.10,3,.72);continue;}
                    double e=sin(PI*clamp(u/r.move.active,0.,1.));
                    Vec3 sa=a.add(0,.35,0),sb=b.add(0,.35,0);
                    strand(sa,sb,.35*e+.08,.26*e+.05,3,.8);
                    Vec3 aa=sa.add(polar(r.body[i].yaw()+PI/2,1.5,.25)),bb=sb.add(polar(r.body[i+1].yaw()+PI/2,1.5,.25));
                    face(sa,sb,bb,aa,4,.65*e);
                    shard(floorOf(b),.8*e,.2,i,7,.8*e);
                }
            }
            case BREATH -> breath();
            case FLOOD -> flood();
            case SPIRAL -> spiral();
            case MALICE -> malice();
            case COLLAPSE -> {
                for(int i=0;i<4;i++){
                    Vec3 q=site(PITS[i]);double local=u-i*10;
                    if(local<0){for(int k=0;k<4;k++)arc(floorOf(q),3.5,k*PI/2,k*PI/2+.9,.02,.16,3,.76,9);fractured(q,3.5,5,3,1,.65);}
                    else if(local<22){double e=1-Rig.ease(local/22);for(int j=0;j<8;j++){double a=j*TAU/8;Vec3 from=q.add(polar(a,3.25,.12)),to=q.add(polar(a+.3,1.7,-1.5*Rig.ease(local/12)));strand(from,to,.27,.02,2,e*.9);}}
                }
            }
            case BLOOD -> {
                if(u<0)for(int i=0;i<3;i++)if((mask&(1<<i))!=0){Vec3 q=node(i);ember(q,15,3,1.8,8,.91);}
                if(u>=0){Vec3 q=r.hit(17);ember(q,24,3,2.4,8,.91);}
            }
            case COIL -> coiling();
            case DESCENT -> {
                warning(r.aim,7,12);
                if(u>=0){
                    groundBurst(r.aim,7,10,12);
                    for(int j=0;j<3;j++)if(u>j*12){
                        double rad=(u-j*12)*.66;
                        double fade=1-Rig.ease((rad-19)/9);
                        for(int i=0;i<10;i++)arc(Vec3.ZERO,rad,i*TAU/10,i*TAU/10+.45,.15,1.15*fade,12,fade*.88,7);
                    }
                }
            }
            case LAST -> last();
            case STAGGER -> {Vec3 q=r.hit(17);ember(q,18,2.0,1.3,4,.72*env);}
            case DEATH -> {double f=Rig.ease(r.age/105);fractured(r.hit(3),8*f,9,7,1,.85*(1-f));ember(r.hit(3),22,7,8,8,1-f);}
            default -> {}
        }
    }
}

