package abyss;

import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;

/** Positions relative to the center of the floor. Local +Z points down the snout. */
public final class Rig {
    public enum Move {
        INTRO(185,15), REST(30,5), BITE(38,24), BREATH(36,46), FLOOD(42,90), SPIRAL(48,82),
        EMERGE(46,28), MALICE(49,35), COLLAPSE(52,84), BLOOD(96,22), COIL(48,92),
        DESCENT(64,60), LAST(156,56), STAGGER(72,6), CHANGE(62,8), DEATH(108,32),
        SWEEP(36,23), SLAM(34,22), BREAK(48,24);
        public final int wind,active;
        Move(int wind,int active){this.wind=wind;this.active=active;}
        public int duration(){return wind+active;}
    }
    public record Link(Vec3 p,double yaw,double pitch){
        public Vec3 point(double x,double y,double z){
            double f=z*cos(pitch)-y*sin(pitch);
            return p.add(x*cos(yaw)+f*sin(yaw),y*cos(pitch)+z*sin(pitch),f*cos(yaw)-x*sin(yaw));
        }
    }
    public static double ease(double n){n=clamp(n,0.,1.);return n*n*(3-2*n);}
    public static double pulse(double t,double peak,double in,double out){
        return ease(1-(t<peak?(peak-t)/in:(t-peak)/out));
    }
    public static final int COUNT=16;
    public final Link[] body=new Link[COUNT];
    public final double t,age,angle,spread,lift,flex,jaw;
    public final int phase;
    public final Move move;
    public final Vec3 aim;
    // Bounded direction, not an Euler lerp. All link orientations use the solved chain.
    public static double wrap(double a){return atan2(sin(a),cos(a));}
    static Vec3 direction(double yaw,double pitch){return new Vec3(sin(yaw)*cos(pitch),sin(pitch),cos(yaw)*cos(pitch));}
    static double yaw(Vec3 v){return atan2(v.x,v.z);}
    static double pitch(Vec3 v){return atan2(v.y,v.horizontalDistance());}
    static Vec3 limit(Vec3 prior,Vec3 desired,double yawLimit,double pitchLimit){
        double a=yaw(prior),b=pitch(prior);
        double confidence=ease(desired.length()/.9);
        double horizontal=sin(wrap(yaw(desired)-a))*confidence;
        return direction(a+yawLimit*tanh(horizontal/yawLimit),
            clamp(b+pitchLimit*tanh((pitch(desired)-b)*confidence/pitchLimit),-.66,.66));
    }
    public static double window(double age,double duration,double in,double out){
        return ease(age/in)*ease((duration-age)/out);
    }
    public Rig(double t,double age,double angle,int phase,Move m,Vec3 aim){
        this.t=t;this.age=age;this.angle=angle;this.phase=phase;move=m;this.aim=aim;
        double u=age-m.wind, duration=m.duration();
        double action=window(age,duration,14,17);
        double fold=phase==1?0:phase==2?.32:1;
        if(m==Move.CHANGE)fold=(phase==2?0:.32)+(phase==2?.32:.68)*ease(age/54);
        if(m==Move.SPIRAL)fold+=(1-fold)*pulse(u,26,68,56)*action;
        spread=fold*(m==Move.DEATH?1-ease(age/66):1);
        double glide=(phase==3?8*pow(.5+.5*sin(t*.031),2):0);
        if(m==Move.CHANGE&&phase==3)glide*=ease(age/55);
        if(m==Move.STAGGER)glide*=1-action;
        if(m==Move.BREATH)glide*=1-.92*action;
        if(m==Move.DEATH)glide*=1-ease(age/35);
        double ascend=switch(m){
            case DESCENT -> 17*ease(age/36)*(1-ease((age-44)/20))*action;
            case SPIRAL -> 7*pulse(u,24,70,58)*action;
            case LAST -> 10*pulse(u,-10,120,56)*action;
            default -> 0;
        };
        lift=glide*(1-clamp(ascend/15,0.,1.))+ascend;
        double flight=ease(lift/4);
        flex=(sin(t*.052)*(.055+spread*.08))*(1-flight)+sin(t*.16)*(.10+spread*.21)*flight;
        double idleJaw=.07+.045*sin(t*.11);
        double open=m==Move.BREATH||m==Move.LAST?ease(age/24)*ease((duration-age)/16):
                m==Move.INTRO?pulse(age,161,30,35):m==Move.BITE||m==Move.BREAK||m==Move.SLAM?
                pulse(u,-7,30,8)*action:0;
        jaw=idleJaw+(1-idleJaw)*open;
        Vec3[] point=new Vec3[COUNT],base=new Vec3[COUNT],curve=new Vec3[COUNT];Vec3[] tangent=new Vec3[COUNT-1];
        for(int i=0;i<COUNT;i++){
            double f=i/(COUNT-1.),s=i*(2.45+spread*.92);
            double a=angle-s/(11.7+spread*2.5)+.048*sin(t*.068-i*.73);
            double radius=11.9+spread*2+(.6+f)*sin(a*2.3+t*.022-i*.27);
            if(m==Move.COIL)radius+=(6-10*ease((u-i*1.2)/72))*action;
            if(m==Move.SWEEP)radius+=6*pulse(u,5,20,17)*f*f*action;
            double y=1.20+(1-f)*1.15+1.75*exp(-i*.84)+.37*sin(a*3-t*.08)+lift*(1-.66*f);
            if(m==Move.INTRO)y-=8*(1-ease((age-40-i*3)/68));
            if(m==Move.EMERGE)y-=9*pulse(u-i*1.45,-14,32,16)*action;
            if(m==Move.STAGGER)y-=1.43*exp(-i*.4)*action;
            if(m==Move.DEATH)y-=1.4*ease((age-i*3)/32)+10*ease((age-78-i)/45);
            base[i]=new Vec3(radius*sin(a),y,radius*cos(a));
        }
        double attack=switch(m){
            case BITE,BREAK,SLAM -> pulse(u,2,19,22);
            case EMERGE -> pulse(u,0,30,26);
            case DESCENT -> pulse(u,0,41,39);
            default -> 0;
        };
        double goalY=m==Move.DESCENT?base[0].y+(2.35-base[0].y)*ease((u+28)/28):2.35;
        Vec3 offset=new Vec3(aim.x,goalY,aim.z).subtract(base[0]);
        offset=offset.scale(min(1,10.5/max(.001,offset.length()))*attack*action);
        // One continuous deformation field. The head's motion is propagated
        // down the entire neck, rather than moving each segment toward one point.
        for(int i=0;i<COUNT;i++)curve[i]=base[i].add(offset.scale(1-ease(i/12.0)));
        point[0]=curve[0];
        for(int i=1;i<COUNT;i++){
            Vec3 reference=base[i-1].subtract(base[i]);
            Vec3 desired=curve[i-1].subtract(curve[i]);
            double length=desired.length();
            // Local reference is the undeformed curve, not accumulated previous
            // solver error. This prevents a long tail from whipping through 180.
            Vec3 d=limit(reference,desired,.63,.35);
            tangent[i-1]=d;
            point[i]=point[i-1].subtract(d.scale(clamp(length,2.12,2.78+spread*.58)));
        }
        for(int i=0;i<COUNT;i++){
            Vec3 forward=i==0?tangent[0]:i==COUNT-1?tangent[i-1]:
                    tangent[i-1].add(tangent[i]).normalize();
            double a=yaw(forward),b=pitch(forward);
            if(i<=2&&m!=Move.INTRO&&m!=Move.DEATH){
                Vec3 look=aim.subtract(point[i]);
                if(look.horizontalDistanceSqr()>.16){
                    // The sine of the relative angle stays continuous at +/- pi.
                    // An opposite target cannot cancel the neck vector or flip it.
                    double gain=(i==0?.29:i==1?.13:.045)*(m==Move.BREATH||m==Move.LAST?1:.60);
                    double distance=ease((look.horizontalDistance()-.4)/3);
                    a+=gain*sin(wrap(yaw(look)-a))*distance*action;
                    b+=.16*sin(pitch(look)-b)*distance*action;
                    if(m==Move.BREATH&&i==0)b+=.18*sin(atan2(aim.y+1-point[i].y,max(6,look.horizontalDistance()))-b)*action;
                }
            }
            body[i]=new Link(point[i],a,clamp(b,-.66,.66));
        }
    }
    public Vec3 hit(int index){
        if(index<COUNT)return body[index].p();
        if(index==16)return body[0].point(0,-.46,2.55);
        if(index==17)return body[3].point(0,-1.18,0);
        return body[3].point((index==18?-1:1)*(2.4+spread*3),1.5+flex,-1.5);
    }
}
