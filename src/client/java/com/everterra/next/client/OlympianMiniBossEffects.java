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
    private static final Paint ELECTRIC=new Paint(WHITE,0xffed24,255,true), HOT=new Paint(WHITE,0xff9d05,226,true), WHITE_HOT=new Paint(WHITE,0xfffff6,255,true),
            SMOKE=new Paint(IRON,0xb48c55,175,true), CLOUD=new Paint(IRON,0x35283c,190,true),
            DEEP=new Paint(NAVY,0x0879ad,205,true), AQUA=new Paint(WHITE,0x22d9e4,194,true), FOAM=new Paint(WHITE,0xe4fff9,244,true),
            TIDE_GLOW=new Paint(WHITE,0x49ffd7,222,true),
            SOUL=new Paint(WHITE,0x6affba,239,true), EMERALD=new Paint(WHITE,0x087d87,208,true), INFERNO=new Paint(WHITE,0xff477e,224,true),
            DARK=new Paint(IRON,0x321c4e,224,true), STONE=new Paint(IRON,0x82639d,255,true), VOID_DARK=new Paint(VOID,0x170c31,240,true),
            LAVA_DARK=new Paint(PURPLE,0x69325e,227,true);
    private static Vec3 flat(Vec3 p){Vec3 q=v(p.x,0,p.z);return q.lengthSqr()<.0001?v(0,0,1):q.normalize();}
    private static Vec3 rotate(Vec3 d,double deg){double a=Math.toRadians(deg);return v(d.x*Math.cos(a)-d.z*Math.sin(a),0,d.x*Math.sin(a)+d.z*Math.cos(a));}
    private static Vec3 radial(Vec3 o,Vec3 d,double a,double r){return o.add(rotate(d,a).scale(r));}
    private static double rand(int i,int j){double x=Math.sin(i*47.378+j*31.719)*15517.716;return x-Math.floor(x);}
    private static double pulse(double now,double when,double duration){if(now<when||now>when+duration)return 0;return 1-Frame.ease((now-when)/duration);}
    private static double fade(double start,double end,double t){return Math.min(Frame.ease((t-start)/3),1-Frame.ease((t-end+6)/6));}
    private static double cap(double x){return Math.clamp(x,0,1);}
    private static Vec3 raised(Vec3 o,double y){return o.add(0,y,0);}
    static void draw(PoseStack.Pose pose,VertexConsumer out,Frame f,Vec3 eye,boolean detail){
        draw(new Mesh(pose,out,0,eye,detail,true,false),f);
    }
    static void drawElectric(PoseStack.Pose pose,VertexConsumer out,Frame f,Vec3 eye,boolean detail){
        draw(new Mesh(pose,out,0,eye,detail,true,false,true,false),f);
    }
    static void drawCloud(PoseStack.Pose pose,VertexConsumer out,Frame f,Vec3 eye,boolean detail){
        draw(new Mesh(pose,out,0,eye,detail,true,false,false,true),f);
    }
    private static void draw(Mesh m,Frame f){
        double age=f.age();
        if(f.intro()>0||f.transition()>0||f.death()>0){
            double p=f.intro()>0?1-f.intro()/(double)f.introDuration():f.death()>0?cap(f.death()/20.):1-f.transition()/27.;
            double envelope=Math.sin(PI*cap(p));
            if(f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.ZEUS){
                for(int k=0;k<5;k++){double a=k*72+age*2;Vec3 q=radial(v(0,0,0),v(0,0,1),a,2.6);bolt(m,raised(q,6+2*p),raised(q,.24),.05,15,k*12+(int)age/4,envelope*.55,false);}
            }else if(f.kind()==com.everterra.next.boss.OlympianMiniBossEntity.Kind.POSEIDON){
                // Textured liquid awakening is submitted in drawWater.
            }else{
                for(int k=0;k<3;k++){Vec3 d=rotate(v(0,0,1),k*120+age*.7);rift(m,radial(v(0,.06,0),d,0,3.3),d,.87,4.1,Frame.ease(p*2),envelope*.88,age,k);}
            }
        }
        if(!f.casting())return;
        Vec3 o=f.origin().subtract(f.position()),q=f.target().subtract(f.position()),d=flat(f.direction()),h=f.home().subtract(f.position()),w=f.source().subtract(f.position());
        double a=f.activeAge(),warm=f.charge();
        if(a<0&&warm>.04)authoredWindup(m,f,o,q,d,h,w,warm);
        if(a<-f.windup()||a>=f.active()+16)return;
        double alpha=a<f.active()?1:pulse(a,f.active(),16);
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
                int interval=f.attack()==0?16:12,when=f.attack()==0?12:10,count=f.attack()==0?3:7;
                int beat=(int)(Math.max(0,a)/interval);double local=a-beat*interval;
                if(a<0){if(f.attack()==3)canopy(m,q.add(0,9,0),8*warm,.56*warm,age);return;}
                double radius=f.attack()==0?3.4:4.2;
                // A low turbulent storm pocket makes the active zone visible
                // at arena-wide camera distance. No ground aiming diagram.
                if(beat<count&&local<when){
                    Vec3 sky=q.add(0,11.2+1.3*f.phase(),0);canopy(m,sky,f.attack()==3?5.2:3.7,.74*al,age);
                    for(int j=0;j<3;j++)bolt(m,sky.add(Math.cos(j*2.1)*2,1+rand(j,beat),Math.sin(j*2.1)*2),sky.add(Math.cos(j)*.5,-2,Math.sin(j)*.5),.035,8,j+beat*17+(int)age/4,.76*al,false);
                }
                // Server damage happens at the original exact pulse. Visuals
                // then persist where that pulse actually landed even after a
                // fresh target lock. Sky Verdict formerly showed only 4
                // frames; Heavenfall only 2. Now a 12–15 tick after-discharge
                // follows each hit, with independent geometry per snapshot.
                for(int j=0;j<count;j++){
                    Vec3 world=j<f.strikes().length?f.strikes()[j]:null;
                    if(world==null&&j==beat)world=f.target();if(world==null)continue;
                    double since=a-(j*interval+when),x=pulse(since,0,16)*al;
                    if(since<0||x<.025)continue;
                    Vec3 at=world.subtract(f.position()),sky=at.add(0,12.5+(f.attack()==3?1.5:0),0);
                    double main=(since<6?(.96+.04*Math.sin(age*.7)):1-Frame.ease((since-6)/6.5))*Math.min(1,al*1.4);
                    if(main>.035){
                        canopy(m,sky,f.attack()==3?4.4:3.1,.72*x,age);
                        bolt(m,sky,at.add(0,.09,0),.28*Math.max(.45,main),21,j*31+(int)(age/2),Math.sqrt(main),true);
                    }
                    thunderImpact(m,at,d,radius,since,x,j);
                    for(int k=0;k<7;k++){Vec3 p=radial(at,d,k*360./7+13,radius*(.42+.57*Frame.ease(since/7.))).add(0,.3,0);
                        bolt(m,at.add(0,.15,0),p,.066*Math.sqrt(x),6,k+j*9,Math.sqrt(x)*.87,true);}
                    impactShards(m,at,radius,since,x,HOT,SMOKE,12);
                }
            }
            case 1 -> {
                if(a<0){bolt(m,o.add(0,3,0),o.add(0,.1,0),.056,10,31+(int)age/4,warm*.85,true);return;}
                double x=pulse(a,4,13)*al;
                if(x>0){Vec3 dest=v(0,.15,0);bolt(m,o.add(0,1,0),dest.add(0,1,0),.23*x,16,71+(int)age/2,Math.sqrt(x),true);
                    bolt(m,dest.add(0,8,0),dest,.19,17,33,Math.sqrt(x),true);
                    thunderImpact(m,o,d,4.5,a-4,x*.8,19);
                    thunderImpact(m,dest,d,5.5,a-4,x,17);
                    for(int j=0;j<6;j++)bolt(m,dest,radial(dest,d,j*60,5.5),.045,6,j+33,x*.8,false);}
            }
            case 2 -> {
                double charge=a<0?warm:1,fa=a<0?warm:al;
                for(int j=0;j<5;j++){
                    double angle=j*72+24;
                    Vec3 conductor=radial(o,d,angle,10*charge).add(0,3.5+1.3*Math.sin(age*.08+j),0);
                    lightningPylon(m,conductor,2.45*charge,fa,age,j);
                    if(a<0||a<100)bolt(m,conductor,o.add(0,2.8,0),.018,10,j*19+(int)age/5,.23*fa,false);
                    double x=pulse(a,8+20*j,13)*al;
                    if(x>0){
                        bolt(m,conductor.add(0,9,0),conductor,.22*x,16,j*8+(int)age/3,Math.sqrt(x),true);
                        thunderImpact(m,conductor.add(0,-4,0),rotate(d,angle),3.2,a-8-20*j,x,j*17);
                        for(int k=-2;k<=2;k++){
                            Vec3 land=radial(o,d,angle+k*11.5,27+rand(k,j)*2).add(0,.20,0);
                            bolt(m,conductor,land,.145*x,15,j*13+k+(int)age/3,Math.sqrt(x),true);
                        }
                    }
                }
            }
            case 4 -> {
                Vec3 center=h.add(0,.1,0),sky=h.add(0,28,0);canopy(m,sky,16*(.45+.55*warm),.90*al,age);
                for(int j=0;j<7;j++){Vec3 at=radial(sky,d,j*51+age*.6,10+3*Math.sin(j));bolt(m,at,sky.add(0,-3,0),.05,9,j*13+(int)age/4,.45*al,false);}
                double x=pulse(a,18,14)*al;if(x>0){
                    bolt(m,sky.add(0,2,0),center,.55*x,30,(int)age/3,Math.sqrt(x),true);
                    thunderImpact(m,center,d,6.8,a-18,x,81);
                    for(int j=0;j<6;j++){Vec3 foot=radial(center,d,j*60+12,5.5);bolt(m,sky.add(rotate(d,j*60).scale(9)),foot,.12*x,15,j+32,x*.64,true);}
                    impactShards(m,center,6.8,a-18,x,HOT,SMOKE,24);
                }
                for(int when:new int[]{32,48,64}){
                    double y=pulse(a,when,12)*al;if(y<=0)continue;double radius=(when-16)/48.0*30+6;
                    for(int j=0;j<18;j++){double angle=j*20+6;double gap=Math.min(Math.abs(norm(angle)),Math.abs(norm(angle-180)));if(gap<29)continue;
                        Vec3 to=radial(center,d,angle,radius);Vec3 from=radial(center,d,angle-5,radius-7);bolt(m,from.add(0,.15,0),to.add(0,.1,0),.17*y,8,j+when*2,Math.sqrt(y),true);
                        if(j%2==0)thunderImpact(m,to,rotate(d,angle),2.4,a-when,y*.78,j+when);
                        Vec3 to2=radial(center,d,angle+16,radius-.45);bolt(m,to,to2.add(0,.22,0),.05*y,5,j+when*4,y*.75,false);
                    }
                }
            }
        }
    }
    static double norm(double a){return (a%360+540)%360-180;}
    /** Native lightning layer: hot return stroke, yellow ionized leader
     * and soft corona. Unlike entity material triangles, position+color
     * lightning has no metal texture or dark diffuse shading. */
    static void bolt(Mesh m,Vec3 from,Vec3 to,double width,int steps,int seed,double alpha,boolean branches){
        if(m.cloud||alpha<.018||width<.002||from.distanceToSqr(to)<.0001)return;
        Vec3 diff=to.subtract(from),axis=diff.normalize(),u=axis.cross(Math.abs(axis.y)>.9?v(1,0,0):UP).normalize(),w=axis.cross(u);
        double length=diff.length(),deviation=Math.min(2.45,length*.15);int n=m.detail?steps:Math.max(6,steps*2/3);
        Vec3[] points=new Vec3[n+1];points[0]=from;points[n]=to;
        for(int i=1;i<n;i++){double t=i/(double)n,amp=Math.pow(Math.sin(PI*t),.57);
            points[i]=from.lerp(to,t).add(u.scale((rand(seed,i)-.5)*deviation*amp+
                Math.sin(t*5.4+seed*.21)*deviation*.20*amp)).add(w.scale((rand(seed+19,i)-.5)*deviation*.94*amp));}
        double r=Math.max(.025,width*.66);
        for(int i=1;i<=n;i++){
            double rr=r*(.65+.37*rand(seed+29,i));
            electricSegment(m,points[i-1],points[i],rr,alpha,true);
            // Secondary narrow path is spatially offset, flickering around
            // the hot spine rather than surrounding it with an opaque shell.
            if((branches&&i%2==0)||width>.20){double theta=i*1.55+seed*.15;
                Vec3 off=u.scale(Math.sin(theta)*rr*2.2).add(w.scale(Math.cos(theta)*rr*2.2));
                Vec3 end=u.scale(Math.sin(theta+1.4)*rr*2.2).add(w.scale(Math.cos(theta+1.4)*rr*2.2));
                electricSegment(m,points[i-1].add(off),points[i].add(end),rr*.19,alpha*.72,false);}
        }
        if(branches)for(int i=2;i<n-1;i+=m.detail?3:4){
            Vec3 p=points[i],side=u.scale(rand(seed*2,i)>.5?1:-1).add(w.scale(rand(seed+10,i)*1.4-.7)).normalize();
            double spread=Math.min(5.5,length*.29)*(.6+.65*rand(seed+1,i));Vec3 q=p.add(side.scale(spread*.37)).add(diff.scale(.045));
            Vec3 t=q.add(side.scale(spread*.44)).add(axis.scale(spread*.55)).add(w.scale(rand(seed*2,i+50)*.8));
            Vec3 tip=t.add(side.scale(spread*.40)).add(axis.scale(spread*.38));
            electricSegment(m,p,q,r*.42,alpha*.95,false);electricSegment(m,q,t,r*.29,alpha*.85,false);
            electricSegment(m,t,tip,r*.13,alpha*.73,false);
            if(m.detail&&i%2==0){Vec3 fork=q.add(w.scale(spread*.65)).add(axis.scale(spread*.22));electricSegment(m,q,fork,r*.12,alpha*.72,false);}
        }
    }
    static void electricSegment(Mesh m,Vec3 a,Vec3 b,double r,double alpha,boolean corona){
        if(m.cloud||r<.002||alpha<.018)return;
        Vec3 d=b.subtract(a),unit=d.normalize();if(d.lengthSqr()<.000001)return;
        if(!m.electric){
            // Native lightning's additive blend over white architecture can
            // saturate to white. A narrow camera-facing amber leader on either
            // side of its hot core supplies real chromatic contrast, never a
            // solid dark/gold cylinder. The center is left completely open.
            if(r<.014||alpha<.055)return;Vec3 mid=a.lerp(b,.5);
            Vec3 side=unit.cross(m.eye.subtract(mid).normalize()).normalize();
            if(side.lengthSqr()<.001)side=unit.cross(Math.abs(unit.y)>.9?v(1,0,0):UP).normalize();
            Paint amber=new Paint(WHITE,0xf47806,239,true),gold=new Paint(WHITE,0xffbc12,246,true);
            for(int sign:new int[]{-1,1}){
                Vec3 outer=side.scale(sign*r*1.95),inner=side.scale(sign*r*.84),lip=side.scale(sign*r*.50);
                m.quad(I,a.add(outer),b.add(outer),b.add(inner),a.add(inner),amber.alpha(alpha*.91),true);
                m.quad(I,a.add(inner),b.add(inner),b.add(lip),a.add(lip),gold.alpha(alpha*.93),true);
            }
            return;
        }
        Vec3 u=unit.cross(Math.abs(unit.y)>.92?v(1,0,0):UP).normalize(),w=unit.cross(u);
        // Smaller corona prevents a broad all-white ribbon against daylight.
        // Concentrated pale white core keeps the electrical flash credible.
        for(int band=corona?0:1;band<3;band++){
            double size=r*(band==0?3.5:band==1?1.42:.52);
            float red=1f,green=band==0?.46f:band==1?.71f:.985f,blue=band==0?.015f:band==1?.045f:.61f;
            float opacity=(float)(alpha*(band==0?.065:band==1?.24:.92));
            Vec3 U=u.scale(size),W=w.scale(size);
            Vec3[] c={U.add(W),U.subtract(W),U.scale(-1).subtract(W),W.subtract(U)};
            for(int k=0;k<4;k++){Vec3 p=c[k],q=c[(k+1)%4];m.raw(a.add(p),red,green,blue,opacity);m.raw(a.add(q),red,green,blue,opacity);m.raw(b.add(q),red,green,blue,opacity);m.raw(b.add(p),red,green,blue,opacity);}
        }
    }
    static void thunderImpact(Mesh m,Vec3 o,Vec3 d,double radius,double time,double alpha,int seed){
        if(time<0||alpha<.025)return;
        double age=Math.max(0,time),rise=Frame.ease(age/2.5),spread=.22+.78*Frame.ease(age/5.);
        if(m.cloud){
            // Dust shock swept outward on the surface, only after the hit.
            for(int j=0;j<9;j++){Vec3 p=radial(o,d,j*40+seed*4,radius*(.2+.7*spread)).add(0,.28+.48*rise,0);
                m.puff(p,.85+radius*.21,.39+radius*.10,0xb5925b,alpha*.42*(1-Frame.ease(age/16.)),j*.51);}
            Vec3 p=o.add(0,.25+radius*.25*rise,0);m.puff(p,.8+radius*.30,.55+radius*.28,0xffcd62,alpha*.84*Math.max(0,1-age/6.),0);
            return;
        }
        int n=m.detail?12:8;
        for(int k=0;k<n;k++){
            double ang=k*360./n+seed*17;Vec3 p=radial(o,d,ang,radius*spread*(.58+.42*rand(seed,k))).add(0,.09,0);
            Vec3 crest=o.lerp(p,.66).add(0,(.4+1.8*rand(seed+17,k))*rise*(1-.48*Frame.ease(age/9.)),0);
            bolt(m,o.add(0,.11,0),crest,.065+radius*.009,6,seed+k*11,alpha*.88,true);
            bolt(m,crest,p,.055,5,seed+k*7,alpha*.92,false);
            Vec3 shard=radial(o,d,ang+8,radius*.63*spread).add(0,.15+rise*(.55+1.8*rand(seed+30,k)),0);
            Matrix4f tr=rt(I,shard.x,shard.y,shard.z,k+age*.18,k*1.23,age*.17);
            m.gem(tr,v(0,0,0),.15+radius*.036,.16+radius*.07,.12+radius*.023,SMOKE.alpha(alpha));
            electricSegment(m,shard.add(0,-.14,0),shard.add(0,.31+radius*.065,0),.044,alpha,false);
        }
        // Volumetric jagged upright incandescent impact crown, not a ring.
        for(int j=0;j<5;j++){Vec3 p=radial(o,d,j*72+seed*7,radius*.13).add(0,.15,0),q=radial(o,d,j*72+seed*7,radius*.25).add(0,1.2+radius*.38,0);
            bolt(m,p,q,.10+radius*.028,7,seed+j*13,alpha*.82,true);}
    }
    static void authoredWindup(Mesh m,Frame f,Vec3 o,Vec3 q,Vec3 d,Vec3 home,Vec3 w,double c){
        double age=f.age(),r=.6+c*1.5;Vec3 hand=o.add(0,2.35,0);
        switch(f.kind()){
            case ZEUS -> {
                // Electric fingers and cloud-scraps gather toward the raised
                // weapon, with multiple curved forked limbs in actual space.
                Vec3 storm=o.add(0,3.5+c*1.5,0);
                for(int i=0;i<4;i++){Vec3 p=radial(storm,d,i*90+age*4,r).add(0,.46*Math.sin(age*.16+i),0);
                    bolt(m,p,hand,.043+c*.032,6,17+i*14+(int)age/3,.80*c,true);}
                if(f.attack()==4||f.attack()==3)canopy(m,storm.add(0,2,0),2.8+c*3.4,c*.55,age);
            }
            case POSEIDON -> { /* water-specific pass */ }
            case HADES -> {
                Vec3 p=o.add(0,.08,0);
                for(int j=0;j<4;j++){double ang=j*90+age*4;Vec3 from=radial(p,d,ang,.7+1.7*c).add(0,.18,0),to=radial(hand,d,ang+95,.35).add(0,.40*c,0);
                    soulTendril(m,from,to,.18*c,c*.84,age+j*3);}
                if(f.attack()==2||f.attack()==4)rift(m,o.add(d.scale(-2.3)),d,1.2,3.1,c*.9,c*.68,age,81);
            }
        }
    }
    /** Thin soul-light filament on the native emissive position/color
     * layer, independent of ambient purple fog and untextured metal. Orange
     * Zeus and spectral Hades keep separate colors and silhouettes. */
    static void spectralSegment(Mesh m,Vec3 a,Vec3 b,double width,double alpha,boolean violet){
        if(!m.electric||width<.004||alpha<.02)return;
        Vec3 unit=b.subtract(a).normalize();if(a.distanceToSqr(b)<.000001)return;
        Vec3 u=unit.cross(Math.abs(unit.y)>.91?v(1,0,0):UP).normalize(),w=unit.cross(u);
        // Restrained two-layer edge, narrow mint core over a desaturated
        // emerald/lilac fringe. Unlike actual lightning, it uses smooth
        // authored curves and only small halos.
        for(int pass=0;pass<2;pass++){
            double r=width*(pass==0?1.9:.64);
            float red=violet?(pass==0?.63f:.88f):(pass==0?.16f:.62f);
            float green=violet?(pass==0?.27f:.55f):(pass==0?.78f:1f);
            float blue=violet?(pass==0?.77f:.98f):(pass==0?.52f:.82f);
            float opacity=(float)(alpha*(pass==0?.22:.86));
            Vec3 U=u.scale(r),W=w.scale(r);Vec3[] c={U.add(W),U.subtract(W),U.scale(-1).subtract(W),W.subtract(U)};
            for(int k=0;k<4;k++){Vec3 p=c[k],q=c[(k+1)%4];m.raw(a.add(p),red,green,blue,opacity);m.raw(a.add(q),red,green,blue,opacity);m.raw(b.add(q),red,green,blue,opacity);m.raw(b.add(p),red,green,blue,opacity);}
        }
    }
    static void soulTendril(Mesh m,Vec3 from,Vec3 to,double width,double alpha,double age){
        if(alpha<.02)return;
        Vec3 dir=flat(to.subtract(from)),side=rotate(dir,90),p=from,old=side.scale(width*.55);
        for(int i=1;i<=10;i++){double t=i/10.;Vec3 q=from.lerp(to,t).add(side.scale(.35*Math.sin(t*7+age*.2)*Math.sin(t*PI))).add(0,Math.sin(t*PI)*.77,0);
            double r=width*(1-.74*t),angle=t*3+age*.08;Vec3 w=side.scale(r*Math.cos(angle)).add(0,r*Math.sin(angle),0);
            if(m.cloud){if(i%3==0)m.puff(q,r*3.7+.11,r*2.2+.13,0x538e74,alpha*.45*(1-.42*t),t*PI);}
            else if(m.electric){spectralSegment(m,p.add(old.scale(.37)),q.add(w.scale(.37)),.022+r*.12,alpha*.78,false);
                if(i%3==0)spectralSegment(m,p,p.add(side.scale(.13)).add(0,.19,0),.018+r*.07,alpha*.53,true);}
            else{
                // Thin, tapered, torn silken wisps rather than green hoses.
                m.quad(I,p.subtract(old),p.add(old),q.add(w),q.subtract(w),EMERALD.alpha(alpha*.64),true);
                m.shaft(I,p.add(old.scale(.37)),q.add(w.scale(.37)),r*.093,r*.052,SOUL.alpha(alpha*.88),4);
                if(i%3==0)m.shaft(I,p,p.add(side.scale(.13)).add(0,.19,0),r*.078,.002,INFERNO.alpha(alpha*.68),4);
            }
            p=q;old=w;
        }
    }
    /** Five living thunder conductors, not gems: a forked central leader
     * and orbiting charged split arms. Each one flickers and twists with the
     * same conductor index; its gameplay position and sector are unchanged. */
    static void lightningPylon(Mesh m,Vec3 p,double r,double f,double age,int k){
        if(m.cloud||r<.03||f<.01)return;
        Vec3 d=rotate(v(0,0,1),age*5.0+k*71),side=rotate(d,90);
        Vec3 high=p.add(0,r*1.12,0),middle=p.add(side.scale(r*.27)),low=p.add(0,-r*.97,0);
        Vec3 bend=p.add(side.scale(-r*.30)).add(0,-r*.20,0);
        bolt(m,high,middle,.108*r,7,k*21+(int)age/3,f,true);
        bolt(m,middle,bend,.11*r,5,k*11+(int)age/3,f,true);
        bolt(m,bend,low,.085*r,6,k*17+(int)age/3,f,true);
        // Thrusting three-point silhouette, like animated thunder forks.
        for(int j=0;j<3;j++){Vec3 axis=rotate(d,j*120+age*3.5);Vec3 tip=p.add(axis.scale(r*.79)).add(0,r*.66,0);
            Vec3 a=p.add(axis.scale(r*.42)).add(0,r*.21,0),q=p.add(axis.scale(r*.84)).add(0,-r*.36,0);
            bolt(m,tip,a,.045*r,6,k*27+j*17+(int)age/3,f*.89,true);
            bolt(m,a,q,.047*r,5,k*42+j*29+(int)age/3,f*.77,false);
            bolt(m,a,middle,.036*r,4,k*19+j*7+(int)age/3,f*.82,false);
        }
        // Crossed filament arcs around the local axis, subtle charged field.
        for(int j=0;j<2;j++){Vec3 prev=radial(p,d,age*7+j*140,r*.52).add(0,-r*.22,0);
            for(int i=1;i<=7;i++){double a=age*7+j*140+i*29;Vec3 next=radial(p,d,a,r*(.58+.065*Math.sin(i+k))).add(0,r*(-.22+i*.075),0);
                electricSegment(m,prev,next,.023*r,f*.60,false);prev=next;}}
    }
    record Vapor(Vec3 p,double rx,double ry,int color,double alpha,double angle){}
    static void canopy(Mesh m,Vec3 p,double radius,double alpha,double age){
        if(radius<.05||alpha<.015)return;
        if(m.electric){
            // Branches buried in the moving clouds illuminate their cavities.
            // Different layers and seeded routes are not a flat horizontal ring.
            for(int k=0;k<3;k++){double a=k*2.094+age*.05;
                Vec3 u=p.add(Math.cos(a)*radius*.68,-radius*.10,Math.sin(a)*radius*.68),w=p.add(Math.cos(a+.73)*radius*.33,-radius*.23,Math.sin(a+.73)*radius*.63);
                bolt(m,u,w,.045+radius*.014,8,17+k*19+(int)age/4,alpha*(.48+.27*Math.sin(age*.31+k)),true);}
            return;
        }
        if(!m.cloud)return;
        // Three independent stratified billow clusters. Soft alpha masks
        // make a true volume in depth, not visually solid spherical rocks.
        java.util.ArrayList<Vapor> cloud=new java.util.ArrayList<>();
        int count=m.detail?24:15;
        for(int layer=0;layer<3;layer++)for(int j=0;j<count;j++){
            double t=j*2.399963+layer*.77+age*.014*(layer==1?-1:1);
            double dist=radius*(.16+.82*Math.sqrt(rand(j+layer*17,31)));
            Vec3 q=p.add(Math.cos(t)*dist,(layer-1)*radius*.17+radius*.11*Math.sin(j*1.7+age*.045),Math.sin(t)*dist);
            double size=radius*(.22+.18*rand(j+22,layer+39));
            int color=layer==0?0x53485e:layer==1?0x5b536e:0x8b8094;
            double fade=layer==0?.48:layer==1?.57:.36;
            cloud.add(new Vapor(q,size*(1.08+.24*rand(j,14)),size*(.52+.17*rand(j,15)),color,alpha*fade,t*.46));
        }
        // Per-cloud depth ordering is independent of entity yaw/animation.
        cloud.sort((x,y)->Double.compare(y.p.distanceToSqr(m.eye),x.p.distanceToSqr(m.eye)));
        for(var c:cloud)m.puff(c.p,c.rx,c.ry,c.color,c.alpha,c.angle);
        for(int j=0;j<4;j++){double a=j*1.57+age*.032;Vec3 q=p.add(Math.cos(a)*radius*.36,-radius*.24,Math.sin(a)*radius*.36);
            m.puff(q,radius*.32,radius*.18,0xc5a273,alpha*.15*(.5+.5*Math.sin(age*.31+j)),a);}
    }
    static void impactShards(Mesh m,Vec3 at,double radius,double time,double alpha,Paint lit,Paint stone,int count){
        if(alpha<.01)return;for(int j=0;j<(m.detail?count:count/2);j++){
            double s=Math.max(0,time),theta=j*137.5;Vec3 p=radial(at,v(0,0,1),theta,(.35+.65*rand(j,19))*radius*Math.min(1,s/8.))
                .add(0,.15+(s*.35-s*s*.021)*(.35+.7*rand(j,22)),0);
            Matrix4f t=rt(I,p.x,p.y,p.z,j+s*.12,j*1.8,s*.08+j);double size=.08+.19*rand(j,36);m.gem(t,v(0,0,0),size,size*1.5,size*.7,stone.alpha(alpha));m.shaft(t,v(0,0,0),v(0,size*2,0),size*.23,.002,lit.alpha(alpha),4);
        }
    }

    static void poseidon(Mesh m,Frame f,Vec3 o,Vec3 q,Vec3 d,Vec3 h,Vec3 source,double a,double warm,double al){
        // Only heavy terrain fragments/fissures use the ordinary mesh pass.
        // The liquid is a separate textured surface with animated flow UVs.
        if(a<0)return;
        if(f.attack()==0){
            for(int when:new int[]{8,20}){double x=pulse(a,when,14)*al;if(x<=0)continue;
                double r=Math.min(14*(f.wet()?1:.65),3+(a-when)*1.45);
                impactShards(m,radial(o,d,0,r*.56),r*.42,a-when,x*.68,FOAM,DEEP,10);}
        }else if(f.attack()==2){
            for(int beat=0;beat<3;beat++){int when=4+beat*12;double x=pulse(a,when,14)*al;if(x<=0)continue;
                double radius=beat*7+Math.min(9,(a-when)*1.1+2);
                for(int k=0;k<16;k++){double angle=k*22.5+12;if(Math.min(Math.abs(norm(angle)),Math.abs(norm(angle-180)))<18)continue;
                    Vec3 p=radial(o,d,angle,radius).add(0,.12,0);impactShards(m,p,2.3,a-when,x,FOAM,SMOKE,4);groundFissure(m,p,rotate(d,angle),2.7,x,f.age(),k);}
            }
        }
    }
    static void drawWater(PoseStack.Pose pose,VertexConsumer out,Frame f,Vec3 eye,boolean fine){
        WaterMesh m=new WaterMesh(pose,out,eye,fine,f.age());
        double age=f.age();
        if(f.intro()>0||f.death()>0){
            double a=f.intro()>0?1-f.intro()/(double)Math.max(1,f.introDuration()):cap(f.death()/20.);
            double x=Math.sin(PI*cap(a));
            for(int k=0;k<4;k++)m.breaker(v(0,.06,0),rotate(v(0,0,1),k*90+age*2),.4+2*a,1.8,2.5*x,x,0);
        }
        if(!f.casting()||f.attack()<0)return;
        Vec3 o=f.origin().subtract(f.position()),q=f.target().subtract(f.position()),d=flat(f.direction()),h=f.home().subtract(f.position());
        Vec3 source=f.wet()?f.source().subtract(f.position()):o;double factor=f.wet()?1:.65,a=f.activeAge(),warm=f.charge(),alpha=a<f.active()?1:pulse(a,f.active(),12);
        if(a<0&&warm>.04){
            // A lifted sheet draws from the actual sampled water basin in a
            // loose rising ribbon. It swells with the cast instead of a hard pipe.
            Vec3 hand=o.add(0,2.1+warm*.55,0);
            if(source.distanceToSqr(hand)<1600)m.stream(source,hand,(.28+warm*.75)*factor,warm,1);
            for(int j=0;j<2;j++){Vec3 p=radial(hand,d,j*180+age*4,.45+.9*warm),t=radial(hand,d,j*180+age*4+110,.5+.9*warm).add(0,.50,0);
                m.stream(p,t,.25+.15*warm,warm*.84,j+4);}
        }
        switch(f.attack()){
            case 0 -> {
                if(a<0)return;
                for(int when:new int[]{8,20}){double x=pulse(a,when,15)*alpha;if(x<=0)continue;
                    double r=Math.min(14*factor,2.8+(a-when)*1.42*factor);
                    m.crest(o,d,r,-47,47,3.9*factor,x,when);
                    if(f.wet())m.stream(source,o.add(0,1.65,0),.48*factor,x*.85,when);
                }
            }
            case 1 -> {
                double grow=a<0?warm:1;if(grow<.03)return;Vec3 center=f.wet()?source:q;
                double r=14*factor*grow;m.whirlpool(center.add(0,.05,0),r,8.2*factor*grow,alpha*grow);
                double x=0;for(int when:new int[]{20,45,70,95})x=Math.max(x,pulse(a,when,12));
                if(x>0)m.crest(center,d,4.5*factor,0,360,2.0*factor,x*.72,33);
            }
            case 2 -> {
                if(a<0)return;
                for(int beat=0;beat<3;beat++){int when=4+12*beat;double x=pulse(a,when,14)*alpha;if(x<=0)continue;
                    double radius=beat*7+Math.min(9,(a-when)*1.1+2);
                    if(f.wet())for(int k=0;k<12;k++){double angle=k*30+15;if(Math.min(Math.abs(norm(angle)),Math.abs(norm(angle-180)))<18)continue;
                        Vec3 p=radial(o,d,angle,radius);m.geyser(p,rotate(d,angle),3.0+2.1*rand(k,beat),x,k);}
                    if(f.wet()){m.crest(o,d,radius,18,162,1.65*factor,x*.8,beat);m.crest(o,d,radius,198,342,1.65*factor,x*.8,beat);}
                }
            }
            case 3 -> {
                if(a<0){m.breaker(o,d,0,16*factor,4.1*factor*warm,warm*.78,3.8);return;}
                if(a>=8&&a<=66)m.breaker(o,d,Math.min(24,(a-8)*.43),16*factor,6.6*factor,alpha,3.8);
            }
            case 4 -> {
                if(a<0){if(f.wet())m.stream(source,h.add(0,5*warm,0),1.25*factor,warm,16);return;}
                for(int beat=0;beat<5;beat++){int when=12+beat*26;double x=pulse(a,when,26)*alpha;if(x<=0)continue;Vec3 axis=rotate(d,beat*31);
                    double radius=5+Math.min(33,(a-when)*1.55)*factor;
                    m.crest(h,axis,radius,36,144,7.5*factor,x,beat);
                    m.crest(h,axis,radius,216,324,7.5*factor,x,beat+5);
                    for(int k=0;k<10;k++){double ang=k*36+16;if(Math.min(Math.abs(norm(ang)),Math.abs(norm(ang-180)))<36)continue;
                        Vec3 p=radial(h,axis,ang,radius*.72);m.geyser(p,rotate(axis,ang),6.4*factor,x*.88,k+beat*10);}
                }
                if(f.wet())m.stream(source,h.add(0,5.3,0),1.28*factor,alpha*.65,6);
            }
        }
    }
    /** Physically positioned curved water surfaces with material-depth tint,
     * procedural alpha ripple atlas and moving UVs. Broad tilted sheets are
     * open/curled at their tips; no solid transparent pipes. */
    private static final class WaterMesh{
        final PoseStack.Pose pose;final VertexConsumer out;final Vec3 eye;final boolean fine;final double age;
        WaterMesh(PoseStack.Pose p,VertexConsumer o,Vec3 eye,boolean fine,double age){this.pose=p;this.out=o;this.eye=eye;this.fine=fine;this.age=age;}
        void vert(Vec3 p,Vec3 n,float u,float w,int rgba){out.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(rgba).setUv(u,w).setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(net.minecraft.util.LightCoordsUtil.FULL_BRIGHT).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);}
        double fract(double a){return a-Math.floor(a);}
        void face(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int tile,int color,double alpha,double u,double w){
            if(alpha<.012)return;Vec3 n=b.subtract(a).cross(c.subtract(a)).normalize();if(n.lengthSqr()<.00001)return;
            // Water's body is saturated by depth, with irregular highlights
            // rather than glass facets. Foam stays nearly opaque white.
            double light=tile>=2?.97:.77+.23*Math.abs(n.dot(v(.36,.82,.44)));
            int r=(int)((color>>16&255)*light),g=(int)((color>>8&255)*light),b1=(int)((color&255)*light);
            int rgba=(int)Math.clamp(alpha*255,0,255)<<24|r<<16|g<<8|b1;
            float U=(float)(tile%2*.5+.018+.30*fract(u)),W=(float)(tile/2*.5+.018+.30*fract(w)),du=.155f,dw=.155f;
            vert(a,n,U,W,rgba);vert(b,n,U+du,W,rgba);vert(c,n,U+du,W+dw,rgba);vert(d,n,U,W+dw,rgba);
            n=n.scale(-1);vert(d,n,U,W+dw,rgba);vert(c,n,U+du,W+dw,rgba);vert(b,n,U+du,W,rgba);vert(a,n,U,W,rgba);
        }
        void ribbon(Vec3 a,Vec3 b,Vec3 c,Vec3 d,double opacity,double i,int shade){
            face(a,b,c,d,shade==0?0:1,shade==0?0x169fae:0x60eddd,Math.min(1,opacity*1.13),i*.13,age*.037+i*.23);
        }
        void foam(Vec3 a,Vec3 b,Vec3 c,Vec3 d,double alpha,double seed){face(a,b,c,d,2,0xf4fff9,Math.min(1,alpha*1.22),seed*.19,age*.052+seed*.13);}
        /** Aerated curved stream packets climbing out of the sampled source:
         * narrow turbulent flow at long distances, interrupted by rushing
         * volumes of water and spume rather than one stiff glass beam. */
        void stream(Vec3 a,Vec3 b,double width,double alpha,int seed){
            if(alpha<.02||width<.03||a.distanceToSqr(b)<.08)return;
            double length=a.distanceTo(b);int n=Math.max(9,Math.min(fine?30:19,(int)(length*1.05)+7));
            Vec3 dir=flat(b.subtract(a)),side=rotate(dir,90);
            int strands=fine?3:2;double distanceFactor=length>7?.63:1;
            for(int k=0;k<strands;k++){
                Vec3 prev=a,oldRight=side.scale(width*.5);
                for(int j=0;j<=n;j++){
                    double t=j/(double)n,arch=Math.sin(PI*t),flow=t*10.8-age*.31+k*2.19;
                    double packet=.52+.48*Math.sin(t*22-age*.64+k*2.14);
                    double bend=Math.sin(PI*t)*Math.sin(t*3.8+.63)*Math.min(3.35,length*.17);
                    Vec3 p=a.lerp(b,t).add(side.scale(bend+Math.sin(flow)*width*.86*arch+((k-1)*width*.53)*arch))
                        .add(0,arch*(1.1+Math.min(5.7,length*.22))+Math.sin(flow*.9)*width*.40*arch,0);
                    double w=width*distanceFactor*(.22+.69*arch)*(.45+.70*packet)*Math.max(.12,1-.79*t);
                    Vec3 rr=side.scale(w).add(0,w*.44*Math.sin(flow*.80+k),0);
                    if(j>0){
                        Vec3 A=prev.subtract(oldRight),B=prev.add(oldRight),C=p.add(rr),D=p.subtract(rr);
                        double opacity=alpha*(.33+.64*packet);
                        // The in-between stream is thin and translucent; its
                        // visibly moving packets are saturated, curved and
                        // covered with froth.
                        ribbon(A,B,C,D,opacity*.91,seed+j+k*4,k==0?0:1);
                        double roll=width*(.13+.38*packet)*arch*distanceFactor;
                        Vec3 ridge=prev.add(0,roll,0),crest=p.add(0,roll*1.1,0);
                        ribbon(A,ridge,crest,D,opacity*.83,seed+j+6,0);ribbon(ridge,B,C,crest,opacity*.96,seed+j+12,1);
                        if(packet>.34){
                            foam(ridge.subtract(oldRight.scale(.49)),ridge.add(oldRight.scale(.42)),crest.add(rr.scale(.39)),crest.subtract(rr.scale(.43)),alpha*.94*packet,seed+j*.35);
                            if(j%(fine?3:5)==0){foamPuff(crest,width*(.21+.28*packet)*distanceFactor,alpha*.81,seed+j+k*7);spray(crest,dir,.42*width,alpha*.70,seed+j);}
                        }
                    }
                    prev=p;oldRight=rr;
                }
            }
        }
        /** Textured irregular bubbly foam and spray in 3D positions. The
         * alpha cutout is soft and ragged, avoiding solid white triangles. */
        void foamPuff(Vec3 p,double radius,double alpha,int seed){
            if(alpha<.04||radius<.025)return;
            Vec3 normal=eye.subtract(p).normalize(),u=normal.cross(UP).normalize();if(u.lengthSqr()<.001)u=v(1,0,0);
            Vec3 v=normal.cross(u).normalize();double a=seed*2.39+age*.04,c=Math.cos(a),d=Math.sin(a);
            Vec3 x=u.scale(c).add(v.scale(d)).scale(radius),y=v.scale(c).subtract(u.scale(d)).scale(radius*(.57+.29*rand(seed,17)));
            int rgba=(int)Math.clamp(alpha*255,0,255)<<24|0xf4fff9;
            vert(p.subtract(x).subtract(y),normal,.51f,.99f,rgba);vert(p.add(x).subtract(y),normal,.99f,.99f,rgba);
            vert(p.add(x).add(y),normal,.99f,.51f,rgba);vert(p.subtract(x).add(y),normal,.51f,.51f,rgba);
        }
        void crest(Vec3 o,Vec3 d,double r,double start,double end,double ht,double alpha,int seed){
            if(alpha<.025||r<.05)return;int count=Math.max(10,Math.min(fine?56:34,(int)(r*(end-start)/95)+9));
            double[] radial={-1.25,-1.05,-.61,-.22,.13,.48,.65,.36,.14},y={.03,.14,.32,.62,.91,1,.81,.50,.15};
            for(int i=0;i<count;i++){
                double a=start+(end-start)*i/count,b=start+(end-start)*(i+1)/count;
                double f=i/(double)count,g=(i+1)/(double)count;
                double ta=end-start>320?1:.66+.34*Math.sin(PI*f),tb=end-start>320?1:.66+.34*Math.sin(PI*g);
                double h1=ht*ta*(.79+.17*Math.sin(a*.12+age*.25+seed)+.07*Math.sin(a*.36-age*.40)),h2=ht*tb*(.79+.17*Math.sin(b*.12+age*.25+seed)+.07*Math.sin(b*.36-age*.40));
                for(int j=0;j<radial.length-1;j++){
                    double t=j*.18;double r1=r+radial[j]*ht*.62+Math.sin(a*.12+age*.08+j)*ht*.065,r2=r+radial[j]*ht*.62+Math.sin(b*.12+age*.08+j)*ht*.065;
                    Vec3 A=radial(o,d,a,Math.max(.04,r1)).add(0,h1*y[j],0),B=radial(o,d,b,Math.max(.04,r2)).add(0,h2*y[j],0);
                    Vec3 C=radial(o,d,b,Math.max(.04,r+radial[j+1]*ht*.62)).add(0,h2*y[j+1],0),D=radial(o,d,a,Math.max(.04,r+radial[j+1]*ht*.62)).add(0,h1*y[j+1],0);
                    ribbon(A,B,C,D,alpha*(j<4?.97:.91),i*.51+j+seed,j<4?0:1);
                    if(j>=4&&j<=6)foam(A,B,C,D,alpha*(j==5?.99:.78),seed+i*.42+j);
                    if(j==5&&i%2==0){Vec3 lip=A.lerp(D,.45).add(0,.08*ht,0);foamPuff(lip,.28+.12*ht,alpha*.97,seed+i*3);}
                    if(j==4&&i%3==0){Vec3 p=A.lerp(B,.55).add(0,.10*ht,0);foamPuff(p,.20+.08*ht,alpha*.85,seed+i+17);}
                }
                if(i%(fine?3:5)==0){Vec3 p=radial(o,d,a,r+ht*.28).add(0,h1*.87,0);spray(p,rotate(d,a),ht*.55,alpha,seed+i);
                    foamPuff(radial(o,d,a,r-ht*.60).add(0,.09+ht*.04,0),.35+.09*ht,alpha*.86,seed+i+20);}
            }
        }
        void breaker(Vec3 o,Vec3 dir,double front,double half,double ht,double alpha,double notch){
            if(alpha<.02||ht<.03)return;Vec3 side=rotate(dir,90);int n=fine?36:24;
            double[] off={-1.40,-1.15,-.83,-.47,-.06,.35,.67,.40,.14},height={0,.14,.34,.61,.88,1,.86,.48,.12};
            for(int j=0;j<n;j++){
                double a=-half+2*half*j/n,b=-half+2*half*(j+1)/n;if(notch!=0&&Math.abs((a+b)*.5-notch)<2.4)continue;
                Vec3 p=o.add(dir.scale(front)).add(side.scale(a)),q=o.add(dir.scale(front)).add(side.scale(b));
                double ha=ht*(.79+.15*Math.sin(a*.58+age*.17)+.09*Math.sin(a*1.45-age*.27)),hb=ht*(.79+.15*Math.sin(b*.58+age*.17)+.09*Math.sin(b*1.45-age*.27));
                for(int k=0;k<off.length-1;k++){
                    Vec3 A=p.add(dir.scale(off[k]*ht*.65)).add(0,ha*height[k],0),B=q.add(dir.scale(off[k]*ht*.65)).add(0,hb*height[k],0);
                    Vec3 C=q.add(dir.scale(off[k+1]*ht*.65)).add(0,hb*height[k+1],0),D=p.add(dir.scale(off[k+1]*ht*.65)).add(0,ha*height[k+1],0);
                    ribbon(A,B,C,D,alpha*(k<4?.97:.92),j+k*.37,k<4?0:1);if(k>=4&&k<=6)foam(A,B,C,D,alpha*.98,j+k*.58);
                    if(k==5&&j%2==0)foamPuff(A.lerp(D,.45).add(0,.08*ht,0),.44+.12*ht,alpha*.96,j);
                }
                if(j%(fine?3:5)==0){spray(p.add(dir.scale(.44*ht)).add(0,ha*.86,0),dir,ht*.55,alpha,j);
                    foamPuff(p.add(dir.scale(-.7*ht)).add(0,.16+ht*.04,0),.30+.11*ht,alpha*.85,j+17);}
            }
        }
        void whirlpool(Vec3 o,double r,double height,double alpha){
            if(r<.2||alpha<.025)return;
            // Low spiral trough attached to actual pool, with separate moving
            // pressure streams rising from the surface as a clear waterspout.
            int count=fine?40:27;
            for(int k=0;k<4;k++){
                Vec3 prev=o,old=v(0,0,1);
                for(int i=0;i<=count;i++){
                    double t=i/(double)count,ang=(1.0-t)*TAU*1.46-age*.123+k*TAU/4;
                    double radius=r*(.92*(1-t)+.09),h=.05+.23*Math.sin(t*5.3)+height*.065*t;
                    Vec3 p=o.add(Math.cos(ang)*radius,h,Math.sin(ang)*radius);
                    Vec3 w=v(Math.cos(ang),.08*Math.sin(ang*3),Math.sin(ang)).scale(r*(.10+.04*Math.sin(t*8+age*.14)));
                    if(i>0){ribbon(prev.subtract(old),prev.add(old),p.add(w),p.subtract(w),alpha*.94,k*5+i,0);foam(prev.subtract(old.scale(.54)),prev.add(old.scale(.49)),p.add(w.scale(.49)),p.subtract(w.scale(.54)),alpha*.97,k*5+i*.23);
                        if(i%(fine?6:9)==0)foamPuff(p,.33+r*.035,alpha*.92,k*15+i);}
                    prev=p;old=w;
                }
            }
            for(int k=0;k<3;k++){
                Vec3 prev=o,old=v(0,0,1);
                for(int i=0;i<=count;i++){
                    double t=i/(double)count,ang=t*TAU*1.40-age*.19+k*TAU/3;
                    double radius=r*(.54*Math.pow(1-t,1.65)+.095+.115*t*t),h=.10+height*t;
                    Vec3 p=o.add(Math.cos(ang)*radius,h,Math.sin(ang)*radius);
                    Vec3 w=v(Math.cos(ang)*r*(.085+.04*(1-t)),.39*Math.cos(ang*.7),Math.sin(ang)*r*(.085+.04*(1-t)));
                    if(i>0){
                        ribbon(prev.subtract(old),prev.add(old),p.add(w),p.subtract(w),alpha*.92,k*7+i,1);
                        foam(prev.subtract(old.scale(.45)),prev.add(old.scale(.45)),p.add(w.scale(.45)),p.subtract(w.scale(.45)),alpha*.99,k*3+i*.31);
                        if(i%(fine?4:6)==0)foamPuff(p,.34+r*.031,alpha*.93,k*33+i);
                    }
                    if(i%8==0)spray(p,rotate(v(0,0,1),Math.toDegrees(ang)+90),height*.21,alpha,k+i);
                    prev=p;old=w;
                }
            }
        }
        void geyser(Vec3 p,Vec3 dir,double h,double alpha,int seed){
            if(alpha<.025||h<.04)return;
            // Air-filled water column with foamy eruption at its root.
            // Only one lightweight curved sheet per stream, not many long
            // nested cylinders at every point of a huge AOE.
            foamPuff(p.add(0,.16,0),h*.27,alpha*.93,seed);
            int count=fine?3:2,steps=fine?8:6;
            for(int j=0;j<count;j++){
                Vec3 axis=rotate(dir,j*360./count+seed*13),side=rotate(axis,90),prev=p,old=side.scale(h*.13);
                for(int i=1;i<=steps;i++){
                    double t=i/(double)steps,ang=age*.21+j+t*5;
                    Vec3 q=p.add(axis.scale(h*(.19*t+.13*t*t))).add(0,h*(Math.sin(t*PI*.70)*.90),0).add(side.scale(Math.sin(ang)*h*.055*t));
                    Vec3 w=side.scale(h*.15*(1-.83*t));ribbon(prev.subtract(old),prev.add(old),q.add(w),q.subtract(w),alpha*.90,seed+i+j*3,1);
                    foam(prev.subtract(old.scale(.44)),prev.add(old.scale(.44)),q.add(w.scale(.44)),q.subtract(w.scale(.44)),alpha*.96,seed+i+j*9);
                    if(i%3==0)foamPuff(q,h*.10*(1-.48*t)+.11,alpha*.91,seed+j*11+i);
                    prev=q;old=w;
                }
                spray(prev,axis,h*.39,alpha,seed+j*3);
            }
        }
        void spray(Vec3 p,Vec3 d,double size,double alpha,int seed){
            if(alpha<.025||size<.07)return;Vec3 side=rotate(d,90);int n=fine?5:3;
            for(int i=0;i<n;i++){double t=(age*.075+rand(seed,i)*.81)%1,ang=rand(seed+i,4)*2-1;
                Vec3 a=p.add(d.scale(size*(.15+t*1.2))).add(side.scale(size*t*ang)).add(0,size*(.15+.76*Math.sin(PI*t)),0);
                Vec3 b=a.add(d.scale(size*.23)).add(0,-size*.10,0),w=side.scale(size*.10*(1-.5*t));
                face(a.subtract(w),a.add(w),b.add(w.scale(.45)),b.subtract(w.scale(.45)),3,0xf4fff9,alpha*(.96-.4*t),seed+i*.31,age*.082);
                foamPuff(a,size*(.12+.17*(1-t)),alpha*.83*(1-.55*t),seed+i*17);
            }
        }
    }
    static void groundFissure(Mesh m,Vec3 origin,Vec3 d,double radius,double alpha,double age,int seed){
        if(alpha<.02)return;Vec3 p=origin;
        for(int i=1;i<=6;i++){Vec3 q=origin.add(d.scale(radius*i/6.)).add(rotate(d,90).scale((rand(seed,i)-.5)*.58)).add(0,.10,0);
            m.shaft(I,p,q,.13*(1-i/8.),.06,DEEP.alpha(alpha*.87),5);m.shaft(I,p.add(0,.055,0),q.add(0,.055,0),.035,.025,FOAM.alpha(alpha*.92),4);
            if(i%2==0){Vec3 b=q.add(0,1.3*alpha,0).add(rotate(d,90).scale(.36));m.gem(rt(I,b.x,b.y,b.z,i*.67,age*.09,seed*.4),v(0,0,0),.24,.52,.17,SMOKE.alpha(alpha*.90));}p=q;}
    }
    static void hades(Mesh m,Frame f,Vec3 o,Vec3 q,Vec3 d,Vec3 h,double a,double warm,double al){
        double age=f.age();
        switch(f.attack()){
            case 0 -> {
                if(a<0)return;
                for(int when:new int[]{6,22}){double x=pulse(a,when,16)*al;if(x<=0)continue;
                    Vec3 dir=rotate(d,when==6?-30:32);double r=Math.min(15,4+(a-when)*1.45);
                    abyssCleave(m,o,dir,r,-66,66,3.25,x,age);
                    for(int j=0;j<2;j++){double angle=j==0?-39:43;Vec3 p=radial(o,dir,angle,r*.66);soulClaw(m,p,rotate(dir,angle),1.75,x*.66,age,j);}
                    impactShards(m,radial(o,dir,0,6),5,a-when,x,SOUL,DARK,13);
                }
            }
            case 1 -> {
                if(a<0){for(int j=0;j<2;j++)chain(m,o.add(0,2,0),o.add(rotate(d,j*180+90).scale(5*warm)).add(0,1.2,0),age,.75*warm);return;}
                for(int j=0;j<3;j++){Vec3 at=radial(o,d,j*120+age*.1,13.8),head=o.add(0,2.05,0);chain(m,head,at.add(0,1.3,0),age+j*3,.76*al);soulPillar(m,at,.60,4.2,.90*al,age,j);}
                double x=0;for(int j:new int[]{18,42,60})x=Math.max(x,pulse(a,j,12));if(x>0)for(int j=0;j<6;j++){Vec3 p=radial(o,d,j*60+8,8);soulPillar(m,p,.46,3.2,x,age,j);soulTendril(m,p.add(0,3,0),o.add(0,2.2,0),.23,x*.68,age+j);}
            }
            case 2 -> {
                for(int j=0;j<2;j++){
                    Vec3 p=q.add(rotate(d,j==0?65:-65).scale(5));
                    double open=a<0?warm:1,fa=a<0?warm:al;
                    rift(m,p,rotate(d,j==0?-40:40),2.8,6.7,open,fa,age,j);
                    double x=pulse(a,j==0?22:48,14)*al;
                    if(x>0){double r=Math.min(10,2+(a-(j==0?22:48))*1.2);abyssCleave(m,p,d,r,0,360,3.4,x,age);for(int k=0;k<5;k++)soulClaw(m,radial(p,d,k*72,r*.67),rotate(d,k*72),3.2,x,age,k);impactShards(m,p,8,a-(j==0?22:48),x,SOUL,DARK,18);}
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
                        river(m,p,axis,21.5,2.3,3.7,x,age,j);
                        for(int k=0;k<3;k++)soulPillar(m,p.add(axis.scale(-15+k*15)),.66,5.3,x*.91,age,k+j*10);
                    }
                }
            }
            case 4 -> {
                for(int j=0;j<5;j++){double theta=j*72+15,fa=a<0?warm:al;Vec3 p=radial(h,d,theta,22*(a<0?warm:1));rift(m,p,rotate(d,theta+180),3.4,7.6,a<0?warm:1,fa*.93,age,j);if(a>10&&a<84)chain(m,p.add(0,2.8,0),h.add(0,1.8,0),age+j*2,.47*al);}
                for(int when:new int[]{40,82}){double x=pulse(a,when,22)*al;if(x>0){Vec3 axis=rotate(d,when==82?42:0);double radius=Math.min(34,5+(a-when)*1.85);abyssCleave(m,h,axis,radius,35,145,5.8,x,age);abyssCleave(m,h,axis,radius,215,325,5.8,x,age);
                        for(int k=0;k<8;k++){double angle=k<4?38+k*34:218+(k-4)*34;Vec3 p=radial(h,axis,angle,radius*.83);soulClaw(m,p,rotate(axis,angle),4.5,x,age,k);}}}
                double x=pulse(a,100,14);if(x>0){for(int sign:new int[]{-1,1})abyssCleave(m,h,rotate(d,sign*90),Math.min(24,6+(a-100)*1.85),-42,42,5.2,x,age);impactShards(m,h,12,a-100,x,INFERNO,STONE,28);}
            }
        }
    }
    static void abyssCleave(Mesh m,Vec3 o,Vec3 d,double radius,double start,double end,double height,double alpha,double age){
        if(radius<.12||alpha<.02)return;
        double span=end-start;
        if(m.cloud){
            int count=m.detail?11:7;for(int j=0;j<count;j++){double f=(j+.5)/count,a=start+span*f;
                double taper=(span>320?.8:Math.sin(PI*f))*.75+.18;
                Vec3 p=radial(o,d,a,radius-.35).add(0,height*.38*taper+.20,0);
                m.puff(p,1.2+height*.57*taper,.47+height*.29*taper,0x663c6b,alpha*.54,a*.03+age*.06);
                if(j%3==0)m.puff(p.add(0,.36*height,0),height*.32,.25+height*.17,0x579e7d,alpha*.36,taper*2.8);
            }return;
        }
        int n=Math.max(15,Math.min(m.detail?59:33,(int)(radius*span/80)+8));
        // A swept black crescent with a rolled thin spectral cutting edge,
        // inner dark core and tapering trailing cloth; never a toothed wall.
        Paint voidShade=new Paint(IRON,0x392037,252,true),violet=new Paint(PURPLE,0x9b4d87,230,true),
                edge=new Paint(WHITE,0x96ffd0,247,true),inner=new Paint(WHITE,0xe2bddb,215,true);
        double[] offsets={-1.26,-.85,-.41,.02,.48,.79};
        double[] heights={.03,.11,.42,.82,.61,.29};
        for(int i=0;i<n;i++){
            double f=i/(double)n,g=(i+1)/(double)n,a=start+span*f,b=start+span*g;
            double ta=span>=320?.89:(.11+.89*Math.pow(Math.sin(PI*f),.66));double tb=span>=320?.89:(.11+.89*Math.pow(Math.sin(PI*g),.66));
            double h1=height*ta*(.88+.08*Math.sin(a*.11-age*.15)),h2=height*tb*(.88+.08*Math.sin(b*.11-age*.15));
            for(int row=0;row<offsets.length-1;row++){
                double ra=radius+offsets[row]*height*.64*ta,rb=radius+offsets[row]*height*.64*tb;
                Vec3 A=radial(o,d,a,Math.max(.035,ra)).add(0,h1*heights[row],0),B=radial(o,d,b,Math.max(.035,rb)).add(0,h2*heights[row],0);
                Vec3 C=radial(o,d,b,Math.max(.035,radius+offsets[row+1]*height*.64*tb)).add(0,h2*heights[row+1],0),
                     D=radial(o,d,a,Math.max(.035,radius+offsets[row+1]*height*.64*ta)).add(0,h1*heights[row+1],0);
                double opa=alpha*(.5+.5*Math.min(ta,tb))*(.85+.12*Math.sin(a*.10+age*.14+row));
                m.quad(I,A,B,C,D,(row<=1?voidShade:row<=3?violet:EMERALD).alpha(opa*(row==4?.43:.87)),true);
                if(row==3){
                    // Thin broken luminous blade and spectral hairline; soft
                    // glows at the crest, no cyan-filled rectangular faces.
                    m.shaft(I,A,B,.064*height*ta,.056*height*tb,edge.alpha(opa*.97),6);
                    if(i%3!=1)m.shaft(I,D,C,.027*height*ta,.022*height*tb,inner.alpha(opa*.87),5);
                    spectralSegment(m,A,B,.080*height*Math.max(.33,ta),opa*.94,false);
                    if(i%3!=1)spectralSegment(m,D,C,.046*height*Math.max(.35,ta),opa*.81,true);
                }
            }
            if(i%(m.detail?7:9)==0){
                Vec3 p=radial(o,d,a,radius-.52).add(0,h1*.46,0),q=p.add(rotate(d,a-15).scale(height*.55)).add(0,height*.42,0);
                soulTendril(m,p,q,.09+height*.038,alpha*.67,age+i);
                // Sparse fragments torn loose by the sweep; never large
                // uniform spikes. Color remains dark obsidian.
                Vec3 sh=p.add(0,height*.12,0);m.gem(rt(I,sh.x,sh.y,sh.z,.32+i*.6,i*.8,age*.07),v(0,0,0),.14+height*.028,.25+height*.055,.13+height*.021,voidShade.alpha(alpha*.84));
            }
        }
    }
    /** Monumental split obsidian gateway: two jagged pillars with a tall
     * pointed arch and a recessed space between them. The portal is a
     * cavity, never a solid doughnut or circular disc. Interior light leaks
     * through an independently rendered soft volume well behind the rim. */
    static void rift(Mesh m,Vec3 base,Vec3 d,double radius,double height,double open,double alpha,double age,int seed){
        if(open<.035||alpha<.02)return;
        Vec3 across=rotate(d,90);double rx=radius*open,depth=.72+radius*.18;
        if(m.cloud){
            // A deep dark corridor; stacked microbillows drift inside and
            // a few wisps spill through the opening onto the floor.
            int n=m.detail?15:9;
            for(int i=0;i<n;i++){
                double z=(age*.009+rand(seed+1,i))%1,yy=.09+.78*rand(seed+9,i);
                Vec3 p=base.add(across.scale((rand(i,seed)-.5)*rx*1.27*Math.sin(PI*yy))).add(d.scale(-depth*(1.3+z*1.6))).add(0,height*yy,0);
                int color=i%4==0?0x61947c:i%3==0?0x885b87:0x201728;
                m.puff(p,rx*(.55+.18*rand(seed,i)),height*(.14+.08*rand(i,4)),color,alpha*(i%4==0?.50:.56),i*.72+age*.011);
            }
            for(int j=0;j<4;j++){double t=(age*.025+rand(seed+7,j))%1;Vec3 p=base.add(across.scale((rand(j,seed+9)-.5)*rx*1.40)).add(d.scale(t*rx*.72)).add(0,.20+t*.85,0);
                m.puff(p,rx*.58+1.1*t,.43+.31*t,0x579177,alpha*.39*(1-.65*t),j*.19);}
            return;
        }
        Paint blackStone=new Paint(IRON,0x292238,248,true),wornStone=new Paint(IRON,0x635167,240,true),
                deepStone=new Paint(VOID,0x29213b,241,true),redFault=new Paint(WHITE,0xca3562,224,true),
                coldEdge=new Paint(WHITE,0x83ffd0,235,true);
        int rows=m.detail?15:10;
        Vec3[][] inner=new Vec3[2][rows+1],outer=new Vec3[2][rows+1];
        for(int side=0;side<2;side++){
            double sign=side==0?-1:1;
            for(int j=0;j<=rows;j++){
                double t=j/(double)rows,curve=Math.pow(Math.sin(PI*t),.53),ir=rand(seed+side*19,j)-.5;
                // Leaning cracked pillars, top arches towards a single sharp
                // point; opening remains tall with unequal fracture facets.
                double x=(rx*(.13+.87*curve)+rx*.12*ir)*sign;
                if(j==rows)x=sign*rx*.08;if(j==0)x=sign*rx*.48;
                double y=t*height,z=.18*Math.sin(t*5.1+seed)+.08*ir;
                inner[side][j]=base.add(across.scale(x)).add(d.scale(z)).add(0,y,0);
                double thick=.26+rx*(.14+.075*rand(seed+9,j));
                outer[side][j]=inner[side][j].add(across.scale(sign*thick)).add(d.scale(.09+.12*ir)).add(0,(j==rows?.22:0),0);
            }
            for(int j=0;j<rows;j++){
                Vec3 A=inner[side][j],B=inner[side][j+1],C=outer[side][j+1],D=outer[side][j];
                Vec3 E=C.add(d.scale(-depth)),F=D.add(d.scale(-depth)),backA=A.add(d.scale(-depth)),backB=B.add(d.scale(-depth));
                // Broad obsidian faces + visible back bevel facing sideways.
                m.quad(I,A,B,C,D,wornStone.alpha(alpha*.98),true);
                m.quad(I,D,C,E,F,blackStone.alpha(alpha*.97),true);
                m.quad(I,A,backA,backB,B,deepStone.alpha(alpha*.94),true);
                m.quad(I,backA,F,E,backB,blackStone.alpha(alpha*.94),true);
                // Fractured individual rock segments with split border
                // channels; low polygon count yet genuinely extruded depth.
                if(j%2==0){Vec3 p=D.lerp(C,.54).add(across.scale(sign*(.14+rx*.07))).add(d.scale(.06)),r=p.add(0,.23+height*.035,0);
                    m.quad(I,D,p,r,C,blackStone.alpha(alpha*.88),true);
                    m.quad(I,D,F,p.add(d.scale(-depth*.72)),p,wornStone.alpha(alpha*.94),true);}
                m.shaft(I,A.add(d.scale(.025)),B.add(d.scale(.025)),.047+rx*.016,.040+rx*.013,coldEdge.alpha(alpha*(.72+.25*Math.sin(age*.13+j+side))),5);
                spectralSegment(m,A.add(d.scale(.045)),B.add(d.scale(.045)),.055+rx*.016,alpha*(.78+.20*Math.sin(age*.13+j+side)),false);
                if(j%2==0)spectralSegment(m,backA.add(d.scale(-.13)),backB.add(d.scale(-.13)),.027+rx*.009,alpha*.68,true);
                if(j%3==1){Vec3 mid=A.lerp(B,.45).add(across.scale(sign*.13)),far=C.lerp(D,.40);
                    Vec3 kink=mid.lerp(far,.56).add(0,.09,0);
                    m.line(I,new Vec3[]{mid,kink,far,far.add(d.scale(-depth*.72))},.024+rx*.009,redFault.alpha(alpha*.92));
                    spectralSegment(m,mid,kink,.024+rx*.008,alpha*.74,true);spectralSegment(m,kink,far,.021+rx*.007,alpha*.70,true);}
                if(j%4==0&&j>0){Vec3 from=outer[side][j],to=from.add(across.scale(sign*(.18+rx*.15))).add(0,.20+height*.06,0).add(d.scale(-.2));
                    m.shaft(I,from,to,.14+rx*.045,.006,blackStone.alpha(alpha),5);}
            }
        }
        // Recessed draped darkness. It is far behind the opening and
        // translucent towards its center; no opaque face at the gateway.
        Vec3 shadow=base.add(d.scale(-depth*2.6)).add(0,height*.50,0);
        for(int j=1;j<rows-1;j++){
            Vec3 L=inner[0][j].add(d.scale(-depth*1.55)),R=inner[1][j].add(d.scale(-depth*1.55)),Ln=inner[0][j+1].add(d.scale(-depth*1.55)),Rn=inner[1][j+1].add(d.scale(-depth*1.55));
            m.quad(I,L,R,Rn,Ln,VOID_DARK.alpha(alpha*.67),true);
            if(j%3==0){Vec3 p=L.lerp(R,.25+rand(seed,j)*.45).add(d.scale(-.22));Vec3 q=p.add(0,height*.18,0).add(across.scale(rx*.12*(rand(j,seed)-.5)));
                m.shaft(I,p,q,.025,.005,EMERALD.alpha(alpha*.81),4);spectralSegment(m,p,q,.034,alpha*.72,false);}
        }
        // Broken pointed lintel and threshold, visually distinct from
        // cosmic rifts and clock rings.
        Vec3 top=base.add(0,height*1.07,0),left=outer[0][rows-2],right=outer[1][rows-2];
        m.shaft(I,left,top,.18+rx*.04,.045,blackStone.alpha(alpha),6);m.shaft(I,right,top,.18+rx*.04,.045,blackStone.alpha(alpha),6);
        m.shaft(I,left.add(d.scale(.04)),top.add(d.scale(.05)),.025,.008,redFault.alpha(alpha*.94),5);
        m.shaft(I,right.add(d.scale(.04)),top.add(d.scale(.05)),.025,.008,coldEdge.alpha(alpha*.92),5);
        spectralSegment(m,right.add(d.scale(.04)),top.add(d.scale(.05)),.043,alpha*.87,false);
        spectralSegment(m,left.add(d.scale(.04)),top.add(d.scale(.05)),.034,alpha*.72,true);
        for(int i=0;i<4;i++){double t=(age*.033+i*.23)%1,side=i%2==0?1:-1;
            Vec3 p=base.add(across.scale(side*rx*(.22+.39*Math.sin(t*PI)))).add(0,height*(.12+.65*t),0).add(d.scale(-.14-depth*.10));
            Vec3 q=p.add(across.scale(side*rx*.22)).add(d.scale(.95*t+.25)).add(0,.32+.25*t,0);
            soulTendril(m,p,q,.13+rx*.045,alpha*(1-.5*t),age+i*3);}
    }
    static void soulClaw(Mesh m,Vec3 at,Vec3 d,double height,double fade,double age,int seed){
        if(fade<.025||height<.2)return;Vec3 axis=rotate(d,12*Math.sin(seed)),side=rotate(axis,90);
        Vec3 wrist=at.add(0,height*.34,0),palm=wrist.add(axis.scale(.12*height)).add(0,height*.34,0);
        m.shaft(I,at,wrist,height*.17,height*.125,DARK.alpha(fade*.91),8);
        m.shaft(I,wrist,palm,height*.13,height*.19,EMERALD.alpha(fade*.84),8);
        for(int k=0;k<4;k++){Vec3 start=palm.add(side.scale((k-1.5)*height*.10)),knuckle=start.add(0,height*(.26+.04*Math.sin(k)),0).add(axis.scale(.07*height)),tip=knuckle.add(axis.scale(.14*height)).add(0,-.11*height,0);
            m.shaft(I,start,knuckle,height*.047,height*.045,SOUL.alpha(fade*.93),6);m.shaft(I,knuckle,tip,height*.045,.004,SOUL.alpha(fade*.88),6);}
        Vec3 thumb=palm.add(side.scale(height*.19)).add(0,height*.13,0);m.shaft(I,wrist,thumb,height*.062,height*.041,EMERALD.alpha(fade*.92),7);m.shaft(I,thumb,thumb.add(axis.scale(.16*height)).add(0,.12*height,0),height*.042,.002,SOUL.alpha(fade*.94),6);
    }
    static void chain(Mesh m,Vec3 from,Vec3 to,double age,double alpha){
        if(m.cloud)return;
        double distance=from.distanceTo(to);if(distance<.06||alpha<.02)return;
        int count=Math.min(m.detail?31:21,Math.max(4,(int)(distance*2.12)));
        Vec3 axis=to.subtract(from).normalize(),side=axis.cross(UP).normalize();if(side.lengthSqr()<.01)side=v(1,0,0);
        Vec3 normal=axis.cross(side);
        Paint iron=new Paint(IRON,0x786b7d,252,true),mint=new Paint(WHITE,0xa4ffca,242,true),
            lilac=new Paint(WHITE,0xc5a7db,238,true);
        for(int j=0;j<count;j++){
            double t=(j+.5)/count;Vec3 c=from.lerp(to,t).add(0,-.73*Math.sin(t*PI)+.12*Math.sin(t*9-age*.2),0);
            // Each alternating oval remains visible at arena scale: larger
            // dark forged link with a distinct bright mint or lilac edge.
            Vec3 s=j%2==0?side:normal;int segments=m.detail?10:8;
            double wide=.198+.022*Math.sin(age*.07+j),len=distance/count*.76;
            boolean violet=j%5==0;double pulse=.82+.18*Math.sin(age*.22-j*.77);
            for(int k=0;k<segments;k++){
                double a=k*TAU/segments,b=(k+1)*TAU/segments;Vec3 p=c.add(axis.scale(len*Math.cos(a))).add(s.scale(wide*Math.sin(a))),q=c.add(axis.scale(len*Math.cos(b))).add(s.scale(wide*Math.sin(b)));
                m.shaft(I,p,q,.075,.069,iron.alpha(alpha*.98),7);
                Vec3 off=s.scale(.023*Math.sin((a+b)*.5));m.shaft(I,p.add(off),q.add(off),.028,.025,(violet?lilac:mint).alpha(alpha*.90),5);
                spectralSegment(m,p.add(off),q.add(off),.038,alpha*pulse,violet);
            }
        }
    }
    static void soulPillar(Mesh m,Vec3 p,double width,double height,double alpha,double age,int k){
        if(alpha<.02)return;
        // Low fractured iron/obsidian anchor with drifting cold soul flame;
        // no opaque green pointed cone.
        double h=height*(.52+.10*Math.sin(age*.08+k));
        if(m.cloud){
            for(int j=0;j<4;j++){double t=(age*.038+rand(k,j))%1;Vec3 q=radial(p,v(0,0,1),j*90+age*1.2,width*(.25+.35*t)).add(0,.16+t*h,0);
                m.puff(q,width*(.70+.42*t),h*.19,0x61a17c,alpha*(.54-.29*t),t*2.8+k);}
            m.puff(p.add(0,.20,0),width*2.3,width*.55,0x436c55,alpha*.52,k);return;
        }
        Paint iron=new Paint(IRON,0x3d3048,246,true);
        for(int j=0;j<5;j++){Vec3 a=radial(p,v(0,0,1),j*72+k*11,width*.68).add(0,.07,0),b=a.add(0,width*(.31+.24*rand(k,j)),0);
            m.shaft(I,a,b,width*.28,width*.12,iron.alpha(alpha*.94),6);}
        for(int j=0;j<3;j++){double t=j*2.094+age*.11;Vec3 a=p.add(Math.sin(t)*width*.48,.16,Math.cos(t)*width*.48),b=p.add(Math.sin(t+.9)*width*.5,h*(.68+.19*rand(k,j)),Math.cos(t+.9)*width*.54);
            soulTendril(m,a,b,width*.22,alpha*.93,age+j*2);}
    }
    static void river(Mesh m,Vec3 p,Vec3 axis,double half,double width,double height,double alpha,double age,int seed){
        if(alpha<.025)return;
        Vec3 side=rotate(axis,90);
        // Five physically separated river lanes use exactly their gameplay
        // widths, but are flowing layered bodies, not uniform zigzag walls.
        if(m.cloud){
            for(int j=0;j<8;j++){
                double phase=(j+((age*.035)%1))/8.;Vec3 q=p.add(axis.scale(-half+2*half*phase)).add(0,.18+height*.16,0);
                m.puff(q,width*.78+1.0,height*.28+.28,0x65436b,alpha*.45,j*.44+age*.03);
                if(j%2==0)m.puff(q.add(0,height*.34,0),width*.56,height*.27,0x589780,alpha*.35,j*.65);
            }return;
        }
        Paint deep=new Paint(IRON,0x3e233b,245,true),shade=new Paint(PURPLE,0x694261,220,true),
            surface=new Paint(PURPLE,0xa25b8e,192,true),soul=new Paint(WHITE,0x92f7c6,240,true),lilac=new Paint(WHITE,0xcbabd8,224,true);
        int n=m.detail?34:22;
        double[] spread={-1,-.78,-.42,0,.42,.78,1},rise={.02,.08,.27,.36,.27,.08,.02};
        for(int i=0;i<n;i++){
            double t=i/(double)n,u=(i+1)/(double)n,x=-half+2*half*t,z=-half+2*half*u;
            // rolling, low pressure swell running lengthwise; curved cross
            // section shoulders and receding dark center are visible.
            double pa=.50+.50*Math.sin(x*.56-age*.33+seed),pb=.50+.50*Math.sin(z*.56-age*.33+seed);
            double ha=height*(.55+.35*pa),hb=height*(.55+.35*pb);
            Vec3 A0=p.add(axis.scale(x)),B0=p.add(axis.scale(z));
            for(int j=0;j<spread.length-1;j++){
                Vec3 A=A0.add(side.scale(width*spread[j])).add(0,.09+ha*rise[j],0),
                     B=B0.add(side.scale(width*spread[j])).add(0,.09+hb*rise[j],0),
                     C=B0.add(side.scale(width*spread[j+1])).add(0,.09+hb*rise[j+1],0),
                     D=A0.add(side.scale(width*spread[j+1])).add(0,.09+ha*rise[j+1],0);
                Paint mat=j==0||j==5?deep:j==1||j==4?shade:surface;
                m.quad(I,A,B,C,D,mat.alpha(alpha*(.72+.18*pa)),true);
                // Intermittent spectral pressure on both banks, leaving the
                // dark moving current in the center. No solid neon sheet.
                if(j==0||j==4){
                    double pulse=.60+.40*Math.sin(x*.61-age*.46+j+seed*1.7);
                    if(pulse>.29){Vec3 q=A.lerp(D,.7),r=B.lerp(C,.7);
                        m.shaft(I,q,r,.055,.037,soul.alpha(alpha*pulse),5);
                        spectralSegment(m,q,r,.070,alpha*pulse*.92,false);}
                }
                if(j==2&&i%4==0){
                    Vec3 q=A.lerp(D,.51),r=B.lerp(C,.51);
                    m.shaft(I,q,r,.028,.023,lilac.alpha(alpha*.73),4);
                    spectralSegment(m,q,r,.035,alpha*.70,true);
                }
            }
            // Separate soul waves and wisps rise from the river in staggered
            // clusters. Each occupies its real lane width, never bridging a
            // safe gap, and dissipates before the next directional beat.
            if(i%(m.detail?5:6)==0){
                double j=(i+seed)*.97+age*.15,offset=Math.sin(j)*width*.50;
                Vec3 q=A0.add(side.scale(offset)).add(0,.18+ha*.18,0);
                Vec3 high=q.add(axis.scale(.75+.25*Math.sin(j))).add(side.scale(.16*Math.cos(j))).add(0,height*(.40+.23*Math.sin(j)*Math.sin(j)),0);
                soulTendril(m,q,high,.21+height*.035,alpha*.88,age+i+seed);
                Vec3 q2=q.add(side.scale(width*.15)),r=q2.add(axis.scale(.65)).add(0,height*.25,0);
                soulTendril(m,q2,r,.12+height*.026,alpha*.72,age+i+seed+7);
            }
        }
    }
}
