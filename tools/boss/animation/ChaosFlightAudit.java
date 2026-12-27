package com.everterra.next.boss;
import static com.everterra.next.boss.ChaosFlightDynamics.*;
public final class ChaosFlightAudit {
    static void check(boolean value,String msg){if(!value)throw new IllegalStateException(msg);}
    static double horizontal(Velocity v){return Math.hypot(v.x(),v.z());}
    static double wrap(double a){return a-360*Math.floor((a+180)/360);}
    static Velocity V(double x,double y,double z){return new Velocity(x,y,z);}
    public static void main(String[] args){
        double maxAccel=0,maxBrake=0,stopDistance=0,maxTurn=0,maxYawAccel=0,maxPitchChange=0,maxRollChange=0;
        Velocity current=V(0,0,0);
        Pose renderer=new Pose();
        Cue cue=renderer.sample(0,0,0,0,0);
        double x=0,y=0,z=0,yaw=0,yawStep=0,oldPitch=0,oldRoll=0;
        boolean forward=false,side=false,backward=false,vertical=false,turn=false;int frames=0;
        for(int tick=1;tick<=190;tick++){
            Velocity goal=tick<=30?V(0,.18,.62):tick<=55?V(.62,0,0):tick<=80?V(0,-.18,-.62):tick<=110?V(0,0,0):tick<=140?V(-.62,0,0):tick<=155?V(0,0,.62):V(0,0,0);
            Velocity next=steer(current,goal);
            double a=Math.hypot(next.x()-current.x(),next.z()-current.z());
            check(horizontal(next)<=.690001,"speed cap");
            check(Math.abs(next.y()-current.y())<=.065001,"vertical acceleration");
            if(horizontal(goal)>.015){maxAccel=Math.max(maxAccel,a);check(a<=.115001,"thrust acceleration");}
            else{maxBrake=Math.max(maxBrake,a);check(a<=.190001,"braking acceleration");if(tick<=110)stopDistance+=horizontal(next);}
            double targetYaw=tick<111?0:tick<141?179:tick<156?-179:0;
            double step=turnStep(yaw,targetYaw,yawStep);
            check(Math.abs(step)<=10.00001,"yaw rate");
            maxTurn=Math.max(maxTurn,Math.abs(step));maxYawAccel=Math.max(maxYawAccel,Math.abs(step-yawStep));
            for(int render=1;render<=4;render++){
                double q=render/4.,ry=yaw+step*q;
                cue=renderer.sample(x+next.x()*q,y+next.y()*q,z+next.z()*q,tick-1+q,ry);
                double pitch=.28*cue.forward()+.13*cue.acceleration()-.14*cue.vertical();
                double roll=-.26*cue.lateral()-.13*cue.turn();
                maxPitchChange=Math.max(maxPitchChange,Math.abs(pitch-oldPitch));
                maxRollChange=Math.max(maxRollChange,Math.abs(roll-oldRoll));
                oldPitch=pitch;oldRoll=roll;
                check(Double.isFinite(pitch)&&Double.isFinite(roll),"nonfinite pose");
                check(cue.glide()>=0&&cue.glide()<=1.0001,"glide bound");
                forward|=cue.forward()>.7;side|=cue.lateral()>.7;backward|=cue.forward()<-.7;vertical|=Math.abs(cue.vertical())>.4;turn|=Math.abs(cue.turn())>.7;
                frames++;
            }
            x+=next.x();y+=next.y();z+=next.z();yaw+=step;yawStep=step;current=next;
            if(tick==110){check(horizontal(next)<.0001,"cast never settled");check(cue.glide()<.01,"cast pose never settled");check(stopDistance<2.0,"cast drift excessive");}
        }
        check(forward&&side&&backward&&vertical&&turn,"missing directional response");
        check(maxPitchChange<.065&&maxRollChange<.065,"subtick pose discontinuity");
        check(Math.abs(wrap(yaw))<.25,"yaw did not settle");
        Cue teleported=renderer.sample(x+20,y,z,191,179);
        check(teleported.equals(Cue.REST),"teleport retains velocity");
        Cue duplicate=renderer.sample(x+20,y,z,191,179);
        check(duplicate.speed()==0&&duplicate.glide()==0&&duplicate.turn()==0&&duplicate.forward()==0&&duplicate.lateral()==0,"zero-delta frame unstable");
        System.out.printf("CHAOS FLIGHT PASS %d subframes, thrust %.3f brake %.3f cast drift %.3f yaw step %.2f yaw accel %.2f pose pitch step %.4f roll step %.4f%n",frames,maxAccel,maxBrake,stopDistance,maxTurn,maxYawAccel,maxPitchChange,maxRollChange);
    }
}