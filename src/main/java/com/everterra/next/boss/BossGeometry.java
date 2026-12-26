package com.everterra.next.boss;
import net.minecraft.world.phys.Vec3;

/** Shared geometric definitions, no level mutation. */
public final class BossGeometry {
    private BossGeometry(){}
    public static Vec3 flat(Vec3 v){var f=new Vec3(v.x,0,v.z);return f.lengthSqr()>.0001?f.normalize():new Vec3(0,0,1);}
    public static Vec3 perp(Vec3 v){return new Vec3(-v.z,0,v.x);}
    public static Vec3 rotate(Vec3 v,double deg){double a=Math.toRadians(deg),c=Math.cos(a),s=Math.sin(a);return new Vec3(v.x*c-v.z*s,0,v.x*s+v.z*c);}
    public static double distance(Vec3 a,Vec3 b){return Math.hypot(a.x-b.x,a.z-b.z);}
    public static double along(Vec3 p,Vec3 o,Vec3 d){return (p.x-o.x)*d.x+(p.z-o.z)*d.z;}
    public static double across(Vec3 p,Vec3 o,Vec3 d){return (p.x-o.x)*-d.z+(p.z-o.z)*d.x;}
    public static boolean line(Vec3 p,Vec3 o,Vec3 d,double length,double half){return along(p,o,d)>=-.55&&along(p,o,d)<=length+.4&&Math.abs(across(p,o,d))<=half+.3;}
    public static boolean disk(Vec3 p,Vec3 c,double r){return distance(p,c)<=r+.3;}
    public static boolean sector(Vec3 p,Vec3 o,Vec3 d,double inner,double outer,double angle){double r=distance(p,o);return r>=inner-.25&&r<=outer+.3&&along(p,o,d)>=r*Math.cos(Math.toRadians(angle));}
    public static boolean ring(Vec3 p,Vec3 o,double inner,double outer){double r=distance(p,o);return r>=inner&&r<=outer+.3;}
}

