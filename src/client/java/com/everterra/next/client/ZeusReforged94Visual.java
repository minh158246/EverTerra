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
    private static final int WHITE=0xfffaf0,GOLD=0xffc348,BRONZE=0x98612a,PALE=0xffe6a4,CYAN=0x76edff,ICE=0xb5f6ff,BLUE=0x3b77ff,DEEP=0x111d53,VIOLET=0x9154ff,PURPLE=0x492083;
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
                if(i%2==1){Vec3 twig=z.add(q.v.scale(.40+.75*hash(i,seed+8))).add(q.n.scale(.6));glow(m,v,z,twig,r*.16,CYAN,alpha*.38f);}
            }
            last=now;
        }
    }
    /** Segmented toroidal 3D ring, actual cross-section and beveled edge. */
    private static void band(Matrix4fc m,VertexConsumer v,Vec3 c,double radius,double width,double height,double spin,double age,int color,float alpha,int segments,int cut){
        for(int i=0;i<segments;i++){
            if(cut>0&&i%cut==cut-1)continue;
            double a=spin+i*TAU/segments,b=spin+(i+1)*TAU/segments;
            double y0=.08*Math.sin(a*7+age*.10),y1=.08*Math.sin(b*7+age*.10);
            Vec3 i0=radial(c,radius-width,a,y0),i1=radial(c,radius-width,b,y1),o0=radial(c,radius+width,a,y0),o1=radial(c,radius+width,b,y1);
            Vec3 it0=i0.add(0,height,0),it1=i1.add(0,height,0),ot0=o0.add(0,height,0),ot1=o1.add(0,height,0);
            quad(m,v,it0,it1,ot1,ot0,mix(color,WHITE,.29),alpha);
            quad(m,v,o0,o1,ot1,ot0,mix(color,BRONZE,.48),alpha*.84f);
            quad(m,v,i1,i0,it0,it1,mix(color,DEEP,.20),alpha*.72f);
            if(i%3==0)tube(m,v,it0,it1,.014+width*.11,.014+width*.11,WHITE,alpha*.85f);
        }
    }
    private static void mark(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double age,double f,float alpha){
        double o=ease(f/.22);double R=r*(.54+.46*o);float vis=alpha*(float)(.45+.50*Math.sin(Math.PI*clamp(f)));
        band(m,v,c.add(0,.055,0),R,.10+R*.018,.12+R*.028,age*.017,age,GOLD,vis,64,8);
        band(m,v,c.add(0,.11,0),R*.73,.037+R*.009,.055, -age*.027,age,CYAN,vis*.72f,48,6);
        for(int i=0;i<8;i++){double a=i*TAU/8+age*.015;Vec3 p=radial(c,R*.91,a,.12),b=radial(c,R*.78,a,.13);
            Vec3 tang=new Vec3(-Math.sin(a),0,Math.cos(a)).scale(.23+R*.032);
            tube(m,v,p,b,.028,.018,PALE,vis);tube(m,v,b,b.add(tang),.020,.016,GOLD,vis);tube(m,v,b,b.subtract(tang),.020,.016,GOLD,vis);
            if(i%2==0){Vec3 top=radial(c,R*.92,a,.45+.55*f);tube(m,v,p,top,.035,.012,CYAN,vis*.55f);gem(m,v,top,UP,.075,.13,age*.1,GOLD,vis*.75f);}
        }
        // Contracting raised aiming prongs mark the actual impact center.
        for(int i=0;i<4;i++){double a=i*TAU/4+.3;Vec3 p=radial(c,R*(.40-.16*f),a,.16),q=radial(c,R*.15,a,.28);
            glow(m,v,p,q,.025,GOLD,vis*.70f);}
    }
    private static void sparks(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double f,double age,int color,float alpha,int quantity){
        for(int i=0;i<quantity;i++){double a=i*2.399963+hash(i,9)*.35,rad=r*(.25+.70*hash(i,5))*ease(f*1.7);double y=.12+(1.6+1.8*hash(i,7))*Math.sin(Math.PI*clamp(f*.9))*hash(i,6);
            Vec3 p=radial(c,rad,a,y),q=p.add(Math.cos(a)*(.11+.3*hash(i,2)),.12+.28*hash(i,3),Math.sin(a)*(.11+.3*hash(i,2)));
            float vAlpha=alpha*(float)((1-ease((f-.58)/.42))*(.35+.65*hash(i,18)));
            tube(m,v,p,q,.016+.028*hash(i,8),.009,color,vAlpha);
            if(i%4==0)gem(m,v,p,new Vec3(Math.cos(a),.6,Math.sin(a)),.035+.045*hash(i,12),.08,age*.17+i,WHITE,vAlpha);
        }
    }
    /** A traveling lifted wave crest. Jagged gold-cyan forked fingers sit
     * above it; no flat opaque disk beneath the player. */
    private static void shock(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double f,double age,float alpha,boolean ultimate){
        double travel=r*(.10+.90*(1-Math.pow(1-clamp(f),1.75))),width=r*(.10+.05*Math.sin(Math.PI*f)),height=Math.max(.25,r*.15)*Math.sin(Math.PI*Math.pow(Math.max(.001,f),.65));
        float vis=alpha*(float)(ease(f/.075)*(1-ease((f-.74)/.26)));
        int col=ultimate?GOLD:CYAN,edge=ultimate?VIOLET:BLUE,n=80;
        for(int i=0;i<n;i++){double a=i*TAU/n,b=(i+1)*TAU/n;double h0=height*(.62+.38*Math.sin(a*11+age*.5)),h1=height*(.62+.38*Math.sin(b*11+age*.5));
            Vec3 A=radial(c,Math.max(.05,travel-width),a,.05),B=radial(c,Math.max(.05,travel-width),b,.05);
            Vec3 C=radial(c,travel,b,Math.max(.10,h1)),D=radial(c,travel,a,Math.max(.10,h0));
            Vec3 E=radial(c,travel+width*.42,a,.04),F=radial(c,travel+width*.42,b,.04);
            vert(m,v,A,edge,0);vert(m,v,B,edge,0);vert(m,v,C,col,vis*.70f);vert(m,v,D,col,vis*.70f);
            vert(m,v,D,col,vis*.68f);vert(m,v,C,col,vis*.68f);vert(m,v,F,edge,0);vert(m,v,E,edge,0);
            if(i%3!=1)glow(m,v,D,C,.023+width*.035,col,vis*.78f);
        }
        for(int i=0;i<(ultimate?18:12);i++){double a=i*TAU/(ultimate?18:12)+hash(i,3)*.3;Vec3 p=radial(c,travel*.72,a,.12),q=radial(c,travel,a,height*(.5+.9*hash(i,11))),end=radial(c,travel+width*.35,a+.07,.25);
            glow(m,v,p,q,.040+(ultimate?.045:0),edge,vis*.77f);glow(m,v,q,end,.030+(ultimate?.035:0),col,vis*.70f);}
        sparks(m,v,c,r,f,age,col,vis,ultimate?48:30);
    }
    private static void sigil(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 normal,double scale,double age,int index,float alpha){
        Axes q=axes(normal);double spin=age*.08+index*.63;Vec3 core=c.add(q.n.scale(.02));
        gem(m,v,core,UP,.22*scale,.48*scale,spin,CYAN,alpha);
        for(int k=0;k<6;k++){
            double a=k*TAU/6+spin,b=a+TAU/6;
            Vec3 x=core.add(q.u.scale(Math.cos(a)*.64*scale)).add(q.v.scale(Math.sin(a)*.64*scale));
            Vec3 y=core.add(q.u.scale(Math.cos(b)*.64*scale)).add(q.v.scale(Math.sin(b)*.64*scale));
            tube(m,v,x,y,.065*scale,.057*scale,GOLD,alpha);
            Vec3 z=x.lerp(core,.36);tube(m,v,x,z,.028*scale,.015*scale,PALE,alpha*.85f);
            if(k%2==0){gem(m,v,x,q.n,.10*scale,.18*scale,spin,GOLD,alpha);Vec3 w=z.add(q.n.scale(.22*scale));glow(m,v,z,w,.022*scale,BLUE,alpha);}
        }
    }
    private static void crown(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,double radius,double age,double f,float alpha,boolean close,boolean formation){
        double yaw=Math.atan2(d.z,d.x),r=radius*(close?1-ease(f):formation?.80+.20*ease(f*3):1);
        for(int i=0;i<5;i++){
            double a=yaw+i*TAU/5+age*.085;Vec3 center=radial(c,r,a,2.3+.45*Math.sin(a*2));
            Vec3 inward=new Vec3(-Math.cos(a),0,-Math.sin(a));
            sigil(m,v,center,inward,.84,age,i,alpha*(close?(float)(1-f):1));
            Vec3 q=center.add(inward.scale(.64)).add(0,.12,0);
            if(!close&&i%2==0)glow(m,v,center,q,.023,CYAN,alpha*.43f);
        }
    }
    /** Open multilayered volume of a storm ceiling, arcing lightning between
     * distinct cloud ribs and surrounding the field in actual world space. */
    private static void storm(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double age,double f,float alpha){
        double expand=ease(age/18),h=r*.74;float a=alpha*(float)expand;
        int n=64;
        for(int layer=0;layer<4;layer++){
            double ratio=.95-layer*.18,y=h*(.29+layer*.18),phase=age*(layer%2==0?.018:-.023)+layer*.61;
            for(int i=0;i<n;i++){
                if((i+layer*2)%11<2)continue;double x=i*TAU/n+phase,z=(i+1)*TAU/n+phase;
                double h0=y+.46*Math.sin(x*9+age*.12),h1=y+.46*Math.sin(z*9+age*.12);
                double rr=r*ratio*expand;
                Vec3 A=radial(c,rr*.82,x,h0-.7),B=radial(c,rr*.82,z,h1-.7),C=radial(c,rr*1.06,z,h1+.7),D=radial(c,rr*1.06,x,h0+.7);
                quad(m,v,A,B,C,D,layer%2==0?DEEP:PURPLE,a*.13f);
                if(i%3!=0)tube(m,v,D,C,.07+.04*layer,.07+.04*layer,mix(BLUE,VIOLET,layer*.18),a*.45f);
                if(i%8==0&&layer%2==0){Vec3 end=radial(c,rr*.86,z+.15,h1+.9);glow(m,v,C,end,.039,CYAN,a*.66f);}
            }
        }
        for(int k=0;k<9;k++){
            double angle=k*TAU/9+age*.009;
            Vec3 last=radial(c,r*expand,angle,.5);
            for(int j=1;j<=15;j++){
                double t=j/15.;Vec3 q=radial(c,r*expand*Math.cos(t*Math.PI*.46),angle+.08*Math.sin(t*8+k),.45+h*Math.sin(t*Math.PI*.48));
                if(j%5!=0)tube(m,v,last,q,.045+.045*Math.sin(Math.PI*t),.04,layerColor(k),a*.48f);
                last=q;
            }
        }
    }
    private static int layerColor(int k){return k%3==0?VIOLET:k%3==1?BLUE:CYAN;}
    /** Huge gilded divine mechanism high overhead; chunky gold arcs, raised
     * teeth and angled floating rune prisms are volume, not a flat seal. */
    private static void judgmentRing(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double age,double f,float alpha){
        double open=ease(age/22),R=r*(.56+.44*open),h=5+r*.58;float a=alpha*(float)open;
        Vec3 q=c.add(0,h,0);band(m,v,q,R,.38,.38,age*.016,age,GOLD,a*.89f,96,12);
        band(m,v,q.add(0,.72,0),R*.86,.21,.21,-age*.023,age,PALE,a*.87f,80,8);
        band(m,v,q.add(0,-.60,0),R*.65,.13,.23,age*.031,age,VIOLET,a*.62f,60,6);
        for(int i=0;i<12;i++){double ang=i*TAU/12+age*.016;Vec3 at=radial(q,R*.94,ang,.15),out=radial(q,R*1.03,ang,1.08),in=radial(q,R*.70,ang,-.5);
            gem(m,v,out,UP,.36,.79,age*.04+i,GOLD,a);tube(m,v,at,in,.10,.055,BRONZE,a);glow(m,v,at,out,.063,PALE,a);
            Vec3 tang=new Vec3(-Math.sin(ang),0,Math.cos(ang)).scale(.55);tube(m,v,at.add(tang),at.subtract(tang),.043,.043,WHITE,a);
            if(i%2==0){Vec3 fork=radial(q,R*.75,ang+.13,-2.2);glow(m,v,in,fork,.058,VIOLET,a*.58f);}
        }
        gem(m,v,q.add(0,2.3+Math.sin(age*.10)*.25,0),UP,1.25,2.25,age*.055,PALE,a*.66f);
    }
    private static void spear(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,double h,double f,double age,float alpha){
        double drop=ease(f),len=Math.max(3.0,Math.min(10,h*.45)),r=Math.max(.24,Math.min(.62,h*.022));Vec3 tip=c.add(d.scale(h*drop)),tail=tip.subtract(d.scale(len));Axes q=axes(d);
        Vec3 a=tip.subtract(d.scale(len*.22)).add(q.u.scale(r*1.2)),b=tip.subtract(d.scale(len*.42)).subtract(q.u.scale(r*1.65)),cc=tip.subtract(d.scale(len*.58)).add(q.u.scale(r*.65));
        tube(m,v,tail,cc,r*.42,r*.56,BRONZE,alpha);tube(m,v,cc,b,r*.80,r*.69,GOLD,alpha);
        tube(m,v,b,a,r*.64,r*.95,GOLD,alpha);tube(m,v,a,tip,r*.86,.035,PALE,alpha);
        glow(m,v,cc,b,r*.23,CYAN,alpha);glow(m,v,b,a,r*.25,VIOLET,alpha);glow(m,v,a,tip,r*.34,GOLD,alpha);
        gem(m,v,a,d,r*.85,r*1.8,age*.03,WHITE,alpha);
        for(int i=0;i<5;i++){double ang=i*TAU/5+age*.14;Vec3 p=tip.subtract(d.scale(len*.20+i*len*.11)).add(q.u.scale(Math.cos(ang)*r*2)).add(q.v.scale(Math.sin(ang)*r*2));Vec3 e=p.subtract(d.scale(len*.20)).add(q.u.scale(Math.cos(ang)*r*.6));glow(m,v,p,e,r*.13,i%2==0?VIOLET:GOLD,alpha*.72f);}
    }
    private static void lingering(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double age,double f,float alpha){
        for(int i=0;i<12;i++){double a=i*TAU/12+age*.021,r0=r*(.60+.15*Math.sin(i*2.3+age*.07)),r1=r*(.38+.12*Math.sin(i*1.7+age*.06));
            Vec3 p=radial(c,r0,a,.15),q=radial(c,r1,a+.27,1.25+.4*Math.sin(age*.12+i)),end=radial(c,r0,a+.51,.16);
            float vis=alpha*(float)(.35+.40*Math.sin(age*.19+i)*Math.sin(age*.19+i));glow(m,v,p,q,.038,VIOLET,vis);glow(m,v,q,end,.025,GOLD,vis);
            if(i%3==0)gem(m,v,q,UP,.16,.31,age*.07+i,CYAN,vis*.75f);
        }
        sparks(m,v,c,r,(age%25)/25.,age,GOLD,alpha*.58f,24);
    }
    public static void draw(Matrix4fc m,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c,float alpha){
        if(p.kind()!=2||p.style()<40||p.style()>=60||age<0||age>p.duration()||alpha<.01)return;
        COUNTS[p.style()-40]++;double f=clamp(age/p.duration()),r=p.radius();float a=fade(f,alpha);
        int seed=(int)(p.center().x*17+p.center().z*39+p.center().y*13)+p.style()*79;
        switch(p.style()){
            case 40 -> mark(m,v,c,r,age,f,alpha);
            case 41,53 -> {float vis=alpha*(float)(1-ease((f-.40)/.60));lightning(m,v,c,c.add(p.direction().scale(r)),.15+r*.004,age,seed,p.style()==41?GOLD:BLUE,vis,true);}
            case 42,54 -> shock(m,v,c,r,f,age,alpha,false);
            case 43,47,55 -> sparks(m,v,c,r,f,age,CYAN,alpha,30);
            case 44 -> {
                double rr=r*(.70-.30*f);for(int j=0;j<5;j++){double t=j*TAU/5+age*.11;Vec3 b=radial(c,rr,t,.10),end=radial(c,rr*.28,t+.65,2.65);lightning(m,v,b,end,.055,age,seed+j,GOLD,a,true);}
                gem(m,v,c.add(0,1.25,0),UP,.28,.60,age*.16,CYAN,a*.8f);
            }
            case 45,49 -> {Vec3 end=c.add(p.direction().scale(r));lightning(m,v,c,end,p.style()==45?.17:.065,age,seed,p.style()==45?GOLD:CYAN,alpha*(float)(1-ease((f-.35)/.65)),true);}
            case 46 -> {shock(m,v,c,r,f,age,alpha,false);for(int j=0;j<5;j++){double q=j*TAU/5;lightning(m,v,radial(c,r*f*.60,q,.1),radial(c,r*f*.81,q,2*(1-f)+.2),.075,age,seed+j,GOLD,a,true);}}
            case 48,51 -> crown(m,v,c,p.direction(),r,age,f,alpha,p.style()==51,p.duration()==16);
            case 50 -> {gem(m,v,c,UP,.16*(1-f)+.025,.36*(1-f)+.06,age*.1,CYAN,a);sparks(m,v,c,r,f,age,GOLD,alpha,12);}
            case 52 -> storm(m,v,c,r,age,f,alpha);
            case 56 -> judgmentRing(m,v,c,r,age,f,alpha);
            case 57 -> spear(m,v,c,p.direction(),r,f,age,alpha);
            case 58 -> {shock(m,v,c,r,f,age,alpha,true);if(r>10&&f<.48){for(int i=0;i<6;i++){double q=i*TAU/6;lightning(m,v,radial(c,r*.57,q,10*(1-f)+3),radial(c,r*.66,q,.15),.15,age,seed+i,VIOLET,alpha*(float)(1-f/.48),true);}}}
            case 59 -> lingering(m,v,c,r,age,f,alpha);
        }
    }
}