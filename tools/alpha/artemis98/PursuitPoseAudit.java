import com.everterra.next.client.Artemis100PursuitVisual;
import com.everterra.next.client.Artemis100PursuitVisual.Frame;

/** Tick-substep timing audit. Does not create a world or claim visual proof. */
public final class PursuitPoseAudit {
    private static void check(boolean condition,String message) {
        if(!condition) throw new AssertionError(message);
    }
    private static boolean close(float a,float b){return Math.abs(a-b)<.015f;}
    public static void main(String[] args){
        int samples=0;
        for(boolean full:new boolean[]{false,true})for(boolean right:new boolean[]{false,true}){
            int count=full?7:5,interval=full?20:26;
            for(int shot=0;shot<count;shot++){
                Frame first=Artemis100PursuitVisual.sample(0,shot,8,right,full,0);
                Frame anchor=Artemis100PursuitVisual.sample(0,shot,8,right,full,8);
                Frame release=Artemis100PursuitVisual.sample(1,shot,7,right,full,0);
                check(close(first.stance(),shot==0?0f:.64f),"raise from ready");
                check(close(anchor.draw(),1)&&close(anchor.stance(),1),"full anchor");
                check(close(anchor.draw(),release.draw())&&close(anchor.pull(),release.pull()),"continuous anchor at launch");
                for(int i=0;i<=80;i++){
                    Frame frame=Artemis100PursuitVisual.sample(0,shot,8,right,full,i*.1f);
                    finite(frame,full,right);samples++;
                }
                for(int i=0;i<=Math.min(100,(interval-8)*10);i++){
                    Frame frame=Artemis100PursuitVisual.sample(1,shot,7,right,full,i*.1f);
                    finite(frame,full,right);samples++;
                }
                if(shot<count-1){
                    Frame ready=Artemis100PursuitVisual.sample(1,shot,7,right,full,interval-8);
                    Frame next=Artemis100PursuitVisual.sample(0,shot+1,8,right,full,0);
                    check(close(ready.stance(),next.stance()),"no stance reset between shots");
                    check(close(ready.draw(),0)&&close(ready.follow(),0),"resting tension");
                }else{
                    Frame end=Artemis100PursuitVisual.sample(1,shot,7,right,full,11);
                    check(close(end.stance(),0),"calm return after final shot");
                    check(Artemis100PursuitVisual.sample(1,shot,7,right,full,12)==null,"expired frame");
                }
            }
        }
        System.out.println("PURSUIT_POSE PASS "+samples+" finite sampled animation frames; mirrored 5/7 shot timelines, continuous draw/launch/ready, final recovery.");
    }
    private static void finite(Frame f,boolean full,boolean right){
        check(f!=null&&f.full()==full&&f.right()==right,"frame identity");
        for(float value:new float[]{f.draw(),f.release(),f.stance(),f.pull(),f.follow()})
            check(Float.isFinite(value)&&value>=0&&value<=1.001f,"bounded pose channels: "+value);
    }
}
