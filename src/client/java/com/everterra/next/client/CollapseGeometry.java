package com.everterra.next.client;
import static com.everterra.next.boss.TemporalCollapse.*;
import static java.lang.Math.*;

/** Deterministic solid geometry in target-local coordinates. No projected ground textures. */
public final class CollapseGeometry {
    public interface Sink { void quad(P a,P b,P c,P d,int rgb,double opacity); }
    public record P(double x,double y,double z){
        P add(P p){return new P(x+p.x,y+p.y,z+p.z);}
        P mul(double s){return new P(x*s,y*s,z*s);}
        P sub(P p){return add(p.mul(-1));}
        P cross(P p){return new P(y*p.z-z*p.y,z*p.x-x*p.z,x*p.y-y*p.x);}
        P unit(){return mul(1/max(1e-9,sqrt(x*x+y*y+z*z)));}
    }
    static final P UP=new P(0,1,0),X=new P(1,0,0);
    static final int GOLD=0xffb53a,EDGE=0xffea95,BRASS=0xbd6421,CORELIGHT=0xfff7c6,
        UV=0x9240ff,IRIS=0xe8baff,BLUE=0x70efff,SHADOW=0x281442,ROCK=0x514266;
    static final double TAU=2*PI;
    private final Sink sink;
    private final double tick;
    private final boolean near;
    private CollapseGeometry(Sink sink,double tick,boolean near){this.sink=sink;this.tick=tick;this.near=near;}
    public static void draw(Sink sink,double tick,boolean near){
        if(tick<0||tick>=END_FIELD)return;
        new CollapseGeometry(sink,tick,near).render();
    }
    static double rnd(int i){double x=sin(i*47.123+8.473)*41241.373;return x-floor(x);}
    static P dir(double a){return new P(cos(a),0,sin(a));}
    static P at(double a,double r,double y){return new P(cos(a)*r,y,sin(a)*r);}
    static int tint(int c,double k){
        return ((int)(((c>>16)&255)*k)<<16)|((int)(((c>>8)&255)*k)<<8)|(int)((c&255)*k);
    }
    void face(P a,P b,P c,P d,int col,double alpha){if(alpha>.013)sink.quad(a,b,c,d,col,min(1,alpha));}
    // Extruded quadrilaterals. Both contours have real depth, including the sidewalls.
    void block(P c,P u,P v,P w,int col,double alpha){
        if(alpha<.02)return;
        P a=c.sub(u).sub(v),b=c.add(u).sub(v),d=c.sub(u).add(v),e=c.add(u).add(v);
        P a0=a.sub(w),b0=b.sub(w),d0=d.sub(w),e0=e.sub(w);
        P a1=a.add(w),b1=b.add(w),d1=d.add(w),e1=e.add(w);
        face(a1,b1,e1,d1,col,alpha);face(a0,d0,e0,b0,tint(col,.80),alpha);
        face(d1,e1,e0,d0,col,alpha);face(b1,a1,a0,b0,tint(col,.49),alpha);
        face(a1,d1,d0,a0,tint(col,.72),alpha);face(e1,b1,b0,e0,tint(col,.62),alpha);
    }
    void tooth(P c,double a,double r,double h,double w,int color,double alpha){
        block(c,dir(a+PI*.5).mul(w*.5),UP.mul(h*.5),dir(a).mul(-r*.5),color,alpha);
    }
    void band(double r,double h,double width,double depth,double slope,double rotation,double bend,int n,int color,int edge,double alpha){
        if(r<=.05||alpha<.02)return;
        P a=null,b=null,c=null,d=null;
        for(int i=0;i<=n;i++){
            double t=TAU*i/n+rotation, y=h+slope*sin(t-rotation)+bend*sin(6*(t-rotation));
            P x=at(t,r+width/2,y+depth/2),z=at(t,r-width/2,y+depth/2),
              q=x.sub(UP.mul(depth)),w=z.sub(UP.mul(depth));
            if(i>0){
                int accent=i%4==0?edge:color;
                face(a,b,z,x,edge,alpha);face(c,q,w,d,tint(color,.62),alpha);
                face(a,x,q,c,accent,alpha);face(b,d,w,z,tint(accent,.87),alpha);
            }a=x;b=z;c=q;d=w;
        }
    }
    void gear(P center,double angle,double radius,double spin,double alpha,int teeth){
        if(alpha<.02)return;
        P u=dir(angle+PI*.5),v=UP.mul(.86).add(dir(angle).mul(.51)).unit(),axis=u.cross(v);
        for(int i=0;i<teeth;i++){
            double phase=spin+TAU*i/teeth;
            P r=u.mul(cos(phase)).add(v.mul(sin(phase))),t=v.mul(cos(phase)).sub(u.mul(sin(phase)));
            block(center.add(r.mul(.70*radius)),r.mul(.14*radius),t.mul(radius*.86*tan(PI/teeth)),axis.mul(radius*.104),i%2==0?EDGE:GOLD,alpha);
            block(center.add(r.mul(.93*radius)),r.mul(.155*radius),t.mul(radius*.14),axis.mul(radius*.14),i%2==0?GOLD:BRASS,alpha);
            if(i%2==0)block(center.add(r.mul(.35*radius)),r.mul(.25*radius),t.mul(radius*.062),axis.mul(radius*.08),BRASS,alpha);
        }
        block(center,u.mul(.17*radius),v.mul(.17*radius),axis.mul(radius*.22),CORELIGHT,alpha);
    }
    void clock(int k){
        double t=tick,turn=(k==1?-1:1)*(.012*(k+1)*t+2.56*ease((t-55)/25));
        double r=dial(t,k),show=ease((t-k*4+2)/10)*(1-ease((t-75)/5));
        if(show<.02)return;
        double charge=ease((t-CONTRACT)/24),size=min(1,r/3);
        double h=.47+1.09*k+charge*(2.5-.56*k),wobble=(.17+.34*k)*(1-.7*charge);
        band(r,h,.37*size,.29*size,wobble,turn,.0,near?64:40,GOLD,EDGE,.97*show);
        band(r,h-.16*size,.66*size,.085*size,wobble,turn,0,near?64:40,BRASS,GOLD,.82*show);
        if(near)band(r,h,.82*size,.54*size,wobble,turn,0,48,GOLD,EDGE,.105*show);
        int n=near?48:24;
        for(int i=0;i<n;i++){
            double a=turn+i*TAU/n;boolean hour=i%(n/12)==0;
            double len=(hour?.94:.40)*size;
            tooth(at(a,r-len*.43,h+wobble*sin(a-turn)+.08),a,len,(hour?.37:.19)*size,(hour?.29:.13)*size,hour?CORELIGHT:GOLD,show);
        }
        if(k==1)for(int i=0;i<(near?6:3);i++){
            double a=turn+TAU*i/(near?6:3);
            gear(at(a,r,h+wobble*sin(a-turn)+1.22*size),a,1.32*size,t*.095*(i%2==0?1:-1),show,8);
        }
    }
    void boundary(double r,double strength,boolean inner){
        for(int i=0;i<24;i++){
            double a=i*TAU/24;boolean major=i%2==0;
            double h=(major?1.04:.48)*(.82+.18*cos(tick*.28));
            int color=inner?IRIS:tick>=CONTRACT?CORELIGHT:EDGE;
            tooth(at(a,r,.16+h*.5),a,.29,h,major?.34:.22,color,strength);
            if(major)tooth(at(a,r,.13),a,.66,.26,.65,inner?UV:BRASS,strength);
        }
    }
    // A jagged, faceted rupture. Each edge splits and buckles at a different height.
    void fracture(P a,P b,double w,double fade,int col){
        P v=b.sub(a),axis=v.unit(),flat=axis.cross(abs(axis.y)>.93?X:UP).unit(),normal=flat.cross(axis);
        P c=a.add(b).mul(.5);
        block(c,flat.mul(w),v.mul(.54),normal.mul(w*.72),col,fade);
        block(c.add(normal.mul(w*.71)),flat.mul(w*.36),v.mul(.51),normal.mul(w*.32),IRIS,fade);
        if(near)block(c,flat.mul(w*1.85),v.mul(.55),normal.mul(w*1.2),UV,fade*.23);
    }
    void rupture(int j,double strength,double height){
        double angle=TAU*j/9+.18,r=4+8*rnd(j+56),seed=rnd(j+910);
        P c=at(angle,r,.26);
        for(int i=1;i<=6;i++){
            double q=i/6.,a=angle+.125*sin(i*2.4+seed*17)+q*.23;
            P n=at(a,r+1.6*sin(q*PI*1.6+seed),.28+height*q);
            fracture(c,n,.145+.075*(1-q),strength,UV);
            if(i==3||i==5){
                P joint=c.add(dir(a+1.7).mul(1.22)).add(UP.mul(.74));
                fracture(c,joint,.124,strength*.88,UV);
                fracture(joint,joint.add(dir(a+.35).mul(.62)).add(UP.mul(.45)),.085,strength*.75,IRIS);
            }
            c=n;
        }
    }
    void fragments(double t,double show){
        int count=near?72:30;
        for(int i=0;i<count;i++){
            double a=TAU*rnd(i+31),q=rnd(i+5),m=rnd(i+851);
            double up=ease((t-20-30*m)/32),burst=ease((t-80)/8),fall=ease((t-88)/12);
            double r=(4.5+8*q)*(1-.23*up+.29*burst)*(1-.88*fall);
            double h=.23+up*(.6+2.8*m)+burst*(2+5*q);
            h=h*(1-fall)+2.6*fall;
            double b=a+t*(.004+.006*m)+fall*1.42;
            P p=at(b,r,h),u=dir(b+t*.056),z=u.cross(UP),v=UP.mul(cos(a+.06*t)).add(z.mul(sin(a+.06*t)));
            double s=(.093+.22*m)*(.35+.65*up)*(1-.65*fall);
            block(p,u.mul(s),v.mul(s*.83),u.cross(v).mul(s*.72),i%5==0?GOLD:i%3==0?SHADOW:ROCK,show*up);
            if(i%3==0)block(p.add(v.mul(s*.86)),u.mul(s),v.mul(.026),u.cross(v).mul(s*.68),IRIS,show*up);
        }
    }
    // A bounded emitter of solid hourglass grains and broken brass teeth.
    void temporalFracture(double life,double strength){
        if(strength<.02)return;
        for(int i=0;i<(near?100:36);i++){
            double q=(rnd(i+17)+tick*(.011+.013*rnd(i+304)))%1;
            double a=TAU*rnd(i+305)+q*(1.2+life);
            double r=life*(.18+.80*rnd(i*13+9))*(1-.25*q);
            double s=.062+.074*rnd(i*31);
            tooth(at(a,r,.25+q*(2.7+2*rnd(i+34))),a+q*5,s*1.5,s*2.4,s,i%3==0?BLUE:i%2==0?EDGE:IRIS,sin(PI*q)*strength);
        }
    }
    void wave(double age,boolean reverse){
        if(age<0||age>16)return;
        double q=age/16,progress=reverse?1-ease(q):1-pow(1-q,2.75),a=reverse?1-ease((q-.84)/.16):1-ease((q-.56)/.44);
        double r=.52+progress*(reverse?5.5:13.48),h=sin(q*PI);
        for(int i=0;i<4;i++){
            double j=i/3.,rr=r*(1-j*.22);
            band(rr,.38+(1.4+j*(reverse?4:5))*h,.48-.20*j,.86-.36*j,j*.5,tick*.065+.62*j,.43*h,near?64:32,
                    i==0?GOLD:i==1?UV:IRIS,i==0?CORELIGHT:i==3?BLUE:IRIS,a*(.90-.165*i));
        }
        // Volumetric translucent shell, separated from the clockwork.
        for(int k=0;k<6;k++){
            double y=(k+.5)/6;
            band(r*sqrt(1-y*y),.55+y*h*8,.28,.28+1.18*h,.05,.04*tick,.32*h,near?48:28,UV,IRIS,a*(.11-.009*k));
        }
    }
    private void render(){
        double t=tick;
        if(t<IMPACT){
            boundary(RADIUS,.7+.27*pow(cos(t*.22),2),false);
            for(int k=0;k<3;k++)clock(k);
        }
        if(t<101)fragments(t,1-ease((t-95)/6));
        if(t>=73&&t<114)for(int i=0;i<9;i++){
            double rise=ease((t-73-rnd(i)*6)/9),fade=1-ease((t-95-rnd(i)*5)/14);
            if(rise*fade>.01)rupture(i,rise*fade,(4+6*rnd(i+3))*rise*(.3+.7*fade));
        }
        wave(t-IMPACT,false);
        if(t>=IMPACT&&t<IMPLOSION){
            boundary(CORE,1,true);wave(t-IMPACT,true);
        }
        if(t>=IMPLOSION&&t<110){
            double q=(t-IMPLOSION)/14;
            double r=.28+2.2*(1-ease(q));
            for(int i=0;i<5;i++)band(r*(1-.09*i),.44+i*.55,.36,.48,.14*i,t*.13,.20,32,i%2==0?BLUE:IRIS,CORELIGHT,1-ease(q));
        }
        if(t>=IMPLOSION){
            double f=.14+.86*(1-ease((t-142)/14));
            band(CORE,.31,.39,.44,.10,t*.017,.10,48,UV,IRIS,.85*f);
            for(int i=0;i<3;i++)band(5.8-i*.3,1+i*.57,.21,.28,.55,-t*.032+i*2,.28,40,UV,BLUE,.36*f);
            if(near)for(int i=0;i<3;i++)gear(at(i*TAU/3-t*.031,5.6,1.35),i*TAU/3-t*.031,.72,t*.07,.66*f,8);
        }
        temporalFracture(t<IMPACT?RADIUS:CORE,(1-ease((t-143)/13))*ease((t-6)/20));
    }
}
