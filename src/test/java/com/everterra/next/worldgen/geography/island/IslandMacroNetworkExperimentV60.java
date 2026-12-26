package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

/** V60 diagnostic-only spatial continuity and tectonic-axis comparison. */
public final class IslandMacroNetworkExperimentV60 {
    private static final long CELL_SALT=0x243F6A8885A308D3L, SHAPE_SALT=0x13198A2E03707344L,
            CANDIDATE_SALT=0x082EFA98EC4E6C89L, MODE_SALT=0x452821E638D01377L,
            TECTONIC_SALT=0x6A09E667F3BCC909L;
    private static final long[] SEEDS={123456789L,987654321L,20261112L,8675309L,314159265L,
            42424242L,20261120L,1123581321L,7654321L,20261119L};
    private static final int CANDIDATES=24, MIN_CELL=-80, MAX_CELL=80, NEIGHBOR_RADIUS=2;
    private static final double VALID_THRESHOLD=.025, LONG_EDGE_KM=600, AXIS_BREAK_DEG=45;
    private static final double[] RATIOS={.8,.9,1.1,1.25};
    private static final String[] NAMES={"RATIO_080","RATIO_090","RATIO_110","RATIO_125"};

    public static void main(String[] args) {
        GeographyConfig cfg=GeographyConfig.defaults();
        List<Anchor> pooled=new ArrayList<>();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V60");
        System.out.println("SPATIAL CONTINUITY / TECTONIC AXIS ALIGNMENT");
        System.out.println("V59 candidate generation and score formulas retained");
        for(long seed:SEEDS) {
            List<Anchor> rows=sample(seed,cfg); pooled.addAll(rows);
            System.out.printf(Locale.ROOT,"%nSEED %d anchors=%d%n",seed,rows.size());
            analyze(rows);
        }
        System.out.printf(Locale.ROOT,"%n========== POOLED | anchors=%d ==========%n",pooled.size());
        analyze(pooled);
        System.out.println("V60 COMPLETE");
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
            Candidate[] cs=new Candidate[CANDIDATES]; int pw=0;
            for(int c=0;c<CANDIDATES;c++) {
                long hx=hash(sh^CANDIDATE_SALT^0xD1B54A32D192ED03L,cx+c,cz-c);
                long hz=hash(sh^CANDIDATE_SALT^0x94D049BB133111EBL,cx+c,cz-c);
                double x=(cx+.08+unit(hx)*.84)*cellSize;
                double z=(cz+.08+unit(hz)*.84)*cellSize;
                TectonicPlateGenerator.Sample s=tect.sample((int)Math.round(x),(int)Math.round(z));
                double boundary=clamp(s.boundaryFactor());
                double product=clamp(trench?s.trenchFactor():s.ridgeFactor());
                double motion=boundary>1e-12?clamp(product/boundary):0;
                // Tangent to the sampled boundary normal. Axis comparisons are sign-invariant.
                double tx=-s.boundaryNormalZ(), tz=s.boundaryNormalX();
                double tl=Math.hypot(tx,tz);
                if(tl>1e-12){tx/=tl;tz/=tl;} else {tx=1;tz=0;}
                cs[c]=new Candidate(c,x,z,product,boundary,motion,tx,tz);
                if(c==0||product>cs[pw].product) pw=c;
            }
            if(cs[pw].product<VALID_THRESHOLD) continue;
            out.add(new Anchor(worldSeed,cx,cz,trench?"TRENCH":"RIDGE",cs,pw));
        }
        return out;
    }

    private static void analyze(List<Anchor> rows) {
        PairStats base=pairs(rows,1.0);
        System.out.printf(Locale.ROOT,"  PRODUCT baseline: pairs=%d gap mean/p50/p95=%.1f/%.1f/%.1fkm; " +
                "axis mean/p95=%.1f/%.1fdeg; connector mean/p95=%.1f/%.1fdeg; longEdges=%d axisBreaks=%d%n",
                base.gaps.size(),mean(base.gaps),pctile(base.gaps,.5),pctile(base.gaps,.95),
                mean(base.axes),pctile(base.axes,.95),mean(base.connectors),pctile(base.connectors,.95),
                base.longEdges,base.axisBreaks);
        for(int i=0;i<RATIOS.length;i++) {
            double r=RATIOS[i],b=2*r/(1+r),m=2/(1+r);
            int changed=0; List<Double> shifts=new ArrayList<>();
            for(Anchor a:rows) {
                int wi=winner(a.cs,b,m);
                if(wi!=a.productWinner) {
                    changed++;
                    shifts.add(dist(a.cs[a.productWinner],a.cs[wi])/1000);
                }
            }
            PairStats alt=pairs(rows,r);
            System.out.printf(Locale.ROOT,
                    "  %s changed=%d/%d (%.3f%%), shift mean/p50/p95/max=%.1f/%.1f/%.1f/%.1fkm%n",
                    NAMES[i],changed,rows.size(),percent(changed,rows.size()),
                    mean(shifts),pctile(shifts,.5),pctile(shifts,.95),max(shifts));
            System.out.printf(Locale.ROOT,
                    "    gaps mean/p50/p95 %.1f/%.1f/%.1f -> %.1f/%.1f/%.1fkm; " +
                    "longEdges(>%.0fkm) %d -> %d; axis mean/p95 %.1f/%.1f -> %.1f/%.1fdeg; " +
                    "axisBreaks(>%.0fdeg) %d -> %d%n",
                    mean(base.gaps),pctile(base.gaps,.5),pctile(base.gaps,.95),
                    mean(alt.gaps),pctile(alt.gaps,.5),pctile(alt.gaps,.95),
                    LONG_EDGE_KM,base.longEdges,alt.longEdges,
                    mean(base.axes),pctile(base.axes,.95),mean(alt.axes),pctile(alt.axes,.95),
                    AXIS_BREAK_DEG,base.axisBreaks,alt.axisBreaks);
            System.out.printf(Locale.ROOT,"    connector-axis angle mean/p95 %.1f/%.1f -> %.1f/%.1fdeg%n",
                    mean(base.connectors),pctile(base.connectors,.95),
                    mean(alt.connectors),pctile(alt.connectors,.95));
            worstCases(rows,r,6);
        }
    }

    private static PairStats pairs(List<Anchor> rows,double ratio) {
        double b=2*ratio/(1+ratio),m=2/(1+ratio);
        Map<Key,Anchor> map=new HashMap<>();
        for(Anchor a:rows) map.put(new Key(a.seed,a.cx,a.cz),a);
        List<Double> gaps=new ArrayList<>(),axes=new ArrayList<>(),connectors=new ArrayList<>();
        int longEdges=0,breaks=0;
        for(Anchor a:rows) {
            Candidate ca=a.cs[winner(a.cs,b,m)];
            for(int dz=-NEIGHBOR_RADIUS;dz<=NEIGHBOR_RADIUS;dz++)
                for(int dx=-NEIGHBOR_RADIUS;dx<=NEIGHBOR_RADIUS;dx++) {
                    if(dz<0||(dz==0&&dx<=0)) continue;
                    Anchor n=map.get(new Key(a.seed,a.cx+dx,a.cz+dz));
                    if(n==null||!a.type.equals(n.type)) continue;
                    Candidate cb=n.cs[winner(n.cs,b,m)];
                    double vx=cb.x-ca.x,vz=cb.z-ca.z,len=Math.hypot(vx,vz);
                    if(len<1e-9) continue;
                    double ux=vx/len,uz=vz/len;
                    double axis=Math.toDegrees(Math.acos(clamp(Math.abs(ca.tx*cb.tx+ca.tz*cb.tz))));
                    double alA=Math.abs(ca.tx*ux+ca.tz*uz),alB=Math.abs(cb.tx*ux+cb.tz*uz);
                    double connector=Math.toDegrees(Math.acos(clamp((alA+alB)*.5)));
                    double km=len/1000;
                    gaps.add(km);axes.add(axis);connectors.add(connector);
                    if(km>LONG_EDGE_KM)longEdges++;
                    if(axis>AXIS_BREAK_DEG)breaks++;
                }
        }
        return new PairStats(gaps,axes,connectors,longEdges,breaks);
    }

    private static void worstCases(List<Anchor> rows,double ratio,int limit) {
        double b=2*ratio/(1+ratio),m=2/(1+ratio);
        Map<Key,Anchor> map=new HashMap<>();
        for(Anchor a:rows)map.put(new Key(a.seed,a.cx,a.cz),a);
        List<Case> cases=new ArrayList<>();
        for(Anchor a:rows) {
            int wi=winner(a.cs,b,m); if(wi==a.productWinner)continue;
            Candidate p=a.cs[a.productWinner],q=a.cs[wi];
            List<Double> pg=new ArrayList<>(),qg=new ArrayList<>(),pa=new ArrayList<>(),qa=new ArrayList<>();
            for(int dz=-NEIGHBOR_RADIUS;dz<=NEIGHBOR_RADIUS;dz++)
                for(int dx=-NEIGHBOR_RADIUS;dx<=NEIGHBOR_RADIUS;dx++) {
                    if(dx==0&&dz==0)continue;
                    Anchor n=map.get(new Key(a.seed,a.cx+dx,a.cz+dz));
                    if(n==null||!a.type.equals(n.type))continue;
                    Candidate other=n.cs[n.productWinner];
                    pg.add(dist(p,other)/1000);qg.add(dist(q,other)/1000);
                    pa.add(axisAngle(p,other));qa.add(axisAngle(q,other));
                }
            cases.add(new Case(a,p,q,dist(p,q)/1000,pg,qg,pa,qa));
        }
        cases.sort(Comparator.comparingDouble((Case c)->c.shift).reversed());
        System.out.printf(Locale.ROOT,"    largest shifts: %d cases%n",Math.min(limit,cases.size()));
        for(int i=0;i<Math.min(limit,cases.size());i++) {
            Case c=cases.get(i);
            System.out.printf(Locale.ROOT,
                    "      seed=%d cell=(%d,%d) %s %d->%d shift=%.1fkm neighbors=%d " +
                    "localGap %.1f->%.1fkm localAxis %.1f->%.1fdeg%n",
                    c.a.seed,c.a.cx,c.a.cz,c.a.type,c.p.index,c.q.index,c.shift,c.pg.size(),
                    mean(c.pg),mean(c.qg),mean(c.pa),mean(c.qa));
        }
    }

    private static int winner(Candidate[] cs,double b,double m) {
        int best=0;double score=weighted(cs[0],b,m);
        for(int i=1;i<cs.length;i++){double s=weighted(cs[i],b,m);if(s>score){best=i;score=s;}}
        return best;
    }
    private static double weighted(Candidate c,double b,double m){
        return Math.pow(c.boundary,b)*Math.pow(c.motion,m);
    }
    private static double axisAngle(Candidate a,Candidate b){
        return Math.toDegrees(Math.acos(clamp(Math.abs(a.tx*b.tx+a.tz*b.tz))));
    }
    private static double dist(Candidate a,Candidate b){return Math.hypot(a.x-b.x,a.z-b.z);}
    private static double mean(List<Double> v){
        if(v.isEmpty())return Double.NaN;double s=0;for(double x:v)s+=x;return s/v.size();
    }
    private static double max(List<Double> v){
        if(v.isEmpty())return Double.NaN;double x=Double.NEGATIVE_INFINITY;for(double y:v)x=Math.max(x,y);return x;
    }
    private static double pctile(List<Double> v,double p){
        if(v.isEmpty())return Double.NaN;
        double[] a=v.stream().mapToDouble(Double::doubleValue).toArray();Arrays.sort(a);
        int i=(int)Math.ceil(p*a.length)-1;return a[Math.max(0,Math.min(a.length-1,i))];
    }
    private static double percent(int n,int d){return d==0?0:100.0*n/d;}
    private static double clamp(double v){return Math.max(0,Math.min(1,v));}
    private static long hash(long base,long x,long z){
        return mix64(base^(x*0x9E3779B97F4A7C15L)^(z*0xC2B2AE3D27D4EB4FL));
    }
    private static long mix64(long v){
        v=(v^(v>>>30))*0xBF58476D1CE4E5B9L;
        v=(v^(v>>>27))*0x94D049BB133111EBL;return v^(v>>>31);
    }
    private static double unit(long v){return(v>>>11)*0x1.0p-53;}

    private record Candidate(int index,double x,double z,double product,double boundary,
                             double motion,double tx,double tz){}
    private record Anchor(long seed,long cx,long cz,String type,Candidate[] cs,int productWinner){}
    private record Key(long seed,long cx,long cz){}
    private record PairStats(List<Double> gaps,List<Double> axes,List<Double> connectors,
                             int longEdges,int axisBreaks){}
    private record Case(Anchor a,Candidate p,Candidate q,double shift,List<Double> pg,
                        List<Double> qg,List<Double> pa,List<Double> qa){}
}
