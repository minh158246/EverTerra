package com.everterra.next.client;

import com.everterra.next.boss.ChaosOriginLaw;
import com.everterra.next.boss.ChronosLaw;
import net.minecraft.world.phys.Vec3;
import static com.everterra.next.client.OlympusBossRenderer.Frame.ease;
import static com.everterra.next.client.OlympusBossRenderer.Frame.clamp;

/**
 * Client-only performance choreography. Physical hits and target locks retain
 * their server ticks. Authored poses are interpolated in continuous cast time:
 * anticipation, accented contact, follow-through, then recovery. Shoulder,
 * elbow, wrist, fingers, torso and lower body all contribute rather than a
 * single fixed arm rotation. No warning particles or damage changes.
 */
final class BossCastChoreography {
    private BossCastChoreography(){}
    private static double l(double a,double b,double t){return a+(b-a)*t;}
    private static double s(double a,double b,double t){return l(a,b,ease(t));}
    private static Vec3 v(double x,double y,double z){return new Vec3(x,y,z);}
    record Joint(double lift,double fan,double twist,double elbow,double wrist,double grip) {
        Joint mix(Joint b,double t){return new Joint(l(lift,b.lift,t),l(fan,b.fan,t),l(twist,b.twist,t),l(elbow,b.elbow,t),l(wrist,b.wrist,t),l(grip,b.grip,t));}
        Joint mirror(){return new Joint(lift,fan,-twist,elbow,wrist,grip);}
    }
    record ChaosPose(Joint left,Joint right,double lean,double turn,double roll,double rise,double crouch,double gaze,double bloom) {
        ChaosPose mix(ChaosPose b,double t){return new ChaosPose(left.mix(b.left,t),right.mix(b.right,t),l(lean,b.lean,t),l(turn,b.turn,t),l(roll,b.roll,t),l(rise,b.rise,t),l(crouch,b.crouch,t),l(gaze,b.gaze,t),l(bloom,b.bloom,t));}
        ChaosPose mirror(){return new ChaosPose(right.mirror(),left.mirror(),lean,-turn,-roll,rise,crouch,gaze,bloom);}
    }
    private record ChaosClip(ChaosPose ready,ChaosPose gather,ChaosPose impact,ChaosPose after,boolean alternate,double lead,double hold){}
    // Joint values are offsets in radians from anatomical idle; elbow is
    // absolute and deliberately always bent. "fan" spreads the upper arm.
    private static Joint j(double a,double b,double c,double d,double e,double f){return new Joint(a,b,c,d,e,f);}
    private static ChaosPose p(Joint a,Joint b,double lean,double turn,double roll,double rise,double crouch,double gaze,double bloom){return new ChaosPose(a,b,lean,turn,roll,rise,crouch,gaze,bloom);}
    private static final Joint REST=j(0,0,0,.82,-.13,.22), LOW=j(.28,.1,0,1.18,.14,.5),
        CUP=j(1.05,-.12,.40,1.65,.36,.54), BRACE=j(.65,.25,-.26,1.57,-.28,.62),
        UP=j(1.84,.50,.18,.83,-.45,.10), WIND=j(1.45,.62,-.47,1.52,.30,.85),
        OUT=j(1.18,.82,.10,.62,-.41,.06), THRUST=j(1.45,.11,.21,.57,-.31,.18),
        SLAM=j(.46,.40,.16,1.06,-.44,.78), TEAR=j(1.60,.93,-.33,.84,.25,.75),
        GRASP=j(.85,-.17,.18,1.84,.39,.94), PULL=j(.72,.05,-.38,1.62,.46,.92),
        POINT=j(1.49,.17,.44,.78,-.25,.21), CROSS=j(.95,-.28,-.38,1.86,.20,.79),
        HIGH=j(2.00,.20,-.15,.55,-.18,.13), OPEN=j(1.20,1.03,-.15,.75,-.30,.05),
        FOLD=j(.44,-.25,.35,1.91,.45,.95), DROP=j(.18,.28,.04,.93,.05,.48),
        SLASH=j(1.20,.75,.51,.69,-.49,.40), DRAW=j(1.28,.45,-.53,1.46,.26,.83),
        HOOK=j(1.05,.28,.62,1.57,.37,.92), LIFT=j(1.78,.44,.48,1.15,.24,.39);
    private static final ChaosPose IDLE=p(REST,REST,0,0,0,0,0,0,0);
    private static ChaosClip c(ChaosPose r,ChaosPose g,ChaosPose h,ChaosPose a,boolean alt,double lead,double hold){return new ChaosClip(r,g,h,a,alt,lead,hold);}
    // A separate phrase for every skill, arranged in its actual phase order.
    private static final ChaosClip[] CHAOS={
        // Genesis: gather a seed between hands, offer it outward, let fragments go.
        c(p(CUP,LOW,-.12,.11,-.05,.05,.10,-.15,.08),p(CUP,GRASP,.18,-.23,.12,0,.25,.12,-.14),p(THRUST,OUT,-.20,.43,-.13,.40,0,-.20,.22),p(LOW,OPEN,.08,.18,-.09,.12,.03,.03,.08),true,12,6),
        // Celestial ruin: high arm reaches and hurls each star down; opposite hand braces.
        c(p(BRACE,UP,-.19,.30,.08,.20,0,-.18,.10),p(LOW,WIND,-.29,.51,.15,.18,.08,-.29,.14),p(OUT,SLAM,.35,-.40,-.20,-.12,.44,.27,.25),p(BRACE,DROP,.20,-.18,-.09,0,.15,.13,.05),true,9,5),
        c(p(CUP,CUP,.03,-.12,.05,.05,.14,.10,-.08),p(GRASP,HOOK,.29,.28,.12,0,.24,.18,-.20),p(TEAR,THRUST,-.23,-.42,-.18,.22,.02,-.15,.40),p(LOW,PULL,.12,.16,.08,0,.12,.03,.03),true,12,7),
        // Expanding pulse: compress whole torso, then open with grounded recoil.
        c(p(CROSS,CROSS,.16,0,.03,0,.20,.07,-.14),p(FOLD,FOLD,.32,0,0,-.10,.36,.20,-.24),p(OPEN,OPEN,-.30,0,.03,.24,.01,-.22,.55),p(OUT,OUT,.12,0,-.03,.04,.22,.04,.18),false,13,9),
        c(p(LIFT,POINT,-.18,.25,-.14,.25,.05,-.14,.17),p(DRAW,TEAR,.12,-.48,-.16,.16,.15,.12,.10),p(SLASH,OPEN,.02,.58,.23,.30,.06,-.06,.35),p(LOW,UP,-.07,.19,.12,.12,.05,.08,.08),true,12,6),
        c(p(UP,UP,-.27,0,.03,.40,0,-.20,.26),p(CUP,HIGH,-.30,-.21,.09,.40,.08,-.25,.03),p(SLAM,SLAM,.57,.17,-.06,-.14,.54,.31,.55),p(OUT,LOW,.22,0,.09,.02,.24,.09,.19),false,18,12),
        // Reality fracture: grip opposed edges, rip apart with hips and spine.
        c(p(GRASP,POINT,.11,.26,-.11,.05,.15,.04,.10),p(CROSS,HOOK,.25,-.36,.18,0,.30,.17,-.18),p(TEAR,OPEN,-.18,.49,-.22,.25,.02,-.13,.40),p(OUT,DRAW,.09,.21,-.10,.15,.12,.09,.12),true,12,7),
        // Singularity: orbiting hands gradually contract; pull to chest at collapse.
        c(p(CUP,CUP,.12,0,.04,.04,.12,.06,-.06),p(OPEN,UP,-.19,-.17,.09,.34,.06,-.20,.30),p(FOLD,GRASP,.46,.16,-.08,-.23,.47,.31,-.40),p(PULL,PULL,.27,0,0,-.08,.18,.20,-.22),false,29,12),
        c(p(HOOK,LIFT,-.12,.33,.16,.24,.06,-.12,.12),p(UP,FOLD,-.27,-.43,-.21,.35,.11,-.21,.20),p(SLAM,HIGH,.35,.54,.21,.02,.34,.20,.35),p(PULL,OUT,.13,-.17,-.08,.12,.11,.09,.08),true,15,9),
        c(p(TEAR,BRACE,.06,-.35,-.13,.10,.12,.08,.14),p(DRAW,HOOK,.16,-.59,-.27,.01,.28,.08,-.03),p(SLASH,OUT,-.17,.62,.27,.24,.04,-.11,.42),p(LOW,TEAR,.12,.27,.16,.04,.16,.09,.16),true,16,9),
        c(p(POINT,BRACE,-.10,.20,.05,.15,.05,-.10,.07),p(HOOK,CUP,.15,-.40,-.19,0,.19,.13,-.05),p(THRUST,TEAR,-.12,.46,.20,.30,.01,-.12,.28),p(CUP,LOW,.06,.12,-.07,.06,.12,.07,.04),true,14,8),
        c(p(UP,OPEN,-.21,.09,.09,.40,0,-.20,.30),p(TEAR,CUP,-.28,-.30,-.20,.40,.03,-.19,.24),p(GRASP,SLAM,.50,.42,.18,-.24,.49,.31,-.31),p(PULL,BRACE,.28,.15,.06,-.04,.24,.16,.06),true,22,11),
        // Sea: flowing current sweeps side to side; secondary arms lag.
        c(p(OUT,HOOK,-.08,.20,-.12,.35,0,-.08,.16),p(DRAW,LIFT,-.16,-.52,-.28,.55,0,-.15,.27),p(SLASH,THRUST,.20,.70,.27,.30,0,.13,.45),p(OUT,LOW,.05,.29,.14,.42,0,.04,.22),true,21,10),
        c(p(CUP,POINT,.08,.20,.07,.18,0,.08,-.03),p(CROSS,GRASP,.23,-.31,-.13,.25,0,.15,-.20),p(TEAR,DROP,.05,.51,.18,.16,0,-.10,.33),p(PULL,OUT,.13,.14,.08,.26,0,.10,.18),true,20,9),
        c(p(POINT,LOW,.05,.29,.08,.18,0,.08,.06),p(DRAW,HOOK,-.18,-.49,-.20,.37,0,-.15,.14),p(THRUST,SLASH,.23,.56,.22,.21,0,.13,.34),p(BRACE,OUT,.09,.23,.10,.28,0,.08,.09),true,13,7),
        c(p(UP,BRACE,-.16,.21,.08,.37,0,-.16,.20),p(CUP,HIGH,-.28,-.19,-.08,.66,0,-.23,.32),p(SLAM,FOLD,.48,.15,.20,-.06,0,.28,-.23),p(LOW,BRACE,.17,0,.05,.23,0,.15,.07),false,24,13),
        c(p(LIFT,TEAR,-.12,.35,.19,.45,0,-.11,.19),p(WIND,UP,-.22,-.45,-.22,.59,0,-.19,.30),p(SLASH,SLAM,.35,.60,.26,.20,0,.23,.47),p(DRAW,OUT,.08,.11,.13,.36,0,.07,.15),true,15,9),
        c(p(OPEN,UP,-.29,.02,.09,.46,0,-.24,.30),p(CROSS,HIGH,-.15,-.31,-.19,.70,0,-.14,.45),p(OUT,THRUST,-.10,.54,.27,.45,0,-.19,.60),p(LOW,TEAR,.10,.23,.12,.28,0,.10,.25),true,18,10),
        c(p(CUP,CUP,.11,0,.03,.25,0,.11,-.13),p(OPEN,OPEN,-.26,.08,.04,.72,0,-.22,.45),p(FOLD,FOLD,.44,-.08,-.06,-.05,0,.34,-.43),p(PULL,LOW,.25,0,.02,.12,0,.19,-.18),false,25,15),
        c(p(TEAR,POINT,-.11,-.23,-.10,.39,0,-.06,.18),p(GRASP,UP,-.07,.40,.18,.64,0,-.14,.23),p(OUT,SLAM,.28,-.50,-.21,.21,0,.15,.48),p(LOW,OPEN,.08,-.14,-.09,.31,0,.09,.18),true,14,8),
        c(p(UP,UP,-.24,0,0,.53,0,-.18,.28),p(CUP,CUP,.21,.08,.05,.60,0,.12,-.18),p(THRUST,THRUST,.31,-.07,-.03,.30,0,.18,.56),p(OUT,OUT,.02,0,.01,.45,0,.07,.24),false,23,12),
        c(p(WIND,TEAR,-.18,-.25,-.11,.45,0,-.11,.30),p(CROSS,UP,-.12,.48,.25,.62,0,-.14,.40),p(SLASH,OUT,.28,-.62,-.25,.20,0,.20,.48),p(TEAR,PULL,.07,-.26,-.14,.35,0,.08,.20),true,20,12),
        c(p(CUP,HIGH,-.22,.10,.08,.55,0,-.18,.19),p(FOLD,GRASP,.24,-.29,-.10,.68,0,.14,-.35),p(OPEN,OPEN,-.29,.22,.12,.66,0,-.22,.62),p(LIFT,OUT,-.08,.08,.06,.46,0,-.08,.30),false,24,13),
        // Ultimate: the pose travels from invocation to a genuine full-body collapse.
        c(p(UP,UP,-.34,0,.03,.64,0,-.25,.40),p(TEAR,HIGH,-.30,-.29,-.18,.82,0,-.26,.50),p(THRUST,SLAM,.48,.56,.23,.00,0,.30,.62),p(OUT,UP,.07,.20,.08,.49,0,.04,.23),true,28,16)
    };
    private static double envelope(double t,double end,double enter,double leave){return ease(t/enter)*(1-ease((t-(end-leave))/leave));}
    private static int nearest(int[] hits,double t){int index=0;for(int i=1;i<hits.length;i++)if(Math.abs(hits[i]-t)<Math.abs(hits[index]-t))index=i;return index;}
    private static double windowLead(int[] a,int i,double preferred){return Math.min(preferred,i==0?Math.max(5,a[0]-6):Math.max(4,(a[i]-a[i-1])*.52));}
    private static double windowTail(int[] a,int i,double pref){return Math.min(pref,i==a.length-1?pref:Math.max(4,(a[i+1]-a[i])*.46));}
    private static Joint flowJoint(Joint j,double t,double shift,double scale,double opening,int family){
        double a=t*.10+shift,b=t*.071+shift*1.3;
        double lift=(.32+.13*(family==0?opening:0))*Math.sin(a)+.19*opening*Math.sin(b);
        double fan=.20*Math.cos(a+.8)+(family==1?.15*opening:0);
        double wrist=.34*Math.sin(a*1.24+.6)+.17*Math.cos(b);
        double bend=.31*Math.sin(b+.9)+.15*opening;
        double grip=.24*Math.sin(a*.93-.8)+.12*opening;
        return new Joint(Math.clamp(j.lift()+lift*scale,-.15,2.25),Math.clamp(j.fan()+fan*scale,-.40,1.32),Math.clamp(j.twist()+.25*Math.sin(b)*scale,-.88,.88),Math.clamp(j.elbow()+bend*scale,.53,2.00),Math.clamp(j.wrist()+wrist*scale,-.88,.88),Math.clamp(j.grip()+grip*scale,.04,.96));
    }
    private static ChaosPose flow(ChaosPose base,int index,double t,int tier,double opening,double pulse){
        int family=index%4;double strength=.48+.43*opening,phase=index*.73+tier*.94;
        Joint l=flowJoint(base.left,t,phase,strength,pulse,family),r=flowJoint(base.right,t,phase+2.1,strength,pulse,(family+1)%4);
        double a=t*.069+phase;return new ChaosPose(l,r,base.lean+.10*Math.sin(a)*opening,base.turn+.18*Math.cos(a)*opening,base.roll+.10*Math.sin(a+.9)*opening,base.rise+.10*Math.sin(a*1.13)*opening,Math.max(0,base.crouch+.08*Math.sin(a+.6)*opening),base.gaze+.10*Math.cos(a*.91)*opening,base.bloom+.06*Math.sin(a)*opening);
    }
    private static ChaosPose chaosAt(int index,double tick,int tier){
        var law=ChaosOriginLaw.get(index);var clip=CHAOS[index];int[] hits=law.impacts();
        // The primary arm is synchronized exactly; extra limbs inherit the
        // phrase at staggered times rather than six limbs moving in lockstep.
        double t=tick-tier*1.8;int k=nearest(hits,t);double delta=t-hits[k];
        double lead=windowLead(hits,k,clip.lead),tail=windowTail(hits,k,clip.hold+5);
        ChaosPose base=clip.ready,prep=clip.gather,hit=clip.impact,after=clip.after;
        boolean swap=clip.alternate&&((k+tier)&1)==1;
        if(swap){base=base.mirror();prep=prep.mirror();hit=hit.mirror();after=after.mirror();}
        // No held "common" T-pose between impacts. A continuous rehearsal /
        // invocation phrase runs through the whole cast (including long
        // channels) and bends the same joints into the accented contact.
        ChaosPose basePose=clip.alternate?clip.ready.mix(clip.ready.mirror(),.5+.5*Math.sin(t*.079+index*.61+tier*.77)):clip.ready;
        double opening=ease(Math.max(0,t)/Math.max(1,law.warning()*.73)),openingPulse=Math.sin(Math.PI*clamp(t/Math.max(1,law.impacts()[0])));
        ChaosPose common=flow(basePose,index,t,tier,opening,openingPulse);
        ChaosPose p;
        if(delta<-lead)p=common;
        else if(delta<-lead*.42)p=common.mix(prep,ease((delta+lead)/(lead*.58)));
        else if(delta<0)p=prep.mix(hit,ease((delta+lead*.42)/(lead*.42)));
        else if(delta<tail*.50)p=hit.mix(after,ease(delta/(tail*.50)));
        else p=after.mix(common,ease((delta-tail*.50)/(tail*.50)));
        // Rapid meteor/echo sequences are one uninterrupted movement phrase,
        // not a snap back through idle for every 12-20 tick impact. Travel
        // directly from the preceding contact to the next windup and contact.
        for(int beat=0;beat<hits.length-1;beat++){
            double gap=hits[beat+1]-hits[beat];
            if(gap>30||t<hits[beat]||t>hits[beat+1])continue;
            double u=(t-hits[beat])/gap;
            ChaosPose prevHit=clip.impact,nextPrep=clip.gather,nextHit=clip.impact;
            if(clip.alternate&&((beat+tier)&1)==1)prevHit=prevHit.mirror();
            if(clip.alternate&&((beat+1+tier)&1)==1){nextPrep=nextPrep.mirror();nextHit=nextHit.mirror();}
            p=u<.52?prevHit.mix(nextPrep,ease(u/.52)):nextPrep.mix(nextHit,ease((u-.52)/.48));
            break;
        }
        if(index==23&&k==hits.length-1&&delta>=-lead&&delta<tail){
            // Absolute final contact contracts the torso and then recoils
            // outward. Same server impact at tick 372, no timing changes.
            ChaosPose finalPose=p(FOLD,FOLD,.59,0,.03,-.20,0,.38,-.50);
            p=p.mix(finalPose,ease((delta+lead*.40)/(lead*.40))*(1-ease(delta/Math.max(1,tail*.68))));
        }
        double env=envelope(Math.max(0,t),law.end(),Math.min(18,law.warning()*.66),Math.min(24,law.end()-hits[hits.length-1]));
        return IDLE.mix(p,env);
    }
    static ChaosPose chaos(OlympusBossRenderer.Frame f,int tier){
        if(!f.casting()||f.attack()<0||f.attack()>=CHAOS.length)return IDLE;
        return chaosAt(f.attack(),f.tick(),tier);
    }

    private record ChronosPose(OlympusBossModels.ArmPose arms,double crouch,double turn,double lean,double roll,double head){}
    private record ChronosClip(ChronosPose ready,ChronosPose gather,ChronosPose hit,ChronosPose after,boolean alternate,double lead,double tail){}
    private static ChronosPose q(double rx,double ry,double rz,double lx,double ly,double lz,double pitch,double yaw,double roll,double crouch,double turn,double lean,double side,double head){
        return new ChronosPose(new OlympusBossModels.ArmPose(v(rx,ry,rz),v(lx,ly,lz),pitch,yaw,roll),crouch,turn,lean,side,head);
    }
    private static ChronosPose cm(ChronosPose a,ChronosPose b,double t){
        return new ChronosPose(a.arms.linearBlend(b.arms,t),l(a.crouch,b.crouch,t),l(a.turn,b.turn,t),l(a.lean,b.lean,t),l(a.roll,b.roll,t),l(a.head,b.head,t));
    }
    private static ChronosClip cc(ChronosPose a,ChronosPose b,ChronosPose c,ChronosPose d,boolean alternate,double lead,double tail){return new ChronosClip(a,b,c,d,alternate,lead,tail);}
    private static final double P=Math.PI;
    // Chronos index 0 (Temporal Collapse) remains deliberately excluded.
    private static final ChronosClip[] TIME={null,
        cc(q(-1.55,4.30,.10,1.52,4.70,.64,-.55,P-.40,.10,.08,.20,-.15,.10,-.15),
           q(-1.05,5.25,-.25,.86,5.00,.60,-1.00,P-.30,-.40,.17,-.34,-.30,-.15,-.22),
           q(-.82,2.95,1.28,1.05,3.55,1.30,1.02,.30,-.26,.43,.44,.34,.19,.18),
           q(-1.10,3.32,.72,1.27,3.82,.85,.46,.70,-.12,.19,.18,.14,.11,.06),true,11,10),
        cc(q(-1.56,4.48,.05,1.51,4.43,.58,-.35,P-.28,-.18,.09,-.14,-.15,-.08,-.14),
           q(-1.10,5.02,.04,1.28,5.31,.04,-.87,P-.30,-.32,.12,.22,-.25,.10,-.24),
           q(-.88,3.12,1.23,1.11,3.18,1.29,.93,.22,-.35,.46,-.16,.36,-.08,.25),
           q(-1.18,3.30,.79,1.30,3.45,.93,.42,P-.2,-.19,.19,.10,.11,.07,.08),false,16,12),
        cc(q(-1.20,3.68,.65,1.15,4.15,1.03,-.23,P-.42,-.15,.12,-.24,.11,-.12,.05),
           q(-.71,3.89,1.39,.71,4.24,1.41,-.46,P-.62,-.37,.25,.31,.22,.13,.19),
           q(-1.85,4.54,-.41,1.70,4.70,-.26,-.62,P-.33,.33,.08,-.51,-.26,-.23,-.24),
           q(-1.50,3.78,.25,1.35,4.05,.26,-.17,P-.37,.13,.12,-.23,-.06,-.10,-.06),false,22,13),
        cc(q(-1.60,4.25,.20,.92,4.42,1.12,-.44,P+.43,-.48,.10,.29,-.12,.18,-.12),
           q(-1.78,4.57,-.39,.64,4.74,.89,-.66,P+.72,-.55,.14,.55,-.24,.22,-.18),
           q(-.82,3.68,1.34,1.53,4.15,1.33,.77,.21,-.31,.26,-.61,.27,-.24,.12),
           q(-1.22,3.33,.84,1.30,3.76,1.05,.33,.50,-.20,.17,-.24,.11,-.15,.08),false,20,14),
        cc(q(-1.42,4.78,.04,1.52,4.49,.74,-.57,P-.33,-.32,.08,.10,-.26,.07,-.19),
           q(-1.06,5.20,-.15,1.10,5.30,.30,-.95,P-.39,-.38,.10,-.20,-.32,-.10,-.24),
           q(-1.75,3.70,1.09,1.78,4.32,1.22,.70,.33,.23,.29,.30,.22,.15,.08),
           q(-1.35,3.32,.78,1.38,3.66,.86,.27,.62,.13,.16,.13,.10,.07,.05),false,22,14),
        cc(q(-1.42,4.71,.06,1.30,4.79,.55,-.70,P-.40,-.27,.10,.02,-.21,.01,-.16),
           q(-1.40,5.31,-.25,1.40,5.32,-.18,-1.07,P-.35,-.30,.08,-.06,-.38,-.05,-.29),
           q(-1.78,3.15,1.20,1.73,3.20,1.35,1.06,.22,-.32,.46,.11,.43,.07,.28),
           q(-1.28,3.44,.91,1.29,3.50,.96,.38,.55,-.14,.20,.08,.12,.05,.09),false,22,15),
        cc(q(-1.28,3.44,.44,1.10,4.17,1.16,-.18,P-.34,-.24,.12,-.12,.07,-.09,.07),
           q(-.88,4.02,.81,.76,4.83,.62,-.61,P-.22,-.33,.14,-.22,-.14,-.13,-.10),
           q(-1.51,3.26,.43,1.50,3.68,1.49,.32,P-.52,-.39,.29,.41,.26,.20,.17),
           q(-1.34,3.17,.60,1.09,3.50,1.04,.18,P-.36,-.15,.16,.15,.10,.08,.08),false,18,13),
        cc(q(-1.47,4.12,.28,1.44,4.03,1.12,-.39,P+.20,-.43,.14,.30,-.12,.13,-.10),
           q(-1.41,4.51,-.35,.78,4.79,.91,-.71,P+.56,-.55,.10,.46,-.25,.22,-.17),
           q(-.74,3.21,1.43,1.52,3.69,1.29,.82,.12,-.25,.31,-.54,.26,-.24,.14),
           q(-1.28,3.32,.72,1.21,3.58,.88,.35,.58,-.12,.17,-.18,.11,-.11,.08),true,11,11),
        cc(q(-1.17,4.76,.23,1.57,4.12,.72,-.61,P-.31,-.22,.12,-.23,-.19,-.10,-.15),
           q(-.97,5.18,-.16,1.66,4.70,.30,-.98,P-.22,-.60,.12,-.34,-.29,-.22,-.23),
           q(-1.62,3.28,1.13,1.44,3.40,1.34,.97,.17,-.27,.37,.51,.32,.22,.24),
           q(-1.20,3.33,.81,1.24,3.78,.91,.38,.48,-.24,.18,.18,.10,.10,.07),true,13,11)
    };
    private static ChronosPose chronosAt(OlympusBossRenderer.Frame f){
        int i=f.attack();var clip=TIME[i];int[] hits=ChronosLaw.impacts(i);int k=nearest(hits,f.tick());double delta=f.tick()-hits[k];
        double lead=windowLead(hits,k,clip.lead),tail=windowTail(hits,k,clip.tail);
        ChronosPose base=clip.ready,prep=clip.gather,hit=clip.hit,after=clip.after;
        // Even when the scythe stays in the right hand, successive impacts
        // lead from a changing torso/left arm and a different sweep angle.
        if(clip.alternate&&(k&1)==1){
            prep=q(-1.20,4.86,.27,1.43,4.35,-.28,-.64,P-.64,.39,.14,-.47,-.23,-.21,-.17);
            hit=q(-1.49,3.22,1.02,.72,3.43,1.44,.81,-.19,.24,.32,.53,.26,.23,.17);
        }
        // Short multi-impact windows remain one connected phrase (no repeated neutral snap).
        for(int beat=0;beat<hits.length-1;beat++){
            double gap=hits[beat+1]-hits[beat];if(gap>30||f.tick()<hits[beat]||f.tick()>hits[beat+1])continue;
            ChronosPose prev=clip.hit,nextPrep=clip.gather,nextHit=clip.hit;
            if(clip.alternate&&(beat&1)==1)prev=q(-1.49,3.22,1.02,.72,3.43,1.44,.81,-.19,.24,.32,.53,.26,.23,.17);
            if(clip.alternate&&((beat+1)&1)==1){nextPrep=q(-1.20,4.86,.27,1.43,4.35,-.28,-.64,P-.64,.39,.14,-.47,-.23,-.21,-.17);nextHit=q(-1.49,3.22,1.02,.72,3.43,1.44,.81,-.19,.24,.32,.53,.26,.23,.17);}
            double u=(f.tick()-hits[beat])/gap;return u<.42?cm(prev,nextPrep,ease(u/.42)):cm(nextPrep,nextHit,ease((u-.42)/.58));
        }
        if(delta<-lead)return base;
        if(delta<-lead*.38)return cm(base,prep,ease((delta+lead)/(lead*.62)));
        if(delta<0)return cm(prep,hit,ease((delta+lead*.38)/(lead*.38)));
        if(delta<tail*.42)return cm(hit,after,ease(delta/(tail*.42)));
        return cm(after,base,ease((delta-tail*.42)/(tail*.58)));
    }
    static OlympusBossModels.ArmPose timeArms(OlympusBossRenderer.Frame f,OlympusBossModels.ArmPose idle){
        double env=envelope(f.tick(),f.duration(),Math.min(14,f.windup()*.75),Math.min(18,f.duration()-ChronosLaw.impacts(f.attack())[ChronosLaw.impacts(f.attack()).length-1]));
        return idle.linearBlend(chronosAt(f).arms,env);
    }
    static OlympusBossModels.BodyPose timeBody(OlympusBossRenderer.Frame f){
        ChronosPose p=chronosAt(f);double env=envelope(f.tick(),f.duration(),Math.min(14,f.windup()*.75),Math.min(18,f.duration()-ChronosLaw.impacts(f.attack())[ChronosLaw.impacts(f.attack()).length-1]));
        return new OlympusBossModels.BodyPose(p.crouch*env,p.turn*env,p.lean*env,p.roll*env,p.head*env,1-.78*env,0,0,0,0,0,.041,0,0);
    }
}
