package com.everterra.next.client;

import com.everterra.next.mining.OlympianSpellVisualPayload;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fc;
import static com.everterra.next.client.AionGeometry.*;

/** Server-timed Aion player spells 40–49; authoritative impact snapshots
 * 50–59. Original volumetric geometry, independent of Chronos boss effects. */
public final class AionSpellVisual {
    private AionSpellVisual(){}
    public static boolean handles(OlympianSpellVisualPayload p){return p.kind()==0&&p.style()>=40&&p.style()<=59;}
    public static void draw(Matrix4fc m,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c,float opacity){
        if(!handles(p))return;AionMaterialPass.withScene(age,(p.style()-40)%10,()->drawScoped(m,v,p,age,c,opacity));
    }
    private static void drawScoped(Matrix4fc m,VertexConsumer v,OlympianSpellVisualPayload p,double age,Vec3 c,float opacity){
        if(!handles(p)||age<0||age>p.duration()||opacity<=.01f)return;
        int mode=(p.style()-40)%10;double f=clamp(age/p.duration()),r=Math.clamp(p.radius(),.25,40);
        Vec3 d=p.direction();d=new Vec3(d.x,0,d.z).normalize();if(d.lengthSqr()<.001)d=Z;
        Vec3 side=Y.cross(d).normalize();
        float a=opacity*(float)window(f,.025,.13);
        // Preserve player view: when camera sits inside large fields, show
        // structural ribs and edges rather than opaque center surfaces.
        float near=(float)Math.clamp(c.length()/(r*.45+1),.30,1);
        if(p.style()>=50){impact(m,v,c,r,f,mode,a,near);AionSkillDetail.impact(m,v,c,r,f,mode,a);return;}
        switch(mode){
            case 0->decay(m,v,c,d,side,r,f,age,a);
            case 1->lock(m,v,c,r,f,age,a,near);
            case 2->paradox(m,v,c,d,side,r,f,age,a);
            case 3->epoch(m,v,c,d,side,r,f,age,a);
            case 4->ages(m,v,c,d,side,r,f,age,a,near);
            case 5->reversal(m,v,c,d,side,r,f,age,a);
            case 6->step(m,v,c,d,side,r,f,age,a);
            case 7->future(m,v,c,d,side,r,f,age,a);
            case 8->recurrence(m,v,c,d,side,r,f,age,a);
            case 9->zero(m,v,c,d,side,r,f,age,a,near);
            default->{}
        }
        AionSkillDetail.draw(m,v,mode,c,d,side,r,f,age,a);
    }
    private static int primary(int mode){return switch(mode){case 0->ASH;case 2,7,8->VIOLET;case 4,9->WHITE;default->CYAN;};}
    private static void impact(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double f,int mode,float a,float near){
        int color=primary(mode);double rad=Math.max(.4,r*(.26+.74*smooth(f)));
        shock(m,v,c.add(0,.13,0),rad,f,color,a*.96f);
        int count=14+(mode==4||mode==9?12:0);
        for(int i=0;i<count;i++){
            double q=i*TAU/count+mode,dy=Math.sin(Math.PI*f)*(1.3+r*.09),rr=rad*(.2+.66*smooth(f));
            Vec3 p=c.add(Math.cos(q)*rr,dy+Math.sin(i*.61)*dy*.2,Math.sin(q)*rr);
            Vec3 axis=rot(Y,q*.31+f*4,q,.25);
            crystal(m,v,p,Math.max(.035,r*.022)*(1-f*.8),Math.max(.12,r*.07)*(1-f*.58),axis,i%4==0?WHITE:color,a*.78f*near);
            if(i%3==0)bar(m,v,p,p.subtract(p.subtract(c).normalize().scale(Math.max(.09,r*.11)*(1-f))),Math.max(.021,r*.013),WHITE,a*.70f);
        }
    }
    /** 1: unformed fragments assemble into hourglasses, time-glass ages
     * from ice/silver to ash, collapses inward into localized bursts. */
    private static void decay(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 side,double r,double f,double age,float a){
        Vec3 base=c.add(0,.12,0);int n=5;
        for(int k=0;k<n;k++){
            double q=k*TAU/n+age*.012,phase=clamp((f-k*.027)/.89),grow=smooth(phase/.24),breakup=smooth((phase-.66)/.34);
            Vec3 p=point(base,X,Z,q,r*.55).add(0,1.3+Math.sin(age*.08+k)*.22+(1-grow)*r*.29,0);
            double rr=(.64+r*.073)*(.16+.84*grow)*(1-.65*breakup),h=(1.9+r*.13)*(.45+.55*grow);
            int tint=mix(CYAN,ASH,smooth((phase-.27)/.60));
            if(breakup<.96)hourglass(m,v,p,rr,h,.24*Math.sin(q+age*.06),age*.075+k,tint,a*(float)(1-.60*breakup));
            for(int j=0;j<7;j++){
                double angle=j*TAU/7+age*.11;
                Vec3 orbit=point(p,side,d,angle,rr*(1.1+breakup*2)).add(0,Math.sin(angle*2)*(h*.42)*(1+breakup),0);
                crystal(m,v,orbit,.09+.025*r/8,(.22+.025*r)*(1-.4*breakup),rot(Y,phase*3,j,angle),j%3==0?AMBER:tint,a*.77f);
                if(j%2==0)bar(m,v,orbit,orbit.lerp(p,.35),.029,ASH,a*.48f);
            }
            // Local age-corrosion fractures crawl like roots on the ground
            // before a broad, curved release ring.
            for(int j=0;j<4;j++){
                Vec3 start=p.add(0,-1.21,0);double z=q+j*1.35;
                for(int l=0;l<3;l++){
                    Vec3 end=start.add(Math.cos(z)*(rr*.50+.1),.018,Math.sin(z)*(rr*.50+.1));
                    bar(m,v,start,end,.028+.015*grow,shade(tint,.82),a*(float)(.33+.46*grow));
                    z+=Math.sin(j*2+l*3)*.65;start=end;
                }
            }
            if(breakup>.07)shock(m,v,p.add(0,-1.05,0),r*.42,breakup,tint,a);
        }
        // Center seal remains visible overhead even between individual hits.
        for(int k=0;k<5;k++)arc(m,v,base,X,Z,r*.91,.06+r*.012,.055,k*TAU/5-age*.019,TAU/5-.19,13,SILVER,a*.74f);
    }
    /** 2: genuine curved prison cage, multiple raised meridians and
     * suspended, then shattered temporal structures. */
    private static void lock(Matrix4fc m,VertexConsumer v,Vec3 c,double r,double f,double age,float a,float near){
        Vec3 base=c.add(0,.16,0);double expand=smooth(f/.23),breakup=smooth((f-.77)/.23);
        double radius=r*(.13+.87*expand),spin=Math.min(age,24)*.05;
        if(f<.89){
            AionClockwork.cage(m,v,base,radius,spin,CYAN,a*.94f*(1-(float)breakup),false);
            // The old transparent duplicate shell is replaced by actual locking bars and hoops.
            // Raised engraved escutcheons are rendered by AionSkillDetail.
            for(int j=0;j<9;j++){
                double q=j*2.399963,rr=radius*(.22+.5*((j*.618)%1)),y=.8+radius*(.15+.32*Math.sin(j*.66)*Math.sin(j*.66));
                Vec3 at=base.add(Math.cos(q)*rr,y,Math.sin(q)*rr);
                if(j%3==0)AionConstructs.relic(m,v,at,.18+radius*.027,.45+radius*.055,rot(Y,.18,q,.12),q,CYAN,a*.89f*near,false);else AionConstructs.shard(m,v,at,.16+radius*.024,.41+radius*.055,rot(Y,.18,q,.12),q,CYAN,a*.89f*near);
                bar(m,v,at.add(0,-.2,0),at.add(0,.45+radius*.22,0),.045,PALE,a*.62f);
            }
        }
        if(breakup>0){for(int j=0;j<24;j++){
            double q=j*TAU/24,theta=.30+.99*((j*.618)%1);
            Vec3 at=base.add(Math.cos(q)*radius*Math.cos(theta)*(1+.18*breakup),Math.max(.18,Math.sin(theta)*radius*(1-breakup*breakup*.98)),Math.sin(q)*radius*Math.cos(theta)*(1+.18*breakup));
            AionConstructs.shard(m,v,at,.14+radius*.025,.28+radius*.045,rot(Y,breakup*4+q,q,.7),age*.09+j,j%4==0?WHITE:CYAN,a*.89f);if(j%4==0&&breakup<.88)bar(m,v,at,at.add(0,.32+radius*.10*breakup,0),.03+radius*.004,PALE,a*.65f);
        }shock(m,v,base,r,breakup,CYAN,a);}
    }
    /** 3: branching echoes with continuous thick crescent trajectories,
     * exaggerated overhead readability and a convergent final impact. */
    private static void paradox(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 side,double r,double f,double age,float a){
        Vec3 base=c.add(0,.12,0);int n=5;
        for(int k=0;k<n;k++){
            double q=k*TAU/n+.34,phase=clamp((f-k*.09)/.65),open=smooth(phase/.18),collapse=smooth((phase-.72)/.28);
            if(f<k*.055)continue;
            double rr=r*(.32+.23*Math.sin(k*.9));Vec3 at=point(base,X,Z,q,rr*(1-.68*collapse));
            double strength=.46+.51*open;
            ghost(m,v,at,-q,1.12+.03*r,Math.sin(phase*8+k),k%2==0?VIOLET:CYAN,a*(float)(strength*(1-.58*collapse)),true);
            Vec3 u=rot(X,.53*Math.sin(k),q,.10*k),w=rot(Z,.53*Math.sin(k),q,.10*k);
            double sweep=phase*2.2+.5;
            for(int j=0;j<2;j++)trail(m,v,at.add(0,.88+j*.26,0),u,w,r*(.35+.09*j),q-sweep*.85,sweep+.66,.21+r*.022,j==0?VIOLET:CYAN,a*(float)(strength*(1-.50*collapse)));
            // Strong vertical branching connection from past echo to present.
            Vec3 end=base.add(0,.95+Math.sin(k*1.1)*.4,0);
            Vec3 bend=at.lerp(end,.53).add(0,.75+r*.13,0);
            bar(m,v,at.add(0,1.1,0),bend,.045+r*.005,VIOLET,a*.63f);
            bar(m,v,bend,end,.043+r*.004,CYAN,a*.65f);
        }
        for(int k=0;k<3;k++){
            double q=age*.042+k*TAU/3;arc(m,v,base.add(0,.20+k*.15,0),X,Z,r*(.92-k*.065),r*.021,r*.013,q,1.66,19,k%2==0?VIOLET:WHITE,a*.74f);
        }
        if(f>.72){double x=(f-.72)/.28;crystal(m,v,base.add(0,1.1,0),r*.17*(1-x)+.06,r*.26*(1-x)+.08,Y,WHITE,a);shock(m,v,base,r,x,VIOLET,a);}
    }
    /** 4: orbiting helixes and fast moving solid echoes, elongated
     * against a visible acceleration field. */
    private static void epoch(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 side,double r,double f,double age,float a){
        Vec3 base=c.add(0,.10,0);double speed=.11+.34*smooth(f/.40),decel=smooth((f-.84)/.16),spin=age*speed*(1-.55*decel);
        for(int k=0;k<5;k++){
            Vec3 prev=null;double q0=spin+k*TAU/5;
            for(int j=0;j<=36;j++){
                double u=j/36.,q=q0+u*TAU*1.10,rr=r*(.16+.48*Math.pow(u,.78)),y=.19+2.12*u+.16*Math.sin(q*2);
                Vec3 at=base.add(Math.cos(q)*rr,y,Math.sin(q)*rr);
                if(prev!=null)bar(m,v,prev,at,.045+r*.012*(1-u),k%2==0?CYAN:BLUE,a*(float)(.55+.38*u));
                if(j%12==0)crystal(m,v,at,.075+r*.009,.16+r*.020,rot(Y,q,u,0),WHITE,a*.82f);
                prev=at;
            }
        }
        for(int j=0;j<5;j++){
            double q=spin*(j%2==0?1:-.6)+j*TAU/5;Vec3 at=point(base,X,Z,q,r*(.2+.08*j));
            ghost(m,v,at,q+Math.PI/2,.93+.1*Math.sin(j),Math.sin(age*.31+j*.8),j%2==0?PALE:CYAN,a*(.35f+(4-j)*.055f),true);
            Vec3 start=at.add(0,1.17,0),tail=start.subtract(d.scale(r*(.20+.095*j))).add(side.scale((j-2)*.13));
            bar(m,v,start,tail,.06+(.04*r/7),WHITE,a*.62f);
        }
        for(int j=0;j<3;j++)arc(m,v,base.add(0,.04+j*.13,0),X,Z,r*(.90-.13*j),.045+r*.012,.047,spin*(j==1?-1:1),TAU*.86,42,j==1?WHITE:BLUE,a*.78f);
        if(decel>0)shock(m,v,base,r,decel,PALE,a*.82f);
    }
    /** 5: monumental suspended astronomical mechanism, three vertical
     * dimensions, creation-to-aging-to-collapse sequence. */
    private static void ages(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 side,double r,double f,double age,float a,float near){
        Vec3 base=c.add(0,.12,0);double build=smooth(f/.24),end=smooth((f-.69)/.31);
        double radius=r*(.28+.72*build);double spin=Math.min(age,125)*.025;
        double height=AionConstructs.ageHeight(r,build,age);Vec3 hub=base.add(0,height,0);
        int color=f<.50?mix(CYAN,WHITE,f/.50):mix(BLUE,VIOLET,(f-.50)/.5);
        if(age<170){
            // Three independent tapered chronometer hands supplied by AionClockwork.
            // Precision armillary orbit rails are now supplied by AionSkillDetail.
            AionConstructs.relic(m,v,hub,r*.145*(1-.53*end),r*.21*(1-.73*end),rot(Y,.09*Math.sin(age*.054),spin,0),spin,color,a*.91f*near,true);
            for(int k=0;k<8;k++){
                double q=k*TAU/8+spin*.48;Vec3 at=point(base,X,Z,q,radius*.77).add(0,1.2+height*.15*Math.sin(q*2),0);
                // Replaced by precision raised orbit rails.
                Vec3 upper=point(hub,X,Z,q,radius*.63);
                bar(m,v,upper,upper.lerp(at,.78),r*.008,PALE,a*.45f);
            }
        }
        // Multiple offset arcs above ground: visible safe gaps, layered depth.
        for(int k=0;k<6;k++)arc(m,v,base.add(0,.12+(k%2)*.21,0),X,Z,radius*.93,r*.024,r*.013,spin*.55+k*TAU/6,TAU/6-.11,18,k%2==0?IVORY:CYAN,a*.82f);
        if(end>.03){
            if(age>=170){double t=clamp((age-170)/30);for(int j=0;j<16;j++){double q=j*TAU/16+spin,spread=smooth(t);double h=Math.max(.20,r*(.135*(1-t*t)+.18*Math.sin(t*Math.PI)*(1+(j%3)*.14)));Vec3 at=point(base,X,Z,q,radius*(.10+.77*spread)).add(0,h,0);
                AionConstructs.shard(m,v,at,r*.028*(1-.45*t),r*.077*(1-.52*t),rot(Y,q,t*6,q),age*.10+j,j%3==0?AMBER:color,a*.88f);
                if(j%4==0&&t>.12)bar(m,v,at,at.subtract(p(Math.cos(q)*r*.10,-r*.04,Math.sin(q)*r*.10)),r*.010*(1-t),PALE,a*.72f);}}
            shock(m,v,base,r,end,color,a);
        }
    }
    /** 6: history inversion, visual afterimage train converges backwards
     * rather than launching a standard projectile. */
    private static void reversal(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 side,double r,double f,double age,float a){
        Vec3 base=c.add(0,.12,0);double rewind=smooth(f/.70),spin=-age*.08;
        for(int k=0;k<5;k++){
            double q=(k+1)/5.;Vec3 at=base.add(d.scale(r*q*(1-rewind))).add(side.scale(Math.sin(k*.86)*r*.14*(1-rewind)));
            ghost(m,v,at,Math.atan2(d.z,d.x),1.0,Math.sin(age*.13-k),mix(CYAN,VIOLET,q),a*(float)(.46+.33*(1-q)),true);
            Vec3 u=rot(X,.65+q*.16,spin+q,0),w=rot(Z,.65+q*.16,spin+q,0);
            arc(m,v,at.add(0,.74+q*.39,0),u,w,.75+q*.7,.083,.041,spin,TAU*.91,36,k%2==0?WHITE:VIOLET,a*.83f);
        }
        for(int k=0;k<2;k++)AionClockwork.bevel(m,v,base.add(0,.67+k*.38,0),X,Z,r*(.29+.16*k)*(1-.49*rewind),Math.max(.035,r*.030),Math.max(.024,r*.022),spin*(k==1?-1:1)+k,TAU-.12,32,GOLD,a*.84f);
        if(f<.76)hourglass(m,v,base.add(0,2.0,0),.76,2.67,Math.PI*smooth(f/.30),spin,PALE,a*.89f);
        if(f>.67)shock(m,v,base,r*.82,(f-.67)/.33,VIOLET,a);
    }
    /** 7: paired departure/arrival mechanism with independent curved
     * planes, local view protection and luminous transit sparks. */
    private static void step(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 side,double r,double f,double age,float a){
        Vec3 base=c.add(0,1.06,0);double t=smooth(f/.36),len=Math.min(r,9);
        Vec3 end=base.add(d.scale(len*.75));
        for(int k=0;k<2;k++){
            Vec3 at=k==0?base:end;double radius=(1.05+k*.16)*(.36+.64*t);
            for(int j=0;j<3;j++){
                Vec3 u=rot(side,0,0,(j-1)*.15),w=rot(Y,0,0,(j-1)*.13);
                arc(m,v,at.add(d.scale((j-1)*.16)),u,w,radius+j*.10,.075,.062,age*.09*(k==0?-1:1)+j,TAU*.88,34,j==0?WHITE:CYAN,a*.79f);
            }
            ghost(m,v,at.add(0,-1.0,0),Math.atan2(d.z,d.x),.94,1-2*f,k==0?VIOLET:CYAN,a*(k==0?(float)(1-f):.75f),true);
        }
        for(int j=0;j<10;j++){double q=(j*.10+f)%1;Vec3 at=base.lerp(end,q).add(side.scale(Math.sin(q*TAU)*.37)).add(0,.26*Math.sin(q*Math.PI),0);
            crystal(m,v,at,.08,.21,d,j%3==0?WHITE:CYAN,a*.82f);}
    }
    /** 8: thick temporal seam, stored region marked all the way until
     * delayed release; no thin beam substitute. */
    private static void future(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 side,double r,double f,double age,float a){
        Vec3 base=c.add(0,.13,0);double open=smooth(f/.25),strike=smooth((f-.64)/.36);
        double span=2.65,radius=r*(.46+.48*open);
        for(int k=0;k<3;k++){
            Vec3 u=rot(d,.17*k,0,.20),w=rot(side,.17*k,0,.20);
            Vec3 at=base.add(0,.75+k*.23,0);
            trail(m,v,at,u,w,radius*(1-.065*k),-span/2,span,.17+r*.035,k==0?WHITE:VIOLET,a*(float)(.52+.43*open)*(1-(float)strike*.15f));
            for(int j=0;j<8;j++){
                double q=-span/2+(j+.5)*span/8;
                Vec3 pos=point(at,u,w,q,radius*(1-.065*k));
                crystal(m,v,pos,.10+r*.014,.23+r*.022,rot(Y,age*.035+j,q,.20),j%3==0?WHITE:CYAN,a*.86f);
            }
        }
        for(int j=0;j<3;j++)ghost(m,v,base.add(d.scale(r*.19*(j-1))).add(side.scale((j-1)*.68)),Math.atan2(d.z,d.x),1.,j*.7,VIOLET,a*.49f,true);
        if(strike>0)shock(m,v,base,r,strike,VIOLET,a);
    }
    /** 9: three visibly timed echo replays, rising curved and radial
     * accents differentiate replay windows from basic Paradox. */
    private static void recurrence(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 side,double r,double f,double age,float a){
        Vec3 base=c.add(0,.14,0);double phase=f*3,local=phase%1;int beat=Math.min(2,(int)phase);
        for(int k=0;k<3;k++){
            double phaseAge=clamp(phase-k),q=k*TAU/3+.2;
            Vec3 at=point(base,X,Z,q,r*.36);
            int col=k==beat?CYAN:k<beat?VIOLET:SILVER;
            ghost(m,v,at,q,1.0,Math.sin(phaseAge*3+k),col,a*(k==beat?.79f:.37f),true);
            Vec3 u=rot(X,k*.32,q,.18),w=rot(Z,k*.32,q,.18);
            trail(m,v,at.add(0,1.05,0),u,w,r*(.45+.09*k),q-.98,2.02+phaseAge*.45,.18+r*.026,col,a*(k==beat?.86f:.46f));
            // Replaced by memory clock badge.
            if(k==beat&&local>.42)shock(m,v,at,r*.54,(local-.42)/.58,col,a*.91f);
        }
        for(int k=0;k<3;k++)arc(m,v,base.add(0,.12+k*.17,0),X,Z,r*(.94-.10*k),r*.025,.08,age*.03*(k==1?-1:1),TAU-.25,44,k==beat?WHITE:VIOLET,a*.72f);
    }
    /** 10: massive arrested-time domain, concentric curved time layers
     * freeze, then shatter into a white-cyan 3D front. */
    private static void zero(Matrix4fc m,VertexConsumer v,Vec3 c,Vec3 d,Vec3 side,double r,double f,double age,float a,float near){
        Vec3 base=c.add(0,.1,0);double grow=smooth(f/.21),release=smooth((f-.71)/.29),rr=r*(.16+.84*grow);
        double spin=Math.min(age,42)*.044;
        if(release<.94){
            AionClockwork.cage(m,v,base,rr,spin,PALE,a*.94f*(1-(float)release),true);
            // A separate nested mechanical crown is already contained in the ultimate cage.
            for(int i=0;i<2;i++){
                Vec3 u=rot(X,.31+i*.65,spin*(i==1?-1:1)+i,0),w=rot(Z,.31+i*.65,spin*(i==1?-1:1)+i,0);
                if(i==0)AionClockwork.dial(m,v,base.add(0,rr*.42,0),u,w,rr*.40,spin,CYAN,a*.84f*near,true,false);
                else {Vec3 hub=base.add(0,rr*.42,0);AionClockwork.bevel(m,v,hub,u,w,rr*.54,rr*.035,rr*.018,-spin,TAU,48,GOLD,a*.78f*near);arc(m,v,hub,u,w,rr*.524,rr*.009,rr*.006,spin,TAU,48,BLUE,a*.92f*near);}
            }
            for(int k=0;k<18;k++){double q=k*TAU/18+spin,rad=rr*(.26+.50*((k*.618)%1)),h=rr*(.12+.27*Math.sin(k*.85)*Math.sin(k*.85));
                Vec3 at=point(base,X,Z,q,rad).add(0,h,0);
                if(k%3==0)AionConstructs.relic(m,v,at,.20+rr*.017,.42+rr*.035,rot(Y,.18+k*.15,q,0),q,CYAN,a*.88f*near,false);else AionConstructs.shard(m,v,at,.19+rr*.015,.40+rr*.035,rot(Y,.18+k*.15,q,0),q,k%2==0?BLUE:CYAN,a*.88f*near);
                bar(m,v,at.add(0,-h*.58,0),at,.05+rr*.003,PALE,a*.53f);
            }
            for(int k=0;k<4;k++)ghost(m,v,point(base,X,Z,k*TAU/4,rr*.42),k*TAU/4,1.16,0,PALE,a*.37f,true);
        }
        if(release>.015){
            for(int k=0;k<32;k++){double q=k*TAU/32,lat=.15+(k%7)*.17;Vec3 at=point(base,X,Z,q,rr*(.32+.68*release)*Math.cos(lat)).add(0,Math.max(.22,rr*Math.sin(lat)*(1-release*release*.98)+rr*.035*Math.sin(release*Math.PI)),0);
                AionConstructs.shard(m,v,at,rr*.023*(1-.64*release),rr*.08*(1-.48*release),rot(Y,release*6,q,lat),age*.11+k,k%3==0?WHITE:CYAN,a*.88f*near);if(k%4==0&&release<.91)bar(m,v,at,at.add(-Math.cos(q)*rr*.07,rr*.09*release,-Math.sin(q)*rr*.07),rr*.0045,PALE,a*.64f*near);}
            shock(m,v,base,r,release,PALE,a);
            if(release>.18)shock(m,v,base,r*.87,(release-.18)/.82,BLUE,a*.74f);
        }
    }
}
