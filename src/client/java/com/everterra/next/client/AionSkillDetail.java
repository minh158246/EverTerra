package com.everterra.next.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import static com.everterra.next.client.AionGeometry.*;

/** Original precision timecraft accents: raised engravings, escapements,
 * optical cores and phase-specific volumetric mechanisms. Entirely cosmetic;
 * only the parent server-timed payload defines the affected region. */
final class AionSkillDetail {
    private static final int ICE=0x82faff, AURORA=0x5aaaff, GLEAM=0xf6ffff,
        AMETHYST=0xbf8bff, CHAMPAGNE=0xffdca1, ALLOY=0x26304a, PEARL=0xe8f2ff,
        AGED=0xbec4af, CINDER=0xf7b46e;
    private static final String[] ROMAN={"XII","I","II","III","IV","V","VI","VII","VIII","IX","X","XI"};
    private AionSkillDetail(){}
    private static void line(Matrix4fc m,VertexConsumer v,Vec3 a,Vec3 b,double width,int c,float op){
        // Dark structural jacket and bright optical filament, separated by scale.
        bar(m,v,a,b,width*1.65,ALLOY,op*.84f);
        bar(m,v,a,b,width,c,op);
    }
    private static void stroke(Matrix4fc m,VertexConsumer v,Vec3 center,Vec3 u,Vec3 w,double s,double x1,double y1,double x2,double y2,int col,float op){
        bar(m,v,center.add(u.scale(x1*s)).add(w.scale(y1*s)),center.add(u.scale(x2*s)).add(w.scale(y2*s)),s*.105,col,op);
    }
    private static void numeral(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 u,Vec3 w,double scale,String number,int color,float op){
        for(int i=0;i<number.length();i++){
            Vec3 at=c.add(u.scale((i-(number.length()-1)*.5)*scale*.61));
            switch(number.charAt(i)){
                case 'I'->stroke(m,v,at,u,w,scale,0,-.40,0,.40,color,op);
                case 'V'->{stroke(m,v,at,u,w,scale,-.24,.40,0,-.40,color,op);stroke(m,v,at,u,w,scale,0,-.40,.24,.40,color,op);}
                case 'X'->{stroke(m,v,at,u,w,scale,-.24,-.40,.24,.40,color,op);stroke(m,v,at,u,w,scale,-.24,.40,.24,-.40,color,op);}
            }
        }
    }
    /** Fine raised rail, not broad solid flat-colored ring. */
    private static void rail(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 u,Vec3 w,double radius,double width,double start,double span,int col,float op){
        if(radius<.08||op<.025f)return;
        int n=Math.clamp((int)(Math.abs(span)*radius*1.4),10,56);
        Vec3 normal=u.cross(w).normalize();
        arc(m,v,c,u,w,radius,width*1.35,width*.64,start,span,n,ALLOY,op*.91f);
        arc(m,v,c.add(normal.scale(width*.36)),u,w,radius,width*.61,width*.22,start,span,n,col,op);
        arc(m,v,c.add(normal.scale(width*.49)),u,w,radius+width*.44,width*.20,width*.13,start,span,n,GLEAM,op*.97f);
    }
    /** Twelve Roman hour engravings and raised escapement tracks. Full major
     * clock only on the definitive time mechanisms; small skills use subsets. */
    private static void clock(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 u,Vec3 w,double r,double angle,int col,float op,boolean hours){
        if(r<.15)return;Vec3 n=u.cross(w).normalize();double h=Math.max(.012,r*.012);
        rail(m,v,c,u,w,r,r*.027,angle,TAU,col,op);
        rail(m,v,c.add(n.scale(h*1.9)),u,w,r*.79,r*.016,-angle*.38,TAU,CHAMPAGNE,op*.91f);
        int ticks=r<2.2?24:48;for(int k=0;k<ticks;k++){
            double a=angle+k*TAU/ticks;Vec3 radial=u.scale(Math.cos(a)).add(w.scale(Math.sin(a))),tang=u.scale(-Math.sin(a)).add(w.scale(Math.cos(a)));
            int perHour=ticks/12;boolean major=k%perHour==0;
            Vec3 a0=c.add(radial.scale(r*(major?.84:.91))).add(n.scale(h*1.5)),a1=c.add(radial.scale(r*.98)).add(n.scale(h*1.5));
            bar(m,v,a0,a1,r*(major?.012:.0055),major?GLEAM:col,op*(major?1:.83f));
            if(hours&&major){Vec3 at=c.add(radial.scale(r*.68)).add(n.scale(h*1.6));numeral(m,v,at,tang,radial,r*.080,ROMAN[k/perHour],k%(perHour*3)==0?CHAMPAGNE:PEARL,op*.96f);}
        }
        for(int k=0;k<8;k++){
            double a=angle+k*TAU/8;Vec3 radial=u.scale(Math.cos(a)).add(w.scale(Math.sin(a))),tang=u.scale(-Math.sin(a)).add(w.scale(Math.cos(a)));
            Vec3 at=c.add(radial.scale(r*1.035));box(m,v,at,tang,radial,n,r*.034,r*.037,h*1.3,PEARL,op*.94f);
            crystal(m,v,at.add(n.scale(h*1.65)),r*.023,r*.030,n,col,op);
        }
    }
    private static void chevron(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 dir,Vec3 side,double s,int col,float op){
        Vec3 point=c.add(dir.scale(s*.65)),l=c.subtract(dir.scale(s*.34)).add(side.scale(s*.41)),r=c.subtract(dir.scale(s*.34)).subtract(side.scale(s*.41));
        line(m,v,l,point,s*.105,col,op);line(m,v,point,r,s*.105,col,op);
    }
    private static void spindle(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double h,double phase,int col,float op,boolean reverse){
        // A luminous tapered hourglass stream; two real helices converge at the neck.
        for(int k=0;k<2;k++){
            Vec3 last=null;
            for(int j=0;j<=18;j++){
                double t=j/18.,y=(t-.5)*h,rad=r*(.06+.79*Math.abs(t*2-1)),q=t*TAU*1.45+phase*(reverse?-1:1)+k*Math.PI;
                Vec3 p=c.add(Math.cos(q)*rad,y,Math.sin(q)*rad);
                if(last!=null)bar(m,v,last,p,Math.max(.014,r*.040),k==0?col:GLEAM,op*.92f);
                last=p;
            }
        }
        for(int i=0;i<3;i++){double t=((i*.337+phase*.060)%1+1)%1;if(reverse)t=1-t;Vec3 at=c.add(0,(t-.5)*h,0);crystal(m,v,at,r*.068,r*.17,Y,GLEAM,op);}
    }
    static void draw(Matrix4fc m,VertexConsumer v,int mode,Vec3 c,Vec3 d,Vec3 side,double r,double f,double age,float a){
        if(a<.025f)return;
        float op=a*.96f;Vec3 base=c.add(0,.09,0);double appear=smooth(f/.18);op*=.35f+.65f*(float)appear;
        switch(mode){
            case 0->{ // Decay: individual warm/cold chronometers and corroding escarpments.
                for(int k=0;k<5;k++){
                    double q=k*TAU/5+age*.012,phase=clamp((f-k*.027)/.89),en=smooth(phase/.24),cr=smooth((phase-.64)/.36);
                    Vec3 at=point(base,X,Z,q,r*.55).add(0,1.3+Math.sin(age*.08+k)*.22+(1-en)*r*.29,0);double rr=(.64+r*.073)*(.16+.84*en)*(1-.65*cr),h=(1.9+r*.13)*(.45+.55*en);
                    int col=mix(ICE,CINDER,cr*.92);float o=op*(float)(1-cr*.66);
                    spindle(m,v,at,rr,h*.78,age*.11+k,col,o,false);
                    for(int j=-1;j<=1;j+=2)rail(m,v,at.add(0,j*h*.47,0),X,Z,rr*1.05,rr*.075,age*.06,TAU,col,o);
                    if(cr<.75)rail(m,v,at.add(0,-1.18,0),X,Z,rr*1.25,rr*.046,-age*.06,TAU,col,o*.78f);
                }
            }
            case 1->{ // Stasis: six independent lock escutcheons, suspended keys.
                double rr=r*(.13+.87*smooth(f/.23));double spin=Math.min(age,24)*.05;
                if(f<.86)for(int k=0;k<6;k++){
                    double q=k*TAU/6+spin;Vec3 n=p(Math.cos(q),0,Math.sin(q)),u=Y.cross(n).normalize(),at=base.add(n.scale(rr*.78)).add(0,rr*.43,0);
                    double size=.44+rr*.11;clock(m,v,at.add(n.scale(.055)),u,Y,size,spin*1.6+k*.17,ICE,op*.90f,true);
                    Vec3 key=at.add(0,-size*.17,0);line(m,v,key.add(0,.54*size,0),key.add(0,-.63*size,0),size*.055,GLEAM,op);
                    for(int j=0;j<2;j++)line(m,v,key.add(0,-size*(.30+.21*j),0),key.add(0,-size*(.30+.21*j),0).add(u.scale(size*.23)),size*.055,CHAMPAGNE,op);
                }
            }
            case 2->{ // Paradox: interwoven two-color clocks look through separate branches.
                for(int k=0;k<5;k++){
                    if(f<k*.055)continue;double q=k*TAU/5+.34,t=clamp((f-k*.09)/.65),cr=smooth((t-.72)/.28);
                    Vec3 at=point(base,X,Z,q,r*(.32+.23*Math.sin(k*.9))*(1-.68*cr));Vec3 u=p(Math.cos(q),0,Math.sin(q));
                    int col=k%2==0?AMETHYST:ICE;
                    rail(m,v,at.add(0,1.15,0),u,Y,1.04+.05*r,.044,-q-age*.065,TAU*.78,col,op*(float)(1-cr*.6));
                    Vec3 end=base.add(0,.95,0),bend=at.lerp(end,.49).add(0,.88+r*.12,0);
                    line(m,v,at.add(0,1.15,0),bend,.047,col,op*.84f);line(m,v,bend,end,.047,GLEAM,op*.80f);
                    crystal(m,v,bend,.12+r*.011,.25+r*.012,Y,col,op*.91f);
                }
            }
            case 3->{ // Acceleration: precision speed marks and two clean cycloid rails.
                double spin=age*(.11+.34*smooth(f/.40))*(1-.55*smooth((f-.84)/.16));
                for(int k=0;k<2;k++){
                    Vec3 last=null;for(int j=0;j<=28;j++){double t=j/28.,q=spin+t*TAU*1.1+k*Math.PI,rr=r*(.16+.48*Math.pow(t,.78));Vec3 at=base.add(Math.cos(q)*rr,.19+2.12*t,Math.sin(q)*rr);if(last!=null)line(m,v,last,at,.035+r*.004, k==0?ICE:AURORA,op*.95f);last=at;}
                }
                for(int k=0;k<7;k++){double q=spin*.72+k*TAU/7;Vec3 at=point(base,X,Z,q,r*.81).add(0,.17,0);Vec3 travel=p(-Math.sin(q),0,Math.cos(q));chevron(m,v,at,travel,Y.cross(travel),Math.max(.18,r*.075),k%2==0?ICE:GLEAM,op);}
            }
            case 4->{ // Armillary mechanism: readable astral clock, geared cardinal crown.
                double build=smooth(f/.24),end=smooth((f-.69)/.31),rr=r*(.28+.72*build),height=AionConstructs.ageHeight(r,build,age),spin=Math.min(age,125)*.025;
                if(age<170){Vec3 hub=base.add(0,height,0);clock(m,v,hub.add(0,.18,0),X,Z,rr*.82,spin,ICE,op*.91f,true);
                    for(int k=0;k<3;k++){Vec3 u=rot(X,.19+k*.61,spin*(k%2==0?1:-1)+k,0),w=rot(Z,.19+k*.61,spin*(k%2==0?1:-1)+k,0);rail(m,v,hub,u,w,rr*(.49+.11*k),r*.017,spin+k,TAU*.93,k==1?CHAMPAGNE:ICE,op*.76f);}
                    for(int k=0;k<8;k++){double q=k*TAU/8+spin*.48;Vec3 at=point(base,X,Z,q,rr*.77).add(0,1.2+height*.15*Math.sin(q*2),0);rail(m,v,at,rot(X,.89,q,.11),rot(Z,.89,q,.11),r*.112,r*.008,spin*2+k,TAU,ICE,op*.89f);}
                }
            }
            case 5->{ // Reversal: counter-rotating numerals and backward direction chevrons.
                double rewind=smooth(f/.70),spin=-age*.08;
                clock(m,v,base.add(0,.24,0),X,Z,Math.max(.42,r*.70*(1-.49*rewind)),spin,ICE,op*.90f,true);
                for(int k=0;k<5;k++){double t=(k+1)/5.;Vec3 at=base.add(d.scale(r*t*(1-rewind))).add(0,.38+t*.14,0);chevron(m,v,at,d.scale(-1),side,.27+t*.20,k%2==0?GLEAM:AMETHYST,op*.87f);}
                if(f<.76)spindle(m,v,base.add(0,2,0),.70,2.18,age*.13,ICE,op,true);
            }
            case 6->{ // Step: paired narrow escapements, luminous transit lanes.
                Vec3 at=c.add(0,1.06,0),end=at.add(d.scale(Math.min(r,9)*.75));double t=smooth(f/.36);
                for(int k=0;k<2;k++){Vec3 p=k==0?at:end;double rr=(1.05+k*.16)*(.36+.64*t);clock(m,v,p.add(d.scale(.055)),side,Y,rr+.19,age*.09*(k==0?-1:1),k==0?AMETHYST:ICE,op*.89f,true);}
                for(int k=0;k<2;k++){Vec3 last=null;for(int j=0;j<=14;j++){double u=j/14.,q=u*TAU+age*.21+k*Math.PI;Vec3 p=at.lerp(end,u).add(side.scale(.24*Math.sin(q))).add(0,.18*Math.cos(q),0);if(last!=null)bar(m,v,last,p,.033,k==0?ICE:GLEAM,op*.93f);last=p;}}
            }
            case 7->{ // Future seam: jagged edges join a suspended delayed-impact frame.
                double open=smooth(f/.25),rr=r*(.46+.48*open),span=2.65;
                for(int k=0;k<2;k++){Vec3 u=rot(d,.17*k,0,.20),w=rot(side,.17*k,0,.20),at=base.add(0,.91+k*.24,0);Vec3 normal=u.cross(w).normalize();
                    for(int j=0;j<12;j++){double q=-span/2+j*span/12.;Vec3 p=point(at,u,w,q,rr*(1-.065*k)),end=point(at,u,w,q+span/12.,rr*(1-.065*k)),mid=p.lerp(end,.52).add(normal.scale((j%2==0?1:-1)*r*.052));line(m,v,p,mid,.060,k==0?AMETHYST:ICE,op*.93f);line(m,v,mid,end,.060,GLEAM,op*.91f);}
                }
            }
            case 8->{ // Recurrence: three separately timed memory clock badges and beat indicators.
                double phase=f*3;int beat=Math.min(2,(int)phase);
                for(int k=0;k<3;k++){double q=k*TAU/3+.2;Vec3 at=point(base,X,Z,q,r*.36).add(0,2.22,0),normal=side.cross(Y).normalize();int col=k==beat?ICE:k<beat?AMETHYST:PEARL;float o=op*(k==beat?.97f:.54f);
                    clock(m,v,at.add(normal.scale(.047)),side,Y,r*.13,-age*.035-k,col,o,true);
                    for(int j=0;j<3;j++){Vec3 p=at.add(side.scale((j-1)*r*.05)).add(0,-r*.19,0);crystal(m,v,p,r*.018,r*.031,Y,j<=beat?col:ALLOY,o);}
                }
            }
            case 9->{ // Absolute Time Zero: arrested temporal crown, four radial shattering beats.
                double grow=smooth(f/.21),release=smooth((f-.71)/.29),rr=r*(.16+.84*grow),spin=Math.min(age,42)*.044;
                if(release<.85){clock(m,v,base.add(0,.21,0),X,Z,rr*.96,spin,ICE,op*(float)(1-release*.78),true);
                    // Existing twin shell meridians remain; avoid a redundant third heavy shell.
                    for(int k=0;k<8;k++){double q=k*TAU/8+spin;Vec3 at=point(base,X,Z,q,rr*.73).add(0,rr*.50,0),u=Y.cross(p(Math.cos(q),0,Math.sin(q))).normalize();double size=rr*.074;rail(m,v,at,u,Y,size,size*.06,spin,TAU,CHAMPAGNE,op*.80f);crystal(m,v,at,size*.35,size*.58,Y,ICE,op*.92f);}
                }
            }
            default->{}
        }
    }
    static void impact(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double f,int mode,float a){
        if(a<.025f||f>.96)return;double q=smooth(f),rr=r*(.26+.74*q),width=Math.max(.025,r*.012)*(1-.64*q);int col=switch(mode){case 0->CINDER;case 2,7,8->AMETHYST;case 4->CHAMPAGNE;default->ICE;};
        for(int k=0;k<4;k++){double angle=k*TAU/4+mode*.29+q*.09;arc(m,v,c.add(0,.24+r*.045*(1-q),0),X,Z,rr,width,width*.23,angle,TAU/4-.13,18,col,a*.94f*(1-(float)(q*.55)));}
    }
}
