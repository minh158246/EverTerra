package abyss;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
public class AbyssRigProbe {
  static double ang(Rig.Link a,Rig.Link b){return acos(max(-1,min(1,cos(a.pitch())*cos(b.pitch())*cos(a.yaw()-b.yaw())+sin(a.pitch())*sin(b.pitch()))))*180/PI;}
  static double angle(Rig.Link a,Vec3 b){return acos(max(-1,min(1,a.point(0,0,1).subtract(a.p()).normalize().dot(b.normalize()))))*180/PI;}
  public static void main(String[] args){
     double maxHead=0,maxStep=0,headPos=0,minLen=99,maxLen=0,maxNeck=0;String worst="",posWorst="",neckWorst="";long samples=0,flips=0;
     for(int phase=1;phase<=3;phase++)for(var m:Rig.Move.values())for(int target=0;target<12;target++)for(int rr=0;rr<4;rr++){
       double th=target*TAU/12,rad=rr*7.6; Vec3 aim=new Vec3(rad*sin(th),1,rad*cos(th));
       Rig prev=null; double start=.131*target+phase*.74;
       for(int age=0;age<=m.duration();age++){
          double time=age+target*173+phase*321,turn=start+age*.032;
          Rig r=new Rig(time,age,turn,phase,m,aim);
          samples++;
          for(int i=1;i<Rig.COUNT;i++){double len=r.hit(i).distanceTo(r.hit(i-1));if(!Double.isFinite(len))throw new Error("NaN");
             minLen=min(minLen,len);maxLen=max(maxLen,len);}
          double deviation=angle(r.body[0],r.hit(0).subtract(r.hit(1)));
          if(deviation>maxNeck){maxNeck=deviation;neckWorst=phase+" "+m+" "+target+" "+rr+" "+age;}
          if(prev!=null){
            double a=ang(r.body[0],prev.body[0]);if(a>maxHead){maxHead=a;worst=phase+" "+m+" "+target+" "+rr+" "+age;}
            if(a>45)flips++;
            double d=r.hit(0).distanceTo(prev.hit(0));if(d>headPos){headPos=d;posWorst=phase+" "+m+" "+target+" "+rr+" "+age;}
            for(int i=1;i<Rig.COUNT;i++)maxStep=max(maxStep,ang(r.body[i],prev.body[i]));
          }
          prev=r;
       }
     }
     System.out.printf("samples=%d head_delta=%.3f worst=%s flips>45=%d spine_delta=%.3f head_step=%.3f at=%s neck_deviation=%.3f at=%s segment_length=[%.4f,%.4f]%n",samples,maxHead,worst,flips,maxStep,headPos,posWorst,maxNeck,neckWorst,minLen,maxLen);
  }
}

