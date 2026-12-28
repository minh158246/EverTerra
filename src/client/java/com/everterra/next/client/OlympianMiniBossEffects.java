package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import static com.everterra.next.client.OlympianMiniBossModel.*;
import static com.everterra.next.client.OlympianMiniBossRenderer.Frame;

/** Arena VFX keyed to the server's exact attack clocks. Branching bolts,
 * three-dimensional water crests and vortices, stone arch apertures and
 * spectral chains; no client-side hit detection, block mutation, or entities. */
final class OlympianMiniBossEffects {
    private static final Matrix4f I=new Matrix4f();
    private static final Vec3 UP=v(0,1,0);
    private static final Paint ELECTRIC=new Paint(WHITE,0xffef73,255,true), HOT=new Paint(WHITE,0xfaa31e,186,true), WHITE_HOT=new Paint(WHITE,0xfffff0,255,true),
            SMOKE=new Paint(IRON,0x9c7150,145,true), CLOUD=new Paint(IRON,0x67534b,150,true),
            DEEP=new Paint(NAVY,0x126c9a,163,true), AQUA=new Paint(WHITE,0x45bdd7,132,true), FOAM=new Paint(WHITE,0xc8fff9,216,true),
            TIDE_GLOW=new Paint(WHITE,0x41f2cb,170,true),
            SOUL=new Paint(WHITE,0x94f9b8,190,true), EMERALD=new Paint(WHITE,0x2d9b91,130,true), INFERNO=new Paint(WHITE,0xe94d87,205,true),
            DARK=new Paint(IRON,0x49364d,185,true), STONE=new Paint(IRON,0x7e5a84,245,true), VOID_DARK=new Paint(VOID,0x292038,208,true),
            LAVA_DARK=new Paint(PURPLE,0x5a354b,175,true);
    private static Vec3 flat(Vec3 p){Vec3 q=v(p.x,0,p.z);return q.lengthSqr()<.0001?v(0,0,1):q.normalize();}
    private static Vec3 rotate(Vec3 d,double deg){double a=Math.toRadians(deg);return v(d.x*Math.cos(a)-d.z*Math.sin(a),0,d.x*Math.sin(a)+d.z*Math.cos(a));}
    private static Vec3 radial(Vec3 o,Vec3 d,double a,double r){return o.add(rotate(d,a).scale(r));}
    private static double rand(int i,int j){double x=Math.sin(i*47.378+j*31.719)*15517.716;return x-Math.floor(x);}
    private static double pulse(double now,double when,double duration){if(now<when||now>when+duration)return 0;return 1-Frame.ease((now-when)/duration);}
    private static double fade(double start,double end,double t){return Math.min(Frame.ease((t-start)/3),1-Frame.ease((t-end+6)/6));}
    private static double cap(double x){return Math.clamp(x,0,1);}
    private static Vec3 raised(Vec3 o,double y){return o.add(0,y,0);}
    static void draw(PoseStack.Pose pose,VertexConsumer out,Frame f,Vec3 eye,boolean detail){
        Mesh m=new Mesh(pose,out,0,eye,detail,true,false);double age=f.age();
        if(f.intro()>0||f.transition()>0||f.death()>0){
            double p=f.intro()>0?1-f.intro()/(double)f.introDuration():f.death()>0?cap(f.death()/20.):1-f.transition()/27.;
            double envelope=Math.sin(PI*cap(p));
            if(f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.ZEUS){
                for(int k=0;k<5;k++){double a=k*72+age*2;Vec3 q=radial(v(0,0,0),v(0,0,1),a,2.6);bolt(m,raised(q,6+2*p),raised(q,.24),.05,15,k*12+(int)age/4,envelope*.55,false);}
            }else if(f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.POSEIDON){
                for(int k=0;k<4;k++){Vec3 d=rotate(v(0,0,1),k*90+age*2);wave(m,v(0,.12,0),d,.4+2*p,1.7,1.4+1.8*p,envelope*.75,0);}
            }else{
                for(int k=0;k<4;k++){Vec3 d=rotate(v(0,0,1),k*90+age*1.2);rift(m,radial(v(0,.1,0),d,0,2.4),d,.65,2.4,Frame.ease(p*2),envelope*.85,age,k);}
            }
        }
        if(!f.casting())return;
        Vec3 o=f.origin().subtract(f.position()),q=f.target().subtract(f.position()),d=flat(f.direction()),h=f.home().subtract(f.position()),w=f.source().subtract(f.position());
        double a=f.activeAge(),warm=f.charge();
        if(a<-f.windup()||a>=f.active()+8)return;
        double alpha=a<f.active()?1:pulse(a,f.active(),8);
        switch(f.kind()){
            case ZEUS -> zeus(m,f,o,q,d,h,a,warm,alpha);
            case POSEIDON -> poseidon(m,f,o,q,d,h,w,a,warm,alpha);
            case HADES -> hades(m,f,o,q,d,h,a,warm,alpha);
        }
    }
    static void zeus(Mesh m,Frame f,Vec3 o,Vec3 q,Vec3 d,Vec3 h,double a,double warm,double al){
        double age=f.age();
        switch(f.attack()){
            case 0,3 -> {
                int interval=f.attack()==0?16:12,when=f.attack()==0?12:10;
                int beat=(int)(Math.max(0,a)/interval);double local=a-beat*interval;
                if(a<0){if(f.attack()==3)canopy(m,q.add(0,10,0),9*warm,.65*warm,age);return;}
                if(beat>=(f.attack()==0?3:7))return;
                Vec3 sky=q.add(0,14+2*f.phase(),0);canopy(m,sky,3.4+(f.attack()==3?3:0),.63*al,age);
                if(local<when){
                    // Natural lightning gathers above target snapshot, not a
                    // generic geometric warning painted onto the floor.
                    for(int j=0;j<3;j++)bolt(m,sky.add(Math.cos(j*2.1)*2,1+rand(j,beat),Math.sin(j*2.1)*2),sky.add(Math.cos(j)*.5,-2,Math.sin(j)*.5),.028,8,j+beat*17+(int)age/4,.65*al,false);
                }
                double x=pulse(local,when,9)*al;
                if(x>0){
                    bolt(m,sky,q.add(0,.09,0),.15*x,16,beat*31+(int)(age/2),x,true);
                    for(int k=0;k<6;k++)bolt(m,q.add(0,.15,0),radial(q,d,k*60+13,f.attack()==0?3.4:4.2).add(0,.3,0),.066*x,5,k+beat*9,x*.85,true);
                    impactShards(m,q,4.0,local-when,x,HOT,SMOKE,12);
                }
            }
            case 1 -> {
                if(a<0){bolt(m,o.add(0,3,0),o.add(0,.1,0),.025,10,31+(int)age/4,warm*.66,false);return;}
                double x=pulse(a,4,10)*al;
                if(x>0){Vec3 dest=v(0,.15,0);bolt(m,o.add(0,1,0),dest.add(0,1,0),.12*x,10,71+(int)age,x,true);bolt(m,dest.add(0,8,0),dest,.10,14,33,x,true);
                    for(int j=0;j<6;j++)bolt(m,dest,radial(dest,d,j*60,5.5),.045,6,j+33,x*.8,false);}
            }
            case 2 -> {
                double charge=a<0?warm:1,fa=a<0?warm:al;
                for(int j=0;j<5;j++){
                    double angle=j*72+24;
                    Vec3 conductor=radial(o,d,angle,10*charge).add(0,3.5+1.3*Math.sin(age*.08+j),0);
                    lightningPylon(m,conductor,1.6*charge,fa,age,j);
                    if(a<0||a<100)bolt(m,conductor,o.add(0,2.8,0),.018,10,j*19+(int)age/5,.23*fa,false);
                    double x=pulse(a,8+20*j,10)*al;
                    if(x>0){
                        bolt(m,conductor.add(0,7,0),conductor,.10*x,12,j*8+(int)age/3,x,true);
                        for(int k=-2;k<=2;k++){
                            Vec3 land=radial(o,d,angle+k*11.5,27+rand(k,j)*2).add(0,.20,0);
                            bolt(m,conductor,land,.090*x,13,j*13+k+(int)age/3,x,true);
                        }
                    }
                }
            }
            case 4 -> {
                Vec3 center=h.add(0,.1,0),sky=h.add(0,28,0);canopy(m,sky,16*(.45+.55*warm),.90*al,age);
                for(int j=0;j<7;j++){Vec3 at=radial(sky,d,j*51+age*.6,10+3*Math.sin(j));bolt(m,at,sky.add(0,-3,0),.05,9,j*13+(int)age/4,.45*al,false);}
                double x=pulse(a,18,14)*al;if(x>0){
                    bolt(m,sky.add(0,2,0),center,.34*x,24,(int)age/3,x,true);
                    impactShards(m,center,6.8,a-18,x,HOT,SMOKE,24);
                }
                for(int when:new int[]{32,48,64}){
                    double y=pulse(a,when,12)*al;if(y<=0)continue;double radius=(when-16)/48.0*30+6;
                    for(int j=0;j<18;j++){double angle=j*20+6;double gap=Math.min(Math.abs(norm(angle)),Math.abs(norm(angle-180)));if(gap<29)continue;
                        Vec3 to=radial(center,d,angle,radius);Vec3 from=radial(center,d,angle-5,radius-7);bolt(m,from.add(0,.15,0),to.add(0,.1,0),.095*y,7,j+when*2,y,true);
                        Vec3 to2=radial(center,d,angle+16,radius-.45);bolt(m,to,to2.add(0,.22,0),.05*y,5,j+when*4,y*.75,false);
                    }
                }
            }
        }
    }
    static double norm(double a){return (a%360+540)%360-180;}
    static void bolt(Mesh m,Vec3 from,Vec3 to,double width,int steps,int seed,double alpha,boolean branches){
        if(alpha<.015||width<.002||from.distanceToSqr(to)<.0001)return;
        Vec3 diff=to.subtract(from),u=diff.normalize().cross(Math.abs(diff.normalize().y)>.9?v(1,0,0):UP).normalize(),w=diff.normalize().cross(u);
        Vec3 prev=from;double length=diff.length(),deviation=Math.min(.95,length*.09);int n=m.detail?steps:Math.max(5,steps/2);
        for(int i=1;i<=n;i++){
            double t=i/(double)n,amp=Math.sin(PI*t);
            Vec3 p=from.lerp(to,t).add(u.scale((rand(seed,i)-.5)*deviation*amp)).add(w.scale((rand(seed+19,i)-.5)*deviation*.92*amp));
            double r=width*(.62+.45*rand(seed+29,i));
            m.shaft(I,prev,p,r*2.9,r*2.4,HOT.alpha(alpha*.25),5);m.shaft(I,prev,p,r*1.45,r,ELECTRIC.alpha(alpha*.78),5);m.shaft(I,prev,p,r*.58,r*.43,WHITE_HOT.alpha(alpha),5);
            if(branches&&i%4==0&&i<n){Vec3 b=p.add(u.scale((rand(seed,i*4)-.5)*length*.21)).add(w.scale((rand(seed+21,i*4)-.5)*length*.16)).add(diff.scale(.09));
                Vec3 c=p.lerp(b,.48).add(w.scale(.23));m.shaft(I,p,c,r*.55,r*.29,ELECTRIC.alpha(alpha*.8),4);m.shaft(I,c,b,r*.30,.001,HOT.alpha(alpha*.7),4);}
            prev=p;
        }
    }
    static void lightningPylon(Mesh m,Vec3 p,double r,double f,double age,int k){
        if(r<.03||f<.01)return;Matrix4f a=rt(I,p.x,p.y,p.z,.12*Math.sin(age*.04+k),age*.02+k,.10*Math.cos(age*.035+k));
        m.loft(a,HOT.alpha(.48*f),8,new double[][]{{-r*.72,.003,.003,0},{-r*.28,.27*r,.27*r,0},{r*.38,.35*r,.35*r,0},{r*.8,.003,.003,0}});
        m.gem(a,v(0,0,0),.17*r,.55*r,.17*r,ELECTRIC.alpha(f));
        for(int i=0;i<4;i++){Vec3 b=radial(v(0,0,0),v(0,0,1),i*90,.43*r),tip=b.scale(1.24).add(0,r*.37,0);
            m.shaft(a,v(0,-r*.55,0),b,.055*r,.07*r,HOT.alpha(f),6);m.shaft(a,b,tip,.07*r,.003,ELECTRIC.alpha(f),6);}
    }
    static void canopy(Mesh m,Vec3 p,double radius,double alpha,double age){
        if(radius<.05||alpha<.015)return;
        int n=m.detail?18:9;
        for(int j=0;j<n;j++){double t=j*TAU/n,dist=radius*(.25+.65*rand(j,13));Vec3 q=p.add(Math.cos(t)*dist,Math.sin(age*.064+j)*radius*.09,Math.sin(t)*dist);
            Matrix4f r=rt(I,q.x,q.y,q.z,.18*Math.sin(j),t,0);
            double x=radius*(.29+.19*rand(j,12));
            m.loft(r,CLOUD.alpha(alpha*.40),8,new double[][]{{-x*.23,x*.62,x*.75,0},{-x*.10,x,x*.9,0},{x*.13,x*.96,x*.82,0},{x*.24,x*.38,x*.5,0}});
        }
    }
    static void impactShards(Mesh m,Vec3 at,double radius,double time,double alpha,Paint lit,Paint stone,int count){
        if(alpha<.01)return;for(int j=0;j<(m.detail?count:count/2);j++){
            double s=Math.max(0,time),theta=j*137.5;Vec3 p=radial(at,v(0,0,1),theta,(.35+.65*rand(j,19))*radius*Math.min(1,s/8.))
                .add(0,.15+(s*.35-s*s*.021)*(.35+.7*rand(j,22)),0);
            Matrix4f t=rt(I,p.x,p.y,p.z,j+s*.12,j*1.8,s*.08+j);double size=.08+.19*rand(j,36);m.gem(t,v(0,0,0),size,size*1.5,size*.7,stone.alpha(alpha));m.shaft(t,v(0,0,0),v(0,size*2,0),size*.23,.002,lit.alpha(alpha),4);
        }
    }

    static void poseidon(Mesh m,Frame f,Vec3 o,Vec3 q,Vec3 d,Vec3 h,Vec3 source,double a,double warm,double al){
        double factor=f.wet()?1:.65,age=f.age();Vec3 reservoir=f.wet()?source:o;
        switch(f.attack()){
            case 0 -> {
                if(a<0){liftWater(m,reservoir,o.add(0,1.5,0),warm*.82*factor,age,warm);return;}
                for(int when:new int[]{8,20}){
                    double x=pulse(a,when,12)*al;if(x<=0)continue;double r=Math.min(14*factor,3+(a-when)*1.45*factor);
                    crest(m,o.add(0,.16,0),d,r,-47,47,2.5*factor,x,factor,age);
                    if(f.wet())liftWater(m,reservoir,o.add(0,1.4,0),.52*factor,age,x*.75);
                }
            }
            case 1 -> {
                Vec3 center=f.wet()?reservoir:q;double grow=a<0?warm:1,speed=(age*.13),r=14*factor*grow;
                vortex(m,center.add(0,.12,0),r,6.0*factor*grow,speed,al*grow);
                double z=0;for(int j:new int[]{20,45,70,95})z=Math.max(z,pulse(a,j,9));
                if(z>0)crest(m,center,d,4.5*factor,0,360,2.1*factor,z*.85,1,age);
            }
            case 2 -> {
                if(a<0){if(f.wet())liftWater(m,reservoir,o.add(0,1.4,0),.42*factor,age,warm);return;}
                for(int beat=0;beat<3;beat++){int when=4+beat*12;double x=pulse(a,when,12)*al;if(x<=0)continue;
                    double radius=beat*7+Math.min(9,(a-when)*1.1+2);
                    for(int k=0;k<16;k++){double angle=k*22.5+12;if(Math.min(Math.abs(norm(angle)),Math.abs(norm(angle-180)))<18)continue;
                        Vec3 p=radial(o,d,angle,radius).add(0,.12,0);impactShards(m,p,2.3,a-when,x,FOAM,SMOKE,4);
                        if(f.wet())geyser(m,p,2.0+1.4*rand(k,beat),x*.70,age,k);
                    }
                    if(f.wet())crestGap(m,o,d,radius,18,1.1*factor,x*.62,age);
                }
            }
            case 3 -> {
                if(a<0){liftWater(m,reservoir,o.add(0,3.5*warm,0),1.0*factor,age,warm);wave(m,o,d,0,16*factor,3.5*factor*warm,warm*.6,3.8);return;}
                if(a>=8&&a<=66)wave(m,o,d,Math.min(24,(a-8)*.43),16*factor,5.4*factor,al,3.8);
            }
            case 4 -> {
                if(a<0){liftWater(m,reservoir,h.add(0,6*warm,0),1.45*factor,age,warm);return;}
                for(int beat=0;beat<5;beat++){
                    int when=12+beat*26;double x=pulse(a,when,25)*al;if(x<=0)continue;Vec3 axis=rotate(d,beat*31);
                    double radius=5+Math.min(33,(a-when)*1.55)*factor;
                    crestGap(m,h,axis,radius,36,5.8*factor,x,age);
                    for(int k=0;k<12;k++){double ang=k*30+12;double gap=Math.min(Math.abs(norm(ang)),Math.abs(norm(ang-180)));if(gap<36)continue;
                        Vec3 p=radial(h,axis,ang,radius*.74);geyser(m,p,5.7*factor,x*.85,age,k);}
                }
                if(f.wet())liftWater(m,reservoir,h.add(0,7,0),1.65*factor,age,.7*al);
            }
        }
    }
    // Connected curved and thick water body from source to crest. Four
    // braided profiles with independent motion, plus white spume at lip.
    static void liftWater(Mesh m,Vec3 source,Vec3 destination,double width,double age,double alpha){
        if(alpha<.025||width<.03)return;Vec3 direction=flat(destination.subtract(source)),side=rotate(direction,90);
        int n=m.detail?18:10;
        for(int i=0;i<n;i++){
            double t=i/(double)n,u=(i+1)/(double)n;
            Vec3 p=source.lerp(destination,t).add(0,Math.sin(t*PI)*2.6*width,0),q=source.lerp(destination,u).add(0,Math.sin(u*PI)*2.6*width,0);
            p=p.add(side.scale(.16*Math.sin(t*10+age*.23)));q=q.add(side.scale(.16*Math.sin(u*10+age*.23)));
            double r=width*(.38+.42*Math.sin(t*PI)),rr=width*(.38+.42*Math.sin(u*PI));
            m.shaft(I,p,q,r,rr,DEEP.alpha(alpha*.80),12);m.shaft(I,p.add(0,r*.48,0),q.add(0,rr*.48,0),r*.65,rr*.65,AQUA.alpha(alpha*.77),9);
            if(i%3==0){Vec3 b=p.add(side.scale(r*.65)).add(0,r*.62,0),c=q.add(side.scale(rr*.68)).add(0,rr*.62,0);m.shaft(I,b,c,r*.095,.012,FOAM.alpha(alpha*.9),5);}
        }
    }
    static void crestGap(Mesh m,Vec3 o,Vec3 d,double radius,double gap,double height,double alpha,double age){
        crest(m,o,d,radius,gap,180-gap,height,alpha,1,age);crest(m,o,d,radius,180+gap,360-gap,height,alpha,1,age);
    }
    static void crest(Mesh m,Vec3 o,Vec3 d,double radius,double start,double end,double height,double alpha,double force,double age){
        if(alpha<.02||radius<.10)return;int seg=Math.max(10,Math.min(m.detail?54:26,(int)(radius*1.9*(end-start)/150)+8));
        // Six cross sections taper and curl inward; real volume with a
        // crest overhanging its base and bright broken translucent lip.
        double[] off={-1.0,-1.25,-.65,.10,.52,.36},y={0,.28,.70,1,.85,.52};
        for(int i=0;i<seg;i++){double a=start+(end-start)*i/seg,b=start+(end-start)*(i+1)/seg;double h1=height*(.87+.12*Math.sin(a*.2+age*.15)),h2=height*(.87+.12*Math.sin(b*.2+age*.15));
            for(int k=0;k<off.length-1;k++){
                Vec3 A=radial(o,d,a,Math.max(.05,radius+off[k]*height*.52)).add(0,y[k]*h1,0),B=radial(o,d,b,Math.max(.05,radius+off[k]*height*.52)).add(0,y[k]*h2,0);
                Vec3 C=radial(o,d,b,Math.max(.05,radius+off[k+1]*height*.52)).add(0,y[k+1]*h2,0),D=radial(o,d,a,Math.max(.05,radius+off[k+1]*height*.52)).add(0,y[k+1]*h1,0);
                m.quad(I,A,B,C,D,(k<2?DEEP:k<4?AQUA:FOAM).alpha(alpha*(k==4?.75:.81)),true);
                if(k==3&&i%2==0)m.shaft(I,A,B,.045*height,.025*height,FOAM.alpha(alpha),5);
            }
            if(i%4==0){Vec3 p=radial(o,d,a,radius).add(0,h1,0),q=p.add(rotate(d,a).scale(.8*force)).add(0,.75*force,0);m.shaft(I,p,q,.075*force,.002,FOAM.alpha(alpha*.75),5);}
        }
    }
    static void wave(Mesh m,Vec3 o,Vec3 dir,double front,double half,double height,double alpha,double notch){
        if(alpha<.02||height<.05)return;Vec3 side=rotate(dir,90);
        int n=m.detail?38:20;
        for(int j=0;j<n;j++){
            double x=-half+(2*half)*j/n,y=-half+2*half*(j+1)/n;
            if(notch!=0&&Math.abs((x+y)*.5-notch)<2.4)continue;
            double h1=height*(.85+.15*Math.cos(x*.6)),h2=height*(.85+.15*Math.cos(y*.6));
            Vec3 p=o.add(dir.scale(front)).add(side.scale(x)),q=o.add(dir.scale(front)).add(side.scale(y));
            double[] depth={-1.2,-1.5,-.9,.05,.75,.45};
            double[] frac={0,.24,.65,1,.86,.41};
            for(int i=0;i<depth.length-1;i++){
                Vec3 A=p.add(dir.scale(depth[i]*height*.56)).add(0,frac[i]*h1,0),B=q.add(dir.scale(depth[i]*height*.56)).add(0,frac[i]*h2,0);
                Vec3 C=q.add(dir.scale(depth[i+1]*height*.56)).add(0,frac[i+1]*h2,0),D=p.add(dir.scale(depth[i+1]*height*.56)).add(0,frac[i+1]*h1,0);
                m.quad(I,A,B,C,D,(i<=1?DEEP:i<4?AQUA:FOAM).alpha(alpha*.88),true);
                if(i==3&&j%2==0)m.shaft(I,A,B,.055*height,.035*height,FOAM.alpha(alpha*.82),6);
            }
        }
    }
    static void vortex(Mesh m,Vec3 o,double radius,double height,double age,double alpha){
        if(radius<.05||alpha<.01)return;
        int n=m.detail?64:36;
        for(int j=0;j<n;j++){
            double u=j*TAU/n,w=(j+1)*TAU/n;
            for(int row=0;row<5;row++){
                double y=row/5.,yy=(row+1)/5.,r1=radius*(.25+.75*Math.pow(y,.72)),r2=radius*(.25+.75*Math.pow(yy,.72));
                double theta=u+age+2.2*y,theta2=w+age+2.2*y,tt=u+age+2.2*yy,ss=w+age+2.2*yy;
                Vec3 A=o.add(Math.cos(theta)*r1, y*height,Math.sin(theta)*r1),B=o.add(Math.cos(theta2)*r1,y*height,Math.sin(theta2)*r1);
                Vec3 C=o.add(Math.cos(ss)*r2,yy*height,Math.sin(ss)*r2),D=o.add(Math.cos(tt)*r2,yy*height,Math.sin(tt)*r2);
                int band=(j+row*5)%13;
                if(band<10)m.quad(I,A,B,C,D,(band<4?DEEP:AQUA).alpha(alpha*(band<4?.85:.66)),true);
                if(band==2||band==7)m.shaft(I,A,D,.055*height,.025*height,FOAM.alpha(alpha*.82),5);
            }
        }
        for(int k=0;k<6;k++){
            double phi=k*TAU/6+age;Vec3 p=o.add(Math.cos(phi)*radius*.83,height*.76,Math.sin(phi)*radius*.83);
            geyser(m,p,height*.28,alpha*.55,age,k);
        }
    }
    static void geyser(Mesh m,Vec3 p,double height,double f,double age,int seed){
        if(f<.02||height<.03)return;Vec3 drift=v(.18*Math.sin(age*.16+seed),0,.18*Math.cos(age*.18+seed));
        for(int j=0;j<3;j++){
            double y=j/3.,z=(j+1)/3.;Vec3 a=p.add(drift.scale(y)).add(0,y*height,0),b=p.add(drift.scale(z)).add(0,z*height,0);
            double r=height*.17*(1-y*.75);m.shaft(I,a,b,r,r*.72,DEEP.alpha(f*.76),9);m.shaft(I,a.add(0,.02,0),b,r*.57,r*.38,AQUA.alpha(f*.8),7);
        }
        for(int j=0;j<5;j++){Vec3 a=p.add(drift).add(0,height,0),b=radial(a,v(0,0,1),j*72+seed*3,height*.3).add(0,-height*.21,0);m.shaft(I,a,b,.10,.014,FOAM.alpha(f),5);}
    }

    static void hades(Mesh m,Frame f,Vec3 o,Vec3 q,Vec3 d,Vec3 h,double a,double warm,double al){
        double age=f.age();
        switch(f.attack()){
            case 0 -> {
                if(a<0)return;
                for(int when:new int[]{6,22}){double x=pulse(a,when,12)*al;if(x<=0)continue;
                    Vec3 dir=rotate(d,when==6?-30:32);double r=Math.min(15,4+(a-when)*1.45);
                    abyssCleave(m,o,dir,r,-66,66,2.1,x,age);
                    impactShards(m,radial(o,dir,0,6),5,a-when,x,SOUL,DARK,13);
                }
            }
            case 1 -> {
                if(a<0){for(int j=0;j<2;j++)chain(m,o.add(0,2,0),o.add(rotate(d,j*180+90).scale(5*warm)).add(0,1.2,0),age,.75*warm);return;}
                for(int j=0;j<3;j++){Vec3 at=radial(o,d,j*120+age*.1,13.8),head=o.add(0,2.05,0);chain(m,head,at.add(0,1.3,0),age+j*3,.76*al);soulPillar(m,at,.46,3.1,.75*al,age,j);}
                double x=0;for(int j:new int[]{18,42,60})x=Math.max(x,pulse(a,j,12));if(x>0)for(int j=0;j<6;j++)soulPillar(m,radial(o,d,j*60+8,8),.33,2.1,x,age,j);
            }
            case 2 -> {
                for(int j=0;j<2;j++){
                    Vec3 p=q.add(rotate(d,j==0?65:-65).scale(5));
                    double open=a<0?warm:1,fa=a<0?warm:al;
                    rift(m,p,rotate(d,j==0?-40:40),2.3,5.7,open,fa,age,j);
                    double x=pulse(a,j==0?22:48,14)*al;
                    if(x>0){double r=Math.min(10,2+(a-(j==0?22:48))*1.2);abyssCleave(m,p,d,r,0,360,2.4,x,age);impactShards(m,p,8,a-(j==0?22:48),x,SOUL,DARK,18);}
                }
                if(a>=0&&a<18){rift(m,o,d,1.0,3.2,1,.7*pulse(a,0,18),age,8);rift(m,v(0,0,0),d,1.0,3.2,Frame.ease(a/10.),.8*pulse(a,0,18),age,9);}
            }
            case 3 -> {
                if(a<0)return;
                for(int beat=0;beat<5;beat++){
                    int when=8+15*beat;double x=pulse(a,when,15)*al;if(x<=0)continue;
                    Vec3 axis=rotate(d,beat*26),side=rotate(axis,90);
                    for(int j=-2;j<=2;j++){
                        Vec3 p=o.add(side.scale(j*7));
                        river(m,p,axis,21.5,2.3,2.6,x,age,j);
                        for(int k=0;k<3;k++)soulPillar(m,p.add(axis.scale(-15+k*15)),.5,3.9,x*.75,age,k+j*10);
                    }
                }
            }
            case 4 -> {
                for(int j=0;j<5;j++){double theta=j*72+15,fa=a<0?warm:al;Vec3 p=radial(h,d,theta,22*(a<0?warm:1));rift(m,p,rotate(d,theta+180),2.25,5.3,a<0?warm:1,fa*.78,age,j);if(a>10&&a<84)chain(m,p.add(0,2.8,0),h.add(0,1.8,0),age+j*2,.47*al);}
                for(int when:new int[]{40,82}){double x=pulse(a,when,22)*al;if(x>0){Vec3 axis=rotate(d,when==82?42:0);double radius=Math.min(34,5+(a-when)*1.85);abyssCleave(m,h,axis,radius,35,145,4.5,x,age);abyssCleave(m,h,axis,radius,215,325,4.5,x,age);}}
                double x=pulse(a,100,14);if(x>0){for(int sign:new int[]{-1,1})abyssCleave(m,h,rotate(d,sign*90),Math.min(24,6+(a-100)*1.85),-42,42,5.2,x,age);impactShards(m,h,12,a-100,x,INFERNO,STONE,28);}
            }
        }
    }
    static void abyssCleave(Mesh m,Vec3 o,Vec3 d,double radius,double start,double end,double height,double alpha,double age){
        int n=Math.max(12,Math.min(m.detail?54:28,(int)(radius*(end-start)/90)+5));double width=1.45+height*.25;
        for(int i=0;i<n;i++){double a=start+(end-start)*i/n,b=start+(end-start)*(i+1)/n;double h=height*(.74+.23*Math.sin(a*.15+age*.13)),h2=height*(.74+.23*Math.sin(b*.15+age*.13));
            Vec3 A=radial(o,d,a,radius-width).add(0,.06,0),B=radial(o,d,b,radius-width).add(0,.06,0),C=radial(o,d,b,radius).add(0,h2,0),D=radial(o,d,a,radius).add(0,h,0);
            m.quad(I,A,B,C,D,DARK.alpha(alpha*.91),true);
            Vec3 E=radial(o,d,a,radius+width*.6).add(0,.12,0),F=radial(o,d,b,radius+width*.6).add(0,.12,0);
            m.quad(I,D,C,F,E,EMERALD.alpha(alpha*.71),true);
            m.shaft(I,D,C,.05*height,.035*height,SOUL.alpha(alpha*.92),5);
            if(i%3==0){Vec3 p=D.add(0,height*.37,0);m.shaft(I,D,p,.08*height,.001,INFERNO.alpha(alpha*.65),5);}
        }
    }
    // Stone-like extruded spalled pointed rift, with black recessed center,
    // layered jagged walls and roaming soul light (never a flat magic circle).
    static void rift(Mesh m,Vec3 base,Vec3 d,double radius,double height,double open,double alpha,double age,int seed){
        if(open<.035||alpha<.02)return;
        Vec3 across=rotate(d,90),center=base.add(0,height*.5,0);double rx=radius*open,ry=height*.5;
        int n=m.detail?36:20;double[] xs=new double[n+1],ys=new double[n+1],depth=new double[n+1];
        for(int i=0;i<=n;i++){double a=(i%n)*TAU/n;double irregular=.90+.16*rand(seed,i%n);
            xs[i]=Math.cos(a)*rx*irregular;ys[i]=Math.sin(a)*ry*(.92+.11*rand(seed+3,i%n));depth[i]=.12*Math.sin(i*.89+age*.09);}
        for(int i=0;i<n;i++){
            Vec3 A=center.add(across.scale(xs[i])).add(0,ys[i],0).add(d.scale(depth[i])),B=center.add(across.scale(xs[i+1])).add(0,ys[i+1],0).add(d.scale(depth[i+1]));
            Vec3 C=center.add(across.scale(xs[i+1]*1.23)).add(0,ys[i+1]*1.08,0).add(d.scale(.42)),D=center.add(across.scale(xs[i]*1.23)).add(0,ys[i]*1.08,0).add(d.scale(.42));
            Vec3 E=C.add(d.scale(-.82)),F=D.add(d.scale(-.82));
            m.quad(I,center.add(d.scale(-.09)),A,B,B,VOID_DARK.alpha(alpha*.96),true);
            m.quad(I,A,B,C,D,STONE.alpha(alpha*.96),true);m.quad(I,D,C,E,F,DARK.alpha(alpha*.9),true);
            m.quad(I,A.add(d.scale(-.22)),B.add(d.scale(-.22)),E,F,LAVA_DARK.alpha(alpha*.82),true);
            m.shaft(I,A.add(d.scale(.02)),B.add(d.scale(.02)),.058,.043,SOUL.alpha(alpha*.85),6);
            if(i%3==0){Vec3 out=D.add(across.scale(.18*Math.signum(xs[i]))).add(0,.20*Math.signum(ys[i]),0);
                m.shaft(I,D,out,.10,.002,INFERNO.alpha(alpha*.66),5);}
        }
        for(int j=0;j<9;j++){
            double t=(age*.018+j*.162+seed*.04)%1,ang=j*2.4+t*PI;Vec3 p=center.add(across.scale(Math.cos(ang)*rx*(1-t)*.84)).add(0,Math.sin(ang)*ry*(1-t)*.85,0).add(d.scale(.2+.6*t));
            m.gem(t(I,p.x,p.y,p.z),v(0,0,0),.07*(1-t)+.02,.16*(1-t)+.03,.055,SOUL.alpha(alpha*(1-t)*.65));
        }
    }
    static void chain(Mesh m,Vec3 from,Vec3 to,double age,double alpha){
        double distance=from.distanceTo(to);if(distance<.06||alpha<.02)return;int count=Math.min(m.detail?48:24,Math.max(5,(int)(distance*3.8)));
        Vec3 axis=to.subtract(from).normalize(),side=axis.cross(UP).normalize();if(side.lengthSqr()<.01)side=v(1,0,0);
        Vec3 normal=axis.cross(side);
        for(int j=0;j<count;j++){double t=j/(double)count;Vec3 c=from.lerp(to,t).add(0,-.65*Math.sin(t*PI)+.15*Math.sin(t*9-age*.2),0);
            Vec3 s=j%2==0?side:normal;int segments=8;double wide=.105,len=distance/count*.78;
            for(int k=0;k<segments;k++){double a=k*TAU/segments,b=(k+1)*TAU/segments;Vec3 p=c.add(axis.scale(len*Math.cos(a))).add(s.scale(wide*Math.sin(a))),q=c.add(axis.scale(len*Math.cos(b))).add(s.scale(wide*Math.sin(b)));
                m.shaft(I,p,q,.031,.029,(j%4==0?INFERNO:SOUL).alpha(alpha),5);}
        }
    }
    static void soulPillar(Mesh m,Vec3 p,double width,double height,double alpha,double age,int k){
        if(alpha<.02)return;Vec3 a=p,b=p.add(.24*Math.sin(k+age*.12),height*.45,0),c=p.add(.4*Math.sin(k+age*.10),height,.18*Math.cos(k+age*.1));
        m.shaft(I,a,b,width,width*.6,DARK.alpha(alpha*.80),8);m.shaft(I,b,c,width*.6,.001,EMERALD.alpha(alpha*.72),8);
        m.shaft(I,a,b,width*.33,width*.40,SOUL.alpha(alpha*.86),7);m.shaft(I,b,c,width*.40,.008,SOUL.alpha(alpha*.83),7);
    }
    static void river(Mesh m,Vec3 p,Vec3 axis,double half,double width,double height,double a,double age,int seed){
        Vec3 side=rotate(axis,90);int n=m.detail?23:14;
        for(int i=0;i<n;i++){double x=-half+2*half*i/n,z=-half+2*half*(i+1)/n;
            Vec3 A=p.add(axis.scale(x)).add(side.scale(-width)),B=p.add(axis.scale(z)).add(side.scale(-width)),C=p.add(axis.scale(z)).add(side.scale(width)),D=p.add(axis.scale(x)).add(side.scale(width));
            Vec3 P=p.add(axis.scale(x)).add(0,(.5+.5*Math.sin(x*.59+age*.18))*height,0),Q=p.add(axis.scale(z)).add(0,(.5+.5*Math.sin(z*.59+age*.18))*height,0);
            m.quad(I,A,B,Q,P,EMERALD.alpha(a*.73),true);m.quad(I,P,Q,C,D,DARK.alpha(a*.91),true);
            m.shaft(I,P,Q,.14,.07,SOUL.alpha(a*.88),6);
            if(i%4==0){Vec3 b=P.add(side.scale(.32*Math.sin(i+seed))).add(0,.55,0);m.shaft(I,P,b,.14,.012,SOUL.alpha(a*.64),5);}
        }
    }
}
