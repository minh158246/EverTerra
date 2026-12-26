package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

/**
 * V69 diagnostic-only candidate-universe audit.
 * Compares V68's x1.5 sampled candidate pool with newly sampled points
 * along gaps between distinct same-type components. Production is untouched.
 */
public final class IslandMacroNetworkExperimentV69 {
    private static final long CELL_SALT=0x243F6A8885A308D3L;
    private static final long SHAPE_SALT=0x13198A2E03707344L;
    private static final long CANDIDATE_SALT=0x082EFA98EC4E6C89L;
    private static final long MODE_SALT=0x452821E638D01377L;
    private static final long TECTONIC_SALT=0x6A09E667F3BCC909L;
    private static final long[] SEEDS={20261126L,20261201L,31415926L,27182818L,16180339L,86753090L};

    private static final int MIN_CELL=-80,MAX_CELL=80,CANDIDATES=24;
    private static final double VALID_THRESHOLD=.025, CONNECT_KM=600.0;
    private static final double DUPLICATE_GUARD_KM=250.0, MAX_PAIR_KM=2400.0;
    private static final double NN_MAX_KM=3000.0;
    private static final int MAX_GENERATED=6000, MAX_ADDITIONS=2000;
    private static final double[] FRACTIONS={.25,.50,.75};

    private IslandMacroNetworkExperimentV69() {}

    public static void main(String[] args) {
        GeographyConfig cfg=GeographyConfig.defaults();
        List<Anchor> pooledBase=new ArrayList<>(),pooledLegacy=new ArrayList<>(),pooledGenerated=new ArrayList<>();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V69");
        System.out.println("CANDIDATE-UNIVERSE AUDIT / TECTONICALLY VALID GAP INTERPOLATION");
        System.out.println("Baseline PRODUCT anchors; compare V68 legacy x1.5 pool against generated gap candidates");
        System.out.println("Generated candidates lie at 25/50/75% along same-type gaps between distinct components");
        System.out.printf(Locale.ROOT,"Connectivity=%.0fkm duplicateGuard=%.0fkm maxPair=%.0fkm maxGenerated=%d%n",
                CONNECT_KM,DUPLICATE_GUARD_KM,MAX_PAIR_KM,MAX_GENERATED);

        for(long seed:SEEDS) {
            List<Anchor> base=sample(seed,cfg,1.0);
            List<Anchor> fine=sample(seed,cfg,1.5);
            List<Anchor> legacy=bridgeDensify(base,fine);
            Generation generated=generateGapCandidates(seed,cfg,base);
            List<Anchor> generatedResult=bridgeDensify(base,generated.candidates);
            pooledBase.addAll(base); pooledLegacy.addAll(legacy); pooledGenerated.addAll(generatedResult);

            System.out.printf(Locale.ROOT,"%n========== SEED %d ==========%n",seed);
            report("BASELINE_X1",base);
            report("V68_LEGACY_POOL",legacy);
            report("V69_GENERATED_GAPS",generatedResult);
            System.out.printf(Locale.ROOT,
                    "GENERATION: distinctComponentPairs=%d pairsWithinRange=%d rawPositions=%d duplicateRejected=%d tectonicSamples=%d valid=%d generatedCandidates=%d capped=%s%n",
                    generated.distinctPairs,generated.pairsInRange,generated.rawPositions,
                    generated.duplicateRejected,generated.tectonicSamples,generated.valid,
                    generated.candidates.size(),generated.capped);
            System.out.printf(Locale.ROOT,
                    "BRIDGE: legacyAccepted=%d legacyComponents=%d->%d | generatedAccepted=%d generatedComponents=%d->%d%n",
                    legacy.size()-base.size(),measure(base).components,measure(legacy).components,
                    generatedResult.size()-base.size(),measure(base).components,measure(generatedResult).components);
        }
        System.out.printf("%n========== POOLED SEED SUMMARIES (NO CROSS-SEED EDGES) ==========%n");
        report("POOLED_BASELINE",pooledBase);
        report("POOLED_V68_LEGACY",pooledLegacy);
        report("POOLED_V69_GENERATED",pooledGenerated);
        System.out.println("V69 COMPLETE");
    }

    private static List<Anchor> sample(long worldSeed,GeographyConfig cfg,double multiplier) {
        GeographyEngine engine=new GeographyEngine(worldSeed,cfg);
        long islandSeed=engine.seeds().islandSeed();
        TectonicPlateGenerator tect=new TectonicPlateGenerator(
                engine.seeds().oceanSeed()^TECTONIC_SALT,cfg.oceanBasinSizeKm()*1000*.62);
        double scale=Math.sqrt(multiplier),cellSize=cfg.islandSizeKm()*1000*2.8/scale;
        int min=(int)Math.floor(MIN_CELL*scale),max=(int)Math.ceil(MAX_CELL*scale);
        List<Anchor> out=new ArrayList<>();
        for(long cz=min;cz<=max;cz++)for(long cx=min;cx<=max;cx++) {
            long ch=hash(islandSeed^CELL_SALT,cx,cz);
            if(unit(ch)>=cfg.islandDensity())continue;
            long sh=hash(ch^SHAPE_SALT,cx,cz);
            double mode=unit(hash(sh^MODE_SALT,cx,cz));
            if(mode<.50)continue;
            Type type=mode<.80?Type.TRENCH:Type.RIDGE;
            Candidate best=null;
            for(int c=0;c<CANDIDATES;c++) {
                long hx=hash(sh^CANDIDATE_SALT^0xD1B54A32D192ED03L,cx+c,cz-c);
                long hz=hash(sh^CANDIDATE_SALT^0x94D049BB133111EBL,cx+c,cz-c);
                double x=(cx+.08+unit(hx)*.84)*cellSize,z=(cz+.08+unit(hz)*.84)*cellSize;
                Candidate candidate=evaluate(tect,type,x,z);
                if(candidate!=null&&(best==null||candidate.score>best.score))best=candidate;
            }
            if(best!=null)out.add(new Anchor(worldSeed,cx,cz,type,best.x,best.z,best.tx,best.tz,best.score));
        }
        return out;
    }

    private static Generation generateGapCandidates(long seed,GeographyConfig cfg,List<Anchor> base) {
        GeographyEngine engine=new GeographyEngine(seed,cfg);
        TectonicPlateGenerator tect=new TectonicPlateGenerator(
                engine.seeds().oceanSeed()^TECTONIC_SALT,cfg.oceanBasinSizeKm()*1000*.62);
        Components graph=components(base);
        Set<Long> seen=new HashSet<>();
        List<Anchor> out=new ArrayList<>();
        int pairs=0,inRange=0,raw=0,duplicate=0,samples=0,valid=0;
        boolean capped=false;
        outer:
        for(Type type:Type.values()) {
            for(int i=0;i<base.size();i++) {
                Anchor a=base.get(i); if(a.type!=type)continue;
                for(int j=i+1;j<base.size();j++) {
                    Anchor b=base.get(j); if(b.type!=type)continue;
                    if(graph.root[i]==graph.root[j])continue;
                    pairs++;
                    double dx=b.x-a.x,dz=b.z-a.z,dist=Math.hypot(dx,dz)/1000.0;
                    if(dist<=CONNECT_KM||dist>MAX_PAIR_KM)continue;
                    inRange++;
                    for(double f:FRACTIONS) {
                        raw++;
                        double x=a.x+dx*f,z=a.z+dz*f;
                        long key=positionKey(x,z,type);
                        if(!seen.add(key))continue;
                        if(nearestDistance(x,z,type,base)<DUPLICATE_GUARD_KM){duplicate++;continue;}
                        samples++;
                        Candidate c=evaluate(tect,type,x,z);
                        if(c==null)continue;
                        valid++;
                        out.add(new Anchor(seed,Long.MIN_VALUE+out.size(),Long.MAX_VALUE-out.size(),
                                type,c.x,c.z,c.tx,c.tz,c.score));
                        if(out.size()>=MAX_GENERATED){capped=true;break outer;}
                    }
                }
            }
        }
        return new Generation(out,pairs,inRange,raw,duplicate,samples,valid,capped);
    }

    private static Candidate evaluate(TectonicPlateGenerator tect,Type type,double x,double z) {
        TectonicPlateGenerator.Sample s=tect.sample((int)Math.round(x),(int)Math.round(z));
        double score=clamp(type==Type.TRENCH?s.trenchFactor():s.ridgeFactor());
        if(score<VALID_THRESHOLD)return null;
        double tx=-s.boundaryNormalZ(),tz=s.boundaryNormalX(),len=Math.hypot(tx,tz);
        if(len>1e-12){tx/=len;tz/=len;}else{tx=1;tz=0;}
        return new Candidate(x,z,score,tx,tz);
    }

    private static List<Anchor> bridgeDensify(List<Anchor> base,List<Anchor> candidates) {
        List<Anchor> selected=new ArrayList<>(base);
        List<Anchor> pool=new ArrayList<>();
        for(Anchor c:candidates)if(nearestDistance(c.x,c.z,c.type,base)>DUPLICATE_GUARD_KM)pool.add(c);
        int accepted=0;
        while(accepted<MAX_ADDITIONS) {
            Components graph=components(selected);
            Anchor best=null;int bestTouched=1,bestNeighbors=0;double bestSum=Double.POSITIVE_INFINITY;
            for(Anchor c:pool) {
                Set<Integer> touched=new HashSet<>();int neighbors=0;double sum=0;
                for(int i=0;i<selected.size();i++) {
                    Anchor a=selected.get(i);if(a.type!=c.type)continue;
                    double d=distance(c.x,c.z,a.x,a.z)/1000.0;
                    if(d<=CONNECT_KM){touched.add(graph.root[i]);neighbors++;sum+=d;}
                }
                if(touched.size()<2)continue;
                if(touched.size()>bestTouched||(touched.size()==bestTouched&&neighbors>bestNeighbors)
                        ||(touched.size()==bestTouched&&neighbors==bestNeighbors&&sum<bestSum)) {
                    best=c;bestTouched=touched.size();bestNeighbors=neighbors;bestSum=sum;
                }
            }
            if(best==null)break;
            selected.add(best);pool.remove(best);accepted++;
        }
        return selected;
    }

    private static Components components(List<Anchor> rows) {
        int n=rows.size();int[] p=new int[n],sz=new int[n];
        for(int i=0;i<n;i++){p[i]=i;sz[i]=1;}
        for(int i=0;i<n;i++)for(int j=i+1;j<n;j++) {
            Anchor a=rows.get(i),b=rows.get(j);
            if(a.type==b.type&&distance(a.x,a.z,b.x,b.z)<=CONNECT_KM*1000)union(p,sz,i,j);
        }
        int[] root=new int[n];for(int i=0;i<n;i++)root[i]=find(p,i);
        return new Components(root,countRoots(root));
    }

    private static Metrics measure(List<Anchor> rows) {
        int n=rows.size();int[] p=new int[n],sz=new int[n],degree=new int[n];
        for(int i=0;i<n;i++){p[i]=i;sz[i]=1;}
        List<Double> nn=new ArrayList<>();int over600=0,over1200=0;
        for(int i=0;i<n;i++) {
            Anchor a=rows.get(i);double best=Double.POSITIVE_INFINITY;
            for(int j=0;j<n;j++)if(i!=j&&rows.get(j).type==a.type) {
                double d=distance(a.x,a.z,rows.get(j).x,rows.get(j).z)/1000.0;
                if(d<best)best=d;
                if(j>i&&d<=CONNECT_KM){union(p,sz,i,j);degree[i]++;degree[j]++;}
            }
            if(Double.isFinite(best)&&best<=NN_MAX_KM){nn.add(best);if(best>600)over600++;if(best>1200)over1200++;}
        }
        int isolated=0;for(int d:degree)if(d==0)isolated++;
        return new Metrics(nn,countRootsFromParents(p),isolated,largest(sz,p),over600,over1200,n-nn.size());
    }

    private static void report(String label,List<Anchor> rows) {
        Metrics m=measure(rows);int ridge=0;for(Anchor a:rows)if(a.type==Type.RIDGE)ridge++;
        System.out.printf(Locale.ROOT,
                "%s anchors=%d ridge=%d trench=%d NN_p50/p95=%.1f/%.1fkm >600=%d >1200=%d noNNwithin3Mm=%d | components=%d isolated=%d largest=%d%n",
                label,rows.size(),ridge,rows.size()-ridge,pct(m.nn,.50),pct(m.nn,.95),
                m.over600,m.over1200,m.noNeighbor,m.components,m.isolated,m.largest);
    }

    private static double nearestDistance(double x,double z,Type type,List<Anchor> rows) {
        double best=Double.POSITIVE_INFINITY;
        for(Anchor a:rows)if(a.type==type)best=Math.min(best,distance(x,z,a.x,a.z)/1000.0);
        return best;
    }
    private static long positionKey(double x,double z,Type type) {
        long qx=Math.round(x/1000.0),qz=Math.round(z/1000.0);
        return mix64(qx*0x9E3779B97F4A7C15L^qz*0xC2B2AE3D27D4EB4FL^type.ordinal());
    }
    private static int countRoots(int[] r){Set<Integer>s=new HashSet<>();for(int x:r)s.add(x);return s.size();}
    private static int countRootsFromParents(int[] p){Set<Integer>s=new HashSet<>();for(int i=0;i<p.length;i++)s.add(find(p,i));return s.size();}
    private static int largest(int[] size,int[] p){int m=0;for(int i=0;i<p.length;i++)if(find(p,i)==i)m=Math.max(m,size[i]);return m;}
    private static double distance(double x1,double z1,double x2,double z2){return Math.hypot(x1-x2,z1-z2);}
    private static int find(int[] p,int x){while(p[x]!=x){p[x]=p[p[x]];x=p[x];}return x;}
    private static void union(int[] p,int[] s,int a,int b){a=find(p,a);b=find(p,b);if(a==b)return;if(s[a]<s[b]){int t=a;a=b;b=t;}p[b]=a;s[a]+=s[b];}
    private static int countRootsFromParentsSafe(int[] p){return countRootsFromParents(p);}
    private static double pct(List<Double> v,double q){if(v.isEmpty())return Double.NaN;double[] a=v.stream().mapToDouble(Double::doubleValue).toArray();Arrays.sort(a);return a[Math.max(0,Math.min(a.length-1,(int)Math.ceil(q*a.length)-1))];}
    private static double clamp(double v){return Math.max(0,Math.min(1,v));}
    private static long hash(long base,long x,long z){return mix64(base^(x*0x9E3779B97F4A7C15L)^(z*0xC2B2AE3D27D4EB4FL));}
    private static long mix64(long v){v=(v^(v>>>30))*0xBF58476D1CE4E5B9L;v=(v^(v>>>27))*0x94D049BB133111EBL;return v^(v>>>31);}
    private static double unit(long v){return(v>>>11)*0x1.0p-53;}

    private enum Type { RIDGE,TRENCH }
    private record Candidate(double x,double z,double score,double tx,double tz){}
    private record Anchor(long seed,long cx,long cz,Type type,double x,double z,double tx,double tz,double score){}
    private record Components(int[] root,int count){}
    private record Metrics(List<Double> nn,int components,int isolated,int largest,int over600,int over1200,int noNeighbor){}
    private record Generation(List<Anchor> candidates,int distinctPairs,int pairsInRange,int rawPositions,
                              int duplicateRejected,int tectonicSamples,int valid,boolean capped){}
}
