package com.everterra.next.boss;

/** Authoritative cast. All distances are in blocks. All clocks run at 20 Hz. */
public final class TemporalCollapse {
    private TemporalCollapse() {}
    public static final int INDEX=0, SLOW=20, CONTRACT=56, IMPACT=80, IMPLOSION=96,
        END_FIELD=156, END=168, COOLDOWN=600;
    public static final double RADIUS=14, CORE=6, HEIGHT=3.4;
    public static final String CLIP="animation.chronos.temporal_collapse";
    public static final String PARTICLE="everterra_next:temporal_fracture";

    public static double ease(double x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    public static double radius(int tick){return tick<0||tick>=END_FIELD?0:tick<=IMPACT?RADIUS:CORE;}
    public static boolean inside(int t,double dx,double dy,double dz){
        double r=radius(t);
        return r>0&&Math.abs(dy)<=HEIGHT&&dx*dx+dz*dz<=r*r;
    }
    public static int slowLevel(int t){
        if(t<SLOW||t>=END_FIELD)return 0;
        return t>=CONTRACT&&t<=IMPLOSION?2:1;
    }
    public static int damage(int t){return t==IMPACT?18:t==IMPLOSION?8:0;}
    public static int window(int t){return t>=IMPLOSION?1:0;}
    public static double dial(double t,int k){
        double shrink=ease((t-CONTRACT)/(IMPACT-CONTRACT));
        return (RADIUS-4*k)*(1-shrink)+(.8-.22*k)*shrink;
    }
    public static double shake(double age,double distance){
        double p=age-IMPACT,q=age-IMPLOSION;
        double amp=(p>=0&&p<13?1.22*Math.pow(1-p/13,2):0)
                +(q>=0&&q<15?.92*Math.pow(1-q/15,2):0);
        return amp*(1-ease((distance-5)/23));
    }
}
