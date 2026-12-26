package com.everterra.next.worldgen.geography.terrain;

import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.lang.reflect.Method;
import java.util.*;

/** Read-only fine-grid plate-pair diagnostic. Does not modify production code. */
public final class TectonicBoundaryFineGridDiagnostics {
    static final double SCALE=5_580_000.0, WIDTH=SCALE*0.055;
    static final int RADIUS=300_000, STEP=10_000, SIDE=61;
    static final Spot[] SPOTS={
        new Spot(123456789L,9700000,-5950000,"boundary-jump"),
        new Spot(123456789L,6250000,2800000,"normal-turn"),
        new Spot(987654321L,-11000000,4450000,"boundary-jump"),
        new Spot(987654321L,5150000,-500000,"normal-turn"),
        new Spot(20261112L,3650000,4300000,"boundary-jump"),
        new Spot(20261112L,9650000,550000,"normal-turn"),
        new Spot(8675309L,-5050000,-9700000,"boundary-jump"),
        new Spot(8675309L,-7050000,6600000,"normal-turn"),
        new Spot(314159265L,-4350000,4550000,"normal-turn"),
        new Spot(314159265L,-4450000,4500000,"normal-turn")
    };
    private TectonicBoundaryFineGridDiagnostics(){}

    public static void main(String[] args)throws Exception{
        Access api=new Access();
        System.out.printf("FINE GRID: scale=%.0f boundaryWidth=%.0f radius=%d step=%d grid=%dx%d spots=%d%n",SCALE,WIDTH,RADIUS,STEP,SIDE,SIDE,SPOTS.length);
        System.out.println("Plate pair IDs are canonical cell coordinates; A/B swaps are ignored.");
        for(Spot s:SPOTS) run(s,api);
    }
    static void run(Spot s,Access api)throws Exception{
        long seed=s.worldSeed^0x6A09E667F3BCC909L;
        TectonicPlateGenerator gen=new TectonicPlateGenerator(seed,SCALE);
        Data[][] g=new Data[SIDE][SIDE];
        List<Edge> bj=new ArrayList<>(),mj=new ArrayList<>(),nj=new ArrayList<>();
        int invalid=0,pairChanges=0; double formulaError=0;
        for(int iz=0;iz<SIDE;iz++)for(int ix=0;ix<SIDE;ix++){
            int x=s.x-RADIUS+ix*STEP,z=s.z-RADIUS+iz*STEP;
            Data d=api.sample(gen,seed,x,z);g[iz][ix]=d;
            if(!Double.isFinite(d.b+d.r+d.t+d.tr+d.nx+d.nz))invalid++;
            formulaError=Math.max(formulaError,Math.abs(d.b-d.actual.boundaryFactor()));
            formulaError=Math.max(formulaError,Math.abs(d.r-d.actual.ridgeFactor()));
            formulaError=Math.max(formulaError,Math.abs(d.t-d.actual.trenchFactor()));
            formulaError=Math.max(formulaError,Math.abs(d.tr-d.actual.transformFactor()));
        }
        for(int z=0;z<SIDE;z++)for(int x=0;x<SIDE;x++){
            if(x+1<SIDE){if(!g[z][x].pair.equals(g[z][x+1].pair))pairChanges++;count(g[z][x],g[z][x+1],"X",bj,mj,nj);}
            if(z+1<SIDE){if(!g[z][x].pair.equals(g[z+1][x].pair))pairChanges++;count(g[z][x],g[z+1][x],"Z",bj,mj,nj);}
        }
        for(List<Edge> list:List.of(bj,mj,nj))list.sort(Comparator.comparingDouble(Edge::severity).reversed());
        System.out.printf("%nSEED=%d generator=%d kind=%s center=(%d,%d)%n",s.worldSeed,seed,s.kind,s.x,s.z);
        System.out.printf("samples=%d invalid=%d maxFormulaError=%.3e edges=%d%n",SIDE*SIDE,invalid,formulaError,2*SIDE*(SIDE-1));
        System.out.printf("pair changes=%d | B jumps >.20=%d | motion jumps >.20=%d | normal turns >35deg (B>=.20)=%d%n",pairChanges,bj.size(),mj.size(),nj.size());
        print("BOUNDARY",bj);print("MOTION",mj);print("NORMAL",nj);
        System.out.println("CENTER CROSS (z=center; every 3rd point):");
        for(int x=0;x<SIDE;x+=3){Data d=g[SIDE/2][x];System.out.printf(" x=%d B=%.3f R=%.3f T=%.3f X=%.3f N=(%+.2f,%+.2f) pair=%s%n",d.x,d.b,d.r,d.t,d.tr,d.nx,d.nz,d.pair);}
    }
    static void count(Data a,Data b,String axis,List<Edge> bj,List<Edge> mj,List<Edge> nj){
        double db=Math.abs(a.b-b.b),dm=Math.max(Math.abs(a.r-b.r),Math.max(Math.abs(a.t-b.t),Math.abs(a.tr-b.tr)));
        double dot=Math.max(-1,Math.min(1,Math.abs(a.nx*b.nx+a.nz*b.nz)));
        double dn=Math.toDegrees(Math.acos(dot)); Edge e=new Edge(axis,a,b,db,dm,dn);
        if(!a.pair.equals(b.pair)){} // pair changes are summarized separately below
        if(db>.20)bj.add(e);if(dm>.20)mj.add(e);if(a.b>=.20&&b.b>=.20&&dn>35)nj.add(e);
    }
    static void print(String name,List<Edge> list){
        System.out.printf("%s TOP (%d exceedances):%n",name,list.size());
        for(int i=0;i<Math.min(5,list.size());i++){Edge e=list.get(i);Data a=e.a,b=e.b;
            System.out.printf(" %s (%d,%d)->(%d,%d) dB=%.3f dM=%.3f dN=%.1f B %.3f->%.3f R %.3f->%.3f T %.3f->%.3f X %.3f->%.3f pair %s -> %s%n",e.axis,a.x,a.z,b.x,b.z,e.db,e.dm,e.dn,a.b,b.b,a.r,b.r,a.t,b.t,a.tr,b.tr,a.pair,b.pair);
        }
    }
    record Spot(long worldSeed,int x,int z,String kind){}
    record Pair(long ax,long az,long bx,long bz){static Pair of(long x,long z,long u,long v){return x<u||(x==u&&z<=v)?new Pair(x,z,u,v):new Pair(u,v,x,z);}}
    record Data(int x,int z,TectonicPlateGenerator.Sample actual,double b,double r,double t,double tr,double nx,double nz,Pair pair){}
    record Edge(String axis,Data a,Data b,double db,double dm,double dn){double severity(){return Math.max(db,Math.max(dm,dn/90));}}

    static final class Access{
        final Method create,power,gradient,noise,cx,cz,vx,vz;
        Access()throws Exception{
            Class<?> gc=TectonicPlateGenerator.class;
            create=gc.getDeclaredMethod("createPlate",long.class,long.class);
            noise=gc.getDeclaredMethod("valueNoise",double.class,double.class,long.class);
            Class<?> pc=Class.forName("com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator$Plate");
            power=pc.getDeclaredMethod("powerDistance",double.class,double.class);gradient=pc.getDeclaredMethod("gradient",double.class,double.class);
            cx=pc.getDeclaredMethod("centerX");cz=pc.getDeclaredMethod("centerZ");vx=pc.getDeclaredMethod("velocityX");vz=pc.getDeclaredMethod("velocityZ");
            for(Method m:new Method[]{create,noise,power,gradient,cx,cz,vx,vz})m.setAccessible(true);
        }
        double noise(double x,double z,long seed)throws Exception{return (double)noise.invoke(null,x,z,seed);}
        Data sample(TectonicPlateGenerator gen,long seed,int x,int z)throws Exception{
            var actual=gen.sample(x,z);double bs=SCALE*2.2,ds=SCALE*.85;
            double wx=noise(x/bs,z/bs,seed^0x243F6A8885A308D3L)*.72+noise(x/ds,z/ds,seed^0xBE5466CF34E90C6CL)*.28;
            double wz=noise(x/bs,z/bs,seed^0x13198A2E03707344L)*.72+noise(x/ds,z/ds,seed^0xC0AC29B7C97C50DDL)*.28;
            double px=x+wx*SCALE*.20,pz=z+wz*SCALE*.20;long gx=(long)Math.floor(px/SCALE),gz=(long)Math.floor(pz/SCALE);
            Object n=null,q=null;double np=Double.POSITIVE_INFINITY,qp=Double.POSITIVE_INFINITY;long nx=0,nz=0,qx=0,qz=0;
            for(long dz=-2;dz<=2;dz++)for(long dx=-2;dx<=2;dx++){
                long ix=gx+dx,iz=gz+dz;Object p=create.invoke(gen,ix,iz);
                double ox=px-(double)cx.invoke(p),oz=pz-(double)cz.invoke(p),v=(double)power.invoke(p,ox,oz);
                if(v<np){q=n;qp=np;qx=nx;qz=nz;n=p;np=v;nx=ix;nz=iz;}else if(v<qp){q=p;qp=v;qx=ix;qz=iz;}
            }
            double[] a=(double[])gradient.invoke(n,px-(double)cx.invoke(n),pz-(double)cz.invoke(n));
            double[] b=(double[])gradient.invoke(q,px-(double)cx.invoke(q),pz-(double)cz.invoke(q));
            double dx=b[0]-a[0],dz=b[1]-a[1],len=Math.hypot(dx,dz),ux,uz,dist;
            if(len>1e-9){dist=Math.abs(qp-np)/len;ux=-dx/len;uz=-dz/len;}else{dx=(double)cx.invoke(q)-(double)cx.invoke(n);dz=(double)cz.invoke(q)-(double)cz.invoke(n);len=Math.hypot(dx,dz);dist=Math.abs(qp-np)/(2*len);ux=dx/len;uz=dz/len;}
            double boundary=1-smooth(0,WIDTH,dist),rvx=(double)vx.invoke(q)-(double)vx.invoke(n),rvz=(double)vz.invoke(q)-(double)vz.invoke(n),div=rvx*ux+rvz*uz;
            double divM=smooth(.12,.90,div),convM=smooth(.12,.90,-div),ridge=clamp(boundary*divM),trench=clamp(boundary*convM),transform=clamp(boundary*(1-Math.max(divM,convM)));
            return new Data(x,z,actual,boundary,ridge,trench,transform,ux,uz,Pair.of(nx,nz,qx,qz));
        }
    }
    static double smooth(double a,double b,double v){double t=clamp((v-a)/(b-a));return t*t*(3-2*t);}static double clamp(double v){return Math.max(0,Math.min(1,v));}
}
