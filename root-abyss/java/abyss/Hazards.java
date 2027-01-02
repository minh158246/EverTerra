package abyss;

import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static abyss.Rig.Move.*;
import static com.everterra.next.c9.NiflheimChamber.*;

/** One set of attack volumes shared by the renderer and the authoritative server. */
public final class Hazards {
    private Hazards(){}
    static Vec3 ring(double a,double r){return new Vec3(sin(a)*r,0,cos(a)*r);}
    static Vec3 site(int[] v){return new Vec3(v[0],0,v[1]);}
    static double dist(Vec3 a,Vec3 b){return a.subtract(b).horizontalDistance();}
    static Vec3 node(int i){return ring(.6+i*Math.TAU/3,8).add(0,1.45,0);}
    static boolean light(Vec3 v){
        for(int[] p:WELLS)if(dist(v,site(p))<=3.15)return true;
        return false;
    }
    static Vec3 track(Rig r,int i,double f){
        double a=atan2(r.aim.x,r.aim.z)+i*TAU/3;
        return ring(a,46*(f-.5)).add(ring(a+PI/2,4*sin(f*TAU+i)+.28*r.aim.horizontalDistance()));
    }
    static Vec3 pool(Rig r,int i){return ring(atan2(r.aim.x,r.aim.z)+i*TAU/3,12);}
    static Vec3 cone(Rig r){
        // Keep the heading attached to the snout. Lower the visible and
        // damaging cone toward the arena floor so its target is reachable.
        var head=r.body[0];var mouth=r.hit(16);
        double distance=clamp(r.aim.subtract(mouth).horizontalDistance(),8.,22.);
        double pitch=clamp(atan2(r.aim.y+1-mouth.y,distance),-.73,.22);
        return Rig.direction(head.yaw(),pitch);
    }
    static final int[][] PITS={{0,12},{-12,0},{0,-12},{12,0}};
    static boolean hit(Rig r,Vec3 p){
        double u=r.age-r.move.wind,d=p.horizontalDistance();
        if(u<0||u>=r.move.active||p.y>9||p.y< -3)return false;
        return switch(r.move){
            case BITE,BREAK,SLAM,EMERGE -> u<7&&dist(p,r.aim)<(r.move==EMERGE?7:5.6);
            case BREATH -> {
                var v=p.add(0,1,0).subtract(r.hit(16));double dot=v.dot(cone(r));
                yield dot>0&&dot<28&&v.lengthSqr()-dot*dot<pow(1.1+dot*.40,2);
            }
            case SWEEP -> {boolean ok=false;for(int i=9;i<16;i++)ok|=dist(p,r.hit(i))<3&&abs(p.y-r.hit(i).y)<4;yield ok;}
            case FLOOD -> {boolean ok=false;for(int i=0;i<3;i++)ok|=dist(p,pool(r,i))<min(5,1+u*.24);yield ok;}
            case SPIRAL -> d>6&&d<24&&cos((atan2(p.x,p.z)-u*.035)*4)>.15;
            case MALICE -> {
                boolean ok=false;
                for(int i=0;i<3;i++)for(int j=0;j<=28;j++)if(dist(p,track(r,i,j/28.))<1.65)ok=true;
                yield u<12&&ok;
            }
            case COLLAPSE -> {boolean ok=false;for(int i=0;i<4;i++)ok|=u>=i*10&&u<i*10+5&&dist(p,site(PITS[i]))<3.5;yield ok;}
            case COIL -> d>max(7,24-u*.19)&&!light(p);
            case DESCENT -> {
                boolean ok=u<7&&dist(p,r.aim)<7;
                for(int i=0;i<3;i++)ok|=u>=i*12&&abs((u-i*12)*.66-d)<1.15&&p.y<1.12;
                yield ok&&!light(p);
            }
            case LAST -> u<10&&!light(p);
            default -> false;
        };
    }
}
