package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

/**
 * V67 diagnostic-only spatial distribution experiment.
 * Compares V66 x1.0 baseline, uniform x1.5 sampling, and selective additions
 * from the x1.5 candidate pool in sparse same-type regions.
 * No production source is modified.
 */
public final class IslandMacroNetworkExperimentV67 {
    private static final long CELL_SALT=0x243F6A8885A308D3L;
    private static final long SHAPE_SALT=0x13198A2E03707344L;
    private static final long CANDIDATE_SALT=0x082EFA98EC4E6C89L;
    private static final long MODE_SALT=0x452821E638D01377L;
    private static final long TECTONIC_SALT=0x6A09E667F3BCC909L;
    private static final long[] SEEDS={
            20261126L,20261201L,31415926L,27182818L,16180339L,86753090L
    };
    private static final int BASE_MIN_CELL=-80, BASE_MAX_CELL=80, CANDIDATES=24;
    private static final double VALID_THRESHOLD=.025;
    private static final double CONNECT_KM=600.0, NN_MAX_KM=3000.0;
    private static final double DENSITY_GATE_KM=900.0;
    private static final double DUPLICATE_GUARD_KM=250.0;
    private static final double TILE_KM=1200.0;
    private static final int MAX_ADDITIONS_PER_TILE_TYPE=1;

    private IslandMacroNetworkExperimentV67() {}

    public static void main(String[] args) {
        GeographyConfig cfg=GeographyConfig.defaults();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V67");
        System.out.println("SPATIAL ANCHOR DISTRIBUTION / SELECTIVE DENSIFICATION");
        System.out.println("V66 x1.0 baseline vs uniform x1.5 vs targeted sparse-region additions");
        System.out.println("Same V66 sampling, candidate universe and PRODUCT winner; diagnostic only");
        System.out.printf(Locale.ROOT,
                "Adaptive rule: same-type nearest baseline > %.0fkm; duplicate guard %.0fkm; max %d addition(s) per %.0fkm tile/type%n",
                DENSITY_GATE_KM,DUPLICATE_GUARD_KM,MAX_ADDITIONS_PER_TILE_TYPE,TILE_KM);

        List<Metrics> pooledBase=new ArrayList<>(),pooledUniform=new ArrayList<>(),pooledAdaptive=new ArrayList<>();
        int[] pooledCounts=new int[3];
        for(long seed:SEEDS) {
            List<Anchor> base=sample(seed,cfg,1.0);
            List<Anchor> fine=sample(seed,cfg,1.5);
            List<Anchor> adaptive=selectAdaptive(base,fine);
            List<Anchor> uniform=deduplicateAgainst(base,fine,DUPLICATE_GUARD_KM);
            pooledBase.add(measure(base));pooledUniform.add(measure(uniform));pooledAdaptive.add(measure(adaptive));
            pooledCounts[0]+=base.size();pooledCounts[1]+=uniform.size();pooledCounts[2]+=adaptive.size();
            System.out.printf(Locale.ROOT,"%n========== SEED %d ==========%n",seed);
            report("BASELINE_X1",base);
            report("UNIFORM_X1.5",uniform);
            report("ADAPTIVE_X1_PLUS",adaptive);
            System.out.printf(Locale.ROOT,
                    "ADDITIONS: uniform=%d adaptive=%d (%.1f%% of uniform additions)%n",
                    uniform.size()-base.size(),adaptive.size()-base.size(),
                    uniform.size()==base.size()?0:100.0*(adaptive.size()-base.size())/(uniform.size()-base.size()));
        }
        System.out.println("\n========== POOLED SEED SUMMARIES (NO CROSS-SEED EDGES) ==========");
        reportAggregate("POOLED_BASELINE_X1",pooledBase,pooledCounts[0]);
        reportAggregate("POOLED_UNIFORM_X1.5",pooledUniform,pooledCounts[1]);
        reportAggregate("POOLED_ADAPTIVE_X1_PLUS",pooledAdaptive,pooledCounts[2]);
        System.out.println("V67 COMPLETE");
    }

    private static List<Anchor> sample(long worldSeed,GeographyConfig cfg,double multiplier) {
        GeographyEngine engine=new GeographyEngine(worldSeed,cfg);
        long islandSeed=engine.seeds().islandSeed();
        TectonicPlateGenerator tect=new TectonicPlateGenerator(
                engine.seeds().oceanSeed()^TECTONIC_SALT,cfg.oceanBasinSizeKm()*1000*.62);
        double scale=Math.sqrt(multiplier);
        double cellSize=cfg.islandSizeKm()*1000*2.8/scale;
        int min=(int)Math.floor(BASE_MIN_CELL*scale),max=(int)Math.ceil(BASE_MAX_CELL*scale);
        List<Anchor> out=new ArrayList<>();
        for(long cz=min;cz<=max;cz++)for(long cx=min;cx<=max;cx++) {
            long ch=hash(islandSeed^CELL_SALT,cx,cz);
            if(unit(ch)>=cfg.islandDensity())continue;
            long sh=hash(ch^SHAPE_SALT,cx,cz);
            double mode=unit(hash(sh^MODE_SALT,cx,cz));
            if(mode<.50)continue;
            Type type=mode<.80?Type.TRENCH:Type.RIDGE;
            Candidate[] cs=new Candidate[CANDIDATES];int winner=0;
            for(int c=0;c<CANDIDATES;c++) {
                long hx=hash(sh^CANDIDATE_SALT^0xD1B54A32D192ED03L,cx+c,cz-c);
                long hz=hash(sh^CANDIDATE_SALT^0x94D049BB133111EBL,cx+c,cz-c);
                double x=(cx+.08+unit(hx)*.84)*cellSize;
                double z=(cz+.08+unit(hz)*.84)*cellSize;
                TectonicPlateGenerator.Sample s=tect.sample((int)Math.round(x),(int)Math.round(z));
                double product=clamp(type==Type.TRENCH?s.trenchFactor():s.ridgeFactor());
                double tx=-s.boundaryNormalZ(),tz=s.boundaryNormalX(),len=Math.hypot(tx,tz);
                if(len>1e-12){tx/=len;tz/=len;}else{tx=1;tz=0;}
                cs[c]=new Candidate(x,z,product,tx,tz);
                if(c==0||product>cs[winner].product)winner=c;
            }
            if(cs[winner].product<VALID_THRESHOLD)continue;
            Candidate c=cs[winner];
            out.add(new Anchor(worldSeed,cx,cz,type,c.x,c.z,c.tx,c.tz));
        }
        return out;
    }

    private static List<Anchor> selectAdaptive(List<Anchor> baseline,List<Anchor> fine) {
        List<Anchor> selected=new ArrayList<>(baseline);
        List<Scored> pool=new ArrayList<>();
        for(Anchor a:fine) {
            if(nearestDistance(a,baseline,a.type)<=DUPLICATE_GUARD_KM)continue;
            double same=nearestDistance(a,baseline,a.type);
            if(same>DENSITY_GATE_KM)pool.add(new Scored(a,same));
        }
        pool.sort((a,b)->Double.compare(b.sparseDistance,a.sparseDistance));
        Map<TileType,Integer> tileCounts=new HashMap<>();
        for(Scored s:pool) {
            Anchor a=s.anchor;
            if(nearestDistance(a,selected,a.type)<=DUPLICATE_GUARD_KM)continue;
            TileType tile=new TileType(a.type,(long)Math.floor(a.x/(TILE_KM*1000)),
                    (long)Math.floor(a.z/(TILE_KM*1000)));
            int count=tileCounts.getOrDefault(tile,0);
            if(count>=MAX_ADDITIONS_PER_TILE_TYPE)continue;
            selected.add(a);tileCounts.put(tile,count+1);
        }
        return selected;
    }

    private static List<Anchor> deduplicateAgainst(List<Anchor> baseline,List<Anchor> fine,double guardKm) {
        List<Anchor> result=new ArrayList<>(baseline);
        for(Anchor a:fine)if(nearestDistance(a,baseline,a.type)>guardKm)result.add(a);
        return result;
    }

    private static double nearestDistance(Anchor a,List<Anchor> rows,Type type) {
        double best=Double.POSITIVE_INFINITY;
        for(Anchor b:rows)if(b.type==type) {
            double d=distance(a,b)/1000.0;
            if(d<best)best=d;
        }
        return best;
    }

    private static void report(String label,List<Anchor> rows) {
        Metrics m=measure(rows);
        int ridge=0;for(Anchor a:rows)if(a.type==Type.RIDGE)ridge++;
        System.out.printf(Locale.ROOT,
                "%s anchors=%d ridge=%d trench=%d sameTypeNN p50/p95=%.1f/%.1fkm >600=%d >1200=%d noNNwithin3Mm=%d | <=600km graph components=%d isolated=%d largest=%d | spatialTiles occupied=%d/144 empty=%d CV=%.3f%n",
                label,rows.size(),ridge,rows.size()-ridge,pct(m.nearest,.50),pct(m.nearest,.95),
                m.over600,m.over1200,m.noNeighbor,m.components,m.isolated,m.largest,
                m.occupiedTiles,144-m.occupiedTiles,m.tileCv);
    }

    private static void reportAggregate(String label,List<Metrics> metrics,int anchors) {
        List<Double> nearest=new ArrayList<>();int components=0,isolated=0,largest=0,over600=0,over1200=0,noNeighbor=0,occupied=0;
        double cv=0;
        for(Metrics m:metrics) {
            nearest.addAll(m.nearest);components+=m.components;isolated+=m.isolated;largest=Math.max(largest,m.largest);
            over600+=m.over600;over1200+=m.over1200;noNeighbor+=m.noNeighbor;occupied+=m.occupiedTiles;cv+=m.tileCv;
        }
        System.out.printf(Locale.ROOT,
                "%s anchors=%d sameTypeNN p50/p95=%.1f/%.1fkm >600=%d >1200=%d noNNwithin3Mm=%d | components(sum per seed)=%d isolated(sum)=%d largest(per-seed max)=%d | occupiedTiles mean=%.1f/144 CV mean=%.3f%n",
                label,anchors,pct(nearest,.50),pct(nearest,.95),over600,over1200,noNeighbor,components,isolated,largest,
                metrics.isEmpty()?0:occupied/(double)metrics.size(),metrics.isEmpty()?0:cv/metrics.size());
    }

    private static Metrics measure(List<Anchor> rows) {
        Map<Bucket,List<Integer>> buckets=new HashMap<>();
        int[] tileCounts=new int[144];
        for(int i=0;i<rows.size();i++) {
            Anchor a=rows.get(i);
            long bx=(long)Math.floor(a.x/600_000.0),bz=(long)Math.floor(a.z/600_000.0);
            buckets.computeIfAbsent(new Bucket(a.type,bx,bz),k->new ArrayList<>()).add(i);
            int tx=(int)Math.floor((a.x/1_000_000.0+48)/8);
            int tz=(int)Math.floor((a.z/1_000_000.0+48)/8);
            if(tx>=0&&tx<12&&tz>=0&&tz<12)tileCounts[tz*12+tx]++;
        }
        int n=rows.size();int[] parent=new int[n],size=new int[n],degree=new int[n];
        for(int i=0;i<n;i++){parent[i]=i;size[i]=1;}
        List<Double> nearest=new ArrayList<>();int over600=0,over1200=0;
        for(int i=0;i<n;i++) {
            Anchor a=rows.get(i);
            long bx=(long)Math.floor(a.x/600_000.0),bz=(long)Math.floor(a.z/600_000.0);
            double best=Double.POSITIVE_INFINITY;
            for(int dz=-5;dz<=5;dz++)for(int dx=-5;dx<=5;dx++) {
                List<Integer> list=buckets.get(new Bucket(a.type,bx+dx,bz+dz));
                if(list==null)continue;
                for(int j:list)if(j!=i) {
                    double d=distance(a,rows.get(j))/1000.0;
                    if(d<best)best=d;
                    if(j>i&&d<=CONNECT_KM){union(parent,size,i,j);degree[i]++;degree[j]++;}
                }
            }
            if(Double.isFinite(best)&&best<=NN_MAX_KM){nearest.add(best);if(best>600)over600++;if(best>1200)over1200++;}
        }
        int no=n-nearest.size(),isolated=0,largest=0;Set<Integer> roots=new HashSet<>();
        for(int i=0;i<n;i++){roots.add(find(parent,i));if(degree[i]==0)isolated++;}
        for(int i=0;i<n;i++)if(parent[i]==i)largest=Math.max(largest,size[i]);
        int occupied=0;double mean=0;for(int c:tileCounts){if(c>0)occupied++;mean+=c/144.0;}
        double variance=0;for(int c:tileCounts)variance+=(c-mean)*(c-mean)/144.0;
        double cv=mean==0?0:Math.sqrt(variance)/mean;
        return new Metrics(nearest,roots.size(),isolated,largest,over600,over1200,no,occupied,cv);
    }

    private static double distance(Anchor a,Anchor b){return Math.hypot(a.x-b.x,a.z-b.z);}
    private static int find(int[] p,int x){while(p[x]!=x){p[x]=p[p[x]];x=p[x];}return x;}
    private static void union(int[] p,int[] s,int a,int b){a=find(p,a);b=find(p,b);if(a==b)return;if(s[a]<s[b]){int t=a;a=b;b=t;}p[b]=a;s[a]+=s[b];}
    private static double pct(List<Double> v,double q){if(v.isEmpty())return Double.NaN;double[] a=v.stream().mapToDouble(Double::doubleValue).toArray();Arrays.sort(a);return a[Math.max(0,Math.min(a.length-1,(int)Math.ceil(q*a.length)-1))];}
    private static double clamp(double v){return Math.max(0,Math.min(1,v));}
    private static long hash(long base,long x,long z){return mix64(base^(x*0x9E3779B97F4A7C15L)^(z*0xC2B2AE3D27D4EB4FL));}
    private static long mix64(long v){v=(v^(v>>>30))*0xBF58476D1CE4E5B9L;v=(v^(v>>>27))*0x94D049BB133111EBL;return v^(v>>>31);}
    private static double unit(long v){return(v>>>11)*0x1.0p-53;}

    private enum Type { RIDGE,TRENCH }
    private record Candidate(double x,double z,double product,double tx,double tz){}
    private record Anchor(long seed,long cx,long cz,Type type,double x,double z,double tx,double tz){}
    private record Bucket(Type type,long x,long z){}
    private record TileType(Type type,long x,long z){}
    private record Scored(Anchor anchor,double sparseDistance){}
    private record Metrics(List<Double> nearest,int components,int isolated,int largest,int over600,
                           int over1200,int noNeighbor,int occupiedTiles,double tileCv){}
}
