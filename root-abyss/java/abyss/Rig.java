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
    public Rig(double t,double age,double angle,int phase,Move m,Vec3 aim){
        this.t=t;this.age=age;this.angle=angle;this.phase=phase;move=m;this.aim=aim;
        double u=age-m.wind;
        double fold=phase==1?0:phase==2?.32:1;
        if(m==Move.CHANGE)fold=(phase==2?0:.32)+(phase==2?.32:.68)*ease(age/54);
        if(m==Move.SPIRAL)fold+=(1-fold)*pulse(u,26,68,56);
        spread=fold*(m==Move.DEATH?1-ease(age/66):1);
        lift=m==Move.DESCENT?17*ease(age/36)*(1-ease((age-44)/20)):
            m==Move.SPIRAL?7*pulse(u,24,70,58):
            m==Move.LAST?10*pulse(u,-10,120,56):
            m==Move.CHANGE&&phase==3?10*ease(age/55):
            phase==3?8*max(0,sin(t*.031))*(m==Move.STAGGER||m==Move.DEATH?0:1):0;
        flex=sin(t*(lift>2?.24:.052))*(.055+spread*.31);
        jaw=m==Move.BREATH||m==Move.LAST?ease(age/24)*(1-ease((u-m.active+16)/16)):
                m==Move.INTRO?pulse(age,161,30,35):m==Move.BITE||m==Move.BREAK||m==Move.SLAM?
                pulse(u,-7,30,8):.07+.06*sin(t*.11);
        Vec3 last=null;
        for(int i=0;i<COUNT;i++){
            double f=i/(COUNT-1.),s=i*(2.45+spread*.92);
            double a=angle-s/(11.7+spread*2.5)+.048*sin(t*.068-i*.73);
            double radius=11.9+spread*2+(.6+f)*sin(a*2.3+t*.022-i*.27);
            if(m==Move.COIL)radius+=6-10*ease((u-i*1.2)/72);
            if(m==Move.SWEEP)radius+=6*pulse(u,5,20,17)*f*f;
            double y=1.20+(1-f)*1.15+1.75*exp(-i*.84)+.37*sin(a*3-t*.08)+lift*(1-.66*f);
            if(m==Move.INTRO)y-=8*(1-ease((age-40-i*3)/68));
            if(m==Move.EMERGE)y-=9*pulse(u-i*1.45,-14,32,16);
            if(m==Move.STAGGER)y-=1.43*exp(-i*.4);
            if(m==Move.DEATH)y-=1.4*ease((age-i*3)/32)+10*ease((age-78-i)/45);
            Vec3 p=new Vec3(radius*sin(a),y,radius*cos(a));
            double attack=switch(m){
                case BITE,BREAK,SLAM -> pulse(u,2,19,22);
                case EMERGE -> pulse(u,0,30,26);
                case DESCENT -> pulse(u,0,41,39);
                default -> 0;
            };
            double amount=attack*pow(max(0,1-i/6.),1.5);
            p=p.lerp(new Vec3(aim.x,m==Move.DESCENT&&u<0?y:2.35,aim.z),amount);
            if(last!=null){
                var delta=p.subtract(last);double len=delta.length();
                if(len>.001)p=last.add(delta.scale(clamp(len,1.75,2.74+spread*.65)/len));
            }
            Vec3 forward=last==null?new Vec3(cos(a),-.11,-sin(a)):last.subtract(p).normalize();
            if(i<=2&&m!=Move.INTRO&&m!=Move.DEATH){
                Vec3 look=aim.subtract(p);
                if(look.horizontalDistanceSqr()>1)
                    forward=forward.lerp(new Vec3(look.x,clamp(look.y,-3.,2.),look.z).normalize(),i==0?.93:i==1?.54:.21);
            }
            body[i]=new Link(p,atan2(forward.x,forward.z),clamp(atan2(forward.y,forward.horizontalDistance()),-.66,.66));
            last=p;
        }
    }
    public Vec3 hit(int index){
        if(index<COUNT)return body[index].p();
        if(index==16)return body[0].point(0,-.46,2.55);
        if(index==17)return body[3].point(0,-1.18,0);
        return body[3].point((index==18?-1:1)*(2.4+spread*3),1.5+flex,-1.5);
    }
}
