package com.everterra.next.c9;

import java.util.*;
import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;

/**
 * Realm Bearer. One block per unit, in logical coordinates relative to the fixed
 * shaft. The ten landmark centres are from the project's Realm-Layout.json.
 * Radii describe the supported landscape, never exploration limits.
 */
public final class RealmBearer {
    private RealmBearer(){}
    public record Core(int x,int z,int rx,int rz){
        public double distance(double px,double pz){return hypot((px-x)/rx,(pz-z)/rz);}
        public double angle(){return atan2(z,x);}
    }
    public static final List<Core> CORES=List.of(
        new Core(-500,400,1680,1220),new Core(-2800,-640,1540,1080),
        new Core(1450,1250,1750,1270),new Core(3150,-850,1420,1100),
        new Core(-3250,1100,1580,1240),new Core(3030,1320,1780,1350),
        new Core(-2040,-1300,1490,1160),new Core(3380,-1050,1680,1210),
        new Core(-3050,760,1580,1240),new Core(700,-260,1820,1270));
    public static int level(int id){return id==0?-1536:id*1536;}
    public static final int ROOT=0,WOOD=1,CROWN=2,LEAF=3;
    public record Limb(int realm,int material,Vec3 a,Vec3 b,Vec3 c,Vec3 d,double base,double tip){
        public Vec3 at(double t){
            double s=1-t;
            return a.scale(s*s*s).add(b.scale(3*s*s*t)).add(c.scale(3*s*t*t)).add(d.scale(t*t*t));
        }
        public double radius(double t){return tip+(base-tip)*(1-t)*(1-.22*t);}
        public Vec3 tangent(double t){
            double s=1-t;
            return b.subtract(a).scale(s*s).add(c.subtract(b).scale(2*t*s)).add(d.subtract(c).scale(t*t)).normalize();
        }
    }
    public record Lobe(int realm,Vec3 center,double radius,double height){}
    private static final List<Limb> limbs=new ArrayList<>();
    private static final List<Lobe> leaves=new ArrayList<>();
    private static Vec3 radial(double a,double distance,double y){return new Vec3(cos(a)*distance,y,sin(a)*distance);}
    private static Limb limb(int id,int mat,Vec3 a,Vec3 b,Vec3 c,Vec3 d,double r,double end){
        var path=new Limb(id,mat,a,b,c,d,r,end);limbs.add(path);return path;
    }
    private static void cradle(int id,Core q){
        double a=q.angle(),y=level(id),reach=hypot(q.x,q.z);
        int mat=id==0?ROOT:id>=8?CROWN:WOOD;
        // The main bowed limb and two smaller arms meet in the underside.
        // Start within the existing hollow bark, clear of the lift.
        double start=id==0?390:171-9*id;
        // Nether has only 238 blocks between the seal and the tip of the roots.
        // Its short inward control polygon used to fold back through its own
        // underside. Keep the long central sweep entirely in that lower pocket.
        if(id==0)limb(id,mat,radial(a,365,y-229),radial(a+.19,684,y-311),
            radial(a+.12,1060,y-334),radial(a,1420,y-230),86,33);
        else limb(id,mat,radial(a,start,y-303),radial(a,reach*.44,y-597),
            new Vec3(q.x-.42*q.rx*cos(a),y-255,q.z-.42*q.rz*sin(a)),
            new Vec3(q.x+.54*q.rx*cos(a),y-132,q.z+.54*q.rz*sin(a)),137,47);
        for(int sign:new int[]{-1,1}){
            double side=a+sign*1.51;
            Vec3 at=new Vec3(q.x+q.rx*.72*cos(side),y-257,q.z+q.rz*.72*sin(side));
            var arm=limb(id,mat,radial(a+.83*sign,start,y-235),
                new Vec3(.41*q.x+q.rx*.6*cos(side),y-393,.41*q.z+q.rz*.6*sin(side)),at,
                new Vec3(q.x+.72*q.rx*cos(a+.31*sign),y-129,q.z+.72*q.rz*sin(a+.31*sign)),96,36);
            for(double t:new double[]{.52,.77}){
                Vec3 root=arm.at(t);
                double bearing=atan2(root.z-q.z,root.x-q.x)+sign*.36;
                var end=new Vec3(q.x+q.rx*.78*cos(bearing),y-122,q.z+q.rz*.78*sin(bearing));
                limb(id,mat,root,root.add(sign*83,60,sign*110),end.add(sign*74,-130,-sign*93),end,57,24);
            }
        }
    }
    // Long ascending buttresses give every realm a genuinely tree-shaped
    // cradle, rather than a straight shelf attached to a pole. They are hollow
    // physical limbs, rasterized by the same chunk-local field as the originals.
    // Starts meet the fluted bole; ends enter the deep native terrain envelope.
    private static void wovenSupport(int id,Core q){
        double a=q.angle(),y=level(id),reach=hypot(q.x,q.z);
        int mat=id>=8?CROWN:WOOD;
        for(int side:new int[]{-1,1}){
            double angle=a+side*(.66+.16*sin(id*1.7));
            int baseY=(int)y-1030+(side>0?120:0);
            double collar=BearerBole.radius(baseY,angle)*.87;
            Vec3 anchor=radial(angle,collar,baseY);
            double flank=a+side*1.04;
            Vec3 bend=new Vec3(q.x*.58+q.rx*.31*cos(flank),y-735+side*62,q.z*.58+q.rz*.31*sin(flank));
            Vec3 shoulder=new Vec3(q.x+q.rx*.58*cos(flank),y-424+side*31,q.z+q.rz*.58*sin(flank));
            Vec3 end=new Vec3(q.x+q.rx*.69*cos(a+side*.46),y-145,q.z+q.rz*.69*sin(a+side*.46));
            var trunk=limb(id,mat,anchor,bend,shoulder,end,id>=8?102:146,id>=8?31:43);
            // The split curves up under the rim, visibly taking the weight at
            // two points. Keep the ends below the playable surface and seal.
            Vec3 root=trunk.at(.59);
            Vec3 forkEnd=new Vec3(q.x+q.rx*.79*cos(flank),y-151,q.z+q.rz*.79*sin(flank));
            limb(id,mat,root,root.add(radial(flank,reach*.09,-36)),forkEnd.add(radial(flank,-reach*.09,-183)),forkEnd,62,23);
            // A small leafy spur grows away from the realm's inhabited surface.
            // The Underworld and Taixu deliberately keep their bare geology.
            if(id!=1&&id!=3&&id!=6){
                Vec3 base=trunk.at(side<0?.35:.47);
                double theta=angle+side*.83;
                Vec3 tip=base.add(radial(theta,290+41*id,130));
                limb(id,mat,base,base.add(radial(theta,.22*(290+41*id),15)),tip.add(radial(theta,-110,-95)),tip,46,16);
                double r=196+9*id;
                leaves.add(new Lobe(id,tip.add(0,30,0),r,r*.56));
                leaves.add(new Lobe(id,tip.add(radial(theta+.8,r*.72,68)),r*.61,r*.35));
            }
        }
    }
    private static void grove(int id,int y,double a,double len,int hand,boolean crown){
        int mat=crown?CROWN:WOOD;
        var stem=limb(id,mat,radial(a,crown?75:130,y),radial(a+hand*.47,len*.31,y+(crown?4:-95)),
            radial(a+hand*.31,len*.76,y+(crown?22:120)),radial(a,len,y+(crown?40:173)),crown?91:113,46);
        for(int j=0;j<3;j++){
            var root=stem.at(.49+.225*j);
            double theta=a+(j==1?-.75:.66)*hand;
            double reach=len*(crown?.34:.44);
            var end=root.add(radial(theta,reach,crown?34:96));
            limb(id,mat,root,root.add(radial(theta+.21,reach*.38,-22)),
                end.add(radial(theta,-reach*.25,-93)),end,59,22);
            double radius=(crown?405:310)+j*42;
            leaves.add(new Lobe(id,end.add(0,crown?15:43,0),radius,radius*(crown?.31:.44)));
            for(int k=0;k<3;k++){
                double phi=theta+2.094*k;
                leaves.add(new Lobe(id,end.add(radial(phi,radius*.74,crown?25+24*sin(phi):56+39*sin(2*phi))),
                    radius*(.51+.085*k),radius*(crown?.23:.29+.04*k)));
            }
        }
    }
    static {
        for(int id=0;id<10;id++)cradle(id,CORES.get(id));
        // These forked roots descend below the mortal terrain. The surface keeps
        // its existing doors, buttresses, structures and waterways.
        double[] angles={.16,1.8,3.05,4.2,5.2};
        int[] lengths={3050,2750,3400,3200,2300};
        for(int k=0;k<angles.length;k++){
            double a=angles[k],r=lengths[k];
            var main=limb(0,ROOT,radial(a,315,-371),radial(a+.27,r*.49,-510),
                radial(a+.34,r*.8,-1030),radial(a,r,-1650+k*28),217,43);
            for(int s:new int[]{-1,1}){
                var p=main.at(s<0?.48:.69);
                var end=p.add(radial(a+s*.74,r*.32,-1650-p.y));
                limb(0,ROOT,p,p.add(radial(a,r*.16,-110)),end.add(0,330,0),end,86,19);
            }
        }
        // Separate, sweeping stems. The gameplay shaft never follows their lean.
        for(int id=1;id<=9;id++)for(int j=0;j<3;j++){
            double a=.8+2.01*j+id*.48,lo=level(id)-1204,hi=level(id)-300;
            double r=237+94*(1+sin(id*1.6+j*3))+(9-id)*38;
            int mat=id>=8?CROWN:WOOD;
            double collar=173-10*id;
            limb(-1,mat,radial(a,collar,lo),radial(a+.21,r,lo+225),
                radial(a+.78,r*.73,hi-175),radial(a+1,collar,hi),103-id*4,63);
        }
        double[] bearing={.85,4.05,2.6,5.15,1.8,4.3,.1,3.14};
        for(int i=0;i<8;i++)grove(i+2,level(i+2)-784,bearing[i],1310+(i*193)%540,i%2==0?1:-1,false);
        for(int k=0;k<5;k++)grove(9,14118+k*4,k*1.26+.24,2260+(k*347)%620,k%2==0?1:-1,true);
        // Append only: indices 7*id in the verified main support audit stay fixed.
        for(int id=1;id<=9;id++)wovenSupport(id,CORES.get(id));
        // Uneven canopy shoulders fill the otherwise bare middle silhouette.
        // These use the same sparse persistent leaf shells, not solid leaf masses.
        grove(2,level(2)-1020,3.46,1730,-1,false);
        grove(5,level(5)-1100,2.87,1610,1,false);
        grove(8,level(8)-1110,.78,2110,-1,false);
        grove(9,13995,2.25,2200,1,true);
        grove(9,14040,4.81,1950,-1,true);
    }
    public static final List<Limb> LIMBS=List.copyOf(limbs);
    public static final List<Lobe> LEAVES=List.copyOf(leaves);

    /** The remote cores share one ground query with the frontier writer, spawn
     * checks and the survey. Do not reshape the original central seam or a site.
     * Taixu retains separated islands outside its central landing. */
    static int height(long seed,int id,int x,int z,int radius,int original){
        Core core=CORES.get(id);
        double r=core.distance(x,z);
        if(r>=1.1)return original;
        // The Crown centre is only ten blocks beyond the default inner radius.
        // Keep the seam's existing land exactly, but bridge holes in the landing
        // even before the normal broad relief transition starts.
        if(original==C9Land.VOID&&r<.16)
            original=(int)round(4*C9Land.noise(seed+id,x,z,98)-4);
        if(hypot(x,z)<=radius+24)return original;
        double f=C9Land.smooth((1.1-r)*3)*C9Land.smooth((hypot(x,z)-radius-24)/180);
        if(original==C9Land.VOID){
            if(f<.6||id==3&&r>.22)return original;
            original=(int)round(4*C9Land.noise(seed+id,x,z,98)-4);
        }
        double lift=switch(id){case 4,7->19;case 5->-7;case 3,9->10;default->6;};
        return Math.clamp(original+(int)round(f*lift*(1-r*.45)),-85,122);
    }
    static int underbelly(long seed,int id,int x,int z,int base){
        double r=CORES.get(id).distance(x,z);
        if(r>=1.1)return base;
        double falloff=C9Land.smooth((1.1-r)*2.9);
        return (int)round(base+falloff*(-148+25*r+12*C9Land.noise(seed+889+id,x,z,119)-base));
    }
}
