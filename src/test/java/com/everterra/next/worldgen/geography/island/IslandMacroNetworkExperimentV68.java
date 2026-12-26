package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

/**
 * V68 diagnostic-only bridge-aware anchor densification.
 *
 * Starts from V66 x1.0 PRODUCT anchors. The x1.5 sampling pass supplies
 * additional candidate anchors. An addition is accepted only if its selected
 * position is within 600 km of at least two currently distinct same-type
 * components, thereby merging components in the current graph.
 *
 * No production source is modified.
 */
public final class IslandMacroNetworkExperimentV68 {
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
    private static final double CONNECT_KM=600.0;
    private static final double DUPLICATE_GUARD_KM=250.0;
    private static final double NN_MAX_KM=3000.0;
    private static final int MAX_ADDITIONS=2000;

    private IslandMacroNetworkExperimentV68() {}

    public static void main(String[] args) {
        GeographyConfig cfg=GeographyConfig.defaults();
        List<Anchor> pooledBase=new ArrayList<>(),pooledUniform=new ArrayList<>(),pooledBridge=new ArrayList<>();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V68");
        System.out.println("BRIDGE-AWARE SELECTIVE DENSIFICATION");
        System.out.println("Baseline x1.0 PRODUCT anchors vs uniform x1.5 vs component-bridging additions");
        System.out.println("A candidate is accepted only when it joins >=2 distinct current same-type components");
        System.out.printf(Locale.ROOT,"Connectivity radius=%.0fkm | duplicate guard=%.0fkm | max additions/seed=%d%n",
                CONNECT_KM,DUPLICATE_GUARD_KM,MAX_ADDITIONS);

        for(long seed:SEEDS) {
            List<Anchor> base=sample(seed,cfg,1.0);
            List<Anchor> fine=sample(seed,cfg,1.5);
            List<Anchor> uniform=deduplicateAgainst(base,fine);
            BridgeResult bridge=bridgeDensify(base,fine);
            pooledBase.addAll(base);
            pooledUniform.addAll(uniform);
            pooledBridge.addAll(bridge.selected);

            System.out.printf(Locale.ROOT,"%n========== SEED %d ==========%n",seed);
            report("BASELINE_X1",base);
            report("UNIFORM_X1.5",uniform);
            report("BRIDGE_AWARE",bridge.selected);
            System.out.printf(Locale.ROOT,
                    "BRIDGE PROCESS: candidatePool=%d eligibleAfterGuard=%d initialBridgeCandidates=%d maxInitialComponentsTouched=%d accepted=%d rejectedOrUnused=%d componentReduction=%d->%d%n",
                    fine.size(),bridge.eligibleCount,bridge.initialBridgeCandidates,
                    bridge.maxInitialComponentsTouched,bridge.accepted,
                    Math.max(0,bridge.eligibleCount-bridge.accepted),
                    bridge.initialComponents,bridge.finalComponents);
        }

        System.out.printf("%n========== POOLED SEED SUMMARIES (NO CROSS-SEED EDGES) ==========%n");
        report("POOLED_BASELINE_X1",pooledBase);
        report("POOLED_UNIFORM_X1.5",pooledUniform);
        report("POOLED_BRIDGE_AWARE",pooledBridge);
        System.out.println("V68 COMPLETE");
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
            Candidate[] cs=new Candidate[CANDIDATES];
            int winner=0;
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

    private static BridgeResult bridgeDensify(List<Anchor> base,List<Anchor> fine) {
        List<Anchor> selected=new ArrayList<>(base);
        List<Anchor> candidates=new ArrayList<>();
        for(Anchor a:fine) {
            if(nearestDistance(a,base,a.type)>DUPLICATE_GUARD_KM)candidates.add(a);
        }

        int initialComponents=measure(base).components;
        int initialBridgeCandidates=0,maxTouched=0;
        Components initial=components(base);
        for(Anchor c:candidates) {
            int touched=countTouchedComponents(c,base,initial);
            if(touched>=2)initialBridgeCandidates++;
            maxTouched=Math.max(maxTouched,touched);
        }

        int accepted=0;
        while(accepted<MAX_ADDITIONS) {
            Components current=components(selected);
            Anchor best=null;
            int bestTouched=1,bestNeighbors=0;
            double bestDistance=Double.POSITIVE_INFINITY;

            for(Anchor c:candidates) {
                int touched=countTouchedComponents(c,selected,current);
                if(touched<2)continue;
                int neighbors=countNeighbors(c,selected);
                double distanceSum=sumNeighborDistances(c,selected);
                if(touched>bestTouched
                        ||(touched==bestTouched&&neighbors>bestNeighbors)
                        ||(touched==bestTouched&&neighbors==bestNeighbors&&distanceSum<bestDistance)) {
                    best=c;bestTouched=touched;bestNeighbors=neighbors;bestDistance=distanceSum;
                }
            }
            if(best==null)break;

            selected.add(best);
            candidates.remove(best);
            accepted++;
        }

        int finalComponents=measure(selected).components;
        return new BridgeResult(selected,base.size()+candidates.size(),initialBridgeCandidates,
                maxTouched,accepted,initialComponents,finalComponents);
    }

    private static int countTouchedComponents(Anchor candidate,List<Anchor> rows,Components graph) {
        Set<Integer> touched=new HashSet<>();
        for(int i=0;i<rows.size();i++) {
            Anchor a=rows.get(i);
            if(a.type==candidate.type&&distance(candidate,a)<=CONNECT_KM*1000.0)
                touched.add(graph.root[i]);
        }
        return touched.size();
    }

    private static int countNeighbors(Anchor c,List<Anchor> rows) {
        int n=0;
        for(Anchor a:rows)if(a.type==c.type&&distance(c,a)<=CONNECT_KM*1000.0)n++;
        return n;
    }

    private static double sumNeighborDistances(Anchor c,List<Anchor> rows) {
        double sum=0;
        for(Anchor a:rows)if(a.type==c.type) {
            double d=distance(c,a)/1000.0;
            if(d<=CONNECT_KM)sum+=d;
        }
        return sum;
    }

    private static List<Anchor> deduplicateAgainst(List<Anchor> base,List<Anchor> fine) {
        List<Anchor> result=new ArrayList<>(base);
        for(Anchor a:fine)if(nearestDistance(a,base,a.type)>DUPLICATE_GUARD_KM)result.add(a);
        return result;
    }

    private static double nearestDistance(Anchor a,List<Anchor> rows,Type type) {
        double best=Double.POSITIVE_INFINITY;
        for(Anchor b:rows)if(b.type==type)best=Math.min(best,distance(a,b)/1000.0);
        return best;
    }

    private static Components components(List<Anchor> rows) {
        int n=rows.size();int[] parent=new int[n],size=new int[n];
        for(int i=0;i<n;i++){parent[i]=i;size[i]=1;}
        for(int i=0;i<n;i++)for(int j=i+1;j<n;j++) {
            Anchor a=rows.get(i),b=rows.get(j);
            if(a.type==b.type&&distance(a,b)<=CONNECT_KM*1000.0)union(parent,size,i,j);
        }
        int[] root=new int[n];for(int i=0;i<n;i++)root[i]=find(parent,i);
        return new Components(root);
    }

    private static Metrics measure(List<Anchor> rows) {
        int n=rows.size();int[] parent=new int[n],size=new int[n],degree=new int[n];
        for(int i=0;i<n;i++){parent[i]=i;size[i]=1;}
        List<Double> nearest=new ArrayList<>();
        int over600=0,over1200=0;
        for(int i=0;i<n;i++) {
            Anchor a=rows.get(i);double best=Double.POSITIVE_INFINITY;
            for(int j=0;j<n;j++)if(i!=j&&rows.get(j).type==a.type) {
                double d=distance(a,rows.get(j))/1000.0;
                if(d<best)best=d;
                if(j>i&&d<=CONNECT_KM){union(parent,size,i,j);degree[i]++;degree[j]++;}
            }
            if(Double.isFinite(best)&&best<=NN_MAX_KM) {
                nearest.add(best);if(best>600)over600++;if(best>1200)over1200++;
            }
        }
        int no=n-nearest.size(),isolated=0,largest=0;Set<Integer> roots=new HashSet<>();
        for(int i=0;i<n;i++){roots.add(find(parent,i));if(degree[i]==0)isolated++;}
        for(int i=0;i<n;i++)if(parent[i]==i)largest=Math.max(largest,size[i]);
        return new Metrics(nearest,roots.size(),isolated,largest,over600,over1200,no);
    }

    private static void report(String label,List<Anchor> rows) {
        Metrics m=measure(rows);
        int ridge=0;for(Anchor a:rows)if(a.type==Type.RIDGE)ridge++;
        System.out.printf(Locale.ROOT,
                "%s anchors=%d ridge=%d trench=%d NN_p50/p95=%.1f/%.1fkm >600=%d >1200=%d noNNwithin3Mm=%d | graph_components=%d isolated=%d largest=%d%n",
                label,rows.size(),ridge,rows.size()-ridge,pct(m.nearest,.50),pct(m.nearest,.95),
                m.over600,m.over1200,m.noNeighbor,m.components,m.isolated,m.largest);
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
    private record Components(int[] root){}
    private record Metrics(List<Double> nearest,int components,int isolated,int largest,
                           int over600,int over1200,int noNeighbor){}
    private record BridgeResult(List<Anchor> selected,int eligibleCount,int initialBridgeCandidates,
                                int maxInitialComponentsTouched,int accepted,int initialComponents,int finalComponents){}
}
