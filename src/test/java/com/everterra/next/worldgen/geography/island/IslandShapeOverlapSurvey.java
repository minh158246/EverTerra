package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

/** Diagnostic only: tests cross-group intersections of conservative, noise-inflated ellipse envelopes. */
public final class IslandShapeOverlapSurvey {
    private static final long CELL_SALT=0x243F6A8885A308D3L, SHAPE_SALT=0x13198A2E03707344L;
    private static final long AXIS_SALT=0xA4093822299F31D0L, CANDIDATE_SALT=0x082EFA98EC4E6C89L;
    private static final long MODE_SALT=0x452821E638D01377L, TECTONIC_SALT=0x6A09E667F3BCC909L;
    private static final long[] SEEDS={123456789L,987654321L,20261112L,8675309L,314159265L};
    private static final double[] THRESHOLDS={0.025,0.075};
    private static final int CANDIDATES=24, SLICES=96;
    private static final double BUCKET=100_000.0, DISTORTION_MAX=1.10;
    private IslandShapeOverlapSurvey(){}

    public static void main(String[] args){
        GeographyConfig cfg=GeographyConfig.defaults();
        System.out.println("ISLAND CROSS-GROUP SHAPE OVERLAP SURVEY");
        System.out.println("Seeds="+Arrays.toString(SEEDS)+" thresholds="+Arrays.toString(THRESHOLDS));
        System.out.println("Window: source cells -40..40. Distances in km.");
        System.out.println("Method: production anchors + exact production ellipse radii/axes; envelope radii multiplied by 1.10 (maximum noise distortion).");
        System.out.println("Intersection is an ellipse-envelope geometric test, NOT rasterized Minecraft land or exact noise contour.");
        System.out.println("Same-group component pairs excluded. No production source modified.");
        for(double threshold:THRESHOLDS){
            long totalCandidates=0,totalOverlaps=0,totalNear=0,totalGroups=0;
            System.out.printf("\n========== THRESHOLD %.3f ==========%n",threshold);
            for(long seed:SEEDS){
                Result r=run(seed,cfg,threshold); totalCandidates+=r.candidates; totalOverlaps+=r.overlaps; totalNear+=r.near; totalGroups+=r.groups;
                System.out.printf("SEED %d groups=%d components=%d broadPairs=%d envelopeOverlaps=%d nearClearance<25km=%d minClearance=%.2fkm%n",seed,r.groups,r.components,r.candidates,r.overlaps,r.near,r.minClearance/1000.0);
                System.out.printf("  overlap pairs by part: main-main=%d main-small=%d small-small=%d%n",r.mm,r.ms,r.ss);
                System.out.printf("  closest pairs: %s%n",r.examples);
            }
            System.out.printf("AGGREGATE threshold=%.3f groups=%d components=%d broadPairs=%d envelopeOverlaps=%d nearClearance<25km=%d%n",threshold,totalGroups,totalGroups*3,totalCandidates,totalOverlaps,totalNear);
        }
        System.out.println("\nSURVEY COMPLETE");
    }

    private static Result run(long worldSeed,GeographyConfig cfg,double threshold){
        GeographyEngine engine=new GeographyEngine(worldSeed,cfg); long islandSeed=engine.seeds().islandSeed();
        TectonicPlateGenerator tect=new TectonicPlateGenerator(engine.seeds().oceanSeed()^TECTONIC_SALT,cfg.oceanBasinSizeKm()*1000.0*.62);
        double size=cfg.islandSizeKm()*1000.0,cellSize=size*2.8; List<Ellipse> es=new ArrayList<>(); int groupCount=0;
        for(long cz=-40;cz<=40;cz++)for(long cx=-40;cx<=40;cx++){
            long cellHash=hash(islandSeed^CELL_SALT,cx,cz); if(unit(cellHash)>=cfg.islandDensity())continue;
            long sh=hash(cellHash^SHAPE_SALT,cx,cz); double mode=unit(hash(sh^MODE_SALT,cx,cz));
            String type; double ax,az,tx,tz;
            if(mode<.50){type="HOTSPOT";double[] h=hotspot(cx,cz,sh,cellSize);ax=h[0];az=h[1];tx=h[2];tz=h[3];}
            else{
                boolean tr=mode<.80;double best=Double.NEGATIVE_INFINITY,bx=0,bz=0,btx=0,btz=1;
                for(int c=0;c<CANDIDATES;c++){long ch=hash(sh^CANDIDATE_SALT,cx+c,cz-c);double x=(cx+.08+unit(ch)*.84)*cellSize,z=(cz+.08+unit(ch^0x9E3779B97F4A7C15L)*.84)*cellSize;
                    TectonicPlateGenerator.Sample s=tect.sample((int)Math.round(x),(int)Math.round(z));double score=tr?s.trenchFactor():s.ridgeFactor();
                    if(score>best){best=score;bx=x;bz=z;btx=-s.boundaryNormalZ();btz=s.boundaryNormalX();if(btx<0||(btx==0&&btz<0)){btx=-btx;btz=-btz;}}
                }
                if(best<threshold){type="HOTSPOT";double[] h=hotspot(cx,cz,sh,cellSize);ax=h[0];az=h[1];tx=h[2];tz=h[3];}
                else{type=tr?"TRENCH":"RIDGE";ax=bx;az=bz;tx=btx;tz=btz;}
            }
            long gid=(((worldSeed*0x9E3779B97F4A7C15L)^cx)*31L)^cz; groupCount++;
            for(int p=0;p<3;p++){
                long ph=hash(sh^(0xD1B54A32D192ED03L*(p+1L)),cx+p,cz-p);
                double off=p==0?0:(p==1?-1:1)*size*(.22+unit(ph)*.12);
                double rx=p==0?size*(.19+unit(ph)*.10):size*(.07+unit(ph)*.075);
                double rz=p==0?size*(.13+unit(ph^0x94D049BB133111EBL)*.08):size*(.05+unit(ph^0x94D049BB133111EBL)*.065);
                es.add(new Ellipse(gid,p,ax+tx*off,az+tz*off,tx,tz,rx*DISTORTION_MAX,rz*DISTORTION_MAX));
            }
        }
        Map<Long,List<Integer>> buckets=new HashMap<>();
        for(int i=0;i<es.size();i++){Ellipse e=es.get(i);double ex=Math.sqrt(e.rx*e.rx*e.tx*e.tx+e.rz*e.rz*e.tz*e.tz),ez=Math.sqrt(e.rx*e.rx*e.tz*e.tz+e.rz*e.rz*e.tx*e.tx);
            int x0=(int)Math.floor((e.x-ex)/BUCKET),x1=(int)Math.floor((e.x+ex)/BUCKET),z0=(int)Math.floor((e.z-ez)/BUCKET),z1=(int)Math.floor((e.z+ez)/BUCKET);
            for(int bz=z0;bz<=z1;bz++)for(int bx=x0;bx<=x1;bx++)buckets.computeIfAbsent(key(bx,bz),k->new ArrayList<>()).add(i);
        }
        Set<Long> pairs=new HashSet<>();for(List<Integer> ids:buckets.values())for(int a=0;a<ids.size();a++)for(int b=a+1;b<ids.size();b++){int i=ids.get(a),j=ids.get(b);if(es.get(i).group!=es.get(j).group){int lo=Math.min(i,j),hi=Math.max(i,j);pairs.add((((long)lo)<<32)|(hi&0xffffffffL));}}
        int overlap=0,near=0,mm=0,ms=0,ss=0;double min=Double.POSITIVE_INFINITY;List<String> examples=new ArrayList<>();
        for(long pair:pairs){Ellipse a=es.get((int)(pair>>>32)),b=es.get((int)pair);double d=Math.hypot(a.x-b.x,a.z-b.z);double clearance=approxClearance(a,b,d);min=Math.min(min,clearance);if(clearance<25000)near++;
            if(intersects(a,b)){overlap++;if(a.part==0&&b.part==0)mm++;else if(a.part==0||b.part==0)ms++;else ss++;if(examples.size()<4)examples.add(String.format("p%d-p%d d=%.1fkm clear=%.1fkm",a.part,b.part,d/1000,clearance/1000));}
        }
        return new Result(groupCount,es.size(),pairs.size(),overlap,near,min,mm,ms,ss,String.join("; ",examples));
    }
    private static double approxClearance(Ellipse a,Ellipse b,double d){return d-a.maxR()-b.maxR();}
    private static boolean intersects(Ellipse a,Ellipse b){
        if(inside(a,b)||inside(b,a))return true;
        double[][] pa=polygon(a),pb=polygon(b);
        for(int i=0;i<SLICES;i++)for(int j=0;j<SLICES;j++)if(segments(pa[i],pa[(i+1)%SLICES],pb[j],pb[(j+1)%SLICES]))return true;
        return false;
    }
    private static boolean inside(Ellipse e,Ellipse q){for(int i=0;i<SLICES;i++){double[] p=polygonPoint(e,i);double dx=p[0]-q.x,dz=p[1]-q.z,lx=dx*q.tx+dz*q.tz,lz=-dx*q.tz+dz*q.tx;if(lx*lx/(q.rx*q.rx)+lz*lz/(q.rz*q.rz)<=1)return true;}return false;}
    private static double[][] polygon(Ellipse e){double[][] p=new double[SLICES][];for(int i=0;i<SLICES;i++)p[i]=polygonPoint(e,i);return p;}
    private static double[] polygonPoint(Ellipse e,int i){double t=2*Math.PI*i/SLICES,lx=e.rx*Math.cos(t),lz=e.rz*Math.sin(t);return new double[]{e.x+lx*e.tx-lz*e.tz,e.z+lx*e.tz+lz*e.tx};}
    private static boolean segments(double[] a,double[] b,double[] c,double[] d){double o1=orient(a,b,c),o2=orient(a,b,d),o3=orient(c,d,a),o4=orient(c,d,b);if(o1*o2>0||o3*o4>0)return false;return Math.max(Math.min(a[0],b[0]),Math.min(c[0],d[0]))<=Math.min(Math.max(a[0],b[0]),Math.max(c[0],d[0]))+1e-7&&Math.max(Math.min(a[1],b[1]),Math.min(c[1],d[1]))<=Math.min(Math.max(a[1],b[1]),Math.max(c[1],d[1]))+1e-7;}
    private static double orient(double[] a,double[] b,double[] c){return (b[0]-a[0])*(c[1]-a[1])-(b[1]-a[1])*(c[0]-a[0]);}
    private static long key(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
    private static double[] hotspot(long cx,long cz,long sh,double cs){double x=(cx+.22+unit(hash(sh^0x9E3779B97F4A7C15L,cx,cz))*.56)*cs,z=(cz+.22+unit(hash(sh^0xC2B2AE3D27D4EB4FL,cz,cx))*.56)*cs,ang=unit(hash(sh^AXIS_SALT,cx,cz))*Math.PI;return new double[]{x,z,Math.cos(ang),Math.sin(ang)};}
    private static long hash(long b,long x,long z){return mix64(b^(x*0x9E3779B97F4A7C15L)^(z*0xC2B2AE3D27D4EB4FL));}
    private static long mix64(long v){v=(v^(v>>>30))*0xBF58476D1CE4E5B9L;v=(v^(v>>>27))*0x94D049BB133111EBL;return v^(v>>>31);}
    private static double unit(long v){return (v>>>11)*0x1.0p-53;}
    private record Ellipse(long group,int part,double x,double z,double tx,double tz,double rx,double rz){double maxR(){return Math.max(rx,rz);}}
    private record Result(int groups,int components,int candidates,int overlaps,int near,double minClearance,int mm,int ms,int ss,String examples){}
}
