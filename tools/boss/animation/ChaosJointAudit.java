package com.everterra.next.client;
import com.everterra.next.boss.ChaosOriginLaw;
import net.minecraft.world.phys.Vec3;

public final class ChaosJointAudit {
 static void check(boolean pass,String failure){if(!pass)throw new IllegalStateException(failure);}
 static OlympusBossRenderer.Frame frame(int i,double tick){
  var law=ChaosOriginLaw.get(i);var z=Vec3.ZERO;
  return new OlympusBossRenderer.Frame(true,law.phase(),i,tick,law.end(),law.warning(),law.end()-law.warning(),tick,0,0,0,0,0,0,0,0,0,0,0,false,z,z,z,new Vec3(0,0,1),z,0,false,false,z,z,new Vec3[0],new Vec3[0],1,0,0);
 }
 static ChaosArmRig.Solve solve(int i,double t,int arm){
  int side=arm%2==0?-1:1,tier=arm/2;boolean p=tier==0;var phrase=BossCastChoreography.chaos(frame(i,t),tier);var j=side<0?phrase.left():phrase.right();double sx=side*(p?1.72:1.52+tier*.24),sy=p?.84:1.06-(tier-1)*1.43,sz=p?.03:-.75-tier*.28;
  return ChaosArmRig.solve(side,tier,sx,sy,sz,j,0,0);
 }
 public static void main(String[] args){
  for(int i=0;i<24;i++){
   var a=ChaosOriginLaw.get(i);double maximumStep=0,elbowStep=0,maximumElbow=0,minimumElbow=PI,maxTick=0,minWristTravel=Double.POSITIVE_INFINITY,minShoulderTravel=Double.POSITIVE_INFINITY,minGripSpan=Double.POSITIVE_INFINITY;
   int maxArm=-1;for(int arm=0;arm<6;arm++){
    var prev=solve(i,0,arm);double minY=prev.wrist().y,maxY=minY,travel=0,scapula=0,minGrip=1,maxGrip=0;
    for(double t=.5;t<=a.end();t+=.5){
     var v=solve(i,t,arm);check(Math.abs(v.elbow().distanceTo(v.shoulder())-1.73)<.00001,"upper bone length");check(Math.abs(v.wrist().distanceTo(v.elbow())-1.54)<.00001,"forearm bone length");
     check(Double.isFinite(v.hingeAngle())&&v.hingeAngle()>=.55&&v.hingeAngle()<=2.25,"hinge locked or broken");
     double step=v.wrist().distanceTo(prev.wrist());if(step>maximumStep){maximumStep=step;maxArm=arm;maxTick=t;}maximumElbow=Math.max(maximumElbow,v.hingeAngle());minimumElbow=Math.min(minimumElbow,v.hingeAngle());
     elbowStep=Math.max(elbowStep,v.elbow().distanceTo(prev.elbow()));travel+=v.wrist().distanceTo(prev.wrist());scapula+=v.shoulder().distanceTo(prev.shoulder());minY=Math.min(minY,v.wrist().y);maxY=Math.max(maxY,v.wrist().y);prev=v;
     var phrase=BossCastChoreography.chaos(frame(i,t),arm/2);double g=(arm%2==0?phrase.left():phrase.right()).grip();minGrip=Math.min(g,minGrip);maxGrip=Math.max(g,maxGrip);
    }
    check(travel>1.2,"stiff wrist "+i+" arm "+arm);check(scapula>.02,"fixed scapula "+i+" arm "+arm);check(maxGrip-minGrip>.15,"fixed fingers "+i+" arm "+arm);
    minWristTravel=Math.min(minWristTravel,travel);minShoulderTravel=Math.min(minShoulderTravel,scapula);minGripSpan=Math.min(minGripSpan,maxGrip-minGrip);
   }
   check(maximumStep<1.15,"wrist discontinuity "+i+" "+maximumStep);check(elbowStep<.95,"elbow discontinuity "+i+" "+elbowStep);if(maximumStep>.7)System.out.printf("  motion max arm=%d tick=%.1f step=%.3f%n",maxArm,maxTick,maximumStep);
   // Distinct arms cannot collapse to one synchronized pair.
   var A=solve(i,a.impacts()[0],0);var B=solve(i,a.impacts()[0],2);var C=solve(i,a.impacts()[0],4);
   check(A.wrist().distanceTo(B.wrist())>.4&&B.wrist().distanceTo(C.wrist())>.35,"overlap identical arms "+i);
   System.out.printf("CHAOS IK PASS %02d %s 6 paths min travel=%.2f scapula=%.2f grip range=%.2f hinge %.2f..%.2f half-tick step=%.3f%n",i,a.name(),minWristTravel,minShoulderTravel,minGripSpan,minimumElbow,maximumElbow,maximumStep);
  }
  System.out.println("ALPHA PASS 144 independently articulated arm trajectories, exact upper/forearm lengths, bounded elbow, moving shoulder and animated finger grip");
 }
 static final double PI=Math.PI;
}
