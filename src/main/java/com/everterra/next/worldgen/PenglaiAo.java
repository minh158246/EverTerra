package com.everterra.next.worldgen;

import net.minecraft.util.Mth;

/** Analytic, partly emerged petrified Ao. World coordinates and dimensions are
 * inherited from each existing island; island ridges and sanctuaries remain independently generated. */
public final class PenglaiAo {
    private PenglaiAo(){}
    public enum Part { NONE, SHELL, NECK, HEAD, FRONT_LEFT, FRONT_RIGHT, REAR_LEFT, REAR_RIGHT, TAIL }
    public record Surface(int kind,Part part,double weight,double top,double u,double v,boolean eye,boolean pupil,boolean mouth) {
        public boolean present(){return part!=Part.NONE&&weight>.001;}
        public boolean limb(){return part==Part.FRONT_LEFT||part==Part.FRONT_RIGHT||part==Part.REAR_LEFT||part==Part.REAR_RIGHT;}
    }
    public record Site(int kind,double x,double z,double rx,double rz,double cos,double sin) {
        public int blockX(double u,double v){return (int)Math.round(x+u*rx*cos-v*rz*sin);}
        public int blockZ(double u,double v){return (int)Math.round(z+u*rx*sin+v*rz*cos);}
        public Surface sample(int bx,int bz){
            double dx=bx-x,dz=bz-z;
            return PenglaiAo.sample(kind,(dx*cos+dz*sin)/rx,(-dx*sin+dz*cos)/rz);
        }
    }
    public static final Surface NONE=new Surface(-1,Part.NONE,0,-64,0,0,false,false,false);
    private static double smooth(double a,double b,double n){double t=Mth.clamp((n-a)/(b-a),0,1);return t*t*(3-2*t);}
    private static double ellipse(double u,double v,double x,double z,double a,double b,double angle){
        double dx=u-x,dz=v-z,c=Math.cos(angle),s=Math.sin(angle);
        double q=(dx*c+dz*s)/a,r=(-dx*s+dz*c)/b;
        return Math.sqrt(q*q+r*r);
    }
    private static Surface offer(Surface old,int kind,Part part,double u,double v,double dx,double max,double edge){
        if(dx>=1)return old;
        double weight=1-smooth(.74,1,dx),h=Mth.lerp(1-smooth(part==Part.HEAD?.34:.14,.97,dx),edge,max);
        // At the center of an eye the stone has a small ridge above the skull.
        boolean eye=false,pupil=false,mouth=false;
        if(part==Part.HEAD){
            double e1=ellipse(u,v,1.43,.162,.052,.035,.12);
            double e2=ellipse(u,v,1.43,-.162,.052,.035,-.12);
            double eyeD=Math.min(e1,e2);
            eye=eyeD<1;pupil=eyeD<.52;
            // Rounded cheek and raised brow, fading gradually instead of a flat mesa.
            h=Math.min(84.2,h+6.0*(1-smooth(.22,2.0,eyeD)));
            // Mouth seam across the snout. A shallow mineral seam on the exposed snout.
            double curve=1.44+.31*Math.sqrt(Math.max(0,.52*.52-(v/.25)*(v/.25)));
            mouth=(Math.abs(u-curve)<.0055&&Math.abs(v)<.129)||ellipse(u,Math.abs(v),1.555,.064,.014,.009,0)<1;
            if(mouth)h-=.85;
        }
        double score=weight*(h+45);
        return score>old.weight*(old.top+45)?new Surface(kind,part,weight,h,u,v,eye,pupil,mouth):old;
    }
    /** u is the forward turtle axis in units of the island's major radius;
     * v is the lateral axis. Head and neck emerge above sea level; paddles remain submerged. */
    public static Surface sample(int kind,double u,double v){
        if(u < -1.65 || u > 1.77 || Math.abs(v)>1.73)return NONE;
        Surface best=NONE;
        double taper=1-(u>0?.13:.24)*smooth(.25,1.2,Math.abs(u));
        double seam=.018*Math.sin(Math.atan2(v,u)*10);
        double shell=Math.hypot(u/1.23,v/(1.18*taper))+seam*smooth(.55,.95,Math.hypot(u,v));
        best=offer(best,kind,Part.SHELL,u,v,shell,53,23);
        best=offer(best,kind,Part.NECK,u,v,ellipse(u,v,1.04,0,.64,.245,0),79,25);
        double headWidth=.265*(1-.20*smooth(1.45,1.74,u));
        double headDistance=Math.hypot((u-1.44)/.31,v/headWidth);
        // Slightly narrower snout, high rear skull, shallow curved nose.
        double skull=82-6*smooth(1.47,1.74,u);
        best=offer(best,kind,Part.HEAD,u,v,headDistance,skull,30);
        // Front flippers sweep forward; rear flippers trail back and are smaller.
        best=offer(best,kind,Part.FRONT_LEFT,u,v,ellipse(u,v,.57,-1.12,.67,.235,-1.02),51,24);
        best=offer(best,kind,Part.FRONT_RIGHT,u,v,ellipse(u,v,.57,1.12,.67,.235,1.02),51,24);
        best=offer(best,kind,Part.REAR_LEFT,u,v,ellipse(u,v,-.64,-1.08,.54,.205,1.06),46,21);
        best=offer(best,kind,Part.REAR_RIGHT,u,v,ellipse(u,v,-.64,1.08,.54,.205,-1.06),46,21);
        // Tapered tail with a gentle bend, not a fifth paddle.
        best=offer(best,kind,Part.TAIL,u,v,ellipse(u,v,-1.26,.045,.34,.098,-.12),42,17);
        return best;
    }
}
