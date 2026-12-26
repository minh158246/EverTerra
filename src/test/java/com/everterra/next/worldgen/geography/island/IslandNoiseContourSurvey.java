package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

public final class IslandNoiseContourSurvey {
    private static final long CELL_SALT=0x243F6A8885A308D3L, SHAPE_SALT=0x13198A2E03707344L;
    private static final long AXIS_SALT=0xA4093822299F31D0L, CANDIDATE_SALT=0x082EFA98EC4E6C89L;
    private static final long MODE_SALT=0x452821E638D01377L, TECTONIC_SALT=0x6A09E667F3BCC909L;
    private static final long[] SEEDS={123456789L,987654321L,20261112L,8675309L,314159265L};
    private static final double[] THRESHOLDS={0.025,0.075};
    private static final int CANDIDATES=24, ANGLES=128, ITERATIONS=5;
    private IslandNoiseContourSurvey(){}

    public static void main(String[] args){
        GeographyConfig cfg=GeographyConfig.defaults();
        System.out.println("ISLAND NOISE-DISTORTED CONTOUR SURVEY");
        System.out.println("Seeds="+Arrays.toString(SEEDS)+" thresholds="+Arrays.toString(THRESHOLDS));
        System.out.println("Boundary uses exact production noise and ellipse influence equation; contour solved radially.");
        System.out.println("128 angular samples/component; 5 fixed-point iterations per ray. Approximate contour polygon, not Minecraft block raster.");
        System.out.println("No production source modified.");
        for(double threshold:THRESHOLDS){
            Totals all=new Totals();
            System.out.printf("\n========== THRESHOLD %.3f ==========%n",threshold);
            for(long seed:SEEDS){
                Totals t=run(seed,cfg,threshold);all.merge(t);
                System.out.printf("SEED %d groups=%d hotspot=%d trench=%d ridge=%d%n",seed,t.groups,t.types[0],t.types[1],t.types[2]);
                printType("ALL",t.all);printType("MAIN",t.main);printType("SATELLITES",t.satellite);
                printByOriginType(t);
                System.out.printf("  satellite/main contour area=%.4f | mean sum component area=%.1f km2%n",
                    ratio(t.satellite.mean(t.satellite.area),t.main.mean(t.main.area)),(t.groupCount==0?0:t.groupArea/t.groupCount));
            }
            System.out.printf("AGGREGATE groups=%d hotspot=%d trench=%d ridge=%d%n",all.groups,all.types[0],all.types[1],all.types[2]);
            printType("ALL",all.all);printType("MAIN",all.main);printType("SATELLITES",all.satellite);
            printByOriginType(all);
            System.out.printf("  satellite/main contour area=%.4f | mean sum component area=%.1f km2%n",
                ratio(all.satellite.mean(all.satellite.area),all.main.mean(all.main.area)),(all.groupCount==0?0:all.groupArea/all.groupCount));
        }
        System.out.println("\nSURVEY COMPLETE");
    }

    private static void printType(String label,Stats s){
        System.out.printf("  %-10s n=%d area=%.1fkm2 perimeter=%.1fkm circularity=%.3f radialDistortion=%.4f radialStd=%.4f%n",
            label,s.n,s.mean(s.area),s.mean(s.perimeter),s.mean(s.circularity),s.mean(s.distortion),s.mean(s.radialStd));
    }

    private static void printByOriginType(Totals t){
        String[] names={"HOTSPOT","TRENCH","RIDGE"};
        for(int i=0;i<names.length;i++){
            System.out.println("  ORIGIN "+names[i]);
            printType("  ALL",t.byTypeAll[i]);
            printType("  MAIN",t.byTypeMain[i]);
            printType("  SATELLITES",t.byTypeSatellite[i]);
        }
    }

    private static Totals run(long worldSeed,GeographyConfig cfg,double threshold){
        GeographyEngine engine=new GeographyEngine(worldSeed,cfg);long islandSeed=engine.seeds().islandSeed();
        TectonicPlateGenerator tect=new TectonicPlateGenerator(engine.seeds().oceanSeed()^TECTONIC_SALT,cfg.oceanBasinSizeKm()*1000.0*.62);
        double size=cfg.islandSizeKm()*1000.0,cellSize=size*2.8;Totals out=new Totals();
        for(long cz=-40;cz<=40;cz++)for(long cx=-40;cx<=40;cx++){
            long cellHash=hash(islandSeed^CELL_SALT,cx,cz);if(unit(cellHash)>=cfg.islandDensity())continue;
            long sh=hash(cellHash^SHAPE_SALT,cx,cz);double mode=unit(hash(sh^MODE_SALT,cx,cz));
            String type;double ax,az,tx,tz;
            if(mode<.50){type="HOTSPOT";double[] h=hotspot(cx,cz,sh,cellSize);ax=h[0];az=h[1];tx=h[2];tz=h[3];}
            else{
                boolean trenchMode=mode<.80;double best=Double.NEGATIVE_INFINITY,bx=0,bz=0,btx=0,btz=1;
                for(int c=0;c<CANDIDATES;c++){
                    long ch=hash(sh^CANDIDATE_SALT,cx+c,cz-c);
                    double x=(cx+.08+unit(ch)*.84)*cellSize,z=(cz+.08+unit(ch^0x9E3779B97F4A7C15L)*.84)*cellSize;
                    TectonicPlateGenerator.Sample sample=tect.sample((int)Math.round(x),(int)Math.round(z));
                    double score=trenchMode?sample.trenchFactor():sample.ridgeFactor();
                    if(score>best){best=score;bx=x;bz=z;btx=-sample.boundaryNormalZ();btz=sample.boundaryNormalX();
                        if(btx<0||(btx==0&&btz<0)){btx=-btx;btz=-btz;}}
                }
                if(best<threshold){type="HOTSPOT";double[] h=hotspot(cx,cz,sh,cellSize);ax=h[0];az=h[1];tx=h[2];tz=h[3];}
                else{type=trenchMode?"TRENCH":"RIDGE";ax=bx;az=bz;tx=btx;tz=btz;}
            }
            out.groups++;int typeIndex=type.equals("HOTSPOT")?0:type.equals("TRENCH")?1:2;
            out.types[typeIndex]++;
            double[] areas=new double[3];
            for(int p=0;p<3;p++){
                long ph=hash(sh^(0xD1B54A32D192ED03L*(p+1L)),cx+p,cz-p);
                double offset=p==0?0:(p==1?-1:1)*size*(.22+unit(ph)*.12);
                double rx=p==0?size*(.19+unit(ph)*.10):size*(.07+unit(ph)*.075);
                double rz=p==0?size*(.13+unit(ph^0x94D049BB133111EBL)*.08):size*(.05+unit(ph^0x94D049BB133111EBL)*.065);
                double centerX=ax+tx*offset,centerZ=az+tz*offset;
                Shape shape=contour(rx,rz,tx,tz,ph,size*.12);
                areas[p]=shape.area;
                out.all.add(shape);out.byTypeAll[typeIndex].add(shape);
                if(p==0){out.main.add(shape);out.byTypeMain[typeIndex].add(shape);}
                else{out.satellite.add(shape);out.byTypeSatellite[typeIndex].add(shape);}
            }
            // Shape.area is already expressed in km^2; do not divide by 1e6 again.
            out.groupAreaAdd(areas[0]+areas[1]+areas[2]);
        }
        return out;
    }

    private static Shape contour(double rx,double rz,double ax,double az,long partHash,double scale){
        double[] px=new double[ANGLES],pz=new double[ANGLES],radial=new double[ANGLES];
        for(int i=0;i<ANGLES;i++){
            double a=2*Math.PI*i/ANGLES,wx=Math.cos(a),wz=Math.sin(a);
            double lx=wx*ax+wz*az,lz=-wx*az+wz*ax;
            double base=1.0/Math.sqrt((lx*lx)/(rx*rx)+(lz*lz)/(rz*rz));
            double r=base;
            for(int k=0;k<ITERATIONS;k++)r=base*(1.0+noise(wx*r,wz*r,scale,partHash)*.10);
            px[i]=wx*r;pz[i]=wz*r;radial[i]=r/base;
        }
        double twiceArea=0,perimeter=0,mean=0;
        for(int i=0;i<ANGLES;i++){int j=(i+1)%ANGLES;twiceArea+=px[i]*pz[j]-px[j]*pz[i];perimeter+=Math.hypot(px[j]-px[i],pz[j]-pz[i]);mean+=radial[i];}
        double area=Math.abs(twiceArea)*.5,meanD=mean/ANGLES,var=0;
        for(double v:radial)var+=(v-meanD)*(v-meanD);
        double std=Math.sqrt(var/ANGLES),circ=4*Math.PI*area/(perimeter*perimeter);
        return new Shape(area/1.0e6,perimeter/1000.0,circ,meanD,std);
    }

    private static double noise(double x,double z,double scale,long seed){
        long x0=(long)Math.floor(x/scale),z0=(long)Math.floor(z/scale);
        double fx=fade(x/scale-x0),fz=fade(z/scale-z0);
        double a=signed(hash(seed,x0,z0)),b=signed(hash(seed,x0+1,z0));
        double c=signed(hash(seed,x0,z0+1)),d=signed(hash(seed,x0+1,z0+1));
        return lerp(lerp(a,b,fx),lerp(c,d,fx),fz);
    }
    private static double fade(double v){return v*v*v*(v*(v*6-15)+10);}
    private static double lerp(double a,double b,double t){return a+(b-a)*t;}
    private static double[] hotspot(long cx,long cz,long sh,double cs){
        double x=(cx+.22+unit(hash(sh^0x9E3779B97F4A7C15L,cx,cz))*.56)*cs;
        double z=(cz+.22+unit(hash(sh^0xC2B2AE3D27D4EB4FL,cz,cx))*.56)*cs;
        double a=unit(hash(sh^AXIS_SALT,cx,cz))*Math.PI;
        return new double[]{x,z,Math.cos(a),Math.sin(a)};
    }
    private static long hash(long b,long x,long z){return mix64(b^(x*0x9E3779B97F4A7C15L)^(z*0xC2B2AE3D27D4EB4FL));}
    private static long mix64(long v){v=(v^(v>>>30))*0xBF58476D1CE4E5B9L;v=(v^(v>>>27))*0x94D049BB133111EBL;return v^(v>>>31);}
    private static double unit(long v){return (v>>>11)*0x1.0p-53;}
    private static double signed(long v){return unit(v)*2-1;}
    private static double ratio(double a,double b){return b==0?0:a/b;}

    private static final class Stats{
        int n;double area,perimeter,circularity,distortion,radialStd;
        void add(Shape s){n++;area+=s.area;perimeter+=s.perimeter;circularity+=s.circularity;distortion+=s.distortion;radialStd+=s.radialStd;}
        void merge(Stats s){n+=s.n;area+=s.area;perimeter+=s.perimeter;circularity+=s.circularity;distortion+=s.distortion;radialStd+=s.radialStd;}
        double mean(double v){return n==0?0:v/n;}
    }
    private static final class Totals{
        int groups;int[] types=new int[3];
        Stats all=new Stats(),main=new Stats(),satellite=new Stats();
        Stats[] byTypeAll={new Stats(),new Stats(),new Stats()};
        Stats[] byTypeMain={new Stats(),new Stats(),new Stats()};
        Stats[] byTypeSatellite={new Stats(),new Stats(),new Stats()};
        double groupArea;int groupCount;
        void groupAreaAdd(double v){groupArea+=v;groupCount++;}
        void merge(Totals t){
            groups+=t.groups;
            for(int i=0;i<3;i++){
                types[i]+=t.types[i];
                byTypeAll[i].merge(t.byTypeAll[i]);
                byTypeMain[i].merge(t.byTypeMain[i]);
                byTypeSatellite[i].merge(t.byTypeSatellite[i]);
            }
            all.merge(t.all);main.merge(t.main);satellite.merge(t.satellite);
            groupArea+=t.groupArea;groupCount+=t.groupCount;
        }
    }
    private record Shape(double area,double perimeter,double circularity,double distortion,double radialStd){}
}
