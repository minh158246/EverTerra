package bell;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static bell.Art.*;

/** Arena-relative block units. One time base for the visible skin and server contacts. */
public final class Orbit {
    static final int LINKS=81;
    static final int SHOULDERS=9, HIPS=45;
    static final double LINK=1.59;
    record Leg(Vec3 root,Vec3 elbow,Vec3 wrist,Vec3 palm,Vec3 forward,Vec3 outward,double size,double grasp){}
    final Leg[] legs=new Leg[4];
    final Vec3[] spine=new Vec3[LINKS+1];
    final Art art; final int stage;
    final double tick,time,yaw,left,right,day,angle,d,aim;
    final Vec3 focus;
    static Vec3 at(double a,double r,double y){return new Vec3(sin(a)*r,y,cos(a)*r);}
    static double smooth(double f){f=clamp(f,0.,1.);return f*f*(3-2*f);}
    static double pulse(double v,double u){return smooth(1-abs(v)/u);}
    static double gate(double t,double a,double b,double ease){return smooth((t-a)/ease)*smooth((b-t)/ease);}
    static double turn(double a){return atan2(sin(a),cos(a));}
    static double width(int i){
        // The skull is 4.65 blocks across. Start just inside the rear cheek
        // plates, carry volume to the forelegs and taper past the ribcage.
        double neck=.49*(1-smooth(i/16.));
        return .09+1.82*pow(1-i/(LINKS+.5),.79)+neck+.12*pulse(i-SHOULDERS,5)+.17*pulse(i-HIPS,10);
    }
    static double eye(int state,boolean left){return state==1||state==2&&left?1:0;}
    static double after(Art m,double t,int stage){
        if(m==PhaseTransition&&stage==2)return 1;
        if(m==EternalNightCollapse&&t>96)return 1;
        return m.eyes;
    }
    Orbit(Art m,double t,double clock,int phase,int old,Vec3 target){
        this(m,t,clock,phase,old,target,null);
    }
    Orbit(Art m,double t,double clock,int phase,int old,Vec3 target,Orbit prior){
        art=m;stage=phase;time=clock;tick=t;d=t-m.hit;focus=target;aim=atan2(target.x,target.z);
        int next=(int)after(m,t,phase);
        double blend=smooth((t-3)/32);
        if(m==EternalNightCollapse&&t>96){blend=smooth((t-96)/18);old=0;}
        left=(prior==null?eye(old,true):prior.left)*(1-blend)+eye(next,true)*blend;
        right=(prior==null?eye(old,false):prior.right)*(1-blend)+eye(next,false)*blend;
        day=(left+right)*.5;
        // Integral of a smooth speed envelope, returning smoothly to the base
        // orbit at each cast boundary without reversing the head on recovery.
        angle=.017*clock+.19*sin(clock*.021);
        double swing=m==ScarletSerpentSweep?gate(t,0,m.end,28):0;
        double rear=m==PhaseTransition?gate(t,0,m.end,31):0;
        double rise=m==DeathCollapse?-6*smooth(t/70):m==WakeUpFromMountZhong?-6*(1-smooth(t/47)):
                m==EternalNightCollapse?10*gate(t,0,m.end,40):m==HeavenSplittingWind?8*gate(t,0,m.end,31):0;
        double coil=gate(t,0,m.end,30);
        double radius=19+2*sin(time*.036)-7*rear+4*swing;
        double y=8.2+2*sin(time*.054)+rise+18*rear;
        if(m==TorchBreath)y-=2.2*coil;
        // Each recovery exposes the jaw to melee. Keep the head off the floor.
        if(m.skill())y+=(4.5-y)*gate(t,m.end-33,m.end,13);
        y=max(3.1,y+(3.15-y)*swing);
        spine[0]=at(angle,radius,y);
        double trace=prior==null?0:1-smooth(t/(m==DeathCollapse?34.:26.));
        if(prior!=null)spine[0]=spine[0].lerp(prior.spine[0],trace);
        double toward=angle+PI+.21*sin(time*.039);
        var v=target.subtract(spine[0]);
        // A player passing behind the head must never flip the neck by 180 degrees.
        double relative=atan2(v.x,v.z)-toward;
        double look=toward+atan2(sin(relative),max(.42,cos(relative)))*coil*(m==TorchBreath?.97:.52)*smooth(v.horizontalDistance()/8);
        yaw=prior==null?look:look+turn(prior.yaw-look)*trace;
        for(int i=1;i<=LINKS;i++){
            // A wider coil leaves the muzzle an opening, even with the longer tail.
            double lag=i*1.18,delayed=clock-lag,s=angle-i*.061;
            double loop=phase==3?.65+.2*sin(delayed*.019):0;
            if(m==PhaseTransition)loop=phase==3?loop*smooth(t/25):0;
            double drop=rear*-.65+.26*cos(delayed*.060-i*.12)+loop*sin(i*.18+delayed*.038);
            double axis=s-PI/2+.19*sin(delayed*.052-.14*i)+.055*sin(delayed*.028-i*.07);
            double throat=smooth((i-1)/8.);
            axis+=turn(yaw+PI-axis)*(1-throat)*.94;
            if(m==ScarletSerpentSweep)drop*=1-swing;
            if(prior!=null){
                var direction=prior.spine[i].subtract(prior.spine[i-1]);
                axis+=turn(atan2(direction.x,direction.z)-axis)*trace;
                drop+=(atan2(direction.y,direction.horizontalDistance())-drop)*trace;
            }
            var unit=at(axis,cos(drop),sin(drop));
            // Bend away from stone before a crest can intersect the floor.
            double ground=width(i)+.14;
            double yy=max(unit.y,(ground-spine[i-1].y)/LINK);
            yy=clamp(yy,-.995,.995);
            spine[i]=spine[i-1].add(at(axis,LINK*sqrt(1-yy*yy),yy*LINK));
        }
        for(int i=0;i<legs.length;i++)legs[i]=bend(i);
    }
    // Joint angles inherit their local frame from the moving spine. Fold outwards
    // before reaching the floor, preserving the upper and lower bone lengths.
    Leg bend(int n){
        boolean front=n<2;
        int i=front?SHOULDERS:HIPS,sign=n%2==0?-1:1;
        Vec3 forward=spine[i-1].subtract(spine[i+1]).multiply(1,0,1).normalize();
        Vec3 out=new Vec3(forward.z*sign,0,-forward.x*sign);
        double scale=front?1:.84;
        Vec3 root=spine[i].add(out.scale(width(i)*.59)).add(0,-.24*scale,0);
        double phase=time*.074-i*.103+sign*.68;
        double grasp=art.skill()?gate(tick,art.hit-27,art.hit+23,18):0;
        double extension=front?grasp:.22*grasp;
        double clearance=clamp((root.y-1.25)/(4.67*scale),0.,1.);
        double lift=.62+.075*sin(phase)-.26*extension;
        double swing=(front?-1:1)*(.83+.17*cos(phase))+.63*extension;
        Vec3 elbow=root.add(segment(out,forward,swing,lift*clearance,2.28*scale));
        double reach=(front?1:-1)*(.78+.15*sin(phase-.71)+.41*extension);
        Vec3 wrist=elbow.add(segment(out,forward,reach,(1.08-.48*extension+.09*cos(phase))*clearance,2.33*scale));
        Vec3 hand=forward.scale(front?1:-.72).add(out.scale(.38+.32*extension)).normalize();
        Vec3 palm=wrist.add(hand.scale(.68*scale)).add(0,-.32*scale*clearance,0);
        return new Leg(root,elbow,wrist,palm,hand,out,scale,extension);
    }
    static Vec3 segment(Vec3 side,Vec3 front,double swing,double dip,double length){
        return side.scale(cos(swing)*cos(dip)).add(front.scale(sin(swing)*cos(dip))).add(0,-sin(dip),0).scale(length);
    }
    Vec3 mark(int i){
        return switch(art){
            case DaybreakGaze->i==0?focus:focus.add(at(aim+i*PI/3,10,0));
            case RedRainNorthernWilderness->i==0?focus:at(i*2.4+aim,9+i%4*6,0);
            case SummerBreath->at(i*TAU/6+aim,18,0);
            case TorchOfNineDarknesses->at(i*1.37,17-1.65*i,0);
            default->Vec3.ZERO;
        };
    }
    double wave(int i){
        return switch(art){
            case NightfallNineDarknesses->(d-i*5)*(.93-i*.027);
            case WinterBreath->(d-i*21)*1.08;
            case EclipseJudgment->i==0?d*.84:39-(d-26)*.86;
            case TorchOfNineDarknesses->(d-104)*1.19;
            default->d*1.17;
        };
    }
    double gap(){return tick*.017+aim;}
    boolean clear(Vec3 q){
        double a=atan2(q.x,q.z);
        if(art==EternalNightCollapse)return abs(q.horizontalDistance()-safeRing())<=4;
        if(art==PrimordialDaybreak)return cos(4*(a-gap()))>.42&&q.horizontalDistance()>4;
        return false;
    }
    double safeRing(){return 19+6*sin(tick*.036);}
    // 0 is safe, 1 is a warning pass, 2 is the heavy impact.
    int hit(Vec3 p,boolean sheltered){
        double r=p.horizontalDistance(),a=atan2(p.x,p.z);
        if(r>43||abs(p.y)>21)return 0;
        switch(art){
            case DaybreakGaze:
                if(!sheltered&&d>=0&&d<=8)for(int i=0;i<7;i++)if(p.subtract(mark(i)).horizontalDistance()<4)return 2;
                break;
            case NightfallNineDarknesses:
                if(p.y<1.06)for(int i=0;i<9;i++)if(wave(i)>=0&&abs(r-wave(i))<.92&&wave(i)<41)return 1;
                if(d>58&&d<65&&r<8)return 2;break;
            case ScarletSerpentSweep:
                if(d>=0&&d<56&&r>=12)for(int i=0;i<=LINKS;i++)if(spine[i].distanceTo(p.add(0,.94,0))<width(i)+.36)return 2;
                if(d>=0&&d<56&&r>=12)for(var leg:legs)if(leg.palm.distanceTo(p.add(0,.94,0))<leg.size*1.44)return 2;
                if(d>38&&d<68&&p.y<.8&&abs(r-13-(d-38)*1.1)<1.4)return 1;
                break;
            case TorchBreath:
                Vec3 ray=p.subtract(spine[0]);
                ray=ray.subtract(at(yaw,5,0));
                if(!sheltered&&d>=0&&d<47&&abs(turn(atan2(ray.x,ray.z)-yaw))<.37&&ray.horizontalDistance()<min(45,2*d+1))return 2;
                break;
            case WinterBreath:
                for(int i=0;i<3;i++)if(wave(i)>0&&abs(r-wave(i))<1.42&&p.y<2.6&&sin(a*8+i*3)>.03)return 1;break;
            case SummerBreath:
                if(d>=0&&d<41)for(int i=0;i<6;i++)if(p.subtract(mark(i)).horizontalDistance()<7)return 1;
                if(d>32&&abs(r-(d-32)*1.5)<1.5&&p.y<1)return 2;break;
            case HeavenSplittingWind:return !sheltered&&d>=58&&d<65?2:0;
            case RedRainNorthernWilderness:
                for(int i=0;i<13;i++)if(d>=i*4&&d<i*4+7&&p.subtract(mark(i)).horizontalDistance()<4.7)return 1;
                if(d>59&&d<67&&r<13)return 2;break;
            case EclipseJudgment:
                if(d>=0&&d<72&&abs(r-wave(sin(a-gap())>0?0:1))<2.6)return 1;
                if(d>=73&&d<79&&r<10)return 2;break;
            case TorchOfNineDarknesses:
                for(int i=0;i<9;i++)if(d>=i*13&&d<i*13+8&&p.subtract(mark(i)).horizontalDistance()<5.5)return 2;
                if(d>104&&abs(r-wave(0))<1.6&&p.y<1)return 1;break;
            case PrimordialDaybreak:case EternalNightCollapse:
                return d>=0&&d<=5&&!clear(p)?2:0;
            default:break;
        }
        return 0;
    }
}
