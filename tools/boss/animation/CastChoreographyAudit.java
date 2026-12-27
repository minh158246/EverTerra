package com.everterra.next.client;
import com.everterra.next.boss.ChaosOriginLaw;
import com.everterra.next.boss.ChronosLaw;
import net.minecraft.world.phys.Vec3;
import java.util.HashSet;

public final class CastChoreographyAudit {
  static void check(boolean value,String message){if(!value)throw new IllegalStateException(message);}
  static OlympusBossRenderer.Frame frame(boolean chaos,int phase,int i,double t,int duration,int warning,int active){
    Vec3 z=Vec3.ZERO;return new OlympusBossRenderer.Frame(chaos,phase,i,t,duration,warning,active,t,0,0,0,0,0,0,0,0,0,0,0,false,z,z,z,new Vec3(0,0,1),z,0,false,false,z,z,new Vec3[0],new Vec3[0],1,0,0);
  }
  static double[] chaos(BossCastChoreography.ChaosPose p){
    var a=p.left();var b=p.right();return new double[]{a.lift(),a.fan(),a.twist(),a.elbow(),a.wrist(),a.grip(),b.lift(),b.fan(),b.twist(),b.elbow(),b.wrist(),b.grip(),p.lean(),p.turn(),p.roll(),p.rise(),p.crouch(),p.gaze(),p.bloom()};
  }
  static double[] time(OlympusBossRenderer.Frame f){
    var idle=new OlympusBossModels.ArmPose(new Vec3(-1.42,3.03,.54),new Vec3(1.38,3.13,.54),.14,Math.PI-.34,-.13);
    var a=BossCastChoreography.timeArms(f,idle);var p=BossCastChoreography.timeBody(f);
    return new double[]{a.right().x,a.right().y,a.right().z,a.left().x,a.left().y,a.left().z,Math.sin(a.pitch()),Math.cos(a.pitch()),Math.sin(a.yaw()),Math.cos(a.yaw()),Math.sin(a.roll()),Math.cos(a.roll()),p.crouch(),p.turn(),p.lean(),p.roll(),p.head()};
  }
  static double diff(double[] a,double[] b){double s=0;for(int i=0;i<a.length;i++){check(Double.isFinite(a[i])&&Double.isFinite(b[i]),"nonfinite pose");s=Math.max(s,Math.abs(a[i]-b[i]));}return s;}
  static String key(double[] a){var b=new StringBuilder();for(double x:a)b.append(Math.round(x*100)).append(',');return b.toString();}
  public static void main(String[] args){
    HashSet<String> keys=new HashSet<>();
    for(int i=0;i<24;i++){
      var law=ChaosOriginLaw.get(i);double max=0,change=0;
      for(int tier=0;tier<3;tier++){
        double[] last=chaos(BossCastChoreography.chaos(frame(true,law.phase(),i,0,law.end(),law.warning(),law.end()-law.warning()),tier));
        for(double t=.25;t<=law.end();t+=.25){
          var p=BossCastChoreography.chaos(frame(true,law.phase(),i,t,law.end(),law.warning(),law.end()-law.warning()),tier);double[] pose=chaos(p);
          check(p.left().elbow()>=.47&&p.right().elbow()>=.47,"straight arms "+i);
          max=Math.max(max,diff(last,pose));last=pose;
        }
      }
      for(int hit:law.impacts()){
        double[] at=chaos(BossCastChoreography.chaos(frame(true,law.phase(),i,hit,law.end(),law.warning(),law.end()-law.warning()),0));
        double[] pre=chaos(BossCastChoreography.chaos(frame(true,law.phase(),i,hit-4,law.end(),law.warning(),law.end()-law.warning()),0));change=Math.max(change,diff(at,pre));
        if(hit==law.impacts()[0])check(keys.add(key(at)),"duplicate first impact phrase "+i);
      }
      check(max<.35,"large sub-tick step "+i+" "+max);check(change>.08,"no visible hit motion "+i);
      System.out.printf("CHAOS CAST CURVE PASS %02d %s maxQuarterStep=%.4f contactChange=%.4f%n",i,law.name(),max,change);
    }
    keys.clear();
    for(int i=1;i<=9;i++){
      int duration=ChronosLaw.end(i),warn=Math.max(10,ChronosLaw.impacts(i)[0]-15);double max=0,change=0;var last=time(frame(false,1,i,0,duration,warn,duration-warn));
      for(double t=.25;t<=duration;t+=.25){var at=time(frame(false,1,i,t,duration,warn,duration-warn));max=Math.max(max,diff(last,at));last=at;}
      for(int hit:ChronosLaw.impacts(i)){var at=time(frame(false,1,i,hit,duration,warn,duration-warn));var pre=time(frame(false,1,i,hit-4,duration,warn,duration-warn));change=Math.max(change,diff(at,pre));if(hit==ChronosLaw.impacts(i)[0])check(keys.add(key(at)),"duplicate Chronos phrase "+i);}
      check(max<.49,"large Chronos sub-tick step "+i+" "+max);check(change>.09,"no visible Chronos hit motion "+i);
      System.out.printf("CHRONOS CAST CURVE PASS %02d maxQuarterStep=%.4f contactChange=%.4f%n",i,max,change);
    }
    System.out.println("ALPHA PASS 33 distinct synchronized cast curves, 3 Chaos arm tiers, finite bounded quarter-tick transitions; locked Temporal Collapse excluded");
  }
}
