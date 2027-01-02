package wolf;
import static java.lang.Math.*;
public final class PounceProbe {
    public static void main(String[] args){
        double error=0;long tested=0;
        for(int phase=1;phase<=3;phase++)for(double t=0;t<Move.CALAMITY_POUNCE.end;t+=.125){
            Motion a=new Motion(Move.CALAMITY_POUNCE,t,phase,0,.01,0,100+t,1);
            Motion b=new Motion(Move.CALAMITY_POUNCE,t,phase,0,.83,2.5,100+t,1);
            for(int i=0;i<4;i++){
                error=max(error,a.paw(i).distanceTo(b.paw(i)));
                if(a.leg(i,a.paw(i)).hip().distanceTo(a.leg(i,a.paw(i)).knee())-Motion.LEG_SEGMENT>1e-6)throw new IllegalStateException("pounce stretch");
                tested++;
            }
        }
        if(error>1e-6)throw new IllegalStateException("air gait leakage "+error);
        Motion impact=new Motion(Move.CALAMITY_POUNCE,Move.CALAMITY_POUNCE.hit,1,0,.62,1.8,200,1);
        Motion settled=new Motion(Move.CALAMITY_POUNCE,Move.CALAMITY_POUNCE.hit+5,1,0,.83,.2,205,1);
        double front=impact.paw(0).y,hind=impact.paw(2).y,hindEnd=settled.paw(2).y;
        if(abs(front-.48)>1e-5||hind<front+.4||abs(hindEnd-.48)>1e-5)throw new IllegalStateException("bad ground contact "+front+" "+hind+" "+hindEnd);
        double a=Motion.pounceTravel(0),b=Motion.pounceTravel(1);
        if(abs(a)>1e-8||abs(b-1)>1e-8)throw new IllegalStateException("landing endpoint mismatch");
        System.out.printf("POUNCE_POSES=%d MAX_GROUND_GAIT_LEAK=%.9f FORE_CONTACT_Y=%.3f HIND_AT_CONTACT_Y=%.3f HIND_SETTLED_Y=%.3f ENDPOINT=%.3f%n",tested,error,front,hind,hindEnd,b);
    }
}
