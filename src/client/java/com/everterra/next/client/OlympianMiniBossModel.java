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
            case ZEUS -> new Palette(new Paint(SKIN,0xffffe8c7),new Paint(SILVER,0xfff0d2),new Paint(GOLD,0xffd86d),new Paint(BRONZE,0xa98957),new Paint(IRON,0x665c66),new Paint(NAVY,0x4c647b),new Paint(HAIR,0xfff9eb),new Paint(WHITE,0xffd921,255,true),new Paint(EMBER,0xffb627,180,true));
            case POSEIDON -> new Palette(new Paint(SKIN,0xadd2c7),new Paint(IRON,0x348895),new Paint(GOLD,0xdab67d),new Paint(BRONZE,0x68c4bc),new Paint(NAVY,0x658f85),new Paint(NAVY,0x219195),new Paint(SILVER,0x53c3d0),new Paint(WHITE,0x58f4de,255,true),new Paint(WHITE,0x2b9eb2,180,true));
            case HADES -> new Palette(new Paint(SILVER,0x777e91),new Paint(IRON,0x746781),new Paint(BRONZE,0xad8f79),new Paint(SILVER,0xa9a9b8),new Paint(IRON,0x262337),new Paint(NAVY,0x66394f),new Paint(VOID,0x6e6380),new Paint(WHITE,0x64ffb8,255,true),new Paint(WHITE,0xcf3d67,170,true));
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
    static Pose sample(Frame f){
        double s=Math.clamp(f.speed()*5.5,0,1)*(1-f.effort()*.65),walk=f.stride(),sn=Math.sin(walk),cs=Math.cos(walk),breath=Math.sin(f.age()*.075);
        double zeus=f.kind()==Kind.ZEUS?1:0,heavy=f.kind()==Kind.HADES?.85:1.0;
        double hover=zeus*f.lift()*(f.phase()>1?1:.25),gait=s*(1-hover);
        double kp=Math.max(0,-sn)*.75*gait,kq=Math.max(0,sn)*.75*gait;
        double dy=-.04*gait+.048*Math.abs(cs)*gait+.025*breath*(1-gait);
        Pose idle=new Pose(.08*gait-.045*hover,-.10*sn*gait,-.055*f.bank(),dy,-.03*breath,.025*breath,
            -.18-.62*sn*gait,.16,.09,-.35-.18*cs*gait,.02,.83,
            -.05+.62*sn*gait,.20,-.04,-.22+.18*cs*gait,.06,.31,
            .61*sn*gait+.29*hover,kp+.13*hover,-.19*sn*gait-kp*.5,
            -.61*sn*gait-.32*hover,kq+.23*hover,.19*sn*gait-kq*.5,
            .10+.35*gait+.40*hover);
        if(f.intro()>0||f.transition()>0){
            double p=f.intro()>0?1-f.intro()/(double)Math.max(1,f.introDuration()):1-f.transition()/36.;
            double bloom=Math.sin(PI*Math.clamp(p,0,1));
            Pose chosen=new Pose(-.12*bloom,0,0,.06*bloom,-.25*bloom,.02,-1.25,.68,.1,-.8,-.2,.8,-1.25,.68,-.1,-.8,.2,.1,
                -.12,.27,-.13,.12,.27,-.12,.55+bloom*.25);
            return idle.mix(chosen,bloom*.93);
        }
        if(!f.casting()||f.attack()>4)return idle;
        double q=f.charge(),a=f.impact(),pulse=Math.sin(Math.PI*Frame.clamp(a*1.65)),charge=f.tick()<f.windup()?q:1;
        double hit=f.tick()>=f.windup()?1:0;
        int skill=f.attack();
        Pose chosen=switch(f.kind()){
            case ZEUS -> switch(skill){
                case 0 -> new Pose(-.10-.23*charge+.34*pulse,-.22,.06,.04,-.21,.0,-2.66+1.22*hit,.43,.18,-.72-.35*pulse,-.23,.83,-.76,.55,-.20,-1.20,.25,.13,-.27,.40,-.18,.34,.20,-.12,.54);
                case 1 -> new Pose(.42,.42,-.12,-.12,-.25,.10,-1.12,.42,.62,-.9,.18,.98,.44,.75,-.18,-.63,.2,.33,-.62,.40,.04,.92,.48,-.52,.88);
                case 2 -> new Pose(-.18,0,.06,.08,-.2,0,-1.45,.34,-.1,-1.46,.1,.83,-1.45,.57,.22,-1.46,-.40,.15,.23,.16,-.12,-.23,.31,-.21,.80);
                case 3 -> new Pose(-.18+.22*pulse,-.29,.14,-.06,-.26,.02,-2.60,.21,.35,-.30-.55*hit,-.10,.88,-.36,.78,-.32,-.65,.40,.08,.17,.35,-.09,-.2,.22,.02,.72);
                default -> new Pose(-.23+.40*hit,0,.02,.12,-.36,0,-2.80,.35,.11,-.60-.45*hit,-.22,.9,-2.50,.48,-.11,-.68-.45*hit,.22,.28,.30,.22,-.12,-.28,.44,-.23,.95);
            };
            case POSEIDON -> switch(skill){
                case 0 -> new Pose(.28,.55-1.05*hit,-.10,-.09,-.18,0,-1.48,.52,-.6,-.74,.14,.96,-.70,.50,.5,-.9,.1,.28,-.35,.25,-.14,.44,.62,-.28,.56);
                case 1 -> new Pose(-.13,.36,.12,.03,-.26,0,-1.58,.48,.3,-.64,-.34,.91,-1.90,.62,-.32,-.89,.40,.12,-.16,.31,-.16,.30,.34,-.18,.83);
                case 2 -> new Pose(-.22+.62*hit,.14,.06,-.23*hit,-.10,.08,-2.65+1.98*hit,.12,.14,-.86+.59*hit,-.2,.96,-1.25+.87*hit,.31,-.08,-1.05,.22,.35,-.26,.64,-.30,.28,.71,-.23,.72);
                case 3 -> new Pose(.15,.23-.46*hit,-.03,-.10,-.20,0,-1.26,.44,.47,-.69,.28,.9,-1.86,.59,-.6,-.58,-.19,.1,.45,.52,-.18,-.36,.40,-.15,.91);
                default -> new Pose(-.26+.62*pulse,0,0,.05-.12*pulse,-.30,.05,-2.49,.53,.34,-.56,-.30,.91,-2.40,.60,-.34,-.58,.30,.08,-.30,.56,-.18,.27,.53,-.21,.98);
            };
            case HADES -> switch(skill){
                case 0 -> new Pose(.11,.65-1.26*hit,-.19,-.08,-.13,-.12,-1.24,.50,-.68,-.95,.27,.97,-.24,.50,.25,-.65,.16,.40,-.39,.43,-.19,.41,.46,-.24,.64);
                case 1 -> new Pose(.03,-.18,.07,-.09,-.08,.07,-1.00,.24,.25,-1.40,.09,.92,-1.74,.29,.22,-.60,-.34,.02,.17,.31,-.11,-.24,.36,-.17,.40);
                case 2 -> new Pose(-.16,0,.03,.02,-.15,0,-1.44,.77,-.19,-1.02,-.18,.87,-1.64,.91,.13,-1.1,.14,.07,-.12,.35,-.19,.24,.27,-.14,.75);
                case 3 -> new Pose(.21,-.42,.06,-.13,-.18,.12,-2.45+1.5*hit,.23,.12,-.72,-.23,.94,-1.46,.61,.09,-.95,.28,.21,-.25,.55,-.20,.42,.49,-.26,.62);
                default -> new Pose(-.23+.42*hit,.12,0,.03-.17*pulse,-.28,.03,-2.18,.50,.16,-.82,.24,.93,-1.86,.86,-.3,-1.05,-.2,.05,-.28,.50,-.19,.31,.6,-.24,1.04);
            };
        };
        return idle.mix(chosen,f.effort()*heavy);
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
        double scale=f.kind()==Kind.POSEIDON?1.055:1;scale*=.60+.40*intro;
        Matrix4f root=eye().rotateY((float)Math.toRadians(-f.yaw())).translate(0,(float)(-.48*(1-intro)-fall*.18),0).rotateZ((float)(fall*1.32)).scale((float)scale);
        Matrix4f pelvis=rt(root,0,1.25+q.dy(),0,0,q.ry()*.22,-q.rz()*.4);
        // Lower torso and full, layered waist armor. Actual legs carry greaves,
        // vambraces and articulated parts without detached decorative joints.
        m.loft(pelvis,p.dark,12,new double[][]{{-.16,.27,.18,0},{-.01,.40,.25,0},{.21,.39,.24,0},{.28,.31,.20,0}});
        m.loft(pelvis,p.gold,12,new double[][]{{.04,.42,.26,0},{.15,.43,.27,0},{.18,.35,.24,0}});
        m.gem(pelvis,v(0,.115,.285),.125,.11,.055,p.trim);m.gem(pelvis,v(0,.115,.33),.07,.07,.023,p.gold);
        for(int side:new int[]{-1,1})leg(m,pelvis,p,side,side<0?q.rHip():q.lHip(),side<0?q.rKnee():q.lKnee(),side<0?q.rAnkle():q.lAnkle(),f);
        // Articulated pelvis to lumbar spine and thick torso plates.
        Matrix4f spine=rt(pelvis,0,.14,0,q.rx()*.42,q.ry()*.40,q.rz()*.35);
        m.loft(spine,p.dark,12,new double[][]{{-.06,.29,.20,0},{.17,.34,.225,0},{.45,.43,.26,0}});
        Matrix4f chest=rt(spine,0,.20,0,q.rx()*.58,q.ry()*.38,q.rz()*.65);
        m.loft(chest,p.skin,12,new double[][]{{-.02,.30,.22,0},{.22,.40,.25,0},{.48,.51,.28,0},{.69,.45,.22,0},{.77,.24,.18,0}});
        m.loft(chest,p.armor,14,new double[][]{{.03,.32,.24,0},{.15,.39,.27,0},{.43,.53,.31,0},{.61,.50,.30,0},{.72,.28,.22,0}});
        // Sculpted split pectorals, bevel ridges, side ribs and spine plates.
        for(int side:new int[]{-1,1}){
            Matrix4f plate=rt(chest,side*.25,.44,.255,-.10,side*.16,-side*.13);
            m.loft(plate,p.armor,10,new double[][]{{-.22,.12,.06,0},{-.14,.22,.09,0},{.12,.25,.105,0},{.20,.14,.06,0}});
            m.line(plate,new Vec3[]{v(-.17,-.16,.07),v(-.23,.10,.075),v(0,.22,.08),v(.22,.12,.065)},.021,p.gold);
            for(int n=0;n<3;n++){Matrix4f rib=rt(chest,side*(.27+.026*n),.16+.076*n,.237,.0,side*.24,side*.12);m.loft(rib,p.trim,10,new double[][]{{-.026,.13,.06,0},{.025,.16,.058,0},{.052,.122,.033,0}});}
            for(int n=0;n<3;n++){Matrix4f sc=rt(chest,side*(.24+n*.04),.16+n*.21,-.24,.02,side*.20,-side*.12);m.loft(sc,p.armor,10,new double[][]{{-.13,.1,.05,0},{-.09,.15,.082,0},{.1,.19,.082,0},{.14,.12,.05,0}});}
            arm(m,chest,p,side,side<0?q.rShoulder():q.lShoulder(),side<0?q.rSpread():q.lSpread(),side<0?q.rTwist():q.lTwist(),side<0?q.rElbow():q.lElbow(),side<0?q.rWrist():q.lWrist(),side<0?q.rGrip():q.lGrip(),f);
        }
        insignia(m,chest,p,f);
        mantle(m,chest,p,q,f);
        // Neck anchored into gorget; actual jaw, brow, cheek and nose relief.
        m.loft(chest,p.gold,12,new double[][]{{.65,.26,.20,0},{.72,.24,.20,0},{.77,.19,.145,0}});
        Matrix4f neck=rt(chest,0,.73,0,q.neck(),0,0);
        m.loft(neck,p.skin,10,new double[][]{{-.055,.13,.11,0},{.17,.13,.105,0}});
        Matrix4f head=rt(neck,0,.21,.018,q.head(),q.ry()*.16,-q.rz()*.25);
        face(m,head,p,f);
    }
    static void insignia(Mesh m,Matrix4f chest,Palette p,Frame f){
        if(f.kind()==Kind.ZEUS){
            Vec3[] eagle={v(-.33,.53,.331),v(-.19,.49,.36),v(-.09,.57,.36),v(0,.44,.39),v(.09,.57,.36),v(.19,.49,.36),v(.33,.53,.331)};
            m.line(chest,eagle,.028,p.gold);m.gem(chest,v(0,.35,.34),.09,.13,.045,p.gold);m.line(chest,new Vec3[]{v(.055,.43,.393),v(-.045,.35,.397),v(.025,.35,.397),v(-.035,.26,.394)},.018,p.light);
        }else if(f.kind()==Kind.POSEIDON){
            for(int i=0;i<5;i++){double a=(i-2)*.35;Matrix4f s=rt(chest,Math.sin(a)*.24,.43+Math.cos(a)*.05,.325,0,a*.25,-a);m.loft(s,p.trim,8,new double[][]{{-.13,.045,.035,0},{-.02,.075,.062,0},{.11,.065,.04,0},{.16,.02,.012,0}});}
            m.gem(chest,v(0,.38,.406),.06,.084,.028,p.light);
        }else{
            m.loft(t(chest,0,.39,.306),p.dark,8,new double[][]{{-.17,.013,.03,0},{-.09,.15,.06,0},{.13,.19,.08,0},{.20,.085,.04,0}});
            m.line(chest,new Vec3[]{v(-.18,.50,.37),v(-.11,.33,.40),v(0,.23,.39),v(.11,.33,.40),v(.18,.50,.37)},.013,p.mid);m.gem(chest,v(0,.40,.395),.048,.10,.027,p.light);
        }
        for(int side:new int[]{-1,1})m.line(chest,new Vec3[]{v(side*.10,.70,.20),v(side*.32,.66,.26),v(side*.43,.48,.29)},.018,p.gold);
    }
    static void leg(Mesh m,Matrix4f pelvis,Palette p,int side,double hip,double knee,double ankle,Frame f){
        Matrix4f thigh=rt(pelvis,side*.21,-.035,0,hip,side*.045,-side*.035);
        m.loft(thigh,p.dark,10,new double[][]{{-.56,.128,.12,0},{-.27,.155,.15,0},{-.06,.172,.15,0},{.045,.16,.135,0}});
        Matrix4f cuisse=t(thigh,0,-.10,.03);
        m.loft(cuisse,p.armor,10,new double[][]{{-.39,.13,.15,0},{-.15,.17,.18,0},{.09,.17,.17,0}});
        m.line(cuisse,new Vec3[]{v(side*.1,.06,.17),v(side*.12,-.18,.186),v(side*.068,-.34,.16)},.013,p.gold);
        // A segmented skirt panel follows actual hips with separate lower guards.
        Matrix4f skirt=rt(thigh,side*.09,.04,0,-.07,side*.04,side*.12);
        for(int i=0;i<3;i++){Matrix4f row=t(skirt,side*.03,-.10-i*.11,.04);m.loft(row,p.gold,8,new double[][]{{-.08,.125,.176,0},{-.02,.147,.20,0},{.06,.135,.18,0}});m.loft(t(row,0,.012,.018),p.armor,8,new double[][]{{-.048,.12,.169,0},{.04,.12,.17,0}});}
        Matrix4f shin=rt(thigh,0,-.54,0,-knee,0,0);
        m.loft(shin,p.dark,10,new double[][]{{-.53,.10,.105,0},{-.25,.13,.125,0},{-.06,.14,.13,0},{.08,.14,.13,0}});
        m.gem(shin,v(0,-.015,.13),.14,.15,.067,p.armor);m.line(shin,new Vec3[]{v(-.11,.013,.164),v(0,.10,.166),v(.11,.013,.164)},.014,p.gold);
        m.loft(t(shin,0,-.26,.03),p.armor,10,new double[][]{{-.22,.103,.127,0},{-.09,.129,.15,0},{.18,.147,.161,0},{.23,.12,.12,0}});
        m.line(shin,new Vec3[]{v(0,-.08,.174),v(0,-.25,.195),v(0,-.48,.132)},.015,p.gold);
        Matrix4f foot=rt(shin,0,-.51,.02,ankle,side*.035,0);
        m.loft(foot,p.dark,10,new double[][]{{-.13,.14,.24,.11},{-.075,.15,.245,.11},{.03,.12,.17,.04},{.085,.105,.1,0}});
        m.loft(t(foot,0,-.04,.062),p.armor,12,new double[][]{{-.07,.15,.22,.05},{-.025,.155,.235,.05},{.065,.133,.145,.045}});
        m.line(foot,new Vec3[]{v(-.12,-.09,.25),v(0,-.09,.34),v(.12,-.09,.25)},.017,p.gold);
    }
    static void arm(Mesh m,Matrix4f chest,Palette p,int side,double pitch,double spread,double twist,double bend,double wristAngle,double grip,Frame f){
        Matrix4f shoulder=rt(chest,side*.51,.565,0,pitch,side*twist,side*spread);
        // Deltoid and fitted shoulder cap overlap: no exposed ball/socket.
        m.loft(shoulder,p.skin,12,new double[][]{{-.39,.137,.13,0},{-.24,.167,.16,0},{.03,.20,.185,0},{.14,.16,.15,0}});
        double shell=f.kind()==Kind.POSEIDON?1.16:f.kind()==Kind.HADES?1.08:1;
        Matrix4f pauldron=rt(shoulder,side*.025,.018,.0,.05,0,side*.10);
        m.loft(pauldron,p.gold,12,new double[][]{{-.17,.20,.21,0},{-.06,.26*shell,.245,0},{.12,.24*shell,.23,0},{.19,.13,.15,0}});
        m.loft(t(pauldron,side*.014,.018,0),p.armor,12,new double[][]{{-.14,.205,.21,0},{-.025,.245*shell,.248,0},{.13,.218,.205,0},{.17,.10,.10,0}});
        for(int i=0;i<3;i++){Matrix4f plate=rt(pauldron,side*(.10+i*.043),-.07-i*.06,.015,0,0,side*.12);m.loft(plate,p.trim,8,new double[][]{{-.085,.11,.18,0},{-.02,.13,.195,0},{.06,.10,.15,0}});}
        if(f.kind()==Kind.POSEIDON){// radial scallop ribs
            for(int i=0;i<5;i++){double a=(i-2)*.50;m.shaft(pauldron,v(side*.08,.13,.05),v(side*(.15+.04*Math.sin(a)),.04+.14*Math.cos(a),.24*Math.sin(a)),.018,.011,p.gold,6);}
        }else if(f.kind()==Kind.HADES){m.gem(pauldron,v(side*.20,.15,-.01),.13,.20,.15,p.dark);m.gem(pauldron,v(side*.22,.16,.073),.055,.1,.025,p.mid);}
        m.loft(t(shoulder,0,-.26,0),p.armor,10,new double[][]{{-.14,.14,.132,0},{.11,.16,.16,0}});
        Matrix4f elbow=rt(shoulder,0,-.365,0,bend,0,0);
        m.loft(elbow,p.dark,10,new double[][]{{-.34,.116,.119,0},{-.19,.145,.14,0},{.06,.14,.134,0}});
        m.loft(t(elbow,0,-.14,.025),p.armor,10,new double[][]{{-.18,.112,.13,0},{-.08,.17,.15,0},{.09,.159,.15,0},{.18,.125,.1,0}});
        m.gem(elbow,v(0,-.13,-.135),.11,.156,.035,p.trim);
        m.line(elbow,new Vec3[]{v(side*.09,.04,.134),v(side*.137,-.11,.16),v(side*.07,-.27,.14)},.016,p.gold);
        Matrix4f hand=rt(elbow,0,-.325,0,wristAngle,side*.12,0);
        m.loft(hand,p.gold,10,new double[][]{{-.045,.12,.11,0},{.05,.13,.128,0}});
        m.loft(t(hand,0,-.11,0),p.skin,10,new double[][]{{-.09,.115,.083,0},{.09,.12,.09,0}});
        m.gem(hand,v(0,-.105,-.073),.111,.106,.037,p.armor);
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
        if(side<0)weapon(m,rt(hand,0,-.124,.074,PI*.5,0,.12),p,f);
        if(side>0&&f.casting()&&f.charge()>.25)m.gem(hand,v(0,-.14,.16),.035,.05,.036,p.light.alpha(.45+.55*f.effort()));
    }
    static void weapon(Mesh m,Matrix4f w,Palette p,Frame f){
        if(f.kind()==Kind.ZEUS){
            // Segmented irregular golden thunderbolt, solid extruded
            // weapon held at actual palm, with living narrow electric fork.
            Vec3[] z={v(0,-.43,0),v(-.14,-.13,.014),v(.09,.06,.003),v(-.04,.26,.012),v(.19,.26,-.01),v(-.11,.76,.015)};
            for(int i=1;i<z.length;i++){
                m.shaft(w,z[i-1],z[i],i==1?.05:.082,i==z.length-1?.008:.067,p.gold,5);
                m.shaft(w,z[i-1].add(0,0,.033),z[i].add(0,0,.033),.032,i==z.length-1?.003:.029,p.light,5);
            }
            if(f.phase()>1||f.casting())for(int j=0;j<3;j++){double a=f.age()*.44+j*2.1;Vec3 x=z[2+j];m.line(w,new Vec3[]{x,x.add(.12*Math.cos(a),.12,.12*Math.sin(a)),x.add(.21*Math.cos(a+.3),.23,.16*Math.sin(a+.3))},.012,p.light);}
            return;
        }
        // Actual trident (three tines) and actual bident (two). Geometry is
        // independently themed and follows the rigged wrist, not a billboard.
        boolean sea=f.kind()==Kind.POSEIDON;
        m.shaft(w,v(0,-.84,0),v(0,.76,0),.056,.047,p.dark,10);
        for(double y:new double[]{-.73,-.32,.23,.61,.74})m.loft(t(w,0,y,0),p.gold,10,new double[][]{{-.043,.071,.071,0},{.03,.072,.072,0}});
        m.loft(t(w,0,-.88,0),p.gold,8,new double[][]{{-.14,.003,.003,0},{-.025,.09,.09,0},{.075,.06,.06,0}});
        m.loft(t(w,0,.78,0),p.gold,10,new double[][]{{-.1,.08,.077,0},{.06,.13,.09,0},{.15,.095,.06,0}});
        for(int side:new int[]{-1,1}){
            Vec3[] prong={v(0,.81,0),v(side*.21,.90,0),v(side*.29,1.07,0),v(side*.26,1.32,0),v(side*(sea?.245:.23),1.52,0)};
            for(int j=1;j<prong.length;j++){m.shaft(w,prong[j-1],prong[j],.067,j==4?.003:.06,p.gold,7);m.shaft(w,prong[j-1].add(0,0,.031),prong[j].add(0,0,.031),.028,j==4?.002:.024,sea?p.light:p.mid,5);}
        }
        if(sea){m.loft(w,p.gold,8,new double[][]{{.82,.077,.066,0},{1.12,.067,.056,0},{1.34,.051,.048,0},{1.63,.001,.001,0}});m.shaft(w,v(0,1,.045),v(0,1.56,.023),.026,.001,p.light,6);}
        else {m.gem(w,v(0,.99,.04),.095,.145,.08,p.dark);m.gem(w,v(0,1.01,.093),.043,.078,.026,p.light);}
    }
    static void face(Mesh m,Matrix4f h,Palette p,Frame f){
        boolean dark=f.kind()==Kind.HADES,sea=f.kind()==Kind.POSEIDON;
        m.loft(h,p.skin,12,new double[][]{{-.25,.13,.15,.01},{-.17,.18,.167,.02},{.01,.202,.187,0},{.15,.187,.173,-.015},{.225,.13,.13,-.025},{.25,.075,.08,-.03}});
        for(int side:new int[]{-1,1}){
            m.loft(t(h,side*.20,-.03,-.01),p.skin,8,new double[][]{{-.07,.047,.062,0},{.067,.052,.054,0}});
            // Eyes sit recessed beneath angular brow and actual cheek plate.
            Matrix4f cheek=rt(h,side*.1,-.07,.147,-.13,side*.24,side*.08);
            m.gem(cheek,v(0,0,0),.09,.098,.036,dark?p.dark:p.skin);
            m.loft(rt(h,side*.084,.04,.159,0,side*.18,-side*.16),p.dark,8,new double[][]{{-.033,.073,.025,0},{.025,.07,.03,0}});
            double blink=(f.age()%97)>92?.14:1;
            m.gem(rt(h,side*.085,.046,.185,0,side*.11,0),v(0,0,0),.039,.012*blink+.004,.009,p.light);
            Matrix4f brow=rt(h,side*.092,.088,.17,0,side*.10,-side*.17);m.gem(brow,v(0,0,0),.084,.032,.027,dark?p.trim:p.hair);
        }
        m.gem(h,v(0,-.015,.183),.038,.08,.047,dark?p.armor:p.skin);
        if(dark){
            // Two-piece mask tracks jaw; crown lies above the silhouette.
            Matrix4f jaw=rt(h,0,-.119,.125,f.casting()?-.10*f.effort():0,0,0);
            m.loft(jaw,p.dark,10,new double[][]{{-.125,.07,.093,.045},{-.07,.155,.105,.015},{.1,.18,.09,0}});
            for(int i=0;i<3;i++)m.line(jaw,new Vec3[]{v(-.1+i*.1,.05,.086),v(-.06+i*.06,-.06,.125)},.011,p.trim);
            m.loft(t(h,0,.105,-.047),p.armor,12,new double[][]{{-.24,.213,.178,0},{.06,.21,.19,0},{.15,.15,.145,0}});
            for(int side:new int[]{-1,1}){m.gem(rt(h,side*.20,.20,-.045,0,0,-side*.16),v(0,.07,0),.075,.23,.084,p.dark);m.line(h,new Vec3[]{v(side*.14,.11,.132),v(side*.20,.20,.06),v(side*.23,.31,.045)},.012,p.mid);}
        }else{
            // Flowing sculpted hair cap and individually bent beard
            // locks use overlapping tapering volumes.
            m.loft(t(h,0,.08,-.06),p.hair,12,new double[][]{{-.10,.208,.15,-.025},{.11,.203,.186,0},{.208,.152,.125,-.01},{.25,.075,.062,-.01}});
            for(int side:new int[]{-1,1})for(int i=0;i<3;i++){
                Matrix4f strand=rt(h,side*(.155+i*.022),.10-i*.043,-.06+i*.052,.15*Math.sin(f.age()*.09+i),side*.2,-side*.14);
                m.loft(strand,p.hair,8,new double[][]{{-(sea?.30:.18),.027,.032,-.03},{-.08,.059,.065,0},{.10,.064,.065,0}});
            }
            Matrix4f jaw=rt(h,0,-.115,.14,-.12*f.effort()*(.5+.5*Math.sin(f.age()*.4)),0,0);
            m.loft(jaw,p.hair,10,new double[][]{{-.10,.14,.069,.03},{.025,.157,.058,.018},{.063,.099,.038,0}});
            for(int i=0;i<5;i++){double x=(i-2)*.056,len=(sea?.23:.16)+.045*(1-Math.abs(i-2)/2.);
                Matrix4f lock=rt(jaw,x,-.04,.064,.12+.1*Math.sin(f.age()*.09+i),0,.10*(i-2));
                m.loft(lock,p.hair,8,new double[][]{{-len,.004,.012,.015},{-len*.65,.039,.037,.005},{-.02,.047,.051,0},{.05,.032,.026,0}});
            }
        }
        // Distinct crown silhouette, non-uniform points and gem/inlay.
        m.loft(t(h,0,.168,-.01),p.gold,14,new double[][]{{-.032,.213,.196,0},{.023,.222,.205,0},{.064,.212,.19,0}});
        int tips=sea?7:dark?5:9;for(int i=0;i<tips;i++){
            double a=(i-(tips-1)*.5)*PI*1.65/(tips-1),r=.203;double len=(dark?.23:sea?.17:.13)+.055*Math.cos(a);
            Matrix4f tip=rt(h,Math.sin(a)*r,.206,Math.cos(a)*r-.012,.04*Math.cos(a),a,-.08*Math.sin(a));
            m.gem(tip,v(0,len*.35,0),sea?.05:.039,len,.037,dark?p.dark:p.gold);
            m.gem(tip,v(0,len*.33,.026),.021,len*.43,.013,i%2==0?p.light:p.trim);
        }
    }
    static void mantle(Mesh m,Matrix4f chest,Palette p,Pose q,Frame f){
        // A multi-segment bent cloth mantle, faceted in depth with lining,
        // jewelry rivets and hems. No large static flat body plate.
        int spans=m.detail?10:6;double width=f.kind()==Kind.ZEUS?.72:f.kind()==Kind.POSEIDON?.65:.71;
        double height=f.kind()==Kind.HADES?1.74:f.kind()==Kind.ZEUS?1.27:1.04;
        for(int side:new int[]{-1,1}){
            m.gem(chest,v(side*.34,.57,.255),.065,.07,.035,p.trim);
            m.shaft(chest,v(side*.34,.57,.27),v(side*.49,.60,-.18),.029,.027,p.gold,8);
        }
        for(int k=0;k<spans;k++){
            double x0=(2*k/(double)spans-1),x1=(2*(k+1)/(double)spans-1);
            for(int row=0;row<5;row++){
                Vec3 A=clothPoint(x0,row/5.,width,height,q,f),B=clothPoint(x1,row/5.,width,height,q,f),C=clothPoint(x1,(row+1)/5.,width,height,q,f),D=clothPoint(x0,(row+1)/5.,width,height,q,f);
                m.quad(chest,A,B,C,D,p.cloth,true);m.quad(chest,D.add(0,0,.035),C.add(0,0,.035),B.add(0,0,.035),A.add(0,0,.035),p.dark,true);
                if(row==4)m.shaft(chest,D,C,.015,.015,p.gold,5);
                if(k==0||k==spans-1)m.shaft(chest,k==0?A:B,k==0?D:C,.015,.015,p.trim,5);
                if(f.kind()==Kind.POSEIDON&&row>1&&k%3==0)m.shaft(chest,A,D,.009,.006,p.light.alpha(.48),5);
                if(f.kind()==Kind.HADES&&row>0&&k%3==1)m.shaft(chest,A,D,.008,.006,p.mid.alpha(.46),5);
            }
        }
    }
    static Vec3 clothPoint(double x,double y,double width,double length,Pose q,Frame f){
        double ripple=Math.sin(x*7.5+y*3-f.age()*.15)*.062*y;
        return v(x*width*(.76+.24*y)+.08*Math.sin(f.age()*.075+y*4)*y,
            .63-y*length,
            -.25-.10*Math.abs(x)-.10*y-q.cloth()*y*y*.46-ripple);
    }

    /** Shared lit / emissive mesh primitives. Proper winding and normals,
     * per-material tint, specular and mapped atlas cells. All passes use the
     * same joint positions. Transparent effects use double-sided quads. */
    static final class Mesh {
        final PoseStack.Pose stack; final VertexConsumer out; final int light; final Vec3 eye;final boolean detail,glow,hurt;
        Mesh(PoseStack.Pose stack,VertexConsumer out,int light,Vec3 eye,boolean detail,boolean glow,boolean hurt){
            this.stack=stack;this.out=out;this.light=light;this.eye=eye;this.detail=detail;this.glow=glow;this.hurt=hurt;
        }
        Vec3 xf(Matrix4f m,Vec3 p){Vector3f a=m.transformPosition(new Vector3f((float)p.x,(float)p.y,(float)p.z));return v(a.x,a.y,a.z);}
        void quad(Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Vec3 d,Paint p,boolean two){
            if(p.glow!=glow||p.alpha<2)return;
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
                shade=.55+.41*diff+.08*rim+((p.tile<=3)?spec*.34:spec*.10);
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
        void tri(Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Paint p){quad(m,a,b,c,c,p,false);}
        void shaft(Matrix4f m,Vec3 a,Vec3 b,double r,double s,Paint p,int sides){
            if(p.glow!=glow||p.alpha<2)return;sides=detail?sides:Math.min(6,sides);
            Vec3 unit=b.subtract(a).normalize();if(unit.lengthSqr()<.00001)return;
            Vec3 right=unit.cross(Math.abs(unit.y)>.9?v(1,0,0):v(0,1,0)).normalize(),up=unit.cross(right);
            for(int i=0;i<sides;i++){double t=i*TAU/sides,u=(i+1)*TAU/sides;Vec3 x=right.scale(Math.cos(t)).add(up.scale(Math.sin(t))),y=right.scale(Math.cos(u)).add(up.scale(Math.sin(u)));
                quad(m,a.add(x.scale(r)),a.add(y.scale(r)),b.add(y.scale(s)),b.add(x.scale(s)),p,false);
                if(!glow){tri(m,a,a.add(y.scale(r)),a.add(x.scale(r)),p);tri(m,b,b.add(x.scale(s)),b.add(y.scale(s)),p);}
            }
        }
        void line(Matrix4f m,Vec3[] path,double r,Paint p){for(int i=1;i<path.length;i++)shaft(m,path[i-1],path[i],r,r,p,6);}
        void loft(Matrix4f m,Paint p,int sides,double[][] sec){
            if(p.glow!=glow||p.alpha<2)return;sides=detail?sides:Math.max(6,Math.min(9,sides));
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
