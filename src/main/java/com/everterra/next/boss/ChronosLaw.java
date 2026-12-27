package com.everterra.next.boss;

import net.minecraft.world.phys.Vec3;

/** Shared, immutable time-law geometry. Client and server evaluate identical absolute cast ticks. */
public final class ChronosLaw {
    private ChronosLaw() {}
    public static boolean enabled(int index){return index>=1&&index<=9;}
    // Index zero belongs exclusively to TemporalCollapse.
    private static final int[][] IMPACTS={ {},{36,52,68,84},{44,64,86},{58},{58},{60},{82,102,122},{60},{32,52,72},{26,46,66,90} };
    public static int[] impacts(int i){return IMPACTS[i].clone();}
    public static int beat(int i,int t){int[] l=IMPACTS[i];for(int k=0;k<l.length;k++)if(t==l[k])return k;return -1;}
    public static int window(int i,int t){int k=0;for(int a:IMPACTS[i]){if(t<a)break;k++;}return Math.max(0,k-1);}
    public record Zone(Vec3 center,double radius,double inner,Vec3 gap,double gapDegrees){
        public boolean inside(Vec3 p){double r=BossGeometry.distance(p,center);if(r>radius||r<inner||Math.abs(p.y-center.y)>3.4)return false;
            return gapDegrees<=0||r<1.5||BossGeometry.along(p,center,gap)<r*Math.cos(Math.toRadians(gapDegrees));}
    }
    private static Zone disk(Vec3 c,double r){return new Zone(c,r,0,new Vec3(0,0,1),0);}
    private static Zone arc(Vec3 c,double r,double inner,Vec3 d,double deg){return new Zone(c,r,inner,d,deg);}
    public static int gearLockTick(int k){return IMPACTS[1][k]-29;}
    public static Zone[] gearZone(Vec3 locked){return locked==null?new Zone[0]:new Zone[]{disk(locked,5.6)};}
    public static Vec3 gearCenter(Vec3 t,Vec3 d,int k){return t;}
    public static Vec3 fractureCenter(Vec3 o,Vec3 d,int k,double t){double a=k*72+Math.min(32,t)*1.2;return o.add(BossGeometry.rotate(d,a).scale(13+(k%2)*3));}
    public static Vec3 ageCenter(Vec3 o,Vec3 t,Vec3 d,int k){return k==0?t:o.add(BossGeometry.rotate(d,k==1?55:-55).scale(13));}
    public static Vec3 wellCenter(Vec3 t,Vec3 d,int k){return t.add(BossGeometry.rotate(d,k*120).scale(9));}
    public static Zone[] zones(int i,int k,Vec3 o,Vec3 t,Vec3 d){return switch(i){
        case 1->gearZone(t);
        case 2->new Zone[]{arc(o,new double[]{10,19,29}[k],new double[]{0,5,10}[k],BossGeometry.rotate(d,k*105),34)};
        case 3->new Zone[]{disk(t,18)};
        case 4->{Zone[] z=new Zone[5];for(int j=0;j<5;j++)z[j]=disk(fractureCenter(o,d,j,32),5.7);yield z;}
        case 5->new Zone[]{arc(t,26,0,BossGeometry.rotate(d,140),32)};
        case 6->new Zone[]{disk(o,new double[]{30,33,36}[k])};
        case 7->new Zone[]{disk(ageCenter(o,t,d,0),6),disk(ageCenter(o,t,d,1),6),disk(ageCenter(o,t,d,2),6)};
        case 8->new Zone[]{arc(t,new double[]{9,14,20}[k],0,BossGeometry.rotate(d,k*64),38)};
        case 9->new Zone[]{k==3?disk(o,27):arc(o,23,k==1?0:9,BossGeometry.rotate(d,k*110),88)};
        default->new Zone[0];};}
    public static float damage(int i,int k){return switch(i){case 1->24;case 2->k==2?31:16+k*5;case 3->28;case 4->24;case 5->38;case 6->k==2?40:22+k*5;case 7->22;case 8->15+k*7;case 9->k==3?36:18;default->0;};}
    public static float cap(int i){return switch(i){case 1->96;case 2->68;case 6->90;case 8->66;case 9->80;default->45;};}
    public static int end(int i){return switch(i){case 1->104;case 2->128;case 3->82;case 4->86;case 5->92;case 6->174;case 7->91;case 8->96;case 9->116;default->0;};}
}
