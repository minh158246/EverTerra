package abyss;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static abyss.Hazards.*;
import static abyss.Rig.Move.*;
import static com.everterra.next.c9.NiflheimChamber.WELLS;
public class AbyssTransitionProbe {
    static double ang(Rig.Link a,Rig.Link b){return acos(max(-1,min(1,cos(a.pitch())*cos(b.pitch())*cos(a.yaw()-b.yaw())+sin(a.pitch())*sin(b.pitch()))))*180/PI;}
    public static void main(String[] args){
        long transitions=0,evals=0;double maxYaw=0,maxPos=0,maxRad=0;String worst="";
        for(int stage=1;stage<=3;stage++)for(var m:Rig.Move.values())if(m!=INTRO&&m!=DEATH&&m!=CHANGE)
        for(int k=0;k<48;k++){
            double t=13.0*k+stage*247,angle=k*TAU/48;
            Vec3 target=new Vec3(21*sin(angle+.7),1,21*cos(angle+.7));
            Rig idle=new Rig(t,REST.duration(),angle,stage,REST,Vec3.ZERO);
            Rig begin=new Rig(t,0,angle,stage,m,target);
            Rig end=new Rig(t,m.duration(),angle,stage,m,target);
            Rig next=new Rig(t,0,angle,stage,REST,target);
            for(int i=0;i<Rig.COUNT;i++){
                double z=max(ang(idle.body[i],begin.body[i]),ang(end.body[i],next.body[i]));
                double d=max(idle.hit(i).distanceTo(begin.hit(i)),end.hit(i).distanceTo(next.hit(i)));
                if(z>maxYaw){maxYaw=z;worst=m+" "+stage+" "+k;}
                maxPos=max(maxPos,d);transitions+=2;
            }
            for(int a=0;a<=m.duration();a+=8){
                Rig frame=new Rig(t+a,a,angle+a*.035,stage,m,target);for(var b:frame.body)maxRad=max(maxRad,b.p().horizontalDistance());
            }
        }
        System.out.printf("Transition comparisons=%d maxAngular=%.6f worst=%s maxPosition=%.6f maxOrbitRadius=%.3f%n",transitions,maxYaw,worst,maxPos,maxRad);
        int patterns=0;
        for(var m:new Rig.Move[]{BITE,BREATH,FLOOD,SPIRAL,EMERGE,MALICE,COLLAPSE,COIL,DESCENT,LAST,SWEEP,SLAM,BREAK}){
            int atRisk=0,clear=0;Vec3 aim=new Vec3(0,1,17);
            int strike=m==COIL?55:1;
            Rig active=new Rig(72,m.wind+strike,.34,3,m,aim),telegraph=new Rig(71,m.wind-1,.34,3,m,aim);
            for(int x=-25;x<=25;x++)for(int z=-25;z<=25;z++){
                if(x*x+z*z>625||x*x+z*z<25)continue;
                for(int y=0;y<3;y++){Vec3 cell=new Vec3(x,y,z);if(hit(telegraph,cell))throw new Error("Early damage "+m);
                    if(hit(active,cell))atRisk++;else clear++;evals++;}
            }
            if(atRisk==0||clear==0)throw new Error("No hit/safe cells "+m);
            if(m==LAST)for(var well:WELLS)if(hit(active,site(well)))throw new Error("Unsafe well");
            System.out.println(m+" hit="+atRisk+" safe="+clear);patterns++;
        }
        System.out.printf("Transition comparisons=%d maxAngular=%.6f worst=%s maxPosition=%.6f maxOrbitRadius=%.3f hazardCells=%d patterns=%d%n",transitions,maxYaw,worst,maxPos,maxRad,evals,patterns);
        if(maxYaw>.01||maxPos>.001)throw new Error("Discontinuous transition");
    }
}

