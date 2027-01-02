package wolf;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static wolf.Move.*;

/** Local coordinates in blocks, +Z faces the prey. Evaluated by collision and renderer. */
public final class Motion {
    public final Move move;
    public final double t,clock,yaw,gait,speed,size,reach,drop,open,roar,coil,leap,fall,direction;
    public final int phase;
    final Vec3 head,hip,shoulder,jaw;
    private final Motion blendFrom;private final double blendWeight;
    public static double unit(double t){return max(0,min(1,t));}
    public static double ease(double t){t=unit(t);return t*t*(3-2*t);}
    static double pulse(double t,double width){return ease(1-abs(t)/width);}
    public Motion(Move m,double t,int phase,double yaw,double gait,double speed,double clock){
        this(m,t,phase,yaw,gait,speed,clock,1.);
    }
    public Motion(Move m,double t,int phase,double yaw,double gait,double speed,double clock,double direction){
        this.move=m;this.t=t;this.phase=phase;this.yaw=yaw;this.gait=gait;this.speed=max(0,speed);this.clock=clock;this.direction=clamp(direction,-1,1);blendFrom=null;blendWeight=1;
        size=phase<3?1:1+.4*(m==UNBIND?ease((t-54)/49):1);
        fall=m==FALL?ease((t-7)/72):0;
        double dt=t-m.nextImpact(t);
        leap=m==CALAMITY_POUNCE?sin(PI*unit((t-m.wind)/(m.hit-m.wind))):0;
        double actionGate=m==PROWL||m==FALL?1:ease(t/5.)*ease((m.end-t)/5.);
        double pull=max(pulse(t-41,11),max(pulse(t-64,11),pulse(t-87,11)));
        double rake=max(pulse(t-32,8),max(pulse(t-51,8),pulse(t-70,8)));
        double verdict=max(pulse(t-56,13),max(pulse(t-81,13),pulse(t-106,13)));
        coil=actionGate*(m==CALAMITY_POUNCE?pulse(t-16,13):m.breakFree()?pulse(t-m.hit+21,25):m==STAGGER?sin(PI*unit(t/26)):m==FETTERSTORM?.48*pull:m==RAVENOUS_TRENCH?.52*rake:
            m==ECLIPSE_HUNGER?.35*pulse(t-31,20):m==DEVOUR_THE_NINE_REALMS?.45*pulse(t-153,15):m.jaw()?pulse(dt+10,9):0);
        roar=actionGate*(m==RAGNAROK_END_OF_THE_GODS?max(pulse(t-43,18),pulse(t-192,23)):m.breakFree()?pulse(t-m.hit-4,22):m==HOWL_OF_FIMBULWINTER?pulse(dt-3,26):
            m==FETTERSTORM?.34*pulse(t-23,16)+.26*pull:m==RAVENOUS_TRENCH?.24*rake:
            m==ECLIPSE_HUNGER?.72*verdict:m==DEVOUR_THE_NINE_REALMS?max(.55*pulse(t-42,22),.91*pulse(t-161,19)):
            m==FALL?pulse(t-34,19):0);
        reach=actionGate*(m==RAGNAROK_END_OF_THE_GODS?.62*pulse(t-16,16)+.4*pulse(t-256,27):m.jaw()?ease((dt+13)/10)*(1-ease((dt-2)/12)):m==RIVER_OF_VAN?ease((t-8)/19)*(1-ease((t-56)/26)):m==RAVENOUS_TRENCH?.27*rake:m==FETTERSTORM?.18*pull:0);
        double rest=.055+.035*sin(clock*.15);
        open=m.jaw()?max(rest,ease((dt+14)/9)*(1-ease((dt+4)/5))*actionGate):max(roar,m==RIVER_OF_VAN?reach*.6:rest);
        double land=m==CALAMITY_POUNCE?pulse(t-53,7):m==EARTHSHATTER_RAMPAGE?pulse(dt,5):m==RENDING_CLAWS?pulse(t-61,6):m==RAVENOUS_TRENCH?.78*max(pulse(t-38,5),max(pulse(t-57,5),pulse(t-76,5))):0;
        double moving=m==CALAMITY_POUNCE?0:ease(speed/.34),gallop=ease((speed-.80)/.65);
        double shoulderBob=sin(gait*PI*4)*moving*(.18+.13*gallop)+.10*sin(clock*.091);
        double hipBob=sin(gait*PI*4-.8-gallop*.45)*moving*(.12+.13*gallop)+.075*sin(clock*.091-.8);
        double sway=.18*sin(gait*PI*2)*moving;
        drop=1.9*coil+1.8*land+1.65*reach+fall*5.9;
        // The leap is staged as an athletic quadruped: pitch up during
        // push-off, tuck in mid-air, pitch down and reach with the forelegs
        // before compressing the chest at first contact.
        double launch=pounceLaunch(),tuck=pounceTuck(),touch=pounceReach(),rear=pounceRearDelay();
        shoulder=new Vec3(sway,7.1-drop+shoulderBob+.94*launch-.76*touch+.20*tuck,3.9+leap*.43+.38*touch);
        hip=new Vec3(-sway*.69,6.55-1.9*coil-.55*land-4.6*fall+hipBob-.40*launch+.45*touch-.38*rear,-4.75-.27*leap);
        // Head counter-moves against the shoulders in a gallop through the neck.
        double muzzle=9.7-drop-5.8*reach+2.1*roar-2.4*fall+shoulderBob*.55+.64*launch-.68*touch-.18*tuck;
        head=new Vec3(sway*.44+.12*sin(clock*.16),max(1.95+2.4*open,muzzle),7.8+reach*1.25-roar*1.5+leap*.36+.62*touch-.25*tuck);
        jaw=head.add(0,-.7+.9*roar,3.1);
    }
    /** A short shared transition keeps interrupted actions from snapping to
     * idle in a single frame. The new move's timeline and impacts are unchanged. */
    private Motion(Motion target,Motion previous,double weight){
        move=target.move;phase=target.phase;t=target.t;clock=target.clock;yaw=target.yaw;
        gait=target.gait;speed=target.speed;size=target.size;direction=target.direction;
        blendFrom=previous;blendWeight=unit(weight);
        reach=mix(previous.reach,target.reach,blendWeight);drop=mix(previous.drop,target.drop,blendWeight);
        open=mix(previous.open,target.open,blendWeight);roar=mix(previous.roar,target.roar,blendWeight);
        coil=mix(previous.coil,target.coil,blendWeight);leap=mix(previous.leap,target.leap,blendWeight);
        fall=mix(previous.fall,target.fall,blendWeight);
        head=previous.head.lerp(target.head,blendWeight);hip=previous.hip.lerp(target.hip,blendWeight);
        shoulder=previous.shoulder.lerp(target.shoulder,blendWeight);jaw=previous.jaw.lerp(target.jaw,blendWeight);
    }
    private static double mix(double a,double b,double t){return a+(b-a)*t;}
    Motion transition(Motion previous,double age){
        return previous==null||previous.move==move||age>=5?this:new Motion(this,previous,ease(age/5.));
    }
    public Vec3 paw(int i){
        int side=(i%2==0?-1:1);boolean front=i<2;
        double run=ease((speed-.80)/.65);
        double stance=stanceFraction();
        double u=legCycle(i),flight=unit((u-stance)/(1-stance));
        double moving=ease(speed/.28),stride=8*stance*moving;
        // World-space planted velocity is matched by the cubic swing at
        // lift-off and touchdown. Foot height has zero velocity at both ends.
        double f=flight, f2=f*f, f3=f2*f, slope=-(1-stance)/stance;
        double arc=(-.5)*(2*f3-3*f2+1)+slope*(f3-2*f2+f)+.5*(-2*f3+3*f2)+slope*(f3-f2);
        double swing=u<stance?(.5-u/stance):arc;
        double x=side*(front?2.30:2.05),z=(front?4.91:-5.26)+swing*stride*direction;
        double y=.48+16*f2*(1-f)*(1-f)*moving*(.78+.88*run);
        if(move==CALAMITY_POUNCE){
            // The air trajectory has its own animation: ground-distance
            // gait must never keep running the legs during a ballistic leap.
            x=side*(front?2.30:2.05);z=front?4.91:-5.26;y=.48;
            double launch=pounceLaunch(),tuck=pounceTuck(),touch=pounceReach(),rear=pounceRearDelay();
            double preload=(1-ease((t-move.wind)/3.))*pulse(t-15,10);
            // Front feet release first; rear feet extend backwards on the
            // push, then tuck forward underneath the belly during flight.
            if(front){
                z+=.27*preload-.72*launch-1.22*tuck+2.06*touch;
                y+=1.35*launch+2.22*tuck;
            }else{
                z+=.70*preload-2.12*launch+1.62*tuck-.69*touch+.35*rear;
                y+=.28*launch+2.34*tuck+.87*rear;
            }
        }
        if(front&&move==RENDING_CLAWS){
            double d=t-(i==0?21:41);
            double cut=pulse(d,10),slam=pulse(t-61,8);
            z+=cut*5+slam*3.6;
            y+=pulse(d+6,7)*3.3+cut*.45+pulse(t-56,5)*4.4;
            x+=side*cut*clamp(-d*1.24,-4.4,4.4);
        }
        if(front&&move==RAVENOUS_TRENCH){
            // Left rake, right rake, then a double digging strike; the
            // fixed-length analytic IK remains the only leg solver.
            double one=pulse(t-(i==0?38:57),10),two=pulse(t-76,9);
            y+=2.2*pulse(t-(i==0?31:50),7)+1.8*pulse(t-69,7);
            z+=3.5*one+2.7*two;x+=side*(.92*one+.52*two);
        }
        var proposed=new Vec3(x,y,z);
        if(blendFrom!=null)proposed=blendFrom.paw(i).lerp(proposed,blendWeight);
        return limitPaw(i,proposed);
    }
    // Flight stages use the same normalized timeline as server displacement.
    double pounceFraction(){return move==CALAMITY_POUNCE?unit((t-move.wind)/(move.hit-move.wind)):0;}
    double pounceLaunch(){if(move!=CALAMITY_POUNCE)return 0;double f=pounceFraction();return ease(f/.10)*(1-ease((f-.16)/.24));}
    double pounceTuck(){if(move!=CALAMITY_POUNCE)return 0;double f=pounceFraction();return ease((f-.10)/.25)*(1-ease((f-.57)/.30));}
    double pounceReach(){if(move!=CALAMITY_POUNCE)return 0;double f=pounceFraction();return ease((f-.57)/.36)*(1-ease((t-move.hit)/7.));}
    double pounceRearDelay(){if(move!=CALAMITY_POUNCE)return 0;return ease((pounceFraction()-.70)/.27)*(1-ease((t-move.hit)/5.));}
    // Horizontal easing at the beginning and end of a leap, with almost
    // constant flight speed in the middle and exact endpoint at contact.
    static double pounceTravel(double fraction){
        double f=unit(fraction),a=.16;
        if(f<a)return f*f/(2*a*(1-a));
        if(f>1-a)return 1-(1-f)*(1-f)/(2*a*(1-a));
        return (f-a*.5)/(1-a);
    }
    // Slow four-beat walk -> diagonal trot -> offset gallop, blended by
    // actual ground speed. The gait phase remains distance-driven.
    private double stanceFraction(){
        double trot=ease((speed-.24)/.40),run=ease((speed-.80)/.65);
        return .72-(.72-.60)*trot-(.60-.43)*run;
    }
    double legCycle(int i){
        double trot=ease((speed-.24)/.40),run=ease((speed-.80)/.65);
        double walk=switch(i){case 0->0.;case 1->.50;case 2->.25;default->.75;};
        double diagonal=switch(i){case 0->0.;case 1->.50;case 2->.50;default->1.;};
        double gallop=switch(i){case 0->.46;case 1->.60;case 2->1.;default->1.14;};
        double offset=walk+(diagonal-walk)*trot+(gallop-diagonal)*run;
        double u=gait+offset;return u-floor(u);
    }
    double pawPitch(int i){
        double stance=stanceFraction(),flight=unit((legCycle(i)-stance)/(1-stance));
        // Toe lifts, folds underneath, then settles level on touchdown.
        double swing=sin(2*PI*flight)*sin(PI*flight)*ease(speed/.28)*.29*direction;
        if(i<2&&move==RENDING_CLAWS)swing+=pulse(t-(i==0?21:41)-4,12)*.42;
        if(i<2&&move==RAVENOUS_TRENCH)swing+=.32*pulse(t-(i==0?34:53),9)+.24*pulse(t-72,8);
        double pitch=move==CALAMITY_POUNCE?(i<2?.30*pounceLaunch()-.36*pounceTuck()-.10*pounceReach():-.38*pounceLaunch()+.32*pounceTuck()-.14*pounceRearDelay()):swing;
        return blendFrom==null?pitch:mix(blendFrom.pawPitch(i),pitch,blendWeight);
    }
    static final double LEG_SEGMENT=3.02, LEG_REACH=LEG_SEGMENT*2-.055;
    public record Leg(Vec3 hip,Vec3 knee,Vec3 hock,Vec3 paw){}
    Vec3 legHip(int i){
        int s=i%2==0?-1:1;boolean fore=i<2;
        return (fore?shoulder:hip).add((fore?2.08:1.84)*s,0,fore?.20:-.20);
    }
    Vec3 hockOffset(int i){return new Vec3(0,1.42,i<2?-.31:-1.01);}
    // Project the proposed ankle onto its anatomical reach. Preserve ground
    // contact Y whenever possible, and only shorten the horizontal stride.
    Vec3 limitPaw(int i,Vec3 desired){
        var anchor=legHip(i);var offset=hockOffset(i);
        var wanted=desired.add(offset).subtract(anchor);
        double dy=clamp(wanted.y,-LEG_REACH,LEG_REACH);
        double horizontal=hypot(wanted.x,wanted.z);
        double available=sqrt(max(0,LEG_REACH*LEG_REACH-dy*dy));
        double k=horizontal>available&&horizontal>1e-9?available/horizontal:1;
        return anchor.add(wanted.x*k,dy,wanted.z*k).subtract(offset);
    }
    // Two-link analytical IK. The midpoint is exactly halfway along the
    // hip-to-hock axis and the bend vector is perpendicular and normalized.
    // Neither the upper leg nor the lower leg is allowed to stretch.
    Leg leg(int i,Vec3 desired){
        Vec3 paw=limitPaw(i,desired),a=legHip(i),hock=paw.add(hockOffset(i));
        Vec3 delta=hock.subtract(a);double d=delta.length();
        if(d<1e-7){hock=a.add(0,-1e-4,0);delta=hock.subtract(a);d=delta.length();paw=hock.subtract(hockOffset(i));}
        var axis=delta.scale(1/d);
        var bendDir=new Vec3(0,axis.z,-axis.y).normalize();
        if(bendDir.lengthSqr()<.1)bendDir=new Vec3(0,0,1);
        double bend=sqrt(max(0,LEG_SEGMENT*LEG_SEGMENT-d*d*.25));
        var knee=a.lerp(hock,.5).add(bendDir.scale((i<2?-1:1)*bend));
        return new Leg(a,knee,hock,paw);
    }
    Vec3 world(Vec3 local,Vec3 base){return base.add(local.scale(size).yRot((float)yaw));}
    static Vec3 polar(double a,double r){return new Vec3(sin(a)*r,0,cos(a)*r);}
    // Each special VFX traces this same analytical damage path. Coordinates
    // are horizontal, independent of rendering quality or particles.
    static int patternCount(Move m){return switch(m){
        case FETTERSTORM,RAVENOUS_TRENCH->3;
        case ECLIPSE_HUNGER->6;
        case DEVOUR_THE_NINE_REALMS->9;
        case RAGNAROK_END_OF_THE_GODS->8;
        default->0;
    };}
    static int patternTick(Move m,int i){return switch(m){
        case FETTERSTORM->48+23*i;
        case RAVENOUS_TRENCH->38+19*i;
        case ECLIPSE_HUNGER->56+25*(i/2);
        case DEVOUR_THE_NINE_REALMS->49+31*(i/3);
        case RAGNAROK_END_OF_THE_GODS->203+3*(i%2);
        default->999;
    };}
    static double patternAngle(Move m,int i,double yaw){return switch(m){
        case FETTERSTORM->i*PI/3+.21;
        case RAVENOUS_TRENCH->yaw+new double[]{-.26,.26,0}[i];
        case ECLIPSE_HUNGER->(i%2)*PI+(i/2)*PI/3+.38;
        case DEVOUR_THE_NINE_REALMS->(i%3)*2*PI/3+(i/3)*2*PI/9+.12;
        case RAGNAROK_END_OF_THE_GODS->i*PI/4+.25;
        default->yaw;
    };}
    static double patternLength(Move m){return switch(m){
        case FETTERSTORM->36;
        case RAVENOUS_TRENCH->57;
        case ECLIPSE_HUNGER->34;
        case DEVOUR_THE_NINE_REALMS->44;
        case RAGNAROK_END_OF_THE_GODS->42;
        default->0;
    };}
    static double patternDuration(Move m){return switch(m){
        case FETTERSTORM->14;
        case RAVENOUS_TRENCH->25;
        case ECLIPSE_HUNGER->19;
        case DEVOUR_THE_NINE_REALMS->23;
        case RAGNAROK_END_OF_THE_GODS->21;
        default->0;
    };}
    static double patternWidth(Move m){return switch(m){
        case FETTERSTORM->1.55;
        case RAVENOUS_TRENCH->2.05;
        case ECLIPSE_HUNGER->2.4;
        case DEVOUR_THE_NINE_REALMS->2.65;
        case RAGNAROK_END_OF_THE_GODS->3.15;
        default->0;
    };}
    static double patternFront(Move m,double dt){
        double f=unit(dt/patternDuration(m));
        return switch(m){
            case FETTERSTORM->-13+26*f;
            case DEVOUR_THE_NINE_REALMS->patternLength(m)*(1-f);
            default->patternLength(m)*f;
        };
    }
    static Vec3 patternPoint(Move m,int i,double yaw,double along,double dt){
        double a=patternAngle(m,i,yaw);
        if(m==FETTERSTORM)return polar(a,along).add(polar(a+PI/2,patternFront(m,dt)));
        double bend=sin(along*.32+i*1.43)*.75+sin(along*.13+i*.56)*1.05;
        return polar(a,along).add(polar(a+PI/2,bend));
    }
    static boolean patternHits(Move m,int i,double yaw,double dt,Vec3 player){
        if(dt<0||dt>patternDuration(m)||player.y<-.8||player.y>2.2)return false;
        double a=patternAngle(m,i,yaw),w=patternWidth(m);
        if(m==FETTERSTORM){
            double x=player.dot(polar(a,1)),y=player.dot(polar(a+PI/2,1));
            return abs(x)<patternLength(m)/2+.6&&abs(y-patternFront(m,dt))<w;
        }
        double x=player.dot(polar(a,1)),f=patternFront(m,dt);
        if(x<2||x>patternLength(m)+.5||abs(x-f)>w+.75)return false;
        return player.subtract(patternPoint(m,i,yaw,x,dt)).horizontalDistance()<w;
    }
    // The claw's energy follows the physical paw and extends within an
    // explicitly tested forward crescent, not a full-arena circular AOE.
    static double clawRadius(double size){return 7.8*size;}
    static double clawHalfAngle(){return 1.03;}
    static Vec3 clawCenter(Motion r){return r.world(r.shoulder.add(0,-2.3,0),Vec3.ZERO);}
    static boolean clawArcHits(Motion r,Vec3 player){
        Vec3 rel=player.subtract(clawCenter(r));
        double dist=rel.horizontalDistance(),a=atan2(rel.x,rel.z)-r.yaw;
        double heading=atan2(sin(a),cos(a));
        return player.y<4.1*r.size&&player.y>-.8&&abs(dist-clawRadius(r.size))<2.25*r.size&&abs(heading)<clawHalfAngle();
    }
    static Vec3 stream(double z,int i){return new Vec3(sin(z*.19+i)*(i==0?1.3:3.1)+i*(3+z*.17),.2,z);}
}
