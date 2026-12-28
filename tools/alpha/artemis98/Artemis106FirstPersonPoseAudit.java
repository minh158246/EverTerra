import com.everterra.next.client.Artemis106FirstPersonPose;
import static com.everterra.next.client.Artemis106FirstPersonPose.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
/** Pure first-person geometry and real moving-nock pose tests. */
public final class Artemis106FirstPersonPoseAudit {
    private static final double F=650,CX=800,CY=450,H=Math.sqrt(.5);
    static double[] project(Vec3 p){return new double[]{CX+F*p.x/-p.z,CY-F*p.y/-p.z};}
    static void check(boolean ok,String s){if(!ok)throw new AssertionError(s);}
    static double smooth(double t){return t*t*(3-2*t);}
    public static void main(String[]args){
        int count=0;double error=0,slant=0,minTip=1e8,minDepth=1e8;
        for(boolean right:new boolean[]{false,true})for(int stage=0;stage<=20;stage++)for(int n=0;n<=40;n++){
            float w=n/40f,q=stage/20f;double sign=right?1:-1;
            for(int mode:new int[]{IDLE,NORMAL,NORMAL_RELEASE,Z,X,R}){
                float kick=mode==NORMAL_RELEASE?1-w:0,roll=mode==X?(float)-sign*80*w:0;
                var f=Artemis106FirstPersonPose.sample(mode,right,stage,q,kick,w,kick,true,38,10,roll);
                check(f.rotation().isFinite()&&Math.abs(f.rotation().lengthSquared()-1)<.0001,"unit item quaternion");
                check(f.grip().z<-.65&&f.nock().z<-.40&&f.supportHand().z<-.24,"positive perspective clearance");
                check(f.gripHand().distanceTo(f.grip())<.065,"native grip hand anchored");
                if(kick<.01&&w>.98)check(f.supportHand().distanceTo(f.nock())<.08,"draw hand holds exact nock");
                var a=new Vector3f((float)H,(float)-H,0).rotate(f.rotation());
                check(new Vec3(a.x,a.y,a.z).distanceTo(f.arrow())<.0001,"real shaft axis");
                var u=new Vector3f((float)H,(float)H,0).rotate(f.rotation());
                check(new Vec3(u.x,u.y,u.z).distanceTo(f.limb())<.0001,"real limb axis");
                double pull=5.7*smooth(q),r=f.scale()/16.,tip=3.72+.94*smooth(q);
                Vec3 trueNock=f.grip().add(f.arrow().scale((-.41-pull)*r));
                check(trueNock.distanceTo(f.nock())<.00001,"exact model string nock");
                if(mode==IDLE||mode==NORMAL||mode==NORMAL_RELEASE||mode==Z){
                    check(f.arrow().z<-.90&&Math.abs(f.arrow().x)<.4,"forward-facing <24 degree shaft");
                    Vec3 l=f.grip().add(f.arrow().scale((-.41-.28*pull)*r));
                    double[] top=project(l.add(f.limb().scale((11.1-.13*pull)*r))),bottom=project(l.subtract(f.limb().scale((11.1-.13*pull)*r)));
                    slant=Math.max(slant,Math.abs(top[0]-bottom[0]));
                    double[] t=project(f.grip().add(f.arrow().scale(tip*r))),back=project(f.nock());
                    double len=Math.hypot(t[0]-back[0],t[1]-back[1]);
                    double e=Math.abs((t[0]-back[0])*(back[1]-CY)-(back[0]-CX)*(t[1]-back[1]))/len;
                    error=Math.max(error,e);minTip=Math.min(minTip,Math.abs(t[0]-CX));
                    minDepth=Math.min(minDepth,-f.nock().z);
                    check(e<.001&&Math.abs(top[0]-bottom[0])<.001,"projection aim/upright");
                    check(Math.abs(t[0]-CX)>100,"arrow clear of reticle");
                }
                if(mode==X&&w>.98)check(Math.abs(f.limb().y)<.3,"only X horizontal roll");
                if(mode==R&&w>.98)check(f.arrow().y>.5&&f.arrow().z<-.70,"R looks up toward actual moon");
                if(mode==IDLE)check(!f.supportVisible(),"idle only holding hand");
                count++;
            }
            check(!Artemis106FirstPersonPose.sample(NORMAL,right,stage,q,0,w,0,false,0,0,0).supportVisible(),"shield/unrelated offhand preserved");
        }
        System.out.printf("ARTEMIS106_POSE PASS %d samples: forward shaft aim error %.6f px, upright slant %.6f px, nearest shaft tip %.1f px, nock near depth %.3f blocks.%n",count,error,slant,minTip,minDepth);
    }
}
