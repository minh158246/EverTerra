package com.everterra.next.client;

import com.everterra.next.boss.OlympianMiniBossEntity.Kind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import static com.everterra.next.client.OlympianMiniBossRenderer.Frame;

/** Native articulated sculptural meshes. Armor and cloth use the same
 * overlapping anatomical linkage as hands, faces and weapon grips.
 * Materials are shaded textured geometry, not billboard sprites. */
final class OlympianMiniBossModel {
    static final double PI=Math.PI,TAU=2*PI;
    static final int BRONZE=0,GOLD=1,IRON=2,SILVER=3,SKIN=4,HAIR=5,CLOTH=6,LEATHER=7,STAR=8,PURPLE=10,VOID=11,EMBER=12,WHITE=14,NAVY=15;
    record Paint(int tile,int color,int alpha,boolean glow){
        Paint(int tile,int color){this(tile,color,255,false);}
        Paint alpha(double f){return new Paint(tile,color,(int)Math.clamp(alpha*f,0,255),glow);}
    }
    record Palette(Paint skin,Paint armor,Paint gold,Paint trim,Paint dark,Paint cloth,Paint hair,Paint light,Paint mid){
        static Palette of(Kind k){return switch(k){
            case ZEUS -> new Palette(new Paint(SKIN,0xf4d4ae),new Paint(WHITE,0xfff5db),new Paint(GOLD,0xffd36b),new Paint(BRONZE,0xbda267),new Paint(LEATHER,0x685548),new Paint(WHITE,0xcdd6d9),new Paint(WHITE,0xf8f7ef),new Paint(WHITE,0xffdc45,255,true),new Paint(EMBER,0xffb627,180,true));
            case POSEIDON -> new Palette(new Paint(SKIN,0xc8ad8d),new Paint(WHITE,0x297e86),new Paint(GOLD,0xd4af68),new Paint(SILVER,0x8bcec6),new Paint(NAVY,0x294b52),new Paint(WHITE,0x125660),new Paint(HAIR,0x2c6164),new Paint(WHITE,0x63f7dc,255,true),new Paint(WHITE,0x32aaba,180,true));
            case HADES -> new Palette(new Paint(SKIN,0xc8b1a5),new Paint(IRON,0x514852),new Paint(BRONZE,0xa38a77),new Paint(IRON,0x777683),new Paint(VOID,0x1e1d2a),new Paint(WHITE,0x514150),new Paint(HAIR,0x3c303a),new Paint(WHITE,0x82dfbe,255,true),new Paint(WHITE,0xa94472,170,true));
        };}
    }
    /** radians; shoulder pitch/yaw/spread, elbow, wrist and finger curl per
     * side plus hip/knee/ankle, spine and head. */
    record Pose(double rx,double ry,double rz,double dy,double neck,double head,
                double rShoulder,double rSpread,double rTwist,double rElbow,double rWrist,double rGrip,
                double lShoulder,double lSpread,double lTwist,double lElbow,double lWrist,double lGrip,
                double rHip,double rKnee,double rAnkle,double lHip,double lKnee,double lAnkle,double cloth){
        Pose mix(Pose b,double t){
            double[] a=values(),c=b.values();for(int i=0;i<a.length;i++)a[i]+=(c[i]-a[i])*t;
            return new Pose(a[0],a[1],a[2],a[3],a[4],a[5],a[6],a[7],a[8],a[9],a[10],a[11],a[12],a[13],a[14],a[15],a[16],a[17],a[18],a[19],a[20],a[21],a[22],a[23],a[24]);
        }
        double[] values(){return new double[]{rx,ry,rz,dy,neck,head,rShoulder,rSpread,rTwist,rElbow,rWrist,rGrip,lShoulder,lSpread,lTwist,lElbow,lWrist,lGrip,rHip,rKnee,rAnkle,lHip,lKnee,lAnkle,cloth};}
    }
    record Leg(double hip,double knee,double ankle) {}
    // Two-bone inverse kinematics. During stance the foot moves backward by
    // the same world distance as the root travels; on swing it clears the
    // ground with an eased trajectory. This works at variable tick rates.
    static Leg strideLeg(double cycle,double amount,double pelvis,double weight){
        double p=cycle-Math.floor(cycle),stance=.62,travel=.84*amount;
        double z,lift,toe;
        if(p<stance){double u=p/stance;z=travel*(.5-u);lift=0;
            toe=(u<.13?-.12*(1-Frame.ease(u/.13)):u>.82?.17*Frame.ease((u-.82)/.18):0)*amount;}
        else{double u=(p-stance)/(1-stance);z=travel*(Frame.ease(u)-.5);lift=.28*amount*Math.sin(Math.PI*u);toe=.14*Math.sin(Math.PI*u)*amount;}
        double l=.54,r=.51,down=Math.clamp(.998+pelvis-lift,.55,1.045);
        double length=Math.clamp(Math.sqrt(down*down+z*z),.15,l+r-.003);
        double knee=Math.acos(Math.clamp((length*length-l*l-r*r)/(2*l*r),-1,1));
        double hip=Math.atan2(-z,down)+Math.atan2(r*Math.sin(knee),l+r*Math.cos(knee));
        return new Leg(hip,knee,-hip+knee+toe);
    }
    static double impulse(double now,double when,double before,double after){
        if(now<when-before||now>when+after)return 0;
        return now<when?Frame.ease((now-when+before)/before):1-Frame.ease((now-when)/after);
    }
    static double beats(Frame f){
        double[] hits=switch(f.kind()){
            case ZEUS -> switch(f.attack()){case 0->new double[]{12,28,44};case 1->new double[]{4};case 2->new double[]{8,28,48,68,88};case 3->new double[]{10,22,34,46,58,70,82};default->new double[]{18,32,48,64};};
            case POSEIDON -> switch(f.attack()){case 0->new double[]{8,20};case 1->new double[]{20,45,70,95};case 2->new double[]{4,16,28};case 3->new double[]{8,26,44,62};default->new double[]{12,38,64,90,116};};
            case HADES -> switch(f.attack()){case 0->new double[]{6,22};case 1->new double[]{18,42,60};case 2->new double[]{10,22,48};case 3->new double[]{8,23,38,53,68};default->new double[]{40,82,100};};
        };
        double q=0;for(double hit:hits)q=Math.max(q,impulse(f.activeAge(),hit,4.6,8.4));return q;
    }
    static Pose sample(Frame f){
        double gait=Math.clamp(f.speed()*5.0,0,1)*(1-f.effort()*.83),walk=f.stride(),sn=Math.sin(walk),cs=Math.cos(walk),breath=Math.sin(f.age()*.075);
        double zeus=f.kind()==Kind.ZEUS?1:0,heavy=f.kind()==Kind.HADES?.94:1.0;
        // Airborne motion is independent of HP phase. Walking preserves foot
        // contact; the aerial pose opens arms and mantle if boss genuinely lifts.
        double hover=zeus*f.lift()*.94;gait*=1-hover;
        double dy=-.043*gait-.036*Math.abs(sn)*gait+.016*breath*(1-gait)+.042*hover;
        Leg right=strideLeg(walk/TAU,gait,dy,heavy),left=strideLeg(walk/TAU+.5,gait,dy,heavy);
        Pose idle=new Pose(.12*gait-.10*hover,-.14*sn*gait,-.073*f.bank()+.036*cs*gait,dy,-.035*breath,.035*breath-.06*gait,
            -.14-.75*sn*gait-.42*hover,.13+.16*hover,.09,-.36-.21*cs*gait-.14*hover,.04,.88,
            -.06+.75*sn*gait-.24*hover,.16+.20*hover,-.04,-.26+.22*cs*gait-.15*hover,.05,.38,
            right.hip()+.33*hover,right.knee()+.16*hover,right.ankle()-.20*hover,
            left.hip()-.34*hover,left.knee()+.22*hover,left.ankle()+.20*hover,
            .13+.62*gait+.50*hover);
        if(f.intro()>0||f.transition()>0){
            double p=f.intro()>0?1-f.intro()/(double)Math.max(1,f.introDuration()):1-f.transition()/36.;
            double bloom=Math.sin(PI*Math.clamp(p,0,1));
            Pose chosen=new Pose(-.12*bloom,0,0,.06*bloom,-.25*bloom,.02,-1.25,.68,.1,-.8,-.2,.8,-1.25,.68,-.1,-.8,.2,.1,
                -.12,.27,-.13,.12,.27,-.12,.55+bloom*.25);
            return idle.mix(chosen,bloom*.93);
        }
        if(!f.casting()||f.attack()>4)return idle;
        double q=f.charge(),a=f.impact(),pulse=beats(f),charge=f.tick()<f.windup()?q:1;
        // Strike pose is a brief keyframe at each server pulse, not a
        // binary snap at windup completion. Recovery returns via effort.
        double hit=pulse,flow=Math.sin(f.activeAge()*.23)*Frame.ease(f.activeAge()/8.);
        double counter=Math.cos(f.activeAge()*.21)*Frame.ease(f.activeAge()/8.);
        int skill=f.attack();
        Pose chosen=switch(f.kind()){
            case ZEUS -> switch(skill){
                case 0 -> new Pose(-.10-.23*charge+.34*pulse,-.22,.06,.04,-.21,.0,-2.66+1.22*hit,.43,.18,-.72-.35*pulse,-.23,.83,-.76-.25*pulse,.55,-.20,-1.20+.45*hit,.25+.24*hit,.13+.21*pulse,-.27,.40,-.18,.34,.20,-.12,.54);
                case 1 -> new Pose(.42,.42,-.12,-.12,-.25,.10,-1.12,.42,.62,-.9,.18,.98,.44,.75,-.18,-.63,.2,.33,-.62,.40,.04,.92,.48,-.52,.88);
                case 2 -> new Pose(-.18,0,.06,.08,-.2,0,-1.45-.52*flow,.34+.22*pulse,-.1+.17*counter,-1.46+.42*pulse,.1+.32*flow,.83,-1.45+.45*flow,.57+.14*pulse,.22,-1.46+.40*hit,-.40-.35*flow,.15+.30*pulse,.23,.16,-.12,-.23,.31,-.21,.80);
                case 3 -> new Pose(-.18+.22*pulse,-.29,.14,-.06,-.26,.02,-2.60+1.24*hit,.21+.17*pulse,.35-.26*hit,-.30-.55*hit,-.10+.25*hit,.88,-.36,.78,-.32,-.65,.40,.08,.17,.35,-.09,-.2,.22,.02,.72);
                default -> new Pose(-.23+.40*hit,0,.02,.12,-.36,0,-2.80+1.05*pulse,.35+.20*pulse,.11,-.60-.45*hit,-.22+.30*pulse,.9,-2.50+1.20*pulse,.48+.22*pulse,-.11,-.68-.45*hit,.22-.30*pulse,.28+.25*pulse,.30,.22,-.12,-.28,.44,-.23,.95);
            };
            case POSEIDON -> switch(skill){
                case 0 -> new Pose(.28,.55-1.05*hit,-.10,-.09,-.18,0,-1.48-.67*hit,.52+.18*hit,-.6+.83*hit,-.74+.43*hit,.14-.32*hit,.96,-.70,.50,.5,-.9,.1,.28,-.35,.25,-.14,.44,.62,-.28,.56);
                case 1 -> new Pose(-.13,.36,.12,.03,-.26,0,-1.58-.42*flow,.48+.19*counter,.3+.40*counter,-.64-.48*pulse,-.34+.39*flow,.91,-1.90+.52*flow,.62+.22*pulse,-.32-.36*counter,-.89+.54*hit,.40-.32*flow,.12+.28*pulse,-.16,.31,-.16,.30,.34,-.18,.83);
                case 2 -> new Pose(-.22+.62*hit,.14,.06,-.23*hit,-.10,.08,-2.65+1.98*hit,.12,.14,-.86+.59*hit,-.2,.96,-1.25+.87*hit,.31,-.08,-1.05,.22,.35,-.26,.64,-.30,.28,.71,-.23,.72);
                case 3 -> new Pose(.15,.23-.46*hit,-.03,-.10,-.20,0,-1.26-.54*flow,.44+.22*hit,.47-.34*pulse,-.69+.48*hit,.28-.31*flow,.9,-1.86+.51*flow,.59+.11*pulse,-.6+.31*hit,-.58-.35*pulse,-.19+.27*flow,.1+.22*hit,.45,.52,-.18,-.36,.40,-.15,.91);
                default -> new Pose(-.26+.62*pulse,0,0,.05-.12*pulse,-.30,.05,-2.49+1.58*hit,.53+.19*pulse,.34-.14*pulse,-.56-.37*pulse,-.30+.31*hit,.91,-2.40+1.25*hit,.60+.20*pulse,-.34+.12*pulse,-.58-.51*pulse,.30-.32*hit,.08+.32*pulse,-.30,.56,-.18,.27,.53,-.21,.98);
            };
            case HADES -> switch(skill){
                case 0 -> new Pose(.11,.65-1.26*hit,-.19,-.08,-.13,-.12,-1.24-.54*pulse,.50+.32*hit,-.68+1.12*hit,-.95+.68*pulse,.27-.42*pulse,.97,-.24,.50,.25,-.65,.16,.40,-.39,.43,-.19,.41,.46,-.24,.64);
                case 1 -> new Pose(.03,-.18,.07,-.09,-.08,.07,-1.00-.42*flow,.24+.19*pulse,.25,-1.40+.38*pulse,.09+.25*flow,.92,-1.74+.65*pulse,.29+.26*pulse,.22,-.60-.66*pulse,-.34+.34*pulse,.02+.62*pulse,.17,.31,-.11,-.24,.36,-.17,.40);
                case 2 -> new Pose(-.16,0,.03,.02,-.15,0,-1.44+.49*pulse,.77+.14*flow,-.19,-1.02+.24*pulse,-.18-.22*flow,.87,-1.64+.71*pulse,.91+.17*flow,.13,-1.1+.37*pulse,.14+.22*flow,.07+.40*pulse,-.12,.35,-.19,.24,.27,-.14,.75);
                case 3 -> new Pose(.21,-.42,.06,-.13,-.18,.12,-2.45+1.5*hit,.23,.12,-.72,-.23,.94,-1.46+.55*pulse,.61,.09,-.95+.40*pulse,.28-.22*pulse,.21+.28*pulse,-.25,.55,-.20,.42,.49,-.26,.62);
                default -> new Pose(-.23+.42*hit,.12,0,.03-.17*pulse,-.28,.03,-2.18+1.10*pulse,.50+.27*pulse,.16,-.82+.24*pulse,.24-.30*pulse,.93,-1.86+.46*flow,.86+.21*pulse,-.3,-1.05+.46*pulse,-.2+.31*flow,.05+.35*pulse,-.28,.50,-.19,.31,.6,-.24,1.04);
            };
        };
        Pose cast=idle.mix(chosen,f.effort()*heavy);
        if(f.hurt()>0){double recoil=Math.sin(Math.PI*Math.clamp(f.hurt()/10.,0,1));Pose hurt=new Pose(-.30,-.15,.17,-.08,.17,.14,-.28,.35,.14,-.48,.12,.96,.21,.42,-.18,-.81,.14,.63,.34,.45,-.16,-.20,.42,-.14,.68);cast=cast.mix(hurt,recoil*.24);}
        return cast;
    }
    static Vec3 v(double x,double y,double z){return new Vec3(x,y,z);}
    static Matrix4f t(Matrix4f p,double x,double y,double z){return new Matrix4f(p).translate((float)x,(float)y,(float)z);}
    static Matrix4f rt(Matrix4f p,double x,double y,double z,double rx,double ry,double rz){return t(p,x,y,z).rotateY((float)ry).rotateZ((float)rz).rotateX((float)rx);}
    static Matrix4f eye(){return new Matrix4f();}
    static void draw(PoseStack.Pose stack,VertexConsumer out,Frame f,Vec3 eye,boolean detail,boolean glow){
        Mesh m=new Mesh(stack,out,f.light(),eye,detail,glow,f.hurt()>0);
        Palette p=Palette.of(f.kind()); Pose q=f.pose();if(q==null)q=sample(f);
        double intro=f.intro()==0?1:Frame.ease(1-f.intro()/(double)Math.max(1,f.introDuration()));
        double fall=Frame.ease(f.death()/20.);
        double scale=f.kind()==Kind.POSEIDON?1.11:f.kind()==Kind.HADES?1.10:1.07;scale*=.60+.40*intro;
        Matrix4f root=eye().rotateY((float)Math.toRadians(-f.yaw())).translate(0,(float)(-.48*(1-intro)-fall*.18),0).rotateZ((float)(fall*1.32)).scale((float)scale);
        Matrix4f pelvis=rt(root,.031*Math.sin(f.stride())*Math.min(1,f.speed()*5),1.18+q.dy(),0,0,q.ry()*.22,-q.rz()*.4);
        // Sculpted garments, belts and anatomy are different for each king.
        waist(m,pelvis,p,f);
        for(int side:new int[]{-1,1})leg(m,pelvis,p,side,side<0?q.rHip():q.lHip(),side<0?q.rKnee():q.lKnee(),side<0?q.rAnkle():q.lAnkle(),f);
        fullRobe(m,pelvis,p,q,f);
        Matrix4f spine=rt(pelvis,0,.14,0,q.rx()*.42,q.ry()*.40,q.rz()*.35);
        m.loft(spine,f.kind()==Kind.HADES?p.cloth:p.skin,16,new double[][]{{-.06,.29,.20,0},{.17,.34,.225,0},{.45,.43,.26,0}});
        Matrix4f chest=rt(spine,0,.20,0,q.rx()*.58,q.ry()*.38,q.rz()*.65);
        if(f.kind()==Kind.POSEIDON)chest.scale(.97f,1f,.96f);
        if(f.kind()==Kind.HADES)chest.scale(.88f,1f,.90f);
        if(f.kind()==Kind.ZEUS)chest.scale(.94f,1f,.92f);
        torso(m,chest,p,f);
        for(int side:new int[]{-1,1}){
            arm(m,chest,p,side,side<0?q.rShoulder():q.lShoulder(),side<0?q.rSpread():q.lSpread(),side<0?q.rTwist():q.lTwist(),side<0?q.rElbow():q.lElbow(),side<0?q.rWrist():q.lWrist(),side<0?q.rGrip():q.lGrip(),f);
        }
        insignia(m,chest,p,f);
        mantle(m,chest,p,q,f);
        // Neck anchored into gorget; actual jaw, brow, cheek and nose relief.
        if(f.kind()==Kind.HADES)m.loft(chest,p.armor,16,new double[][]{{.65,.28,.198,0},{.76,.215,.17,0},{.83,.16,.145,0}});
        else m.loft(chest,p.skin,16,new double[][]{{.64,.25,.19,0},{.74,.20,.16,0},{.79,.14,.12,0}});
        Matrix4f neck=rt(chest,0,.73,0,q.neck(),0,0);
        m.loft(neck,p.skin,10,new double[][]{{-.055,.13,.11,0},{.17,.13,.105,0}});
        Matrix4f head=rt(neck,0,.21,.018,q.head(),q.ry()*.16,-q.rz()*.25);
        face(m,head,p,f);
        sovereignAura(m,head,p,q,f);
    }
    static void waist(Mesh m,Matrix4f pelvis,Palette p,Frame f){
        // Closed fluid waist. Clothing in all poses, with a single thick
        // continuous tailored belt joining leg robes to the upper coat.
        m.loft(pelvis,p.cloth,20,new double[][]{{-.22,.37,.23,0},{-.08,.405,.247,0},{.12,.36,.227,0},{.23,.30,.20,0}});
        m.loft(pelvis,p.armor,20,new double[][]{{-.23,.405,.25,0},{-.08,.425,.261,0},{.14,.38,.238,0},{.22,.32,.21,0}});
        Paint rim=f.kind()==Kind.HADES?p.trim:p.gold;
        m.loft(pelvis,rim,18,new double[][]{{.072,.389,.244,0},{.12,.400,.25,0},{.15,.365,.233,0}});
        m.gem(pelvis,v(0,.115,.276),.085,.082,.036,rim);
        m.gem(pelvis,v(0,.115,.310),.036,.046,.019,f.kind()==Kind.HADES?p.mid:f.kind()==Kind.POSEIDON?p.trim:p.light);
        // Frontal hanging cloth tabs are attached to pelvis so top seam
        // stays sealed while thighs articulate separately.
        for(int side:new int[]{-1,1}){
            Matrix4f tab=rt(pelvis,side*.145,-.13,.205,.08,side*.10,side*.06);
            m.loft(tab,p.armor,12,new double[][]{{-.31,.078,.035,.06},{-.16,.158,.07,.03},{.135,.175,.071,0}});
            m.line(tab,new Vec3[]{v(side*.11,.11,.076),v(side*.097,-.08,.08),v(side*.05,-.28,.082)},.010,rim);
        }
    }
    static void torso(Mesh m,Matrix4f chest,Palette p,Frame f){
        // Elongated, fully covered religious/royal garments (not armor or abs).
        // Base undercoat is a continuous smooth mesh and never exposes skin.
        m.loft(chest,f.kind()==Kind.HADES?p.cloth:p.skin,24,new double[][]{{-.055,.29,.215,0},{.10,.335,.230,0},{.29,.395,.241,0},{.51,.45,.252,0},{.68,.375,.216,0},{.77,.20,.152,0}});
        boolean king=f.kind()==Kind.ZEUS,sea=f.kind()==Kind.POSEIDON;
        if(king){
            // Ivory himation envelops the chest, folds arc across torso like
            // woven silk. Gold-trimmed sweeping flaps; no exposed anatomy.
            m.loft(chest,p.armor,24,new double[][]{{-.025,.309,.235,0},{.09,.352,.255,0},{.16,.365,.254,0}});
            for(int n=0;n<8;n++){
                double u=n/8.,U=(n+1.)/8.;
                for(int k=0;k<8;k++){double t=k/8.,T=(k+1.)/8.;
                    Vec3 A=classicalDrape(u,t,true),B=classicalDrape(U,t,true),C=classicalDrape(U,T,true),D=classicalDrape(u,T,true);
                    m.quad(chest,A,B,C,D,n%4==1?p.cloth:p.armor,true);
                }
            }
            m.line(chest,new Vec3[]{classicalDrape(0,0,true),classicalDrape(0,.25,true),classicalDrape(0,.5,true),classicalDrape(0,.75,true),classicalDrape(0,1,true)},.013,p.gold);

            // Royal collar and central medallion, elegant rather than knight.

            m.gem(chest,v(-.36,.62,.30),.085,.085,.035,p.gold);
            m.gem(chest,v(-.36,.62,.34),.037,.052,.013,p.trim);
        }else if(sea){
            // Classical sea king: smooth open torso, a single knotted
            // shoulder garment, sea-green cloth encircling waist below.
            m.loft(chest,p.armor,24,new double[][]{{-.025,.306,.239,0},{.10,.352,.254,0},{.19,.36,.253,0}});
            for(int n=0;n<6;n++){double u=n/6.,U=(n+1.)/6.;
                for(int k=0;k<7;k++){double t=k/7.,T=(k+1.)/7.;
                    Vec3 A=classicalDrape(u,t,false),B=classicalDrape(U,t,false),C=classicalDrape(U,T,false),D=classicalDrape(u,T,false);
                    m.quad(chest,A,B,C,D,n%3==0?p.cloth:p.armor,true);
                }
            }
            Matrix4f knot=rt(chest,.365,.618,.23,0,.11,.3);
            m.loft(knot,p.armor,14,new double[][]{{-.085,.029,.036,0},{-.033,.076,.065,0},{.05,.063,.051,0},{.09,.022,.024,0}});
            m.gem(knot,v(0,.012,.061),.028,.033,.016,p.gold);
        }else{
            // Tall black chthonic coat with a high sculpted collar and
            // rich violet/red silk underlap, not a breastplate.
            m.loft(chest,p.armor,24,new double[][]{{-.025,.303,.237,0},{.18,.355,.254,0},{.41,.435,.265,0},{.58,.44,.256,0},{.73,.24,.17,0},{.78,.17,.136,0}});
            for(int side:new int[]{-1,1}){
                Matrix4f lapel=rt(chest,side*.14,.41,.245,-.02,side*.12,side*.13);
                m.loft(lapel,p.cloth,16,new double[][]{{-.38,.038,.035,.008},{-.19,.081,.063,0},{.09,.127,.074,0},{.29,.101,.035,0}});
                m.line(lapel,new Vec3[]{v(-side*.028,-.36,.039),v(-side*.058,.02,.068),v(-side*.05,.27,.048)},.012,p.trim);
            }
            for(int side:new int[]{-1,1})m.loft(rt(chest,side*.21,.692,-.064,-.10,side*.20,side*.19),p.dark,14,new double[][]{{-.115,.09,.068,0},{.07,.115,.088,0},{.25,.08,.055,0}});
        }
    }
    static Vec3 classicalDrape(double u,double t,boolean king){
        double side=king?-1:1;
        double width=(king?.22:.15)+(king?.37:.21)*t;
        double x=side*(.36-(king?.48:.36)*t)-side*width*u;
        double y=.705-.655*t-.053*u;
        double z=.228+.071*Math.sin(t*PI)+.033*Math.sin(u*PI*6+t*3)+.03*(1-Math.abs(x)/.46);
        return v(x,y,z);
    }
    static Vec3 robeFront(double u,double t,double z,double fold){
        double x=-.45+.90*u,y=.71-.68*t;
        double w=.83+.17*Math.sin(t*PI),curv=.065*(1-Math.pow(Math.abs(2*u-1),2));
        return v(x*w+.065*Math.sin(t*PI)*(.5-u),y,z+curv+fold*Math.sin(u*TAU*3+t*4)-.09*Math.abs(2*u-1));
    }
    static void insignia(Mesh m,Matrix4f chest,Palette p,Frame f){
        if(f.kind()==Kind.ZEUS){
            // Eagle clasp on left mantle, not a breastplate print.
            Matrix4f t=rt(chest,-.335,.54,.337,0,-.20,-.17);
            for(int side:new int[]{-1,1})for(int i=0;i<3;i++){double x=side*(.052+i*.037);m.shaft(t,v(0,.015,0),v(x,.06-i*.018,.014),.018,.004,p.gold,7);}
            m.gem(t,v(0,0,.015),.031,.045,.024,p.gold);
        }else if(f.kind()==Kind.POSEIDON){
            Matrix4f crest=rt(chest,.26,.37,.375,0,.17,-.17);
            for(int i=0;i<5;i++){double a=(i-2)*.29;m.shaft(crest,v(0,-.09,0),v(Math.sin(a)*.128,Math.cos(a)*.12,-.012),.024,.003,p.trim,7);}
            m.gem(crest,v(0,-.052,.03),.037,.06,.026,p.light);
        }else{
            // Underworld key-shaped obsidian/bronze seal.
            m.gem(chest,v(0,.45,.319),.067,.086,.031,p.trim);
            m.gem(chest,v(0,.45,.345),.039,.048,.014,p.dark);
            m.shaft(chest,v(0,.387,.348),v(0,.273,.348),.014,.012,p.trim,7);
            m.shaft(chest,v(0,.303,.348),v(.04,.303,.348),.012,.011,p.mid,6);
        }
    }
    static Vec3 limbPoint(Matrix4f mat,double x,double y,double z){
        Vector3f v=mat.transformPosition(new Vector3f((float)x,(float)y,(float)z));return OlympianMiniBossModel.v(v.x,v.y,v.z);
    }
    static Vec3[] robeLeg(Pose q,int side){
        double hip=side<0?q.rHip():q.lHip(),knee=side<0?q.rKnee():q.lKnee();
        Matrix4f thigh=rt(eye(),side*.21,-.035,0,hip,side*.045,-side*.035);
        Matrix4f shin=rt(thigh,0,-.54,0,-knee,0,0);
        return new Vec3[]{limbPoint(thigh,0,0,0),limbPoint(shin,0,0,0),limbPoint(shin,0,-.51,.02)};
    }
    static Vec3 robePoint(double ang,double t,Pose q,Frame f,Vec3[] r,Vec3[] l){
        // The fabric wraps BOTH anatomical legs. Front and back adapt to
        // each reconstructed IK shin/knee so walking spreads the skirt,
        // rather than displaying separate trouser legs. Rest remains closed.
        boolean king=f.kind()==Kind.ZEUS,sea=f.kind()==Kind.POSEIDON;
        double length=king?.99:sea?.95:1.09;
        double level=t*2,blend=level%1;int segment=Math.min(1,(int)level);
        if(t>=1)blend=1;
        Vec3 R=r[segment].scale(1-blend).add(r[segment+1].scale(blend));
        Vec3 L=l[segment].scale(1-blend).add(l[segment+1].scale(blend));
        double centerZ=(R.z+L.z)*.5*t,centerX=(R.x+L.x)*.5*t;
        double rx=.378+.115*t+.045*Math.abs(R.x-L.x)*t;
        double rz=.235+.022*t+Math.abs(R.z-L.z)*.57*t;
        double sway=.026*Math.sin(f.age()*.09+t*4)*t;
        double pleat=(.018+.029*t)*Math.sin(ang*(king?10:sea?9:11)+.73*t+flowAngle(q,f));
        double hem=t*t*t*t*(king?.095:sea?.14:.035)*Math.sin(ang*2.0+.62);
        // Long, asymmetrical sculpted linen fold, highest near front-side
        // (not a horizontal rigid tube). Rear of Hades reaches almost floor.
        double y=.088-length*t+hem;
        if(f.kind()==Kind.HADES)y-=.035*t*t*Math.max(0,-Math.cos(ang));
        return v(centerX+Math.sin(ang)*(rx+pleat)+sway,y,centerZ+Math.cos(ang)*(rz+pleat)+.042*t*t*q.cloth()*Math.sin(ang+.4));
    }
    static double flowAngle(Pose q,Frame f){return .045*Math.sin(f.age()*.09)+q.cloth()*.16;}
    static void fullRobe(Mesh m,Matrix4f pelvis,Palette p,Pose q,Frame f){
        Vec3[] right=robeLeg(q,-1),left=robeLeg(q,1);
        int sectors=m.detail?40:24,rows=8;
        Paint main=p.armor,shade=p.cloth,hem=f.kind()==Kind.HADES?p.trim:p.gold;
        Paint inner=f.kind()==Kind.HADES?new Paint(IRON,0x524354):f.kind()==Kind.POSEIDON?new Paint(WHITE,0x27757c):new Paint(WHITE,0xd6cdb3);
        if(f.kind()==Kind.HADES){main=new Paint(IRON,0x544755);shade=new Paint(IRON,0x3a323e);}
        for(int i=0;i<sectors;i++){
            double A=i*TAU/sectors,B=(i+1.)*TAU/sectors;
            for(int j=0;j<rows;j++){
                double t=j/(double)rows,T=(j+1.)/rows;
                Vec3 a=robePoint(A,t,q,f,right,left),b=robePoint(B,t,q,f,right,left),c=robePoint(B,T,q,f,right,left),d=robePoint(A,T,q,f,right,left);
                // One narrow lower side slit only when actively striding,
                // never a large frontal trouser gap in the rest pose.
                boolean slit=(i==sectors/4)&&j==rows-1&&f.speed()>.075;
                if(!slit){
                    Paint mat=i%5==2?shade:main;
                    m.quad(pelvis,a,b,c,d,mat,true);
                    // Real inward lining at hem gives physical cloth edge.
                    if(j==rows-1){
                        Vec3 C=c.scale(.966),D=d.scale(.966);
                        m.quad(pelvis,d,c,C,D,inner,true);
                        m.shaft(pelvis,d,c,.008,.008,hem,5);
                    }
                }
            }
        }
        // A long asymmetric fabric fold from actual waist knot to hem;
        // no floating belt/tabs or pants silhouette.
        double angle=f.kind()==Kind.POSEIDON?-.75:f.kind()==Kind.ZEUS?-.43:.16;
        for(int i=0;i<7;i++){
            double t=i/7.,T=(i+1.)/7.;
            double a=angle+.18*t,b=angle+.18*T;
            Vec3 A=robePoint(a,t,q,f,right,left),B=robePoint(a+.43,t,q,f,right,left),C=robePoint(b+.43,T,q,f,right,left),D=robePoint(b,T,q,f,right,left);
            A=A.add(.014*Math.sin(a),0,.018*Math.cos(a));B=B.add(.018*Math.sin(a+.43),0,.018*Math.cos(a+.43));C=C.add(.020*Math.sin(b+.43),0,.022*Math.cos(b+.43));D=D.add(.018*Math.sin(b),0,.022*Math.cos(b));
            m.quad(pelvis,A,B,C,D,main,true);
            if(i==6)m.shaft(pelvis,D,C,.009,.008,hem,6);
        }
        if(f.kind()==Kind.POSEIDON){
            Matrix4f knot=rt(pelvis,-.235,.045,.230,.06,-.16,.30);
            m.loft(knot,p.armor,14,new double[][]{{-.095,.025,.037,.013},{-.03,.091,.064,0},{.073,.066,.051,0},{.115,.025,.023,0}});
        }
    }
    static void leg(Mesh m,Matrix4f pelvis,Palette p,int side,double hip,double knee,double ankle,Frame f){
        Matrix4f thigh=rt(pelvis,side*.21,-.035,0,hip,side*.045,-side*.035);
        boolean hades=f.kind()==Kind.HADES;
        Paint base=hades?p.cloth:p.skin;
        m.loft(thigh,base,16,new double[][]{{-.565,.122,.117,0},{-.25,.156,.145,0},{-.03,.166,.15,0},{.045,.148,.132,0}});
        Matrix4f shin=rt(thigh,0,-.54,0,-knee,0,0);
        m.loft(shin,base,16,new double[][]{{-.53,.103,.109,0},{-.25,.131,.124,0},{-.06,.143,.138,0},{.08,.135,.126,0}});
        Matrix4f foot=rt(shin,0,-.51,.02,ankle,side*.035,0);
        if(hades){
            m.loft(foot,p.dark,16,new double[][]{{-.133,.144,.25,.114},{-.057,.148,.246,.10},{.041,.126,.17,.039},{.087,.106,.105,0}});
            m.loft(t(foot,0,-.046,.071),p.armor,14,new double[][]{{-.06,.139,.22,.045},{.018,.141,.229,.04},{.065,.113,.138,.04}});
        }else{
            // Actual human sandal, no armored boot: skin toes and heel,
            // thin leather sole and crossed golden leather straps.
            m.loft(foot,p.skin,18,new double[][]{{-.118,.137,.236,.11},{-.055,.145,.243,.10},{.027,.119,.16,.039},{.082,.104,.103,0}});
            m.loft(foot,p.dark,16,new double[][]{{-.139,.142,.25,.11},{-.113,.15,.254,.11}});
            m.line(foot,new Vec3[]{v(-.13,-.065,.238),v(0,.005,.20),v(.13,-.065,.238)},.022,p.gold);
            for(int k:new int[]{-1,1})m.line(foot,new Vec3[]{v(k*.12,-.055,.195),v(-k*.045,.029,.104),v(-k*.10,.065,.015)},.018,p.trim);
        }
    }
    static void arm(Mesh m,Matrix4f chest,Palette p,int side,double pitch,double spread,double twist,double bend,double wristAngle,double grip,Frame f){
        Matrix4f shoulder=rt(chest,side*.51,.565,0,pitch,side*twist,side*spread);
        boolean king=f.kind()==Kind.ZEUS,sea=f.kind()==Kind.POSEIDON;
        // Continuous long closed sleeves with silk fold volumes at elbows.
        // Shoulder drapes entirely overlap the upper arm, avoiding joints.
        boolean bare=(king&&side>0)||(sea&&side<0);
        Paint armCloth=bare?p.skin:p.armor;
        m.loft(shoulder,armCloth,20,new double[][]{{-.43,.125,.124,0},{-.27,.144,.136,0},{-.08,.160,.150,0},{.08,.172,.159,0},{.15,.145,.137,0}});
        Matrix4f shoulderMantle=rt(shoulder,side*.016,.036,0,.01,0,side*.11);
        if(king&&!bare){
            m.loft(shoulderMantle,p.armor,22,new double[][]{{-.28,.16,.17,0},{-.14,.198,.184,0},{.08,.195,.182,0},{.18,.117,.113,0}});
            for(int j=0;j<5;j++){double z=(j-2)*.064;m.shaft(shoulderMantle,v(side*.06,.13,z),v(side*.19,-.24,z+.02),.038,.020,j%2==0?p.cloth:p.armor,9);}
            for(int j=0;j<2;j++){
                Matrix4f feather=rt(shoulderMantle,side*(.128+j*.051),.093-j*.035,-.123-j*.031,0,-side*.19,side*(-.45-j*.09));
                m.loft(feather,p.armor,12,new double[][]{{-.20,.035,.060,0},{-.09,.098,.104,0},{.090,.082,.086,0},{.192,.021,.038,0}});
                m.shaft(feather,v(0,-.145,.050),v(0,.155,.065),.012,.003,p.gold,7);
            }
            m.line(shoulderMantle,new Vec3[]{v(side*.10,-.18,.152),v(side*.202,-.135,.135),v(side*.23,.0,.05)},.018,p.gold);
        }else if(sea&&!bare){
            m.loft(shoulderMantle,p.armor,20,new double[][]{{-.22,.142,.15,0},{-.07,.17,.165,0},{.09,.166,.156,0},{.14,.108,.108,0}});
            for(int k=0;k<5;k++){double a=(k-2)*.44;Vec3 inner=v(side*.05,-.20,0),outer=v(side*(.18+.064*Math.cos(a)),.09,.23*Math.sin(a));m.shaft(shoulderMantle,inner,outer,.025,.010,p.trim,9);}
            for(int k=0;k<1;k++){Matrix4f fin=rt(shoulderMantle,side*(.20+k*.020),.025-k*.060,-.08-k*.038,.12,0,side*.30);m.loft(fin,p.cloth,12,new double[][]{{-.19,.019,.037,0},{-.06,.09,.084,0},{.10,.048,.064,0}});}
        }else if(!king&&!sea){
            m.loft(shoulderMantle,p.cloth,20,new double[][]{{-.28,.15,.15,0},{-.10,.186,.169,0},{.09,.179,.169,0},{.15,.111,.11,0}});
            m.loft(t(shoulderMantle,side*.012,.011,-.02),p.armor,18,new double[][]{{-.20,.143,.151,0},{.01,.183,.174,0},{.15,.111,.109,0}});
            m.line(shoulderMantle,new Vec3[]{v(side*.17,-.19,.128),v(side*.23,-.025,.077),v(side*.10,.15,.012)},.012,p.trim);
        }
        Matrix4f elbow=rt(shoulder,0,-.365,0,bend,0,0);
        m.loft(elbow,bare?p.skin:p.armor,20,new double[][]{{-.35,.107,.105,0},{-.21,.131,.128,0},{-.085,.147,.139,0},{.075,.132,.129,0}});
        if(bare)m.loft(t(elbow,0,-.285,.012),king?p.gold:p.trim,16,new double[][]{{-.055,.114,.115,0},{.002,.133,.13,0},{.063,.12,.116,0}});
        else m.loft(t(elbow,0,-.18,.012),king?p.gold:sea?p.trim:p.dark,16,new double[][]{{-.12,.116,.116,0},{-.06,.145,.143,0},{.06,.143,.14,0},{.12,.124,.126,0}});
        if(!bare)for(int j=0;j<3;j++){
            double x=(j-1)*.067; m.shaft(elbow,v(x,-.285,.131),v(x*1.15,-.06,.177),.014,.005,king?p.trim:sea?p.gold:p.trim,7);
        }
        Matrix4f hand=rt(elbow,0,-.325,0,wristAngle,side*.12,0);
        m.loft(hand,king?p.gold:sea?p.trim:p.armor,12,new double[][]{{-.045,.12,.11,0},{.05,.13,.128,0}});
        m.loft(t(hand,0,-.11,0),p.skin,10,new double[][]{{-.09,.115,.083,0},{.09,.12,.09,0}});
        if(!king)m.gem(hand,v(0,-.105,-.073),.101,.094,.034,p.armor);
        // Four distinct finger chains and thumb. Hand stays attached to
        // weapon at palm pivot, fingers curve over its grip.
        int count=m.detail?4:3;
        for(int i=0;i<count;i++){double x=(i-(count-1)*.5)*.057;
            Matrix4f finger=rt(hand,x,-.176,.027,-grip*.9,0,(i-1.5)*.012);
            m.shaft(finger,v(0,.025,0),v(0,-.06,0),.03,.027,p.skin,6);
            Matrix4f mid=rt(finger,0,-.058,0,-grip*.95,0,0);
            m.shaft(mid,v(0,.016,0),v(0,-.05,0),.028,.024,p.skin,6);
            Matrix4f tip=rt(mid,0,-.048,0,-grip*.55,0,0);m.shaft(tip,v(0,.019,0),v(0,-.032,0),.024,.019,p.skin,6);
        }
        Matrix4f thumb=rt(hand,side*.091,-.075,.025,-.45-grip*.35,0,side*.73);
        m.shaft(thumb,v(0,0,0),v(0,-.061,0),.039,.033,p.skin,7);m.shaft(rt(thumb,0,-.053,0,-grip*.88,0,0),v(0,.012,0),v(0,-.054,0),.034,.026,p.skin,7);
        if(side<0){
            double ready=king?.72:.18,cast=Frame.ease(f.effort());
            weapon(m,rt(hand,0,-.124,.074,ready+(PI*.5-ready)*cast,0,.12),p,f);
        }
        if(side>0&&f.casting()&&f.charge()>.25)m.gem(hand,v(0,-.14,.16),.035,.05,.036,p.light.alpha(.45+.55*f.effort()));
    }
    static void weapon(Mesh m,Matrix4f w,Palette p,Frame f){
        if(f.kind()==Kind.ZEUS){
            // Overlapping forked thunderbolt in three dimensions; bright
            // white core nested inside the angular solid gold shell.
            Vec3[] z={v(-.029,-.38,.012),v(-.065,-.13,.005),v(.22,.045,-.06),v(-.15,.19,.019),v(.20,.40,.083),v(.095,.52,.025),v(.31,.82,-.036)};
            Paint hot=new Paint(WHITE,0xfff7cc,255,true);
            for(int i=1;i<z.length;i++){
                double r=i==1?.05:.067,tip=i==z.length-1?.005:.058;
                m.shaft(w,z[i-1],z[i],r,tip,p.gold,7);
                m.shaft(w,z[i-1],z[i],r*1.025,tip*1.025,p.light.alpha(.84),7);
                for(int d:new int[]{-1,1})m.shaft(w,z[i-1].add(0,0,d*r*.85),z[i].add(0,0,d*tip*.85),r*.24,tip*.24,hot,6);
            }
            for(int branch:new int[]{2,4}){
                Vec3 b=z[branch];double sign=branch==2?-1:1;Vec3 u=b.add(sign*.23,.13,.17),tip=u.add(-sign*.10,.25,-.12);
                m.shaft(w,b,u,.035,.025,p.gold,6);m.shaft(w,u,tip,.028,.002,p.light,6);m.shaft(w,b,u,.018,.013,hot,5);m.shaft(w,u,tip,.014,.001,hot,5);
            }
            // Short luminous flicker arcs continuously, no generic sword blade.
            for(int j=0;j<3;j++){double a=f.age()*.44+j*2.1;Vec3 x=z[2+j];
                m.line(w,new Vec3[]{x,x.add(.07*Math.cos(a),.08,.07*Math.sin(a)),x.add(.14*Math.cos(a+.6),.15,.13*Math.sin(a+.6))},.009,hot);
            }
            return;
        }
        // Distinct sovereign armaments in the unchanged wrist coordinate
        // system: open sea trident versus dark ceremonial two-tined bident.
        boolean sea=f.kind()==Kind.POSEIDON;
        if(sea){
            m.shaft(w,v(0,-.86,0),v(0,.76,0),.056,.048,p.dark,12);
            for(int n=0;n<8;n++){double y=-.76+n*.20;m.shaft(w,v(-.027,y,-.037),v(.026,y+.10,.036),.010,.010,p.trim,7);}
            for(double y:new double[]{-.73,.56,.74})m.loft(t(w,0,y,0),p.gold,12,new double[][]{{-.055,.064,.064,0},{-.018,.084,.084,0},{.043,.063,.063,0}});
            m.loft(t(w,0,-.88,0),p.gold,10,new double[][]{{-.13,.003,.003,0},{-.026,.08,.08,0},{.075,.063,.063,0}});
            m.loft(t(w,0,.78,0),p.trim,14,new double[][]{{-.10,.074,.076,0},{.04,.13,.095,0},{.14,.101,.071,0}});
            for(int side:new int[]{-1,1}){
                Vec3[] prong={v(0,.81,0),v(side*.19,.86,0),v(side*.31,1.01,0),v(side*.34,1.22,0),v(side*.27,1.44,0),v(side*.21,1.56,0)};
                for(int i=1;i<prong.length;i++){
                    m.shaft(w,prong[i-1],prong[i],i==1?.081:.064,i==5?.002:.055,p.gold,9);
                    m.shaft(w,prong[i-1].add(0,0,.038),prong[i].add(0,0,.036),.032,i==5?.002:.024,p.trim,7);
                }
                m.shaft(w,v(side*.25,1.08,.014),v(side*.17,1.20,.025),.035,.003,p.gold,8);
            }
            m.loft(w,p.gold,10,new double[][]{{.83,.076,.066,0},{1.11,.093,.068,0},{1.28,.075,.055,0},{1.67,.001,.001,0}});
            m.shaft(w,v(0,1.00,.058),v(0,1.61,.012),.026,.001,p.light,7);
            m.gem(w,v(0,.83,.089),.054,.069,.036,p.trim);
        }else{
            m.shaft(w,v(0,-.86,0),v(0,.81,0),.058,.046,p.armor,12);
            for(double y:new double[]{-.74,-.35,.24,.67})m.loft(t(w,0,y,0),p.trim,10,new double[][]{{-.039,.064,.063,0},{.031,.067,.065,0}});
            m.loft(t(w,0,-.88,0),p.armor,10,new double[][]{{-.14,.002,.002,0},{-.06,.078,.065,0},{.038,.070,.069,0},{.07,.049,.05,0}});
            m.loft(t(w,0,.82,0),p.dark,12,new double[][]{{-.13,.088,.082,0},{.023,.142,.098,0},{.16,.11,.08,0}});
            for(int side:new int[]{-1,1}){
                // Exactly two long obsidian prongs. An angular bident
                // with soul channel, not the Poseidon trident minus one tip.
                Vec3[] prong={v(0,.83,0),v(side*.24,.94,0),v(side*.31,1.17,0),v(side*.30,1.42,0),v(side*.255,1.60,0)};
                for(int j=1;j<prong.length;j++){
                    m.shaft(w,prong[j-1],prong[j],.075,j==4?.002:.061,p.armor,8);
                    m.shaft(w,prong[j-1].add(0,0,.045),prong[j].add(0,0,.045),.018,j==4?.001:.017,p.trim,6);
                }
                m.line(w,new Vec3[]{v(side*.14,.92,.058),v(side*.26,1.13,.065),v(side*.28,1.36,.054)},.012,p.mid);
            }
            m.gem(w,v(0,.94,.07),.084,.102,.065,p.trim);
            m.gem(w,v(0,.945,.126),.045,.065,.027,p.dark);
            m.gem(w,v(0,.945,.150),.027,.047,.012,p.light);
        }
    }
    static void curl(Mesh m,Matrix4f h,Vec3 start,double radius,double length,double angle,Paint paint,int segments){
        // Rolling hair curl in physical space. Gradually tapered locks not
        // flat zigzags; gives Zeus silver curls, Hades dark curled locks.
        Vec3 prev=start;double c=Math.cos(angle),s=Math.sin(angle);
        for(int j=1;j<=segments;j++){
            double t=j/(double)segments,a=t*PI*1.5;
            Vec3 next=start.add(c*radius*(Math.sin(a)+.16*t),-length*t,s*radius*(Math.sin(a)+.16*t)-radius*.48*(1-Math.cos(a)));
            double r=radius*(.52-.29*t);m.shaft(h,prev,next,r,Math.max(.005,r*.88),paint,8);prev=next;
        }
    }
    static void face(Mesh m,Matrix4f h,Palette p,Frame f){
        boolean king=f.kind()==Kind.ZEUS,dark=f.kind()==Kind.HADES,sea=f.kind()==Kind.POSEIDON;
        if(sea)h.scale(1.05f,.98f,1.03f);
        else if(dark)h.scale(.93f,1.04f,.96f);
        Paint shadow=new Paint(SKIN,dark?0x7c666b:sea?0xa3836a:0xc6a78c);
        Paint lip=new Paint(SKIN,dark?0x806568:0xa57a69);
        Paint pupil=new Paint(VOID,dark?0x191823:sea?0x145157:0x55564c);
        // Real mature human face for all three, not helmets/masks.
        m.loft(h,p.skin,20,new double[][]{{-.25,.105,.139,.016},{-.185,.162,.171,.025},{-.09,.192,.174,.012},{.03,.204,.187,0},{.16,.189,.174,-.015},{.23,.132,.133,-.025},{.258,.077,.078,-.03}});
        for(int side:new int[]{-1,1}){
            m.loft(t(h,side*.198,-.037,-.018),p.skin,12,new double[][]{{-.073,.034,.047,0},{-.025,.051,.061,0},{.06,.048,.052,0}});
            m.gem(h,v(side*.094,-.067,.168),.083,.067,.027,p.skin);
            m.gem(h,v(side*.075,-.100,.161),.063,.071,.020,shadow);
            // Eye sockets behind anatomical upper and lower lids, white
            // sclera and small iris; emissive iris tip does not replace face.
            Matrix4f eye=rt(h,side*.082,.044,.174,0,side*.17,-side*.12);
            m.loft(eye,shadow,12,new double[][]{{-.033,.071,.023,0},{.027,.073,.031,0}});
            double blink=(f.age()%97)>93?.13:1;
            m.gem(eye,v(0,0,.020),.044,.014*blink+.004,.009,new Paint(WHITE,dark?0x9b9b91:0xf0e4cf));
            m.gem(eye,v(-side*.008,.001,.031),.018,.014*blink+.004,.006,pupil);
            if(f.casting()||f.intro()>0)m.gem(eye,v(-side*.008,.001,.036),.009,.009*blink+.002,.004,p.light.alpha(.55+.45*f.effort()));
            m.shaft(eye,v(-.045,.025,.011),v(.043,.028,.009),.021,.017,p.skin,8);
            m.shaft(eye,v(-.065,.053,-.005),v(.049,.057,-.003),.025,.017,p.hair,9);
        }
        // Nose bridge, tip and lip with proper readable relief.
        m.loft(t(h,0,.001,.181),p.skin,12,new double[][]{{-.057,.036,.045,.026},{-.018,.041,.053,.025},{.05,.027,.033,0},{.09,.019,.018,-.009}});
        m.gem(h,v(0,-.094,.189),.055,.014,.012,lip);
        // Rich swept hair shell and curls, shape differs per deity.
        m.loft(t(h,0,.098,-.061),p.hair,20,new double[][]{{-.19,.186,.118,-.047},{-.06,.214,.153,-.026},{.08,.211,.194,0},{.194,.157,.148,-.005},{.22,.079,.072,0}});
        if(king){
            // A full mass of swept silver hair around the scalp. The earlier
            // shell hid behind the forehead; this envelope overlaps the skin
            // cap above the hairline and extends behind ears and neck.
            m.loft(h,p.hair,20,new double[][]{{.108,.201,.202,-.018},{.182,.234,.216,-.020},{.255,.209,.194,-.025},{.309,.153,.140,-.035},{.334,.075,.071,-.032}});
            for(int j=0;j<12;j++){
                double theta=j*TAU/12,xx=Math.sin(theta)*.191,zz=Math.cos(theta)*.175-.020;
                // Forehead row shows complete crown hairline, not sideburns.
                Matrix4f ring=rt(h,xx,.216+.018*Math.cos(j*2.0),zz,.07,theta,.16*Math.sin(theta));
                m.loft(ring,p.hair,12,new double[][]{{-.078,.034,.041,0},{-.018,.061,.064,0},{.053,.056,.059,0},{.092,.021,.023,0}});
                curl(m,h,v(xx,.245,zz+.030),.068,.105,theta,p.hair,5);
            }
            for(int side:new int[]{-1,1})for(int j=0;j<4;j++){
                double x=side*(.176+.013*(j%2)),z=-.15+j*.068;
                Matrix4f fall=rt(h,x,.024+(j==3?.043:0),z,.09,side*.23,side*.12);
                m.loft(fall,p.hair,12,new double[][]{{-.16,.035,.044,-.025},{-.075,.075,.072,-.010},{.065,.077,.076,0},{.127,.041,.047,0}});
                curl(m,h,v(x+side*.025,.067,z+.034),.067,.177,side*.52,p.hair,6);
            }
        }
        if(sea){
            m.loft(h,p.hair,20,new double[][]{{.115,.203,.195,-.017},{.19,.23,.215,-.02},{.26,.198,.182,-.025},{.31,.11,.112,-.03}});
            for(int j=0;j<8;j++){double a=j*TAU/8;curl(m,h,v(Math.sin(a)*.188,.223,Math.cos(a)*.173-.02),.060,.15,a,p.hair,5);}
            for(int k=0;k<9;k++){
                double a=(k-4)*PI/5,xx=Math.sin(a)*.178,zz=-.061-Math.cos(a)*.12;
                Matrix4f strand=rt(h,xx,.11,zz,.10*Math.sin(f.age()*.08+k),-a*.45,.095*Math.sin(k));
                m.loft(strand,p.hair,12,new double[][]{{-.43-.042*Math.cos(k),.004,.007,-.028},{-.30,.048,.039,-.075},{-.11,.067,.055,-.038},{.10,.062,.06,0}});
                m.shaft(strand,v(.025,.06,.035),v(.035,-.27,.002),.010,.003,p.trim,6);
            }
            Matrix4f beard=rt(h,0,-.102,.145,-.10*f.effort(),0,0);
            m.loft(beard,p.hair,16,new double[][]{{-.17,.115,.073,.049},{-.08,.162,.076,.028},{.061,.144,.047,0}});
            for(int i=0;i<6;i++){double x=(i-2.5)*.045;Matrix4f lock=rt(beard,x,-.075,.045,.16+Math.sin(f.age()*.10+i)*.09,0,.07*(i-2.5));
                m.loft(lock,p.hair,12,new double[][]{{-.28+.025*Math.abs(i-2.5),.003,.005,-.005},{-.17,.036,.043,.027},{-.07,.043,.048,.025},{.04,.037,.03,0}});
            }
            // Organic coral/water-plant diadem. Each branch grows from a
            // visible bronze circlet, larger center fork, no generic spike crown.
            m.loft(t(h,0,.164,-.007),p.gold,18,new double[][]{{-.027,.211,.195,0},{.024,.218,.202,0},{.050,.203,.185,0}});
            for(int j=0;j<5;j++){double a=(j-2)*.53;Matrix4f plant=rt(h,Math.sin(a)*.209,.196,Math.cos(a)*.193-.014,-.09,a,-.16*Math.sin(a));
                double len=.145+.10*Math.cos(a);
                m.shaft(plant,v(0,0,0),v(0,len*.56,-.018),.029,.022,p.trim,8);
                m.shaft(plant,v(0,len*.5,-.017),v(-.084,len*.98,-.024),.020,.005,p.trim,7);
                m.shaft(plant,v(0,len*.55,-.017),v(.074,len*.83,.008),.015,.004,p.gold,7);
                m.gem(plant,v(0,len*.35,.023),.024,.034,.013,p.gold);
            }
        }else{
            // Zeus: full bright curls; Hades: dark curled beard and longer
            // temple hair. Each is articulated with head and jaw.
            for(int k=0;k<11;k++){double a=(k-5)*PI*.17,xx=Math.sin(a)*.174,zz=-.06-Math.cos(a)*.13;
                curl(m,h,v(xx,.174,zz),king?.059:.053,king?.15:.22,a,p.hair,5);
            }
            for(int side:new int[]{-1,1})for(int k=0;k<3;k++){
                double x=side*(.151+k*.022),z=-.027+k*.052;
                curl(m,h,v(x,.104-k*.034,z),king?.064:.055,king?.18:.24,side*.75,p.hair,5);
            }
            Matrix4f beard=rt(h,0,-.11,.137,-.115*f.effort()*(.5+.5*Math.sin(f.age()*.4)),0,0);
            m.loft(beard,p.hair,16,new double[][]{{-(king?.205:.160),.111,.066,.045},{-.075,.163,.075,.026},{.060,.144,.046,0}});
            for(int i=0;i<7;i++){double x=(i-3)*.043,len=(king?.205:.165)+.035*(1-Math.abs(i-3)/3.);
                curl(m,beard,v(x,-.045,.045),king?.049:.043,len,(i-3)*.15,p.hair,6);
            }
            if(king){
                m.loft(t(beard,0,-.04,.031),p.hair,18,new double[][]{{-.235,.062,.045,.058},{-.162,.13,.083,.061},{-.055,.171,.10,.021},{.060,.149,.048,0}});
                for(int j=0;j<9;j++){
                    double x=(j-4)*.039,len=.225+.034*(1-Math.abs(j-4)/4.);
                    Matrix4f lock=rt(beard,x,-.019,.107-.013*Math.abs(j-4),.19,0,(j-4)*.057);
                    m.loft(lock,p.hair,12,new double[][]{{-len,.008,.009,.022},{-.16,.039,.043,.022},{-.066,.052,.051,.015},{.032,.039,.034,0}});
                    curl(m,beard,v(x,-.034,.153-.012*Math.abs(j-4)),.052,len*.85,(j-4)*.11,p.hair,6);
                }
                for(int side:new int[]{-1,1}){
                    curl(m,beard,v(side*.127,.042,.070),.060,.17,side*.62,p.hair,6);
                    m.shaft(beard,v(side*.009,.060,.114),v(side*.133,.013,.105),.032,.013,p.hair,10);
                }
            }
            for(int side:new int[]{-1,1})m.shaft(beard,v(side*.012,.008,.062),v(side*.108,-.018,.052),.027,.010,p.hair,9);
            if(dark){
                m.loft(h,p.hair,20,new double[][]{{.115,.200,.196,-.018},{.197,.225,.214,-.027},{.257,.211,.183,-.035},{.304,.117,.10,-.035}});
                for(int j=0;j<10;j++){double a=j*TAU/10;curl(m,h,v(Math.sin(a)*.188,.223,Math.cos(a)*.175-.025),.061,.15,a,p.hair,5);}
                // A readable dark flowing beard with rounded exterior rather
                // than just a narrow chin polygon.
                m.loft(t(beard,0,-.035,.034),p.hair,18,new double[][]{{-.190,.072,.047,.041},{-.12,.133,.08,.04},{-.02,.159,.087,.018},{.051,.128,.041,0}});
                for(int j=0;j<7;j++)curl(m,beard,v((j-3)*.043,-.029,.115-.009*Math.abs(j-3)),.047,.188,(j-3)*.14,p.hair,6);
            }
            if(king){
                // Actual two laurel branches, not pointed helmet crown.
                for(int side:new int[]{-1,1}){
                    Vec3[] arc=new Vec3[6];for(int j=0;j<6;j++){double a=.42+j*.39;arc[j]=v(side*Math.sin(a)*.205,.202+.008*j,Math.cos(a)*.195-.025);}
                    m.line(h,arc,.016,p.gold);
                    for(int j=0;j<5;j++){Vec3 c=arc[j];double a=.42+j*.39;
                        Matrix4f leaf=rt(h,c.x,.228+.007*j,c.z,0,side*a,-side*.40);
                        m.loft(leaf,p.gold,10,new double[][]{{-.041,.011,.012,0},{.005,.039,.021,0},{.056,.028,.019,0},{.087,.002,.002,0}});
                    }
                }
                m.gem(h,v(0,.217,.18),.041,.050,.028,p.gold);
            }else{
                // Tall cylindrical classical royal crown. Smooth straight
                // walls, subtle bronze trim and no spiky villain points.
                m.loft(t(h,0,.245,-.018),p.armor,20,new double[][]{{-.08,.203,.186,0},{-.035,.210,.193,0},{.148,.181,.165,0},{.178,.173,.155,0}});
                m.loft(t(h,0,.245,-.018),p.trim,20,new double[][]{{-.045,.213,.196,0},{-.017,.215,.197,0}});
                m.loft(t(h,0,.245,-.018),p.trim,20,new double[][]{{.146,.184,.168,0},{.164,.181,.164,0}});
                m.gem(h,v(0,.266,.199),.035,.055,.016,p.trim);
                m.gem(h,v(0,.266,.219),.020,.032,.008,p.mid);
            }
        }
    }
    static void sovereignAura(Mesh m,Matrix4f h,Palette p,Pose q,Frame f){
        // Three-dimensional sacred geometry and elemental material,
        // connected visually to unique silhouettes without changing hitbox.
        double flow=f.age()*.07;
        if(f.kind()==Kind.ZEUS){
            Paint hot=new Paint(WHITE,0xfff4b3,255,true);
            // Golden broken sun corona behind laurel and silver hair.
            int n=m.detail?28:16;
            for(int i=0;i<n;i++){
                double a=(i+.12)*TAU/n,b=(i+.81)*TAU/n;
                Vec3 A=v(Math.cos(a)*.40,.075+Math.sin(a)*.40,-.30),B=v(Math.cos(b)*.40,.075+Math.sin(b)*.40,-.30);
                m.shaft(h,A,B,.018,.018,p.gold,7);
                m.shaft(h,A.add(0,0,.017),B.add(0,0,.017),.009,.009,hot,6);
                if(i%4==0){
                    double c=(a+b)*.5,r=.47+.017*Math.sin(flow+i);
                    Vec3 base=v(Math.cos(c)*.415,.075+Math.sin(c)*.415,-.31),tip=v(Math.cos(c)*r,.075+Math.sin(c)*r,-.30);
                    m.shaft(h,base,tip,.027,.002,p.gold,7);m.shaft(h,base.add(0,0,.024),tip.add(0,0,.024),.010,.001,p.light,6);
                }
            }
            // Curved electric arcs dance around corona (always present),
            // concentrated at outer edge and not flooding facial readability.
            for(int j=0;j<4;j++){double a=j*PI*.5+flow*.64;
                Vec3 A=v(.46*Math.cos(a),.075+.46*Math.sin(a),-.28);
                Vec3 B=v(.52*Math.cos(a+.10),.075+.52*Math.sin(a+.10),-.235);
                Vec3 C=v(.45*Math.cos(a+.23),.075+.45*Math.sin(a+.23),-.255);
                Vec3 D=v(.54*Math.cos(a+.35),.075+.54*Math.sin(a+.35),-.29);
                m.line(h,new Vec3[]{A,B,C,D},.009,hot);
            }
        }else if(f.kind()==Kind.POSEIDON){
            // Unequal wave ribbons, not a flat ring: curl rises from each
            // side of crown into suspended cresting translucent sea fins.
            Paint water=new Paint(WHITE,0x65e1d2,125,true),foam=new Paint(WHITE,0xd6fff1,220,true);
            for(int side:new int[]{-1,1}){
                int n=m.detail?12:8;
                for(int j=0;j<n;j++){
                    double a=j/(double)n,b=(j+1.)/n;
                    if(a>.78||a<.05)continue;
                    Vec3 A=seaCrest(side,a,0,flow),B=seaCrest(side,b,0,flow),C=seaCrest(side,b,1,flow),D=seaCrest(side,a,1,flow);
                    double fade=Math.sin(a*PI)*.65;
                    m.quad(h,A,B,C,D,water.alpha(fade),true);
                    if(j%2==0)m.shaft(h,D,C,.009,.004,foam.alpha(fade+.22),6);
                }
                for(int j=0;j<3;j++){double a=.25+j*.21;Vec3 d=seaCrest(side,a,1.0,flow).add(side*.035,.027,.02);m.gem(h,d,.011,.026,.012,foam.alpha(.82));}
            }
        }else{
            // Three obsidian crescent arcs behind dark high collar. The
            // separate hovering soul stones revolve slowly, not a gold halo.
            Paint soul=new Paint(WHITE,0x8cd7bc,180,true);
            for(int side:new int[]{-1,1})for(int i=0;i<10;i++){
                double a=-.96+i*.20,b=a+.18;Vec3 A=v(side*(.36+.095*Math.cos(a)),.04+.40*Math.sin(a),-.28-.08*Math.cos(a));
                Vec3 B=v(side*(.36+.095*Math.cos(b)),.04+.40*Math.sin(b),-.28-.08*Math.cos(b));
                m.shaft(h,A,B,.036,.029,p.dark,9);
                m.shaft(h,A.add(0,0,.027),B.add(0,0,.027),.008,.008,p.mid.alpha(.76),6);
            }
            for(int j=0;j<3;j++){
                double a=j*TAU/3+flow*.42;Vec3 c=v(.47*Math.cos(a),.068+.48*Math.sin(a),-.27+.07*Math.sin(a*2));
                Matrix4f stone=rt(h,c.x,c.y,c.z,flow*.2,a,.32);
                m.gem(stone,v(0,0,0),.036,.080,.034,p.armor);
                m.gem(stone,v(0,0,.035),.014,.039,.010,soul);
            }
        }
    }
    static Vec3 seaCrest(int side,double a,double width,double flow){
        double angle=-.70+a*PI*.94,rad=.19+.19*a+.055*width;
        return v(side*(.15+rad*Math.cos(angle)),.02+rad*Math.sin(angle)+.05*width*Math.sin(a*PI),-.27-.12*Math.sin(a*PI)-.045*Math.cos(flow+a*7)*width);
    }
    static void mantle(Mesh m,Matrix4f chest,Palette p,Pose q,Frame f){
        boolean king=f.kind()==Kind.ZEUS,sea=f.kind()==Kind.POSEIDON;
        int spans=m.detail?12:7;
        if(king){
            // Ivory mantle drapes from LEFT shoulder only. No generic cape.
            for(int j=0;j<spans;j++){double a=j/(double)spans,b=(j+1.)/spans;
                for(int row=0;row<6;row++){double y=row/6.,Y=(row+1.)/6.;
                    Vec3 A=kingFold(a,y,q,f),B=kingFold(b,y,q,f),C=kingFold(b,Y,q,f),D=kingFold(a,Y,q,f);
                    m.quad(chest,A,B,C,D,p.armor,true);
                    m.quad(chest,D.add(0,0,.020),C.add(0,0,.020),B.add(0,0,.020),A.add(0,0,.020),p.cloth,true);
                    if(row==5)m.shaft(chest,D,C,.009,.009,p.gold,6);
                }
            }
            return;
        }
        if(sea){
            // Unequal streaming fins trail from one shoulder and belt,
            // visibly different from Hades's fabric cloak.
            for(int side:new int[]{-1,1})for(int j=0;j<4;j++){
                for(int row=0;row<5;row++){
                    double y=row/5.,Y=(row+1.)/5.,x=j/4.,X=(j+1.)/4.;
                    Vec3 A=seaFin(side,x,y,q,f),B=seaFin(side,X,y,q,f),C=seaFin(side,X,Y,q,f),D=seaFin(side,x,Y,q,f);
                    m.quad(chest,A,B,C,D,j%2==0?p.cloth:p.armor,true);
                    if(j==0||j==3)m.shaft(chest,j==0?A:B,j==0?D:C,.009,.005,p.trim,6);
                }
            }
            return;
        }
        // Hades only: full floor-length royal drapery folds, high shoulder
        // collar, weighty pleats, open near the front to expose IK legs.
        double width=.77,height=1.88;
        for(int side:new int[]{-1,1}){
            m.gem(chest,v(side*.34,.58,.258),.057,.065,.035,p.trim);
            m.shaft(chest,v(side*.34,.58,.265),v(side*.46,.63,-.195),.025,.023,p.dark,8);
        }
        for(int k=0;k<spans;k++){
            double x0=(2*k/(double)spans-1),x1=(2*(k+1)/(double)spans-1);
            for(int row=0;row<7;row++){
                Vec3 A=clothPoint(x0,row/7.,width,height,q,f),B=clothPoint(x1,row/7.,width,height,q,f),C=clothPoint(x1,(row+1)/7.,width,height,q,f),D=clothPoint(x0,(row+1)/7.,width,height,q,f);
                m.quad(chest,A,B,C,D,k%3==0?p.dark:p.cloth,true);m.quad(chest,D.add(0,0,.035),C.add(0,0,.035),B.add(0,0,.035),A.add(0,0,.035),p.armor,true);
                if(row==6)m.shaft(chest,D,C,.012,.012,p.trim,6);
                if(k==0||k==spans-1)m.shaft(chest,k==0?A:B,k==0?D:C,.012,.012,p.trim,6);
            }
        }
    }
    static Vec3 kingFold(double u,double y,Pose q,Frame f){
        double x=-.53+u*.78-(.14+.025*Math.sin(f.age()*.08))*y,fold=Math.sin(u*PI*7+y*2)*.062*y;
        return v(x,.70-y*1.49,-.19-.16*Math.abs(u-.5)-.18*y-q.cloth()*y*y*.44+fold);
    }
    static Vec3 seaFin(int side,double u,double y,Pose q,Frame f){
        double x=side*(.35+.41*y+u*.32*(.9-.55*y)),d=side<0?1.03:1.43;
        return v(x,.56-y*d+.047*Math.sin(u*PI*2+y*3-f.age()*.13)*y,-.18-.24*y-q.cloth()*y*y*.30-.06*Math.sin(u*PI*4+y*4)*y);
    }
    static Vec3 clothPoint(double x,double y,double width,double length,Pose q,Frame f){
        double ripple=Math.sin(x*10.5+y*3-f.age()*.13)*.055*y;
        return v(x*width*(.76+.24*y)+.06*Math.sin(f.age()*.075+y*4)*y,
            .65-y*length,
            -.25-.12*Math.abs(x)-.11*y-q.cloth()*y*y*.39-ripple);
    }

    /** Shared lit / emissive mesh primitives. Proper winding and normals,
     * per-material tint, specular and mapped atlas cells. All passes use the
     * same joint positions. Transparent effects use double-sided quads. */
    static final class Mesh {
        final PoseStack.Pose stack; final VertexConsumer out; final int light; final Vec3 eye;final boolean detail,glow,hurt,electric,cloud;
        Mesh(PoseStack.Pose stack,VertexConsumer out,int light,Vec3 eye,boolean detail,boolean glow,boolean hurt){
            this(stack,out,light,eye,detail,glow,hurt,false,false);
        }
        Mesh(PoseStack.Pose stack,VertexConsumer out,int light,Vec3 eye,boolean detail,boolean glow,boolean hurt,boolean electric,boolean cloud){
            this.stack=stack;this.out=out;this.light=light;this.eye=eye;this.detail=detail;this.glow=glow;this.hurt=hurt;this.electric=electric;this.cloud=cloud;
        }
        Vec3 xf(Matrix4f m,Vec3 p){Vector3f a=m.transformPosition(new Vector3f((float)p.x,(float)p.y,(float)p.z));return v(a.x,a.y,a.z);}
        void quad(Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Vec3 d,Paint p,boolean two){
            if(electric||cloud||p.glow!=glow||p.alpha<2)return;
            a=xf(m,a);b=xf(m,b);c=xf(m,c);d=xf(m,d);Vec3 n=b.subtract(a).cross(c.subtract(a));
            if(n.lengthSqr()<.00000001)n=b.subtract(a).cross(d.subtract(a));if(n.lengthSqr()<.00000001)return;n=n.normalize();
            face(a,b,c,d,n,p);if(two)face(d,c,b,a,n.scale(-1),p);
        }
        void face(Vec3 a,Vec3 b,Vec3 c,Vec3 d,Vec3 n,Paint p){
            double shade=1;
            if(!glow){
                double diff=Math.max(0,n.dot(v(-.41,.65,.64))),rim=Math.max(0,n.dot(v(.51,.05,-.8)));
                Vec3 view=eye.subtract(a.add(b).add(c).add(d).scale(.25)).normalize(),half=view.add(-.41,.65,.64).normalize();
                double spec=Math.pow(Math.max(0,n.dot(half)),14);
                shade=.63+.39*diff+.11*rim+((p.tile<=3)?spec*.47:spec*.13);
            }
            int color=p.alpha<<24| ((int)Math.clamp((p.color>>16&255)*shade*(hurt?1.14:1),0,255)<<16)|
                        ((int)Math.clamp((p.color>>8&255)*shade*(hurt?.77:1),0,255)<<8)|
                        (int)Math.clamp((p.color&255)*shade*(hurt?.76:1),0,255);
            float u=(p.tile%4*64+3)/256f,U=(p.tile%4*64+60)/256f,w=(p.tile/4*64+3)/256f,W=(p.tile/4*64+60)/256f;
            put(a,n,u,W,color);put(b,n,U,W,color);put(c,n,U,w,color);put(d,n,u,w,color);
        }
        void put(Vec3 a,Vec3 n,float u,float v,int color){
            out.addVertex(stack,(float)a.x,(float)a.y,(float)a.z).setColor(color).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(glow?LightCoordsUtil.FULL_BRIGHT:light).setNormal(stack,(float)n.x,(float)n.y,(float)n.z);
        }
        void puff(Vec3 center,double rx,double ry,int color,double alpha,double spin){
            if(!cloud||alpha<.012||rx<.02||ry<.02)return;
            Vec3 normal=eye.subtract(center).normalize(),u=normal.cross(v(0,1,0)).normalize();
            if(u.lengthSqr()<.001)u=v(1,0,0);
            Vec3 up=normal.cross(u).normalize();double a=Math.cos(spin),b=Math.sin(spin);
            Vec3 x=u.scale(a).add(up.scale(b)).scale(rx),y=up.scale(a).subtract(u.scale(b)).scale(ry);
            int rgba=(int)Math.clamp(alpha*255,0,255)<<24|color;
            put(center.subtract(x).subtract(y),normal,0,1,rgba);
            put(center.add(x).subtract(y),normal,1,1,rgba);
            put(center.add(x).add(y),normal,1,0,rgba);
            put(center.subtract(x).add(y),normal,0,0,rgba);
            // Texture has a continuous soft alpha falloff; two-sided volume
            // is represented by independent overlapping world-depth billows.
        }
        void raw(Vec3 p,float red,float green,float blue,float alpha){
            out.addVertex(stack.pose(),(float)p.x,(float)p.y,(float)p.z).setColor(red,green,blue,alpha);
        }
        void tri(Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Paint p){quad(m,a,b,c,c,p,false);}
        void shaft(Matrix4f m,Vec3 a,Vec3 b,double r,double s,Paint p,int sides){
            if(electric||cloud||p.glow!=glow||p.alpha<2)return;sides=detail?sides:Math.min(6,sides);
            Vec3 unit=b.subtract(a).normalize();if(unit.lengthSqr()<.00001)return;
            Vec3 right=unit.cross(Math.abs(unit.y)>.9?v(1,0,0):v(0,1,0)).normalize(),up=unit.cross(right);
            for(int i=0;i<sides;i++){double t=i*TAU/sides,u=(i+1)*TAU/sides;Vec3 x=right.scale(Math.cos(t)).add(up.scale(Math.sin(t))),y=right.scale(Math.cos(u)).add(up.scale(Math.sin(u)));
                quad(m,a.add(x.scale(r)),a.add(y.scale(r)),b.add(y.scale(s)),b.add(x.scale(s)),p,false);
                if(!glow){tri(m,a,a.add(y.scale(r)),a.add(x.scale(r)),p);tri(m,b,b.add(x.scale(s)),b.add(y.scale(s)),p);}
            }
        }
        void line(Matrix4f m,Vec3[] path,double r,Paint p){for(int i=1;i<path.length;i++)shaft(m,path[i-1],path[i],r,r,p,6);}
        void loft(Matrix4f m,Paint p,int sides,double[][] sec){
            if(electric||cloud||p.glow!=glow||p.alpha<2)return;sides=detail?sides:Math.max(6,Math.min(9,sides));
            for(int i=0;i<sides;i++){
                double a=(i+.5)*TAU/sides,b=(i+1.5)*TAU/sides;
                for(int j=1;j<sec.length;j++)quad(m,ring(sec[j-1],a),ring(sec[j],a),ring(sec[j],b),ring(sec[j-1],b),p,false);
                if(!glow){double[] lo=sec[0],hi=sec[sec.length-1];tri(m,v(0,lo[0],lo[3]),ring(lo,a),ring(lo,b),p);tri(m,v(0,hi[0],hi[3]),ring(hi,b),ring(hi,a),p);}
            }
        }
        Vec3 ring(double[] a,double t){return v(Math.cos(t)*a[1],a[0],a[3]+Math.sin(t)*a[2]);}
        void gem(Matrix4f m,Vec3 p,double x,double y,double z,Paint paint){loft(t(m,p.x,p.y,p.z),paint,8,new double[][]{{-y,.001,.001,0},{-y*.4,x,z,0},{y*.4,x*.88,z*.88,0},{y,.001,.001,0}});}
    }
}
