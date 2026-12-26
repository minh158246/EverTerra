package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.io.*;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** V87 diagnostic only. Reflectively reads the real private Plate records; production is untouched. */
public final class IslandMacroNetworkExperimentV87 {
    private static final long TECT=0x6A09E667F3BCC909L;
    private static final int[] ALONG={0,5,10,20,40,80,160,320,400};
    private static final int[] CROSS={5,15,30};
    static final J[] JUNCTIONS={
        new J(20261126L,"RIDGE",18220.24,17585.59,new A(28,179.4144973704),new A(51,344.4536414307),new A(125,131.9339916911)),
        new J(20261201L,"TRENCH",21318.41,10548.93,new A(0,176.8298015960),new A(87,305.0803013621),new A(147,80.2189409408)),
        new J(27182818L,"TRENCH",26548.89,306.98,new A(8,42.0345299667),new A(157,192.9746851628),new A(166,277.8404584633)),
        new J(16180339L,"RIDGE",494.95,21590.53,new A(49,117.6555427579),new A(152,223.1439415706),new A(153,325.9886080601)),
        new J(16180339L,"RIDGE",-245.37,23003.29,new A(49,297.6555427579),new A(96,89.7920077358),new A(97,150.8645689517)),
        new J(86753090L,"TRENCH",7673.42,-5335.95,new A(42,349.5235779385),new A(71,213.1262173464),new A(145,119.9416860625))
    };

    public static void main(String[] args) throws Exception {
        Path out=Path.of("V87_RESULTS.txt").toAbsolutePath(); PrintStream console=System.out;
        try(PrintStream file=new PrintStream(Files.newOutputStream(out,StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING),true,StandardCharsets.UTF_8);
            PrintStream tee=new PrintStream(new Tee(console,file),true,StandardCharsets.UTF_8)){
            System.setOut(tee); try{run();}finally{tee.flush();System.setOut(console);}
        }
        console.println("V87 results saved to: "+out);
    }

    private static void run() throws Exception {
        GeographyConfig cfg=GeographyConfig.defaults();
        System.out.println("V87 PLATE IDENTITY + RELATIVE MOTION + TRIPLE JUNCTION | DIAGNOSTIC ONLY");
        System.out.println("Plate ID is deterministic generator cell (cellX,cellZ); velocities are native generator units.");
        for(J j:JUNCTIONS){
            TectonicPlateGenerator t=generator(j.seed,cfg);
            Inspector in=new Inspector(t);
            System.out.printf(Locale.ROOT,"%nV87_JUNCTION_BEGIN seed=%d type=%s center=(%.2f,%.2f)km%n",j.seed,j.type,j.x,j.z);
            List<R> results=new ArrayList<>();
            for(A arm:j.arms) results.add(auditArm(t,in,j,arm));
            classify(j,results);
            System.out.println("V87_JUNCTION_END");
        }
        System.out.println("V87 COMPLETE");
    }

    static TectonicPlateGenerator generator(long seed, GeographyConfig cfg) {
        GeographyEngine engine = new GeographyEngine(seed, cfg);
        return new TectonicPlateGenerator(engine.seeds().oceanSeed() ^ TECT, cfg.oceanBasinSizeKm() * 1000 * .62);
    }

    private static R auditArm(TectonicPlateGenerator t,Inspector in,J j,A arm)throws Exception{
        double rad=Math.toRadians(arm.bearing),ux=Math.cos(rad),uz=Math.sin(rad);
        List<String> pairs=new ArrayList<>(); List<Double> divs=new ArrayList<>(),ridges=new ArrayList<>(),trenches=new ArrayList<>();
        System.out.printf(Locale.ROOT,"%nV87_ARM_BEGIN chain=%d bearing=%.3fdeg%n",arm.id,arm.bearing);
        for(int km:ALONG){
            double x=(j.x+ux*km)*1000,z=(j.z+uz*km)*1000;
            Plate p=in.sample(x,z); TectonicPlateGenerator.Sample f=t.sample((int)Math.round(x),(int)Math.round(z));
            pairs.add(p.key); if(km>=20){divs.add(p.div);ridges.add(f.ridgeFactor());trenches.add(f.trenchFactor());}
            System.out.printf(Locale.ROOT,"V87_ARM_POINT seed=%d chain=%d alongKm=%d pair=%s plateA=%s plateB=%s vA=(%.5f,%.5f) vB=(%.5f,%.5f) rel=(%.5f,%.5f) normal=(%.5f,%.5f) divergence=%.5f motion=%s boundary=%.5f ridge=%.5f trench=%.5f%n",
                j.seed,arm.id,km,p.key,p.a.id,p.b.id,p.a.vx,p.a.vz,p.b.vx,p.b.vz,p.rvx,p.rvz,p.nx,p.nz,p.div,motion(p.div),f.boundaryFactor(),f.ridgeFactor(),f.trenchFactor());
            if(km==25||km==100||km==300){
                double nx=f.boundaryNormalX(),nz=f.boundaryNormalZ();
                for(int c:CROSS)for(int sign:new int[]{-1,1}){
                    double sx=x+sign*nx*c*1000.0,sz=z+sign*nz*c*1000.0;
                    Plate q=in.sample(sx,sz); TectonicPlateGenerator.Sample sf=t.sample((int)Math.round(sx),(int)Math.round(sz));
                    System.out.printf(Locale.ROOT,"V87_TWO_SIDED chain=%d alongKm=%d crossKm=%+d pair=%s divergence=%.5f motion=%s ridge=%.5f trench=%.5f%n",arm.id,km,sign*c,q.key,q.div,motion(q.div),sf.ridgeFactor(),sf.trenchFactor());
                }
            }
        }
        String pair=mode(pairs.subList(3,pairs.size())); double d=mean(divs);
        String actual=motion(d),expected=j.type.equals("RIDGE")?"DIVERGENT":"CONVERGENT";
        System.out.printf(Locale.ROOT,"V87_ARM_SUMMARY seed=%d chain=%d modalPair20to400=%s pairSamples=%s meanDivergence20to400=%.5f motion=%s expected=%s motionMatches=%s ridgeMean=%.5f trenchMean=%.5f%n",j.seed,arm.id,pair,pairs,d,actual,expected,actual.equals(expected),mean(ridges),mean(trenches));
        System.out.println("V87_ARM_END"); return new R(arm.id,pair,actual.equals(expected));
    }

    private static void classify(J j,List<R> arms){
        Set<String> pairs=new LinkedHashSet<>(),plates=new LinkedHashSet<>(); Map<String,Integer> degree=new TreeMap<>();
        for(R r:arms){pairs.add(r.pair);String[] ids=r.pair.split("\\|",-1);if(ids.length==2){plates.add(ids[0]);plates.add(ids[1]);degree.merge(ids[0],1,Integer::sum);degree.merge(ids[1],1,Integer::sum);}}
        boolean p3=pairs.size()==3,three=plates.size()==3,deg2=degree.size()==3&&degree.values().stream().allMatch(v->v==2),motion=arms.stream().allMatch(R::motionMatch);
        String verdict=p3&&three&&deg2?(motion?"PLATE_IDENTITY_AND_MOTION_COHERENT_TRIPLE":"PLATE_IDENTITY_COHERENT_MOTION_MISMATCH"):!p3?"DUPLICATED_OR_SHARED_BOUNDARY_PAIR":"NON_CANONICAL_MULTI_PLATE_JUNCTION";
        System.out.printf(Locale.ROOT,"V87_TRIPLE_CLASSIFICATION seed=%d type=%s armPairs=%s uniquePairs=%d plates=%s plateDegrees=%s allMotionMatch=%s verdict=%s%n",j.seed,j.type,arms.stream().map(r->r.id+":"+r.pair).toList(),pairs.size(),plates,degree,motion,verdict);
    }

    private static String motion(double d){return d>=.12?"DIVERGENT":d<=-.12?"CONVERGENT":"TRANSFORM_OR_WEAK";}
    private static String mode(List<String> xs){Map<String,Integer> m=new TreeMap<>();xs.forEach(x->m.merge(x,1,Integer::sum));return m.entrySet().stream().max(Comparator.<Map.Entry<String,Integer>>comparingInt(Map.Entry::getValue).thenComparing(Map.Entry::getKey)).map(Map.Entry::getKey).orElse("NONE");}
    private static double mean(List<Double> xs){return xs.stream().mapToDouble(Double::doubleValue).average().orElse(Double.NaN);}
    record J(long seed,String type,double x,double z,A...arms){}
    record A(int id,double bearing){}
    private record R(int id,String pair,boolean motionMatch){}
    record P(String id,double vx,double vz){}
    record Plate(String key,P a,P b,double rvx,double rvz,double nx,double nz,double div){}

    /** Mirrors sample()'s exact warp and nearest-two search, invoking its private deterministic plate factory. */
    static final class Inspector{
        private static final long WX=0x243F6A8885A308D3L,WZ=0x13198A2E03707344L,DX=0xBE5466CF34E90C6CL,DZ=0xC0AC29B7C97C50DDL;
        final TectonicPlateGenerator g; final long seed; final double scale; final Method noise,factory,power,cx,cz,vx,vz;
        Inspector(TectonicPlateGenerator g)throws Exception{
            this.g=g;Class<?> c=TectonicPlateGenerator.class;
            Field sf=c.getDeclaredField("seed"),pf=c.getDeclaredField("plateScale");sf.setAccessible(true);pf.setAccessible(true);seed=sf.getLong(g);scale=pf.getDouble(g);
            noise=c.getDeclaredMethod("valueNoise",double.class,double.class,long.class);factory=c.getDeclaredMethod("createPlate",long.class,long.class);noise.setAccessible(true);factory.setAccessible(true);
            Class<?> pc=factory.getReturnType();power=pc.getDeclaredMethod("powerDistance",double.class,double.class);cx=pc.getDeclaredMethod("centerX");cz=pc.getDeclaredMethod("centerZ");vx=pc.getDeclaredMethod("velocityX");vz=pc.getDeclaredMethod("velocityZ");
            for(Method m:new Method[]{power,cx,cz,vx,vz})m.setAccessible(true);
        }
        double n(double x,double z,long s)throws Exception{return (double)noise.invoke(null,x,z,s);}
        Plate sample(double x,double z)throws Exception{
            double bs=scale*2.2,ds=scale*.85;
            double wx=.72*n(x/bs,z/bs,seed^WX)+.28*n(x/ds,z/ds,seed^DX);
            double wz=.72*n(x/bs,z/bs,seed^WZ)+.28*n(x/ds,z/ds,seed^DZ);
            double px=x+wx*scale*.20,pz=z+wz*scale*.20;long gx=(long)Math.floor(px/scale),gz=(long)Math.floor(pz/scale);
            P a=null,b=null;String ai=null,bi=null;double ap=Double.POSITIVE_INFINITY,bp=Double.POSITIVE_INFINITY;
            for(long dz0=-2;dz0<=2;dz0++)for(long dx0=-2;dx0<=2;dx0++){
                long ix=gx+dx0,iz=gz+dz0;Object plate=factory.invoke(g,ix,iz);double pcx=(double)cx.invoke(plate),pcz=(double)cz.invoke(plate);
                double score=(double)power.invoke(plate,px-pcx,pz-pcz);P q=new P(ix+":"+iz,(double)vx.invoke(plate),(double)vz.invoke(plate));
                if(score<ap){b=a;bi=ai;bp=ap;a=q;ai=q.id;ap=score;}else if(score<bp){b=q;bi=q.id;bp=score;}
            }
            if(a==null||b==null)throw new IllegalStateException("Missing nearest plate pair");
            TectonicPlateGenerator.Sample f=g.sample((int)Math.round(x),(int)Math.round(z));double nx=f.boundaryNormalX(),nz=f.boundaryNormalZ(),rvx=b.vx-a.vx,rvz=b.vz-a.vz;
            String lo=ai.compareTo(bi)<=0?ai:bi,hi=ai.compareTo(bi)<=0?bi:ai;
            return new Plate(lo+"|"+hi,a,b,rvx,rvz,nx,nz,rvx*nx+rvz*nz);
        }
    }
    private static final class Tee extends OutputStream{final PrintStream a,b;Tee(PrintStream a,PrintStream b){this.a=a;this.b=b;}public void write(int x){a.write(x);b.write(x);}public void flush(){a.flush();b.flush();}public void close(){flush();}}
}
