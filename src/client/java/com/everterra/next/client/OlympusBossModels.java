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
    // Reference-based 12-block primordial incarnation. One continuous living
    // rig: creation (right, ivory/gold/cyan), annihilation (left, obsidian/red),
    // a miniature universe, a faceless crowned void and four spectral arms.
    // No imported rigid 316k-triangle mesh, no visible ball-and-socket joints.
    private static BossCastChoreography.Joint flightJoint(BossCastChoreography.Joint j,int side,int tier,com.everterra.next.boss.ChaosFlightDynamics.Cue f,double age,double weight){
        double g=f.glide(),forward=f.forward(),bank=side*(f.lateral()+.45*f.turn()),a=age*.074-tier*.81+side*.74;
        // Forward flight closes the main hands and sweeps the spectral
        // appendages behind the shoulder line. Sideways flight spreads the
        // leading arm while its opposite trails as a rudder.
        double sweep=weight*g;
        double lift=(tier==0?.32:.14)*sweep+.14*bank*weight+.075*Math.sin(a)*weight;
        double fan=(tier==0?.48:.52)*sweep+.18*bank*weight+.070*Math.cos(a)*weight;
        double twist=(.27*forward-.19*bank)*weight+.065*Math.sin(a-.65)*weight;
        double elbow=(-.14+.22*Math.abs(bank))*sweep+.095*Math.sin(a-1.20)*weight;
        double wrist=(-.28*forward+.12*bank)*weight+.13*Math.sin(a-1.70)*weight;
        double grip=(tier==0?.32:.15)*sweep+.08*Math.cos(a-1.40)*weight;
        return new BossCastChoreography.Joint(Math.clamp(j.lift()+lift,-.15,2.25),Math.clamp(j.fan()+fan,-.40,1.32),Math.clamp(j.twist()+twist,-.88,.88),Math.clamp(j.elbow()+elbow,.53,2.00),Math.clamp(j.wrist()+wrist,-.88,.88),Math.clamp(j.grip()+grip,.04,.96));
    }
    static void drawChaosOrigin(PoseStack.Pose pose,VertexConsumer consumer,OlympusBossRenderer.Frame f){drawChaosOrigin(pose,consumer,f,true,0);}
    static void drawChaosOrigin(PoseStack.Pose pose,VertexConsumer consumer,OlympusBossRenderer.Frame f,boolean highDetail,int pass){drawChaosOrigin(pose,consumer,f,highDetail,pass,v(0,6,18));} static void drawChaosOrigin(PoseStack.Pose pose,VertexConsumer consumer,OlympusBossRenderer.Frame f,boolean highDetail,int pass,Vec3 eye){
        drawChaosOrigin(pose,consumer,f,highDetail,pass,eye,com.everterra.next.boss.ChaosFlightDynamics.Cue.REST);
    }
    /** Flight is not a walking cycle: a directional momentum estimate controls
     * the center of mass, arm streamlines and lagging lower cosmic body. */
    static void drawChaosOrigin(PoseStack.Pose pose,VertexConsumer consumer,OlympusBossRenderer.Frame f,boolean highDetail,int pass,Vec3 eye,com.everterra.next.boss.ChaosFlightDynamics.Cue flight){
        if(flight==null)flight=com.everterra.next.boss.ChaosFlightDynamics.Cue.REST;
        Mesh m=new Mesh(pose,consumer,LightCoordsUtil.pack(Math.max(13,LightCoordsUtil.block(f.light())),LightCoordsUtil.sky(f.light())),f.hurt()>0?0xffe2ed:0xffffff,true,highDetail,pass);m.eye=eye;
        double age=f.age(),grow=f.intro()>0?ease(f.introProgress()):1,death=clamp(f.death()/20.),phase=f.phase(),cast=f.casting()?f.effort():0;
        double transition=f.transitionPulse(),pulse=0;
        var choreo=BossCastChoreography.chaos(f,0);
        if(f.casting())for(int hit:com.everterra.next.boss.ChaosOriginLaw.get(f.attack()).impacts())pulse=Math.max(pulse,pulse(f.tick(),hit-3,3,10));
        double glide=flight.glide(),breath=Math.sin(age*.067),cycle=age*.083;
        double forward=flight.forward(),sideways=flight.lateral(),climb=flight.vertical(),turn=flight.turn(),acceleration=flight.acceleration();
        double moveWeight=1-.78*ease(cast);
        // Hover has a slow breathing sway when stationary. Higher speeds
        // suppress the bob and turn the long silhouette into a gliding mass.
        Matrix4f root=I().rotateY((float)Math.toRadians(-f.yaw()));
        root.translate(0,(float)((.15*breath+.035*Math.sin(age*.107))*(1-.8*glide)-.30*death),0);
        double flightPitch=(.28*forward+.13*acceleration-.14*climb)*moveWeight;
        double flightRoll=(-.26*sideways-.13*turn)*moveWeight;
        Matrix4f torso=rt(root,v(.10*sideways*moveWeight,7.0+.13*glide+.15*climb+choreo.rise()-choreo.crouch()*.30,.16*forward*moveWeight),
            .025+.026*breath+flightPitch+choreo.lean(),
            -.17*turn*moveWeight+.035*Math.sin(age*.055)*(1-glide)+choreo.turn(),
            flightRoll+.027*Math.sin(age*.09)*(1-glide)+choreo.roll());
        double open=.06+.06*(phase-1)+.12*cast+.20*choreo.bloom()+.35*transition+.9*death;
        double scale=(.22+.78*grow)*(f.chaosShift()>0?.18+.82*Math.abs(f.chaosShift()-9)/9.:1);
        torso.scale((float)scale);

        // The renderer submits these two passes separately. Partition the
        // traversal at the same spectral boundaries used by qMapped; skip
        // the non-matching geometry *before* any vertex or primitive work.
        if(pass!=2){
        // Monumental, broken two-tone rings behind the back. Extruded sections
        // are separated by intentional gaps, with a thin luminous inner track.
        for(int k=0;k<2;k++){
            Matrix4f ring=rt(torso,v(0,.30,-1.20-k*.28),.14+k*.18,.10*Math.sin(age*.018+k),.05*Math.sin(age*.025+k)+.12*k);
            double r=3.25+k*.62+open*.17;
            for(int i=0;i<20;i++){
                if((i+k*3)%6==1||(i+k)%11==6)continue;
                double a=i*TAU/20+age*.012*(k==0?1:-1),b=a+TAU/20*.75;
                int color=Math.cos((a+b)*.5)<0?GOLD:STEEL,edge=color==GOLD?SILVER:EMBER;
                Vec3 A=v(Math.cos(a)*(r-.16),Math.sin(a)*(r-.16),0),B=v(Math.cos(b)*(r-.16),Math.sin(b)*(r-.16),0),C=v(Math.cos(b)*(r+.14),Math.sin(b)*(r+.14),0),D=v(Math.cos(a)*(r+.14),Math.sin(a)*(r+.14),0);
                m.slab(ring,A,B,C,D,.16,color);m.shaft(ring,A.add(0,0,.10),B.add(0,0,.10),.035,.030,edge,6);m.shaft(ring,C.add(0,0,.10),D.add(0,0,.10),.025,.022,color==GOLD?HAIR:EMBER,5);
                if(i%3==0)m.gem(rt(ring,D,0,a,a),v(0,0,0),.15,.28,.14,color==GOLD?GOLD:VIOLET);
            }
        }

        // Deep cosmic torso is continuous beneath the asymmetrical armor.
        m.chestShell(torso);
        m.loft(torso,VOID,16,new double[][]{{1.65,.59,.45,0,0},{2.13,.52,.44,0,0},{2.53,.42,.39,0,.02}});
        // Build each side of the chest from irregular but coherent beveled
        // masonry. The shoulder, waist and back colors never swap sides.
        for(int side:new int[]{-1,1}){
            boolean creation=side<0;int shell=creation?SILVER:STEEL,edge=creation?GOLD:EMBER,inner=creation?HAIR:EMBER;
            m.gem(torso,v(side*1.26,.74,.35),.65,.80,.54,creation?HAIR:VOID);
            for(int row=0;row<4;row++){
                double y=1.27-row*.71,xx=side*(row==0?1.42:row==3?.80:1.30);
                Matrix4f a=rt(torso,v(xx,y,.53),.08*row,side*(.19+row*.06),side*.08*Math.sin(row*2));
                plate(m,a,v(side*.17,.05,.04),.47-row*.034,.32,.24,shell,edge,inner,row);
                plate(m,a,v(-side*.29,-.10,.10),.25,.24,.20,creation?BRONZE:STEEL,edge,inner,row+2);
                if(row<3)plate(m,a,v(side*.60,-.02,-.20),.27,.31,.25,shell,edge,inner,row+4);
                // Dark material stays dark; only fine fractures emit red.
                m.rim(a,new Vec3[]{v(side*.35,.21,.31),v(-side*.06,.07,.34),v(side*.02,-.14,.35),v(-side*.32,-.22,.29)},.025,inner);
            }
            for(int j=0;j<3;j++){Matrix4f collar=rt(torso,v(side*(.67+j*.33),1.48+j*.03,.40-j*.09),.14*j,side*.17,-side*(.20+j*.11));plate(m,collar,v(0,0,0),.28,.24,.18,shell,edge,inner,j+19);}
            for(int row=0;row<3;row++){
                Matrix4f back=rt(torso,v(side*(1.10-row*.14),.9-row*.76,-.66),0,side*.16,-side*.12);
                plate(m,back,v(0,0,0),.48,.30,.17,shell,edge,inner,row);
            }
        }
        // A miniature galaxy at the chest, physically modeled and rotating:
        // black sphere, lensed inner lip, incandescent spiral filaments,
        // turbulent orbital material. Do not render the void as a pale orb.
        Matrix4f core=rt(torso,v(0,.20,.21),.025*Math.sin(age*.03),0,0);
        galaxy(m,core,age,.83+.04*open,pulse);chestLip(m,torso,age,pulse);m.shaftOpen(torso,v(0,1.01,.78),v(.03,1.62,.65),.038,.022,PURPLE,6);m.shaftOpen(torso,v(.03,1.62,.65),v(0,2.12,.44),.023,.016,HAIR,5);
        for(int side:new int[]{-1,1}){
            int rim=side<0?GOLD:EMBER;
            m.rim(torso,new Vec3[]{v(side*.32,1.48,.82),v(side*1.14,1.17,.85),v(side*1.38,.24,.84),v(side*.96,-.76,.81),v(side*.40,-1.45,.66)},.038,rim);
        }

        // The face is an open aperture, not a head with eyes. Floating crystal
        // crown surrounds the upper silhouette without exposing a neck hinge.
        Matrix4f neck=rt(torso,v(0,2.04,.03),choreo.gaze()*.32+.08*Math.sin(age*.048)-flightPitch*.45,-choreo.turn()*.14+.12*turn*moveWeight,choreo.roll()*.20-flightRoll*.28);m.loft(neck,VOID,12,new double[][]{{-.19,.46,.40,0,0},{.15,.42,.38,0,0},{.42,.38,.34,0,.02}});Matrix4f head=rt(neck,v(0,.49+open*.12,.05),choreo.gaze()*.82+.05*Math.sin(age*.047)-flightPitch*.40,-.36*choreo.turn()+.05*Math.sin(age*.051)+.11*turn*moveWeight,-.24*choreo.roll()+.035*Math.sin(age*.06)-flightRoll*.35);
        m.loft(head,STAR,18,new double[][]{{-.68,.37,.33,0,.02},{-.38,.57,.48,0,.03},{.24,.67,.54,0,-.02},{.62,.49,.43,0,-.05},{.90,.25,.22,0,-.11}});
        m.gem(head,v(0,.08,.51),.53,.75,.20,VOID);
        for(int n=0;n<36;n++){
            double a=n*TAU/36,b=(n+1)*TAU/36,rr=1+.08*Math.sin(n*2.17+age*.13);
            Vec3 A=v(.57*Math.cos(a)*rr,.76*Math.sin(a)*rr+.08,.57+.07*Math.sin(a*3)),B=v(.57*Math.cos(b)*(1+.07*Math.sin((n+1)*2.17+age*.13)),.76*Math.sin(b)+.08,.57+.07*Math.sin(b*3));
            m.shaft(head,A,B,.034+(n%3==0?.020:0),.027,n%4==0?WHITE:PURPLE,5);
            if(n%6==0)m.shaft(head,A,A.scale(1.16).add(0,.02,-.02),.026,.007,VIOLET,5);
        }
        for(int i=0;i<13;i++){
            double a=-PI*.85+i*(PI*1.7/12);double side=Math.sin(a),y=.72+.61*Math.cos(a),z=.05-.15*Math.abs(side);
            Matrix4f shard=rt(head,v(side*(.66+.09*Math.sin(i*1.8)),y+.12*Math.sin(age*.065+i),z),.13*Math.sin(i),.30*side,-side*.35);
            int material=i%4==0?PURPLE:i<6?GOLD:i>7?SILVER:HAIR;
            m.gem(shard,v(0,.18,0),.13+(i%3)*.023,.35+(i%4)*.10,.12,material);
            if(i%3==0)m.gem(shard,v(0,.35,.08),.055,.18,.05,WHITE);
        }
        // The sovereign uppermost crystal and suspended sub-crown.
        m.gem(rt(head,v(0,1.61,.01),0,.20,.02),v(0,0,0),.25,.63,.23,GOLD);
        m.gem(head,v(0,1.64,.17),.15,.42,.09,HAIR);
        for(int side:new int[]{-1,1}){m.gem(head,v(side*.88,.91,-.05),.14,.40,.15,side<0?GOLD:VIOLET);m.gem(head,v(side*1.02,.46,-.16),.12,.29,.13,side<0?SILVER:STEEL);}

        }
        // Six individually articulated arms: two solid armored, four spectral
        // continuous star-filled limbs. Main shoulders/forearms overlay the
        // energy flesh with fitted block plates; elbow/knee gaps are covered.
        for(int k=0;k<6;k++){
            int side=k%2==0?-1:1,tier=k/2;boolean creation=side<0,primary=tier==0;
            if(pass==1&&!primary||pass==2&&primary)continue;
            m.spectral=!primary;var phrase=BossCastChoreography.chaos(f,tier);var joint=creation?phrase.left():phrase.right();
            double spectralScale=primary?1:.64+.05*(phase-1);
            double sx=side*(primary?1.72+open*.18:1.52+tier*.24),sy=primary?.84:1.06-(tier-1)*1.43,sz=primary?.03:-.75-tier*.28;
            joint=flightJoint(joint,side,tier,flight,age,moveWeight);
            var kin=ChaosArmRig.matrices(torso,side,tier,sx,sy,sz,spectralScale,joint,0,cycle,age);
            Matrix4f shoulder=kin.shoulder(),upper=kin.upper(),elbow=kin.elbow(),fore=kin.fore(),wrist=kin.wrist();
            Vec3 sp=kin.joints().shoulder();            int tissue=primary?(creation?HAIR:VOID):PURPLE,plate=creation?SILVER:STEEL,edge=creation?GOLD:EMBER,glow=primary?(creation?HAIR:EMBER):WHITE;
            // Tangent-continuous attachment from torso, not floating mechanical joints.
            m.shaft(torso,v(side*1.16,sy,sz*.58),sp,primary?.60:.33,primary?.53:.30,tissue,14);
            m.gem(shoulder,v(0,-.05,0),primary?.70:.37,primary?.75:.42,primary?.58:.35,tissue);
            if(primary){
                plate(m,shoulder,v(side*.31,.28,.14),.59,.34,.48,plate,edge,glow,0);
                plate(m,shoulder,v(side*.54,.08,-.22),.37,.30,.46,creation?BRONZE:STEEL,edge,glow,1);
                plate(m,shoulder,v(side*.52,.56,.04),.34,.20,.36,plate,edge,glow,2);
                plate(m,shoulder,v(-side*.24,.27,.30),.31,.29,.36,plate,edge,glow,3);
                for(int j=0;j<5;j++){Matrix4f shard=rt(shoulder,v(side*(.08+j*.15),.44-j*.12,.46+.07*Math.sin(j*2.6)),.10*Math.sin(j),side*.10*j,-side*.11*j);plate(m,shard,v(0,0,0),.18+(j%2)*.04,.19,.17,creation?SILVER:STEEL,edge,glow,j+11);}
            }

            m.loft(upper,tissue,16,new double[][]{{.55,.43,.40,0,0},{.10,.47,.42,0,0},{-.48,.42,.36,0,0},{-1.18,.33,.29,0,0}});
            if(primary)armArmor(m,upper,plate,edge,glow,creation,0);
            else energyVeins(m,upper,age,k,1.2,tissue);

            m.gem(elbow,v(0,-.04,0),.40,.50,.36,tissue);

            m.loft(fore,tissue,16,new double[][]{{.38,.34,.32,0,0},{.11,.48,.40,0,0},{-.41,.48,.41,0,0},{-.98,.35,.30,0,0},{-1.23,.29,.27,0,0}});
            if(primary){armArmor(m,fore,plate,edge,glow,creation,1);plate(m,elbow,v(0,-.13,.28),.38,.28,.20,plate,edge,glow,8);}
            else energyVeins(m,fore,age,k+5,1.35,tissue);

            if(primary)wrist.scale(1.12f);m.gem(wrist,v(0,-.15,0),primary?.35:.28,primary?.45:.35,primary?.29:.25,tissue);
            if(primary)plate(m,wrist,v(0,-.10,.07),.35,.32,.25,plate,edge,glow,10);
            else m.rim(wrist,new Vec3[]{v(-.23,-.05,.23),v(0,-.21,.28),v(.23,-.05,.23)},.035,WHITE);
            for(int j=0;j<5;j++){
                // Independent MCP, PIP and DIP hinges. Thumb gets its own
                // sideways saddle-joint and different phalange lengths.
                boolean thumb=j==(side<0?0:4);
                double digit=(j-2),xx=digit*(primary?.126:.112),grip=Math.clamp((primary?joint.grip():.37+joint.grip()*.58)+.06*Math.sin(age*.12+j+tier),0,1);
                double len=thumb?.82:j==0||j==4?.84:1.;
                double baseBend=.10+.78*grip+.12*Math.sin(age*.11+j+tier);
                Matrix4f proximal=rt(wrist,v(xx,primary?-.34:-.27,.065),baseBend,thumb?side*.37:0,.20*digit*(1-.38*grip));
                Vec3 p0=v(0,0,0),p1=v(0,-.19*len,0);
                m.shaft(proximal,p0,p1,.084,.074,tissue,6);
                Matrix4f middle=rt(proximal,p1,.19+.85*grip,thumb?-side*.11:0,.035*digit*grip);
                Vec3 p2=v(0,-.16*len,0);
                m.gem(middle,v(0,0,0),.077,.080,.073,tissue);m.shaft(middle,p0,p2,.072,.060,tissue,6);
                Matrix4f distal=rt(middle,p2,.18+.63*grip,0,-.025*digit*grip);
                Vec3 p3=v(0,-.14*len,0);
                m.gem(distal,v(0,0,0),.061,.067,.058,tissue);m.shaft(distal,p0,p3,.059,.031,tissue,6);
                if(primary){
                    m.crystalLobe(proximal,.075,.091,.075,j+1,plate,edge);m.crystalLobe(middle,.060,.070,.062,j+7,plate,edge);m.crystalLobe(distal,.047,.060,.050,j+13,plate,edge);
                    m.shaftOpen(proximal,v(0,0,.075),p1.add(0,0,.065),.015,.010,glow,5);
                }else{
                    m.shaftOpen(proximal,p0.add(0,0,.065),p1.add(0,0,.065),.017,.011,WHITE,5);
                    m.shaftOpen(middle,p0.add(0,0,.059),p2.add(0,0,.047),.014,.009,WHITE,5);
                    m.shaftOpen(distal,p0.add(0,0,.045),p3.add(0,0,.030),.013,.007,WHITE,5);
                }
            }
        }
        m.spectral=false;
        Matrix4f lowerBody=new Matrix4f(torso).translate(0,-1.56f,0)
            .rotateX((float)(-.19*choreo.lean()+(.21*forward+.09*acceleration)*moveWeight+.075*Math.sin(age*.08)*(1-glide)))
            .rotateY((float)(-.42*choreo.turn()+.17*turn*moveWeight+.07*Math.sin(age*.055)))
            .rotateZ((float)(-.38*choreo.roll()-(.17*sideways+.08*turn)*moveWeight+.055*Math.sin(age*.07)*(1-glide)))
            .translate(0,1.56f,0);
        // dark fractured matter, double twisting energy ribbons and detached
        // crystalline chips; movement reads as levitation and flowing mass.
        if(pass!=2){
        m.loft(lowerBody,STAR,18,new double[][]{{-1.62,1.11,.78,0,0},{-2.38,1.16,.74,0,0},{-3.12,.94,.63,.05,0},{-4.16,.60,.46,-.04,0},{-5.44,.21,.20,0,0}});
        for(int layer=0;layer<3;layer++){
            double radius=1.28-layer*.12;
            for(int j=0;j<15;j++){
                double a=j*TAU/15+layer*1.2+age*.012*(layer%2==0?1:-1),y=-2.0-layer*.88-.30*Math.sin(a*2+age*.055);
                double r=radius*(1+.19*Math.sin(a*3+j));Vec3 at=v(Math.cos(a)*r,y,Math.sin(a)*r);
                Matrix4f shard=rt(lowerBody,at,.38*Math.sin(age*.04+j),a,.32*Math.cos(a*2));
                if(j%3==0)m.beveled(shard,.19+j%3*.05,.30+(j%4)*.09,.20,.065,j%4==0?STEEL:STAR,VIOLET);else m.box(shard,0,0,0,.19+j%3*.05,.30+(j%4)*.09,.20,j%4==0?STEEL:STAR);
                m.gem(shard,v(0,.29,.04),.12,.19,.12,j%5==0?HAIR:VIOLET);
            }
        }
        }
        m.spectral=true;
        if(pass!=1){
        for(int k=0;k<3;k++){
            Vec3 prev=null;
            int steps=m.highDetail?60:36;for(int j=0;j<=steps;j++){
                double u=j/(double)steps,a=k*TAU/3+u*TAU*(1.45+k*.12)+age*.035*(k==1?-1:1);
                double r=(1.89*(1-u)+.27+open*.19)*(.95+.08*Math.sin(u*14+age*.08));
                Vec3 now=v(Math.cos(a)*r,-1.48-u*4.23+.13*Math.sin(u*16+age*.085),Math.sin(a)*r);
                if(prev!=null){
                    int col=k==0?PURPLE:k==1?EMBER:HAIR;double w=.060*(1-u)+.022;
                    m.q(lowerBody,prev.add(0,w*1.65,0),now.add(0,w*1.65,0),now.add(0,-w*1.65,0),prev.add(0,-w*1.65,0),col);m.q(lowerBody,prev.add(0,-w*1.65,.028),now.add(0,-w*1.65,.028),now.add(0,w*1.65,.028),prev.add(0,w*1.65,.028),col);
                    m.shaftOpen(lowerBody,prev.add(0,w*1.70,0),now.add(0,w*1.70,0),w*.39,w*.34,WHITE,5);m.shaftOpen(lowerBody,prev.add(.06*Math.sin(u*18),-w*1.25,.035),now.add(.06*Math.sin(u*18+.5),-w*1.25,.035),w*.23,w*.18,col,5);
                    if((j+k)%11==0)m.gem(rt(lowerBody,now,0,a,.22),v(0,0,0),.095,.21,.095,col);
                }
                prev=now;
            }
        }
        m.spectral=false;
        // The sample video has a violet celestial pool under the floating
        // body. This is a model aura, not a hitbox or warning zone.
        m.spectral=true;
        for(int stream=0;stream<3;stream++){
            Vec3 previous=null;double last=0;int steps=m.highDetail?62:38;
            for(int j=0;j<=steps;j++){
                double u=j/(double)steps,angle=stream*TAU/3+u*TAU*1.11-age*.025,rad=.25+u*3.00;
                Vec3 now=v(Math.cos(angle)*rad-.55*sideways*u*u,.15+.11*Math.sin(u*13+age*.15)+.19*Math.sin(u*PI),Math.sin(angle)*rad-.80*forward*u*u);
                double width=(.075+.17*Math.sin(u*PI))*(1+.08*Math.sin(age*.06+stream));
                if(previous!=null){
                    Vec3 normal=v(Math.cos(angle),0,Math.sin(angle));int col=stream==0?VIOLET:stream==1?PURPLE:EMBER;
                    Vec3 A=previous.add(normal.scale(last)),B=now.add(normal.scale(width)),C=now.subtract(normal.scale(width)),D=previous.subtract(normal.scale(last));
                    m.q(root,A,B,C,D,col);m.q(root,D,C,B,A,PURPLE);
                    m.shaftOpen(root,A.add(0,.034,0),B.add(0,.034,0),.025,.018,stream==2?EMBER:HAIR,6);
                    if(j%7==0)m.gem(root,now.add(0,.12+.06*Math.sin(j),0),.055,.10,.055,WHITE);
                }
                previous=now;last=width;
            }
        }
        }
        m.spectral=false;
        // Independent carved crystal orbit, below the waist,
        // complementing the broken rings behind the upper body.
        if(pass!=2)for(int layer=0;layer<2;layer++){
            Matrix4f g=rt(lowerBody,v(0,-3.8-layer*.74,0),.28+layer*.41,age*.024*(layer==0?1:-1),.15*Math.sin(age*.05));
            for(int j=0;j<24;j++){
                if((j+layer)%7==3)continue;double a=j*TAU/24,r=1.9+layer*.44+open*.16;
                Vec3 at=v(Math.cos(a)*r,.17*Math.sin(2*a+age*.10),Math.sin(a)*r);
                m.gem(rt(g,at,.20*Math.sin(a),a,.24*Math.cos(a)),v(0,0,0),.12+(j%3)*.045,.26+(j%4)*.065,.14,j%6==0?GOLD:j%5==0?VIOLET:STEEL);
            }
        }
    }
    private static void plate(Mesh m,Matrix4f mat,Vec3 center,double x,double y,double z,int face,int edge,int glow,int id){
        Matrix4f p=rt(mat,center,.09*Math.sin(id*1.9),.09*Math.cos(id*.8),.18*Math.sin(id*2.11));
        m.crystalLobe(p,x,y,z,id,face,edge);
        // One carved branching seam follows the convex front. A few secondary
        // seams only, not a repeating rectangular outline.
        double px=x*.47,py=y*.45;
        Vec3 A=v(px,py,z+.035),B=v(-x*.12,y*.08,z+.09),C=v(x*.16,-py,z+.042);
        m.shaftOpen(p,A,B,.018,.014,glow,5);m.shaftOpen(p,B,C,.015,.009,glow,5);
        if(id%3==0){m.shaftOpen(p,B,v(-x*.47,-y*.21,z+.03),.015,.008,glow,5);m.gem(p,v(x*.18,-y*.24,z+.06),.055,.075,.042,glow);}
    }
    private static void armArmor(Mesh m,Matrix4f a,int shell,int edge,int glow,boolean creation,int part){
        // Organic, tightly fitted overlapping crescent shells, not cuboids
        // stuck to the arm. Their curved surfaces follow the muscle loft.
        for(int row=0;row<3;row++){
            double top=.33-row*.43, bottom=top-.53,rad=(part==1?.48:.43)-row*.017;
            for(int section=0;section<3;section++){
                double start=-.56+section*1.25+.07*Math.sin(row*2.4+section),end=start+1.34;
                int face=creation&&section==0&&row==1?BRONZE:shell;
                m.armShell(a,top,bottom,rad+.04,rad*.91,start,end,row*3+section+part*9,face,edge,glow);
            }
        }
        // Broad flowing center ridge and two small facets contour the gauntlet.
        for(int j=0;j<3;j++){Matrix4f p=rt(a,v(.06*Math.sin(j*2),-.12-j*.38,.40-.035*j),.09*Math.sin(j),.065*Math.cos(j),.13*Math.sin(j*1.6));plate(m,p,v(0,0,0),.20,.23,.11,shell,edge,glow,j+part*7);}
    }
    private static void chestLip(Mesh m,Matrix4f torso,double age,double pulse){
        int segments=m.highDetail?40:24;
        // Inner wall sweeps from the raised body silhouette to the deep
        // opening. Front surface is missing in chestShell(), not overlaid.
        for(int i=0;i<segments;i++){
            double a=i*TAU/segments,b=(i+1)*TAU/segments;
            double ra=1+.045*Math.sin(a*7+age*.02),rb=1+.045*Math.sin(b*7+age*.02);
            Vec3 A=v(.99*Math.cos(a)*ra,.20+1.06*Math.sin(a)*ra,.89+.05*Math.cos(a*2)),
                B=v(.99*Math.cos(b)*rb,.20+1.06*Math.sin(b)*rb,.89+.05*Math.cos(b*2)),
                C=v(.76*Math.cos(b),.20+.83*Math.sin(b),.49),D=v(.76*Math.cos(a),.20+.83*Math.sin(a),.49);
            Vec3 E=A.lerp(D,.52),F=B.lerp(C,.52);float u=i/(float)segments,w=(i+1)/(float)segments;
            // Dark outer tissue and a nebula inner wall blend seamlessly into
            // the galaxy. Avoid a bright mechanical bezel around the opening.
            m.qMapped(torso,A,B,F,E,STAR,new float[]{u,0,w,0,w,.52f,u,.52f});
            m.qMapped(torso,E,F,C,D,NEBULA,new float[]{u,.52f,w,.52f,w,1,u,1});
            if(i%5==1)m.shaftOpen(torso,A.add(0,0,.012),E,.018+.010*pulse,.013,Math.cos(a)<0?HAIR:EMBER,5);
            if(i%8==2)m.shaftOpen(torso,E,D,.014,.007,VIOLET,5);
        }
    }
    private static void energyVeins(Mesh m,Matrix4f a,double age,int id,double len,int body){
        for(int q=0;q<4;q++){
            Vec3 prev=null;
            int samples=m.highDetail?12:8;for(int j=0;j<samples;j++){
                double u=j/(double)(samples-1),angle=q*TAU/4+u*1.6+.45*Math.sin(u*6+age*.06+id),r=.36+.065*Math.sin(u*PI);
                Vec3 now=v(Math.cos(angle)*r,.25-u*len,Math.sin(angle)*r);
                if(prev!=null)m.shaftOpen(a,prev,now,.026,.021,q%3==0?WHITE:q%2==0?HAIR:VIOLET,5);
                prev=now;
            }
        }
    }
    private static void galaxy(Mesh m,Matrix4f g,double age,double r,double pulse){
        m.gem(g,v(0,0,0),r*1.00,r*1.02,.34,STAR);
        // Preserve one coherent starfield texture across the full circular face,
        // rather than painting the same texture onto every small triangle.
        int n=m.highDetail?64:40;double rot=-age*.014;
        for(int j=0;j<n;j++){
            double a=j*TAU/n,b=(j+1)*TAU/n,ra=a+rot,rb=b+rot;
            Vec3 A=v(Math.cos(a)*r*1.04,Math.sin(a)*r*1.04,.29),B=v(Math.cos(b)*r*1.04,Math.sin(b)*r*1.04,.29);
            float[] uv={.5f,.5f,(float)(.5+.49*Math.cos(ra)),(float)(.5+.49*Math.sin(ra)),(float)(.5+.49*Math.cos(rb)),(float)(.5+.49*Math.sin(rb)),(float)(.5+.49*Math.cos(rb)),(float)(.5+.49*Math.sin(rb))};
            m.qMapped(g,v(0,0,.43),A,B,B,NEBULA,uv);
        }
        m.gem(g,v(0,0,.30),r*.32,r*.33,.22,VOID);
        // Thin unstable photon orbit and gaps reveal a genuinely black center.
        for(int j=0;j<n;j++){
            if((j+3)%13==0)continue;double a=j*TAU/n,b=(j+1)*TAU/n,rr=r*(.35+.018*Math.sin(a*5+age*.06));
            m.shaftOpen(g,v(rr*Math.cos(a),rr*Math.sin(a),.50),v(rr*Math.cos(b),rr*Math.sin(b),.50),.024,.020,j%9==0?WHITE:HAIR,6);
        }
        for(int arm=0;arm<3;arm++){
            Vec3 previous=null;double lastWidth=0;
            int steps=m.highDetail?46:28;
            for(int j=0;j<=steps;j++){
                double u=j/(double)steps,a=arm*TAU/3+u*TAU*.69-age*.048,rr=r*(.36+u*.69),z=.43+.07*(1-u)+.055*Math.sin(a*2+age*.06);
                Vec3 now=v(Math.cos(a)*rr,Math.sin(a)*rr,z);
                double w=(.011+.020*Math.sin(u*PI))*(1+.12*pulse);
                if(previous!=null){
                    Vec3 normal=now.subtract(previous).cross(v(0,0,1)).normalize();
                    int color=arm==0?(u<.22?PURPLE:u<.58?EMBER:GOLD):arm==1?(u<.28?HAIR:u<.70?PURPLE:NEBULA):(u<.44?PURPLE:EMBER);
                    Vec3 A=previous.add(normal.scale(lastWidth)),B=now.add(normal.scale(w)),C=now.subtract(normal.scale(w)),D=previous.subtract(normal.scale(lastWidth));
                    m.q(g,A,B,C,D,color);
                    if(j%5!=0)m.shaftOpen(g,A.add(0,0,.018),B.add(0,0,.018),.009,.007,u<.42?WHITE:color,5);
                }
                previous=now;lastWidth=w;
            }
        }
        for(int j=0;j<18;j++){
            double a=j*TAU/18+age*.032,rr=r*(1.04+.08*Math.sin(j*2.6+age*.056));
            if(j%3!=1)m.gem(rt(g,v(Math.cos(a)*rr,Math.sin(a)*rr,.25+.13*Math.sin(a*2)),0,a,.12),v(0,0,0),.052,.09,.052,j%5==0?WHITE:j%2==0?EMBER:VIOLET);
        }
    }
    /** Faceted closed octagonal volumes, tapered and beveled for weight. */
    private static final class Mesh {
        final PoseStack.Pose pose;final VertexConsumer out;final int light,tint;final boolean originMaterials,highDetail;final int pass;boolean spectral;Vec3 eye;
        Mesh(PoseStack.Pose pose,VertexConsumer out,int light,int tint){this(pose,out,light,tint,false,true,0);} Mesh(PoseStack.Pose pose,VertexConsumer out,int light,int tint,boolean originMaterials,boolean highDetail,int pass){this.pose=pose;this.out=out;this.light=light;this.tint=tint;this.originMaterials=originMaterials;this.highDetail=highDetail;this.pass=pass;}
        private final Vector3f A=new Vector3f(),B=new Vector3f(),C=new Vector3f(),D=new Vector3f();
        private final Vector3f posedPosition=new Vector3f(),posedNormal=new Vector3f();
        // Fixed angle tables have the identical arithmetic used in shaft/loft.
        private static final int MAX_RING_SIDE=64;
        private static final double[][] RING_COS=new double[MAX_RING_SIDE+1][],RING_SIN=new double[MAX_RING_SIDE+1][];
        static{
            for(int sides=1;sides<=MAX_RING_SIDE;sides++){
                double[] cos=new double[sides+1],sin=new double[sides+1];
                for(int i=0;i<=sides;i++){double a=(i+.5)*TAU/sides;cos[i]=Math.cos(a);sin[i]=Math.sin(a);}
                RING_COS[sides]=cos;RING_SIN[sides]=sin;
            }
        }
        private Vec3[] ringA=new Vec3[16],ringB=new Vec3[16];
        private static void transform(Matrix4f m,Vec3 q,Vector3f out){m.transformPosition((float)q.x,(float)q.y,(float)q.z,out);}
        void q(Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int material){qMapped(m,a,b,c,d,material,null);} void qMapped(Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int material,float[] uv){if(originMaterials&&pass>0&&spectral!=(pass==2))return;
            transform(m,a,A);transform(m,b,B);transform(m,c,C);transform(m,d,D);
            double ux=B.x-A.x,uy=B.y-A.y,uz=B.z-A.z;
            double vx=D.x-A.x,vy=D.y-A.y,vz=D.z-A.z;
            double nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx;
            double mag=nx*nx+ny*ny+nz*nz;
            if(mag<1e-12){vx=C.x-A.x;vy=C.y-A.y;vz=C.z-A.z;nx=uy*vz-uz*vy;ny=uz*vx-ux*vz;nz=ux*vy-uy*vx;mag=nx*nx+ny*ny+nz*nz;}
            if(mag<1e-12)return;
            double inv=1/Math.sqrt(mag);nx*=inv;ny*=inv;nz*=inv;
            boolean glow=material>=EMBER&&material<=WHITE||originMaterials&&(material==HAIR||material==VIOLET);
            boolean forceWhite=glow||originMaterials&&material==NEBULA;
            double shade=forceWhite?1:.84+.16*Math.max(-1,Math.min(1,ny*.7+nz*.4-nx*.2));
            if(!forceWhite&&originMaterials&&!spectral){
                double diffuse=Math.max(0,nx*(-.40)+ny*.63+nz*.58);
                boolean creation=material==SILVER||material==GOLD||material==BRONZE;shade=creation?.73+.28*diffuse+.07*Math.max(0,-nx*.5+nz*.4):.49+.45*diffuse+.10*Math.max(0,-nx*.5+nz*.4);
                if(eye!=null&&(material==SILVER||material==GOLD||material==BRONZE||material==STEEL)){
                    double dx=eye.x-(A.x+B.x+C.x+D.x)*.25,dy=eye.y-(A.y+B.y+C.y+D.y)*.25,dz=eye.z-(A.z+B.z+C.z+D.z)*.25;
                    double norm=1/Math.sqrt(Math.max(.0001,dx*dx+dy*dy+dz*dz));dx*=norm;dy*=norm;dz*=norm;
                    double hx=dx-.40,hy=dy+.63,hz=dz+.58,invh=1/Math.sqrt(Math.max(.0001,hx*hx+hy*hy+hz*hz));
                    double spec=Math.max(0,Math.min(1,(nx*hx+ny*hy+nz*hz)*invh));spec*=spec;spec*=spec;spec*=spec;spec*=spec;
                    shade+=spec*(material==STEEL?.19:.40);
                }
                shade=Math.min(1.12,shade);
            }
            int color=forceWhite?0xffffffff:0xff000000|((int)Math.clamp((tint>>16&255)*shade,0,255)<<16)|((int)Math.clamp((tint>>8&255)*shade,0,255)<<8)|(int)Math.clamp((tint&255)*shade,0,255);
            if(originMaterials&&spectral){int alpha=material==WHITE||material==HAIR?235:material==PURPLE?188:material==EMBER?207:195;color=(color&0x00ffffff)|(alpha<<24);}
            float u=(material%4*64+2.5f)/256f,U=(material%4*64+61.5f)/256f;
            float w=(material/4*64+2.5f)/256f,W=(material/4*64+61.5f)/256f;
            int packed=glow||originMaterials&&(material==SILVER||material==GOLD||material==BRONZE||material==NEBULA)?LightCoordsUtil.FULL_BRIGHT:materialLight(light,material);
            if(originMaterials)pose.transformNormal((float)nx,(float)ny,(float)nz,posedNormal);
            if(uv==null){put(A,nx,ny,nz,u,W,color,packed);put(B,nx,ny,nz,U,W,color,packed);put(C,nx,ny,nz,U,w,color,packed);put(D,nx,ny,nz,u,w,color,packed);}else{put(A,nx,ny,nz,u+(U-u)*uv[0],w+(W-w)*uv[1],color,packed);put(B,nx,ny,nz,u+(U-u)*uv[2],w+(W-w)*uv[3],color,packed);put(C,nx,ny,nz,u+(U-u)*uv[4],w+(W-w)*uv[5],color,packed);put(D,nx,ny,nz,u+(U-u)*uv[6],w+(W-w)*uv[7],color,packed);}
        }
        private static int materialLight(int light,int material){
            int emission=material==NEBULA?13:material==VIOLET?10:material==STAR?9:0;
            return emission>0?LightCoordsUtil.pack(Math.max(emission,LightCoordsUtil.block(light)),LightCoordsUtil.sky(light)):light;
        }
        void put(Vector3f p,double nx,double ny,double nz,float u,float w,int color,int packed){
            if(originMaterials){
                pose.pose().transformPosition(p.x,p.y,p.z,posedPosition);
                out.addVertex(posedPosition.x,posedPosition.y,posedPosition.z,color,u,w,
                    OverlayTexture.NO_OVERLAY,packed,posedNormal.x,posedNormal.y,posedNormal.z);
            }else{
                out.addVertex(pose,p.x,p.y,p.z).setColor(color).setUv(u,w)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(packed)
                    .setNormal(pose,(float)nx,(float)ny,(float)nz);
            }
        }
        void tri(Matrix4f m,Vec3 a,Vec3 b,Vec3 c,int mat){q(m,a,b,c,c,mat);}
        void box(Matrix4f m,double x,double y,double z,double rx,double ry,double rz,int mat){
            Vec3 a=v(x-rx,y-ry,z-rz),b=v(x+rx,y-ry,z-rz),c=v(x+rx,y+ry,z-rz),d=v(x-rx,y+ry,z-rz),
                 e=v(x-rx,y-ry,z+rz),f=v(x+rx,y-ry,z+rz),g=v(x+rx,y+ry,z+rz),h=v(x-rx,y+ry,z+rz);
            q(m,a,d,c,b,mat);q(m,e,f,g,h,mat);q(m,a,e,h,d,mat);q(m,b,c,g,f,mat);q(m,d,h,g,c,mat);q(m,a,b,f,e,mat);
        }
        void chestShell(Matrix4f m){
            // Real torso surface with an ellipsoidal front opening.
            double[][] sections={{-2.30,.66,.49},{-1.70,.91,.67},{-1.20,1.12,.74},{-.82,1.30,.82},{-.49,1.42,.89},{-.15,1.52,.92},{.20,1.58,.94},{.55,1.68,.94},{.92,1.78,.91},{1.25,1.71,.85},{1.58,1.48,.74},{1.84,1.02,.56},{1.99,.77,.47}};
            int n=highDetail?36:22;
            for(int i=0;i<n;i++){
                double a=i*TAU/n,b=(i+1)*TAU/n,c=(a+b)*.5;
                for(int j=1;j<sections.length;j++){
                    double[] s=sections[j-1],r=sections[j];double y=(s[0]+r[0])*.5,xx=(s[1]+r[1])*.5*Math.cos(c);
                    // Leave a genuine hole into the central star body; the
                    // back and sides stay closed, so the core cannot float.
                    if(Math.sin(c)>.48&&Math.pow(xx/.96,2)+Math.pow((y-.20)/1.02,2)<1.03)continue;
                    Vec3 A=v(s[1]*Math.cos(a),s[0],s[2]*Math.sin(a)),B=v(r[1]*Math.cos(a),r[0],r[2]*Math.sin(a)),
                         C=v(r[1]*Math.cos(b),r[0],r[2]*Math.sin(b)),D=v(s[1]*Math.cos(b),s[0],s[2]*Math.sin(b));
                    qMapped(m,A,B,C,D,STAR,new float[]{i/(float)n,(j-1)/(float)(sections.length-1),i/(float)n,j/(float)(sections.length-1),(i+1)/(float)n,j/(float)(sections.length-1),(i+1)/(float)n,(j-1)/(float)(sections.length-1)});
                }
            }
            // A deep back wall inside the cavity, not a front-facing badge.
            gem(m,v(0,.16,-.32),.81,.95,.18,VOID);
        }
        void crystalLobe(Matrix4f m,double x,double y,double z,int seed,int face,int edge){
            int n=highDetail?9:6;Vec3[] outer=new Vec3[n],front=new Vec3[n],back=new Vec3[n];float[] u=new float[n],v0=new float[n];
            double phase=.18*Math.sin(seed*2.23);
            for(int i=0;i<n;i++){
                double a=i*TAU/n+phase,rr=.87+.14*Math.sin(i*2.81+seed*1.31)+.06*Math.cos(i*1.7+seed*.8);
                double xx=Math.cos(a)*x*rr,yy=Math.sin(a)*y*rr;
                outer[i]=v(xx,yy,z*.20+.12*z*Math.sin(a*3+seed));
                front[i]=v(xx*.68,yy*.69,z*.85+.15*z*Math.sin(a*2+seed));
                back[i]=v(xx*.78,yy*.82,-z*.76);
                u[i]=(float)(.5+.48*Math.cos(a));v0[i]=(float)(.5+.48*Math.sin(a));
            }
            Vec3 peak=v(.10*x*Math.sin(seed),-.07*y*Math.cos(seed*1.7),z*1.12);
            for(int i=0;i<n;i++){
                int j=(i+1)%n;
                qMapped(m,peak,front[i],front[j],front[j],face,new float[]{.5f,.5f,.5f+(u[i]-.5f)*.68f,.5f+(v0[i]-.5f)*.68f,.5f+(u[j]-.5f)*.68f,.5f+(v0[j]-.5f)*.68f,.5f+(u[j]-.5f)*.68f,.5f+(v0[j]-.5f)*.68f});
                qMapped(m,front[i],outer[i],outer[j],front[j],i%5==1?edge:face,new float[]{.5f+(u[i]-.5f)*.68f,.5f+(v0[i]-.5f)*.68f,u[i],v0[i],u[j],v0[j],.5f+(u[j]-.5f)*.68f,.5f+(v0[j]-.5f)*.68f});
                q(m,outer[i],back[i],back[j],outer[j],face);tri(m,v(0,0,-z*.76),back[j],back[i],face);
            }
        }
        void armShell(Matrix4f m,double top,double bottom,double rx,double rz,double a0,double a1,int seed,int face,int edge,int glow){
            int n=highDetail?7:4;
            for(int i=0;i<n;i++){
                double a=a0+(a1-a0)*i/n,b=a0+(a1-a0)*(i+1.)/n,j=i/(double)n,k=(i+1.)/n;
                Vec3 A=armRing(top,rx,rz,a,seed,.82),B=armRing(top,rx,rz,b,seed,.82),C=armRing((top+bottom)*.5,rx,rz,b,seed,1.08),D=armRing((top+bottom)*.5,rx,rz,a,seed,1.08),
                     E=armRing(bottom,rx,rz,a,seed+2,.92),F=armRing(bottom,rx,rz,b,seed+2,.92);
                qMapped(m,A,B,C,D,face,new float[]{(float)j,0,(float)k,0,(float)k,.5f,(float)j,.5f});
                qMapped(m,D,C,F,E,face,new float[]{(float)j,.5f,(float)k,.5f,(float)k,1,(float)j,1});
                Vec3 innerA=A.scale(.94),innerB=B.scale(.94),innerE=E.scale(.94),innerF=F.scale(.94);
                q(m,A,innerA,innerB,B,i%3==0?edge:face);
                q(m,E,F,innerF,innerE,i%4==0?edge:face);
                if(i==0)q(m,A,D,E,innerE,edge);if(i==n-1)q(m,B,innerF,F,C,edge);
                if(i==n/2)shaftOpen(m,A.add(0,0,.009),C.add(0,0,.012),.014,.009,glow,5);
            }
        }
        private static Vec3 armRing(double y,double rx,double rz,double a,int seed,double swell){
            double warp=.045*Math.sin(a*3+seed*.71)+.027*Math.cos(a*5+seed*1.1);
            return v(Math.cos(a)*rx*swell,y+warp,Math.sin(a)*rz*swell);
        }
        void beveled(Matrix4f m,double x,double y,double z,double bevel,int face,int edge){
            if(!highDetail){box(m,0,0,0,x,y,z,face);return;}
            double b=Math.min(Math.min(x,y)*.36,Math.max(.025,bevel)),dz=Math.min(z*.42,b*.58);
            double[][] outline={{-x+b,-y},{x-b,-y},{x,-y+b},{x,y-b},{x-b,y},{-x+b,y},{-x,y-b},{-x,-y+b}};
            Vec3[] front=new Vec3[8],back=new Vec3[8],upper=new Vec3[8],lower=new Vec3[8];
            for(int i=0;i<8;i++){
                double a=outline[i][0],c=outline[i][1];
                front[i]=v(a*(1-dz/(x+.0001)),c*(1-dz/(y+.0001)),z);
                back[i]=v(a*(1-dz/(x+.0001)),c*(1-dz/(y+.0001)),-z);
                upper[i]=v(a,c,z-dz);lower[i]=v(a,c,-z+dz);
            }
            for(int i=0;i<8;i++){
                int j=(i+1)%8;tri(m,v(0,0,z),front[i],front[j],face);tri(m,v(0,0,-z),back[j],back[i],face);
                q(m,front[i],upper[i],upper[j],front[j],i%4==0?edge:face);
                q(m,upper[i],lower[i],lower[j],upper[j],face);
                q(m,lower[i],back[i],back[j],lower[j],face);
            }
        }
        void loft(Matrix4f m,int mat,int sides,double[][] sections){if(!highDetail)sides=Math.max(6,Math.min(sides,10));
            if(originMaterials&&sides<=MAX_RING_SIDE){
                int n=sections.length;
                if(n>ringA.length){ringA=new Vec3[n];ringB=new Vec3[n];}
                double[] cos=RING_COS[sides],sin=RING_SIN[sides];
                Vec3[] a=ringA,b=ringB;
                for(int j=0;j<n;j++)a[j]=ring(sections[j],cos[0],sin[0]);
                Vec3 lo=v(sections[0][3],sections[0][0],sections[0][4]),hi=v(sections[n-1][3],sections[n-1][0],sections[n-1][4]);
                for(int i=0;i<sides;i++){
                    for(int j=0;j<n;j++)b[j]=ring(sections[j],cos[i+1],sin[i+1]);
                    for(int j=1;j<n;j++)qMapped(m,a[j-1],a[j],b[j],b[j-1],mat,new float[]{i/(float)sides,(j-1)/(float)(n-1),i/(float)sides,j/(float)(n-1),(i+1)/(float)sides,j/(float)(n-1),(i+1)/(float)sides,(j-1)/(float)(n-1)});
                    tri(m,lo,a[0],b[0],mat);tri(m,hi,b[n-1],a[n-1],mat);
                    Vec3[] tmp=a;a=b;b=tmp;
                }
                return;
            }
            for(int i=0;i<sides;i++){
                double a=(i+.5)*TAU/sides,b=(i+1.5)*TAU/sides;
                for(int j=1;j<sections.length;j++){double[] s=sections[j-1],r=sections[j];
                    if(originMaterials)qMapped(m,ring(s,a),ring(r,a),ring(r,b),ring(s,b),mat,new float[]{i/(float)sides,(j-1)/(float)(sections.length-1),i/(float)sides,j/(float)(sections.length-1),(i+1)/(float)sides,j/(float)(sections.length-1),(i+1)/(float)sides,(j-1)/(float)(sections.length-1)});else q(m,ring(s,a),ring(r,a),ring(r,b),ring(s,b),mat);}
                double[] lo=sections[0],hi=sections[sections.length-1];
                tri(m,v(lo[3],lo[0],lo[4]),ring(lo,a),ring(lo,b),mat);
                tri(m,v(hi[3],hi[0],hi[4]),ring(hi,b),ring(hi,a),mat);
            }
        }
        private static Vec3 ring(double[] s,double a){return v(s[3]+s[1]*Math.cos(a),s[0],s[4]+s[2]*Math.sin(a));}
        private static Vec3 ring(double[] s,double cos,double sin){return v(s[3]+s[1]*cos,s[0],s[4]+s[2]*sin);}
        void shaft(Matrix4f m,Vec3 a,Vec3 b,double r,double s,int mat,int sides){shaftImpl(m,a,b,r,s,mat,sides,true);} void shaftOpen(Matrix4f m,Vec3 a,Vec3 b,double r,double s,int mat,int sides){shaftImpl(m,a,b,r,s,mat,sides,false);} void shaftImpl(Matrix4f m,Vec3 a,Vec3 b,double r,double s,int mat,int sides,boolean caps){if(!highDetail)sides=Math.min(sides,6);
            Vec3 n=b.subtract(a);if(n.lengthSqr()<.00001)return;Vec3 unit=n.normalize(),u=unit.cross(Math.abs(unit.y)>.9?v(1,0,0):v(0,1,0)).normalize(),w=unit.cross(u);
            if(originMaterials&&sides>0&&sides<=MAX_RING_SIDE){
                double[] cos=RING_COS[sides],sin=RING_SIN[sides];
                Vec3 p=u.scale(cos[0]).add(w.scale(sin[0])), pa=a.add(p.scale(r)),pb=b.add(p.scale(s));
                for(int i=0;i<sides;i++){
                    Vec3 q=u.scale(cos[i+1]).add(w.scale(sin[i+1])),qa=a.add(q.scale(r)),qb=b.add(q.scale(s));
                    q(m,pa,qa,qb,pb,mat);
                    if(caps){tri(m,a,qa,pa,mat);tri(m,b,pb,qb,mat);}
                    pa=qa;pb=qb;
                }
                return;
            }
            for(int i=0;i<sides;i++){double x=(i+.5)*TAU/sides,y=(i+1.5)*TAU/sides;
                Vec3 p=u.scale(Math.cos(x)).add(w.scale(Math.sin(x))),q=u.scale(Math.cos(y)).add(w.scale(Math.sin(y)));
                q(m,a.add(p.scale(r)),a.add(q.scale(r)),b.add(q.scale(s)),b.add(p.scale(s)),mat);
                if(caps){tri(m,a,a.add(q.scale(r)),a.add(p.scale(r)),mat);tri(m,b,b.add(p.scale(s)),b.add(q.scale(s)),mat);}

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
            if(com.everterra.next.boss.ChronosLaw.enabled(f.attack()))return BossCastChoreography.timeBody(f);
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
        if(!f.chaos()&&com.everterra.next.boss.ChronosLaw.enabled(f.attack()))return BossCastChoreography.timeArms(f,idle);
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

