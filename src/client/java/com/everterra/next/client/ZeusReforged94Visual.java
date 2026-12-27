package com.everterra.next.client;

import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;

/** Native three-dimensional Zeus VFX. Layered beveled meshes rather than
 * vanilla particles or single flat circles. Every strike shares its
 * authoritative position, lifetime and length with the server. */
public final class ZeusReforged94Visual {
    private static final double TAU=Math.PI*2;
    private static final Vec3 UP=new Vec3(0,1,0),Z=new Vec3(0,0,1);
    private static final int WHITE=0xffffdc,GOLD=0xffd20d,BRONZE=0xa46122,PALE=0xffee75,AMBER=0xff9d0b,DEEP=0x35291d,ASH=0x51483a,CHARCOAL=0x24211e;
    private static final long[] COUNTS=new long[20];
    private ZeusReforged94Visual(){}
    public static long frames(int style){return style>=40&&style<60?COUNTS[style-40]:0;}
    private static double clamp(double x){return Math.max(0,Math.min(1,x));}
    private static double ease(double x){x=clamp(x);return x*x*(3-2*x);}
    private static double hash(int a,int b){double x=Math.sin(a*73.13+b*19.17+2.41)*43758.5453;return x-Math.floor(x);}
    private static float fade(double f,float a){return a*(float)(ease(f/.065)*(1-ease((f-.84)/.16)));}
    private static int mix(int a,int b,double t){t=clamp(t);return ((int)(((a>>16)&255)+(((b>>16)&255)-((a>>16)&255))*t)<<16)|((int)(((a>>8)&255)+(((b>>8)&255)-((a>>8)&255))*t)<<8)|(int)((a&255)+((b&255)-(a&255))*t);}
    private record Axes(Vec3 u,Vec3 v,Vec3 n){}
    private static Axes axes(Vec3 d){Vec3 n=d.normalize();if(n.lengthSqr()<1e-8)n=UP;Vec3 u=n.cross(Math.abs(n.y)>.95?Z:UP).normalize();return new Axes(u,n.cross(u).normalize(),n);}
    private static Vec3 radial(Vec3 c,double r,double a,double y){return c.add(Math.cos(a)*r,y,Math.sin(a)*r);}
    private static void vert(Matrix4fc m,VertexConsumer v,Vec3 p,int col,float alpha){v.addVertex(m,(float)p.x,(float)p.y,(float)p.z).setColor(((col>>16)&255)/255f,((col>>8)&255)/255f,(col&255)/255f,(float)clamp(alpha));}
    private static void quad(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int color,float alpha){vert(m,v,a,color,alpha);vert(m,v,b,color,alpha);vert(m,v,c,color,alpha);vert(m,v,d,color,alpha);}
    private static void tri(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,Vec3 c,int color,float alpha){quad(m,v,a,b,c,c,color,alpha);}
    /** Real tapered tube, six-sided cross section, directional shading. */
    private static void tube(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double r1,double r2,int color,float alpha){
        Vec3 d=b.subtract(a);if(d.lengthSqr()<.000002||r1<.002||alpha<.007)return;Axes q=axes(d);
        int n=6;
        for(int k=0;k<n;k++){double x=k*TAU/n,y=(k+1)*TAU/n;
            Vec3 s=q.u.scale(Math.cos(x)).add(q.v.scale(Math.sin(x))),t=q.u.scale(Math.cos(y)).add(q.v.scale(Math.sin(y)));
            int col=mix(color,DEEP,.08+.27*(.5+.5*Math.sin(x)));
            quad(m,v,a.add(s.scale(r1)),a.add(t.scale(r1)),b.add(t.scale(r2)),b.add(s.scale(r2)),col,alpha);
        }
    }
    private static void glow(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double r,int edge,float alpha){
        tube(m,v,a,b,r*2.75,r*2.3,edge,alpha*.14f);
        tube(m,v,a,b,r*1.45,r*1.28,edge,alpha*.48f);
        tube(m,v,a,b,r*.72,r*.61,WHITE,alpha);
    }
    private static void gem(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 axis,double r,double h,double spin,int color,float alpha){
        Axes q=axes(axis);Vec3 top=c.add(q.n.scale(h)),bot=c.subtract(q.n.scale(h));
        for(int k=0;k<6;k++){double a=spin+k*TAU/6,b=spin+(k+1)*TAU/6;
            Vec3 x=c.add(q.u.scale(Math.cos(a)*r)).add(q.v.scale(Math.sin(a)*r)),y=c.add(q.u.scale(Math.cos(b)*r)).add(q.v.scale(Math.sin(b)*r));
            tri(m,v,top,x,y,mix(color,WHITE,.08+.36*(k%3)/2.),alpha);tri(m,v,bot,y,x,mix(color,DEEP,.18+.20*(k%3)),alpha);
        }
    }
    private static Vec3 boltPoint(Vec3 a,Vec3 b,Axes q,int i,int n,double amplitude,double age,int seed){
        double f=i/(double)n,env=Math.sin(Math.PI*f);
        double x=(hash(seed+i*17,3)-.5)*2+.20*Math.sin(age*.85+i*1.6);
        double y=(hash(seed+i*17,9)-.5)*2+.20*Math.cos(age*.77+i*2.2);
        return a.lerp(b,f).add(q.u.scale(x*amplitude*env)).add(q.v.scale(y*amplitude*env));
    }
    private static void lightning(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double width,double age,int seed,int color,float alpha,boolean branches){
        double len=a.distanceTo(b);if(len<.05)return;Axes q=axes(b.subtract(a));int n=Math.clamp((int)(len*.72)+5,6,23);double amp=Math.min(.92,.18+len*.037);
        Vec3 last=a;
        for(int i=1;i<=n;i++){
            Vec3 now=boltPoint(a,b,q,i,n,amp,age,seed);
            double r=width*(.82+.27*hash(i,seed))*(1-.32*i/(double)n);
            glow(m,v,last,now,r,color,alpha);
            if(branches&&i>1&&i<n&&i%3==1){
                double s=hash(seed,i)*TAU;Vec3 axis=q.u.scale(Math.cos(s)).add(q.v.scale(Math.sin(s)));
                Vec3 end=now.add(axis.scale(Math.min(2.8,len*.18)*( .45+.55*hash(i,seed+2)))).add(q.n.scale(.8+1.2*hash(i,seed+7)));
                Vec3 z=now.lerp(end,.49).add(q.u.scale((hash(i+90,seed)-.5)*.40));
                glow(m,v,now,z,r*.43,color,alpha*.72f);glow(m,v,z,end,r*.27,color,alpha*.52f);
                if(i%2==1){Vec3 twig=z.add(q.v.scale(.40+.75*hash(i,seed+8))).add(q.n.scale(.6));glow(m,v,z,twig,r*.16,AMBER,alpha*.38f);}
            }
            last=now;
        }
    }
    // Greek thunder marks are angular, opposing corners, never a magic circle.
    private static void mark(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double age,double f,float alpha){
        float vis=alpha*(float)(.35+.65*ease(f));double rr=r*(.82+.18*ease(f));
        for(int k=0;k<4;k++){
            double angle=k*Math.PI/2+.7854;Vec3 u=new Vec3(Math.cos(angle),0,Math.sin(angle)),w=new Vec3(-u.z,0,u.x);
            Vec3 a=c.add(u.scale(rr*.84)).add(0,.075,0),b=a.add(w.scale(-rr*.30)),d=a.add(w.scale(rr*.30));
            Vec3 aa=b.subtract(u.scale(rr*.25)),dd=d.subtract(u.scale(rr*.25));
            tube(m,v,aa,b,.036,.036,BRONZE,vis);tube(m,v,b,a,.035,.035,PALE,vis);tube(m,v,a,d,.035,.035,PALE,vis);tube(m,v,d,dd,.036,.036,BRONZE,vis);
            Vec3 q=a.subtract(u.scale(rr*.40)),end=q.add(w.scale(.18)).subtract(u.scale(rr*.20));
            glow(m,v,a,q,.045,GOLD,vis*.8f);glow(m,v,q,end,.029,AMBER,vis);
        }
        Vec3 a=c.add(-.24,.1,-.50),b=c.add(.2,.1,-.08),d=c.add(-.1,.1,.08),e=c.add(.25,.1,.57);
        glow(m,v,a,b,.055,GOLD,vis);glow(m,v,b,d,.055,GOLD,vis);glow(m,v,d,e,.045,GOLD,vis);
    }
    private static void embers(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double f,double age,float alpha,int quantity,double rise){
        for(int i=0;i<quantity;i++){
            double angle=i*2.399963+hash(i,9)*.6,rad=r*(.18+.80*hash(i,5))*ease(f*2);
            double y=.1+rise*hash(i,6)*(Math.sin(Math.PI*clamp(f))+.16);
            Vec3 a=radial(c,rad,angle,y),b=a.add(Math.cos(angle)*(.09+.22*hash(i,8)),.05+.28*hash(i,4),Math.sin(angle)*(.1+.24*hash(i,5)));
            glow(m,v,a,b,.017+.029*hash(i,13),i%3==0?AMBER:GOLD,alpha*(float)((1-ease((f-.6)/.4))*(.48+.5*hash(i,18))));
        }
    }
    // Radial branching conductive scars: fixed near terrain, not a moving wave ring.
    private static void fracture(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double f,double age,int seed,float alpha,int count,boolean charred){
        double travel=ease(f/.32);float vis=alpha*(float)((1-ease((f-.48)/.52))*(.65+.35*Math.sin(age*2)*Math.sin(age*2)));
        for(int k=0;k<count;k++){
            double theta=k*TAU/count+hash(seed,k)*.55,len=r*(.45+.55*hash(seed+1,k))*travel;
            Vec3 prev=c.add(0,.07,0);
            int n=Math.max(3,(int)(len*.75)+3);
            for(int j=1;j<=n;j++){
                double a=theta+(hash(seed+k*13,j)-.5)*.38;
                Vec3 p=radial(c,len*j/n,a,.065+Math.sin(j*1.73)*.04);
                if(charred)tube(m,v,prev,p,.10+.18*(1-j/(double)n),.07,CHARCOAL,vis*.92f);
                glow(m,v,prev,p,.038+.065*(1-j/(double)n),GOLD,vis);
                if(j%2==1){
                    Vec3 q=radial(c,len*(j+.30)/n,a+(hash(k,j)>.5?.42:-.42),.08+hash(seed,j)*.2);
                    glow(m,v,p,q,.026,AMBER,vis*.73f);
                    if(j%3==1){Vec3 tip=q.add(Math.cos(a)*.28,.38+hash(j,k)*.65,Math.sin(a)*.28);glow(m,v,q,tip,.024,GOLD,vis*.7f);}
                }
                prev=p;
            }
        }
    }
    private static void heavyStrike(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double r,double age,double f,int seed,float alpha,boolean storm){
        float vis=alpha*(float)(1-ease((f-.27)/.73));
        lightning(m,v,a,b,(storm?.18:.26)+r*.004,age,seed,GOLD,vis,true);
        // Separate leaders converge at the exact same ground impact.
        for(int k=0;k<(storm?2:3);k++){
            double ang=k*TAU/3+hash(seed,k)*.9;
            Vec3 head=a.lerp(b,.12+.10*k).add(Math.cos(ang)*(.9+k*.43),0,Math.sin(ang)*(.9+k*.43));
            Vec3 end=a.lerp(b,.54+.10*k);
            lightning(m,v,head,end,.085+k*.012,age,seed+31*k,AMBER,vis*.67f,true);
        }
    }
    // Thunderstep has a humanoid branching silhouette, then a low linear
    // electrical wake. The player remains the actual teleported entity.
    private static void electricBody(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,double r,double age,double f,int seed,float alpha,boolean arrive){
        Vec3 front=new Vec3(d.x,0,d.z).normalize();if(front.lengthSqr()<.001)front=Z;
        Vec3 side=new Vec3(front.z,0,-front.x);float a=alpha*(float)(arrive?(1-ease(f)):ease(f/.38));
        Vec3 hips=c.add(0,.72,0),chest=c.add(0,1.34,0),head=c.add(0,1.77,0);
        lightning(m,v,hips,head,.085,age,seed,GOLD,a,true);
        for(int k=-1;k<=1;k+=2){
            Vec3 shoulder=chest.add(side.scale(k*.36)),hand=shoulder.add(side.scale(k*.27)).add(front.scale(.16)).add(0,-.37,0);
            Vec3 foot=hips.add(side.scale(k*.23)).add(front.scale(k*.13)).add(0,-.69,0);
            lightning(m,v,shoulder,hand,.055,age,seed+k*17,AMBER,a,true);
            lightning(m,v,hips,foot,.049,age,seed+k*33,GOLD,a,true);
            Vec3 out=radial(c,r*(.7+.25*f),k*1.1+age*.12,.16);
            lightning(m,v,foot,out,.045,age,seed+k*49,GOLD,a*.85f,true);
        }
    }
    // Thick five-segment arrowhead/sawtooth bolt, not an orb or circular sigil.
    private static void thunderRelic(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 direction,double size,double age,int index,float alpha){
        Vec3 horizontal=new Vec3(direction.x,0,direction.z).normalize();if(horizontal.lengthSqr()<.001)horizontal=Z;
        Vec3 right=new Vec3(horizontal.z,0,-horizontal.x);
        double[][] shape={{-.17,.78},{.42,.59},{-.10,.02},{.24,.02},{-.36,-.79}};
        Vec3 prev=null;
        for(int k=0;k<shape.length;k++){
            Vec3 p=c.add(right.scale(shape[k][0]*size)).add(0,shape[k][1]*size,0);
            if(prev!=null){
                double w=(k==4?.125:.21)*size;
                tube(m,v,prev,p,w,k==4?.012:w*.88,BRONZE,alpha);
                tube(m,v,prev,p,w*.74,k==4?.01:w*.68,GOLD,alpha);
                glow(m,v,prev,p,w*.35,GOLD,alpha);
            }
            prev=p;
        }
        Vec3 head=c.add(0,size*.62,0),base=c.add(0,-size*.65,0);
        lightning(m,v,head.add(horizontal.scale(.38*size)),base.add(horizontal.scale(-.18*size)),.035*size,age,index*67+31,AMBER,alpha*.8f,false);
    }
    private static Vec3 eaglePoint(Vec3 c,Vec3 forward,Vec3 side,double width,double length,double lift,double scale){
        return c.add(side.scale(width*scale)).add(forward.scale(length*scale)).add(0,lift*scale,0);
    }
    /** Living lightning eagles embody the sovereign sky, not solid metal
     * bolts, crystals or orbiting magic circles. Swept wings are a lattice
     * of individual tapered electrical feathers and a translucent membrane.
     * Wing beat derives from the absolute orbit angle so refreshes remain smooth. */
    private static void thunderEagle(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 forward,double size,double phase,int index,float alpha){
        Vec3 side=new Vec3(forward.z,0,-forward.x);
        double beat=Math.sin(phase),fold=.08+.15*Math.cos(phase);
        double roll=.07*Math.cos(phase*.5);
        Vec3 tail=eaglePoint(c,forward,side,0,-.68,-.05,size);
        Vec3 breast=eaglePoint(c,forward,side,0,.22,.08,size);
        Vec3 neck=eaglePoint(c,forward,side,0,.46,.20,size);
        Vec3 head=eaglePoint(c,forward,side,0,.60,.18,size);
        Vec3 beak=eaglePoint(c,forward,side,0,.78,.10,size);
        glow(m,v,tail,breast,.062*size,GOLD,alpha);
        glow(m,v,breast,neck,.067*size,GOLD,alpha);
        glow(m,v,neck,head,.038*size,PALE,alpha);
        tube(m,v,head,beak,.047*size,.009*size,WHITE,alpha);
        // Thin, lifted breast arc gives a recognizable bird silhouette without
        // a solid orb at the centre.
        for(int sign:new int[]{-1,1}){
            Vec3 p=eaglePoint(c,forward,side,.10*sign,-.18,.025,size);
            Vec3 q=eaglePoint(c,forward,side,.15*sign,.12,.035,size);
            glow(m,v,tail,p,.025*size,AMBER,alpha*.75f);
            glow(m,v,p,q,.028*size,GOLD,alpha*.90f);
            glow(m,v,q,neck,.025*size,PALE,alpha*.90f);
        }
        for(int sign:new int[]{-1,1}){
            double wingBeat=beat*.44+sign*roll;
            Vec3 shoulder=eaglePoint(c,forward,side,sign*.13,.12,0,size);
            Vec3 elbow=eaglePoint(c,forward,side,sign*(.65-fold*.40),.30,.10+wingBeat*.50,size);
            Vec3 tip=eaglePoint(c,forward,side,sign*(1.33-fold),-.22,.08+wingBeat,size);
            Vec3 inner=eaglePoint(c,forward,side,sign*.24,-.45,-.08+wingBeat*.12,size);
            Vec3 outer=eaglePoint(c,forward,side,sign*.94,-.77,.04+wingBeat*.78,size);
            // Airy, tapered wing surfaces; the actual silhouette is carried
            // by bright feather veins, never six-sided bulky blocks.
            tri(m,v,shoulder,elbow,inner,AMBER,alpha*.11f);
            quad(m,v,elbow,tip,outer,inner,GOLD,alpha*.15f);
            glow(m,v,shoulder,elbow,.042*size,GOLD,alpha);
            glow(m,v,elbow,tip,.032*size,PALE,alpha);
            for(int j=0;j<7;j++){
                double u=(j+.5)/7.0;
                Vec3 start=u<.45?shoulder.lerp(elbow,u/.45):elbow.lerp(tip,(u-.45)/.55);
                double width=sign*(.27+1.10*u-fold*u);
                double back=-.53-.38*Math.sin(Math.PI*u);
                Vec3 end=eaglePoint(c,forward,side,width,back,-.035+wingBeat*u,size);
                Vec3 bend=start.lerp(end,.59).add(forward.scale(.08*size)).add(0,.035*Math.sin(phase+j),0);
                glow(m,v,start,bend,(.022-.010*u)*size,GOLD,alpha*.91f);
                tube(m,v,bend,end,(.020-.009*u)*size,.003*size,PALE,alpha*.90f);
                if(j%2==0) {
                    Vec3 twig=end.add(side.scale(sign*.13*size)).subtract(forward.scale(.17*size));
                    tube(m,v,bend,twig,.009*size,.002*size,AMBER,alpha*.62f);
                }
            }
            // A single independent electric arc at each wingtip flutters as
            // the bird banks and carries the same live yellow lightning.
            Vec3 flutter=tip.add(side.scale(sign*.17*size)).subtract(forward.scale(.24*size));
            glow(m,v,tip,flutter,.017*size,GOLD,alpha*.64f);
        }
        for(int j=-1;j<=1;j++){
            Vec3 end=eaglePoint(c,forward,side,j*.21,-1.04,-.06+.04*Math.sin(phase+j),size);
            Vec3 bend=tail.lerp(end,.52).add(0,.07*Math.sin(phase+j),0);
            glow(m,v,tail,bend,.024*size,GOLD,alpha*.84f);
            tube(m,v,bend,end,.015*size,.002*size,PALE,alpha*.74f);
        }
        // Trailing sparks ride the wake; no gems or static orbit band.
        for(int j=0;j<3;j++){
            double u=hash(index,j+7);
            Vec3 a=eaglePoint(c,forward,side,(u-.5)*.44,-.80-j*.22,-.09+Math.sin(phase+j)*.10,size);
            Vec3 b=a.subtract(forward.scale(.11*size));
            tube(m,v,a,b,.012*size,.003*size,GOLD,alpha*.58f);
        }
    }
    private static void crown(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,double r,double age,double f,float alpha,boolean close,boolean formation){
        double yaw=Math.atan2(d.z,d.x),radius=r*(close?1-ease(f):formation?.80+.20*ease(f*3):1);
        for(int i=0;i<5;i++){
            double angle=yaw+i*TAU/5+age*.085;Vec3 center=radial(c,radius,angle,2.3+.45*Math.sin(angle*2));
            Vec3 forward=new Vec3(-Math.sin(angle),0,Math.cos(angle));
            thunderEagle(m,v,center,forward,.94,angle*6.3+i*.87,i,alpha*(close?(float)(1-f):1));
        }
    }
    // A dense roiling cloud bank assembled from irregular, overlapping
    // shaded billows. Each has per-vertex procedural noise and scalloped
    // lobes; lower surfaces flash internally when voltage builds.
    private static Vec3 cloudPoint(Vec3 c,double r,double h,double a,double b,double time,int seed){
        double lobe=1+.12*Math.sin(a*3+b*4+seed)+.07*Math.sin(a*7-b*3+time*.09+seed*2);
        return c.add(r*Math.cos(a)*Math.sin(b)*lobe,h*Math.cos(b)*lobe,r*Math.sin(a)*Math.sin(b)*lobe);
    }
    private static void cloudCell(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double h,double age,int seed,float alpha,double flash){
        int n=18,rows=10;
        for(int j=0;j<rows;j++){
            double b=j*Math.PI/rows,b1=(j+1)*Math.PI/rows;
            for(int i=0;i<n;i++){
                double a=i*TAU/n,a1=(i+1)*TAU/n;
                Vec3[] q={cloudPoint(c,r,h,a,b,age,seed),cloudPoint(c,r,h,a1,b,age,seed),cloudPoint(c,r,h,a1,b1,age,seed),cloudPoint(c,r,h,a,b1,age,seed)};
                for(int k=0;k<4;k++){
                    double light=clamp(.45+.36*(q[k].y-c.y)/h+.12*Math.cos(a+.7)+.13*(hash(seed+i,j)-.5));
                    int color=mix(CHARCOAL,ASH,light);
                    color=mix(color,GOLD,flash*(.18+.45*hash(seed,j))*clamp((c.y-q[k].y)/h+.2));
                    vert(m,v,q[k],color,alpha*(float)(.78+.20*light));
                }
            }
        }
    }
    private static void storm(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double age,double f,float alpha,boolean sovereign){
        double open=ease(age/(sovereign?20:18)),rr=r*(.32+.68*open),height=sovereign?15.5:11.0;
        float a=alpha*(float)(open*(1-ease((f-.91)/.09)));
        int n=sovereign?14:18;
        for(int i=0;i<n;i++){
            double angle=i*2.399963+age*.011,rad=rr*(.12+.62*hash(i,15));
            double flash=Math.pow(.5+.5*Math.sin(age*.49+i*2.4),12);
            Vec3 p=radial(c,rad,angle,height+(hash(i,3)-.5)*2.7+Math.sin(i+age*.08)*.32);
            cloudCell(m,v,p,rr*(.19+.12*hash(i,5)),2.1+1.15*hash(i,7),age,i*11,a*.90f,flash);
            if(i%3==0){
                Vec3 q=radial(c,rr*.72,angle+.7,height-1.3);
                lightning(m,v,p.add(0,-1.6,0),q,.080,age,i*19,GOLD,a*(float)(.24+.61*flash),true);
            }
        }
    }
    // The high Zeus judgment is a thunderhead with Greek royal buttresses
    // along its axis, not another magical mechanism or orbital ring.
    private static void judgmentSky(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double age,double f,float alpha){
        storm(m,v,c,r,age,f,alpha,true);
        float a=alpha*(float)(ease(age/15)*(1-ease((f-.91)/.09)));
        double open=ease(age/22);
        for(int k=0;k<4;k++){
            double angle=k*TAU/4+.785;Vec3 axis=new Vec3(Math.cos(angle),0,Math.sin(angle)),side=new Vec3(-axis.z,0,axis.x);
            Vec3 top=c.add(axis.scale(r*.69*open)).add(0,16,0),base=top.add(0,-3,0),inner=base.subtract(axis.scale(r*.22));
            tube(m,v,top.add(side.scale(1.5)),top.subtract(side.scale(1.5)),.18,.18,BRONZE,a);
            tube(m,v,top,base,.25,.36,GOLD,a);tube(m,v,base,inner,.24,.10,GOLD,a);
            glow(m,v,top,inner,.11,PALE,a);
        }
    }
    private static void spear(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,double h,double f,double age,float alpha){
        // Entire monolithic sawtooth spear travels down to impact point.
        double drop=ease(f),len=Math.max(4,Math.min(14,h*.54));
        Vec3 tip=c.add(d.scale(h*drop)),center=tip.subtract(d.scale(len*.46));
        thunderRelic(m,v,center,new Vec3(1,0,1),len*.64,age,91,alpha);
        // Leaders from the divine spear spread into the surrounding clouds.
        for(int k=0;k<5;k++){
            double a=k*TAU/5;Vec3 start=center.add(Math.cos(a)*len*.32,len*.37,Math.sin(a)*len*.32);
            lightning(m,v,start,tip,.12,age,44+k,GOLD,alpha*.72f,true);
        }
    }
    private static void lingering(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double age,double f,int seed,float alpha){
        fracture(m,v,c,r,.37+.12*Math.sin(age*.09),age,seed,alpha*.74f,10,true);
        for(int k=0;k<8;k++){
            double a=k*TAU/8+hash(seed,k),rad=r*(.25+.55*hash(k,seed));
            Vec3 p=radial(c,rad,a,.12),q=p.add(Math.cos(a)*.35,.75+1.8*hash(k,6),Math.sin(a)*.35);
            float vis=alpha*(float)(.18+.73*Math.pow(.5+.5*Math.sin(age*.31+k*2.8),6));
            lightning(m,v,p,q,.055,age,seed+k*7,GOLD,vis,true);
        }
        embers(m,v,c,r,(age%22)/22.,age,alpha*.6f,23,1.3);
    }
    public static void draw(Matrix4fc m,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c,float alpha){
        if(p.kind()!=2||p.style()<40||p.style()>=60||age<0||age>p.duration()||alpha<.01)return;
        COUNTS[p.style()-40]++;double f=clamp(age/p.duration()),r=p.radius();float a=fade(f,alpha);
        int seed=(int)(p.center().x*17+p.center().z*39+p.center().y*13)+p.style()*79;
        switch(p.style()){
            case 40 -> mark(m,v,c,r,age,f,alpha);
            case 41,53 -> heavyStrike(m,v,c,c.add(p.direction().scale(r)),r,age,f,seed,alpha,p.style()==53);
            case 42 -> {fracture(m,v,c,r,f,age,seed,alpha,11,true);embers(m,v,c,r,f,age,alpha,35,3.4);}
            case 43 -> embers(m,v,c,r,f,age,alpha,24,1.1);
            case 44 -> electricBody(m,v,c,p.direction(),r,age,f,seed,alpha,false);
            case 45 -> {
                Vec3 end=c.add(p.direction().scale(r));
                lightning(m,v,c,end,.25,age,seed,GOLD,alpha*(float)(1-ease((f-.25)/.75)),true);
                Vec3 side=new Vec3(-p.direction().z,0,p.direction().x).normalize();
                for(int i=-1;i<=1;i+=2)lightning(m,v,c.add(side.scale(i*.5)).add(0,-.65,0),end.add(0,-.55,0),.075,age,seed+i*19,AMBER,a,true);
            }
            case 46 -> {electricBody(m,v,c,p.direction(),r*.5,age,f,seed,alpha,true);fracture(m,v,c,r,f,age,seed,alpha,6,false);}
            case 47 -> embers(m,v,c,r,f,age,alpha,19,.9);
            case 48,51 -> crown(m,v,c,p.direction(),r,age,f,alpha,p.style()==51,p.duration()==16);
            case 49 -> lightning(m,v,c,c.add(p.direction().scale(r)),.105,age,seed,GOLD,alpha*(float)(1-ease((f-.35)/.65)),true);
            case 50 -> {for(int i=0;i<4;i++){double th=i*TAU/4+age*.12;lightning(m,v,c.add(0,.45,0),radial(c,r*.72*f,th,-.35),.044,age,seed+i,GOLD,a,true);}embers(m,v,c,r,f,age,alpha,13,.7);}
            case 52 -> storm(m,v,c,r,age,f,alpha,false);
            case 54 -> {fracture(m,v,c,r,f,age,seed,alpha,7,true);embers(m,v,c,r,f,age,alpha,29,2.7);}
            case 55 -> embers(m,v,c,r,f,age,alpha,30,1.9);
            case 56 -> judgmentSky(m,v,c,r,age,f,alpha);
            case 57 -> spear(m,v,c,p.direction(),r,f,age,alpha);
            case 58 -> {
                fracture(m,v,c,r,f,age,seed,alpha,r>10?18:8,true);
                embers(m,v,c,r,f,age,alpha,r>10?56:24,r>10?5:2);
                if(r>10&&f<.48){for(int i=0;i<7;i++){double q=i*TAU/7;lightning(m,v,radial(c,r*.36,q,10*(1-f)+3),radial(c,r*.80,q,.15),.19,age,seed+i,GOLD,alpha*(float)(1-f/.48),true);}}
            }
            case 59 -> lingering(m,v,c,r,age,f,seed,alpha);
        }
    }
}