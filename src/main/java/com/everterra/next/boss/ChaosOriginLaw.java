package com.everterra.next.boss;
import net.minecraft.world.phys.Vec3;
import java.util.*;
/** Chaos: all twenty-four cast plans, absolute ticks, shared hit and visual geometry. */
public final class ChaosOriginLaw {
    private ChaosOriginLaw(){}
    public static final int COUNT=24,MAX_LOCKS=14,ULTIMATE=23;
    public record Cast(String name,int phase,int warning,int end,int cooldown,int[] impacts,int locked,double reach,float damage,float cap,int category){
        public BossSkill skill(){return new BossSkill(name,phase,warning,Math.max(1,impacts[impacts.length-1]+8-warning),end-impacts[impacts.length-1]-8,cooldown,.8,reach,9);}
    }
    private static Cast c(String n,int ph,int w,int end,int cd,int[] a,int lock,double reach,float dmg,float cap,int color){return new Cast(n,ph,w,end,cd,a,lock,reach,dmg,cap,color);}
    private static int[] a(int... a){return a;}
    private static final Cast[] CASTS={
        c("Primordial Genesis",1,30,122,280,a(42,62,82,102),4,32,22,88,0),
        c("Celestial Ruin",1,30,185,400,a(48,60,72,84,96,108,120,132,144,156),10,36,16,160,1),
        c("Unstable Creation",1,32,135,440,a(50,70,90,110),4,32,22,88,4),
        c("Primordial Pulse",1,24,110,240,a(36,58,80),0,30,26,78,0),
        c("Eightfold Chaos",1,28,124,360,a(42,64,86,106),0,28,22,88,7),
        c("Genesis Cataclysm",1,52,218,900,a(70,88,106,124,142,190),5,36,24,144,0),
        c("Reality Fracture",2,30,170,320,a(45,63,81,99,117,135),6,36,23,138,3),
        c("Abyssal Singularity",2,44,145,480,a(110),0,34,38,38,2),
        c("Dimensional Inversion",2,34,145,440,a(65,87,109),3,32,24,72,3),
        c("Spatial Cataclysm",2,50,155,600,a(65,92,120),0,36,28,84,3),
        c("Mirror of Possibilities",2,38,125,500,a(66,94),0,32,28,56,4),
        c("World Devourer",2,72,230,1000,a(94,135,175,205),0,38,34,136,2),
        c("Chaos Sea",3,36,242,700,a(65,100,145,190,215),0,36,22,100,6),
        c("Law Dissolution",3,35,210,640,a(65,125,180),0,34,26,78,4),
        c("Causality Break",3,42,190,480,a(70,90,110,130,150),5,36,26,130,4),
        c("Probability Collapse",3,36,120,400,a(86),0,34,38,38,4),
        c("Entropy Storm",3,38,220,560,a(65,100,135,170,195),0,36,19,95,5),
        c("Formless Incarnation",3,44,250,900,a(65,92,119,146,173,200),6,36,30,180,7),
        c("Return to Origin",4,60,178,700,a(92,142),0,38,38,76,7),
        c("Void Bloom",4,40,188,440,a(60,80,100,120,140,160),6,36,26,156,2),
        c("Primordial Convergence",4,55,186,640,a(75,115,155),0,36,34,102,7),
        c("Annihilation of Laws",4,60,220,800,a(78,112,146,190),0,38,34,136,1),
        c("Rebirth of Cosmos",4,65,220,900,a(92,124,160,188),0,38,36,144,0),
        c("Before Existence",4,80,440,18000,a(110,145,180,215,250,285,372),6,38,38,200,7)
    };
    public static Cast get(int i){return CASTS[i];}
    public static BossSkill[] skills(){return Arrays.stream(CASTS).map(Cast::skill).toArray(BossSkill[]::new);}
    public static int beat(int i,int t){int[] a=get(i).impacts;for(int k=0;k<a.length;k++)if(t==a[k])return k;return -1;}
    public static int window(int i,int t){int k=0;for(int a:get(i).impacts){if(t<a)break;k++;}return Math.max(0,k-1);}
    public static int lockTick(int i,int k){return get(i).impacts[k]-(i==14?46:i==23?38:29);}
    public static int category(int i){return get(i).category;}
    public static boolean targeted(int i){return get(i).locked>0;}
    public static record Zone(Vec3 center,double radius,double inner,Vec3 gap,double gapDegrees,int sectors,int parity,double height){
        public boolean inside(Vec3 p){double r=BossGeometry.distance(p,center);if(r>radius||r<inner||Math.abs(p.y-center.y)>height)return false;
            double x=BossGeometry.along(p,center,gap),y=BossGeometry.across(p,center,gap);
            if(sectors>0&&r>1.5){double ang=(Math.atan2(y,x)+Math.PI*2)%(Math.PI*2);return ((int)Math.floor(ang/(Math.PI*2/sectors))&1)==parity;}
            return gapDegrees<=0||r<1.5||x<r*Math.cos(Math.toRadians(gapDegrees));}
    }
    static Zone disk(Vec3 p,double r){return new Zone(p,r,0,new Vec3(0,0,1),0,0,0,3.4);}
    static Zone wave(Vec3 p,double in,double r,Vec3 d,double gap){return new Zone(p,r,in,d,gap,0,0,3.4);}
    static Zone sectors(Vec3 p,double r,Vec3 d,int n,int parity){return new Zone(p,r,0,d,0,n,parity,3.4);}
    public static Vec3 pattern(Vec3 o,Vec3 t,Vec3 d,int j,int seed,double r){return o.lerp(t,.50).add(BossGeometry.rotate(d,j*120+Math.floorMod(seed,47)).scale(r));}
    public static Zone[] zones(int i,int k,Vec3 o,Vec3 t,Vec3 d,Vec3[] locks,int seed){
        Cast s=get(i);if(k<s.locked){Vec3 c=k<locks.length?locks[k]:null;if(c==null)return new Zone[0];double r=switch(i){case 0->5.5;case 1->4.5;case 2->5.9;case 5->6;case 6->5.8;case 8->6.5;case 14->5.4;case 17->7.5;case 19->6.1;case 23->8;default->5.5;};return new Zone[]{disk(c,r)};}
        Vec3 axis=BossGeometry.rotate(d,k*73+Math.floorMod(seed,33));
        return switch(i){
            case 3->new Zone[]{wave(o,new double[]{0,5,11}[k],new double[]{10,19,28}[k],axis,36)};
            case 4->k==3?new Zone[]{wave(o,0,24,axis,42)}:new Zone[]{sectors(o,24,axis,8,k&1)};
            case 5->new Zone[]{wave(o,0,32,axis,50)};
            case 7->new Zone[]{disk(t,18)};
            case 9->new Zone[]{disk(pattern(o,t,d,k,seed,13),11),disk(pattern(o,t,d,k+1,seed,13),9)};
            case 10->new Zone[]{disk(pattern(o,t,d,Math.floorMod(seed+k,3),seed,9),10)};
            case 11->new Zone[]{wave(t,k==0?0:k*5,18+k*6,axis,44)};
            case 12->new Zone[]{wave(o,k*3,Math.min(34,14+k*5),axis,41)};
            case 13->new Zone[]{sectors(o,27,axis,6,k&1)};
            case 15->new Zone[]{sectors(o,32,BossGeometry.rotate(d,Math.floorMod(seed,4)*45),8,Math.floorMod(seed,2))};
            case 16->new Zone[]{sectors(o,30,axis,6,k&1)};
            case 18->new Zone[]{wave(o,k==0?10:0,k==0?29:36,axis,47)};
            case 20->new Zone[]{disk(pattern(o,t,d,k,seed,14),14)};
            case 21->k==3?new Zone[]{wave(o,0,38,axis,52)}:new Zone[]{sectors(o,26+k*4,axis,8,k&1)};
            case 22->new Zone[]{wave(o,Math.max(0,k*7-3),Math.min(38,12+k*9),axis,38)};
            case 23->new Zone[]{wave(o,0,38,BossGeometry.rotate(d,Math.floorMod(seed,4)*90),55)};
            default->new Zone[0];};}
    public static int[] indices(){return java.util.stream.IntStream.range(0,COUNT).toArray();}
}
