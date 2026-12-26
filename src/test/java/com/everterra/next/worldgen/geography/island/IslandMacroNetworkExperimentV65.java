package com.everterra.next.worldgen.geography.island;

import com.everterra.next.worldgen.geography.GeographyConfig;
import com.everterra.next.worldgen.geography.GeographyEngine;
import com.everterra.next.worldgen.geography.ocean.TectonicPlateGenerator;
import java.util.*;

/**
 * V65 diagnostic-only pairwise network optimization.
 * PRODUCT winners initialize a deterministic coordinate-descent optimization.
 * No production source is modified.
 */
public final class IslandMacroNetworkExperimentV65 {
    private static final long CELL_SALT=0x243F6A8885A308D3L, SHAPE_SALT=0x13198A2E03707344L,
            CANDIDATE_SALT=0x082EFA98EC4E6C89L, MODE_SALT=0x452821E638D01377L,
            TECTONIC_SALT=0x6A09E667F3BCC909L;
    private static final long[] SEEDS={
            20261126L,20261201L,31415926L,27182818L,16180339L,
            86753090L,998244353L,135791113L,246802468L,1122334455L,
            5566778899L,9876543210L,20261212L,20261224L,20270101L,
            4242424242L,8675309123L,3141592653L,20270117L,20270201L
    };
    private static final int CANDIDATES=24, MIN_CELL=-80, MAX_CELL=80, RADIUS=2, MAX_SWEEPS=24;
    private static final double VALID_THRESHOLD=.025, LONG_EDGE_KM=600, AXIS_BREAK_DEG=45;
    private static final double PAIR_WEIGHT=.20;
    private static final double MAX_SHIFT_KM=200;
    private static final double MAX_REGRET=.02;

    public static void main(String[] args) {
        GeographyConfig cfg=GeographyConfig.defaults();
        List<Anchor> pooled=new ArrayList<>();
        System.out.println("ISLAND MACRO NETWORK EXPERIMENT V65");
        System.out.println("PAIRWISE NETWORK OPTIMIZATION | PRODUCT-INITIALIZED COORDINATE DESCENT");
        System.out.println("20-SEED GLOBAL CONNECTIVITY / CANDIDATE BRIDGE DIAGNOSTIC");
        System.out.println("Reuses V64 forward optimization as the selected network for structural diagnosis");
        System.out.println("Separates sparse anchor sampling, selected-network gaps, and feasible candidate bridges");
        System.out.println("Constraints: displacement <= 200 km AND PRODUCT regret <= 2%; pair weight=.20");
        System.out.println("Topology radii: R2 baseline and R6 extended neighborhood; candidate bridge graph is optimistic");
        for(long seed:SEEDS) {
            List<Anchor> rows=sample(seed,cfg);
            pooled.addAll(rows);
            System.out.printf(Locale.ROOT,"%nSEED %d anchors=%d%n",seed,rows.size());
            analyze(rows);
        }
        System.out.printf(Locale.ROOT,"%n========== POOLED | anchors=%d ==========%n",pooled.size());
        report(pooled);
        System.out.println("V65 COMPLETE");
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
                cs[c]=new Candidate(c,x,z,product,tx,tz);
                if(c==0||product>cs[pw].product)pw=c;
            }
            if(cs[pw].product<VALID_THRESHOLD)continue;
            out.add(new Anchor(worldSeed,cx,cz,trench?"TRENCH":"RIDGE",cs,pw));
        }
        return out;
    }

    private static void analyze(List<Anchor> rows) {
        List<Edge> edges=buildEdges(rows);
        int[] base=new int[rows.size()];
        for(int i=0;i<base.length;i++)base[i]=rows.get(i).productWinner;
        Stats baseline=measure(rows,edges,base);
        printStats("PRODUCT",edges.size(),baseline);
        Optimization forward=optimize(rows,edges,PAIR_WEIGHT,MAX_SHIFT_KM,MAX_REGRET,false);
        Optimization reverse=optimize(rows,edges,PAIR_WEIGHT,MAX_SHIFT_KM,MAX_REGRET,true);
        Stats f=measure(rows,edges,forward.selected),r=measure(rows,edges,reverse.selected);
        printOptimization("FORWARD",rows,forward,f);
        printOptimization("REVERSE",rows,reverse,r);
        printComparison("FORWARD vs PRODUCT",baseline,f);
        printComparison("REVERSE vs PRODUCT",baseline,r);
        compareOrders(rows,forward.selected,reverse.selected);
        diagnoseBridges("SEED", rows, forward.selected);
    }

    private static void report(List<Anchor> rows) {
        List<Edge> edges=buildEdges(rows);
        int[] base=new int[rows.size()];
        for(int i=0;i<rows.size();i++)base[i]=rows.get(i).productWinner;
        Stats b=measure(rows,edges,base);
        Optimization forward=optimize(rows,edges,PAIR_WEIGHT,MAX_SHIFT_KM,MAX_REGRET,false);
        Optimization reverse=optimize(rows,edges,PAIR_WEIGHT,MAX_SHIFT_KM,MAX_REGRET,true);
        Stats f=measure(rows,edges,forward.selected),r=measure(rows,edges,reverse.selected);
        System.out.println("  POOLED PRODUCT");
        printStats("PRODUCT",edges.size(),b);
        printOptimization("POOLED FORWARD",rows,forward,f);
        printOptimization("POOLED REVERSE",rows,reverse,r);
        printComparison("FORWARD vs PRODUCT",b,f);
        printComparison("REVERSE vs PRODUCT",b,r);
        compareOrders(rows,forward.selected,reverse.selected);
        diagnoseBridges("POOLED", rows, forward.selected);
    }

    private static void printStats(String name,int edgeCount,Stats s) {
        System.out.printf(Locale.ROOT,
                "  %s edges=%d gap mean/p50/p95=%.1f/%.1f/%.1fkm long=%d axis mean/p95=%.1f/%.1f breaks=%d connector mean/p95=%.1f/%.1fdeg | spatialTopology(<=600km): components=%d isolated=%d largest=%d%n",
                name,edgeCount,mean(s.gaps),pctile(s.gaps,.5),pctile(s.gaps,.95),s.longEdges,
                mean(s.axes),pctile(s.axes,.95),s.breaks,mean(s.connectors),pctile(s.connectors,.95),
                s.components,s.isolated,s.largestComponent);
    }

    private static void printOptimization(String name,List<Anchor> rows,Optimization o,Stats stats) {
        int changed=0;List<Double> shifts=new ArrayList<>(),regrets=new ArrayList<>();
        for(int i=0;i<rows.size();i++) {
            Anchor a=rows.get(i);Candidate chosen=a.cs[o.selected[i]],product=a.cs[a.productWinner];
            double regret=(product.product-chosen.product)/Math.max(1e-12,product.product);
            regrets.add(regret);
            if(o.selected[i]!=a.productWinner){changed++;shifts.add(dist(product,chosen)/1000);}
        }
        System.out.printf(Locale.ROOT,
                "  %s changed=%d/%d (%.3f%%) shift mean/p50/p95/max=%.1f/%.1f/%.1f/%.1fkm regret mean/p95/max=%.3f/%.3f/%.3f%% sweeps=%d moves=%d energy=%.5f->%.5f%n",
                name,changed,rows.size(),percent(changed,rows.size()),mean(shifts),pctile(shifts,.5),
                pctile(shifts,.95),max(shifts),mean(regrets)*100,pctile(regrets,.95)*100,
                max(regrets)*100,o.sweeps,o.moves,o.initialEnergy,o.finalEnergy);
        printStats(name,stats.gaps.size(),stats);
    }

    private static void compareOrders(List<Anchor> rows,int[] forward,int[] reverse) {
        int different=0;List<Double> displacement=new ArrayList<>();
        for(int i=0;i<rows.size();i++) if(forward[i]!=reverse[i]) {
            different++;
            displacement.add(dist(rows.get(i).cs[forward[i]],rows.get(i).cs[reverse[i]])/1000.0);
        }
        System.out.printf(Locale.ROOT,
                "  SWEEP ORDER SENSITIVITY: different winners=%d/%d (%.3f%%), forward-vs-reverse displacement mean/p95/max=%.1f/%.1f/%.1fkm%n",
                different,rows.size(),percent(different,rows.size()),mean(displacement),
                pctile(displacement,.95),max(displacement));
    }

    private static Optimization optimize(List<Anchor> rows,List<Edge> edges,double weight,
                                         double maxShiftKm,double maxRegret,boolean reverseOrder) {
        int n=rows.size();int[] selected=new int[n];
        for(int i=0;i<n;i++)selected[i]=rows.get(i).productWinner;
        double initial=totalEnergy(rows,edges,selected,weight);int moves=0,sweeps=0;
        List<Edge>[] incident=new List[n];
        for(int i=0;i<n;i++)incident[i]=new ArrayList<>();
        for(Edge e:edges){incident[e.a].add(e);incident[e.b].add(e);}
        for(int sweep=0;sweep<MAX_SWEEPS;sweep++) {
            int changed=0;
            for(int q=0;q<n;q++) {
                int i=reverseOrder?n-1-q:q;Anchor a=rows.get(i);
                int best=selected[i];double bestE=localEnergy(a,i,rows,incident[i],selected,weight);
                for(int c=0;c<a.cs.length;c++) {
                    Candidate candidate=a.cs[c], product=a.cs[a.productWinner];
                    double regret=(product.product-candidate.product)/Math.max(1e-12,product.product);
                    double shift=dist(product,candidate)/1000.0;
                    if(regret>maxRegret+1e-12 || shift>maxShiftKm+1e-9) continue;
                    double e=localEnergy(a,i,rows,incident[i],selected,weight);
                    if(c!=selected[i]) {
                        int old=selected[i];selected[i]=c;
                        e=localEnergy(a,i,rows,incident[i],selected,weight);
                        selected[i]=old;
                    }
                    if(e<bestE-1e-12){bestE=e;best=c;}
                }
                if(best!=selected[i]){selected[i]=best;changed++;moves++;}
            }
            sweeps=sweep+1;
            if(changed==0)break;
        }
        return new Optimization(selected,sweeps,moves,initial,totalEnergy(rows,edges,selected,weight));
    }

    private static double localEnergy(Anchor a,int index,List<Anchor> rows,List<Edge> incident,int[] selected,double w) {
        Candidate c=a.cs[selected[index]];
        double unary=(a.cs[a.productWinner].product-c.product)/Math.max(1e-12,a.cs[a.productWinner].product);
        double pair=0;
        for(Edge e:incident) {
            int j=e.a==index?e.b:e.a;
            pair+=pairCost(c,rows.get(j).cs[selected[j]]);
        }
        return unary+w*pair;
    }
    private static double totalEnergy(List<Anchor> rows,List<Edge> edges,int[] selected,double w) {
        double sum=0;
        for(int i=0;i<rows.size();i++) {
            Anchor a=rows.get(i);Candidate c=a.cs[selected[i]];
            sum+=(a.cs[a.productWinner].product-c.product)/Math.max(1e-12,a.cs[a.productWinner].product);
        }
        for(Edge e:edges)sum+=w*pairCost(rows.get(e.a).cs[selected[e.a]],rows.get(e.b).cs[selected[e.b]]);
        return sum;
    }
    private static double pairCost(Candidate a,Candidate b) {
        double vx=b.x-a.x,vz=b.z-a.z,len=Math.hypot(vx,vz);
        if(len<1e-9)return 1;
        double ux=vx/len,uz=vz/len;
        double km=len/1000;
        double axis=Math.toDegrees(Math.acos(clamp(Math.abs(a.tx*b.tx+a.tz*b.tz))));
        double aa=Math.abs(a.tx*ux+a.tz*uz),ab=Math.abs(b.tx*ux+b.tz*uz);
        double connector=Math.toDegrees(Math.acos(clamp((aa+ab)*.5)));
        double gapPenalty=clamp((km-LONG_EDGE_KM)/LONG_EDGE_KM);
        double axisPenalty=clamp((axis-AXIS_BREAK_DEG)/(90-AXIS_BREAK_DEG));
        double connectorPenalty=connector/90.0;
        return .40*gapPenalty+.30*axisPenalty+.30*connectorPenalty;
    }

    private static List<Edge> buildEdges(List<Anchor> rows) {
        Map<Key,Integer> map=new HashMap<>();
        for(int i=0;i<rows.size();i++){Anchor a=rows.get(i);map.put(new Key(a.seed,a.cx,a.cz),i);}
        List<Edge> edges=new ArrayList<>();
        for(int i=0;i<rows.size();i++) {
            Anchor a=rows.get(i);
            for(int dz=-RADIUS;dz<=RADIUS;dz++)for(int dx=-RADIUS;dx<=RADIUS;dx++) {
                if(dz<0||(dz==0&&dx<=0))continue;
                Integer j=map.get(new Key(a.seed,a.cx+dx,a.cz+dz));
                if(j!=null&&a.type.equals(rows.get(j).type))edges.add(new Edge(i,j));
            }
        }
        return edges;
    }
    private static void diagnoseBridges(String label,List<Anchor> rows,int[] selected) {
        List<Edge> r2=buildEdgesRadius(rows,2);
        List<Edge> r6=buildEdgesRadius(rows,6);
        Stats s2=measure(rows,r2,selected), s6=measure(rows,r6,selected);
        System.out.printf(Locale.ROOT,
                "  %s CONNECTIVITY RADII: R2 edges=%d components=%d isolated=%d largest=%d | R6 edges=%d components=%d isolated=%d largest=%d%n",
                label,r2.size(),s2.components,s2.isolated,s2.largestComponent,
                r6.size(),s6.components,s6.isolated,s6.largestComponent);

        int selectedLong=0,bridgeAny=0,bridgeAligned=0,alignedOnly=0;
        List<Double> minCandidateGaps=new ArrayList<>();
        int n=rows.size(); int[] parent=new int[n],size=new int[n],degree=new int[n];
        for(int i=0;i<n;i++){parent[i]=i;size[i]=1;}
        for(Edge e:r6) {
            Anchor aa=rows.get(e.a),bb=rows.get(e.b);
            Candidate chosenA=aa.cs[selected[e.a]],chosenB=bb.cs[selected[e.b]];
            double selectedGap=dist(chosenA,chosenB)/1000.0;
            if(selectedGap>LONG_EDGE_KM)selectedLong++;
            double minGap=Double.POSITIVE_INFINITY;
            boolean hasAligned=false;
            for(Candidate ca:aa.cs) {
                if(!allowedByProduct(aa,ca))continue;
                for(Candidate cb:bb.cs) {
                    if(!allowedByProduct(bb,cb))continue;
                    double gap=dist(ca,cb)/1000.0;
                    if(gap<minGap)minGap=gap;
                    if(gap<=LONG_EDGE_KM) {
                        double axis=axisAngle(ca,cb);
                        double connector=connectorAngle(ca,cb);
                        if(axis<=AXIS_BREAK_DEG && connector<=45.0)hasAligned=true;
                    }
                }
            }
            if(Double.isFinite(minGap))minCandidateGaps.add(minGap);
            if(selectedGap>LONG_EDGE_KM && minGap<=LONG_EDGE_KM)bridgeAny++;
            if(selectedGap>LONG_EDGE_KM && hasAligned)bridgeAligned++;
            if(selectedGap>LONG_EDGE_KM && !hasAligned && minGap<=LONG_EDGE_KM)alignedOnly++;
            // Optimistic upper bound: each pair may use its own feasible candidate pair.
            // This is not a globally consistent simultaneous assignment.
            if(hasAligned){degree[e.a]++;degree[e.b]++;union(parent,size,e.a,e.b);}
        }
        Set<Integer> roots=new HashSet<>();int isolated=0,largest=0;
        for(int i=0;i<n;i++){roots.add(find(parent,i));if(degree[i]==0)isolated++;}
        for(int i=0;i<n;i++)if(parent[i]==i)largest=Math.max(largest,size[i]);
        System.out.printf(Locale.ROOT,
                "  %s CANDIDATE BRIDGES (R6): selectedLong=%d | repairableAny=%d | repairableAligned(axis<=45, connector<=45)=%d | gapOnlyButMisaligned=%d | minFeasibleGap p50/p95=%.1f/%.1fkm%n",
                label,selectedLong,bridgeAny,bridgeAligned,alignedOnly,
                pctile(minCandidateGaps,.5),pctile(minCandidateGaps,.95));
        System.out.printf(Locale.ROOT,
                "  %s OPTIMISTIC ALIGNED-CANDIDATE GRAPH: components=%d isolated=%d largest=%d (pairwise feasibility upper bound; not a joint solution)%n",
                label,roots.size(),isolated,largest);
    }

    private static boolean allowedByProduct(Anchor a,Candidate c) {
        Candidate p=a.cs[a.productWinner];
        double regret=(p.product-c.product)/Math.max(1e-12,p.product);
        double shift=dist(p,c)/1000.0;
        return regret<=MAX_REGRET+1e-12 && shift<=MAX_SHIFT_KM+1e-9;
    }
    private static double axisAngle(Candidate a,Candidate b) {
        return Math.toDegrees(Math.acos(clamp(Math.abs(a.tx*b.tx+a.tz*b.tz))));
    }
    private static double connectorAngle(Candidate a,Candidate b) {
        double vx=b.x-a.x,vz=b.z-a.z,len=Math.hypot(vx,vz);
        if(len<1e-9)return 90;
        double ux=vx/len,uz=vz/len;
        double aa=Math.abs(a.tx*ux+a.tz*uz),ab=Math.abs(b.tx*ux+b.tz*uz);
        return Math.toDegrees(Math.acos(clamp((aa+ab)*.5)));
    }
    private static List<Edge> buildEdgesRadius(List<Anchor> rows,int radius) {
        Map<Key,Integer> map=new HashMap<>();
        for(int i=0;i<rows.size();i++){Anchor a=rows.get(i);map.put(new Key(a.seed,a.cx,a.cz),i);}
        List<Edge> edges=new ArrayList<>();
        for(int i=0;i<rows.size();i++) {
            Anchor a=rows.get(i);
            for(int dz=-radius;dz<=radius;dz++)for(int dx=-radius;dx<=radius;dx++) {
                if(dz<0||(dz==0&&dx<=0))continue;
                Integer j=map.get(new Key(a.seed,a.cx+dx,a.cz+dz));
                if(j!=null&&a.type.equals(rows.get(j).type))edges.add(new Edge(i,j));
            }
        }
        return edges;
    }

    private static Stats measure(List<Anchor> rows,List<Edge> edges,int[] selected) {
        List<Double> gaps=new ArrayList<>(),axes=new ArrayList<>(),connectors=new ArrayList<>();int longs=0,breaks=0;
        int n=rows.size();int[] parent=new int[n],size=new int[n],degree=new int[n];
        for(int i=0;i<n;i++){parent[i]=i;size[i]=1;}
        for(Edge e:edges) {
            Candidate a=rows.get(e.a).cs[selected[e.a]],b=rows.get(e.b).cs[selected[e.b]];
            double vx=b.x-a.x,vz=b.z-a.z,len=Math.hypot(vx,vz);if(len<1e-9)continue;
            double ux=vx/len,uz=vz/len;
            double axis=Math.toDegrees(Math.acos(clamp(Math.abs(a.tx*b.tx+a.tz*b.tz))));
            double aa=Math.abs(a.tx*ux+a.tz*uz),ab=Math.abs(b.tx*ux+b.tz*uz);
            double connector=Math.toDegrees(Math.acos(clamp((aa+ab)*.5)));
            double km=len/1000;gaps.add(km);axes.add(axis);connectors.add(connector);
            if(km>LONG_EDGE_KM)longs++;if(axis>AXIS_BREAK_DEG)breaks++;
            if(km<=LONG_EDGE_KM){degree[e.a]++;degree[e.b]++;union(parent,size,e.a,e.b);}
        }
        Set<Integer> roots=new HashSet<>();int isolated=0,largest=0;
        for(int i=0;i<n;i++){roots.add(find(parent,i));if(degree[i]==0)isolated++;}
        for(int i=0;i<n;i++)if(parent[i]==i)largest=Math.max(largest,size[i]);
        return new Stats(gaps,axes,connectors,longs,breaks,roots.size(),isolated,largest);
    }
    private static int find(int[] parent,int x){while(parent[x]!=x){parent[x]=parent[parent[x]];x=parent[x];}return x;}
    private static void union(int[] parent,int[] size,int a,int b){a=find(parent,a);b=find(parent,b);if(a==b)return;if(size[a]<size[b]){int t=a;a=b;b=t;}parent[b]=a;size[a]+=size[b];}
    private static void printComparison(String label,Stats b,Stats s) {
        System.out.printf(Locale.ROOT,"    %s: gap %.1f/%.1f/%.1f -> %.1f/%.1f/%.1fkm | long %d->%d | axis breaks %d->%d | connector mean %.1f->%.1fdeg | components %d->%d isolated %d->%d largest %d->%d%n",
                label,mean(b.gaps),pctile(b.gaps,.5),pctile(b.gaps,.95),mean(s.gaps),pctile(s.gaps,.5),pctile(s.gaps,.95),
                b.longEdges,s.longEdges,b.breaks,s.breaks,mean(b.connectors),mean(s.connectors),
                b.components,s.components,b.isolated,s.isolated,b.largestComponent,s.largestComponent);
    }
    private static double dist(Candidate a,Candidate b){return Math.hypot(a.x-b.x,a.z-b.z);}
    private static double mean(List<Double> v){if(v.isEmpty())return Double.NaN;double s=0;for(double x:v)s+=x;return s/v.size();}
    private static double max(List<Double> v){if(v.isEmpty())return Double.NaN;double x=Double.NEGATIVE_INFINITY;for(double y:v)x=Math.max(x,y);return x;}
    private static double pctile(List<Double> v,double p){if(v.isEmpty())return Double.NaN;double[] a=v.stream().mapToDouble(Double::doubleValue).toArray();Arrays.sort(a);int i=(int)Math.ceil(p*a.length)-1;return a[Math.max(0,Math.min(a.length-1,i))];}
    private static double percent(int n,int d){return d==0?0:100.0*n/d;}
    private static double clamp(double v){return Math.max(0,Math.min(1,v));}
    private static long hash(long base,long x,long z){return mix64(base^(x*0x9E3779B97F4A7C15L)^(z*0xC2B2AE3D27D4EB4FL));}
    private static long mix64(long v){v=(v^(v>>>30))*0xBF58476D1CE4E5B9L;v=(v^(v>>>27))*0x94D049BB133111EBL;return v^(v>>>31);}
    private static double unit(long v){return(v>>>11)*0x1.0p-53;}

    private record Candidate(int index,double x,double z,double product,double tx,double tz){}
    private record Anchor(long seed,long cx,long cz,String type,Candidate[] cs,int productWinner){}
    private record Key(long seed,long cx,long cz){}
    private record Edge(int a,int b){}
    private record Stats(List<Double> gaps,List<Double> axes,List<Double> connectors,int longEdges,int breaks,
                          int components,int isolated,int largestComponent){}
    private record Optimization(int[] selected,int sweeps,int moves,double initialEnergy,double finalEnergy){}
}
