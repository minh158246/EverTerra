package com.everterra.next.client;

/** H-key spatial gate cast: a true two-handed gather, invocation, release
 * and recovery. Client views and optional PAL share the same clock curve.
 * Only mode 12 uses this curve; the twelve combat modes are untouched. */
public final class SpatialGateGesture {
    public static final int MODE=12;
    public record Frame(float mainPitch,float mainYaw,float mainRoll,float offPitch,float offYaw,float offRoll,
                        float torsoPitch,float torsoYaw,float weight,float orbLift,float orbAdvance,float palmSpread,float palmLift) {}
    private record Pose(float mainPitch,float mainYaw,float mainRoll,float offPitch,float offYaw,float offRoll,
                        float torsoPitch,float torsoYaw,float orbLift,float orbAdvance,float palmSpread,float palmLift) {}
    private SpatialGateGesture(){}
    // Avatar forward is -Z. Mirrored inward yaw puts the two palms close
    // together in front of the chest, rather than pointing both arms outward.
    private static final Pose GATHER=new Pose(-1.18f,-.19f,-.06f,-1.18f,.19f,.06f,.07f,0,.04f,0,-.08f,0);
    private static final Pose RAISE=new Pose(-1.37f,-.20f,-.055f,-1.37f,.20f,.055f,-.13f,0,.20f,-.08f,-.07f,.10f);
    private static final Pose OPEN=new Pose(-1.36f,.14f,.08f,-1.36f,-.14f,-.08f,.08f,.03f,.10f,-.22f,.15f,.045f);
    private static final Pose FOLLOW=new Pose(-1.18f,.19f,.08f,-1.18f,-.19f,-.08f,.11f,.08f,.01f,-.12f,.19f,-.035f);
    private static float sat(float x){return Math.max(0,Math.min(1,x));}
    private static float ease(float x){x=sat(x);return x*x*(3-2*x);}
    private static float m(float a,float b,float t){return a+(b-a)*t;}
    private static Pose mix(Pose a,Pose b,float w){
        return new Pose(m(a.mainPitch,b.mainPitch,w),m(a.mainYaw,b.mainYaw,w),m(a.mainRoll,b.mainRoll,w),
                m(a.offPitch,b.offPitch,w),m(a.offYaw,b.offYaw,w),m(a.offRoll,b.offRoll,w),
                m(a.torsoPitch,b.torsoPitch,w),m(a.torsoYaw,b.torsoYaw,w),
                m(a.orbLift,b.orbLift,w),m(a.orbAdvance,b.orbAdvance,w),m(a.palmSpread,b.palmSpread,w),m(a.palmLift,b.palmLift,w));
    }
    public static Frame sample(float tick,int duration,int release){
        float t=Math.max(0,tick),r=Math.max(2,release),end=Math.max(r+1,duration);
        // Hold the orb symmetrically after gathering. Raise both hands toward
        // the opening plane; active extension peaks exactly at release.
        Pose p;
        if(t<r*.42f)p=GATHER;
        else if(t<r*.76f)p=mix(GATHER,RAISE,ease((t-r*.42f)/(r*.34f)));
        else if(t<r)p=mix(RAISE,OPEN,ease((t-r*.76f)/(r*.24f)));
        else p=mix(OPEN,FOLLOW,ease((t-r)/Math.max(1,(end-r)*.45f)));
        float w=ease(t/Math.min(3.5f,r*.42f))*(1-ease((t-(r+(end-r)*.35f))/Math.max(.65f,(end-r)*.65f)));
        return new Frame(p.mainPitch,p.mainYaw,p.mainRoll,p.offPitch,p.offYaw,p.offRoll,p.torsoPitch,p.torsoYaw,w,p.orbLift,p.orbAdvance,p.palmSpread,p.palmLift);
    }
}