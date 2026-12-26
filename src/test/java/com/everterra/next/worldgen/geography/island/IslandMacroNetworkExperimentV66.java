package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

/**
 * V66 diagnostic-only anchor-density experiment.
 * Keeps V65's hash selection, island mode filter, candidate generation,
 * tectonic sampling and PRODUCT winner rule. Only the physical sampling
 * lattice density changes; the sampled world footprint stays approximately
 * constant. No production source is modified.
 */
public final class IslandMacroNetworkExperimentV66 {
    private static final long CELL_SALT=0x243F6A8885A308D3L;
    private static final long SHAPE_SALT=0x13198A2E03707344L;
    private static final long CANDIDATE_SALT=0x082EFA98EC4E6C89L;
    private static final long MODE_SALT=0x452821E638D01377L;
    private static final long TECTONIC_SALT=0x6A09E667F3BCC909L;
    private static final long[] SEEDS={
            20261126L,20261201L,31415926L,27182818L,
            16180339L,86753090L
    };
    private static final double[] DENSITY_MULTIPLIERS={1.0,1.5,2.0,3.0};
    private static final int BASE_MIN_CELL=-80, BASE_MAX_CELL=80, CANDIDATES=24;
    private static final double VALID_THRESHOLD=.025;
    private static final double CONNECT_KM=600.0;
    private static final double NN_MAX_KM=3000.0;

    private IslandMacroNetworkExperimentV66() {}

    public static void main(String[] args) {
        GeographyConfig cfg=GeographyConfig.defaults();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V66");
        System.out.println("ANCHOR SAMPLING DENSITY / PHYSICAL SPACING / CONNECTIVITY");
        System.out.println("V65 sampling and PRODUCT winner logic retained; diagnostic only");
        System.out.println("Approximate physical footprint held constant as lattice density increases");
        System.out.println("Multipliers="+Arrays.toString(DENSITY_MULTIPLIERS)
                +" seeds="+Arrays.toString(SEEDS));
        System.out.println("Connectivity uses same-type selected PRODUCT anchors within <="
                +CONNECT_KM+"km; nearest-neighbor search capped at "+NN_MAX_KM+"km.");

        for(double multiplier:DENSITY_MULTIPLIERS) {
            List<Double> allNearest=new ArrayList<>();
            int anchors=0, components=0, isolated=0, largest=0;
            int ridgeAnchors=0,trenchAnchors=0;
            System.out.printf(Locale.ROOT,"%n========== DENSITY x%.2f ==========%n",multiplier);
            for(long seed:SEEDS) {
                List<Anchor> rows=sample(seed,cfg,multiplier);
                NetworkStats stats=measure(rows);
                anchors+=rows.size(); components+=stats.components;
                isolated+=stats.isolated; largest=Math.max(largest,stats.largestComponent);
                ridgeAnchors+=stats.ridgeCount; trenchAnchors+=stats.trenchCount;
                allNearest.addAll(stats.nearestDistances);
                System.out.printf(Locale.ROOT,
                        "SEED %d anchors=%d ridge=%d trench=%d sameTypeNN p50/p95=%.1f/%.1fkm >600km=%d >1200km=%d noNNwithin3Mm=%d components=%d isolated=%d largest=%d%n",
                        seed,rows.size(),stats.ridgeCount,stats.trenchCount,
                        pctile(stats.nearestDistances,.50),pctile(stats.nearestDistances,.95),
                        stats.nnOver600,stats.nnOver1200,stats.nnNoNeighbor,stats.components,stats.isolated,
                        stats.largestComponent);
            }
            System.out.printf(Locale.ROOT,
                    "POOLED x%.2f anchors=%d ridge=%d trench=%d sameTypeNN p50/p95=%.1f/%.1fkm components(sum per seed)=%d isolated(sum)=%d largest(per-seed max)=%d%n",
                    multiplier,anchors,ridgeAnchors,trenchAnchors,
                    pctile(allNearest,.50),pctile(allNearest,.95),components,isolated,largest);
        }
        System.out.println("V66 COMPLETE");
    }

    private static List<Anchor> sample(long worldSeed,GeographyConfig cfg,double multiplier) {
        GeographyEngine engine=new GeographyEngine(worldSeed,cfg);
        long islandSeed=engine.seeds().islandSeed();
        TectonicPlateGenerator tect=new TectonicPlateGenerator(
                engine.seeds().oceanSeed()^TECTONIC_SALT,cfg.oceanBasinSizeKm()*1000*.62);
        double scale=Math.sqrt(multiplier);
        double cellSize=cfg.islandSizeKm()*1000*2.8/scale;
        int min=(int)Math.floor(BASE_MIN_CELL*scale);
        int max=(int)Math.ceil(BASE_MAX_CELL*scale);
        List<Anchor> out=new ArrayList<>();
        for(long cz=min;cz<=max;cz++) for(long cx=min;cx<=max;cx++) {
            long ch=hash(islandSeed^CELL_SALT,cx,cz);
            if(unit(ch)>=cfg.islandDensity()) continue;
            long sh=hash(ch^SHAPE_SALT,cx,cz);
            double mode=unit(hash(sh^MODE_SALT,cx,cz));
            if(mode<.50) continue;
            boolean trench=mode<.80;
            Candidate[] cs=new Candidate[CANDIDATES];
            int productWinner=0;
            for(int c=0;c<CANDIDATES;c++) {
                long hx=hash(sh^CANDIDATE_SALT^0xD1B54A32D192ED03L,cx+c,cz-c);
                long hz=hash(sh^CANDIDATE_SALT^0x94D049BB133111EBL,cx+c,cz-c);
                double x=(cx+.08+unit(hx)*.84)*cellSize;
                double z=(cz+.08+unit(hz)*.84)*cellSize;
                TectonicPlateGenerator.Sample s=tect.sample((int)Math.round(x),(int)Math.round(z));
                double product=clamp(trench?s.trenchFactor():s.ridgeFactor());
                double tx=-s.boundaryNormalZ(),tz=s.boundaryNormalX();
                double tl=Math.hypot(tx,tz);
                if(tl>1e-12){tx/=tl;tz/=tl;}else{tx=1;tz=0;}
                cs[c]=new Candidate(x,z,product,tx,tz);
                if(c==0||product>cs[productWinner].product) productWinner=c;
            }
            if(cs[productWinner].product<VALID_THRESHOLD) continue;
            Candidate chosen=cs[productWinner];
            out.add(new Anchor(worldSeed,cx,cz,trench?Type.TRENCH:Type.RIDGE,
                    chosen.x,chosen.z,chosen.tx,chosen.tz));
        }
        return out;
    }

    private static NetworkStats measure(List<Anchor> rows) {
        Map<Bucket,List<Integer>> buckets=new HashMap<>();
        for(int i=0;i<rows.size();i++) {
            Anchor a=rows.get(i);
            long bx=(long)Math.floor(a.x/600_000.0),bz=(long)Math.floor(a.z/600_000.0);
            buckets.computeIfAbsent(new Bucket(a.type,bx,bz),k->new ArrayList<>()).add(i);
        }
        int n=rows.size();int[] parent=new int[n],size=new int[n],degree=new int[n];
        for(int i=0;i<n;i++){parent[i]=i;size[i]=1;}
        List<Double> nearest=new ArrayList<>();int over600=0,over1200=0;
        for(int i=0;i<n;i++) {
            Anchor a=rows.get(i);
            long bx=(long)Math.floor(a.x/600_000.0),bz=(long)Math.floor(a.z/600_000.0);
            double best=Double.POSITIVE_INFINITY;
            for(int dz=-5;dz<=5;dz++) for(int dx=-5;dx<=5;dx++) {
                List<Integer> candidates=buckets.get(new Bucket(a.type,bx+dx,bz+dz));
                if(candidates==null)continue;
                for(int j:candidates) if(j!=i) {
                    Anchor b=rows.get(j);
                    double d=Math.hypot(a.x-b.x,a.z-b.z)/1000.0;
                    if(d<best)best=d;
                    if(j>i&&d<=CONNECT_KM){union(parent,size,i,j);degree[i]++;degree[j]++;}
                }
            }
            if(Double.isFinite(best)&&best<=NN_MAX_KM) {
                nearest.add(best);if(best>600)over600++;if(best>1200)over1200++;
            }
        }
        int noNeighbor=n-nearest.size();
        Set<Integer> roots=new HashSet<>();int isolated=0,largest=0;
        for(int i=0;i<n;i++){roots.add(find(parent,i));if(degree[i]==0)isolated++;}
        for(int i=0;i<n;i++)if(parent[i]==i)largest=Math.max(largest,size[i]);
        int ridge=0;for(Anchor a:rows)if(a.type==Type.RIDGE)ridge++;
        return new NetworkStats(nearest,roots.size(),isolated,largest,over600,over1200,noNeighbor,ridge,n-ridge);
    }

    private static int find(int[] p,int x){while(p[x]!=x){p[x]=p[p[x]];x=p[x];}return x;}
    private static void union(int[] p,int[] s,int a,int b){a=find(p,a);b=find(p,b);if(a==b)return;if(s[a]<s[b]){int t=a;a=b;b=t;}p[b]=a;s[a]+=s[b];}
    private static double pctile(List<Double> v,double p){if(v.isEmpty())return Double.NaN;double[] a=v.stream().mapToDouble(Double::doubleValue).toArray();Arrays.sort(a);int i=(int)Math.ceil(p*a.length)-1;return a[Math.max(0,Math.min(a.length-1,i))];}
    private static double clamp(double v){return Math.max(0,Math.min(1,v));}
    private static long hash(long base,long x,long z){return mix64(base^(x*0x9E3779B97F4A7C15L)^(z*0xC2B2AE3D27D4EB4FL));}
    private static long mix64(long v){v=(v^(v>>>30))*0xBF58476D1CE4E5B9L;v=(v^(v>>>27))*0x94D049BB133111EBL;return v^(v>>>31);}
    private static double unit(long v){return(v>>>11)*0x1.0p-53;}

    private enum Type { RIDGE,TRENCH }
    private record Candidate(double x,double z,double product,double tx,double tz){}
    private record Anchor(long seed,long cx,long cz,Type type,double x,double z,double tx,double tz){}
    private record Bucket(Type type,long x,long z){}
    private record NetworkStats(List<Double> nearestDistances,int components,int isolated,
                                int largestComponent,int nnOver600,int nnOver1200,int nnNoNeighbor,
                                int ridgeCount,int trenchCount){}
}
