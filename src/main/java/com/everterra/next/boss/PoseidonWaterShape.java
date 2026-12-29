package com.everterra.next.boss;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shared deterministic water-body cross section. Client uses the same
 * profile/height functions as the server's broad phase + polygon contact.
 * Foam and residual mist remain presentation only. */
public final class PoseidonWaterShape {
    private PoseidonWaterShape(){}
    private static final int SUB=2;
    private static final double[] KX={0,.055,.14,.26,.41,.58,.73,.87,.96,.985,.955,.89,.81,.76,.80,.92,.995,.98,.86,0};
    private static final double[] KY={0,.035,.11,.25,.46,.68,.86,.98,1,.94,.82,.73,.67,.52,.34,.14,.025,0,0,0};
    public static final double[] PX=subdivide(KX),PY=subdivide(KY);
    private static double clamp(double x){return Math.max(0,Math.min(1,x));}
    private static double smooth(double x){x=clamp(x);return x*x*(3-2*x);}
    private static double[] subdivide(double[] k){double[] out=new double[(k.length-1)*SUB+1];
        for(int i=0;i<k.length-1;i++)for(int j=0;j<SUB;j++){double t=j/(double)SUB,t2=t*t,t3=t2*t,p1=k[i],p2=k[i+1],p0=k[Math.max(0,i-1)],p3=k[Math.min(k.length-1,i+2)];
            double a=(2*t3-3*t2+1)*p1+(t3-2*t2+t)*(p2-p0)*.5+(-2*t3+3*t2)*p2+(t3-t2)*(p3-p1)*.5;out[i*SUB+j]=Math.clamp(a,Math.min(p1,p2),Math.max(p1,p2));}
        out[out.length-1]=k[k.length-1];return out;}
    public record LinearBand(double back,double lead,double half,double height,double gap,double gapHalf,boolean spear,int seed){}
    /** Leading edge unchanged from P127, rear mass deepens continuously. */
    public static LinearBand linearBand(int skill,double age,double factor){
        if(skill==0){double t=Math.clamp(age-2,0,26),front=Math.min(14*factor,t*.55*factor),back=Math.max(0,front-(.55+3.2*smooth(t/10))*factor)-1.15;return new LinearBand(back,front+1.15,(4+front*.25)*factor,Math.min(5.5,(3+1.10*smooth(t/8))*factor),0,0,true,11);}
        double t=Math.clamp(age-8,0,54),front=t*.43*factor,back=Math.max(0,front-(.43+4.8*smooth(t/10))*factor)-1.3;return new LinearBand(back,front+1.3,16*factor,Math.min(5.45,5.45*factor),3.8*factor,2.4*factor,false,33);
    }
    public record FloodBand(double back,double front,double height){}
    /** Expanding actual crest; all five beats finish at active tick 138. */
    public static FloodBand worldFloodBand(double age,double factor){double t=Math.clamp(age,0,22),front=(2.2+35.8*t/22)*factor,previous=(2.2+35.8*Math.max(0,t-1)/22)*factor;
        double back=t<2?0:Math.max(0,previous-5.0*factor*smooth((t+3)/8));return new FloodBand(back,front,Math.min(5.45,(3.65+1.8*smooth(t/8))*factor));}
    public static double laneHeight(double ht,double lane,double half,double t,boolean spear,int seed,double age){double edge=Math.abs(lane)/Math.max(.01,half),h=ht*(spear?.32+.68*Math.pow(Math.max(0,1-edge*edge),.78):.80+.20*Math.sin(Math.PI*t));
        h*=.84+.12*Math.sin(lane*.71-age*.23+seed)+.09*Math.sin(lane*1.36+age*.31+seed*.47)+.045*Math.sin(lane*2.07-age*.39+seed);return Math.max(ht*.14,Math.min(5.45,h));}
    public static double radialHeight(double ht,double start,double end,double angle,int seed,double age){double t=clamp((angle-start)/Math.max(.001,end-start)),taper=end-start>320?1:.67+.33*Math.sin(Math.PI*t);return Math.min(5.45,Math.max(ht*.14,ht*taper*(.85+.13*Math.sin(angle*.14-age*.22+seed)+.095*Math.sin(angle*.31+age*.37))));}
    public static double profileX(int k,double lane,int seed,double age){double a=PX[k],q=k/(double)SUB;return clamp(a+Math.sin(Math.PI*a)*(.052*Math.sin(lane*.67+age*.22+q*.29+seed)+.028*Math.sin(lane*1.31-age*.30-q*.34)));}
    public static double profileY(double h,int k,double lane,int seed,double age){double q=k/(double)SUB;return Math.min(5.45,Math.max(0,h*PY[k]*(.94+.055*Math.sin(lane*.69-age*.24+q*.42+seed)+.04*Math.sin(lane*1.14+age*.32-q*.49))));}
    public static double vortexSurface(double height,double t,double theta,double age){double phase=theta*3+t*9+age*.18,interior=Math.pow(clamp(t),.73);return Math.max(.025,height*(.025+.27*interior+.065*interior*Math.sin(phase)+.025*Math.sin(theta*7+t*13-age*.23)*interior));}
    public static boolean intersects(AABB b,Vec3 o,Vec3 d,LinearBand q,double age){return intersects(b,o,d,q.back,q.lead,q.half,q.height,q.gap,q.gapHalf,q.spear,q.seed,age);}
    public static boolean intersects(AABB b,Vec3 o,Vec3 d,double back,double lead,double half,double ht,double gap,double gapHalf,boolean spear,int seed,double age){
        Vec3 c=b.getCenter();double hx=(b.maxX-b.minX)/2,hz=(b.maxZ-b.minZ)/2;
        double along=BossGeometry.along(c,o,d),cross=BossGeometry.across(c,o,d),lh=Math.abs(d.x)*hx+Math.abs(d.z)*hz,ch=Math.abs(d.z)*hx+Math.abs(d.x)*hz;
        // Horizontal footprints and safe notch remain exact; a slight vertical
        // epsilon covers render interpolation without damaging above the curl.
        double x0=along-lh,x1=along+lh,y0=b.minY-o.y-.025-.075,y1=b.maxY-o.y-.025+.075;
        if(x1<back||x0>lead||y1<0||y0>ht*1.12)return false;
        if(gapHalf>0)return section(x0,x1,y0,y1,cross-ch,cross+ch,back,lead,half,ht,-half,Math.min(half,gap-gapHalf),spear,seed,age)||section(x0,x1,y0,y1,cross-ch,cross+ch,back,lead,half,ht,Math.max(-half,gap+gapHalf),half,spear,seed+7,age);
        return section(x0,x1,y0,y1,cross-ch,cross+ch,back,lead,half,ht,-half,half,spear,seed,age);
    }
    private static boolean section(double x0,double x1,double y0,double y1,double z0,double z1,double back,double lead,double half,double ht,double lo,double hi,boolean spear,int seed,double age){
        if(hi<=lo||z1<lo||z0>hi)return false;double a=Math.max(lo,z0),b=Math.min(hi,z1),span=lead-back;
        double[] x=new double[PX.length],y=new double[PY.length];
        // AABB-projected lateral interval, evaluated at endpoints and center.
        // The rendered adaptive mesh interpolates between these same sections.
        for(int j=0;j<=5;j++){double lane=a+(b-a)*j/5.,t=(lane-lo)/(hi-lo),h=laneHeight(ht,lane,half,t,spear,seed,age);
            for(int k=0;k<x.length;k++){x[k]=back+span*profileX(k,lane,seed,age);y[k]=profileY(h,k,lane,seed,age);}
            for(int k=0;k<x.length;k++){int n=(k+1)%x.length;if(x[k]>=x0&&x[k]<=x1&&y[k]>=y0&&y[k]<=y1)return true;if(segmentRect(x[k],y[k],x[n],y[n],x0,x1,y0,y1))return true;}
            if(inside(x,y,x0,y0)||inside(x,y,x0,y1)||inside(x,y,x1,y0)||inside(x,y,x1,y1))return true;
        }return false;
    }
    /** Same closed profile bent into radial sectors. Exact ray/AABB slab intervals;
     * ±36° escape corridors exclude the initial 3-block danger core. */
    public static boolean floodIntersects(AABB b,Vec3 o,Vec3 axis,FloodBand band,int seed,double age){
        double r0=band.back,r1=band.front,y0=b.minY-o.y-.035-.10,y1=b.maxY-o.y-.035+.10;if(r1<=r0||y1<0||y0>band.height*1.10)return false;
        double ox=Math.clamp(o.x,b.minX,b.maxX),oz=Math.clamp(o.z,b.minZ,b.maxZ),near=Math.hypot(ox-o.x,oz-o.z),far=Math.hypot(Math.max(Math.abs(o.x-b.minX),Math.abs(o.x-b.maxX)),Math.max(Math.abs(o.z-b.minZ),Math.abs(o.z-b.maxZ)));if(near>r1+.04||far<r0-.04)return false;
        if(r0<3&&radialSector(b,o,axis,r0,Math.min(3,r1),0,360,band.height,seed+10,age,y0,y1))return true;
        return r1>3&&(radialSector(b,o,axis,Math.max(3,r0),r1,36,144,band.height,seed,age,y0,y1)||radialSector(b,o,axis,Math.max(3,r0),r1,216,324,band.height,seed+5,age,y0,y1));
    }
    private static double angle(Vec3 p,Vec3 o,Vec3 d){double a=Math.toDegrees(Math.atan2(BossGeometry.across(p,o,d),BossGeometry.along(p,o,d)));return (a+360)%360;}
    private static double wrap(double a){return a-Math.floor((a+180)/360)*360;}
    private static boolean radialSector(AABB b,Vec3 o,Vec3 d,double lo,double hi,double start,double end,double ht,int seed,double age,double y0,double y1){
        if(hi-lo<.001)return false;double center=angle(b.getCenter(),o,d),mn=0,mx=0;boolean surrounds=o.x>=b.minX&&o.x<=b.maxX&&o.z>=b.minZ&&o.z<=b.maxZ;
        for(double x:new double[]{b.minX,b.maxX})for(double z:new double[]{b.minZ,b.maxZ}){double delta=wrap(angle(new Vec3(x,o.y,z),o,d)-center);mn=Math.min(mn,delta);mx=Math.max(mx,delta);}
        for(int shift=-1;shift<=1;shift++){double s=start+shift*360,e=end+shift*360,a=surrounds?s:Math.max(s,center+mn),c=surrounds?e:Math.min(e,center+mx);if(c<a)continue;int samples=surrounds?24:Math.max(5,Math.min(14,(int)Math.ceil((c-a)/2.0)+1));
            for(int j=0;j<=samples;j++){double theta=a+(c-a)*j/samples,canonical=theta-shift*360;double[] hit=rayRect(o,BossGeometry.rotate(d,theta),b,lo,hi);if(hit==null)continue;double h=radialHeight(ht,start,end,canonical,seed,age);
                if(profileRect(hit[0],hit[1],y0,y1,lo,hi,h,canonical*.12,seed,age))return true;}}
        return false;
    }
    private static double[] rayRect(Vec3 o,Vec3 d,AABB b,double lo,double hi){double a=lo,c=hi;
        if(Math.abs(d.x)<1e-9){if(o.x<b.minX||o.x>b.maxX)return null;}else{double u=(b.minX-o.x)/d.x,v=(b.maxX-o.x)/d.x;a=Math.max(a,Math.min(u,v));c=Math.min(c,Math.max(u,v));}
        if(Math.abs(d.z)<1e-9){if(o.z<b.minZ||o.z>b.maxZ)return null;}else{double u=(b.minZ-o.z)/d.z,v=(b.maxZ-o.z)/d.z;a=Math.max(a,Math.min(u,v));c=Math.min(c,Math.max(u,v));}return a<=c?new double[]{a,c}:null;
    }
    private static boolean profileRect(double x0,double x1,double y0,double y1,double back,double lead,double h,double lane,int seed,double age){double[] x=new double[PX.length],y=new double[PY.length];double span=lead-back;
        for(int k=0;k<x.length;k++){x[k]=back+span*profileX(k,lane,seed,age);y[k]=profileY(h,k,lane,seed,age);}for(int k=0;k<x.length;k++){int n=(k+1)%x.length;if(x[k]>=x0&&x[k]<=x1&&y[k]>=y0&&y[k]<=y1)return true;if(segmentRect(x[k],y[k],x[n],y[n],x0,x1,y0,y1))return true;}
        return inside(x,y,x0,y0)||inside(x,y,x0,y1)||inside(x,y,x1,y0)||inside(x,y,x1,y1);
    }
    private static boolean inside(double[] xs,double[] ys,double x,double y){boolean inside=false;for(int i=0,j=xs.length-1;i<xs.length;j=i++)if((ys[i]>y)!=(ys[j]>y)&&x<(xs[j]-xs[i])*(y-ys[i])/(ys[j]-ys[i])+xs[i])inside=!inside;return inside;}
    private static boolean segmentRect(double ax,double ay,double bx,double by,double x0,double x1,double y0,double y1){
        double lo=0,hi=1,dx=bx-ax,dy=by-ay;
        if(Math.abs(dx)<1e-9){if(ax<x0||ax>x1)return false;}else{double u=(x0-ax)/dx,v=(x1-ax)/dx;lo=Math.max(lo,Math.min(u,v));hi=Math.min(hi,Math.max(u,v));}
        if(Math.abs(dy)<1e-9){if(ay<y0||ay>y1)return false;}else{double u=(y0-ay)/dy,v=(y1-ay)/dy;lo=Math.max(lo,Math.min(u,v));hi=Math.min(hi,Math.max(u,v));}
        return lo<=hi;
    }
}
