package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Read-only finite-difference check of the domain-warp Jacobian. */
public final class TectonicWarpJacobianDiagnostics {
    private static final long TARGET_SEED = 20261112L;
    private static final int CX = 334, CZ = 268, RADIUS = 8;
    private static final int GRID_SIZE = 481, STEP = 50_000;
    private static final double FD_STEP = 5_000.0;
    private TectonicWarpJacobianDiagnostics() {}

    public static void main(String[] args) throws Exception {
        GeographyConfig config = GeographyConfig.defaults();
        GeographyEngine engine = new GeographyEngine(TARGET_SEED);
        long seed = engine.seeds().oceanSeed() ^ 0x6A09E667F3BCC909L;
        double scale = config.oceanBasinSizeKm() * 1000.0 * 0.62;
        TectonicPlateGenerator gen = new TectonicPlateGenerator(seed, scale);
        Class<?> gc = TectonicPlateGenerator.class;
        Method create = method(gc, "createPlate", long.class, long.class);
        Method noise = method(gc, "valueNoise", double.class, double.class, long.class);
        Class<?> pc = Class.forName(gc.getName() + "$Plate");
        Method power = method(pc, "powerDistance", double.class, double.class);
        Method grad = method(pc, "gradient", double.class, double.class);
        Method px = method(pc, "centerX"), pz = method(pc, "centerZ");
        Method vx = method(pc, "velocityX"), vz = method(pc, "velocityZ");

        System.out.printf("WARP JACOBIAN DIAGNOSTICS seed=%d scale=%.1f FD_STEP=%.1f%n", TARGET_SEED, scale, FD_STEP);
        System.out.println("Actual=generator.sample; current=0; Jacobian-corrected=J. Columns: actualR, B0/BJ, D0/DJ, R0/RJ, normals.");
        List<Row> rows = new ArrayList<>();
        for (int z= CZ-RADIUS; z<=CZ+RADIUS; z++) for (int x=CX-RADIUS; x<=CX+RADIUS; x++) {
            double wx=(x-GRID_SIZE/2.0)*STEP, wz=(z-GRID_SIZE/2.0)*STEP;
            var actual=gen.sample((int)wx,(int)wz);
            double[] w=map(wx,wz,seed,scale,noise), xp=map(wx+FD_STEP,wz,seed,scale,noise);
            double[] xm=map(wx-FD_STEP,wz,seed,scale,noise), zp=map(wx,wz+FD_STEP,seed,scale,noise);
            double[] zm=map(wx,wz-FD_STEP,seed,scale,noise);
            // J = d(warpedX,warpedZ)/d(worldX,worldZ)
            double j00=(xp[0]-xm[0])/(2*FD_STEP), j01=(zp[0]-zm[0])/(2*FD_STEP);
            double j10=(xp[1]-xm[1])/(2*FD_STEP), j11=(zp[1]-zm[1])/(2*FD_STEP);
            long cellX=(long)Math.floor(w[0]/scale), cellZ=(long)Math.floor(w[1]/scale);
            Object near=null,second=null; double p1=Double.POSITIVE_INFINITY,p2=Double.POSITIVE_INFINITY;
            long nX=0,nZ=0,sX=0,sZ=0;
            for(long dz=-2;dz<=2;dz++) for(long dx=-2;dx<=2;dx++) {
                long qx=cellX+dx,qz=cellZ+dz; Object plate=create.invoke(gen,qx,qz);
                double ox=w[0]-(double)px.invoke(plate), oz=w[1]-(double)pz.invoke(plate);
                double value=(double)power.invoke(plate,ox,oz);
                if(value<p1){second=near;p2=p1;sX=nX;sZ=nZ;near=plate;p1=value;nX=qx;nZ=qz;}
                else if(value<p2){second=plate;p2=value;sX=qx;sZ=qz;}
            }
            double[] gn=(double[])grad.invoke(near,w[0]-(double)px.invoke(near),w[1]-(double)pz.invoke(near));
            double[] gs=(double[])grad.invoke(second,w[0]-(double)px.invoke(second),w[1]-(double)pz.invoke(second));
            double gx=gs[0]-gn[0],gz=gs[1]-gn[1],gl=Math.hypot(gx,gz);
            double n0x=-gx/gl,n0z=-gz/gl;
            // Gradient pullback: J transpose multiplied by gradient in warped space.
            double jgx=j00*gx+j10*gz,jgz=j01*gx+j11*gz,jgl=Math.hypot(jgx,jgz);
            double njx=-jgx/jgl,njz=-jgz/jgl;
            double bd0=Math.abs(p2-p1)/gl,bdj=Math.abs(p2-p1)/jgl;
            double b0=1-smooth(0,scale*.055,bd0),bj=1-smooth(0,scale*.055,bdj);
            double rvx=(double)vx.invoke(second)-(double)vx.invoke(near);
            double rvz=(double)vz.invoke(second)-(double)vz.invoke(near);
            double d0=rvx*n0x+rvz*n0z,dj=rvx*njx+rvz*njz;
            double r0=clamp(b0*smooth(.12,.90,d0)),rj=clamp(bj*smooth(.12,.90,dj));
            rows.add(new Row(x,z,actual.ridgeFactor(),b0,bj,d0,dj,r0,rj,n0x,n0z,njx,njz,nX,nZ,sX,sZ));
        }
        System.out.println("x,z | actualR | B0/BJ | D0/DJ | R0/RJ | N0 -> NJ | plate pair");
        for(Row r:rows) System.out.printf("(%d,%d) | %.4f | %.4f/%.4f | %+.4f/%+.4f | %.4f/%.4f | (%+.3f,%+.3f)->(%+.3f,%+.3f) | (%d,%d)/(%d,%d)%n",
            r.x,r.z,r.actual,r.b0,r.bj,r.d0,r.dj,r.r0,r.rj,r.n0x,r.n0z,r.njx,r.njz,r.ncx,r.ncz,r.scx,r.scz);
        System.out.println("\n--- CENTER VERTICAL CROSS ---");
        rows.stream().filter(r->r.x==CX).sorted(Comparator.comparingInt(r->r.z)).forEach(r->System.out.printf(
            "z=%d actual=%.4f R0=%.4f RJ=%.4f D0=%+.4f DJ=%+.4f N0=(%+.3f,%+.3f) NJ=(%+.3f,%+.3f)%n",
            r.z,r.actual,r.r0,r.rj,r.d0,r.dj,r.n0x,r.n0z,r.njx,r.njz));
        System.out.println("\n--- CENTER HORIZONTAL CROSS ---");
        rows.stream().filter(r->r.z==CZ).sorted(Comparator.comparingInt(r->r.x)).forEach(r->System.out.printf(
            "x=%d actual=%.4f R0=%.4f RJ=%.4f D0=%+.4f DJ=%+.4f N0=(%+.3f,%+.3f) NJ=(%+.3f,%+.3f)%n",
            r.x,r.actual,r.r0,r.rj,r.d0,r.dj,r.n0x,r.n0z,r.njx,r.njz));
        System.out.println("\nNOTE: If corrected values change materially, repeat with FD_STEP=1000 and 10000 to check stability.");
    }
    private static Method method(Class<?> c,String n,Class<?>... p)throws Exception{Method m=c.getDeclaredMethod(n,p);m.setAccessible(true);return m;}
    private static double[] map(double x,double z,long seed,double scale,Method noise)throws Exception{
        double broad=scale*2.2,detail=scale*.85;
        double bx=(double)noise.invoke(null,x/broad,z/broad,seed^0x243F6A8885A308D3L);
        double bz=(double)noise.invoke(null,x/broad,z/broad,seed^0x13198A2E03707344L);
        double dx=(double)noise.invoke(null,x/detail,z/detail,seed^0xBE5466CF34E90C6CL);
        double dz=(double)noise.invoke(null,x/detail,z/detail,seed^0xC0AC29B7C97C50DDL);
        return new double[]{x+(bx*.72+dx*.28)*scale*.20,z+(bz*.72+dz*.28)*scale*.20};
    }
    private static double smooth(double a,double b,double v){double t=clamp((v-a)/(b-a));return t*t*(3-2*t);}
    private static double clamp(double v){return Math.max(0,Math.min(1,v));}
    private record Row(int x,int z,double actual,double b0,double bj,double d0,double dj,double r0,double rj,
        double n0x,double n0z,double njx,double njz,long ncx,long ncz,long scx,long scz){}
}
