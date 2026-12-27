package com.everterra.next.client;
public final class SpatialGateGestureAudit{
 static void check(boolean q,String error){if(!q)throw new AssertionError(error);}
 public static void main(String[] args){
  for(int duration:new int[]{12,20}){
   float max=0,weight=0,spread=0;var previous=SpatialGateGesture.sample(0,duration,10);
   check(previous.weight()==0,"initial transition");
   for(float t=.125f;t<=duration;t+=.125f){
    var f=SpatialGateGesture.sample(t,duration,10);
    check(Float.isFinite(f.mainPitch())&&Float.isFinite(f.orbAdvance()),"finite");
    check(f.weight()>=0&&f.weight()<=1,"weight bounds");
    float delta=Math.abs(f.mainPitch()*f.weight()-previous.mainPitch()*previous.weight());
    max=Math.max(max,delta);weight=Math.max(weight,f.weight());spread=Math.max(spread,f.palmSpread());
    previous=f;
   }
   var cradled=SpatialGateGesture.sample(4,duration,10);var above=SpatialGateGesture.sample(7.6f,duration,10);var released=SpatialGateGesture.sample(10,duration,10);
   check(cradled.mainYaw()<-.17&&cradled.offYaw()>.17&&cradled.palmSpread()<0,"two-handed inward cradle");
   check(above.orbLift()>cradled.orbLift()+.1&&above.mainPitch()<cradled.mainPitch()-.15,"orb raise");
   check(released.palmSpread()>.1&&released.orbAdvance()<-.2,"open/release");
   check(Math.abs(cradled.mainPitch()-cradled.offPitch())<.001&&Math.abs(cradled.mainYaw()+cradled.offYaw())<.001,"symmetric chest cradle");
   for(var pose:new SpatialGateGesture.Frame[]{cradled,above,released}){
    double armMidY=.125+.565*Math.cos(pose.mainPitch());
    check(armMidY>.20&&armMidY<.44,"orb palm center leaves sternum");
   }
   check(weight>.99&&spread>.18&&previous.weight()==0,"recovery");
   check(max<.35,"discontinuity "+max);
   System.out.printf("SPATIAL GATE GESTURE PASS duration=%d max eighth-tick change=%.3f release=10 spread=%.2f%n",duration,max,spread);
  }
 }
}