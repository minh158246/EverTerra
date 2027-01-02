package wolf;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
public class LegProbe {
    static double maxError=0, maxOld=0, maxGround=0;static long solves=0,oldOver=0;
    static void checkLeg(Motion r,int i,Vec3 p){
        var leg=r.leg(i,p);
        double e=max(abs(leg.hip().distanceTo(leg.knee())-Motion.LEG_SEGMENT),abs(leg.knee().distanceTo(leg.hock())-Motion.LEG_SEGMENT));
        if(!Double.isFinite(e)||e>1e-6)throw new IllegalStateException("IK error "+e+" "+r.move+" "+r.t);
        maxError=max(maxError,e);solves++;
    }
    static void oldLeg(Motion r,int i,Vec3 p){
        boolean fore=i<2;int s=i%2==0?-1:1;
        var hip=(fore?r.shoulder:r.hip).add((fore?1.87:1.58)*s,0,0);
        var hock=p.add(0,1.42,fore?-.31:-1.01);
        var mid=hip.lerp(hock,.52);
        double bend=sqrt(max(.16,3.02*3.02-.25*hip.distanceToSqr(hock)));
        var delta=hock.subtract(hip).normalize();
        var knee=mid.add(new Vec3(0,delta.z,-delta.y).scale((fore?-1:1)*bend));
        double length=max(hip.distanceTo(knee),knee.distanceTo(hock));maxOld=max(maxOld,length);
        if(length>3.02*1.05)oldOver++;
        solves++;
    }
    public static void main(String[] args){
        boolean old=args.length>0&&args[0].equals("old");
        WolfClient.Footing feet=old?null:new WolfClient.Footing();
        double[] speeds={0,.25,.65,1.15,1.65};
        for(int phase=1;phase<=3;phase++)for(Move m:Move.values())for(double speed:speeds){
            for(double t=0;t<m.end;t+=.25){
                double yaw=t*.09;var r=new Motion(m,t,phase,yaw,t*.081,speed,100+t);
                if(old){for(int i=0;i<4;i++){var paw=r.paw(i);oldLeg(r,i,paw);oldLeg(r,i,paw.add(2.7,0,-1.6));}continue;}
                Vec3 pos=new Vec3(t*.34+(t>m.end*.65?28:0),64,t*.17);
                if(t>m.end*.7)pos=pos.add(0,0,-19);
                var planted=feet.solve(r,pos);
                for(int i=0;i<4;i++){
                    var paw=r.paw(i);checkLeg(r,i,paw);checkLeg(r,i,planted[i]);
                    checkLeg(r,i,paw.add(2.7,0,-1.6));checkLeg(r,i,paw.add(20,-4,-17));
                    if(paw.y<.45)throw new IllegalStateException("paw below floor "+paw.y+" "+m+" "+t);
                }
            }
        }
        if(old)System.out.printf("OLD SOLVES=%d OVER_5PCT=%d MAX_BONE=%.5f%n",solves,oldOver,maxOld);
        else System.out.printf("NEW SOLVES=%d MAX_LENGTH_ERROR=%.12f EXPECTED=%.3f%n",solves,maxError,Motion.LEG_SEGMENT);
    }
}
