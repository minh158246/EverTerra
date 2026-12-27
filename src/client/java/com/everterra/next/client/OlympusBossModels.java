package com.everterra.next.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import static com.everterra.next.client.OlympusBossRenderer.Frame.*;

/** Two original faceted sculptural meshes: plated bronze titan and broken celestial
 * void. Segments are posed by a compact hierarchical rig; the weapon and all
 * armor ride the same joints. Pixel-material atlas, not stretched block textures.
 * No generic zombie model, billboard body, or particles substituting for a silhouette. */
final class OlympusBossModels {
    private static final int BRONZE=0,GOLD=1,STEEL=2,SILVER=3,SKIN=4,HAIR=5,CLOTH=6,LEATHER=7,STAR=8,NEBULA=9,VIOLET=10,VOID=11,EMBER=12,PURPLE=13,WHITE=14,NAVY=15;
    private static final double PI=Math.PI,TAU=2*PI;
    private static Vec3 v(double x,double y,double z){return new Vec3(x,y,z);}
    private static Matrix4f t(Matrix4f m,Vec3 v){return new Matrix4f(m).translate((float)v.x,(float)v.y,(float)v.z);}
    private static Matrix4f rt(Matrix4f m,Vec3 p,double rx,double ry,double rz){return t(m,p).rotateY((float)ry).rotateZ((float)rz).rotateX((float)rx);}
    private static Matrix4f I(){return new Matrix4f();}
    private static Vec3 xf(Matrix4f m,Vec3 p){var a=m.transformPosition(new Vector3f((float)p.x,(float)p.y,(float)p.z));return v(a.x,a.y,a.z);}
    private static double mix(double a,double b,double f){return a+(b-a)*f;}
    static void draw(PoseStack.Pose pose,VertexConsumer consumer,OlympusBossRenderer.Frame f){draw(pose,consumer,f,null,f.effort(),sampleBody(f),f.age()*.041);}
    static void draw(PoseStack.Pose pose,VertexConsumer consumer,OlympusBossRenderer.Frame f,ArmPose resolved,double bodyEffort,BodyPose body,double orbit){
        Mesh m=new Mesh(pose,consumer,f.light(),f.hurt()>0?0xffdad4:0xffffff);
        Matrix4f root=I().rotateY((float)Math.toRadians(-f.yaw()));
        if(!f.chaos()){
            if(f.intro()>0)root.translate(0,(float)(-7.55*(1-ease(f.introProgress()*1.25))),0);
            root.scale(1.25f,1.24f,1.18f);
        }else{double grow=f.intro()>0?.10+.90*ease(f.introProgress()*1.24):1;
            root.translate(0,(float)(.8*(1-grow)),0).scale((float)(1.24*grow),(float)(1.16*grow),(float)(1.18*grow));}
        double death=clamp(f.death()/20.);
        if(death>0)root.translate(0,(float)(-death*.7),0).rotateZ((float)(death*.82));
        if(f.chaos())chaos(m,root,f,bodyEffort,body,orbit);else cronus(m,root,f,resolved,bodyEffort,body);
    }
    // Native articulated twelve-block manifestation. Each segment has its own pivot,
    // interpolated body/limb motion, and phase-specific geometry; no merged static mesh.
    private static final double[][] CHAOS_GESTURES={
        {-.75,.75,.8,.9,.08,.35},{1.35,-.25,.5,.35,-.12,.7},{.35,-.6,1.05,.45,.21,.4},{-1.1,1.1,.25,.35,-.18,.9},
        {.9,-1.2,1.4,.8,.34,.45},{1.45,1.25,.55,.9,-.22,1.1},{.65,-.65,1.2,.7,.21,.6},{-1.12,1.12,.1,.1,-.24,.75},
        {1.3,-1.45,.7,.68,.26,.42},{-.9,1.4,1.1,1.1,.34,.8},{.45,.68,.9,.6,-.23,.42},{1.55,1.6,1.2,1.0,-.31,.85},
        {-1.4,1.4,1.1,.7,.12,.78},{.45,-1.25,.5,.8,.16,.5},{-.65,.95,.95,.3,-.18,.65},{1.3,.2,1.2,.36,.4,.7},
        {-.35,.35,.55,1.05,.31,.45},{1.5,-1.3,1.5,.75,.42,.87},{-.8,.8,.3,.36,-.3,1.1},{1.25,-.4,.8,.25,.2,.62},
        {-.9,.9,.55,1.15,.33,.9},{1.35,1.45,.95,.8,-.16,1.0},{-1.6,1.6,1.0,1.05,-.25,1.12},{1.7,1.75,1.7,1.3,.45,1.25}};
    static void drawChaosOrigin(PoseStack.Pose pose,VertexConsumer consumer,OlympusBossRenderer.Frame f){
        Mesh m=new Mesh(pose,consumer,LightCoordsUtil.pack(Math.max(13,LightCoordsUtil.block(f.light())),LightCoordsUtil.sky(f.light())),f.hurt()>0?0xffe2ed:0xffffff);
        double age=f.age(),grow=f.intro()>0?ease(f.introProgress()):1,death=clamp(f.death()/20.),phase=f.phase(),cast=f.casting()?f.effort():0;
        double transition=f.transitionPulse(),p=clamp(cast),pulse=0;
        int index=f.attack(),category=index<0?0:com.everterra.next.boss.ChaosOriginLaw.category(index);
        if(f.casting())for(int hit:com.everterra.next.boss.ChaosOriginLaw.get(index).impacts())pulse=Math.max(pulse,pulse(f.tick(),hit-3,3,10));
        double[] gesture=index>=0&&index<CHAOS_GESTURES.length?CHAOS_GESTURES[index]:new double[]{0,0,0,0,0,0};
        int energy=switch(category){case 1->EMBER;case 2->VIOLET;case 3->PURPLE;case 4->NEBULA;case 5->HAIR;case 6->PURPLE;case 7->WHITE;default->WHITE;};
        int shell=phase==1?STAR:phase==2?LEATHER:phase==3?STAR:VOID;int flesh=phase==2?NAVY:STAR;int trim=phase==1?VIOLET:phase==2?PURPLE:phase==3?VIOLET:PURPLE;
        Matrix4f root=I().rotateY((float)Math.toRadians(-f.yaw()));
        double gait=Math.min(1,Math.abs(f.speed())*1.8),breath=Math.sin(age*.067),cycle=f.walk();root.translate(0,(float)(.15*breath+(phase<=2?.10*gait*Math.sin(cycle*2):.24*Math.sin(age*.08))-.3*death),0);
        double torsoLean=.09+.08*breath+Math.clamp(f.speed()*1.05,-.24,.24)+gesture[4]*cast-.22*pulse;
        Matrix4f torso=rt(root,v(0,7.05+.15*Math.sin(age*.083),0),torsoLean,.14*Math.sin(age*.055)+.13*gait*Math.sin(cycle)+gesture[4]*cast,.17*f.bank()+.075*Math.sin(age*.09)+.07*gait*Math.sin(cycle));
        double open=.04+.06*(phase-1)+.18*cast+.35*transition+death*1.3+Math.min(.17,f.hurt()*.017);
        double scale=(.22+.78*grow)*(f.chaosShift()>0?.18+.82*Math.abs(f.chaosShift()-9)/9.:1);
        torso.scale((float)scale);
        // A continuous living silhouette of primordial matter under armor.
        // Anatomical transition is covered by dark tissue, not exposed hinges.
        m.loft(torso,flesh,16,new double[][]{{-2.25,.75,.54,0,0},{-1.48,1.05,.67,0,.11},{-.65,1.37,.81,0,.05},{.20,1.55,.94,0,0},{.95,1.78,.89,0,-.03},{1.60,1.49,.73,0,-.09},{1.97,.77,.47,0,-.06}});
        m.loft(torso,VOID,12,new double[][]{{1.65,.58,.45,0,0},{2.16,.52,.44,0,0},{2.60,.43,.39,0,.02}});
        for(int side:new int[]{-1,1}){
            m.gem(torso,v(side*1.19,.72,.52),.74,.76,.38,flesh);
            m.gem(torso,v(side*.62,-.72,.50),.54,.70,.37,flesh);
            m.rim(torso,new Vec3[]{v(side*.42,1.62,.68),v(side*1.42,1.15,.87),v(side*1.52,.38,.76),v(side*1.19,-.5,.73),v(side*.52,-1.39,.62)},.045,trim);for(int v0=0;v0<4;v0++){double y=-1.4+v0*.81;Vec3 p0=v(side*.63,y,.69),p1=v(side*1.1,y+.21,.87),p2=v(side*1.36,y+.63,.79);m.shaft(torso,p0,p1,.026,.012,energy,5);m.shaft(torso,p1,p2,.022,.010,trim,5);}
        }
        // Deep void aperture embedded in the continuous chest, not a mechanical cavity.
        m.gem(torso,v(0,.17,.80),.94+open*.18,1.15+open*.25,.48+open*.16,VOID);for(int q=0;q<13;q++){double ang=q*TAU/13+age*.018;Vec3 at=v(Math.cos(ang)*1.30,Math.sin(ang)*1.60,.58+.33*Math.sin(ang*2+age*.05));m.gem(rt(torso,at,ang*.4,age*.03,q*.5),v(0,0,0),.10,.27+.11*Math.sin(age*.08+q),.12,q%3==0?energy:STAR);}
        for(int axis=0;axis<2;axis++){
            Matrix4f q=t(torso,v(0,.18,.72)).rotateY((float)(age*.025*(axis%2==0?1:-1)+axis*1.9)).rotateX((float)(.65+axis*.7)).rotateZ((float)(.44+axis*.91));
            for(int j=0;j<20;j++){if((j+axis)%7==0)continue;double a=j*TAU/20,b=(j+.72)*TAU/20,r=.89+axis*.16+open*.15;
                Vec3 A=v(Math.cos(a)*r,0,Math.sin(a)*r),B=v(Math.cos(b)*r,0,Math.sin(b)*r);
                m.shaft(q,A,B,.055+axis*.018,.047,axis==1?energy:trim,6);
                if(j%5==0)m.gem(q,A,.08,.12,.08,energy);
            }
        }
        // A broad broken breastplate surrounds (never seals over) the core.
        for(int side:new int[]{-1,1})for(int layer=0;layer<3;layer++){
            double gap=open*(.45+layer*.22),drift=.08*Math.sin(age*(.073+layer*.013)+side);
            Matrix4f q=rt(torso,v(side*(1.10+gap),1.0-layer*.85+drift,.02),.09*Math.sin(age*.08+layer),side*(.24+gap*.14),side*(.13+phase*.06));
            if(phase==4&&layer==1)continue;
            Vec3 A=v(-side*.47,.46,.60),B=v(side*.68,.67,.36),C=v(side*.51,-.45,.44),D=v(-side*.13,-.57,.72);
            m.slab(q,A,B,C,D,.24,layer==0?shell:STAR);
            m.rim(q,new Vec3[]{A,B,C,D,A},.045,layer==1?energy:trim);for(int rib=0;rib<4;rib++){double f0=(rib+1)/5.;Vec3 P=A.lerp(D,f0),Q=B.lerp(C,f0);m.shaft(q,P.add(0,0,.06),Q.add(0,0,.06),.033,.028,trim,5);}
            m.gem(q,v(side*.12,.10,.67),.17,.38,.15,energy);m.rim(q,new Vec3[]{v(-side*.29,.38,.65),v(side*.12,.12,.78),v(side*.42,-.27,.60)},.035,energy);
        }
        // Angular spine and articulated faceless head, completely distinct from Chronos.
        Matrix4f head=rt(torso,v(0,2.55+open*.32,.09),-.08*cast+.11*Math.sin(age*.047),.10*Math.sin(age*.051),.07*Math.sin(age*.06));
        m.loft(head,flesh,16,new double[][]{{-.73,.37,.33,0,0},{-.37,.60,.49,0,.04},{.28,.68,.55,0,-.02},{.71,.56,.46,0,-.06},{.96,.26,.27,0,-.05}});
        m.loft(head,VOID,16,new double[][]{{-.55,.32,.28,0,.23},{-.22,.53,.42,0,.23},{.36,.57,.44,0,.25},{.69,.28,.29,0,.20}});
        m.shaft(head,v(-.43,.18,.63),v(-.10,.22,.68),.046,.032,phase==1?PURPLE:energy,6);m.shaft(head,v(.10,.22,.68),v(.43,.18,.63),.046,.032,phase==1?PURPLE:energy,6);
        if(cast>.65||phase>=3)m.gem(head,v(0,.51,.64),.08+.09*cast,.15,.035,energy);
        for(int j=0;j<5;j++){double a=j*TAU/5;Vec3 B=v(Math.sin(a)*.46,.58,Math.cos(a)*.40),E=v(Math.sin(a)*(.94+open*.18),1.64+.16*Math.sin(age*.08+j),Math.cos(a)*.76);m.shaft(head,B,E,.22,.025,STAR,8);m.shaft(head,B.lerp(E,.58),E,.035,.012,trim,6);}
        // Two main arms, plus two/ four spectral articulated arms in later forms.
        int arms=phase<2?2:phase<3?4:6;
        for(int k=0;k<arms;k++){
            int side=k%2==0?-1:1,tier=k/2;double lag=.17*Math.sin(age*.085+k*.91-tier*.22),natural=.18+.19*(side==1?1:0)+tier*.22;double raise=(side<0?gesture[0]:gesture[1])*cast+lag+natural+side*.28*gait*Math.sin(cycle);
            double sweep=gesture[2]*cast*(side<0?1:-1)+.18*Math.sin(age*.065+k)+tier*.24*side+.12*side*gait*Math.cos(cycle);
            double bend=.72+.17*Math.sin(age*.092+k*1.6)+.16*(side==1?1:0)+tier*.22+gesture[3]*cast*.38+gesture[5]*pulse*.43;
            Matrix4f shoulder=rt(torso,v(side*(1.86+open*.48+tier*.70),.87-tier*.85,.02-tier*.30),-raise,side*sweep,side*(.22+.19*tier+.19*cast+.09*Math.sin(age*.077+k)));
            if(tier>0&&f.transition()>0&&tier==(int)phase-1)shoulder.scale((float)(.15+.85*ease(f.transitionProgress())));
            int armor=tier==0?flesh:(phase==2?LEATHER:NEBULA);
            m.gem(shoulder,v(0,-.08,0),.90-.10*tier,.93,.70,armor);m.shaft(torso,v(side*1.14,.84-tier*.65,-tier*.15),v(side*(1.86+open*.48+tier*.70),.87-tier*.85,.02-tier*.30),.55,.49,armor,12);if(tier==0){m.gem(shoulder,v(side*.34,.37,.02),.45,.75,.50,STAR);m.shaft(shoulder,v(side*.14,.21,.53),v(side*.56,.72,.37),.055,.025,trim,6);}m.rim(shoulder,new Vec3[]{v(-.5,.25,.5),v(0,.7,.22),v(.5,.20,.5)},.035,trim);
            Matrix4f upper=t(shoulder,v(0,-.74-open*.08,0));m.loft(upper,armor,16,new double[][]{{.60,.52,.44,0,0},{.20,.51,.42,0,0},{-.46,.48,.37,0,0},{-1.25,.33,.31,0,0}});
            m.shaft(shoulder,v(0,-.24,0),v(0,-.74,0),.52,.47,armor,12);
            Matrix4f elbow=rt(upper,v(0,-1.18-open*.13,0),bend,.23*Math.sin(age*.082+k+.5),side*(.19+.09*Math.sin(age*.07+k)));
            m.gem(elbow,v(0,-.10,0),.37,.54,.35,armor);Matrix4f fore=t(elbow,v(0,-.48,0));
            m.loft(fore,armor,16,new double[][]{{.46,.37,.33,0,0},{.10,.43,.39,0,0},{-.40,.48,.39,0,0},{-1.15,.30,.28,0,0}});
            m.shaft(elbow,v(0,0,0),v(0,-.45,0),.36,.37,armor,12);
            Matrix4f wrist=rt(fore,v(0,-1.05-open*.12,0),-.22+.17*Math.sin(age*.09+k-1)-.28*cast+.36*pulse,side*(.21*Math.sin(age*.075+k)+.1),side*.13*Math.sin(age*.067+k));
            m.gem(wrist,v(0,-.12,0),.35,.48,.28,armor);m.gem(wrist,v(0,-.18,.24),.08,.15,.055,energy);m.shaft(fore,v(0,.05,.38),v(0,-.74,.34),.047,.028,trim,6);
            for(int j=0;j<5;j++){double x=(j-2)*.118;Matrix4f finger=rt(wrist,v(x,-.31,.05),.17*Math.sin(age*.11+j+k)+.65*pulse,0,.14*(j-2));Vec3 a=v(0,0,0),b=v(0,-.28,.07),c=v(0,-.49,.21+.16*cast);m.shaft(finger,a,b,.073,.06,armor,5);m.shaft(finger,b,c,.057,.026,armor,5);}
        }
        // Four phase silhouettes: legs, separated legs, ocean tendrils, unformed cosmic matter.
        if(phase<=2){for(int side:new int[]{-1,1}){
            double swing=side*gait*Math.sin(cycle),idleBend=.13+.06*Math.sin(age*.065+side);Matrix4f hip=rt(torso,v(side*.76,-1.91-open*.25,0),idleBend+.42*swing,side*.12,side*(.13+.035*Math.sin(age*.09+side)));
            m.loft(hip,flesh,16,new double[][]{{.54,.65,.50,0,0},{.24,.68,.50,0,0},{-.75,.58,.45,0,0},{-1.78,.39,.36,0,0}});
            Matrix4f knee=rt(hip,v(0,-1.70-open*.15,0),-.32-.46*Math.max(0,swing)-.10*Math.sin(age*.085+side),side*.06,side*.04);
            m.gem(knee,v(0,-.12,0),.45,.50,.42,flesh);m.loft(t(knee,v(0,-.48,0)),flesh,16,new double[][]{{.48,.43,.39,0,0},{-.20,.44,.38,0,0},{-.70,.38,.33,0,0},{-1.55,.30,.29,0,0}});m.gem(knee,v(0,-2.0,.22),.36,.38,.58,flesh);m.shaft(knee,v(0,.14,.39),v(0,-1.73,.33),.050,.023,trim,6);
        }}else{m.loft(torso,STAR,16,new double[][]{{-1.35,1.26,.76,0,0},{-2.5,1.40,.82,0,0},{-3.64,1.08,.67,0,0},{-4.8,.60,.38,0,0}});for(int k=0;k<11;k++){double a=k*TAU/11+age*.024,rr=1.1+.5*Math.sin(age*.055+k);Vec3 last=v(Math.cos(a)*rr,-1.5,Math.sin(a)*rr);for(int j=1;j<=6;j++){double u=j/6.,r=rr+u*(phase==3?1.50:2.6)+.32*Math.sin(age*.095+k+u*5);double wave=a+u*(1.0+.24*Math.sin(age*.08+k))+.23*Math.sin(age*.06-u*4+k);Vec3 next=v(Math.cos(wave)*r,-1.6-u*4.6+.23*Math.sin(age*.084+k+u*6),Math.sin(wave)*r);m.shaft(torso,last,next,.36*(1-u)+.09,.31*(1-u)+.06,k%3==0?STAR:NEBULA,8);if((j+k)%3==0)m.gem(torso,next,.16,.33,.15,STAR);last=next;}}}
        // Independently orbiting spatial fragments rather than a clock or pair of wings.
        for(int orbit=0;orbit<3;orbit++){
            Matrix4f g=new Matrix4f(torso).rotateY((float)(age*(.014+orbit*.009)*(orbit%2==0?1:-1)+orbit)).rotateZ((float)(.61+orbit*.91+transition*.5)).rotateX((float)(.75+orbit*.46));
            int n=18+orbit*4;double r=2.9+orbit*.7+open*.35+(phase>=3?.6:0);
            for(int j=0;j<n;j++){if((j+orbit)%5==2)continue;double a=j*TAU/n,rr=r*(1+.08*Math.sin(j*2.3));Vec3 at=v(Math.sin(a)*rr,.30*Math.sin(j*1.3+age*.06),Math.cos(a)*rr);m.gem(rt(g,at,age*.03+j,age*.021,-j*.32),v(0,0,0),.17+(j%3)*.065,.39+(j%4)*.12,.21,j%4==0?energy:STAR);}
        }
    }
    /** Faceted closed octagonal volumes, tapered and beveled for weight. */
    private static final class Mesh {
        final PoseStack.Pose pose;final VertexConsumer out;final int light,tint;
        Mesh(PoseStack.Pose pose,VertexConsumer out,int light,int tint){this.pose=pose;this.out=out;this.light=light;this.tint=tint;}
        private final Vector3f A=new Vector3f(),B=new Vector3f(),C=new Vector3f(),D=new Vector3f();
        private static void transform(Matrix4f m,Vec3 q,Vector3f out){m.transformPosition((float)q.x,(float)q.y,(float)q.z,out);}
        void q(Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int material){
            transform(m,a,A);transform(m,b,B);transform(m,c,C);transform(m,d,D);
            double ux=B.x-A.x,uy=B.y-A.y,uz=B.z-A.z;
            double vx=D.x-A.x,vy=D.y-A.y,vz=D.z-A.z;
            double nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx;
            double mag=nx*nx+ny*ny+nz*nz;
            if(mag<1e-12){vx=C.x-A.x;vy=C.y-A.y;vz=C.z-A.z;nx=uy*vz-uz*vy;ny=uz*vx-ux*vz;nz=ux*vy-uy*vx;mag=nx*nx+ny*ny+nz*nz;}
            if(mag<1e-12)return;
            double inv=1/Math.sqrt(mag);nx*=inv;ny*=inv;nz*=inv;
            double shade=.84+.16*Math.max(-1,Math.min(1,ny*.7+nz*.4-nx*.2));
            int color=0xff000000|((int)((tint>>16&255)*shade)<<16)|((int)((tint>>8&255)*shade)<<8)|(int)((tint&255)*shade);
            boolean glow=material>=EMBER&&material<=WHITE;
            if(glow)color=0xffffffff;
            float u=(material%4*64+2.5f)/256f,U=(material%4*64+61.5f)/256f;
            float w=(material/4*64+2.5f)/256f,W=(material/4*64+61.5f)/256f;
            int packed=glow?LightCoordsUtil.FULL_BRIGHT:materialLight(light,material);
            put(A,nx,ny,nz,u,W,color,packed);put(B,nx,ny,nz,U,W,color,packed);put(C,nx,ny,nz,U,w,color,packed);put(D,nx,ny,nz,u,w,color,packed);
        }
        private static int materialLight(int light,int material){
            int emission=material==NEBULA?13:material==VIOLET?10:material==STAR?9:0;
            return emission>0?LightCoordsUtil.pack(Math.max(emission,LightCoordsUtil.block(light)),LightCoordsUtil.sky(light)):light;
        }
        void put(Vector3f p,double nx,double ny,double nz,float u,float w,int color,int packed){
            out.addVertex(pose,p.x,p.y,p.z).setColor(color).setUv(u,w)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(packed)
                .setNormal(pose,(float)nx,(float)ny,(float)nz);
        }
        void tri(Matrix4f m,Vec3 a,Vec3 b,Vec3 c,int mat){q(m,a,b,c,c,mat);}
        void box(Matrix4f m,double x,double y,double z,double rx,double ry,double rz,int mat){
            Vec3 a=v(x-rx,y-ry,z-rz),b=v(x+rx,y-ry,z-rz),c=v(x+rx,y+ry,z-rz),d=v(x-rx,y+ry,z-rz),
                 e=v(x-rx,y-ry,z+rz),f=v(x+rx,y-ry,z+rz),g=v(x+rx,y+ry,z+rz),h=v(x-rx,y+ry,z+rz);
            q(m,a,d,c,b,mat);q(m,e,f,g,h,mat);q(m,a,e,h,d,mat);q(m,b,c,g,f,mat);q(m,d,h,g,c,mat);q(m,a,b,f,e,mat);
        }
        void loft(Matrix4f m,int mat,int sides,double[][] sections){
            for(int i=0;i<sides;i++){
                double a=(i+.5)*TAU/sides,b=(i+1.5)*TAU/sides;
                for(int j=1;j<sections.length;j++){double[] s=sections[j-1],r=sections[j];
                    q(m,ring(s,a),ring(r,a),ring(r,b),ring(s,b),mat);}
                double[] lo=sections[0],hi=sections[sections.length-1];
                tri(m,v(lo[3],lo[0],lo[4]),ring(lo,a),ring(lo,b),mat);
                tri(m,v(hi[3],hi[0],hi[4]),ring(hi,b),ring(hi,a),mat);
            }
        }
        private static Vec3 ring(double[] s,double a){return v(s[3]+s[1]*Math.cos(a),s[0],s[4]+s[2]*Math.sin(a));}
        void shaft(Matrix4f m,Vec3 a,Vec3 b,double r,double s,int mat,int sides){
            Vec3 n=b.subtract(a);if(n.lengthSqr()<.00001)return;Vec3 unit=n.normalize(),u=unit.cross(Math.abs(unit.y)>.9?v(1,0,0):v(0,1,0)).normalize(),w=unit.cross(u);
            for(int i=0;i<sides;i++){double x=(i+.5)*TAU/sides,y=(i+1.5)*TAU/sides;
                Vec3 p=u.scale(Math.cos(x)).add(w.scale(Math.sin(x))),q=u.scale(Math.cos(y)).add(w.scale(Math.sin(y)));
                q(m,a.add(p.scale(r)),a.add(q.scale(r)),b.add(q.scale(s)),b.add(p.scale(s)),mat);
                if(i%2==0){tri(m,a,a.add(q.scale(r)),a.add(p.scale(r)),mat);tri(m,b,b.add(p.scale(s)),b.add(q.scale(s)),mat);}
                else{tri(m,a,a.add(q.scale(r)),a.add(p.scale(r)),mat);tri(m,b,b.add(p.scale(s)),b.add(q.scale(s)),mat);}
            }
        }
        void gem(Matrix4f m,Vec3 at,double rx,double ry,double rz,int mat){
            loft(t(m,at),mat,8,new double[][]{{-ry,0,0,0,0},{-ry*.36,rx,rz,0,0},{ry*.47,rx*.82,rz*.82,0,0},{ry,0,0,0,0}});
        }
        void rim(Matrix4f m,Vec3[] p,double thick,int mat){for(int j=1;j<p.length;j++)shaft(m,p[j-1],p[j],thick,thick,mat,5);}
        void slab(Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Vec3 d,double thickness,int mat){
            Vec3 n=b.subtract(a).cross(d.subtract(a)).normalize().scale(thickness);
            if(n.lengthSqr()<.000001)n=v(0,0,thickness);
            q(m,a,b,c,d,mat);q(m,d.add(n),c.add(n),b.add(n),a.add(n),mat);
            q(m,a,a.add(n),b.add(n),b,mat);q(m,b,b.add(n),c.add(n),c,mat);
            q(m,c,c.add(n),d.add(n),d,mat);q(m,d,d.add(n),a.add(n),a,mat);
        }
    }
    static record ArmPose(Vec3 right,Vec3 left,double pitch,double yaw,double roll){
        ArmPose blend(ArmPose b,double q){return linearBlend(b,ease(q));}
        ArmPose linearBlend(ArmPose b,double q){return new ArmPose(right.lerp(b.right,q),left.lerp(b.left,q),angle(pitch,b.pitch,q),angle(yaw,b.yaw,q),angle(roll,b.roll,q));}
        private static double angle(double a,double b,double q){return a+Math.atan2(Math.sin(b-a),Math.cos(b-a))*q;}
    }
    /** Full kinetic control channel; discrete skill identities never touch
     * a rig joint directly. Every branch returns deltas that can be blended. */
    static record BodyPose(double crouch,double turn,double lean,double roll,double head,
        double footWeight,double rise,double open,double stretch,double flare,double wingPitch,
        double spinRate,double orbitTilt,double flutter){
        BodyPose blend(BodyPose b,double q){
            return new BodyPose(mix(crouch,b.crouch,q),mix(turn,b.turn,q),mix(lean,b.lean,q),
                mix(roll,b.roll,q),mix(head,b.head,q),mix(footWeight,b.footWeight,q),
                mix(rise,b.rise,q),mix(open,b.open,q),mix(stretch,b.stretch,q),
                mix(flare,b.flare,q),mix(wingPitch,b.wingPitch,q),mix(spinRate,b.spinRate,q),
                mix(orbitTilt,b.orbitTilt,q),mix(flutter,b.flutter,q));
        }
    }
    private static double pulse(double a,double start,double rise,double fall){
        return ease((a-start)/rise)*(1-ease((a-start-rise)/fall));
    }
    static BodyPose sampleBody(OlympusBossRenderer.Frame f){
        int k=!f.chaos()&&f.attack()==9?0:f.attack();double e=f.effort(),a=f.tick()-f.windup();
        if(!f.chaos()){
            double crouch=0,turn=0,lean=0,roll=0,head=0;
            if(com.everterra.next.boss.ChronosLaw.enabled(f.attack())){
                double peak=0;for(int hit:com.everterra.next.boss.ChronosLaw.impacts(f.attack()))peak=Math.max(peak,pulse(f.tick(),hit-4,4,9));
                boolean broad=f.attack()==2||f.attack()==5||f.attack()==6||f.attack()==9;
                return new BodyPose(.13*e+.28*peak,.12*e*Math.sin(f.tick()*.08),-(broad?.19:.04)*e+.32*peak,.025*Math.sin(f.tick()*.13)*e,-.16*e+.18*peak,1-.35*e,0,0,0,0,0,.041,0,0);
            }
            // Follow-through torque peaks on the actual release and carries
            // through the hips; the next move can start from that weight.
            switch(k){
                case 0 -> {double hit=ease((a+1.8)/3.8);crouch=.22*e;turn=e*(.48-1.18*hit);lean=e*(-.10+.31*hit);roll=e*(.13-.28*hit);}
                case 1 -> {double first=ease((a+1.7)/4.5),back=ease((a-12)/6),second=ease((a-18)/4.5);
                    turn=e*(.35-1.10*first+.90*back+.72*second);crouch=e*(.15+.34*(pulse(a,-1.5,2.5,5)+pulse(a,18,3,6)));
                    lean=e*(.18*first-.28*back+.31*second);roll=.16*turn;}
                case 2 -> {crouch=.08*e;lean=-.16*e;head=-.12*e;roll=.08*e;}
                case 3 -> {double hit=ease((a-22)/4);turn=e*(.22+.55*hit);crouch=e*(.09+.22*hit);lean=e*(-.08+.29*hit);roll=.15*turn;}
                case 4 -> {crouch=.30*e;lean=.24*e;turn=-.21*e;head=-.12*e;}
                case 5 -> {double hit=f.counterTriggered()?ease((a-5)/4):0;crouch=e*(.14+.20*hit);turn=e*(.27-1.04*hit);lean=e*(-.14+.40*hit);roll=.17*turn;}
                case 6 -> {double beats=pulse(a,1,2,6)+pulse(a,21,2,6)+pulse(a,41,2,6);crouch=e*(.12+.33*beats);lean=e*(-.21+.42*beats);head=-.12*e;}
                case 7 -> {double beats=pulse(a,-1,2,5)+pulse(a,11,2,5)+pulse(a,23,2,5);turn=.50*e*Math.sin(a*.24);crouch=e*(.16+.20*beats);lean=e*(-.12+.36*beats);roll=.15*turn;}
                case 8 -> {double slam=pulse(a,1,3,8)+pulse(a,19,3,8);crouch=e*(.12+.34*slam);lean=e*(-.20+.41*slam);turn=e*.20*Math.cos(a*.15);head=-.12*slam;}
            }
            return new BodyPose(crouch,turn,lean,roll,head,1-.31*e,0,0,0,0,0,.041,0,0);
        }
        double rise=0,open=0,stretch=0,flare=0,wingPitch=0,turn=0,lean=0,rate=.045,tilt=0,flutter=0;
        switch(k){
            case 0 -> {open=-.22*e;stretch=-.28*e;flare=-.38*e;lean=.23*e;}
            case 1 -> {open=.15*e;stretch=-.17*e;wingPitch=.42*e;rate+=.047*e;tilt=.17*e;}
            case 2 -> {double sw=pulse(a,9,3,8);open=-.22*sw*e;stretch=.23*e;flutter=.23*e;lean=-.22*sw;}
            case 3 -> {open=.26*e;stretch=.53*e;rate+=.072*e;tilt=.25*e;flutter=.12*e;}
            case 4 -> {rise=.72*e;stretch=.31*e;flare=.36*e;lean=-.24*e;}
            case 5 -> {rise=-.24*e;stretch=.30*e;turn=.43*e*Math.cos(f.hit()*TAU);open=.19*e;}
            case 6 -> {rise=.77*e;open=.38*e;stretch=.62*e;rate+=.10*e;tilt=.38*e;}
            case 7 -> {rise=.46*e;open=.26*e;stretch=.35*e;rate+=.045*e;tilt=.22*e;flutter=.28*e;turn=.17*e*Math.sin(a*.26);}
            case 8 -> {double fold=pulse(a,0,3,7)+pulse(a,19,3,7);rise=.52*e*fold;open=.26*e;stretch=-.22*e+.48*fold;turn=.28*e*Math.sin(a*.16);lean=-.16*e;wingPitch=.42*e;rate+=.065*e;}
        }
        return new BodyPose(0,turn,lean,0,0,1,rise,open,stretch,flare,wingPitch,rate,tilt,flutter);
    }
    static ArmPose sampleArms(OlympusBossRenderer.Frame f){double wave=Math.sin(f.walk());double walk=ease(clamp(f.speed()/.28))*(1-f.effort()*.31);return armPose(f,wave,walk);}
    private static ArmPose armPose(OlympusBossRenderer.Frame f,double wave,double walk){
        ArmPose idle=new ArmPose(v(-1.42,3.03+.10*walk,.54-wave*.32*walk),v(1.38,3.13+.09*walk,.54+wave*.34*walk),.14-.13*walk,PI-.34,-.13);
        if(f.intro()>0){ArmPose bound=new ArmPose(v(-1.13,2.89,.2),v(.79,2.75,.42),-.62,PI-.34,-.29);return bound.blend(idle,f.introProgress());}
        if(f.transition()>0){ArmPose raise=new ArmPose(v(-1.52,4.01,.22),v(1.59,4.13,.30),-.25,PI-.48,-.72);return idle.blend(raise,f.transitionPulse());}
        if(!f.casting())return idle;
        if(!f.chaos()&&com.everterra.next.boss.ChronosLaw.enabled(f.attack())){
            int i=f.attack();double age=f.tick(),e=f.effort(),strike=0;
            for(int hit:com.everterra.next.boss.ChronosLaw.impacts(i))strike=Math.max(strike,pulse(age,hit-4,4,9));
            // Open palms summon physical time machinery; each hand leads at a different height.
            double high=(i==1||i==2||i==5||i==6||i==9)?1:0,spread=(i==4||i==8||i==6)?.85:.35;
            double leftY=3.75+1.35*high,rightY=3.72+.90*high;
            ArmPose summon=new ArmPose(v(-1.3-spread,rightY,.72),v(1.32+spread,leftY,.88),-.42-high*.34,PI-.36,-.24);
            ArmPose release=new ArmPose(v(-1.23,3.08,1.15),v(1.22,3.18,1.35),.83,PI-.25,-.24);
            if(i==3)release=new ArmPose(v(-.95,4.20,-.22),v(1.10,4.52,-.25),-.53,PI-.36,.08);
            if(i==7)summon=new ArmPose(v(-1.04,3.45,.48),v(1.05,4.02,1.35),-.12,PI-.36,-.38);
            return idle.blend(summon,e).blend(release,strike*e);
        }
        ArmPose prep,hit,follow;int k=f.attack()==9?0:f.attack();
        switch(k){
            case 0 -> {
                prep=new ArmPose(v(-1.36,3.91,-.56),v(.67,3.56,.72),-.24,PI+.83,-.52);
                hit=new ArmPose(v(-.74,3.48,1.22),v(.45,3.57,.86),1.05,.28,-.15);
                follow=new ArmPose(v(-.49,3.03,.94),v(.82,3.25,.55),.71,-.63,.23);
            }
            case 1 -> {
                prep=new ArmPose(v(-1.0,4.79,.13),v(.53,4.53,.55),-.83,.10,.07);
                hit=new ArmPose(v(-.82,2.96,1.20),v(.56,3.24,.96),1.12,.28,-.28);
                follow=new ArmPose(v(-1.10,3.06,.72),v(.72,3.26,.57),.67,.18,-.16);
            }
            case 2 -> {
                prep=new ArmPose(v(-1.30,4.3,.20),v(.95,4.53,.65),-.63,PI-.30,-.26);
                hit=new ArmPose(v(-1.22,3.23,.55),v(1.12,4.20,1.08),.15,PI-.34,-.21);
                follow=new ArmPose(v(-1.24,3.15,.53),v(1.00,3.81,1.05),.20,PI-.32,-.21);
            }
            case 3 -> {
                prep=new ArmPose(v(-1.25,3.49,.38),v(1.05,4.19,.56),-.26,PI-.48,-.34);
                hit=new ArmPose(v(-1.10,3.3,.55),v(1.38,3.73,1.12),.24,PI-.43,-.33);
                follow=new ArmPose(v(-1.2,3.16,.44),v(1.18,3.45,.92),.13,PI-.36,-.30);
            }
            case 4 -> {
                prep=new ArmPose(v(-1.40,3.82,.05),v(.77,3.72,.94),-.57,PI-.25,-.20);
                hit=new ArmPose(v(-1.00,2.86,.67),v(.62,3.37,1.34),.31,PI-.35,-.32);
                follow=new ArmPose(v(-1.14,2.94,.64),v(.88,3.11,1.22),.22,PI-.35,-.23);
            }
            case 5 -> {
                prep=new ArmPose(v(-1.31,3.65,-.30),v(1.02,3.64,.91),-.38,PI-.83,-.11);
                hit=new ArmPose(v(-.88,3.25,1.02),v(.54,3.35,.48),.9,.38,-.31);
                follow=new ArmPose(v(-.90,3.11,.78),v(.91,3.13,.53),.64,.10,-.16);
            }
            case 6 -> {
                prep=new ArmPose(v(-1.35,3.31,.23),v(.79,3.73,.91),-.11,PI-.28,-.42);
                hit=new ArmPose(v(-1.24,3.01,.53),v(.88,4.02,1.40),.25,PI-.35,-.37);
                follow=new ArmPose(v(-1.32,3.02,.50),v(.96,3.51,1.12),.18,PI-.36,-.26);
            }
            case 7 -> {
                prep=new ArmPose(v(-1.43,3.94,-.15),v(.63,4.13,1.25),-.29,PI+.40,-.38);
                hit=new ArmPose(v(-1.0,3.10,1.2),v(1.27,3.45,1.38),.68,.62,-.12);
                follow=new ArmPose(v(-1.24,3.30,.77),v(.90,3.31,.90),.46,.20,-.29);
            }
            case 8 -> {
                prep=new ArmPose(v(-.87,4.69,.15),v(.71,4.44,.62),-.91,.13,.38);
                hit=new ArmPose(v(-.68,2.80,1.10),v(.54,3.03,.95),1.03,.21,-.33);
                follow=new ArmPose(v(-1.24,3.19,.67),v(.89,3.16,.51),.39,.10,-.27);
            }
            default -> {prep=idle;hit=idle;follow=idle;}
        }
        // Natural preparation smoothly starts before hit; the maximum sweep
        // occurs inside the actual ACTIVE window, not on a disconnected frame.
        double a=f.tick()-f.windup(),lead=Math.min(2.2,Math.max(1.1,f.windup()*.23));
        ArmPose p=idle.blend(prep,clamp(f.tick()/Math.max(1,f.windup()-lead)));
        p=p.blend(hit,clamp((a+lead)/(lead+1.7)));
        p=p.blend(follow,clamp((a-2.5)/5.0));
        if(k==1&&a>=10){
            ArmPose backPrep=new ArmPose(v(-.70,4.05,.98),v(.79,3.71,.34),-.42,.58,.31);
            ArmPose backHit=new ArmPose(v(-1.35,3.37,-.72),v(.78,3.48,.79),.91,PI-.46,-.22);
            ArmPose backFollow=new ArmPose(v(-1.34,3.11,-.28),v(.90,3.22,.63),.45,PI-.29,-.13);
            p=follow.blend(backPrep,clamp((a-10)/7.)).blend(backHit,clamp((a-17)/4.)).blend(backFollow,clamp((a-22)/6.));
        }
        if(k==3&&a>=0){
            if(a<20){double swirl=Math.sin(a*PI/12);p=p.blend(new ArmPose(follow.right,follow.left.add(.22*swirl,.31*Math.abs(swirl),.16*swirl),follow.pitch,follow.yaw,follow.roll),.74);}
            else {ArmPose reversePrep=new ArmPose(v(-.65,4.20,.94),v(.82,3.87,.65),-.46,.62,-.11);
                ArmPose reverseHit=new ArmPose(v(-1.38,3.30,-.67),v(.94,3.31,.52),.91,PI-.52,-.21);
                p=follow.blend(reversePrep,clamp((a-20)/4.)).blend(reverseHit,clamp((a-24)/5.)).blend(idle,clamp((a-31)/15.));}
        }
        if(k==5){
            // Physical scythe parry posture, no shield bubble; counter only if actually hit.
            ArmPose parry=new ArmPose(v(-.82,3.64,.78),v(.68,3.62,.80),.08,.90,.48);
            p=idle.blend(parry,clamp(f.tick()/Math.max(1,f.windup())));
            if(f.counterTriggered()&&a>=2)p=p.blend(prep,clamp((a-2)/4.)).blend(hit,clamp((a-6)/3.)).blend(follow,clamp((a-10)/6.));
        }
        if(k==6&&a>=0){double phase=a%20;ArmPose ready=new ArmPose(v(-1.22,4.03,.44),v(1.06,4.32,1.0),-.34,PI-.32,-.28);
            double pulse=Math.sin(PI*clamp((phase+2)/12.));p=p.blend(ready,Math.max(0,pulse));}
        if((k==7||k==8)&&a>=0){
            double phase=k==7?a%12:a>=18?a-18:a;
            double beat=pulse(phase,-1,2.5,5.5),ready=ease((phase-6)/3.)*(1-ease((phase-10)/2.));
            p=p.blend(hit,beat*.95).blend(prep,ready*.68);
        }
        if(f.recovery()>0)p=p.blend(idle,f.recovery());
        return p;
    }

    private record Gait(double z,double lift,double pitch){}
    /** During the 62% stance portion, local heel z decreases by precisely
     * root displacement / modelZScale. Swing is a raised smooth return.
     * This is a kinematic gait, not both knees rotating through a bicycle loop. */
    private static Gait gait(double cycle,int side,double weight){
        double phase=((cycle+(side>0?.5:0))%1+1)%1;
        double stance=.61,half=3.35*stance/(2*1.18);
        if(phase<stance){
            double t=phase/stance;
            double roll=-.22*(1-ease(t/.18))+.27*ease((t-.78)/.22);
            return new Gait((half-2*half*t)*weight,0,roll*weight);
        }
        double t=(phase-stance)/(1-stance),lift=.47*Math.pow(Math.sin(t*PI),1.36)*weight;
        double z=(-half+2*half*ease(t))*weight,pitch=mix(.27,-.22,ease(t))*weight;
        return new Gait(z,lift,pitch);
    }
    /** Analytic two-bone knee, bent forward in sagittal plane. */
    private static Vec3 knee(Vec3 hip,Vec3 ankle){
        Vec3 axis=ankle.subtract(hip);double d=axis.length();if(d<.05)return hip.lerp(ankle,.5);
        Vec3 n=axis.normalize();double l1=1.18,l2=1.16;
        double x=(l1*l1-l2*l2+d*d)/(2*d);x=Math.clamp(x,.12,l1-.015);
        double bend=Math.sqrt(Math.max(.025,l1*l1-x*x));
        Vec3 front=v(0,0,1).subtract(n.scale(n.z)).normalize();if(front.lengthSqr()<.001)front=v(0,0,1);
        return hip.add(n.scale(x)).add(front.scale(bend));
    }
    private static void cronus(Mesh m,Matrix4f root,OlympusBossRenderer.Frame f,ArmPose resolved,double bodyEffort,BodyPose body){
        double effort=bodyEffort;
        int phase=f.phase();
        double cycle=f.walk()/TAU,wave=Math.sin(cycle*TAU),walk=ease(clamp(f.speed()/.28))*body.footWeight();
        double weightTransfer=-.085*walk*Math.pow(Math.abs(Math.cos(cycle*TAU)),6)+.065*walk*Math.abs(Math.sin(cycle*TAU));
        double hipTwist=-.12*wave*walk,hipSway=.085*wave*walk;
        double crouch=body.crouch(),turn=body.turn();
        double breath=.023*Math.sin(f.age()*.095),transition=f.transitionPulse(),tr=f.transitionProgress();
        crouch+=transition*.38;turn+=transition*.20*Math.sin(tr*PI*2);
        double awakening=f.intro()>0?1-ease((f.introProgress()-.25)/.75):0;
        crouch+=awakening*.52;turn+=wave*walk*.085;
        // Foot planted armored legs, hinged knees and layered bronze greaves.
        for(int side:new int[]{-1,1}){
            Gait gait=gait(cycle,side,walk);double lift=gait.lift(),forward=gait.z();
            double heelClear=.11*Math.abs(Math.sin(gait.pitch()));
            Vec3 hip=v(side*.55*Math.cos(hipTwist)+hipSway,2.48-crouch+weightTransfer,-side*.55*Math.sin(hipTwist)),
                heel=v(side*.77,.40+lift+heelClear,forward),knee=knee(hip,heel);
            m.shaft(root,hip,knee,.46,.34,SKIN,8);
            m.shaft(root,hip,hip.lerp(knee,.65),.47,.39,STEEL,8);
            m.gem(root,knee.add(0,0,.22),.40,.42,.24,BRONZE);m.gem(root,knee.add(0,.06,.42),.16,.26,.08,GOLD);
            m.shaft(root,knee,heel,.34,.39,BRONZE,8);
            m.shaft(root,knee.lerp(heel,.24),knee.lerp(heel,.86),.25,.27,STEEL,8);
            m.shaft(root,knee.add(0,.10,.32),heel.add(0,.09,.30),.072,.05,GOLD,6);
            Matrix4f shoe=rt(root,heel,gait.pitch(),side*.065,0);
            m.loft(t(shoe,v(0,-.34,.17)),LEATHER,8,new double[][]{{0,.39,.55,0,.10},{.21,.42,.58,0,.10},{.36,.32,.35,0,-.11}});
            m.loft(t(shoe,v(0,-.32,.20)),BRONZE,8,new double[][]{{0,.42,.57,0,0},{.13,.42,.59,0,.02}});
            for(int z=0;z<3;z++)m.box(shoe,0,-.12-z*.055,.20+z*.115,.32,.035,.04,GOLD);
        }
        Matrix4f torso=rt(root,v(hipSway,-crouch+weightTransfer,0),body.lean()-.24*transition+.24*walk+.08*f.accel()-.14*awakening,turn-hipTwist*.82,body.roll()+wave*walk*.054+.07*f.bank());
        m.loft(torso,LEATHER,8,new double[][]{{2.16,.66,.43,0,0},{2.7,.76,.45,0,0},{3.13,.67,.44,0,0}});
        // Weighted skirt articulated tassets and verdigris/bronze lamellae.
        for(int i=0;i<8;i++){double angle=(i+.5)*TAU/8; Matrix4f t=rt(torso,v(Math.cos(angle)*.72,2.71,Math.sin(angle)*.45),0,PI/2-angle,0);
            double a=(i%2==0?.10:-.05)+.05*wave*walk;
            Vec3 A=v(-.26,0,0),B=v(.26,0,0),C=v(.34,-.86+a,.19),D=v(-.34,-.86+a,.19);
            m.slab(t,A,B,C,D,.07,i%2==0?BRONZE:CLOTH);m.rim(t,new Vec3[]{A,D,C,B},.035,GOLD);
            m.gem(t,v(0,-.56,.18),.10,.17,.05,STEEL);
        }
        // Broad rib cage, shoulder plane and sculpted pectoral panels.
        m.loft(torso,SKIN,8,new double[][]{{2.77,.66,.39,0,0},{3.18,.66,.43,0,0},{3.88,1.13,.58,0,0},{4.36,1.28,.56,0,-.04},{4.56,.84,.45,0,0},{4.7,.36,.33,0,0}});
        m.loft(torso,STEEL,8,new double[][]{{2.83,.71,.46,0,.02},{3.11,.73,.5,0,.01},{3.68,1.01,.63,0,.02},{4.30,1.21,.61,0,0},{4.49,.80,.44,0,.01}});
        for(int side:new int[]{-1,1}){
            Matrix4f pec=rt(torso,v(side*.51,4.03,.51),0,side*.15,side*-.14);
            m.loft(pec,BRONZE,6,new double[][]{{-.34,.27,.12,0,0},{-.16,.54,.27,0,.05},{.14,.53,.26,0,.05},{.39,.30,.12,0,0}});
            m.rim(pec,new Vec3[]{v(-.37,-.16,.29),v(0,-.31,.29),v(.36,-.15,.29)},.051,GOLD);
            m.gem(pec,v(side*.22,.10,.26),.23,.09,.065,STEEL);
            for(int i=0;i<3;i++){double y=3.69-i*.22;
                m.loft(t(torso,v(side*.29,y,.46)),phase>=3&&side==1&&i==1?SKIN:BRONZE,6,new double[][]{{-.10,.27,.10,0,0},{.02,.32,.17,0,.015},{.11,.27,.09,0,0}});
            }
            m.shaft(torso,v(side*.53,3.1,.49),v(side*.84,3.67,.51),.052,.045,GOLD,5);
        }
        m.loft(torso,GOLD,8,new double[][]{{2.75,.77,.55,0,0},{2.96,.79,.56,0,.02}});
        m.gem(torso,v(0,2.86,.58),.23,.25,.12,BRONZE);m.gem(torso,v(0,2.86,.72),.105,.14,.045,phase>=4?EMBER:GOLD);
        m.gem(torso,v(0,3.94,.78),.29,.40,.14,GOLD);m.gem(torso,v(0,3.94,.91),.17,.28,.08,STEEL);m.gem(torso,v(0,3.94,1.00),.095+.05*transition,.19+.1*transition,.055,EMBER);
        for(int k=0;k<7;k++){double a=k*TAU/7;Vec3 at=v(.32*Math.cos(a),3.94+.43*Math.sin(a),.83);m.gem(torso,at,.045,.075,.037,GOLD);}
        // Permanent scars appear in middle phases; the phase-transition clip ejects three-dimensional armor fragments.
        if(phase>=3){for(int k=0;k<4;k++){double y=4.18-k*.22;Vec3 a=v(.40-.06*k,y,.66),b=v(.20+.11*(k%2),y-.15,.66);m.shaft(torso,a,b,.030,.024,EMBER,5);}}
        if(f.transition()>0){for(int k=0;k<14;k++){int side=k%2==0?1:-1;double p=tr*.9+.08*(k%3),rad=.70+3.1*p;
            Vec3 at=v(side*rad,4.28+Math.sin(p*PI)*1.8-(k%4)*.34,(k%3-1)*.54+p*.47);
            Matrix4f shard=rt(torso,at,p*(k+1),p*4,side*p*3);
            m.gem(shard,v(0,0,0),.13+(k%3)*.08,.18,.11,k%2==0?BRONZE:GOLD);
        }}
        // Backward weak point kept visually aligned with the torso, surrounded by a broken seal.
        m.gem(torso,v(0,3.75,-.54),.30,.38,.14,GOLD);m.gem(torso,v(0,3.75,-.68),.14,.22,.07,EMBER);
        // Long heavy cloak, layered real thickness, torn further each phase.
        double capeSway=.12*Math.sin(f.age()*.10)+turn*.20-walk*.24-.13*f.accel();
        for(int i=0;i<7;i++){double x=(i-3)*.32,edge=(i-3)*.53,drop=phase>=3?.7:0;
            Vec3 a=v(x,4.47,-.47),b=v(x+.32,4.47,-.47),c=v(edge+.54,.57+drop+Math.abs(i-3)*.12,-1.04+capeSway+i*.046),
                d=v(edge,.44+drop+Math.abs(i-3)*.24,-1.12+capeSway+.12*Math.sin(i));
            if(phase<4||i!=0&&i!=6){Vec3 mid=a.lerp(d,.66).add(0,0,-.24-.09*Math.sin(f.age()*.08+i));Vec3 mid2=b.lerp(c,.66).add(0,0,-.16-.09*Math.sin(f.age()*.08+i));
                m.slab(torso,a,b,mid2,mid,.065,CLOTH);m.slab(torso,mid,mid2,c,d,.065,CLOTH);
                m.rim(torso,new Vec3[]{a,mid,d,c},i==0||i==6?.049:.023,i==0||i==6?GOLD:LEATHER);
                if(i%2==0)m.shaft(torso,mid.lerp(mid2,.5),d.lerp(c,.5),.022,.013,BRONZE,5); }
        }
        // Skull, long silver sculpted beard, individually layered hair strands.
        Matrix4f head=rt(torso,v(0,4.70+breath,0),body.head(),0,-turn*.25);
        m.loft(head,SKIN,8,new double[][]{{-.12,.27,.25,0,.02},{.10,.32,.32,0,.03},{.27,.48,.39,0,.035},{.78,.49,.40,0,0},{.98,.33,.28,0,-.02}});
        m.loft(head,HAIR,10,new double[][]{{.78,.5,.42,0,-.025},{.96,.44,.37,0,-.05},{1.12,.27,.24,0,-.03}});
        for(int side:new int[]{-1,1}){
            m.gem(head,v(side*.47,.56,.0),.10,.19,.12,SKIN);
            m.box(head,side*.215,.62,.353,.16,.095,.07,STEEL);
            m.box(head,side*.215,.625,.434,.132,.050,.018,EMBER);m.shaft(head,v(side*.085,.632,.462),v(side*.31,.655,.449),.020,.014,WHITE,5);
            m.shaft(head,v(side*.08,.70,.445),v(side*.37,.80,.339),.078,.061,HAIR,6);
            for(int i=0;i<5;i++)m.shaft(head,v(side*(.38+i*.045),.86-i*.09,-.04),v(side*(.53+i*.06),.23-i*.18,-.47-i*.06),.12,.035,HAIR,6);
            m.shaft(head,v(side*.10,.34,.45),v(side*.43,.27,.28),.092,.087,HAIR,7);
            for(int i=0;i<3;i++)m.shaft(head,v(side*(.15+i*.09),.24,.35),v(side*(.10+i*.19),-.46-i*.07,.37-i*.04),.105,.028,HAIR,6);
        }
        m.gem(head,v(0,.49,.43),.092,.165,.12,SKIN);m.loft(t(head,v(0,.12,.35)),HAIR,7,new double[][]{{-.66,0,.03,0,.09},{-.39,.21,.128,0,.06},{-.08,.32,.20,0,.02},{.15,.26,.17,0,0}});
        // Bronze broken crown, taller and sharply articulated, then shed in final phase.
        if(phase<4){
            m.loft(head,GOLD,10,new double[][]{{.86,.54,.47,0,0},{1.0,.57,.48,0,0},{1.06,.49,.44,0,0}});
            for(int i=0;i<9;i++){double a=i*TAU/9;Matrix4f c=rt(head,v(.52*Math.sin(a),1.0,.44*Math.cos(a)),0,a,0);
                m.gem(c,v(0,(i==0?.40:.29),0),.13,i==0?.49:.34,.14,i%2==0?GOLD:BRONZE);
                m.gem(c,v(0,.38,.11),.043,.10,.038,EMBER);}
            m.gem(head,v(0,1.10,.45),.13,.24,.087,phase>=3?EMBER:BRONZE);
        } else m.shaft(head,v(-.31,.83,.34),v(.13,.75,.40),.032,.022,EMBER,5);
        // Arms follow pose-dependent shoulder/elbow/hand chain. Right hand never separates from the weapon.
        ArmPose pose=resolved==null?armPose(f,wave,walk):resolved;
        Vec3 right=pose.right(),left=pose.left();
        double bladePitch=pose.pitch(),bladeYaw=pose.yaw(),bladeRoll=pose.roll();
        for(int side:new int[]{-1,1}){Vec3 s=v(side*1.14,4.36,0),h=side<0?right:left;
            Vec3 e=s.lerp(h,.48).add(side*.44,-.17,-.12);
            m.shaft(torso,s,e,.43,.35,SKIN,8);m.shaft(torso,e,h,.35,.25,SKIN,8);
            m.gem(torso,s.lerp(e,.58).add(0,-.07,.16),.30,.37,.21,SKIN);
            // Layered pauldron with chipped silhouette in late phase.
            if(phase<3||side<0){
                Matrix4f p=rt(torso,s,0,0,side*-.36);
                m.loft(p,STEEL,8,new double[][]{{-.36,.56,.63,0,0},{-.10,.76,.71,side*.08,0},{.32,.65,.60,side*.10,0},{.61,.35,.36,side*.10,0}});
                m.loft(p,BRONZE,8,new double[][]{{-.23,.65,.65,side*.04,0},{.07,.78,.70,side*.1,0},{.36,.56,.60,side*.12,0},{.57,.35,.35,side*.13,0}});
                m.loft(p,GOLD,8,new double[][]{{-.40,.58,.65,0,0},{-.25,.68,.70,side*.05,0}});
                m.gem(p,v(side*.65,.29,.02),.38,.48,.35,STEEL);
                m.gem(p,v(side*.77,.55,.01),.19,.55,.25,GOLD);
                for(int i=0;i<4;i++){double yy=-.28-i*.17;Vec3 a=v(side*.29,yy,.53-i*.022),b=v(side*.75,yy+.16,.53-i*.022),c=v(side*.98,yy-.02,.34-i*.03),d=v(side*.46,yy-.28,.49-i*.02);m.slab(p,a,b,c,d,.10,i%2==0?BRONZE:STEEL);m.rim(p,new Vec3[]{a,d,c},.035,GOLD);}
                if(side>0){for(int k=0;k<7;k++){double a=(k+1)*TAU/9,b=(k+1.8)*TAU/9;Vec3 u=v(Math.cos(a)*.40,.03+Math.sin(a)*.40,.72),z=v(Math.cos(b)*.40,.03+Math.sin(b)*.40,.72);m.shaft(p,u,z,.075,.065,GOLD,6);}}
                else {m.gem(p,v(side*.64,.40,.50),.16,.35,.14,EMBER);}
            }else{
                m.shaft(torso,s.add(0,0,.27),e.add(0,0,.24),.1,.06,EMBER,6);
            }
            m.shaft(torso,e.lerp(h,.26),e.lerp(h,.88),.35,.27,STEEL,8);
            m.shaft(torso,e.lerp(h,.28),e.lerp(h,.40),.36,.35,GOLD,8);
            m.shaft(torso,e.lerp(h,.78),e.lerp(h,.93),.29,.28,GOLD,8);
            m.gem(torso,h,.26,.29,.25,LEATHER);
            for(int i=0;i<3;i++)m.box(torso,h.x+(i-1)*.09,h.y+.02,h.z+.23,.037,.14,.025,BRONZE);
        }
        Matrix4f scythe=rt(torso,right,bladePitch,bladeYaw,bladeRoll);
        m.shaft(scythe,v(0,-2.32,0),v(0,2.38,0),.108,.095,STEEL,8);
        m.shaft(scythe,v(0,-.42,0),v(0,.45,0),.142,.137,LEATHER,8);
        for(double y:new double[]{-2.28,-1.72,-.56,.56,1.40,2.05,2.31})m.shaft(scythe,v(0,y-.08,0),v(0,y+.08,0),.165,.165,GOLD,8);
        m.gem(scythe,v(0,-2.35,0),.18,.30,.18,BRONZE);
        m.gem(scythe,v(0,2.33,0),.28,.36,.25,GOLD);
        // Compound-curved sickle, raised spine and sharpened faceted edge. Real 3D cross section.
        int n=20;Vec3[] outer=new Vec3[n+1],inner=new Vec3[n+1],ridge=new Vec3[n+1];
        for(int i=0;i<=n;i++){double a=i/(double)n;
            double x=4.60*a,y=2.43+1.34*Math.sin(PI*a*.92)-2.24*a*a;
            double width=.86*Math.pow(1-a,.58)+.04;
            outer[i]=v(x,y+width*.38,0);inner[i]=v(x-.13*Math.sin(PI*a),y-width*.70,0);ridge[i]=v(x,y+width*.03,.15*Math.pow(1-a,.34)+.015);}
        for(int i=0;i<n;i++){
            Vec3 a=outer[i],b=outer[i+1],c=ridge[i+1],d=ridge[i],e=inner[i],g=inner[i+1];
            m.q(scythe,a,b,c,d,STEEL);m.q(scythe,d,c,g,e,SILVER);
            Vec3 edge1=e.lerp(d,.14),edge2=g.lerp(c,.14);m.q(scythe,e,g,edge2,edge1,EMBER);
            m.q(scythe,a,v(a.x,a.y,-.035),v(b.x,b.y,-.035),b,GOLD);
            m.q(scythe,v(a.x,a.y,-.035),v(d.x,d.y,-d.z),v(c.x,c.y,-c.z),v(b.x,b.y,-.035),STEEL);
            m.q(scythe,v(d.x,d.y,-d.z),e,g,v(c.x,c.y,-c.z),SILVER);
            m.shaft(scythe,e,g,.044*(1-i/(double)n)+.012,.044*(1-(i+1)/(double)n)+.008,EMBER,5);
        }
        for(int i=2;i<n-1;i+=3)m.gem(scythe,v(ridge[i].x,ridge[i].y,ridge[i].z+.02),.075,.055,.035,EMBER);
        // Carved clockwork immediately above the grip rather than generic oversized halo.
        m.gem(scythe,v(.07,2.1,.21),.23,.24,.10,BRONZE);m.gem(scythe,v(.07,2.1,.32),.081,.12,.029,EMBER);
    }
    private static void chaos(Mesh m,Matrix4f root,OlympusBossRenderer.Frame f,double bodyEffort,BodyPose body,double orbitPhase){
        int phase=f.phase();double age=f.age(),e=bodyEffort,wave=Math.sin(age*.114);
        double trans=f.transitionPulse(),tp=f.transitionProgress(),glide=clamp(f.speed()*1.85),awakening=f.intro()>0?ease(f.introProgress()):1;
        double rise=.25+.12*wave*(1-glide)+body.rise()+trans*.75;
        double opening=(phase*.08+e*.30+body.open()+trans*.64)*awakening+.09;
        // Integrate angular velocity, never multiply current effort by absolute
        // age. That used to swing the orbit by multiple full turns in a tick.
        double hum=orbitPhase;
        Matrix4f center=t(root,v(0,2.08+rise,0)).rotateZ((float)(.025*wave+body.turn()+.34*f.bank()))
            .rotateX((float)(body.lean()+.25*glide+.18*f.accel()));
        // Unlit singularity: smooth faceted, actual occluding solid center. An iris
        // of shell plates leaves gaps exposing the starless core around center.
        m.gem(center,v(0,0,0),1.08,1.12,.97,VOID);
        m.gem(center,v(0,.05,.85),.58,.72,.24,VOID);
        // Irregular broken event-horizon lip with star-blue underlayer, not a uniform neon ring.
        for(int j=0;j<18;j++){if(j%7==4||j%11==7)continue;double a=j*TAU/18,b=(j+.77)*TAU/18;
            Vec3 x=v(.73*Math.cos(a),.87*Math.sin(a),.99),y=v(.73*Math.cos(b),.87*Math.sin(b),.99),z=v(.84*Math.cos(b),.98*Math.sin(b),.87),w=v(.84*Math.cos(a),.98*Math.sin(a),.87);
            m.slab(center,x,y,z,w,.06,NEBULA);m.shaft(center,x,y,.046,.023,j%4==0?WHITE:PURPLE,5);
        }
        for(int i=0;i<8;i++){
            double a=i*TAU/8+hum*.10;Matrix4f g=rt(center,v(Math.sin(a)*.9,0,Math.cos(a)*.85),0,a,0);
            double gap=opening*(.7+.25*Math.sin(age*.09+i));
            Vec3 A=v(-.32,.53+gap,.06),B=v(.32,.53+gap,.06),C=v(.22,-.73-gap,.13),D=v(-.22,-.73-gap,.13);
            if(phase<4||i%3!=1){
                m.slab(g,A,B,C,D,.23,i%3==0?NEBULA:STAR);m.rim(g,new Vec3[]{A,B,C},.060,VIOLET);m.rim(g,new Vec3[]{D,C},.046,PURPLE);
                m.gem(g,v(0,.48,.19),.23,.36,.16,NEBULA);
                m.gem(g,v(0,.16,.20),.08,.24,.055,NEBULA);
            }
        }
        // Floating crown / face: recognizable piercing eyes from every orientation,
        // pointed brow and elongated faceted neck shape, layered galaxy material.
        Matrix4f head=rt(center,v(0,1.48+opening*.32,.09),-.06*e,0,.025*wave);
        m.loft(head,STAR,8,new double[][]{{-.44,.18,.19,0,0},{-.13,.52,.44,0,.02},{.39,.75,.59,0,-.03},{.72,.56,.42,0,0},{1.02,.30,.25,0,0}});
        m.loft(head,VOID,8,new double[][]{{-.22,.34,.34,0,.08},{.24,.5,.4,0,.08},{.45,.42,.4,0,.05}});
        for(int side:new int[]{-1,1}){
            m.gem(head,v(side*.42,.44,.40),.24,.24,.15,VOID);
            m.slab(head,v(side*.03,.17,.64),v(side*.50,.34,.58),v(side*.42,.43,.59),v(side*.07,.27,.67),.055,PURPLE);
            m.shaft(head,v(side*.045,.23,.69),v(side*.42,.36,.64),.060,.028,WHITE,5);
            m.gem(head,v(side*.45,.37,.02),.23,.63,.28,VIOLET);
            m.shaft(head,v(side*.34,.47,.30),v(side*.72,.95,-.05),.14,.045,STAR,6);
            m.shaft(head,v(side*.55,.75,.13),v(side*.95,1.48,-.12),.12,.006,PURPLE,6);
            m.gem(head,v(side*.64,.90,-.06),.22,.48,.27,STAR);
        }
        m.gem(head,v(0,.57,.53),.12,.23,.07,NEBULA);
        // Three independent orbital shells, angled, depth-occluding solid arc segments.
        for(int ring=0;ring<3;ring++){
            double radius=1.45+ring*.54+opening*.65+trans*(.27+ring*.3);
            Matrix4f orbit=new Matrix4f(center).rotateY((float)(hum*(ring%2==0?1:-1)+ring*1.9))
                .rotateZ((float)(.52+ring*.85+trans*.75+body.orbitTilt())).rotateX((float)(ring*.44+.19+tp*.5));
            int count=ring==0?20:26;
            for(int i=0;i<count;i++){
                int gap=(i+ring*5+phase)%count;
                if(gap<3||gap>count-4||i%9==5)continue;
                double a=i*TAU/count,b=(i+.82)*TAU/count,r=radius*(1+.045*Math.sin(i*1.72));
                double w=.10+ring*.05;
                Vec3 A=v(Math.cos(a)*(r-w),0,Math.sin(a)*(r-w)),B=v(Math.cos(b)*(r-w),0,Math.sin(b)*(r-w)),
                    C=v(Math.cos(b)*(r+w),.04,Math.sin(b)*(r+w)),D=v(Math.cos(a)*(r+w),.04,Math.sin(a)*(r+w));
                m.slab(orbit,A,B,C,D,.14,ring==2?STAR:VIOLET);
                m.shaft(orbit,D,C,.046,.031,ring==1?WHITE:PURPLE,5);
                if(i%3==0){Vec3 point=v(Math.cos(a)*(r+w+.42+ring*.09),.15*Math.sin(i),Math.sin(a)*(r+w+.42+ring*.09));m.slab(orbit,D,C,point,point,.09,STAR);m.shaft(orbit,D,point,.028,.012,PURPLE,5);}
                if(i%4==0)m.gem(orbit,D.add(0,.11,0),.095,.10,.09,NEBULA);
            }
        }
        // An unnatural long mantle with real depth: six curved, interlocked angular
        // fins. No simple flat pair of wings. Their silhouettes unfold with casts.
        double stretch=(1+.12*phase+body.stretch()+trans*.5)*(.24+.76*awakening);
        for(int side:new int[]{-1,1})for(int fin=0;fin<3;fin++){
            double flare=body.flare()+body.flutter()*Math.sin(age*.22+fin)-.43*glide+side*.16*f.bank();
            Matrix4f wing=rt(center,v(side*.92,.62-fin*.33,-.34),body.wingPitch(),side*(.13+fin*.66+e*.14+flare),side*(.20+fin*.19+flare)+f.bank()*.19);
            Vec3 previousTop=v(0,.26,.04),previousBottom=v(0,-.27,-.05);
            int steps=8;
            for(int i=1;i<=steps;i++){
                double q=i/(double)steps,k=q*q;
                double x=side*stretch*(q*(fin==0?4.1:2.9+.29*fin));
                double y=(fin==0?.90:fin==1?.21:-.82)*q+1.05*Math.sin(q*PI)*(.50+fin*.10);
                double wiggle=.15*Math.sin(age*.11-q*4+fin*1.6)*q;
                double width=(1-q)*(.68+fin*.18)+.045;
                Vec3 top=v(x,y+width+wiggle,-.20*k),bottom=v(x,y-width+wiggle,.19*k+Math.sin(q*PI)*.28);
                if(phase<4||i!=5||fin==0){m.slab(wing,previousTop,top,bottom,previousBottom,.09,fin==1||i%3==2?NEBULA:STAR);
                    m.shaft(wing,previousTop,top,.064*(1-q)+.019,.037,PURPLE,5);
                    Vec3 fracture=previousTop.lerp(previousBottom,.39),fracture2=top.lerp(bottom,.60);m.shaft(wing,fracture.add(0,0,.04),fracture2.add(0,0,.04),.022,.014,WHITE,5);
                    if(i%3!=0){Vec3 seam1=previousTop.lerp(previousBottom,.18),seam2=top.lerp(bottom,.32);m.slab(wing,seam1,top,seam2,fracture,.016,NEBULA);}
                    if(i%2==0)m.shaft(wing,previousBottom,bottom,.043,.022,VIOLET,5);
                    if(i%2==1&&i>1){Vec3 tooth=top.add(side*.32,.45*(1-q)+.14,.10);m.slab(wing,previousTop,top,tooth,tooth,.09,STAR);m.shaft(wing,top,tooth,.039,.009,WHITE,5);}
                    if(i>2&&i%2==0)m.gem(wing,top.add(0,.08,0),.060,.09,.06,WHITE);}
                previousTop=top;previousBottom=bottom;
            }
        }
        // Split tapering tail, stone fragments with corona not free-floating dots.
        for(int k=0;k<6;k++){double a=k*TAU/6-hum*.27;
            Vec3 p=v(Math.cos(a)*.64,-.76,Math.sin(a)*.60),
                q=v(Math.cos(a+.42)*.44,-1.43-.20*Math.sin(age*.12+k),Math.sin(a+.42)*.44);
            m.shaft(center,p,q,.22,.042,STAR,6);m.shaft(center,p.add(0,.04,.13),q,.032,.007,NEBULA,5);
            double x=Math.cos(a+hum)*(.85+opening),z=Math.sin(a+hum)*(.85+opening);
            m.gem(center,v(x,-1.18+.13*wave,z),.15,.28,.16,VIOLET);
        }
        // Broken outer angular shards orbit different elevations. Phase 5 glints white
        // like an accretion event, with no overhead clutter in phase 1.
        for(int i=0;i<5+phase;i++){double a=i*2.399963+hum*.36,rad=2.0+.32*(i%3)+opening;
            Matrix4f shard=rt(center,v(Math.cos(a)*rad,.48*Math.sin(a*1.7)+.47*(i%3),Math.sin(a)*rad),a*.35,a,a*.2);
            m.gem(shard,v(0,0,0),.27,.59,.21,i%2==0?STAR:NEBULA);
            m.gem(shard,v(0,.04,.16),.041,.24,.035,phase>=5?WHITE:PURPLE);
        }
    }
}

