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
    static final int BRONZE=0,GOLD=1,IRON=2,SILVER=3,SKIN=4,HAIR=5,CLOTH=6,LEATHER=7,STAR=8,FACE=9,PURPLE=10,VOID=11,EMBER=12,SILK=13,WHITE=14,NAVY=15;
    record Paint(int tile,int color,int alpha,boolean glow){
        Paint(int tile,int color){this(tile,color,255,false);}
        Paint alpha(double f){return new Paint(tile,color,(int)Math.clamp(alpha*f,0,255),glow);}
        Paint tile(int t){return new Paint(t,color,alpha,glow);}
    }
    record Palette(Paint skin,Paint armor,Paint gold,Paint trim,Paint dark,Paint cloth,Paint hair,Paint light,Paint mid){
        static Palette of(Kind k){return switch(k){
            case ZEUS -> new Palette(new Paint(SKIN,0xe5b294),new Paint(WHITE,0xfff5db),new Paint(GOLD,0xffd36b),new Paint(BRONZE,0xbda267),new Paint(LEATHER,0x685548),new Paint(WHITE,0xa5b7ce),new Paint(HAIR,0xf8f7ef),new Paint(WHITE,0xffdc45,255,true),new Paint(EMBER,0xffb627,180,true));
            case POSEIDON -> new Palette(new Paint(SKIN,0xc89776),new Paint(WHITE,0x327e85),new Paint(GOLD,0xd4af68),new Paint(SILVER,0x8bcec6),new Paint(NAVY,0x294b52),new Paint(WHITE,0x103f54),new Paint(HAIR,0x48565e),new Paint(WHITE,0x63f7dc,255,true),new Paint(WHITE,0x32aaba,180,true));
            case HADES -> new Palette(new Paint(SKIN,0xb4a4a2),new Paint(IRON,0x302d45),new Paint(BRONZE,0xc4ac88),new Paint(IRON,0x777683),new Paint(VOID,0x1e1d2a),new Paint(WHITE,0x493354),new Paint(HAIR,0x858189),new Paint(WHITE,0x82dfbe,255,true),new Paint(WHITE,0xa94472,170,true));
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
    record Choreography(Pose anticipation,Pose loaded,Pose impact,Pose follow,double[] beats,double lead,double trail) {}
    /** Distance-driven two-bone IK. A slower guardian spends more of the
     * cycle in stance; a running god lifts and plants feet more decisively.
     * Backpedal phase comes from signed displacement in Frame. */
    static Leg strideLeg(double cycle,double amount,double pelvis,double gaitKind,double turn){
        double p=cycle-Math.floor(cycle),stance=gaitKind>.9?.57:gaitKind>.7?.65:.71;
        double travel=(.68+.20*gaitKind)*amount,z,lift,toe;
        if(p<stance){
            double u=p/stance;z=travel*(.5-u);lift=0;
            toe=(u<.14?-.115*(1-Frame.ease(u/.14)):u>.81?.16*Frame.ease((u-.81)/.19):0)*amount;
        }else{
            double u=(p-stance)/(1-stance);z=travel*(Frame.ease(u)-.5);
            lift=(.16+.102*gaitKind)*amount*Math.sin(PI*u);toe=.12*Math.sin(PI*u)*amount;
        }
        double l=.54,r=.51;
        double down=Math.clamp(1.002+pelvis-lift,.52,1.047);
        double length=Math.clamp(Math.sqrt(down*down+z*z),.16,l+r-.002);
        double knee=Math.acos(Math.clamp((length*length-l*l-r*r)/(2*l*r),-1,1));
        double hip=Math.atan2(-z,down)+Math.atan2(r*Math.sin(knee),l+r*Math.cos(knee));
        return new Leg(hip,knee,-hip+knee+toe+turn*.035);
    }
    static Pose p(double bx,double by,double bz,double y,double neck,double head,
                  double rs,double rr,double rt,double re,double rw,double rg,
                  double ls,double lr,double lt,double le,double lw,double lg,
                  double rh,double rk,double ra,double lh,double lk,double la,double cloth){
        return new Pose(bx,by,bz,y,neck,head,rs,rr,rt,re,rw,rg,ls,lr,lt,le,lw,lg,rh,rk,ra,lh,lk,la,cloth);
    }
    static Pose key(Pose a,Pose b,double t){return a.mix(b,Frame.ease(t));}
    static double[] times(double... t){return t;}
    /** Authored full-body elemental key tracks. No pose shared across
     * attacks: load / exact strike / follow-through each affects neck,
     * torso, hips, both arms, wrists, both legs and secondary cloth. */
    static Choreography track(Frame f){
        return switch(f.kind()){
            case ZEUS -> switch(f.attack()){
                // SKY VERDICT: a one-handed lightning execution. Draw the
                // bolt visibly behind the right shoulder, step into a direct
                // pointing thrust, left hand low and balancing the weight.
                case 0 -> new Choreography(
                    p(.12,.53,-.13,-.10,-.10,.06,-.72,.36,-.74,-1.35,.05,.97,-.08,.34,.11,-.54,.12,.35,-.54,.57,-.17,.38,.50,-.21,.53),
                    p(-.20,.93,.18,-.18,-.12,.06,-.18,.80,-1.14,-1.64,-.26,.99,-1.78,.25,.27,-.09,.07,.35,-.70,.77,-.26,.50,.54,-.19,.88),
                    p(.67,-.79,-.23,-.24,.15,-.21,-2.08,.18,.50,-.06,.24,.99,-.18,.81,-.29,-.85,-.13,.48,.64,.73,-.29,-.73,.42,.09,1.30),
                    p(.17,-.32,.10,-.13,.03,-.06,-1.32,.38,.40,-.66,.18,.95,.13,.49,-.12,-.49,.03,.35,.30,.58,-.25,-.34,.47,-.05,.90),times(12,28,44),4.6,6.7);
                // THUNDERSTEP: spring-loaded crouch, weapon across the side,
                // compressed hips followed by a full-body low landing sweep.
                case 1 -> new Choreography(
                    p(.31,.48,-.18,-.19,-.20,.13,-.38,.22,.57,-1.10,.22,.97,.55,.32,-.18,-.70,.13,.43,-.56,.67,-.25,.61,.67,-.34,.54),
                    p(.55,.40,-.16,-.24,-.23,.15,-.74,.23,.68,-.94,.24,.99,.60,.36,-.28,-.60,.20,.32,-.72,.80,-.33,.69,.79,-.36,.77),
                    p(.58,-.54,.10,-.15,-.12,-.02,-1.31,.70,.58,-.16,-.08,.99,.55,.69,-.31,-.24,.18,.52,-.49,.5,.05,.65,.64,-.27,1.31),
                    p(.32,.20,-.12,-.20,.12,-.15,-.62,.69,.29,-.75,.11,.94,-.20,.55,-.18,-.68,-.12,.30,.48,.66,-.31,-.38,.54,-.18,.95),times(2,11),2.0,4.0);
                // STORM CROWN: sustained conductor field, arms spread WIDE
                // at shoulder/waist height rather than a repeated overhead
                // summon. Left palm commands each current from the flank.
                case 2 -> new Choreography(
                    p(-.04,.27,.07,-.035,-.06,.03,-.32,.46,.13,-.88,-.06,.94,-.64,.65,-.35,-.64,.18,.14,-.18,.32,-.13,.17,.31,-.13,.45),
                    p(-.12,.06,-.08,.035,-.10,.04,.10,1.51,-.21,-.28,-.28,.95,-.17,1.66,.30,-.22,.22,.15,-.18,.29,-.14,.19,.32,-.12,.80),
                    p(.16,-.56,.26,-.10,.12,-.10,-.26,1.44,.43,-.24,-.13,.98,-.85,1.56,-.28,-.19,.33,.50,.36,.53,-.23,-.33,.46,-.11,1.18),
                    p(-.07,-.23,.12,-.045,-.08,.05,-.42,.93,.19,-.48,-.31,.94,-.83,1.20,.41,-.53,.24,.20,.05,.32,-.15,-.08,.34,-.16,.87),times(8,28,48,68,88),4.5,8.1);
                // HEAVENFALL: the airborne caster holds the weapon low in
                // one arm and commands the actual sky strikes by repeatedly
                // raising and stabbing down the FREE hand. Asymmetric legs
                // trail on the ascent instead of a second grounded stance.
                case 3 -> new Choreography(
                    p(-.16,.18,.10,-.06,-.20,.11,-.19,.53,.10,-.77,.17,.95,-1.12,.58,-.32,-1.15,.08,.19,-.21,.36,-.12,.39,.49,-.25,.49),
                    p(-.30,.20,.15,.05,-.28,.18,.27,.69,-.18,-.29,.17,.98,-2.82,.23,.07,-.30,-.13,.20,-.49,.38,.04,.67,.64,-.22,1.12),
                    p(.27,-.31,-.12,.035,.14,-.16,.39,.75,.22,-.20,.09,.98,-1.18,.43,-.24,-.08,.31,.45,-.20,.48,-.06,.48,.55,-.15,1.29),
                    p(-.04,.12,.09,.02,-.15,.09,.26,.72,.15,-.38,.16,.97,-1.96,.43,-.03,-.64,.20,.23,-.39,.45,.04,.58,.54,-.20,1.10),times(10,22,34,46,58,70,82),3.1,4.7);
                // OLYMPIAN JUDGMENT: both arms above the crown for the
                // deliberate ascent, then a deep heavy downward body and
                // weapon strike. Each radial pulse has a full torso rebound.
                default -> new Choreography(
                    p(.17,.05,-.05,-.16,-.18,.05,-.74,.34,.24,-1.36,.16,.97,-.90,.39,-.16,-1.28,-.20,.20,-.26,.58,-.23,.28,.62,-.29,.50),
                    p(-.29,.04,0,.10,-.30,.16,-2.68,.48,.09,-.59,-.18,.98,-2.42,.54,-.15,-.61,.15,.16,-.16,.25,-.08,.28,.34,-.16,1.16),
                    p(.62,-.19,.045,-.24,.19,-.28,-.94,.41,.23,-.26,.28,.99,-.71,.53,-.16,-.31,-.30,.60,-.42,.72,-.31,.38,.72,-.34,1.45),
                    p(.24,.09,-.04,-.14,-.06,-.05,-1.39,.40,.18,-.77,-.16,.98,-1.32,.54,-.12,-.75,.14,.28,-.23,.58,-.22,.28,.59,-.23,1.29),times(18,32,48,64),6,8.2);
            };
            case POSEIDON -> switch(f.attack()){
                // Tidal spear: cross-body draw, driving grounded thrust,
                // planted forward foot, trident carried through the crest.
                case 0 -> new Choreography(
                    p(.13,.44,-.12,-.10,-.11,-.05,-.74,.31,-.44,-1.28,.04,.97,-.67,.35,.22,-.95,.09,.32,-.35,.46,-.10,.33,.53,-.24,.43),
                    p(.07,.62,-.13,-.15,-.12,.05,-1.23,.42,-.69,-1.30,-.13,.99,-.96,.36,.30,-.92,.14,.27,-.52,.60,-.12,.48,.72,-.29,.63),
                    p(.43,-.36,.06,-.17,.19,-.22,-1.75,.23,.36,-.12,.24,.99,-.62,.54,-.28,-.42,.11,.55,.39,.70,-.34,-.60,.37,.16,1.10),
                    p(.22,-.15,.07,-.10,.08,-.08,-1.44,.35,.08,-.62,.18,.97,-.48,.42,-.23,-.74,.09,.34,.24,.52,-.24,-.39,.4,.01,.82),times(2),2.0,7.0);
                // Whirlpool: pulls in both arms, slowly revolves the trident
                // and guides the other hand down toward the source.
                case 1 -> new Choreography(
                    p(.08,.28,.05,-.09,-.12,.02,-1.04,.32,.38,-1.10,-.10,.96,-1.02,.48,-.31,-1.15,.09,.13,-.16,.43,-.19,.27,.44,-.20,.39),
                    p(-.10,.46,.12,.03,-.26,.09,-1.83,.57,.40,-.86,-.36,.95,-1.58,.69,-.47,-.82,.34,.10,-.27,.39,-.15,.34,.42,-.26,.82),
                    p(.24,-.43,-.11,-.13,.08,-.13,-1.20,.63,-.44,-.48,.32,.99,-1.38,.47,.51,-.28,-.19,.52,.29,.56,-.24,-.25,.51,-.13,1.04),
                    p(-.13,.16,.12,-.03,-.17,.08,-1.63,.57,.18,-.93,.20,.93,-1.37,.72,-.12,-.67,-.20,.30,-.13,.37,-.18,.21,.39,-.17,.89),times(20,45,70,95),5.8,8.5);
                // Earth-Shaker: high vertical trident, powerful downward
                // stamp from hips and both knees, not stiff arm rotation.
                case 2 -> new Choreography(
                    p(.16,.07,.07,-.18,-.09,.09,-1.13,.28,.11,-1.45,-.11,.96,-1.01,.34,-.13,-1.18,.11,.35,-.37,.68,-.28,.29,.65,-.28,.43),
                    p(-.28,-.04,0,.05,-.26,.13,-2.72,.19,.09,-.50,-.13,.99,-1.46,.31,-.05,-.80,.15,.39,-.18,.26,-.11,.23,.28,-.13,.79),
                    p(.61,-.04,.05,-.22,.15,-.26,-.85,.16,.16,-.19,.07,.99,-.70,.31,-.06,-.37,.10,.60,-.26,.84,-.32,.35,.82,-.37,1.17),
                    p(.24,.05,-.03,-.15,.06,-.08,-1.46,.20,.14,-.68,-.04,.96,-.82,.39,-.11,-.81,.06,.42,-.20,.64,-.28,.27,.65,-.31,.90),times(4,16,28),3.1,5.3);
                // Abyssal Wall: turn across source, body pushes forward with
                // both limbs, repeated controlled wave pushes only.
                case 3 -> new Choreography(
                    p(.07,.39,.08,-.12,-.12,.07,-1.04,.45,.49,-1.26,-.08,.94,-1.18,.57,-.48,-1.05,.22,.14,-.26,.49,-.15,.38,.52,-.25,.53),
                    p(-.15,.51,.09,-.07,-.21,.02,-1.87,.58,.31,-.81,-.23,.96,-1.69,.73,-.40,-.89,.30,.09,-.32,.45,-.12,.42,.49,-.22,.77),
                    p(.37,-.24,-.07,-.17,.11,-.16,-1.24,.47,.13,-.26,.19,.98,-1.12,.49,-.10,-.24,.16,.53,.38,.62,-.32,-.42,.45,-.05,1.22),
                    p(.14,.03,.03,-.11,-.04,-.02,-1.50,.58,.25,-.64,.12,.97,-1.37,.53,-.24,-.63,.12,.35,.17,.44,-.23,-.27,.43,-.08,.99),times(8,20,32,44,56,62),3.7,5.3);
                default -> new Choreography(
                    p(.11,-.21,.06,-.15,-.12,.03,-1.09,.52,.27,-1.32,.15,.96,-1.08,.55,-.27,-1.29,-.19,.21,-.34,.56,-.19,.28,.61,-.27,.53),
                    p(-.27,0,0,.04,-.28,.13,-2.56,.68,.26,-.70,-.25,.98,-2.49,.68,-.26,-.73,.27,.12,-.15,.27,-.12,.22,.29,-.12,.98),
                    p(.53,.13,-.04,-.21,.17,-.24,-1.06,.59,.06,-.18,.12,.99,-1.13,.73,-.11,-.27,-.15,.55,-.28,.78,-.34,.37,.78,-.36,1.38),
                    p(.14,-.15,.04,-.12,-.06,-.05,-1.62,.58,.22,-.64,-.16,.96,-1.62,.65,-.25,-.66,.18,.27,-.21,.5,-.21,.26,.55,-.24,1.16),times(12,38,64,90,116),7.2,9.4);
            };
            case HADES -> switch(f.attack()){
                // Two deliberate reaping sweeps: winding cross-body stance
                // with weight planted; torso and weapon travel through arc.
                case 0 -> new Choreography(
                    p(.07,.56,-.10,-.11,-.06,.03,-.58,.39,-.66,-1.24,.16,.97,-.27,.37,.18,-.82,.06,.28,-.42,.47,-.12,.36,.54,-.24,.47),
                    p(.05,.86,-.14,-.15,-.10,.05,-1.14,.58,-.83,-1.09,.19,.99,-.42,.43,.24,-.84,.15,.25,-.53,.57,-.14,.45,.60,-.23,.69),
                    p(.18,-.71,.16,-.13,.06,-.14,-1.48,.68,.69,-.19,-.17,.99,-.54,.49,-.31,-.62,.28,.43,.35,.58,-.28,-.48,.48,-.03,1.07),
                    p(.09,-.37,.11,-.09,.02,-.07,-.95,.51,.30,-.69,-.12,.97,-.40,.43,-.12,-.85,.14,.33,.17,.45,-.22,-.34,.41,-.02,.86),times(8,24),4.0,6.5);
                // Soul chain: one hand casts and draws back, staff plants;
                // whole body visibly pulls as each soul pulse consumes.
                case 1 -> new Choreography(
                    p(.08,.19,-.07,-.1,-.09,.03,-.40,.27,.20,-.75,.03,.95,-.94,.35,-.19,-1.14,.10,.20,-.25,.47,-.20,.24,.48,-.2,.40),
                    p(-.09,-.14,.06,-.05,-.13,.10,-.67,.35,.29,-.95,.04,.97,-1.58,.62,-.27,-.87,-.21,.09,-.12,.37,-.18,.24,.38,-.20,.58),
                    p(-.17,.29,-.08,-.15,-.07,.07,-.52,.34,.22,-1.14,.08,.99,-.70,.51,.30,-1.45,.21,.91,-.36,.58,-.19,.34,.55,-.21,.85),
                    p(.02,.13,-.02,-.11,-.04,.02,-.69,.31,.16,-.96,.05,.97,-.98,.45,.08,-1.16,.19,.68,-.27,.47,-.18,.21,.48,-.2,.72),times(18,42,60),6.8,9.4);
                // Shadow gate: controlled compression into real shadow
                // step, regal emergence and paired outward gate gestures.
                case 2 -> new Choreography(
                    p(.07,-.24,.05,-.12,-.15,.09,-.58,.31,-.21,-.88,-.10,.94,-1.03,.43,.18,-.99,.14,.13,-.32,.49,-.17,.25,.51,-.20,.41),
                    p(-.13,.08,0,-.05,-.18,.08,-1.40,.53,-.20,-.98,-.17,.97,-1.47,.62,.20,-1.07,.17,.12,-.19,.34,-.16,.18,.37,-.19,.72),
                    p(-.23,-.27,-.05,.015,-.18,.03,-1.17,.76,.20,-.30,-.18,.98,-1.51,.84,-.24,-.37,.18,.48,-.27,.36,-.10,.29,.31,-.16,1.06),
                    p(-.10,.22,.03,-.07,-.11,.03,-1.18,.48,.10,-.71,-.08,.96,-1.12,.65,-.09,-.79,.10,.35,-.17,.46,-.19,.18,.41,-.16,.90),times(5,22,48),4.8,7.5);
                // Styx: strikes staff down in repeated slow commands.
                case 3 -> new Choreography(
                    p(.11,-.45,.08,-.13,-.09,.04,-.86,.33,.26,-1.02,-.08,.98,-.74,.43,-.16,-1.12,.15,.23,-.29,.54,-.21,.28,.5,-.21,.47),
                    p(-.18,-.30,.13,.03,-.21,.11,-2.38,.27,.13,-.66,-.19,.99,-1.48,.62,-.18,-.91,.19,.16,-.18,.27,-.12,.21,.30,-.13,.80),
                    p(.39,.38,-.08,-.19,.14,-.22,-.91,.25,.07,-.21,.12,.99,-.82,.61,.14,-.37,-.13,.60,-.23,.70,-.27,.36,.67,-.29,1.13),
                    p(.13,.12,.03,-.12,-.08,-.07,-1.51,.30,.14,-.62,.11,.98,-1.17,.52,-.10,-.81,.15,.35,-.27,.51,-.24,.31,.52,-.2,.90),times(8,23,38,53,68),5.3,7.1);
                // King's Sentence: two broad ceremonial verdict gestures,
                // then last two-sided pulse. Controlled stillness in between.
                default -> new Choreography(
                    p(.08,.14,-.04,-.12,-.11,.05,-.77,.40,.19,-1.19,-.01,.98,-1.03,.40,-.30,-1.18,.13,.18,-.28,.49,-.22,.26,.52,-.20,.44),
                    p(-.21,-.09,.02,.01,-.25,.12,-2.04,.62,.17,-.76,-.21,.98,-1.96,.73,-.21,-.89,.21,.12,-.16,.31,-.13,.21,.35,-.17,.90),
                    p(.21,.17,-.035,-.15,.10,-.16,-1.23,.77,.20,-.21,.16,.99,-1.22,.88,-.24,-.26,-.16,.53,-.29,.64,-.26,.34,.66,-.27,1.24),
                    p(-.03,-.09,.03,-.08,-.14,.04,-1.66,.52,.15,-.76,.09,.98,-1.51,.79,-.16,-.73,.12,.34,-.19,.48,-.20,.23,.5,-.22,1.04),times(40,82,100),7.5,10.8);
            };
        };
    }
    static Pose alternate(Pose q,double sign){
        // Weapon stays in its real right hand; only direction of the weight
        // transfer and turn changes in the second/next sweep.
        return p(q.rx,q.ry*sign,q.rz*sign,q.dy,q.neck,q.head,q.rShoulder,q.rSpread,q.rTwist*sign,q.rElbow,q.rWrist,q.rGrip,
            q.lShoulder,q.lSpread,q.lTwist*sign,q.lElbow,q.lWrist,q.lGrip,
            sign>0?q.rHip:q.lHip,sign>0?q.rKnee:q.lKnee,sign>0?q.rAnkle:q.lAnkle,
            sign>0?q.lHip:q.rHip,sign>0?q.lKnee:q.rKnee,sign>0?q.lAnkle:q.rAnkle,q.cloth);
    }
    static double beatSign(Frame f,int i){
        boolean alternating=(f.kind()==Kind.HADES&&f.attack()==0)||(f.kind()==Kind.ZEUS&&(f.attack()==2||f.attack()==3))||(f.kind()==Kind.POSEIDON&&f.attack()==4);
        return alternating&&i%2==1?-1:1;
    }
    static double lead(Choreography t,int i){
        return i==0?Math.min(t.lead,t.beats[i]):Math.min(t.lead,(t.beats[i]-t.beats[i-1])*.46);
    }
    static double trail(Choreography t,int i){
        return i==t.beats.length-1?t.trail:Math.min(t.trail,(t.beats[i+1]-t.beats[i])*.46);
    }
    static Pose activeStage(Choreography t,Frame f,double A){
        // Gap interpolation carries the actual final ready pose into the next
        // alternate stance. No nearest-hit selection jump at mid-interval.
        // Tidal Spear is one physical swept crest from tick 2 through 28,
        // not disconnected hits. Hold the committed whole-body thrust then
        // guide the travelling crest with controlled follow-through.
        if(f.kind()==Kind.POSEIDON&&f.attack()==0){
            if(A<2)return key(t.loaded,t.impact,A/2);
            if(A<8)return key(t.impact,t.follow,(A-2)/6);
            if(A<26)return t.follow.mix(t.impact,.08*Math.sin(PI*(A-8)/18));
            return key(t.follow,t.loaded,(A-26)/4);
        }
        // Soul Chain attaches on tick 5, an open free-hand cast before
        // the first pull pulse at 18. It visibly slackens if LOS breaks.
        if(f.kind()==Kind.HADES&&f.attack()==1&&A<13){
            Pose launch=p(t.loaded.rx,t.loaded.ry,t.loaded.rz,t.loaded.dy,t.loaded.neck,t.loaded.head,
                t.loaded.rShoulder,t.loaded.rSpread,t.loaded.rTwist,t.loaded.rElbow,t.loaded.rWrist,t.loaded.rGrip,
                -1.49,.49,-.21,-.25,-.22,.08,t.loaded.rHip,t.loaded.rKnee,t.loaded.rAnkle,t.loaded.lHip,t.loaded.lKnee,t.loaded.lAnkle,.73);
            return A<5?key(t.loaded,launch,A/5):key(launch,t.loaded,(A-5)/8);
        }
        Pose prev=t.loaded;double prevEnd=0;
        for(int i=0;i<t.beats.length;i++){
            double beat=t.beats[i],l=lead(t,i),r=trail(t,i),start=beat-l,end=beat+r;
            double sign=beatSign(f,i);
            Pose ready=alternate(t.loaded,sign),impact=alternate(t.impact,sign),follow=alternate(t.follow,sign);
            if(A<start)return key(prev,ready,(A-prevEnd)/Math.max(.01,start-prevEnd));
            if(A<beat)return key(ready,impact,(A-start)/Math.max(.01,l));
            if(A<beat+r*.43)return key(impact,follow,(A-beat)/Math.max(.01,r*.43));
            if(A<=end)return key(follow,ready,(A-beat-r*.43)/Math.max(.01,r*.57));
            prev=ready;prevEnd=end;
        }
        return prev;
    }
    static Pose stage(Choreography t,Frame f,Pose idle){
        double wind=Math.max(1,f.windup()),A=f.activeAge();
        if(A<0){
            double u=f.tick()/wind;
            if(u<.29)return key(idle,t.anticipation,u/.29);
            if(u<.76)return key(t.anticipation,t.loaded,(u-.29)/.47);
            return t.loaded.mix(t.anticipation,.06*Math.sin(PI*Frame.clamp((u-.76)/.24)));
        }
        if(A>=f.active()){
            double u=(A-f.active())/Math.max(1,f.duration()-f.windup()-f.active());
            Pose settled=activeStage(t,f,f.active());
            return u<.36?key(settled,t.anticipation,u/.36):key(t.anticipation,idle,(u-.36)/.64);
        }
        return activeStage(t,f,A);
    }
    static Pose locomotion(Frame f){
        boolean zeus=f.kind()==Kind.ZEUS,sea=f.kind()==Kind.POSEIDON;
        double gaitKind=zeus?1:sea?.82:.65,turn=f.turn();
        double speed=Math.min(1,f.speed()*(zeus?3.3:sea?3.8:4.2));
        double gait=Math.max(speed,Math.abs(turn)*.24),walk=f.stride(),sn=Math.sin(walk),cs=Math.cos(walk);
        double breath=Math.sin(f.age()*(zeus?.093:sea?.071:.052)),alert=f.alert();
        double hover=zeus?Math.max(f.lift(),f.moveMode()==3?.78:0):0;
        double dy=-.050*gait-.025*Math.abs(sn)*gait+.010*breath*(1-gait)+.04*hover;
        double stride=gait*(1-hover*.98),slide=sea?Math.abs(f.moveSide())*.13:0;
        Leg right=strideLeg(walk/TAU,stride,dy,gaitKind,turn),left=strideLeg(walk/TAU+.5,stride,dy,gaitKind,-turn);
        double sideStep=zeus?Math.clamp(f.moveSide()*2.7,-1,1):0;
        double torsoPitch=(f.moveForward()>=0?.11:-.075)*gait-.12*hover;
        double sway=(zeus?.13:sea?.13:.075)*sn*stride;
        double armSwing=(zeus?.54:sea?.42:.30)*stride;
        return p(torsoPitch,-sway+.10*turn,-.10*f.bank()-.12*f.moveSide()+.025*cs*stride-.18*sideStep,dy-.05*Math.abs(sideStep),-.019*breath-.07*turn,.024*breath-.05*speed,
            -.12-.23*alert-armSwing*sn-.38*hover,.16+.19*hover+.07*alert,.12,-.43-.13*cs*stride-.12*alert,-.05,.91,
            -.08-.13*alert+armSwing*sn-.35*hover,.18+.23*hover+.09*alert,-.05,-.30+.20*cs*stride-.08*alert,.04,.30,
            right.hip()+.29*hover+.13*sideStep*sn,right.knee()+.15*hover+.10*Math.abs(sideStep)*Math.max(0,sn),right.ankle()-.18*hover,
            left.hip()-.24*hover-.13*sideStep*sn,left.knee()+.20*hover+.10*Math.abs(sideStep)*Math.max(0,-sn),left.ankle()+.18*hover,
            .15+.59*stride+.6*hover+.17*Math.abs(turn)+slide);
    }
    static Pose sample(Frame f){
        Pose idle=locomotion(f),result=idle;
        boolean zeus=f.kind()==Kind.ZEUS,sea=f.kind()==Kind.POSEIDON;
        if(f.death()>0){
            // Loss of balance, knees give way, weapon arm and head lower.
            double u=Frame.clamp(f.death()/20.);
            Pose fall=p(.44,.25,-.20,-.27,.25,.20,-.40,.45,.10,-.10,.20,.45,
                .19,.46,-.25,-.25,.13,.08,-.42,.83,-.36,.34,.73,-.30,.22);
            return key(idle,fall,u);
        }
        if(f.intro()>0||f.transition()>0){
            double u=f.intro()>0?1-f.intro()/(double)Math.max(1,f.introDuration()):1-f.transition()/36.;
            Pose bow=p(.22,-.05,0,-.18,.22,.20,-.42,.28,.13,-1.10,.05,.94,-.60,.32,-.10,-1.07,.08,.30,-.37,.64,-.28,.28,.59,-.25,.28);
            Pose reveal=p(-.22,0,0,.05,-.23,.10,-1.94,.69,.21,-.80,-.18,.97,-1.58,.76,-.21,-.75,.15,.14,-.12,.26,-.12,.17,.29,-.13,.84);
            return u<.25?key(idle,bow,u/.25):u<.72?key(bow,reveal,(u-.25)/.47):key(reveal,idle,(u-.72)/.28);
        }
        if(f.kind()==Kind.HADES&&f.moveMode()==6&&!f.casting()){
            double t=f.moveTick();
            Pose crouch=p(.35,.20,-.12,-.24,-.17,.09,-.51,.27,.14,-.98,.12,.98,-.84,.43,-.26,-.92,.05,.40,
                    -.46,.76,-.29,.31,.69,-.21,.82);
            Pose drift=p(.40,-.06,-.17,-.16,-.08,.08,-.76,.30,.15,-.63,.10,.98,-1.02,.47,-.25,-.52,-.08,.31,
                    -.64,.56,-.13,.49,.50,-.16,1.42);
            Pose land=p(.31,.10,.08,-.24,.08,-.05,-.58,.28,.17,-.91,.10,.98,-.74,.48,-.18,-.88,.08,.39,
                    -.36,.78,-.30,.25,.72,-.25,.92);
            if(t<3)return key(idle,crouch,t/3.);
            if(t<6)return key(crouch,drift,(t-3)/3.);
            if(t<9)return key(drift,land,(t-6)/3.);
            return key(land,idle,(t-9)/4.);
        }
        if(f.casting()&&f.attack()<5){
            Choreography t=track(f);result=stage(t,f,idle);
            if(f.kind()==Kind.HADES&&f.attack()==0){
                double a=f.activeAge(),sweep=0,weight=0;
                if(a>=0&&a<=16){
                    sweep=-Math.toRadians(-82+Math.clamp((a-4)/8.,0,1)*138);
                    weight=Frame.ease(a/4.)*(1-Frame.ease((a-12)/4.));
                }else if(a>=16&&a<=32){
                    sweep=-Math.toRadians(82-Math.clamp((a-20)/8.,0,1)*138);
                    weight=Frame.ease((a-16)/4.)*(1-Frame.ease((a-28)/4.));
                }
                double yaw=result.ry+(sweep-result.ry)*weight;
                result=p(result.rx,yaw,result.rz,result.dy,result.neck,result.head,
                    result.rShoulder,result.rSpread,result.rTwist,result.rElbow,result.rWrist,result.rGrip,
                    result.lShoulder,result.lSpread,result.lTwist,result.lElbow,result.lWrist,result.lGrip,
                    result.rHip,result.rKnee,result.rAnkle,result.lHip,result.lKnee,result.lAnkle,result.cloth);
            }
            if(f.kind()==Kind.HADES&&f.attack()==4){
                // Specific final brace at pull clock 88 then full recoil
                // into the a100 verdict. Earlier strikes remain identical.
                double a=f.activeAge(),env=Frame.ease((a-88)/5.)*(1-Frame.ease((a-101)/7.));
                if(env>.001){
                    Pose brace=p(-.23,-.07,.02,-.19,-.16,.08,-1.78,.40,.12,-1.02,-.17,.99,-1.56,.45,-.17,-1.24,.19,.81,
                        -.37,.71,-.26,.43,.73,-.25,.86);
                    Pose verdict=p(.43,.15,-.035,-.26,.08,-.13,-.97,.84,.28,-.22,.19,.99,-1.12,.90,-.30,-.26,-.22,.65,
                        -.43,.82,-.34,.40,.76,-.28,1.42);
                    result=result.mix(key(brace,verdict,(a-96)/4.),env);
                }
            }
            // While physical server movement is present, lower body blends
            // to real distance-driven gait instead of freezing cast feet.
            double movement=Frame.clamp(f.speed()*3.2);
            if(zeus){
                // Read actual motion when driving across the arena, but
                // allow the authored impact weight shift to win exactly
                // around the server's synchronized impact keyframe.
                double nearest=100.;for(double beat:t.beats)nearest=Math.min(nearest,Math.abs(f.activeAge()-beat));
                double grounded=(f.moveMode()!=3&&f.moveMode()!=4&&f.lift()<.32)?1:0;
                // Wider planted envelope for Sky Verdict, not an animation freeze:
                // hips rotate through the draw, knee load then release into stride.
                double poseWindow=f.attack()==0?5.8:3.8;
                movement*=1-.84*grounded*(1-Frame.ease(nearest/poseWindow));
                if(f.attack()==0&&f.activeAge()<0)movement*=.52+.48*(1-f.charge());
                double bank=Math.clamp(f.moveSide()*2.1,-.75,.75),pitch=Math.clamp(f.moveForward()*.42,-.19,.19);
                double since=100;for(double beat:t.beats)if(f.activeAge()>=beat)since=Math.min(since,f.activeAge()-beat);
                double impulse=since<6.4?Frame.ease(since/1.0)*(1-Frame.ease((since-1.0)/5.4)):0;
                double recoil=impulse*(f.attack()==4?.50:f.attack()==0?.46:f.attack()==1?.44:f.attack()==3?.35:.31);
                result=p(result.rx+pitch-recoil*.92,result.ry+.11*f.turn(),result.rz-.31*bank,result.dy-.07*Math.abs(bank)-.22*recoil,result.neck-.30*pitch+.27*recoil,result.head,
                    result.rShoulder+recoil*.60,result.rSpread,result.rTwist,result.rElbow-recoil*.40,result.rWrist+recoil*.25,result.rGrip,result.lShoulder-recoil*.32,result.lSpread,result.lTwist,result.lElbow-recoil*.31,result.lWrist,result.lGrip,
                    result.rHip+recoil*.45,result.rKnee+recoil*.82,result.rAnkle-recoil*.35,result.lHip-recoil*.33,result.lKnee+recoil*.58,result.lAnkle-recoil*.24,Math.max(result.cloth,.32+.9*Math.abs(bank)));
                if(f.moveMode()==3||f.lift()>.48&&f.attack()==3){
                    double rising=Frame.ease(Math.max(0,f.vertical()*8)),descending=Frame.ease(Math.max(0,-f.vertical()*7));
                    double blend=.34+.29*Math.max(rising,descending);
                    result=p(result.rx-.25*rising+.38*descending,result.ry,result.rz-.16*bank,result.dy,result.neck+.12*descending,result.head,
                        result.rShoulder,result.rSpread,result.rTwist,result.rElbow,result.rWrist,result.rGrip,result.lShoulder,result.lSpread,result.lTwist,result.lElbow,result.lWrist,result.lGrip,
                        result.rHip*(1-blend)+(-.55*rising+.22*descending-.26)*blend,result.rKnee*(1-blend)+(.40+.43*descending)*blend,result.rAnkle*(1-blend)+(.08-.23*descending)*blend,
                        result.lHip*(1-blend)+(.52+.18*rising-.29*descending)*blend,result.lKnee*(1-blend)+(.35+.38*descending)*blend,result.lAnkle*(1-blend)+(-.12-.10*descending)*blend,Math.max(result.cloth,1.15+.30*rising));
                }
            }
            if(movement>0.02){
                result=p(result.rx,result.ry,result.rz,result.dy*(1-movement)+idle.dy*movement,result.neck,result.head,
                    result.rShoulder,result.rSpread,result.rTwist,result.rElbow,result.rWrist,result.rGrip,
                    result.lShoulder,result.lSpread,result.lTwist,result.lElbow,result.lWrist,result.lGrip,
                    result.rHip*(1-movement)+idle.rHip*movement,result.rKnee*(1-movement)+idle.rKnee*movement,result.rAnkle*(1-movement)+idle.rAnkle*movement,
                    result.lHip*(1-movement)+idle.lHip*movement,result.lKnee*(1-movement)+idle.lKnee*movement,result.lAnkle*(1-movement)+idle.lAnkle*movement,
                    Math.max(result.cloth,idle.cloth));
            }
        }else if(f.swing()>.01||f.moveMode()==8){
            // Normal melee also gets a real weapon-ready, strike, recovery.
            double u=f.moveMode()==8?Frame.clamp(f.moveTick()/Math.max(1,f.moveDuration())):Frame.clamp(f.swing());
            Pose load=p(.08,.45,-.1,-.1,-.06,.01,-1.0,.38,-.56,-1.15,.12,.97,-.45,.40,.25,-.75,.12,.23,-.28,.45,-.15,.23,.48,-.2,.55);
            Pose hit=p(.25,-.47,.08,-.15,.12,-.16,-1.52,.44,.35,-.20,-.11,.99,-.30,.48,-.21,-.43,.11,.35,.32,.60,-.27,-.35,.47,-.01,.94);
            result=u<.30?key(idle,load,u/.30):u<.60?key(load,hit,(u-.30)/.30):key(hit,idle,(u-.60)/.40);
        }
        // Real synchronized traversal modes. These are not cosmetic
        // teleport guesses: each animation follows the server's actual path.
        if(f.moveMode()==4||f.moveMode()==5||f.moveMode()==6){
            double u=Frame.clamp(f.moveTick()/Math.max(1,f.moveDuration())),swing=Math.sin(PI*u);
            Pose travel;
            if(f.moveMode()==4){
                double bank=zeus?Math.clamp(f.moveSide()*2.4,-1,1):0;
                Pose load=p(.48,-.16+.26*bank,-.11-.23*bank,-.23,-.18,.13,-.59,.36,.49,-1.03,.16,.99,.63,.54,-.18,-.63,.13,.35,-.51,.71,-.28,.54,.68,-.28,.77);
                Pose launch=p(.61,-.24+.31*bank,-.21-.31*bank,-.10,-.20,.07,-.88,.40,.55,-.60,.15,.99,.84,.50,-.23,-.37,.15,.36,-.71,.39,.04,.66,.54,-.14,1.42);
                Pose flight=p(.38,-.14+.36*bank,-.26-.37*bank,.02,-.19,.09,-.90,.43,.48,-.74,.13,.99,.82,.54,-.24,-.41,.12,.35,-.64,.56,-.08,.62,.65,-.21,1.52);
                Pose land=p(.45,.17-.19*bank,.12-.28*bank,-.26,.05,-.15,-.54,.49,.36,-1.02,.16,.98,-.37,.56,-.18,-.66,.12,.43,.54,.73,-.32,-.29,.63,-.13,1.10);
                travel=u<.20?key(load,launch,u/.20):u<.48?key(launch,flight,(u-.20)/.28):u<.78?flight:key(flight,land,(u-.78)/.22);
            }else if(f.moveMode()==5){
                travel=p(.34,-.33,.11,-.15,.12,-.17,-1.40,.39,.21,-.24,.15,.99,-.65,.60,-.26,-.48,.18,.54,
                    .42,.6,-.26,-.56,.43,.11,1.12);
            }else{
                travel=p(.24,.29,-.10,-.19,-.19,.10,-.61,.29,.25,-1.04,.13,.98,-.68,.40,-.21,-.89,.13,.21,
                    -.34,.55,-.23,.34,.56,-.24,.96);
            }
            double w=Frame.ease(Math.min(u*(zeus&&f.moveMode()==4?6:4),(1-u)*4));
            result=result.mix(travel,w*(zeus&&f.moveMode()==4?.82+.15*swing:.52+.34*swing));
        }
        if(zeus&&!f.casting()&&f.moveMode()==7&&f.moveDuration()>0){
            double u=Frame.ease(f.moveTick()/Math.max(1,f.moveDuration()));
            Pose land=p(.36,.12,-.09,-.23,.14,-.15,-.49,.35,.20,-.85,.14,.98,-.26,.49,-.18,-.58,.11,.35,.43,.72,-.28,-.36,.68,-.23,.96);
            result=land.mix(result,u);
        }
        if(f.hurt()>0){
            double recoil=Math.sin(PI*Frame.clamp(f.hurt()/10.));
            Pose hit=p(-.24,-.14,.15,-.10,.15,.12,-.28,.36,.14,-.56,.12,.95,.23,.41,-.18,-.74,.14,.62,.29,.47,-.16,-.24,.49,-.15,.72);
            result=result.mix(hit,recoil*(zeus?(f.casting()?.24:.48):(f.casting()?.14:.35)));
        }
        if(f.casting()&&f.lift()<.20&&f.moveMode()!=3&&f.moveMode()!=4&&f.moveMode()!=6&&f.speed()<.035){
            double r=.54*Math.cos(result.rHip)+.51*Math.cos(result.rHip-result.rKnee);
            double l=.54*Math.cos(result.lHip)+.51*Math.cos(result.lHip-result.lKnee);
            double planted=Math.clamp(Math.max(r,l)+.13-1.18,-.235,.035);
            result=p(result.rx,result.ry,result.rz,planted,result.neck,result.head,result.rShoulder,result.rSpread,
                result.rTwist,result.rElbow,result.rWrist,result.rGrip,result.lShoulder,result.lSpread,result.lTwist,
                result.lElbow,result.lWrist,result.lGrip,result.rHip,result.rKnee,result.rAnkle,result.lHip,result.lKnee,result.lAnkle,result.cloth);
        }
        return result;
    }
    static Vec3 v(double x,double y,double z){return new Vec3(x,y,z);}
    static Matrix4f t(Matrix4f p,double x,double y,double z){return new Matrix4f(p).translate((float)x,(float)y,(float)z);}
    static Matrix4f rt(Matrix4f p,double x,double y,double z,double rx,double ry,double rz){return t(p,x,y,z).rotateY((float)ry).rotateZ((float)rz).rotateX((float)rx);}
    static Matrix4f eye(){return new Matrix4f();}
    static Pose exactPose(Frame f){return f.pose()==null?sample(f):f.pose();}
    static Matrix4f rootTransform(Frame f){
        double intro=f.intro()==0?1:Frame.ease(1-f.intro()/(double)Math.max(1,f.introDuration()));
        double fall=Frame.ease(f.death()/20.);
        double scale=f.kind()==Kind.POSEIDON?1.11:f.kind()==Kind.HADES?1.10:1.07;scale*=.60+.40*intro;
        return eye().rotateY((float)Math.toRadians(-f.yaw())).translate(0,(float)(-.48*(1-intro)-fall*.18),0).rotateZ((float)(fall*1.32)).scale((float)scale);
    }
    static Matrix4f pelvisTransform(Frame f,Pose q){
        double step=Math.sin(f.stride())*Math.min(1,f.speed()*5),lateral=Math.clamp(f.moveSide()*1.6,-.32,.32);
        boolean king=f.kind()==Kind.ZEUS;double transfer=king?Frame.ease(f.effort())*(1-Frame.ease((f.speed()-.06)/.34)):0;
        double bias=Math.clamp((q.rKnee()-q.lKnee())*.33-q.rz()*.20,-.18,.18)*transfer*.76;
        double push=Math.clamp(-q.rx()*.20,-.13,.13)*transfer*.76;
        return rt(rootTransform(f),.022*step+.051*lateral-bias,1.18+q.dy(),-push,0,q.ry()*(king?.42:.22),-q.rz()*.4);
    }
    static Matrix4f spineTransform(Matrix4f pelvis,Pose q){
        return rt(pelvis,0,.14,0,q.rx()*.42,q.ry()*.40,q.rz()*.35);
    }
    static Matrix4f chestTransform(Matrix4f spine,Frame f,Pose q){
        Matrix4f chest=rt(spine,0,.20,0,q.rx()*.58,q.ry()*.38,q.rz()*.65);
        if(f.kind()==Kind.POSEIDON)chest.scale(.87f,1f,.91f);
        if(f.kind()==Kind.HADES)chest.scale(.82f,1f,.87f);
        if(f.kind()==Kind.ZEUS)chest.scale(.85f,1f,.89f);
        return chest;
    }
    static Matrix4f handTransform(Frame f,boolean weaponHand){
        Pose q=exactPose(f);int side=weaponHand?-1:1;
        Matrix4f chest=chestTransform(spineTransform(pelvisTransform(f,q),q),f,q);
        Matrix4f shoulder=rt(chest,side*.458,.565,0,weaponHand?q.rShoulder():q.lShoulder(),side*(weaponHand?q.rTwist():q.lTwist()),side*(weaponHand?q.rSpread():q.lSpread()));
        Matrix4f elbow=rt(shoulder,0,-.365,0,weaponHand?q.rElbow():q.lElbow(),0,0);
        return rt(elbow,0,-.325,0,weaponHand?q.rWrist():q.lWrist(),side*.12,0);
    }
    static Matrix4f weaponTransform(Matrix4f hand,Frame f){
        // Same grip and animated wrist as drawing, with per-skill orientation.
        double ready=f.kind()==Kind.ZEUS?.72:.18,cast=Frame.ease(f.effort());
        double pole=f.kind()==Kind.POSEIDON&&(f.attack()==2||f.attack()==4)? .72:
            f.kind()==Kind.HADES&&(f.attack()==1||f.attack()==3||f.attack()==4)? .78:PI*.5;
        return rt(hand,0,-.124,.074,ready+(pole-ready)*cast,0,.12);
    }
    static Vec3 xform(Matrix4f m,Vec3 v){
        Vector3f r=m.transformPosition(new Vector3f((float)v.x,(float)v.y,(float)v.z));return OlympianMiniBossModel.v(r.x,r.y,r.z);
    }
    /** Exact world-oriented points relative to the boss, derived from the
     * very same rendered pose. Effects must use these instead of guessed
     * fixed head-height anchors. */
    static Vec3 palm(Frame f,boolean weaponHand){return ImportedOlympianModel.palm(f,weaponHand);}
    static Vec3 weaponTip(Frame f){return ImportedOlympianModel.tip(f);}
    static Vec3 weaponBase(Frame f){return ImportedOlympianModel.base(f);}
    static void draw(PoseStack.Pose stack,VertexConsumer out,Frame f,Vec3 eye,boolean detail,boolean glow){
        Mesh m=new Mesh(stack,out,f.light(),eye,detail,glow,f.hurt()>0);m.royal=true;m.royalKind=f.kind().ordinal();
        Palette p=Palette.of(f.kind()); Pose q=exactPose(f);
        Matrix4f pelvis=pelvisTransform(f,q);
        // Sculpted garments, belts and anatomy are different for each king.
        waist(m,pelvis,p,f);
        for(int side:new int[]{-1,1})leg(m,pelvis,p,side,side<0?q.rHip():q.lHip(),side<0?q.rKnee():q.lKnee(),side<0?q.rAnkle():q.lAnkle(),f);
        fullRobe(m,pelvis,p,q,f);
        Matrix4f spine=spineTransform(pelvis,q);
        m.loft(spine,p.skin,16,new double[][]{{-.06,.29,.20,0},{.17,.34,.225,0},{.45,.315,.207,0}});
        Matrix4f chest=chestTransform(spine,f,q);
        torso(m,chest,p,f);
        for(int side:new int[]{-1,1}){
            arm(m,chest,p,side,side<0?q.rShoulder():q.lShoulder(),side<0?q.rSpread():q.lSpread(),side<0?q.rTwist():q.lTwist(),side<0?q.rElbow():q.lElbow(),side<0?q.rWrist():q.lWrist(),side<0?q.rGrip():q.lGrip(),f);
        }
        mantle(m,chest,p,q,f);
        m.loft(chest,p.skin,16,new double[][]{{.652,.242,.178,0},{.748,.163,.134,0},{.819,.131,.118,0}});
        Matrix4f neck=rt(chest,0,.73,0,q.neck(),0,0);
        m.loft(neck,p.skin,16,new double[][]{{-.055,.13,.11,0},{.17,.13,.105,0}});
        Matrix4f head=rt(neck,0,.257,.025,q.head(),q.ry()*.16+f.turn()*.17-f.moveSide()*.07,-q.rz()*.25);
        voxelFace(m,head,p,f);
        sovereignAura(m,head,p,q,f);
    }
    static void waist(Mesh m,Matrix4f pelvis,Palette p,Frame f){
        // Closed fluid waist. Clothing in all poses, with a single thick
        // continuous tailored belt joining leg robes to the upper coat.
        m.loft(pelvis,p.cloth,20,new double[][]{{-.22,.37,.23,0},{-.08,.405,.247,0},{.12,.36,.227,0},{.23,.30,.20,0}});
        m.loft(pelvis,p.armor,20,new double[][]{{-.15,.36,.225,0},{-.08,.37,.235,0},{.14,.38,.238,0},{.22,.32,.21,0}});
        Paint rim=f.kind()==Kind.HADES?p.trim:p.gold;
        m.loft(pelvis,rim,18,new double[][]{{.072,.389,.244,0},{.12,.400,.25,0},{.15,.365,.233,0}});
        m.gem(pelvis,v(0,.115,.276),.085,.082,.036,rim);
        m.gem(pelvis,v(0,.115,.310),.036,.046,.019,f.kind()==Kind.HADES?p.mid:f.kind()==Kind.POSEIDON?p.trim:p.light);
    }
    static Vec3 mantleFold(double u,double t,Kind kind){
        boolean sea=kind==Kind.POSEIDON,king=kind==Kind.ZEUS;
        double x=(king?.437:.391)-(king?.427:sea?.12:.045)*t-((king?.266:.205)+(king?.185:sea?.18:.10)*t)*u;
        double y=.736-.804*t-.077*Math.sin(PI*u)-.052*u;
        double z=.273+.085*Math.sin(PI*t)+.018*Math.cos(PI*6*u+2*t)-.31*x*x;
        return v(x,y,z);
    }
    static void torso(Mesh m,Matrix4f chest,Palette p,Frame f){
        // A real clothed royal torso with thick overlapping front folds.
        // Bare shoulders and neckline only; no horizontal abdominal bands.
        Kind kind=f.kind();boolean sea=kind==Kind.POSEIDON,king=kind==Kind.ZEUS;
        Paint linen=new Paint(CLOTH,king?0xe1d8bb:sea?0x276d74:0x30243f),seam=new Paint(CLOTH,king?0xb4a987:sea?0x194c58:0x211a32);
        m.sculpt(chest,-.318,-.12,-.208,.318,.205,.219,linen);
        m.sculpt(chest,-.353,.153,-.230,.353,.505,.240,linen);
        m.sculpt(chest,-.363,.475,-.215,.363,.660,.218,p.skin);
        m.sculpt(chest,-.408,.422,-.204,.408,.570,.211,p.skin);
        m.sculpt(chest,-.22,.61,-.160,.22,.765,.173,p.skin);
        // Raised neckline bands arc over the actual chest; continuous folds
        // below them, not painted lines on a board.
        for(int side:new int[]{-1,1}){
            Vec3 A=v(side*.321,.523,.205),B=v(side*.206,.443,.241),C=v(side*.075,.421,.252);
            m.line(chest,new Vec3[]{A,B,C},.024,seam);
            m.line(chest,new Vec3[]{A.add(0,.021,.010),B.add(0,.018,.011),C.add(0,.012,.011)},.012,king?p.gold:sea?p.trim:p.gold);
        }
        if(m.detail)for(int i=-5;i<=5;i++){
            double x=i*.052,tilt=(king?-.07:sea?.06:-.035)*(i/5.);
            double top=.424+.031*Math.cos(i*.7),bot=-.082+Math.abs(i)*.007;
            Vec3 a=v(x,bot,.229),b=v(x+tilt*.4,.17,.248+.008*Math.cos(i)),c=v(x+tilt,top,.242);
            m.line(chest,new Vec3[]{a,b,c},.013+(i%2==0?.004:0),i%3==0?seam:linen);
        }

        Paint fabric=king?p.armor:sea?p.cloth:p.dark,edge=sea?p.trim:p.gold;
        int rows=m.detail?16:10, cols=m.detail?18:12;
        for(int i=0;i<cols;i++)for(int j=0;j<rows;j++){
            double u=i/(double)cols,U=(i+1)/(double)cols,t=j/(double)rows,T=(j+1)/(double)rows;
            Vec3 a=mantleFold(u,t,kind),b=mantleFold(U,t,kind),c=mantleFold(U,T,kind),d=mantleFold(u,T,kind);
            m.quadUV(chest,a,b,c,d,i==cols-2?edge:(i%4==2?(king?p.cloth:p.armor):fabric).tile(SILK),true,u,t,U,T);
            if(i==0){m.quadUV(chest,a,d,d.add(0,0,-.034),a.add(0,0,-.034),fabric.tile(CLOTH),true,0,t,1,T);m.shaft(chest,a,d,.012,.012,edge,7);}
            if(i==cols-1){m.quadUV(chest,b,b.add(0,0,-.034),c.add(0,0,-.034),c,fabric.tile(CLOTH),true,0,t,1,T);m.shaft(chest,b,c,.009,.009,edge,7);}
            if(j==0)m.quadUV(chest,a,a.add(0,0,-.034),b.add(0,0,-.034),b,fabric.tile(CLOTH),true,u,0,U,1);
            if(j==rows-1)m.quadUV(chest,d,c,c.add(0,0,-.034),d.add(0,0,-.034),fabric.tile(CLOTH),true,u,0,U,1);
        }
        if(m.detail){
            for(double u:new double[]{.23,.53,.78}){
                Vec3 last=mantleFold(u,0,kind).add(0,0,.010);
                for(int j=1;j<=12;j++){
                    Vec3 next=mantleFold(u,j/12.,kind).add(0,0,.010);
                    m.shaft(chest,last,next,.012,.012,mixPaint(fabric,fabric.tile(CLOTH),.4),8);last=next;
                }
            }
        }
        m.gem(chest,v(.31,.64,.271),.108,.091,.042,edge);
        m.gem(chest,v(.31,.64,.314),.070,.065,.029,p.dark);
        m.gem(chest,v(.31,.64,.345),.037,.043,.021,sea?p.trim:king?p.gold:p.mid);
        m.gem(chest,v(.31,.64,.366),.023,.029,.009,p.light.alpha(.58));

        if(kind==Kind.HADES&&m.detail){
            for(int j=0;j<13;j++){
                double t=j/12.;
                Matrix4f link=rt(chest,.317-.148*t,.56-.535*t,.334-.044*t,j%2==0?.24:-.22,j%2==0?.65:-.65,-.26);
                Vec3[] loop=new Vec3[9];
                for(int i=0;i<=8;i++)loop[i]=v(.019*Math.cos(i*PI/4),.032*Math.sin(i*PI/4),0);
                m.line(link,loop,.0055,p.gold);
            }
        }
        if(!king){
            for(int s:new int[]{-1,1}){
                Vec3 start=v(s*.155,.735,.103);
                for(int j=1;j<=10;j++){
                    double t=j*.1;
                    Vec3 end=v(s*.155*(1-t),.735-.319*t,.103+.217*Math.sin(PI*.5*t)+.014*Math.sin(t*PI));
                    m.shaft(chest,start,end,.006,.006,edge,5);
                    if(!sea&&j%2==0)m.gem(chest,end,.012,.013,.012,p.trim);
                    start=end;
                }
            }
            m.gem(chest,v(0,.382,.324),.042,.069,.018,edge);
            m.gem(chest,v(0,.382,.341),.025,.044,.012,sea?p.armor:p.dark);
        }
    }
    static double bevel(double v,double p){return Math.copySign(Math.pow(Math.abs(v),p),v);}
    static Vec3 chestPoint(double[] row,double a,double lift){
        double x=row[1]*bevel(Math.cos(a),.48),z=row[2]*bevel(Math.sin(a),.48);
        if(z>0)z+=lift*Math.sin(a)*Math.sin(a)*(1-Math.exp(-x*x/.003));
        return v(x,row[0],z);
    }
    static Vec3 limbPoint(Matrix4f mat,double x,double y,double z){
        Vector3f v=mat.transformPosition(new Vector3f((float)x,(float)y,(float)z));return OlympianMiniBossModel.v(v.x,v.y,v.z);
    }
    static Matrix4f thighTransform(Matrix4f pelvis,Frame f,int side,double hip){
        double lateral=Math.clamp(f.moveSide()*2.2,-.70,.70),step=Math.sin(f.stride()+(side<0?0:PI));
        double sway=lateral*(.055+.13*step),twist=.045+Math.abs(lateral)*.05;
        return rt(pelvis,side*.21,-.035,0,hip,side*twist+.09*f.turn(),-side*.035+sway);
    }
    static Vec3[] robeLeg(Frame f,Pose q,int side){
        double hip=side<0?q.rHip():q.lHip(),knee=side<0?q.rKnee():q.lKnee();
        Matrix4f thigh=thighTransform(eye(),f,side,hip);
        Matrix4f shin=rt(thigh,0,-.54,0,knee,0,0);
        return new Vec3[]{limbPoint(thigh,0,0,0),limbPoint(shin,0,0,0),limbPoint(shin,0,-.51,.02)};
    }
    static Vec3 robePoint(double ang,double t,Pose q,Frame f,Vec3[] r,Vec3[] l){
        // The fabric wraps BOTH anatomical legs. Front and back adapt to
        // each reconstructed IK shin/knee so walking spreads the skirt,
        // rather than displaying separate trouser legs. Rest remains closed.
        boolean king=f.kind()==Kind.ZEUS,sea=f.kind()==Kind.POSEIDON;
        double length=king?1.075:sea?1.045:1.09;
        double level=t*2,blend=level%1;int segment=Math.min(1,(int)level);
        if(t>=1)blend=1;
        Vec3 R=r[segment].scale(1-blend).add(r[segment+1].scale(blend));
        Vec3 L=l[segment].scale(1-blend).add(l[segment+1].scale(blend));
        double centerZ=(R.z+L.z)*.5*t,centerX=(R.x+L.x)*.5*t;
        double rx=.382+.10*t+.045*Math.abs(R.x-L.x)*t+.023*t*t*t;
        double rz=.251+.035*t+Math.abs(R.z-L.z)*.57*t+.083*t*t*t;
        double sway=(.026*Math.sin(f.age()*.09+t*4)+.08*f.moveSide()+.036*f.turn())*t;
        double pleat=(.008+.025*t)*Math.sin(ang*(king?10:sea?9:11)+.73*t+flowAngle(q,f));
        double hem=t*t*t*t*(king?.095:sea?.14:.035)*Math.sin(ang*2.0+.62);
        // Long, asymmetrical sculpted linen fold, highest near front-side
        // (not a horizontal rigid tube). Rear of Hades reaches almost floor.
        double y=.088-length*t+hem;
        if(f.kind()==Kind.HADES)y-=.035*t*t*Math.max(0,-Math.cos(ang));
        return v(centerX+Math.sin(ang)*(rx+pleat)+sway,y,centerZ+Math.cos(ang)*(rz+pleat)+.042*t*t*q.cloth()*Math.sin(ang+.4));
    }
    static double flowAngle(Pose q,Frame f){return .045*Math.sin(f.age()*.09)+q.cloth()*.16;}
    static Vec3 panel(double offset,int side,double u,double t,Pose q,Frame f,Vec3[] r,Vec3[] l){
        double tail=f.kind()==Kind.HADES?.98:f.kind()==Kind.ZEUS?.80:.89;
        double height=t*(tail-.28*(1-u)*(1-u)-.10*Math.max(0,side)*Math.sin(PI*u));
        double angle=offset+.215+.18*height+side*(.284+1.26*u+.39*t*t);
        double out=.027+.046*t*t+.012*t*Math.sin(13*u+f.age()*.075);
        return robePoint(angle,height,q,f,r,l).add(out*Math.sin(angle),0,out*Math.cos(angle));
    }
    static void fullRobe(Mesh m,Matrix4f pelvis,Palette p,Pose q,Frame f){
        Vec3[] right=robeLeg(f,q,-1),left=robeLeg(f,q,1);
        int sectors=m.detail?52:24,rows=m.detail?12:8;
        Paint main=p.armor,shade=p.cloth,hem=f.kind()==Kind.HADES?p.trim:p.gold;
        Paint inner=f.kind()==Kind.HADES?new Paint(IRON,0x524354):f.kind()==Kind.POSEIDON?new Paint(WHITE,0x27757c):new Paint(WHITE,0xd6cdb3);
        if(f.kind()==Kind.HADES){main=new Paint(IRON,0x544755);shade=new Paint(IRON,0x3a323e);}
        if(m.detail&&!m.glow){
            Vec3[][] pts=new Vec3[rows+1][sectors+1];Paint[][] paints=new Paint[rows+1][sectors+1];
            for(int j=0;j<=rows;j++)for(int i=0;i<=sectors;i++){
                double a=i*TAU/sectors,t=j/(double)rows;pts[j][i]=robePoint(a,t,q,f,right,left);
                paints[j][i]=mixPaint(main,shade,.14+.28*(.5+.5*Math.sin(a*5))).tile(CLOTH);
            }
            m.curvedGrid(pelvis,pts,paints,true,f.speed()>.075?rows-1:-1,sectors/4);
        }
        for(int i=0;i<sectors;i++){
            double A=i*TAU/sectors,B=(i+1.)*TAU/sectors;
            for(int j=0;j<rows;j++){
                double t=j/(double)rows,T=(j+1.)/rows;
                Vec3 a=robePoint(A,t,q,f,right,left),b=robePoint(B,t,q,f,right,left),c=robePoint(B,T,q,f,right,left),d=robePoint(A,T,q,f,right,left);
                // One narrow lower side slit only when actively striding,
                // never a large frontal trouser gap in the rest pose.
                boolean slit=(i==sectors/4)&&j==rows-1&&f.speed()>.075;
                if(!slit){
                    Paint mat=(i%5==2?shade:main).tile(CLOTH);
                    if(!m.detail)m.quadUV(pelvis,a,b,c,d,mat,true,A/TAU,t,B/TAU,T);
                    // Real inward lining at hem gives physical cloth edge.
                    if(j==rows-1){
                        m.shaft(pelvis,a,b,.005,.005,hem,5);
                        Vec3 C=c.scale(.966),D=d.scale(.966);
                        m.quad(pelvis,d,c,C,D,inner,true);
                        m.shaft(pelvis,d,c,.008,.008,hem,5);
                    }
                }
            }
        }
        // Overlapping side panels follow the simulated lower robe and open at the hem.
        for(int side:new int[]{-1,1}){
            boolean king=f.kind()==Kind.ZEUS,sea=f.kind()==Kind.POSEIDON;
            double offset=king?-.43:sea?-.75:.16;
            Paint silk=king?new Paint(WHITE,0x657da3):sea?new Paint(WHITE,0x193856):new Paint(WHITE,0x251e36);
            int cols=m.detail?12:4;
            if(m.detail&&!m.glow){
                Vec3[][] pts=new Vec3[9][cols+1];Paint[][] paints=new Paint[9][cols+1];
                for(int j=0;j<=8;j++)for(int i=0;i<=cols;i++){double u=i/(double)cols,t=j/8.;pts[j][i]=panel(offset,side,u,t,q,f,right,left);paints[j][i]=mixPaint(silk,shade,.12+.18*Math.sin(u*PI)*Math.sin(u*PI)).tile(SILK);}
                m.curvedGrid(pelvis,pts,paints,true);
            }
            for(int i=0;i<cols;i++){
                double u=i/(double)cols,U=(i+1.)/cols;
                for(int j=0;j<8;j++){
                    double t=j/8.,T=(j+1.)/8.;
                    Vec3 A=panel(offset,side,u,t,q,f,right,left),B=panel(offset,side,U,t,q,f,right,left);
                    Vec3 C=panel(offset,side,U,T,q,f,right,left),D=panel(offset,side,u,T,q,f,right,left);
                    if(!m.detail)m.quadUV(pelvis,A,B,C,D,(i%4==2?shade:silk).tile(SILK),true,u,t,U,T);
                    if(i==0)m.shaft(pelvis,A,D,.008,.008,hem,6);
                    if(j==7)m.shaft(pelvis,D,C,.009,.009,hem,6);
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
            m.quadUV(pelvis,A,B,C,D,new Paint(STAR,0xffffff),true,0,t,1,T);
            if(m.detail&&i>0&&i<6){
                Vec3 top=A.lerp(B,.5),bottom=D.lerp(C,.5);
                Vec3 l=A.lerp(D,.5).lerp(B.lerp(C,.5),.19),r=A.lerp(D,.5).lerp(B.lerp(C,.5),.81);
                Vec3 out=v(Math.sin(a+.21)*.009,0,Math.cos(a+.21)*.009);
                if(f.kind()==Kind.ZEUS){
                    m.line(pelvis,new Vec3[]{top.add(out),l.add(out),r.add(out),bottom.add(out)},.005,hem);
                }else if(f.kind()==Kind.HADES){
                    m.line(pelvis,new Vec3[]{top.add(out),l.add(out),bottom.add(out),r.add(out),top.add(out)},.0045,hem);
                    m.gem(pelvis,l.lerp(r,.5).add(out),.011,.022,.009,p.gold);
                }else{
                    lock(m,pelvis,l.add(out),top.add(out),r.add(out),.009,p.trim,hem);
                    lock(m,pelvis,r.add(out),bottom.add(out),l.add(out),.009,p.trim,hem);
                }
            }
            m.shaft(pelvis,A,D,.007,.007,hem,6);
            m.shaft(pelvis,B,C,.007,.007,hem,6);
            if(m.detail&&i>=1&&i<=5){Vec3 e=v(Math.sin(a+.21)*.011,0,Math.cos(a+.21)*.011);Vec3 x=A.lerp(B,.49).add(e),y=D.lerp(C,.49).add(e);m.shaft(pelvis,x,y,.0028,.0028,p.light.alpha(.22),5);}
            if(i==6)m.shaft(pelvis,D,C,.009,.008,hem,6);
        }
        if(f.kind()==Kind.POSEIDON){
            Matrix4f knot=rt(pelvis,-.235,.045,.230,.06,-.16,.30);
            m.loft(knot,p.armor,14,new double[][]{{-.095,.025,.037,.013},{-.03,.091,.064,0},{.073,.066,.051,0},{.115,.025,.023,0}});
        }
    }
    static void leg(Mesh m,Matrix4f pelvis,Palette p,int side,double hip,double knee,double ankle,Frame f){
        Matrix4f thigh=thighTransform(pelvis,f,side,hip);
        boolean hades=f.kind()==Kind.HADES;
        Paint base=p.cloth;
        m.loft(thigh,base,16,new double[][]{{-.565,.104,.105,0},{-.25,.136,.124,0},{-.03,.145,.128,0},{.045,.148,.132,0}});
        Matrix4f shin=rt(thigh,0,-.54,0,knee,0,0);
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
        Matrix4f shoulder=rt(chest,side*.458,.565,0,pitch,side*twist,side*spread);
        boolean king=f.kind()==Kind.ZEUS,sea=f.kind()==Kind.POSEIDON;
        boolean draped=side==1&&!king;
        Paint braid=sea?p.trim:p.gold;
        Paint silk=draped?p.dark:p.skin;
        m.loft(shoulder,silk,18,new double[][]{{-.421,.088,.09,0},{-.34,.104,.108,0},{-.22,.129,.136,.012},{-.135,.123,.129,.009},{-.061,.137,.14,0},{.02,.15,.145,0},{.094,.121,.117,0},{.135,.061,.082,0},{.142,.015,.025,0}});
        if(draped){
            m.loft(shoulder,sea?p.cloth:p.dark,16,new double[][]{{-.29,.16,.167,0},{-.13,.15,.155,0},{.04,.163,.158,0},{.134,.09,.091,0}});
            m.loft(shoulder,braid,16,new double[][]{{-.293,.163,.17,0},{-.273,.163,.17,0}});
        }
        if(draped||king&&side==1){
            // Layered folded shoulder volume, not an oversized armor pauldron.
            Paint shell=king?p.armor:sea?p.cloth:p.dark;
            for(int k=0;k<3;k++){
                Matrix4f panel=rt(shoulder,side*(.045+k*.014),.052-k*.055,.007+k*.014,0,0,-side*(.15+.11*k));
                m.sculpt(panel,-.128,-.050,-.127,.128,.074,.158,shell);
                m.sculpt(panel,-.105,-.056,.139,.105,-.040,.170,braid);
            }
            m.gem(shoulder,v(side*.064,.044,.171),.046,.046,.025,braid);
        }
        Matrix4f elbow=rt(shoulder,0,-.365,0,bend,0,0);
        m.loft(elbow,p.skin,16,new double[][]{{-.325,.085,.085,0},{-.22,.096,.093,0},{-.118,.113,.104,0},{-.051,.117,.113,0},{.056,.1,.094,0},{.09,.061,.061,0}});
        m.loft(elbow,king?p.gold:sea?p.armor:p.dark,16,new double[][]{{-.31,.095,.094,0},{-.19,.112,.114,0},{-.064,.122,.12,0}});
        m.loft(elbow,p.dark,16,new double[][]{{-.317,.099,.10,0},{-.235,.114,.113,0}});
        for(double y:new double[]{-.313,-.246}){
            double radius=y<-.30?.103:.117;
            m.loft(elbow,braid,16,new double[][]{{y-.007,radius,radius,0},{y+.007,radius,radius,0}});
        }
        for(int k=-1;k<=1;k++){
            double x=k*.053;
            lock(m,elbow,v(x,-.224,.113),v(x*1.44,-.157,.132),v(x*.42,-.077,.134),.012,braid,p.trim);
        }
        // Actual chiseled bracer panel with a recessed contrasting core and rim.
        Paint metal=king?p.gold:sea?p.armor:p.dark;
        m.sculpt(elbow,-.064,-.284,.095,.064,-.090,.146,metal);
        m.sculpt(elbow,-.043,-.251,.142,.043,-.120,.160,braid);
        m.sculpt(elbow,-.031,-.236,.157,.031,-.136,.174,metal);
        m.gem(elbow,v(0,-.188,.177),.026,.038,.014,sea?p.trim:king?p.gold:p.mid);
        m.gem(elbow,v(0,-.188,.190),.013,.023,.007,p.light.alpha(.52));
        m.gem(elbow,v(0,-.278,.122),.026,.028,.015,braid);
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
        if(side<0)weapon(m,weaponTransform(hand,f),p,f);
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
    // A tapered curved ribbon with a ridged section for hair, leaf and silk details.
    static void lock(Mesh m,Matrix4f h,Vec3 a,Vec3 b,Vec3 c,double width,Paint base,Paint edge){
        if(m.royal&&!m.glow&&!base.glow&&!edge.glow&&base.tile==HAIR&&edge.tile==HAIR&&width>=.017){
            int rows=m.detail?7:4;Vec3[][] pts=new Vec3[rows+1][4];
            for(int i=0;i<=rows;i++){
                double t=i/(double)rows,u=1-t;Vec3 center=a.scale(u*u).add(b.scale(2*u*t)).add(c.scale(t*t));
                Vec3 d=b.subtract(a).scale(u).add(c.subtract(b).scale(t));
                double size=width*Math.max(.015,.44*u+Math.sin(PI*t)*.79);
                Vec3 side=new Vec3(d.y,-d.x,0).normalize().scale(size);
                pts[i][0]=center.subtract(side);pts[i][1]=center.subtract(side.scale(.63)).add(0,0,size*.53);pts[i][2]=center.add(side.scale(.63)).add(0,0,size*.53);pts[i][3]=center.add(side);
            }
            for(int i=0;i<rows;i++)for(int j=0;j<3;j++){
                Paint mat=mixPaint(base,edge,j==0?.26:j==1?.40:.62);
                m.quadUV(h,pts[i][j],pts[i][j+1],pts[i+1][j+1],pts[i+1][j],mat,true,j/3.,i/(double)rows,(j+1)/3.,(i+1)/(double)rows);
            }
            return;
        }
        if(m.detail&&!m.glow&&!base.glow&&!edge.glow&&base.tile>3&&edge.tile>3&&width>=.017){
            final int n=12,w=6;
            Vec3[][] points=new Vec3[n+1][w+1];
            Paint[][] paint=new Paint[n+1][w+1];
            for(int i=0;i<=n;i++){
                double t=i/(double)n,u=1-t;
                Vec3 center=a.scale(u*u).add(b.scale(2*u*t)).add(c.scale(t*t));
                Vec3 d=b.subtract(a).scale(u).add(c.subtract(b).scale(t));
                Vec3 side=new Vec3(d.y,-d.x,0).normalize().scale(width*Math.max(.008,.44*u+Math.sin(PI*t)*.79));
                for(int j=0;j<=w;j++){
                    double x=2*j/(double)w-1;
                    points[i][j]=center.add(side.scale(x)).add(0,0,side.length()*.59*Math.sqrt(Math.max(0,1-x*x)));
                    double blend=.18+.52*(x+1)*.5;
                    paint[i][j]=mixPaint(base,edge,blend);
                }
            }
            m.curvedGrid(h,points,paint,true);return;
        }
        Vec3 l=null,r=null,mid=null;
        int count=m.detail?12:5;
        for(int i=0;i<=count;i++){
            double t=i/(double)count,u=1-t;
            Vec3 v=a.scale(u*u).add(b.scale(2*u*t)).add(c.scale(t*t));
            Vec3 d=b.subtract(a).scale(u).add(c.subtract(b).scale(t));
            Vec3 side=new Vec3(d.y,-d.x,0).normalize().scale(width*(.44*u+Math.sin(PI*t)*.79));
            Vec3 L=v.add(side),R=v.subtract(side),M=v.add(0,0,side.length()*.52);
            if(i>0){
                m.quad(h,l,L,M,mid,base,true);
                m.quad(h,mid,M,R,r,edge,true);
            }
            l=L;r=R;mid=M;
        }
    }
    static Paint mixPaint(Paint a,Paint b,double f){
        int rgb=0;for(int shift=0;shift<=16;shift+=8){int x=(a.color>>shift)&255,y=(b.color>>shift)&255;rgb|=(int)Math.round(x+(y-x)*f)<<shift;}
        return new Paint(a.tile,rgb,(int)Math.round(a.alpha+(b.alpha-a.alpha)*f),a.glow);
    }
    static Vec3 lid(int side,double x,double y,double depth){
        double u=Math.min(1,x/.195);return v(side*x,y,.19*(1-.18*Math.pow(u,4))+depth);
    }
    static void voxelFace(Mesh m,Matrix4f h,Palette p,Frame f){
        Kind kind=f.kind();boolean king=kind==Kind.ZEUS,sea=kind==Kind.POSEIDON,dark=kind==Kind.HADES;
        h=new Matrix4f(h).scale(1.17f,1.12f,1.16f);
        Paint skin=p.skin,skinSide=mixPaint(skin,new Paint(SKIN,dark?0x82727c:0x8b5d48),.17);
        Paint hair=p.hair.tile(HAIR),shadow=new Paint(HAIR,king?0x9ea8b7:sea?0x243a45:0x534e61),light=new Paint(HAIR,king?0xf7f0e4:sea?0x718c92:0xb1a9b4);
        Paint ink=new Paint(WHITE,king?0x5b4d43:sea?0x172829:0x271c2e),ivory=new Paint(WHITE,0xf4eee3),iris=new Paint(WHITE,king?0xf3bc42:sea?0x42d9e8:0xcaa3f9);
        Paint rim=dark?p.trim:p.gold,accent=sea?p.trim:dark?p.mid:p.light;
        // Head like a high-detail carved Minecraft entity: square front,
        // stepped side bevels instead of a smooth human cheek/jaw.
        m.sculpt(h,-.180,-.173,-.163,.180,.209,.171,skin);
        m.sculpt(h,-.196,-.120,-.145,-.170,.169,.150,skinSide);m.sculpt(h,.170,-.120,-.145,.196,.169,.150,skinSide);
        m.sculpt(h,-.169,.182,-.149,.169,.239,.165,skin);
        // Carved forehead and cheek planes stand above the eyes.
        m.sculpt(h,-.158,.071,.138,.158,.181,.182,skin);
        for(int sign:new int[]{-1,1}){
            double x=sign*.102;
            m.sculpt(h,x-.056,-.103,.146,x+.056,.010,.180,skin);
            m.sculpt(h,x-.045,-.145,.145,x+.045,-.092,.179,skinSide);
        }
        // Ear blocks and subtle cheek shadow tiles, deliberately pixel-shaped.
        for(int s:new int[]{-1,1}){
            double x=s*.196;m.box(h,x-.018,-.074,-.023,x+.018,.018,.069,skinSide);
            m.sculpt(h,x-.016,-.068,.060,x+.016,-.011,.091,rim);m.gem(h,v(x,-.04,.093),.012,.017,.011,accent);
            double a=s<0?-.146:.050,b=s<0?-.050:.146;
            double blink=1-.94*Math.max(0,1-Math.abs((f.age()+kind.ordinal()*23)%103-100)/2.4);
            // Flat inlaid pixel-art eye, tucked under a stern stepped brow.
            // All parts stay within 2 mm of the face instead of extruded goggle rims.
            double bot=dark?.023:.016,top=dark?.041:.038;
            m.sculpt(h,a-.007,bot-.009,.164,b+.007,top+.009,.181,ink);
            if(blink>.25){
                m.box(h,a+.008,bot,.181,b-.008,top,.185,ivory);
                double eye=(a+b)*.5;
                m.sculpt(h,eye-.015,bot,.185,eye+.015,top,.192,iris);
                m.box(h,eye-.006,bot+.002,.192,eye+.006,top-.001,.194,ink);
                m.box(h,eye-.011,top-.007,.194,eye-.006,top-.002,.196,ivory);
                m.box(h,eye-.010,bot+.002,.196,eye+.010,top-.003,.197,p.light.alpha(f.casting()?.82:.32));
            }
            Paint brow=mixPaint(shadow,ink,.40);
            double inner=s<0?b-.039:a,outer=s<0?a:a+.039;
            m.sculpt(h,a-.004,.043,.172,b+.004,.060,.207,brow);
            m.sculpt(h,outer,.054,.173,outer+.041,.075,.207,brow);
            m.sculpt(h,inner,.038,.178,inner+.039,.053,.210,ink);
            m.box(h,s<0?-.131:.091,-.012,.1698,s<0?-.091:.131,-.008,.171,skinSide);
        }
        // nose is sculpted as a small shallow pixel, not a large villager nose.
        m.sculpt(h,-.026,-.052,.164,.026,.046,.197,skinSide);
        m.sculpt(h,-.021,-.044,.190,.021,-.012,.215,skin);
        m.sculpt(h,-.033,-.052,.181,.033,-.038,.207,skinSide);
        m.box(h,-.044,-.105,.1698,.044,-.095,.172,ink);
        // Layered square beard. Different length and accent per deity;
        // overlapping segments look carved, not loose mechanical joints.
        double len=king?.30:sea?.35:.38;
        m.sculpt(h,-.165,-.205,.104,.165,-.095,.208,shadow);
        for(int s:new int[]{-1,1}){
            double x=s*.088;m.sculpt(h,x-.070,-.165,.190,x+.070,-.102,.239,hair);
            m.sculpt(h,x-.044,-.193,.205,x+.044,-.148,.257,light);
        }
        for(int row=0;row<5;row++){
            double t=row/4.,w=.154-.090*t,top=-.174-t*len*.57,bot=top-.074-.012*t;
            double d=.235-.036*t;
            m.sculpt(h,-w,bot,.105+t*.028,w,top,d+.035,shadow);
            for(int i=-2;i<=2;i++){
                double x=i*w*.35,half=w*.16,dy=(i%2==0?.008:-.004);if(row==4&&Math.abs(i)==2)continue;
                m.sculpt(h,x-half,bot+dy,d-.025,x+half,top+.012,d+.052+(i%2==0?.023:0)+.009*Math.abs(i),(i+row)%3==0?light:hair);
            }
        }
        // Crown of layered hair blocks: broad central crest, square temple locks
        // and stepped lengths at the back. All three retain the donor palette.
        m.sculpt(h,-.189,.155,-.176,.189,.271,.169,shadow);
        m.sculpt(h,-.157,.251,-.145,.157,.315,.148,hair);
        for(int i=-3;i<=3;i++){
            double x=i*.042,y=.239-.013*Math.abs(i)+(sea?.013*Math.sin(i*1.7):dark?.010*i:0);
            m.sculpt(h,x-.024,y-.034,.144,x+.024,y+.034,.183+(i%2==0?.008:0),i%3==0?light:hair);
            if(i%2==0)m.sculpt(h,x-.015,y-.040,.177,x+.015,y-.022,.198,shadow);
        }
        for(int s:new int[]{-1,1}){
            for(int i=0;i<4;i++){
                double x=s*(.12+.024*i),y=.139-i*.018,front=.129-.025*i,tail=king?.22:sea?.34:.41;
                m.sculpt(h,x-.037,y-tail-.026*i,-.145-i*.012,x+.037,y+.075,front,shadow);
                m.sculpt(h,x-.031,y-tail+.018-.026*i,front-.021,x+.031,y+.064,front+.036+(i%2==0?.012:0),(i%2==0?hair:light));
            }
            for(int i=0;i<3;i++){
                double x=s*(.044+.053*i);double y=.209+.026*(2-i);
                m.sculpt(h,x-.035,y-.040,.139-.008*i,x+.035,y+.045,.182-.008*i,i==1?light:hair);
            }
            // Long back hair separated into shallow stepped voxel panels.
            for(int j=0;j<3;j++){
                double x=s*(.037+.052*j),bottom=-(king?.20:sea?.37:.43)+.02*j;
                m.sculpt(h,x-.030,bottom,-.205-j*.012,x+.030,.223,-.145,j==1?light:hair);
            }
        }
        // Three unmistakably different crown silhouettes and material trim.
        m.sculpt(h,-.194,.174,.147,.194,.196,.187,rim);
        if(sea){
            m.sculpt(h,-.023,.202,.161,.023,.347,.202,p.gold);
            m.gem(h,v(0,.350,.184),.043,.074,.032,p.trim);
            m.gem(h,v(0,.351,.214),.019,.049,.014,p.light.alpha(.65));
        }else if(dark){
            m.sculpt(h,-.054,.202,.150,.054,.291,.200,p.dark);
            m.gem(h,v(0,.319,.183),.046,.081,.034,p.trim);
            m.gem(h,v(0,.320,.214),.020,.050,.015,p.mid.alpha(.9));
        }else{
            m.gem(h,v(0,.232,.203),.051,.055,.029,p.gold);
            m.gem(h,v(0,.239,.232),.027,.036,.012,p.light.alpha(.66));
        }
        m.sculpt(h,-.020,.158,.184,.020,.220,.213,p.dark);
        m.sculpt(h,-.012,.172,.211,.012,.207,.222,accent);
        for(int s:new int[]{-1,1}){
            if(king){ // gilded stepped laurel leaves with angular bronze bases
                for(int i=0;i<4;i++){
                    Matrix4f leaf=rt(h,s*(.05+.043*i),.180+.014*i,.164-.013*i,0,0,-s*(.42+.05*i));
                    m.sculpt(leaf,-.016,0,-.014,.016,.072,.014,rim);
                    m.sculpt(leaf,-.011,.066,-.010,.011,.094,.010,p.gold);
                }
            }else if(sea){ // turquoise trident-like crown prongs
                for(int i=0;i<3;i++){
                    double x=s*(.09+i*.047),height=.175-i*.029;
                    m.sculpt(h,x-.017,.183,.153-i*.022,x+.017,.183+height,.181-i*.022,rim);
                    m.sculpt(h,x-.010,.183+height-.009,.154-i*.022,x+.010,.183+height+.026,.176-i*.022,p.trim);
                }
            }else{ // obsidian crown, stepped vertical horns and spectral inlays
                double x=s*.164;
                m.sculpt(h,x-.027,.172,.153,x+.027,.278,.195,p.dark);
                m.sculpt(h,x-.019,.278,.151,x+.019,.334,.179,p.trim);
                m.sculpt(h,x-.010,.333,.153,x+.010,.363,.175,p.dark);
                m.sculpt(h,x-.010,.202,.194,x+.010,.255,.202,p.mid.alpha(.72));
            }
        }
    }
    static void face(Mesh m,Matrix4f h,Palette p,Frame f){
        boolean king=f.kind()==Kind.ZEUS,sea=f.kind()==Kind.POSEIDON,dark=f.kind()==Kind.HADES;
        h=new Matrix4f(h).scale(1.04f,1.08f,1.04f);
        Paint ivory=new Paint(WHITE,0xfff6eb),ink=new Paint(WHITE,dark?0x1c1426:sea?0x10212f:0x453c41);
        Paint skin=new Paint(SKIN,king?0xe5b294:sea?0xc89776:0xb4a4a2);
        Paint rose=new Paint(WHITE,dark?0x925563:0xa65c51);
        Paint shade=new Paint(WHITE,king?0xb0765a:sea?0x895d4b:0x776b73);
        Paint iris=new Paint(WHITE,king?0xe8a425:sea?0x11aebe:0xa57cdf);
        Paint strand=new Paint(HAIR,king?0xb4bfd4:sea?0x829599:0xbdb7b2);
        Paint glint=new Paint(HAIR,king?0xfff9e7:sea?0xc1cdcb:0xe1d9d1);
        Paint metal=dark?p.trim:p.gold;
        m.loft(h,skin.tile(FACE),16,new double[][]{{-.222,.105,.122,.036},{-.184,.142,.155,.023},{-.126,.179,.178,.009},{-.055,.195,.19,0},{.12,.195,.19,0},{.198,.181,.174,-.005},{.239,.146,.139,-.018}});
        // One narrow nose ridge with a shaded underside and a defined cupid's bow.
        m.quad(h,v(-.010,.035,.19),v(.013,.06,.19),v(.021,-.066,.204),v(-.021,-.066,.204),skin,true);
        m.tri(h,v(-.021,-.066,.204),v(.021,-.066,.204),v(0,-.078,.185),shade);
        double blink=(dark?.56:sea?.71:.66)*(1-.95*Math.max(0,1-Math.abs((f.age()+f.kind().ordinal()*23)%103-100)/2.4));
        for(int s:new int[]{-1,1}){
            m.loft(t(h,s*.188,-.034,-.006),skin,10,new double[][]{{-.051,.018,.017,0},{.002,.037,.034,0},{.054,.022,.024,0}});
            m.shaft(h,v(0,-.122,.181),v(s*(king?.055:.05),sea?-.114:dark?-.124:-.12,.164),.0055,.0015,rose,7);
            m.shaft(h,v(0,-.134,.172),v(s*.025,-.132,.169),.003,.001,ivory,6);
            double slant=dark?.017:sea?.009:.005;
            for(int i=0;i<5;i++){
                double a=i*.2,b=a+.2,x=.041+.098*a,X=.041+.098*b;
                double y=.015+slant*.45*a,Y=.015+slant*.45*b;
                double w=blink*Math.min(1,Math.min(a*5,(1-a)*5)),W=blink*Math.min(1,Math.min(b*5,(1-b)*5));
                Vec3 top=lid(s,x,y+.021*w,.005),end=lid(s,X,Y+.021*W,.005);
                Vec3 bot=lid(s,x,y-.017*w,.005),low=lid(s,X,Y-.017*W,.005);
                m.quad(h,bot,top,end,low,ivory,true);
                m.quad(h,top,end,end.add(0,.006+.005*b,.003),top.add(0,.006+.005*a,.003),ink,true);
                m.quad(h,bot,low,low.add(0,-.003,.002),bot.add(0,-.003,.002),shade,true);
            }
            m.shaft(h,lid(s,.132,.025+slant,.009),lid(s,.157,.045+slant,.006),.007,.0008,ink,6);
            Vec3 eye=lid(s,.082,.016+.45*slant,.012);
            Matrix4f socket=rt(h,eye.x,eye.y,eye.z,0,s*.44,0);
            if(blink>.2){
                m.gem(socket,v(0,0,0),.017,.019*blink,.005,ink);
                m.gem(socket,v(0,-.003,.005),.014,.015*blink,.004,iris);
                m.gem(socket,v(0,.002,.012),.007,.013*blink,.004,ink);
                m.gem(socket,v(-.006,.006,.022),.004,.004,.003,ivory);
                if(f.casting())m.gem(socket,v(0,-.01,.015),.009,.004,.002,p.light.alpha(.75));
            }
            lock(m,h,lid(s,.022,king?.043:sea?.052:.045,.007),lid(s,.093,king?.093:sea?.094:.102,.025),lid(s,.158,king?.065:sea?.074:.080,.007),king?.016:.014,ink,ink);
            // Framing locks behind both ears. Individual tips respond to movement.
            for(int i=0;i<(m.detail?5:3);i++){
                double x=.11+i*.026,z=-.195+i*.042;
                double flow=.027*Math.sin(f.age()*.082+i+s)+.052*f.moveSide();
                lock(m,h,v(s*x,.202,z),v(s*(x+.096),-.195,z-.026),v(s*(x+.034)+flow,-(king?.34:sea?.49:.55)-.045*Math.sin(i*2),z-.14),.057,p.hair,strand);
            }
            m.gem(h,v(s*.199,-.071,.065),.017,.019,.012,metal);
            m.shaft(h,v(s*.199,-.079,.065),v(s*.206,-.168,.064),.004,.003,metal,6);
            m.gem(h,v(s*.206,-.175,.064),.013,.036,.013,iris);
        }
        m.loft(h,p.hair,32,new double[][]{{-.241,.109,.083,-.121},{-.063,.196,.118,-.101},{.108,.215,.157,-.052},{.196,.213,.198,-.021},{.278,.16,.148,-.022},{.304,.078,.08,-.022},{.31,.008,.01,-.022}});
        // Age lines, split moustache and layered, gravity-led beards.
        Paint root=king?new Paint(HAIR,0xc7c5c4):sea?new Paint(HAIR,0x354750):new Paint(HAIR,0x655f68);
        double length=king?.297:sea?.332:.383;
        Matrix4f jaw=rt(h,0,-.09,.12,-.045*f.effort()+.017*Math.sin(f.age()*.086),0,0);
        m.loft(jaw,root,32,new double[][]{{-length,.026,.042,.083},{-length*.78,.097,.078,.066},{-length*.48,.146,.105,.044},{-.065,.173,.096,.015},{-.015,.16,.063,.004}});
        for(int s:new int[]{-1,1}){
            for(int i=0;i<2;i++){
                double y=-.006-.011*i;
                m.shaft(h,lid(s,.066,y,.003),lid(s,.127,y+.007,.004),.0035,.0008,shade,6);
                m.shaft(h,lid(s,.134,.021+.009*i,.004),lid(s,.166,.015+.021*i,.005),.0024,.0006,shade,5);
            }
            m.shaft(h,lid(s,.016,.068,.003),lid(s,.026,.102,.003),.0038,.001,shade,6);
            lock(m,h,lid(s,.029,.052,.008),lid(s,.094,.089,.031),lid(s,.161,.063,.013),.012,root,p.hair);
            lock(m,h,v(s*.172,-.014,.084),v(s*.179,-.159,.171),v(s*.087,-.27,.208),.048,root,strand);
            for(int i=0;i<4;i++){
                double x=.156-.035*i;
                Vec3 from=v(s*x,-.065-.021*i,.131+.022*i);
                Vec3 to=v(s*x*.52,-.25-.035*i,.216+.008*i);
                lock(m,h,from,v(s*(x+.042),-.18,.253),to,.033,p.hair,strand);
            }
        }
        for(int i=-5;i<=5;i++){
            double x=.025*i,k=Math.abs(i)/5.,w=king?.032:sea?.038:.029;
            double tip=-length-.102+k*k*.142+.019*Math.sin(i*3.8);
            double sway=.018*Math.sin(f.age()*.073+i)*(.5+.5*f.effort());
            Vec3 a=v(x,-.154+.021*k,.276-.059*k*k);
            Vec3 b=v(x+(i%2==0?w:-w),-.25,.303-.042*k);
            Vec3 c=v(x*.73+sway,tip,.235+.018*Math.cos(i*2));
            lock(m,h,a,b,c,w,i%2==0?p.hair:strand,i%3==0?glint:p.hair);
            if(m.detail)lock(m,h,a.add(.008,0,.012),b.add(.009,0,.008),c,.004,root,strand);
        }
        for(int s:new int[]{-1,1}){
            lock(m,h,v(s*.003,-.094,.208),v(s*.069,-.101,.278),v(s*.135,-.171,.238),.026,p.hair,strand);
            lock(m,h,v(s*.008,-.087,.206),v(s*.081,-.081,.222),v(s*.148,-.137,.204),.019,strand,p.hair);
            for(int i=0;i<3;i++){
                double x=.198+.021*i;
                lock(m,h,v(s*(x-.03),.168,.102-i*.036),v(s*(x+.09),-.054,.091),v(s*(x+.018*Math.sin(f.age()*.05+i)),-.29-.057*i,-.03),.042,i==1?strand:p.hair,i==2?glint:root);
            }
        }
        // Off-centre part with swept crescent locks, clear of the pupils.
        double part=king?-.018:sea?.068:-.082;
        for(int s:new int[]{-1,1}){
            for(int i=0;i<5;i++){
                double u=i/4.;
                lock(m,h,v(part,.161+.12*u,.174-.076*u),v(s*(.135+.09*u),.212+.124*u,.226-.103*u),v(s*(.175+.065*u),.012+.086*u,.094-.152*u),.045,p.hair,i==2?glint:strand);
            }
            lock(m,h,v(s*.135,.147,.146),v(s*.196,.077,.105),v(s*.162,-.147,.108),.029,strand,p.hair);
            lock(m,h,v(s*.181,.174,.083),v(s*.243,.044,.075),v(s*.225,-.25,.022),.029,p.hair,strand);
            if(king){
                for(int i=0;i<5;i++){
                    double a=i*.28;
                    Vec3 anchor=v(s*(.073+.033*i),.152+i*.012,.224-i*.039);
                    lock(m,h,anchor,anchor.add(s*.023,.043,.006),anchor.add(s*(.039+.022*a),.082,.001),.019,p.gold,p.trim);
                }
            }else if(sea){
                for(int i=0;i<3;i++){
                    double x=.118+.043*i;
                    lock(m,h,v(s*x,.148,.191-i*.051),v(s*(x+.081),.194,.197-i*.057),v(s*(x+.116),.304-.027*i,.108-i*.052),.024,p.trim,p.gold);
                }
            }else{
                lock(m,h,v(s*.114,.157,.189),v(s*.224,.163,.146),v(s*.236,.343,.03),.021,p.trim,p.dark);
            }
            m.line(h,new Vec3[]{v(0,.118,.207),v(s*.092,.163,.216),v(s*.166,.183,.16),v(s*.219,.181,.052)},.008,metal);
        }
        lock(m,h,v(part,.188,.191),v(part+.056,.137,.222),v(part+.016,.061,.208),.014,p.hair,strand);
        if(dark){
            lock(m,h,v(-.084,.207,.201),v(.048,.152,.236),v(.142,.049,.151),.029,p.hair,strand);
            lock(m,h,v(-.111,.176,.186),v(-.165,.112,.162),v(-.137,-.034,.159),.016,strand,p.hair);
        }
        if(sea){
            lock(m,h,v(.116,.203,.181),v(.04,.143,.242),v(-.034,.039,.205),.021,p.hair,strand);
            for(int s:new int[]{-1,1})for(int k=0;k<2;k++)
                m.shaft(h,lid(s,.119,-.021-.011*k,.004),lid(s,.154,-.007-.016*k,.004),.003,.0006,p.trim,6);
        }
        if(king){
            lock(m,h,v(-.049,.213,.197),v(-.121,.148,.208),v(-.154,.013,.164),.017,strand,p.hair);
            lock(m,h,v(.036,.224,.193),v(.124,.175,.201),v(.154,.043,.15),.016,p.hair,strand);
        }
        m.gem(h,v(0,.142,.231),.023,.041,.009,metal);
        m.gem(h,v(0,.142,.242),.013,.027,.006,iris);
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
                double a=j*TAU/3+flow*.42;Vec3 c=v(.54*Math.cos(a),.145+.40*Math.sin(a),-.44+.03*Math.sin(a*2));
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
        int spans=m.detail?20:7;
        if(king){
            if(m.detail&&!m.glow){
                Vec3[][] pts=new Vec3[13][spans+1];Paint[][] paints=new Paint[13][spans+1];
                for(int j=0;j<=12;j++)for(int i=0;i<=spans;i++){pts[j][i]=kingFold(i/(double)spans,j/12.,q,f);paints[j][i]=new Paint(PURPLE,0xffffff);}
                m.curvedGrid(chest,pts,paints,true);
            }
            // Ivory mantle drapes from LEFT shoulder only. No generic cape.
            for(int j=0;j<spans;j++){double a=j/(double)spans,b=(j+1.)/spans;
                for(int row=0;row<6;row++){double y=row/6.,Y=(row+1.)/6.;
                    Vec3 A=kingFold(a,y,q,f),B=kingFold(b,y,q,f),C=kingFold(b,Y,q,f),D=kingFold(a,Y,q,f);
                    if(!m.detail)m.quadUV(chest,A,B,C,D,new Paint(PURPLE,0xffffff),true,a,y,b,Y);
                    m.quadUV(chest,D.add(0,0,.020),C.add(0,0,.020),B.add(0,0,.020),A.add(0,0,.020),p.cloth.tile(CLOTH),true,a,Y,b,y);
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
                    m.quadUV(chest,A,B,C,D,new Paint(PURPLE,0xffffff),true,x,y,X,Y);
                    if(j==0||j==3)m.shaft(chest,j==0?A:B,j==0?D:C,.009,.005,p.trim,6);
                }
            }
            return;
        }
        // Hades only: full floor-length royal drapery folds, high shoulder
        // collar, weighty pleats, open near the front to expose IK legs.
        double width=.77,height=1.88;
        if(m.detail&&!m.glow){
            Vec3[][] pts=new Vec3[15][spans+1];Paint[][] paints=new Paint[15][spans+1];
            for(int j=0;j<=14;j++)for(int i=0;i<=spans;i++){pts[j][i]=clothPoint(2*i/(double)spans-1,j/14.,width,height,q,f);paints[j][i]=new Paint(PURPLE,0xffffff);}
            m.curvedGrid(chest,pts,paints,true);
        }
        for(int side:new int[]{-1,1}){
            m.gem(chest,v(side*.34,.58,.258),.057,.065,.035,p.trim);
            m.shaft(chest,v(side*.34,.58,.265),v(side*.46,.63,-.195),.025,.023,p.dark,8);
        }
        for(int k=0;k<spans;k++){
            double x0=(2*k/(double)spans-1),x1=(2*(k+1)/(double)spans-1);
            for(int row=0;row<7;row++){
                Vec3 A=clothPoint(x0,row/7.,width,height,q,f),B=clothPoint(x1,row/7.,width,height,q,f),C=clothPoint(x1,(row+1)/7.,width,height,q,f),D=clothPoint(x0,(row+1)/7.,width,height,q,f);
                if(!m.detail)m.quadUV(chest,A,B,C,D,new Paint(PURPLE,0xffffff),true,(x0+1)/2,row/7.,(x1+1)/2,(row+1)/7.);m.quadUV(chest,D.add(0,0,.035),C.add(0,0,.035),B.add(0,0,.035),A.add(0,0,.035),p.armor.tile(CLOTH),true,(x0+1)/2,(row+1)/7.,(x1+1)/2,row/7.);
                if(row==6)m.shaft(chest,D,C,.012,.012,p.trim,6);
                if(k==0||k==spans-1)m.shaft(chest,k==0?A:B,k==0?D:C,.012,.012,p.trim,6);
            }
        }
    }
    static Vec3 kingFold(double u,double y,Pose q,Frame f){
        double x=-.53+u*.78-(.14+.025*Math.sin(f.age()*.08))*y,fold=Math.sin(u*PI*7+y*2)*.062*y;
        return v(x,.70-y*1.49,-.21-.16*Math.abs(u-.5)-.18*y-.24*y*y-q.cloth()*y*y*.44+fold);
    }
    static Vec3 seaFin(int side,double u,double y,Pose q,Frame f){
        double x=side*(.35+.41*y+u*.32*(.9-.55*y)),d=side<0?1.03:1.43;
        return v(x,.56-y*d+.047*Math.sin(u*PI*2+y*3-f.age()*.13)*y,-.18-.24*y-q.cloth()*y*y*.30-.06*Math.sin(u*PI*4+y*4)*y);
    }
    static Vec3 clothPoint(double x,double y,double width,double length,Pose q,Frame f){
        double ripple=(Math.sin(x*10.5+y*3-f.age()*.13)*.055+.08*f.moveForward()+.065*f.moveSide()*x)*y;
        return v(x*width*(.76+.24*y)+.06*Math.sin(f.age()*.075+y*4)*y,
            .65-y*length,
            -.28-.12*Math.abs(x)-.11*y-.24*y*y-q.cloth()*y*y*.39-ripple);
    }

    /** Shared lit / emissive mesh primitives. Proper winding and normals,
     * per-material tint, specular and mapped atlas cells. All passes use the
     * same joint positions. Transparent effects use double-sided quads. */
    static final class Mesh {
        final PoseStack.Pose stack; final VertexConsumer out; final int light; final Vec3 eye;final boolean detail,glow,hurt,electric,cloud;
        boolean royal=false;int royalKind=0;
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
        float atlasU(Paint p,double u){return (float)((p.tile%4+0.046875+Math.clamp(u,0,1)*.890625)/4.);}
        float atlasV(Paint p,double v){return (float)((p.tile/4+0.046875+Math.clamp(v,0,1)*.890625)/4.);}
        void putMapped(Vec3 p,Vec3 n,Paint mat,double u,double v){put(p,n,atlasU(mat,u),atlasV(mat,v),shadeColor(p,n,mat));}
        void quadUV(Matrix4f m,Vec3 a,Vec3 b,Vec3 c,Vec3 d,Paint p,boolean two,double u,double v,double U,double V){
            if(!royal){quad(m,a,b,c,d,p,two);return;}
            if(electric||cloud||p.glow!=glow||p.alpha<2)return;
            a=xf(m,a);b=xf(m,b);c=xf(m,c);d=xf(m,d);Vec3 n=b.subtract(a).cross(c.subtract(a));
            if(n.lengthSqr()<1e-9)n=b.subtract(a).cross(d.subtract(a));if(n.lengthSqr()<1e-9)return;n=n.normalize();
            putMapped(a,n,p,u,v);putMapped(b,n,p,U,v);putMapped(c,n,p,U,V);putMapped(d,n,p,u,V);
            if(two){Vec3 q=n.scale(-1);putMapped(d,q,p,u,V);putMapped(c,q,p,U,V);putMapped(b,q,p,U,v);putMapped(a,q,p,u,v);}
        }
                Vec3[] chamferRing(double x,double y,double z,double X,double Z,double b){
            b=Math.min(b,Math.min(X-x,Z-z)*.45);
            return new Vec3[]{v(x+b,y,Z),v(X-b,y,Z),v(X,y,Z-b),v(X,y,z+b),v(X-b,y,z),v(x+b,y,z),v(x,y,z+b),v(x,y,Z-b)};
        }
        void sculpt(Matrix4f m,double x,double y,double z,double X,double Y,double Z,Paint p){
            if(p.glow!=glow||p.alpha<2||electric||cloud)return;
            double dx=X-x,dy=Y-y,dz=Z-z;
            if(dx<.001||dy<.001||dz<.001)return;
            double b=Math.min(Math.min(dx,dy),dz)*.18;
            // Actual four height rings and eight corners. Edges are small
            // chiseled planes around broad voxel surfaces, never smooth tubes.
            Vec3[][] R={chamferRing(x+b,y,z+b,X-b,Z-b,b*.35),chamferRing(x,y+b,z,X,Z,b),chamferRing(x,Y-b,z,X,Z,b),chamferRing(x+b,Y,z+b,X-b,Z-b,b*.35)};
            for(int j=0;j<3;j++)for(int i=0;i<8;i++){
                int k=(i+1)%8;Paint mat=p;
                // Slight albedo bevel highlight. Geometry and vertex normals create physical relief.
                if((j==2||i%2==1)&&!glow)mat=mixPaint(p,new Paint(p.tile,0xffffff,p.alpha,p.glow),p.tile<=3?.105:.027);
                // Treat long broad side faces as full material panels and bevels as narrow cross-section slivers.
                double u=i%2==0?.06:.012,U=i%2==0?.94:.11,t=j==0?1:j==1?.94:.06,T=j==0?.94:j==1?.06:0;
                quadUV(m,R[j][i],R[j][k],R[j+1][k],R[j+1][i],mat,false,u,t,U,T);
            }
            Vec3 lo=v((x+X)*.5,y,(z+Z)*.5),hi=v((x+X)*.5,Y,(z+Z)*.5);
            for(int i=0;i<8;i++){int k=(i+1)%8;tri(m,lo,R[0][k],R[0][i],p);tri(m,hi,R[3][i],R[3][k],p);}
        }
        void box(Matrix4f m,double x,double y,double z,double X,double Y,double Z,Paint p){
            if(p.glow!=glow||p.alpha<2||electric||cloud)return;
            Vec3 a=v(x,y,z),b=v(X,y,z),c=v(X,Y,z),d=v(x,Y,z),A=v(x,y,Z),B=v(X,y,Z),C=v(X,Y,Z),D=v(x,Y,Z);
            quadUV(m,A,B,C,D,p,false,0,1,1,0);quadUV(m,b,a,d,c,p,false,0,1,1,0);
            quadUV(m,a,A,D,d,p,false,0,1,1,0);quadUV(m,B,b,c,C,p,false,0,1,1,0);
            quadUV(m,D,C,c,d,p,false,0,0,1,1);quadUV(m,a,b,B,A,p,false,0,0,1,1);
        }
        void face(Vec3 a,Vec3 b,Vec3 c,Vec3 d,Vec3 n,Paint p){
            int color=shadeColor(a.add(b).add(c).add(d).scale(.25),n,p);
            float u=(p.tile%4*64+3)/256f,U=(p.tile%4*64+60)/256f,w=(p.tile/4*64+3)/256f,W=(p.tile/4*64+60)/256f;
            put(a,n,u,W,color);put(b,n,U,W,color);put(c,n,U,w,color);put(d,n,u,w,color);
        }
        int shadeColor(Vec3 point,Vec3 n,Paint p){
            double shade=1,reflection=0,shadow=0;
            if(!glow){
                double diff=Math.max(0,n.dot(v(-.41,.65,.64))),rim=Math.max(0,n.dot(v(.51,.05,-.8)));
                Vec3 view=eye.subtract(point).normalize(),half=view.add(-.41,.65,.64).normalize();
                double spec=Math.pow(Math.max(0,n.dot(half)),p.tile<=3?24:p.tile==5?18:15);
                shade=.64+.37*diff+.12*rim+(p.tile<=3?spec*.52:p.tile==4?spec*.11:spec*.16);
                if(royal){shade=.54+.46*diff+.17*rim+(p.tile<=3?spec*.54:p.tile==4?spec*.12:spec*.18);shadow=(1-diff)*.065;reflection=p.tile<=3?Math.pow(Math.max(0,n.dot(half)),26)*.22:0;}
            }
            double red=(p.color>>16&255)*shade,green=(p.color>>8&255)*shade,blue=(p.color&255)*shade;
            if(royal&&!glow){
                if(royalKind==0){red*=1+shadow;blue*=1-shadow*.70;}
                else if(royalKind==1){red*=1-shadow;green*=1+shadow*.45;blue*=1+shadow;}
                else {red*=1+shadow*.3;green*=1-shadow*.55;blue*=1+shadow;}
                red+=(255-red)*reflection;green+=(248-green)*reflection;blue+=(231-blue)*reflection;
            }
            return p.alpha<<24| ((int)Math.clamp(red*(hurt?1.14:1),0,255)<<16)|((int)Math.clamp(green*(hurt?.77:1),0,255)<<8)|(int)Math.clamp(blue*(hurt?.76:1),0,255);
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
                if(royal&&!glow)quadUV(m,a.add(x.scale(r)),a.add(y.scale(r)),b.add(y.scale(s)),b.add(x.scale(s)),p,false,i/(double)sides,0,(i+1)/(double)sides,1);
                else quad(m,a.add(x.scale(r)),a.add(y.scale(r)),b.add(y.scale(s)),b.add(x.scale(s)),p,false);
                if(!glow){tri(m,a,a.add(y.scale(r)),a.add(x.scale(r)),p);tri(m,b,b.add(x.scale(s)),b.add(y.scale(s)),p);}
            }
        }
        void line(Matrix4f m,Vec3[] path,double r,Paint p){for(int i=1;i<path.length;i++)shaft(m,path[i-1],path[i],r,r,p,6);}
        void loft(Matrix4f m,Paint p,int sides,double[][] sec){
            if(electric||cloud||p.glow!=glow||p.alpha<2)return;
            if(royal&&!glow&&p.tile==SKIN){
                // One to three joined rectangular anatomical volumes, attached to the same joint.
                int span=Math.max(1,(sec.length-1+2)/3);
                for(int i=0;i<sec.length-1;i+=span){
                    int j=Math.min(sec.length-1,i+span);double lo=Math.min(sec[i][0],sec[j][0]),hi=Math.max(sec[i][0],sec[j][0]);
                    double rx=0,rz=0,center=0;for(int z=i;z<=j;z++){rx=Math.max(rx,sec[z][1]);rz=Math.max(rz,sec[z][2]);center+=sec[z][3];}center/=(j-i+1);
                    rx*=.88;rz*=.88;sculpt(m,-rx,lo-.008,center-rz,rx,hi+.008,center+rz,p);
                }return;
            }
            if(royal&&!glow&&(p.tile==FACE||p.tile==HAIR)){voxelLoft(m,p,sec,p.tile==FACE?16:12);return;}
            sides=detail?sides:Math.max(6,Math.min(9,sides));
            for(int i=0;i<sides;i++){
                double a=(i+.5)*TAU/sides,b=(i+1.5)*TAU/sides;
                for(int j=1;j<sec.length;j++){
                    if(!glow&&(royal||detail&&sides>=12)) smoothLoft(m,sec,j,a,b,p,i/(double)sides,(i+1)/(double)sides);
                    else quad(m,ring(sec[j-1],a),ring(sec[j],a),ring(sec[j],b),ring(sec[j-1],b),p,false);
                }
                if(!glow){double[] lo=sec[0],hi=sec[sec.length-1];tri(m,v(0,lo[0],lo[3]),ring(lo,a),ring(lo,b),p);tri(m,v(0,hi[0],hi[3]),ring(hi,b),ring(hi,a),p);}
            }
        }
        Vec3 blockRing(double[] row,double t,Paint p){
            double exp=p.tile==FACE?.40:p.tile==HAIR?.45:.46;
            double shrink=p.tile==SKIN?.95:1;
            return v(bevel(Math.cos(t),exp)*row[1]*shrink,row[0],row[3]+bevel(Math.sin(t),exp)*row[2]*shrink);
        }
        void voxelLoft(Matrix4f m,Paint p,double[][] sec,int sides){
            double lo=sec[0][0],hi=sec[sec.length-1][0],height=Math.max(.000001,Math.abs(hi-lo));
            for(int i=0;i<sides;i++){
                double a=(i+.5)*TAU/sides,b=(i+1.5)*TAU/sides,u=i/(double)sides,U=(i+1)/(double)sides;
                for(int j=1;j<sec.length;j++){
                    Vec3 A=blockRing(sec[j-1],a,p),B=blockRing(sec[j],a,p),C=blockRing(sec[j],b,p),D=blockRing(sec[j-1],b,p);
                    // exact cylindrical unwrap across all facets, flat gemstone-like bevel normals.
                    double t=1-Math.abs(sec[j-1][0]-lo)/height,T=1-Math.abs(sec[j][0]-lo)/height;
                    A=xf(m,A);B=xf(m,B);C=xf(m,C);D=xf(m,D);Vec3 n=B.subtract(A).cross(C.subtract(A));if(n.lengthSqr()<1e-10)continue;n=n.normalize();
                    putMapped(A,n,p,u,t);putMapped(B,n,p,u,T);putMapped(C,n,p,U,T);putMapped(D,n,p,U,t);
                }
                double[] low=sec[0],high=sec[sec.length-1];tri(m,v(0,low[0],low[3]),blockRing(low,a,p),blockRing(low,b,p),p);tri(m,v(0,high[0],high[3]),blockRing(high,b,p),blockRing(high,a,p),p);
            }
        }
        void curvedGrid(Matrix4f m,Vec3[][] pts,Paint[][] paints,boolean two){curvedGrid(m,pts,paints,two,-1,-1);}
        void curvedGrid(Matrix4f m,Vec3[][] pts,Paint[][] paints,boolean two,int skipRow,int skipCol){
            if(electric||cloud||glow)return;
            int rows=pts.length,cols=pts[0].length;
            Vec3[][] q=new Vec3[rows][cols],norm=new Vec3[rows][cols];
            for(int i=0;i<rows;i++)for(int j=0;j<cols;j++)q[i][j]=xf(m,pts[i][j]);
            for(int i=0;i<rows;i++)for(int j=0;j<cols;j++){
                Vec3 along=q[Math.min(i+1,rows-1)][j].subtract(q[Math.max(i-1,0)][j]);
                Vec3 across=q[i][Math.min(j+1,cols-1)].subtract(q[i][Math.max(j-1,0)]);
                Vec3 n=along.cross(across);norm[i][j]=n.lengthSqr()<1e-12?v(0,0,1):n.normalize();
            }
            for(int i=0;i<rows-1;i++)for(int j=0;j<cols-1;j++){
                if(i==skipRow&&j==skipCol)continue;
                int[] I={i,i+1,i+1,i},J={j,j,j+1,j+1};
                Vec3 a=q[i][j],b=q[i+1][j],c=q[i+1][j+1];if(b.subtract(a).cross(c.subtract(a)).lengthSqr()<1e-12)continue;
                for(int side=0;side<(two?2:1);side++)for(int k=0;k<4;k++){
                    int z=side==0?k:3-k,ri=I[z],cj=J[z];Paint p=paints[ri][cj];Vec3 pos=q[ri][cj],n=norm[ri][cj].scale(side==0?1:-1);
                    float u=(p.tile%4*64+3)/256f+(float)(cj/(double)(cols-1)*57/256),v=(p.tile/4*64+3)/256f+(float)(ri/(double)(rows-1)*57/256);
                    put(pos,n,u,v,shadeColor(pos,n,p));
                }
            }
        }
        Vec3 loftNormal(Matrix4f m,double[][] sec,int j,double a,Vec3 fallback){
            double[] row=sec[j],lo=sec[Math.max(0,j-1)],hi=sec[Math.min(sec.length-1,j+1)];
            Vec3 tangent=v(-Math.sin(a)*row[1],0,Math.cos(a)*row[2]);
            Vec3 along=ring(hi,a).subtract(ring(lo,a));
            Vec3 n=along.cross(tangent); if(n.lengthSqr()<1e-10)return fallback;
            Vector3f q=m.transformDirection(new Vector3f((float)n.x,(float)n.y,(float)n.z));
            n=v(q.x,q.y,q.z).normalize();return n.dot(fallback)<0?n.scale(-1):n;
        }
        void smoothLoft(Matrix4f m,double[][] sec,int j,double a,double b,Paint p,double u0,double u1){
            Vec3 A=xf(m,ring(sec[j-1],a)),B=xf(m,ring(sec[j],a)),C=xf(m,ring(sec[j],b)),D=xf(m,ring(sec[j-1],b));
            Vec3 flat=B.subtract(A).cross(C.subtract(A));if(flat.lengthSqr()<1e-9)return;flat=flat.normalize();
            Vec3 na=loftNormal(m,sec,j-1,a,flat),nb=loftNormal(m,sec,j,a,flat),nc=loftNormal(m,sec,j,b,flat),nd=loftNormal(m,sec,j-1,b,flat);
            if(royal){
                double length=Math.max(.000001,Math.abs(sec[sec.length-1][0]-sec[0][0])),v0=1-Math.abs(sec[j-1][0]-sec[0][0])/length,v1=1-Math.abs(sec[j][0]-sec[0][0])/length;
                putMapped(A,na,p,u0,v0);putMapped(B,nb,p,u0,v1);putMapped(C,nc,p,u1,v1);putMapped(D,nd,p,u1,v0);
            }else{
                float u=(p.tile%4*64+3)/256f,U=(p.tile%4*64+60)/256f,w=(p.tile/4*64+3)/256f,W=(p.tile/4*64+60)/256f;
                put(A,na,u,W,shadeColor(A,na,p));put(B,nb,U,W,shadeColor(B,nb,p));put(C,nc,U,w,shadeColor(C,nc,p));put(D,nd,u,w,shadeColor(D,nd,p));
            }
        }
        Vec3 ring(double[] a,double t){return v(Math.cos(t)*a[1],a[0],a[3]+Math.sin(t)*a[2]);}
        void gem(Matrix4f m,Vec3 p,double x,double y,double z,Paint paint){loft(t(m,p.x,p.y,p.z),paint,8,new double[][]{{-y,.001,.001,0},{-y*.4,x,z,0},{y*.4,x*.88,z*.88,0},{y,.001,.001,0}});}
    }
}
