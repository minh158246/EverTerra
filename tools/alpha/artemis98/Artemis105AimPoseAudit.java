import com.everterra.next.client.Artemis105AimPose;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Pure perspective and model-axis audit; native capture verifies integration. */
public final class Artemis105AimPoseAudit {
    private static final double F=650,CX=800,CY=450,H=Math.sqrt(.5),S=.58/16.;
    private static double[] project(Vec3 p){return new double[]{CX+F*p.x/-p.z,CY-F*p.y/-p.z};}
    private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    private static double smooth(double q){q=Math.clamp(q,0,1);return q*q*(3-2*q);}
    public static void main(String[] args){
        double maxAim=0,maxSlant=0,minClear=1e6,minY=1e6,maxY=-1e6;
        int samples=0;
        for(boolean right:new boolean[]{false,true})for(int stage=0;stage<=20;stage++){
            // Test several fractional lift positions including faster Focus
            // stage selection and real native ticks moving independently.
            for(int i=0;i<=40;i++){
                double lift=i/40.;
                Vec3 grip=Artemis105AimPose.idleGrip(right).lerp(Artemis105AimPose.fullGrip(right),lift).add(0,0,-.025*(1-smooth(stage/20.))*lift);
                var a=Artemis105AimPose.aimed(grip,right,stage);
                double pull=5.7*smooth(stage/20.),tip=3.72+.94*smooth(stage/20.);
                Vec3 d=a.arrow(),u=a.limb();
                var v=new Vector3f((float)H,(float)-H,0).rotate(a.rotation());
                check(new Vec3(v.x,v.y,v.z).distanceTo(d)<.00001,"matrix maps actual modeled shaft axis");
                var v2=new Vector3f((float)H,(float)H,0).rotate(a.rotation());
                check(new Vec3(v2.x,v2.y,v2.z).distanceTo(u)<.00001,"matrix maps actual modeled limb axis");
                double[] n=project(grip.add(d.scale((-.41-pull)*S))),t=project(grip.add(d.scale(tip*S)));
                double len=Math.hypot(t[0]-n[0],t[1]-n[1]);
                double line=Math.abs((t[0]-n[0])*(n[1]-CY)-(n[0]-CX)*(t[1]-n[1]))/len;
                Vec3 l=grip.add(d.scale((-.41-.28*pull)*S));
                double[] top=project(l.add(u.scale((11.1-.13*pull)*S))),bottom=project(l.subtract(u.scale((11.1-.13*pull)*S)));
                maxAim=Math.max(maxAim,line);maxSlant=Math.max(maxSlant,Math.abs(top[0]-bottom[0]));
                minClear=Math.min(minClear,Math.abs(t[0]-CX));
                minY=Math.min(minY,Math.min(top[1],bottom[1]));maxY=Math.max(maxY,Math.max(top[1],bottom[1]));
                check(line<.001,"shaft projected through optical center: "+line);
                check(Math.abs(top[0]-bottom[0])<.001,"upright tips");
                check(Math.abs(t[0]-CX)>100,"arrow tip outside reticle");
                samples++;
            }
        }
        System.out.printf("ARTEMIS105_AIM PASS %d samples: shaft error %.6f px, tip slant %.6f px, nearest shaft tip %.1f px from reticle, primary tip y %.1f..%.1f.%n",samples,maxAim,maxSlant,minClear,minY,maxY);
    }
}
