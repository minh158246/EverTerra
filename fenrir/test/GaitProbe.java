package wolf;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
public final class GaitProbe {
  static double eq(Motion a,Motion b){return max(a.head.distanceTo(b.head),max(a.shoulder.distanceTo(b.shoulder),a.hip.distanceTo(b.hip)));}
  static void check(boolean b,String text){if(!b)throw new IllegalStateException(text);}
  static double y(double gait,double speed){return new Motion(Move.PROWL,8,1,0,gait,speed,120).paw(0).y;}
  public static void main(String[] args){
    boolean old=args.length>0&&args[0].equals("old");
    double speed=.65, eps=1e-4;
    // Old i=0 has a blended gallop offset, new trot at 0.65 has zero offset.
    double boundary=old?1-Motion.ease((speed-.4)/.8)*.46:1; double before=y(boundary-eps,speed),after=y(boundary+eps,speed),at=y(boundary,speed);
    System.out.printf("%s TOUCHDOWN_LEFT_SPEED=%.7f RIGHT_SPEED=%.7f JUMP=%.7f%n",old?"OLD":"NEW",(at-before)/eps,(after-at)/eps,abs(before-after));
    if(old)return;
    // Backstep reverses the stance trajectory rather than running legs forwards.
    var f1=new Motion(Move.PROWL,8,1,0,.10,.5,120,1);
    var f2=new Motion(Move.PROWL,8,1,0,.20,.5,120,1);
    var b1=new Motion(Move.PROWL,8,1,0,.10,.5,120,-1);
    var b2=new Motion(Move.PROWL,8,1,0,.20,.5,120,-1);
    System.out.printf("FORWARD_STANCE_DZ=%.5f BACKSTEP_STANCE_DZ=%.5f%n",f2.paw(0).z-f1.paw(0).z,b2.paw(0).z-b1.paw(0).z);
    check(f2.paw(0).z<f1.paw(0).z&&b2.paw(0).z>b1.paw(0).z,"backstep direction");
    long frames=0,legs=0;double maxError=0,maxStart=0,maxEnd=0,maxStep=0,oldSnap=0;
    for(int phase=1;phase<=3;phase++)for(Move from:Move.values())for(Move to:Move.values()){
      if(from==to)continue;
      Motion prev=new Motion(from,from.hit,phase,.35,.2,.65,120,1);
      Motion target0=new Motion(to,0,phase,.35,.2,.65,120,1);
      oldSnap=max(oldSnap,eq(prev,target0));
      Motion initial=target0.transition(prev,0);
      maxStart=max(maxStart,eq(initial,prev));
      Motion last=initial;
      for(double t=.25;t<=5;t+=.25){
        Motion target=new Motion(to,t,phase,.35,.2,.65,120+t,1);
        Motion frame=target.transition(prev,t);
        maxStep=max(maxStep,eq(last,frame));last=frame;frames++;
        if(t==5)maxEnd=max(maxEnd,eq(frame,target));
        for(int i=0;i<4;i++){
          var leg=frame.leg(i,frame.paw(i));
          double err=max(abs(leg.hip().distanceTo(leg.knee())-Motion.LEG_SEGMENT),abs(leg.knee().distanceTo(leg.hock())-Motion.LEG_SEGMENT));
          maxError=max(maxError,err);legs++;
          check(err<1e-6&&Double.isFinite(err),"transition bone stretch");
        }
      }
    }
    check(maxStart<1e-6&&maxEnd<1e-6,"transition boundary continuity");
    System.out.printf("TRANSITION_FRAMES=%d LEG_SOLVES=%d OLD_IMMEDIATE_SNAP=%.4f NEW_START_JUMP=%.10f NEW_END_JUMP=%.10f MAX_QUARTERTICK_STEP=%.4f MAX_BONE_ERROR=%.12f%n",frames,legs,oldSnap,maxStart,maxEnd,maxStep,maxError);
  }
}
