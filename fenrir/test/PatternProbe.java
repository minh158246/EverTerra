package wolf;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static wolf.Motion.*;
import static wolf.Move.*;
public class PatternProbe {
    static void check(boolean ok,String message){if(!ok)throw new IllegalStateException(message);}
    public static void main(String[] args){
        int cases=0,paths=0;
        for(var m:new Move[]{FETTERSTORM,RAVENOUS_TRENCH,ECLIPSE_HUNGER,DEVOUR_THE_NINE_REALMS,RAGNAROK_END_OF_THE_GODS}){
            int local=0;paths+=patternCount(m);
            for(int i=0;i<patternCount(m);i++){
                check(patternTick(m,i)>=m.wind&&patternTick(m,i)+patternDuration(m)<m.end,"timeline "+m);
                for(double yaw:new double[]{0,.37,1.9,-2.4,PI})for(double dt=2;dt<patternDuration(m)-2;dt+=.5){
                    double along=m==FETTERSTORM?4.5:patternFront(m,dt);
                    if(m!=FETTERSTORM&&(along<2.5||along>patternLength(m)-.5))continue;
                    var on=patternPoint(m,i,yaw,along,dt);
                    var off=on.add(polar(patternAngle(m,i,yaw)+PI/2,patternWidth(m)+2.5));
                    check(patternHits(m,i,yaw,dt,on),"center "+m+" "+i+" "+dt);
                    check(!patternHits(m,i,yaw,dt,off),"side escape "+m);
                    check(!patternHits(m,i,yaw,dt,on.add(0,2.7,0)),"vertical escape "+m);
                    check(!patternHits(m,i,yaw,-1,on),"telegraph damage "+m);
                    check(!patternHits(m,i,yaw,patternDuration(m)+1,on),"lingering damage "+m);
                    local+=5;
                }
            }
            cases+=local;System.out.println(m+" paths="+patternCount(m)+" checks="+local);
        }
        System.out.println("PATTERN PROBE PASS "+paths+" paths "+cases+" assertions");
    }
}
