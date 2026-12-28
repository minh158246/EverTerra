import com.everterra.next.client.Artemis100PursuitVisual;
import com.everterra.next.client.Artemis100PursuitVisual.Gesture;

/** Pure timing/handedness audit for the low horizontal X gesture. */
public final class PursuitGesture103Audit {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static boolean close(float a,float b,float tol){return Math.abs(a-b)<tol;}
    public static void main(String[]args){
        int samples=0;
        check(Artemis100PursuitVisual.drawStage(0)==0&&Artemis100PursuitVisual.drawStage(.001f)==1&&
              Artemis100PursuitVisual.drawStage(.099f)==1&&Artemis100PursuitVisual.drawStage(.1f)==2&&
              Artemis100PursuitVisual.drawStage(.95f)==19&&Artemis100PursuitVisual.drawStage(1)==20,"native stage thresholds");
        for(boolean full:new boolean[]{false,true}){
            int total=full?7:5,interval=full?20:26;
            for(int shot=0;shot<total;shot++){
                Gesture anchor=Artemis100PursuitVisual.gesture(0,shot,8,true,full,8);
                Gesture release=Artemis100PursuitVisual.gesture(1,shot,7,true,full,0);
                check(Math.abs(anchor.roll())>=74&&Math.abs(anchor.roll())<=86,"horizontal cast");
                check(close(anchor.roll(),release.roll(),3),"continuous roll at actual launch");
                for(int phase=0;phase<2;phase++){
                    int end=phase==0?80:Math.min(100,(interval-8)*10);
                    for(int i=0;i<=end;i++){
                        float t=i*.1f;
                        Gesture r=Artemis100PursuitVisual.gesture(phase,shot,phase==0?8:7,true,full,t);
                        Gesture l=Artemis100PursuitVisual.gesture(phase,shot,phase==0?8:7,false,full,t);
                        check(r!=null&&l!=null,"sample exists");
                        for(float v:new float[]{r.roll(),r.pitch(),r.yaw(),r.lateral(),r.lift(),r.depth()})
                            check(Float.isFinite(v),"finite channel");
                        check(close(r.roll(),-l.roll(),.001f)&&close(r.yaw(),-l.yaw(),.001f)&&close(r.lateral(),-l.lateral(),.001f),"mirrored channels");
                        check(close(r.pitch(),l.pitch(),.001f)&&close(r.lift(),l.lift(),.001f)&&close(r.depth(),l.depth(),.001f),"common channels");
                        check(Math.abs(r.roll())<89&&Math.abs(r.pitch())<9&&Math.abs(r.yaw())<8&&r.lift()<=.02f&&r.depth()>=-.24f,"bounded pose");
                        samples++;
                    }
                }
                if(shot<total-1){
                    Gesture settled=Artemis100PursuitVisual.gesture(1,shot,7,true,full,interval-8);
                    Gesture next=Artemis100PursuitVisual.gesture(0,shot+1,8,true,full,0);
                    check(close(settled.roll(),next.roll(),.001f)&&close(settled.depth(),next.depth(),.001f),"continuous ready pose");
                }else{
                    Gesture end=Artemis100PursuitVisual.gesture(1,shot,7,true,full,11);
                    check(Math.abs(end.roll())<.001f&&Math.abs(end.lift())<.001f,"return to native idle");
                }
            }
        }
        System.out.println("PURSUIT_GESTURE_103 PASS "+samples+" mirrored finite low horizontal gesture samples; alternating pulls, actual launch continuity and final recovery.");
    }
}
