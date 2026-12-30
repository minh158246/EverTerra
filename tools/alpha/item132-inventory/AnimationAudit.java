package com.everterra.next.client;
import com.everterra.next.boss.OlympianMiniBossEntity;
import net.minecraft.world.phys.Vec3;
public class AnimationAudit {
  static OlympianMiniBossRenderer.Frame frame(OlympianMiniBossEntity.Kind kind,int skill,double age,OlympianMiniBossEntity.Skill s,double speed,int mode,double moveTick){
    double effort=Math.max(0,Math.min(1,age/s.windup()));
    return new OlympianMiniBossRenderer.Frame(kind,1,skill,age,s.windup(),s.active(),s.duration(),0,64,0,0,0,0f,age,age*.22,speed,.05,0,effort,15728880,Vec3.ZERO,Vec3.ZERO,new Vec3(0,0,10),new Vec3(0,0,1),Vec3.ZERO,true,Vec3.ZERO,null,new Vec3[0],speed*.8,.03,0,.11,0,1,0,mode,moveTick,12,Vec3.ZERO,new Vec3(0,0,5),false);
  }
  static OlympianMiniBossEntity.Skill skill(OlympianMiniBossEntity.Kind k,int i){
    int[][][] ts={{{18,46,15},{10,14,15},{22,100,16},{30,84,20},{42,72,32}},{{18,30,16},{24,110,18},{26,34,20},{24,70,18},{44,130,30}},{{18,30,20},{16,65,18},{26,65,22},{24,70,20},{44,108,30}}};
    int[] t=ts[k.ordinal()][i];return new OlympianMiniBossEntity.Skill("audit",1,t[0],t[1],t[2],1,1,1);
  }
  public static void main(String[] args){
    int n=0;double max=0, maxTip=0;
    for(var kind:OlympianMiniBossEntity.Kind.values())for(int i=0;i<5;i++){
      var skill=skill(kind,i);
      double[] prev=null;double jump=0;Vec3 prevTip=null;double tipJump=0;
      for(double x=0;x<=skill.duration();x+=.125){
        var f=frame(kind,i,x,skill,0,0,0);
        var pose=OlympianMiniBossModel.sample(f);double[] vals=pose.values();
        for(int k=0;k<vals.length;k++) {
          if(!Double.isFinite(vals[k]))throw new AssertionError(kind+"/"+i+" non-finite pose");
          if(prev!=null)jump=Math.max(jump,Math.abs(vals[k]-prev[k]));
        }
        var tip=OlympianMiniBossModel.weaponTip(f);var base=OlympianMiniBossModel.weaponBase(f);var palm=OlympianMiniBossModel.palm(f,false);
        if(!Double.isFinite(tip.lengthSqr()+base.lengthSqr()+palm.lengthSqr())||tip.length()>5||base.length()>5)throw new AssertionError("invalid socket "+tip);
        if(prevTip!=null)tipJump=Math.max(tipJump,tip.distanceTo(prevTip));
        prevTip=tip;prev=vals;n++;
      }
      max=Math.max(max,jump);maxTip=Math.max(maxTip,tipJump);
      System.out.printf("%s %d: max(.125tick) joint %.4f, socket %.4f%n",kind,i,jump,tipJump);
    }
    // All synchronized traversal modes and idle, 240 samples each.
    for(var kind:OlympianMiniBossEntity.Kind.values())for(int mode=0;mode<=8;mode++)for(int x=0;x<240;x++){
      var f=frame(kind,-1,x*.125,skill(kind,0),.25,mode,(x*.125)%12);
      for(double a:OlympianMiniBossModel.sample(f).values())if(!Double.isFinite(a))throw new AssertionError("non-finite locomotion");
      n++;
    }
    System.out.printf("PASS %d samples. maximum joint step %.4f rad, socket step %.4f blocks%n",n,max,maxTip);
    if(max>.42||maxTip>.60)throw new AssertionError("animation discontinuity exceeds threshold");
  }
}
