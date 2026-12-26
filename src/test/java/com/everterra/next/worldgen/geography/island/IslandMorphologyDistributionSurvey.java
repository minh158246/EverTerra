package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

public final class IslandMorphologyDistributionSurvey {
    private static final long CELL_SALT=0x243F6A8885A308D3L, SHAPE_SALT=0x13198A2E03707344L;
    private static final long AXIS_SALT=0xA4093822299F31D0L, CANDIDATE_SALT=0x082EFA98EC4E6C89L;
    private static final long MODE_SALT=0x452821E638D01377L, TECTONIC_SALT=0x6A09E667F3BCC909L;
    private static final long[] SEEDS={123456789L,987654321L,20261112L,8675309L,314159265L};
    private static final double[] THRESHOLDS={0.025,0.075};
    private static final int CANDIDATES=24, ANGLES=128, ITERATIONS=5;
    private IslandMorphologyDistributionSurvey(){}

    public static void main(String[] args) {
        GeographyConfig cfg=GeographyConfig.defaults();
        System.out.println("ISLAND MORPHOLOGY DISTRIBUTION SURVEY");
        System.out.println("Seeds="+Arrays.toString(SEEDS)+" thresholds="+Arrays.toString(THRESHOLDS));
        System.out.println("Exact production anchor selection, component radii, and noise equation are reconstructed.");
        System.out.println("Per-component contour metrics use 128 angular samples and 5 fixed-point iterations.");
        System.out.println("Group envelope metrics are geometric bounds, not rasterized land or polygon unions.");
        System.out.println("No production source modified.");
        for(double threshold:THRESHOLDS) {
            Totals aggregate=new Totals();
            System.out.printf("%n========== THRESHOLD %.3f ==========%n",threshold);
            for(long seed:SEEDS) {
                Totals t=run(seed,cfg,threshold);
                aggregate.merge(t);
                System.out.printf("SEED %d groups=%d hotspot=%d trench=%d ridge=%d%n",
                    seed,t.groups,t.types[0],t.types[1],t.types[2]);
                printSection("GROUP",t.groupAll);
                printSection("MAIN COMPONENT",t.mainAll);
                printSection("SATELLITE COMPONENT",t.satelliteAll);
                for(int i=0;i<3;i++) {
                    System.out.println("  ORIGIN "+new String[]{"HOTSPOT","TRENCH","RIDGE"}[i]);
                    printSection("    GROUP",t.groupByType[i]);
                    printSection("    MAIN",t.mainByType[i]);
                    printSection("    SATELLITES",t.satelliteByType[i]);
                }
            }
            System.out.printf("%nAGGREGATE groups=%d hotspot=%d trench=%d ridge=%d%n",
                aggregate.groups,aggregate.types[0],aggregate.types[1],aggregate.types[2]);
            printSection("GROUP",aggregate.groupAll);
            printSection("MAIN COMPONENT",aggregate.mainAll);
            printSection("SATELLITE COMPONENT",aggregate.satelliteAll);
            for(int i=0;i<3;i++) {
                System.out.println("  ORIGIN "+new String[]{"HOTSPOT","TRENCH","RIDGE"}[i]);
                printSection("    GROUP",aggregate.groupByType[i]);
                printSection("    MAIN",aggregate.mainByType[i]);
                printSection("    SATELLITES",aggregate.satelliteByType[i]);
            }
        }
        System.out.println("\nSURVEY COMPLETE");
    }

    private static void printSection(String name, MetricSet s) {
        System.out.println(name+" n="+s.area.size());
        printMetric("area_km2",s.area);
        printMetric("circularity",s.circularity);
        printMetric("aspect_ratio",s.aspect);
        printMetric("radial_std",s.radialStd);
        printMetric("radial_distortion",s.distortion);
        if(!s.satelliteRatio.isEmpty()) printMetric("satellite_main_area_ratio",s.satelliteRatio);
        if(!s.envelopeAspect.isEmpty()) printMetric("group_envelope_aspect",s.envelopeAspect);
    }

    private static void printMetric(String label,List<Double> values) {
        if(values.isEmpty()) { System.out.println("      "+label+" no-data"); return; }
        double[] a=values.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        System.out.printf(Locale.ROOT,
            "      %-27s min=%9.4f p10=%9.4f p25=%9.4f p50=%9.4f p75=%9.4f p90=%9.4f max=%9.4f mean=%9.4f%n",
            label,a[0],q(a,.10),q(a,.25),q(a,.50),q(a,.75),q(a,.90),a[a.length-1],mean(a));
    }
    private static double q(double[] a,double p) {
        double x=(a.length-1)*p; int lo=(int)Math.floor(x),hi=(int)Math.ceil(x);
        return a[lo]+(a[hi]-a[lo])*(x-lo);
    }
    private static double mean(double[] a) {
        double s=0; for(double v:a)s+=v; return s/a.length;
    }

    private static Totals run(long worldSeed,GeographyConfig cfg,double threshold) {
        GeographyEngine engine=new GeographyEngine(worldSeed,cfg);
        long islandSeed=engine.seeds().islandSeed();
        TectonicPlateGenerator tect=new TectonicPlateGenerator(
            engine.seeds().oceanSeed()^TECTONIC_SALT,cfg.oceanBasinSizeKm()*1000.0*.62);
        double size=cfg.islandSizeKm()*1000.0,cellSize=size*2.8;
        Totals out=new Totals();
        for(long cz=-40;cz<=40;cz++) for(long cx=-40;cx<=40;cx++) {
            long cellHash=hash(islandSeed^CELL_SALT,cx,cz);
            if(unit(cellHash)>=cfg.islandDensity()) continue;
            long sh=hash(cellHash^SHAPE_SALT,cx,cz);
            double mode=unit(hash(sh^MODE_SALT,cx,cz));
            String type; double ax,az,tx,tz;
            if(mode<.50) {
                type="HOTSPOT";
                double[] h=hotspot(cx,cz,sh,cellSize); ax=h[0];az=h[1];tx=h[2];tz=h[3];
            } else {
                boolean trenchMode=mode<.80;
                double best=Double.NEGATIVE_INFINITY,bx=0,bz=0,btx=0,btz=1;
                for(int c=0;c<CANDIDATES;c++) {
                    long ch=hash(sh^CANDIDATE_SALT,cx+c,cz-c);
                    double x=(cx+.08+unit(ch)*.84)*cellSize;
                    double z=(cz+.08+unit(ch^0x9E3779B97F4A7C15L)*.84)*cellSize;
                    TectonicPlateGenerator.Sample sample=tect.sample((int)Math.round(x),(int)Math.round(z));
                    double score=trenchMode?sample.trenchFactor():sample.ridgeFactor();
                    if(score>best) {
                        best=score;bx=x;bz=z;btx=-sample.boundaryNormalZ();btz=sample.boundaryNormalX();
                        if(btx<0||(btx==0&&btz<0)){btx=-btx;btz=-btz;}
                    }
                }
                if(best<threshold) {
                    type="HOTSPOT";
                    double[] h=hotspot(cx,cz,sh,cellSize);ax=h[0];az=h[1];tx=h[2];tz=h[3];
                } else {
                    type=trenchMode?"TRENCH":"RIDGE";ax=bx;az=bz;tx=btx;tz=btz;
                }
            }
            int ti=type.equals("HOTSPOT")?0:type.equals("TRENCH")?1:2;
            out.groups++;out.types[ti]++;
            Component[] parts=new Component[3];
            for(int p=0;p<3;p++) {
                long ph=hash(sh^(0xD1B54A32D192ED03L*(p+1L)),cx+p,cz-p);
                double offset=p==0?0:(p==1?-1:1)*size*(.22+unit(ph)*.12);
                double rx=p==0?size*(.19+unit(ph)*.10):size*(.07+unit(ph)*.075);
                double rz=p==0?size*(.13+unit(ph^0x94D049BB133111EBL)*.08)
                    :size*(.05+unit(ph^0x94D049BB133111EBL)*.065);
                parts[p]=contour(rx,rz,tx,tz,ph,size*.12,offset);
                (p==0?out.mainAll:out.satelliteAll).add(parts[p].shape);
                (p==0?out.mainByType[ti]:out.satelliteByType[ti]).add(parts[p].shape);
            }
            double mainArea=parts[0].shape.area;
            double satelliteArea=parts[1].shape.area+parts[2].shape.area;
            double minAlong=Double.POSITIVE_INFINITY,maxAlong=Double.NEGATIVE_INFINITY,maxAcross=0;
            for(Component c:parts) {
                minAlong=Math.min(minAlong,c.offset-c.radiusAlong);
                maxAlong=Math.max(maxAlong,c.offset+c.radiusAlong);
                maxAcross=Math.max(maxAcross,c.radiusAcross);
            }
            double envelopeAspect=(maxAlong-minAlong)/(2*maxAcross);
            GroupMetric gm=new GroupMetric(mainArea+satelliteArea,
                satelliteArea/mainArea,envelopeAspect);
            out.groupAll.add(gm);out.groupByType[ti].add(gm);
        }
        return out;
    }

    private static Component contour(double rx,double rz,double axisX,double axisZ,
                                     long partHash,double scale,double offset) {
        double[] px=new double[ANGLES],pz=new double[ANGLES],radial=new double[ANGLES];
        for(int i=0;i<ANGLES;i++) {
            double a=2*Math.PI*i/ANGLES,wx=Math.cos(a),wz=Math.sin(a);
            double lx=wx*axisX+wz*axisZ,lz=-wx*axisZ+wz*axisX;
            double base=1.0/Math.sqrt((lx*lx)/(rx*rx)+(lz*lz)/(rz*rz));
            double r=base;
            for(int k=0;k<ITERATIONS;k++) r=base*(1.0+noise(wx*r,wz*r,scale,partHash)*.10);
            px[i]=wx*r;pz[i]=wz*r;radial[i]=r/base;
        }
        double twiceArea=0,perimeter=0,mean=0;
        double minAlong=Double.POSITIVE_INFINITY,maxAlong=Double.NEGATIVE_INFINITY;
        double minAcross=Double.POSITIVE_INFINITY,maxAcross=Double.NEGATIVE_INFINITY;
        double mx=0,mz=0;
        for(int i=0;i<ANGLES;i++){mx+=px[i];mz+=pz[i];}
        mx/=ANGLES;mz/=ANGLES;
        double xx=0,zz=0,xz=0;
        for(int i=0;i<ANGLES;i++) {
            int j=(i+1)%ANGLES;
            twiceArea+=px[i]*pz[j]-px[j]*pz[i];
            perimeter+=Math.hypot(px[j]-px[i],pz[j]-pz[i]);
            mean+=radial[i];
            double lx=px[i]*axisX+pz[i]*axisZ, lz=-px[i]*axisZ+pz[i]*axisX;
            minAlong=Math.min(minAlong,lx);maxAlong=Math.max(maxAlong,lx);
            minAcross=Math.min(minAcross,lz);maxAcross=Math.max(maxAcross,lz);
            double dx=px[i]-mx,dz=pz[i]-mz;
            xx+=dx*dx;zz+=dz*dz;xz+=dx*dz;
        }
        double area=Math.abs(twiceArea)*.5,meanD=mean/ANGLES,var=0;
        for(double v:radial)var+=(v-meanD)*(v-meanD);
        double std=Math.sqrt(var/ANGLES),circ=4*Math.PI*area/(perimeter*perimeter);
        double tr=xx+zz,disc=Math.sqrt(Math.max(0,(xx-zz)*(xx-zz)+4*xz*xz));
        double l1=(tr+disc)*.5,l2=Math.max(1e-12,(tr-disc)*.5);
        double aspect=Math.sqrt(l1/l2);
        Shape shape=new Shape(area/1e6,perimeter/1000.0,circ,aspect,std,meanD);
        double alongRadius=Math.max(Math.abs(minAlong),Math.abs(maxAlong));
        double acrossRadius=Math.max(Math.abs(minAcross),Math.abs(maxAcross));
        return new Component(shape,offset,alongRadius,acrossRadius);
    }

    private static double noise(double x,double z,double scale,long seed) {
        long x0=(long)Math.floor(x/scale),z0=(long)Math.floor(z/scale);
        double fx=fade(x/scale-x0),fz=fade(z/scale-z0);
        double a=signed(hash(seed,x0,z0)),b=signed(hash(seed,x0+1,z0));
        double c=signed(hash(seed,x0,z0+1)),d=signed(hash(seed,x0+1,z0+1));
        return lerp(lerp(a,b,fx),lerp(c,d,fx),fz);
    }
    private static double fade(double v){return v*v*v*(v*(v*6-15)+10);}
    private static double lerp(double a,double b,double t){return a+(b-a)*t;}
    private static double[] hotspot(long cx,long cz,long sh,double cs) {
        double x=(cx+.22+unit(hash(sh^0x9E3779B97F4A7C15L,cx,cz))*.56)*cs;
        double z=(cz+.22+unit(hash(sh^0xC2B2AE3D27D4EB4FL,cz,cx))*.56)*cs;
        double a=unit(hash(sh^AXIS_SALT,cx,cz))*Math.PI;
        return new double[]{x,z,Math.cos(a),Math.sin(a)};
    }
    private static long hash(long b,long x,long z){return mix64(b^(x*0x9E3779B97F4A7C15L)^(z*0xC2B2AE3D27D4EB4FL));}
    private static long mix64(long v){v=(v^(v>>>30))*0xBF58476D1CE4E5B9L;v=(v^(v>>>27))*0x94D049BB133111EBL;return v^(v>>>31);}
    private static double unit(long v){return (v>>>11)*0x1.0p-53;}
    private static double signed(long v){return unit(v)*2-1;}

    private record Shape(double area,double perimeter,double circularity,double aspect,double radialStd,double distortion){}
    private record Component(Shape shape,double offset,double radiusAlong,double radiusAcross){}
    private record GroupMetric(double area,double satelliteRatio,double envelopeAspect){}

    private static final class MetricSet {
        final List<Double> area=new ArrayList<>(),circularity=new ArrayList<>(),aspect=new ArrayList<>(),
            radialStd=new ArrayList<>(),distortion=new ArrayList<>(),satelliteRatio=new ArrayList<>(),
            envelopeAspect=new ArrayList<>();
        void add(Shape s){area.add(s.area);circularity.add(s.circularity);aspect.add(s.aspect);
            radialStd.add(s.radialStd);distortion.add(s.distortion);}
        void add(GroupMetric g){area.add(g.area);satelliteRatio.add(g.satelliteRatio);envelopeAspect.add(g.envelopeAspect);}
        void merge(MetricSet s){area.addAll(s.area);circularity.addAll(s.circularity);aspect.addAll(s.aspect);
            radialStd.addAll(s.radialStd);distortion.addAll(s.distortion);
            satelliteRatio.addAll(s.satelliteRatio);envelopeAspect.addAll(s.envelopeAspect);}
    }
    private static final class Totals {
        int groups;int[] types=new int[3];
        MetricSet groupAll=new MetricSet(),mainAll=new MetricSet(),satelliteAll=new MetricSet();
        MetricSet[] groupByType={new MetricSet(),new MetricSet(),new MetricSet()};
        MetricSet[] mainByType={new MetricSet(),new MetricSet(),new MetricSet()};
        MetricSet[] satelliteByType={new MetricSet(),new MetricSet(),new MetricSet()};
        void merge(Totals t){groups+=t.groups;for(int i=0;i<3;i++){types[i]+=t.types[i];
            groupByType[i].merge(t.groupByType[i]);mainByType[i].merge(t.mainByType[i]);
            satelliteByType[i].merge(t.satelliteByType[i]);}
            groupAll.merge(t.groupAll);mainAll.merge(t.mainAll);satelliteAll.merge(t.satelliteAll);}
    }
}
