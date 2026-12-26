package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

/**
 * V61 diagnostic-only test of local tectonic-axis coherence in island macro networks.
 * Neighbor references are frozen to PRODUCT winners to avoid order-dependent updates.
 */
public final class IslandMacroNetworkExperimentV61 {
    private static final long CELL_SALT=0x243F6A8885A308D3L, SHAPE_SALT=0x13198A2E03707344L,
            CANDIDATE_SALT=0x082EFA98EC4E6C89L, MODE_SALT=0x452821E638D01377L,
            TECTONIC_SALT=0x6A09E667F3BCC909L;
    private static final long[] SEEDS={123456789L,987654321L,20261112L,8675309L,314159265L,
            42424242L,20261120L,1123581321L,7654321L,20261119L};
    private static final int CANDIDATES=24, MIN_CELL=-80, MAX_CELL=80, NEIGHBOR_RADIUS=2;
    private static final double VALID_THRESHOLD=.025, LONG_EDGE_KM=600, AXIS_BREAK_DEG=45;
    private static final double[] WEIGHTS={.025,.05,.10,.20};

    public static void main(String[] args) {
        GeographyConfig cfg=GeographyConfig.defaults();
        List<Anchor> pooled=new ArrayList<>();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V61");
        System.out.println("LOCAL COHERENCE SCORING | FROZEN PRODUCT NEIGHBOR REFERENCES");
        System.out.println("V60 population, seeds, candidate generation and PRODUCT baseline retained");
        for(long seed:SEEDS) {
            List<Anchor> rows=sample(seed,cfg);
            pooled.addAll(rows);
            System.out.printf(Locale.ROOT,"%nSEED %d anchors=%d%n",seed,rows.size());
            analyze(rows);
        }
        System.out.printf(Locale.ROOT,"%n========== POOLED | anchors=%d ==========%n",pooled.size());
        analyze(pooled);
        System.out.println("V61 COMPLETE");
    }

    private static List<Anchor> sample(long worldSeed, GeographyConfig cfg) {
        GeographyEngine engine=new GeographyEngine(worldSeed,cfg);
        long islandSeed=engine.seeds().islandSeed();
        TectonicPlateGenerator tect=new TectonicPlateGenerator(
                engine.seeds().oceanSeed()^TECTONIC_SALT,cfg.oceanBasinSizeKm()*1000*.62);
        double cellSize=cfg.islandSizeKm()*1000*2.8;
        List<Anchor> out=new ArrayList<>();
        for(long cz=MIN_CELL;cz<=MAX_CELL;cz++) for(long cx=MIN_CELL;cx<=MAX_CELL;cx++) {
            long ch=hash(islandSeed^CELL_SALT,cx,cz);
            if(unit(ch)>=cfg.islandDensity()) continue;
            long sh=hash(ch^SHAPE_SALT,cx,cz);
            double mode=unit(hash(sh^MODE_SALT,cx,cz));
            if(mode<.50) continue;
            boolean trench=mode<.80;
            Candidate[] cs=new Candidate[CANDIDATES];
            int pw=0;
            for(int c=0;c<CANDIDATES;c++) {
                long hx=hash(sh^CANDIDATE_SALT^0xD1B54A32D192ED03L,cx+c,cz-c);
                long hz=hash(sh^CANDIDATE_SALT^0x94D049BB133111EBL,cx+c,cz-c);
                double x=(cx+.08+unit(hx)*.84)*cellSize;
                double z=(cz+.08+unit(hz)*.84)*cellSize;
                TectonicPlateGenerator.Sample s=tect.sample((int)Math.round(x),(int)Math.round(z));
                double boundary=clamp(s.boundaryFactor());
                double product=clamp(trench?s.trenchFactor():s.ridgeFactor());
                double motion=boundary>1e-12?clamp(product/boundary):0;
                double tx=-s.boundaryNormalZ(),tz=s.boundaryNormalX();
                double tl=Math.hypot(tx,tz);
                if(tl>1e-12){tx/=tl;tz/=tl;}else{tx=1;tz=0;}
                cs[c]=new Candidate(c,x,z,product,boundary,motion,tx,tz);
                if(c==0||product>cs[pw].product)pw=c;
            }
            if(cs[pw].product<VALID_THRESHOLD)continue;
            out.add(new Anchor(worldSeed,cx,cz,trench?"TRENCH":"RIDGE",cs,pw));
        }
        return out;
    }

    private static void analyze(List<Anchor> rows) {
        Map<Key,Anchor> map=index(rows);
        int neighborCount=countNeighborPairs(rows,map);
        Stats base=measure(rows,map,0);
        System.out.printf(Locale.ROOT,
                "  PRODUCT baseline: pairs=%d gaps mean/p50/p95=%.1f/%.1f/%.1fkm; " +
                "longEdges=%d axis mean/p95=%.1f/%.1fdeg breaks=%d connector mean/p95=%.1f/%.1fdeg%n",
                base.gaps.size(),mean(base.gaps),pctile(base.gaps,.5),pctile(base.gaps,.95),
                base.longEdges,mean(base.axes),pctile(base.axes,.95),base.axisBreaks,
                mean(base.connectors),pctile(base.connectors,.95));
        System.out.printf(Locale.ROOT,"  Frozen same-type neighbor pairs=%d | radius=%d cells%n",
                neighborCount,NEIGHBOR_RADIUS);
        for(double weight:WEIGHTS) {
            int changed=0;
            List<Double> shifts=new ArrayList<>();
            for(Anchor a:rows) {
                int wi=winner(a,map,weight);
                if(wi!=a.productWinner) {
                    changed++;
                    shifts.add(dist(a.cs[a.productWinner],a.cs[wi])/1000);
                }
            }
            Stats alt=measure(rows,map,weight);
            System.out.printf(Locale.ROOT,
                    "  COHERENCE weight=%.3f changed=%d/%d (%.3f%%) shift mean/p50/p95/max=%.1f/%.1f/%.1f/%.1fkm%n",
                    weight,changed,rows.size(),percent(changed,rows.size()),
                    mean(shifts),pctile(shifts,.5),pctile(shifts,.95),max(shifts));
            System.out.printf(Locale.ROOT,
                    "    gaps mean/p50/p95 %.1f/%.1f/%.1f -> %.1f/%.1f/%.1fkm | " +
                    "longEdges(>%.0fkm) %d->%d | axis mean/p95 %.1f/%.1f->%.1f/%.1fdeg | " +
                    "breaks(>%.0fdeg) %d->%d | connector mean/p95 %.1f/%.1f->%.1f/%.1fdeg%n",
                    mean(base.gaps),pctile(base.gaps,.5),pctile(base.gaps,.95),
                    mean(alt.gaps),pctile(alt.gaps,.5),pctile(alt.gaps,.95),
                    LONG_EDGE_KM,base.longEdges,alt.longEdges,
                    mean(base.axes),pctile(base.axes,.95),mean(alt.axes),pctile(alt.axes,.95),
                    AXIS_BREAK_DEG,base.axisBreaks,alt.axisBreaks,
                    mean(base.connectors),pctile(base.connectors,.95),
                    mean(alt.connectors),pctile(alt.connectors,.95));
            printLargestShifts(rows,map,weight,4);
        }
    }

    private static Map<Key,Anchor> index(List<Anchor> rows) {
        Map<Key,Anchor> map=new HashMap<>();
        for(Anchor a:rows)map.put(new Key(a.seed,a.cx,a.cz),a);
        return map;
    }

    private static int countNeighborPairs(List<Anchor> rows,Map<Key,Anchor> map) {
        int count=0;
        for(Anchor a:rows) forEachNeighbor(a,map,n->{});
        for(Anchor a:rows) {
            for(int dz=-NEIGHBOR_RADIUS;dz<=NEIGHBOR_RADIUS;dz++)
                for(int dx=-NEIGHBOR_RADIUS;dx<=NEIGHBOR_RADIUS;dx++) {
                    if(dz<0||(dz==0&&dx<=0))continue;
                    Anchor n=map.get(new Key(a.seed,a.cx+dx,a.cz+dz));
                    if(n!=null&&a.type.equals(n.type))count++;
                }
        }
        return count;
    }

    private static void forEachNeighbor(Anchor a,Map<Key,Anchor> map,java.util.function.Consumer<Anchor> action) {
        for(int dz=-NEIGHBOR_RADIUS;dz<=NEIGHBOR_RADIUS;dz++)
            for(int dx=-NEIGHBOR_RADIUS;dx<=NEIGHBOR_RADIUS;dx++) {
                if(dx==0&&dz==0)continue;
                Anchor n=map.get(new Key(a.seed,a.cx+dx,a.cz+dz));
                if(n!=null&&a.type.equals(n.type))action.accept(n);
            }
    }

    // Coherence compares the candidate-to-neighbor connector with both local tangent axes.
    // The neighbor candidate is always its PRODUCT winner, never an evolving alternative.
    private static double coherence(Anchor a,Candidate c,Map<Key,Anchor> map) {
        double sum=0;int count=0;
        for(int dz=-NEIGHBOR_RADIUS;dz<=NEIGHBOR_RADIUS;dz++)
            for(int dx=-NEIGHBOR_RADIUS;dx<=NEIGHBOR_RADIUS;dx++) {
                if(dx==0&&dz==0)continue;
                Anchor n=map.get(new Key(a.seed,a.cx+dx,a.cz+dz));
                if(n==null||!a.type.equals(n.type))continue;
                Candidate other=n.cs[n.productWinner];
                double vx=other.x-c.x,vz=other.z-c.z,len=Math.hypot(vx,vz);
                if(len<1e-9)continue;
                double ux=vx/len,uz=vz/len;
                double local=Math.abs(c.tx*ux+c.tz*uz);
                double remote=Math.abs(other.tx*ux+other.tz*uz);
                sum+=(local+remote)*.5;
                count++;
            }
        return count==0?.5:sum/count;
    }

    private static int winner(Anchor a,Map<Key,Anchor> map,double weight) {
        if(weight==0)return a.productWinner;
        int best=0;
        double bestScore=score(a,a.cs[0],map,weight);
        for(int i=1;i<a.cs.length;i++) {
            double s=score(a,a.cs[i],map,weight);
            if(s>bestScore){best=i;bestScore=s;}
        }
        return best;
    }

    private static double score(Anchor a,Candidate c,Map<Key,Anchor> map,double weight) {
        return c.product+weight*(coherence(a,c,map)-.5);
    }

    private static Stats measure(List<Anchor> rows,Map<Key,Anchor> map,double weight) {
        List<Double> gaps=new ArrayList<>(),axes=new ArrayList<>(),connectors=new ArrayList<>();
        int longEdges=0,breaks=0;
        for(Anchor a:rows) {
            Candidate ca=a.cs[winner(a,map,weight)];
            for(int dz=-NEIGHBOR_RADIUS;dz<=NEIGHBOR_RADIUS;dz++)
                for(int dx=-NEIGHBOR_RADIUS;dx<=NEIGHBOR_RADIUS;dx++) {
                    if(dz<0||(dz==0&&dx<=0))continue;
                    Anchor n=map.get(new Key(a.seed,a.cx+dx,a.cz+dz));
                    if(n==null||!a.type.equals(n.type))continue;
                    Candidate cb=n.cs[winner(n,map,weight)];
                    double vx=cb.x-ca.x,vz=cb.z-ca.z,len=Math.hypot(vx,vz);
                    if(len<1e-9)continue;
                    double ux=vx/len,uz=vz/len;
                    double axis=Math.toDegrees(Math.acos(clamp(Math.abs(ca.tx*cb.tx+ca.tz*cb.tz))));
                    double aa=Math.abs(ca.tx*ux+ca.tz*uz),ab=Math.abs(cb.tx*ux+cb.tz*uz);
                    double connector=Math.toDegrees(Math.acos(clamp((aa+ab)*.5)));
                    double km=len/1000;
                    gaps.add(km);axes.add(axis);connectors.add(connector);
                    if(km>LONG_EDGE_KM)longEdges++;
                    if(axis>AXIS_BREAK_DEG)breaks++;
                }
        }
        return new Stats(gaps,axes,connectors,longEdges,breaks);
    }

    private static void printLargestShifts(List<Anchor> rows,Map<Key,Anchor> map,double weight,int limit) {
        List<Shift> shifts=new ArrayList<>();
        for(Anchor a:rows) {
            int wi=winner(a,map,weight);
            if(wi!=a.productWinner)shifts.add(new Shift(a,a.productWinner,wi,
                    dist(a.cs[a.productWinner],a.cs[wi])/1000));
        }
        shifts.sort(Comparator.comparingDouble((Shift s)->s.km).reversed());
        System.out.printf(Locale.ROOT,"    largest winner shifts: %d shown%n",Math.min(limit,shifts.size()));
        for(int i=0;i<Math.min(limit,shifts.size());i++) {
            Shift s=shifts.get(i);
            System.out.printf(Locale.ROOT,"      seed=%d cell=(%d,%d) %s %d->%d shift=%.1fkm neighbors=%d coherence %.3f->%.3f%n",
                    s.a.seed,s.a.cx,s.a.cz,s.a.type,s.from,s.to,s.km,
                    neighborCount(s.a,map),
                    coherence(s.a,s.a.cs[s.from],map),coherence(s.a,s.a.cs[s.to],map));
        }
    }

    private static int neighborCount(Anchor a,Map<Key,Anchor> map) {
        final int[] count={0};
        forEachNeighbor(a,map,n->{if(a.type.equals(n.type))count[0]++;});
        return count[0];
    }
    private static double dist(Candidate a,Candidate b){return Math.hypot(a.x-b.x,a.z-b.z);}
    private static double mean(List<Double> v){if(v.isEmpty())return Double.NaN;double s=0;for(double x:v)s+=x;return s/v.size();}
    private static double max(List<Double> v){if(v.isEmpty())return Double.NaN;double x=Double.NEGATIVE_INFINITY;for(double y:v)x=Math.max(x,y);return x;}
    private static double pctile(List<Double> v,double p){
        if(v.isEmpty())return Double.NaN;
        double[] a=v.stream().mapToDouble(Double::doubleValue).toArray();Arrays.sort(a);
        int i=(int)Math.ceil(p*a.length)-1;return a[Math.max(0,Math.min(a.length-1,i))];
    }
    private static double percent(int n,int d){return d==0?0:100.0*n/d;}
    private static double clamp(double v){return Math.max(0,Math.min(1,v));}
    private static long hash(long base,long x,long z){return mix64(base^(x*0x9E3779B97F4A7C15L)^(z*0xC2B2AE3D27D4EB4FL));}
    private static long mix64(long v){v=(v^(v>>>30))*0xBF58476D1CE4E5B9L;v=(v^(v>>>27))*0x94D049BB133111EBL;return v^(v>>>31);}
    private static double unit(long v){return(v>>>11)*0x1.0p-53;}

    private record Candidate(int index,double x,double z,double product,double boundary,double motion,double tx,double tz){}
    private record Anchor(long seed,long cx,long cz,String type,Candidate[] cs,int productWinner){}
    private record Key(long seed,long cx,long cz){}
    private record Stats(List<Double> gaps,List<Double> axes,List<Double> connectors,int longEdges,int axisBreaks){}
    private record Shift(Anchor a,int from,int to,double km){}
}
