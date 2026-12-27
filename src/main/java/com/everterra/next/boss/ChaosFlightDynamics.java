package com.everterra.next.boss;

/** Motion model shared by the logical server and client flight pose. No world
 * queries, hit timing or Minecraft renderer state enter these math helpers. */
public final class ChaosFlightDynamics {
    private ChaosFlightDynamics() {}
    public record Velocity(double x, double y, double z) {}
    public record Cue(double forward, double lateral, double vertical, double acceleration,
                      double turn, double speed, double glide) {
        public static final Cue REST = new Cue(0,0,0,0,0,0,0);
    }
    private static double clamp(double a,double low,double high) { return Math.max(low,Math.min(high,a)); }
    static double mix(double a,double b,double q){return a+(b-a)*q;}
    private static double response(double dt,double speed){return -Math.expm1(-dt*speed);}
    private static double smooth(double t){t=clamp(t,0,1);return t*t*(3-2*t);}
    private static double wrap(double a){return a-360*Math.floor((a+180)/360);}
    /** Retain former pursuit top speed; prevent abrupt reversal and one-tick
     * changes of altitude. Braking is stronger than thrust, so casting stops
     * promptly without snapping. */
    public static Velocity steer(Velocity previous,Velocity desired){
        double speed=Math.hypot(previous.x,previous.z), goal=Math.hypot(desired.x,desired.z);
        boolean braking=goal<.015;
        double blend=braking?.34:.24;
        double dx=(desired.x-previous.x)*blend,dz=(desired.z-previous.z)*blend;
        double step=Math.hypot(dx,dz), max=braking?.19:.115;
        if(step>max){dx*=max/step;dz*=max/step;}
        double x=previous.x+dx,z=previous.z+dz,y=previous.y+clamp((desired.y-previous.y)*.27,-.065,.065);
        double h=Math.hypot(x,z);
        if(h>.69){x*=.69/h;z*=.69/h;}
        return new Velocity(x,clamp(y,-.28,.28),z);
    }
    /** Signed shortest-arc yaw. Angular acceleration and maximum turn speed
     * are separately limited, and a target reversal always brakes first. */
    public static double turnStep(double yaw,double target,double previousStep){
        double error=wrap(target-yaw);
        double goal=clamp(error*.36,-10,10);
        double step=previousStep+clamp(goal-previousStep,-3.4,3.4);
        if(Math.signum(step)==Math.signum(error)&&Math.abs(step)>Math.abs(error))step=error;
        return Math.abs(error)<.04?0:step;
    }
    /** Render-position integrator, fed sub-tick actual observed positions.
     * A slower second stage removes packet quantization from body inertia. */
    public static final class Pose {
        private double x,y,z,stamp=-1,vx,vy,vz,ax,turn,glide;
        private double prevYaw;
        public Cue sample(double px,double py,double pz,double age,double yaw){
            if(stamp<0||age<stamp||(px-x)*(px-x)+(py-y)*(py-y)+(pz-z)*(pz-z)>49){
                x=px;y=py;z=pz;stamp=age;prevYaw=yaw;vx=vy=vz=ax=turn=glide=0;return Cue.REST;
            }
            double delta=age-stamp;
            if(delta>.0001){
                double dt=clamp(delta,.02,3), dx=(px-x)/delta,dy=(py-y)/delta,dz=(pz-z)/delta;
                double scale=Math.max(1,Math.hypot(dx,dz)/.93);
                double old=Math.hypot(vx,vz),alpha=response(dt,.52);
                vx=mix(vx,dx/scale,alpha);vy=mix(vy,clamp(dy,-.38,.38),alpha);vz=mix(vz,dz/scale,alpha);
                double newSpeed=Math.hypot(vx,vz);
                ax=mix(ax,clamp((newSpeed-old)/dt*6,-1,1),response(dt,.40));
                turn=mix(turn,clamp(wrap(yaw-prevYaw)/delta/10,-1,1),response(dt,.37));
                glide=mix(glide,smooth(newSpeed/.42),response(dt,.31));
                x=px;y=py;z=pz;prevYaw=yaw;stamp=age;
            }
            double r=Math.toRadians(yaw),sin=Math.sin(r),cos=Math.cos(r);
            return new Cue(clamp((-vx*sin+vz*cos)/.63,-1,1),clamp((vx*cos+vz*sin)/.63,-1,1),
                clamp(vy/.28,-1,1),ax,turn,Math.hypot(vx,vz),glide);
        }
    }
}